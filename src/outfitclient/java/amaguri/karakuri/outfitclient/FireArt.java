package amaguri.karakuri.outfitclient;

import static amaguri.karakuri.outfitclient.CraftArt.argb;
import static amaguri.karakuri.outfitclient.CraftArt.blend;
import static amaguri.karakuri.outfitclient.CraftArt.clamp;
import static amaguri.karakuri.outfitclient.CraftArt.ease;
import static amaguri.karakuri.outfitclient.CraftArt.rnd;
import static amaguri.karakuri.outfitclient.CraftArt.v;
import static amaguri.karakuri.outfitclient.CraftMesh.move;
import static amaguri.karakuri.outfitclient.CraftMesh.mul;
import static amaguri.karakuri.outfitclient.CraftMesh.rx;
import static amaguri.karakuri.outfitclient.CraftMesh.ry;
import static amaguri.karakuri.outfitclient.CraftMesh.rz;
import static amaguri.karakuri.outfitclient.CraftMesh.scale;

import amaguri.karakuri.outfit.CraftPayload;

/** 花火師の道具の絵（MC非依存）。歯車の形に開くのが、この一座の花火の印。 */
final class FireArt {
	/** 花の色の組 {外, 中, 芯}。 */
	private static final int[][] DYE = {{0xE8473F, 0xFFB040, 0xFFF0C0}, {0x4A8FE0, 0x8FE0FF, 0xFFFFFF}, {0x58C070, 0xD8F080, 0xFFF6D0}, {0xB56BD6, 0xFF90C8, 0xFFE8F4}, {0xF2A030, 0xFFE070, 0xFFFFFF}};
	private static final int PAPER = 0xF2E6C8, RED = 0xC23A2E, GOLD = 0xE8B84A, BAMBOO = 0x8FA04A, ROPE = 0xC9A25C, SOOT = 0x2A2422;

	private final CraftArt a;
	private CraftArt.Prop p;
	private double t;

	FireArt(CraftArt a) {
		this.a = a;
	}

	boolean draw(CraftArt.Prop prop) {
		p = prop;
		t = prop.t;
		switch (prop.kind) {
			case CraftPayload.CRACKER -> cracker();
			case CraftPayload.BURST -> burst();
			case CraftPayload.MOUSE -> mouse();
			case CraftPayload.FUSE -> fuse();
			case CraftPayload.MORTAR -> mortar();
			case CraftPayload.BLOOM -> bloom();
			case CraftPayload.EMBER -> ember();
			default -> {
				return false;
			}
		}
		return true;
	}

	/** 球にまんべんなく散る向き。 */
	private static double[] way(int i, int n) {
		double y = 1 - 2 * (i + 0.5) / n, r = Math.sqrt(1 - y * y), b = i * 2.399963;
		return v(Math.cos(b) * r, y, Math.sin(b) * r);
	}

	/** 火花の筋。中心から向き d へ伸び、尾を引いて落ちる。k は開き具合 0〜1、fade は明るさ。 */
	private void spray(double[] c, double[] d, double r, double k, double droop, double width, int near, int far, double fade, double floor) {
		double[] o = null;
		for (int i = 0; i <= 3; i++) {
			double u = k * (1 - i * 0.2 * (1.35 - k * 0.6)), e = 1 - (1 - u) * (1 - u);
			double[] q = {c[0] + d[0] * r * e, Math.max(floor, c[1] + d[1] * r * e - droop * u * u), c[2] + d[2] * r * e};
			if (o != null) a.beam(q, o, width * (1.1 - i * 0.25), argb(blend(far, near, i / 3.0), fade * (0.75 - i * 0.25)), argb(blend(far, near, (i - 1) / 3.0), fade * (1 - i * 0.25)));
			o = q;
		}
	}

