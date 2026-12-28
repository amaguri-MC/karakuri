package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;

/** 火床の鋳造所の部屋（MC非依存）。煤けた煉瓦と錆びた鉄、明かりは溶けた真鍮。 */
final class FoundryArt extends RoomArt {
	FoundryArt(Brush b, int room) {
		super(b, room, Stage.FOUNDRY);
	}

	@Override
	void draw(RoomKind kind) {
		switch (kind) {
			case F_GATE -> gate();
			case F_RIVER -> river();
			case F_HAMMER -> hammers();
			case F_CUPOLA -> cupola();
			case F_CHIMNEY -> chimney();
			case F_CATWALK -> catwalk();
			case F_CRANE -> crane();
			case F_SLAG -> slag();
			case F_BELL -> bell();
			case F_MOLD -> molds();
			case F_BELT -> belts();
			case F_COAL -> coal();
			case F_QUENCH -> quench();
			case F_FORGE -> forges();
			case F_SAND -> sand();
			case F_PIPE -> pipes();
			case F_OFFICE -> office();
			case F_LOCKER -> lockers();
			case F_BELLOWS -> bellows();
			case F_WORK -> bench();
			case F_BOSS -> lair();
			default -> super.draw(kind);
		}
	}

	// ===== 部品 =====

	/** 煤の腰壁・煉瓦・錆びた鉄帯。柱は鉄骨、天井は小屋組み。 */
	private void works(Mat floor, Mat upper) {
		shell(floor, SOOT, upper, RUST, CINDER);
		for (int i = 0; i < b.W * b.D / 9; i++) {
			int x = 1 + r.nextInt(X - 1), z = 1 + r.nextInt(Z - 1);
			if (b.get(x, 0, z) == floor) b.s(x, 0, z, new Mat[] {CINDER, DEEPTILE, TUFF}[r.nextInt(3)]);
		}
	}

	/** 鉄骨の小屋組み（x に渡す）。 */
	private void truss(int step) {
		if (T < 9) {
			for (int z = step / 2 + 1; z < Z; z += step) b.f(1, T - 1, z, X - 1, T - 1, z, RUST);
			return;
		}
		for (int z = step / 2 + 1; z < Z; z += step) {
			b.f(1, T - 1, z, X - 1, T - 1, z, RUST);
			b.f(1, T - 4, z, X - 1, T - 4, z, GIRDER);
			for (int x = 3; x < X - 2; x++) {
				int k = Math.floorMod(x, 6);
				if (k < 4) b.s(x, T - 2 - (k < 2 ? k : 3 - k), z, IRONBARS);
			}
		}
	}

	private void molten(int x0, int z0, int x1, int z1) {
		b.f(x0, 0, z0, x1, 0, z1, MOLTEN);
	}

	/** 吊った取鍋。y は底。 */
	private void ladle(int x, int y, int z, int top) {
		for (int dy = 0; dy < 4; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			int q = Math.abs(dx) + Math.abs(dz);
			if (q > 3 || dy == 0 && q > 2) continue;
			boolean wall = dy == 0 || Math.max(Math.abs(dx), Math.abs(dz)) == 2 || q == 3;
			b.s(x + dx, y + dy, z + dz, wall ? dy == 3 ? RUST : SOOT : dy == 3 ? MOLTEN : SOOT);
		}
		for (int s = -2; s <= 2; s += 4) b.f(x + s, y + 4, z, x + s, y + 6, z, IRONBARS);
		b.f(x - 2, y + 7, z, x + 2, y + 7, z, GIRDER);
		b.f(x, y + 8, z, x, top, z, CHAIN);
	}

	/** 壁の炉口。d は壁のある向き（0=北 2=南）。 */
	private void mouth(int x, int d, int w) {
		int z = d == 0 ? 1 : Z - 1, back = d == 0 ? 0 : Z;
		b.f(x - 1, 1, z, x + w, w + 1, z, BRICK);
		b.f(x, 1, z, x + w - 1, w, z, AIR);
		b.f(x, 1, back, x + w - 1, w, back, SHROOM);
		b.f(x, 1, z, x + w - 1, w, z, IRONBARS);
		b.f(x - 1, w + 2, z, x + w, w + 2, z, RUST);
	}

	private void stack(int x, int z, int y1) {
		b.f(x, 1, z, x + 1, y1, z + 1, MUD);
		for (int y = 4; y < y1; y += 5) b.f(x, y, z, x + 1, y, z + 1, RUST);
	}

	/** 積んだ地金。 */
	private void ingots(int x, int z, int n) {
		for (int y = 0; y < n; y++) b.f(x + y % 2, 1 + y, z, x + 2 - y % 2, 1 + y, z + 1, y == n - 1 ? BRASS : COPPER);
	}

	private void hangLamp(int x, int y, int z) {
		b.f(x, y + 1, z, x, T - 1, z, CHAIN);
		b.s(x, y, z, BULB);
	}

