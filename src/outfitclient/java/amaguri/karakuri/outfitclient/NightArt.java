package amaguri.karakuri.outfitclient;

/** 見習い密偵・影絵師・時計職人の技の形（MC非依存）。使い方は TrickArt と同じ。gone は終わってからの tick（続いている間は負）。 */
final class NightArt extends TrickArt {
	static final int SHADE = 0x14121F, DUSK = 0x332C52, HAZE = 0x6E63A8, MOON = 0xF4ECC0, VEILED = 0xA99BFF;
	static final int TEAL = 0x3FA890, MINT = 0x8FF0D8, STEEL = 0xB9C2CE, STEEL_DARK = 0x6A7280, BRONZE = 0x9C7434, BRONZE_DARK = 0x6B4C20, IVORY = 0xF1E8D0;

	NightArt(Out out, double ox, double oy, double oz) {
		super(out, ox, oy, oz);
	}

	// ===== 部品 =====

	/** 平らな面。平面の座標から空間の点へ。 */
	private interface Plane {
		double[] at(double x, double y);
	}

	private static Plane floor(double y) {
		return (a, b) -> v(-a, y, b);
	}

	/** 立てた面。前（+z）を向く。 */
	private static Plane wall(double cx, double cy, double z) {
		return (a, b) -> v(cx + a, cy + b, z);
	}

	private void strip(Plane p, double x0, double y0, double x1, double y1, double wide, int color) {
		double dx = x1 - x0, dy = y1 - y0, n = Math.max(1.0e-6, Math.hypot(dx, dy)), a = -dy / n * wide / 2, b = dx / n * wide / 2;
		quad(p.at(x0 + a, y0 + b), p.at(x1 + a, y1 + b), p.at(x1 - a, y1 - b), p.at(x0 - a, y0 - b), color);
	}

	private void band(Plane p, double in, double ex, int n, int color) {
		for (int i = 0; i < n; i++) {
			double a = TAU * i / n, b = TAU * (i + 1) / n;
			quad(p.at(Math.cos(a) * in, Math.sin(a) * in), p.at(Math.cos(a) * ex, Math.sin(a) * ex), p.at(Math.cos(b) * ex, Math.sin(b) * ex), p.at(Math.cos(b) * in, Math.sin(b) * in), color);
		}
	}

	private void glowBand(Plane p, double in, double ex, int n, int ca, int cb) {
		for (int i = 0; i < n; i++) {
			double a = TAU * i / n, b = TAU * (i + 1) / n;
			light(p.at(Math.cos(a) * in, Math.sin(a) * in), p.at(Math.cos(a) * ex, Math.sin(a) * ex), p.at(Math.cos(b) * ex, Math.sin(b) * ex), p.at(Math.cos(b) * in, Math.sin(b) * in), ca, cb, cb, ca);
		}
	}

	/** 広がる光の輪。k は 0〜1。 */
	private void wave(double y, double radius, double k, double wide, int rgb, double a) {
		if (k <= 0 || k >= 1) return;
		double r = radius * (1 - (1 - k) * (1 - k));
		glowBand(floor(y), Math.max(0, r - wide), r, 48, alpha(rgb, 0), alpha(rgb, a * (1 - k)));
		glowBand(floor(y), r, r + 0.12, 48, alpha(rgb, a * (1 - k)), alpha(rgb, 0));
	}

	/** 歯車。平面の上に、厚みは thick だけ手前へ。 */
	private void gear(Plane p, Plane q, double cx, double cy, double r, int teeth, double turn, int color, int dark) {
		int n = teeth * 2;
		for (int i = 0; i < n; i++) {
			double a = TAU * i / n + turn, b = TAU * (i + 1) / n + turn, ra = i % 2 == 0 ? r : r * 0.82;
			double[] f0 = p.at(cx + Math.cos(a) * r * 0.42, cy + Math.sin(a) * r * 0.42), f1 = p.at(cx + Math.cos(a) * ra, cy + Math.sin(a) * ra);
			double[] f2 = p.at(cx + Math.cos(b) * ra, cy + Math.sin(b) * ra), f3 = p.at(cx + Math.cos(b) * r * 0.42, cy + Math.sin(b) * r * 0.42);
			quad(f0, f1, f2, f3, color);
			double[] g1 = q.at(cx + Math.cos(a) * ra, cy + Math.sin(a) * ra), g2 = q.at(cx + Math.cos(b) * ra, cy + Math.sin(b) * ra);
			quad(f1, g1, g2, f2, dark);
			quad(q.at(cx + Math.cos(a) * r * 0.42, cy + Math.sin(a) * r * 0.42), g1, g2, q.at(cx + Math.cos(b) * r * 0.42, cy + Math.sin(b) * r * 0.42), dark);
		}
		for (int i = 0; i < 4; i++) {
			double a = TAU * i / 4 + turn;
			strip(p, cx, cy, cx + Math.cos(a) * r * 0.46, cy + Math.sin(a) * r * 0.46, r * 0.16, color);
		}
	}

	private void floorGear(double cx, double cz, double y, double r, int teeth, double turn, int color, int dark) {
		gear(floor(y + 0.05), floor(y), -cx, cz, r, teeth, turn, color, dark);
	}

	/** 時計の針。先は細い菱形。 */
	private void hand(Plane p, double turn, double length, double wide, int color) {
		double c = Math.sin(turn), s = Math.cos(turn), l = length * 0.72;
		quad(p.at(-c * length * 0.18, -s * length * 0.18), p.at(c * l - s * wide, s * l + c * wide), p.at(c * length, s * length), p.at(c * l + s * wide, s * l - c * wide), color);
	}

	/** 回して作る形。prof は {高さ, 半径}。 */
	private void lathe(double cx, double cy, double cz, double[][] prof, int n, double leanX, double leanZ, int color, int band) {
		double[][] old = null;
		for (int i = 0; i < prof.length; i++) {
			double[][] ring = new double[n + 1][];
			for (int k = 0; k <= n; k++) {
				double a = TAU * k / n, y = prof[i][0];
				ring[k] = v(cx + Math.cos(a) * prof[i][1] + y * leanX, cy + y, cz + Math.sin(a) * prof[i][1] + y * leanZ);
			}
			if (old != null) for (int k = 0; k < n; k++) quad(old[k], ring[k], ring[k + 1], old[k + 1], i % 3 == 0 ? band : color);
			old = ring;
		}
	}