	/** 光の歯車。tilt は輪の傾き。 */
	private void gear(double[] c, double r, int teeth, double turn, double tilt, int rgb, double fade, double width) {
		double[] m = mul(move(c[0], c[1], c[2]), rz(tilt), ry(turn));
		int n = teeth * 4;
		double[] o = null;
		for (int i = 0; i <= n; i++) {
			// 歯の先・谷を、少し台形に
			double b = Math.PI * 2 * (i / 4 + new double[] {0, 0.38, 0.5, 0.88}[i % 4]) / teeth, q = r * (i % 4 < 2 ? 1 : 0.8);
			double[] w = CraftMesh.apply(m, Math.cos(b) * q, 0, Math.sin(b) * q);
			if (o != null) a.beam(o, w, width, argb(rgb, fade), argb(rgb, fade));
			o = w;
		}
		double[] w0 = null;
		for (int i = 0; i <= 18; i++) {
			double b = Math.PI * 2 * i / 18;
			double[] w = CraftMesh.apply(m, Math.cos(b) * r * 0.25, 0, Math.sin(b) * r * 0.25);
			if (w0 != null) a.beam(w0, w, width * 0.8, argb(rgb, fade), argb(rgb, fade));
			w0 = w;
		}
		for (int i = 0; i < 6; i++) {
			double b = Math.PI / 3 * i;
			a.beam(CraftMesh.apply(m, Math.cos(b) * r * 0.25, 0, Math.sin(b) * r * 0.25), CraftMesh.apply(m, Math.cos(b) * r * 0.78, 0, Math.sin(b) * r * 0.78), width * 0.7, argb(rgb, fade * 0.2), argb(rgb, fade * 0.8));
		}
	}

	private static final CraftMesh BALL = new CraftMesh().ball(12, 0, 0, 0, 1, 1, 1, RED, RED, 0xA83026).lathe(12, 0, 0, 0, new double[][] {{-0.2, 1.02}, {0.2, 1.02}}, PAPER, GOLD)
		.lathe(6, 0, 0.95, 0, new double[][] {{0, 0.22}, {0.2, 0.18}, {0.2, 0}}, GOLD).rope(4, 0.06, 0.05, new double[][] {v(0, 1.1, 0), v(0.12, 1.4, 0), v(0.05, 1.7, 0.1)}, ROPE);

	private void cracker() {
		if (p.points.length < 2) return;
		double[] c = p.points[0].clone(), w = p.points[1].clone(), o = c.clone();
		for (double s = 0; s < t; s += 1) {
			double k = Math.min(1, t - s);
			o = c.clone();
			for (int i = 0; i < 3; i++) c[i] += w[i] * k;
			w[1] -= 0.05 * k;
		}
		double[] m = mul(move(c[0], c[1], c[2]), ry(t * 23), rx(t * 38), scale(0.17));
		a.put(BALL, m);
		double[] tip = CraftMesh.apply(m, 0.05, 1.75, 0.1);
		a.star(tip, 0.32 + 0.1 * Math.sin(t * 3), 0xFFE070, 1);
		for (int i = 0; i < 5; i++) {
			double b = i * 1.26 + t * 0.9;
			a.beam(tip, v(tip[0] + Math.cos(b) * 0.25 - w[0] * 0.4, tip[1] + Math.sin(b * 1.7) * 0.2, tip[2] + Math.sin(b) * 0.25 - w[2] * 0.4), 0.014, argb(0xFFF0C0, 1), argb(0xFF8030, 0));
		}
		// 赤と金の二本の尾がよじれる
		for (int s = 0; s < 2; s++) for (int i = 0; i < 6; i++) {
			double e = i * 0.35, f = e + 0.35, x = (t - e) * 1.1 + s * Math.PI, y = (t - f) * 1.1 + s * Math.PI;
			if (f > t) break;
			a.beam(v(c[0] - w[0] * e + Math.cos(x) * 0.13, c[1] - w[1] * e + Math.sin(x) * 0.13, c[2] - w[2] * e), v(c[0] - w[0] * f + Math.cos(y) * 0.13, c[1] - w[1] * f + Math.sin(y) * 0.13, c[2] - w[2] * f),
				0.035, argb(s == 0 ? 0xFF5030 : 0xFFC850, 0.8 * (1 - i / 6.0)), argb(s == 0 ? 0xFF5030 : 0xFFC850, 0.8 * (1 - (i + 1) / 6.0)));
		}
	}

