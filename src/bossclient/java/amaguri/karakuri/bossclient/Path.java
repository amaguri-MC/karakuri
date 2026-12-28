package amaguri.karakuri.bossclient;

/** ムービーのカメラの道（MC非依存）。親方を中心にした {時刻, 横へ回る角度, 距離, 高さ, 見る高さ}。角度0が真正面。 */
final class Path {
	private static final double[][] ENTER = {{0, 10, 17, 1.3, 3.0}, {30, 26, 13.5, 1.5, 2.9}, {58, -46, 9.2, 1.3, 3.9}, {68, -30, 7.8, 1.5, 4.4}, {76, -20, 8.8, 1.8, 4.3}, {104, -8, 8.0, 2.4, 4.4}};
	private static final double[][] FALL = {{0, 34, 11, 1.8, 3.6}, {40, -6, 9, 2.2, 2.6}, {64, -34, 11, 3.6, 1.8}};

	private Path() {}

	/** {x, y, z, 見る先の x, y, z}。x,y,z は親方の足元、yaw は親方の向き。 */
	static double[] at(boolean enter, double t, double x, double y, double z, double yaw) {
		double[][] keys = enter ? ENTER : FALL;
		int i = 0;
		while (i + 2 < keys.length && keys[i + 1][0] <= t) i++;
		double[] a = keys[i], b = keys[i + 1], v = new double[5];
		double k = Math.max(0, Math.min(1, (t - a[0]) / (b[0] - a[0])));
		k = k * k * (3 - 2 * k);
		for (int j = 1; j < 5; j++) v[j] = a[j] + (b[j] - a[j]) * k;
		double r = Math.toRadians(yaw + v[1]);
		return new double[] {x - Math.sin(r) * v[2], y + v[3], z + Math.cos(r) * v[2], x, y + v[4], z};
	}

	/** 見る向き {yaw, pitch}。 */
	static double[] look(double[] p) {
		double dx = p[3] - p[0], dy = p[4] - p[1], dz = p[5] - p[2];
		return new double[] {Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
	}
}
