package amaguri.karakuri.weapon;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.net.AmmoPayload;
import amaguri.karakuri.net.TriggerPayload;
import amaguri.karakuri.net.WeaponSelectPayload;
import amaguri.karakuri.move.MoveInit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** 担当: weapon の入口。public static はサーバースレッド専用。 */
public final class WeaponInit {
	private static final Item[] ITEMS = new Item[Weapon.values().length];
	/** 射撃・振り・ため・装填の動作が始まるたびに呼ぶ（training が差し替える）。 */
	public static java.util.function.BiConsumer<ServerPlayer, Anim> onAction = (p, a) -> {};

	private static final class Session {
		final WeaponState state = new WeaponState();
		AmmoPayload sent;
		boolean reloading;
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	/** 落ちた武器の実体。tick の終わりに消す。 */
	private static final List<Entity> DROPPED = new ArrayList<>();
	/** 自前の tick カウンタ。 */
	private static long now;

	private WeaponInit() {}

	public static void init() {
		for (Weapon w : Weapon.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Karakuri.id(w.name().toLowerCase(Locale.ROOT)));
			ITEMS[w.ordinal()] = Registry.register(BuiltInRegistries.ITEM, key,
				new WeaponItem(new Item.Properties().setId(key).stacksTo(1), w));
		}

		PayloadTypeRegistry.clientboundPlay().register(ShotPayload.TYPE, ShotPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArtPayload.TYPE, ArtPayload.CODEC);
		Webs.init();
		ServerPlayNetworking.registerGlobalReceiver(WeaponSelectPayload.TYPE, (payload, context) -> select(context.player(), payload.weapon()));
		ServerPlayNetworking.registerGlobalReceiver(TriggerPayload.TYPE, (payload, context) -> trigger(context.player(), payload.action()));