	/** 中くらいの花。火の筋・歯車の輪・床を走る輪・紙くず。 */
	private void burst() {
		double[] c = p.points[0];
		int look = p.points.length > 1 ? Math.floorMod((int) p.points[1][0], DYE.length) : 0;
		flower(c, p.size, look, t, p.ticks, c[1] - p.size, p.size > 3 ? 60 : 30);
		double k = t / p.ticks, e = 1 - (1 - clamp(t / 9)) * (1 - clamp(t / 9)), r = p.size * e;
		a.fence(c[0], c[1] - 0.55, c[1] + 0.35 * (1 - k), c[2], r, r * 0.92, argb(DYE[look][1], 0.5 * (1 - clamp(t / 11))), argb(DYE[look][0], 0));
		for (int i = 0; i < 10; i++) {
			double b = i * 2.4 + look, o = (0.06 + 0.1 * rnd(look + 3, i)) * p.size * 0.5 * t, y = c[1] + (0.1 + 0.14 * rnd(look, i)) * t - 0.012 * t * t;
			a.put(i % 2 == 0 ? CONF_A : CONF_B, move(c[0] + Math.cos(b) * o, y, c[2] + Math.sin(b) * o), ry(i * 50 + t * 19), rx(i * 33 + t * 24), scale(clamp((1 - k) * 2.5)));
		}
	}

	private static final CraftMesh CONF_A = new CraftMesh().sheet(1, 1, (u, w) -> v((u - 0.5) * 0.2, 0, (w - 0.5) * 0.13), (u, w) -> RED), CONF_B = new CraftMesh().sheet(1, 1, (u, w) -> v((u - 0.5) * 0.2, 0, (w - 0.5) * 0.13), (u, w) -> PAPER);

	private void flower(double[] c, double r, int look, double s, double life, double floor, int n) {
		if (s < 0 || s > life) return;
		int[] dye = DYE[Math.floorMod(look, DYE.length)];
		double k = s / life, open = clamp(s / (life * 0.55)), fade = clamp((1 - k) * 1.9);
		// 火の花びら。芯から外へ薄れる面で、花に厚みを出す
		double body = clamp(s / 3) * clamp((1 - k * 1.5) * 1.4), reach = r * 0.7 * (1 - (1 - open) * (1 - open));
		if (body > 0) for (int i = 0; i < 18; i++) {
			double[] d = way(i, 18), e = way(i * 5 % 18, 18);
			double sx = d[1] * e[2] - d[2] * e[1], sy = d[2] * e[0] - d[0] * e[2], sz = d[0] * e[1] - d[1] * e[0], len = Math.max(0.2, Math.sqrt(sx * sx + sy * sy + sz * sz)), w = reach * 0.24 / len;
			double[] mid = {c[0] + d[0] * reach * 0.6, c[1] + d[1] * reach * 0.6, c[2] + d[2] * reach * 0.6};
			a.pen.glow(c, v(mid[0] + sx * w, Math.max(floor, mid[1] + sy * w), mid[2] + sz * w), v(c[0] + d[0] * reach, Math.max(floor, c[1] + d[1] * reach), c[2] + d[2] * reach), v(mid[0] - sx * w, Math.max(floor, mid[1] - sy * w), mid[2] - sz * w),
				argb(dye[2], 0.34 * body), argb(dye[1], 0.26 * body), argb(dye[0], 0), argb(dye[1], 0.26 * body));
		}
		if (s < 5) a.star(c, r * (0.75 - s * 0.08), dye[2], 1 - s / 5);
		for (int i = 0; i < n; i++) {
			double[] d = way(i, n);
			double twinkle = k > 0.55 && (i + (int) s) % 3 == 0 ? 0.25 : 1;
			spray(c, d, r * (i % 3 == 0 ? 0.62 : 1), open, r * 0.22, 0.034 + r * 0.011, dye[2], i % 3 == 0 ? dye[1] : dye[0], fade * twinkle, floor);
			if (k > 0.35 && k < 0.9 && i % 2 == 0) {
				double e = 1 - (1 - open) * (1 - open), q = r * (i % 3 == 0 ? 0.62 : 1);
				a.star(v(c[0] + d[0] * q * e, Math.max(floor, c[1] + d[1] * q * e - r * 0.22 * open * open), c[2] + d[2] * q * e), 0.09 + r * 0.02, dye[1], fade * twinkle);
			}
		}
		gear(c, r * 0.72 * (1 - (1 - open) * (1 - open)), r > 6 ? 16 : 10, look * 37 + s * 6, look % 2 == 0 ? 24 : -30, dye[1], fade * 0.9, 0.03 + r * 0.004);
	}

