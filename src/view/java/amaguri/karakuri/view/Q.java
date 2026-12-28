package amaguri.karakuri.view;

/** 回転と向きの小さな計算（MC非依存）。四元数は {x,y,z,w}、角度は度。モデル空間は下が+y・前が-z・本人の右が-x。 */
public final class Q {
	public static final double[] ID = {0, 0, 0, 1};

	private Q() {}

	public static double[] mul(double[] a, double[] b) {
		return new double[] {
			a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
			a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
			a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
			a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
	}

	public static double[] inv(double[] q) {
		return new double[] {-q[0], -q[1], -q[2], q[3]};
	}

	public static double[] x(double deg) {
		double h = Math.toRadians(deg) / 2;
		return new double[] {Math.sin(h), 0, 0, Math.cos(h)};
	}

	public static double[] y(double deg) {
		double h = Math.toRadians(deg) / 2;
		return new double[] {0, Math.sin(h), 0, Math.cos(h)};
	}

	public static double[] z(double deg) {
		double h = Math.toRadians(deg) / 2;
		return new double[] {0, 0, Math.sin(h), Math.cos(h)};
	}

	/** 部品と同じ順（x→y→z の順に回す）。 */
	public static double[] zyx(double rx, double ry, double rz) {
		return mul(z(rz), mul(y(ry), x(rx)));
	}

	/** 自分の軸でひねってから倒す（全身と胴に使う）。 */
	public static double[] xyz(double rx, double ry, double rz) {
		return mul(x(rx), mul(y(ry), z(rz)));
	}

	public static double[] rot(double[] q, double[] v) {
		double[] r = mul(mul(q, new double[] {v[0], v[1], v[2], 0}), inv(q));
		return new double[] {r[0], r[1], r[2]};
	}

	/** 近い回り方で混ぜる。 */
	public static double[] mix(double[] a, double[] b, double t) {
		return mix(a, b, t, side(a, b));
	}

	/** 近い回り方なら1、遠い回り方なら-1。 */
	public static double side(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3] < 0 ? -1 : 1;
	}

	/** 回る側 s を決めて混ぜる。動いている物どうしでも、途中で反対回りに飛ばない。 */
	public static double[] mix(double[] a, double[] b, double t, double s) {
		if (t <= 0) return a;
		if (t >= 1) return b;
		double dot = Math.max(-0.999, Math.min(1, s * (a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3])));
		double ka, kb;
		if (dot > 0.9995) {
			ka = 1 - t;
			kb = t;
		} else {
			double o = Math.acos(dot);
			ka = Math.sin((1 - t) * o) / Math.sin(o);
			kb = Math.sin(t * o) / Math.sin(o);
		}
		double[] r = new double[4];
		double n = 0;
		for (int i = 0; i < 4; i++) {
			r[i] = a[i] * ka + b[i] * kb * s;
			n += r[i] * r[i];
		}
		n = Math.sqrt(n);
		for (int i = 0; i < 4; i++) r[i] /= n;
		return r;
	}

	public static double angle(double[] q) {
		return Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(q[3]))));
	}

	/** 回す角を max 度までにする。 */
	public static double[] limit(double[] q, double max) {
		double a = angle(q);
		return a <= max ? q : mix(ID, q, max / a);
	}

	/** 部品の xRot, yRot, zRot（ラジアン）。 */
	public static double[] euler(double[] q) {
		double x = q[0], y = q[1], z = q[2], w = q[3];
		double sy = Math.max(-1, Math.min(1, 2 * (w * y - x * z)));
		if (Math.abs(sy) > 0.99999) {
			// 真横。z を 0 に決めて残りを x にまとめる
			return new double[] {Math.atan2(2 * (x * y - w * z) * Math.signum(sy), 1 - 2 * (x * x + z * z)), Math.asin(sy), 0};
		}
		return new double[] {Math.atan2(2 * (w * x + y * z), 1 - 2 * (x * x + y * y)), Math.asin(sy),
			Math.atan2(2 * (w * z + x * y), 1 - 2 * (y * y + z * z))};
	}

	/** 下げた腕（+y）を d の向きへ伸ばす回転。 */
	public static double[] arm(double dx, double dy, double dz) {
		double n = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (n < 1.0e-6) return ID;
		double a = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dy / n))));
		return mul(y(Math.toDegrees(Math.atan2(-dx, -dz))), x(-a));
	}

	/** +y を d へ、+z をなるべく pole へ向ける回転。骨の表裏が姿勢で勝手に回らない。 */
	public static double[] aim(double[] d, double[] pole) {
		double[] q = arm(d[0], d[1], d[2]);
		double[] p = rot(inv(q), pole);
		return Math.abs(p[0]) + Math.abs(p[2]) < 1.0e-6 ? q : mul(q, y(Math.toDegrees(Math.atan2(p[0], p[2]))));
	}

	/** x 軸まわりの角度（肘と膝の曲がり、度）。 */
	public static double bend(double[] q) {
		return Math.IEEEremainder(Math.toDegrees(2 * Math.atan2(q[0], q[3])), 360);
	}

	public static double smooth(double t) {
		t = Math.max(0, Math.min(1, t));
		return t * t * (3 - 2 * t);
	}
}
