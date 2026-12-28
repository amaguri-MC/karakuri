package amaguri.karakuri.bossclient;

import amaguri.karakuri.boss.Zone;
import amaguri.karakuri.boss.Zone.Look;

/**
 * 攻撃の予兆と本体の絵（MC非依存）。赤い印は当たる床。低い攻撃は橙で跳ぶ、高い攻撃は水色でくぐる、緑の輪の中は安全。
 */
final class ZoneArt {
	/** 光る面。色は頂点ごとの ARGB。表裏どちらからも見える。 */
	interface Ink {
		void quad(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd);
	}

	/** 物の形。matrix は 3x4（行優先）。 */
	interface Solid {
		void part(Rig rig, int part, float[] matrix);
	}

	static final int AMBER = 0xFFA828, RED = 0xFF3420, WHITE = 0xFFF0D0, SKY = 0x58C8FF, SAFE = 0x60F090, FLAME = 0xFF7A1C, TEA = 0x8CC850, STEAM = 0xDCE8F0;
	/** 小物。 */
	private static final int BEAD = 0, COAL = 1, LAMP = 2, SLIP = 3, TRAIN = 4;
	private static Rig props;

	private final Ink ink;
	private final Solid solid;
	/** 絵の原点（カメラ）。 */
	private final double ox, oy, oz;

	ZoneArt(Ink ink, Solid solid, double ox, double oy, double oz) {
		this.ink = ink;
		this.solid = solid;
		this.ox = ox;
		this.oy = oy;
		this.oz = oz;
	}