	private static final CraftMesh WHEEL = new CraftMesh().rope(6, 0.075, 0.075, circle(0.26, 12), RED, PAPER, RED, GOLD).box(ROPE, 0, 0, 0, 0.5, 0.05, 0.06).box(ROPE, 0, 0, 0, 0.06, 0.05, 0.5).ball(6, 0, 0, 0, 0.08, 0.08, 0.08, GOLD);

	private static double[][] circle(double r, int n) {
		double[][] q = new double[n + 1][];
		for (int i = 0; i <= n; i++) q[i] = v(Math.cos(Math.PI * 2 * i / n) * r, 0, Math.sin(Math.PI * 2 * i / n) * r);
		return q;
	}

	private void mouse() {
		double[] c = p.points[0];
		int[] dye = DYE[Math.floorMod((int) p.size, DYE.length)];
		double spin = t * 46, grow = clamp(t / 4);
		a.put(WHEEL, move(c[0], c[1], c[2]), rz(12 * Math.sin(t * 0.7)), ry(spin), scale(1.25 * grow));
		// 輪の両端から火が吹き、渦を巻く
		for (int s = 0; s < 2; s++) {
			double[] o = null;
			for (int i = 0; i <= 7; i++) {
				double b = Math.toRadians(-spin) + s * Math.PI + i * 0.36, r = 0.32 + i * 0.1;
				double[] q = {c[0] + Math.cos(b) * r, c[1] + 0.03 * i, c[2] + Math.sin(b) * r};
				if (o != null) a.beam(o, q, 0.075 * (1 - i / 9.0), argb(i < 3 ? dye[2] : dye[1], 0.9 * grow * (1 - (i - 1) / 8.0)), argb(i < 3 ? dye[1] : dye[0], 0.9 * grow * (1 - i / 8.0)));
				o = q;
			}
		}
		double[] o = c;
		for (int i = 0; i < p.trail.size(); i++) {
			double[] q = p.trail.get(i);
			double k = 1 - i / (double) p.trail.size();
			a.beam(o, v(q[0], q[1] - 0.05, q[2]), 0.07 * k, argb(dye[0], 0.55 * k), argb(dye[0], 0.4 * k));
			o = q;
		}
		a.ring(c[0], c[1] - 0.3, c[2], 0, 0.7, argb(dye[1], 0.35 * grow), argb(dye[0], 0));
	}

	private void fuse() {
		int n = p.points.length;
		double head = clamp((t - 2) / 10) * (n - 1);
		for (int i = 0; i + 1 < n; i++) {
			double[] c = p.points[i], d = p.points[i + 1];
			double bang = 12 + i * 2 - t;
			if (bang < 0) continue;
			// 床に落ちた火薬の筋。火が走ると赤く脈打つ
			CraftMesh m = new CraftMesh().rope(5, 0.05, 0.05, new double[][] {v(c[0], c[1] + 0.05, c[2]), v((c[0] + d[0]) / 2 + 0.07 * (i % 2 * 2 - 1), (c[1] + d[1]) / 2 + 0.05, (c[2] + d[2]) / 2), v(d[0], d[1] + 0.05, d[2])}, SOOT, 0x4A3A30);
			a.put(m, CraftMesh.ID);
			boolean lit = i < head;
			if (lit) {
				double beat = 0.45 + 0.4 * Math.sin(t * 1.4 - i);
				a.beam(v(c[0], c[1] + 0.08, c[2]), v(d[0], d[1] + 0.08, d[2]), 0.09, argb(0xFF7020, 0.5 + 0.4 * beat), argb(0xFF7020, 0.5 + 0.4 * beat));
				a.ring(c[0], c[1] + 0.06, c[2], 0.2, 0.55 + 0.5 * clamp(1 - bang / 12), argb(0xFF5020, 0.4 * clamp(1 - bang / 12)), argb(0xFFB040, 0));
				for (int j = 0; j < 2; j++) tongue(c[0] + (j - 0.5) * 0.24, c[1], c[2] + (rnd(i, j) - 0.5) * 0.3, 0.1, 0.35 + 0.25 * Math.sin(t * 1.1 + i * 2 + j), 0.8);
			}
		}
		if (t > 2 && t < 13) {
			int i = (int) Math.min(n - 2, Math.floor(head));
			double f = head - i;
			double[] c = p.points[i], d = p.points[i + 1], q = {c[0] + (d[0] - c[0]) * f, c[1] + (d[1] - c[1]) * f + 0.15, c[2] + (d[2] - c[2]) * f};
			a.star(q, 0.8, 0xFFF0B0, 1);
			for (int j = 0; j < 9; j++) {
				double b = j * 0.7 + t * 2;
				a.beam(q, v(q[0] + Math.cos(b) * 0.45, q[1] + 0.35 + 0.2 * Math.sin(b * 3), q[2] + Math.sin(b) * 0.45), 0.02, argb(0xFFE080, 1), argb(0xFF6020, 0));
			}
		}
		// 駆けた人の影が、赤い筋になって残る
		if (t < 9) for (int k = 0; k < 4; k++) {
			double[] c = p.points[0], d = p.points[n - 1];
			double y = 0.35 + k * 0.42, s = clamp(t / 5);
			a.beam(v(c[0] + (d[0] - c[0]) * s * 0.8, c[1] + (d[1] - c[1]) * s * 0.8 + y, c[2] + (d[2] - c[2]) * s * 0.8), v(d[0], d[1] + y, d[2]), 0.05, argb(0xFF5030, 0), argb(k % 2 == 0 ? 0xFFC060 : 0xFF5030, 0.8 * (1 - t / 9)));
		}
	}

