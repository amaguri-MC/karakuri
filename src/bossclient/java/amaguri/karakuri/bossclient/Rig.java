package amaguri.karakuri.bossclient;

import java.util.ArrayList;
import java.util.List;

/**
 * 親方の骨組みと面（MC非依存）。単位はブロック、+y が上、+z が正面、+x が本人の左。
 * 回転は度。各部品は親の付け根からの位置を持ち、Z→X→Y の順に回す。
 */
final class Rig {
	static final int ROOT = 0, HIPS = 1, BODY = 2, HEAD = 3, ARM_R = 4, FORE_R = 5, HAND_R = 6, ARM_L = 7, FORE_L = 8, HAND_L = 9,
		LEG_R = 10, LEG_L = 11, BACK = 12, A = 13, B = 14, C = 15, D = 16;
	static final int PARTS = 17;
	/** 部品の親。 */
	static final int[] PARENT = {-1, ROOT, HIPS, BODY, BODY, ARM_R, FORE_R, BODY, ARM_L, FORE_L, HIPS, HIPS, BODY, BODY, BODY, HIPS, BACK};

	/** glow は明かり（暗がりでも光る面）。v は4頂点の xyz（表から見て反時計回り）。 */
	record Quad(int color, boolean glow, float[] v) {}

	final float[][] pivot = new float[PARTS][3];
	final List<List<Quad>> quads = new ArrayList<>();
	private int part;

	Rig() {
		for (int i = 0; i < PARTS; i++) quads.add(new ArrayList<>());
	}

	/** これから足す面の部品。付け根は全身の座標で書く（まっすぐ立った姿勢）。以後の座標は付け根から。 */
	Rig at(int part, double x, double y, double z) {
		this.part = part;
		pivot[part] = new float[] {(float) x, (float) y, (float) z};
		return this;
	}

	Rig in(int part) {
		this.part = part;
		return this;
	}

	/** 付け根の位置を親からの差にする。最後に1度だけ呼ぶ。 */
	Rig done() {
		for (int i = PARTS - 1; i > 0; i--) for (int k = 0; k < 3; k++) pivot[i][k] -= pivot[PARENT[i]][k];
		return this;
	}

	// ===== 形 =====

	private static int shade(int c, double f) {
		int r = (int) Math.min(255, (c >> 16 & 255) * f), g = (int) Math.min(255, (c >> 8 & 255) * f), b = (int) Math.min(255, (c & 255) * f);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	void quad(int color, boolean glow, double... v) {
		float[] f = new float[12];
		for (int i = 0; i < 12; i++) f[i] = (float) v[i];
		quads.get(part).add(new Quad(0xFF000000 | color, glow, f));
	}

	/** 中心と大きさの箱。top は上面の横幅の割合（すぼまり）。 */
	Rig box(int color, double cx, double cy, double cz, double w, double h, double d, double top, boolean glow) {
		double x = w / 2, y = h / 2, z = d / 2, tx = x * top, tz = z * top;
		double[][] p = {{-x, -y, -z}, {x, -y, -z}, {x, -y, z}, {-x, -y, z}, {-tx, y, -tz}, {tx, y, -tz}, {tx, y, tz}, {-tx, y, tz}};
		int[][] f = {{3, 2, 6, 7}, {1, 0, 4, 5}, {2, 1, 5, 6}, {0, 3, 7, 4}, {7, 6, 5, 4}, {0, 1, 2, 3}};
		for (int i = 0; i < 6; i++) {
			double[] v = new double[12];
			for (int k = 0; k < 4; k++) {
				v[k * 3] = cx + p[f[i][k]][0];
				v[k * 3 + 1] = cy + p[f[i][k]][1];
				v[k * 3 + 2] = cz + p[f[i][k]][2];
			}
			quad(glow ? color : shade(color, i == 5 ? 0.7 : i == 4 ? 1.08 : i > 1 ? 0.93 : 1), glow, v);
		}
		return this;
	}

	Rig box(int color, double cx, double cy, double cz, double w, double h, double d) {
		return box(color, cx, cy, cz, w, h, d, 1, false);
	}

	/** 縁取りつきの板。 */
	Rig framed(int color, int trim, double cx, double cy, double cz, double w, double h, double d, double edge) {
		box(color, cx, cy, cz, w - edge, h - edge, d);
		for (int s = -1; s <= 1; s += 2) {
			box(trim, cx, cy + s * (h - edge) / 2, cz, w, edge, d * 1.25);
			box(trim, cx + s * (w - edge) / 2, cy, cz, edge, h - edge, d * 1.25);
		}
		return this;
	}

	private static double[] turn(int axis, double cx, double cy, double cz, double along, double r, double a) {
		double c = Math.cos(a) * r, s = Math.sin(a) * r;
		return switch (axis) {
			case 0 -> new double[] {cx + along, cy + c, cz + s};
			case 1 -> new double[] {cx + s, cy + along, cz + c};
			default -> new double[] {cx + c, cy + s, cz + along};
		};
	}

	/**
	 * ろくろで挽いた形。profile は {軸方向, 半径} の列。端の半径が負なら蓋をしない（輪）。axis は 0=x 1=y 2=z。colors は面ごとに順に使う（ひだや縞）。
	 */
	Rig lathe(int axis, int n, double cx, double cy, double cz, double[][] profile, boolean glow, int... colors) {
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n + Math.PI / n, b = a + Math.PI * 2 / n;
			int color = colors[i % colors.length];
			for (int k = 0; k + 1 < profile.length; k++) {
				double[] p = profile[k], q = profile[k + 1];
				if (p[0] == q[0] && p[1] == q[1]) continue;
				double pr = Math.abs(p[1]), qr = Math.abs(q[1]);
				face(glow ? color : shade(color, 0.94 + 0.06 * (k & 1)), glow, turn(axis, cx, cy, cz, p[0], pr, a), turn(axis, cx, cy, cz, p[0], pr, b),
					turn(axis, cx, cy, cz, q[0], qr, b), turn(axis, cx, cy, cz, q[0], qr, a));
			}
			cap(axis, cx, cy, cz, profile[0], a, b, true, color, glow);
			cap(axis, cx, cy, cz, profile[profile.length - 1], a, b, false, color, glow);
		}
		return this;
	}