	private static Rig props() {
		if (props != null) return props;
		Rig r = new Rig();
		r.in(BEAD).lathe(0, 10, 0, 0, 0, new double[][] {{-0.62, 0.3}, {-0.05, 1}, {0.05, 1}, {0.62, 0.3}}, false, 0xA8442E, 0x8E3624);
		r.lathe(0, 10, 0, 0, 0, new double[][] {{-0.68, 0.22}, {0.68, 0.22}}, false, 0xE8C66E);
		r.in(COAL).box(0x2C2420, 0, 0, 0, 1.1, 1.0, 1.2, 0.8, false).box(0xFF7A20, 0, 0, 0, 1.16, 0.3, 0.7, 1, true).box(0xFFC84A, 0.1, 0.1, 0, 0.4, 0.96, 0.5, 1, true);
		r.in(LAMP).tube(1, 10, 0, 0, 0, 0.62, 1.0, true, 0x58D088).tube(1, 10, 0, 0, 0, 0.34, 1.06, true, 0xE8FFE8)
			.lathe(1, 10, 0, 0.5, 0, new double[][] {{0, 0.74}, {0.3, 0.4}, {0.4, 0}}, false, 0xC4983E).tube(1, 10, 0, -0.56, 0, 0.72, 0.16, false, 0xC4983E);
		for (int i = 0; i < 4; i++) r.box(0x7A5A22, Math.cos(Math.PI / 2 * i) * 0.64, 0, Math.sin(Math.PI / 2 * i) * 0.64, 0.1, 1.0, 0.1);
		r.in(SLIP).framed(0xEADCB8, 0x9C2F2A, 0, 0, 0, 1.1, 2.2, 0.12, 0.12).box(0x1C1A20, 0, 0.2, 0.08, 0.16, 1.2, 0.04).box(0x9C2F2A, 0.26, -0.7, 0.08, 0.32, 0.32, 0.05);
		// 急行。先頭が z=0、後ろへ伸びる。幅2・高さ1・長さ1 を基準に、使う時に合わせる
		r.in(TRAIN);
		r.tube(2, 18, 0, 1.9, -3.2, 1.35, 5.6, false, 0x23303C, 0x2A3946);
		r.tube(2, 18, 0, 1.9, -0.36, 1.42, 0.24, false, 0xC4983E);
		r.tube(2, 18, 0, 1.9, -0.22, 1.1, 0.16, true, 0xFFE9A8);
		r.box(0x1B242E, 0, 0.7, -3.2, 3.0, 0.7, 6.4).box(0xC23A2E, 0, 0.75, 0.05, 3.2, 0.5, 0.3);
		r.lathe(1, 12, 0, 3.0, -1.5, new double[][] {{0, 0.4}, {0.9, 0.36}, {1.2, 0.62}, {1.4, 0.6}}, false, 0x23252B);
		r.lathe(1, 12, 0, 3.1, -3.2, new double[][] {{0, 0.45}, {0.4, 0.42}, {0.6, 0}}, false, 0xC4983E);
		r.box(0x26323F, 0, 2.3, -6.6, 3.3, 3.4, 1.9).box(0x1B242E, 0, 4.1, -6.6, 3.6, 0.25, 2.4);
		for (int s = -1; s <= 1; s += 2) {
			r.box(0xFFD890, s * 1.68, 2.9, -6.6, 0.06, 1.0, 1.1, 1, true);
			for (int i = 0; i < 4; i++) r.gear(0, 10, s * 1.5, 0.62, -1.2 - i * 1.5, 0.62, 0.2, 0xA83226, 0x4A4E56);
		}
		for (int c = 0; c < 1; c++) {
			double z = -12.2;
			r.box(0x7A2A26, 0, 2.3, z, 3.2, 3.0, 8.4).box(0xC4983E, 0, 1.0, z, 3.3, 0.18, 8.5).box(0x3A2416, 0, 4.0, z, 3.5, 0.4, 8.7, 0.8, false).box(0x1B242E, 0, 0.6, z, 2.6, 0.5, 8.0);
			for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 5; i++) r.box(0xFFD890, s * 1.62, 2.7, z - 3.2 + i * 1.6, 0.06, 1.0, 1.0, 1, true);
		}
		return props = r.done();
	}

	// ===== 面 =====

	private static int argb(int rgb, double a) {
		return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb & 0xFFFFFF;
	}

	private static int blend(int a, int b, double k) {
		int out = 0;
		for (int s = 0; s <= 16; s += 8) out |= (int) ((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s;
		return out;
	}

	private double[] p(double x, double y, double z) {
		return new double[] {x - ox, y - oy, z - oz};
	}

	/** 床の輪（内 r0〜外 r1）。色は内と外。 */
	private void ring(double x, double y, double z, double r0, double r1, int inner, int outer) {
		int n = (int) Math.max(24, Math.min(96, r1 * 5));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			ink.quad(p(x + Math.cos(a) * r0, y, z + Math.sin(a) * r0), p(x + Math.cos(b) * r0, y, z + Math.sin(b) * r0),
				p(x + Math.cos(b) * r1, y, z + Math.sin(b) * r1), p(x + Math.cos(a) * r1, y, z + Math.sin(a) * r1), inner, inner, outer, outer);
		}
	}

	/** 立った輪の壁。 */
	private void fence(double x, double y0, double y1, double z, double r, int low, int high) {
		int n = (int) Math.max(24, Math.min(120, r * 5));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			ink.quad(p(x + Math.cos(a) * r, y0, z + Math.sin(a) * r), p(x + Math.cos(b) * r, y0, z + Math.sin(b) * r),
				p(x + Math.cos(b) * r, y1, z + Math.sin(b) * r), p(x + Math.cos(a) * r, y1, z + Math.sin(a) * r), low, low, high, high);
		}
	}

	/** 扇（yaw を中心に左右 half 度）。 */
	private void fan(double x, double y, double z, double yaw, double half, double r0, double r1, int inner, int outer) {
		int n = (int) Math.max(4, half / 4);
		for (int i = 0; i < n; i++) {
			double a = Math.toRadians(yaw - half + half * 2 * i / n), b = Math.toRadians(yaw - half + half * 2 * (i + 1) / n);
			ink.quad(p(x - Math.sin(a) * r0, y, z + Math.cos(a) * r0), p(x - Math.sin(b) * r0, y, z + Math.cos(b) * r0),
				p(x - Math.sin(b) * r1, y, z + Math.cos(b) * r1), p(x - Math.sin(a) * r1, y, z + Math.cos(a) * r1), inner, inner, outer, outer);
		}
	}

	/** yaw の向きの床の帯（前 f0〜f1、横 s0〜s1）。 */
	private void strip(Zone z, double yaw, double f0, double f1, double s0, double s1, double up, int near, int far) {
		double[] a = at(z, yaw, f0, s0), b = at(z, yaw, f0, s1), c = at(z, yaw, f1, s1), d = at(z, yaw, f1, s0);
		ink.quad(p(a[0], z.y() + up, a[1]), p(b[0], z.y() + up, b[1]), p(c[0], z.y() + up, c[1]), p(d[0], z.y() + up, d[1]), near, near, far, far);
	}

	/** 立った面。 */
	private void sheet(Zone z, double yaw, double f, double s0, double s1, double y0, double y1, int low, int high) {
		double[] a = at(z, yaw, f, s0), b = at(z, yaw, f, s1);
		ink.quad(p(a[0], z.y() + y0, a[1]), p(b[0], z.y() + y0, b[1]), p(b[0], z.y() + y1, b[1]), p(a[0], z.y() + y1, a[1]), low, low, high, high);
	}

	/** 前 f・横 s の水平の位置。 */
	private static double[] at(Zone z, double yaw, double f, double s) {
		double r = Math.toRadians(yaw), fx = -Math.sin(r), fz = Math.cos(r);
		return new double[] {z.x() + fx * f + fz * s, z.z() + fz * f - fx * s};
	}

	/** 奥へ流れる山形。 */
	private void chevrons(Zone z, double yaw, double length, double half, double t, int color, double alpha) {
		int n = (int) Math.max(2, length / 3.2);
		for (int i = 0; i < n; i++) {
			double f = ((i + t * 0.09) % n) / n * length, a = alpha * Math.min(1, (length - f) / 4) * Math.min(1, f / 1.5 + 0.2);
			for (int s = -1; s <= 1; s += 2) {
				double[] tip = at(z, yaw, f + 1.1, 0), out = at(z, yaw, f, s * half * 0.72), in = at(z, yaw, f + 0.55, 0), low = at(z, yaw, f - 0.55, s * half * 0.72);
				double y = z.y() + 0.09;
				ink.quad(p(tip[0], y, tip[1]), p(out[0], y, out[1]), p(low[0], y, low[1]), p(in[0], y, in[1]), argb(color, a), argb(color, a * 0.4), argb(color, a * 0.4), argb(color, a));
			}
		}
	}

	/** カメラを向いた帯。 */
	private void beam(double[] a, double[] b, double width, int ca, int cb) {
		double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], mx = (a[0] + b[0]) / 2, my = (a[1] + b[1]) / 2, mz = (a[2] + b[2]) / 2;
		double sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx, len = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (len < 1.0e-6) return;
		sx *= width / len;
		sy *= width / len;
		sz *= width / len;
		ink.quad(new double[] {a[0] + sx, a[1] + sy, a[2] + sz}, new double[] {b[0] + sx, b[1] + sy, b[2] + sz}, new double[] {b[0] - sx, b[1] - sy, b[2] - sz}, new double[] {a[0] - sx, a[1] - sy, a[2] - sz}, ca, cb, cb, ca);
	}

	/** 光る点。 */
	void glint(double x, double y, double z, double size, int rgb, double alpha) {
		double[] c = p(x, y, z);
		double len = Math.hypot(c[0], c[2]);
		double rx = len < 1.0e-6 ? 1 : -c[2] / len, rz = len < 1.0e-6 ? 0 : c[0] / len;
		double d = Math.sqrt(c[0] * c[0] + c[1] * c[1] + c[2] * c[2]);
		double ux = -rz * c[1] / Math.max(1.0e-6, d), uy = len / Math.max(1.0e-6, d), uz = rx * c[1] / Math.max(1.0e-6, d);
		int core = argb(rgb, alpha), rim = argb(rgb, 0);
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * 2 * i / 8, b = Math.PI * 2 * (i + 1) / 8;
			double[] v = {c[0] + (rx * Math.cos(a) + ux * Math.sin(a)) * size, c[1] + uy * Math.sin(a) * size, c[2] + (rz * Math.cos(a) + uz * Math.sin(a)) * size};
			double[] w = {c[0] + (rx * Math.cos(b) + ux * Math.sin(b)) * size, c[1] + uy * Math.sin(b) * size, c[2] + (rz * Math.cos(b) + uz * Math.sin(b)) * size};
			ink.quad(c, v, w, c, core, rim, rim, core);
		}
	}

	/** 小物を置く。roll は x 軸（横）、turn は縦軸の回転（度）。 */
	private void prop(int part, double x, double y, double z, double sx, double sy, double sz, double yaw, double roll) {
		double a = Math.toRadians(-yaw), b = Math.toRadians(roll), ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
		solid.part(props(), part, new float[] {
			(float) (ca * sx), (float) (sa * sb * sy), (float) (sa * cb * sz), (float) (x - ox),
			0, (float) (cb * sy), (float) (-sb * sz), (float) (y - oy),
			(float) (-sa * sx), (float) (ca * sb * sy), (float) (ca * cb * sz), (float) (z - oz)});
	}

	// ===== 1つの攻撃 =====

	/** bx,by,bz は親方の足元、tall は投げる高さ。 */
	void draw(Zone z, double t, double bx, double by, double bz, double tall) {
		double k = Math.max(0, Math.min(1, t / Math.max(1, z.start()))), left = z.start() - t;
		boolean before = left > 0;
		// 直前は白く瞬く
		boolean hot = left <= 6;
		double flash = before && hot && ((int) (left / 1.5) & 1) == 0 ? 0.25 : 0;
		int color = blend(blend(AMBER, RED, k), WHITE, flash);
		double after = Math.max(0, 1 - Math.max(0, t - z.end()) / 10);
		double y = z.y() + 0.07;
		switch (z.shape()) {
			case DISC -> disc(z, t, k, before, color, after, y, bx, by, bz, tall);
			case LANE -> lane(z, t, k, before, color, after);
			case FAN -> {
				double yaw = z.yawAt(t);
				for (int s = 0; s < (z.has(Zone.TWIN) ? 2 : 1); s++, yaw += 180) {
					if (before) {
						fan(z.x(), y, z.z(), yaw, z.b(), z.c(), z.a(), argb(color, 0.1), argb(color, 0.28));
						fan(z.x(), y + 0.01, z.z(), yaw, z.b(), z.c(), z.c() + (z.a() - z.c()) * k, argb(color, 0.1), argb(color, 0.4));
						fan(z.x(), y + 0.02, z.z(), yaw, z.b(), z.a() - 0.18, z.a(), argb(color, 0.9), argb(color, 0.9));
						if (z.speed() != 0) {
							// 回る向き
							double dir = Math.signum(z.speed());
							for (int i = 1; i <= 3; i++) fan(z.x(), y, z.z(), yaw + dir * (z.b() + i * 13), 4, z.a() * 0.4, z.a() * 0.9, argb(AMBER, 0), argb(AMBER, 0.45 - i * 0.1));
						}
					} else if (z.speed() != 0) {
						flame(z, yaw, t, after);
					} else {
						// 薙いだ跡
						for (int i = 0; i < 3; i++) fan(z.x(), z.y() + 1.0 + i * 0.7, z.z(), yaw, z.b(), z.a() * 0.45, z.a(), argb(WHITE, 0), argb(WHITE, 0.55 * after * (1 - i * 0.25)));
					}
				}
			}
			case RING -> {
				if (before) {
					if (left < 24) for (int i = 0; i < 3; i++) {
						double r = z.c() + ((t * 0.05 + i / 3.0) % 1) * 5;
						ring(z.x(), y, z.z(), r, r + 0.35, argb(color, 0.45), argb(color, 0));
					}
				} else {
					double r = z.c() + z.travel(t), a = Math.min(1, (z.a() - r) / 4);
					if (r > z.a()) return;
					ring(z.x(), y, z.z(), Math.max(0, r - 2.6), r, argb(RED, 0), argb(AMBER, 0.6 * a));
					fence(z.x(), z.y(), z.y() + 0.85, z.z(), r, argb(WHITE, 0.95 * a), argb(AMBER, 0.12 * a));
					fence(z.x(), z.y(), z.y() + 0.5, z.z(), r - 0.35, argb(FLAME, 0.7 * a), argb(RED, 0));
				}
			}
			case WALL -> wall(z, t, k, before, left);
			case BAR -> bar(z, t, before, color, after);
			case BALL -> {
				double[] c = z.ball(t), e = z.ball(z.start() + z.a() / Math.max(0.01, z.speed()));
				if (before) {
					double[] n = z.ball(z.start() + 9 / Math.max(0.01, z.speed()));
					beam(p(z.x(), z.y(), z.z()), p(n[0], n[1], n[2]), 0.05 + 0.07 * k, argb(color, 0.75), argb(color, 0));
					glint(z.x(), z.y(), z.z(), 0.3 + z.b() * k, color, 0.4 * k);
				} else if (z.travel(t) < z.a()) {
					int glow = z.look() == Look.LANTERN ? 0x60F0A0 : AMBER;
					double[] o = z.ball(Math.max(z.start(), t - 5));
					beam(p(o[0], o[1], o[2]), p(c[0], c[1], c[2]), z.b() * 0.7, argb(glow, 0), argb(glow, 0.55));
					glint(c[0], c[1], c[2], z.b() * 2.1, glow, 0.5);
					prop(z.look() == Look.LANTERN ? LAMP : BEAD, c[0], c[1], c[2], z.b(), z.b(), z.b(), z.yaw(), z.travel(t) * 70);
				} else {
					double k2 = (t - z.start() - z.a() / z.speed()) / 8;
					if (k2 < 1) glint(e[0], e[1], e[2], z.b() * (1.5 + 2 * k2), WHITE, 0.7 * (1 - k2));
				}
			}
		}
	}

	private void disc(Zone z, double t, double k, boolean before, int color, double after, double y, double bx, double by, double bz, double tall) {
		double x = z.x(), zz = z.z(), r = z.a();
		boolean wide = r > 15;
		if (z.look() == Look.FIRE) {
			if (t < z.start() - 8) return;
			double a = Math.min(1, (t - z.start() + 8) / 8) * after;
			ring(x, y, zz, 0, r, argb(FLAME, 0.55 * a), argb(RED, 0.25 * a));
			for (int i = 0; i < 9; i++) {
				double an = i * 2.4, d = Math.sqrt((i + 0.5) / 9) * r * 0.85, h = 0.5 + 0.35 * Math.sin(t * 0.5 + i * 1.7);
				tongue(x + Math.cos(an) * d, z.y(), zz + Math.sin(an) * d, 0.32, h + 0.35, a * 0.85);
			}
			return;
		}
		if (before) {
			ring(x, y, zz, 0, r, argb(color, wide ? 0.1 : 0.14), argb(color, wide ? 0.16 : 0.24));
			ring(x, y + 0.01, zz, Math.max(z.b(), r * k - (wide ? 6 : r * 0.7)), Math.max(z.b() + 0.05, r * k), argb(color, 0), argb(color, 0.55));
			ring(x, y + 0.02, zz, r - 0.16, r, argb(color, 0.95), argb(color, 0.95));
			if (z.b() > 0) {
				ring(x, y + 0.03, zz, z.b() - 0.25, z.b(), argb(SAFE, 0.95), argb(SAFE, 0.95));
				ring(x, y + 0.03, zz, 0, z.b(), argb(SAFE, 0.12), argb(SAFE, 0.3));
			}
			if (z.look() == Look.TEA) {
				// 湯がにじむ
				for (int i = 0; i < 5; i++) ring(x, y + 0.02, zz, r * ((k * 1.4 + i * 0.2) % 1), r * ((k * 1.4 + i * 0.2) % 1) + 0.4, argb(TEA, 0.5), argb(TEA, 0));
			} else if (z.look() == Look.SOUND) {
				// 息を吸うように、輪が中へ縮む
				for (int i = 0; i < 4; i++) {
					double q = 1 - (t * 0.02 + i * 0.25) % 1;
					fence(x, z.y() + 3 + q * 2, z.y() + 3.3 + q * 2, zz, 2 + q * 16, argb(STEAM, 0.5 * (1 - q)), argb(STEAM, 0.1));
				}
			}
			if (z.has(Zone.LOB)) {
				double q = (t - z.start() + 14) / 14;
				if (q > 0) {
					double px = bx + (x - bx) * q, pz = bz + (zz - bz) * q, py = (by + tall) * (1 - q) + (z.y() + 0.6) * q + 4 * q * (1 - q) * 5;
					if (z.look() == Look.PAPER) prop(SLIP, px, py, pz, 1.1, 1.1, 1.1, t * 24, q * 200);
					else {
						prop(COAL, px, py, pz, 1.1, 1.1, 1.1, t * 20, t * 30);
						glint(px, py, pz, 1.6, FLAME, 0.6);
					}
				}
			}
			return;
		}
		double e = Math.min(1, (t - z.start()) / 7), a = 1 - e;
		int burst = z.look() == Look.COAL ? FLAME : z.look() == Look.STEAM || z.look() == Look.SOUND ? STEAM : WHITE;
		if (z.look() == Look.TEA) {
			double rise = Math.min(1, (t - z.start()) / 4), level = z.y() + 0.12 + 0.5 * rise * after;
			ring(x, level, zz, 0, r, argb(TEA, 0.5 * after), argb(TEA, 0.6 * after));
			for (int i = 0; i < 9; i++) {
				double q = (t * 0.035 + i / 9.0) % 1;
				fence(x, level, level + 0.35, zz, r * q + 0.5, argb(0xE8FFD0, 0.6 * after * (1 - q * 0.5)), argb(TEA, 0));
			}
			return;
		}
		if (z.look() == Look.SOUND) {
			double q = (t - z.start()) * 4;
			for (int i = 0; i < 4; i++) {
				double rr = q - i * 2.2;
				if (rr > 1 && rr < r) fence(x, z.y(), z.y() + 7, zz, rr, argb(STEAM, 0.55 * (1 - rr / r)), argb(STEAM, 0));
			}
			return;
		}
		if (a > 0) {
			ring(x, y, zz, 0, r, argb(burst, 0.8 * a), argb(RED, 0.5 * a));
			fence(x, z.y(), z.y() + (z.look() == Look.STEAM ? 3.4 : 2.2) * (0.4 + e), zz, r * (0.5 + 0.55 * e), argb(burst, 0.75 * a), argb(burst, 0));
		}
		if (z.look() == Look.PAPER && after > 0) prop(SLIP, x, z.y() + 1.1, zz, 1.1, 1.1, 1.1, 35, 6);
	}

	/** 炎の舌。 */
	private void tongue(double x, double y, double z, double w, double h, double a) {
		double[] c = p(x, y, z);
		double len = Math.max(1.0e-6, Math.hypot(c[0], c[2])), rx = -c[2] / len * w, rz = c[0] / len * w;
		double[] top = {c[0], c[1] + h, c[2]}, l = {c[0] - rx, c[1] + h * 0.25, c[2] - rz}, r = {c[0] + rx, c[1] + h * 0.25, c[2] + rz};
		ink.quad(c, r, top, l, argb(0xFFD060, a), argb(FLAME, a * 0.8), argb(RED, 0), argb(FLAME, a * 0.8));
	}

	/** 回る火炎。 */
	private void flame(Zone z, double yaw, double t, double a) {
		for (int i = 0; i < 4; i++) {
			double h = 0.35 + i * 0.95;
			fan(z.x(), z.y() + h, z.z(), yaw, z.b() * (1 - i * 0.14), z.c(), z.a() * 0.55, argb(0xFFE090, 0.6 * a), argb(FLAME, 0.42 * a));
			fan(z.x(), z.y() + h, z.z(), yaw, z.b() * (1 - i * 0.1), z.a() * 0.55, z.a() * (1 - i * 0.06), argb(FLAME, 0.42 * a), argb(RED, 0.05 * a));
		}
		for (int i = 0; i < 26; i++) {
			double q = (t * 0.045 + i * 0.381) % 1, side = Math.sin(i * 12.9) * z.b() * 0.9;
			double[] c = at(z, yaw + side, z.c() + q * (z.a() - z.c()), 0);
			tongue(c[0], z.y() + 0.2 + (i % 4) * 0.7 * q, c[1], 0.35 + 0.8 * q, 0.9 + 1.6 * q, a * (1 - q) * 0.9);
		}
		fan(z.x(), z.y() + 0.08, z.z(), yaw, z.b(), z.c(), z.a(), argb(RED, 0.5 * a), argb(RED, 0.3 * a));
	}

	private void lane(Zone z, double t, double k, boolean before, int color, double after) {
		double half = z.b(), length = z.a(), yaw = z.yaw();
		if (before) {
			strip(z, yaw, 0, length, -half, half, 0.07, argb(color, 0.2), argb(color, 0.14));
			strip(z, yaw, 0, length * k, -half, half, 0.08, argb(color, 0.1), argb(color, 0.4));
			for (int s = -1; s <= 1; s += 2) strip(z, yaw, 0, length, s * half, s * (half - 0.16), 0.09, argb(color, 0.95), argb(color, 0.7));
			chevrons(z, yaw, length, half, t * (z.speed() != 0 ? 2 : 1), color, 0.8);
			if (z.look() == Look.TRAIN) {
				// 線路
				for (int i = 0; i < (int) (length / 2); i++) strip(z, yaw, i * 2 + 0.6, i * 2 + 1.0, -half * 0.55, half * 0.55, 0.08, argb(0xC4983E, 0.4), argb(0xC4983E, 0.4));
				for (int s = -1; s <= 1; s += 2) strip(z, yaw, 0, length, s * half * 0.36, s * half * 0.42, 0.1, argb(WHITE, 0.6), argb(WHITE, 0.6));
			}
			return;
		}
		if (z.look() == Look.TRAIN) {
			double head = z.travel(t);
			if (head > length + 17) return;
			// 両端の壁から出て壁へ消える
			double[] c = at(z, yaw, head, 0);
			double w = half / 1.75;
			prop(TRAIN, c[0], z.y() + 0.05, c[1], w, 1.12, 1, yaw, 0);
			for (int s = -1; s <= 1; s += 2) strip(z, yaw, Math.max(0, head - 1), Math.min(length, head + 13), s * half * 0.2, s * half * 1.1, 0.1, argb(0xFFE9A8, 0.6), argb(0xFFE9A8, 0));
			for (int i = 0; i < 6; i++) {
				double[] s = at(z, yaw, head - 1.5 - i * 2.2, Math.sin(t * 0.3 + i) * 0.4);
				glint(s[0], z.y() + 5.2 + i * 0.35, s[1], 0.9 + i * 0.35, STEAM, 0.35 - i * 0.05);
			}
			strip(z, yaw, Math.max(0, head - 16), Math.min(length, Math.max(0, head)), -half, half, 0.07, argb(RED, 0.3), argb(RED, 0.5));
			return;
		}
		if (z.speed() != 0) {
			double head = Math.min(length, z.travel(t));
			double a = Math.max(0, Math.min(1, (length - head) / 3 + 0.3)) * after;
			strip(z, yaw, Math.max(0, head - 7), head, -half, half, 0.08, argb(WHITE, 0), argb(AMBER, 0.6 * a));
			for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) {
				double[] c0 = at(z, yaw, Math.max(0, head - 8), s * (half * 0.7 + i * 0.2)), c1 = at(z, yaw, head, s * (half * 0.7 + i * 0.2));
				beam(p(c0[0], z.y() + 0.6 + i * 1.2, c0[1]), p(c1[0], z.y() + 0.6 + i * 1.2, c1[1]), 0.08, argb(WHITE, 0), argb(WHITE, 0.6 * a));
			}
			return;
		}
		double e = Math.min(1, (t - z.start()) / 8);
		strip(z, yaw, 0, length, -half, half, 0.08, argb(WHITE, 0.8 * (1 - e)), argb(RED, 0.6 * (1 - e)));
		for (int s = -1; s <= 1; s += 2) {
			double[] a = at(z, yaw, 1, s * half * (1 + e * 0.3)), b = at(z, yaw, length, s * half * (1 + e * 0.3));
			ink.quad(p(a[0], z.y(), a[1]), p(b[0], z.y(), b[1]), p(b[0], z.y() + 1.6 * e + 0.3, b[1]), p(a[0], z.y() + 1.6 * e + 0.3, a[1]), argb(AMBER, 0.7 * (1 - e)), argb(AMBER, 0.7 * (1 - e)), argb(RED, 0), argb(RED, 0));
		}
	}

	private void wall(Zone z, double t, double k, boolean before, double left) {
		boolean high = z.lo() > 0.5;
		int color = high ? SKY : AMBER;
		double half = z.b(), yaw = z.yaw();
		if (before) {
			if (left > 30) return;
			double a = 1 - left / 30;
			strip(z, yaw, 0, 3 + 4 * a, -half, half, 0.08, argb(color, 0.6 * a), argb(color, 0));
			chevrons(z, yaw, 14, half * 0.5, t * 2, color, 0.7 * a);
			return;
		}
		double d = z.travel(t);
		if (d > z.a()) return;
		double a = Math.min(1, Math.min(d / 3 + 0.2, (z.a() - d) / 3));
		double lo = Math.max(0.05, z.lo()), hi = z.hi();
		strip(z, yaw, Math.max(0, d - 3), d, -half, half, 0.08, argb(color, 0), argb(color, 0.55 * a));
		strip(z, yaw, d, Math.min(z.a(), d + 5), -half, half, 0.07, argb(color, 0.3 * a), argb(color, 0));
		sheet(z, yaw, d, -half, half, lo, hi, argb(color, 0.55 * a), argb(color, 0.3 * a));
		// 珠の列と、それを通す棒
		double r = (hi - lo) / 2 * (high ? 0.95 : 1.1), y = (lo + hi) / 2;
		int n = (int) (half * 2 / (r * 2.1));
		for (int i = 0; i < n; i++) {
			double[] c = at(z, yaw, d, -half + (i + 0.5) * half * 2 / n);
			prop(BEAD, c[0], z.y() + y, c[1], r * 1.4, r, r, yaw, Math.toDegrees(d / Math.max(0.3, r)));
		}
		double[] e0 = at(z, yaw, d, -half), e1 = at(z, yaw, d, half);
		beam(p(e0[0], z.y() + hi + 0.05, e0[1]), p(e1[0], z.y() + hi + 0.05, e1[1]), 0.06, argb(WHITE, 0.8 * a), argb(WHITE, 0.8 * a));
		if (high) beam(p(e0[0], z.y() + lo, e0[1]), p(e1[0], z.y() + lo, e1[1]), 0.06, argb(WHITE, 0.8 * a), argb(WHITE, 0.8 * a));
	}

	private void bar(Zone z, double t, boolean before, int color, double after) {
		boolean high = z.lo() > 0.5;
		int c = high ? SKY : before ? color : RED;
		double lo = Math.max(0.12, z.lo()), hi = z.hi(), a = before ? 0.35 : 0.9 * after, mid = (lo + hi) / 2, dir = Math.signum(z.speed());
		double yaw = z.yawAt(t);
		for (int s = 0; s < (z.has(Zone.TWIN) ? 2 : 1); s++, yaw += 180) {
			strip(z, yaw, z.c(), z.a(), -z.b(), z.b(), 0.08, argb(c, a), argb(c, a * 0.7));
			// 回って来る側の印
			for (int i = 1; i <= 4; i++) fan(z.x(), z.y() + 0.07, z.z(), yaw + dir * i * 5, 2.5, z.c(), z.a(), argb(c, 0.05), argb(c, 0.32 - i * 0.06));
			if (before) continue;
			for (int i = 0; i < 2; i++) {
				double w = z.b() * (i == 0 ? 1 : 0.4);
				double y0 = i == 0 ? lo : mid - 0.12, y1 = i == 0 ? hi : mid + 0.12;
				int col = argb(i == 0 ? c : WHITE, a * (i == 0 ? 0.55 : 1));
				for (int side = -1; side <= 1; side += 2) {
					double[] p0 = at(z, yaw, z.c(), side * w), p1 = at(z, yaw, z.a(), side * w);
					ink.quad(p(p0[0], z.y() + y0, p0[1]), p(p1[0], z.y() + y0, p1[1]), p(p1[0], z.y() + y1, p1[1]), p(p0[0], z.y() + y1, p0[1]), col, col, col, col);
				}
				strip(z, yaw, z.c(), z.a(), -w, w, y1, col, col);
			}
		}
	}
}