	/** 炎の舌。 */
	private void tongue(double x, double y, double z, double w, double h, double k) {
		for (int i = 0; i < 2; i++) {
			double dx = i == 0 ? w : 0, dz = i == 0 ? 0 : w, sway = 0.06 * Math.sin(t * 0.6 + x * 5 + z * 3);
			a.pen.glow(v(x, y, z), v(x + dx, y + h * 0.35, z + dz), v(x + sway, y + h, z), v(x - dx, y + h * 0.35, z - dz), argb(0xFFE080, k), argb(0xFF7A1C, k * 0.8), argb(0xE8341C, 0), argb(0xFF7A1C, k * 0.8));
		}
	}

	private static final CraftMesh TUBE = new CraftMesh().lathe(14, 0, 0, 0, new double[][] {{0, 0.3}, {0.02, 0.33}, {0.44, 0.33}, {0.47, 0.35}, {0.5, 0.33}, {0.98, 0.33}, {1.01, 0.35}, {1.04, 0.33}, {1.5, 0.33}, {1.5, 0.26}, {0.4, 0.24}}, BAMBOO, 0x7E8F40, BAMBOO, 0x9AAC54)
		.lathe(14, 0, 0, 0, new double[][] {{0.18, 0.36}, {0.32, 0.36}}, ROPE, 0xB08A48).lathe(14, 0, 0, 0, new double[][] {{1.18, 0.36}, {1.36, 0.36}}, RED, 0xA83026).lathe(14, 0, 0, 0, new double[][] {{0.68, 0.355}, {0.8, 0.355}}, ROPE, 0xB08A48)
		.box(0x6A4A30, 0, 0.06, 0, 1.5, 0.12, 0.2).box(0x6A4A30, 0, 0.05, 0, 0.2, 0.1, 1.5).box(GOLD, 0.7, 0.1, 0, 0.08, 0.16, 0.24).box(GOLD, -0.7, 0.1, 0, 0.08, 0.16, 0.24)
		.at(move(0.55, 0.5, 0), rz(32)).box(0x6A4A30, 0, 0, 0, 0.08, 1.05, 0.08).at(move(-0.55, 0.5, 0), rz(-32)).box(0x6A4A30, 0, 0, 0, 0.08, 1.05, 0.08).at();

