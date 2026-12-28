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

import amaguri.karakuri.outfit.CraftMath;
import amaguri.karakuri.outfit.CraftPayload;
import amaguri.karakuri.outfit.SkillMath;
import java.util.HashMap;
import java.util.Map;

/** 棟梁の道具の絵（MC非依存）。釘を使わない組み木と、漆と真鍮の造り物。 */
final class WoodArt {
	private static final int LACQUER = 0x241A1C, VERMIL = 0xB8392B, GOLD = 0xE8B84A, LEAF = 0xE9C46A, LEAF_B = 0xDDB455, NAVY = 0x25405A, TEAL = 0x3F7F86, SNOW = 0xF4EEDC, KEYAKI = 0xA86C3C, KEYAKI_B = 0x96602F, KEYAKI_C = 0xB97C48, STONE = 0x8A8680,
		SKIN = 0xEFE0BE, INK = 0x2A2426, STEEL = 0x7C848C, ROPE = 0xD9BF86;

	private final CraftArt a;
	private CraftArt.Prop p;
	private double t;

	WoodArt(CraftArt a) {
		this.a = a;
	}

	void draw(CraftArt.Prop prop) {
		p = prop;
		t = prop.t;
		switch (prop.kind) {
			case CraftPayload.SCREEN -> screen();
			case CraftPayload.RUIN -> ruin();
			case CraftPayload.SPIKES -> spikes();
			case CraftPayload.DRUM -> drum();
			case CraftPayload.PILLAR -> pillar();
			default -> {}
		}
	}

	// ===== 屏風 =====

	/** 屏風いっぱいの絵。金箔の空に真鍮の歯車の日、重なる山、流れる雲、手前の波。x は左端からのブロック、y は下から。 */
	private static int scene(double x, double y, double wide) {
		double mid = wide * 0.62, dx = x - mid, dy = y - 1.95, r = Math.hypot(dx, dy), b = Math.atan2(dy, dx), tooth = Math.cos(b * 12) > 0 ? 0.66 : 0.56;
		if (r < 0.14) return VERMIL;
		if (r < tooth && (r > 0.4 || Math.abs(Math.sin(b * 3)) > 0.88 || r < 0.22)) return VERMIL;
		double cloud = 1.32 + 0.1 * Math.sin(x * 2.3) + 0.06 * Math.sin(x * 5.1), high = 2.55 + 0.07 * Math.sin(x * 3 + 1);
		if (y > cloud && y < cloud + 0.16 && Math.sin(x * 1.1 + 0.6) > -0.45) return SNOW;
		if (y > high && y < high + 0.13 && Math.sin(x * 1.4 + 2.4) > 0) return SNOW;
		double hill = 1.0 + 0.5 * Math.abs(Math.sin(x * 0.72 + 0.4)) + 0.05 * Math.sin(x * 9), near = 0.72 + 0.34 * Math.abs(Math.sin(x * 1.05 + 1.9));
		double wave = 0.42 + 0.09 * Math.sin(x * 4.4);
		if (y < wave) return y > wave - 0.07 ? SNOW : (int) Math.floor((y + 0.06 * Math.sin(x * 4.4)) * 9) % 2 == 0 ? NAVY : 0x2F5470;
		if (y < near) return y > near - 0.08 ? 0x9CC0A8 : TEAL;
		if (y < hill) return hill > 1.34 && y > hill - 0.14 ? SNOW : 0x35586E;
		// 箔の継ぎ目
		return (int) (Math.floor(x * 2.2) + Math.floor(y * 2.2)) % 2 == 0 ? LEAF : LEAF_B;
	}

	private static final Map<Integer, CraftMesh[]> PANELS = new HashMap<>();

