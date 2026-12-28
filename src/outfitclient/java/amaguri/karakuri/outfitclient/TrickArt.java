package amaguri.karakuri.outfitclient;

/**
 * 墨師と奈落番の技の形（MC非依存）。時刻 t は tick。どれも時刻だけで決まるので、途中で止めても戻しても同じ絵になる。
 * at で置き場所と向きを決め、以後は「前が+z・本人の左が+x・上が+y」の座標で描く。
 */
class TrickArt {
	/** 面の受け取り手。座標はカメラから見た位置、色は RGB。lit は暗い所でも光る面。 */
	interface Out {
		void solid(double[] a, double[] b, double[] c, double[] d, int color, boolean lit);

		/** 重ねるほど明るくなる光。色は頂点ごとの ARGB。 */
		void glow(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd);

		/** 煙など、向こうが透ける面。色は頂点ごとの ARGB。 */
		default void soft(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {}
	}

	static final int INK = 0x15171F, SHEEN = 0x2C3242, WASH = 0x5C6780, PAPER = 0xE9E4D6, SEAL = 0xC2382B, GOLD = 0xE8B84A, BAMBOO = 0xC7A463;
	static final int WOOD = 0xB98F58, PLANK = 0x8A6238, LACQUER = 0x2A2230, VIOLET = 0x6A4A7A, BRASS = 0xC4983E, ROPE = 0xD8C49A;
	static final double TAU = Math.PI * 2;

	final Out out;
	private final double ox, oy, oz;
	private double px, py, pz, cos = 1, sin, scale = 1;
	/** 落とし戸の中を描く間の、床から上への重ね順。 */
	private double sheet;

	TrickArt(Out out, double ox, double oy, double oz) {
		this.out = out;
		this.ox = ox;
		this.oy = oy;
		this.oz = oz;
	}

	TrickArt at(double x, double y, double z, double yaw, double scale) {
		px = x - ox;
		py = y - oy;
		pz = z - oz;
		cos = Math.cos(Math.toRadians(yaw));
		sin = Math.sin(Math.toRadians(yaw));
		this.scale = scale;
		return this;
	}

	// ===== 小さな計算 =====

	static double clamp(double v) {
		return Math.max(0, Math.min(1, v));
	}

	static double smooth(double v) {
		v = clamp(v);
		return v * v * (3 - 2 * v);
	}

	/** 番号ごとに決まった 0〜1。 */
	static double rnd(int n) {
		n = n * 0x9E3779B9 + 0x3C6EF372;
		n = (n ^ n >>> 16) * 0x85EBCA6B;
		n = (n ^ n >>> 13) * 0xC2B2AE35;
		return (n >>> 8) / (double) 0x1000000;
	}

	static int mix(int a, int b, double k) {
		int r = 0;
		for (int s = 0; s <= 16; s += 8) r |= (int) Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * clamp(k)) << s;
		return r;
	}

	static int alpha(int rgb, double a) {
		return rgb & 0xFFFFFF | (int) (255 * clamp(a)) << 24;
	}

	static double[] v(double x, double y, double z) {
		return new double[] {x, y, z};
	}

	static double[] add(double[] a, double[] b, double k) {
		return new double[] {a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k};
	}

	static double[] cross(double[] a, double[] b) {
		return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] unit(double[] a) {
		double n = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
		return n < 1.0e-9 ? new double[] {0, 1, 0} : new double[] {a[0] / n, a[1] / n, a[2] / n};
	}

	static double[] lerp(double[] a, double[] b, double k) {
		return new double[] {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
	}

	double[] w(double[] p) {
		double x = p[0] * scale, y = p[1] * scale, z = p[2] * scale;
		return new double[] {px + x * cos - z * sin, py + y, pz + x * sin + z * cos};
	}

	// ===== 部品 =====

	void quad(double[] a, double[] b, double[] c, double[] d, int color) {
		out.solid(w(a), w(b), w(c), w(d), color, false);
	}

	void lit(double[] a, double[] b, double[] c, double[] d, int color) {
		out.solid(w(a), w(b), w(c), w(d), color, true);
	}

	void light(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
		out.glow(w(a), w(b), w(c), w(d), ca, cb, cc, cd);
	}

	/** 端と端（最小と最大の角）で決める箱。 */
	void box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
		if (x1 <= x0 || y1 <= y0 || z1 <= z0) return;
		double[][] p = new double[8][];
		for (int i = 0; i < 8; i++) p[i] = w(v((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1));
		hull(p, color, false);
	}

	void hull(double[][] p, int color, boolean lit) {
		out.solid(p[0], p[2], p[3], p[1], color, lit);
		out.solid(p[4], p[5], p[7], p[6], color, lit);
		out.solid(p[0], p[1], p[5], p[4], color, lit);
		out.solid(p[2], p[6], p[7], p[3], color, lit);
		out.solid(p[0], p[4], p[6], p[2], color, lit);
		out.solid(p[1], p[3], p[7], p[5], color, lit);
	}

	/** a から b へ伸びる角材。 */
	void beam(double[] a, double[] b, double width, int color) {
		tube(new double[][] {a, b}, new double[] {width * 0.7, width * 0.7}, 4, color, color);
	}

	/** 太さの変わる管。色は輪ごとに交互。先が 0 なら尖る。 */
	void tube(double[][] p, double[] r, int sides, int color, int band) {
		double[][] old = null;
		double[] side = null;
		for (int i = 0; i < p.length; i++) {
			double[] d = unit(add(p[Math.min(p.length - 1, i + 1)], p[Math.max(0, i - 1)], -1));
			// 前の輪の横向きを引き継いで、ねじれないようにする
			double[] ref = side == null ? Math.abs(d[1]) > 0.9 ? v(1, 0, 0) : cross(v(0, 1, 0), d) : side;
			double dot = ref[0] * d[0] + ref[1] * d[1] + ref[2] * d[2];
			side = unit(add(ref, d, -dot));
			double[] up = cross(d, side);
			double[][] ring = new double[sides][];
			for (int k = 0; k < sides; k++) {
				double a = TAU * (k + 0.5) / sides;
				ring[k] = w(add(add(p[i], side, Math.cos(a) * r[i]), up, Math.sin(a) * r[i]));
			}
			if (old != null) for (int k = 0; k < sides; k++) out.solid(old[k], old[(k + 1) % sides], ring[(k + 1) % sides], ring[k], i % 2 == 0 ? color : band, false);
			old = ring;
		}
	}

	/** 根元から先へ曲がって尖る毛・しぶき。bend は途中のふくらみ。 */
	void spike(double[] a, double[] b, double[] bend, double width, int color) {
		int n = 5;
		double[][] p = new double[n + 1][];
		double[] r = new double[n + 1];
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n;
			p[i] = add(lerp(a, b, k), bend, 4 * k * (1 - k));
			r[i] = width * (1 - k * k) + 0.002;
		}
		tube(p, r, 4, color, color);
	}

	/** 平たい帯（表裏どちらからも見える）。side は幅の向き。 */
	void ribbon(double[][] p, double[] side, double[] width, int color) {
		for (int i = 1; i < p.length; i++) {
			quad(add(p[i - 1], side, -width[i - 1]), add(p[i - 1], side, width[i - 1]), add(p[i], side, width[i]), add(p[i], side, -width[i]), color);
		}
	}

	interface Edge {
		double r(double angle);
	}

	/** 床の墨だまり。中ほどが盛り上がる。 */
	void blob(double x, double y, double z, Edge edge, double high, int n, int core, int rim) {
		double[] top = v(x, y + high, z), pm = null, pe = null;
		for (int i = 0; i <= n; i++) {
			double a = TAU * i / n, r = edge.r(a);
			double[] m = v(x + Math.cos(a) * r * 0.66, y + high * 0.75, z + Math.sin(a) * r * 0.66);
			double[] e = v(x + Math.cos(a) * r, y, z + Math.sin(a) * r);
			if (pm != null) {
				quad(top, pm, m, top, core);
				quad(pm, pe, e, m, rim);
			}
			pm = m;
			pe = e;
		}
	}

	/** 床に寝た輪。 */
	void hoop(double y, double r, double thick, int n, int color) {
		for (int i = 0; i < n; i++) {
			double a = TAU * i / n, b = TAU * (i + 1) / n;
			quad(v(Math.cos(a) * (r - thick), y, Math.sin(a) * (r - thick)), v(Math.cos(a) * r, y, Math.sin(a) * r),
				v(Math.cos(b) * r, y, Math.sin(b) * r), v(Math.cos(b) * (r - thick), y, Math.sin(b) * (r - thick)), color);
		}
	}

	void ball(double x, double y, double z, double r, double long_, int color, int shine) {
		int rows = 5, cols = 8;
		for (int i = 0; i < rows; i++) for (int k = 0; k < cols; k++) {
			double a = Math.PI * i / rows, b = Math.PI * (i + 1) / rows, c = TAU * k / cols, d = TAU * (k + 1) / cols;
			quad(orb(x, y, z, r, long_, a, c), orb(x, y, z, r, long_, a, d), orb(x, y, z, r, long_, b, d), orb(x, y, z, r, long_, b, c), i == 0 || i == 1 && k % 4 == 1 ? shine : color);
		}
	}

	private static double[] orb(double x, double y, double z, double r, double long_, double a, double c) {
		return v(x + Math.sin(a) * Math.cos(c) * r, y + Math.cos(a) * r, z + Math.sin(a) * Math.sin(c) * r * long_);
	}