	private void mortar() {
		double[] c = p.points[0];
		double in = ease(t / 4), out = clamp((p.ticks - t) / 7), kick = t > 16 ? 0.25 * Math.exp(-(t - 16) * 0.5) : 0, shiver = t < 16 ? 0.02 * Math.sin(t * 5) * t / 16 : 0;
		if (out <= 0) return;
		// 本人の足元から半歩ずらして据える
		a.put(TUBE, move(c[0] + 0.95 + shiver, c[1], c[2] + 0.3), scale(1.15 * in, 1.15 * in * out * (1 - kick), 1.15 * in));
		double x = c[0] + 0.95, z = c[2] + 0.3;
		if (t < 16) {
			double b = t * 0.8, y = c[1] + 1.5 * (t / 16);
			double[] q = {x + Math.cos(b) * 0.42, y, z + Math.sin(b) * 0.42};
			a.star(q, 0.5, 0xFFF0B0, 1);
			for (int i = 0; i < 6; i++) a.beam(q, v(q[0] + Math.cos(b + i) * 0.4, q[1] + 0.3 * Math.sin(i * 2.1 + t), q[2] + Math.sin(b + i) * 0.4), 0.018, argb(0xFFE080, 1), argb(0xFF6020, 0));
			double k = t / 16;
			a.ring(x, c[1] + 0.05, z, 0.5, 0.6 + 1.6 * k, argb(0xFFB040, 0.5 * k), argb(0xFF5020, 0));
			for (int i = 0; i < 8; i++) {
				// 力が集まる筋
				double e = i * 0.785 + t * 0.05, r = 2.4 * (1 - (t * 0.07 + i * 0.13) % 1);
				a.beam(v(x + Math.cos(e) * r, c[1] + 0.9 + 0.3 * r, z + Math.sin(e) * r), v(x + Math.cos(e) * r * 0.75, c[1] + 0.9 + 0.22 * r, z + Math.sin(e) * r * 0.75), 0.025, argb(0xFFD070, 0), argb(0xFFD070, 0.7 * k));
			}
			return;
		}
		if (t < 24.5) {
			double k = clamp((t - 16) / 8), y = c[1] + 1.6 + (p.size - 1.6) * (1 - (1 - k) * (1 - k)), sx = x + (c[0] - x) * k, sz = z + (c[2] - z) * k;
			a.put(BALL, move(sx, y, sz), ry(t * 30), scale(0.36));
			for (int s = 0; s < 3; s++) {
				double[] o = v(sx, y - 0.3, sz);
				for (int i = 1; i <= 8; i++) {
					double b = i * 0.7 - t * 0.9 + s * 2.09, r = 0.06 + i * 0.035;
					double[] q = {sx + Math.cos(b) * r, Math.max(c[1] + 1.5, y - 0.3 - i * 0.4), sz + Math.sin(b) * r};
					a.beam(o, q, 0.06, argb(s == 0 ? 0xFFF0C0 : 0xFF9030, 0.9 * (1 - (i - 1) / 8.0)), argb(0xFF5020, 0.9 * (1 - i / 8.0)));
					o = q;
				}
			}
		}
		double k = t - 16;
		if (k < 6) {
			a.star(v(x, c[1] + 1.8, z), 1.7 * (1 - k / 6), 0xFFE0A0, 1 - k / 6);
			a.fence(x, c[1] + 0.05, c[1] + 0.7, z, 0.5 + k * 0.45, 0.6 + k * 0.5, argb(0xE8DCC8, 0.45 * (1 - k / 6)), argb(0xE8DCC8, 0));
		}
	}