	private void cap(int axis, double cx, double cy, double cz, double[] p, double a, double b, boolean low, int color, boolean glow) {
		if (p[1] < 1.0e-6) return;
		double[] m = turn(axis, cx, cy, cz, p[0], 0, 0), u = turn(axis, cx, cy, cz, p[0], p[1], a), v = turn(axis, cx, cy, cz, p[0], p[1], b);
		if (low) face(glow ? color : shade(color, 0.85), glow, m, v, u, m);
		else face(color, glow, m, u, v, m);
	}

	private void face(int color, boolean glow, double[] a, double[] b, double[] c, double[] d) {
		quad(color, glow, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
	}

	/** まっすぐな筒。 */
	Rig tube(int axis, int n, double cx, double cy, double cz, double r, double length, boolean glow, int... colors) {
		return lathe(axis, n, cx, cy, cz, new double[][] {{-length / 2, r}, {length / 2, r}}, glow, colors);
	}

	/** 歯車。 */
	Rig gear(int axis, int teeth, double cx, double cy, double cz, double r, double thick, int color, int hub) {
		tube(axis, teeth * 2, cx, cy, cz, r * 0.84, thick, false, color);
		tube(axis, 8, cx, cy, cz, r * 0.34, thick * 1.5, false, hub);
		tube(axis, 12, cx, cy, cz, r * 0.62, thick * 1.12, false, shade(color, 0.72));
		tube(axis, 12, cx, cy, cz, r * 0.5, thick * 1.2, false, color);
		for (int i = 0; i < teeth; i++) {
			double a = Math.PI * 2 * i / teeth, half = Math.PI / teeth * 0.5;
			for (int s = -1; s <= 1; s += 2) {
				double[] p = turn(axis, cx, cy, cz, s * thick / 2, r * 0.8, a - half), q = turn(axis, cx, cy, cz, s * thick / 2, r * 0.8, a + half),
					o = turn(axis, cx, cy, cz, s * thick / 2, r, a + half * 0.7), m = turn(axis, cx, cy, cz, s * thick / 2, r, a - half * 0.7);
				if (s > 0) face(color, false, p, m, o, q);
				else face(color, false, q, o, m, p);
			}
			double[] m0 = turn(axis, cx, cy, cz, -thick / 2, r, a - half * 0.7), m1 = turn(axis, cx, cy, cz, thick / 2, r, a - half * 0.7),
				o0 = turn(axis, cx, cy, cz, -thick / 2, r, a + half * 0.7), o1 = turn(axis, cx, cy, cz, thick / 2, r, a + half * 0.7),
				p0 = turn(axis, cx, cy, cz, -thick / 2, r * 0.8, a - half), p1 = turn(axis, cx, cy, cz, thick / 2, r * 0.8, a - half),
				q0 = turn(axis, cx, cy, cz, -thick / 2, r * 0.8, a + half), q1 = turn(axis, cx, cy, cz, thick / 2, r * 0.8, a + half);
			face(shade(color, 1.1), false, m0, o0, o1, m1);
			face(shade(color, 0.85), false, p0, m0, m1, p1);
			face(shade(color, 0.85), false, o0, q0, q1, o1);
		}
		return this;
	}

	/** 輪に並べた鋲。 */
	Rig rivets(int axis, int n, double cx, double cy, double cz, double r, double size, int color) {
		for (int i = 0; i < n; i++) {
			double[] p = turn(axis, cx, cy, cz, 0, r, Math.PI * 2 * i / n);
			box(color, p[0], p[1], p[2], size, size, size);
		}
		return this;
	}

	// ===== 姿勢 =====

	/** pose は部品ごとの {rx,ry,rz,dx,dy,dz}。部品ごとの 3x4 行列（行優先）を返す。 */
	float[][] solve(float[][] pose) {
		float[][] out = new float[PARTS][];
		for (int i = 0; i < PARTS; i++) {
			float[] p = pose[i];
			double x = Math.toRadians(p[0]), y = Math.toRadians(p[1]), z = Math.toRadians(p[2]);
			double cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
			// Ry * Rx * Rz
			float[] m = {
				(float) (cy * cz + sy * sx * sz), (float) (-cy * sz + sy * sx * cz), (float) (sy * cx), pivot[i][0] + p[3],
				(float) (cx * sz), (float) (cx * cz), (float) -sx, pivot[i][1] + p[4],
				(float) (-sy * cz + cy * sx * sz), (float) (sy * sz + cy * sx * cz), (float) (cy * cx), pivot[i][2] + p[5]};
			out[i] = i == 0 ? m : mul(out[PARENT[i]], m);
		}
		return out;
	}

	private static float[] mul(float[] a, float[] b) {
		float[] o = new float[12];
		for (int r = 0; r < 3; r++) for (int c = 0; c < 4; c++) {
			o[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + (c == 3 ? a[r * 4 + 3] : 0);
		}
		return o;
	}

	static float[] apply(float[] m, float x, float y, float z) {
		return new float[] {m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}
}