	/** 幅1の板。左の辺が原点、高さ3。 */
	private static CraftMesh[] panels(int count) {
		return PANELS.computeIfAbsent(count, n -> {
			CraftMesh[] all = new CraftMesh[n];
			for (int i = 0; i < n; i++) {
				int at = i;
				CraftMesh m = new CraftMesh();
				for (int side = 0; side < 2; side++) {
					double z = side == 0 ? 0.035 : -0.035;
					m.sheet(12, 32, (u, w) -> v(0.06 + 0.88 * u, 0.1 + 2.8 * w, z), (u, w) -> scene(at + 0.06 + 0.88 * u, 0.1 + 2.8 * w, n));
				}
				m.box(LACQUER, 0.5, 0.05, 0, 1, 0.1, 0.1).box(LACQUER, 0.5, 2.95, 0, 1, 0.1, 0.1).box(LACQUER, 0.03, 1.5, 0, 0.06, 2.8, 0.1).box(LACQUER, 0.97, 1.5, 0, 0.06, 2.8, 0.1);
				m.box(VERMIL, 0.5, 0.12, 0, 0.88, 0.035, 0.085).box(VERMIL, 0.5, 2.88, 0, 0.88, 0.035, 0.085);
				for (int c = 0; c < 4; c++) m.box(GOLD, c % 2 == 0 ? 0.08 : 0.92, c < 2 ? 0.08 : 2.92, 0, 0.18, 0.18, 0.115);
				for (double y : new double[] {0.75, 1.5, 2.25}) m.box(GOLD, 0, y, 0, 0.09, 0.2, 0.13);
				all[i] = m;
			}
			return all;
		});
	}

	/** 屏風の座標。+x が横、+z が表。 */
	private double[] frame() {
		double[] c = p.points[0];
		return mul(move(c[0], c[1], c[2]), ry(p.points.length > 1 && p.points[1][0] > 0.5 ? 0 : 90));
	}

	private void screen() {
		int n = (int) p.size * 2 + 1;
		double open = ease(t / 8) * ease((p.ticks - t) / 7);
		if (open <= 0.01) return;
		CraftMesh[] all = panels(n);
		// 畳んだ束から、左右へじゃばらに開く
		double fold = 86 - 66 * open, step = Math.cos(Math.toRadians(fold)), stretch = open > 0.98 ? 1 / Math.max(0.01, step) : 1;
		double[] f = mul(frame(), scale(1 + (stretch - 1) * ease((open - 0.6) / 0.4), 0.35 + 0.65 * open, 1));
		double x = -n * step / 2, deep = Math.sin(Math.toRadians(fold));
		for (int i = 0; i < n; i++) {
			double jolt = 0;
			for (double[] b : p.bites) if (b[0] < 10) jolt += 7 * Math.sin(b[0] * 1.9) * (1 - b[0] / 10);
			boolean up = i % 2 == 0;
			a.put(all[i], f, move(x + i * step, 0, up ? -deep / 2 : deep / 2), ry(up ? -fold : fold), rx(jolt));
		}
		double[] m = frame();
		if (t < 14) {
			// 開き切った時に、箔の光が端から端へ走る
			double k = clamp((t - 4) / 9), s = (k * 2 - 1) * (n / 2.0);
			for (int i = -1; i <= 1; i += 2) a.beam(CraftMesh.apply(m, s, 0.1, i * 0.5), CraftMesh.apply(m, s + 0.5, 2.95, i * 0.5), 0.16, argb(0xFFF0C0, 0), argb(0xFFF0C0, 0.8 * Math.sin(Math.PI * k)));
			for (int i = 0; i < 10; i++) {
				double b = (i - 4.5) * n / 10, r = 0.4 + 0.12 * t;
				double[] q = CraftMesh.apply(m, b, 0.06, i % 2 == 0 ? r : -r), o = CraftMesh.apply(m, b, 0.06, i % 2 == 0 ? r * 0.4 : -r * 0.4);
				a.beam(o, q, 0.05, argb(SNOW, 0), argb(SNOW, 0.45 * (1 - t / 14)));
			}
		}
		// 受けた所に、木組みの火花と輪
		for (double[] b : p.bites) if (b[0] < 10) {
			double k = b[0] / 10;
			a.star(v(b[1], b[2], b[3]), 1.1 * (1 - k), 0xFFE0A0, 1 - k);
			for (int i = 0; i < 8; i++) {
				double e = i * 0.785;
				double[] d = CraftMesh.apply(mul(ry(p.points[1][0] > 0.5 ? 0 : 90)), Math.cos(e), Math.sin(e), 0);
				a.beam(v(b[1] + d[0] * k, b[2] + d[1] * k, b[3] + d[2] * k), v(b[1] + d[0] * (k + 0.35), b[2] + d[1] * (k + 0.35), b[3] + d[2] * (k + 0.35)), 0.035, argb(GOLD, 0), argb(GOLD, 0.9 * (1 - k)));
			}
		}
		// 足元の、通さない印
		double beat = 0.3 + 0.12 * Math.sin(t * 0.15);
		a.beam(CraftMesh.apply(m, -n / 2.0, 0.04, 0), CraftMesh.apply(m, n / 2.0, 0.04, 0), 0.22, argb(GOLD, beat * open), argb(GOLD, beat * open));
	}