	/** 広間いっぱいの大玉。しだれる大輪、光の大歯車、周りの小花、火の雨。 */
	private void bloom() {
		double[] c = p.points[0], base = p.points.length > 1 ? p.points[1] : v(c[0], c[1] - 5, c[2]);
		double r = p.size, floor = base[1] + 0.06;
		// 一段目: 床まで垂れる金の大輪
		double k = clamp(t / 24), fade = clamp((62 - t) / 34);
		if (t < 6) {
			a.star(c, r * 0.5 * (1 - t / 7), 0xFFF4D8, 0.9 * (1 - t / 6));
			a.ring(base[0], floor, base[2], 0, r * clamp(t / 5), argb(0xFFE8B0, 0.28 * (1 - t / 6)), argb(0xFFB060, 0.5 * (1 - t / 6)));
		}
		int n = 130;
		if (fade > 0) for (int i = 0; i < n; i++) {
			double b = i * 2.399963, q = Math.sqrt((i + 0.5) / n), y = 0.16 * (1 - q) + 0.05 * rnd(4, i);
			double[] d = v(Math.cos(b) * q, y, Math.sin(b) * q);
			double hang = (c[1] - floor) * (0.55 + 0.6 * clamp((t - 14) / 36)), flick = t > 30 && (i + (int) t) % 4 == 0 ? 0.3 : 1;
			spray(c, d, r * 0.97, k, hang * (0.5 + 0.5 * q), 0.085 + 0.03 * (i % 3), i % 2 == 0 ? 0xFFF4D0 : 0xFFD070, i % 5 == 0 ? 0xE8473F : i % 5 == 3 ? 0xFF9040 : 0xFFC860, fade * flick * 0.95, floor);
		}
		// 二段目: 天井を回る光の大歯車
		double g = clamp((t - 3) / 14), gf = clamp((52 - t) / 22);
		if (g > 0 && gf > 0) {
			double e = 1 - (1 - g) * (1 - g);
			gear(v(c[0], c[1] - 0.35, c[2]), r * 0.5 * e, 16, t * 2.2, 0, 0xFFE8A0, 0.85 * gf, 0.07);
			gear(v(c[0], c[1] - 0.5, c[2]), r * 0.28 * e, 10, -t * 3.5, 0, 0xFF7060, 0.85 * gf, 0.055);
			for (int i = 0; i < 4; i++) {
				double b = i * Math.PI / 2 + 0.4, x = c[0] + Math.cos(b) * r * 0.71 * e, z = c[2] + Math.sin(b) * r * 0.71 * e;
				gear(v(x, c[1] - 0.5, z), r * 0.18 * e, 9, -t * 3.9, 0, DYE[i][1], 0.8 * gf, 0.05);
			}
		}
		// 三段目: 時間差で開く色とりどりの小花
		for (int i = 0; i < 9; i++) {
			double b = i * 2.4 + 0.7, q = r * (0.38 + 0.12 * (i % 4)), s = t - 8 - (i / 3) * 7 - i % 3 * 1.5;
			double[] at = {c[0] + Math.cos(b) * q, c[1] - 0.6 - (c[1] - base[1]) * 0.12 * (i % 3), c[2] + Math.sin(b) * q};
			flower(at, r * 0.2, i, s, 26, floor, 20);
		}
		// 四段目: 火の雨と、床に落ちて弾ける火の粉
		double rain = clamp((t - 14) / 8) * clamp((p.ticks - t) / 14);
		if (rain > 0) for (int i = 0; i < 90; i++) {
			double b = i * 2.399963, q = Math.sqrt((i + 0.5) / 90) * r * 0.96, f = (t * 0.028 + rnd(8, i)) % 1, x = c[0] + Math.cos(b) * q + 0.2 * Math.sin(t * 0.2 + i), z = c[2] + Math.sin(b) * q;
			double y = c[1] - 0.6 - (c[1] - 0.6 - floor) * f;
			int rgb = i % 4 == 0 ? 0xFF8050 : i % 4 == 1 ? 0xFFE8A0 : 0xFFC050;
			a.beam(v(x, y + 0.45, z), v(x, y, z), 0.022, argb(rgb, 0), argb(rgb, 0.9 * rain));
			if (f > 0.93) a.ring(x, floor, z, 0.05, 0.1 + (f - 0.93) * 6, argb(rgb, 0.8 * rain * (1 - f) * 14), argb(rgb, 0));
			else if ((i + (int) t) % 7 == 0) a.star(v(x, y, z), 0.16, 0xFFF4D0, rain);
		}
		if (t < 46) a.ring(base[0], floor + 0.01, base[2], r - 0.25, r, argb(0xFFC860, 0), argb(0xFFC860, 0.6 * clamp((46 - t) / 20)));
	}

	private void ember() {
		double k = clamp(t / 6) * clamp((p.ticks - t) / 14);
		for (int i = 0; i < p.points.length; i++) {
			double[] c = p.points[i];
			int n = p.points.length > 3 ? 4 : 14;
			double r = p.points.length > 3 ? Math.min(1, p.size) : p.size;
			a.ring(c[0], c[1] + 0.04, c[2], 0, r, argb(0xFF7A1C, 0.3 * k), argb(0xE8341C, 0.02));
			for (int j = 0; j < n; j++) {
				double b = j * 2.4 + i, q = Math.sqrt((j + 0.4) / n) * r * 0.9;
				tongue(c[0] + Math.cos(b) * q, c[1] + 0.03, c[2] + Math.sin(b) * q, 0.16, (0.5 + 0.25 * Math.sin(t * 0.7 + j * 1.9 + i)) * k, 0.85 * k);
			}
		}
	}
}
