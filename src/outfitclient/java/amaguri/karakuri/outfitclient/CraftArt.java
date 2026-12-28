package amaguri.karakuri.outfitclient;

import static amaguri.karakuri.outfitclient.CraftMesh.apply;
import static amaguri.karakuri.outfitclient.CraftMesh.look;
import static amaguri.karakuri.outfitclient.CraftMesh.move;
import static amaguri.karakuri.outfitclient.CraftMesh.mul;
import static amaguri.karakuri.outfitclient.CraftMesh.rx;
import static amaguri.karakuri.outfitclient.CraftMesh.ry;
import static amaguri.karakuri.outfitclient.CraftMesh.rz;
import static amaguri.karakuri.outfitclient.CraftMesh.scale;

import amaguri.karakuri.outfit.CraftMath;
import amaguri.karakuri.outfit.CraftPayload;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 飴細工師・凧師・獅子舞の道具の絵（MC非依存）。座標は世界のまま。 */
final class CraftArt {
	/** 描く先。glass は透ける面、glow は光る面（色は頂点ごとの ARGB）。どちらも表裏から見える。 */
	interface Pen {
		void solid(int color, double[] v);

		void glass(int color, double[] v);

		void glow(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd);
	}

	/** 描く時の人・人形。yaw は向き（度）、pitch は上下。 */
	record Body(double x, double y, double z, double yaw, double pitch, double wide, double tall) {}

	/** 1つの見た目の今。 */
	static final class Prop {
		int id, kind, ticks;
		double t, size;
		double[][] points = {};
		/** いなければ null。 */
		Body owner, target;
		/** 使った人・相手の実体の番号。 */
		int ownerId = -1, targetId = -1;
		Map<Long, CraftMath.Cell> cells;
		/** 飴に触れている人形、印の付いた人形。 */
		List<Body> near = List.of();
		/** 相手の通った跡（新しい順）。 */
		List<double[]> trail = List.of();
		/** 獅子の噛みつき {経過, x, y, z}。 */
		List<double[]> bites = List.of();
	}

	static final int AMBER = 0xF2A53A, HONEY = 0xFFD27A, CREAM = 0xFFF1D2, ROSE = 0xD8505A, PAPER = 0xF2F0E0, TEAL = 0x3E7C8C, NAVY = 0x23404E, RED = 0xD8392B,
		GREEN = 0x2F6B45, GOLD = 0xE8B84A, WHITE = 0xFFF6E4, BAMBOO = 0xC9A25C, IRON = 0x34302E, INK = 0x1E1A1C;

	final Pen pen;
	private Prop p;
	private double t;

	CraftArt(Pen pen) {
		this.pen = pen;
	}

	void draw(Prop prop) {
		p = prop;
		t = prop.t;
		switch (prop.kind) {
			case CraftPayload.POOL -> pool();
			case CraftPayload.BIRD -> bird();
			case CraftPayload.COAT -> coat();
			case CraftPayload.BRIDGE -> bridge();
			case CraftPayload.POT -> pot();
			case CraftPayload.RIDE -> ride();
			case CraftPayload.EYE -> eye();
			case CraftPayload.FIGHT -> fight();
			case CraftPayload.STORM -> storm();
			case CraftPayload.DIVE -> dive();
			case CraftPayload.BITE -> bite();
			case CraftPayload.SHAKE -> shake();
			case CraftPayload.COUNTER -> counter();
			case CraftPayload.ROAR -> roar();
			case CraftPayload.COWER -> cower();
			case CraftPayload.TWIN -> twin();
			case CraftPayload.WHIRL -> whirl();
			case CraftPayload.STAGGER -> stagger();
			case CraftPayload.SHATTER -> shatter();
			default -> {
				if (!new FireArt(this).draw(prop)) new WoodArt(this).draw(prop);
			}
		}
	}

	// ===== 道具箱 =====

	static int argb(int rgb, double a) {
		return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb & 0xFFFFFF;
	}

