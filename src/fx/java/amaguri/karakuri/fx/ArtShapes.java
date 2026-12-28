package amaguri.karakuri.fx;

/** 帯・玉・糸・豆・火の形。座標はカメラからの相対（カメラが原点）。MC非依存なので、絵に描いて確かめられる。 */
final class ArtShapes {
	/** 向きと位置。 */
	record V(double x, double y, double z) {
		static final V UP = new V(0, 1, 0);

		V add(V o) {
			return new V(x + o.x, y + o.y, z + o.z);
		}

		V add(double dx, double dy, double dz) {
			return new V(x + dx, y + dy, z + dz);
		}

		V sub(V o) {
			return new V(x - o.x, y - o.y, z - o.z);
		}

		V mul(double k) {
			return new V(x * k, y * k, z * k);
		}

		V cross(V o) {
			return new V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
		}

		double dot(V o) {
			return x * o.x + y * o.y + z * o.z;
		}

		double len() {
			return Math.sqrt(dot(this));
		}

		V unit() {
			double l = len();
			return l < 1.0e-9 ? UP : mul(1 / l);
		}

		V mix(V o, double k) {
			return add(o.sub(this).mul(k));
		}
	}

	/** 面の受け取り手。glow は光（足し合わせ）、veil は透ける色、solid は明かりを受ける面。 */
	interface Out {
		void glow(V a, V b, V c, V d, int ca, int cb, int cc, int cd);

		void veil(V a, V b, V c, V d, int ca, int cb, int cc, int cd);

		void solid(V a, V b, V c, V d, int color);
	}

	/** 帯の通り道。k は 0=筒先 1=届いた所。 */
	interface Path {
		V at(double k);
	}

	/** 物の置き方。right・up・front は長さ1。 */
	record Frame(V at, V right, V up, V front, double size) {
		V put(double x, double y, double z) {
			return at.add(right.mul(x * size)).add(up.mul(y * size)).add(front.mul(z * size));
		}

		/** 進む向きから作る。roll は進む軸まわりの傾き。 */
		static Frame facing(V at, V dir, double roll, double size) {
			V f = dir.unit(), side = f.cross(V.UP);
			V r = side.len() < 1.0e-6 ? new V(1, 0, 0) : side.unit(), u = r.cross(f);
			double c = Math.cos(roll), s = Math.sin(roll);
			return new Frame(at, r.mul(c).add(u.mul(s)), u.mul(c).sub(r.mul(s)), f, size);
		}
	}

	private static final double TAU = Math.PI * 2;

	private ArtShapes() {}

	static int alpha(int color, double a) {
		return color & 0xFFFFFF | (int) (255 * Math.max(0, Math.min(1, a))) << 24;
	}