	private double far(double[] p) {
		double[] q = w(p);
		return Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2]);
	}

	// ===== 見習い密偵 =====

	/** 煙幕。縁ほど濃く、目のそばの煙は描かない（使った人の視界をふさがない）。 */
	void smoke(double t, double radius, double gone) {
		double open = 1 - Math.pow(1 - clamp(t / 7), 3), thin = gone < 0 ? 1 : 1 - clamp(gone / 12);
		if (thin <= 0) return;
		for (int i = 0; i < 74; i++) {
			// 縁は背の高い煙の壁、内側は床を這うだけ
			boolean rim = i < 50;
			double a = TAU * (rim ? i / 50.0 : rnd(i + 70)) + t * (0.006 + 0.008 * rnd(i + 20)) * (i % 2 == 0 ? 1 : -1), r = radius * (rim ? 0.8 + 0.22 * rnd(i) : 0.2 + 0.6 * rnd(i + 9)) * open;
			double high = rim ? 0.3 + 2.4 * rnd(i + 31) : 0.15 + 0.3 * rnd(i + 31), big = (rim ? 1 + 0.6 * rnd(i + 50) : 0.8) * (0.5 + 0.5 * open) * (1 + 0.08 * Math.sin(t * 0.13 + i * 2));
			double x = Math.cos(a) * r, y = high * (0.4 + 0.6 * open) + 0.15 * Math.sin(t * 0.07 + i), z = Math.sin(a) * r;
			// 目のそばほど薄く
			double near = clamp((far(v(x, y, z)) - 1.4) / 2.6);
			int shade = mix(0x4A4660, 0xC4BEDC, 0.15 + 0.7 * rnd(i + 11) * clamp(high / 2) + 0.15);
			puff(x, y, z, big, shade, (rim ? 0.62 : 0.34) * thin * near, i + t * 0.03);
		}
		// 渦を巻く筋
		for (int arm = 0; arm < 5; arm++) {
			double[][] p = new double[13][];
			double[] fat = new double[13];
			for (int i = 0; i < 13; i++) {
				double k = i / 12.0, a = arm * TAU / 5 + k * 2.4 - t * 0.06, r = radius * open * (0.35 + 0.6 * k);
				p[i] = v(Math.cos(a) * r, 0.1 + 0.9 * k * k, Math.sin(a) * r);
				fat[i] = 0.13 * Math.sin(Math.PI * k) * thin + 0.004;
			}
			for (int i = 1; i < 12; i++) puff(p[i][0], p[i][1], p[i][2], 0.3 + 0.35 * fat[i] / 0.13, 0xCFC8E6, 0.3 * thin * clamp((far(p[i]) - 1.4) / 2), i + t * 0.1);
		}
		if (t < 9) {
			// 割れた煙玉と、はじける光
			double k = t / 9;
			for (int i = 0; i < 12; i++) {
				double a = TAU * i / 12 + rnd(i), q = 0.4 + 3 * k;
				spike(v(Math.cos(a) * q * 0.6, 0.4, Math.sin(a) * q * 0.6), v(Math.cos(a) * q, 0.5 + 1.8 * k - 1.8 * k * k + rnd(i + 5) * 0.5, Math.sin(a) * q), v(0, 0.1, 0), 0.09 * (1 - k), i % 3 == 0 ? GOLD : 0x4A4560);
			}
			star(0, 0.7, 0, 2.4 * (1 - k), 0xE8E0FF, 0.9 * (1 - k));
		}
		wave(0.06, radius * 1.15, t / 12, 1.4, 0xD8D0FF, 0.8);
		glowBand(floor(0.05), radius * open - 0.22, radius * open, 48, alpha(VEILED, 0), alpha(VEILED, 0.35 * thin));
	}

	/** おとりのからくり。提灯を振って踊り、音の輪で呼ぶ。left は残り tick。 */
	void decoy(double t, double left, double lure, double gone) {
		if (gone >= 0) return;
		double pop = t < 8 ? smooth(t / 5) * (1 + 0.35 * Math.sin(Math.min(1, t / 8) * Math.PI)) : 1, hurry = 1 - clamp(left / 40);
		double beat = t * (0.3 + 0.5 * hurry), sway = 0.22 * Math.sin(beat), hop = 0.09 * Math.abs(Math.sin(beat)), shake = hurry * 0.04 * Math.sin(t * 3);
		int coat = mix(0x2F2A44, 0xC23A2C, hurry * (0.5 + 0.5 * Math.sin(t * 1.2)));
		// 箱から飛び出すばね
		box(-0.36, 0, -0.36, 0.36, 0.26, 0.36, 0x7A2E28);
		box(-0.4, 0.22, -0.4, 0.4, 0.3, 0.4, GOLD);
		double[][] coil = new double[25][];
		double[] wire = new double[25];
		for (int i = 0; i < 25; i++) {
			double k = i / 24.0;
			coil[i] = v(Math.cos(i * 1.05) * 0.15 + sway * k * 0.4, 0.28 + 0.44 * k * pop + hop * k, Math.sin(i * 1.05) * 0.15);
			wire[i] = 0.022;
		}
		tube(coil, wire, 4, STEEL, STEEL_DARK);
		double y = 0.72 * pop + hop, lx = sway * 0.4 + shake;
		// 胴（羽織を開いた形）と襟
		lathe(lx, y, 0, new double[][] {{0, 0.4}, {0.1, 0.36}, {0.45, 0.24}, {0.58, 0.16}}, 10, sway * 0.35, 0, coat, mix(coat, 0, 0.3));
		double hx = lx + sway * 0.24, hy = y + 0.6;
		tube(new double[][] {v(hx - 0.01, hy - 0.06, 0), v(hx + 0.02, hy + 0.04, 0)}, new double[] {0.15, 0.15}, 8, SEAL, SEAL);
		// 頭と、白い仮面、山高帽
		ball(hx, hy + 0.22, 0, 0.23, 1, WOOD, 0xD9B580);
		quad(v(hx - 0.17, hy + 0.32, 0.2), v(hx + 0.17, hy + 0.32, 0.2), v(hx + 0.12, hy + 0.1, 0.235), v(hx - 0.12, hy + 0.1, 0.235), IVORY);
		for (int s = -1; s <= 1; s += 2) quad(v(hx + s * 0.04, hy + 0.25, 0.245), v(hx + s * 0.13, hy + 0.28, 0.232), v(hx + s * 0.12, hy + 0.22, 0.24), v(hx + s * 0.05, hy + 0.21, 0.248), 0x1A1420);
		quad(v(hx - 0.06, hy + 0.155, 0.25), v(hx + 0.06, hy + 0.17, 0.25), v(hx + 0.05, hy + 0.14, 0.252), v(hx - 0.04, hy + 0.13, 0.252), SEAL);
		lathe(hx, hy + 0.38, 0, new double[][] {{0, 0.34}, {0.03, 0.34}, {0.031, 0.21}, {0.34, 0.23}, {0.36, 0}}, 12, sway * 0.25, 0, 0x211C30, 0x211C30);
		lathe(hx + sway * 0.02, hy + 0.42, 0, new double[][] {{0, 0.225}, {0.07, 0.228}}, 12, sway * 0.25, 0, GOLD, GOLD);
		// 腕。右は手を振り、左は提灯を掲げる
		for (int s = -1; s <= 1; s += 2) {
			double lift = s > 0 ? 0.55 + 0.35 * Math.sin(beat * 2) : 0.75 + 0.12 * Math.sin(beat);
			double[] a = v(lx + s * 0.2, y + 0.46, 0), b = v(lx + s * 0.44, y + 0.42 + lift * 0.25, 0.1), c = v(lx + s * (0.52 + 0.12 * Math.sin(beat * 2)), y + 0.42 + lift * 0.62, 0.16);
			tube(new double[][] {a, b}, new double[] {0.06, 0.05}, 6, coat, coat);
			tube(new double[][] {b, c}, new double[] {0.05, 0.035}, 6, WOOD, WOOD);
			ball(c[0], c[1], c[2], 0.07, 1, IVORY, IVORY);
			if (s < 0) {
				double g = c[1] - 0.42;
				beam(c, v(c[0], g + 0.16, c[2]), 0.02, 0x2A2230);
				lathe(c[0], g - 0.17, c[2], new double[][] {{0, 0.07}, {0.06, 0.15}, {0.17, 0.18}, {0.28, 0.15}, {0.34, 0.07}}, 10, 0, 0, 0xFFC46A, 0xE88A3A);
				star(c[0], g, c[2], 0.85 + 0.1 * Math.sin(t * 0.7), 0xFFB050, 0.75);
			}
		}
		// 上から吊る糸
		light(v(hx - 0.012, hy + 0.7, 0), v(hx + 0.012, hy + 0.7, 0), v(hx + 0.01, hy + 3.4, 0), v(hx - 0.01, hy + 3.4, 0), alpha(MOON, 0.7), alpha(MOON, 0.7), alpha(MOON, 0), alpha(MOON, 0));
		// 呼び声の輪
		for (int i = 0; i < 2; i++) wave(0.07 + 0.01 * i, lure, ((t + i * 10) % 40) / 40, 0.9, hurry > 0 ? 0xFF7050 : 0xFFD080, 0.42);
		if (t < 8) star(0, 1, 0, 2.2 * (1 - t / 8), MOON, 0.9 * (1 - t / 8));
	}

	/** かぎ縄。原点はかぎの刺さった所、hand は手元（原点から）、向きは飛んで行く方。 */
	void wire(double t, double[] hand, double pitch) {
		double fade = 1 - clamp((t - 14) / 6);
		if (fade <= 0) return;
		double len = Math.sqrt(hand[0] * hand[0] + hand[1] * hand[1] + hand[2] * hand[2]);
		double[] d = unit(hand), side = unit(cross(d, v(0, 1, 0.01))), up = cross(side, d);
		int n = 18;
		double[][] p = new double[n + 1][], q = new double[n + 1][];
		double[] a = new double[n + 1], b = new double[n + 1];
		double ring = Math.exp(-t * 0.22) * Math.min(0.5, len * 0.05);
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n, wob = ring * Math.sin(Math.PI * k) * Math.sin(k * 14 - t * 2.4);
			double turn = k * len * 2.2 + t * 0.6;
			double[] c = add(add(add(v(0, 0, 0), hand, k), up, wob), side, wob * 0.6);
			p[i] = add(add(c, up, 0.035 * Math.cos(turn)), side, 0.035 * Math.sin(turn));
			q[i] = add(add(c, up, -0.035 * Math.cos(turn)), side, -0.035 * Math.sin(turn));
			a[i] = b[i] = 0.032 * fade;
		}
		tube(p, a, 5, ROPE, 0xA88F5C);
		tube(q, b, 5, 0xA88F5C, ROPE);
		// 三本爪のかぎ
		tube(new double[][] {add(v(0, 0, 0), d, 0.42), add(v(0, 0, 0), d, 0.12)}, new double[] {0.06, 0.085}, 6, BRASS, BRONZE_DARK);
		for (int i = 0; i < 3; i++) {
			double w = TAU * i / 3 + 0.5;
			double[] o = add(add(v(0, 0, 0), up, Math.cos(w)), side, Math.sin(w));
			tube(new double[][] {add(v(0, 0, 0), d, 0.16), add(add(v(0, 0, 0), d, 0.3), o, 0.24), add(add(v(0, 0, 0), d, 0.08), o, 0.36), add(add(v(0, 0, 0), d, -0.08), o, 0.27)}, new double[] {0.05, 0.05, 0.036, 0.004}, 5, BRASS, GOLD);
		}
		if (t < 10) {
			double k = t / 10;
			star(d[0] * 0.2, d[1] * 0.2, d[2] * 0.2, 1.5 * (1 - k), 0xFFE0A0, 1 - k);
			for (int i = 0; i < 12; i++) {
				double w = TAU * i / 12 + rnd(i);
				double[] o = unit(add(add(add(v(0, 0, 0), up, Math.cos(w)), side, Math.sin(w)), d, 0.5));
				spike(add(v(0, 0, 0), o, 0.2 + 1.1 * k), add(v(0, 0, 0), o, 0.55 + 1.7 * k), v(0, -0.3 * k, 0), 0.05 * (1 - k), i % 2 == 0 ? GOLD : IVORY);
			}
			// 風を切る輪
			for (int i = 1; i <= 4; i++) {
				double[] c = add(v(0, 0, 0), hand, i / 5.0);
				double r = 0.25 + 0.7 * k;
				for (int j = 0; j < 16; j++) {
					double x = TAU * j / 16, y = TAU * (j + 1) / 16;
					light(add(add(c, up, Math.cos(x) * r), side, Math.sin(x) * r), add(add(c, up, Math.cos(y) * r), side, Math.sin(y) * r), add(add(c, up, Math.cos(y) * r * 0.8), side, Math.sin(y) * r * 0.8),
						add(add(c, up, Math.cos(x) * r * 0.8), side, Math.sin(x) * r * 0.8), alpha(0xD8E8FF, 0.6 * (1 - k)), alpha(0xD8E8FF, 0.6 * (1 - k)), 0xD8E8FF, 0xD8E8FF);
				}
			}
		}
	}

	/** 床いっぱいの文字盤。sec は秒針の進み（刻む）、back は逆回し。 */
	private void dial(Plane p, double r, double hour, double minute, double show, int rim, int mark, int glow, double a) {
		if (show <= 0.01) return;
		double q = r * show;
		band(p, q * 0.965, q, 64, rim);
		band(p, q * 0.70, q * 0.715, 48, rim);
		for (int i = 0; i < 60; i++) {
			double w = TAU * i / 60, c = Math.sin(w), s = Math.cos(w);
			if (i % 5 != 0) strip(p, c * q * 0.92, s * q * 0.92, c * q * 0.965, s * q * 0.965, r * 0.006 + 0.015, rim);
			else strip(p, c * q * (i % 15 == 0 ? 0.76 : 0.82), s * q * (i % 15 == 0 ? 0.76 : 0.82), c * q * 0.95, s * q * 0.95, r * (i % 15 == 0 ? 0.034 : 0.02) + 0.02, mark);
		}
		if (r > 4) for (int i = 0; i < 12; i++) {
			double w = TAU * i / 12, c = Math.sin(w), z = Math.cos(w);
			strip(p, c * q * 0.36, z * q * 0.36, c * q * (i % 3 == 0 ? 0.5 : 0.44), z * q * (i % 3 == 0 ? 0.5 : 0.44), r * 0.02, mark);
		}
		hand(p, hour, q * 0.5, r * 0.03 + 0.03, mark);
		hand(p, minute, q * 0.8, r * 0.018 + 0.025, mark);
		band(p, 0, r * 0.045 + 0.04, 12, rim);
		glowBand(p, q * 0.88, q, 64, alpha(glow, 0), alpha(glow, a));
		glowBand(p, q, q * 1.03, 64, alpha(glow, a), alpha(glow, 0));
	}

	/** 時の淀み。床が大時計になり、歯車と砂粒が宙に止まる。 */
	void stagnate(double t, double radius, double left, double gone) {
		double open = smooth(t / 8), shut = gone < 0 ? 1 : 1 - smooth(gone / 10), show = open * shut;
		if (show <= 0.01) return;
		// 針は、はじめに大きく回ってから、つかえながらゆっくり進む
		double tick = Math.floor(t / 20), ease = smooth((t % 20) / 3), minute = -9 * (1 - open) + (tick + ease) * TAU / 60, hour = -2 * (1 - open) + 0.9 + minute / 12;
		dial(floor(0.05), radius, hour, minute, show, TEAL, 0xCFEFE4, MINT, 0.5 * show);
		for (int i = 0; i < 6; i++) {
			double a = TAU * i / 6 + 0.3, r = radius * (i % 2 == 0 ? 0.42 : 0.58) * show, turn = (tick + ease) * 0.13 * (i % 2 == 0 ? 1 : -1);
			floorGear(Math.cos(a) * r, Math.sin(a) * r, 0.02, radius * (i % 2 == 0 ? 0.13 : 0.09), i % 2 == 0 ? 12 : 9, turn, BRONZE, BRONZE_DARK);
		}
		// 宙で止まりかけた歯車・ネジ・砂粒
		for (int i = 0; i < 12; i++) {
			double a = TAU * i / 12 + 0.2 * rnd(i), r = radius * (0.5 + 0.42 * rnd(i + 3)) * show, y = (0.8 + 1.9 * rnd(i + 6)) * show + 0.05 * Math.sin(t * 0.05 + i);
			double cx = Math.cos(a) * r, cz = Math.sin(a) * r, turn = t * 0.012 * (i % 2 == 0 ? 1 : -1), face = a + 0.5;
			if (far(v(cx, y, cz)) < 1.6) continue;
			double c = Math.cos(face), s = Math.sin(face), g = 0.24 + 0.16 * rnd(i + 9);
			gear((x, h) -> v(cx + x * c + 0.03 * s, y + h, cz + x * s - 0.03 * c), (x, h) -> v(cx + x * c - 0.03 * s, y + h, cz + x * s + 0.03 * c), 0, 0, g, 8, turn, i % 3 == 0 ? TEAL : BRASS, BRONZE_DARK);
		}
		for (int i = 0; i < 40; i++) {
			double a = TAU * rnd(i + 100), r = radius * Math.sqrt(rnd(i + 200)) * show, y = 0.3 + 2.8 * rnd(i + 300) - 0.0015 * t;
			star(Math.cos(a) * r, y, Math.sin(a) * r, 0.09, MINT, 0.5 * show * (0.6 + 0.4 * Math.sin(t * 0.08 + i)));
		}
		// 縁に立つ光の壁
		for (int i = 0; i < 48; i++) {
			double a = TAU * i / 48, b = TAU * (i + 1) / 48, r = radius * show, h = 0.9 + 0.25 * Math.sin(i * 1.7 + t * 0.06);
			int low = alpha(MINT, 0.26 * show), top = alpha(MINT, 0);
			light(ray(a, r, 0.05), ray(b, r, 0.05), ray(b, r, h), ray(a, r, h), low, low, top, top);
		}
		wave(0.09, radius * 1.1, t / 14, 2.4, MINT, 1);
		if (gone >= 0) wave(0.09, radius, gone / 10, 1.6, MINT, 0.7);
	}

	// ===== 影絵師 =====

	/** 影渡りの道。原点は元いた所、+z へ length、着く先は dy だけ高い。 */
	void step(double t, double length, double dy) {
		double head = clamp(t / 5), tail = clamp((t - 6) / 12);
		int n = 16;
		if (tail < 1) {
			double[] pl = null, pr = null;
			for (int i = 0; i <= n; i++) {
				double k = tail + (head - tail) * i / n, z = length * k, y = dy * k + 0.06, wide = (0.55 + 0.16 * Math.sin(k * 20 - t)) * Math.sin(Math.PI * clamp(0.08 + 0.9 * (i / (double) n))) * (1 - tail * 0.5);
				double x = 0.3 * Math.sin(k * length * 0.7 + t * 0.4) * Math.sin(Math.PI * k);
				double[] l = v(x + wide, y, z), r = v(x - wide, y, z);
				if (pl != null) {
					quad(pl, l, r, pr, i % 3 == 0 ? DUSK : SHADE);
				}
				pl = l;
				pr = r;
			}
			// 道から立つ影の蝶
			for (int i = 0; i < 9; i++) {
				double k = (i + 0.5) / 9;
				if (k > head || k < tail - 0.15) continue;
				double age = t - k * 5, x = 0.7 * Math.sin(i * 2.4) * clamp(age / 8), y = dy * k + 0.3 + 0.16 * age + 0.1 * Math.sin(age + i);
				moth(x, y, length * k, i * 1.3 + t * 0.1, Math.abs(Math.sin(age * 0.9 + i)), 0.26 * (1 - clamp((age - 8) / 12)), i % 2 == 0 ? SHADE : DUSK);
			}
		}
		if (t > 3 && t < 22) {
			// 着いた所で、影が花のように開いてから沈む
			double k = (t - 3) / 19, h = Math.sin(Math.PI * Math.sqrt(k)) * 1.7;
			for (int i = 0; i < 12; i++) {
				double a = TAU * i / 12 + t * 0.09, c = Math.cos(a), s = Math.sin(a), q = 0.45 + 1.1 * k;
				spike(v(c * 0.4, dy, length + s * 0.4), v(c * q - s * 0.5, dy + h * (0.6 + 0.4 * rnd(i)), length + s * q + c * 0.5), v(c * 0.3, 0, s * 0.3), 0.17 * (1 - k * 0.6), i % 3 == 0 ? HAZE : i % 3 == 1 ? DUSK : SHADE);
			}
			at0(length, dy, k);
		}
	}

	private void at0(double z, double y, double k) {
		int a = alpha(VEILED, 0.7 * (1 - k)), b = alpha(VEILED, 0);
		double r = 0.5 + 2.2 * k;
		for (int i = 0; i < 28; i++) {
			double p = TAU * i / 28, q = TAU * (i + 1) / 28;
			light(v(Math.cos(p) * (r - 0.6), y + 0.07, z + Math.sin(p) * (r - 0.6)), v(Math.cos(q) * (r - 0.6), y + 0.07, z + Math.sin(q) * (r - 0.6)), v(Math.cos(q) * r, y + 0.07, z + Math.sin(q) * r), v(Math.cos(p) * r, y + 0.07, z + Math.sin(p) * r), b, b, a, a);
		}
	}

	/** 影の蝶。flap は羽の開き 0〜1。 */
	private void moth(double x, double y, double z, double face, double flap, double size, int color) {
		if (size <= 0.01) return;
		double c = Math.cos(face), s = Math.sin(face);
		for (int e = -1; e <= 1; e += 2) {
			double lift = 0.9 * flap, out = 1 - 0.55 * flap;
			double[] root = v(x, y, z), tip = v(x + (e * out * c - 0.7 * s) * size, y + lift * size, z + (e * out * s + 0.7 * c) * size);
			double[] mid = v(x + (e * out * 0.95 * c + 0.1 * s) * size, y + lift * size * 0.8, z + (e * out * 0.95 * s - 0.1 * c) * size), low = v(x + (e * out * 0.5 * c + 0.75 * s) * size, y + lift * size * 0.3, z + (e * out * 0.5 * s - 0.75 * c) * size);
			quad(root, tip, mid, low, color);
		}
	}

	/** 切り絵の密偵の外形（右半分。上から）。{横, 高さ}。 */
	private static final double[][] CUT = {{0, 2.18}, {0.17, 2.18}, {0.17, 1.92}, {0.34, 1.9}, {0.34, 1.84}, {0.17, 1.82}, {0.2, 1.62}, {0.14, 1.48}, {0.42, 1.38}, {0.6, 0.92}, {0.52, 0.86}, {0.4, 1.02}, {0.62, 0.34}, {0.3, 0.3}, {0.26, 0.02}, {0.08, 0}, {0, 0.72}};

	/** 残した影。t<12 は立っている切り絵、その後は弾ける。burst なら初めから弾けた後だけ。 */
	void echo(double t, double radius, boolean burst) {
		double k = burst ? t / 14 : (t - 12) / 14;
		if (k < 0) {
			double grow = smooth(t / 3), shake = 0.05 * clamp((t - 6) / 6) * Math.sin(t * 3.1);
			for (int e = -1; e <= 1; e += 2) for (int i = 1; i < CUT.length; i++) {
				double[] a = CUT[i - 1], b = CUT[i];
				double bend = 0.08 * Math.sin(t * 0.5);
				quad(v(shake, a[1] * grow, bend), v(e * a[0] + shake, a[1] * grow, 0), v(e * b[0] + shake, b[1] * grow, 0), v(shake, b[1] * grow, bend), i % 5 == 0 ? DUSK : SHADE);
			}
			for (int e = -1; e <= 1; e += 2) {
				lit(v(e * 0.04 + shake, 1.71 * grow, 0.1), v(e * 0.13 + shake, 1.75 * grow, 0.06), v(e * 0.12 + shake, 1.7 * grow, 0.06), v(e * 0.05 + shake, 1.68 * grow, 0.1), VEILED);
				star(e * 0.09 + shake, 1.71 * grow, 0.08, 0.22, VEILED, 0.8);
			}
			blob(0, 0.03, 0, a -> 0.7 * grow * (1 + 0.15 * Math.sin(5 * a + t * 0.4)), 0.01, 18, SHADE, DUSK);
			glowBand(floor(0.06), radius * 0.92, radius, 40, alpha(VEILED, 0), alpha(VEILED, 0.5 * clamp(t / 12)));
			return;
		}
		if (k >= 1) return;
		for (int i = 0; i < 26; i++) {
			// ちぎれた紙の影
			double a = TAU * rnd(i), q = radius * (0.25 + 0.8 * rnd(i + 40)) * (1 - (1 - k) * (1 - k)), y = 0.3 + 1.6 * rnd(i + 80) + 1.2 * k - 2.2 * k * k, r = (0.2 + 0.2 * rnd(i + 7)) * (1 - k), spin = k * 7 + i;
			if (y < 0.03) continue;
			double c = Math.cos(a) * q, s = Math.sin(a) * q;
			quad(v(c + Math.cos(spin) * r, y, s + Math.sin(spin) * r), v(c, y + r, s), v(c - Math.cos(spin) * r * 0.6, y - r * 0.3, s - Math.sin(spin) * r * 0.6), v(c, y - r, s), i % 4 == 0 ? HAZE : i % 2 == 0 ? DUSK : SHADE);
		}
		for (int i = 0; i < 16; i++) {
			double a = TAU * i / 16 + 0.2, q = radius * Math.sqrt(k);
			spike(v(Math.cos(a) * q * 0.5, 0.2, Math.sin(a) * q * 0.5), v(Math.cos(a) * q, 0.3 + 0.9 * rnd(i) * (1 - k), Math.sin(a) * q), v(0, 0.35 * (1 - k), 0), 0.13 * (1 - k), i % 2 == 0 ? SHADE : HAZE);
		}
		star(0, 1, 0, 2.6 * (1 - k), VEILED, 1 - k);
		wave(0.08, radius * 1.1, k, 1.3, VEILED, 1);
		wave(0.9, radius * 0.9, k, 0.7, 0xD8D0FF, 0.7);
	}

	/** 透かし絵。幻灯の光が輪になって走り、頭の上で紙の目が開く。 */
	void see(double t, double radius) {
		double k = clamp(t / 22), r = radius * (1 - (1 - k) * (1 - k)), a = 1 - k;
		if (a > 0.01) for (int i = 0; i < 72; i++) {
			// 障子の格子が光になって広がる
			double p = TAU * i / 72, q = TAU * (i + 1) / 72, high = 2.6;
			int soft = alpha(VEILED, 0.20 * a), line = alpha(0xE4DCFF, 0.85 * a);
			light(ray(p, r, 0.05), ray(q, r, 0.05), ray(q, r, high), ray(p, r, high), soft, soft, soft, soft);
			if (i % 3 == 0) light(ray(p, r, 0.05), ray(p + 0.012, r, 0.05), ray(p + 0.012, r, high), ray(p, r, high), line, line, line, line);
			for (int j = 0; j < 4; j++) light(ray(p, r, 0.05 + 0.84 * j), ray(q, r, 0.05 + 0.84 * j), ray(q, r, 0.11 + 0.84 * j), ray(p, r, 0.11 + 0.84 * j), line, line, line, line);
		}
		double open = smooth((t - 1) / 5) * (1 - smooth((t - 32) / 7));
		if (open <= 0.01) return;
		double y = 2.75, wide = 0.95, z = 0;
		double[] pt = null, pb = null;
		for (int i = 0; i <= 14; i++) {
			double x = i / 7.0 - 1, h = 0.42 * open * (1 - x * x) + 0.015;
			double[] top = v(x * wide, y + h, z), bot = v(x * wide, y - h * 0.8, z);
			if (pt != null) {
				lit(pt, top, bot, pb, i % 2 == 0 ? 0xE8E0F8 : IVORY);
				quad(add(pt, v(0, 0.06, 0), 1), add(top, v(0, 0.06, 0), 1), top, pt, SHADE);
				quad(pb, bot, add(bot, v(0, -0.035, 0), 1), add(pb, v(0, -0.035, 0), 1), SHADE);
			}
			if (i % 2 == 0 && i > 1 && i < 13) spike(v(x * wide, y + h + 0.03, z), v(x * wide * 1.15, y + h + 0.3 * open, z), v(0, 0, 0), 0.03, SHADE);
			pt = top;
			pb = bot;
		}
		double look = 0.3 * Math.sin(t * 0.3), ir = Math.min(0.3, 0.38 * open);
		for (int e = -1; e <= 1; e += 2) {
			double ez = e * 0.02;
			disc(look, y + 0.02, ez, ir, HAZE);
			disc(look, y + 0.02, ez * 1.6, ir * 0.55, SHADE);
			disc(look - 0.09, y + 0.11, ez * 2.2, ir * 0.2, 0xFFFFFF);
		}
		star(look, y, 0, 1.3 * open, VEILED, 0.5 * open);
		// 目から床へ落ちる幻灯の光
		for (int i = 0; i < 10; i++) {
			double p = TAU * i / 10 + t * 0.12, q = p + 0.32;
			light(v(0, y - 0.3, 0), ray(p, 2.6, 0.06), ray(q, 2.6, 0.06), v(0, y - 0.3, 0), alpha(VEILED, 0.32 * open), alpha(VEILED, 0), alpha(VEILED, 0), alpha(VEILED, 0.32 * open));
		}
	}

	private void disc(double x, double y, double z, double r, int color) {
		for (int i = 0; i < 16; i += 2) {
			double a = TAU * i / 16, b = TAU * (i + 1) / 16, c = TAU * (i + 2) / 16;
			lit(v(x, y, z), v(x + Math.cos(a) * r, y + Math.sin(a) * r, z), v(x + Math.cos(b) * r, y + Math.sin(b) * r, z), v(x + Math.cos(c) * r, y + Math.sin(c) * r, z), color);
		}
	}

	/** 影ぬい。原点は人形の足元、wide は体の太さ。大針が落ちて、影を床へ縫い付ける。 */
	void sew(double t, double wide, double gone) {
		double r = 0.75 + wide * 0.75, out = gone < 0 ? 0 : clamp(gone / 10);
		if (out >= 1) return;
		blob(0, 0.012, 0, a -> r * smooth(t / 3) * (1 - out) * (1 + 0.1 * Math.sin(3 * a + 1) + 0.05 * Math.sin(7 * a + t * 0.3)), 0.012, 24, SHADE, DUSK);
		double[][] foot = new double[4][], eye = new double[4][];
		for (int i = 0; i < 4; i++) {
			double a = TAU * i / 4 + 0.6, c = Math.cos(a), s = Math.sin(a), at = i * 1.1;
			double fall = clamp((t - at) / 3), y = 5.5 * (1 - fall * fall) + out * out * 5, tremble = fall >= 1 ? 0.09 * Math.exp(-(t - at - 3) * 0.3) * Math.sin(t * 3 + i) : 0;
			foot[i] = v(c * r, y, s * r);
			eye[i] = v(c * (r + 0.55) + tremble, y + 1.75, s * (r + 0.55) - tremble);
			if (t < at) continue;
			double[] d = unit(add(eye[i], foot[i], -1));
			tube(new double[][] {add(foot[i], d, -0.12), add(foot[i], d, 0.25), add(foot[i], d, 1.35), add(foot[i], d, 1.6)}, new double[] {0.003, 0.05, 0.062, 0.03}, 6, STEEL, 0xE6ECF4);
			// 針の穴
			double[] e = add(foot[i], d, 1.72), side = unit(cross(d, v(0, 1, 0.1)));
			for (int k = -1; k <= 1; k += 2) tube(new double[][] {add(foot[i], d, 1.56), add(e, side, 0.075 * k), add(foot[i], d, 1.92)}, new double[] {0.028, 0.026, 0.026}, 4, STEEL, STEEL);
			if (fall >= 1 && t - at < 11) {
				double k = (t - at - 3) / 8;
				star(foot[i][0], 0.15, foot[i][2], 0.9 * (1 - k), VEILED, 1 - k);
				for (int j = 0; j < 5; j++) {
					double b = TAU * j / 5 + i;
					spike(v(foot[i][0], 0.05, foot[i][2]), v(foot[i][0] + Math.cos(b) * (0.3 + 0.5 * k), 0.5 * Math.sin(Math.PI * clamp(k + 0.15)), foot[i][2] + Math.sin(b) * (0.3 + 0.5 * k)), v(0, 0, 0), 0.05 * (1 - k), HAZE);
				}
			}
		}
		if (t > 5) {
			double pull = smooth((t - 5) / 4) * (1 - out);
			for (int i = 0; i < 4; i++) {
				double[] a = add(foot[i], v(0, 0.06, 0), 1), b = add(foot[(i + 1) % 4], v(0, 0.06, 0), 1), waist = v(0, 0.62, 0);
				thread(a, lerp(a, b, pull), 0.03, t);
				double[] far = add(foot[(i + 2) % 4], v(0, 0.05, 0), 1);
				if (i < 2) thread(a, lerp(a, far, pull), 0.02, t);
				// 体へ巻き付く糸
				double w = i * TAU / 4 + 2, q = wide * 0.62;
				thread(eye[i], lerp(eye[i], v(Math.cos(w) * q, waist[1] + 0.22 * i, Math.sin(w) * q), pull), -0.12, t);
				// 縁をかがる ×
				for (int j = 0; j < 4; j++) {
					double k = (j + 0.5) / 4;
					if (k > pull) break;
					double[] m = lerp(a, b, k);
					double u = Math.atan2(m[2], m[0]);
					for (int e = -1; e <= 1; e += 2) beam(v(m[0] + Math.cos(u) * 0.14 - Math.sin(u) * 0.1 * e, 0.05, m[2] + Math.sin(u) * 0.14 + Math.cos(u) * 0.1 * e), v(m[0] - Math.cos(u) * 0.14 + Math.sin(u) * 0.1 * e, 0.05, m[2] - Math.sin(u) * 0.14 - Math.cos(u) * 0.1 * e), 0.03, 0xD8D4F0);
				}
			}
			for (int i = 0; i < 3; i++) {
				// 体を締める輪
				double y = 0.45 + 0.28 * i, q = wide * 0.62 + 0.05;
				double[][] p = new double[13][];
				double[] fat = new double[13];
				for (int j = 0; j <= 12; j++) {
					double a = TAU * j / 12 * pull + i;
					p[j] = v(Math.cos(a) * q, y + 0.08 * Math.sin(a * 2 + i), Math.sin(a) * q);
					fat[j] = 0.018 * (1 - out);
				}
				tube(p, fat, 4, 0xE4E0FA, 0xB8B0E0);
			}
		}
	}

	private void thread(double[] a, double[] b, double sag, double t) {
		double[] mid = lerp(a, b, 0.5);
		mid[1] += sag + 0.02 * Math.sin(t * 0.8);
		tube(new double[][] {a, mid, b}, new double[] {0.017, 0.017, 0.017}, 4, 0xE4E0FA, 0xE4E0FA);
		double k = (t * 0.06) % 1;
		double[] g = lerp(a, b, k);
		star(g[0], g[1], g[2], 0.13, VEILED, 0.7);
	}

	/** 夜のとばり。幕が落ちて、月と星が灯り、影の鳥が回る。 */
	void veil(double t, double radius, double gone) {
		double show = smooth((t - 4) / 8) * (gone < 0 ? 1 : 1 - clamp(gone / 16)), r = Math.min(radius, 9.5);
		if (t < 13) {
			// 闇の幕が天から落ち、床へ吸い込まれる
			double k = t / 13, top = 6.5 * (1 - Math.max(0, k - 0.45) / 0.55), bottom = 6.5 * (1 - Math.min(1, k / 0.5));
			for (int i = 0; i < 56; i++) {
				double a = TAU * i / 56, b = TAU * (i + 1) / 56, q0 = r + (i % 2 == 0 ? 0.25 : -0.15), q1 = r + (i % 2 == 0 ? -0.15 : 0.25);
				if (far(ray(a, q0, 1.5)) < 2.5) continue;
				quad(ray(a, q0, top), ray(b, q1, top), ray(b, q1, bottom), ray(a, q0, bottom), i % 2 == 0 ? SHADE : 0x221D38);
				quad(ray(a, q0, bottom + 0.14), ray(b, q1, bottom + 0.14), ray(b, q1, bottom), ray(a, q0, bottom), HAZE);
			}
			wave(0.08, radius, (t - 4) / 9, 3, VEILED, 0.8);
		}
		if (show <= 0.01) return;
		// 三日月
		double y = 4.1, turn = t * 0.012;
		double c = Math.cos(turn), s = Math.sin(turn);
		double[][] in = new double[13][], ex = new double[13][];
		for (int i = 0; i <= 12; i++) {
			double a = -2.1 + 4.2 * i / 12, m = 0.62 * show, w = 0.34 * m * Math.pow(Math.cos(a / 2.1 * Math.PI / 2), 0.7);
			double ux = Math.cos(a), uy = Math.sin(a);
			ex[i] = v(ux * m * c, y + uy * m, ux * m * s);
			in[i] = v((ux * m - w * 1.5) * c, y + uy * (m - w * 0.25), (ux * m - w * 1.5) * s);
			if (i > 0) lit(ex[i - 1], ex[i], in[i], in[i - 1], MOON);
		}
		star(0, y, 0, 2.6 * show, MOON, 0.42 * show);
		for (int i = 0; i < 64; i++) {
			double a = TAU * rnd(i + 11), q = radius * Math.sqrt(0.06 + 0.9 * rnd(i + 77)), h = 1.8 + 2.6 * rnd(i + 5) - (gone < 0 ? 0 : gone * gone * 0.02 * rnd(i));
			if (h < 0.1) continue;
			star(Math.cos(a) * q, h, Math.sin(a) * q, 0.11 + 0.07 * rnd(i + 2), i % 5 == 0 ? VEILED : MOON, show * (0.45 + 0.45 * Math.sin(t * 0.13 + i * 1.9)));
		}
		// 床を這う闇
		for (int arm = 0; arm < 7; arm++) {
			double[] pl = null, pr = null;
			for (int i = 0; i <= 12; i++) {
				double k = i / 12.0, a = arm * TAU / 7 + k * 1.5 + t * 0.018, q = radius * (0.22 + 0.75 * k), w = 0.85 * Math.sin(Math.PI * k) * show;
				double[] l = v(Math.cos(a) * (q + w), 0.035 + arm * 0.002, Math.sin(a) * (q + w)), m = v(Math.cos(a) * (q - w), 0.035 + arm * 0.002, Math.sin(a) * (q - w));
				if (pl != null) quad(pl, l, m, pr, arm % 2 == 0 ? SHADE : 0x221D38);
				pl = l;
				pr = m;
			}
		}
		for (int i = 0; i < 6; i++) {
			double a = i * TAU / 6 + t * 0.05, q = Math.min(radius * 0.5, 5) + Math.sin(i * 2 + t * 0.03);
			moth(Math.cos(a) * q, 2.6 + 0.5 * Math.sin(t * 0.08 + i), Math.sin(a) * q, a, Math.abs(Math.sin(t * 0.35 + i)), 0.42 * show, SHADE);
		}
		glowBand(floor(0.06), radius * show - 0.5, radius * show, 56, alpha(HAZE, 0), alpha(HAZE, 0.5 * show));
		if (gone >= 0) wave(0.1, radius, gone / 16, 3, MOON, 0.9);
	}

	// ===== 時計職人 =====

	/** ネジ1本。base から dir へ軸が伸びる。 */
	private void screw(double[] base, double[] dir, double size, double turn, int head) {
		double[] d = unit(dir), a = unit(cross(d, Math.abs(d[1]) > 0.9 ? v(1, 0, 0) : v(0, 1, 0))), b = cross(d, a);
		tube(new double[][] {base, add(base, d, size * 0.12), add(base, d, size * 0.72)}, new double[] {0.004, size * 0.1, size * 0.12}, 6, STEEL_DARK, STEEL_DARK);
		int n = 16;
		double[][] p = new double[n + 1][];
		double[] fat = new double[n + 1];
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n, w = k * 4.2 * TAU + turn;
			p[i] = add(add(add(base, d, size * (0.1 + 0.58 * k)), a, Math.cos(w) * size * 0.125), b, Math.sin(w) * size * 0.125);
			fat[i] = size * 0.035;
		}
		tube(p, fat, 4, STEEL, STEEL);
		tube(new double[][] {add(base, d, size * 0.7), add(base, d, size * 0.72), add(base, d, size * 0.86), add(base, d, size * 0.93)}, new double[] {size * 0.1, size * 0.27, size * 0.26, size * 0.14}, 8, head, mix(head, 0xFFFFFF, 0.3));
		double[] top = add(base, d, size * 0.935), cut = add(add(v(0, 0, 0), a, Math.cos(turn)), b, Math.sin(turn)), wide = cross(d, cut);
		quad(add(add(top, cut, size * 0.2), wide, size * 0.035), add(add(top, cut, size * 0.2), wide, -size * 0.035), add(add(top, cut, -size * 0.2), wide, -size * 0.035), add(add(top, cut, -size * 0.2), wide, size * 0.035), 0x1E1A18);
	}

	/**
	 * ゆるみネジ。原点は人形の足元、from は撃った手元（原点から）、wide・high は体の大きさ。
	 * ねじ回しが飛んで来て刺さり、重ねた数だけ大きなネジが体から浮く。
	 */
	void loosen(double t, int stacks, double wide, double high, double[] from, double gone) {
		double[] mid = v(0, high * 0.55, 0);
		double fly = clamp(t / 4), drop = gone < 0 ? 0 : gone;
		if (t < 6 && gone < 0) {
			double[] at = lerp(from, mid, fly), d = unit(add(from, mid, -1));
			// 回りながら飛ぶねじ回し
			double spin = t * 2.2;
			tube(new double[][] {at, add(at, d, 0.12), add(at, d, 0.62)}, new double[] {0.02, 0.055, 0.055}, 6, STEEL, 0xE6ECF4);
			tube(new double[][] {add(at, d, 0.6), add(at, d, 0.68), add(at, d, 1.02), add(at, d, 1.12)}, new double[] {0.075, 0.13, 0.12, 0.07}, 8, SEAL, 0x8E2A20);
			double[] a = unit(cross(d, v(0, 1, 0.01))), b = cross(d, a);
			for (int j = 0; j < 2; j++) {
				double[][] p = new double[12][];
				double[] fat = new double[12];
				for (int i = 0; i < 12; i++) {
					double k = i / 11.0 * Math.min(1, fly * 1.2), w = i * 0.9 + spin + j * Math.PI;
					p[i] = add(add(lerp(at, from, k), a, Math.cos(w) * 0.2), b, Math.sin(w) * 0.2);
					fat[i] = 0.035 * (1 - i / 11.0) + 0.003;
				}
				tube(p, fat, 4, GOLD, BRASS);
			}
			star(at[0], at[1], at[2], 0.7, 0xFFD070, 0.9);
		}
		if (t >= 3 && t < 15 && gone < 0) {
			// 刺さった瞬間の、歯車の形の火花。重ねるほど大きい
			double k = (t - 3) / 12, big = 0.7 + 0.45 * stacks;
			star(mid[0], mid[1], mid[2], big * 1.7 * (1 - k), 0xFFD070, 1 - k);
			for (int i = 0; i < 8 + 4 * stacks; i++) {
				double a = TAU * i / (8 + 4 * stacks) + 0.2, c = Math.cos(a), s = Math.sin(a), q = wide * 0.4 + big * 1.5 * (1 - (1 - k) * (1 - k));
				spike(v(c * q * 0.6, mid[1] + 0.2 * Math.sin(i * 2.1), s * q * 0.6), v(c * q, mid[1] + 0.5 * Math.sin(i * 2.1) - k * k * 0.8, s * q), v(0, 0.1, 0), 0.07 * (1 - k), i % 3 == 0 ? IVORY : GOLD);
			}
			wave(0.07, 1.1 + 0.8 * stacks, k, 0.7, 0xFFD070, 0.9);
			if (stacks >= 3) for (int i = 0; i < 9; i++) {
				// 弾け飛ぶ歯車と板
				double a = TAU * i / 9, q = 0.4 + 2.8 * k, y = mid[1] + 1.8 * k * (0.6 + rnd(i)) - 3 * k * k, cx = Math.cos(a) * q, cz = Math.sin(a) * q, turn = k * 9 + i;
				if (y < 0.06) continue;
				double fc = Math.cos(turn), fs = Math.sin(turn);
				gear((x, h) -> v(cx + x * fc, y + h, cz + x * fs), (x, h) -> v(cx + x * fc + 0.05 * fs, y + h, cz + x * fs - 0.05 * fc), 0, 0, 0.17 + 0.1 * rnd(i + 3), 7, turn, i % 2 == 0 ? BRASS : STEEL, BRONZE_DARK);
			}
		}
		if (t < 4) return;
		double grow = smooth((t - 4) / 4), full = stacks >= 3 ? 1 : 0;
		for (int i = 0; i < stacks; i++) {
			double a = TAU * i / stacks + t * 0.035, r = wide * 0.5 + 0.2, work = 0.5 + 0.5 * Math.sin(t * 0.22 + i * 2);
			double y = high * (0.34 + 0.24 * i) + 0.05 * Math.sin(t * 0.15 + i), out = 0.05 + 0.14 * work;
			double c = Math.cos(a), s = Math.sin(a), fall = drop * drop * 0.018;
			if (y - fall < 0) continue;
			double jig = full * 0.02 * Math.sin(t * 2.7 + i);
			screw(v(c * (r + out) + jig, y - fall, s * (r + out)), v(c, 0.28, s), 0.98 * grow * Math.max(0.55, Math.min(2.2, wide + 0.15)), t * 0.5 + i, i == 2 ? GOLD : BRASS);
			star(c * (r + out), y - fall, s * (r + out), 0.3 + 0.12 * full, 0xFFC860, (0.3 + 0.3 * full) * (1 - clamp(drop / 8)));
		}
		if (stacks >= 3 && gone < 0) glowBand(floor(0.06), wide * 0.6 + 0.5, wide * 0.6 + 0.8 + 0.08 * Math.sin(t * 0.4), 32, alpha(0xFFC040, 0), alpha(0xFFC040, 0.55));
	}

	/** 逆回しの文字盤と、時の波。back は戻った先（回復の光が立つ）。 */
	void rewind(double t, double radius, boolean back) {
		double show = smooth(t / 4) * (1 - smooth((t - 20) / 9)), spin = -Math.pow(1 - clamp(t / 22), 2) * 26;
		dial(floor(0.05), 1.9, spin / 12, spin, show, BRASS, IVORY, 0xFFD890, 0.7 * show);
		wave(0.08, radius, t / 12, 1.6, back ? MINT : 0xFFD890, 1);
		wave(0.8, radius * 0.9, (t - 2) / 12, 0.6, back ? MINT : 0xFFD890, 0.7);
		for (int j = 0; j < 3; j++) {
			// 逆に巻き上がる矢羽根
			double[][] p = new double[15][];
			double[] fat = new double[15];
			for (int i = 0; i < 15; i++) {
				double k = i / 14.0, a = j * TAU / 3 - k * 4.2 + t * 0.35, r = 1.15 - 0.35 * k;
				p[i] = v(Math.cos(a) * r, 0.1 + 2.3 * k * smooth(t / 7), Math.sin(a) * r);
				fat[i] = 0.055 * show * (i > 11 ? (14 - i) / 3.0 * 2.2 : 0.5 + 0.5 * k) + 0.002;
			}
			tube(p, fat, 5, back ? TEAL : BRASS, back ? MINT : GOLD);
		}
		for (int i = 0; i < 12; i++) {
			double a = TAU * i / 12, k = clamp((t - i * 0.5) / 10);
			if (k <= 0 || k >= 1) continue;
			double r = radius * 0.75 * (back ? 1 - k : k);
			star(Math.cos(a) * r, 0.5 + 0.8 * Math.sin(Math.PI * k), Math.sin(a) * r, 0.32, back ? MINT : 0xFFD890, 0.9 * Math.sin(Math.PI * k));
		}
		if (back) for (int i = 0; i < 10; i++) {
			double a = TAU * i / 10 + t * 0.05, b = a + 0.2;
			light(ray(a, 0.9, 0.05), ray(b, 0.9, 0.05), ray(b, 0.9, 2.6), ray(a, 0.9, 2.6), alpha(MINT, 0.4 * show), alpha(MINT, 0.4 * show), alpha(MINT, 0), alpha(MINT, 0));
		}
	}

	/** 通った道の残像。後の物から順に消える。 */
	void ghost(double t, int index) {
		double from = (6 - index) * 1.6, k = clamp((t - from) / 9);
		if (k >= 1) return;
		double a = 0.34 * (1 - k);
		for (int e = -1; e <= 1; e += 2) for (int i = 1; i < CUT.length; i++) {
			double[] p = CUT[i - 1], q = CUT[i];
			int in = alpha(MINT, a * 0.18), ex = alpha(MINT, a);
			light(v(0, p[1], 0), v(e * p[0], p[1], 0), v(e * q[0], q[1], 0), v(0, q[1], 0), in, ex, ex, in);
		}
		glowBand(floor(0.06), 0.3, 0.62, 20, alpha(MINT, 0), alpha(MINT, a));
	}

	/** 早回し。原点は足元、前は体の向き。speed は走っている割合、left は残り tick。 */
	void haste(double t, double left, double speed, double gone) {
		double show = smooth(t / 4) * (gone < 0 ? 1 : 1 - clamp(gone / 8)), run = t * (left < 24 && gone < 0 ? 0.25 : 0.62);
		if (show <= 0.02) return;
		// 背の大小の歯車と、回るぜんまい
		double y = 1.32, z = -0.46;
		gear(wall(0.16, y, z), wall(0.16, y, z - 0.07), 0, 0, 0.38 * show, 12, run, BRASS, BRONZE_DARK);
		gear(wall(-0.42, y + 0.3, z - 0.02), wall(-0.42, y + 0.3, z - 0.09), 0, 0, 0.27 * show, 8, -run * 1.6 + 0.2, TEAL, 0x276A5C);
		gear(wall(-0.3, y - 0.36, z - 0.02), wall(-0.3, y - 0.36, z - 0.09), 0, 0, 0.22 * show, 7, -run * 1.9, STEEL, STEEL_DARK);
		double c = Math.cos(run * 1.4), s = Math.sin(run * 1.4);
		tube(new double[][] {v(0.16, y, z - 0.05), v(0.16, y, z - 0.42 * show)}, new double[] {0.045, 0.045}, 6, STEEL, STEEL);
		for (int e = -1; e <= 1; e += 2) {
			double[] m = v(0.16 + e * c * 0.17 * show, y + e * s * 0.17 * show, z - 0.42 * show);
			tube(new double[][] {v(0.16, y, z - 0.42 * show), m, add(m, v(e * c * 0.1, e * s * 0.1, 0), show)}, new double[] {0.04, 0.085, 0.03}, 6, GOLD, GOLD);
		}
		star(0.16, y, z - 0.1, 0.9 * show, 0xFFD070, 0.35 * show);
		// 足元の目盛り
		for (int i = 0; i < 24; i++) {
			double a = TAU * i / 24 + run * 0.5, r = 0.82, h = i % 6 == 0 ? 0.24 : 0.13;
			int x = alpha(i % 6 == 0 ? 0xFFE0A0 : MINT, 0.75 * show), o = alpha(MINT, 0);
			light(ray(a, r - h, 0.05), ray(a + 0.07, r - h, 0.05), ray(a + 0.07, r, 0.05), ray(a, r, 0.05), o, o, x, x);
		}
		if (speed > 0.1) for (int i = 0; i < 12; i++) {
			// 後ろへ流れる光の筋
			double k = (t * 0.13 + rnd(i)) % 1, x = (rnd(i + 20) - 0.5) * 1.1, h = 0.15 + 1.6 * rnd(i + 40), z0 = -0.2 - 2.4 * k;
			int head = alpha(i % 3 == 0 ? 0xFFE0A0 : MINT, 0.8 * speed * show * (1 - k)), tail = alpha(MINT, 0);
			light(v(x, h, z0), v(x, h + 0.035, z0), v(x, h + 0.02, z0 - 1.1 * speed), v(x, h + 0.015, z0 - 1.1 * speed), head, head, tail, tail);
			light(v(x, h, z0), v(x + 0.035, h, z0), v(x + 0.02, h, z0 - 1.1 * speed), v(x + 0.015, h, z0 - 1.1 * speed), head, head, tail, tail);
		}
		if (t < 12) {
			wave(0.08, 3.2, t / 12, 0.9, 0xFFD890, 1);
			star(0, 1.1, 0, 2 * (1 - t / 12), 0xFFE0A0, 0.7 * (1 - t / 12));
		}
	}

	/** 鐘の支度。背に文字盤が立ち、針が十二時へ集まる。k は 0〜1。 */
	void chime(double t, double k) {
		double show = smooth(k * 4), left = 1 - smooth(k);
		Plane p = wall(0, 1.75, -1.15);
		int face = 28;
		// 後ろから見ている間は、前が見えるよう地の板を描かない
		if (eye()[2] > -1.2) for (int i = 0; i < face; i += 2) {
			double a = TAU * i / face, b = TAU * (i + 1) / face, c = TAU * (i + 2) / face, r = 1.42 * show;
			quad(v(0, 1.75, -1.2), v(Math.cos(a) * r, 1.75 + Math.sin(a) * r, -1.2), v(Math.cos(b) * r, 1.75 + Math.sin(b) * r, -1.2), v(Math.cos(c) * r, 1.75 + Math.sin(c) * r, -1.2), i % 4 == 0 ? 0x2B2438 : 0x342B44);
		}
		// 針は両側から12へ
		dial(p, 1.5, -left * 5.2, left * 11, show, BRASS, IVORY, 0xFFD890, 0.4 + 0.5 * k);
		for (int e = -1; e <= 1; e += 2) gear(wall(e * 1.62, 0.95, -1.25), wall(e * 1.62, 0.95, -1.33), 0, 0, 0.5 * show, 11, e * t * 0.25, BRONZE, BRONZE_DARK);
		for (int i = 0; i < 12; i++) {
			// 刻が灯っていく
			if (k * 12 < i) break;
			double a = TAU * i / 12;
			star(Math.sin(a) * 1.28, 1.75 + Math.cos(a) * 1.28, -1.1, 0.26, 0xFFD070, 0.9);
		}
		for (int i = 0; i < 14; i++) {
			// 光が手元へ吸い込まれる
			double q = (t * 0.09 + rnd(i)) % 1, a = TAU * rnd(i + 30), r = 2.8 * (1 - q), y = 1.2 + 1.6 * (rnd(i + 60) - 0.4) * (1 - q);
			star(Math.cos(a) * r, y, Math.sin(a) * r, 0.1 + 0.12 * q, 0xFFD890, 0.8 * q * show);
		}
		glowBand(floor(0.06), 1.3 * (1 - k), 1.3 * (1 - k) + 0.6, 32, alpha(0xFFD890, 0.7 * k), alpha(0xFFD890, 0));
	}

	/** 大鐘。原点は打たれた床。big は親方相手（高く吊る）。 */
	void toll(double t, double radius, boolean big) {
		double fade = 1 - smooth((t - 24) / 9), lift = big ? 6.6 : 2.15, drop = t < 3 ? (1 - t / 3) * 1.6 : 0;
		if (fade > 0.02) {
			double swing = 0.24 * Math.exp(-t * 0.05) * Math.sin(t * 0.62), y = lift + drop + (1 - fade) * 2.5, k = 0.35 + 0.65 * fade;
			lathe(-swing * 2.2, y, 0, new double[][] {{0, 1.28 * k}, {0.1, 1.3 * k}, {0.16, 1.18 * k}, {0.5, 1.02 * k}, {0.62, 1.04 * k}, {0.7, 0.98 * k}, {1.25, 0.86 * k}, {1.35, 0.9 * k}, {1.43, 0.84 * k}, {1.75, 0.62 * k}, {1.92, 0.28 * k}, {1.95, 0}}, 20, swing, 0, BRONZE, GOLD);
			lathe(-swing * 2.2, y, 0, new double[][] {{0.02, 1.22 * k}, {0.03, 0.2 * k}}, 20, swing, 0, 0x2A1C0C, 0x2A1C0C);
			tube(new double[][] {v(-swing * 2.2 - swing * 0.4, y + 0.5, 0), v(-swing * 2.6, y - 0.25, 0)}, new double[] {0.06, 0.17 * k}, 8, BRONZE_DARK, BRASS);
			for (int e = -1; e <= 1; e += 2) tube(new double[][] {v(e * 0.16 + swing * 1.9 - swing * 2.2, y + 1.92, 0), v(e * 0.1 + swing * 2.3 - swing * 2.2, y + 2.25, 0), v(swing * 2.4 - swing * 2.2, y + 3.2, 0)}, new double[] {0.05, 0.05, 0.03}, 6, ROPE, 0xA88F5C);
			star(-swing * 2.2, y + 0.6, 0, 2.4 * fade * (1 - clamp(t / 16)), 0xFFE0A0, 0.8 * (1 - clamp(t / 16)));
			// 撞木
			double hit = t < 2 ? 1.3 : 1.3 + 1.7 * clamp((t - 2) / 8);
			tube(new double[][] {v(hit, y + 0.62, 0), v(hit + 0.08, y + 0.62, 0), v(hit + 1.5, y + 0.62, 0)}, new double[] {0.17 * fade, 0.19 * fade, 0.19 * fade}, 8, WOOD, PLANK);
			lathe(hit + 0.22, y + 0.62, 0, new double[][] {{-0.05, 0.2 * fade}, {0.05, 0.2 * fade}}, 8, 0, 0, SEAL, SEAL);
		}
		// 音の壁が3つ、床と宙を走る
		for (int i = 0; i < 3; i++) {
			double k = (t - i * 3.5) / 13;
			wave(0.08 + 0.02 * i, radius * 1.05, k, 2, i == 0 ? 0xFFF0C8 : 0xFFD070, 1);
			if (k <= 0 || k >= 1) continue;
			double r = radius * (1 - (1 - k) * (1 - k)), h = 1.5 * (1 - k);
			for (int j = 0; j < 40; j++) {
				double a = TAU * j / 40, b = TAU * (j + 1) / 40;
				int low = alpha(0xFFD890, 0.4 * (1 - k)), top = alpha(0xFFD890, 0);
				light(ray(a, r, 0.05), ray(b, r, 0.05), ray(b, r, h), ray(a, r, h), low, low, top, top);
			}
		}
		// 床に12の刻が刺さる
		double grow = smooth(t / 3) * (1 - smooth((t - 22) / 8));
		for (int i = 0; i < 12; i++) {
			double a = TAU * i / 12, q = radius * 0.62, c = Math.sin(a), s = Math.cos(a), h = (i % 3 == 0 ? 0.95 : 0.6) * grow;
			if (h > 0.03) spike(v(c * q, 0, s * q), v(c * (q + 0.22), h, s * (q + 0.22)), v(0, 0, 0), i % 3 == 0 ? 0.17 : 0.11, i % 3 == 0 ? GOLD : IVORY);
			// ひび
			double[] m = v(c * q * 0.5 + 0.2 * Math.sin(i * 3), 0.03, s * q * 0.5 + 0.2 * Math.cos(i * 5));
			if (grow > 0.02) ribbon(new double[][] {v(c * 0.3, 0.03, s * 0.3), m, v(c * q * 0.95, 0.03, s * q * 0.95)}, v(s, 0, -c), new double[] {0.07 * grow, 0.045 * grow, 0.005}, 0x1E1622);
		}
		if (t < 14) for (int i = 0; i < 18; i++) {
			double k = t / 14, a = TAU * i / 18 + rnd(i), r = 0.7 + radius * 0.6 * k, y = 0.2 + 2.6 * k * (0.5 + rnd(i + 8)) - 3 * k * k;
			if (y > 0.04) spike(v(Math.cos(a) * r * 0.8, y * 0.8, Math.sin(a) * r * 0.8), v(Math.cos(a) * r, y, Math.sin(a) * r), v(0, 0, 0), 0.09 * (1 - k), i % 2 == 0 ? 0x6B5A48 : GOLD);
		}
	}
}
