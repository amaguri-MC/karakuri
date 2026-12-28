package amaguri.karakuri.training;

import amaguri.karakuri.Aim;
import amaguri.karakuri.Anim;
import amaguri.karakuri.GuardKind;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardLogic;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.hack.HackInit;
import amaguri.karakuri.hideout.HideoutInit;
import amaguri.karakuri.mission.MissionInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.net.LessonPayload;
import amaguri.karakuri.net.OpenBoardPayload;
import amaguri.karakuri.net.TrainingPayload;
import amaguri.karakuri.weapon.WeaponInit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 担当: training の入口。稽古場の進行。サーバースレッド専用。 */
public final class TrainingInit {
	public static final ResourceKey<Level> TRAINING = ResourceKey.create(Registries.DIMENSION, Karakuri.id("training"));
	/** OpenBoardPayload の「稽古場へ行く？」の画面番号。 */
	public static final int ASK_SCREEN = 4;

	/** asked=初回の誘いを出した、done=ごほうびを渡した。 */
	public record Log(boolean asked, boolean done) {
		public static final Codec<Log> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.fieldOf("asked").forGetter(Log::asked),
			Codec.BOOL.fieldOf("done").forGetter(Log::done)
		).apply(i, Log::new));
	}

	private static final AttachmentType<Log> LOG = AttachmentRegistry.<Log>builder()
		.persistent(Log.CODEC)
		.copyOnDeath()
		.buildAndRegister(Karakuri.id("training"));

	private static final String TAG = "karakuri_training";
	private static final String DUMMY_TAG = "karakuri_training_dummy";
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final long BUDGET_NANOS = 10_000_000L;
	private static final int HUD_DELAY = 30;

	private static final class Session {
		final UUID id;
		final int slot;
		/** 建築中だけ非 null。 */
		CourseBuilder builder;
		CoursePlan.Lesson lesson = CoursePlan.Lesson.RUN;
		int progress;
		int sprinted;
		float ventLeft;
		final List<Entity> dolls = new ArrayList<>();
		/** 当たったので次の tick で消す的。 */
		final List<Entity> fallen = new ArrayList<>();
		/** 開いている途中の幕（下の段から消す）。 */
		final List<CoursePlan.Spot> opening = new ArrayList<>();
		/** この時刻に札を送り直す（0=なし）。 */
		long hudAt;
		/** ため攻撃が当たるのを少し待つ。 */
		long completeAt;
		/** 出口の後、船へ戻る時刻。 */
		long leaveAt;

		Session(UUID id, int slot) {
			this.id = id;
			this.slot = slot;
		}

		int originX() {
			return slot * CourseBuilder.SPACING;
		}
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	/** 船に居る tick 数（初回の誘い用）。 */
	private static final Map<UUID, Integer> ABOARD = new HashMap<>();
	private static final Set<Entity> LIVE = new HashSet<>();
	private static final List<Entity> ORPHANS = new ArrayList<>();
	private static boolean spawning;
	private static long now;

	private TrainingInit() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(TrainingPayload.TYPE, (payload, context) -> {
			switch (payload.action()) {
				case 0 -> start(context.player());
				case 1 -> quit(context.player());
				case 2 -> skip(context.player());
				default -> {}
			}
		});
		WeaponInit.onAction = TrainingInit::onWeapon;
		MoveInit.onAbility = TrainingInit::onAbility;
		ServerTickEvents.END_SERVER_TICK.register(TrainingInit::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> {
				end(server, id);
				ABOARD.remove(id);
			});
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			SESSIONS.clear();
			ABOARD.clear();
			LIVE.clear();
			ORPHANS.clear();
			// 異常終了で残った読み込み指定を外す
			ServerLevel level = server.getLevel(TRAINING);
			if (level == null) return;
			for (long c : level.getForceLoadedChunks().toLongArray()) level.setChunkForced((int) c, (int) (c >> 32), false);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (UUID id : List.copyOf(SESSIONS.keySet())) end(server, id);
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(TAG) && !spawning && !LIVE.contains(entity)) ORPHANS.add(entity);
		});

		// 稽古では倒れない。落下は無し、人形の一撃は半分
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer p) || !Realms.training(p.level())) return true;
			if (!source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && amount > 0 && amount < 1000) {
				p.setHealth(Math.max(1f, p.getHealth() - amount * 0.5f));
				p.level().broadcastDamageEvent(p, source);
				sound(p, SoundEvents.PLAYER_HURT, 0.6f, 1f);
			}
			return false;
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				if (!Realms.training(p.level())) return true;
				p.setHealth(p.getMaxHealth());
				return false;
			}
			if (!entity.entityTags().contains(DUMMY_TAG)) return true;
			// 練習人形は体力1で止まる
			entity.setHealth(1f);
			onDummyHit(entity, source);
			return false;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity.entityTags().contains(DUMMY_TAG)) onDummyHit(entity, source);
		});

		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !Realms.training(level));
		UseBlockCallback.EVENT.register(TrainingInit::onUseBlock);
	}

	// ---- 出入り ----

	private static void start(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || SESSIONS.containsKey(p.getUUID())) return;
		if (MissionInit.joined(p) || Realms.mission(p.level())) {
			p.sendSystemMessage(Component.literal("仕事の最中は稽古場へ行けない"));
			return;
		}
		MinecraftServer server = p.level().getServer();
		ServerLevel level = server.getLevel(TRAINING);
		if (level == null) {
			p.sendSystemMessage(Component.literal("稽古場の次元が見つからない"));
			return;
		}
		// 持ち物は船と同じ預かりを使う
		if (!(HideoutInit.isStashed(p) && Realms.ship(p.level())) && !HideoutInit.enter(p)) return;
		// 自分で来た人にはもう誘いを出さない
		if (p.getAttached(LOG) == null) p.setAttached(LOG, new Log(true, false));
		int slot = 0;
		while (taken(slot)) slot++;
		Session s = new Session(p.getUUID(), slot);
		s.builder = new CourseBuilder(slot);
		SESSIONS.put(s.id, s);
		p.sendOverlayMessage(Component.literal("稽古場を準備中…"));
	}

	/** 稽古中か、稽古場の準備中。 */
	public static boolean busy(ServerPlayer p) {
		return SESSIONS.containsKey(p.getUUID());
	}

	private static boolean taken(int slot) {
		for (Session s : SESSIONS.values()) if (s.slot == slot) return true;
		return false;
	}

	/** 建て終わったので舞台へ。 */
	private static void arrive(ServerLevel level, ServerPlayer p, Session s) {
		s.builder = null;
		p.stopRiding();
		if (!teleport(level, p, s, CoursePlan.Lesson.RUN)) {
			end(level.getServer(), s.id);
			return;
		}
		p.setGameMode(GameType.ADVENTURE);
		p.removeAllEffects();
		p.clearFire();
		p.getFoodData().setFoodLevel(20);
		WeaponInit.equip(p);
		begin(level, p, s, CoursePlan.Lesson.RUN);
		sendLesson(p, s);
	}

	private static boolean teleport(ServerLevel level, ServerPlayer p, Session s, CoursePlan.Lesson lesson) {
		CoursePlan.Section sec = CoursePlan.section(lesson);
		boolean ok = p.teleportTo(level, s.originX() + 0.5, CourseBuilder.BASE_Y + sec.f0() + 1, sec.startZ(), Set.of(), 0f, 5f, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		return ok;
	}

	private static void quit(ServerPlayer p) {
		if (!p.isAlive()) return;
		boolean had = SESSIONS.containsKey(p.getUUID());
		if (had) end(p.level().getServer(), p.getUUID());
		if (Realms.training(p.level()) && HideoutInit.isStashed(p)) HideoutInit.toShip(p);
	}

	private static void end(MinecraftServer server, UUID id) {
		Session s = SESSIONS.remove(id);
		if (s == null) return;
		clearDolls(s);
		ServerLevel level = server.getLevel(TRAINING);
		if (level != null) CourseBuilder.force(level, s.slot, false);
		ServerPlayer p = server.getPlayerList().getPlayer(id);
		if (p != null && ServerPlayNetworking.canSend(p, LessonPayload.TYPE))
			ServerPlayNetworking.send(p, new LessonPayload(-1, 0, "", "", "", 0, 0));
	}

	// ---- 課題 ----

	private static void clearDolls(Session s) {
		for (Entity e : s.dolls) {
			LIVE.remove(e);
			e.discard();
		}
		s.dolls.clear();
		s.fallen.clear();
	}

	/** 区画の頭の状態にする（やり直しでも同じ）。 */
	private static void begin(ServerLevel level, ServerPlayer p, Session s, CoursePlan.Lesson lesson) {
		s.lesson = lesson;
		s.progress = 0;
		s.sprinted = 0;
		s.completeAt = 0;
		s.ventLeft = amaguri.karakuri.mission.Vents.DURABILITY;
		clearDolls(s);
		List<CoursePlan.Spot> reset = switch (lesson) {
			case SHOOT -> CoursePlan.fence();
			case VENT -> CoursePlan.vent();
			case CRATE -> CoursePlan.crates();
			default -> List.of();
		};
		for (CoursePlan.Spot c : reset)
			level.setBlock(pos(s, c), CourseBuilder.state(CoursePlan.get(c.x(), c.y(), c.z())), FLAGS);
		for (CoursePlan.Spot d : CoursePlan.dolls(lesson)) spawn(level, s, d, lesson);
		if (lesson == CoursePlan.Lesson.SKILL || lesson == CoursePlan.Lesson.FIGHT) MoveInit.addEnergy(p, 100);
		if (lesson == CoursePlan.Lesson.CRATE) {
			// 玉を拾えるように、体力とからくり力を減らしておく
			p.setHealth(p.getMaxHealth() * 0.4f);
			MoveInit.addEnergy(p, 30 - MoveInit.energy(p));
		} else if (lesson != CoursePlan.Lesson.VENT) {
			// 箱の直後は満タンに戻さない（飛んでいる玉を拾えるように）
			p.setHealth(p.getMaxHealth());
		}
	}

	private static void spawn(ServerLevel level, Session s, CoursePlan.Spot at, CoursePlan.Lesson lesson) {
		Vec3 pos = new Vec3(s.originX() + at.x() + 0.5, CourseBuilder.BASE_Y + at.y(), at.z() + 0.5);
		boolean fight = lesson == CoursePlan.Lesson.FIGHT;
		GuardKind kind = lesson == CoursePlan.Lesson.HEAVY ? GuardKind.SHIELD
			: fight && s.dolls.size() < 2 ? GuardKind.SWEEPER : GuardKind.SENTRY;
		spawning = true;
		var g = Guards.spawn(level, pos, kind, List.of());
		spawning = false;
		// 背後の課題だけ向こう向き。ほかは入口を向く
		float yaw = lesson == CoursePlan.Lesson.BACKSTAB ? 0f : 180f;
		g.setYRot(yaw);
		g.setYHeadRot(yaw);
		g.setYBodyRot(yaw);
		g.setFace(yaw);
		g.addTag(TAG);
		if (!fight) {
			g.setNoAi(true);
			g.addTag(DUMMY_TAG);
		}
		LIVE.add(g);
		s.dolls.add(g);
	}

	private static BlockPos pos(Session s, CoursePlan.Spot c) {
		return new BlockPos(s.originX() + c.x(), CourseBuilder.BASE_Y + c.y(), c.z());
	}

	private static void sendLesson(ServerPlayer p, Session s) {
		if (!ServerPlayNetworking.canSend(p, LessonPayload.TYPE)) return;
		CoursePlan.Lesson l = s.lesson;
		ServerPlayNetworking.send(p, new LessonPayload(l.ordinal(), CoursePlan.Lesson.values().length, l.title, l.text, l.keys, s.progress, l.need));
	}

	private static void progress(ServerPlayer p, Session s, int value) {
		if (value == s.progress) return;
		s.progress = value;
		if (value >= s.lesson.need) complete(p, s);
		else {
			sound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1f + 0.15f * value);
			sendLesson(p, s);
		}
	}

	/** 判子を押して幕を上げ、次の区画を用意する。 */
	private static void complete(ServerPlayer p, Session s) {
		ServerLevel level = p.level();
		CoursePlan.Lesson done = s.lesson;
		s.progress = done.need;
		sendLesson(p, s);
		sound(p, SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1.2f);
		if (done == CoursePlan.Lesson.SHOOT)
			for (CoursePlan.Spot c : CoursePlan.fence()) level.setBlock(pos(s, c), Blocks.AIR.defaultBlockState(), FLAGS);
		if (done == CoursePlan.Lesson.EXIT) {
			finish(p, s);
			return;
		}
		// 前の幕がまだ途中なら一気に開ける
		for (CoursePlan.Spot c : s.opening) level.setBlock(pos(s, c), Blocks.AIR.defaultBlockState(), FLAGS);
		s.opening.clear();
		s.opening.addAll(CoursePlan.curtain(done));
		begin(level, p, s, CoursePlan.Lesson.values()[done.ordinal() + 1]);
		s.hudAt = now + HUD_DELAY;
	}

	private static void finish(ServerPlayer p, Session s) {
		if (s.leaveAt != 0) return;
		s.leaveAt = now + 60;
		Log log = p.getAttached(LOG);
		if (log == null || !log.done()) {
			p.setAttached(LOG, new Log(true, true));
			KEvents.drops.addOil(p, 60);
			KEvents.drops.giveRandom(p);
			KEvents.drops.giveRandom(p);
			p.sendSystemMessage(Component.literal("稽古のごほうび: 油60と歯車2個"));
		}
		p.sendOverlayMessage(Component.literal("稽古おわり！ 飛行船へ戻る"));
		sound(p, SoundEvents.PLAYER_LEVELUP, 1f, 1f);
	}

	private static void skip(ServerPlayer p) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null || s.builder != null || s.leaveAt != 0 || !Realms.training(p.level())) return;
		complete(p, s);
		if (s.leaveAt != 0) return;
		teleport(p.level(), p, s, s.lesson);
		s.hudAt = now + 1;
	}

	private static void retry(ServerPlayer p, Session s) {
		teleport(p.level(), p, s, s.lesson);
		begin(p.level(), p, s, s.lesson);
		sendLesson(p, s);
		p.sendOverlayMessage(Component.literal("区画の頭からもう一度"));
		sound(p, SoundEvents.WOOL_PLACE, 1f, 0.8f);
	}

	// ---- できごと ----

	private static Session active(ServerPlayer p) {
		Session s = SESSIONS.get(p.getUUID());
		return s != null && s.builder == null && s.leaveAt == 0 && Realms.training(p.level()) ? s : null;
	}

	private static void onDummyHit(Entity doll, DamageSource source) {
		if (!(source.getEntity() instanceof ServerPlayer p)) return;
		Session s = active(p);
		if (s == null || !s.dolls.contains(doll)) return;
		boolean melee = source.getDirectEntity() == p;
		if (s.lesson == CoursePlan.Lesson.SHOOT && !melee && !s.fallen.contains(doll)) {
			s.fallen.add(doll);
		} else if (s.lesson == CoursePlan.Lesson.BACKSTAB && melee && doll instanceof net.minecraft.world.entity.LivingEntity l
			&& GuardLogic.isBehind(l.yBodyRot, p.getX() - doll.getX(), p.getZ() - doll.getZ())) {
			// ダメージ処理の途中なので次の tick で
			s.completeAt = now + 1;
		}
	}

	/** 人形の近くで、そちらを向いているか。 */
	private static boolean facingDoll(ServerPlayer p, Session s) {
		for (Entity d : s.dolls) {
			Vec3 to = d.position().subtract(p.position());
			if (to.horizontalDistance() > 6) continue;
			Vec3 look = Aim.dir(p);
			if (to.horizontalDistance() < 1 || to.x * look.x + to.z * look.z > 0) return true;
		}
		return false;
	}

	private static void onWeapon(ServerPlayer p, Anim anim) {
		Session s = active(p);
		if (s == null) return;
		switch (s.lesson) {
			case RELOAD -> {
				if (anim == Anim.RELOAD) progress(p, s, 1);
			}
			case COMBO -> {
				if (!facingDoll(p, s)) return;
				if (anim == Anim.SWING_A) progress(p, s, 1);
				else if (anim == Anim.SWING_B && s.progress >= 1) progress(p, s, 2);
				else if (anim == Anim.SWING_C && s.progress >= 2) progress(p, s, 3);
			}
			case HEAVY -> {
				if (anim == Anim.HEAVY && facingDoll(p, s)) s.completeAt = now + 8;
			}
			case VENT -> {
				if (anim != Anim.RELOAD) hitVent(p, s);
			}
			default -> {}
		}
	}

	private static void onAbility(ServerPlayer p) {
		Session s = active(p);
		if (s != null && s.lesson == CoursePlan.Lesson.SKILL) s.completeAt = now + 10;
	}

	/** 換気扇は仕事中の仕組みと別に、ここで照準の先を調べる。 */
	private static void hitVent(ServerPlayer p, Session s) {
		Weapon w = WeaponInit.of(p.getMainHandItem());
		if (w == null) return;
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(Aim.dir(p).scale(w.range + 1)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (hit.getType() == HitResult.Type.MISS) return;
		List<BlockPos> cells = CoursePlan.vent().stream().map(c -> pos(s, c)).toList();
		if (!cells.contains(hit.getBlockPos())) return;
		s.ventLeft -= w.damage;
		level.playSound(null, hit.getBlockPos(), SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.BLOCKS, 0.9f, s.ventLeft > 0 ? 1.3f : 0.7f);
		Vec3 at = hit.getLocation();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.4, 0.4, 0.2, 0.1);
		if (s.ventLeft > 0) return;
		for (BlockPos c : cells) level.setBlock(c, Blocks.AIR.defaultBlockState(), FLAGS);
		level.playSound(null, hit.getBlockPos(), SoundEvents.COPPER_GRATE_BREAK, SoundSource.BLOCKS, 1.4f, 0.7f);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 14, 0.6, 0.6, 0.3, 0.05);
	}

	private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (!Realms.training(level) || player.isSpectator()) return InteractionResult.PASS;
		BlockPos at = hit.getBlockPos();
		BlockState state = level.getBlockState(at);
		if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
			Session s = active(p);
			if (s != null && s.lesson == CoursePlan.Lesson.LOCK && at.equals(pos(s, CoursePlan.console()))) {
				HackInit.start(p, 1, "稽古の錠", (who, ok) -> {
					Session t = active(who);
					if (ok && t != null && t.lesson == CoursePlan.Lesson.LOCK) complete(who, t);
				});
				return InteractionResult.SUCCESS;
			}
		}
		return state.hasBlockEntity() || state.getMenuProvider(level, at) != null ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	// ---- 毎 tick ----

	private static void tick(MinecraftServer server) {
		now++;
		ORPHANS.forEach(Entity::discard);
		ORPHANS.clear();
		ServerLevel level = server.getLevel(TRAINING);
		long deadline = System.nanoTime() + BUDGET_NANOS;
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (!p.isAlive() || p.hasDisconnected()) continue;
			invite(p);
			Session s = SESSIONS.get(p.getUUID());
			if (s == null) {
				rescue(server, p);
				continue;
			}
			if (level == null) continue;
			if (s.builder != null) {
				// 準備中に仕事などで船を離れたら取りやめ
				if (!Realms.ship(p.level())) end(server, s.id);
				else if (System.nanoTime() < deadline && s.builder.step(level, deadline)) arrive(level, p, s);
			} else if (!Realms.training(p.level())) {
				end(server, s.id);
			} else {
				run(level, p, s);
			}
		}
	}

	/** 稽古の記録がないまま稽古場に居る人（切断・再起動の後など）は必ず帰す。 */
	private static void rescue(MinecraftServer server, ServerPlayer p) {
		if (!Realms.training(p.level())) return;
		if (HideoutInit.isStashed(p)) HideoutInit.toShip(p);
		else if (p.gameMode() != GameType.CREATIVE && p.gameMode() != GameType.SPECTATOR) HideoutInit.leave(p);
	}

	/** 飛行船に初めて来た人を1回だけ誘う。 */
	private static void invite(ServerPlayer p) {
		if (!Realms.ship(p.level()) || !HideoutInit.isStashed(p) || SESSIONS.containsKey(p.getUUID())) {
			ABOARD.remove(p.getUUID());
			return;
		}
		if (p.getAttached(LOG) != null || ABOARD.merge(p.getUUID(), 1, Integer::sum) < 40) return;
		if (!ServerPlayNetworking.canSend(p, OpenBoardPayload.TYPE)) return;
		p.setAttached(LOG, new Log(true, false));
		ServerPlayNetworking.send(p, new OpenBoardPayload(ASK_SCREEN));
	}

	private static void run(ServerLevel level, ServerPlayer p, Session s) {
		if (s.leaveAt != 0) {
			if (now >= s.leaveAt && HideoutInit.toShip(p)) end(level.getServer(), s.id);
			return;
		}
		// 幕は下の段から1段ずつ上がる
		if (!s.opening.isEmpty() && now % 2 == 0) {
			int y = s.opening.get(0).y();
			BlockPos last = null;
			while (!s.opening.isEmpty() && s.opening.get(0).y() == y) {
				last = pos(s, s.opening.remove(0));
				level.setBlock(last, Blocks.AIR.defaultBlockState(), FLAGS);
			}
			level.playSound(null, last, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.8f, 0.6f);
		}
		if (s.hudAt != 0 && now >= s.hudAt) {
			s.hudAt = 0;
			sendLesson(p, s);
		}
		if (now % 20 == 0) {
			p.getFoodData().setFoodLevel(20);
			if (p.getHealth() < p.getMaxHealth() && s.lesson != CoursePlan.Lesson.CRATE) p.heal(1f);
			for (Entity e : s.dolls)
				if (e.entityTags().contains(DUMMY_TAG) && e instanceof net.minecraft.world.entity.LivingEntity l) l.setHealth(l.getMaxHealth());
		}

		double x = p.getX() - s.originX(), y = p.getY() - CourseBuilder.BASE_Y, z = p.getZ();
		CoursePlan.Section sec = CoursePlan.section(s.lesson);
		if (y < sec.fallY() || Math.abs(x) > CoursePlan.HALF + 1 || z < -1 || z > CoursePlan.LENGTH) {
			retry(p, s);
			return;
		}
		if (s.completeAt != 0 && now >= s.completeAt) {
			s.completeAt = 0;
			complete(p, s);
			return;
		}
		if (!s.fallen.isEmpty()) {
			for (Entity e : s.fallen) {
				level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.8, e.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
				level.playSound(null, e.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1f, 1f);
				s.dolls.remove(e);
				LIVE.remove(e);
				e.discard();
			}
			s.fallen.clear();
			progress(p, s, s.lesson.need - s.dolls.size());
		}
		switch (s.lesson) {
			case CRATE -> progress(p, s, (int) CoursePlan.crates().stream().filter(c -> level.getBlockState(pos(s, c)).isAir()).count());
			case FIGHT -> {
				int alive = (int) s.dolls.stream().filter(e -> e.isAlive() && e.getY() > CourseBuilder.BASE_Y + sec.fallY() - 4).count();
				progress(p, s, s.lesson.need - alive);
			}
			default -> {}
		}
		// 上で次の区画へ進んだら、床の判定は次の tick から
		if (CoursePlan.section(s.lesson) != sec || !s.lesson.reachGoal()) return;
		if (s.lesson == CoursePlan.Lesson.RUN && p.isSprinting()) s.sprinted++;
		if (z < sec.goalZ() || y < sec.f1() + 0.9 || !p.onGround()) return;
		if (s.lesson == CoursePlan.Lesson.RUN && s.sprinted < 20) {
			if (now % 40 == 0) p.sendOverlayMessage(Component.literal("戻って、ダッシュで駆け抜けよう"));
			return;
		}
		complete(p, s);
	}

	private static void sound(ServerPlayer p, SoundEvent e, float volume, float pitch) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), e, SoundSource.PLAYERS, volume, pitch);
	}
}
