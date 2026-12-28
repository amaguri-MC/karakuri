package amaguri.karakuri.outfit;

import amaguri.karakuri.Realms;
import amaguri.karakuri.Outfit;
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
		});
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

	/** 夜のとばりか墨潜りで見えないか。 */
	public static boolean hidden(ServerPlayer player) {
		if (submerged(player)) return true;
		for (Shadow.Veil v : Effects.all(Shadow.Veil.class)) {
			if (v.hidden.contains(player.getUUID()) && v.dim.equals(player.level().dimension())) return true;
		}
		return false;
	}

	/** 攻撃したので姿を現す。 */
	public static void reveal(ServerPlayer player) {
		for (Shadow.Veil v : Effects.all(Shadow.Veil.class)) v.show(player.getUUID());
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
		amount *= Craft.frailty(guard);
		for (Clockmaker.Rust r : Effects.all(Clockmaker.Rust.class)) {
			if (r.guard == guard) return OutfitMath.rusted(amount, r.stacks);
		}
		return amount;
	}

	/** 怪盗が人形から受けるダメージ（大黒柱）。 */
	public static float thiefDamage(ServerPlayer player, float amount) {
		amount *= Lion.ward(player);
		boolean inside = false;
		for (Carpenter.Pillar p : Effects.all(Carpenter.Pillar.class)) {
			if (p.dim.equals(player.level().dimension()) && OutfitMath.onFloor(p.center, player.position(), 6)) inside = true;
		}
		return OutfitMath.sheltered(amount, inside);
	}
}