	static int blend(int a, int b, double k) {
		k = Math.max(0, Math.min(1, k));
		int out = 0;
		for (int s = 0; s <= 16; s += 8) out |= (int) ((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s;
		return out;
	}

	static double clamp(double v) {
		return Math.max(0, Math.min(1, v));
	}

	static double ease(double v) {
		v = clamp(v);
		return v * v * (3 - 2 * v);
	}

	/** 決まった乱数（0〜1）。 */
	static double rnd(int seed, int i) {
		double v = Math.sin(seed * 12.9898 + i * 78.233) * 43758.5453;
		return v - Math.floor(v);
	}

	void put(CraftMesh mesh, double[]... m) {
		double[] a = mul(m);
		for (CraftMesh.Quad q : mesh.quads) pen.solid(q.color(), turned(a, q.v()));
	}

	void glass(CraftMesh mesh, double alpha, double[]... m) {
		double[] a = mul(m);
		for (CraftMesh.Quad q : mesh.quads) pen.glass(argb(q.color(), alpha * (q.color() >>> 24) / 255.0), turned(a, q.v()));
	}

	private static double[] turned(double[] m, double[] s) {
		double[] v = new double[12];
		for (int i = 0; i < 12; i += 3) System.arraycopy(apply(m, s[i], s[i + 1], s[i + 2]), 0, v, i, 3);
		return v;
	}

	static double[] v(double... v) {
		return v;
	}

	static double[] flat(double[]... p) {
		double[] v = new double[12];
		for (int i = 0; i < 4; i++) System.arraycopy(p[i], 0, v, i * 3, 3);
		return v;
	}

	/** 細い光の筋（十字に組んだ2枚）。 */
	void beam(double[] a, double[] b, double w, int ca, int cb) {
		double[] f = look(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
		for (int i = 0; i < 2; i++) {
			double[] s = i == 0 ? apply(f, w, 0, 0) : apply(f, 0, w, 0);
			pen.glow(v(a[0] + s[0], a[1] + s[1], a[2] + s[2]), v(b[0] + s[0], b[1] + s[1], b[2] + s[2]), v(b[0] - s[0], b[1] - s[1], b[2] - s[2]), v(a[0] - s[0], a[1] - s[1], a[2] - s[2]), ca, cb, cb, ca);
		}
	}

	/** たるんだ糸。 */
	void string(double[] a, double[] b, double sag, double w, int color) {
		double[] o = a;
		for (int i = 1; i <= 8; i++) {
			double k = i / 8.0;
			double[] n = {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k - sag * 4 * k * (1 - k), a[2] + (b[2] - a[2]) * k};
			double[] f = look(n[0] - o[0], n[1] - o[1], n[2] - o[2]);
			for (int j = 0; j < 2; j++) {
				double[] s = j == 0 ? apply(f, w, 0, 0) : apply(f, 0, w, 0);
				pen.solid(0xFF000000 | color, flat(v(o[0] + s[0], o[1] + s[1], o[2] + s[2]), v(n[0] + s[0], n[1] + s[1], n[2] + s[2]), v(n[0] - s[0], n[1] - s[1], n[2] - s[2]), v(o[0] - s[0], o[1] - s[1], o[2] - s[2])));
			}
			o = n;
		}
	}

	void ring(double x, double y, double z, double r0, double r1, int inner, int outer) {
		int n = (int) Math.max(20, Math.min(64, r1 * 6));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			pen.glow(v(x + Math.cos(a) * r0, y, z + Math.sin(a) * r0), v(x + Math.cos(b) * r0, y, z + Math.sin(b) * r0), v(x + Math.cos(b) * r1, y, z + Math.sin(b) * r1), v(x + Math.cos(a) * r1, y, z + Math.sin(a) * r1), inner, inner, outer, outer);
		}
	}

	void fence(double x, double y0, double y1, double z, double r0, double r1, int low, int high) {
		int n = (int) Math.max(20, Math.min(64, r1 * 6));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			pen.glow(v(x + Math.cos(a) * r0, y0, z + Math.sin(a) * r0), v(x + Math.cos(b) * r0, y0, z + Math.sin(b) * r0), v(x + Math.cos(b) * r1, y1, z + Math.sin(b) * r1), v(x + Math.cos(a) * r1, y1, z + Math.sin(a) * r1), low, low, high, high);
		}
	}

	void star(double[] c, double r, int rgb, double a) {
		for (int i = 0; i < 3; i++) {
			double[] d = i == 0 ? v(r, 0, 0) : i == 1 ? v(0, r, 0) : v(0, 0, r), e = i == 0 ? v(0, r * 0.22, r * 0.22) : i == 1 ? v(r * 0.22, 0, r * 0.22) : v(r * 0.22, r * 0.22, 0);
			pen.glow(v(c[0] + d[0], c[1] + d[1], c[2] + d[2]), v(c[0] + e[0], c[1] + e[1], c[2] + e[2]), v(c[0] - d[0], c[1] - d[1], c[2] - d[2]), v(c[0] - e[0], c[1] - e[1], c[2] - e[2]), argb(rgb, 0), argb(rgb, a), argb(rgb, 0), argb(rgb, a));
		}
	}

	// ===== 飴細工師 =====

	/** 渦を巻いた飴の縞。 */
	private static int stripe(double x, double z, double turn) {
		double r = Math.hypot(x, z), k = (Math.atan2(z, x) / (Math.PI * 2) * 5 + r * 0.55 - turn) % 1;
		if (k < 0) k++;
		return k < 0.16 ? CREAM : k < 0.34 ? ROSE : k < 0.42 ? CREAM : k < 0.72 ? AMBER : 0xE8902C;
	}

	private double wave(CraftMath.Cell c, double x, double z, double front, boolean sea) {
		double far = Math.hypot(x - p.points[0][0], z - p.points[0][2]), lip = front - far;
		// 広がる縁は丸く盛り上がる
		double crest = lip < 0 ? 0 : (sea ? 0.42 : 0.2) * Math.exp(-lip * (sea ? 0.8 : 1.6)) * clamp(1.4 - (front - p.size) * 0.12);
		double calm = hard();
		return c.y() + 0.07 + clamp(lip * 2) * (0.05 + (0.035 * Math.sin(x * 1.7 + t * 0.12) + 0.035 * Math.sin(z * 1.4 - t * 0.1 + x)) * (1 - calm)) + crest;
	}

	/** 飴の面の1点。縁は丸く切りそろえる。 */
	private double[] skin(CraftMath.Cell e, double x, double z, double front, double rim, boolean sea) {
		double[] c = p.points[0];
		double dx = x - c[0], dz = z - c[2], far = Math.hypot(dx, dz);
		if (far > rim) {
			x = c[0] + dx * rim / far;
			z = c[2] + dz * rim / far;
		}
		return v(x, wave(e, x, z, front, sea), z);
	}

	/** 固まり具合（海の終わり）。 */
	private double hard() {
		return p.size > 6 ? clamp((t - p.ticks + 18) / 12) : 0;
	}

	private void pool() {
		boolean sea = p.size > 6;
		double[] c = p.points[0];
		double lag = sea ? 0 : CraftMath.GLOB_TICKS;
		if (t < lag) {
			// 放った飴の玉。糸を引いて飛ぶ
			double k = t / lag;
			double[] a = p.points[1], q = {a[0] + (c[0] - a[0]) * k, a[1] + (c[1] - a[1]) * k + 1.4 * 4 * k * (1 - k) * 0.5, a[2] + (c[2] - a[2]) * k};
			glass(GLOB, 0.95, move(q[0], q[1], q[2]), ry(t * 40), rx(t * 55), scale(0.36 + 0.05 * Math.sin(t * 2)));
			for (int i = 0; i < 3; i++) string(v(a[0], a[1], a[2]), v(q[0], q[1] + i * 0.08 - 0.08, q[2]), 0.25 + 0.2 * i, 0.018, i == 1 ? CREAM : AMBER);
			return;
		}
		if (p.cells == null) return;
		double front = 0.8 + (t - lag) * (sea ? 0.55 : 0.35), fade = clamp((p.ticks - t) / (sea ? 3 : 12)), hard = hard();
		double turn = t * (sea ? 0.006 : 0.01) * (1 - hard);
		for (CraftMath.Cell e : p.cells.values()) {
			if (e.far() > front + 1) continue;
			int cut = sea ? 2 : 4;
			double rim = Math.min(front, p.size + 0.35), part = 1.0 / cut;
			for (int i = 0; i < cut; i++) for (int k = 0; k < cut; k++) {
				double x = e.x() + i * part, z = e.z() + k * part, half = part / 2;
				if (Math.hypot(x + half - c[0], z + half - c[2]) > rim + half) continue;
				int color = blend(stripe(x + half - c[0], z + half - c[2], turn), 0xFFE8B8, hard * 0.55);
				pen.glass(argb(color, (0.72 + 0.2 * hard) * fade), flat(skin(e, x, z, front, rim, sea), skin(e, x, z + part, front, rim, sea), skin(e, x + part, z + part, front, rim, sea), skin(e, x + part, z, front, rim, sea)));
			}
			// 飴の切れ目と段の下には、垂れた縁を付ける
			for (int s = 0; s < 4; s++) {
				int dx = s == 0 ? 1 : s == 1 ? -1 : 0, dz = s == 2 ? 1 : s == 3 ? -1 : 0;
				CraftMath.Cell n = p.cells.get(CraftMath.key(e.x() + dx, e.z() + dz));
				if (n != null && e.y() - n.y() < 0.1 || e.far() > Math.min(front, p.size) - 0.9) continue;
				double low = n == null ? e.y() : n.y(), x0 = e.x() + (dx > 0 ? 1 : 0), z0 = e.z() + (dz > 0 ? 1 : 0), x1 = dx != 0 ? x0 : x0 + 1, z1 = dz != 0 ? z0 : z0 + 1;
				pen.glass(argb(0xD87F22, 0.8 * fade), flat(v(x0, low, z0), v(x1, low, z1), v(x1, wave(e, x1, z1, front, sea), z1), v(x0, wave(e, x0, z0, front, sea), z0)));
			}
			// つやと泡
			int seed = e.x() * 31 + e.z() * 17;
			double beat = (t * 0.03 + rnd(seed, 1)) % 1, bx = e.x() + 0.2 + rnd(seed, 2) * 0.6, bz = e.z() + 0.2 + rnd(seed, 3) * 0.6;
			if (e.far() < front - 0.6 && rnd(seed, 4) < 0.3 && hard < 0.3) {
				double r = 0.16 * beat;
				if (beat < 0.85) glass(DOME, 0.8 * fade, move(bx, wave(e, bx, bz, front, sea) - 0.02, bz), scale(r, r * 0.9, r));
				else ring(bx, wave(e, bx, bz, front, sea) + 0.02, bz, r * 0.8, r * 1.3, argb(CREAM, 0.7 * fade), argb(CREAM, 0));
			}
			if (e.far() < front && rnd(seed, 5) < 0.35) {
				double gx = e.x() + rnd(seed, 6) * 0.6, gz = e.z() + 0.5, gy = wave(e, gx, gz, front, sea) + 0.015, g = 0.5 * fade * (0.6 + 0.4 * Math.sin(t * 0.08 + seed));
				pen.glow(v(gx, gy, gz - 0.05), v(gx + 0.5, gy, gz), v(gx + 0.42, gy, gz + 0.1), v(gx + 0.04, gy, gz + 0.04), argb(WHITE, 0), argb(WHITE, g), argb(WHITE, g), argb(WHITE, 0));
			}
			// 固まってひびが走る
			if (hard > 0.3 && rnd(seed, 7) < 0.8) {
				double y = e.y() + 0.16, a = rnd(seed, 8) * 6.28, l = 0.7 * hard;
				beam(v(e.x() + 0.5 - Math.cos(a) * l, y, e.z() + 0.5 - Math.sin(a) * l), v(e.x() + 0.5 + Math.cos(a) * l, y, e.z() + 0.5 + Math.sin(a) * l), 0.02, argb(WHITE, 0.3 * hard), argb(WHITE, 0.95 * hard));
			}
		}
		// 人形の足に絡む糸
		for (Body b : p.near) {
			CraftMath.Cell e = p.cells.get(CraftMath.key((int) Math.floor(b.x), (int) Math.floor(b.z)));
			if (e == null || e.far() > front || b.y > e.y() + 1.2) continue;
			for (int i = 0; i < 7; i++) {
				double a = i * 0.9 + 0.4, r = b.wide * 0.5 + 0.5 + 0.2 * (i % 3), h = 0.35 + 0.22 * (i % 3);
				double[] foot = {b.x + Math.cos(a) * r, e.y() + 0.1, b.z + Math.sin(a) * r}, leg = {b.x + Math.cos(a) * b.wide * 0.32, b.y + h, b.z + Math.sin(a) * b.wide * 0.32};
				CraftMesh m = new CraftMesh().rope(5, 0.07, 0.03, new double[][] {foot, v((foot[0] * 1.4 + leg[0] * 0.6) / 2, (foot[1] * 1.2 + leg[1] * 0.8) / 2 - 0.03, (foot[2] * 1.4 + leg[2] * 0.6) / 2), leg}, AMBER, HONEY);
				glass(m, 0.9 * fade, CraftMesh.ID);
			}
		}
	}

	private static final CraftMesh GLOB = new CraftMesh().ball(12, 0, 0, 0, 1, 0.92, 1, AMBER, AMBER, CREAM, ROSE);
	private static final CraftMesh DOME = new CraftMesh().lathe(10, 0, 0, 0, new double[][] {{0, 1}, {0.45, 0.88}, {0.8, 0.55}, {1, 0}}, HONEY, 0xFFE2A8);

	/** 小鳥の胴（羽は別）。割り箸の先で引っ張った飴の形。 */
	private static final CraftMesh BIRD = new CraftMesh()
		.at(rx(90)).lathe(10, 0, 0, 0, new double[][] {{-0.34, 0.03}, {-0.2, 0.12}, {0, 0.2}, {0.16, 0.18}, {0.26, 0.1}, {0.3, 0}}, ROSE, 0xE8707A, CREAM)
		.at().ball(10, 0, 0.17, 0.27, 0.14, 0.13, 0.14, ROSE, 0xE8707A)
		.at(move(0, 0.15, 0.39), rx(90)).lathe(6, 0, 0, 0, new double[][] {{0, 0.05}, {0.13, 0}}, HONEY)
		.at().box(INK, 0.1, 0.21, 0.34, 0.05, 0.05, 0.05).box(INK, -0.1, 0.21, 0.34, 0.05, 0.05, 0.05)
		.sheet(6, 3, (u, w) -> v((u - 0.5) * (0.12 + 0.55 * w), 0.05 + 0.16 * w * w + 0.03 * Math.cos(u * 12), -0.28 - 0.42 * w * (1 - 0.5 * Math.abs(u - 0.5))), (u, w) -> (int) (u * 6) % 2 == 0 ? HONEY : CREAM)
		.box(BAMBOO, 0, -0.28, -0.02, 0.05, 0.28, 0.05);
	private static final CraftMesh WING = new CraftMesh().sheet(5, 3, (u, w) -> v(0.1 + 0.55 * u, 0.06 * Math.sin(u * 3), 0.14 - 0.12 * u - (0.3 + 0.16 * Math.sin(u * 3.1)) * w * (1 - 0.5 * u)), (u, w) -> w > 0.6 ? CREAM : (int) (u * 5) % 2 == 0 ? HONEY : AMBER);

	private void bird() {
		int lane = (int) p.size, start = 1 + lane * CraftMath.BIRD_GAP;
		double[] a = p.points[0], b = p.target == null ? p.points[1] : v(p.target.x, p.target.y + p.target.tall / 2, p.target.z);
		if (t < start) {
			// 手元で飴がふくらみ、鳥になる
			double k = clamp((t - start + 5) / 5);
			if (k > 0) glass(GLOB, 0.9, move(a[0] + (lane - 1) * 0.45, a[1] + 0.35, a[2]), ry(t * 60), scale(0.2 * k));
			return;
		}
		double span = Math.max(1, p.ticks - start), k = clamp((t - start) / span);
		k = 0.25 * k + 0.75 * k * k;
		double[] q = CraftMath.arc(a, b, k, lane), n = CraftMath.arc(a, b, Math.min(1.02, k + 0.03), lane);
		double[] m = mul(move(q[0], q[1], q[2]), look(n[0] - q[0], n[1] - q[1], n[2] - q[2]), scale(1.25));
		glass(BIRD, 0.96, m);
		double flap = 48 * Math.sin(t * 1.9 + lane);
		glass(WING, 0.94, m, rz(flap));
		glass(WING, 0.94, m, scale(-1, 1, 1), rz(flap));
		double[] o = q;
		for (int i = 1; i <= 9; i++) {
			double[] w = CraftMath.arc(a, b, Math.max(0, k - i * 0.03), lane);
			beam(o, w, 0.045 * (1 - i / 10.0), argb(i % 3 == 0 ? CREAM : HONEY, 0.65 * (1 - (i - 1) / 9.0)), argb(HONEY, 0.65 * (1 - i / 9.0)));
			o = w;
		}
	}

	/** 固まった人形。体に沿った飴の殻と、溶け落ちた裾、つや。 */
	private void coat() {
		Body b = p.target;
		if (b == null) return;
		double grow = ease(t / 6), left = p.ticks - t, shake = left < 14 ? 0.03 * Math.sin(t * 5) : 0;
		double w = b.wide * 0.72 + 0.16, h = (b.tall + 0.22) * grow;
		CraftMesh m = new CraftMesh();
		m.lathe(14, 0, 0, 0, new double[][] {{0.02, w * 1.36}, {0.1, w * 1.24}, {0.2 * h, w * 1.03}, {0.45 * h, w}, {0.75 * h, w * 0.98}, {0.9 * h, w * 0.84}, {0.98 * h, w * 0.5}, {h * 1.02 + 0.02, 0}}, AMBER, 0xF4B24E, HONEY, 0xF4B24E);
		glass(m, 0.55, move(b.x + shake, b.y, b.z - shake), ry(b.yaw));
		// 巻き付いた紅白の飴
		int n = 26;
		double[][] path = new double[n][];
		for (int i = 0; i < n; i++) {
			double k = i / (n - 1.0) * grow, a = k * 13 + 0.6;
			double r = w * (1.3 - 0.36 * k - (k > 0.8 ? (k - 0.8) * 1.6 : 0));
			path[i] = v(b.x + Math.cos(a) * r, b.y + 0.1 + k * b.tall, b.z + Math.sin(a) * r);
		}
		glass(new CraftMesh().rope(6, 0.1, 0.05, path, ROSE, CREAM), 0.95, CraftMesh.ID);
		for (int i = 0; i < 5; i++) {
			double a = i * 1.3 + 0.3, y = b.y + h * (0.35 + 0.13 * i);
			double[] c = {b.x + Math.cos(a) * w * 1.04, y, b.z + Math.sin(a) * w * 1.04};
			beam(v(c[0], y - 0.22, c[2]), v(c[0], y + 0.22, c[2]), 0.035, argb(WHITE, 0), argb(WHITE, 0.55 + 0.3 * Math.sin(t * 0.15 + i)));
			if (left < 14) beam(c, v(c[0] + 0.2 * Math.cos(i * 9), y - 0.45, c[2] + 0.2 * Math.sin(i * 9)), 0.02, argb(WHITE, 0.9), argb(WHITE, 0.4));
		}
	}

	private static final CraftMesh ROD = rod();

	/** ねじった飴の棒（長さ1、z 方向）。 */
	private static CraftMesh rod() {
		CraftMesh m = new CraftMesh();
		double[][] path = new double[9][];
		for (int i = 0; i < 9; i++) path[i] = v(0, 0, i / 8.0);
		return m.rope(6, 0.085, 0.085, path, ROSE, CREAM, CREAM, AMBER, AMBER, AMBER);
	}

	private void bridge() {
		Set<Long> set = new HashSet<>();
		for (double[] c : p.points) set.add(CraftMath.key((int) c[0], (int) c[2]));
		double yaw = Math.toRadians(p.size), dx = -Math.sin(yaw), dz = Math.cos(yaw), left = p.ticks - t;
		double[] first = p.points[0];
		for (double[] c : p.points) {
			double along = Math.max(0, (c[0] - first[0]) * dx + (c[2] - first[2]) * dz), age = t - along / 2.4;
			if (age < 0) continue;
			double pop = age < 6 ? 1 + 0.25 * Math.sin(age * 1.4) * (1 - age / 6) : 1, k = clamp(age / 3), y = c[1] + 0.012;
			double sink = left < 30 ? 0.03 * Math.sin(t * 3 + c[0]) : 0;
			// 上面の縞とつや
			for (int i = 0; i < 4; i++) {
				double s0 = i / 4.0, s1 = (i + 1) / 4.0;
				boolean x = Math.abs(dx) > Math.abs(dz);
				double band = (along + s0) * 1.5 % 1;
				int color = band < 0.24 ? CREAM : band < 0.46 ? ROSE : i % 2 == 0 ? AMBER : 0xF4B24E;
				pen.glass(argb(color, 0.75 * k), x ? flat(v(c[0] + s0, y, c[2]), v(c[0] + s0, y, c[2] + 1), v(c[0] + s1, y, c[2] + 1), v(c[0] + s1, y, c[2])) : flat(v(c[0], y, c[2] + s0), v(c[0], y, c[2] + s1), v(c[0] + 1, y, c[2] + s1), v(c[0] + 1, y, c[2] + s0)));
			}
			int seed = (int) c[0] * 13 + (int) c[2] * 7;
			double g = 0.4 + 0.25 * Math.sin(t * 0.1 + seed);
			pen.glow(v(c[0] + 0.15, y + 0.01, c[2] + 0.3), v(c[0] + 0.75, y + 0.01, c[2] + 0.2), v(c[0] + 0.7, y + 0.01, c[2] + 0.34), v(c[0] + 0.2, y + 0.01, c[2] + 0.4), argb(WHITE, 0), argb(WHITE, g), argb(WHITE, g), argb(WHITE, 0));
			// 縁のねじり飴と、垂れたしずく
			for (int s = 0; s < 4; s++) {
				int ex = s == 0 ? 1 : s == 1 ? -1 : 0, ez = s == 2 ? 1 : s == 3 ? -1 : 0;
				if (set.contains(CraftMath.key((int) c[0] + ex, (int) c[2] + ez))) continue;
				double[] at = move(c[0] + (ex > 0 ? 1 : 0), c[1] + 0.03 + sink, c[2] + (ez > 0 ? 1 : 0));
				put(ROD, at, ex != 0 ? CraftMesh.ID : ry(90), scale(pop, pop, k));
				for (int i = 0; i < 3; i++) {
					double f = (i + 0.3 + 0.4 * rnd(seed, i + s * 5)) / 3, len = (0.18 + 0.45 * rnd(seed, i + 9 + s)) * k * Math.min(1.2, pop);
					glass(DRIP, 0.92, move(c[0] + (ex != 0 ? Math.max(0, ex) : f), c[1] - 0.2, c[2] + (ez != 0 ? Math.max(0, ez) : f)), scale(1, len, 1));
				}
			}
		}
	}

	private static final CraftMesh DRIP = new CraftMesh().lathe(6, 0, 0, 0, new double[][] {{0, 0.07}, {-0.5, 0.035}, {-0.8, 0.05}, {-1, 0}}, AMBER, HONEY);

	private static final CraftMesh POT = new CraftMesh()
		.lathe(18, 0, 0, 0, new double[][] {{-1.05, 0}, {-1, 0.55}, {-0.72, 1.05}, {-0.3, 1.32}, {0.12, 1.36}, {0.12, 1.52}, {0.26, 1.52}, {0.26, 1.24}, {-0.3, 1.18}}, IRON, 0x3C3734)
		.lathe(18, 0, 0, 0, new double[][] {{0.02, 1.24}, {0.06, 0}}, AMBER, HONEY, CREAM, ROSE)
		.lathe(18, 0, 0, 0, new double[][] {{-0.44, 1.31}, {-0.36, 1.36}, {-0.28, 1.34}}, GOLD)
		.box(IRON, 1.5, 0.1, 0, 0.36, 0.2, 0.3).box(IRON, -1.5, 0.1, 0, 0.36, 0.2, 0.3)
		.box(GOLD, 1.62, 0.1, 0, 0.14, 0.34, 0.36).box(GOLD, -1.62, 0.1, 0, 0.14, 0.34, 0.36);
	private static final CraftMesh LINK = new CraftMesh().box(0x5A5048, 0.05, 0, 0, 0.03, 0.2, 0.04).box(0x5A5048, -0.05, 0, 0, 0.03, 0.2, 0.04).box(0x5A5048, 0, 0.1, 0, 0.13, 0.03, 0.04).box(0x5A5048, 0, -0.1, 0, 0.13, 0.03, 0.04);

	private void pot() {
		double[] c = p.points[0];
		double drop = 1 - ease(t / 9), away = ease((t - p.ticks + 12) / 12), y = c[1] + p.size + (drop + away) * 2.2, size = Math.min(1.15, p.size / 3.2) * clamp((t + 1) / 5) * (1 - away);
		if (size <= 0.01) return;
		double tip = 112 * ease((t - 12) / 9) - 112 * ease((t - p.ticks + 18) / 9), sway = 3 * Math.sin(t * 0.5) * (1 - drop);
		double[] m = mul(move(c[0], y, c[2]), rz(sway), scale(size));
		put(POT, m, rx(tip));
		for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 12; i++) put(LINK, m, move(s * 1.66, 0.22 + i * 0.19, 0), ry(i % 2 * 90));
		// 注がれる飴の帯
		double pour = clamp((t - 15) / 5) * clamp((p.ticks - 14 - t) / 5);
		if (pour <= 0) return;
		double[] lip = apply(mul(m, rx(tip)), 0, 0.25, 1.1);
		double head = lip[1] - (lip[1] - c[1]) * clamp((t - 15) / 4);
		for (int i = 0; i < 3; i++) {
			double[][] path = new double[10][];
			for (int k = 0; k < 10; k++) {
				double f = k / 9.0, yy = lip[1] + (head - lip[1]) * f, a = f * 7 - t * 0.6 + i * 2.09, r = 0.2 * size;
				path[k] = v(lip[0] + (c[0] - lip[0]) * f + Math.cos(a) * r, yy, lip[2] + (c[2] - lip[2]) * f + Math.sin(a) * r);
			}
			glass(new CraftMesh().rope(8, 0.42 * pour * size, 0.24 * pour * size, path, i == 0 ? AMBER : i == 1 ? CREAM : ROSE, i == 0 ? HONEY : i == 1 ? HONEY : AMBER), 0.9, CraftMesh.ID);
		}
	}

