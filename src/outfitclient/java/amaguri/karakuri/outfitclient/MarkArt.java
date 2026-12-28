package amaguri.karakuri.outfitclient;

import amaguri.karakuri.outfit.Mark;

/**
 * 印の紋（MC非依存）。カメラを向いた板の上に、半径1の円の中の座標（右が+x・上が+y）で描く。
 * 後に描いた物ほど、少しだけ手前へ出す。
 */
final class MarkArt {
	private static final int NIGHT = 0x1B1512, BRASS = 0xC4983E, PAPER = 0xF2EAD2, STEEL = 0xB8C0CC, STEEL_DARK = 0x6E7684;
	private static final double TAU = Math.PI * 2;
	/** 3x5 の数字。上の段から。 */
	private static final int[] DIGITS = {0b111101101101111, 0b010110010010111, 0b111001111100111, 0b111001111001111, 0b101101111001001,
		0b111100111001111, 0b111100111101111, 0b111001001001001, 0b111101111101111, 0b111101111001111};

	private final TrickArt.Out out;
	private double[] c, right, up, near;
	private double size, layer, turn, ox, oy, zoom = 1;

	MarkArt(TrickArt.Out out) {
		this.out = out;
	}

	/** 紋の真ん中（カメラから見た位置）と大きさ。 */
	MarkArt at(double[] center, double size) {
		c = center;
		double[] n = unit(new double[] {-c[0], -c[1], -c[2]});
		right = unit(cross(new double[] {0, 1, 0}, n));
		up = cross(n, right);
		near = n;
		this.size = size;
		layer = 0;
		pose(0, 0, 0, 1);
		return this;
	}