	private void ruin() {
		int n = (int) p.size * 2 + 1;
		double[] f = frame();
		CraftMesh[] all = panels(n);
		for (int i = 0; i < n; i++) {
			double s = Math.max(0, t - 1 - rnd(6, i) * 4), fall = Math.min(84, s * s * 1.1), k = clamp((p.ticks - t) / 7);
			if (k > 0) a.put(all[i], f, move(i - n / 2.0, 0, 0), rx(i % 2 == 0 ? fall : -fall), rz(6 * (rnd(3, i) - 0.5) * s * 0.3), scale(k));
		}
		for (int i = 0; i < 26; i++) {
			double b = i * 2.4, o = (0.06 + 0.12 * rnd(1, i)) * t, y = 1.6 * rnd(2, i) + (0.1 + 0.18 * rnd(4, i)) * t - 0.018 * t * t;
			if (y > -0.1) a.put(i % 3 == 0 ? CHIP_G : i % 3 == 1 ? CHIP : CHIP_L, f, move((rnd(5, i) - 0.5) * n + Math.cos(b) * o, y, Math.sin(b) * o * 1.5), ry(i * 40 + t * 20), rx(i * 27 + t * 25), scale(clamp((p.ticks - t) / 8)));
		}
	}

	private static final CraftMesh CHIP = new CraftMesh().box(KEYAKI, 0, 0, 0, 0.07, 0.06, 0.42), CHIP_L = new CraftMesh().box(LACQUER, 0, 0, 0, 0.06, 0.06, 0.5), CHIP_G = new CraftMesh().box(LEAF, 0, 0, 0, 0.26, 0.02, 0.2);

	// ===== まきびし =====

	private static final CraftMesh SPIKE = spike();

	private static CraftMesh spike() {
		CraftMesh m = new CraftMesh().ball(6, 0, 0.1, 0, 0.07, 0.07, 0.07, GOLD);
		double[][] d = {{0, 0.34, 0}, {0.2, -0.1, 0}, {-0.1, -0.1, 0.18}, {-0.1, -0.1, -0.18}};
		for (double[] q : d) m.rope(4, 0.05, 0.006, new double[][] {v(0, 0.1, 0), v(q[0], 0.1 + q[1], q[2])}, STEEL, 0x969EA6);
		return m;
	}

	private static final CraftMesh PEG = new CraftMesh().box(KEYAKI, 0, 0.32, 0, 0.12, 0.64, 0.12).box(VERMIL, 0, 0.52, 0, 0.15, 0.08, 0.15).box(GOLD, 0, 0.66, 0, 0.16, 0.05, 0.16);

	private double floorAt(double x, double z, double other) {
		CraftMath.Cell e = p.cells == null ? null : p.cells.get(CraftMath.key((int) Math.floor(x), (int) Math.floor(z)));
		return p.cells == null ? other : e == null ? Double.NaN : e.y();
	}