	/** 砕け散るかけら。 */
	private void shatter() {
		double[] c = p.points[0];
		boolean sea = p.size > 6;
		int n = sea ? 150 : 16;
		double k = t / p.ticks;
		if (t < 5) {
			ring(c[0], c[1] + 0.2, c[2], p.size * k * 2, p.size * (0.3 + k * 4), argb(CREAM, 0.8 * (1 - t / 5)), argb(HONEY, 0));
			if (!sea) star(c, 0.9, CREAM, 1 - t / 5);
		}
		for (int i = 0; i < n; i++) {
			double a = i * 2.39996, r = Math.sqrt((i + 0.5) / n) * (sea ? p.size : 0.35), up = 0.16 + 0.2 * rnd(7, i), out = 0.05 + 0.08 * rnd(9, i);
			double x = c[0] + Math.cos(a) * (r + out * t), y = c[1] + (sea ? 0.15 : 0) + up * t - 0.022 * t * t, z = c[2] + Math.sin(a) * (r + out * t), s = (sea ? 0.42 : 0.16) * (0.6 + 0.8 * rnd(5, i)) * clamp((1 - k) * 2.4);
			if (sea && y < c[1] - 0.2) continue;
			glass(SHARD, 0.92, move(x, y, z), ry(i * 50 + t * 17), rx(i * 31 + t * (18 + i % 9)), scale(s));
		}
	}

