package amaguri.karakuri.bossclient;

import static amaguri.karakuri.bossclient.Rig.*;

/** 親方3体の形（MC非依存）。0=番頭 1=鍛冶頭 2=駅長機。 */
final class BossMeshes {
	private static final int BRASS = 0xC4983E, BRASS_LIGHT = 0xE8C66E, BRASS_DARK = 0x7A5A22, IRON = 0x4A4E56, IRON_DARK = 0x2C2F36, WOOD = 0x6B4426, WOOD_DARK = 0x3A2416,
		CREAM = 0xEADCB8, INK = 0x1C1A20, GLOW = 0xFFC050;

	private static final Rig[] ALL = new Rig[3];

	private BossMeshes() {}

	static Rig of(int kind) {
		if (ALL[kind] == null) ALL[kind] = (kind == 0 ? clerk() : kind == 1 ? smith() : station()).done();
		return ALL[kind];
	}

	// ===== 番頭: 裾に車輪を隠した茶運びの体、肩衣、背に大算盤、左手に盆と湯のみ、右手に大筆 =====

	private static Rig clerk() {
		int indigo = 0x2B3A66, indigoDark = 0x1E2949, red = 0x9C2F2A, bead = 0xA8442E, cloth = 0x39507F;
		Rig r = new Rig();
		r.at(ROOT, 0, 0, 0);
		// 裾: ひだの袴
		r.at(HIPS, 0, 1.0, 0);
		r.lathe(1, 24, 0, 0, 0, new double[][] {{-0.55, 1.62}, {-0.4, 1.66}, {0.5, 1.36}, {1.35, 1.0}, {1.6, 0.98}}, false, indigo, indigoDark);
		r.lathe(1, 24, 0, 0, 0, new double[][] {{-0.62, 1.64}, {-0.62, 1.72}, {-0.4, 1.72}, {-0.4, 1.6}}, false, BRASS);
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * 2 * (i + 0.5) / 8;
			r.box(BRASS_LIGHT, Math.sin(a) * 1.38, 0.42, Math.cos(a) * 1.38, 0.22, 0.22, 0.22);
		}
		r.tube(1, 12, 0, -0.62, 0, 0.7, 0.3, false, WOOD_DARK);
		// 帯と帳場の引き出し
		r.lathe(1, 20, 0, 1.5, 0, new double[][] {{0, 1.04}, {0.42, 1.08}}, false, red);
		r.lathe(1, 20, 0, 1.6, 0, new double[][] {{0, 1.1}, {0.06, 1.1}}, false, BRASS_LIGHT);
		r.lathe(1, 20, 0, 1.8, 0, new double[][] {{0, 1.12}, {0.06, 1.12}}, false, BRASS_LIGHT);
		// 腰の銭箱（弱点）
		r.framed(WOOD, BRASS, -1.35, 1.35, 0.1, 0.7, 1.0, 1.05, 0.12);
		for (int i = 0; i < 3; i++) {
			r.box(WOOD_DARK, -1.74, 1.05 + i * 0.3, 0.1, 0.06, 0.24, 0.8);
			r.box(BRASS_LIGHT, -1.79, 1.05 + i * 0.3, 0.1, 0.06, 0.08, 0.2);
		}
		r.tube(0, 10, -1.8, 1.35, 0.1, 0.17, 0.08, true, GLOW);
		// 車輪
		for (int side = -1; side <= 1; side += 2) {
			r.at(side < 0 ? LEG_R : LEG_L, side * 0.95, 0.5, 0);
			for (int z = 0; z < 1; z++) wheel(r, 0, 0, 0, 0.5, 0.26, WOOD, BRASS);
		}
		// 胴: 合わせ襟、胸の歯車（弱点）
		r.at(BODY, 0, 2.75, 0);
		r.lathe(1, 20, 0, 0, 0, new double[][] {{-0.1, 1.0}, {0.5, 1.12}, {1.2, 1.18}, {1.7, 0.98}, {1.95, 0.5}}, false, cloth, cloth, indigo);
		r.tube(2, 20, 0, 0.75, 1.02, 0.66, 0.24, false, BRASS_DARK);
		r.tube(2, 20, 0, 0.75, 1.1, 0.58, 0.14, false, INK);
		r.gear(2, 10, 0, 0.75, 1.2, 0.5, 0.12, BRASS_LIGHT, BRASS_DARK);
		r.tube(2, 10, 0, 0.75, 1.27, 0.2, 0.1, true, GLOW);
		r.rivets(2, 12, 0, 0.75, 1.15, 0.62, 0.07, BRASS_LIGHT);
		for (int s = -1; s <= 1; s += 2) {
			// 襟
			r.quad(CREAM, false, s < 0 ? -0.62 : 0.1, 1.45, 1.0, s < 0 ? -0.1 : 0.62, 1.45, 1.0, s < 0 ? -0.16 : 0.5, 1.98, 0.62, s < 0 ? -0.5 : 0.16, 1.98, 0.62);
			// 肩衣: 前後へ張り出す大きな板
			for (int k = 0; k < 2; k++) {
				double z = k == 0 ? 0.62 : -0.62;
				double[] in = {s * 0.55, 1.95, z * 0.6}, top = {s * 2.15, 1.75, z}, low = {s * 1.75, 0.9, z * 1.1}, foot = {s * 0.6, 0.35, z * 1.75};
				plate(r, k == 0 ? indigo : indigoDark, in, top, low, foot, 0.08);
			}
			plate(r, BRASS, new double[] {s * 2.15, 1.8, 0.66}, new double[] {s * 2.15, 1.8, -0.66}, new double[] {s * 2.05, 1.62, -0.66}, new double[] {s * 2.05, 1.62, 0.66}, 0.08);
			plate(r, indigo, new double[] {s * 0.55, 2.0, 0.42}, new double[] {s * 0.55, 2.0, -0.42}, new double[] {s * 2.12, 1.78, -0.62}, new double[] {s * 2.12, 1.78, 0.62}, 0.08);
			r.tube(2, 12, s * 1.28, 1.35, 0.86, 0.24, 0.08, false, CREAM);
			// 紋は算盤の珠
			r.lathe(1, 4, s * 1.28, 1.35, 0.9, new double[][] {{-0.1, 0.03}, {0, 0.2}, {0.1, 0.03}}, false, red);
		}
		// 首と頭
		r.at(HEAD, 0, 4.7, 0);
		r.tube(1, 12, 0, 0, 0, 0.3, 0.5, false, BRASS_DARK);
		r.lathe(1, 18, 0, 0.75, 0.02, new double[][] {{-0.62, 0.3}, {-0.5, 0.52}, {-0.2, 0.68}, {0.2, 0.7}, {0.48, 0.55}, {0.62, 0.25}, {0.65, 0}}, false, CREAM);
		// 月代と髷
		r.lathe(1, 18, 0, 0.86, -0.1, new double[][] {{-0.35, 0.66}, {0.15, 0.68}, {0.45, 0.5}, {0.6, 0.2}, {0.62, 0}}, false, INK);
		r.box(INK, 0, 1.55, -0.28, 0.3, 0.2, 0.62);
		r.box(red, 0, 1.52, -0.08, 0.34, 0.12, 0.12);
		r.box(INK, 0, 1.66, 0.12, 0.26, 0.14, 0.5);
		// 片眼鏡と細い目、口（番頭の札）
		r.tube(2, 14, -0.27, 0.78, 0.66, 0.24, 0.12, false, BRASS);
		r.tube(2, 14, -0.27, 0.78, 0.7, 0.18, 0.1, true, GLOW);
		r.tube(2, 10, -0.27, 0.78, 0.74, 0.07, 0.06, false, INK);
		r.box(BRASS, -0.52, 0.45, 0.6, 0.03, 0.6, 0.03);
		r.box(INK, 0.27, 0.78, 0.67, 0.3, 0.07, 0.06);
		r.box(INK, -0.27, 1.08, 0.6, 0.32, 0.07, 0.08);
		r.box(INK, 0.27, 1.06, 0.6, 0.32, 0.07, 0.08);
		r.box(0xD8C49A, 0, 0.62, 0.72, 0.14, 0.26, 0.12, 0.6, false);
		r.box(red, 0, 0.36, 0.62, 0.34, 0.09, 0.08);
		for (int s = -1; s <= 1; s += 2) {
			r.box(BRASS_DARK, s * 0.2, 0.24, 0.52, 0.03, 0.42, 0.03);
			r.tube(0, 10, s * 0.7, 0.72, 0, 0.16, 0.1, false, BRASS);
		}
		// 腕: 右=大筆 左=盆と湯のみ
		for (int s = -1; s <= 1; s += 2) {
			boolean right = s < 0;
			r.at(right ? ARM_R : ARM_L, s * 1.5, 4.15, 0);
			r.lathe(1, 12, 0, 0, 0, new double[][] {{0.25, 0.28}, {0.05, 0.42}, {-0.9, 0.52}, {-1.15, 0.66}}, false, indigo, indigoDark);
			r.lathe(1, 12, 0, 0, 0, new double[][] {{-1.16, 0.58}, {-1.16, 0.69}, {-1.05, 0.68}}, false, CREAM);
			r.at(right ? FORE_R : FORE_L, s * 1.5, 3.05, 0);
			r.tube(1, 10, 0, -0.45, 0, 0.2, 1.0, false, WOOD);
			r.tube(1, 10, 0, -0.1, 0, 0.29, 0.16, false, BRASS);
			r.tube(1, 10, 0, -0.75, 0, 0.27, 0.16, false, BRASS);
			r.at(right ? HAND_R : HAND_L, s * 1.5, 1.95, 0);
			r.box(CREAM, 0, -0.1, 0, 0.44, 0.42, 0.44);
			for (int k = 0; k < 4; k++) r.box(CREAM, -0.16 + k * 0.11, -0.36, 0.12, 0.09, 0.3, 0.12);
			if (right) {
				// 大筆。柄は手から前へ
				r.tube(2, 10, 0, -0.24, 0.7, 0.12, 3.0, false, 0x7C2A24, 0x8E342C);
				r.tube(2, 10, 0, -0.24, 2.2, 0.2, 0.4, false, BRASS);
				r.lathe(2, 12, 0, -0.24, 2.4, new double[][] {{0, 0.2}, {0.3, 0.34}, {0.65, 0.26}, {1.05, 0}}, false, CREAM);
				r.lathe(2, 12, 0, -0.24, 2.92, new double[][] {{0, 0.32}, {0.15, 0.27}, {0.56, 0}}, false, INK);
				r.tube(2, 10, 0, -0.24, -0.85, 0.16, 0.14, false, BRASS_LIGHT);
			} else {
				r.lathe(1, 20, 0, -0.42, 0.75, new double[][] {{0, 0.9}, {0.07, 1.05}, {0.22, 1.1}, {0.22, 1.0}, {0.1, 0.94}, {0.1, 0}}, false, 0x7C2A24);
				r.lathe(1, 16, 0, -0.32, 0.75, new double[][] {{0, 0.32}, {0.12, 0.36}, {0.2, 0.5}, {0.75, 0.58}, {0.75, 0.5}, {0.6, 0.48}}, false, 0x8FB0A0, 0x86A698);
				r.tube(1, 16, 0, 0.26, 0.75, 0.48, 0.06, true, 0x9CCB5A);
			}
		}
		// 背: ぜんまいの鍵（弱点）
		r.at(A, 0, 3.35, -1.05);
		r.tube(2, 10, 0, 0, -0.2, 0.18, 0.5, false, BRASS_DARK);
		r.tube(2, 10, 0, 0, -0.32, 0.24, 0.12, true, GLOW);
		for (int s = -1; s <= 1; s += 2) {
			r.lathe(2, 14, s * 0.42, 0, -0.5, new double[][] {{-0.08, 0.4}, {0.08, 0.4}}, false, BRASS_LIGHT);
			r.lathe(2, 14, s * 0.42, 0, -0.5, new double[][] {{-0.1, 0.2}, {0.1, 0.2}}, false, INK);
		}
		r.box(BRASS, 0, 0, -0.5, 0.3, 0.24, 0.14);
		// 背の大算盤。盤=BACK 上の珠=D
		r.at(BACK, 0, 4.05, -0.95);
		double w = 5.4, h = 2.7, base = 0.15;
		for (int s = -1; s <= 1; s += 2) {
			r.box(WOOD_DARK, s * (w / 2), base + h / 2, 0, 0.3, h + 0.3, 0.42);
			r.box(WOOD_DARK, 0, base + h / 2 + s * h / 2, 0, w, 0.3, 0.42);
			for (int t = -1; t <= 1; t += 2) {
				r.box(BRASS, s * (w / 2 - 0.1), base + h / 2 + t * (h / 2 - 0.1), 0, 0.62, 0.62, 0.5);
				r.box(BRASS_LIGHT, s * (w / 2 - 0.1), base + h / 2 + t * (h / 2 - 0.1), 0.27, 0.16, 0.16, 0.06);
			}
			r.box(WOOD_DARK, s * 0.7, -0.35, 0.1, 0.24, 1.0, 0.3);
		}
		r.box(BRASS_DARK, 0, base + h * 0.68, 0, w - 0.3, 0.13, 0.36);
		int rods = 9;
		for (int i = 0; i < rods; i++) {
			double x = (i - (rods - 1) / 2.0) * 0.54;
			r.tube(1, 6, x, base + h / 2, 0, 0.045, h - 0.2, false, BRASS_DARK);
			int up = (i * 7 + 3) % 5;
			for (int k = 0; k < 4; k++) bead(r, x, base + 0.3 + k * 0.29 + (k >= up ? 0.32 : 0), bead);
		}
		r.at(D, 0, 4.05, -0.95);
		for (int i = 0; i < rods; i++) bead(r, (i - (rods - 1) / 2.0) * 0.54, base + h * 0.68 + (i % 3 == 0 ? 0.24 : 0.54), 0xD9A63C);
		return r;
	}

	private static void bead(Rig r, double x, double y, int color) {
		r.lathe(1, 6, x, y, 0, new double[][] {{-0.13, 0.07}, {0, 0.24}, {0.13, 0.07}}, false, color, mix(color, 0.86));
	}

	private static int mix(int c, double f) {
		return (int) ((c >> 16 & 255) * f) << 16 | (int) ((c >> 8 & 255) * f) << 8 | (int) ((c & 255) * f);
	}

	/** 4点の板に厚みをつける。 */
	private static void plate(Rig r, int color, double[] a, double[] b, double[] c, double[] d, double thick) {
		double ux = c[0] - a[0], uy = c[1] - a[1], uz = c[2] - a[2], vx = d[0] - b[0], vy = d[1] - b[1], vz = d[2] - b[2];
		double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, len = Math.sqrt(nx * nx + ny * ny + nz * nz) * 2 / thick;
		nx /= len;
		ny /= len;
		nz /= len;
		double[][] p = {a, b, c, d};
		double[][] f = new double[4][], g = new double[4][];
		for (int i = 0; i < 4; i++) {
			f[i] = new double[] {p[i][0] + nx, p[i][1] + ny, p[i][2] + nz};
			g[i] = new double[] {p[i][0] - nx, p[i][1] - ny, p[i][2] - nz};
		}
		q(r, color, f[0], f[1], f[2], f[3]);
		q(r, mix(color, 0.85), g[3], g[2], g[1], g[0]);
		for (int i = 0; i < 4; i++) q(r, mix(color, 0.9), f[(i + 1) % 4], f[i], g[i], g[(i + 1) % 4]);
	}

	private static void q(Rig r, int color, double[] a, double[] b, double[] c, double[] d) {
		r.quad(color, false, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
	}

	/** 輻のある車輪（車軸は x）。 */
	private static void wheel(Rig r, double x, double y, double z, double radius, double thick, int color, int rim) {
		r.lathe(0, 18, x, y, z, new double[][] {{-thick / 2, -radius * 0.8}, {-thick / 2, radius}, {thick / 2, radius}, {thick / 2, -radius * 0.8}}, false, rim);
		r.tube(0, 10, x, y, z, radius * 0.28, thick * 1.4, false, rim);
		r.tube(0, 18, x, y, z, radius * 0.86, thick * 0.3, false, mix(color, 0.6));
		for (int i = 0; i < 4; i++) {
			double a = Math.PI * i / 4;
			for (int s = -1; s <= 1; s += 2) r.box(color, x, y + Math.cos(a) * s * radius * 0.5, z + Math.sin(a) * s * radius * 0.5, thick * 0.7, i == 0 ? radius * 0.9 : 0.14, i == 2 ? radius * 0.9 : 0.14);
		}
	}

	// ===== 鍛冶頭: 炉の胴、背に火床と煙突、左肩に圧力罐、右手に大槌、左手に火箸 =====

	private static Rig smith() {
		int hide = 0x5A3A28, hideDark = 0x40291C, copper = 0xB0653A, copperDark = 0x7E4526, brick = 0x7B4034, fire = 0xFF7A20, hot = 0xFFC84A;
		Rig r = new Rig();
		r.at(ROOT, 0, 0, 0);
		r.at(HIPS, 0, 1.75, 0);
		r.lathe(1, 16, 0, 0, 0, new double[][] {{-0.35, 1.0}, {0, 1.2}, {0.45, 1.3}}, false, IRON_DARK);
		r.lathe(1, 16, 0, 0.1, 0, new double[][] {{0, 1.34}, {0.26, 1.4}}, false, hide);
		r.tube(2, 12, 0, 0.23, 1.38, 0.3, 0.14, false, BRASS);
		r.box(BRASS_DARK, 0, 0.23, 1.47, 0.36, 0.08, 0.06);
		// 前掛け
		plate(r, hide, new double[] {-0.85, 0.15, 1.2}, new double[] {0.85, 0.15, 1.2}, new double[] {1.0, -1.15, 1.32}, new double[] {-1.0, -1.15, 1.32}, 0.12);
		plate(r, hideDark, new double[] {-0.98, -0.95, 1.4}, new double[] {0.98, -0.95, 1.4}, new double[] {1.02, -1.2, 1.42}, new double[] {-1.02, -1.2, 1.42}, 0.1);
		for (int i = -2; i <= 2; i++) r.box(BRASS, i * 0.4, -1.07, 1.5, 0.1, 0.1, 0.06);
		// 脚
		for (int s = -1; s <= 1; s += 2) {
			r.at(s < 0 ? LEG_R : LEG_L, s * 0.78, 1.7, 0);
			r.tube(1, 12, 0, -0.4, 0, 0.42, 0.9, false, IRON);
			r.lathe(1, 12, 0, -0.75, 0, new double[][] {{-0.55, 0.62}, {-0.1, 0.58}, {0.12, 0.42}}, false, copper, copperDark);
			r.rivets(1, 8, 0, -0.95, 0, 0.6, 0.1, BRASS_LIGHT);
			r.box(IRON_DARK, 0, -1.48, 0.22, 1.05, 0.44, 1.6, 0.86, false);
			r.box(BRASS, 0, -1.55, 0.98, 0.9, 0.28, 0.2, 0.8, false);
		}
		// 胴: 炉
		r.at(BODY, 0, 2.2, 0);
		r.lathe(1, 18, 0, 0, 0, new double[][] {{-0.1, 1.3}, {0.35, 1.52}, {1.3, 1.62}, {1.95, 1.4}, {2.3, 0.85}}, false, IRON, 0x434750);
		for (double y : new double[] {0.3, 1.55}) {
			r.lathe(1, 18, 0, y, 0, new double[][] {{0, y < 1 ? 1.55 : 1.62}, {0.2, y < 1 ? 1.6 : 1.58}}, false, BRASS);
			r.rivets(1, 14, 0, y + 0.1, 0, y < 1 ? 1.6 : 1.62, 0.1, BRASS_LIGHT);
		}
		// 覗き窓（弱点）
		r.tube(2, 18, 0, 0.98, 1.45, 0.72, 0.36, false, BRASS_DARK);
		r.tube(2, 18, 0, 0.98, 1.56, 0.6, 0.22, true, fire);
		r.tube(2, 12, 0, 0.98, 1.62, 0.34, 0.16, true, hot);
		for (int i = -1; i <= 1; i++) r.box(IRON_DARK, i * 0.3, 0.98, 1.72, 0.09, 1.15 - Math.abs(i) * 0.25, 0.08);
		r.box(IRON_DARK, 0, 0.98, 1.72, 1.2, 0.09, 0.08);
		r.rivets(2, 10, 0, 0.98, 1.63, 0.67, 0.09, BRASS_LIGHT);
		for (int s = -1; s <= 1; s += 2) {
			// 肩当て
			r.lathe(1, 14, s * 1.7, 1.85, 0, new double[][] {{-0.3, 0.82}, {0.1, 0.78}, {0.4, 0.5}, {0.5, 0}}, false, copper, copper, copperDark);
			r.rivets(1, 8, s * 1.7, 1.6, 0, 0.82, 0.1, BRASS_LIGHT);
			// 胴から背へ回る管
			r.tube(2, 8, s * 1.2, 0.45, -0.9, 0.14, 1.5, false, copper);
		}
		// 左肩の圧力罐（弱点）
		r.at(B, 1.75, 4.55, -0.15);
		r.lathe(1, 14, 0, 0, 0, new double[][] {{-0.1, 0.36}, {0, 0.46}, {0.85, 0.46}, {1.05, 0.3}, {1.12, 0}}, false, copper, copperDark);
		r.lathe(1, 14, 0, 0.12, 0, new double[][] {{0, 0.5}, {0.1, 0.5}}, false, BRASS_LIGHT);
		r.lathe(1, 14, 0, 0.68, 0, new double[][] {{0, 0.5}, {0.1, 0.5}}, false, BRASS_LIGHT);
		r.tube(2, 14, 0, 0.44, 0.47, 0.27, 0.14, false, BRASS);
		r.tube(2, 14, 0, 0.44, 0.51, 0.21, 0.1, true, CREAM);
		r.box(0xB02A20, 0.05, 0.48, 0.58, 0.05, 0.2, 0.03);
		r.tube(1, 8, 0, 1.2, 0, 0.09, 0.3, false, BRASS);
		// 頭: 頭巾の鉄面、巻き手ぬぐい、鎖ひげ
		r.at(HEAD, 0, 4.45, 0.35);
		r.tube(1, 12, 0, -0.05, -0.15, 0.55, 0.4, false, IRON_DARK);
		r.lathe(1, 14, 0, 0.6, 0, new double[][] {{-0.55, 0.6}, {-0.2, 0.74}, {0.25, 0.72}, {0.55, 0.5}, {0.7, 0.18}, {0.72, 0}}, false, IRON, 0x545862);
		r.lathe(1, 14, 0, 0.82, 0, new double[][] {{0, 0.76}, {0.12, 0.8}, {0.24, 0.72}}, false, CREAM, 0xB23A2C);
		r.box(CREAM, -0.7, 0.95, -0.35, 0.3, 0.26, 0.3);
		plate(r, CREAM, new double[] {-0.8, 0.95, -0.4}, new double[] {-0.6, 1.0, -0.5}, new double[] {-1.0, 0.35, -0.8}, new double[] {-1.2, 0.4, -0.65}, 0.06);
		r.box(INK, 0, 0.6, 0.66, 1.0, 0.24, 0.2);
		for (int s = -1; s <= 1; s += 2) r.box(fire, s * 0.25, 0.6, 0.76, 0.26, 0.12, 0.06, 1, true);
		r.box(BRASS, 0, 0.42, 0.76, 0.18, 0.5, 0.14, 0.7, false);
		for (int i = -4; i <= 4; i++) {
			int links = 4 - Math.abs(i) / 2;
			for (int k = 0; k < links; k++) r.box((k + i & 1) == 0 ? BRASS : BRASS_DARK, i * 0.14, 0.12 - k * 0.2, 0.68 - Math.abs(i) * 0.06, 0.12, 0.19, 0.12);
		}
		// 腕
		for (int s = -1; s <= 1; s += 2) {
			boolean right = s < 0;
			r.at(right ? ARM_R : ARM_L, s * 1.95, 3.95, 0);
			r.tube(1, 12, 0, -0.45, 0, right ? 0.46 : 0.4, 1.1, false, IRON, 0x434750);
			r.tube(0, 12, 0, -1.05, 0, 0.44, 0.86, false, BRASS);
			r.at(right ? FORE_R : FORE_L, s * 1.95, 2.9, 0);
			r.lathe(1, 12, 0, 0, 0, new double[][] {{-1.2, 0.46}, {-0.5, 0.56}, {-0.1, 0.42}}, false, copper, copperDark);
			r.tube(1, 12, 0, -1.08, 0, 0.54, 0.2, false, BRASS);
			r.rivets(1, 8, 0, -0.55, 0, 0.55, 0.1, BRASS_LIGHT);
			r.at(right ? HAND_R : HAND_L, s * 1.95, 1.65, 0);
			r.box(IRON_DARK, 0, -0.18, 0, 0.7, 0.62, 0.7, 0.85, false);
			if (right) {
				// 大槌
				r.tube(2, 10, 0, -0.2, 1.05, 0.15, 4.2, false, WOOD, WOOD_DARK);
				for (int k = 0; k < 3; k++) r.tube(2, 10, 0, -0.2, 0.5 + k * 0.7, 0.19, 0.12, false, BRASS_DARK);
				r.box(IRON, 0, -0.2, 3.1, 1.2, 1.9, 1.2);
				for (int t = -1; t <= 1; t += 2) {
					r.box(BRASS, 0, -0.2 + t * 1.0, 3.1, 1.42, 0.3, 1.42);
					r.box(IRON_DARK, 0, -0.2 + t * 1.22, 3.1, 1.2, 0.16, 1.2);
					// 焼けたひび
					double[][] crack = {{-0.75, -0.2, 0.5}, {-0.42, 0.02, 0.36}, {-0.1, -0.12, 0.42}, {0.22, 0.14, 0.34}, {0.5, 0.0, 0.3}};
					for (double[] c : crack) r.box(fire, t * 0.61, -0.2 + c[0], 3.1 + c[1], 0.05, c[2], 0.13, 1, true);
				}
				r.box(BRASS_LIGHT, 0, -0.2, 3.74, 0.6, 0.6, 0.12);
				r.box(IRON_DARK, 0, -0.2, 3.82, 0.3, 0.3, 0.06);
			} else {
				for (int t = -1; t <= 1; t += 2) {
					r.box(IRON_DARK, t * 0.13, -0.25, 0.9, 0.1, 0.12, 1.7);
					r.box(IRON_DARK, t * 0.2, -0.25, 1.95, 0.1, 0.2, 0.6);
				}
				r.box(hot, 0, -0.25, 2.0, 0.34, 0.34, 0.8, 1, true);
			}
		}
		// 背の火床
		r.at(BACK, 0, 2.5, -1.35);
		r.box(brick, 0, 1.0, -0.55, 2.5, 2.3, 1.3, 0.92, false);
		for (int i = 0; i < 5; i++) for (int k = 0; k < 4; k++) {
			double x = -0.95 + k * 0.62 + (i & 1) * 0.12;
			if (Math.abs(x) < 0.62 && i > 0 && i < 4) continue;
			r.box((i + k & 1) == 0 ? 0x8B4C3E : 0x70382E, x, 0.1 + i * 0.44, -1.2 + i * 0.02, 0.5, 0.36, 0.1);
		}
		r.box(IRON_DARK, 0, -0.2, -0.55, 2.7, 0.22, 1.5);
		r.box(IRON, 0, 2.2, -0.55, 2.6, 0.24, 1.45);
		r.framed(fire, IRON_DARK, 0, 0.95, -1.24, 1.1, 1.0, 0.16, 0.16);
		r.box(fire, 0, 0.95, -1.27, 0.82, 0.7, 0.14, 1, true);
		r.box(hot, 0, 0.8, -1.3, 0.5, 0.35, 0.14, 1, true);
		for (int i = -1; i <= 1; i++) r.box(IRON_DARK, i * 0.24, 0.95, -1.4, 0.06, 0.8, 0.06);
		r.lathe(1, 14, 0.45, 2.3, -0.6, new double[][] {{0, 0.5}, {0.3, 0.38}, {1.7, 0.36}, {1.75, 0.5}, {2.05, 0.52}}, false, IRON_DARK, 0x34373F);
		r.lathe(1, 14, 0.45, 3.2, -0.6, new double[][] {{0, 0.4}, {0.12, 0.4}}, false, BRASS);
		r.tube(1, 12, 0.45, 4.36, -0.6, 0.42, 0.06, true, fire);
		r.lathe(1, 12, -0.7, 2.3, -0.6, new double[][] {{0, 0.3}, {0.9, 0.26}, {0.95, 0.34}, {1.1, 0.34}}, false, copperDark, copper);
		return r;
	}

	// ===== 駅長機: 罐を立てた胴に煙室の扉、転輪の台車、腕木の右腕、合図灯の左腕、煙突つきの制帽 =====

	private static Rig station() {
		int navy = 0x26323F, navyDark = 0x1B242E, black = 0x23252B, red = 0xC23A2E, white = 0xEFE8D6, green = 0x58D088;
		Rig r = new Rig();
		r.at(ROOT, 0, 0, 0);
		// 台車
		r.at(HIPS, 0, 1.35, 0);
		r.box(black, 0, 0, 0, 2.3, 0.6, 3.3);
		r.box(BRASS, 0, 0.34, 0, 2.5, 0.12, 3.5);
		r.box(red, 0, -0.05, 1.72, 2.6, 0.5, 0.16);
		for (int s = -1; s <= 1; s += 2) {
			r.tube(2, 12, s * 0.85, -0.05, 1.98, 0.26, 0.36, false, IRON);
			r.tube(2, 12, s * 0.85, -0.05, 2.18, 0.33, 0.1, false, BRASS);
			// 蒸気の筒
			r.tube(2, 12, s * 1.38, -0.1, 1.15, 0.34, 0.95, false, black);
			r.tube(2, 12, s * 1.38, -0.1, 1.66, 0.36, 0.1, false, BRASS);
			r.tube(2, 8, s * 1.4, -0.55, 0, 0.09, 2.2, false, BRASS_LIGHT);
		}
		// 排障器
		for (int i = -4; i <= 4; i++) {
			double x = i * 0.27;
			plate(r, i % 2 == 0 ? IRON : IRON_DARK, new double[] {x - 0.09, -0.3, 1.75}, new double[] {x + 0.09, -0.3, 1.75},
				new double[] {x * 1.12 + 0.09, -1.15, 2.6 - Math.abs(i) * 0.16}, new double[] {x * 1.12 - 0.09, -1.15, 2.6 - Math.abs(i) * 0.16}, 0.08);
		}
		for (int axle = 0; axle < 2; axle++) {
			r.at(axle == 0 ? LEG_R : LEG_L, 0, 0.85, axle == 0 ? 0.9 : -0.9);
			for (int s = -1; s <= 1; s += 2) wheel(r, s * 1.15, 0, 0, 0.85, 0.26, red, IRON);
			r.tube(0, 8, 0, 0, 0, 0.12, 2.2, false, IRON_DARK);
		}
		// 裾と胴
		r.at(BODY, 0, 1.9, 0);
		r.lathe(1, 20, 0, 0, -0.1, new double[][] {{-0.15, 1.3}, {0.4, 1.18}, {0.7, 1.1}}, false, navy, navyDark);
		r.lathe(1, 20, 0, 0, -0.1, new double[][] {{0.7, 1.12}, {1.0, 1.28}, {2.3, 1.34}, {2.75, 1.05}, {3.0, 0.6}}, false, black, 0x2A2D34);
		for (double y : new double[] {0.72, 2.28}) {
			r.lathe(1, 20, 0, y, -0.1, new double[][] {{0, y < 1 ? 1.2 : 1.36}, {0.13, y < 1 ? 1.25 : 1.36}}, false, BRASS);
		}
		// 裾の後ろ尾
		plate(r, navy, new double[] {-1.0, 0.5, -1.1}, new double[] {-0.05, 0.5, -1.3}, new double[] {-0.1, -1.1, -2.1}, new double[] {-1.3, -1.0, -1.8}, 0.1);
		plate(r, navy, new double[] {0.05, 0.5, -1.3}, new double[] {1.0, 0.5, -1.1}, new double[] {1.3, -1.0, -1.8}, new double[] {0.1, -1.1, -2.1}, 0.1);
		// 煙室の扉（弱点）
		r.tube(2, 22, 0, 1.55, 1.05, 1.02, 0.5, false, black);
		r.tube(2, 22, 0, 1.55, 1.24, 0.95, 0.24, false, BRASS);
		r.lathe(2, 22, 0, 1.55, 1.3, new double[][] {{0, 0.88}, {0.14, 0.82}, {0.26, 0.5}, {0.3, 0}}, false, 0x33363E, 0x383C45);
		r.rivets(2, 14, 0, 1.55, 1.37, 0.91, 0.08, BRASS_LIGHT);
		r.tube(2, 12, 0, 1.55, 1.6, 0.3, 0.12, true, GLOW);
		r.box(BRASS_LIGHT, 0, 1.55, 1.7, 0.86, 0.09, 0.07);
		r.box(BRASS_LIGHT, 0, 1.55, 1.7, 0.09, 0.86, 0.07);
		for (int i = -1; i <= 1; i += 2) r.box(BRASS_DARK, 0.92, 1.55 + i * 0.4, 1.36, 0.5, 0.14, 0.14);
		// 車番の札と金ボタン
		r.framed(red, BRASS_LIGHT, 0, 0.56, 1.2, 1.1, 0.42, 0.1, 0.08);
		for (int i = 0; i < 3; i++) r.box(white, -0.26 + i * 0.26, 0.56, 1.27, 0.12, 0.24, 0.03);
		for (int s = -1; s <= 1; s += 2) {
			r.lathe(1, 14, s * 1.45, 2.42, -0.1, new double[][] {{-0.08, 0.55}, {0.08, 0.6}, {0.2, 0.42}, {0.22, 0}}, false, BRASS);
			for (int i = 0; i < 10; i++) {
				double a = Math.PI * 2 * i / 10;
				r.box(BRASS_LIGHT, s * 1.45 + Math.sin(a) * 0.55, 2.2, -0.1 + Math.cos(a) * 0.55, 0.1, 0.34, 0.1);
			}
		}
		// 背の罐の圧力計（弱点）と炭庫
		r.at(BACK, 0, 3.3, -1.25);
		r.box(navyDark, 0, 0.1, -0.45, 1.9, 1.9, 1.0, 0.94, false);
		r.box(BRASS, 0, 1.08, -0.45, 1.95, 0.12, 1.05);
		for (int i = 0; i < 9; i++) r.box(INK + (i % 3) * 0x080808, -0.65 + i % 3 * 0.62, 1.22 + (i % 2) * 0.1, -0.75 + i / 3 * 0.3, 0.5, 0.36, 0.42, 0.6, false);
		r.tube(2, 18, 0, 0.1, -1.02, 0.62, 0.22, false, BRASS);
		r.tube(2, 18, 0, 0.1, -1.08, 0.52, 0.2, true, 0xFFE8B0);
		for (int i = 0; i < 7; i++) {
			double a = Math.toRadians(-120 + i * 40);
			r.box(i > 4 ? red : INK, Math.sin(a) * 0.4, 0.1 + Math.cos(a) * 0.4, -1.2, 0.07, 0.07, 0.04);
		}
		r.box(red, 0.1, 0.2, -1.21, 0.07, 0.42, 0.04);
		for (int s = -1; s <= 1; s += 2) {
			r.tube(1, 8, s * 1.12, 0.1, -0.4, 0.13, 2.4, false, BRASS_DARK, BRASS);
			r.lathe(1, 8, s * 1.12, 1.3, -0.4, new double[][] {{0, 0.12}, {0.2, 0.22}, {0.3, 0.22}}, false, BRASS_LIGHT);
		}
		// 頭: 前照灯の一つ目、真鍮の口ひげ、煙突つきの制帽
		r.at(HEAD, 0, 4.95, 0);
		r.tube(1, 12, 0, 0.02, 0, 0.45, 0.4, false, BRASS_DARK);
		r.tube(2, 18, 0, 0.62, 0.02, 0.6, 0.95, false, black);
		r.lathe(2, 18, 0, 0.62, 0.48, new double[][] {{0, 0.6}, {0.05, 0.68}, {0.2, 0.68}, {0.2, -0.54}}, false, BRASS);
		r.tube(2, 18, 0, 0.62, 0.58, 0.55, 0.12, true, 0xFFE9A8);
		// 灯の中の歯車の瞳と、真鍮のまぶた
		r.tube(2, 18, 0, 0.62, 0.65, 0.33, 0.04, false, INK);
		r.gear(2, 8, 0, 0.62, 0.68, 0.27, 0.04, BRASS_DARK, INK);
		r.tube(2, 12, 0, 0.62, 0.71, 0.11, 0.05, true, 0xFFFFF0);
		plate(r, BRASS, new double[] {-0.52, 1.02, 0.7}, new double[] {0.52, 1.02, 0.7}, new double[] {0.5, 0.86, 0.76}, new double[] {-0.5, 0.86, 0.76}, 0.08);
		for (int s = -1; s <= 1; s += 2) {
			plate(r, BRASS_LIGHT, new double[] {s * 0.04, 0.26, 0.74}, new double[] {s * 0.42, 0.3, 0.7}, new double[] {s * 0.78, 0.12, 0.6}, new double[] {s * 0.08, 0.02, 0.74}, 0.1);
			r.tube(0, 12, s * 0.62, 0.6, 0, 0.26, 0.16, false, BRASS);
		}
		r.lathe(1, 18, 0, 1.12, 0.02, new double[][] {{0, 0.66}, {0.28, 0.68}, {0.3, 0.86}, {0.52, 0.92}, {0.62, 0.8}}, false, navy);
		r.lathe(1, 18, 0, 1.2, 0.02, new double[][] {{0, 0.7}, {0.14, 0.7}}, false, red);
		plate(r, INK, new double[] {-0.55, 1.14, 0.55}, new double[] {0.55, 1.14, 0.55}, new double[] {0.42, 1.0, 1.05}, new double[] {-0.42, 1.0, 1.05}, 0.07);
		r.tube(2, 10, 0, 1.38, 0.78, 0.17, 0.12, false, BRASS_LIGHT);
		r.lathe(1, 14, 0, 1.72, -0.05, new double[][] {{0, 0.34}, {0.15, 0.27}, {0.62, 0.27}, {0.68, 0.42}, {0.86, 0.45}}, false, black, 0x2E3138);
		r.lathe(1, 14, 0, 2.32, -0.05, new double[][] {{0, 0.31}, {0.07, 0.42}}, false, BRASS);
		// 右腕: 腕木
		r.at(ARM_R, -1.6, 4.15, -0.1);
		r.tube(0, 14, -0.1, 0, 0, 0.42, 0.5, false, BRASS);
		r.tube(1, 10, -0.1, -0.5, 0, 0.26, 1.0, false, navy, navyDark);
		r.at(FORE_R, -1.7, 3.1, -0.1);
		r.tube(0, 12, 0, 0, 0, 0.3, 0.5, false, IRON);
		r.at(HAND_R, -1.7, 3.0, -0.1);
		for (int i = 0; i < 6; i++) r.box(i % 2 == 0 ? red : white, 0, -0.45 - i * 0.55, 0, 0.18, 0.56, 0.92);
		for (int s = -1; s <= 1; s += 2) r.box(BRASS, 0, -1.85, s * 0.48, 0.26, 3.4, 0.09);
		r.tube(0, 14, 0, -0.2, 0, 0.44, 0.3, false, BRASS_DARK);
		r.tube(0, 14, 0, -0.2, 0, 0.3, 0.36, true, red);
		r.box(BRASS, 0, -3.55, 0, 0.26, 0.14, 1.04);
		// 左腕: 合図灯（弱点）
		r.at(ARM_L, 1.6, 4.15, -0.1);
		r.tube(0, 14, 0.1, 0, 0, 0.42, 0.5, false, BRASS);
		r.tube(1, 10, 0.1, -0.5, 0, 0.26, 1.0, false, navy, navyDark);
		r.at(FORE_L, 1.7, 3.1, -0.1);
		r.tube(1, 10, 0, -0.4, 0, 0.24, 1.0, false, navy, navyDark);
		r.tube(1, 10, 0, -0.72, 0, 0.32, 0.2, false, BRASS);
		r.at(HAND_L, 1.7, 2.15, -0.1);
		r.box(white, 0, -0.1, 0, 0.42, 0.4, 0.42);
		r.tube(0, 8, 0, -0.35, 0, 0.06, 0.5, false, IRON);
		r.lathe(1, 12, 0, -1.55, 0, new double[][] {{0, 0.44}, {0.12, 0.44}, {0.12, 0.34}}, false, BRASS);
		r.tube(1, 12, 0, -1.08, 0, 0.36, 0.72, true, green);
		r.tube(1, 10, 0, -1.08, 0, 0.18, 0.76, true, 0xE8FFE8);
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 4 + Math.PI / 2 * i;
			r.box(BRASS_DARK, Math.cos(a) * 0.38, -1.08, Math.sin(a) * 0.38, 0.07, 0.8, 0.07);
		}
		r.lathe(1, 12, 0, -0.72, 0, new double[][] {{0, 0.46}, {0.2, 0.36}, {0.34, 0.12}, {0.36, 0}}, false, BRASS);
		return r;
	}
}
