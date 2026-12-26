package amaguri.karakuri.guard;

/** 気づき・視野・背後判定などの純粋関数（MC非依存）。角度の yaw は Minecraft と同じ（0 が +Z、度）。 */
public final class GuardLogic {
	public static final double SIGHT = 16;
	public static final double CROUCH_SIGHT = 12;
	public static final double HALF_FOV = 50;
	public static final double MAX_ELEVATION = 60;
	public static final double BACK_ANGLE = 120;
	public static final double STOMP_RADIUS = 5;
	/** 攻撃の予備動作（0.4秒）。 */
	public static final int WINDUP = 8;

	private GuardLogic() {}

	public static double sightRange(boolean crouching) {
		return crouching ? CROUCH_SIGHT : SIGHT;
	}

	/** 完全発見までの tick。5ブロック以内 0.4秒〜16ブロック 1.2秒を補間し DETECT_TIME を掛ける。 */
	public static double detectTicks(double dist, double detectTime) {
		double t = Math.max(0, Math.min(1, (dist - 5) / (SIGHT - 5)));
		return (0.4 + 0.8 * t) * 20 * detectTime;
	}

	/** 正面方向と対象方向（水平）の角度 0〜180 度。真上・真下は 0。 */
	public static double angleFromForward(double yawDeg, double dx, double dz) {
		double len = Math.sqrt(dx * dx + dz * dz);
		if (len < 1.0e-6) return 0;
		double r = Math.toRadians(yawDeg);
		double dot = (-Math.sin(r) * dx + Math.cos(r) * dz) / len;
		return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))));
	}

	/** 目から目への差分で視野内か（遮蔽物と煙幕は別に調べる）。 */
	public static boolean inView(double yawDeg, double dx, double dy, double dz, boolean crouching) {
		double range = sightRange(crouching);
		if (dx * dx + dy * dy + dz * dz > range * range) return false;
		double elevation = Math.toDegrees(Math.atan2(Math.abs(dy), Math.sqrt(dx * dx + dz * dz)));
		return elevation <= MAX_ELEVATION && angleFromForward(yawDeg, dx, dz) <= HALF_FOV + 1.0e-6;
	}

	/** 対象方向が後ろ120度（正面から120度以上）か。 */
	public static boolean isBehind(double bodyYawDeg, double dx, double dz) {
		return angleFromForward(bodyYawDeg, dx, dz) >= BACK_ANGLE - 1.0e-6;
	}

	/** 一撃で止まる条件（親方は別扱い）。 */
	public static boolean backstab(boolean melee, boolean behind, boolean alerted) {
		return melee && behind && !alerted;
	}

	public static double bossHealth(int players) {
		return 200 + 100 * (Math.max(1, players) - 1);
	}

	/** 移動の指定値。実速度は指定値の2乗に比例するので、30% にするには平方根を掛ける。 */
	public static double speed(double base, boolean slowed) {
		return slowed ? base * Math.sqrt(0.3) : base;
	}

	/** 足踏みが当たるか。跳んでいれば避けられる。 */
	public static boolean stompHits(double horizontal, double dy, boolean onGround) {
		return onGround && horizontal <= STOMP_RADIUS && Math.abs(dy) <= 2.5;
	}
}
