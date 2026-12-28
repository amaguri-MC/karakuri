package amaguri.karakuri.view;

/** 体の向きの計算（MC非依存）。カメラの向きと体を切り離し、進む方・狙う方へなめらかに回す。角度は Minecraft と同じ（度）。 */
final class Facing {
	/** 狙いや技が終わってから、体が自由に戻るまで（0.8秒）。 */
	static final int HOLD = 16;
	/** 顔がカメラの先を追う限度。 */
	static final double NECK = 62;

	private Facing() {}

	static double wrap(double deg) {
		return Clip.wrap(deg);
	}

	static double lerp(double a, double b, double t) {
		return a + wrap(b - a) * t;
	}

	/** 首の向き用。結果を必ず±180度に収める（差がちょうど180度の時に0度と360度へ割れて震えないように）。 */
	static double blend(double a, double b, double t) {
		double from = wrap(a);
		return wrap(from + (b - from) * t);
	}

	static double yaw(double dx, double dz) {
		return Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** 背中側から見ていれば0、前から見ていれば1。 */
	static double around(double yaw, double face) {
		return Q.smooth((Math.abs(wrap(yaw - face)) - 60) / 70);
	}

	/** 移動の入力（left=左が+、ahead=前が+）が指す世界の向き。入力が無ければ NaN。 */
	static double input(double yaw, double left, double ahead) {
		if (left * left + ahead * ahead < 1.0e-4) return Double.NaN;
		return wrap(yaw - Math.toDegrees(Math.atan2(left, ahead)));
	}

	/** 1tick分、to へ回す。quick は移動技と狙いの時。 */
	static double turn(double now, double to, boolean quick) {
		double d = wrap(to - now), max = quick ? 95 : 40;
		double step = Math.max(-max, Math.min(max, d * (quick ? 0.7 : 0.34)));
		if (Math.abs(step) < 3) step = Math.max(-3, Math.min(3, d));
		return wrap(now + step);
	}

	/**
	 * 体から見た顔の向き {横, 縦}。lock=狙いに固定している割合。
	 * 自由な時はカメラの先を少しだけ見て、カメラが前へ回ったら正面に戻す（顔が見えるように）。
	 */
	static double[] look(double yaw, double pitch, double lock) {
		double d = wrap(yaw);
		double near = 1 - Q.smooth((Math.abs(d) - 80) / 60);
		double y = Math.max(-NECK, Math.min(NECK, d * 0.7)) * near;
		double p = Math.max(-35, Math.min(35, pitch * 0.55)) * near;
		return new double[] {y + (d - y) * lock, p + (pitch - p) * lock};
	}
}
