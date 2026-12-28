package amaguri.karakuri.move;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.net.MovePayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 移動技の受付・落下無効・歯車の属性反映。 */
final class MoveServer {
	/** 技ごとの最短間隔（tick）。順番は MovePayload の番号。 */
	private static final int[] COOLDOWN = {10, 10, 5, 2, 2, 0, MoveMath.ROLL_COOLDOWN - 2, 2, 0};

	static final class State {
		final long[] nextMove = new long[COOLDOWN.length];
		long slideUntil;
		long glideUntil;
		long safeUntil;
		boolean gliding;
		/** 着地までに使った回数・滑空時間（クライアントの申告を信用しない）。 */
		int doubles;
		int kicks;
		int glided;
		long dodgeUntil;
		boolean hanging;
		int hung;
		/** 最後に接地していた tick。 */
		long groundAt = -1000;
		float energy = 100f;
		long nextAbility;
		/** 次に大技を使える時刻。 */
		long nextBig;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 自前の tick カウンタ。 */
	static long now;

	private MoveServer() {}

	static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), k -> {
			State s = new State();
			s.energy = Loadout.energyMax(player);
			return s;
		});
	}

	static boolean isSliding(ServerPlayer player) {
		State s = STATES.get(player.getUUID());
		return s != null && now < s.slideUntil;
	}

	static void register() {
		ServerPlayNetworking.registerGlobalReceiver(MovePayload.TYPE, (p, c) -> handle(c.player(), p.move()));
		ServerTickEvents.END_SERVER_TICK.register(MoveServer::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player)) return true;
			State s = STATES.get(player.getUUID());
			// 受け身の出だしは、相手のいる攻撃が当たらない
			if (s != null && now < s.dodgeUntil && source.getEntity() != null) return false;
			if (!source.is(DamageTypeTags.IS_FALL)) return true;
			// 飛行船・仕事・稽古場では落下の傷なし
			if (amaguri.karakuri.Realms.ours(player.level())) return false;
			return s == null || !(now <= s.safeUntil || s.hanging || s.gliding && now <= s.glideUntil);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) clear(player.getUUID());
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			clear(player.getUUID());
			fitHealth(player);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> clear(id));
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			Tools.clearAll();
		});
	}

	private static void clear(UUID id) {
		STATES.remove(id);
		Tools.clear(id);
	}

	private static void handle(ServerPlayer player, int move) {
		if (move < 0 || move >= COOLDOWN.length) return;
		if (!player.isAlive() || player.isSpectator() || amaguri.karakuri.boss.BossInit.busy(player) || player.isPassenger() || player.getAbilities().flying) return;
		State s = state(player);
		if (now < s.nextMove[move]) return;
		if (player.onGround()) s.groundAt = now;
		if ((move <= 1 || move == 6) && now - s.groundAt > 6) return;
		if (move >= 6 && !amaguri.karakuri.Realms.ours(player.level())) return;
		if (move == 7 && s.hung >= MoveMath.HANG_TICKS + 10) return;
		if (move == 2 && s.doubles >= 1 || move == 3 && s.kicks >= MoveMath.MAX_WALL_KICKS) return;
		int glideMax = MoveMath.glideTicks(Loadout.stat(player, Stat.GLIDE_TIME)) + 10;
		if (move == 4 && s.glided >= glideMax) return;
		s.nextMove[move] = now + COOLDOWN[move];
		if (move == 2) s.doubles++;
		if (move == 3) s.kicks++;
		if (move == 8) {
			unhang(player, s);
			return;
		}
		if (move == 5) {
			if (s.gliding) {
				s.gliding = false;
				s.safeUntil = now + 30;
				Anim.play(player, Anim.NONE, 0, 0);
			}
			return;
		}
		s.safeUntil = Math.max(s.safeUntil, now + 30);
		s.slideUntil = 0;
		switch (move) {
			case 0 -> {
				s.slideUntil = now + MoveMath.slideTicks(Loadout.stat(player, Stat.SLIDE_DISTANCE));
				effect(player, 6, SoundEvents.WOOL_STEP, 0.6f, 0.7f);
				Anim.play(player, Anim.SLIDE, (int) (s.slideUntil - now), 0);
			}
			case 1 -> {
				int air = MoveMath.airTicks(MoveMath.bigJumpVelocity(Loadout.stat(player, Stat.JUMP_HEIGHT)));
				s.safeUntil = Math.max(s.safeUntil, now + air + 10);
				effect(player, 14, SoundEvents.BREEZE_JUMP, 0.5f, 1.0f);
				Anim.play(player, Anim.BIG_JUMP, air, 0);
			}
			case 2 -> {
				effect(player, 8, SoundEvents.PHANTOM_FLAP, 0.4f, 1.6f);
				Anim.play(player, Anim.DOUBLE_JUMP, MoveMath.DOUBLE_JUMP_ANIM, 0);
			}
			case 6 -> {
				s.dodgeUntil = now + MoveMath.ROLL_DODGE_TICKS;
				effect(player, 8, SoundEvents.WOOL_STEP, 0.8f, 0.9f);
				Anim.play(player, Anim.ROLL, MoveMath.ROLL_TICKS, 0);
			}
			case 7 -> {
				s.hanging = true;
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE, SoundSource.PLAYERS, 0.5f, 1.5f);
				Anim.play(player, Anim.HANG, MoveMath.HANG_TICKS + 10 - s.hung, 0);
			}
			case 3 -> {
				effect(player, 8, SoundEvents.WOOL_STEP, 0.8f, 1.4f);
				Anim.play(player, Anim.WALL_KICK, MoveMath.WALL_KICK_ANIM, 0);
			}
			default -> {
				s.gliding = true;
				s.glideUntil = now + glideMax - s.glided;
				effect(player, 4, SoundEvents.PHANTOM_FLAP, 0.3f, 1.2f);
				Anim.play(player, Anim.GLIDE, (int) (s.glideUntil - now), 0);
			}
		}
	}

	private static void unhang(ServerPlayer player, State s) {
		if (!s.hanging) return;
		s.hanging = false;
		s.safeUntil = now + 30;
		Anim.play(player, Anim.NONE, 0, 0);
	}

	private static void effect(ServerPlayer player, int count, SoundEvent sound, float volume, float pitch) {
		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), count, 0.3, 0.1, 0.3, 0.02);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	private static void tick(MinecraftServer server) {
		now++;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			State s = state(player);
			if (player.onGround()) s.groundAt = now;
			if (player.onGround() || player.isInWater() || player.onClimbable()) {
				s.doubles = 0;
				s.kicks = 0;
				s.glided = 0;
				unhang(player, s);
				s.hung = 0;
			}
			if (s.hanging) {
				if (++s.hung > MoveMath.HANG_TICKS + 10) unhang(player, s);
				else player.resetFallDistance();
			}
			if (s.gliding) {
				s.glided++;
				if (now > s.glideUntil) {
					s.gliding = false;
					s.safeUntil = now + 30;
					Anim.play(player, Anim.NONE, 0, 0);
				} else {
					player.resetFallDistance();
				}
			}
			Tools.regen(player, s);
			// 空腹なし（いつでも走れる）
			if (now % 20 == 0 && amaguri.karakuri.Realms.ours(player.level())) player.getFoodData().setFoodLevel(20);
			if (now % 10 == 0) {
				apply(player, Attributes.MOVEMENT_SPEED, "gear_move_speed", Loadout.stat(player, Stat.MOVE_SPEED));
				apply(player, Attributes.ATTACK_SPEED, "gear_melee_speed", Loadout.stat(player, Stat.MELEE_SPEED));
				apply(player, Attributes.ATTACK_DAMAGE, "gear_melee_damage", Loadout.stat(player, Stat.MELEE_DAMAGE));
				fitHealth(player);
			}
		}
		Tools.tick(server);
	}

	/** 体力の上限は、この MOD の次元の中だけで変える。中で変わった時は、減り具合の割合を保つ（付け替えで回復も損もしない）。 */
	private static void fitHealth(ServerPlayer player) {
		AttributeInstance a = player.getAttribute(Attributes.MAX_HEALTH);
		if (a == null || !player.isAlive()) return;
		double mult = amaguri.karakuri.Realms.ours(player.level()) ? Loadout.stat(player, Stat.HEALTH) : 1;
		AttributeModifier now = a.getModifier(Karakuri.id("gear_health"));
		if (Math.abs((now == null ? 1 : 1 + now.amount()) - mult) < 1.0e-6) return;
		float part = player.getHealth() / Math.max(1, player.getMaxHealth());
		apply(player, Attributes.MAX_HEALTH, "gear_health", mult);
		player.setHealth(Math.max(1, Math.min(1, part) * player.getMaxHealth()));
	}

	private static void apply(ServerPlayer player, Holder<Attribute> attribute, String name, double mult) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) return;
		if (Math.abs(mult - 1) < 1.0e-6) {
			instance.removeModifier(Karakuri.id(name));
		} else {
			instance.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id(name), mult - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
