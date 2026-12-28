package amaguri.karakuri.outfit;

import net.minecraft.world.phys.Vec3;

/** 範囲・倍率・壁の判定などの純粋関数。 */
public final class OutfitMath {
	public static final int RUST_MAX = 3;
	public static final double SCREEN_HALF = 2.5;
	public static final double SCREEN_HEIGHT = 3;

	/** 組み屏風。alongX なら東西に伸びる壁（z が一定）。x,z は中央、y は下端。 */
	public record Wall(boolean alongX, double x, double y, double z, double half) {
		public Wall(boolean alongX, double x, double y, double z) {
			this(alongX, x, y, z, SCREEN_HALF);
		}

		double depth(Vec3 p) {
			return alongX ? p.z - z : p.x - x;
		}

		double side(Vec3 p) {
			return alongX ? p.x - x : p.z - z;
		}

		/** 目線 a→b が壁を横切るか。 */
		public boolean blocksSight(Vec3 a, Vec3 b) {
			double da = depth(a), db = depth(b);
			if (da * db >= 0) return false;
			Vec3 hit = a.lerp(b, da / (da - db));
			return Math.abs(side(hit)) <= half && hit.y >= y && hit.y <= y + SCREEN_HEIGHT;
		}

		/** 足元が from→to と動く時に止めるか。pad は体の半幅、height は身長。離れる向きは止めない。 */
		public boolean blocksMove(Vec3 from, Vec3 to, double pad, double height) {
			double a = depth(from), b = depth(to);
			if (to.y >= y + SCREEN_HEIGHT || to.y + height <= y || Math.abs(side(to)) > half + pad) return false;
			if (a * b < 0) return true;
			return Math.abs(b) < pad && Math.abs(b) < Math.abs(a);
		}
	}

	private OutfitMath() {}

	public static boolean within(Vec3 center, Vec3 p, double radius) {
		return center.distanceToSqr(p) <= radius * radius;
	}

	/** 床に置く効果の範囲（水平の円、上下は2.5まで）。 */
	public static boolean onFloor(Vec3 center, Vec3 p, double radius) {
		double dx = p.x - center.x, dz = p.z - center.z;
		return dx * dx + dz * dz <= radius * radius && Math.abs(p.y - center.y) <= 2.5;
	}

	/** ゆるみネジで増える被ダメージ。 */
	public static float rusted(float amount, int stacks) {
		return amount * (1f + 0.2f * Math.max(0, Math.min(RUST_MAX, stacks)));
	}

	/** 大黒柱の中の被ダメージ。 */
	public static float sheltered(float amount, boolean inPillar) {
		return inPillar ? amount * 0.5f : amount;
	}

	public static int bindTicks(boolean boss) {
		return boss ? 60 : 180;
	}

	/** 目 eye から向き look の線上（幅 width）にある点までの距離。外れたら -1。look は長さ1。 */
	public static double aimDistance(Vec3 eye, Vec3 look, Vec3 target, double range, double width) {
		Vec3 d = target.subtract(eye);
		double along = d.dot(look);
		if (along < 0 || along > range) return -1;
		return d.subtract(look.scale(along)).lengthSqr() <= width * width ? along : -1;
	}

	/** 前方（約45度以内）で range 以内か。 */
	public static boolean inFront(Vec3 eye, Vec3 look, Vec3 target, double range) {
		Vec3 d = target.subtract(eye);
		double len = d.length();
		return len <= range && (len < 1.0e-4 || d.dot(look) / len >= 0.7);
	}
}
