package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardLogic;
import net.minecraft.world.phys.Vec3;

/** 扇形・減衰・ため・広がりの純粋関数。 */
final class WeaponMath {
	static final int FULL_CHARGE = 20;
	static final double BLAST_RADIUS = 3.5;
	static final double BELL_RADIUS = 3;
	static final double CHAIN_RADIUS = 8;
	static final int CHAIN_TARGETS = 3;
	static final int PELLETS = 8;
	private static final double SPREAD_DEGREES = 7;

	private WeaponMath() {}

	/** 近接の扇の開き（度）。 */
	static double arc(Weapon w) {
		return switch (w) {
			case TACHIKIRI -> 120;
			case FURIKO -> 360;
			case KAZEKIRI -> 100;
			default -> 90;
		};
	}

	static boolean inArc(double yawDeg, double dx, double dz, double arc) {
		return arc >= 360 || GuardLogic.angleFromForward(yawDeg, dx, dz) <= arc / 2 + 1.0e-6;
	}

	/** 着弾点からの距離に応じた威力の割合。中心1.0、端0.4、外は0。 */
	static double falloff(double dist) {
		return dist > BLAST_RADIUS ? 0 : 1 - 0.6 * Math.max(0, dist) / BLAST_RADIUS;
	}

	/** ためた tick から威力の割合 0〜1。 */
	static double charge(long ticks) {
		return Math.max(0, Math.min(FULL_CHARGE, ticks)) / (double) FULL_CHARGE;
	}

	static int meleeInterval(int interval, double speed) {
		return Math.max(2, (int) Math.round(interval / Math.max(0.1, speed)));
	}

	/** 傘を構えている時、正面（左右60度）からの被害は半分。 */
	static float shielded(float amount, boolean guarding, double yawDeg, double dx, double dz) {
		return guarding && inArc(yawDeg, dx, dz, 120) ? amount / 2 : amount;
	}

	/** 通り雨の i 粒目の向き。0は中央、残りは円状。 */
	static Vec3 pellet(Vec3 look, int i) {
		if (i == 0) return look;
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look).normalize();
		double a = Math.PI * 2 * (i - 1) / (PELLETS - 1);
		double r = Math.tan(Math.toRadians(SPREAD_DEGREES));
		return look.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r)).normalize();
	}
}