	private static final CraftMesh SHARD = new CraftMesh().sheet(1, 2, (u, w) -> v((u - 0.5) * (1.1 - w), 0.1 * Math.sin(w * 3), w - 0.5), (u, w) -> w < 0.5 ? AMBER : CREAM)
		.sheet(1, 2, (u, w) -> v((u - 0.5) * (1.1 - w), -0.1, w - 0.5), (u, w) -> w < 0.5 ? ROSE : HONEY);

	// ===== 凧師 =====

	/** 乗り凧の絵。波がしらと日の輪。u は横、w は上から下。 */
	private static int waves(double u, double w) {
		double x = u - 0.5, sun = Math.hypot(x * 1.2, w - 0.34);
		if (Math.abs(x) > 0.47 || w < 0.035 || w > 0.965) return NAVY;
		if (sun < 0.17) return RED;
		if (sun < 0.2) return GOLD;
		double crest = 0.62 + 0.07 * Math.sin(u * 13), low = 0.78 + 0.06 * Math.sin(u * 11 + 2);
		if (w > low) return w < low + 0.045 ? PAPER : NAVY;
		if (w > crest) return w < crest + 0.045 ? WHITE : TEAL;
		return PAPER;
	}

	/** 大きな乗り凧。六角の紙と竹の骨。絵は下（-y）から見える。 */
	private static final CraftMesh BIG = bigKite();

	private static CraftMesh bigKite() {
		CraftMesh.Sheet s = (u, w) -> {
			double wide = w < 0.3 ? 0.72 + w * 0.93 : 1 - (w - 0.3) * 0.36, x = (u - 0.5) * 3.4 * wide;
			return v(x, 0.34 * (1 - Math.pow(Math.abs(u - 0.5) * 2, 2)) * 0.9, 1.25 - 2.5 * w);
		};
		CraftMesh m = new CraftMesh().sheet(26, 22, s, CraftArt::waves);
		for (double w : new double[] {0.02, 0.3, 0.65, 0.98}) {
			double[][] path = new double[9][];
			for (int i = 0; i < 9; i++) {
				path[i] = s.at(i / 8.0, w);
				path[i][1] += 0.03;
			}
			m.rope(5, 0.035, 0.035, path, BAMBOO);
		}
		for (double u : new double[] {0.02, 0.5, 0.98}) m.rope(5, 0.035, 0.035, new double[][] {lift(s.at(u, 0)), lift(s.at(u, 0.3)), lift(s.at(u, 1))}, BAMBOO);
		return m;
	}

	private static double[] lift(double[] a) {
		a[1] += 0.04;
		return a;
	}