	/** 竹の軸の大筆。tip が穂先、dir が軸の向き。 */
	private void brush(double[] tip, double[] dir, double size) {
		double[] d = unit(dir);
		tube(new double[][] {tip, add(tip, d, 0.1 * size), add(tip, d, 0.22 * size), add(tip, d, 0.3 * size)}, new double[] {0.004, 0.06 * size, 0.075 * size, 0.05 * size}, 6, INK, SHEEN);
		tube(new double[][] {add(tip, d, 0.29 * size), add(tip, d, 0.36 * size)}, new double[] {0.058 * size, 0.055 * size}, 6, SEAL, SEAL);
		for (int i = 0; i < 3; i++) {
			tube(new double[][] {add(tip, d, (0.36 + 0.26 * i) * size), add(tip, d, (0.61 + 0.26 * i) * size)}, new double[] {0.04 * size, 0.038 * size}, 6, BAMBOO, BAMBOO);
			tube(new double[][] {add(tip, d, (0.6 + 0.26 * i) * size), add(tip, d, (0.63 + 0.26 * i) * size)}, new double[] {0.047 * size, 0.047 * size}, 6, 0x9C7C42, 0x9C7C42);
		}
	}

	/** 光る点。いつもカメラを向く。 */
	void star(double x, double y, double z, double size, int rgb, double a) {
		double[] c = w(v(x, y, z));
		double[] right = unit(cross(c, v(0, 1, 0)));
		double[] up = unit(cross(right, c));
		int edge = alpha(rgb, 0), mid = alpha(rgb, a);
		// 大きな光は丸く、小さな光は菱形で足りる
		int n = size > 0.35 ? 16 : 4;
		double[][] p = new double[n + 1][];
		for (int i = 0; i <= n; i++) {
			double w = TAU * i / n;
			p[i] = add(add(c, right, Math.cos(w) * size), up, Math.sin(w) * size);
		}
		for (int i = 0; i < n; i += 2) out.glow(c, p[i], p[i + 1], p[i + 2], mid, edge, edge, edge);
	}

	/** 目を向く、ふちの消える丸い煙。 */
	void puff(double x, double y, double z, double size, int rgb, double a, double turn) {
		double[] c = w(v(x, y, z)), right = unit(cross(c, v(0, 1, 0))), up = unit(cross(right, c));
		int edge = alpha(rgb, 0), mid = alpha(rgb, a), half = alpha(rgb, a * 0.72);
		int n = 12;
		double[][] p = new double[n + 1][], q = new double[n + 1][];
		for (int i = 0; i <= n; i++) {
			double w = TAU * i / n, r = size * (1 + 0.13 * Math.sin(3 * w + turn) + 0.08 * Math.sin(5 * w - turn * 2));
			p[i] = add(add(c, right, Math.cos(w) * r), up, Math.sin(w) * r);
			q[i] = lerp(c, p[i], 0.55);
		}
		for (int i = 0; i < n; i++) {
			out.soft(c, q[i], q[i + 1], c, mid, half, half, mid);
			out.soft(q[i], p[i], p[i + 1], q[i + 1], half, edge, edge, half);
		}
	}

	/** 目の位置（置き場所から見た座標）。 */
	double[] eye() {
		return v(-(px * cos + pz * sin) / scale, -py / scale, -(-px * sin + pz * cos) / scale);
	}

	// ===== 墨師 =====

	/** 体を包む墨の花びら。k は開き 0〜1、high は高さ。 */
	private void petals(double open, double high, double t) {
		if (high <= 0.02) return;
		for (int i = 0; i < 11; i++) {
			double a = TAU * i / 11 + 0.3 * Math.sin(i * 1.7), c = Math.cos(a), s = Math.sin(a), h = high * (0.78 + 0.3 * rnd(i));
			double tip = 0.12 + 1.15 * open;
			spike(v(c * 0.72, 0, s * 0.72), v(c * tip, h, s * tip), v(c * (0.34 - 0.2 * open), 0, s * (0.34 - 0.2 * open)), 0.27, i % 3 == 0 ? SHEEN : INK);
			spike(v(c * 0.8, 0, s * 0.8), v(c * (tip + 0.35) + s * 0.2, h * 0.55, s * (tip + 0.35) - c * 0.2), v(c * 0.25, 0, s * 0.25), 0.09, i % 2 == 0 ? WASH : INK);
		}
	}

	/** 潜る所と、潜っている間。speed は 0〜1、向きは進む方。gone は浮き上がってからの tick（潜っている間は負）。 */
	void dive(double t, double speed, double gone) {
		if (gone >= 0) {
			double k = clamp(gone / 9);
			petals(0.35 + 1.3 * k, 1.7 * Math.sin(Math.PI * Math.sqrt(1 - k * 0.999)) * (1 - k * 0.5), t);
			for (int i = 0; i < 16; i++) {
				double a = TAU * rnd(i + 40), r = 0.6 + (1.4 + 1.6 * rnd(i + 60)) * k, y = 1.2 * rnd(i + 80) + 2.4 * k - 3.4 * k * k;
				if (y > 0.03) ball(Math.cos(a) * r, y, Math.sin(a) * r, 0.07 * (1.2 - k), 1.5, INK, WASH);
			}
			double r = 1.1 * (1 - k * k);
			if (r > 0.05) blob(0, 0.015, 0, a -> r * (1 + 0.15 * Math.sin(5 * a)), 0.03, 20, INK, SHEEN);
			return;
		}
		double grow = smooth(t / 3);
		if (t < 9) petals(t < 4 ? 1 - smooth(t / 4) : 0, 2.35 * (t < 4 ? smooth(t / 2.5) : 1 - smooth((t - 4.5) / 4.5)), t);
		// 進む方へ伸び、後ろへ尾を引く
		Edge edge = a -> grow * 0.8 * (1 + 0.1 * Math.sin(3 * a + t * 0.33) + 0.07 * Math.sin(5 * a - t * 0.47) + speed * 0.75 * Math.pow(Math.max(0, -Math.sin(a)), 3));
		blob(0, 0.008, 0, a -> edge.r(a) * 1.1 + 0.04, 0.004, 26, WASH, WASH);
		blob(0, 0.02, 0, edge, 0.13 + 0.03 * Math.sin(t * 0.5), 26, SHEEN, INK);
		for (int i = 0; i < 2; i++) {
			double k = (t / 16 + i * 0.5) % 1;
			hoop(0.012, 0.85 + 0.75 * k, 0.07 * (1 - k), 24, WASH);
		}
		if (t < 6) return;
		// 水面を切る筆の軸。仲間からも本人からも居場所が分かる
		double up = smooth((t - 6) / 4), lean = 0.18 + 0.3 * speed, sway = 0.06 * Math.sin(t * 0.4);
		double[] foot = v(0, 0.04, 0.05), top = v(sway, 0.04 + 0.62 * up, 0.05 - lean * up);
		tube(new double[][] {foot, lerp(foot, top, 0.48), lerp(foot, top, 0.52), top}, new double[] {0.05, 0.046, 0.052, 0.044}, 6, BAMBOO, 0xA98848);
		tube(new double[][] {top, add(top, v(0, 0.05, -0.02), 1)}, new double[] {0.052, 0.05}, 6, SEAL, SEAL);
		double[] knot = add(top, v(0, 0.02, -0.03), 1);
		spike(knot, add(knot, v(0.05 * Math.sin(t * 0.5), -0.2 + 0.14 * speed, -0.12 - 0.26 * speed), 1), v(0, 0.02, 0), 0.03, SEAL);
		// 航跡
		if (speed > 0.15) for (int s = -1; s <= 1; s += 2) {
			double c = 0.5 + 0.5 * Math.sin(t * 0.9 + s);
			spike(v(s * 0.16, 0.05, 0.42), v(s * (0.62 + 0.1 * c), 0.16 + 0.1 * c, -0.25), v(s * 0.16, 0.16 * speed, 0.1), 0.075 * speed + 0.02, INK);
			spike(v(s * 0.2, 0.05, 0.1), v(s * (0.74 + 0.1 * c), 0.05, -0.8), v(s * 0.14, 0.05, 0), 0.05, WASH);
		}
	}

	/** 潜った後に床へ残る筆の跡。left は残り 0〜1。 */
	void blot(int seed, double left) {
		double r = (0.24 + 0.16 * rnd(seed)) * Math.sqrt(clamp(left));
		blob(0.2 * (rnd(seed + 9) - 0.5), 0.006 + 0.002 * (seed & 3), 0, a -> r * (1 + 0.25 * Math.sin(3 * a + seed) + 0.12 * Math.sin(7 * a)), 0.004, 14, INK, left < 0.5 ? WASH : SHEEN);
	}

