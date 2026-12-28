package amaguri.karakuri.outfitclient;

import java.util.ArrayList;
import java.util.List;

/** 道具の見た目の部品（MC非依存）。単位はブロック、+y が上、+z が正面。面は {色, 12個の座標}。 */
final class CraftMesh {
	record Quad(int color, double[] v) {}

	/** 面の色。u,v は 0〜1。0 なら穴。 */
	interface Paint {
		int at(double u, double v);
	}

	/** 面の形。u,v は 0〜1。 */
	interface Sheet {
		double[] at(double u, double v);
	}

	final List<Quad> quads = new ArrayList<>();
	private double[] m = ID;

	static final double[] ID = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};

	// ===== 行列（3x4、行優先） =====

	static double[] mul(double[]... all) {
		double[] a = all[0];
		for (int n = 1; n < all.length; n++) {
			double[] b = all[n], o = new double[12];
			for (int r = 0; r < 3; r++) for (int c = 0; c < 4; c++) {
				o[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + (c == 3 ? a[r * 4 + 3] : 0);
			}
			a = o;
		}
		return a;
	}

	static double[] move(double x, double y, double z) {
		return new double[] {1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z};
	}

	static double[] scale(double x, double y, double z) {
		return new double[] {x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0};
	}

	static double[] scale(double k) {
		return scale(k, k, k);
	}

	static double[] rx(double deg) {
		double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
		return new double[] {1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0};
	}

	static double[] ry(double deg) {
		double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
		return new double[] {c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0};
	}

	static double[] rz(double deg) {
		double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
		return new double[] {c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0};
	}

	/** 正面(+z)を (dx,dy,dz) へ向ける。 */
	static double[] look(double dx, double dy, double dz) {
		return mul(ry(Math.toDegrees(Math.atan2(dx, dz))), rx(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
	}

	static double[] apply(double[] m, double x, double y, double z) {
		return new double[] {m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}

	// ===== 形 =====

	/** 以後の形にかける変形。 */
	CraftMesh at(double[]... all) {
		m = all.length == 0 ? ID : mul(all);
		return this;
	}

	static int shade(int c, double f) {
		int a = c >>> 24 == 0 ? 0xFF : c >>> 24;
		int r = (int) Math.min(255, (c >> 16 & 255) * f), g = (int) Math.min(255, (c >> 8 & 255) * f), b = (int) Math.min(255, (c & 255) * f);
		return a << 24 | r << 16 | g << 8 | b;
	}

	void quad(int color, double[] a, double[] b, double[] c, double[] d) {
		double[][] p = {a, b, c, d};
		double[] v = new double[12];
		for (int i = 0; i < 4; i++) System.arraycopy(apply(m, p[i][0], p[i][1], p[i][2]), 0, v, i * 3, 3);
		quads.add(new Quad(shade(color, 1), v));
	}

	CraftMesh box(int color, double cx, double cy, double cz, double w, double h, double d) {
		return box(color, cx, cy, cz, w, h, d, 1);
	}

	/** top は上面のすぼまり。 */
	CraftMesh box(int color, double cx, double cy, double cz, double w, double h, double d, double top) {
		double x = w / 2, y = h / 2, z = d / 2, tx = x * top, tz = z * top;
		double[][] p = {{cx - x, cy - y, cz - z}, {cx + x, cy - y, cz - z}, {cx + x, cy - y, cz + z}, {cx - x, cy - y, cz + z},
			{cx - tx, cy + y, cz - tz}, {cx + tx, cy + y, cz - tz}, {cx + tx, cy + y, cz + tz}, {cx - tx, cy + y, cz + tz}};
		int[][] f = {{3, 2, 6, 7}, {1, 0, 4, 5}, {2, 1, 5, 6}, {0, 3, 7, 4}, {7, 6, 5, 4}, {0, 1, 2, 3}};
		for (int[] i : f) quad(color, p[i[0]], p[i[1]], p[i[2]], p[i[3]]);
		return this;
	}

	/** y 軸まわりのろくろ。profile は {高さ, 半径}。colors は面ごとに順に使う。 */
	CraftMesh lathe(int n, double cx, double cy, double cz, double[][] profile, int... colors) {
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			for (int k = 0; k + 1 < profile.length; k++) {
				double[] p = profile[k], q = profile[k + 1];
				quad(colors[(i + k) % colors.length], new double[] {cx + Math.sin(a) * p[1], cy + p[0], cz + Math.cos(a) * p[1]}, new double[] {cx + Math.sin(b) * p[1], cy + p[0], cz + Math.cos(b) * p[1]},
					new double[] {cx + Math.sin(b) * q[1], cy + q[0], cz + Math.cos(b) * q[1]}, new double[] {cx + Math.sin(a) * q[1], cy + q[0], cz + Math.cos(a) * q[1]});
			}
		}
		return this;
	}

	/** 楕円の玉。 */
	CraftMesh ball(int n, double cx, double cy, double cz, double rx, double ry, double rz, int... colors) {
		double[] keep = m;
		m = mul(keep, move(cx, cy, cz), scale(rx, ry, rz));
		int rows = Math.max(4, n / 2);
		double[][] p = new double[rows + 1][];
		for (int i = 0; i <= rows; i++) p[i] = new double[] {-Math.cos(Math.PI * i / rows), Math.sin(Math.PI * i / rows)};
		lathe(n, 0, 0, 0, p, colors);
		m = keep;
		return this;
	}

	/** 曲がった1枚の布や紙。 */
	CraftMesh sheet(int nu, int nv, Sheet s, Paint paint) {
		for (int i = 0; i < nu; i++) for (int k = 0; k < nv; k++) {
			int c = paint.at((i + 0.5) / nu, (k + 0.5) / nv);
			if (c == 0) continue;
			quad(c, s.at((double) i / nu, (double) k / nv), s.at((i + 1.0) / nu, (double) k / nv), s.at((i + 1.0) / nu, (k + 1.0) / nv), s.at((double) i / nu, (k + 1.0) / nv));
		}
		return this;
	}

	/** 点をつなぐ管。色は節ごとに順。 */
	CraftMesh rope(int sides, double r0, double r1, double[][] path, int... colors) {
		double[][] old = null;
		for (int i = 0; i < path.length; i++) {
			double[] p = path[i], q = path[Math.min(path.length - 1, i + 1)], o = path[Math.max(0, i - 1)];
			double[] f = look(q[0] - o[0], q[1] - o[1], q[2] - o[2]);
			double r = r0 + (r1 - r0) * i / Math.max(1, path.length - 1);
			double[][] ring = new double[sides][];
			for (int k = 0; k < sides; k++) {
				double a = Math.PI * 2 * k / sides;
				double[] d = apply(f, Math.cos(a) * r, Math.sin(a) * r, 0);
				ring[k] = new double[] {p[0] + d[0], p[1] + d[1], p[2] + d[2]};
			}
			if (old != null) for (int k = 0; k < sides; k++) quad(colors[(i + k) % colors.length], old[k], old[(k + 1) % sides], ring[(k + 1) % sides], ring[k]);
			old = ring;
		}
		return this;
	}
}