	private void spikes() {
		double[] c = p.points[0];
		double out = clamp((p.ticks - t) / 8);
		int n = (int) Math.min(150, p.size * p.size * 3.4);
		for (int i = 0; i < n; i++) {
			double b = i * 2.399963, r = Math.sqrt((i + 0.5) / n) * (p.size - 0.3), x = c[0] + Math.cos(b) * r, z = c[2] + Math.sin(b) * r, y = floorAt(x, z, c[1]);
			if (Double.isNaN(y)) continue;
			double k = clamp((t - rnd(3, i) * 2) / 7);
			// からくり仕掛けで、波を打って起き上がる
			double wave = 0.75 + 0.25 * Math.sin(t * 0.18 - r * 1.3), px = c[0] + (x - c[0]) * k, pz = c[2] + (z - c[2]) * k, py = y + 4 * k * (1 - k) * 1.5 + (1 - k) * 0.9;
			a.put(SPIKE, move(px, py, pz), ry(i * 77 + (1 - k) * t * 40), rx((1 - k) * t * 50), scale((0.85 + 0.35 * rnd(4, i)) * out, (0.9 + 0.35 * rnd(4, i)) * out * wave, (0.85 + 0.35 * rnd(4, i)) * out));
			if (k >= 1 && (i * 7 + (int) (t / 2)) % 46 == 0) a.star(v(px, py + 0.36, pz), 0.3, 0xE8F4FF, 0.9 * out);
		}
		// 縄張りの杭と縄
		int pegs = (int) Math.max(8, p.size * 2.2);
		double[] o = null;
		for (int i = 0; i <= pegs; i++) {
			double b = Math.PI * 2 * i / pegs, x = c[0] + Math.cos(b) * p.size, z = c[2] + Math.sin(b) * p.size, y = floorAt(x, z, c[1]), k = ease((t - 2) / 6) * out;
			if (Double.isNaN(y) || k <= 0.01) {
				o = null;
				continue;
			}
			if (i < pegs) a.put(PEG, move(x, y, z), scale(k));
			double[] q = {x, y + 0.5 * k, z};
			if (o != null) a.string(o, q, 0.09, 0.022, ROPE);
			o = q;
		}
		a.ring(c[0], c[1] + 0.05, c[2], p.size - 0.35, p.size, argb(0xC8D8E8, 0), argb(0xC8D8E8, 0.35 * out));
		if (t > 6 && t < 14) a.fence(c[0], c[1] + 0.05, c[1] + 0.6, c[2], p.size * (t - 6) / 8, p.size * (t - 6) / 8, argb(0xE8F4FF, 0.6 * (1 - (t - 6) / 8)), argb(0xE8F4FF, 0));
		// 踏んだ人形の足を、下から突く筋
		for (CraftArt.Body b : p.near) {
			if (Math.hypot(b.x() - c[0], b.z() - c[2]) > p.size + 0.3) continue;
			double beat = (t % 20) / 20;
			for (int i = 0; i < 5; i++) {
				double e = i * 1.257 + 0.5, r = b.wide() * 0.45 + 0.08;
				a.beam(v(b.x() + Math.cos(e) * r, b.y(), b.z() + Math.sin(e) * r), v(b.x() + Math.cos(e) * r * 1.35, b.y() + 0.3 + 0.6 * beat, b.z() + Math.sin(e) * r * 1.35), 0.035, argb(0xFFFFFF, 0.95 * (1 - beat)), argb(0xFF7050, 0));
			}
			a.ring(b.x(), b.y() + 0.07, b.z(), b.wide() * 0.5, b.wide() * 0.6 + 0.35, argb(0xFF6040, 0.7 * (1 - beat)), argb(0xFF6040, 0));
		}
	}

	// ===== 太鼓 =====

	/** 皮に描いた、三つの歯車の紋。 */
	private static int crest(double x, double y) {
		double r = Math.hypot(x, y);
		if (r > 0.86) return VERMIL;
		if (r > 0.79) return INK;
		for (int i = 0; i < 3; i++) {
			double b = Math.PI * 2 * i / 3 + Math.PI / 2, dx = x - Math.cos(b) * 0.36, dy = y - Math.sin(b) * 0.36, q = Math.hypot(dx, dy), e = Math.atan2(dy, dx);
			if (q < 0.09) return VERMIL;
			if (q > 0.14 && q < (Math.cos(e * 8) > 0 ? 0.31 : 0.25)) return INK;
		}
		return SKIN;
	}

	/** 胴は z 向き。半径1が基準。 */
	private static final CraftMesh BARREL = barrel(), STAND = stand(), MALLET = new CraftMesh().box(KEYAKI, 0, 0.42, 0, 0.09, 0.84, 0.09).at(move(0, 0.86, 0)).ball(8, 0, 0, 0, 0.16, 0.13, 0.13, SKIN, 0xE0CFA6).at().box(GOLD, 0, 0.72, 0, 0.12, 0.05, 0.12).ball(8, 0, 0, 0, 0.13, 0.13, 0.13, GOLD, 0xCF9A34);