	static int blend(int a, int b, double k) {
		int out = 0;
		k = Math.max(0, Math.min(1, k));
		for (int s = 0; s <= 24; s += 8) out |= (int) ((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * k) << s;
		return out;
	}

	private static double hash(int n) {
		double s = Math.sin(n * 127.1 + 3.7) * 43758.5453;
		return s - Math.floor(s);
	}

	private static double clamp(double v) {
		return Math.max(0, Math.min(1, v));
	}

	/** a から b へ進む帯の、カメラから見た横。 */
	private static V side(V a, V b) {
		V s = b.sub(a).cross(a.add(b).mul(0.5));
		return s.len() < 1.0e-9 ? new V(0, 0, 0) : s.unit();
	}

	private static void ribbon(Out out, boolean glow, V a, V b, V sa, V sb, double wa, double wb, int ca, int cb) {
		V a1 = a.add(sa.mul(wa)), a2 = a.sub(sa.mul(wa)), b1 = b.add(sb.mul(wb)), b2 = b.sub(sb.mul(wb));
		if (glow) {
			// 光は真ん中が濃く、縁で消える
			out.glow(a, b, b1, a1, ca, cb, cb & 0xFFFFFF, ca & 0xFFFFFF);
			out.glow(a, b, b2, a2, ca, cb, cb & 0xFFFFFF, ca & 0xFFFFFF);
		} else {
			out.veil(a1, b1, b2, a2, ca, cb, cb, ca);
		}
	}

	/** 点の並びを1本の帯に。継ぎ目が割れないように横向きを隣とならす。 */
	private static void strip(Out out, boolean glow, V[] p, double[] w, int[] c) {
		V[] s = new V[p.length];
		for (int i = 0; i < p.length; i++) s[i] = side(p[Math.max(0, i - 1)], p[Math.min(p.length - 1, i + 1)]);
		for (int i = 1; i < p.length; i++) if (s[i].dot(s[i - 1]) < 0) s[i] = s[i].mul(-1);
		for (int i = 1; i < p.length; i++) ribbon(out, glow, p[i - 1], p[i], s[i - 1], s[i], w[i - 1], w[i], c[i - 1], c[i]);
	}

	/** ふちのぼけた、透ける色の帯。明るい空の前では光だけだと消えるので、下地に敷く。 */
	private static void mist(Out out, V[] p, double[] w, int[] c, double strength) {
		V[] s = new V[p.length];
		for (int i = 0; i < p.length; i++) s[i] = side(p[Math.max(0, i - 1)], p[Math.min(p.length - 1, i + 1)]);
		for (int i = 1; i < p.length; i++) if (s[i].dot(s[i - 1]) < 0) s[i] = s[i].mul(-1);
		for (int i = 1; i < p.length; i++) {
			V a = p[i - 1], b = p[i];
			int ca = alpha(c[i - 1], (c[i - 1] >>> 24) / 255.0 * strength), cb = alpha(c[i], (c[i] >>> 24) / 255.0 * strength), na = ca & 0xFFFFFF, nb = cb & 0xFFFFFF;
			for (int k = -1; k <= 1; k += 2) out.veil(a, b, b.add(s[i].mul(w[i] * k)), a.add(s[i - 1].mul(w[i - 1] * k)), ca, cb, nb, na);
		}
	}

	/** カメラを向いた、ふちのぼけた丸い光。 */
	static void bloom(Out out, V at, double size, int color) {
		V r = at.cross(V.UP), right = r.len() < 1.0e-6 ? new V(1, 0, 0) : r.unit(), up = right.cross(at).unit();
		V[] rim = new V[9];
		for (int i = 0; i < 9; i++) rim[i] = at.add(right.mul(Math.cos(TAU * i / 8) * size)).add(up.mul(Math.sin(TAU * i / 8) * size));
		int none = color & 0xFFFFFF;
		for (int i = 0; i < 8; i += 2) out.glow(at, rim[i], rim[i + 1], rim[i + 2], color, none, none, none);
	}

	/** カメラを向いた、透ける小さな粒。 */
	private static void drop(Out out, V at, double size, int color) {
		V r = at.cross(V.UP), right = r.len() < 1.0e-6 ? new V(1, 0, 0) : r.unit(), up = right.cross(at).unit();
		out.veil(at.add(right.mul(size)), at.add(up.mul(size)), at.sub(right.mul(size)), at.sub(up.mul(size)), color, color, color, color);
	}

	// ===== 龍吐水 =====

	/** k0〜k1 の間だけ水がある（出始めと止めた後は、水が飛んで行く）。t は秒。 */
	static void water(Out out, Path path, double length, double k0, double k1, double t, boolean splash) {
		if (k1 <= k0) return;
		int n = Math.max(6, (int) (length * (k1 - k0) * 3.2));
		V[] p = new V[n + 1], core = new V[n + 1];
		double[] wide = new double[n + 1], thin = new double[n + 1], skin = new double[n + 1];
		int[] body = new int[n + 1], light = new int[n + 1], rim = new int[n + 1];
		for (int i = 0; i <= n; i++) {
			double k = k0 + (k1 - k0) * i / n, d = k * length;
			p[i] = path.at(k);
			// 進む向きへ流れるうねり。先ほど太く、ちぎれ気味に
			double flow = Math.sin(d * 3.1 - t * 46) * 0.5 + Math.sin(d * 5.3 - t * 71 + 1.7) * 0.5;
			double tip = splash && k1 >= 1 ? 1 : clamp((k1 - k) * length / 0.8), tail = clamp((k - k0) * length / 0.5 + (k0 <= 0 ? 1 : 0));
			double w = (0.085 + 0.013 * d) * (1 + 0.28 * flow * clamp(d / 3)) * Math.max(0.2, tip) * tail;
			wide[i] = w;
			skin[i] = w * 1.5;
			thin[i] = w * 0.4;
			core[i] = p[i].add(0, w * 0.25, 0);
			body[i] = alpha(blend(0x2E86D8, 0x9FDCFF, 0.35 + 0.35 * flow), 0.78);
			rim[i] = alpha(0xCFEFFF, 0.34);
			light[i] = alpha(0xFFFFFF, 0.55 + 0.35 * flow);
		}
		strip(out, false, p, skin, rim);
		strip(out, false, p, wide, body);
		strip(out, false, core, thin, light);
		// 帯のまわりをらせんに走る飛沫の筋
		for (int j = 0; j < 2; j++) {
			V[] q = new V[n + 1];
			double[] w = new double[n + 1];
			int[] c = new int[n + 1];
			for (int i = 0; i <= n; i++) {
				double d = (k0 + (k1 - k0) * i / n) * length, a = d * 1.9 - t * 21 + j * Math.PI;
				V go = p[Math.min(n, i + 1)].sub(p[Math.max(0, i - 1)]).unit(), r = go.cross(V.UP);
				r = r.len() < 1.0e-6 ? new V(1, 0, 0) : r.unit();
				V u = r.cross(go);
				q[i] = p[i].add(r.mul(Math.cos(a) * wide[i] * 1.5)).add(u.mul(Math.sin(a) * wide[i] * 1.5));
				w[i] = 0.014 + 0.0016 * d;
				c[i] = alpha(0xE8FAFF, 0.75 * clamp(d / 1.5) * (0.55 + 0.45 * Math.sin(d * 2.3 - t * 40)));
			}
			strip(out, false, q, w, c);
		}
		// こぼれる粒
		for (int i = 0; i < length * 1.6; i++) {
			double k = ((hash(i) + t * 1.9 * (0.8 + 0.4 * hash(i + 90))) % 1);
			if (k < k0 || k > k1) continue;
			double a = hash(i + 40) * TAU, fall = k * k * 0.5 * hash(i + 11);
			V at = path.at(k).add(Math.cos(a) * 0.22 * k, Math.sin(a) * 0.2 * k - fall, Math.sin(a * 3) * 0.22 * k);
			drop(out, at, 0.022 + 0.022 * hash(i + 7), alpha(0xBFE8FF, 0.85));
		}
		if (splash && k1 >= 1 && k0 < 1) crown(out, path.at(1), path.at(1).sub(path.at(0.9)).unit(), t);
	}

	/** 当たった所に開く水の冠。 */
	private static void crown(Out out, V at, V dir, double t) {
		Frame f = Frame.facing(at, dir.mul(-1), 0, 1);
		for (int i = 0; i < 11; i++) {
			double life = (t * 3.4 + hash(i)) % 1, a = TAU * i / 11 + hash(i + 5) * 0.5 + Math.floor(t * 3.4 + hash(i)) * 1.3;
			double reach = 0.75 + 0.5 * hash(i + 3);
			V[] p = new V[5];
			double[] w = new double[5];
			int[] c = new int[5];
			for (int s = 0; s < 5; s++) {
				double q = life * (0.55 + 0.45 * s / 4.0), r = reach * q * 1.3;
				p[s] = f.put(Math.cos(a) * r, Math.sin(a) * r, 0.12 + 0.5 * Math.sin(q * Math.PI)).add(0, -0.45 * q * q, 0);
				w[s] = 0.1 * (1 - life * 0.6) * Math.sin(Math.PI * (s + 0.6) / 5.2);
				c[s] = alpha(blend(0x7CC8F4, 0xFFFFFF, s / 4.0), 0.85 * (1 - life));
			}
			strip(out, false, p, w, c);
		}
	}

	// ===== 走馬灯 =====

	private static final int[] PANES = {0xFFB040, 0xFF6048, 0xFFE088, 0x48C8B0, 0xFFB040, 0xB070E0};

	/** 回る灯籠の光。heat は強まり 0〜1、turn は回った角度。on は出始め・消え際の濃さ。target なら影絵が人形のまわりを走る。 */
	static void lantern(Out out, V from, V to, double heat, double turn, double t, double on, boolean target, double bodyRadius) {
		V dir = to.sub(from);
		double length = dir.len();
		if (length < 0.05) return;
		Frame a = Frame.facing(from, dir, 0, 1), b = Frame.facing(to, dir, 0, 1);
		double r0 = 0.07, r1 = 0.22 + 0.02 * length + 0.12 * heat;
		// 6枚の色ガラスを通った光の面が、筒ごと回る
		for (int i = 0; i < 6; i++) {
			double a0 = turn + TAU * i / 6, a1 = a0 + TAU / 6 * 0.62;
			int near = alpha(PANES[i], (0.30 + 0.32 * heat) * on), far = alpha(PANES[i], (0.10 + 0.2 * heat) * on);
			int tint = alpha(PANES[i], (0.34 + 0.3 * heat) * on), edge = alpha(PANES[i], (0.16 + 0.24 * heat) * on);
			out.veil(a.put(Math.cos(a0) * r0, Math.sin(a0) * r0, 0), b.put(Math.cos(a0) * r1, Math.sin(a0) * r1, 0),
				b.put(Math.cos(a1) * r1, Math.sin(a1) * r1, 0), a.put(Math.cos(a1) * r0, Math.sin(a1) * r0, 0), tint, edge, edge, tint);
			out.glow(a.put(Math.cos(a0) * r0, Math.sin(a0) * r0, 0), b.put(Math.cos(a0) * r1, Math.sin(a0) * r1, 0),
				b.put(Math.cos(a1) * r1, Math.sin(a1) * r1, 0), a.put(Math.cos(a1) * r0, Math.sin(a1) * r0, 0), near, far, far, near);
		}
		mist(out, new V[] {from, to}, new double[] {0.1 + 0.08 * heat, 0.18 + 0.2 * heat}, new int[] {alpha(0xFFB040, 0.9 * on), alpha(0xFFA038, 0.7 * on)}, 1);
		// 芯。強まるほど太く白い
		V s = side(from, to);
		ribbon(out, true, from, to, s, s, 0.1 + 0.08 * heat, 0.16 + 0.18 * heat, alpha(0xFFC060, 0.55 * on), alpha(0xFFB050, 0.4 * on));
		ribbon(out, true, from, to, s, s, 0.03 + 0.04 * heat, 0.045 + 0.075 * heat, alpha(0xFFFFFF, 0.9 * on), alpha(0xFFF4D0, 0.8 * on));
		// 光の節が先へ流れる
		int beads = Math.max(2, (int) (length / 1.8));
		for (int i = 0; i < beads; i++) {
			double k = ((i + t * (1.6 + 2.4 * heat)) / beads) % 1;
			hoop(out, true, Frame.facing(from.mix(to, k), dir, turn, 1), (r0 + (r1 - r0) * k) * 1.12, 0.012 + 0.01 * heat, alpha(0xFFE6A8, (0.35 + 0.4 * heat) * on * Math.sin(Math.PI * k)), 10);
		}
		bloom(out, from, 0.13 + 0.08 * heat, alpha(0xFFD890, 0.8 * on));
		if (!target) {
			// 壁に映る光の輪
			hoop(out, true, Frame.facing(to.sub(dir.unit().mul(0.04)), dir, turn, 1), r1 * 1.3, 0.05, alpha(0xFFC860, 0.55 * on), 12);
			bloom(out, to, 0.3, alpha(0xFFE0A0, 0.4 * on));
			return;
		}
		bloom(out, to, 0.22 + 0.3 * heat, alpha(0xFFC860, (0.45 + 0.35 * heat) * on));
		double show = clamp((heat - 0.12) / 0.3) * on;
		if (show <= 0) return;
		// 影絵の馬が、光の輪の上を駆ける
		double r = bodyRadius, size = Math.min(0.62, 0.36 + bodyRadius * 0.16);
		Frame ring = new Frame(to, new V(1, 0, 0), V.UP, new V(0, 0, 1), 1);
		band(out, ring, r * 0.98, size * 0.62, turn, show, heat);
		int herd = 5;
		for (int i = 0; i < herd; i++) {
			double at = turn * 0.8 + TAU * i / herd;
			horse(out, ring, r, at, size, t * (9 + 9 * heat) + i * 1.7, alpha(0x1A0E16, 0.92 * show));
		}
	}

	/** 影絵の後ろの明るい幕。 */
	private static void band(Out out, Frame f, double r, double half, double turn, double show, double heat) {
		int n = 20;
		for (int i = 0; i < n; i++) {
			double a = TAU * i / n + turn * 0.8, b = TAU * (i + 1) / n + turn * 0.8;
			int c = PANES[i * 6 / n % 6], mid = alpha(c, (0.28 + 0.3 * heat) * show), edge = alpha(c, 0.02);
			V m0 = f.put(Math.cos(a) * r, 0, Math.sin(a) * r), m1 = f.put(Math.cos(b) * r, 0, Math.sin(b) * r), up = V.UP.mul(half);
			out.glow(m0, m1, m1.add(up), m0.add(up), mid, mid, edge, edge);
			out.glow(m0, m1, m1.sub(up), m0.sub(up), mid, mid, edge, edge);
			for (int s = -1; s <= 1; s += 2) {
				V e = V.UP.mul(half * s), w = V.UP.mul(0.018);
				int line = alpha(0xFFE0A0, 0.7 * show);
				out.glow(m0.add(e).sub(w), m1.add(e).sub(w), m1.add(e).add(w), m0.add(e).add(w), line, line, line, line);
			}
		}
	}

	/** 円筒の上の四角。u は進む向き、v は上。 */
	private static void pane(Out out, Frame f, double r, double at, double size, int color, double... uv) {
		V[] p = new V[4];
		for (int i = 0; i < 4; i++) {
			double a = at + uv[i * 2] * size / r;
			p[i] = f.put(Math.cos(a) * r * 1.01, uv[i * 2 + 1] * size, Math.sin(a) * r * 1.01);
		}
		out.veil(p[0], p[1], p[2], p[3], color, color, color, color);
	}

	/** 影絵の馬。+u へ走る。 */
	private static void horse(Out out, Frame f, double r, double at, double s, double gait, int c) {
		double hop = 0.05 * Math.sin(gait);
		pane(out, f, r, at, s, c, -0.42, -0.06 + hop, 0.3, -0.1 + hop, 0.36, 0.16 + hop, -0.38, 0.17 + hop);
		pane(out, f, r, at, s, c, 0.16, 0.12 + hop, 0.36, 0.0 + hop, 0.58, 0.36 + hop, 0.42, 0.44 + hop);
		pane(out, f, r, at, s, c, 0.44, 0.3 + hop, 0.76, 0.2 + hop, 0.78, 0.3 + hop, 0.48, 0.46 + hop);
		pane(out, f, r, at, s, c, 0.2, 0.2 + hop, 0.44, 0.46 + hop, 0.36, 0.52 + hop, 0.1, 0.26 + hop);
		pane(out, f, r, at, s, c, -0.38, 0.17 + hop, -0.36, 0.04 + hop, -0.78, -0.08 + hop + 0.04 * Math.cos(gait), -0.72, 0.1 + hop);
		for (int i = 0; i < 4; i++) {
			double x = i < 2 ? 0.26 - i * 0.08 : -0.3 - (i - 2) * 0.06, q = Math.sin(gait + (i < 2 ? 0 : 2.4) + i % 2 * 0.7) * 0.34;
			pane(out, f, r, at, s, c, x - 0.05, -0.04 + hop, x + 0.05, -0.04 + hop, x + q + 0.03, -0.28 + hop, x + q - 0.04, -0.28 + hop);
			double bend = q - 0.1 - 0.12 * Math.cos(gait + i);
			pane(out, f, r, at, s, c, x + q - 0.04, -0.26 + hop, x + q + 0.03, -0.26 + hop, x + bend + 0.03, -0.48 + hop, x + bend - 0.03, -0.48 + hop);
		}
	}

	/** 輪。right と up の面に描く。 */
	static void hoop(Out out, boolean glow, Frame f, double radius, double width, int color, int n) {
		for (int i = 0; i < n; i++) {
			double a = TAU * i / n, b = TAU * (i + 1) / n, r0 = radius - width, r1 = radius + width;
			V p = f.put(Math.cos(a) * r0, Math.sin(a) * r0, 0), q = f.put(Math.cos(a) * r1, Math.sin(a) * r1, 0),
				u = f.put(Math.cos(b) * r1, Math.sin(b) * r1, 0), v = f.put(Math.cos(b) * r0, Math.sin(b) * r0, 0);
			if (glow) out.glow(p, q, u, v, color, color, color, color);
			else out.veil(p, q, u, v, color, color, color, color);
		}
	}

	// ===== 火の粉 =====

	/** 火打ち石の炎。根元の青白い火から、赤い舌がいくつも巻き上がる。 */
	static void flame(Out out, V from, V to, double t, double on) {
		V dir = to.sub(from);
		double length = dir.len();
		if (length < 0.05 || on <= 0) return;
		Frame f = Frame.facing(from, dir, 0, 1);
		int tongues = 11, seg = 9;
		for (int i = 0; i < tongues; i++) {
			double beat = t * (2.1 + 0.8 * hash(i)) + hash(i + 20), life = beat % 1;
			int turn = (int) Math.floor(beat);
			double a = TAU * (i / (double) tongues) + hash(turn * 13 + i) * 2.2, spread = 0.5 + 0.5 * hash(turn + i * 7);
			double reach = length * (0.62 + 0.42 * hash(turn * 3 + i)) * Math.min(1, 0.45 + life * 1.1) * (0.4 + 0.6 * on), start = Math.max(0, life - 0.62) / 0.38 * reach * 0.7;
			V[] p = new V[seg + 1];
			double[] wide = new double[seg + 1], thin = new double[seg + 1];
			int[] red = new int[seg + 1], hot = new int[seg + 1];
			for (int s = 0; s <= seg; s++) {
				double k = s / (double) seg, d = start + (reach - start) * k, r = 0.02 + 0.2 * d * spread;
				double curl = a + d * 0.5 * (i % 2 == 0 ? 1 : -1) + Math.sin(d * 1.7 - t * 15 + i) * 0.35;
				p[s] = f.put(Math.cos(curl) * r, Math.sin(curl) * r + 0.012 * d * d, d);
				double belly = Math.sin(Math.PI * Math.pow(0.06 + 0.94 * k, 0.75));
				wide[s] = (0.09 + 0.11 * d) * Math.max(0.02, belly) * (1 + 0.25 * Math.sin(d * 5 - t * 31 + i));
				thin[s] = wide[s] * 0.5 * (1 - k * 0.7);
				double fade = (1 - 0.6 * life) * on, heat = d / length;
				red[s] = alpha(blend(0xFF9A28, 0xD02A10, heat * 1.2), 0.62 * fade * (1 - 0.75 * k));
				hot[s] = alpha(blend(0xFFF6C8, 0xFFB030, heat * 1.6), 0.8 * fade * (1 - k));
			}
			mist(out, p, wide, red, 1.15);
			strip(out, true, p, wide, red);
			strip(out, true, p, thin, hot);
		}
		// 火打ち石の火花
		for (int i = 0; i < 16; i++) {
			double life = (t * (2.6 + hash(i)) + hash(i + 3)) % 1, a = hash(i + (int) (t * 3) * 5) * TAU, d = length * (0.25 + 0.95 * life) * (0.7 + 0.5 * hash(i + 8));
			V at = f.put(Math.cos(a) * d * 0.2, Math.sin(a) * d * 0.2 + 0.25 * life * life, d), back = f.put(Math.cos(a) * d * 0.17, Math.sin(a) * d * 0.17 + 0.2 * life * life, d - 0.16);
			V s = side(back, at);
			ribbon(out, true, back, at, s, s, 0.004, 0.016, alpha(0xFF8020, 0), alpha(0xFFE090, (1 - life) * on));
		}
		double spark = 0.7 + 0.3 * Math.sin(t * 60);
		bloom(out, from.add(dir.unit().mul(0.06)), 0.15 * spark * on, alpha(0xFFFFFF, 0.9 * on));
		bloom(out, from.add(dir.unit().mul(0.1)), 0.3 * on, alpha(0x70A8FF, 0.35 * on));
	}

	/** 体に残る火。left は 0〜1 の残り。 */
	static void burning(Out out, V feet, double width, double height, double t, double left, int seed) {
		int n = height > 3 ? 14 : 8;
		for (int i = 0; i < n; i++) {
			double beat = t * (1.7 + 0.7 * hash(i + seed)) + hash(i * 3 + seed), life = beat % 1;
			double a = TAU * i / n + Math.floor(beat) * 0.9, r = width * (0.6 + 0.14 * hash(i)), base = height * (0.05 + 0.75 * hash(i * 5 + (int) Math.floor(beat)));
			double tall = Math.min(1.5, height * 0.5) * (0.6 + 0.6 * hash(i + 31)) * Math.sin(Math.PI * Math.min(1, 0.15 + life)) * (0.4 + 0.6 * left);
			V[] p = new V[6];
			double[] wide = new double[6], thin = new double[6];
			int[] red = new int[6], hot = new int[6];
			for (int s = 0; s < 6; s++) {
				double k = s / 5.0, sway = Math.sin(t * 11 + i * 2 - k * 3) * 0.09 * k;
				p[s] = feet.add(Math.cos(a) * (r + sway), base + tall * k + life * 0.35, Math.sin(a) * (r + sway));
				wide[s] = tall * 0.36 * Math.sin(Math.PI * Math.pow(0.12 + 0.88 * k, 0.6)) + 0.004;
				thin[s] = wide[s] * 0.45 * (1 - k);
				red[s] = alpha(blend(0xFFA030, 0xD03010, k), 0.7 * (1 - 0.7 * k));
				hot[s] = alpha(0xFFF0B0, 0.75 * (1 - k));
			}
			mist(out, p, wide, red, 1.15);
			strip(out, true, p, wide, red);
			strip(out, true, p, thin, hot);
		}
	}

	/** 濡れて垂れるしずくと、足元の水たまり。 */
	static void dripping(Out out, V feet, double width, double height, double t, double left, int seed) {
		int n = height > 3 ? 16 : 9;
		for (int i = 0; i < n; i++) {
			double life = (t * 1.5 + hash(i + seed)) % 1, a = hash(i * 7 + seed) * TAU, r = width * 0.66;
			double top = height * (0.35 + 0.6 * hash(i + 2)), y = Math.max(0.03, top - life * life * top * 1.1);
			V at = feet.add(Math.cos(a) * r, y, Math.sin(a) * r), tail = at.add(0, 0.1 + 0.16 * life, 0);
			V s = side(tail, at);
			ribbon(out, false, tail, at, s, s, 0.004, 0.028, alpha(0xCFF0FF, 0.2 * left), alpha(0x8FD4FF, 0.9 * left));
		}
		for (int i = 0; i < 14; i++) {
			double a = TAU * i / 14, b = TAU * (i + 1) / 14, ra = width * (0.8 + 0.18 * Math.sin(i * 2.1 + seed)), rb = width * (0.8 + 0.18 * Math.sin((i + 1) % 14 * 2.1 + seed));
			V c = feet.add(0, 0.02, 0);
			int in = alpha(0x58A8E0, 0.5 * left), rim = alpha(0xD8F4FF, 0.55 * left);
			out.veil(c, c.add(Math.cos(a) * ra, 0, Math.sin(a) * ra), c.add(Math.cos(b) * rb, 0, Math.sin(b) * rb), c, in, rim, rim, in);
		}
	}

	// ===== 喧嘩独楽 =====

	/** 独楽の輪切り {高さ, 半径}。色は次の輪までの帯。 */
	private static final double[][] TOP = {{0, 0.02}, {0.1, 0.05}, {0.16, 0.13}, {0.3, 0.3}, {0.36, 0.34}, {0.44, 0.34}, {0.49, 0.29}, {0.55, 0.2}, {0.57, 0.05}, {0.72, 0.045}, {0.78, 0.07}, {0.82, 0.0}};
	private static final int[] TOP_COLOR = {0x6A6E78, 0x6A6E78, 0xB03A2A, 0x2E8C86, 0xD8A840, 0xC24432, 0xE8D9B4, 0x2E8C86, 0xB98A52, 0xB98A52, 0xD8A840};

	/** 回る独楽。spin は回った角度、lean は軸の傾き（みそすり）。size 1 で幅 0.7。 */
	static void top(Out out, V foot, double spin, double lean, double size, double t) {
		double w = t * 5.5;
		V up = new V(Math.sin(lean) * Math.cos(w), Math.cos(lean), Math.sin(lean) * Math.sin(w));
		V right = up.cross(new V(0, 0, 1)).unit(), front = right.cross(up);
		Frame f = new Frame(foot, right, up, front, size);
		int n = 12;
		for (int i = 0; i + 1 < TOP.length; i++) for (int j = 0; j < n; j++) {
			double a = spin + TAU * j / n, b = spin + TAU * (j + 1) / n;
			// 面ごとに色を違えて、回っているのが見えるように
			int c = TOP_COLOR[i];
			if (i >= 2 && i <= 7) c = j % 4 == 0 ? blend(c, 0xFFF3D0, 0.5) & 0xFFFFFF : j % 2 == 0 ? c : blend(c, 0x000000, 0.18) & 0xFFFFFF;
			double y0 = TOP[i][0], r0 = TOP[i][1], y1 = TOP[i + 1][0], r1 = TOP[i + 1][1];
			out.solid(f.put(Math.cos(a) * r0, y0, Math.sin(a) * r0), f.put(Math.cos(a) * r1, y1, Math.sin(a) * r1),
				f.put(Math.cos(b) * r1, y1, Math.sin(b) * r1), f.put(Math.cos(b) * r0, y0, Math.sin(b) * r0), 0xFF000000 | c);
		}
		// 縁から後ろへ引く光の弧
		for (int j = 0; j < 3; j++) for (int s = 0; s < 7; s++) {
			double a = spin * 0.6 + TAU * j / 3 - s * 0.2, b = a - 0.2, y = 0.4;
			int ca = alpha(0xFFD070, 0.75 * (1 - s / 7.0)), cb = alpha(0xFFD070, 0.75 * (1 - (s + 1) / 7.0));
			out.glow(f.put(Math.cos(a) * 0.36, y, Math.sin(a) * 0.36), f.put(Math.cos(a) * 0.5, y + 0.02, Math.sin(a) * 0.5),
				f.put(Math.cos(b) * 0.5, y + 0.02, Math.sin(b) * 0.5), f.put(Math.cos(b) * 0.36, y, Math.sin(b) * 0.36), ca, 0, 0, cb);
		}
		// 床をこする火花
		for (int i = 0; i < 5; i++) {
			double life = (t * 4 + hash(i)) % 1, a = -spin * 0.3 + TAU * i / 5 + Math.floor(t * 4 + hash(i)) * 2;
			V p = foot.add(Math.cos(a) * 0.4 * life * size, 0.22 * Math.sin(Math.PI * life) * size, Math.sin(a) * 0.4 * life * size), q = foot.mix(p, 0.6);
			V s = side(q, p);
			ribbon(out, true, q, p, s, s, 0.003, 0.012, alpha(0xFF9030, 0), alpha(0xFFE090, 1 - life));
		}
	}

	/** 通った跡。古い順。 */
	static void trail(Out out, V[] p, double width, int color, double strength) {
		if (p.length < 2) return;
		double[] w = new double[p.length];
		int[] c = new int[p.length];
		for (int i = 0; i < p.length; i++) {
			double k = i / (p.length - 1.0);
			w[i] = width * k * (1.4 - 0.7 * k);
			c[i] = alpha(color, strength * k * k * (k > 0.85 ? 0.8 : 1));
		}
		mist(out, p, w, c, 0.8);
		strip(out, true, p, w, c);
	}

	// ===== 折り鶴 =====

	private static final int PAPER = 0xFFF6F0E2, PAPER_SHADE = 0xFFDCD2C0, PAPER_RED = 0xFFD8402E, PAPER_BLUE = 0xFF3A5A9C;

	/** 折り紙の鶴。front へ飛ぶ。flap は羽ばたきの角度（ラジアン）。 */
	static void crane(Out out, Frame f, double flap) {
		V nose = f.put(0, 0.02, 0.3), rear = f.put(0, 0.02, -0.3), back = f.put(0, 0.16, 0), keel = f.put(0, -0.2, -0.02);
		for (int s = -1; s <= 1; s += 2) {
			V hip = f.put(s * 0.09, 0.03, 0);
			// 胴は菱形の折り
			out.solid(nose, back, hip, hip, PAPER);
			out.solid(rear, back, hip, hip, PAPER_SHADE);
			out.solid(nose, keel, hip, hip, PAPER_SHADE);
			out.solid(rear, keel, hip, hip, PAPER);
			// 首と尾
			V neckTop = f.put(0, 0.42, 0.52), neckSide = f.put(s * 0.035, 0.12, 0.27);
			out.solid(f.put(0, 0.04, 0.32), neckTop, neckSide, neckSide, s > 0 ? PAPER : PAPER_SHADE);
			out.solid(f.put(0, 0.2, 0.16), neckTop, neckSide, neckSide, PAPER);
			V tail = f.put(0, 0.34, -0.62), tailSide = f.put(s * 0.035, 0.1, -0.27);
			out.solid(f.put(0, 0.03, -0.32), tail, tailSide, tailSide, s > 0 ? PAPER : PAPER_SHADE);
			out.solid(f.put(0, 0.18, -0.16), tail, tailSide, tailSide, PAPER);
			// 赤い頭
			V beak = f.put(0, 0.32, 0.74);
			out.solid(neckTop, beak, f.put(s * 0.03, 0.36, 0.53), f.put(s * 0.03, 0.36, 0.53), PAPER_RED);
			// 羽根。途中で折れて、先は遅れてしなる
			double a = flap, b = flap * 0.35 - 0.25;
			double x1 = 0.36, y1 = 0.05;
			double ex = x1 * Math.cos(a), ey = y1 + x1 * Math.sin(a), tx = ex + 0.42 * Math.cos(b), ty = ey + 0.42 * Math.sin(b);
			V r0 = f.put(s * 0.04, 0.06, 0.24), r1 = f.put(s * 0.04, 0.06, -0.24), m0 = f.put(s * ex, ey, 0.17), m1 = f.put(s * ex, ey, -0.2), tip = f.put(s * tx, ty, -0.12);
			out.solid(r0, m0, m1, r1, PAPER);
			out.solid(m0, tip, m1, m1, PAPER_SHADE);
			// 羽根先の藍と、折り目の金
			V q0 = m0.mix(tip, 0.55), q1 = m1.mix(tip, 0.55);
			V lift = f.up().mul(0.006 * f.size());
			out.solid(q0.add(lift), tip.add(lift), q1.add(lift), q1.add(lift), PAPER_BLUE);
			out.solid(q0.sub(lift), tip.sub(lift), q1.sub(lift), q1.sub(lift), PAPER_BLUE);
			out.glow(r0.add(lift), m0.add(lift), m0.mix(m1, 0.07).add(lift), r0.mix(r1, 0.07).add(lift), alpha(0xFFE2A0, 0.7), alpha(0xFFE2A0, 0.7), alpha(0xFFE2A0, 0.2), alpha(0xFFE2A0, 0.2));
		}
	}

	// ===== 一番星 =====

	/** けん玉の玉。level は強まり。 */
	static void ball(Out out, V at, double size, double spin, int level, double t) {
		V right = new V(Math.cos(spin), 0, Math.sin(spin)), front = new V(-Math.sin(spin), 0, Math.cos(spin));
		double tilt = spin * 0.7;
		V up = V.UP.mul(Math.cos(tilt)).add(front.mul(Math.sin(tilt))), f2 = right.cross(up);
		Frame f = new Frame(at, right, up, f2, size);
		int lat = 7, lon = 12;
		for (int i = 0; i < lat; i++) for (int j = 0; j < lon; j++) {
			double a = Math.PI * i / lat - Math.PI / 2, b = Math.PI * (i + 1) / lat - Math.PI / 2, u = TAU * j / lon, v = TAU * (j + 1) / lon;
			int c = i == 0 ? 0xFF3A2418 : i == 3 ? 0xFFE6B040 : i == 6 ? 0xFFE6B040 : 0xFFC8362A;
			out.solid(f.put(Math.cos(a) * Math.cos(u), Math.sin(a), Math.cos(a) * Math.sin(u)), f.put(Math.cos(b) * Math.cos(u), Math.sin(b), Math.cos(b) * Math.sin(u)),
				f.put(Math.cos(b) * Math.cos(v), Math.sin(b), Math.cos(b) * Math.sin(v)), f.put(Math.cos(a) * Math.cos(v), Math.sin(a), Math.cos(a) * Math.sin(v)), c);
		}
		if (level <= 0) return;
		double glow = level >= 3 ? 1 : 0.35 * level;
		bloom(out, at, size * (2.0 + 0.5 * level), alpha(0xFFB840, 0.35 * glow));
		star(out, at, size * (1.7 + 0.6 * level + 0.2 * Math.sin(t * 20)), t * 2, alpha(0xFFF2B8, 0.55 + 0.4 * glow), 0.24);
		// 受けた数だけ小さな星が回る
		for (int i = 0; i < level; i++) {
			double a = t * 9 + TAU * i / level;
			star(out, at.add(Math.cos(a) * size * 2.6, Math.sin(a * 0.7) * size * 0.9, Math.sin(a) * size * 2.6), size * 0.75, -t * 4, alpha(0xFFD860, 0.95), 0.36);
		}
	}

	/** カメラを向いた五つの角の星。 */
	static void star(Out out, V at, double r, double turn, int color, double waist) {
		V side = at.cross(V.UP), right = side.len() < 1.0e-6 ? new V(1, 0, 0) : side.unit(), up = right.cross(at).unit();
		Frame f = new Frame(at, right, up, V.UP, r);
		int edge = color & 0xFFFFFF | (color >>> 25) << 24;
		for (int i = 0; i < 5; i++) {
			double a = turn + TAU * i / 5, b = a - TAU / 10, c = a + TAU / 10;
			out.glow(at, f.put(Math.cos(b) * waist, Math.sin(b) * waist, 0), f.put(Math.cos(a), Math.sin(a), 0), f.put(Math.cos(c) * waist, Math.sin(c) * waist, 0), color, color, edge, color);
		}
	}

	/** たるむ糸。wave は揺れの大きさ。 */
	static void thread(Out out, V a, V b, double sag, double wave, double t, double width, int color, int shine) {
		int n = Math.max(8, Math.min(24, (int) (b.sub(a).len() * 2.5)));
		V[] p = new V[n + 1];
		double[] w = new double[n + 1], h = new double[n + 1];
		int[] c = new int[n + 1], g = new int[n + 1];
		V s = b.sub(a).cross(V.UP);
		s = s.len() < 1.0e-6 ? new V(1, 0, 0) : s.unit();
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n, arch = 4 * k * (1 - k), hum = Math.sin(Math.PI * 3 * k) * Math.sin(t * 55) * wave;
			p[i] = a.mix(b, k).add(0, -sag * arch + hum, 0).add(s.mul(hum * 0.7));
			// 遠くでも消えない太さ
			w[i] = Math.max(width, p[i].len() * 0.0011);
			h[i] = w[i] * 0.45;
			c[i] = color;
			g[i] = alpha(shine, (shine >>> 24) / 255.0 * (0.35 + 0.65 * Math.pow(Math.max(0, Math.sin(k * 14 - t * 5)), 6)));
		}
		strip(out, false, p, w, c);
		strip(out, true, p, h, g);
	}

