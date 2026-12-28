package amaguri.karakuri.move;

/** 移動技の距離・高さの計算（MC非依存の純粋関数）。速さの単位はブロック/tick。 */
public final class MoveMath {
	public static final double GRAVITY = 0.08;
	public static final double DRAG_Y = 0.98;
	public static final double AIR_FRICTION = 0.91;
	public static final double GROUND_FRICTION = 0.546;
	public static final double SLIDE_SPEED = 9.0 / 20.0;
	public static final int SLIDE_TICKS = 16;
	public static final double BIG_JUMP_HEIGHT = 5.0;
	public static final double BIG_JUMP_DISTANCE = 12.0;
	public static final double DOUBLE_JUMP_HEIGHT = 1.5;
	public static final double WALL_KICK_PUSH = 0.35;
	public static final int MAX_WALL_KICKS = 3;
	public static final int GLIDE_HOLD_TICKS = 5;
	public static final int GLIDE_TICKS = 60;
	public static final double GLIDE_FALL = 0.08;
	/** 受け身: 約5ブロックを0.5秒で転がる。出だしは攻撃が当たらない。 */
	public static final int ROLL_TICKS = 10;
	public static final double ROLL_SPEED = 0.5;
	public static final int ROLL_DODGE_TICKS = 7;
	public static final int ROLL_COOLDOWN = 18;
	/** ダッシュキーをこの長さ以内で離したら受け身。 */
	public static final int ROLL_TAP_TICKS = 4;
	/** 糸吊り: 空中で構えると、ゆっくり落ちる。 */
	public static final int HANG_TICKS = 60;
	public static final double HANG_FALL = 0.035;
	public static final double HANG_DRAG = 0.9;
	/** 体の動きの長さ（tick）。 */
	public static final int DOUBLE_JUMP_ANIM = 14;
	public static final int WALL_KICK_ANIM = 10;
	public static final int SKILL_ANIM = 14;

	/** 新しい傀儡（飴細工師から後）の道具の動きの長さ。順は Outfit の番号-5、道具の順。 */
	private static final int[][] SKILL_LENGTH = {{16, 18, 16, 30}, {16, 18, 20, 26}, {13, 40, 22, 26}, {12, 18, 14, 20}, {14, 14, 14, 44}};
	/** 凧に吊られている間の姿勢（Clips の SKILL_番号）。 */
	public static final int RIDE_POSE = 64;

	private MoveMath() {}

	/** 道具の動きの長さ（tick）。outfit は Outfit の番号。 */
	public static int skillTicks(int outfit, int skill) {
		return outfit < 5 || outfit - 5 >= SKILL_LENGTH.length ? SKILL_ANIM : SKILL_LENGTH[outfit - 5][skill];
	}

	/** 道具の動きの番号（Clips の SKILL_番号）。最初の5体は道具の番号のまま、新しい傀儡は 傀儡の番号×10＋道具。 */
	public static int skillClip(int outfit, int skill) {
		return outfit < 5 ? skill : outfit * 10 + skill;
	}

	public static int slideTicks(double mult) {
		return (int) Math.round(SLIDE_TICKS * mult);
	}

	public static int glideTicks(double mult) {
		return (int) Math.round(GLIDE_TICKS * mult);
	}

	/** 初速 v0 で跳んだときの最高到達点。 */
	public static double apex(double v0) {
		double y = 0;
		for (double v = v0; v > 0; v = (v - GRAVITY) * DRAG_Y) y += v;
		return y;
	}

	/** 高さ height に届く初速。 */
	public static double velocityForHeight(double height) {
		double lo = 0, hi = 4;
		for (int i = 0; i < 40; i++) {
			double mid = (lo + hi) / 2;
			if (apex(mid) < height) lo = mid;
			else hi = mid;
		}
		return hi;
	}

	/** 跳んでから同じ高さへ戻るまでの tick 数。 */
	public static int airTicks(double v0) {
		double y = 0, v = v0;
		int n = 0;
		do {
			y += v;
			v = (v - GRAVITY) * DRAG_Y;
			n++;
		} while (y > 0 && n < 400);
		return n;
	}

	public static double bigJumpVelocity(double heightMult) {
		return velocityForHeight(BIG_JUMP_HEIGHT * heightMult);
	}

	/** 大ジャンプ中に保つ水平の速さ（距離は高さの強化によらず一定）。 */
	public static double bigJumpSpeed(double heightMult) {
		return BIG_JUMP_DISTANCE / airTicks(bigJumpVelocity(heightMult));
	}

	/**
	 * ワイヤーの初速。dh=水平距離、dy=目標との高さの差。戻り値は {水平, 垂直}。
	 * grounded なら最初の1tickだけ地面の摩擦がかかる分を足す。
	 */
	public static double[] wireVelocity(double dh, double dy, boolean grounded) {
		double dist = Math.sqrt(dh * dh + dy * dy);
		int t = (int) Math.max(6, Math.min(16, Math.round(dist / 1.5)));
		double sum = 0, f = 1;
		for (int i = 0; i < t; i++) {
			sum += f;
			f *= i == 0 && grounded ? GROUND_FRICTION : AIR_FRICTION;
		}
		// y(t) は初速の一次式なので、v0=0 と v0=1 の結果から解く
		double y0 = heightAfter(0, t);
		double k = heightAfter(1, t) - y0;
		double vy = (dy + 1.0 - y0) / k;
		return new double[] {Math.min(3.0, dh / sum), Math.max(-1.5, Math.min(3.0, vy))};
	}

	public static double heightAfter(double v0, int ticks) {
		double y = 0, v = v0;
		for (int i = 0; i < ticks; i++) {
			y += v;
			v = (v - GRAVITY) * DRAG_Y;
		}
		return y;
	}

	/** 足音の届く距離（歯車をかける前）。 */
	public static double noiseBase(boolean sliding, boolean moving, boolean sneaking, boolean sprinting) {
		if (sliding) return 8;
		if (!moving) return 0;
		if (sneaking) return 1;
		return sprinting ? 12 : 6;
	}
}
