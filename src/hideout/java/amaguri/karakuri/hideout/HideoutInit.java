package amaguri.karakuri.hideout;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import amaguri.karakuri.mission.MissionInit;
import amaguri.karakuri.net.HideoutPayload;
import amaguri.karakuri.net.OpenBoardPayload;
import amaguri.karakuri.weapon.WeaponInit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** 担当: hideout。飛行船アジトと持ち物の預かり。 */
public final class HideoutInit {
	public static final ResourceKey<Level> HIDEOUT = ResourceKey.create(Registries.DIMENSION, Karakuri.id("hideout"));

	/** 預かり物。元の場所と持ち物を1つにまとめ、本人のデータと一緒に保存する。これがある間は「預かり中」。 */
	public record Stash(String dim, double x, double y, double z, float yaw, float pitch, String mode, Belongings belongings) {
		public static final Codec<Stash> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("dim").forGetter(Stash::dim),
			Codec.DOUBLE.fieldOf("x").forGetter(Stash::x),
			Codec.DOUBLE.fieldOf("y").forGetter(Stash::y),
			Codec.DOUBLE.fieldOf("z").forGetter(Stash::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(Stash::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(Stash::pitch),
			Codec.STRING.fieldOf("mode").forGetter(Stash::mode),
			Belongings.CODEC.fieldOf("belongings").forGetter(Stash::belongings)
		).apply(i, Stash::new));
	}

	private static final AttachmentType<Stash> STASH = AttachmentRegistry.<Stash>builder()
		.persistent(Stash.CODEC)
		.copyOnDeath()
		.buildAndRegister(Karakuri.id("stash"));

	/** 参加し直した人（次の tick で飛行船の定位置へ）。 */
	private static final List<UUID> REJOINED = new ArrayList<>();
	/** 死んで復活した人（返却の時に元の場所へ飛ばさない）。 */
	private static final java.util.Set<UUID> RESPAWNED = new java.util.HashSet<>();
	/** 別の次元から船へ来た人（来た時に1回だけ観戦状態を直す。船内で観戦モードにするのは自由）。 */
	private static final java.util.Set<UUID> ARRIVED = new java.util.HashSet<>();
	/** 普通の世界にいて、これから飛行船へ乗せる人。世界に入ったら、そのまま船から始まる。 */
	private static final java.util.Set<UUID> BOARDING = new java.util.HashSet<>();
	private static int ticks;