	/** 墨の犬。draw は描き上がり 0〜1、run は走りの位相、go は走っている割合、bite は噛みつき 0〜1、fade は溶け具合 0〜1。 */
	void hound(double t, double draw, double run, double go, double bite, double fade) {
		double flat = 1 - smooth(fade), wide = 1 + 0.5 * fade;
		if (flat < 0.04 && fade > 0) {
			return;
		}
		double puddle = fade > 0 ? 0.75 * Math.sin(Math.PI * clamp(fade * 0.85 + 0.15)) : draw < 1 ? 0.7 * smooth(draw * 2) : 0.24 * (1 - go);
		if (puddle > 0.05) blob(0, 0.012, 0, a -> puddle * (1 + 0.18 * Math.sin(4 * a + t * 0.2)), 0.02, 18, INK, SHEEN);
		double bob = go * 0.07 * Math.sin(run * 2), arch = go * 0.09 * Math.sin(run * 2 + 0.6), lunge = 0.24 * Math.sin(Math.PI * bite);
		double breathe = (1 - go) * 0.012 * Math.sin(t * 0.25);
		// 背骨: 尾の付け根から首、頭へ
		double[][] spine = {v(0, 0.6 + bob, -0.6), v(0, 0.61 + bob + arch * 0.5, -0.36), v(0, 0.59 + bob + arch, -0.05), v(0, 0.63 + bob + arch * 0.4 + breathe, 0.26),
			v(0, 0.7 + bob, 0.45 + lunge * 0.4), v(0, 0.86 + bob - lunge * 0.3, 0.62 + lunge)};
		double[] fat = {0.07, 0.15, 0.13, 0.215 + breathe, 0.17, 0.11};
		int shown = (int) Math.ceil(clamp(draw * 1.35 - 0.12) * (spine.length - 1));
		if (shown >= 1) {
			double[][] p = new double[shown + 1][];
			double[] r = new double[shown + 1];
			for (int i = 0; i <= shown; i++) {
				p[i] = v(spine[i][0], spine[i][1] * flat, spine[i][2] * wide);
				r[i] = fat[i] * (0.4 + 0.6 * flat);
			}
			tube(p, r, 8, INK, SHEEN);
		}
		if (draw >= 0.5) {
			// 胸と腹は紙の白を残す
			for (int i = 0; i < 4; i++) {
				double z = 0.44 - 0.2 * i;
				spike(v(0, (0.56 + bob) * flat, (z + 0.1) * wide), v(0, (0.34 + 0.04 * i + bob) * flat, (z - 0.13) * wide), v(0, -0.03, 0.03), 0.085 - 0.012 * i, i % 2 == 0 ? PAPER : 0xBDB7A6);
			}
			// 逆立つたてがみ
			for (int i = 0; i < 9; i++) {
				double k = i / 8.0, side = (i % 3 - 1) * 0.07, wind = 0.05 * Math.sin(t * 0.6 + i);
				double[] root = v(side, (0.99 - 0.24 * k + bob) * flat, (0.6 + lunge * (1 - k) - 0.55 * k) * wide);
				spike(root, v(side * 2.2, root[1] + (0.24 - 0.1 * k + wind) * flat, root[2] - 0.22 - 0.16 * go), v(0, 0.05, 0.03), 0.055, i % 2 == 0 ? INK : SHEEN);
			}
		}
		// 足。先は筆の穂のように細る
		for (int i = 0; i < 4; i++) {
			if (draw < 0.35 + 0.1 * i) continue;
			boolean front = i < 2;
			double s = i % 2 == 0 ? 1 : -1, ph = run + (front ? 0 : 2.5) + (s > 0 ? 0.5 : 0);
			double swing = go * 0.4 * Math.sin(ph), lift = go * 0.17 * Math.max(0, Math.cos(ph));
			double z = front ? 0.3 : -0.4;
			double[] hip = v(s * 0.12, (0.55 + bob) * flat, z * wide), paw = v(s * (0.13 + 0.05 * fade), lift * flat, (z + swing + (front ? 0.03 : -0.02)) * wide);
			double[] knee = add(lerp(hip, paw, 0.52), v(0, 0.02, front ? 0.08 : -0.14), flat);
			tube(new double[][] {hip, knee, add(paw, v(0, 0.05 * flat, 0), 1), paw}, new double[] {front ? 0.085 : 0.115, 0.052, 0.036, 0.052}, 6, INK, SHEEN);
			for (int c = -1; c <= 1; c++) spike(add(paw, v(c * 0.03, 0.03 * flat, 0.02), 1), add(paw, v(c * 0.045, 0.004, 0.12), 1), v(0, 0.012, 0), 0.016, PAPER);
		}
		// 尾は払いの一筆。何本かに割れる
		if (draw > 0.05) for (int i = 0; i < 6; i++) {
			double a = (i - 2.5) * 0.17 + (0.24 - 0.12 * go) * Math.sin(t * (0.4 + 0.3 * bite) + i * 0.2), len = (0.55 + 0.18 * rnd(i)) * clamp(draw * 4);
			spike(v(0, (0.62 + bob) * flat, -0.56 * wide), v(Math.sin(a) * len, (0.62 + bob + (0.42 - 0.3 * go) * len + 0.05 * i) * flat, (-0.56 - Math.cos(a) * len) * wide), v(0, -0.1 * flat, 0), 0.06, i % 3 == 1 ? WASH : INK);
		}
		if (draw >= 0.8) head(t, bob, lunge, bite, flat, wide);
		if (draw < 1) {
			// 宙の大筆が、尾から頭へ描いていく
			double z = -0.95 + 1.85 * draw;
			brush(v(0.06 * Math.sin(draw * 16), 0.62 + 0.28 * Math.sin(draw * 9), z), v(0.35, 1, -0.45), 1.25);
		}
	}

	private void head(double t, double bob, double lunge, double bite, double flat, double wide) {
		double y = (0.93 + bob - lunge * 0.35) * flat, z = (0.64 + lunge) * wide, jaw = 0.1 + 0.42 * Math.sin(Math.PI * bite);
		tube(new double[][] {v(0, y, z - 0.08), v(0, y + 0.015 * flat, z + 0.04), v(0, y, z + 0.16), v(0, y - 0.03, z + 0.3), v(0, y - 0.035, z + 0.4)},
			new double[] {0.1, 0.145 * (0.4 + 0.6 * flat), 0.125 * (0.4 + 0.6 * flat), 0.078, 0.05}, 8, INK, SHEEN);
		tube(new double[][] {v(0, y - 0.05, z + 0.08), v(0, y - 0.07 - jaw * 0.22, z + 0.22), v(0, y - 0.06 - jaw * 0.42, z + 0.34)}, new double[] {0.07, 0.05, 0.026}, 6, SHEEN, INK);
		for (int s = -1; s <= 1; s += 2) {
			spike(v(s * 0.08, y + 0.08 * flat, z), v(s * 0.16, y + 0.32 * flat, z - 0.12), v(s * 0.02, 0.02, 0.03), 0.055, INK);
			// 目は紙の白に朱を一点
			lit(v(s * 0.1, y + 0.02, z + 0.16), v(s * 0.125, y + 0.075 * flat, z + 0.1), v(s * 0.145, y + 0.07 * flat, z + 0.02), v(s * 0.138, y + 0.02, z + 0.08), PAPER);
			star(s * 0.14, y + 0.045, z + 0.1, 0.07, 0xFF5A40, 0.8);
			for (int i = 0; i < 2; i++) spike(v(s * 0.045, y - 0.06, z + (0.3 + 0.07 * i)), v(s * 0.045, y - 0.13, z + (0.31 + 0.07 * i)), v(0, 0, 0), 0.016, PAPER);
			// 頬の払い
			spike(v(s * 0.11, y - 0.03, z + 0.06), v(s * 0.27, y - 0.09 * flat, z - 0.2), v(s * 0.03, -0.03, 0), 0.04, PAPER);
		}
		// 額の落款
		lit(v(-0.045, y + 0.135 * flat, z + 0.11), v(0.045, y + 0.135 * flat, z + 0.11), v(0.045, y + 0.155 * flat, z + 0.02), v(-0.045, y + 0.155 * flat, z + 0.02), SEAL);
	}

	/** 飛ぶ墨つぶて。pitch は進む向きの傾き（ラジアン）。 */
	void glob(double t, double pitch) {
		double r = 0.21 + 0.02 * Math.sin(t * 1.9);
		ball(0, 0, 0, r, 1.2, INK, WASH);
		double sy = -Math.sin(pitch), sz = -Math.cos(pitch);
		for (int i = 0; i < 6; i++) {
			double a = t * 0.9 + i * TAU / 6, len = 0.55 + 0.4 * rnd(i);
			spike(v(Math.cos(a) * r * 0.6, Math.sin(a) * r * 0.6, 0), v(Math.cos(a + 0.7) * 0.1, sy * len + Math.sin(a + 0.7) * 0.1, sz * len), v(Math.cos(a) * 0.05, Math.sin(a) * 0.05, 0), 0.07, i % 2 == 0 ? INK : SHEEN);
		}
		for (int i = 0; i < 4; i++) {
			double k = 0.8 + 0.38 * i + 0.1 * Math.sin(t + i);
			ball(0.08 * Math.sin(i * 2.3), sy * k - 0.03 * i * i, sz * k, 0.06 - 0.01 * i, 1.3, INK, WASH);
		}
	}

