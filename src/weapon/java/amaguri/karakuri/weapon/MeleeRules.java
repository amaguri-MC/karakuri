package amaguri.karakuri.weapon;

import net.minecraft.world.phys.Vec3;

/** 連撃・空中・滑り・ためと、会心・部位・吸い付き・銃口の純粋関数。 */
final class MeleeRules {
	enum Move { COMBO, HEAVY, AIR, SLIDE }

	/** ため攻撃になる長押し（0.6秒）。 */
	static final int HEAVY_HOLD = 12;
	static final double CRIT_CHANCE = 0.15;
	static final float CRIT_POWER = 2f;
	static final float HEAD_POWER = 1.5f;
	/** 足元から身長のこの割合より上は頭。 */
	static final double HEAD_LINE = 0.68;
	static final double MAX_LUNGE = 2;

	private MeleeRules() {}

	/** 長押しを離した攻撃はため、他は滑り・空中・連撃の順で決まる。 */
	static Move pick(boolean charged, boolean sliding, boolean airborne) {
		if (charged) return Move.HEAVY;
		if (sliding) return Move.SLIDE;
		return airborne ? Move.AIR : Move.COMBO;
	}

	/** 落下しながらか。上昇中や水の中は含まない。 */
	static boolean falling(boolean onGround, double vy, boolean inWater) {
		return !onGround && !inWater && vy < -0.1;
	}

	static boolean heavy(long heldTicks) {
		return heldTicks >= HEAVY_HOLD;
	}

	/** 威力の倍率。stage は連撃の段（1〜3）。 */
	static float power(Move m, int stage) {
		return switch (m) {
			case HEAVY -> 2f;
			case AIR -> 1.3f;
			case SLIDE -> 1.25f;
			case COMBO -> stage >= 3 ? 1.5f : stage == 2 ? 1.1f : 1f;
		};
	}

	static double arc(double base, Move m) {
		return switch (m) {
			case HEAVY -> Math.min(360, base + 60);
			case AIR -> 360;
			case SLIDE -> Math.max(base, 140);
			case COMBO -> base;
		};
	}

	static double range(double base, Move m) {
		return switch (m) {
			case HEAVY -> base + 0.8;
			case AIR -> base + 0.6;
			case SLIDE -> base + 0.5;
			case COMBO -> base;
		};
	}

	static int heavyInterval(int interval) {
		return Math.round(interval * 1.4f);
	}

	/** 吸い付く距離。間合いの6割まで寄せる。2ブロックを超える相手には寄らない分だけ届かない。 */
	static double lunge(double flat, double range) {
		return Math.max(0, Math.min(MAX_LUNGE, flat - range * 0.6));
	}

	static float damage(float base, boolean crit, boolean head) {
		return damage(base, crit, head, CRIT_POWER);
	}

	/** power は会心の時の倍率（歯車込み）。 */
	static float damage(float base, boolean crit, boolean head, float power) {
		return base * (crit ? power : 1) * (head ? HEAD_POWER : 1);
	}

	static boolean headshot(double hitY, double footY, double height) {
		return hitY >= footY + height * HEAD_LINE;
	}

	/** 体の右前にある銃口。yaw は Minecraft と同じ（0 が +Z）。 */
	static Vec3 muzzle(Vec3 feet, double eyeHeight, double yawDeg) {
		double r = Math.toRadians(yawDeg);
		double fx = -Math.sin(r), fz = Math.cos(r);
		return feet.add(fx * 0.45 - fz * 0.35, eyeHeight - 0.35, fz * 0.45 + fx * 0.35);
	}

	/** 向きの水平の角度（度）。真上・真下なら fallback。 */
	static float yawOf(Vec3 dir, float fallback) {
		return dir.x * dir.x + dir.z * dir.z < 1.0e-4 ? fallback : (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
	}
}