	// ===== 蜘蛛手 =====

	/** 2体の間の糸。2本をより合わせ、露の玉が光る。hum は 0〜1 の震え、beads は伝わる光の位置（0〜1、無ければ負）。 */
	static void web(Out out, V a, V b, double t, double left, double hum, double bead) {
		double sag = 0.22 * clamp(1.4 - hum);
		int c = alpha(0xF4F0FF, 0.9 * left), shine = alpha(0xD8C0FF, 0.9 * left);
		thread(out, a, b, sag, 0.1 * hum, t, 0.028, c, shine);
		thread(out, a.add(0, 0.12, 0), b.add(0, 0.1, 0), sag * 1.5, 0.08 * hum, t + 0.4, 0.016, c, shine);
		int n = Math.max(3, (int) (b.sub(a).len() / 0.9));
		for (int i = 1; i < n; i++) {
			double k = i / (double) n, arch = 4 * k * (1 - k);
			V p = a.mix(b, k).add(0, -sag * arch - 0.01, 0);
			// 2本を結ぶ短い横糸
			V q = a.mix(b, k + 0.02).add(0, 0.11 - sag * 1.5 * arch, 0), s = side(p, q);
			ribbon(out, false, p, q, s, s, 0.012, 0.012, c, c);
			bloom(out, p, 0.06 + 0.02 * Math.sin(t * 6 + i), alpha(0xE8DCFF, 0.85 * left));
		}
		if (bead < 0 || bead > 1) return;
		for (int i = 0; i < 6; i++) {
			double k = bead - i * 0.035;
			if (k < 0) break;
			V p = a.mix(b, k).add(0, -sag * 4 * k * (1 - k), 0);
			bloom(out, p, 0.17 - i * 0.024, alpha(i == 0 ? 0xFFFFFF : 0xB070FF, 0.95 - i * 0.14));
		}
	}