	/** 着弾の墨。face は 0=宙 1=下向きの面 2=床 3〜6=壁（北・南・西・東を向く面）。left は残り 0〜1。 */
	void splat(double t, int face, double left, int seed) {
		double grow = smooth(t / 3), r = 1.5 * grow * Math.sqrt(clamp(left));
		double[] n = switch (face) {
			case 1 -> v(0, -1, 0);
			case 3 -> v(0, 0, -1);
			case 4 -> v(0, 0, 1);
			case 5 -> v(-1, 0, 0);
			case 6 -> v(1, 0, 0);
			default -> v(0, 1, 0);
		};
		double[] u = Math.abs(n[1]) > 0.5 ? v(1, 0, 0) : v(0, 1, 0), s = cross(n, u);
		if (face > 0) {
			int spokes = 44;
			double[] mid = add(v(0, 0, 0), n, 0.05), po = null, pi = null;
			for (int i = 0; i <= spokes; i++) {
				double a = TAU * i / spokes, soft = 0.46 + 0.07 * Math.sin(a * 3 + seed) + 0.05 * Math.sin(a * 5 - seed), q = rnd(seed + i % spokes),
					ray = i % 2 == 0 && q > 0.35 ? soft + 0.7 * (q - 0.35) + (q > 0.85 ? 0.25 : 0) : soft - 0.05 * q;
				double[] d = add(add(v(0, 0, 0), u, Math.cos(a)), s, Math.sin(a));
				double[] e = add(add(v(0, 0, 0), n, 0.012), d, r * ray), m = add(add(v(0, 0, 0), n, 0.035), d, r * soft * 0.7);
				if (po != null) {
					quad(mid, pi, m, mid, i % 11 < 3 ? mix(SHEEN, WASH, 0.25) : SHEEN);
					quad(pi, po, e, m, INK);
				}
				po = e;
				pi = m;
			}
			// まわりへ跳んだ滴。届いた広さの目安になる
			for (int i = 0; i < 22; i++) {
				double a = TAU * rnd(seed + i * 3), k = (1.2 + 1.7 * rnd(seed + i * 5)) * grow, q = (0.05 + 0.1 * rnd(seed + i * 7)) * Math.sqrt(clamp(left));
				double[] c = add(add(add(v(0, 0, 0), n, 0.014), u, Math.cos(a) * k), s, Math.sin(a) * k);
				double[] d = add(add(v(0, 0, 0), u, Math.cos(a)), s, Math.sin(a)), e = add(add(v(0, 0, 0), u, -Math.sin(a)), s, Math.cos(a));
				quad(add(c, d, q * 2.4), add(c, e, q), add(c, d, -q), add(c, e, -q), i % 4 == 0 ? WASH : INK);
			}
			if (face >= 3) for (int i = 0; i < 7; i++) {
				// 壁を垂れる
				double x = (i - 3) * 0.2, len = (0.35 + 0.8 * rnd(seed + i + 90)) * smooth(t / 26), wide = 0.05 * Math.sqrt(clamp(left));
				double[] a = add(add(v(0, 0, 0), n, 0.03), s, x);
				ribbon(new double[][] {a, add(a, u, -0.5 - len * 0.7), add(a, u, -0.55 - len)}, s, new double[] {wide, wide * 0.7, wide * 1.2}, INK);
			}
		}
		if (t < 8) {
			double k = t / 8, h = Math.sin(Math.PI * Math.sqrt(k));
			for (int i = 0; i < 15; i++) {
				double a = TAU * i / 15 + rnd(seed + i), c = Math.cos(a), d = Math.sin(a), q = 0.5 + 1.5 * k;
				double[] side = add(add(v(0, 0, 0), u, c), s, d);
				spike(add(v(0, 0, 0), side, 0.3 + 0.5 * k), add(add(v(0, 0, 0), side, q), n, 1.15 * h * (0.6 + 0.6 * rnd(seed + i + 30))), add(v(0, 0, 0), n, 0.1 * h), 0.13 * (1 - k * 0.7), i % 3 == 0 ? SHEEN : INK);
				if (i % 2 == 0) {
					double[] p = add(add(v(0, 0, 0), side, 0.7 + 2.1 * k), n, 1.5 * h);
					ball(p[0], p[1], p[2], 0.08 * (1.2 - k), 1, INK, WASH);
				}
			}
		}
	}