		// バニラの左クリックは武器では何もしない
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
			of(player.getMainHandItem()) != null ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
			of(player.getMainHandItem()) != null ? InteractionResult.FAIL : InteractionResult.PASS);

		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item && of(item.getItem()) != null) DROPPED.add(entity);
		});
		ServerTickEvents.END_SERVER_TICK.register(WeaponInit::tick);
		Takedown.init();

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) clear(p.getUUID());
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> clear(player.getUUID()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> clear(id));
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> SESSIONS.clear());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SESSIONS.clear();
			DROPPED.clear();
			Combat.clearBells();
			Arts.clearAll();
			Strikes.clearAll();
			Takedown.clearAll();
		});
	}

	public static Item item(Weapon weapon) {
		return ITEMS[weapon.ordinal()];
	}

	/** 武器でなければ null。 */
	public static Weapon of(ItemStack stack) {
		return stack.getItem() instanceof WeaponItem w ? w.weapon : null;
	}

	/** ホットバー1〜3に選んだ武器を置き直し、弾を満タンにする。そこにあった物は空きへ移す。 */
	public static void equip(ServerPlayer player) {
		strip(player);
		Arts.clear(player.getUUID());
		Inventory inventory = player.getInventory();
		for (Weapon.Slot slot : Weapon.Slot.values()) {
			int i = slot.ordinal();
			ItemStack old = inventory.getItem(i);
			inventory.setItem(i, new ItemStack(item(Weapon.get(player, slot))));
			if (old.isEmpty()) continue;
			int free = inventory.getFreeSlot();
			if (free >= 0) inventory.setItem(free, old);
			else player.drop(old, false);
		}
		session(player).state.refill();
	}

	/** 持っている武器を全部消す。 */
	public static void strip(ServerPlayer player) {
		sweep(player, EnumSet.noneOf(Weapon.class));
	}

	/** 人形が「怪しんで寄る」よび鈴。無ければ null。 */
	public static Vec3 bellNear(net.minecraft.server.level.ServerLevel level, Vec3 pos, double r) {
		return Combat.bellNear(level, pos, r);
	}

	/** 通り雨を持ってしゃがんでいる時、正面からの被害を半分にする。 */
	public static float shielded(ServerPlayer player, Vec3 from, float amount) {
		boolean guarding = player.isShiftKeyDown() && of(player.getMainHandItem()) == Weapon.TOORIAME;
		return WeaponMath.shielded(amount, guarding, player.getYRot(), from.x - player.getX(), from.z - player.getZ());
	}

	/** 大輪・よび鈴の爆ぜる一撃を当てている最中か（人形の盾が崩れる）。 */
	public static boolean bursting() {
		return Combat.burst;
	}

	private static Session session(ServerPlayer player) {
		Session s = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
		s.state.tune(Loadout.stat(player, Stat.MAG), Loadout.stat(player, Stat.RELOAD), Loadout.stat(player, Stat.FIRE_RATE));
		return s;
	}

	private static void clear(UUID id) {
		SESSIONS.remove(id);
		Combat.removeBells(id);
		Arts.clear(id);
		Strikes.clear(id);
		Takedown.clear(id);
	}

	private static boolean allowed(ServerPlayer p) {
		return Realms.ours(p.level());
	}

	/** 今撃てる状態で手にしている武器。 */
	private static Weapon held(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || !allowed(p) || amaguri.karakuri.boss.BossInit.busy(p) || p.containerMenu != p.inventoryMenu) return null;
		return of(p.getMainHandItem());
	}

	private static void select(ServerPlayer player, int index) {
		if (!player.isAlive() || player.isSpectator() || !Realms.ship(player.level())) return;
		if (index < 0 || index >= Weapon.values().length) return;
		Weapon w = Weapon.values()[index];
		List<Integer> chosen = new ArrayList<>();
		for (Weapon.Slot slot : Weapon.Slot.values()) chosen.add(slot == w.slot ? index : Weapon.get(player, slot).ordinal());
		player.setAttached(Weapon.TYPE, List.copyOf(chosen));
		equip(player);
	}

	/** 振る・撃つ間隔。銃は端数あり。 */
	static double exact(ServerPlayer p, Weapon w) {
		return w.slot == Weapon.Slot.MELEE || w == Weapon.ICHIBAN ? interval(p, w) : GunRules.interval(w, Loadout.stat(p, Stat.FIRE_RATE));
	}

	static int interval(ServerPlayer p, Weapon w) {
		// 一番星は間隔ではなく、玉が手にあるかで決まる
		if (w == Weapon.ICHIBAN) return 1;
		if (w.slot != Weapon.Slot.MELEE) return (int) Math.round(GunRules.interval(w, Loadout.stat(p, Stat.FIRE_RATE)));
		// 素手との比なので、歯車の速さと早回しの両方が入る
		AttributeInstance speed = p.getAttribute(Attributes.ATTACK_SPEED);
		double ratio = speed == null || speed.getBaseValue() <= 0 ? 1 : speed.getValue() / speed.getBaseValue();
		return WeaponMath.meleeInterval(Strikes.interval(p, w), ratio);
	}

	private static void trigger(ServerPlayer p, int action) {
		Weapon w = held(p);
		WeaponState state = session(p).state;
		state.hold(w, now);
		if (w == null) return;
		if (action == 0) {
			int interval = interval(p, w);
			if (state.pull(now, exact(p, w))) attack(p, state, w, 0, interval);
		} else if (action == 1) {
			int charge = state.letGo(now, exact(p, w));
			if (charge > 0) attack(p, state, w, charge, interval(p, w));
			heavy(p, state, w);
		} else if (action == 2) {
			// 福は内は、貼った豆があれば先に弾く
			if (w != Weapon.FUKUWA || Takedown.busy(p) || !Beans.pop(p, now)) state.reload(now);
		} else if (action == 3) {
			state.cancel();
		}
		sync(p, session(p));
	}

	private static void attack(ServerPlayer p, WeaponState state, Weapon w, int charge, int interval) {
		if (Takedown.busy(p)) return;
		amaguri.karakuri.outfit.OutfitInit.surface(p);
		if (w.slot != Weapon.Slot.MELEE) {
			if (w == Weapon.ICHIBAN && !Kendama.press(p, now)) return;
			// 続けて出る帯は、手の動きと音を間引く
			boolean loud = !GunRules.stream(w) || Beams.loud(p, w, now);
			Anim anim = GunRules.thrown(w) ? Anim.THROW : Anim.FIRE;
			if (loud) Anim.play(p, anim, GunRules.stream(w) || w == Weapon.ICHIBAN ? 8 : Math.min(10, interval), w.ordinal());
			onAction.accept(p, anim);
			Combat.fire(p, w, charge, now, loud);
			return;
		}
		MeleeRules.Move move = MeleeRules.pick(false, MoveInit.isSliding(p),
			MeleeRules.falling(p.onGround(), p.getKnownMovement().y, p.isInWater()));
		if (move == MeleeRules.Move.COMBO && takedown(p, state, w)) return;
		int stage = move == MeleeRules.Move.COMBO ? state.combo(now, interval) : 1;
		Anim anim = switch (move) {
			case AIR -> Anim.SPIN;
			case SLIDE -> Anim.SWING_C;
			default -> stage == 1 ? Anim.SWING_A : stage == 2 ? Anim.SWING_B : Anim.SWING_C;
		};
		Anim.play(p, anim, Math.max(6, Math.min(16, interval)), w.ordinal());
		onAction.accept(p, anim);
		Combat.swing(p, w, move, stage);
	}

	/** 気づいていない人形の背後なら、振る代わりに不意打ちを始める。 */
	private static boolean takedown(ServerPlayer p, WeaponState state, Weapon w) {
		if (!Takedown.begin(p, w, now)) return false;
		amaguri.karakuri.outfit.OutfitInit.surface(p);
		// 押したままの指で、終わった後にため攻撃が出ないようにする
		state.cancel();
		onAction.accept(p, Anim.TAKEDOWN);
		return true;
	}

	/** 離したため攻撃を出す。 */
	private static void heavy(ServerPlayer p, WeaponState state, Weapon w) {
		if (w.slot != Weapon.Slot.MELEE) return;
		int interval = MeleeRules.heavyInterval(interval(p, w));
		if (!state.consumeHeavy(now, interval) || Takedown.busy(p) || takedown(p, state, w)) return;
		amaguri.karakuri.outfit.OutfitInit.surface(p);
		Anim.play(p, Anim.HEAVY, Math.max(10, Math.min(20, interval)), w.ordinal());
		onAction.accept(p, Anim.HEAVY);
		Combat.swing(p, w, MeleeRules.Move.HEAVY, 1);
	}

	private static void tick(MinecraftServer server) {
		now++;
		if (!DROPPED.isEmpty()) {
			for (Entity e : DROPPED) e.discard();
			DROPPED.clear();
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive()) continue;
			keep(p);
			Weapon w = held(p);
			Session s = w == null ? SESSIONS.get(p.getUUID()) : session(p);
			if (s == null) continue;
			s.state.hold(w, now);
			if (w != null) {
				int interval = interval(p, w);
				if (s.state.tick(now, exact(p, w))) attack(p, s.state, w, 0, interval);
				heavy(p, s.state, w);
			}
			sync(p, s);
		}
		Combat.tickBells(server, now);
		Arts.tick(server, now);
		Strikes.tick(server, now);
		Takedown.tick(now);
	}

	/** 仕事と飛行船では選んだ3つを1本ずつ、それ以外では0本にそろえる。 */
	private static void keep(ServerPlayer p) {
		if (!allowed(p)) {
			strip(p);
			return;
		}
		EnumSet<Weapon> chosen = EnumSet.noneOf(Weapon.class);
		for (Weapon.Slot slot : Weapon.Slot.values()) chosen.add(Weapon.get(p, slot));
		EnumSet<Weapon> have = sweep(p, chosen);
		if (p.isSpectator()) return;
		Inventory inventory = p.getInventory();
		for (Weapon w : chosen) {
			if (have.contains(w)) continue;
			// なくした分を戻す。他の持ち物は動かさない
			int i = inventory.getItem(w.slot.ordinal()).isEmpty() ? w.slot.ordinal() : inventory.getFreeSlot();
			if (i >= 0) inventory.setItem(i, new ItemStack(item(w)));
		}
	}

	/** keep に無い武器と2本目以降を消し、残った種類を返す。 */
	private static EnumSet<Weapon> sweep(ServerPlayer p, EnumSet<Weapon> keep) {
		EnumSet<Weapon> seen = EnumSet.noneOf(Weapon.class);
		sweep(p.getInventory(), keep, seen);
		sweep(p.inventoryMenu.getCraftSlots(), keep, seen);
		Weapon carried = of(p.containerMenu.getCarried());
		if (carried != null && (!keep.contains(carried) || !seen.add(carried))) p.containerMenu.setCarried(ItemStack.EMPTY);
		return seen;
	}

	private static void sweep(Container container, EnumSet<Weapon> keep, EnumSet<Weapon> seen) {
		for (int i = 0; i < container.getContainerSize(); i++) {
			Weapon w = of(container.getItem(i));
			if (w != null && (!keep.contains(w) || !seen.add(w))) container.setItem(i, ItemStack.EMPTY);
		}
	}

	/** 変わった時だけ本人へ送る。 */
	private static void sync(ServerPlayer p, Session s) {
		Weapon w = s.state.held();
		boolean reloading = w != null && s.state.reloadLeft(now) > 0;
		if (reloading && !s.reloading) {
			Anim.play(p, Anim.RELOAD, GunRules.reload(w, Loadout.stat(p, Stat.RELOAD)), w.ordinal());
			onAction.accept(p, Anim.RELOAD);
		}
		s.reloading = reloading;
		AmmoPayload next = w == null ? new AmmoPayload(-1, 0, 0, 0)
			: new AmmoPayload(w.ordinal(), s.state.ammo(), s.state.reloadLeft(now), s.state.chargePercent(now));
		if (next.equals(s.sent) || !ServerPlayNetworking.canSend(p, AmmoPayload.TYPE)) return;
		s.sent = next;
		ServerPlayNetworking.send(p, next);
	}
}