	private void coalHeap(int x, int z, int radius) {
		for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
			int h = (int) Math.round(radius - Math.hypot(dx, dz) + r.nextDouble() * 0.6 - 0.2);
			int px = x + dx, pz = z + dz;
			if (h <= 0 || px < 1 || pz < 1 || px >= X || pz >= Z) continue;
			b.f(px, 1, pz, px, h, pz, COAL);
		}
	}

	private void cart(int x, int z, boolean alongX, Mat load) {
		int w = alongX ? 3 : 2, d = alongX ? 2 : 3;
		b.f(x, 1, z, x + w - 1, 1, z + d - 1, SOOT);
		b.f(x, 2, z, x + w - 1, 2, z + d - 1, load);
	}

	private void track(int x0, int z0, int x1, int z1, boolean alongX) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (b.get(x, 1, z) == AIR && b.get(x, 0, z).standable()) b.s(x, 1, z, RAILBAR, alongX ? 1 : 0);
	}

	// ===== 大部屋 =====

	private void gate() {
		works(DEEPTILE, MUD);
		b.checker(1, 1, X - 1, Z - 1, 0, 3, DEEPTILE, CINDER);
		// 荷車の通る鉄の巻き戸（外へは開かない）
		b.f(5, 1, 0, 18, 10, 0, RUST);
		for (int y = 1; y <= 8; y++) b.f(6, y, 0, 17, y, 0, y % 2 == 0 ? IRON : SMOOTH);
		b.f(6, 9, 0, 17, 9, 0, BRASS);
		b.disc(12, 7, 3.6, 0, BRASS);
		b.disc(12, 7, 2.9, 0, SOOT);
		b.f(11, 0, 6, 12, 0, 7, EXIT);
		track(8, 1, 8, 13, false);
		track(15, 1, 15, 13, false);
		// 奥の事務台と、横へ登る階段
		b.f(1, 8, 17, X - 1, 8, Z - 1, GRATE);
		b.f(1, 7, 17, X - 1, 7, 17, TOP_SOOT);
		b.flight(4, 14, 1, 3, 1, 8, ST_SOOT, null);
		b.f(12, 8, 14, 14, 8, 16, GRATE);
		rail(1, 17, 11, 17, 9, BARS);
		rail(15, 14, 15, 17, 9, BARS);
		rail(12, 13, 14, 13, 9, BARS);
		rail(16, 17, X - 1, 17, 9, BARS);
		for (int x : new int[] {1, 8, 15, X - 1}) {
			b.f(x, 1, 17, x, 7, 17, GIRDER);
			b.f(x, 9, 17, x, T - 1, 17, GIRDER);
		}
		// 頭上の天井走行の滑車と、吊った取鍋
		for (int x : new int[] {6, 17}) b.f(x, T - 2, 1, x, T - 2, Z - 1, GIRDER);
		b.f(1, T - 3, 10, X - 1, T - 3, 10, RUST);
		gear(12, T - 3, 11.2, 2, 4, 24);
		b.f(18, 10, 10, 18, T - 4, 10, CHAIN);
		b.f(17, 8, 9, 19, 9, 11, SOOT);
		b.s(18, 9, 10, SHROOM);
		ingots(19, 5, 3);
		ingots(18, 11, 4);
		crates(3, 7, 1, 2);
		coalHeap(3, 1, 2);
		for (int[] l : new int[][] {{5, 6}, {18, 6}, {12, 13}}) hangLamp(l[0], 9, l[1]);
		b.s(12, 7, 21, BULB);
		focus(17, 1, 8);
	}

	/** 部屋を貫いて流れる真鍮の川。橋・高い張り出し・吊り荷の3つの渡り方。 */
	private void river() {
		works(SOOT, MUD);
		for (int x = 1; x < X; x++) {
			int s = (int) Math.round(1.6 * Math.sin(x * 0.28));
			b.f(x, 0, 11 + s, x, 0, 20 + s, CINDER);
			molten(x, 12 + s, x, 19 + s);
		}
		// 川の出入り口：鉄の水門
		for (int x : new int[] {0, X}) {
			b.f(x, 1, 10, x, 7, 21, BRICK);
			b.f(x, 1, 12, x, 5, 19, SHROOM);
			b.f(x == 0 ? 1 : X - 1, 3, 11, x == 0 ? 1 : X - 1, 6, 20, IRONBARS);
		}
		for (int x : new int[] {8, 28}) {
			b.f(x, 0, 9, x + 3, 0, 22, GRATE);
			for (int px : new int[] {x - 1, x + 4}) b.f(px, 1, 10, px, 1, 21, BARS);
		}
		ledges(8, GRATE, BARS, TOP_SOOT);
		climb(true, 8, 0, ST_SOOT, GRATE, BARS);
		climb(false, Z - 8, 0, ST_SOOT, GRATE, BARS);
		b.f(18, 8, 5, 21, 8, Z - 5, GRATE);
		b.f(17, 9, 5, 17, 9, Z - 5, BARS);
		b.f(22, 9, 5, 22, 9, Z - 5, BARS);
		b.f(18, 9, 4, 21, 9, 4, AIR);
		b.f(18, 9, Z - 4, 21, 9, Z - 4, AIR);
		for (int x : new int[] {17, 22}) for (int z : new int[] {8, 23}) b.f(x, 1, z, x, 7, z, GIRDER);
		for (int x : new int[] {13, 26}) {
			b.f(x - 1, 9, 4, x + 1, 9, 4, AIR);
			b.f(x - 1, 9, Z - 4, x + 1, 9, Z - 4, AIR);
			gadget(Kind.LOAD, x + 0.5, 8, 6.5, 0, T - 11, 1, 18, 2, x * 5);
		}
		// 注ぐ取鍋と、落ちる一筋
		ladle(33, 12, 15, T - 1);
		b.f(30, 13, 15, 30, 14, 15, MOLTEN);
		b.f(30, 1, 15, 30, 12, 15, MOLTEN);
		b.s(31, 14, 15, SOOT);
		stack(6, 1, 7);
		mouth(15, 0, 3);
		mouth(22, 2, 3);
		mouth(34, 0, 3);
		truss(9);
		gear(20, 18, 2, 2, 7, 18);
		gear(13.5, 16.5, 2, 2, 5, -26);
		pipeX(Z - 1, 13, 1, X - 1, COPPER);
		pipeX(Z - 1, 15, 1, X - 1, GIRDER);
		ingots(14, 26, 4);
		ingots(24, 7, 3);
		for (int[] l : new int[][] {{10, 7}, {30, 7}, {10, 25}, {30, 25}}) hangLamp(l[0], 14, l[1]);
		focus(16, 1, 8);
	}

	/** 上下する3本の大槌。落ちる前に火花が散る。 */
	private void hammers() {
		works(DEEPTILE, MUD);
		int i = 0;
		for (int x : new int[] {9, 19, 29}) {
			// 門の形の枠
			for (int px : new int[] {x - 4, x + 4}) {
				b.f(px, 1, 9, px, 17, 9, GIRDER);
				b.f(px, 1, 14, px, 17, 14, GIRDER);
				b.f(px, 17, 9, px, 17, 14, RUST);
				b.f(px, 1, 9, px, 1, 9, BRASS);
				b.f(px, 1, 14, px, 1, 14, BRASS);
			}
			b.f(x - 4, 18, 9, x + 4, 18, 14, RUST);
			b.f(x - 1, 17, 11, x + 1, 17, 12, CHISEL);
			// 金床と焼けた地金
			b.f(x - 2, 0, 10, x + 2, 0, 13, IRON);
			b.f(x - 1, 1, 11, x + 1, 1, 12, SMOOTH);
			b.s(x, 1, 11, SHROOM);
			gadget(Kind.HAMMER, x + 0.5, 2, 12, 1, 4.4, 1, 8, 1, i++ * 27);
			hazard(x - 3, 9, x + 3, 14);
			gear(x + 0.5, 19.8, 9, 2, 4, x == 19 ? -30 : 30);
		}
		// 炉口の列と、冷ます溝
		b.f(5, 0, 18, 34, 0, 21, CINDER);
		molten(6, 19, 33, 20);
		for (int x : new int[] {9, 25}) {
			b.f(x, 0, 18, x + 5, 0, 21, GRATE);
			b.f(x - 1, 1, 18, x - 1, 1, 21, BARS);
			b.f(x + 6, 1, 18, x + 6, 1, 21, BARS);
		}
		for (int x : new int[] {5, 18, 32}) mouth(x, 2, 3);
		// 北の見張り通路
		b.f(1, 8, 1, X - 1, 8, 5, GRATE);
		b.f(1, 7, 5, X - 1, 7, 5, TOP_SOOT);
		b.f(1, 9, 5, X - 1, 9, 5, BARS);
		b.flight(22, 6, 3, 2, 1, 8, ST_SOOT, null);
		b.f(13, 8, 6, 14, 8, 7, GRATE);
		b.f(13, 9, 5, 14, 9, 5, AIR);
		b.f(12, 9, 6, 12, 9, 7, BARS);
		b.f(13, 9, 8, 14, 9, 8, BARS);
		for (int x = 5; x < X; x += 10) b.f(x, 1, 5, x, 7, 5, GIRDER);
		pipeX(1, 13, 1, X - 1, COPPER);
		pipeX(1, 15, 1, X - 1, RUST);
		truss(11);
		ingots(2, 11, 4);
		ingots(35, 11, 3);
		crates(23, 1, 1, 2);
		for (int x : new int[] {4, 14, 24, 35}) {
			hangLamp(x, 12, 16);
			b.s(x, 7, 3, BULB);
		}
		focus(14, 1, 16);
	}

	/** まん中に立つ溶解炉。のぞき窓が光り、裾から真鍮が流れ出す。 */
	private void cupola() {
		works(SOOT, BRICK);
		b.disc(16, 16, 11, 0, DEEPTILE);
		b.disc(16, 16, 8.6, 0, RUST);
		for (int y = 1; y <= 24; y++) {
			double rad = y < 5 ? 6.4 : y < 18 ? 5.6 : 5.6 - (y - 17) * 0.45;
			b.disc(16, 16, rad, y, y % 6 == 0 ? RUST : y < 5 ? SOOT : MUD);
			if (y % 6 == 3) for (int d = 0; d < 4; d++) {
				int x = d == 1 ? 21 : d == 3 ? 10 : 15, z = d == 2 ? 21 : d == 0 ? 10 : 15;
				for (int k = 0; k < 2; k++) b.s(x + (d % 2 == 0 ? k : 0), y, z + (d % 2 == 1 ? k : 0), SHROOM);
			}
		}
		b.f(15, 25, 15, 16, T - 1, 16, RUST);
		// 南へ流れ出す湯道と鋳だまり
		b.f(14, 1, 21, 17, 3, 22, AIR);
		b.f(14, 0, 21, 17, 0, 25, CINDER);
		molten(15, 21, 16, 24);
		b.f(15, 1, 20, 16, 2, 20, SHROOM);
		b.f(12, 0, 25, 19, 0, 27, CINDER);
		molten(13, 25, 18, 26);
		b.f(14, 1, 23, 14, 1, 24, BARS);
		b.f(17, 1, 23, 17, 1, 24, BARS);
		ledges(8, GRATE, BARS, TOP_SOOT);
		ledges(16, GRATE, BARS, TOP_SOOT);
		climb(true, 9, 0, ST_SOOT, GRATE, BARS);
		climb(false, 22, 8, ST_SOOT, GRATE, BARS);
		climb(false, 9 + 9, 0, ST_SOOT, GRATE, BARS);
		// 炉へ渡る投入の橋
		b.f(14, 16, 5, 17, 16, 10, GRATE);
		b.f(14, 17, 4, 17, 17, 4, AIR);
		b.f(13, 17, 5, 13, 17, 10, BARS);
		b.f(18, 17, 5, 18, 17, 10, BARS);
		b.f(14, 17, 10, 17, 18, 10, SHROOM);
		b.f(14, 17, 9, 17, 17, 9, BARS);
		for (int x : new int[] {4, X - 4}) for (int z : new int[] {4, Z - 4}) b.f(x, 1, z, x, T - 1, z, GIRDER);
		gadget(Kind.STEAM, 26.5, 1, 26.5, 1, 14, 1, 0, 1, 0);
		b.f(26, 0, 26, 26, 0, 26, CHISEL);
		b.f(25, 8, 25, 28, 8, 28, GRATE);
		b.f(26, 8, 26, 26, 8, 26, AIR);
		gear(16, 27, 3, 2, 8, 16);
		gear(3, 12, 16, 0, 6, 22);
		ingots(8, 26, 3);
		coalHeap(24, 5, 2);
		for (int[] l : new int[][] {{8, 8}, {23, 8}, {8, 23}, {23, 23}}) hangLamp(l[0], 21, l[1]);
		for (int[] l : new int[][] {{2, 16}, {29, 16}, {16, 29}}) {
			b.s(l[0], 7, l[1], BULB);
			b.s(l[0], 15, l[1], BULB);
		}
		focus(8, 1, 21);
	}

	/** 煙突の内側。まん中の熱い風に乗れば一気に上がれる。 */
	private void chimney() {
		shell(SOOT, MUD, MUD, RUST, SOOT);
		for (int y = 1; y < T; y++) for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) {
			double q = Math.hypot(x - 11.5, z - 11.5);
			if (q > 14.2) b.s(x, y, z, y % 8 == 0 ? RUST : MUD);
		}
		spiral(2, ST_SOOT, GRATE, BARS, TOP_SOOT, BULB);
		b.disc(12, 12, 6.4, 0, CINDER);
		b.ring(10, 10, 13, 13, 0, GRATE);
		b.f(11, 0, 11, 12, 0, 12, CHISEL);
		gadget(Kind.GUST, 12, 1, 12, 1, 34, 1, 0, 1, 0);
		for (int[] c : new int[][] {{7, 7}, {16, 16}}) {
			molten(c[0], c[1], c[0] + 1, c[1] + 1);
			b.ring(c[0] - 1, c[1] - 1, c[0] + 2, c[1] + 2, 1, IRONBARS);
		}
		// 焼けた輪と、煙道の口
		for (int y : new int[] {12, 22, 28, 40}) for (int d = 0; d < 4; d++) {
			int c = 9 + r.nextInt(5);
			b.s(d == 1 ? X : d == 3 ? 0 : c, y, d == 2 ? Z : d == 0 ? 0 : c, SHROOM);
		}
		b.f(1, T - 6, 12, X - 1, T - 6, 12, GIRDER);
		b.f(12, T - 6, 1, 12, T - 6, Z - 1, GIRDER);
		b.f(9, T, 9, 14, T, 14, SKY);
		for (int x = 9; x <= 14; x += 5) b.f(x, T, 9, x, T, 14, GIRDER);
		gadget(Kind.SAIL, 12, T - 9, 12, 1, 10, 70, 0, 1, 0);
		b.f(12, T - 8, 12, 12, T - 7, 12, CHAIN);
		for (int[] l : new int[][] {{6, 17}, {17, 6}}) b.s(l[0], 1, l[1], BULB);
		focus(12, 1, 16);
	}

	/** 真鍮の池の上に渡した、細長い作業橋。 */
	private void catwalk() {
		works(SOOT, BRICK);
		b.f(1, 0, 7, X - 1, 0, 16, CINDER);
		molten(1, 8, X - 1, 15);
		b.f(18, 0, 7, 21, 0, 16, GRATE);
		for (int x : new int[] {17, 22}) b.f(x, 1, 8, x, 1, 15, BARS);
		// 橋：まん中の背骨と、両端の横木
		b.f(1, 8, 10, X - 1, 8, 13, GRATE);
		b.f(1, 9, 9, X - 1, 9, 9, BARS);
		b.f(1, 9, 14, X - 1, 9, 14, BARS);
		b.f(1, 8, 9, X - 1, 8, 9, TOP_SOOT);
		b.f(1, 8, 14, X - 1, 8, 14, TOP_SOOT);
		for (int x0 : new int[] {2, X - 5}) {
			b.f(x0, 8, 1, x0 + 3, 8, Z - 1, GRATE);
			b.f(x0, 9, 9, x0 + 3, 9, 14, AIR);
			for (int x : new int[] {x0 - 1, x0 + 4}) for (int z = 1; z < Z; z++) if (z < 9 || z > 14) b.s(x, 9, z, BARS);
		}
		// 岸からの階段
		b.flight(20, 5, 3, 2, 1, 8, ST_SOOT, null);
		b.f(6, 8, 5, 12, 8, 6, GRATE);
		b.f(6, 9, 5, 6, 9, 6, AIR);
		b.f(7, 9, 4, 12, 9, 4, BARS);
		b.f(7, 9, 7, 12, 9, 7, BARS);
		b.flight(19, Z - 6, 1, 2, 1, 8, ST_SOOT, null);
		b.f(27, 8, Z - 6, X - 6, 8, Z - 5, GRATE);
		b.f(X - 6, 9, Z - 6, X - 6, 9, Z - 5, AIR);
		b.f(27, 9, Z - 7, X - 7, 9, Z - 7, BARS);
		b.f(27, 9, Z - 4, X - 7, 9, Z - 4, BARS);
		// 吊り鎖と、さらに上の走行梁
		for (int x = 8; x < X - 5; x += 6) for (int z : new int[] {9, 14}) b.f(x, 10, z, x, T - 5, z, CHAIN);
		b.f(1, 17, 5, X - 1, 17, 5, GIRDER);
		b.f(1, 17, 18, X - 1, 17, 18, GIRDER);
		gadget(Kind.LOAD, 9.5, 14, 11.5, 0, 6, 1, 20, 0, 40);
		ladle(30, 13, 11, T - 1);
		ladle(13, 15, 12, T - 1);
		truss(8);
		for (int x : new int[] {8, 28}) mouth(x, 0, 3);
		mouth(10, 2, 3);
		pipeX(Z - 1, 13, 1, X - 1, COPPER);
		ingots(25, 2, 3);
		crates(30, 19, 1, 2);
		for (int[] l : new int[][] {{14, 3}, {26, 3}, {14, 20}, {25, 20}}) hangLamp(l[0], 11, l[1]);
		focus(24, 1, 4);
	}

	/** 地金の山の間を、頭上の吊り荷が行き来する。 */
	private void crane() {
		works(DEEPTILE, MUD);
		b.checker(1, 1, X - 1, Z - 1, 0, 4, DEEPTILE, TUFF);
		for (int[] e : new int[][] {{1, 1, 4}, {1, Z - 4, Z - 1}}) {
			b.f(1, 8, e[1], X - 1, 8, e[2], GRATE);
			int rz = e[1] == 1 ? 4 : Z - 4;
			b.f(1, 9, rz, X - 1, 9, rz, BARS);
			b.f(1, 7, rz, X - 1, 7, rz, TOP_SOOT);
		}
		b.flight(24, 5, 3, 2, 1, 8, ST_SOOT, null);
		b.f(15, 8, 5, 16, 8, 6, GRATE);
		b.f(15, 9, 4, 16, 9, 4, AIR);
		b.f(14, 9, 5, 14, 9, 6, BARS);
		b.f(15, 9, 7, 16, 9, 7, BARS);
		b.flight(17, Z - 6, 1, 2, 1, 8, ST_SOOT, null);
		b.f(25, 8, Z - 6, 26, 8, Z - 5, GRATE);
		b.f(25, 9, Z - 4, 26, 9, Z - 4, AIR);
		b.f(27, 9, Z - 6, 27, 9, Z - 5, BARS);
		b.f(25, 9, Z - 7, 26, 9, Z - 7, BARS);
		// 荷の山（登って足場にもなる）
		Mat[] body = {CRIMSON, TEAL, RUST, COPPER_OLD};
		for (int[] c : new int[][] {{5, 9, 5, 3}, {5, 13, 5, 3}, {13, 11, 6, 3}, {13, 18, 4, 4}, {22, 9, 5, 4}, {21, 16, 6, 3}, {5, 20, 4, 3}}) {
			Mat m = body[r.nextInt(4)];
			int h = 2 + r.nextInt(2);
			b.f(c[0], 1, c[1], c[0] + c[2] - 1, h, c[1] + c[3] - 1, m);
			for (int x : new int[] {c[0], c[0] + c[2] - 1}) for (int z : new int[] {c[1], c[1] + c[3] - 1}) b.f(x, 1, z, x, h, z, GIRDER);
			b.f(c[0] + 1, h + 1, c[1] + 1, c[0] + 2, h + 1, c[1] + 1, r.nextBoolean() ? BARREL : HAY);
		}
		// 走行梁と吊り荷
		for (int z : new int[] {7, 24}) b.f(1, 17, z, X - 1, 17, z, GIRDER);
		for (int x : new int[] {10, 28}) {
			b.f(x, 18, 5, x, 18, Z - 5, RUST);
			b.f(x - 1, 9, 4, x + 1, 9, 4, AIR);
			b.f(x - 1, 9, Z - 4, x + 1, 9, Z - 4, AIR);
		}
		gadget(Kind.LOAD, 10.5, 8, 6.5, 0, 9, 1, 18, 2, 0);
		gadget(Kind.LOAD, 28.5, 8, 24.5, 0, 9, 1, -18, 2, 60);
		b.f(19, 11, 14, 19, 17, 14, CHAIN);
		b.f(18, 9, 13, 20, 10, 15, SOOT);
		b.f(19, 8, 14, 19, 8, 14, GIRDER);
		truss(10);
		gear(3, 14, 12, 0, 7, 20);
		gear(X - 2, 14, 20, 0, 6, -24);
		mouth(20, 0, 3);
		mouth(7, 2, 3);
		for (int[] l : new int[][] {{12, 9}, {20, 12}, {12, 22}, {25, 22}}) hangLamp(l[0], 11, l[1]);
		focus(19, 1, 22);
	}

	/** 鉱滓を捨てる谷。まん中の橋は落ち、下を真鍮が横切る。 */
	private void slag() {
		works(TUFF, MUD);
		int far = Z - 7;
		b.f(1, 1, 1, X - 1, 7, 7, SOOT);
		b.f(1, 1, far, X - 1, 7, Z - 1, SOOT);
		b.f(1, 8, 1, X - 1, 8, 7, DEEPTILE);
		b.f(1, 8, far, X - 1, 8, Z - 1, DEEPTILE);
		b.f(1, 9, 7, X - 1, 9, 7, BARS);
		b.f(1, 9, far, X - 1, 9, far, BARS);
		b.f(1, 9, 7, 3, 9, 7, AIR);
		b.flight(1, 15, 0, 3, 1, 8, ST_SOOT, SOOT);
		b.f(X - 3, 9, far, X - 1, 9, far, AIR);
		b.flight(X - 3, Z - 15, 2, 3, 1, 8, ST_SOOT, SOOT);
		// 落ちた橋の両端
		b.f(10, 8, 8, 13, 8, 12, GRATE);
		b.f(10, 8, Z - 12, 13, 8, Z - 8, GRATE);
		b.f(10, 9, 7, 13, 9, 7, AIR);
		b.f(10, 9, far, 13, 9, far, AIR);
		for (int x : new int[] {9, 14}) {
			b.f(x, 9, 8, x, 9, 11, BARS);
			b.f(x, 9, Z - 11, x, 9, Z - 8, BARS);
		}
		b.s(10, 8, 12, AIR);
		b.s(13, 8, Z - 12, AIR);
		// 谷底：横切る川と渡り石、鉱滓の丘
		for (int x = 1; x < X; x++) {
			int s = (int) Math.round(1.3 * Math.sin(x * 0.5));
			b.f(x, 0, 16 + s, x, 0, 23 + s, CINDER);
			molten(x, 17 + s, x, 22 + s);
		}
		for (int x : new int[] {4, 17}) for (int z = 15; z <= 24; z++) b.f(x, 0, z, x + 2, 0, z, SOOT);
		b.f(9, 0, 15, 12, 0, 24, r.nextBoolean() ? GRATE : SOOT);
		for (int[] h : new int[][] {{9, 12}, {15, 13}, {9, 27}, {5, 28}, {15, 27}}) {
			int rad = 1 + r.nextInt(2);
			for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
				int q = rad + 1 - Math.max(Math.abs(dx), Math.abs(dz)) - (dx != 0 && Math.abs(dx) == Math.abs(dz) ? 1 : 0);
				if (q > 0) b.f(h[0] + dx, 1, h[1] + dz, h[0] + dx, q, h[1] + dz, r.nextInt(7) == 0 ? SHROOM : TUFF);
			}
		}
		// 傾いた取鍋が崖の上から注ぐ
		b.f(16, 9, 2, 20, 11, 5, SOOT);
		b.f(17, 11, 3, 19, 11, 4, MOLTEN);
		b.f(16, 12, 2, 20, 12, 2, RUST);
		mouth(4, 0, 2);
		b.f(4, 1, 1, 7, 7, 1, SOOT);
		truss(12);
		gear(2, 12, 20, 0, 6, 18);
		for (int z : new int[] {5, 14, 25, 34}) hangLamp(z == 14 || z == 5 ? 7 : 16, 12, z);
		focus(12, 1, 14);
	}

	/** 大きな釣り鐘の型。まわりの溝を真鍮が巡る。 */
	private void bell() {
		works(SAND, BRICK);
		b.disc(12, 12, 8.4, 0, CINDER);
		b.disc(12, 12, 7.5, 0, MOLTEN);
		b.disc(12, 12, 5.2, 0, SOOT);
		b.f(10, 0, 3, 13, 0, 20, GRATE);
		// 裾の広がった鐘（中に入れる）
		double[] rad = {0, 0, 0, 4.7, 4.3, 4, 3.8, 3.6, 3.3, 2.7, 1.6};
		for (int y = 3; y <= 10; y++) for (int x = 7; x <= 16; x++) for (int z = 7; z <= 16; z++) {
			double q = Math.hypot(x - 11.5, z - 11.5);
			if (q <= rad[y] && (q > rad[y] - 1.15 || y >= 9)) b.s(x, y, z, y == 3 || y == 7 ? BRASS : y == 5 && (x + z) % 3 == 0 ? CHISEL : COPPER_OLD);
		}
		b.f(11, 6, 11, 12, 8, 12, CHAIN);
		b.f(11, 5, 11, 12, 5, 12, BRASS);
		b.f(11, 11, 11, 12, T - 1, 12, CHAIN);
		b.f(1, T - 2, 11, X - 1, T - 2, 12, GIRDER);
		for (int x : new int[] {5, 18}) for (int z : new int[] {4, 19}) {
			b.f(x, 1, z, x, T - 1, z, GIRDER);
			b.s(x, 1, z, BRASS);
			b.s(x, 6, z, BULB);
		}
		b.ring(5, 4, 18, 19, 11, RUST);
		gear(12, 12.5, 3, 2, 5, 22);
		gear(12, 12.5, Z - 2, 2, 5, -22);
		// 砂の型と、小さな鐘の試し打ち
		for (int[] p : new int[][] {{2, 7}, {20, 15}}) {
			b.f(p[0], 1, p[1], p[0] + 1, 1, p[1] + 1, SAND);
			b.s(p[0], 2, p[1], BRASS);
		}
		mouth(10, 0, 3);
		mouth(10, 2, 3);
		focus(4, 1, 16);
	}

	// ===== 小部屋 =====

	/** 型の棚が両側に並ぶ。上の段は橋でつながる。 */
	private void molds() {
		works(CINDER, MUD);
		for (int z0 : new int[] {1, Z - 4}) {
			b.f(1, 8, z0, X - 1, 8, z0 + 3, GRATE);
			int rz = z0 == 1 ? 4 : Z - 4;
			b.f(1, 9, rz, X - 1, 9, rz, BARS);
			b.f(1, 7, rz, X - 1, 7, rz, TOP_SOOT);
			for (int x = 5; x <= 25; x += 4) {
				int wall = z0 == 1 ? 1 : Z - 2;
				b.f(x, 1, wall, x + 2, 1, wall + 1, SAND);
				b.f(x + 1, 1, wall, x + 1, 1, wall + 1, r.nextInt(3) == 0 ? SHROOM : COPPER);
				b.f(x, 3, wall, x + 2, 3, wall + 1, TOP_SOOT);
				if (r.nextBoolean()) b.f(x, 4, wall, x + 2, 4, wall + 1, r.nextBoolean() ? SAND : BRASS);
				if ((x < 9 || x > 14) && (x < 17 || x > 22)) b.f(x, 9, wall, x + 2, 10, wall + 1, r.nextBoolean() ? SAND : RUST);
			}
		}
		b.f(14, 8, 5, 17, 8, Z - 5, GRATE);
		b.f(14, 9, 4, 17, 9, 4, AIR);
		b.f(14, 9, Z - 4, 17, 9, Z - 4, AIR);
		b.f(13, 9, 5, 13, 9, Z - 5, BARS);
		b.f(18, 9, 5, 18, 9, Z - 5, BARS);
		b.flight(29, 5, 3, 2, 1, 8, ST_SOOT, null);
		b.f(20, 8, 5, 21, 8, 6, GRATE);
		b.f(20, 9, 4, 21, 9, 4, AIR);
		b.f(19, 9, 5, 19, 9, 6, BARS);
		b.f(20, 9, 7, 21, 9, 7, BARS);
		track(1, 9, 27, 9, true);
		cart(8, 9, true, SHROOM);
		gear(7, 12, 1.4, 2, 5, 20);
		gear(25, 12, Z - 1.4, 2, 5, -20);
		truss(8);
		for (int x : new int[] {5, 15, 26}) hangLamp(x, 11, 8);
		for (int x : new int[] {4, 12, 20, 27}) for (int z : new int[] {3, 12}) b.s(x, 7, z, BULB);
		focus(10, 1, 7);
	}

	/** 床の送り帯が荷と人を運ぶ。逆向きの2本と、くぐり抜ける刻印機。 */
	private void belts() {
		works(DEEPTILE, BRICK);
		int i = 0;
		for (int z : new int[] {6, 15}) {
			int d = z == 6 ? 1 : 3;
			b.f(3, 0, z, X - 3, 0, z + 2, BELT, d);
			hazard(3, z, X - 3, z + 2);
			b.f(2, 0, z, 2, 0, z + 2, RUST);
			b.f(X - 2, 0, z, X - 2, 0, z + 2, RUST);
			for (int k = 0; k < 3; k++) gadget(Kind.CARGO, d == 1 ? 3 : X - 2, 1, z + 1.5, 0, 1, 2, d == 1 ? X - 6 : 6 - X, 0, i++ * 47);
			// 刻印機（くぐる）
			for (int x : new int[] {8, 21}) {
				b.f(x, 1, z - 1, x + 3, 4, z - 1, COPPER_OLD);
				b.f(x, 1, z + 3, x + 3, 4, z + 3, COPPER_OLD);
				b.f(x, 4, z - 1, x + 3, 5, z + 3, SOOT);
				b.f(x, 3, z, x, 3, z + 2, IRONBARS);
				b.f(x + 3, 3, z, x + 3, 3, z + 2, IRONBARS);
				b.f(x + 1, 5, z + 1, x + 2, 5, z + 1, BULB);
				b.s(x + 1, 3, z - 1, SHROOM);
				b.s(x + 1, 3, z + 3, SHROOM);
			}
		}
		// 天井を走る梁の近道と吊り鉤
		b.f(1, 6, 11, X - 1, 6, 12, GIRDER);
		for (int x = 5; x < X; x += 7) {
			b.s(x, 5, 11, CHAIN);
			b.s(x, 4, 11, BULB);
		}
		gear(1.6, 3, 7.5, 0, 4, 50);
		gear(X - 0.6, 3, 16.5, 0, 4, -50);
		pipeX(1, 6, 1, X - 1, COPPER);
		pipeX(Z - 1, 6, 1, X - 1, RUST);
		crates(14, 2, 1, 3);
		crates(14, 20, 1, 2);
		ingots(19, 1, 3);
		focus(16, 1, 11);
	}

	private void coal() {
		works(CINDER, SOOT);
		// 斜めの落とし樋と、裾に広がる石炭の山
		for (int i = 0; i < 9; i++) {
			b.f(8 + i / 3, T - 1 - i, Z - 1 - i / 2, 15 - i / 3, T - 1 - i, Z - 1 - i / 2, RUST);
			b.f(9 + i / 3, T - i, Z - 1 - i / 2, 14 - i / 3, T - i, Z - 1 - i / 2, COAL);
		}
		coalHeap(12, Z - 2, 5);
		coalHeap(19, Z - 1, 3);
		coalHeap(4, Z - 1, 2);
		b.s(11, 3, Z - 5, SHROOM);
		track(3, 5, 20, 5, true);
		cart(6, 5, true, COAL);
		b.f(9, 1, 1, 13, 2, 1, SOOT);
		b.f(9, 3, 1, 13, 3, 1, IRONBARS);
		b.f(10, 1, 1, 12, 1, 1, SHROOM);
		// 巻き上げの滑車
		b.f(1, 12, 5, X - 1, 12, 5, GIRDER);
		gear(5, 12, 6, 2, 5, 28);
		gear(18, 12, 6, 2, 5, 28);
		b.f(18, 5, 5, 18, 11, 5, CHAIN);
		b.f(17, 4, 4, 19, 4, 6, SOOT);
		for (int x : new int[] {3, 11, 20}) hangLamp(x, 7, 8);
		focus(13, 1, 4);
	}

	/** 焼けた鉄を浸ける水槽。蒸気が高く吹き上がる。 */
	private void quench() {
		works(DEEPTILE, TEAL);
		vault(BRICK);
		for (int x : new int[] {5, 14}) {
			b.f(x, 0, 5, x + 4, 0, 10, WATER);
			b.ring(x - 1, 4, x + 5, 11, 0, IRON);
			for (int z = 6; z <= 9; z += 3) {
				b.f(x + 1, 3, z, x + 3, 3, z, IRONBARS);
				b.s(x + 2, 4, z, CHAIN);
				b.s(x + 2, 5, z, CHAIN);
				b.s(x + 2, 2, z, r.nextBoolean() ? SHROOM : GIRDER);
			}
		}
		b.f(4, 6, 6, 19, 6, 6, RUST);
		b.f(4, 6, 9, 19, 6, 9, RUST);
		gadget(Kind.STEAM, 12, 1, 3, 1, 5, 1, 0, 1, 0);
		b.f(11, 0, 2, 12, 0, 3, CHISEL);
		b.f(10, 1, Z - 1, 13, 3, Z - 1, BRICK);
		b.f(11, 1, Z - 1, 12, 2, Z - 1, FURNACE, 0);
		pipeX(1, 5, 7, 16, COPPER_GREEN);
		pipeX(Z - 1, 5, 7, 16, COPPER);
		gear(1.6, 4, 8, 0, 4, 30);
		gear(X - 0.6, 4, 8, 0, 4, -30);
		b.s(12, 5, 8, CHAIN);
		b.s(12, 6, 8, CHAIN);
		b.s(12, 4, 8, BULB);
		b.s(2, 6, 8, BULB);
		b.s(21, 6, 8, BULB);
		focus(12, 1, 12);
	}

	private void forges() {
		works(SPRUCE, BRICK);
		vault(BRICK);
		b.f(1, 0, 1, X - 1, 0, Z - 1, TUFF);
		b.f(1, 0, 6, X - 1, 0, 9, CINDER);
		// 仕切られた小さな鍛冶場が並ぶ
		for (int i = 0; i < 4; i++) {
			int x = 4 + i * 7;
			b.f(x, 1, Z - 3, x + 3, 1, Z - 1, BRICK);
			b.f(x + 1, 1, Z - 2, x + 2, 1, Z - 2, SHROOM);
			b.f(x, 2, Z - 1, x + 3, 6, Z - 1, BRICK);
			b.f(x, 4, Z - 3, x + 3, 4, Z - 2, RUST);
			b.f(x + 1, 5, Z - 2, x + 2, 6, Z - 2, COPPER);
			b.f(x, 2, Z - 3, x, 3, Z - 3, GIRDER);
			b.f(x + 3, 2, Z - 3, x + 3, 3, Z - 3, GIRDER);
			if (i < 3) b.f(x + 5, 1, Z - 3, x + 5, 3, Z - 1, new Mat[] {SOOT, SPRUCE, RUST}[i]);
			// 金床
			b.s(x + 1, 1, 10, IRON);
			b.s(x + 1, 2, 10, SL_SOOT);
			b.s(x + 3, 1, 10, i % 2 == 0 ? CAULDRON : BARREL);
		}
		// 道具掛け
		for (int x = 15; x <= 16; x++) b.f(x, 2, 1, x, 4, 1, IRONBARS);
		for (int x : new int[] {2, 6, 24, 28}) {
			b.f(x, 1, 1, x + 1, 1, 1, SL_DARK);
			b.f(x, 3, 1, x + 1, 3, 1, r.nextBoolean() ? COPPER : IRON);
		}
		b.f(1, T - 1, 7, X - 1, T - 1, 7, RUST);
		for (int x = 4; x < X; x += 6) {
			b.s(x, T - 2, 7, CHAIN);
			b.s(x, T - 3, 7, BULB);
		}
		gear(15.5, 5, Z - 1.2, 2, 3, 40);
		focus(15, 1, 5);
	}

	private void sand() {
		works(SAND, MUD);
		vault(MUD);
		b.f(1, 0, 1, X - 1, 0, Z - 1, SAND);
		// 木枠に突き固めた砂型。歯車や星の形がくぼんで光る
		for (int x0 : new int[] {4, 14}) for (int z0 : new int[] {3, 9}) {
			b.ring(x0, z0, x0 + 5, z0 + 3, 1, BEAM_LIGHT);
			b.f(x0 + 1, 1, z0 + 1, x0 + 4, 1, z0 + 2, r.nextInt(3) == 0 ? COPPER : SAND);
			if (r.nextBoolean()) b.f(x0 + 2, 1, z0 + 1, x0 + 3, 1, z0 + 2, SHROOM);
		}
		b.f(1, 1, 7, 2, 2, 8, SAND);
		b.s(1, 3, 7, SAND);
		// ならし棒の天秤
		b.f(3, 5, 8, X - 3, 5, 8, BEAM_LIGHT, 1);
		for (int x : new int[] {5, 11, 18}) {
			b.s(x, 6, 8, CHAIN);
			b.s(x, 4, 8, BULB);
		}
		b.f(20, 1, 5, 22, 1, 6, BARREL);
		b.f(X - 1, 1, 7, X - 1, 3, 8, BEAM_LIGHT, 0);
		pipeX(1, 6, 1, X - 1, RUST);
		for (int x : new int[] {8, 15}) b.f(x, 1, 1, x, 5, 1, GIRDER);
		for (int x : new int[] {8, 15}) b.f(x, 1, Z - 1, x, 5, Z - 1, GIRDER);
		focus(12, 1, 7);
	}

	/** 太い管の間を縫う迷路。 */
	private void pipes() {
		works(DEEPTILE, DEEPBRICK);
		b.f(1, 0, 1, X - 1, 0, Z - 1, GRATE);
		maze(COPPER_OLD, GIRDER, 5, TOP_COPPER);
		// 管らしく、段ごとに色と継ぎ目を変える
		for (int y = 1; y <= 5; y++) for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) if (b.get(x, y, z) == COPPER_OLD) {
			b.s(x, y, z, y == 5 ? RUST : (x * 5 + z * 3 + y) % 11 == 0 ? CHISEL : y == 3 ? COPPER : y == 1 ? COPPER_GREEN : COPPER_OLD);
		}
		b.disc(12, 12, 3, 0, RUST);
		for (int i = 0; i < 5; i++) {
			int z = 2 + i * 5;
			b.f(1, 6, z, X - 1, 6, z, i % 2 == 0 ? COPPER : RUST);
		}
		for (int[] l : new int[][] {{5, 4}, {18, 4}, {12, 12}, {5, 19}, {18, 19}}) b.s(l[0], 6, l[1], BULB);
		gadget(Kind.STEAM, 10.5, 1, 13.5, 1, 4, 1, 0, 1, 30);
		b.s(10, 0, 13, CHISEL);
		gear(12, 4, 9.2, 2, 3, 40);
		b.f(12, 5, 9, 12, 6, 9, GIRDER);
		focus(12, 1, 11);
	}

	/** 中2階に帳場。硝子ごしに下を見張る。 */
	private void office() {
		works(SPRUCE, MUD);
		b.f(1, 8, 6, X - 1, 8, Z - 1, SPRUCE);
		b.f(1, 7, 6, X - 1, 7, 6, TOP_DARK);
		b.f(1, 9, 6, X - 1, 12, 6, GLASS);
		b.f(1, 9, 6, X - 1, 9, 6, DARKWOOD);
		b.f(1, 12, 6, X - 1, 12, 6, DARKWOOD);
		b.f(6, 10, 6, 9, 11, 6, AIR);
		// 横の壁から折り返す階段
		b.flight(3, Z - 2, 1, 2, 1, 8, ST_DARK, null);
		b.f(2, 9, Z - 3, 9, 9, Z - 3, FENCE);
		// 帳場の机と棚
		b.f(4, 9, 8, 6, 9, 8, TOP_DARK);
		b.s(5, 10, 8, CANDLES);
		b.s(5, 9, 9, ST_DARK, 2);
		b.f(1, 9, 8, 1, 11, 10, SHELF);
		b.f(X - 1, 9, 8, X - 1, 11, 10, SHELF);
		b.s(12, 9, 8, BRASS);
		for (int x : new int[] {4, 11}) b.s(x, T - 1, 9, BULB);
		// 1階：帳面と秤
		b.f(6, 1, 4, 9, 1, 4, TOP_DARK);
		b.s(7, 2, 4, BRASS);
		b.s(9, 2, 4, CANDLES);
		b.f(7, 1, 1, 8, 4, 1, SHELF);
		ingots(11, 7, 3);
		b.s(5, 7, 9, BULB);
		b.s(12, 7, 9, BULB);
		gear(8, 12, 1.4, 2, 6, 12);
		truss(5);
		focus(8, 1, 8);
	}

	private void lockers() {
		works(SPRUCE, MUD);
		b.f(1, 0, 1, X - 1, 0, Z - 1, SPRUCE);
		// 傾いた屋根裏の垂木
		for (int x = 1; x < X; x++) {
			int drop = Math.max(0, 3 - Math.min(x, X - x) / 2);
			if (drop > 0) b.f(x, T - drop, 1, x, T - 1, Z - 1, SPRUCE);
			for (int z : new int[] {3, 7, 12}) b.s(x, T - 1 - drop, z, BEAM, 1);
		}
		// 洗濯綱と長卓
		b.f(4, 5, 10, 11, 5, 10, FENCE);
		for (int x = 5; x <= 10; x += 2) b.s(x, 4, 10, new Mat[] {WHITE, CRIMSON, OLIVE}[r.nextInt(3)]);
		b.f(6, 1, 4, 9, 1, 4, TOP_DARK);
		b.s(7, 2, 4, CANDLES);
		// 二段の寝台と、丸い火鉢
		for (int x : new int[] {1, 12}) {
			b.f(x, 1, 7, x + 2, 1, 8, SL_DARK);
			b.f(x, 2, 7, x + 2, 2, 8, x == 1 ? RED_CARPET : GREEN_CARPET);
			b.f(x, 4, 7, x + 2, 4, 8, TOP_DARK);
			b.f(x, 1, 6, x, 5, 6, BEAM_LIGHT, 0);
			b.f(x, 5, 7, x + 2, 5, 8, x == 1 ? BLUE_CARPET : RED_CARPET);
		}
		b.disc(8, 8, 2.4, 0, CINDER);
		b.f(7, 1, 7, 8, 1, 8, SOOT);
		b.s(7, 1, 7, FURNACE);
		b.f(7, 2, 8, 7, T - 1, 8, RUST);
		// 上着掛けと道具箱
		for (int x : new int[] {7, 8}) {
			b.f(x, 3, 1, x, 3, 1, DARKWOOD);
			b.s(x, 2, 1, x == 7 ? CRIMSON : NAVY);
		}
		b.f(7, 1, Z - 1, 8, 2, Z - 1, BARREL);
		for (int[] l : new int[][] {{5, 5}, {10, 10}}) {
			b.s(l[0], T - 1, l[1], CHAIN);
			b.s(l[0], T - 2, l[1], HANG_LANTERN);
		}
		gear(8, 5.4, 1.3, 2, 3, 24);
		focus(8, 1, 11);
	}

	/** 人の背の3倍ある、革張りのふいご2つ。 */
	private void bellows() {
		works(DEEPTILE, BRICK);
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 3 : 15;
			for (int i = 0; i < 6; i++) {
				int half = i < 2 ? 1 : i < 4 ? 2 : 3, z = 5 + i;
				b.f(x0, 5 - half, z, x0 + 5, 5 - half, z, BEAM_LIGHT, 1);
				b.f(x0, 5 + half, z, x0 + 5, 5 + half, z, BEAM_LIGHT, 1);
				b.f(x0 + 1, 6 - half, z, x0 + 4, 4 + half, z, i % 2 == 0 ? CRIMSON : ROSEWOOD);
			}
			b.f(x0 + 2, 5, 3, x0 + 3, 5, 4, COPPER);
			b.f(x0, 1, 5, x0, 3, 5, GIRDER);
			b.f(x0 + 5, 1, 5, x0 + 5, 3, 5, GIRDER);
			b.f(x0, 1, 10, x0, 1, 10, GIRDER);
			b.f(x0 + 5, 1, 10, x0 + 5, 1, 10, GIRDER);
			b.f(x0 + 2, 9, 10, x0 + 3, 12, 10, GIRDER);
		}
		b.f(3, 12, 10, 20, 12, 10, RUST);
		gear(12, 11, 9.4, 2, 8, 26);
		gear(12, 11, 11.6, 2, 5, 26);
		// 風の抜ける管と炎の口
		b.f(1, 5, 1, X - 1, 5, 2, COPPER);
		b.f(10, 3, 1, 13, 6, 1, BRICK);
		b.f(11, 4, 1, 12, 5, 1, SHROOM);
		gadget(Kind.STEAM, 12, 1, 6, 1, 8, 1, 0, 1, 0);
		b.f(11, 0, 5, 12, 0, 6, CHISEL);
		truss(8);
		for (int x : new int[] {2, 12, 21}) hangLamp(x, 7, 13);
		b.s(6, 3, 8, AIR);
		crates(2, 12, 1, 2);
		focus(12, 1, 9);
	}

	private void bench() {
		works(SPRUCE, MUD);
		b.f(1, 0, 1, X - 1, 0, Z - 1, SPRUCE);
		pilasters(GIRDER, BRASS, null);
		b.f(5, 1, 7, 10, 1, 8, TOP_DARK);
		b.s(10, 2, 8, CANDLES);
		b.s(7, 1, 7, TABLE);
		b.s(8, 1, 7, TABLE);
		// 壁いっぱいの木型と、窯
		b.f(Z - 1, 1, 9, Z - 1, 4, 13, BEAM_LIGHT, 0);
		b.f(Z - 1, 2, 10, Z - 1, 2, 12, COPPER);
		b.f(10, 1, Z - 1, 13, 4, Z - 1, BRICK);
		b.f(11, 1, Z - 1, 12, 2, Z - 1, SHROOM);
		b.f(1, 1, 2, 1, 3, 5, SAND);
		b.s(1, 4, 3, LANTERN);
		gear(4, 5.2, 11, 1, 4, 24);
		gear(11.5, 5.4, 4, 2, 3, -45);
		truss(6);
		b.s(7, T - 2, 7, BULB);
		b.s(9, T - 2, 10, BULB);
		focus(8, 1, 11);
	}

	/** 親方の座。大きな火床を背に、四隅の真鍮だまりが照らす。 */
	private void lair() {
		works(BLACKTILE, SOOT);
		b.checker(1, 1, X - 1, Z - 1, 0, 4, BLACKTILE, CINDER);
		b.disc(16, 16, 10.5, 0, RUST);
		b.disc(16, 16, 9.4, 0, SOOT);
		b.disc(16, 16, 4, 0, IRON);
		b.disc(16, 16, 2.6, 0, BRASS);
		for (int x : new int[] {2, X - 5}) for (int z : new int[] {5, Z - 9}) {
			b.f(x - 1, 0, z - 1, x + 4, 0, z + 4, GIRDER);
			molten(x, z, x + 3, z + 3);
		}
		// 奥の壁：三つの口を持つ火床と、天井へ抜ける煙道
		b.f(5, 1, Z - 3, X - 5, 3, Z - 1, SOOT);
		b.f(5, 3, Z - 3, X - 5, 3, Z - 3, TOP_SOOT);
		for (int x : new int[] {7, 14, 21}) {
			int w = 4, h = x == 14 ? 8 : 5;
			b.f(x - 1, 1, Z - 2, x + w, h + 2, Z - 1, MUD);
			b.f(x, 2, Z - 2, x + w - 1, h, Z - 1, SHROOM);
			b.f(x, 2, Z - 3, x + w - 1, h, Z - 3, IRONBARS);
			b.f(x - 1, h + 3, Z - 2, x + w, h + 3, Z - 1, RUST);
			b.f(x + 1, h + 4, Z - 2, x + 2, T - 1, Z - 1, GIRDER);
		}
		truss(9);
		// 太い鎖の柱
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * (i + 0.5) / 3;
			int x = (int) Math.round(15.5 + Math.cos(a) * 12), z = (int) Math.round(14.5 + Math.sin(a) * 10.5);
			b.f(x, 1, z, x + 1, 1, z + 1, BRASS);
			b.f(x, 2, z, x + 1, T - 1, z + 1, i % 2 == 0 ? GIRDER : MUD);
			b.f(x, 6, z, x + 1, 6, z + 1, BULB);
		}
		gear(16, 16, Z - 3.6, 2, 9, 12);
		gear(7, 14, Z - 3.6, 2, 6, -20);
		gear(25, 14, Z - 3.6, 2, 6, -20);
		b.f(1, 17, 15, X - 1, 17, 16, GIRDER);
		ladle(16, 13, 8, T - 1);
		for (int[] l : new int[][] {{10, 12}, {21, 12}, {10, 21}, {21, 21}}) hangLamp(l[0], 11, l[1]);
		focus(16, 1, 16);
	}
}