	private static double[] cross(double[] a, double[] b) {
		return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	private static double[] unit(double[] a) {
		double n = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
		return n < 1.0e-9 ? new double[] {1, 0, 0} : new double[] {a[0] / n, a[1] / n, a[2] / n};
	}

	/** 以後の形をずらし・回し（度、左回り）・拡げる。 */
	private void pose(double x, double y, double deg, double zoom) {
		ox = x;
		oy = y;
		turn = Math.toRadians(deg);
		this.zoom = zoom;
	}

	private double[] p(double x, double y) {
		double k = Math.cos(turn), s = Math.sin(turn), u = (ox + (x * k - y * s) * zoom) * size, v = (oy + (x * s + y * k) * zoom) * size;
		double d = layer * 0.02 * size;
		return new double[] {c[0] + right[0] * u + up[0] * v + near[0] * d, c[1] + right[1] * u + up[1] * v + near[1] * d, c[2] + right[2] * u + up[2] * v + near[2] * d};
	}

	private void quad(double x0, double y0, double x1, double y1, double x2, double y2, double x3, double y3, int color) {
		out.solid(p(x0, y0), p(x1, y1), p(x2, y2), p(x3, y3), color, true);
	}

	private void tri(double x0, double y0, double x1, double y1, double x2, double y2, int color) {
		quad(x0, y0, x1, y1, x2, y2, x2, y2, color);
	}

	private void bar(double x0, double y0, double x1, double y1, double wide, int color) {
		double dx = x1 - x0, dy = y1 - y0, n = Math.max(1.0e-6, Math.hypot(dx, dy)), a = -dy / n * wide / 2, b = dx / n * wide / 2;
		quad(x0 + a, y0 + b, x1 + a, y1 + b, x1 - a, y1 - b, x0 - a, y0 - b, color);
	}

	private void line(double[][] pts, double wide, int color) {
		for (int i = 1; i < pts.length; i++) bar(pts[i - 1][0], pts[i - 1][1], pts[i][0], pts[i][1], wide, color);
	}

	private void disc(double x, double y, double rx, double ry, int n, int color) {
		for (int i = 0; i < n; i += 2) {
			double a = TAU * i / n, b = TAU * (i + 1) / n, d = TAU * (i + 2) / n;
			quad(x, y, x + Math.cos(a) * rx, y + Math.sin(a) * ry, x + Math.cos(b) * rx, y + Math.sin(b) * ry, x + Math.cos(d) * rx, y + Math.sin(d) * ry, color);
		}
	}

	/** 輪の一部。0 が真上、右回りに k（0〜1）まで。 */
	private void arc(double in, double ex, double from, double to, int n, int color) {
		int m = (int) Math.ceil(n * (to - from));
		for (int i = 0; i < m; i++) {
			double a = Math.PI / 2 - TAU * (from + (to - from) * i / m), b = Math.PI / 2 - TAU * (from + (to - from) * (i + 1) / m);
			quad(Math.cos(a) * in, Math.sin(a) * in, Math.cos(a) * ex, Math.sin(a) * ex, Math.cos(b) * ex, Math.sin(b) * ex, Math.cos(b) * in, Math.sin(b) * in, color);
		}
	}

	private void shine(double r, int rgb, double a) {
		int core = (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb;
		double[] m = p(0, 0);
		for (int i = 0; i < 16; i += 2) {
			double x = TAU * i / 16, y = TAU * (i + 1) / 16, z = TAU * (i + 2) / 16;
			out.glow(m, p(Math.cos(x) * r, Math.sin(x) * r), p(Math.cos(y) * r, Math.sin(y) * r), p(Math.cos(z) * r, Math.sin(z) * r), core, rgb, rgb, rgb);
		}
	}

	/**
	 * 紋1つ。t は付いてからの tick、left は残り 0〜1、pop は付いた・重なった直後 1→0、fade は消えていく間 0→1。
	 */
	void draw(Mark mark, int stacks, double t, double left, double pop, double fade) {
		boolean full = mark.max > 1 && stacks >= mark.max;
		double keep = size, grow = (1 + 0.9 * pop * pop) * (1 - fade * fade);
		size *= grow;
		if (size < 1.0e-3) {
			size = keep;
			return;
		}
		if (pop > 0) shine(1.5 + 1.6 * (1 - pop), mark.color, 0.75 * pop);
		if (full) shine(1.75 + 0.15 * Math.sin(t * 0.35), mark.color, 0.4 + 0.15 * Math.sin(t * 0.35));
		disc(0, 0, 1.22, 1.22, 24, NIGHT);
		layer++;
		arc(1.0, 1.16, 0, 1, 24, 0x4A3A2A);
		layer++;
		// 残り時間の輪。終わりが近いと点滅する
		boolean blink = left < 0.2 && ((int) t / 3 & 1) == 0;
		arc(0.98, 1.18, 0, Math.max(0.001, Math.min(1, left)), 36, blink ? PAPER : mark.color);
		layer++;
		disc(0, 0, 0.94, 0.94, 24, TrickArt.mix(NIGHT, mark.color, 0.16));
		layer++;
		icon(mark, stacks, t);
		pose(0, 0, 0, 1);
		if (stacks > 1) number(stacks, full ? 0xFFF2B0 : PAPER);
		if (mark.max > 1 && mark.max <= 4) for (int i = 0; i < mark.max; i++) {
			// 重ねた数の玉
			double x = (i - (mark.max - 1) / 2.0) * 0.5;
			layer = 5;
			disc(x, -1.42, 0.2, 0.2, 10, NIGHT);
			layer++;
			disc(x, -1.42, 0.14, 0.14, 10, i < stacks ? mark.color : 0x4A3A2A);
		}
		size = keep;
	}

	private void number(int n, int color) {
		String s = Integer.toString(n);
		double cell = 0.17, x0 = 1.05 - s.length() * cell * 2, y0 = -0.32;
		layer += 6;
		quad(x0 - 0.1, y0 + 0.1, x0 + s.length() * cell * 4 - cell + 0.1, y0 + 0.1, x0 + s.length() * cell * 4 - cell + 0.1, y0 - cell * 5 - 0.1, x0 - 0.1, y0 - cell * 5 - 0.1, NIGHT);
		layer++;
		for (int i = 0; i < s.length(); i++) for (int k = 0; k < 15; k++) {
			if ((DIGITS[s.charAt(i) - '0'] >> 14 - k & 1) == 0) continue;
			double x = x0 + (i * 4 + k % 3) * cell, y = y0 - k / 3 * cell;
			quad(x, y, x + cell, y, x + cell, y - cell, x, y - cell, color);
		}
	}

	private void icon(Mark mark, int stacks, double t) {
		switch (mark) {
			case RUST -> screw(stacks, t);
			case STITCH -> {
				pose(0, 0, 0, 1);
				double[][] s = new double[11][];
				for (int i = 0; i <= 10; i++) {
					double k = i / 10.0;
					s[i] = new double[] {-0.62 + 1.1 * k, -0.42 + 0.26 * Math.sin(k * 9 - t * 0.12)};
				}
				line(s, 0.1, 0xD8DCF0);
				layer++;
				for (int i = 0; i < 3; i++) {
					bar(-0.5 + i * 0.36, -0.62, -0.28 + i * 0.36, -0.22, 0.07, 0x5A5480);
				}
				layer++;
				pose(0.08, 0.1 + 0.05 * Math.sin(t * 0.25), 0, 1);
				bar(-0.5, -0.5, 0.42, 0.5, 0.15, STEEL);
				tri(-0.58, -0.44, -0.44, -0.58, -0.72, -0.74, STEEL);
				layer++;
				bar(0.24, 0.3, 0.38, 0.45, 0.06, NIGHT);
			}
			case CANDY -> {
				pose(0, 0, 14 * Math.sin(t * 0.12), 1);
				for (int s = -1; s <= 1; s += 2) {
					tri(s * 0.38, 0, s * 0.82, 0.36, s * 0.7, 0, 0xFFE0B0);
					tri(s * 0.38, 0, s * 0.7, 0, s * 0.82, -0.36, 0xF0B070);
				}
				layer++;
				disc(0, 0, 0.48, 0.48, 18, 0xFF7A48);
				layer++;
				for (int i = 0; i < 4; i++) {
					double a = TAU * i / 4 + t * 0.05;
					double[][] s = new double[6][];
					for (int k = 0; k < 6; k++) s[k] = new double[] {Math.cos(a + k * 0.24) * k * 0.092, Math.sin(a + k * 0.24) * k * 0.092};
					line(s, 0.11, PAPER);
				}
				layer++;
				disc(-0.17, 0.2, 0.09, 0.06, 8, 0xFFFFFF);
			}
			case INK -> {
				for (int i = 0; i < 12; i++) {
					double a = TAU * i / 12, r = 0.55 + 0.24 * TrickArt.rnd(i + 3);
					tri(Math.cos(a - 0.3) * 0.42, Math.sin(a - 0.3) * 0.42, Math.cos(a) * r, Math.sin(a) * r, Math.cos(a + 0.3) * 0.42, Math.sin(a + 0.3) * 0.42, 0x090B12);
				}
				layer++;
				disc(0, 0, 0.5, 0.46, 18, 0x090B12);
				for (int i = -1; i <= 1; i++) bar(i * 0.26, -0.3, i * 0.26, -0.55 - 0.16 * ((t * 0.04 + i * 0.3 + 1) % 1), 0.1, 0x090B12);
				layer++;
				double[][] s = new double[7][];
				for (int i = 0; i < 7; i++) {
					double k = i / 3.0 - 1;
					s[i] = new double[] {k * 0.34, 0.06 - 0.2 * (1 - k * k)};
				}
				line(s, 0.09, PAPER);
				for (int i = -1; i <= 1; i++) bar(i * 0.17, -0.13 + 0.03 * Math.abs(i), i * 0.23, -0.27 + 0.05 * Math.abs(i), 0.06, PAPER);
			}
			case COWER -> {
				double shake = 0.05 * Math.sin(t * 2.4);
				pose(shake, 0, 0, 1);
				quad(-0.13, 0.62, 0.13, 0.62, 0.07, -0.12, -0.07, -0.12, 0xFFE6C8);
				disc(0, -0.38, 0.13, 0.13, 10, 0xFFE6C8);
				for (int s = -1; s <= 1; s += 2) {
					double[][] w = new double[6][];
					for (int i = 0; i < 6; i++) w[i] = new double[] {s * (0.42 + (i % 2) * 0.16), 0.5 - i * 0.2};
					line(w, 0.09, 0xFF7A58);
				}
			}
			case STAGGER -> {
				pose(0, 0, -t * 9, 1);
				double[][] s = new double[20][];
				for (int i = 0; i < 20; i++) {
					double a = i * 0.72, r = 0.05 + i * 0.033;
					s[i] = new double[] {Math.cos(a) * r, Math.sin(a) * r};
				}
				line(s, 0.12, 0xFFF0A0);
			}
			case STUN -> {
				double[][] s = new double[7][];
				double sag = 0.06 * Math.sin(t * 0.8);
				for (int i = 0; i < 7; i++) s[i] = new double[] {-0.5 + 0.12 * i + (i > 3 ? sag : 0), (i % 2 == 0 ? -0.55 : -0.12) + i * 0.09};
				line(s, 0.1, STEEL);
				layer++;
				for (int i = 0; i < 2; i++) {
					pose(0.28 - 0.62 * i, 0.38 - 0.02 * i, t * (i == 0 ? 7 : -9), i == 0 ? 0.42 : 0.26);
					for (int k = 0; k < 5; k++) {
						double a = TAU * k / 5 + Math.PI / 2;
						quad(0, 0, Math.cos(a - 0.63) * 0.42, Math.sin(a - 0.63) * 0.42, Math.cos(a), Math.sin(a), Math.cos(a + 0.63) * 0.42, Math.sin(a + 0.63) * 0.42, 0xFFE070);
					}
				}
			}
			case TOW -> {
				bar(0, 0.72, 0, 0.12, 0.09, PAPER);
				double[][] s = new double[9][];
				for (int i = 0; i < 9; i++) {
					double a = -i * Math.PI * 1.15 / 8;
					s[i] = new double[] {-0.3 + Math.cos(a) * 0.3, -0.16 + Math.sin(a) * 0.36};
				}
				bar(0, 0.16, 0, -0.18, 0.13, STEEL);
				line(s, 0.13, STEEL);
				tri(-0.72, 0.0, -0.48, 0.02, -0.62, 0.3, STEEL);
				layer++;
				disc(0, 0.16, 0.12, 0.12, 8, BRASS);
			}
			case EYE -> {
				double beat = 1 + 0.07 * Math.sin(t * 0.4);
				pose(0, 0, 0, beat);
				int[] cs = {0xD03A2C, PAPER, 0xD03A2C, PAPER};
				for (int i = 0; i < 4; i++) {
					disc(0, 0, 0.72 - i * 0.18, 0.72 - i * 0.18, 20, cs[i]);
					layer++;
				}
				disc(0, 0, 0.1, 0.1, 8, 0xD03A2C);
				layer++;
				for (int i = 0; i < 4; i++) {
					double a = TAU * i / 4;
					bar(Math.cos(a) * 0.58, Math.sin(a) * 0.58, Math.cos(a) * 0.92, Math.sin(a) * 0.92, 0.09, NIGHT);
				}
			}
			case SEEN -> {
				double open = 0.38 * (Math.sin(t * 0.09) > 0.97 ? 0.15 : 1);
				double[] a = null;
				for (int i = 0; i <= 8; i++) {
					double x = -0.72 + 0.18 * i, h = open * Math.cos(x / 0.72 * Math.PI / 2);
					if (a != null) quad(a[0], a[1], x, h, x, -h, a[0], -a[1], 0xEDE8FF);
					a = new double[] {x, h};
				}
				layer++;
				disc(0.12 * Math.sin(t * 0.07), 0, Math.min(0.27, open), Math.min(0.27, open), 12, 0x7A64E0);
				layer++;
				disc(0.12 * Math.sin(t * 0.07), 0, 0.12, Math.min(0.12, open), 8, NIGHT);
			}
			case WEB -> {
				for (int i = 0; i < 3; i++) {
					double a = Math.PI * i / 3 + 0.2;
					bar(-Math.cos(a) * 0.76, -Math.sin(a) * 0.76, Math.cos(a) * 0.76, Math.sin(a) * 0.76, 0.05, PAPER);
				}
				for (int r = 1; r <= 3; r++) for (int i = 0; i < 6; i++) {
					double a = Math.PI * i / 3 + 0.2, b = Math.PI * (i + 1) / 3 + 0.2, q = r * 0.23, m = (a + b) / 2, in = q * 0.74;
					bar(Math.cos(a) * q, Math.sin(a) * q, Math.cos(m) * in, Math.sin(m) * in, 0.05, 0xD8D0F0);
					bar(Math.cos(m) * in, Math.sin(m) * in, Math.cos(b) * q, Math.sin(b) * q, 0.05, 0xD8D0F0);
				}
			}
			case BEAN -> {
				double[][] at = {{0, 0.3, 20}, {-0.32, -0.2, -40}, {0.32, -0.22, 70}};
				for (int i = 0; i < Math.min(3, Math.max(1, stacks)); i++) {
					pose(at[i][0], at[i][1] + 0.03 * Math.sin(t * 0.4 + i * 2), at[i][2], 1);
					disc(0, 0, 0.34, 0.24, 12, 0xD8C078);
					layer++;
					bar(-0.13, 0.05, 0.13, 0.05, 0.05, 0x7A6428);
					layer++;
				}
			}
			case BURN -> {
				double sway = 0.08 * Math.sin(t * 0.7);
				int[] cs = {0xE8481C, 0xFF9A28, 0xFFE27A};
				for (int i = 0; i < 3; i++) {
					double k = 1 - 0.3 * i, y = -0.55 + 0.06 * i;
					disc(0, y + 0.32 * k, 0.46 * k, 0.36 * k, 14, cs[i]);
					tri(-0.45 * k, y + 0.38 * k, 0.45 * k, y + 0.38 * k, sway * (i + 1), y + 1.3 * k, cs[i]);
					if (i == 0) tri(-0.46, y + 0.3, -0.1, y + 0.5, -0.46 + sway, y + 0.92, cs[i]);
					layer++;
				}
			}
			case WET -> {
				double[][] at = {{0, 0.1, 1}, {-0.46, -0.28, 0.5}, {0.46, -0.18, 0.55}};
				for (int i = 0; i < 3; i++) {
					double fall = 0.1 * ((t * 0.03 + i * 0.3) % 1);
					pose(at[i][0], at[i][1] - fall, 0, at[i][2]);
					disc(0, -0.2, 0.36, 0.36, 14, 0x48A0F0);
					tri(-0.33, -0.06, 0.33, -0.06, 0, 0.62, 0x48A0F0);
					layer++;
					disc(-0.12, -0.24, 0.09, 0.13, 8, 0xD0ECFF);
					layer++;
				}
			}
			case SLEEP -> {
				disc(-0.12, -0.06, 0.55, 0.55, 18, 0xF4E8A8);
				layer++;
				disc(0.12, 0.1, 0.46, 0.46, 18, TrickArt.mix(NIGHT, mark.color, 0.16));
				layer++;
				for (int i = 0; i < 2; i++) {
					double k = (t * 0.02 + i * 0.5) % 1;
					pose(0.16 + 0.34 * k, 0.02 + 0.62 * k, 0, 0.28 + 0.24 * k);
					line(new double[][] {{-0.4, 0.4}, {0.4, 0.4}, {-0.4, -0.4}, {0.4, -0.4}}, 0.2, PAPER);
				}
			}
			case SLOW -> {
				// 錆びて、つかえながら回る歯車
				double step = Math.floor(t / 14) * 22.5 + 22.5 * TrickArt.smooth((t % 14) / 4) - 3 * Math.sin(t * 1.5);
				pose(0, 0, -step, 1);
				for (int i = 0; i < 8; i++) {
					double a = TAU * i / 8;
					bar(Math.cos(a) * 0.4, Math.sin(a) * 0.4, Math.cos(a) * 0.72, Math.sin(a) * 0.72, 0.24, i == 3 ? 0x5A3418 : 0xA8683A);
				}
				layer++;
				disc(0, 0, 0.52, 0.52, 16, 0xB87A48);
				layer++;
				disc(0.18, 0.2, 0.17, 0.13, 8, 0x7A4420);
				disc(-0.24, -0.14, 0.13, 0.17, 8, 0x7A4420);
				layer++;
				disc(0, 0, 0.17, 0.17, 10, NIGHT);
				layer++;
				line(new double[][] {{0.1, -0.12}, {0.22, -0.26}, {0.2, -0.38}, {0.36, -0.5}}, 0.07, NIGHT);
			}
			case TIME -> {
				// 砂時計
				pose(0, 0, 12 * Math.sin(t * 0.06), 1);
				tri(-0.42, 0.55, 0.42, 0.55, 0, 0, 0xD8F4EC);
				tri(-0.42, -0.55, 0.42, -0.55, 0, 0, 0xD8F4EC);
				layer++;
				double k = (t * 0.008) % 1;
				tri(-0.34 * (1 - k), 0.44 * (1 - k), 0.34 * (1 - k), 0.44 * (1 - k), 0, 0, 0x3FA890);
				quad(-0.34, -0.5, 0.34, -0.5, 0.34 * (1 - k * 0.6), -0.5 + 0.3 * k, -0.34 * (1 - k * 0.6), -0.5 + 0.3 * k, 0x3FA890);
				bar(0, 0, 0, -0.45, 0.04, 0x3FA890);
				layer++;
				bar(-0.52, 0.6, 0.52, 0.6, 0.15, BRASS);
				bar(-0.52, -0.6, 0.52, -0.6, 0.15, BRASS);
			}
		}
	}

	/** 緩んだネジ。重なるほど浮き上がって傾き、がたつく。 */
	private void screw(int stacks, double t) {
		double rise = 0.13 * (stacks - 1);
		// 台の穴
		pose(0, 0, 0, 1);
		quad(-0.62, -0.42, 0.62, -0.42, 0.5, -0.66, -0.5, -0.66, BRASS);
		layer++;
		disc(0, -0.44, 0.2, 0.07, 10, NIGHT);
		layer++;
		pose(0, -0.44, (stacks - 1) * 7 + stacks * 2.2 * Math.sin(t * 0.5 * stacks), 1);
		quad(-0.12, rise + 0.52, 0.12, rise + 0.52, 0.09, 0, -0.09, 0, STEEL_DARK);
		layer++;
		for (int i = 0; i < 5; i++) {
			double y = rise + 0.44 - i * 0.12 - (t * 0.012) % 0.12;
			if (y > 0.02) bar(-0.17, y - 0.04, 0.17, y + 0.05, 0.055, STEEL);
		}
		layer++;
		quad(-0.36, rise + 0.52, 0.36, rise + 0.52, 0.29, rise + 0.78, -0.29, rise + 0.78, STEEL);
		quad(-0.29, rise + 0.78, 0.29, rise + 0.78, 0.2, rise + 0.86, -0.2, rise + 0.86, 0xE4E8F0);
		layer++;
		double slot = 0.26 * Math.cos(t * 0.09);
		quad(slot - 0.05, rise + 0.52, slot + 0.05, rise + 0.52, slot * 0.8 + 0.04, rise + 0.78, slot * 0.8 - 0.04, rise + 0.78, NIGHT);
	}
}