	/** 体に巻いた糸。2本の斜めの輪と、背で結んだ目。 */
	static void bound(Out out, V feet, double width, double height, double t, double left) {
		for (int i = 0; i < 3; i++) {
			double y = height * (0.36 + 0.17 * i), lean = (i % 2 == 0 ? 0.13 : -0.13) * Math.min(1.4, height / 1.5), r = width * 0.7;
			int n = 14;
			for (int j = 0; j < n; j++) {
				double a = TAU * j / n, b = TAU * (j + 1) / n;
				V p = feet.add(Math.cos(a) * r, y + lean * Math.cos(a), Math.sin(a) * r), q = feet.add(Math.cos(b) * r, y + lean * Math.cos(b), Math.sin(b) * r), h = V.UP.mul(0.024 + 0.006 * height);
				int c = alpha(0xF4F0FF, 0.92 * left);
				out.veil(p.sub(h), q.sub(h), q.add(h), p.add(h), c, c, c, c);
				int g = alpha(0xC8A0FF, 0.6 * left * Math.pow(Math.max(0, Math.sin(a + t * 3 + i)), 4));
				out.glow(p.sub(h), q.sub(h), q.add(h), p.add(h), g, g, g, g);
			}
		}
	}

	// ===== 福は内 =====

	/** 貼り付いた煎り豆。normal は貼った面の外向き。 */
	static void bean(Out out, V at, V normal, double turn, double t, boolean urgent) {
		Frame f = Frame.facing(at, normal, turn, 0.12);
		int n = 7;
		for (int i = 0; i < 4; i++) for (int j = 0; j < n; j++) {
			double a = Math.PI * i / 4 - Math.PI / 2, b = Math.PI * (i + 1) / 4 - Math.PI / 2, u = TAU * j / n, v = TAU * (j + 1) / n;
			int c = i == 3 ? 0xFFF4DC98 : j == 1 && i == 2 ? 0xFF6A3E22 : i == 2 ? 0xFFE8C06A : 0xFFC8944A;
			out.solid(f.put(Math.cos(a) * Math.cos(u) * 1.25, Math.cos(a) * Math.sin(u) * 0.95, Math.sin(a) * 0.8), f.put(Math.cos(b) * Math.cos(u) * 1.25, Math.cos(b) * Math.sin(u) * 0.95, Math.sin(b) * 0.8),
				f.put(Math.cos(b) * Math.cos(v) * 1.25, Math.cos(b) * Math.sin(v) * 0.95, Math.sin(b) * 0.8), f.put(Math.cos(a) * Math.cos(v) * 1.25, Math.cos(a) * Math.sin(v) * 0.95, Math.sin(a) * 0.8), c);
		}
		double beat = Math.pow(Math.max(0, Math.sin(t * (urgent ? 16 : 6) + turn)), 3);
		bloom(out, at.add(normal.mul(0.05)), 0.06 + 0.12 * beat, alpha(0xFFD050, 0.25 + 0.5 * beat));
	}