	private HideoutInit() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(HideoutPayload.TYPE, (payload, context) -> {
			if (payload.enter()) enter(context.player());
			else leave(context.player());
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(Commands.literal("karakuri")
			.then(Commands.literal("lobby").executes(ctx -> enter(ctx.getSource().getPlayerOrException()) ? 1 : 0))
			.then(Commands.literal("home").executes(ctx -> {
				leave(ctx.getSource().getPlayerOrException());
				return 1;
			}))));

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			HideoutShip.reset();
			Operators.hook();
			REJOINED.clear();
			RESPAWNED.clear();
			ARRIVED.clear();
			BOARDING.clear();
			ServerLevel ship = server.getLevel(HIDEOUT);
			if (ship != null && HideoutState.get(server).version() != HideoutPlan.VERSION) HideoutShip.startBuild(ship);
		});
		ServerTickEvents.END_SERVER_TICK.register(HideoutInit::onTick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			REJOINED.add(handler.getPlayer().getUUID());
			// 自動テストのサーバーでは、立っている場所を変えない
			if (!(server instanceof net.minecraft.gametest.framework.GameTestServer)) BOARDING.add(handler.getPlayer().getUUID());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> BOARDING.remove(id));
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (to.dimension().equals(HIDEOUT)) ARRIVED.add(player.getUUID());
			// 復活後に屋敷か船へ戻った人の印は用済み
			if (Realms.ours(to)) RESPAWNED.remove(player.getUUID());
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive && isStashed(newPlayer)) RESPAWNED.add(newPlayer.getUUID());
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (level.dimension().equals(HIDEOUT)) HideoutShip.onLoad(entity);
		});

		// 飛行船ではダメージなし。/kill なども死なせない
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!(entity instanceof ServerPlayer p && p.level().dimension().equals(HIDEOUT)));
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer p) || !p.level().dimension().equals(HIDEOUT)) return true;
			p.setHealth(p.getMaxHealth());
			toSpawn(p);
			return false;
		});

		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !level.dimension().equals(HIDEOUT));
		UseBlockCallback.EVENT.register(HideoutInit::onUseBlock);
		// 椅子の本人は押せも殴れもしない（当たり判定は LivingEntityMixin で消す。これは念のため）
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!seated(entity)) return InteractionResult.PASS;
			if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND && !p.isSpectator())
				Operators.speak(p, HideoutPlan.seatAt(entity.getBlockX(), entity.getBlockZ()));
			return InteractionResult.SUCCESS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> seated(entity) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	/** 操り椅子に座っている「本人」か。サーバー・クライアントの両方で使える。 */
	public static boolean seated(Entity e) {
		if (!(e instanceof Mannequin) || !Realms.ship(e.level())) return false;
		int y = e.getBlockY() - HideoutShip.BASE_Y;
		return y >= 0 && y <= 1 && HideoutPlan.seatAt(e.getBlockX(), e.getBlockZ()) >= 0;
	}

	/** 持ち物を預かっている最中か。 */
	public static boolean isStashed(ServerPlayer p) {
		return p.getAttached(STASH) != null;
	}

	private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (!level.dimension().equals(HIDEOUT) || player.isSpectator()) return InteractionResult.PASS;
		BlockPos pos = hit.getBlockPos();
		HideoutPlan.Facility f = HideoutPlan.facilityAt(pos.getX(), pos.getY() - HideoutShip.BASE_Y, pos.getZ());
		int seat = pos.getY() - HideoutShip.BASE_Y >= 1 && pos.getY() - HideoutShip.BASE_Y <= 3 ? HideoutPlan.seatAt(pos.getX(), pos.getZ()) : -1;
		if (seat >= 0) {
			if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) Operators.speak(p, seat);
			return InteractionResult.SUCCESS;
		}
		if (f == null) {
			// 収納を開く・ブロックを置くことはできない
			BlockState state = level.getBlockState(pos);
			boolean blocked = state.hasBlockEntity() || state.getMenuProvider(level, pos) != null
				|| player.getItemInHand(hand).getItem() instanceof BlockItem;
			return blocked ? InteractionResult.FAIL : InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
			ServerPlayNetworking.send(p, new OpenBoardPayload(f.screen));
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * 飛行船へ入る。初めてなら持ち物を預かってから移動する。預かり中なら移動だけ（二重に預からない）。
	 * 飛行船に居られたら true。
	 */
	public static boolean enter(ServerPlayer p) {
		if (!p.isAlive() || p.hasDisconnected()) return false;
		MinecraftServer server = p.level().getServer();
		if (server.getLevel(HIDEOUT) == null) {
			p.sendSystemMessage(Component.literal("飛行船の次元が見つからない"));
			return false;
		}
		if (!HideoutShip.ready()) {
			p.sendSystemMessage(Component.literal("飛行船を整備中。少し待ってからもう一度"));
			return false;
		}
		if (!isStashed(p)) {
			String no = refuse(p);
			if (no != null) {
				p.sendSystemMessage(Component.literal(no));
				return false;
			}
			if (!deposit(server, p)) return false;
		}
		RESPAWNED.remove(p.getUUID());
		return toShip(p);
	}

	/** 入れない理由。入れるなら null。落下や炎の帳消し、肩のオウムの置き去りを防ぐ。 */
	private static String refuse(ServerPlayer p) {
		if (!p.getShoulderEntityLeft().isEmpty() || !p.getShoulderEntityRight().isEmpty()) return "肩のオウムを降ろしてから入ろう";
		if (p.isOnFire()) return "火を消してから入ろう";
		boolean flying = p.getAbilities().flying || p.isSpectator();
		if (!flying && !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.onClimbable()) return "地面に立ってから入ろう";
		return null;
	}

	/** 持ち物を預かって空にする（同じ tick で）。保存できない品があれば何も預からず false。 */
	private static boolean deposit(MinecraftServer server, ServerPlayer p) {
		MissionInit.restoreLegacy(p);
		List<ItemStack> loose = Belongings.takeLoose(p);
		p.closeContainer();
		Belongings belongings = Belongings.read(p, loose);

		boolean away = Realms.ours(p.level());
		GameType mode = p.gameMode();
		if (away && mode == GameType.SPECTATOR) mode = GameType.SURVIVAL;
		Vec3 at = away ? overworldSpawn(server) : p.position();
		Stash stash = new Stash((away ? Level.OVERWORLD : p.level().dimension()).identifier().toString(),
			at.x, at.y, at.z, p.getYRot(), p.getXRot(), mode.name(), belongings);

		if (!savable(server, stash)) {
			for (ItemStack s : loose) giveOrDrop(p, s);
			p.sendSystemMessage(Component.literal("預かれない持ち物があるので飛行船に入れない"));
			Karakuri.LOGGER.error("持ち物を保存形式にできない: {}", p.getName().getString());
			return false;
		}
		p.setAttached(STASH, stash);
		Belongings.clearItems(p);
		Belongings.setExperience(p, new Belongings.Experience(0, 0f, 0));
		return true;
	}

	/** 保存して読み戻せることを消す前に確かめる。 */
	private static boolean savable(MinecraftServer server, Stash stash) {
		var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		var tag = Stash.CODEC.encodeStart(ops, stash).result();
		if (tag.isEmpty()) return false;
		var back = Stash.CODEC.parse(ops, tag.get()).result();
		return back.isPresent() && back.get().belongings().items().size() == stash.belongings().items().size();
	}

	/**
	 * 預かり中の人を飛行船の定位置へ（仕事の終了・切断復帰でも使う）。アドベンチャー・全回復・武器を配る。
	 */
	public static boolean toShip(ServerPlayer p) {
		if (!isStashed(p) || !p.isAlive() || !HideoutShip.ready()) return false;
		MinecraftServer server = p.level().getServer();
		ServerLevel ship = server.getLevel(HIDEOUT);
		if (ship == null) return false;
		if (p.isSleeping()) p.stopSleepInBed(true, true);
		p.stopRiding();
		Vec3 at = HideoutShip.spawnPoint();
		boolean ok = p.teleportTo(ship, at.x, at.y, at.z, Set.of(), HideoutPlan.SPAWN_YAW, 0f, true);
		if (!ok && p.level() != ship) {
			giveBack(p, false);
			return false;
		}
		p.setGameMode(GameType.ADVENTURE);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.removeAllEffects();
		p.clearFire();
		p.setHealth(p.getMaxHealth());
		p.getFoodData().setFoodLevel(20);
		p.getFoodData().setSaturation(5f);
		WeaponInit.equip(p);
		return true;
	}

	/** 普通の世界へ戻す。画面からは行けず、/karakuri home だけ。次に参加した時はまた船から始まる。 */
	public static void leave(ServerPlayer p) {
		if (!p.isAlive() || p.hasDisconnected()) return;
		BOARDING.remove(p.getUUID());
		if (isStashed(p)) {
			giveBack(p, true);
		} else if (Realms.ship(p.level()) || Realms.training(p.level())) {
			// 預かり物のない見学者（管理者の移動など）
			MinecraftServer server = p.level().getServer();
			Vec3 at = overworldSpawn(server);
			p.teleportTo(server.overworld(), at.x, at.y, at.z, Set.of(), 0f, 0f, true);
		} else {
			p.sendSystemMessage(Component.literal("預かっている持ち物はない"));
		}
	}

	/** 預かり物を返す。move なら元の場所へも戻す。預かり中でなければ何もしない。 */
	private static void giveBack(ServerPlayer p, boolean move) {
		Stash stash = p.getAttached(STASH);
		if (stash == null) return;
		MinecraftServer server = p.level().getServer();
		List<ItemStack> found = Belongings.takeLoose(p);
		p.closeContainer();
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && WeaponInit.of(s) == null) found.add(s.copy());
		}
		// ここから外すまで同じ tick。持ち物欄は預かり物で上書きし、武器は残らない
		List<ItemStack> leftover = stash.belongings().restoreItems(p, found);
		p.removeAttached(STASH);
		RESPAWNED.remove(p.getUUID());

		p.stopRiding();
		p.setGameMode(GameType.valueOf(stash.mode()));
		if (move) {
			ServerLevel to = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(stash.dim())));
			if (to == null || !p.teleportTo(to, stash.x(), stash.y(), stash.z(), Set.of(), stash.yaw(), stash.pitch(), true)) {
				Vec3 at = overworldSpawn(server);
				p.teleportTo(server.overworld(), at.x, at.y, at.z, Set.of(), 0f, 0f, true);
			}
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.clearFire();
		stash.belongings().restoreBody(p);
		for (ItemStack s : leftover) p.drop(s, false);
		ServerPlayNetworking.send(p, MissionInit.idle());
	}

	/** 空き枠へ入れ、無ければ足元へ。作成モードで満杯でも消えない。 */
	public static void giveOrDrop(ServerPlayer p, ItemStack s) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			if (!inv.getItem(i).isEmpty()) continue;
			inv.setItem(i, s);
			return;
		}
		p.drop(s, false);
	}

	private static Vec3 overworldSpawn(MinecraftServer server) {
		BlockPos s = server.overworld().getRespawnData().pos();
		return new Vec3(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
	}

	private static void toSpawn(ServerPlayer p) {
		Vec3 at = HideoutShip.spawnPoint();
		p.teleportTo((ServerLevel) p.level(), at.x, at.y, at.z, Set.of(), HideoutPlan.SPAWN_YAW, 0f, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	private static void onTick(MinecraftServer server) {
		ticks++;
		ServerLevel ship = server.getLevel(HIDEOUT);
		if (ship != null && HideoutShip.step(ship)) HideoutState.get(server).setVersion(HideoutPlan.VERSION);

		if (!REJOINED.isEmpty() && HideoutShip.ready()) {
			for (UUID id : REJOINED) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p != null && p.level().dimension().equals(HIDEOUT)) toShip(p);
			}
			REJOINED.clear();
		}

		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (!p.isAlive() || p.hasDisconnected()) continue;
			boolean aboard = p.level().dimension().equals(HIDEOUT);
			// 飛行船・屋敷・稽古場以外に居て預かり中なら、どんな経緯でも必ず返す
			if (!Realms.ours(p.level())) {
				if (isStashed(p)) {
					// 死んで復活した人は復活地点のまま、それ以外（観戦で飛んだ等）は元の場所へ
					boolean died = RESPAWNED.remove(p.getUUID());
					giveBack(p, !died);
					if (died) BOARDING.add(p.getUUID());
					if (!died) p.sendSystemMessage(Component.literal("預かっていた持ち物を返した"));
				} else if (BOARDING.contains(p.getUUID())) board(p);
				continue;
			}
			BOARDING.remove(p.getUUID());
			if (!aboard || !HideoutShip.ready()) continue;
			// 観戦メニューで船へ飛んできた参加者
			if (ARRIVED.remove(p.getUUID()) && isStashed(p) && p.isSpectator()) toShip(p);
			if (p.getY() < HideoutShip.BASE_Y - 8) toSpawn(p);
			if (ticks % 20 == 0 && p.gameMode() == GameType.ADVENTURE) p.getFoodData().setFoodLevel(20);
		}

		if (ship == null) return;
		Operators.tick(server);
		HideoutShip.upkeep(ship);
		if (ticks % 5 == 0 && !ship.players().isEmpty()) rescueItems(ship);
	}

	/** 普通の世界にいる人を船へ乗せる。まだ乗れない間は待ち、理由を画面の下に出す。 */
	private static void board(ServerPlayer p) {
		String wait = HideoutShip.ready() ? refuse(p) : "飛行船を準備中…";
		if (wait != null) {
			if (ticks % 20 == 0) p.sendOverlayMessage(Component.literal(wait));
			return;
		}
		// 預かれない持ち物などで断られたら、毎 tick 繰り返さない
		BOARDING.remove(p.getUUID());
		enter(p);
	}

	/** 船から落ちていく品は船内へ戻す。捨てた武器の始末は weapon が行う。 */
	private static void rescueItems(ServerLevel ship) {
		for (Entity e : ship.getAllEntities()) {
			if (e instanceof ItemEntity item && item.getY() < HideoutShip.BASE_Y - 8) {
				Vec3 at = HideoutShip.spawnPoint();
				item.setPos(at.x, at.y + 0.5, at.z);
				item.setDeltaMovement(Vec3.ZERO);
			}
		}
	}
}