	/** 風になびく長い尾。 */
	void tail(double[] m, double x, double y, double z, double length, double wide, int a, int b, double phase) {
		double[] o0 = null, o1 = null;
		int n = 12;
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n, s = Math.sin(t * 0.35 + phase - k * 5) * 0.24 * k * length * 0.4, u = Math.cos(t * 0.27 + phase - k * 4) * 0.16 * k * length * 0.4;
			double[] p0 = apply(m, x - wide / 2 + s, y + u, z - k * length), p1 = apply(m, x + wide / 2 + s, y + u + 0.05, z - k * length);
			if (o0 != null) pen.solid(CraftMesh.shade(i % 4 < 2 ? a : b, 1), flat(o0, o1, p1, p0));
			o0 = p0;
			o1 = p1;
		}
	}

	private void ride() {
		Body b = p.owner;
		if (b == null) return;
		double open = ease(t / 7), shut = clamp((p.ticks - t) / 6), k = open * shut;
		if (k <= 0) return;
		double bob = 0.1 * Math.sin(t * 0.16), late = p.ticks - t < 24 ? 5 * Math.sin(t * 1.3) : 0;
		// 絵の面を本人とカメラへ向けて、頭上に張る
		double[] m = mul(move(b.x, b.y + 1.5 + 2.15 * open + bob, b.z), ry(-b.yaw), move(0, 0, 0.75), rx(-24), rz(5 * Math.sin(t * 0.11) + late), scale(0.2 + 0.8 * k));
		put(BIG, m);
		tail(m, -1.05, 0.05, -1.2, 2.3, 0.22, RED, PAPER, 0);
		tail(m, 1.05, 0.05, -1.2, 2.3, 0.22, TEAL, PAPER, 2);
		double[] back = mul(move(b.x, b.y, b.z), ry(-b.yaw));
		double[][] hold = {apply(back, -0.42, 1.95, 0.12), apply(back, 0.42, 1.95, 0.12), apply(back, 0, 1.45, -0.16)};
		double[][] knot = {apply(m, -1.2, 0, 0.5), apply(m, 1.2, 0, 0.5), apply(m, 0, 0.1, -0.9)};
		for (int i = 0; i < 3; i++) string(hold[i], knot[i], 0.02, 0.012, WHITE);
		string(hold[0], apply(m, -0.9, 0, -0.9), 0.02, 0.009, WHITE);
		string(hold[1], apply(m, 0.9, 0, -0.9), 0.02, 0.009, WHITE);
		// 足元の風
		for (int i = 0; i < 6; i++) {
			double a = i * 1.05 + t * 0.12, r = 0.55 + 0.25 * (i % 2), y = b.y - 0.15 - (t * 0.05 + i * 0.17) % 0.9;
			beam(v(b.x + Math.cos(a) * r, y, b.z + Math.sin(a) * r), v(b.x + Math.cos(a + 0.7) * r, y - 0.05, b.z + Math.sin(a + 0.7) * r), 0.018, argb(0xBFE8F0, 0), argb(0xBFE8F0, 0.55 * k));
		}
	}

	/** 目付け凧。肩の張った四角に、大きな一つ目。 */
	private static int glare(double u, double w) {
		double x = (u - 0.5) * 2, y = (w - 0.46) * 2.4, lid = 0.62 * (1 - x * x * 1.25);
		if (Math.abs(x) > 0.93 || w < 0.05 || w > 0.95) return RED;
		if (Math.abs(y) < lid) {
			double r = Math.hypot(x * 1.15, y);
			return r < 0.16 ? INK : r < 0.36 ? GOLD : r < 0.42 ? INK : WHITE;
		}
		if (Math.abs(y) < lid + 0.13 && Math.abs(x) < 0.88) return INK;
		return (int) ((w + Math.abs(x) * 0.22) * 9) % 2 == 0 ? NAVY : TEAL;
	}

	private static final CraftMesh WATCH = new CraftMesh().sheet(26, 26, (u, w) -> v((u - 0.5) * 2 * (1 - 0.18 * w), 0.9 - 1.8 * w, 0.2 * (1 - 4 * (u - 0.5) * (u - 0.5))), CraftArt::glare)
		.box(BAMBOO, 0, 0.86, -0.02, 2.1, 0.05, 0.05).box(BAMBOO, 0, -0.1, -0.02, 1.9, 0.05, 0.05).box(BAMBOO, 0, 0, 0.1, 0.05, 1.8, 0.05);

	private void eye() {
		double[] a = p.points[0], g = p.points[1];
		double up = ease(t / 14), k = up * clamp((p.ticks - t) / 6), y = g[1] + 1.4 + (a[1] - g[1] - 1.4) * up + 0.12 * Math.sin(t * 0.13);
		if (k <= 0) return;
		// 印を付けた相手の方を見る。いなければゆっくり見渡す
		double yaw = t * 2.2;
		if (!p.near.isEmpty()) {
			Body b = p.near.get(0);
			yaw = Math.toDegrees(Math.atan2(b.x - a[0], b.z - a[2]));
		}
		double[] m = mul(move(a[0], y, a[2]), ry(yaw), rx(22), rz(4 * Math.sin(t * 0.17)), scale(1.05 * k));
		put(WATCH, m);
		double[] hang = mul(m, rx(-90));
		tail(hang, -0.6, 0, -0.85, 1.5, 0.16, RED, PAPER, 0);
		tail(hang, 0.6, 0, -0.85, 1.5, 0.16, RED, PAPER, 2);
		string(v(g[0], g[1] + 0.12, g[2]), v(a[0], y - 0.3, a[2]), -0.1, 0.012, WHITE);
		put(REEL, move(g[0], g[1], g[2]), ry(t * (t < 14 ? 60 : 0)));
		// 目から落ちる光と、見張る広さの縁
		double[] pupil = apply(m, 0, 0.06, 0.22);
		double r = Math.toRadians(yaw), f = 5.5;
		double[] lit = {a[0] + Math.sin(r) * f, g[1] + 0.06, a[2] + Math.cos(r) * f};
		for (int i = 0; i < 16; i++) {
			double q = Math.PI * 2 * i / 16, w = Math.PI * 2 * (i + 1) / 16;
			double[] c0 = {lit[0] + Math.cos(q) * 2.2, lit[1], lit[2] + Math.sin(q) * 2.2}, c1 = {lit[0] + Math.cos(w) * 2.2, lit[1], lit[2] + Math.sin(w) * 2.2};
			pen.glow(pupil, c0, c1, pupil, argb(GOLD, 0.16 * k), argb(GOLD, 0.03 * k), argb(GOLD, 0.03 * k), argb(GOLD, 0.16 * k));
			pen.glow(lit, c0, c1, lit, argb(GOLD, 0.14 * k), argb(GOLD, 0.03 * k), argb(GOLD, 0.03 * k), argb(GOLD, 0.14 * k));
		}
		for (Body b : p.near) {
			double[] h = {b.x, b.y + b.tall + 0.75 + 0.06 * Math.sin(t * 0.2), b.z};
			beam(pupil, v(b.x, b.y + b.tall * 0.7, b.z), 0.015, argb(GOLD, 0.6 * k), argb(GOLD, 0.15 * k));
			put(TAG, move(h[0], h[1], h[2]), ry(t * 5), scale(0.9 * k));
		}
	}

	private static final CraftMesh REEL = new CraftMesh().lathe(10, 0, 0, 0, new double[][] {{0, 0.02}, {0, 0.24}, {0.06, 0.24}, {0.06, 0.1}, {0.26, 0.1}, {0.26, 0.24}, {0.32, 0.24}, {0.32, 0}}, BAMBOO, 0xB08A48).lathe(10, 0, 0, 0, new double[][] {{0.07, 0.17}, {0.25, 0.17}}, WHITE, PAPER);
	/** 人形の頭の上に浮く目印の札。 */
	private static final CraftMesh TAG = new CraftMesh().sheet(9, 9, (u, w) -> v((u + w - 1) * 0.3, (u - w) * 0.36, 0.01), (u, w) -> {
		double r = Math.hypot(u - 0.5, w - 0.5);
		return u < 0.12 || w < 0.12 || u > 0.88 || w > 0.88 ? RED : r < 0.16 ? INK : r < 0.27 ? GOLD : WHITE;
	});

	/** 菱形の小さなけんか凧。 */
	private static CraftMesh small(int ground, int mark) {
		return new CraftMesh().sheet(15, 15, (u, w) -> v((u + w - 1) * 0.62, 0.1 * (1 - Math.abs(u + w - 1)), (u - w) * 0.74), (u, w) -> {
			double x = u + w - 1, z = u - w, r = Math.hypot(x, z + 0.05);
			if (u < 0.07 || w < 0.07 || u > 0.93 || w > 0.93) return NAVY;
			if (r < 0.2) return mark;
			if (r < 0.27) return NAVY;
			// 羽の筋
			return z < -0.25 ? mark : Math.abs(x) > 0.42 && (int) (Math.abs(x) * 14) % 2 == 0 ? mark : ground;
		}).rope(4, 0.02, 0.02, new double[][] {v(-0.62, 0.02, 0), v(0, 0.13, 0), v(0.62, 0.02, 0)}, BAMBOO).rope(4, 0.02, 0.02, new double[][] {v(0, 0.12, -0.74), v(0, 0.12, 0.74)}, BAMBOO);
	}

	private static final CraftMesh SMALL = small(PAPER, RED), SMALL_B = small(PAPER, TEAL);

	private void dart(double[] at, double[] dir, double size, int i) {
		double[] m = mul(move(at[0], at[1], at[2]), look(dir[0], dir[1], dir[2]), rz(12 * Math.sin(t * 0.5 + i)), scale(size));
		put(i % 2 == 0 ? SMALL : SMALL_B, m);
		tail(m, 0, 0.05, -0.7, 1.2, 0.13, i % 2 == 0 ? RED : TEAL, PAPER, i);
	}

	private double[] hand(Body b) {
		return apply(mul(move(b.x, b.y, b.z), ry(-b.yaw)), 0.38, b.tall * 0.78, 0.35);
	}

	private void fight() {
		Body o = p.owner, g = p.target;
		if (o == null || g == null) return;
		double[] h = hand(o), c = {g.x, g.y + g.tall * 0.65, g.z};
		if (t < CraftMath.FIGHT_REACH) {
			double k = ease(t / CraftMath.FIGHT_REACH);
			double[] q = {h[0] + (c[0] - h[0]) * k, h[1] + (c[1] - h[1]) * k + 0.8 * Math.sin(k * 3.1), h[2] + (c[2] - h[2]) * k};
			dart(q, v(c[0] - h[0], c[1] - h[1] + 0.1, c[2] - h[2]), 1.1, 0);
			string(h, q, 0.1, 0.014, WHITE);
			return;
		}
		double s = t - CraftMath.FIGHT_REACH;
		if (p.size > 0.5) {
			// 重い相手: 糸を軸に、凧が体のまわりを切り裂いて回る
			double a = s * 0.55, r = g.wide * 0.6 + 0.9, y = c[1] + 0.8 * Math.sin(s * 0.8);
			double[] q = {g.x + Math.cos(a) * r, y, g.z + Math.sin(a) * r};
			dart(q, v(-Math.sin(a), 0.2 * Math.cos(s * 0.8), Math.cos(a)), 1.2, 0);
			string(h, q, 0.05, 0.014, WHITE);
			for (int i = 0; i < 14; i++) {
				double b0 = a - i * 0.13, b1 = b0 - 0.13, k = 1 - i / 14.0;
				double y0 = c[1] + 0.8 * Math.sin((s - i * 0.24) * 0.8), y1 = c[1] + 0.8 * Math.sin((s - i * 0.24 - 0.24) * 0.8);
				pen.glow(v(g.x + Math.cos(b0) * r, y0 + 0.4 * k, g.z + Math.sin(b0) * r), v(g.x + Math.cos(b1) * r, y1 + 0.4 * k, g.z + Math.sin(b1) * r), v(g.x + Math.cos(b1) * r * 0.9, y1 - 0.4 * k, g.z + Math.sin(b1) * r * 0.9), v(g.x + Math.cos(b0) * r * 0.9, y0 - 0.4 * k, g.z + Math.sin(b0) * r * 0.9),
					argb(WHITE, 0.6 * k), argb(WHITE, 0.55 * k), argb(TEAL, 0), argb(TEAL, 0));
			}
			return;
		}
		boolean thrown = s > p.ticks - CraftMath.FIGHT_REACH - CraftMath.FIGHT_THROW;
		double[] top = {g.x, g.y + g.tall + 0.75, g.z};
		dart(top, v(g.x - o.x, 1.2, g.z - o.z), 1.2, 0);
		string(top, c, 0, 0.016, WHITE);
		if (!thrown) string(h, top, 0.05, 0.016, WHITE);
		// 胴に回った糸
		for (int i = 0; i < 3; i++) {
			double y = g.y + g.tall * (0.38 + 0.13 * i), r = g.wide * 0.55 + 0.06;
			CraftMesh m = new CraftMesh();
			double[][] path = new double[13][];
			for (int k = 0; k < 13; k++) path[k] = v(g.x + Math.cos(k * 0.5236) * r, y + 0.05 * Math.sin(k + i), g.z + Math.sin(k * 0.5236) * r);
			put(m.rope(4, 0.022, 0.022, path, WHITE, PAPER), CraftMesh.ID);
		}
		// 振り回した跡
		for (int i = 0; i + 1 < p.trail.size(); i++) {
			double[] a = p.trail.get(i), b = p.trail.get(i + 1);
			double k = 1 - i / (double) p.trail.size(), w = 0.55 * k;
			pen.glow(v(a[0], a[1] + g.tall * 0.5 + w, a[2]), v(b[0], b[1] + g.tall * 0.5 + w, b[2]), v(b[0], b[1] + g.tall * 0.5 - w, b[2]), v(a[0], a[1] + g.tall * 0.5 - w, a[2]), argb(0xCDEFF4, 0.5 * k), argb(0xCDEFF4, 0.45 * k), argb(TEAL, 0.05 * k), argb(TEAL, 0.1 * k));
		}
	}

	private void storm() {
		double[] c = p.points[0];
		double k = ease(t / 6);
		int kites = Math.max(1, (p.ticks - CraftMath.STORM_CHARGE - CraftMath.DIVE_TICKS - 2) / CraftMath.STORM_GAP);
		for (int i = 0; i < kites; i++) {
			if (t >= CraftMath.STORM_CHARGE + i * CraftMath.STORM_GAP) continue;
			double[] q = CraftMath.perch(i, p.size, t);
			double a = Math.atan2(q[2], q[0]);
			dart(v(c[0] + q[0], c[1] + q[1], c[2] + q[2]), v(-Math.sin(a), 0.35, Math.cos(a)), 1.35 * k, i);
			if (p.owner != null && t < CraftMath.STORM_CHARGE) string(hand(p.owner), v(c[0] + q[0], c[1] + q[1], c[2] + q[2]), 0.05, 0.009, WHITE);
		}
		// 風の輪
		double left = clamp((p.ticks - t) / 10);
		for (int i = 0; i < 3; i++) {
			double r = 4.5 * ease(t / CraftMath.STORM_CHARGE) + i * 0.35, y = c[1] + p.size - 0.3 - i * 0.25;
			for (int s = 0; s < 5; s++) {
				double[] o = null;
				for (int j = 0; j <= 6; j++) {
					double a = s * 1.257 + t * 0.09 + i + j * 0.12;
					double[] n = {c[0] + Math.cos(a) * r, y, c[2] + Math.sin(a) * r};
					if (o != null) beam(o, n, 0.03, argb(0xCDEFF4, 0.5 * left * (j - 1) / 6), argb(0xCDEFF4, 0.5 * left * j / 6));
					o = n;
				}
			}
		}
	}

	private void dive() {
		double[] a = p.points[0], b = p.target == null ? p.points[1] : v(p.target.x, p.target.y + p.target.tall / 2, p.target.z);
		int i = (int) p.size;
		if (t <= CraftMath.DIVE_TICKS) {
			double k = t / CraftMath.DIVE_TICKS;
			k = k * k;
			double[] q = {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
			dart(q, v(b[0] - a[0], b[1] - a[1], b[2] - a[2]), 1.35, i);
			beam(v(a[0] + (q[0] - a[0]) * 0.4, a[1] + (q[1] - a[1]) * 0.4, a[2] + (q[2] - a[2]) * 0.4), q, 0.12, argb(0xFFC060, 0), argb(0xFFC060, 0.6));
			ring(b[0], p.points[1][1] + 0.05, b[2], 0.9, 1.1, argb(GOLD, 0.7 * k), argb(GOLD, 0.7 * k));
			return;
		}
		// 爆ぜて、紙と竹が散る
		double s = t - CraftMath.DIVE_TICKS, k = s / 14, y = b[1];
		if (k >= 1) return;
		double r = (p.points.length > 2 && p.points[2][1] > 0 ? p.points[2][1] : CraftMath.STORM_BLAST) * (1 - (1 - k) * (1 - k));
		fence(b[0], y - 0.5, y + 0.9 * (1 - k), b[2], r, r * 0.85, argb(0xFFC060, 0.7 * (1 - k)), argb(RED, 0));
		ring(b[0], y - 0.45, b[2], r * 0.5, r, argb(0xFFC060, 0), argb(0xFFE6A0, 0.6 * (1 - k)));
		if (s < 4) star(b, 2.4 * (1 - s / 6), 0xFFE6A0, 1 - s / 4);
		for (int j = 0; j < 22; j++) {
			double e = j * 2.4, o = (0.1 + 0.2 * rnd(i, j)) * s, x = b[0] + Math.cos(e) * o, z = b[2] + Math.sin(e) * o, h = y + (0.05 + 0.24 * rnd(i, j + 40)) * s - 0.017 * s * s;
			put(j % 4 == 0 ? STICK : j % 2 == 0 ? SCRAP_A : i % 2 == 0 ? SCRAP_B : SCRAP_C, move(x, h, z), ry(j * 40 + s * 20), rx(j * 23 + s * 27), scale(clamp((1 - k) * 2) * (0.7 + 0.6 * rnd(3, j))));
		}
	}

	private static CraftMesh scrap(int color) {
		return new CraftMesh().sheet(2, 1, (u, w) -> v((u - 0.5) * 0.36, 0.06 * Math.sin(u * 3), (w - 0.5) * 0.26), (u, w) -> color);
	}

	private static final CraftMesh SCRAP_A = scrap(PAPER), SCRAP_B = scrap(RED), SCRAP_C = scrap(TEAL), STICK = new CraftMesh().box(BAMBOO, 0, 0, 0, 0.04, 0.04, 0.5);

	// ===== 獅子舞 =====

	/** 獅子頭の上あご側と、下あご。幅約1、正面が +z。口の付け根が原点。 */
	private static final CraftMesh[] MANE = {head(RED, WHITE), head(GREEN, RED)}, JAW = {jaw(RED), jaw(GREEN)};

	private static CraftMesh head(int skin, int hair) {
		int dark = CraftMesh.shade(skin, 0.72);
		CraftMesh m = new CraftMesh();
		// 丸い額と、張り出した鼻づら
		m.at(move(0, 0.34, -0.08)).ball(16, 0, 0, 0, 0.56, 0.4, 0.5, skin, skin, CraftMesh.shade(skin, 0.94));
		m.at().box(skin, 0, 0.16, 0.42, 0.86, 0.3, 0.5, 0.82).box(dark, 0, 0.0, 0.28, 0.94, 0.07, 0.82).box(GOLD, 0, 0.05, 0.3, 0.96, 0.035, 0.84);
		m.ball(10, 0, 0.29, 0.68, 0.2, 0.12, 0.12, dark, skin);
		for (int s = -1; s <= 1; s += 2) {
			m.at().ball(8, s * 0.09, 0.27, 0.78, 0.045, 0.04, 0.03, INK);
			// 目は金の皿に黒い玉
			m.at(move(s * 0.25, 0.46, 0.34), look(s * 0.35, 0.1, 1), rx(90)).lathe(14, 0, 0, 0, new double[][] {{-0.05, 0.19}, {0.05, 0.18}, {0.07, 0.13}}, GOLD, 0xCF9A34).lathe(14, 0, 0, 0, new double[][] {{0.06, 0.135}, {0.1, 0.09}}, WHITE).lathe(10, 0, 0, 0, new double[][] {{0.1, 0.09}, {0.14, 0.05}, {0.15, 0}}, INK);
			// 逆立つ眉と、渦の巻いたひげ
			for (int i = 0; i < 4; i++) m.at(move(s * (0.12 + i * 0.09), 0.62 + i * 0.045, 0.3 - i * 0.02), rz(-s * (18 + i * 14)), rx(20)).box(i % 2 == 0 ? hair : GOLD, 0, 0.08, 0, 0.085, 0.24, 0.1, 0.35);
			double[][] curl = new double[12][];
			for (int i = 0; i < 12; i++) {
				double a = i * 0.5, r = 0.15 * (1 - i / 14.0);
				curl[i] = v(s * (0.44 + 0.02 * i / 4), 0.24 + Math.sin(a) * r, 0.3 - Math.cos(a) * r);
			}
			m.at().rope(5, 0.035, 0.015, curl, GOLD);
			// 耳
			m.at(move(s * 0.5, 0.6, -0.12), rz(-s * 50), ry(s * 20)).box(skin, 0, 0.14, 0, 0.26, 0.36, 0.09, 0.3).box(GOLD, 0, 0.12, 0.05, 0.13, 0.22, 0.03, 0.3);
		}
		// 額の角と玉、上の歯
		m.at(move(0, 0.72, 0.05), rx(-14)).lathe(8, 0, 0, 0, new double[][] {{0, 0.09}, {0.1, 0.11}, {0.3, 0}}, GOLD, 0xCF9A34);
		m.at();
		for (int i = 0; i < 6; i++) m.box(GOLD, -0.35 + i * 0.14, -0.06, 0.66, 0.115, 0.09, 0.07).box(0xCF9A34, i < 3 ? -0.41 : 0.41, -0.06, 0.12 + i % 3 * 0.2, 0.07, 0.08, 0.15);
		// 首から後ろの毛
		for (int i = 0; i < 26; i++) {
			double a = Math.PI * (i / 25.0) * 1.3 - 0.47, r = 0.52, x = Math.cos(a) * r, y = 0.3 + Math.sin(a) * r * 0.85, l = 0.4 + 0.22 * rnd(2, i);
			m.at().rope(4, 0.075, 0.012, new double[][] {v(x * 0.8, y, -0.22), v(x * 1.15, y + 0.12 + Math.sin(a) * 0.1, -0.42), v(x * 1.35, y + 0.04, -0.42 - l * 0.6), v(x * 1.3, y - 0.18, -0.4 - l)}, i % 3 == 0 ? CraftMesh.shade(hair, 0.86) : hair);
		}
		return m.at();
	}

	private static CraftMesh jaw(int skin) {
		CraftMesh m = new CraftMesh().box(skin, 0, -0.1, 0.32, 0.82, 0.14, 0.8, 1.05).box(GOLD, 0, -0.03, 0.32, 0.86, 0.03, 0.84).box(0x8E2430, 0, -0.02, 0.28, 0.5, 0.04, 0.6);
		for (int i = 0; i < 6; i++) m.box(GOLD, -0.33 + i * 0.132, 0.03, 0.67, 0.11, 0.09, 0.06).box(0xCF9A34, i < 3 ? -0.38 : 0.38, 0.03, 0.12 + i % 3 * 0.2, 0.06, 0.08, 0.15);
		for (int i = 0; i < 7; i++) m.rope(4, 0.05, 0.01, new double[][] {v(-0.27 + i * 0.09, -0.16, 0.6), v(-0.27 + i * 0.09, -0.32, 0.64), v(-0.24 + i * 0.08, -0.46 - 0.05 * (i % 2), 0.55)}, WHITE);
		return m;
	}

	/** 獅子頭を置く。open は口の開き（度）。 */
	private void lion(double[] m, int look, double open) {
		put(MANE[look], m, rx(-open * 0.4));
		put(JAW[look], m, move(0, -0.02, -0.05), rx(open * 0.6), move(0, 0, 0.05));
	}

	/** 渦のつなぎ模様の布。 */
	private static int cloth(double x, double z, int ground, int line) {
		double cx = x * 2.4, cz = z * 2.4 + (Math.floor(x * 2.4) % 2 == 0 ? 0 : 0.5), fx = cx - Math.floor(cx) - 0.5, fz = cz - Math.floor(cz) - 0.5, r = Math.hypot(fx, fz), a = Math.atan2(fz, fx) / (Math.PI * 2);
		double k = (r * 4.4 - a + 1) % 1;
		return r < 0.44 && k < 0.36 ? line : ground;
	}

	/** 頭から後ろへ流れる布。a から b へ。 */
	private void drape(double[] a, double[] b, double wide0, double wide1, double sag, int ground, int line) {
		double dx = b[0] - a[0], dz = b[2] - a[2], len = Math.max(1.0e-6, Math.hypot(dx, dz)), sx = dz / len, sz = -dx / len, real = Math.max(0.5, Math.hypot(len, b[1] - a[1]));
		CraftMesh m = new CraftMesh().sheet(9, Math.max(6, (int) (real * 7)), (u, w) -> {
			double side = (u - 0.5) * 2, wd = wide0 + (wide1 - wide0) * w, y = a[1] + (b[1] - a[1]) * w - sag * 4 * w * (1 - w) - 0.5 * side * side * wd + 0.05 * Math.sin(t * 0.5 - w * 6 + side * 2);
			return v(a[0] + dx * w + sx * side * wd, y, a[2] + dz * w + sz * side * wd);
		}, (u, w) -> u < 0.06 || u > 0.94 ? WHITE : cloth((u - 0.5) * 1.6, w * real, ground, line));
		put(m, CraftMesh.ID);
	}

	private double[] front(Body o, double yaw, double pitch, double far, double high) {
		double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
		return v(o.x - Math.sin(a) * Math.cos(b) * far, o.y + high - Math.sin(b) * far, o.z + Math.cos(a) * Math.cos(b) * far);
	}

	private void bite() {
		Body o = p.owner;
		if (o == null) return;
		double[] d = p.points[0];
		double yaw = Math.toDegrees(Math.atan2(-d[0], d[2])), pitch = -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, d[1])))), at = CraftMath.BITE_AT;
		// 間合いが伸びた分だけ、頭も大きく遠くへ出る
		double far = p.size / CraftMath.BITE_REACH;
		double reach = (0.7 + 1.35 * ease(t / at) - 0.7 * ease((t - at - 2) / 5)) * far, open = t < at ? 62 * ease(t / 2.2) * (1 - Math.pow(clamp((t - 2.4) / (at - 2.4)), 2)) : 5 * Math.abs(Math.sin((t - at) * 2.2)) * clamp(1 - (t - at) / 5), size = 1.75 * Math.sqrt(far) * ease((t + 1) / 2.5) * (1 - ease((t - p.ticks + 4) / 4));
		if (size < 0.05) return;
		double[] c = front(o, yaw, pitch, reach, 1.15), m = mul(move(c[0], c[1], c[2]), ry(-yaw), rx(pitch), rz(t > at ? 9 * Math.sin((t - at) * 1.7) : 0), scale(size));
		lion(m, 0, open);
		drape(apply(m, 0, 0.5, -0.4), v(o.x, o.y + 1.35, o.z), 0.5, 0.22, 0.05, GREEN, WHITE);
		if (t >= at - 0.5 && t < at + 6) {
			// 噛み合った時の火花と、上下から閉じる牙の跡
			double k = (t - at + 0.5) / 6.5;
			double[] s = apply(m, 0, 0, 0.75);
			star(s, 1.7 * (1 - k * 0.5), 0xFFE6A0, 1 - k);
			for (int i = 0; i < 9; i++) {
				double x = (i - 4) * 0.15;
				double[] u = apply(m, x, 0.62 * (1 - k), 0.8), w = apply(m, x, 0.02, 0.86), l = apply(m, x + 0.07, -0.55 * (1 - k), 0.8);
				beam(u, w, 0.05, argb(WHITE, 0), argb(WHITE, 0.9 * (1 - k)));
				beam(l, w, 0.05, argb(GOLD, 0), argb(GOLD, 0.9 * (1 - k)));
			}
		}
	}

	private void shake() {
		Body o = p.owner;
		if (o == null) return;
		double k = ease(t / 4) * clamp((p.ticks - t) / 4), swing = Math.sin(t * 0.72);
		if (k <= 0.02) return;
		double[] c = front(o, o.yaw + swing * 22, 0, 0.95, 0.92 + 0.1 * Math.abs(Math.cos(t * 0.72)));
		double[] m = mul(move(c[0], c[1], c[2]), ry(-o.yaw - swing * 34), rz(swing * 20), scale(1.05 * k));
		lion(m, 0, 10 + 12 * Math.abs(swing));
		drape(apply(m, 0, 0.5, -0.4), v(o.x, o.y + 1.4, o.z), 0.48, 0.26, 0.04, GREEN, WHITE);
		// 受ける向きを示す、毛のうねりの幕
		double r = 1.95, half = p.size;
		int n = (int) Math.max(12, Math.round(half * 18 / CraftMath.SHAKE_ANGLE));
		for (int i = 0; i < n; i++) {
			double a = Math.toRadians(o.yaw - half + 2 * half * i / n), b = Math.toRadians(o.yaw - half + 2 * half * (i + 1) / n);
			double f = 0.45 + 0.55 * Math.sin(i * 0.9 - t * 0.8), g = 0.32 * k * (0.55 + 0.45 * f);
			double[] a0 = {o.x - Math.sin(a) * r, o.y + 0.1, o.z + Math.cos(a) * r}, b0 = {o.x - Math.sin(b) * r, o.y + 0.1, o.z + Math.cos(b) * r};
			pen.glow(a0, b0, v(b0[0], o.y + 1.15, b0[2]), v(a0[0], o.y + 1.15, a0[2]), argb(RED, 0.05), argb(RED, 0.05), argb(0xFFD0A0, g), argb(0xFFD0A0, g));
			pen.glow(v(a0[0], o.y + 1.15, a0[2]), v(b0[0], o.y + 1.15, b0[2]), v(b0[0], o.y + 2.1, b0[2]), v(a0[0], o.y + 2.1, a0[2]), argb(0xFFD0A0, g), argb(0xFFD0A0, g), argb(RED, 0), argb(RED, 0));
		}
		for (int s = -1; s <= 1; s += 2) {
			double a = Math.toRadians(o.yaw + s * half);
			beam(v(o.x - Math.sin(a) * r, o.y + 0.1, o.z + Math.cos(a) * r), v(o.x - Math.sin(a) * r, o.y + 2, o.z + Math.cos(a) * r), 0.03, argb(GOLD, 0.8 * k), argb(GOLD, 0.1));
		}
	}

	private void counter() {
		double[] a = p.points[0], b = p.target == null ? p.points[1] : v(p.target.x, p.target.y + p.target.tall / 2, p.target.z);
		double k = clamp(t / 4), left = 1 - clamp((t - 3) / 7);
		double[] q = {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
		for (int i = 0; i < 3; i++) beam(v(a[0], a[1] - 0.3 + i * 0.3, a[2]), v(q[0], q[1] - 0.15 + i * 0.15, q[2]), i == 1 ? 0.09 : 0.04, argb(RED, 0), argb(i == 1 ? 0xFFE6A0 : RED, 0.9 * left));
		if (t < 3) star(v(a[0] + (b[0] - a[0]) * 0.2, a[1] - 0.2, a[2] + (b[2] - a[2]) * 0.2), 1.3, WHITE, 1 - t / 3);
		if (t >= 3) star(b, 1.8 * left, 0xFFE6A0, left);
	}

	private void roar() {
		double[] c = p.points[0];
		double k = t / p.ticks;
		if (p.owner != null && t < 20) {
			Body o = p.owner;
			double size = 2.1 * ease(t / 4) * (1 - ease((t - 14) / 6)), open = 58 * ease((t - 2) / 3);
			double[] q = front(o, o.yaw, -8, 0.8, 1.35 + 0.1 * Math.sin(t * 2.6));
			if (size > 0.05) {
				double[] m = mul(move(q[0], q[1], q[2]), ry(-o.yaw), rx(-10), scale(size));
				lion(m, 0, open);
				drape(apply(m, 0, 0.5, -0.4), v(o.x, o.y + 1.3, o.z), 0.6, 0.25, 0.02, GREEN, WHITE);
			}
		}
		// 広がる声の輪。渦の文様を並べる
		for (int w = 0; w < 4; w++) {
			double s = t - 3 - w * 3.2, r = s * 0.85;
			if (s < 0 || r > p.size) continue;
			double a = (1 - r / p.size) * 0.9 + 0.1;
			fence(c[0], c[1] + 0.1, c[1] + 1.7 - w * 0.2, c[2], r, r + 0.5, argb(w % 2 == 0 ? 0xFFE0A0 : RED, 0.55 * a), argb(GOLD, 0));
			ring(c[0], c[1] + 0.08, c[2], Math.max(0, r - 1.1), r, argb(RED, 0), argb(0xFFE0A0, 0.6 * a));
			if (w % 2 != 0) continue;
			int n = 12;
			for (int i = 0; i < n; i++) {
				double b = Math.PI * 2 * i / n + w * 0.3, x = c[0] + Math.cos(b) * r, z = c[2] + Math.sin(b) * r;
				double[] o = null;
				for (int j = 0; j <= 10; j++) {
					double e = j * 0.62, q = 0.42 * (1 - j / 12.0);
					double[] v = {x - Math.sin(b) * Math.cos(e) * q, c[1] + 0.75 + Math.sin(e) * q, z + Math.cos(b) * Math.cos(e) * q};
					if (o != null) beam(o, v, 0.035, argb(WHITE, 0.8 * a), argb(GOLD, 0.8 * a));
					o = v;
				}
			}
		}
		if (k < 0.25) star(v(c[0], c[1] + 1.3, c[2]), 3.2 * (1 - k * 4) + 0.3, 0xFFE0A0, 0.7);
	}

	/** すくんだ人形の頭の上で縮む波と、飛ぶ汗。 */
	private void cower() {
		Body b = p.target;
		if (b == null) return;
		double k = clamp(t / 3) * clamp((p.ticks - t) / 5), y = b.y + b.tall + 0.2;
		for (int i = 0; i < 3; i++) {
			double q = 1 - (t * 0.05 + i / 3.0) % 1;
			ring(b.x, y + 0.25 * q, b.z, 0.18 + 0.75 * q * b.wide, 0.26 + 0.8 * q * b.wide, argb(RED, 0), argb(0xFFC080, 0.7 * k * (1 - q)));
		}
		for (int i = 0; i < 6; i++) {
			double q = (t * 0.07 + i / 6.0) % 1, a = i * 1.05, r = b.wide * 0.5 + 0.5 * q;
			glass(DROP, 0.9 * k * (1 - q * 0.6), move(b.x + Math.cos(a) * r, b.y + b.tall * 0.9 + 0.7 * q - 0.8 * q * q, b.z + Math.sin(a) * r), scale(0.6 + 0.3 * (i % 2)));
		}
		for (int i = 0; i < 4; i++) {
			// 震える縦の筋
			double a = i * 1.57 + 0.6, r = b.wide * 0.75, s = 0.05 * Math.sin(t * 4 + i);
			beam(v(b.x + Math.cos(a) * r + s, b.y + 0.15, b.z + Math.sin(a) * r), v(b.x + Math.cos(a) * r - s, b.y + b.tall * 0.6, b.z + Math.sin(a) * r), 0.02, argb(0xFFC080, 0.6 * k), argb(0xFFC080, 0));
		}
	}

	private static final CraftMesh DROP = new CraftMesh().lathe(6, 0, 0, 0, new double[][] {{-0.09, 0}, {-0.05, 0.06}, {0.02, 0.05}, {0.13, 0}}, 0xCDEFF4, 0x9CD6E4);

	/** ふらつく人形の頭を回る鈴。 */
	private void stagger() {
		Body b = p.target;
		if (b == null) return;
		double k = clamp(t / 3) * clamp((p.ticks - t) / 4), y = b.y + b.tall + 0.28, r = b.wide * 0.55 + 0.12;
		for (int i = 0; i < 3; i++) {
			double a = t * 0.3 + i * 2.094;
			double[] c = {b.x + Math.cos(a) * r, y + 0.07 * Math.sin(a * 2), b.z + Math.sin(a) * r};
			put(BELL, move(c[0], c[1], c[2]), ry(t * 20), rz(22 * Math.sin(t * 0.8 + i)), scale(k));
			beam(v(b.x + Math.cos(a - 0.8) * r, y, b.z + Math.sin(a - 0.8) * r), c, 0.03, argb(GOLD, 0), argb(GOLD, 0.6 * k));
		}
	}

	private static final CraftMesh BELL = new CraftMesh().ball(8, 0, 0, 0, 0.1, 0.1, 0.1, GOLD, 0xCF9A34).lathe(8, 0, 0, 0, new double[][] {{-0.015, 0.108}, {0.015, 0.108}}, RED).box(INK, 0, -0.08, 0, 0.12, 0.05, 0.02);

	/** 連れの獅子の今の位置 {x, y, z, 向き, 口の開き, 跳び}。噛む間は相手の前へ飛び込む。 */
	private double[] partner() {
		Body o = p.owner;
		double a = t * 0.075 + 1.2, r = 2.7, x = o.x + Math.cos(a) * r, z = o.z + Math.sin(a) * r, y = o.y;
		// 進む向き（円の接線）
		double fx = -Math.sin(a), fz = Math.cos(a), open = 12 + 10 * Math.sin(t * 0.6), hop = 0;
		for (double[] b : p.bites) {
			double s = b[0], w = s < 6 ? ease(s / 5.5) : 1 - ease((s - 7) / 7);
			if (w <= 0) continue;
			double dx = b[1] - x, dz = b[3] - z, len = Math.max(0.01, Math.hypot(dx, dz)), keep = Math.max(0, len - 1.5) / len;
			fx += (dx / len - fx) * Math.min(1, w * 1.6);
			fz += (dz / len - fz) * Math.min(1, w * 1.6);
			x += dx * keep * w;
			z += dz * keep * w;
			y += (b[2] - y) * w;
			hop = Math.max(hop, s < 7 ? 0.8 * Math.sin(Math.PI * clamp(s / 6.5)) : 0);
			open = s < 6 ? 60 * ease(s / 3) * (1 - Math.pow(clamp((s - 4) / 2), 2)) : 4 * Math.abs(Math.sin(s * 2));
		}
		return v(x, y, z, Math.toDegrees(Math.atan2(-fx, fz)), open, hop);
	}

	private void twin() {
		if (p.owner == null) return;
		double k = ease(t / 8) * clamp((p.ticks - t) / 8);
		if (k <= 0.02) return;
		double[] q = partner();
		double run = t * 0.7, bob = 0.07 * Math.abs(Math.sin(run)) + q[5];
		double[] root = mul(move(q[0], q[1] + bob, q[2]), ry(-q[3]), scale(k));
		double nod = 10 * Math.sin(t * 0.45);
		lion(mul(root, move(0, 1.05, 0.55), rx(nod), rz(8 * Math.sin(t * 0.31)), scale(1.3)), 1, q[4]);
		// 白地に赤い渦の胴布。背は波打つ
		CraftMesh body = new CraftMesh().sheet(12, 16, (u, w) -> {
			double a = (u - 0.5) * 3.5, r = 0.52 - 0.1 * w, back = 0.08 * Math.sin(w * 7 - run);
			return v(Math.sin(a) * r * (1 + 0.12 * Math.abs(a)), 0.98 + back + Math.cos(a) * r * 0.75 - (Math.abs(a) > 1.4 ? 0.12 : 0), 0.35 - 1.75 * w);
		}, (u, w) -> u < 0.07 || u > 0.93 ? GOLD : cloth((u - 0.5) * 2, w * 1.8, WHITE, RED));
		put(body, root);
		for (int i = 0; i < 4; i++) {
			// 前後2人ぶんの足。赤い脚絆
			double s = i % 2 == 0 ? 1 : -1, z = i < 2 ? 0.2 : -1.15, w = 28 * Math.sin(run + (i % 3 == 0 ? 0 : Math.PI)) * (q[5] > 0.05 ? 0.3 : 1);
			put(LEG, root, move(s * 0.24, 0.78, z), rx(w));
		}
		for (int i = 0; i < 9; i++) {
			// 尾の毛
			double a = (i - 4) * 0.22, w = 0.1 * Math.sin(t * 0.5 + i);
			double[][] path = {apply(root, 0, 1.25, -1.35), apply(root, Math.sin(a) * 0.3, 1.6 + Math.cos(a) * 0.1, -1.6), apply(root, Math.sin(a) * 0.55 + w, 1.5, -1.95)};
			put(new CraftMesh().rope(4, 0.06, 0.01, path, RED, 0xB92E22), CraftMesh.ID);
		}
		if (t < 12) ring(q[0], q[1] + 0.08, q[2], t * 0.18, t * 0.18 + 0.5, argb(RED, 0.8 * (1 - t / 12)), argb(GOLD, 0));
	}

	private static final CraftMesh LEG = new CraftMesh().box(INK, 0, -0.2, 0, 0.2, 0.42, 0.22, 1).box(RED, 0, -0.53, 0, 0.18, 0.28, 0.19).box(GOLD, 0, -0.42, 0, 0.2, 0.04, 0.21).box(WHITE, 0, -0.71, 0.05, 0.2, 0.12, 0.32);

	/** 長い毛を振り回す締め。白と赤の毛束が輪を描く。 */
	private void whirl() {
		Body o = p.owner;
		if (o == null) return;
		double k = ease(t / 5) * clamp((p.ticks + 4 - t) / 6), spin = t * 0.62 + t * t * 0.006;
		for (int s = 0; s < 2; s++) for (int h = 0; h < 5; h++) {
			double base = spin + s * Math.PI + h * 0.1, len = (p.size - 0.3 - h * 0.35) * k;
			int n = 18;
			double[] a0 = null, a1 = null;
			for (int i = 0; i <= n; i++) {
				// 先へ行くほど遅れて曲がる
				double f = i / (double) n, a = base - f * f * 2.1, r = 0.3 + len * f, y = o.y + 1.75 - 0.6 * f + 0.16 * Math.sin(f * 7 - t * 0.9 + h), w = 0.2 * (1 - f * 0.75) + 0.02;
				double[] c0 = {o.x + Math.cos(a) * r, y + w + h * 0.05, o.z + Math.sin(a) * r}, c1 = {o.x + Math.cos(a) * r, y - w + h * 0.05, o.z + Math.sin(a) * r};
				if (a0 != null) pen.solid(CraftMesh.shade(s == 0 ? WHITE : RED, 0.8 + 0.05 * (h + i % 2)), flat(a0, c0, c1, a1));
				a0 = c0;
				a1 = c1;
			}
		}
		for (int s = 0; s < 2; s++) for (int i = 0; i < 20; i++) {
			// 毛先の風
			double a = spin + s * Math.PI - 2.1 - i * 0.09, b = a - 0.09, r = p.size * k, f = 1 - i / 20.0;
			pen.glow(v(o.x + Math.cos(a) * r, o.y + 1.3, o.z + Math.sin(a) * r), v(o.x + Math.cos(b) * r, o.y + 1.3, o.z + Math.sin(b) * r), v(o.x + Math.cos(b) * r * 0.55, o.y + 1.1, o.z + Math.sin(b) * r * 0.55), v(o.x + Math.cos(a) * r * 0.55, o.y + 1.1, o.z + Math.sin(a) * r * 0.55),
				argb(0xFFE6C0, 0.7 * f * k), argb(0xFFE6C0, 0.65 * f * k), argb(RED, 0), argb(RED, 0));
		}
		if (t > p.ticks - 2) {
			double e = clamp((t - p.ticks + 2) / 8);
			ring(o.x, o.y + 0.1, o.z, p.size * e * 0.6, p.size * (0.3 + 0.7 * e), argb(RED, 0), argb(0xFFE6C0, 0.8 * (1 - e)));
			fence(o.x, o.y + 0.1, o.y + 1.6 * (1 - e), o.z, p.size * e, p.size * e, argb(0xFFE6C0, 0.8 * (1 - e)), argb(RED, 0));
		}
	}
}