	/** 豆のはぜる花。k は 0〜1 の進み。 */
	static void burst(Out out, V at, double k, int seed) {
		if (k < 0 || k >= 1) return;
		double open = 1 - Math.pow(1 - k, 3), fade = 1 - k * k;
		star(out, at, 0.25 + 0.75 * open, seed * 0.7, alpha(0xFFF0B0, 0.95 * fade), 0.3 * (1 - k));
		bloom(out, at, 0.42 * (1 - k), alpha(0xFFFFFF, fade));
		for (int i = 0; i < 8; i++) {
			double a = TAU * i / 8 + hash(seed + i), b = hash(seed * 3 + i) * Math.PI - Math.PI / 2, r = 0.95 * open * (0.7 + 0.5 * hash(seed + i * 5));
			V p = at.add(Math.cos(a) * Math.cos(b) * r, Math.sin(b) * r - 0.5 * k * k, Math.sin(a) * Math.cos(b) * r);
			// はじけた豆の白い花びら
			V u = new V(Math.cos(a * 3 + k * 9), Math.sin(k * 11 + i), Math.sin(a * 2)).unit().mul(0.075), v = u.cross(V.UP).unit().mul(0.055);
			out.veil(p.add(u), p.add(v), p.sub(u), p.sub(v), alpha(0xFFF6DC, fade), alpha(0xF0C870, fade), alpha(0xFFF6DC, fade), alpha(0xF0C870, fade));
			V q = at.mix(p, 0.55), s = side(q, p);
			ribbon(out, true, q, p, s, s, 0.004, 0.02, alpha(0xFFB040, 0), alpha(0xFFD880, 0.8 * fade));
		}
	}
}
