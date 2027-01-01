package amaguri.karakuri.outfit;

import amaguri.karakuri.Realms;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.net.OutfitPayload;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 担当: outfit の入口。下の public static は move と guard が使う（サーバースレッド専用）。 */
public final class OutfitInit {
	private OutfitInit() {}

	public static void init() {
		StageHand.init();
		Marks.init();
		Craft.init();
		PayloadTypeRegistry.clientboundPlay().register(TrickPayload.TYPE, TrickPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OutfitPayload.TYPE, (payload, context) -> {
			int i = payload.outfit();
			if (i >= 0 && i < Outfit.values().length) change(context.player(), Outfit.byIndex(i));
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
			LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("karakuri_outfit");
			for (Outfit outfit : Outfit.values()) {
				for (String name : new String[] {outfit.name().toLowerCase(Locale.ROOT), outfit.jaName}) {
					root.then(Commands.literal(name).executes(ctx ->
						change(ctx.getSource().getPlayerOrException(), outfit) ? 1 : 0));
				}
			}
			dispatcher.register(root);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Effects.tick(server);
			Marks.flush(server);
			if (server.getTickCount() % 100 == 0) Marks.prune();
			Clockmaker.record(server);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) clear(p.getUUID());
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> clear(player.getUUID()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> clear(id));
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Display && entity.entityTags().contains(Effects.TAG) && !Effects.LIVE.contains(entity.getUUID())) {
				Effects.ORPHANS.add(entity);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			Effects.clearAll();
			Clockmaker.forgetAll();
			Marks.forgetAll();
		});
	}

	/** 続いている道具の効果を全部やめる。 */
	public static void tidy(ServerPlayer player) {
		clear(player.getUUID());
		MoveInit.clearTools(player.getUUID());
	}

	private static void clear(UUID id) {
		Effects.clear(id);
		Clockmaker.forget(id);
	}

	private static boolean change(ServerPlayer player, Outfit outfit) {
		if (!player.isAlive() || player.isSpectator()) return false;
		if (Realms.mission(player.level())) {
			player.sendOverlayMessage(Component.literal("屋敷の中では乗り換えられない"));
			return false;
		}
		if (Outfit.get(player) == outfit) return true;
		clear(player.getUUID());
		MoveInit.clearTools(player.getUUID());
		player.setAttached(Outfit.TYPE, outfit.ordinal());
		player.sendOverlayMessage(Component.literal(outfit.jaName + "に乗り換えた"));
		return true;
	}

	/** 見習い以外の道具を使う。不発なら false（力を取らない）。 */
	public static boolean use(ServerPlayer player, Outfit outfit, int skill) {
		return switch (outfit) {
			case FIREWORK -> Firework.use(player, skill);
			case CARPENTER -> Carpenter.use(player, skill);
			case SHADOW -> Shadow.use(player, skill);
			case CLOCKMAKER -> Clockmaker.use(player, skill);
			case CANDY -> Candy.use(player, skill);
			case KITE -> Kite.use(player, skill);
			case LION -> Lion.use(player, skill);
			case INK -> Ink.use(player, skill);
			case STAGE -> StageHand.use(player, skill);
			case NOVICE -> false;
		};
	}

	/** 墨に潜っているか（姿も足音も消える）。 */
	public static boolean submerged(ServerPlayer player) {
		return Ink.submerged(player.getUUID());
	}

	/** 攻撃を出した。墨から浮き上がる。 */
	public static void surface(ServerPlayer player) {
		Ink.surface(player.getUUID());
	}

	/** 墨で目をふさがれているか。 */
	public static boolean blinded(Entity guard) {
		return Ink.blinded(guard);
	}

	/** 凧に乗っていれば降りる（力が足りなくても降りられる）。 */
	public static boolean dismount(ServerPlayer player) {
		return Kite.dismount(player);
	}

	/** 墨潜りから浮き上がる。潜っていないか、切れかけなら false。 */
	public static boolean rise(ServerPlayer player) {
		return Ink.rise(player);
	}

	/** 夜のとばりか墨潜りで見えないか。 */
	public static boolean hidden(ServerPlayer player) {
		if (submerged(player) || Effects.has(Shadow.Slip.class, player.getUUID())) return true;
		for (Shadow.Veil v : Effects.all(Shadow.Veil.class)) {
			if (v.hidden.contains(player.getUUID()) && v.dim.equals(player.level().dimension())) return true;
		}
		return false;
	}

	/** 攻撃したので姿を現す。 */
	public static void reveal(ServerPlayer player) {
		Effects.drop(Shadow.Slip.class, player.getUUID());
		for (Shadow.Veil v : Effects.all(Shadow.Veil.class)) {
			if (v.hidden.contains(player.getUUID())) Shadow.AMBUSH.put(player.getUUID(), player.level().getGameTime());
			v.show(player.getUUID());
		}
	}

	/** とばりの闇から出た、その一撃だけの倍率。reveal の直後に使う。 */
	public static float ambush(ServerPlayer player) {
		Long at = Shadow.AMBUSH.get(player.getUUID());
		return at != null && at == player.level().getGameTime() ? SkillMath.AMBUSH : 1;
	}

	/** at のまわりの、見える人形の目をふさぐ。 */
	public static void dazzle(ServerPlayer player, Vec3 at, double radius, int ticks) {
		for (GuardEntity g : Targets.around(player.level(), at, radius)) {
			if (Trick.fair(g) && Effects.visible(player.level(), at, Targets.center(g), player)) Ink.blind(player, g, ticks);
		}
	}

	/** at のまわりの人形を少しの間だけ完全に止める（親方は除く）。 */
	public static void halt(ServerPlayer player, Vec3 at, double radius, int ticks) {
		for (GuardEntity g : Targets.around(player.level(), at, radius)) if (Trick.fair(g) && !g.isBoss()) Halt.on(player, g, ticks);
	}

	/** 時の淀みの中にいる印。 */
	public static void stagnate(net.minecraft.server.level.ServerLevel level, Vec3 at, double radius) {
		for (GuardEntity g : Targets.around(level, at, radius)) if (g.position().distanceToSqr(at) <= radius * radius) Marks.put(g, Mark.TIME, 1, 16, null);
	}

	/** 組み屏風が視線をさえぎるか。 */
	public static boolean sightBlocked(Level level, Vec3 from, Vec3 to) {
		for (Carpenter.Screen s : Effects.all(Carpenter.Screen.class)) {
			if (s.dim.equals(level.dimension()) && s.wall.blocksSight(from, to)) return true;
		}
		return false;
	}

	/** 影ぬいで止まっているか。 */
	public static boolean bound(Entity guard) {
		if (Craft.held(guard)) return true;
		for (Shadow.Bind b : Effects.all(Shadow.Bind.class)) if (b.guard == guard) return true;
		for (Halt h : Effects.all(Halt.class)) if (h.guard == guard) return true;
		return false;
	}

	/** 人形の移動量を、影ぬいと屏風の分だけ削る。 */
	public static Vec3 restrict(GuardEntity guard, Vec3 delta) {
		// けんか凧に振り回されている間は、糸の引くとおりに動く
		if (Kite.TOWED.containsKey(guard)) return delta;
		if (bound(guard)) return new Vec3(0, Math.min(0, delta.y), 0);
		Vec3 from = guard.position();
		for (Carpenter.Screen s : Effects.all(Carpenter.Screen.class)) {
			if (!s.dim.equals(guard.level().dimension())) continue;
			if (s.wall.blocksMove(from, from.add(delta), guard.getBbWidth() / 2, guard.getBbHeight())) {
				s.bumped(guard);
				delta = s.wall.alongX() ? new Vec3(delta.x, delta.y, 0) : new Vec3(0, delta.y, delta.z);
			}
		}
		return delta;
	}

	/** 人形が受けるダメージ（ゆるみネジ）。 */
	public static float guardDamage(Entity guard, float amount) {
		boolean boss = guard instanceof GuardEntity g && g.isBoss();
		amount *= Craft.frailty(guard);
		amount *= (float) MoveInit.slowFrailty(guard, boss);
		// 威力の歯車で付くおまけの脆さ（影ぬい・透かし絵・塗りつぶし）
		for (Shadow.Bind b : Effects.all(Shadow.Bind.class)) if (b.guard == guard) amount *= (float) SkillMath.bindFrail(b.tune, boss);
		for (Shadow.Seen s : Effects.all(Shadow.Seen.class)) if (s.guards.contains(guard)) amount *= (float) SkillMath.seeFrail(s.tune, boss);
		amount *= Ink.frailty(guard, boss);
		for (Clockmaker.Rust r : Effects.all(Clockmaker.Rust.class)) {
			if (r.guard == guard) return (float) (amount * (1 + SkillMath.rustRate(r.tune, r.stacks, boss)));
		}
		return amount;
	}

	/** 歯車と守りの技を全部重ねても、元の傷のこの割合は必ず受ける。 */
	public static final float WARD_FLOOR = 0.2f;

	/** 威力の歯車で付く小さな弾け。誰の仕業かは悟られない。amount が0なら何も起きない。 */
	public static void pop(ServerPlayer player, Vec3 at, double radius, float amount) {
		if (amount <= 0) return;
		var level = player.level();
		Trick.show(level, TrickPayload.ECHO, player.getId(), 16, at, player.getYRot(), radius, 1);
		Effects.sound(level, at, net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f, 1.4f);
		for (GuardEntity g : Targets.around(level, at, radius)) if (Trick.fair(g)) Trick.sly(level, player, g, g.isBoss() ? amount / 2 : amount);
	}

	/** 影渡りの後の、足音のしない間か。 */
	public static boolean hushed(ServerPlayer player) {
		return Effects.has(Shadow.Hush.class, player.getUUID());
	}

	/** 怪盗が人形から受けるダメージ（歯車・大黒柱・連獅子・煙・とばり）。 */
	public static float thiefDamage(ServerPlayer player, float amount) {
		float least = amount * WARD_FLOOR;
		amount *= (float) Loadout.stat(player, Stat.DAMAGE_TAKEN) * Lion.ward(player) * (float) MoveInit.smokeWard(player);
		for (Shadow.Veil v : Effects.all(Shadow.Veil.class)) if (v.hidden.contains(player.getUUID())) amount *= (float) SkillMath.veiled(v.tune);
		double pillar = 1;
		for (Carpenter.Pillar p : Effects.all(Carpenter.Pillar.class)) {
			if (p.dim.equals(player.level().dimension()) && OutfitMath.onFloor(p.center, player.position(), p.radius)) pillar = Math.min(pillar, SkillMath.pillarWard(p.tune));
		}
		return Math.max(least, (float) (amount * pillar));
	}
}