	private static CraftMesh barrel() {
		CraftMesh m = new CraftMesh().at(rx(90)).lathe(20, 0, 0, 0, new double[][] {{-0.62, 0.86}, {-0.5, 0.93}, {-0.2, 1.03}, {0.2, 1.03}, {0.5, 0.93}, {0.62, 0.86}}, VERMIL, 0xA83226, VERMIL, 0xC44436);
		m.lathe(20, 0, 0, 0, new double[][] {{-0.08, 1.045}, {0.08, 1.045}}, GOLD, 0xCF9A34);
		for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 20; i++) {
			double b = Math.PI * 2 * i / 20;
			m.at().box(GOLD, Math.cos(b) * 0.91, Math.sin(b) * 0.91, s * 0.52, 0.08, 0.08, 0.07);
		}
		for (int s = -1; s <= 1; s += 2) {
			int side = s;
			m.at().sheet(22, 22, (u, w) -> v((u * 2 - 1) * 0.87 * side, (w * 2 - 1) * 0.87, side * 0.625), (u, w) -> Math.hypot(u * 2 - 1, w * 2 - 1) > 1 ? 0 : crest((u * 2 - 1) * side, w * 2 - 1));
		}
		return m.at();
	}

	private static CraftMesh stand() {
		CraftMesh m = new CraftMesh();
		for (int s = -1; s <= 1; s += 2) {
			m.box(LACQUER, s * 0.8, 0.09, 0, 0.2, 0.18, 1.7).box(GOLD, s * 0.8, 0.09, 0.86, 0.22, 0.2, 0.06).box(GOLD, s * 0.8, 0.09, -0.86, 0.22, 0.2, 0.06);
			for (int z = -1; z <= 1; z += 2) m.at(move(s * 0.86, 0.75, z * 0.4), rx(z * 14)).box(LACQUER, 0, 0, 0, 0.14, 1.3, 0.16).at();
			m.box(VERMIL, s * 0.86, 1.36, 0, 0.18, 0.14, 1.0);
			// ばちを動かす歯車箱
			m.box(KEYAKI, s * 1.28, 1.0, 0.62, 0.34, 0.42, 0.34).box(GOLD, s * 1.28, 1.0, 0.8, 0.24, 0.24, 0.04).box(LACQUER, s * 1.28, 0.42, 0.62, 0.16, 0.8, 0.16);
		}
		// 上の飾り。炎の形の透かし
		for (int i = -3; i <= 3; i++) m.box(i % 2 == 0 ? GOLD : VERMIL, i * 0.2, 2.36 + 0.24 * (1 - Math.abs(i) / 4.0), 0, 0.17, 0.5 * (1.2 - Math.abs(i) * 0.2), 0.09, 0.2);
		return m;
	}

	private void drum() {
		double[] c = p.points[0];
		double yaw = p.points.length > 1 ? p.points[1][0] : 0, in = ease(t / 6), out = clamp((p.ticks - t) / 7), k = in * out;
		if (k <= 0.01) return;
		int gap = SkillMath.DRUM_GAP;
		double beat = (t - 10 + gap) % gap, thump = beat < 8 && t > 9 ? Math.exp(-beat * 0.5) * Math.cos(beat * 2.2) : 0;
		// 上から落ちて、弾んで据わる
		double drop = (1 - in) * 2.2 + (t > 6 && t < 12 ? 0.08 * Math.sin((t - 6) * 1.05) : 0);
		double[] m = mul(move(c[0], c[1] + drop, c[2]), ry(-yaw), scale(k));
		a.put(STAND, m);
		a.put(BARREL, m, move(0, 1.28, 0), scale(0.95 * (1 + 0.05 * thump), 0.95 * (1 + 0.05 * thump), 0.95 * (1 - 0.1 * thump)));
		boolean right = (int) ((t - 10 + gap) / gap) % 2 == 0;
		for (int s = -1; s <= 1; s += 2) {
			// 打つ側のばちを大きく引いて、皮へ振り下ろす
			boolean mine = s > 0 == right;
			double back = mine ? 1 - Math.exp(-beat * 0.35) : clamp(beat / gap) < 0.6 ? 0.75 : 0.75 + 0.25 * clamp((beat / gap - 0.6) / 0.3);
			if (!mine && beat > gap - 4) back = clamp((gap - beat) / 4);
			a.put(MALLET, m, move(s * 1.28, 1.02, 0.86), ry(-s * 62), rx(20 - 62 * back), rz(s * 40));
		}
		if (t < 9.5) return;
		// 音の波。皮と同じ紋の輪が床を走る
		double s = beat;
		if (s < 13) {
			double w = p.size * (1 - Math.pow(1 - s / 13, 2)), f = 1 - s / 13;
			a.fence(c[0], c[1] + 0.05, c[1] + 1.5 * f + 0.2, c[2], w, w * 0.96, argb(0xFFD890, 0.7 * f), argb(0xE8473F, 0));
			a.ring(c[0], c[1] + 0.06, c[2], Math.max(0, w - 1.6), w, argb(0xE8473F, 0), argb(0xFFD890, 0.6 * f));
			a.ring(c[0], c[1] + 0.07, c[2], Math.max(0, w * 0.6 - 0.2), w * 0.6, argb(0xFFF0C8, 0.6 * f), argb(0xFFF0C8, 0.6 * f));
			for (int i = 0; i < 14; i++) {
				double b = Math.PI * 2 * i / 14 + (right ? 0 : 0.22);
				double[] o = null;
				for (int j = 0; j <= 4; j++) {
					double e = b + (j - 2) * 0.05, q = w - 0.35 + 0.35 * Math.cos((j - 2) * 0.8);
					double[] n = {c[0] + Math.cos(e) * q, c[1] + 0.5 + 0.5 * f, c[2] + Math.sin(e) * q};
					if (o != null) a.beam(o, n, 0.05, argb(GOLD, 0.9 * f), argb(GOLD, 0.9 * f));
					o = n;
				}
			}
			double[] face = CraftMesh.apply(m, 0, 1.28, 0.75);
			if (s < 4) a.star(face, 1.4 * (1 - s / 4), 0xFFE8B0, 1 - s / 4);
		}
		a.ring(c[0], c[1] + 0.05, c[2], p.size - 0.12, p.size, argb(0xFFD890, 0.3 * out), argb(0xFFD890, 0.3 * out));
	}

	// ===== 大黒柱 =====

	/** 柱の根元と柱頭の細工。胴は高さに合わせて伸ばす。 */
	private static final CraftMesh FOOT = new CraftMesh().lathe(12, 0, 0, 0, new double[][] {{0, 1.0}, {0.18, 0.98}, {0.3, 0.8}, {0.3, 0}}, STONE, 0x7E7A74, 0x96928A)
		.lathe(16, 0, 0, 0, new double[][] {{0.28, 0.6}, {0.34, 0.64}, {0.62, 0.6}, {0.66, 0.56}}, GOLD, 0xCF9A34);
	private static final CraftMesh SHAFT = new CraftMesh().lathe(16, 0, 0, 0, new double[][] {{0, 0.53}, {0.25, 0.54}, {0.5, 0.53}, {0.75, 0.52}, {1, 0.51}}, KEYAKI, KEYAKI_B, KEYAKI_C, KEYAKI, 0x9E6636);
	private static final CraftMesh CROWN = crown(), BAND = new CraftMesh().lathe(16, 0, 0, 0, new double[][] {{-0.09, 0.545}, {-0.06, 0.58}, {0.06, 0.58}, {0.09, 0.545}}, GOLD, 0xCF9A34), KNOT = knot();

	private static CraftMesh crown() {
		CraftMesh m = new CraftMesh().box(KEYAKI_C, 0, -0.1, 0, 1.2, 0.24, 1.2, 1.15);
		// 斗と肘木を交互に積む
		for (int i = 0; i < 2; i++) {
			double w = 1.9 + i * 0.7, y = -0.82 + i * 0.36;
			m.box(KEYAKI, 0, y, 0, w, 0.18, 0.24).box(KEYAKI, 0, y, 0, 0.24, 0.18, w);
			for (int s = -1; s <= 1; s += 2) m.box(KEYAKI_C, s * (w / 2 - 0.15), y + 0.17, 0, 0.32, 0.16, 0.32, 1.2).box(KEYAKI_C, 0, y + 0.17, s * (w / 2 - 0.15), 0.32, 0.16, 0.32, 1.2)
				.box(GOLD, s * w / 2, y, 0, 0.05, 0.2, 0.26).box(GOLD, 0, y, s * w / 2, 0.26, 0.2, 0.05);
		}
		return m;
	}

	/** 太い縄と、垂らした紙。 */
	private static CraftMesh knot() {
		CraftMesh m = new CraftMesh();
		for (int s = 0; s < 2; s++) {
			double[][] q = new double[33][];
			for (int i = 0; i <= 32; i++) {
				double b = Math.PI * 2 * i / 32, e = i * 1.6 + s * Math.PI, r = 0.66 + 0.07 * Math.cos(e);
				q[i] = v(Math.cos(b) * r, 0.07 * Math.sin(e) - 0.1 * Math.max(0, Math.sin(b)), Math.sin(b) * r);
			}
			m.rope(6, 0.1, 0.1, q, ROPE, 0xC4A86C);
		}
		for (int i = 0; i < 6; i++) {
			double b = Math.PI * 2 * i / 6 + 0.26;
			m.at(move(Math.cos(b) * 0.76, -0.12, Math.sin(b) * 0.76), ry(90 - Math.toDegrees(b)));
			for (int j = 0; j < 4; j++) m.box(SNOW, (j % 2 == 0 ? -0.05 : 0.05), -0.1 - j * 0.15, 0.02 * j, 0.16, 0.16, 0.015);
			m.rope(5, 0.05, 0.02, new double[][] {v(0.2, 0, 0), v(0.21, -0.25, 0.02), v(0.2, -0.45, 0)}, ROPE);
		}
		return m.at();
	}

	private void pillar() {
		double[] c = p.points[0];
		double land = p.points[1][0], top = p.points[1][1], down = clamp(t / land), fall = (1 - down * down) * (top + 3), sink = ease((t - p.ticks + 12) / 12), s = t - land;
		double[] m = move(c[0], c[1] + fall - sink * (top + 0.6), c[2]);
		double shake = s > 0 && s < 8 ? 0.05 * Math.sin(s * 4) * (1 - s / 8) : 0;
		double[] body = mul(m, move(shake, 0, 0));
		a.put(FOOT, body);
		a.put(SHAFT, body, move(0, 0.3, 0), scale(1, Math.max(1, top - 1.1), 1));
		a.put(CROWN, body, move(0, top, 0));
		a.put(BAND, body, move(0, 1.15, 0));
		a.put(BAND, body, move(0, Math.max(2, top - 1.4), 0));
		a.put(KNOT, body, move(0, 1.95, 0));
		if (s < 0) {
			// 落ちる所の影と、引き合う筋
			a.ring(c[0], c[1] + 0.05, c[2], 0.2, 1 + 1.2 * (1 - down), argb(0xFFC060, 0.6 * down), argb(0xFFC060, 0));
			for (int i = 0; i < 6; i++) {
				double b = i * 1.05;
				a.beam(v(c[0] + Math.cos(b) * 0.8, c[1] + fall + 0.5, c[2] + Math.sin(b) * 0.8), v(c[0] + Math.cos(b) * 0.8, c[1] + fall + 3, c[2] + Math.sin(b) * 0.8), 0.05, argb(0xFFE8B0, 0.7), argb(0xFFE8B0, 0));
			}
			return;
		}
		double r = p.size, out = 1 - sink;
		if (s < 16) {
			double k = s / 16, e = 1 - (1 - k) * (1 - k);
			a.fence(c[0], c[1] + 0.05, c[1] + 2.4 * (1 - k), c[2], r * e, r * e * 0.95, argb(0xFFE0A0, 0.8 * (1 - k)), argb(0xD87F22, 0));
			a.ring(c[0], c[1] + 0.06, c[2], r * e * 0.4, r * e, argb(0xFFE0A0, 0), argb(0xFFE0A0, 0.7 * (1 - k)));
			if (s < 5) a.star(v(c[0], c[1] + 0.6, c[2]), 3.4 * (1 - s / 5), 0xFFF0C8, 1 - s / 5);
			for (int i = 0; i < 20; i++) {
				// 跳ね上がる木端と敷石のかけら
				double b = i * 2.4, o = 0.8 + (0.1 + 0.16 * rnd(1, i)) * s, y = (0.16 + 0.24 * rnd(2, i)) * s - 0.022 * s * s;
				if (y > 0) a.put(i % 2 == 0 ? CHIP : ROCK, move(c[0] + Math.cos(b) * o, c[1] + y, c[2] + Math.sin(b) * o), ry(i * 40 + s * 20), rx(s * 26 + i * 31), scale(1.2 * (1 - k)));
			}
			for (int i = 0; i < 9; i++) {
				// 床を走るひび
				double b = i * 0.698 + 0.2;
				double[] o = v(c[0] + Math.cos(b) * 0.9, c[1] + 0.07, c[2] + Math.sin(b) * 0.9);
				for (int j = 1; j <= 5; j++) {
					double q = 0.9 + (r * 0.7 - 0.9) * j / 5 * e, d = b + 0.13 * (rnd(i, j) - 0.5) * j;
					double[] n = {c[0] + Math.cos(d) * q, c[1] + 0.07, c[2] + Math.sin(d) * q};
					a.beam(o, n, 0.05 * (1 - j / 7.0), argb(0xFFD080, 0.9 * (1 - k)), argb(0xFFD080, 0.9 * (1 - k)));
					o = n;
				}
			}
		}
		// 守りの広さ。床に組子の紋が灯り、縁に低い光の垣が立つ
		double k = clamp((s - 5) / 10) * out, breathe = 0.75 + 0.25 * Math.sin(t * 0.09);
		if (k <= 0) return;
		a.ring(c[0], c[1] + 0.05, c[2], r - 0.16, r, argb(GOLD, 0.65 * k), argb(GOLD, 0.65 * k));
		a.fence(c[0], c[1] + 0.05, c[1] + 0.8, c[2], r, r, argb(0xFFD890, 0.3 * k * breathe), argb(0xFFD890, 0));
		int n = 12;
		for (int i = 0; i < n; i++) {
			double b = Math.PI * 2 * i / n + t * 0.002, d = Math.PI * 2 * (i + 1) / n + t * 0.002, mid = (b + d) / 2;
			double[] in0 = {c[0] + Math.cos(b) * r * 0.45, c[1] + 0.055, c[2] + Math.sin(b) * r * 0.45}, in1 = {c[0] + Math.cos(d) * r * 0.45, c[1] + 0.055, c[2] + Math.sin(d) * r * 0.45};
			double[] tip = {c[0] + Math.cos(mid) * r * 0.97, c[1] + 0.055, c[2] + Math.sin(mid) * r * 0.97}, hub = {c[0] + Math.cos(mid) * 1.1, c[1] + 0.055, c[2] + Math.sin(mid) * 1.1};
			int line = argb(0xFFD890, 0.34 * k * breathe);
			a.beam(in0, tip, 0.035, line, line);
			a.beam(in1, tip, 0.035, line, line);
			a.beam(in0, hub, 0.035, line, line);
			a.beam(in1, hub, 0.035, line, line);
			a.beam(in0, in1, 0.035, line, line);
		}
		for (int i = 0; i < 16; i++) {
			// 治しの光の葉が昇る
			double f = (t * 0.016 + i / 16.0) % 1, b = i * 2.4 + t * 0.01, q = 1.1 + (r - 1.6) * rnd(9, i);
			a.star(v(c[0] + Math.cos(b) * q, c[1] + 0.2 + 1.9 * f, c[2] + Math.sin(b) * q), 0.17, blend(0xA8F0A0, 0xFFE8A0, f), 0.9 * k * Math.sin(Math.PI * f));
		}
		if (p.owner != null && Math.hypot(p.owner.x() - c[0], p.owner.z() - c[2]) < r) {
			double f = (t % 20) / 20;
			a.ring(p.owner.x(), p.owner.y() + 0.08 + 1.6 * f, p.owner.z(), 0.5, 0.62, argb(0xA8F0A0, 0), argb(0xA8F0A0, 0.55 * k * (1 - f)));
		}
	}

	private static final CraftMesh ROCK = new CraftMesh().box(STONE, 0, 0, 0, 0.2, 0.16, 0.24, 0.7);
}