	/** 目をふさぐ墨。原点は目の高さの頭の中心、w は頭の太さ、left は残りの tick。 */
	void blind(double t, double w, double left) {
		double k = smooth(t / 3) * smooth(left / 8), r = w * 0.62 + 0.02;
		int n = 9;
		double[] pt = null, pb = null, pm = null;
		for (int i = 0; i <= n; i++) {
			double u = i / (double) n * 2 - 1, a = u * 1.5, cap = Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(u), 3)));
			double hi = k * w * (0.3 * cap + 0.05 * Math.sin(i * 2.4)), lo = -k * w * (0.27 * cap + 0.07 * Math.sin(i * 1.7 + 1));
			double[] top = v(Math.sin(a) * r, hi, Math.cos(a) * r), bot = v(Math.sin(a) * r, lo, Math.cos(a) * r), mid = v(Math.sin(a) * (r + 0.05), 0, Math.cos(a) * (r + 0.05));
			if (pt != null) {
				quad(pt, top, mid, pm, SHEEN);
				quad(pm, mid, bot, pb, INK);
			}
			// 垂れる
			if (i > 0 && i < n && i % 2 == 1) {
				double len = w * (0.25 + 0.55 * rnd(i)) * smooth(t / 30) * k, wide = 0.035;
				double[] side = v(Math.cos(a), 0, -Math.sin(a)), at = v(bot[0] * 1.03, bot[1] + 0.03, bot[2] * 1.03);
				ribbon(new double[][] {at, add(at, v(0, -len * 0.8, 0), 1), add(at, v(0, -len - 0.05, 0), 1)}, side, new double[] {wide, wide * 0.6, wide}, INK);
				double fall = (t * 0.045 + rnd(i + 5)) % 1;
				if (left > 10) ball(at[0], at[1] - len - 0.6 * fall * fall, at[2], 0.026 * (1 - fall), 1, INK, INK);
			}
			pt = top;
			pb = bot;
			pm = mid;
		}
		// 白い筆で描いた、つむった目
		for (int s = -1; s <= 1; s += 2) {
			double[][] p = new double[6][];
			for (int i = 0; i < 6; i++) {
				double q = i / 5.0 * 2 - 1, a = s * 0.55 + q * 0.32;
				p[i] = v(Math.sin(a) * (r + 0.062), k * w * (0.05 - 0.11 * (1 - q * q)), Math.cos(a) * (r + 0.062));
			}
			for (int i = 1; i < 6; i++) lit(add(p[i - 1], v(0, 0.02 * k, 0), 1), add(p[i], v(0, 0.02 * k, 0), 1), add(p[i], v(0, -0.02 * k, 0), 1), add(p[i - 1], v(0, -0.02 * k, 0), 1), PAPER);
		}
	}

	/** 龍を描く支度。足元の墨が渦を巻き、背に一筆の円が立つ。k は 0〜1。 */
	void well(double t, double k) {
		double end = clamp((k - 0.9) * 10);
		for (int arm = 0; arm < 4; arm++) {
			int n = 12;
			double[][] p = new double[n + 1][];
			double[] wide = new double[n + 1];
			for (int i = 0; i <= n; i++) {
				double q = i / (double) n, a = arm * TAU / 4 + q * 2.6 - t * 0.35, r = (2.6 - 1.9 * k) * q + 0.35;
				p[i] = v(Math.cos(a) * r, 0.02 + 0.004 * arm, Math.sin(a) * r);
				wide[i] = 0.17 * (1 - q) * (1 - end) + 0.012;
			}
			for (int i = 1; i <= n; i++) {
				double[] s = unit(v(p[i][0], 0, p[i][2])), s0 = unit(v(p[i - 1][0], 0, p[i - 1][2]));
				quad(add(p[i - 1], s0, -wide[i - 1]), add(p[i - 1], s0, wide[i - 1]), add(p[i], s, wide[i]), add(p[i], s, -wide[i]), arm % 2 == 0 ? INK : SHEEN);
			}
			// 体に沿って昇る帯
			double[][] up = new double[9][];
			double[] fat = new double[9];
			for (int i = 0; i <= 8; i++) {
				double q = i / 8.0, a = arm * TAU / 4 + q * 3.4 + t * 0.5, r = 0.75 - 0.25 * q;
				up[i] = v(Math.cos(a) * r, 2.5 * q * smooth(k * 1.4), Math.sin(a) * r);
				fat[i] = 0.075 * Math.sin(Math.PI * Math.min(1, q + 0.12)) * (1 - end) + 0.004;
			}
			tube(up, fat, 5, INK, SHEEN);
		}
		// 円。筆の太さが変わり、終わりはかすれる
		int seg = 40;
		double done = smooth(k * 1.15) * 0.93;
		double[] a0 = null, b0 = null;
		for (int i = 0; i <= seg && i / (double) seg <= done; i++) {
			double q = i / (double) seg, a = -1.9 + q * TAU, fat = 0.16 * (1 - 0.72 * q) + 0.02 * Math.sin(q * 23), r = 1.45 + 0.05 * Math.sin(q * 5);
			double[] in = v(Math.cos(a) * (r - fat), 1.55 + Math.sin(a) * (r - fat), -0.75), ex = v(Math.cos(a) * (r + fat), 1.55 + Math.sin(a) * (r + fat), -0.75);
			if (a0 != null && !(q > 0.72 && i % 3 == 0)) {
				quad(a0, b0, ex, in, INK);
				double[] back = v(0, 0, 0.02);
				quad(add(lerp(a0, b0, 0.3), back, 1), add(lerp(a0, b0, 0.5), back, 1), add(lerp(in, ex, 0.5), back, 1), add(lerp(in, ex, 0.3), back, 1), WASH);
			}
			a0 = in;
			b0 = ex;
		}
	}

	/** 龍の道。s=進んだ長さ。まっすぐ length 進み、角を丸めて真上へ rise 昇る。 */
	static double[] way(double s, double length, double rise, double pitch) {
		double c = Math.cos(pitch), h = Math.sin(pitch), round = Math.min(2.4, Math.min(length, rise));
		double[] corner = v(0, h * length, c * length);
		double d = s - length;
		if (d <= -round) return v(0, h * s, c * s);
		if (d >= round) return v(0, corner[1] + d, corner[2]);
		double k = (d + round) / (2 * round);
		double[] a = v(0, h * (length - round), c * (length - round)), b = v(0, corner[1] + round, corner[2]);
		return lerp(lerp(a, corner, k), lerp(corner, b, k), k);
	}

	private double[][] spot(double s, double t, double length, double rise, double pitch, double back) {
		double[] p = way(s, length, rise, pitch), q = way(s + 0.05, length, rise, pitch);
		double[] d = unit(add(q, p, -1)), side = v(1, 0, 0), up = cross(d, side);
		if (up[1] < -0.01) up = v(-up[0], -up[1], -up[2]);
		// 前へ進む時の背は上、昇る時の背は来た方
		double wave = Math.min(1, back / 2.2);
		double[] at = add(add(p, side, 0.62 * wave * Math.sin(s * 0.95 - t * 0.18)), up, 0.34 * wave * Math.cos(s * 1.25 - t * 0.25));
		return new double[][] {at, d, side, up};
	}

	/** 昇り龍。front は頭が進んだ長さ。total を過ぎた体は天井で墨に戻る。 */
	void dragon(double t, double front, double length, double rise, double pitch, double fat) {
		double total = length + rise, body = 11, step = 0.36;
		int n = (int) (body / step), sides = 8;
		double[][] old = null;
		for (int i = 0; i <= n; i++) {
			double back = i * step, s = front - back;
			if (s > total) {
				old = null;
				continue;
			}
			if (s < 0) break;
			double[][] f = spot(s, t, length, rise, pitch, back);
			double q = back / body, r = ((q < 0.12 ? 0.3 + 1.2 * q : 0.44) * Math.pow(1 - q, 0.55) + 0.02) * fat;
			double[][] ring = new double[sides][];
			for (int k = 0; k < sides; k++) {
				double a = TAU * (k + 0.5) / sides - Math.PI / 2;
				ring[k] = add(add(f[0], f[2], Math.cos(a) * r), f[3], Math.sin(a) * r);
			}
			if (old != null) {
				for (int k = 0; k < sides; k++) {
					// 腹（下の2面）は紙の白に墨の段、背は二色の鱗
					boolean belly = k == 0 || k == sides - 1;
					quad(old[k], old[(k + 1) % sides], ring[(k + 1) % sides], ring[k], belly ? i % 2 == 0 ? PAPER : 0xB5AE9C : (i + k) % 2 == 0 ? INK : SHEEN);
				}
			}
			if (i % 2 == 0 && i > 1) {
				double[] root = add(f[0], f[3], r * 0.8);
				spike(root, add(add(root, f[3], 0.42 * (1 - q)), f[1], -0.42), v(0, 0, 0), 0.1 * (1 - q) + 0.01, i % 4 == 0 ? WASH : INK);
			}
			if (i % 3 == 1) {
				double[] g = add(add(f[0], f[2], (i % 2 == 0 ? 1 : -1) * r * 1.15), f[3], r * 0.3);
				star(g[0], g[1], g[2], 0.1 + 0.05 * Math.sin(t + i), 0xFFC860, 0.55);
			}
			if (i == 7 || i == 17) for (int e = -1; e <= 1; e += 2) leg(f, e, r, t + i);
			old = ring;
		}
		if (front <= total) {
			double[][] f = spot(front, t, length, rise, pitch, 0);
			for (int k = 1; k < 4; k++) f[k] = v(f[k][0] * fat, f[k][1] * fat, f[k][2] * fat);
			skull(f, t);
		}
		// 尾の後ろに残る、かすれた筆の筋
		for (int j = 0; j < 6; j++) {
			double[][] p = new double[8][];
			double[] wide = new double[8];
			boolean ok = true;
			for (int i = 0; i < 8; i++) {
				double s = front - body + 1.5 - i * 0.75 - j * 0.3;
				if (s < 0 || s > total) {
					ok = false;
					break;
				}
				double[][] f = spot(s, t * 0.3, length, rise, pitch, 9);
				double a = j * TAU / 6;
				p[i] = add(add(f[0], f[2], Math.cos(a) * 0.34), f[3], Math.sin(a) * 0.34);
				wide[i] = 0.055 * (1 - i / 8.0);
			}
			if (ok) ribbon(p, v(0.6, 0.8, 0), wide, j % 2 == 0 ? WASH : INK);
		}
		// 通った所から、しぶきの輪が開く
		for (double s = 1.5; s < Math.min(front, total); s += 3) {
			double age = (front - s) / 9;
			if (age > 1) continue;
			double[] p = way(s, length, rise, pitch), d = unit(add(way(s + 0.05, length, rise, pitch), p, -1)), side = v(1, 0, 0), up = cross(d, side);
			for (int i = 0; i < 12; i++) {
				double a = TAU * i / 12 + s, r = (0.6 + 1.3 * Math.sqrt(age)) * fat, c = Math.cos(a) * r, h = Math.sin(a) * r;
				double[] at = add(add(p, side, c), up, h);
				at[1] -= 1.2 * age * age;
				spike(at, add(at, d, -0.5 * (1 - age)), v(0, 0, 0), 0.07 * (1 - age) + 0.004, i % 3 == 0 ? WASH : INK);
			}
		}
		// 突き当たりで墨に戻る
		if (front > total) {
			double k = clamp((front - total) / body);
			double[] p = way(total, length, rise, pitch);
			for (int i = 0; i < 20; i++) {
				double a = TAU * i / 20 + rnd(i), r = (0.5 + 2.4 * rnd(i + 7)) * Math.sqrt(k), fall = 2.6 * Math.max(0, k - 0.3 * rnd(i + 3));
				if (k < 0.97) spike(v(p[0] + Math.cos(a) * r * 0.4, p[1], p[2] + Math.sin(a) * r * 0.4), v(p[0] + Math.cos(a) * r, p[1] - 0.2 - fall, p[2] + Math.sin(a) * r), v(0, 0.15, 0), 0.14 * (1 - k), i % 3 == 0 ? SHEEN : INK);
			}
		}
	}

	private void leg(double[][] f, int e, double r, double t) {
		double kick = 0.25 * Math.sin(t * 0.35 + e);
		double[] a = add(f[0], f[2], e * r * 0.8), b = add(add(add(a, f[2], e * 0.36), f[3], -0.14), f[1], -0.24 + kick), c = add(add(add(b, f[2], e * 0.08), f[3], -0.36), f[1], 0.3);
		tube(new double[][] {a, b, c}, new double[] {0.17, 0.1, 0.075}, 6, INK, SHEEN);
		spike(b, add(add(b, f[1], -0.42), f[2], e * 0.12), v(0, 0, 0), 0.06, WASH);
		for (int i = -1; i <= 1; i++) spike(c, add(add(add(c, f[1], 0.27), f[2], i * 0.13), f[3], -0.12), add(v(0, 0, 0), f[3], 0.07), 0.034, PAPER);
	}

	/** 龍の頭の点。右・上・前。 */
	private static double[] on(double[][] f, double x, double y, double z) {
		return add(add(add(f[0], f[2], x), f[3], y), f[1], z);
	}

	private void skull(double[][] f, double t) {
		double jaw = 0.2 + 0.1 * Math.sin(t * 0.5);
		tube(new double[][] {on(f, 0, 0, -0.35), on(f, 0, 0.06, 0), on(f, 0, 0.09, 0.3), on(f, 0, 0.03, 0.62), on(f, 0, 0.05, 0.95), on(f, 0, 0.02, 1.12)}, new double[] {0.32, 0.42, 0.36, 0.24, 0.22, 0.1}, 8, INK, SHEEN);
		tube(new double[][] {on(f, 0, -0.18, 0.1), on(f, 0, -0.24 - jaw * 0.5, 0.5), on(f, 0, -0.2 - jaw, 0.92)}, new double[] {0.24, 0.17, 0.07}, 8, PAPER, 0xB5AE9C);
		// 口の中
		quad(on(f, -0.15, -0.1, 0.3), on(f, 0.15, -0.1, 0.3), on(f, 0.1, -0.1 - jaw * 0.6, 0.72), on(f, -0.1, -0.1 - jaw * 0.6, 0.72), SEAL);
		for (int e = -1; e <= 1; e += 2) {
			for (int i = 0; i < 4; i++) {
				spike(on(f, e * 0.15, -0.09, 0.55 + 0.14 * i), on(f, e * 0.15, -0.26 - (i == 2 ? 0.09 : 0), 0.57 + 0.14 * i), v(0, 0, 0), 0.032, PAPER);
				if (i < 3) spike(on(f, e * 0.1, -0.2 - jaw * 0.6, 0.55 + 0.12 * i), on(f, e * 0.11, -0.04 - jaw * 0.6, 0.57 + 0.12 * i), v(0, 0, 0), 0.026, PAPER);
			}
			// 目
			lit(on(f, e * 0.27, 0.2, 0.44), on(f, e * 0.33, 0.31, 0.32), on(f, e * 0.37, 0.24, 0.18), on(f, e * 0.33, 0.17, 0.32), GOLD);
			double[] eye = on(f, e * 0.36, 0.24, 0.33);
			star(eye[0], eye[1], eye[2], 0.34, 0xFFC040, 0.9);
			spike(on(f, e * 0.2, 0.3, 0.55), on(f, e * 0.46, 0.5, 0.02), v(0, 0, 0), 0.075, INK);
			// 二股の角
			tube(new double[][] {on(f, e * 0.2, 0.32, 0.02), on(f, e * 0.32, 0.6, -0.32), on(f, e * 0.36, 0.74, -0.8), on(f, e * 0.33, 0.95, -1.15)}, new double[] {0.09, 0.065, 0.045, 0.006}, 6, PAPER, 0xCFC8B4);
			spike(on(f, e * 0.33, 0.64, -0.42), on(f, e * 0.52, 0.98, -0.55), v(0, 0, 0), 0.045, PAPER);
			// 長いひげ
			double[][] p = new double[13][];
			double[] wide = new double[13];
			for (int i = 0; i <= 12; i++) {
				double q = i / 12.0;
				p[i] = on(f, e * (0.18 + 0.75 * Math.sqrt(q)) + 0.14 * q * Math.sin(t * 0.3 + q * 7), 0.02 + 0.28 * q * Math.sin(t * 0.35 + q * 6 + e), 0.98 - 2.9 * q * q);
				wide[i] = 0.035 * (1 - q) + 0.006;
			}
			tube(p, wide, 4, GOLD, 0xC79A38);
			// たてがみ
			for (int i = 0; i < 7; i++) {
				double a = i * 0.36;
				spike(on(f, e * Math.sin(a) * 0.32, Math.cos(a) * 0.36, -0.05), on(f, e * Math.sin(a) * (0.72 + 0.1 * Math.sin(t * 0.4 + i)), Math.cos(a) * 0.7, -1.05 - 0.3 * rnd(i)),
					add(add(v(0, 0, 0), f[2], e * Math.sin(a) * 0.14), f[3], Math.cos(a) * 0.12), 0.11, i % 3 == 1 ? WASH : INK);
			}
			spike(on(f, e * 0.06, -0.3 - jaw, 0.8), on(f, e * 0.12, -0.75 - jaw, 0.35), add(v(0, 0, 0), f[1], 0.1), 0.06, WASH);
			double[] nose = on(f, e * 0.09, 0.13, 1.08);
			ball(nose[0], nose[1], nose[2], 0.06, 1, SHEEN, WASH);
		}
		// 額の落款
		lit(on(f, -0.09, 0.47, 0.18), on(f, 0.09, 0.47, 0.18), on(f, 0.09, 0.485, 0), on(f, -0.09, 0.485, 0), SEAL);
	}

	// ===== 奈落番 =====

	private static final int[] STRIPES = {VIOLET, GOLD, LACQUER};

	/** せり。原点は真ん中の柱の床。top は今の高さ、mask は使う柱（向きは世界のまま）。 */
	void riser(double t, double top, int mask) {
		if (top < 0.02) return;
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
			if (!has(mask, x, z)) continue;
			double x0 = x - 1.5, z0 = z - 1.5;
			// 檜の床板。継ぎ目を細く空ける
			for (int i = 0; i < 4; i++) {
				int c = mix(WOOD, 0xD6B27A, rnd(x * 7 + z * 13 + i));
				box(x0 + 0.004, top - 0.11, z0 + i * 0.25 + 0.008, x0 + 0.996, top, z0 + i * 0.25 + 0.242, c);
			}
			box(x0, Math.max(0, top - 0.16), z0, x0 + 1, top - 0.1, z0 + 1, LACQUER);
			for (int side = 0; side < 4; side++) {
				int nx = x + (side == 1 ? 1 : side == 3 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 0 ? -1 : 0);
				if (!has(mask, nx, nz)) wall(x0 + 0.5, z0 + 0.5, side, top, t, has(mask, x + (side % 2 == 0 ? 1 : 0), z + (side % 2 == 1 ? 1 : 0)), x * 3 + z);
			}
		}
	}

	private static boolean has(int mask, int x, int z) {
		return x >= 0 && z >= 0 && x < 3 && z < 3 && (mask >> x + z * 3 & 1) != 0;
	}

	/** 側面1枚。u は面に沿った -0.5〜0.5、y は床から、out は面から外へ。 */
	private static double[] face(double cx, double cz, int side, double u, double y, double out) {
		double d = 0.5 + out;
		return switch (side) {
			case 0 -> v(cx + u, y, cz - d);
			case 1 -> v(cx + d, y, cz + u);
			case 2 -> v(cx + u, y, cz + d);
			default -> v(cx - d, y, cz + u);
		};
	}

	private void slab(double cx, double cz, int side, double u0, double u1, double y0, double y1, double in, double ex, int color) {
		if (y1 <= Math.max(0, y0)) return;
		y0 = Math.max(0, y0);
		double[] a = face(cx, cz, side, u0, y0, in), b = face(cx, cz, side, u1, y1, ex);
		box(Math.min(a[0], b[0]), y0, Math.min(a[2], b[2]), Math.max(a[0], b[0]), y1, Math.max(a[2], b[2]), color);
	}

	private void wall(double cx, double cz, int side, double top, double t, boolean next, int seed) {
		// 奥の暗がり
		slab(cx, cz, side, -0.5, 0.5, 0, top - 0.14, -0.2, -0.16, 0x17121B);
		// 縁の漆と真鍮の鋲
		slab(cx, cz, side, -0.5, 0.5, top - 0.2, top - 0.02, -0.04, 0.035, LACQUER);
		for (int i = 0; i < 2; i++) slab(cx, cz, side, -0.28 + 0.5 * i, -0.22 + 0.5 * i, top - 0.14, top - 0.08, 0.03, 0.055, BRASS);
		// 三色の幕を短く垂らす
		double drop = Math.min(0.5, top - 0.2);
		if (drop > 0.04) for (int i = 0; i < 6; i++) {
			double u = -0.5 + i / 6.0, sway = 0.03 * Math.sin(t * 0.3 + i + seed) * Math.exp(-t * 0.02);
			quad(face(cx, cz, side, u, top - 0.2, 0.02), face(cx, cz, side, u + 1 / 6.0, top - 0.2, 0.02), face(cx, cz, side, u + 1 / 6.0, top - 0.2 - drop, 0.03 + sway + 0.03 * (i % 2)),
				face(cx, cz, side, u, top - 0.2 - drop, 0.03 + sway + 0.03 * ((i + 1) % 2)), STRIPES[(i / 2 + seed) % 3]);
		}
		// 柱と筋交い
		slab(cx, cz, side, -0.5, -0.4, 0, top - 0.18, -0.12, -0.02, PLANK);
		slab(cx, cz, side, 0.4, 0.5, 0, top - 0.18, -0.12, -0.02, PLANK);
		int floors = Math.max(1, (int) Math.round(top));
		for (int i = 0; i < floors; i++) {
			double y0 = (top - 0.18) * i / floors, y1 = (top - 0.18) * (i + 1) / floors;
			beam(face(cx, cz, side, -0.42, y0, -0.07), face(cx, cz, side, 0.42, y1, -0.07), 0.055, WOOD);
			beam(face(cx, cz, side, 0.42, y0, -0.1), face(cx, cz, side, -0.42, y1, -0.1), 0.055, PLANK);
			if (i > 0) slab(cx, cz, side, -0.5, 0.5, y0 - 0.04, y0 + 0.04, -0.13, -0.01, PLANK);
		}
		// 真ん中の面には、綱と滑車
		if (seed % 2 == 0 && top > 0.9) {
			double y = top - 0.95, turn = Math.min(t, 8) * 0.7;
			if (y > 0.1) wheel(cx, cz, side, y, 0.17, turn);
			slab(cx, cz, side, -0.19, -0.155, 0, y, 0.0, 0.035, ROPE);
			slab(cx, cz, side, 0.155, 0.19, 0, y, 0.0, 0.035, ROPE);
		}
	}

	private void wheel(double cx, double cz, int side, double y, double r, double turn) {
		for (int i = 0; i < 10; i++) {
			double a = TAU * i / 10 + turn, b = TAU * (i + 1) / 10 + turn;
			double[] m = face(cx, cz, side, 0, y, 0.06), p = face(cx, cz, side, Math.cos(a) * r, y + Math.sin(a) * r, 0.05), q = face(cx, cz, side, Math.cos(b) * r, y + Math.sin(b) * r, 0.05);
			quad(m, p, q, m, i % 5 == 0 ? LACQUER : BRASS);
			quad(p, q, face(cx, cz, side, Math.cos(b) * r, y + Math.sin(b) * r, -0.02), face(cx, cz, side, Math.cos(a) * r, y + Math.sin(a) * r, -0.02), 0x8A6A2A);
		}
	}

	/** 落とし戸。open は 0=閉 1=開き切り。r は穴の半径（四角の半分）。 */
	void pit(double t, double open, double r) {
		double edge = r + 0.26, show = smooth(t / 5);
		double y = 0.05 * show;
		// 縁。金と紫の縞が危ない所の印
		for (int side = 0; side < 4; side++) for (int i = 0; i < 12; i++) {
			double a = -edge + 2 * edge * i / 12, b = -edge + 2 * edge * (i + 1) / 12, lean = 0.12;
			double[] p0 = rim(side, a, r), p1 = rim(side, b, r), q0 = rim(side, Math.min(edge, a + lean), edge), q1 = rim(side, Math.min(edge, b + lean), edge);
			p0[1] = p1[1] = q0[1] = q1[1] = y;
			if (Math.abs(a) > r + 0.01 && Math.abs(b) > r + 0.01) continue;
			quad(p0, p1, q1, q0, i % 2 == 0 ? GOLD : VIOLET);
			quad(q0, q1, v(q1[0], 0, q1[2]), v(q0[0], 0, q0[2]), LACQUER);
		}
		for (int i = 0; i < 4; i++) {
			double sx = i % 2 == 0 ? 1 : -1, sz = i < 2 ? 1 : -1;
			box(sx * (r + 0.13) - 0.15, 0, sz * (r + 0.13) - 0.15, sx * (r + 0.13) + 0.15, y + 0.03, sz * (r + 0.13) + 0.15, BRASS);
		}
		double cy = -py / scale;
		if (open > 0.01 && cy > 0.15) shaft(t, r, cy, open);
		// 戸板2枚。蝶番は左右の縁
		for (int s = -1; s <= 1; s += 2) {
			double a = open * Math.PI / 2;
			for (int i = 0; i < 6; i++) {
				double z0 = -r + 2 * r * i / 6 + 0.012, z1 = -r + 2 * r * (i + 1) / 6 - 0.012;
				for (int k = 0; k < 2; k++) {
					double d0 = r * k / 2.0, d1 = r * (k + 1) / 2.0;
					double[] p = v(s * (r - d0 * Math.cos(a)), y - 0.01 - d0 * Math.sin(a), z0), q = v(s * (r - d1 * Math.cos(a)), y - 0.01 - d1 * Math.sin(a), z0);
					double[] p1 = v(p[0], p[1], z1), q1 = v(q[0], q[1], z1);
					int c = mix(WOOD, PLANK, rnd(i * 5 + k + s + 1));
					if (open <= 0.01 && s < 0) quad(p1, q1, q, p, c);
					else if (open <= 0.01) quad(p, q, q1, p1, c);
					else if (cy > 0.15) sunk(new double[][] {p, q, q1, p1}, r, cy, mix(c, 0x100C14, 0.25 * k + 0.2 * open), false);
				}
			}
			if (open > 0.01) continue;
			for (int i = -1; i <= 1; i += 2) box(Math.min(s * r, s * (r - 0.5)), y - 0.005, i * r * 0.62 - 0.05, Math.max(s * r, s * (r - 0.5)), y + 0.02, i * r * 0.62 + 0.05, BRASS);
			box(s * 0.09 - 0.04, y, -0.2, s * 0.09 + 0.04, y + 0.05, 0.2, LACQUER);
		}
		// 仲間にも見えるよう、合わせ目から灯がもれる
		double beat = 0.4 + 0.2 * Math.sin(t * 0.25);
		if (open <= 0.01) light(v(-0.05, y + 0.012, -r), v(0.05, y + 0.012, -r), v(0.05, y + 0.012, r), v(-0.05, y + 0.012, r), alpha(GOLD, beat), alpha(GOLD, beat), alpha(GOLD, beat), alpha(GOLD, beat));
	}

	private static double[] rim(int side, double u, double d) {
		return switch (side) {
			case 0 -> v(u, 0, -d);
			case 1 -> v(d, 0, u);
			case 2 -> v(-u, 0, d);
			default -> v(-d, 0, -u);
		};
	}

	/** 穴の中。床を掘らずに、見ている位置から透けて見えるはずの形を床の面へ写す。奥の物から描く。 */
	private void shaft(double t, double r, double cy, double open) {
		sheet = 0.012;
		double deep = 6;
		sunk(new double[][] {v(-r, -deep, -r), v(r, -deep, -r), v(r, -deep, r), v(-r, -deep, r)}, r, cy, 0x060409, true);
		for (int band = 5; band >= 0; band--) {
			double y0 = -deep * band / 6, y1 = -deep * (band + 1) / 6;
			for (int side = 0; side < 4; side++) for (int i = 0; i < 4; i++) {
				double a = -r + 2 * r * i / 4, b = -r + 2 * r * (i + 1) / 4;
				double[] p = rim(side, a, r), q = rim(side, b, r);
				int c = mix(mix(PLANK, 0x5A3F5E, 0.4), 0x060409, 0.16 + band * 0.17 + 0.05 * rnd(side * 9 + i + band) + (side % 2) * 0.05);
				sunk(new double[][] {v(p[0], y0, p[2]), v(q[0], y0, q[2]), v(q[0], y1, q[2]), v(p[0], y1, p[2])}, r, cy, c, true);
			}
			if (band == 3) {
				// 奈落の底で回る大車
				for (int i = 0; i < 6; i++) {
					double a = TAU * i / 6 + t * 0.12, b = a + 0.16, q = r * 0.84;
					sunk(new double[][] {v(0, -3.4, 0), v(Math.cos(a) * q, -3.4, Math.sin(a) * q), v(Math.cos(b) * q, -3.4, Math.sin(b) * q)}, r, cy, 0x5C4420, true);
					for (int k = 0; k < 2; k++) {
						double c = TAU * (i * 2 + k) / 12 + t * 0.12, d = TAU * (i * 2 + k + 1) / 12 + t * 0.12;
						sunk(new double[][] {v(Math.cos(c) * q, -3.4, Math.sin(c) * q), v(Math.cos(d) * q, -3.4, Math.sin(d) * q), v(Math.cos(d) * q * 0.82, -3.4, Math.sin(d) * q * 0.82), v(Math.cos(c) * q * 0.82, -3.4, Math.sin(c) * q * 0.82)}, r, cy, 0x745628, true);
					}
				}
			}
			if (band == 1) for (int i = 0; i < 2; i++) {
				double x = (i * 2 - 1) * r * 0.45;
				sunk(new double[][] {v(x - 0.06, -1.6, -r), v(x + 0.06, -1.6, -r), v(x + 0.06, -1.6, r), v(x - 0.06, -1.6, r)}, r, cy, 0x4A3420, true);
			}
		}
	}

	/** 床より下の多角形を、目から見て床の面のどこに見えるかへ写し、穴の四角で切って描く。cy は床から目までの高さ。 */
	private void sunk(double[][] p, double r, double cy, int color, boolean lit) {
		// 目の位置（置き場所から見た座標）
		double ex = -(px * cos + pz * sin) / scale, ez = -(-px * sin + pz * cos) / scale;
		java.util.List<double[]> poly = new java.util.ArrayList<>();
		for (double[] q : p) {
			double k = cy / Math.max(cy - Math.min(q[1], 0), 0.05);
			poly.add(v(ex + (q[0] - ex) * k, 0, ez + (q[2] - ez) * k));
		}
		for (int side = 0; side < 4 && !poly.isEmpty(); side++) {
			java.util.List<double[]> next = new java.util.ArrayList<>();
			for (int i = 0; i < poly.size(); i++) {
				double[] a = poly.get(i), b = poly.get((i + 1) % poly.size());
				double da = r - over(a, side), db = r - over(b, side);
				if (da >= 0) next.add(a);
				if (da >= 0 != db >= 0) next.add(lerp(a, b, da / (da - db)));
			}
			poly = next;
		}
		if (poly.size() < 3) return;
		sheet += 0.0003;
		for (double[] q : poly) q[1] = sheet;
		for (int i = 1; i + 1 < poly.size(); i += 2) out.solid(w(poly.get(0)), w(poly.get(i)), w(poly.get(i + 1)), w(poly.get(Math.min(i + 2, poly.size() - 1))), color, lit);
	}

	private static double over(double[] a, int side) {
		return side == 0 ? a[0] : side == 1 ? -a[0] : side == 2 ? a[2] : -a[2];
	}

	/** 回り戸。t は 0〜15。 */
	void panel(double t) {
		double up = smooth(t / 3) * (1 - smooth((t - 12) / 3)), high = 2.55 * up;
		if (up < 0.02) return;
		// 回り台
		for (int i = 0; i < 20; i++) {
			double a = TAU * i / 20 + t * 0.3, b = TAU * (i + 1) / 20 + t * 0.3, r = 1.16;
			quad(v(0, 0.05, 0), v(Math.cos(a) * r, 0.05, Math.sin(a) * r), v(Math.cos(b) * r, 0.05, Math.sin(b) * r), v(0, 0.05, 0), i % 2 == 0 ? WOOD : PLANK);
			quad(v(Math.cos(a) * r, 0.05, Math.sin(a) * r), v(Math.cos(b) * r, 0.05, Math.sin(b) * r), v(Math.cos(b) * r, 0, Math.sin(b) * r), v(Math.cos(a) * r, 0, Math.sin(a) * r), BRASS);
		}
		// 動かない枠
		for (int s = -1; s <= 1; s += 2) {
			box(s * 1.14 - 0.07, 0, -0.09, s * 1.14 + 0.07, high + 0.12, 0.09, LACQUER);
			box(s * 1.14 - 0.09, high + 0.02, -0.11, s * 1.14 + 0.09, high + 0.08, 0.11, BRASS);
		}
		if (up > 0.6) {
			box(-1.36, high + 0.12, -0.11, 1.36, high + 0.3, 0.11, LACQUER);
			box(-1.42, high + 0.3, -0.15, 1.42, high + 0.36, 0.15, GOLD);
		}
		// 戸。1回転半で裏表が替わる
		double a = 3 * Math.PI * smooth((t - 1) / 11), c = Math.cos(a), s = Math.sin(a);
		for (int i = 0; i < 6; i++) door(c, s, -1.02 + 0.34 * i, -1.02 + 0.34 * (i + 1) - 0.012, 0.06, high, -0.05, 0.05, mix(PLANK, 0x6E4C2A, rnd(i)));
		door(c, s, -1.05, 1.05, 0.06, 0.2, -0.07, 0.07, LACQUER);
		door(c, s, -1.05, 1.05, high - 0.14, high, -0.07, 0.07, LACQUER);
		double mid = high * 0.53, r = 0.62 * up;
		for (int i = 0; i < 24; i++) {
			double p = TAU * i / 24, q = TAU * (i + 1) / 24;
			// 表は金の輪に三本の綱、裏は紫の地に欠けた月
			quad(turn(c, s, Math.cos(p) * r, mid + Math.sin(p) * r, 0.062), turn(c, s, Math.cos(q) * r, mid + Math.sin(q) * r, 0.062),
				turn(c, s, Math.cos(q) * r * 0.8, mid + Math.sin(q) * r * 0.8, 0.062), turn(c, s, Math.cos(p) * r * 0.8, mid + Math.sin(p) * r * 0.8, 0.062), GOLD);
			quad(turn(c, s, 0, mid, -0.062), turn(c, s, Math.cos(p) * r * 1.2, mid + Math.sin(p) * r * 1.2, -0.062), turn(c, s, Math.cos(q) * r * 1.2, mid + Math.sin(q) * r * 1.2, -0.062), turn(c, s, 0, mid, -0.062), VIOLET);
			double m = r * 0.86, n = Math.PI * 1.5;
			double e0 = p / TAU * n - n / 2, e1 = q / TAU * n - n / 2, w0 = 0.3 * r * Math.cos(e0 / n * Math.PI), w1 = 0.3 * r * Math.cos(e1 / n * Math.PI);
			quad(turn(c, s, Math.cos(e0) * m, mid + Math.sin(e0) * m, -0.075), turn(c, s, Math.cos(e1) * m, mid + Math.sin(e1) * m, -0.075),
				turn(c, s, Math.cos(e1) * (m - w1), mid + Math.sin(e1) * (m - w1), -0.075), turn(c, s, Math.cos(e0) * (m - w0), mid + Math.sin(e0) * (m - w0), -0.075), PAPER);
		}
		for (int i = -1; i <= 1; i++) door(c, s, i * 0.2 - 0.04, i * 0.2 + 0.04, mid - r * 0.72, mid + r * 0.72, 0.05, 0.075, GOLD);
	}

	private static double[] turn(double c, double s, double x, double y, double z) {
		return v(x * c - z * s, y, x * s + z * c);
	}

	private void door(double c, double s, double x0, double x1, double y0, double y1, double z0, double z1, int color) {
		if (y1 <= y0) return;
		double[][] p = new double[8][];
		for (int i = 0; i < 8; i++) p[i] = w(turn(c, s, (i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1));
		hull(p, color, false);
	}

	/** 幕1周を分ける数。壁までの長さもこの数だけ測る。 */
	static final int FOLDS = 96;

	/**
	 * 大詰めの幕。shut は閉じ具合 0〜1（後ろから両側を回り、前で合わさる）、open は開いてからの tick（まだなら負）。
	 * reach[i] は i 番目の向き（0が前、左回り）の壁までの長さ、high は天井までの高さ。
	 */
	void curtain(double t, double shut, double open, double[] reach, double high) {
		double lift = open < 0 ? 0 : clamp(open / 9);
		lift *= lift;
		double[] pt = null, pm = null, pb = null;
		if (lift < 1) for (int i = 0; i <= FOLDS; i++) {
			// i=0 が真後ろ。前（FOLDS/2）へ向かって両側から来る
			double from = Math.min(i, FOLDS - i) / (FOLDS / 2.0);
			double a = Math.PI + TAU * i / FOLDS;
			boolean here = from <= shut + 1.0e-6 && shut > 0 && !between(a, reach[Math.floorMod(i + FOLDS / 2, FOLDS)]);
			double r = reach[Math.floorMod(i + FOLDS / 2, FOLDS)], lead = shut < 1 ? Math.exp(-(shut - from) * 14) : 0;
			// ひだ。動いている端ほど大きく波打つ
			double fold = (i % 2 == 0 ? 0.2 : -0.06) + lead * 0.5 * Math.sin(t * 0.9 + i), flap = 0.12 * Math.sin(t * 0.35 + i * 0.7) * (1 + 3 * lead) + (open >= 0 ? 0.7 * Math.sin(open * 0.6 + i * 0.3) : 0);
			double top = high, bottom = 0.02 + high * lift;
			double[] p = ray(a, r - 0.1 - fold * 0.5, top), m = ray(a, r - 0.15 - fold - flap * 0.4, bottom + (top - bottom) * 0.45), b = ray(a, r - 0.2 - fold - flap, bottom);
			if (here && pt != null) {
				int c = STRIPES[i / 4 % 3], dark = mix(c, 0x0A070C, 0.28);
				quad(pt, p, m, pm, i % 2 == 0 ? c : dark);
				quad(pm, m, b, pb, i % 2 == 0 ? mix(c, 0x0A070C, 0.1) : mix(dark, 0x0A070C, 0.12));
				// 裾の金の縁
				quad(pb, b, add(b, v(0, 0.1, 0), 1), add(pb, v(0, 0.1, 0), 1), GOLD);
			}
			pt = here ? p : null;
			pm = m;
			pb = b;
		}
		// 幕を吊る竿と一文字の短い幕
		double rod = open < 0 ? smooth(t / 6) : 1 - clamp((open - 6) / 6);
		if (rod > 0.05) for (int i = 0; i < FOLDS; i++) {
			double a = TAU * i / FOLDS, b = TAU * (i + 1) / FOLDS;
			double[] p = ray(a, reach[i] - 0.3, high), q = ray(b, reach[(i + 1) % FOLDS] - 0.3, high);
			double drop = 0.7 * rod * (0.86 + 0.14 * Math.cos(i * Math.PI / 2));
			quad(p, q, add(q, v(0, -drop, 0), 1), add(p, v(0, -drop, 0), 1), i / 2 % 2 == 0 ? LACQUER : mix(LACQUER, VIOLET, 0.35));
			quad(add(p, v(0, -drop, 0), 1), add(q, v(0, -drop, 0), 1), add(q, v(0, -drop - 0.08, 0), 1), add(p, v(0, -drop - 0.08, 0), 1), GOLD);
		}
		if (open < 0) {
			// 閉じる合図に、床へ輪の光
			double k = clamp(t / 26);
			ringLight(0.05, reach, 1 - 0.02 * k, 0.5, GOLD, 0.35 * k);
			return;
		}
		if (open < 12) {
			double k = open / 12;
			ringLight(0.08, reach, smooth(k), 2.2, 0xFFE2A0, 0.85 * (1 - k));
			ringLight(1.4, reach, smooth(k), 1.4, 0xFFE2A0, 0.5 * (1 - k));
		}
		// 紙吹雪
		for (int i = 0; i < 260; i++) {
			double a = TAU * rnd(i), r = reach[(int) (rnd(i) * FOLDS)] * Math.sqrt(rnd(i + 200)) * 0.95, y = high * (0.45 + 0.5 * rnd(i + 400)) - Math.max(0, open - 4 - 3 * rnd(i + 90)) * (0.07 + 0.1 * rnd(i + 300));
			if (open < 4 + 3 * rnd(i + 90)) continue;
			double left = clamp((52 - open) / 10);
			if (left <= 0) break;
			double[] c = ray(a, r, Math.max(0.02 + 0.0004 * i, y));
			c[0] += 0.25 * Math.sin(open * 0.2 + i);
			double spin = y > 0.02 ? open * (0.25 + 0.2 * rnd(i + 500)) + i : 0, q = 0.075 * left;
			double[] u = v(Math.cos(i) * q, y > 0.02 ? Math.sin(spin) * q : 0, Math.sin(i) * q), s = v(-Math.sin(i) * q * 0.8, y > 0.02 ? Math.cos(spin) * q * 0.6 : 0, Math.cos(i) * q * 0.8);
			quad(add(add(c, u, 1), s, 1), add(add(c, u, 1), s, -1), add(add(c, u, -1), s, -1), add(add(c, u, -1), s, 1), i % 4 == 0 ? GOLD : i % 4 == 1 ? VIOLET : i % 7 == 0 ? SEAL : PAPER);
		}
	}

	/** 目が幕の外にある時、目の前をふさぐ所か。そこだけ描かずに中を見せる。 */
	private boolean between(double a, double r) {
		double ex = -(px * cos + pz * sin) / scale, ez = -(-px * sin + pz * cos) / scale, far = Math.hypot(ex, ez);
		return far > r - 0.7 && (ex * Math.sin(a) + ez * Math.cos(a)) / far > 0.55;
	}

	static double[] ray(double a, double r, double y) {
		return v(Math.sin(a) * r, y, Math.cos(a) * r);
	}

	private void ringLight(double y, double[] reach, double k, double wide, int rgb, double a) {
		int in = alpha(rgb, 0), ex = alpha(rgb, a);
		for (int i = 0; i < FOLDS; i += 2) {
			double p = TAU * i / FOLDS, q = TAU * (i + 2) / FOLDS, r = reach[i] * k, s = reach[(i + 2) % FOLDS] * k;
			light(ray(p, Math.max(0, r - wide), y), ray(q, Math.max(0, s - wide), y), ray(q, s, y), ray(p, r, y), in, in, ex, ex);
		}
	}

	/** 舞台の明かり。上から人形を照らす。原点は足元。 */
	void spot(double high, double width, double a) {
		int top = alpha(0xFFE8B0, a * 0.5), low = alpha(0xFFE8B0, a * 0.12), pool = alpha(0xFFE8B0, a * 0.6);
		for (int i = 0; i < 12; i++) {
			double p = TAU * i / 12, q = TAU * (i + 1) / 12;
			light(ray(p, 0.12, high), ray(q, 0.12, high), ray(q, width, 0.02), ray(p, width, 0.02), top, top, low, low);
			light(v(0, 0.04, 0), ray(p, width, 0.04), ray(q, width, 0.04), v(0, 0.04, 0), pool, alpha(0xFFE8B0, 0), alpha(0xFFE8B0, 0), pool);
		}
	}
}
