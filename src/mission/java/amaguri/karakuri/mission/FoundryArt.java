package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;

/**
 * 火床の鋳造所の部屋（MC非依存）。煤けた煉瓦と錆びた鉄、明かりは溶けた真鍮。
 * 床には鉄の縁を付けた「走り筋」を扉から扉へ通し、その真上8は空ける。物は島と壁ぎわに寄せ、筋をまたぐ橋は y=9 に架ける。
 */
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

	/** 煤の腰壁・煉瓦・錆びた鉄帯。下は壁走りできる平らな壁、y=9 から上に鉄骨の柱と明かり。 */
	private void works(Mat floor, Mat upper) {
		shell(floor, SOOT, upper, RUST, CINDER);
		for (int i = 0; i < b.W * b.D / 30; i++) {
			int x = 1 + r.nextInt(X - 2), z = 1 + r.nextInt(Z - 2);
			Mat m = new Mat[] {CINDER, DEEPTILE, TUFF}[r.nextInt(3)];
			for (int k = 0; k < 4; k++) if (b.get(x + k % 2, 0, z + k / 2) == floor) b.s(x + k % 2, 0, z + k / 2, m);
		}
		for (int x = 8; x < X; x += 8) for (int z : new int[] {1, Z - 1}) bay(x - 1, z, x, z);
		for (int z = 8; z < Z; z += 8) for (int x : new int[] {1, X - 1}) bay(x, z - 1, x, z);
		b.ring(1, 1, X - 1, Z - 1, T - 1, RUST);
	}

	private void bay(int x0, int z0, int x1, int z1) {
		b.f(x0, 10, z0, x1, T - 1, z1, GIRDER);
		b.f(x0, 9, z0, x1, 9, z1, BRASS);
		for (int y = 12; y < T - 1; y += 9) b.f(x0, y, z0, x1, y, z1, BULB);
	}

	/** 助走路。床の色と縁の鉄で筋を見せる（床だけ。上には何も置かない）。 */
	private void lane(int x0, int z0, int x1, int z1) {
		boolean alongX = x1 - x0 > z1 - z0;
		b.f(x0, 0, z0, x1, 0, z1, CINDER);
		// 継ぎ目：横に渡る鉄板の目地
		for (int i = 4; i < (alongX ? x1 - x0 : z1 - z0); i += 8) b.f(alongX ? x0 + i : x0, 0, alongX ? z0 : z0 + i, alongX ? x0 + i : x1, 0, alongX ? z1 : z0 + i, DEEPTILE);
		for (int i = 0; i <= (alongX ? x1 - x0 : z1 - z0); i++) {
			Mat m = i % 8 == 0 ? BRASS : i % 8 == 4 ? CHISEL : RUST;
			if (alongX) {
				b.s(x0 + i, 0, z0, m);
				b.s(x0 + i, 0, z1, m);
			} else {
				b.s(x0, 0, z0 + i, m);
				b.s(x1, 0, z0 + i, m);
			}
		}
	}

	/** 鉄骨の小屋組み（x に渡す）。低い部屋は下弦を付けず、頭の上を空ける。 */
	private void truss(int step) {
		for (int at = step / 2 + 1; at < Z - 3; at += step) {
			// 上の階の扉の前（各升の 1〜6）を外して、升の境目に渡す
			int z = Math.max(8, (at + 4) / 8 * 8);
			b.f(1, T - 1, z, X - 1, T - 1, z, RUST);
			if (T < 16) {
				for (int x : new int[] {1, X - 1}) b.f(x, T - 3, z, x, T - 2, z, GIRDER);
				b.f(2, T - 2, z, 3, T - 2, z, GIRDER);
				b.f(X - 3, T - 2, z, X - 2, T - 2, z, GIRDER);
				continue;
			}
			b.f(1, T - 4, z, X - 1, T - 4, z, GIRDER);
			for (int x = 3; x < X - 2; x++) {
				int k = Math.floorMod(x, 6);
				if (k < 4) b.s(x, T - 2 - (k < 2 ? k : 3 - k), z, IRONBARS);
				if (x % 12 == 6) b.s(x, T - 4, z, BULB);
			}
		}
	}

	private void molten(int x0, int z0, int x1, int z1) {
		b.f(x0, 0, z0, x1, 0, z1, MOLTEN);
	}

	/** 格子の床。縁は鉄で、手すりは付けない（飛び出せる）。縁の所々が灯って端が分かる。 */
	private void deck(int x0, int z0, int x1, int z1, int y) {
		b.f(x0, y, z0, x1, y, z1, GRATE);
		b.ring(x0, z0, x1, z1, y, RUST);
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if ((x == x0 || x == x1 || z == z0 || z == z1) && (x + z) % 9 == 4) b.s(x, y, z, BULB);
	}

	/** 床から y の下まで届く脚。 */
	private void legs(int y, int[]... at) {
		for (int[] p : at) {
			b.f(p[0], 1, p[1], p[0], y - 1, p[1], GIRDER);
			b.s(p[0], 1, p[1], BRASS);
		}
	}

	/** 中身の詰まった台。上は縁どり。 */
	private void block(int x0, int z0, int x1, int z1, int h, Mat body, Mat top) {
		b.f(x0, 1, z0, x1, h, z1, body);
		b.f(x0, h, z0, x1, h, z1, top);
		b.ring(x0, z0, x1, z1, h, RUST);
	}

	/** 天井まで届く 2×2 の鉄骨。 */
	private void ironPier(int x, int z) {
		b.f(x, 1, z, x + 1, T - 1, z + 1, GIRDER);
		b.f(x, 1, z, x + 1, 1, z + 1, BRASS);
		for (int y = 6; y < T - 2; y += 8) {
			b.f(x, y, z, x + 1, y, z + 1, BULB);
			b.f(x, y + 1, z, x + 1, y + 1, z + 1, RUST);
		}
	}

	private Mat wall(int d, int u, int y) {
		return d == 0 ? b.get(u, y, 0) : d == 1 ? b.get(X, y, u) : d == 2 ? b.get(u, y, Z) : b.get(0, y, u);
	}

	private void wall(int d, int u, int y, Mat m) {
		switch (d) {
			case 0 -> b.s(u, y, 0, m);
			case 1 -> b.s(X, y, u, m);
			case 2 -> b.s(u, y, Z, m);
			default -> b.s(0, y, u, m);
		}
	}

	/** 壁に埋めた炉口。壁から出っ張らないので壁走りの邪魔をしない。 */
	private void hearth(int d, int u, int w, int h) {
		for (int i = -1; i <= w; i++) for (int y = 2; y <= h + 1; y++) {
			boolean frame = i < 0 || i == w || y == h + 1;
			wall(d, u + i, y, frame ? y == h + 1 ? RUST : BRICK : (i + y) % 3 == 0 ? AMBER : SHROOM);
		}
	}

	/** 吊った取鍋。y は底。 */
	private void ladle(int x, int y, int z, int top) {
		for (int dy = 0; dy < 5; dy++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
			double q = Math.hypot(dx, dz), rad = dy == 0 ? 2.3 : 3.3;
			if (q > rad) continue;
			boolean wall = dy == 0 || q > rad - 1;
			b.s(x + dx, y + dy, z + dz, wall ? dy == 4 ? RUST : dy == 2 ? BRASS : SOOT : dy == 4 ? MOLTEN : SOOT);
		}
		for (int s = -3; s <= 3; s += 6) b.f(x + s, y + 5, z, x + s, y + 6, z, IRONBARS);
		b.f(x - 3, y + 7, z, x + 3, y + 7, z, GIRDER);
		if (y + 8 <= top) b.f(x, y + 8, z, x, top, z, CHAIN);
	}

	/** 積んだ地金の島。段々に登れる。 */
	private void ingots(int x, int z, int w, int d, int n) {
		for (int y = 0; y < n; y++) {
			int in = y / 2;
			b.f(x + in, 1 + y, z + in, x + w - 1 - in, 1 + y, z + d - 1 - in, y == n - 1 ? BRASS : y % 2 == 0 ? COPPER : RUST);
		}
	}

	private void hangLamp(int x, int y, int z) {
		b.f(x, y + 1, z, x, T - 1, z, CHAIN);
		b.f(x - 1, y, z, x + 1, y, z, RUST);
		b.f(x, y, z - 1, x, y, z + 1, RUST);
		b.s(x, y, z, BULB);
		b.s(x, y - 1, z, BULB);
	}

	private void heap(int x, int z, double radius, double high, Mat m, Mat spark) {
		int n = (int) Math.ceil(radius);
		for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) {
			int h = (int) Math.round(high * (1 - Math.hypot(dx, dz) / radius) + r.nextDouble() * 0.5 - 0.1);
			int px = x + dx, pz = z + dz;
			if (h <= 0 || px < 1 || pz < 1 || px >= X || pz >= Z) continue;
			b.f(px, 1, pz, px, h, pz, m);
			if (spark != null && r.nextInt(14) == 0) b.s(px, h, pz, spark);
		}
	}

	private void cart(int x, int z, boolean alongX, Mat load) {
		int w = alongX ? 5 : 3, d = alongX ? 3 : 5;
		b.f(x, 1, z, x + w - 1, 1, z + d - 1, GIRDER);
		b.f(x, 2, z, x + w - 1, 2, z + d - 1, SOOT);
		b.ring(x, z, x + w - 1, z + d - 1, 2, RUST);
		b.f(x + 1, 3, z + 1, x + w - 2, 3, z + d - 2, load);
	}

	private void track(int x0, int z0, int x1, int z1, boolean alongX) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (b.get(x, 1, z) == AIR && b.get(x, 0, z).standable()) b.s(x, 1, z, RAILBAR, alongX ? 1 : 0);
	}

	/** 鉄の貨物箱。角を鉄骨で締め、横腹に色の帯。 */
	private void cargoBox(int x0, int z0, int x1, int z1, int y0, int y1, Mat m) {
		b.f(x0, y0, z0, x1, y1, z1, m);
		for (int y : new int[] {y0, y1}) b.ring(x0, z0, x1, z1, y, RUST);
		for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) b.f(x, y0, z, x, y1, z, GIRDER);
	}

	// ===== 大部屋 =====

	/** 荷車の着く玄関。北と中央の2本の筋、南に2階の荷揚げ台、まん中は計量小屋と貨物の島。 */
	private void gate() {
		works(DEEPTILE, MUD);
		lane(1, 17, X - 1, 22);
		lane(1, 1, X - 1, 6);
		// 荷車の通る鉄の巻き戸（外へは開かない）
		b.f(4, 1, 0, 19, 12, 0, RUST);
		for (int y = 1; y <= 10; y++) b.f(5, y, 0, 18, y, 0, y % 2 == 0 ? IRON : SMOOTH);
		b.f(5, 11, 0, 18, 11, 0, BRASS);
		b.disc(12, 7, 4.6, 0, BRASS);
		b.disc(12, 7, 3.8, 0, SOOT);
		b.f(11, 0, 6, 12, 0, 7, EXIT);
		// 南の荷揚げ台と、中へ切り込んだ階段
		deck(1, 24, X - 1, Z - 1, 8);
		b.f(4, 8, 24, 11, 8, 26, AIR);
		b.flight(4, 24, 1, 3, 1, 8, ST_SOOT, null);
		b.f(4, 8, 27, 11, 8, 27, RUST);
		legs(8, new int[][] {{12, 24}, {23, 24}, {X - 1, 24}, {15, 29}, {8, 29}});
		// 貨物の島：3段の高さで計量小屋の屋根へ
		cargoBox(1, 9, 5, 13, 1, 3, TEAL);
		cargoBox(1, 9, 3, 13, 4, 6, CRIMSON);
		cargoBox(17, 10, 20, 14, 1, 3, RUST);
		b.f(21, 1, 9, 29, 6, 14, MUD);
		b.f(21, 6, 9, 29, 6, 14, SPRUCE);
		b.ring(21, 9, 29, 14, 6, RUST);
		for (int x : new int[] {21, 25, 29}) b.f(x, 1, 9, x, 6, 9, GIRDER);
		b.f(22, 3, 9, 24, 4, 9, AMBER);
		b.f(26, 3, 9, 28, 4, 9, AMBER);
		b.f(23, 3, 14, 27, 4, 14, AMBER);
		b.f(22, 1, 10, 28, 5, 13, SHROOM);
		// 荷揚げ台から小屋の屋根の上をまたぐ走行梁
		b.f(24, 9, 10, 25, 9, 24, GIRDER);
		b.f(13, 9, 14, 14, 9, 24, GIRDER);
		b.f(13, 9, 13, 25, 9, 14, GIRDER);
		gear(9, 12, 14.5, 2, 6, 24);
		b.f(1, 12, 15, X - 1, 12, 15, GIRDER);
		b.f(8, 9, 11, 8, 11, 11, CHAIN);
		b.f(8, 12, 1, 8, 12, 15, GIRDER);
		truss(8);
		hangLamp(20, 11, 4);
		hangLamp(8, 10, 19);
		hangLamp(15, 12, 27);
		hearth(3, 9, 4, 4);
		focus(12, 1, 19);
	}

	/** 部屋を貫いて流れる真鍮の大河。広い橋2本・高い背骨の道・西の吊り荷と、渡り方が選べる。 */
	private void river() {
		works(SOOT, MUD);
		for (int x = 1; x < X; x++) {
			int s = (int) Math.round(1.6 * Math.sin(x * 0.2));
			b.f(x, 0, 17 + s, x, 0, 30 + s, TUFF);
			molten(x, 18 + s, x, 29 + s);
		}
		for (int d : new int[] {3, 1}) {
			for (int z = 16; z <= 31; z++) for (int y = 1; y <= 8; y++) wall(d, z, y, z < 18 || z > 29 || y > 6 ? BRICK : y == 1 ? SHROOM : IRONBARS);
			for (int z = 18; z <= 29; z++) for (int y = 2; y <= 6; y++) if (z % 3 != 0) wall(d, z, y, SOOT);
		}
		lane(1, 1, X - 1, 7);
		lane(1, Z - 7, X - 1, Z - 1);
		for (int x : new int[] {16, 33}) {
			lane(x, 1, x + 6, Z - 1);
			b.f(x + 1, 0, 16, x + 5, 0, 31, GRATE);
		}
		// 背骨の高い道。両端は階段を抱えて二手に割れる
		deck(24, 1, 31, Z - 1, 8);
		b.f(24, 8, 9, 27, 8, 16, AIR);
		b.f(28, 8, Z - 16, 31, 8, Z - 9, AIR);
		b.flight(24, 16, 0, 4, 1, 8, ST_SOOT, null);
		b.flight(28, Z - 16, 2, 4, 1, 8, ST_SOOT, null);
		legs(8, new int[][] {{31, 8}, {31, 16}, {24, Z - 8}, {24, Z - 16}, {24, 5}, {31, 5}, {24, Z - 5}, {31, Z - 5}});
		// 西岸の段々と張り出し、川を渡る吊り荷
		block(1, 9, 13, 14, 3, SOOT, DEEPTILE);
		block(1, 9, 6, 14, 6, SOOT, DEEPTILE);
		block(1, 33, 13, 38, 3, SOOT, DEEPTILE);
		block(1, 33, 6, 38, 6, SOOT, DEEPTILE);
		for (int z : new int[] {9, 33}) b.flight(14, z + 1, 3, 4, 1, 3, ST_SOOT, SOOT);
		deck(7, 9, 15, 13, 9);
		deck(7, 34, 15, 38, 9);
		for (int z : new int[] {11, 36}) b.f(16, 9, z - 1, 23, 9, z + 1, GRATE);
		legs(9, new int[][] {{15, 9}, {15, 38}});
		gadget(Kind.LOAD, 10.5, 9, 15.5, 2, T - 11, 1, 17, 2, 0);
		// 東岸：注ぐ取鍋の台と、落ちる一筋
		block(43, 9, X - 1, 14, 4, SOOT, DEEPTILE);
		b.flight(48, 15, 0, 4, 1, 1, ST_SOOT, SOOT);
		b.f(47, 1, 15, 51, 2, 15, SOOT);
		b.f(47, 1, 16, 51, 1, 16, SOOT);
		block(43, 34, X - 1, 38, 4, SOOT, DEEPTILE);
		b.f(47, 1, 32, 51, 1, 32, SOOT);
		b.f(47, 1, 33, 51, 2, 33, SOOT);
		deck(41, 9, 46, 13, 9);
		b.f(32, 9, 10, 41, 9, 12, GRATE);
		legs(9, new int[][] {{41, 9}});
		ironPier(X - 3, 11);
		ironPier(X - 3, 35);
		ladle(49, 13, 23, T - 1);
		b.f(45, 16, 23, 46, 16, 23, MOLTEN);
		b.f(45, 1, 23, 45, 16, 23, MOLTEN);
		b.f(45, 15, 23, 46, 15, 23, SOOT);
		b.f(45, 15, 23, 45, 15, 23, MOLTEN);
		ingots(9, 35, 4, 3, 2);
		// 上の走行梁（背骨から梁へ跳び、滑空で降りる）
		for (int z : new int[] {15, 32}) b.f(1, 14, z, X - 1, 14, z + 1, GIRDER);
		b.f(20, 13, 15, 21, 13, 33, RUST);
		gear(28, 18, 24, 2, 9, 18);
		gear(35.5, 18, 24, 2, 7, -23);
		truss(12);
		hearth(0, 10, 4, 5);
		hearth(0, 42, 4, 5);
		hearth(2, 10, 4, 5);
		hearth(2, 42, 4, 5);
		for (int[] l : new int[][] {{12, 5}, {40, 4}, {12, 43}, {40, 43}, {36, 24}}) hangLamp(l[0], 13, l[1]);
		focus(19, 1, 5);
	}

	/** 天井まで届く門枠に吊った3本の大槌。前には一直線の広い筋、頭上に見張りの長い道。 */
	private void hammers() {
		works(DEEPTILE, MUD);
		lane(1, 1, X - 1, 7);
		lane(1, 31, X - 1, 37);
		int i = 0;
		for (int x : new int[] {9, 28, 47}) {
			for (int px : new int[] {x - 6, x + 5}) for (int z : new int[] {15, 24}) {
				b.f(px, 1, z, px, T - 1, z, GIRDER);
				b.f(px, 1, z, px, 2, z, BRASS);
				b.s(px, 6, z, BULB);
				b.s(px, 14, z, BULB);
			}
			// 槌が抜ける枠
			b.f(x - 6, 17, 15, x + 5, 18, 24, RUST);
			b.f(x - 4, 17, 16, x + 3, 18, 23, AIR);
			// 金床と焼けた地金
			b.f(x - 4, 0, 16, x + 3, 0, 23, IRON);
			b.f(x - 2, 1, 18, x + 1, 1, 21, SMOOTH);
			b.f(x - 1, 1, 19, x, 1, 20, SHROOM);
			gadget(Kind.HAMMER, x, 2, 20, 1, 6, 1, 7, 1, i++ * 27);
			hazard(x - 5, 16, x + 4, 23);
			gear(x, 19, 14, 2, 7, x == 28 ? -30 : 30);
		}
		// 冷ます溝。横切る所は格子の橋
		b.f(1, 0, 26, X - 1, 0, 29, TUFF);
		molten(2, 27, X - 2, 28);
		for (int x : new int[] {1, 16, 35, X - 6}) b.f(x, 0, 26, x + 5, 0, 29, GRATE);
		// 北の見張り通路（筋の上をよけ、扉の所だけ壁へ寄る）
		deck(1, 1, 3, 12, 8);
		deck(X - 3, 1, X - 1, 12, 8);
		deck(4, 9, X - 4, 12, 9);
		b.flight(38, 13, 1, 2, 1, 9, ST_SOOT, null);
		b.f(47, 9, 13, 50, 9, 14, GRATE);
		b.flight(18, 13, 3, 2, 1, 9, ST_SOOT, null);
		b.f(6, 9, 13, 9, 9, 14, GRATE);
		legs(9, new int[][] {{14, 9}, {23, 9}, {32, 9}, {41, 9}});
		// 筋の上の南の梁と、両岸をつなぐ高い渡し
		b.f(1, 13, 30, X - 1, 13, 31, GIRDER);
		for (int x : new int[] {18, 37}) b.f(x, 12, 12, x + 1, 12, 31, RUST);
		for (int x : new int[] {4, 11, 25, 41, 48}) hearth(2, x, 3, 5);
		hearth(0, 9, 4, 5);
		hearth(0, 26, 4, 5);
		hearth(0, 42, 4, 5);
		truss(16);
		// 地金の島
		ingots(20, 17, 4, 5, 4);
		cart(37, 18, false, SHROOM);
		for (int x : new int[] {13, 28, 43}) {
			hangLamp(x, 12, 34);
			hangLamp(x, 14, 4);
		}
		focus(28, 1, 34);
	}

	/** まん中に立つ溶解炉。まわりを2段の輪の足場が取り巻き、四方の壁ぎわは一周できる走り筋。 */
	private void cupola() {
		works(SOOT, BRICK);
		lane(1, 1, X - 1, 7);
		lane(1, Z - 7, X - 1, Z - 1);
		lane(1, 1, 7, Z - 1);
		lane(X - 7, 1, X - 1, Z - 1);
		b.disc(24, 24, 15, 0, DEEPTILE);
		b.disc(24, 24, 12, 0, RUST);
		b.disc(24, 24, 11, 0, CINDER);
		for (int y = 1; y <= 28; y++) {
			double rad = y < 6 ? 9 : y < 18 ? 7.6 : 7.6 - (y - 17) * 0.4;
			b.disc(24, 24, rad, y, y % 7 == 0 ? RUST : y < 6 ? SOOT : MUD);
			if (y % 7 >= 3 && y % 7 <= 5 && y > 3 && y < 27) for (int d = 0; d < 4; d++) for (int k = -1; k <= 0; k++) {
				int q = (int) Math.floor(rad - 0.3);
				int x = d == 1 ? 24 + q - 1 : d == 3 ? 24 - q : 24 + k, z = d == 2 ? 24 + q - 1 : d == 0 ? 24 - q : 24 + k;
				b.s(x, y, z, SHROOM);
			}
		}
		b.f(23, 29, 23, 24, T - 1, 24, RUST);
		// 南へ流れ出す湯道と鋳だまり
		b.f(22, 1, 31, 25, 4, 33, AIR);
		b.f(21, 0, 31, 26, 0, 38, TUFF);
		molten(22, 32, 25, 36);
		b.f(22, 1, 31, 25, 3, 31, SHROOM);
		b.f(17, 0, 35, 30, 0, 39, TUFF);
		molten(18, 36, 29, 38);
		// 1段目の輪（高さ9）。炉との間は跳べる隙間
		b.f(11, 9, 11, 36, 9, 36, GRATE);
		b.ring(11, 11, 36, 36, 9, RUST);
		b.f(15, 9, 15, 32, 9, 32, AIR);
		b.ring(14, 14, 33, 33, 9, RUST);
		for (int y = 9; y <= 9; y++) b.disc(24, 24, 7.6, y, MUD);
		deck(17, 1, 22, 10, 8);
		deck(25, 37, 30, Z - 1, 8);
		b.flight(8, 20, 0, 3, 1, 9, ST_SOOT, null);
		deck(8, 9, 10, 11, 9);
		legs(9, new int[][] {{11, 11}, {36, 11}, {11, 36}, {36, 36}, {14, 24}, {33, 24}});
		// 2段目（高さ16）：炉ののどを巻く投入台と、東西の高い扉
		for (int x = 12; x < 36; x++) for (int z = 12; z < 36; z++) {
			double q = Math.hypot(x - 23.5, z - 23.5);
			if (q > 7.6 && q < 11.2) b.s(x, 16, z, q > 10.2 ? RUST : GRATE);
		}
		deck(37, 31, 39, 36, 9);
		b.flight(37, 30, 0, 3, 10, 7, ST_SOOT, null);
		deck(37, 16, X - 1, 23, 16);
		b.f(34, 16, 19, 37, 16, 22, GRATE);
		deck(1, 25, 13, 30, 16);
		for (int d : new int[] {12, 34}) b.f(d, 1, d, d + 1, 8, d + 1, GIRDER);
		// 天井の走行梁
		for (int x : new int[] {9, 37}) b.f(x, 22, 1, x + 1, 22, Z - 1, GIRDER);
		gadget(Kind.STEAM, 38.5, 1, 38.5, 1, 18, 1, 0, 1, 0);
		b.f(38, 0, 38, 38, 0, 38, CHISEL);
		b.f(35, 23, 11, 38, 23, 14, RUST);
		gear(24, 21, 5, 2, 11, 16);
		gear(5, 18, 14, 0, 8, 22);
		heap(35, 13, 4.5, 4, COAL, SHROOM);
		ingots(11, 33, 4, 4, 4);
		for (int d = 0; d < 4; d++) {
			hearth(d, 10, 4, 5);
			hearth(d, 34, 4, 5);
		}
		for (int[] l : new int[][] {{12, 12}, {35, 35}, {5, 42}, {42, 5}}) hangLamp(l[0], 24, l[1]);
		for (int[] l : new int[][] {{12, 4}, {35, 43}, {4, 36}, {43, 12}}) hangLamp(l[0], 13, l[1]);
		focus(31, 1, 5);
	}

	/** 煙突の内側。まん中の熱い風に乗れば一気に上がれる。壁ぞいの広い坂は歩いて登れる。 */
	private void chimney() {
		shell(SOOT, MUD, MUD, RUST, SOOT);
		for (int y = 1; y < T; y++) for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) {
			double q = Math.hypot(x - 19.5, z - 19.5);
			if (q > 24.8) b.s(x, y, z, y % 8 == 0 ? RUST : MUD);
		}
		b.disc(20, 20, 14, 0, CINDER);
		b.disc(20, 20, 12.6, 0, DEEPTILE);
		lane(17, 1, 23, Z - 1);
		lane(1, 17, X - 1, 23);
		b.disc(20, 20, 6.4, 0, BRASS);
		b.disc(20, 20, 5.4, 0, CINDER);
		b.disc(20, 20, 2.4, 0, GRATE);
		gadget(Kind.GUST, 20, 1, 20, 1, 36, 1, 0, 1, 0);
		// 坂1：西の壁を南へ9、南の壁を東へ、16の輪へ
		b.flight(1, 25, 2, 4, 1, 9, ST_SOOT, null);
		deck(1, 34, 23, Z - 1, 9);
		b.flight(24, Z - 4, 1, 4, 10, 7, ST_SOOT, null);
		deck(31, Z - 4, X - 1, Z - 1, 16);
		deck(X - 5, 1, X - 1, Z - 1, 16);
		deck(1, 1, X - 1, 5, 16);
		deck(14, 32, X - 5, 34, 16);
		deck(14, 32, 22, Z - 1, 16);
		// 坂2：西の壁を南へ、32の輪へ
		b.f(1, 16, 5, 4, 16, 6, GRATE);
		b.flight(1, 7, 2, 4, 17, 8, ST_SOOT, null);
		deck(1, 15, 4, 24, 24);
		b.flight(1, 25, 2, 4, 25, 8, ST_SOOT, null);
		deck(1, 33, X - 1, Z - 1, 32);
		deck(X - 5, 14, X - 1, Z - 1, 32);
		deck(5, 14, 8, 33, 32);
		deck(1, 14, 5, 23, 32);
		b.f(1, 32, 25, 4, 32, 32, AIR);
		for (int i = 0; i < 8; i++) b.s(4, 25 + i, 25 + i, ST_SOOT, 2);
		b.f(1, 32, 32, 4, 32, 32, ST_SOOT, 2);
		// 坂を支える持ち送り
		for (int[] p : new int[][] {{4, 34, 8}, {12, 34, 8}, {23, 34, 8}, {X - 5, 5, 15}, {14, 32, 15}, {31, 32, 15}}) {
			b.f(p[0], 1, p[1], p[0], p[2], p[1], GIRDER);
			b.s(p[0], 5, p[1], BULB);
		}
		// 風の途中に浮く鉄の輪と、折れた渡し
		for (int x = 8; x < 32; x++) for (int z = 8; z < 32; z++) {
			double q = Math.hypot(x - 19.5, z - 19.5);
			if (q > 5.6 && q < 8.2 && x + z != 39) b.s(x, 24, z, q > 7.2 ? (x + z) % 7 == 0 ? BULB : RUST : GRATE);
			if (q > 4.6 && q < 6.6) b.s(x, 38, z, (x + z) % 6 == 0 ? BULB : RUST);
		}
		for (int[] c : new int[][] {{12, 19}, {27, 20}, {20, 12}, {19, 27}}) b.f(c[0], 25, c[1], c[0], T - 7, c[1], CHAIN);
		b.f(28, 24, 17, X - 1, 24, 19, GRATE);
		b.f(1, T - 6, 19, X - 1, T - 6, 20, GIRDER);
		b.f(19, T - 6, 1, 20, T - 6, Z - 1, GIRDER);
		b.disc(20, 20, 7, T, SKY);
		for (int x = 13; x <= 26; x += 13) b.f(x, T, 13, x, T, 26, GIRDER);
		gadget(Kind.SAIL, 20, T - 9, 20, 1, 15, 70, 0, 1, 0);
		b.f(20, T - 8, 20, 20, T - 7, 20, CHAIN);
		// 焼けた煉瓦と、足元の火だまり
		for (int y : new int[] {12, 21, 28, 37, 42}) for (int d = 0; d < 4; d++) for (int u : new int[] {11, 27}) {
			wall(d, u, y, SHROOM);
			wall(d, u + 1, y, SHROOM);
		}
		for (int[] c : new int[][] {{9, 9}, {28, 9}, {28, 28}}) {
			b.f(c[0] - 1, 0, c[1] - 1, c[0] + 4, 0, c[1] + 4, TUFF);
			molten(c[0], c[1], c[0] + 3, c[1] + 3);
		}
		block(9, 26, 14, 30, 3, MUD, SOOT);
		b.flight(12, 25, 2, 1, 1, 1, ST_SOOT, null);
		for (int d = 0; d < 4; d++) {
			hearth(d, 9, 5, 5);
			if (d != 3 && d != 2) hearth(d, 27, 5, 5);
		}
		focus(20, 1, 30);
	}

	/** 真鍮の大池を一直線に渡る作業橋。岸の筋、池の踏み石、橋、吊り荷の4つの高さ。 */
	private void catwalk() {
		works(SOOT, BRICK);
		lane(1, 1, X - 1, 7);
		lane(1, 32, X - 1, Z - 1);
		b.f(1, 0, 11, X - 1, 0, 28, TUFF);
		molten(1, 12, X - 1, 27);
		b.f(24, 0, 8, 31, 0, 31, GRATE);
		for (int x : new int[] {24, 31}) b.f(x, 0, 8, x, 0, 31, RUST);
		// 踏み石：岸から橋へ跳び上がる低い道と高い杭
		for (int[] p : new int[][] {{9, 13, 0}, {14, 14, 2}, {19, 13, 4}, {36, 13, 4}, {41, 14, 2}, {46, 13, 0}, {9, 24, 2}, {14, 25, 4}, {41, 25, 4}, {46, 24, 2}, {19, 24, 0}, {36, 24, 0}}) {
			b.f(p[0], 0, p[1], p[0] + 2, p[2], p[1] + 2, SOOT);
			b.f(p[0], p[2], p[1], p[0] + 2, p[2], p[1] + 2, p[2] == 0 ? GRATE : RUST);
			if (p[2] > 0) b.s(p[0] + 1, p[2], p[1] + 1, BULB);
		}
		// 橋：太い背骨と両端の横木
		deck(1, 17, X - 1, 22, 8);
		deck(1, 1, 6, Z - 1, 8);
		deck(X - 6, 1, X - 1, Z - 1, 8);
		b.flight(14, 8, 3, 3, 1, 8, ST_SOOT, null);
		b.flight(41, Z - 10, 1, 3, 1, 8, ST_SOOT, null);
		legs(8, new int[][] {{6, 9}, {6, 30}, {X - 6, 9}, {X - 6, 30}});
		for (int x : new int[] {12, 24, 31, 42}) for (int z : new int[] {17, 22}) b.f(x, 9, z, x, T - 5, z, CHAIN);
		for (int x : new int[] {24, 30}) for (int z : new int[] {17, 21}) {
			b.f(x, 1, z, x + 1, 7, z + 1, GIRDER);
			b.s(x, 5, z, BULB);
		}
		// もう一段上の吊り床。橋から跳んで取る近道
		for (int[] p : new int[][] {{9, 9, 16, 13}, {39, 26, 46, 30}, {24, 24, 31, 28}}) {
			deck(p[0], p[1], p[2], p[3], 12);
			for (int x : new int[] {p[0], p[2]}) for (int z : new int[] {p[1], p[3]}) b.f(x, 13, z, x, T - 1, z, CHAIN);
		}
		gadget(Kind.LOAD, 18.5, 12, 11.5, 0, 9, 1, 26, 0, 40);
		b.f(1, 17, 9, X - 1, 17, 10, GIRDER);
		b.f(1, 17, 29, X - 1, 17, 30, GIRDER);
		ladle(37, 13, 18, T - 1);
		ladle(18, 14, 21, T - 1);
		truss(13);
		for (int x : new int[] {9, 20, 34, 43}) {
			hearth(0, x, 4, 5);
			hearth(2, x, 4, 5);
		}
		cart(17, 8, true, COPPER);
		ingots(35, 8, 6, 3, 2);
		ingots(17, 29, 6, 3, 2);
		for (int[] l : new int[][] {{13, 4}, {28, 4}, {42, 4}, {13, 35}, {28, 35}, {42, 35}}) hangLamp(l[0], 13, l[1]);
		focus(28, 1, 5);
	}

	/** 地金と貨物の街区。東西の筋、南北の張り出し、荷を渡す吊り台、上は天井走行の大梁。 */
	private void crane() {
		works(DEEPTILE, MUD);
		b.checker(8, 1, X - 8, Z - 1, 0, 6, DEEPTILE, TUFF);
		lane(1, 1, 7, Z - 1);
		lane(X - 7, 1, X - 1, Z - 1);
		lane(8, 20, X - 8, 27);
		b.disc(24, 24, 5, 0, BRASS);
		b.disc(24, 24, 4.2, 0, SOOT);
		// 張り出しは端の階段から
		deck(16, 1, 38, 6, 8);
		b.flight(8, 2, 1, 4, 1, 8, ST_SOOT, null);
		deck(9, Z - 6, 31, Z - 1, 8);
		b.flight(39, Z - 5, 3, 4, 1, 8, ST_SOOT, null);
		legs(8, new int[][] {{16, 6}, {24, 6}, {31, 6}, {38, 6}, {9, Z - 6}, {16, Z - 6}, {24, Z - 6}, {31, Z - 6}});
		// 貨物の街区：3・6 の高さで組み、間を跳んで渡る
		cargoBox(10, 9, 17, 12, 1, 3, TEAL);
		cargoBox(10, 13, 13, 18, 1, 3, CRIMSON);
		cargoBox(10, 9, 13, 14, 4, 6, COPPER_OLD);
		cargoBox(30, 9, 37, 13, 1, 3, RUST);
		cargoBox(34, 9, 37, 18, 1, 3, TEAL);
		cargoBox(34, 9, 37, 13, 4, 6, CRIMSON);
		cargoBox(10, 29, 14, 32, 1, 3, RUST);
		cargoBox(10, 33, 18, 37, 1, 3, COPPER_OLD);
		cargoBox(10, 33, 14, 37, 4, 6, TEAL);
		cargoBox(30, 34, 37, 38, 1, 3, CRIMSON);
		cargoBox(34, 29, 37, 38, 1, 3, COPPER_OLD);
		cargoBox(34, 32, 37, 38, 4, 6, RUST);
		// 登り口の木箱
		for (int[] p : new int[][] {{18, 10}, {28, 10}, {19, 34}, {28, 35}}) {
			b.f(p[0], 1, p[1], p[0] + 1, 1, p[1] + 1, BARREL);
			b.s(p[0], 2, p[1], HAY);
		}
		// 天井走行の梁と台車、張り出しをつなぐ吊り荷2本
		for (int z : new int[] {8, 38}) b.f(1, 17, z, X - 1, 17, z + 1, GIRDER);
		for (int x : new int[] {11, 35}) {
			b.f(x, 16, 1, x + 1, 16, Z - 1, RUST);
			for (int z : new int[] {8, 38}) b.f(x, 9, z, x, 15, z, CHAIN);
		}
		b.f(11, 18, 22, 36, 19, 25, RUST);
		b.f(22, 15, 22, 25, 17, 25, SOOT);
		b.f(23, 14, 23, 24, 14, 24, BULB);
		gadget(Kind.LOAD, 19.5, 8, 8.5, 0, T - 10, 1, 30, 2, 0);
		gadget(Kind.LOAD, 28.5, 8, 38.5, 0, T - 10, 1, -30, 2, 60);
		truss(12);
		gear(3, 15, 24, 0, 9, 20);
		gear(X - 2, 15, 20, 0, 8, -24);
		hearth(0, 10, 4, 5);
		hearth(2, 34, 4, 5);
		hearth(1, 9, 5, 6);
		hearth(1, 34, 5, 6);
		hearth(3, 9, 5, 6);
		hearth(3, 34, 5, 6);
		for (int[] l : new int[][] {{4, 12}, {4, 36}, {43, 12}, {43, 36}, {16, 24}, {32, 24}}) hangLamp(l[0], 12, l[1]);
		focus(24, 1, 24);
	}

	/** 鉱滓を捨てる谷。両岸の崖を高い橋が結ぶが、まん中は落ちている。谷底は一直線の広い道。 */
	private void slag() {
		works(TUFF, MUD);
		int far = Z - 9;
		b.f(1, 1, 1, X - 1, 7, 9, SOOT);
		b.f(1, 1, far, X - 1, 7, Z - 1, SOOT);
		b.f(1, 8, 1, X - 1, 8, 9, DEEPTILE);
		b.f(1, 8, far, X - 1, 8, Z - 1, DEEPTILE);
		b.f(1, 8, 9, X - 1, 8, 9, RUST);
		b.f(1, 8, far, X - 1, 8, far, RUST);
		// 崖の肌：むき出しの滓と、光る割れ目
		for (int x = 1; x < X; x++) for (int z : new int[] {9, far}) for (int y = 1; y <= 7; y++) {
			int q = Math.floorMod(x * 7 + y * 3 + z, 13);
			if (q < 3) b.s(x, y, z, q == 0 ? SHROOM : TUFF);
		}
		for (int x = 1; x < X; x++) {
			int s = (int) Math.round(1.5 * Math.sin(x * 0.35));
			b.f(x, 0, 23 + s, x, 0, 32 + s, CINDER);
			molten(x, 24 + s, x, 31 + s);
		}
		lane(16, 10, 23, far - 1);
		b.f(17, 0, 22, 22, 0, 33, GRATE);
		// 崖を登る階段（対角に）
		b.flight(1, 17, 0, 4, 1, 8, ST_SOOT, SOOT);
		b.flight(X - 4, far - 8, 2, 4, 1, 8, ST_SOOT, SOOT);
		// 落ちた橋：谷の上に突き出す両端と、折れて残った支柱の頭
		deck(17, 10, 22, 21, 9);
		deck(17, 36, 22, far - 1, 9);
		b.f(17, 9, 21, 18, 9, 21, AIR);
		b.f(21, 9, 36, 22, 9, 36, AIR);
		b.s(17, 9, 20, AIR);
		b.f(13, 1, 27, 14, 7, 28, GIRDER);
		b.f(12, 8, 26, 15, 8, 29, RUST);
		b.f(25, 1, 27, 26, 9, 28, GIRDER);
		b.f(24, 10, 26, 27, 10, 29, RUST);
		for (int x : new int[] {17, 22}) for (int z : new int[] {12, 19, 38, far - 3}) b.f(x, 10, z, x, T - 5, z, CHAIN);
		// 西の岩棚（高さ4）と東の岩棚
		heap(6, 43, 4.6, 4, TUFF, SHROOM);
		lane(1, 33, 16, 38);
		lane(23, 17, X - 1, 22);
		lane(16, 10, 23, far - 1);
		b.f(17, 0, 22, 22, 0, 33, GRATE);
		heap(31, 12, 5.4, 6, TUFF, SHROOM);
		b.f(1, 1, 20, 3, 4, 36, TUFF);
		b.f(1, 4, 20, 3, 4, 36, SOOT);
		b.f(1, 1, 18, 3, 2, 19, TUFF);
		b.f(X - 3, 1, 24, X - 1, 4, 37, TUFF);
		b.f(X - 3, 4, 24, X - 1, 4, 37, SOOT);
		b.f(X - 5, 1, 34, X - 4, 2, 37, TUFF);
		b.f(1, 1, 33, 3, 4, 38, AIR);
		// 南の崖の上から注ぐ取鍋
		ladle(8, 12, 41, T - 1);
		b.f(12, 15, 41, 12, 15, 41, MOLTEN);
		b.f(12, 1, 41, 12, 14, 41, MOLTEN);
		b.f(11, 0, 40, 13, 0, 42, CINDER);
		b.s(12, 0, 41, MOLTEN);
		for (int[] c : new int[][] {{5, 3}, {30, 2}}) cart(c[0], c[1], true, SHROOM);
		cart(30, Z - 4, true, TUFF);
		cart(5, Z - 5, true, SHROOM);
		b.f(1, 16, 14, X - 1, 16, 15, GIRDER);
		b.f(1, 16, 40, X - 1, 16, 41, GIRDER);
		truss(14);
		gear(2, 14, 28, 0, 10, 18);
		gear(X - 1, 15, 30, 0, 7, -25);
		hearth(1, 40, 4, 5);
		hearth(3, 24, 6, 7);
		for (int[] l : new int[][] {{8, 14}, {31, 20}, {8, 28}, {31, 34}, {19, 5}, {19, Z - 5}}) hangLamp(l[0], 14, l[1]);
		focus(11, 1, 15);
	}

	/** 部屋いっぱいの釣り鐘。まわりの溝を真鍮が巡り、二つに切れた足場の輪が囲む。 */
	private void bell() {
		works(SAND, BRICK);
		lane(1, 1, 7, Z - 1);
		lane(X - 7, 1, X - 1, Z - 1);
		b.disc(20, 20, 11, 0, CINDER);
		b.disc(20, 20, 10, 0, MOLTEN);
		b.disc(20, 20, 7.2, 0, SOOT);
		b.f(17, 0, 8, 22, 0, 31, GRATE);
		b.f(8, 0, 17, 31, 0, 22, GRATE);
		b.disc(20, 20, 6.4, 0, BRASS);
		b.disc(20, 20, 5.4, 0, SOOT);
		// 裾の広がった鐘（下をくぐって中に入れる）
		double[] rad = {7.4, 7, 6.6, 6.3, 6.1, 6, 5.9, 5.7, 5.4, 4.9, 4, 2.6};
		for (int y = 5; y <= 16; y++) for (int x = 12; x <= 27; x++) for (int z = 12; z <= 27; z++) {
			double q = Math.hypot(x - 19.5, z - 19.5), rr = rad[y - 5];
			if (q <= rr && (q > rr - 1.2 || y >= 14)) b.s(x, y, z, y == 5 || y == 10 ? BRASS : y == 7 && (x + z) % 4 == 0 ? CHISEL : COPPER_OLD);
		}
		b.f(19, 9, 19, 20, 13, 20, CHAIN);
		b.f(18, 7, 18, 21, 8, 21, BRASS);
		b.f(19, 17, 19, 20, T - 1, 20, CHAIN);
		b.f(1, T - 3, 19, X - 1, T - 2, 20, GIRDER);
		for (int x : new int[] {9, 29}) for (int z : new int[] {9, 29}) ironPier(x, z);
		// 足場の輪：北東と南西の2つのL字。切れ目は跳んで渡る
		deck(23, 9, 30, 12, 9);
		deck(27, 9, 30, 28, 9);
		deck(9, 27, 16, 30, 9);
		deck(9, 11, 12, 30, 9);
		b.flight(14, 9, 1, 3, 1, 9, ST_SOOT, null);
		b.flight(25, 28, 3, 3, 1, 9, ST_SOOT, null);
		legs(9, new int[][] {{23, 12}, {30, 15}, {30, 24}, {16, 27}, {9, 15}, {9, 24}});
		for (int x : new int[] {9, 29}) ironPier(x, x);
		// 鐘を回す歯車の列と、上の梁
		b.f(9, 15, 1, 10, 15, Z - 1, RUST);
		b.f(29, 15, 1, 30, 15, Z - 1, RUST);
		gear(20, 15, 3, 2, 9, 22);
		gear(20, 15, Z - 2, 2, 9, -22);
		// 砂の型と、小さな鐘の試し打ち
		for (int x0 : new int[] {9, 25}) for (int z0 : new int[] {2, 34}) {
			b.f(x0, 1, z0, x0 + 5, 1, z0 + 3, SAND);
			b.f(x0 + 1, 2, z0 + 1, x0 + 4, 2, z0 + 2, x0 == 9 ? COPPER_OLD : SAND);
			b.s(x0 + 2, 3, z0 + 1, BRASS);
		}
		for (int d : new int[] {0, 2}) hearth(d, 17, 6, 6);
		for (int d : new int[] {1, 3}) {
			hearth(d, 9, 5, 5);
			hearth(d, 26, 5, 5);
		}
		for (int[] l : new int[][] {{4, 10}, {4, 29}, {35, 10}, {35, 29}}) hangLamp(l[0], 12, l[1]);
		focus(35, 1, 20);
	}

	// ===== 小部屋 =====

	/** 型の棚の倉。まん中の大棚の上が道になり、北と南の扉の張り出しへZ字につながる。 */
	private void molds() {
		works(CINDER, MUD);
		lane(1, 1, X - 1, 6);
		lane(1, 17, X - 1, 22);
		deck(8, 1, 15, 8, 8);
		deck(24, 15, 31, Z - 1, 8);
		deck(8, 9, 29, 14, 8);
		b.flight(37, 10, 3, 4, 1, 8, ST_SOOT, null);
		// 大棚2つ：鉄骨の枠に砂型と焼けた型
		for (int x0 : new int[] {8, 20}) {
			for (int x = x0; x <= x0 + 9; x += 3) for (int z : new int[] {9, 14}) b.f(x, 1, z, x, 7, z, GIRDER);
			b.f(x0, 1, 10, x0 + 9, 1, 13, SOOT);
			b.f(x0, 4, 9, x0 + 9, 4, 14, RUST);
			for (int x = x0 + 1; x < x0 + 9; x += 3) {
				b.f(x, 2, 10, x + 1, 3, 13, r.nextInt(3) == 0 ? SHROOM : SAND);
				b.f(x, 5, 10, x + 1, 5 + r.nextInt(2), 13, r.nextBoolean() ? COPPER : BRASS);
			}
		}
		legs(8, new int[][] {{8, 7}, {15, 7}, {24, 16}, {31, 16}});
		// 壁ぎわの高い棚と、滑車で吊った大きな型
		b.f(18, 11, 1, 37, 11, 2, RUST);
		b.f(2, 11, Z - 2, 21, 11, Z - 1, RUST);
		for (int x = 19; x < 37; x += 5) b.f(x, 12, 1, x + 2, 12, 2, r.nextBoolean() ? SAND : COPPER);
		for (int x = 3; x < 20; x += 5) b.f(x, 12, Z - 2, x + 2, 12, Z - 1, r.nextBoolean() ? SAND : BRASS);
		gear(20, 12, 5, 2, 5, 20);
		gear(20, 12, 18, 2, 5, -20);
		truss(8);
		hearth(1, 10, 4, 5);
		hearth(3, 10, 4, 5);
		hearth(0, 26, 4, 5);
		hearth(2, 10, 4, 5);
		hangLamp(28, 11, 5);
		hangLamp(11, 11, 19);
		hangLamp(35, 11, 17);
		focus(34, 1, 5);
	}

	/** 高架の送り帯と床の送り帯。長い帯の上を走り、刻印機をくぐるか跳び越える。 */
	private void belts() {
		works(DEEPTILE, BRICK);
		lane(1, 16, X - 1, 22);
		int i = 0;
		// 床の帯
		b.f(8, 0, 25, 31, 0, 27, BELT, 3);
		hazard(8, 25, 31, 27);
		b.f(7, 0, 24, 32, 0, 24, RUST);
		b.f(7, 0, 28, 32, 0, 28, RUST);
		for (int k = 0; k < 3; k++) gadget(Kind.CARGO, 32, 1, 26.5, 0, 1, 2, -24, 0, i++ * 47);
		// 高さ4の高架の帯：両端に幅のある階段
		b.f(6, 1, 9, 33, 3, 13, SOOT);
		b.f(6, 4, 9, 33, 4, 13, RUST);
		b.f(6, 4, 10, 33, 4, 12, BELT, 1);
		for (int x = 8; x < 33; x += 5) {
			b.f(x, 1, 9, x + 2, 2, 9, COPPER);
			b.f(x, 1, 13, x + 2, 2, 13, COPPER);
			b.s(x + 1, 3, 9, BULB);
			b.s(x + 1, 3, 13, BULB);
		}
		b.flight(2, 9, 1, 5, 1, 4, ST_SOOT, SOOT);
		b.flight(37, 9, 3, 5, 1, 4, ST_SOOT, SOOT);
		hazard(6, 9, 33, 13);
		for (int k = 0; k < 3; k++) gadget(Kind.CARGO, 6, 5, 11.5, 0, 1, 2, 28, 0, i++ * 47);
		// 刻印機：下は帯がくぐり、上は乗れる
		for (int x : new int[] {11, 25}) {
			for (int z : new int[] {8, 14}) b.f(x, 1, z, x + 3, 9, z, COPPER_OLD);
			b.f(x, 8, 8, x + 3, 9, 14, SOOT);
			b.ring(x, 8, x + 3, 14, 9, RUST);
			b.f(x + 1, 6, 8, x + 2, 6, 8, SHROOM);
			b.f(x + 1, 6, 14, x + 2, 6, 14, SHROOM);
			b.f(x + 1, 10, 11, x + 2, T - 1, 11, GIRDER);
			b.f(x + 1, 7, 9, x + 2, 7, 13, IRONBARS);
		}
		for (int x : new int[] {12, 24}) {
			b.f(x, 1, 24, x + 3, 5, 24, COPPER_OLD);
			b.f(x, 1, 28, x + 3, 5, 28, COPPER_OLD);
			b.f(x, 5, 24, x + 3, 6, 28, SOOT);
			b.f(x + 1, 3, 24, x + 2, 3, 24, SHROOM);
		}
		// 刻印機の頭をつなぐ梁
		b.f(1, 9, 11, 10, 9, 12, GIRDER);
		b.f(15, 9, 11, 24, 9, 12, GIRDER);
		b.f(29, 9, 11, X - 1, 9, 12, GIRDER);
		for (int x : new int[] {13, 25}) b.f(x, 10, 14, x + 1, 10, Z - 1, GIRDER);
		gear(20, 7, 7.5, 2, 5, 50);
		gear(4, 11, 24, 0, 5, 40);
		// 荷の島
		cargoBox(12, 2, 16, 5, 1, 3, TEAL);
		cargoBox(23, 2, 27, 5, 1, 3, CRIMSON);
		crates(18, 3, 1, 3);
		truss(8);
		hearth(1, 5, 4, 5);
		hearth(3, 24, 4, 5);
		hearth(0, 17, 5, 5);
		hangLamp(7, 11, 19);
		hangLamp(20, 11, 19);
		hangLamp(33, 11, 19);
		hangLamp(20, 11, 4);
		focus(20, 1, 19);
	}

	/** 天井の落とし樋から石炭がなだれ落ちる。山を駆け上がって、頭上の送炭橋へ跳び移る。 */
	private void coal() {
		works(CINDER, SOOT);
		lane(1, 1, X - 1, 6);
		// 斜めの落とし樋と、裾に広がる石炭の山
		heap(16, Z - 1, 10, 7, COAL, SHROOM);
		for (int i = 0; i < 7; i++) {
			b.f(12, T - 1 - i, Z - 1 - i / 2, 20, T - 1 - i, Z - 1 - i / 2, RUST);
			b.f(13, T - i, Z - 1 - i / 2, 19, T - i, Z - 1 - i / 2, COAL);
			b.f(12, T - i, Z - 1 - i / 2, 12, T - i, Z - 1 - i / 2, GIRDER);
			b.f(20, T - i, Z - 1 - i / 2, 20, T - i, Z - 1 - i / 2, GIRDER);
		}
		// 送炭橋
		deck(10, 8, X - 1, 11, 8);
		b.flight(2, 8, 1, 4, 1, 8, ST_SOOT, null);
		legs(8, new int[][] {{10, 11}, {18, 11}, {26, 11}, {26, 8}});
		b.f(13, 9, 9, 17, 9, 10, COAL);
		b.ring(12, 8, 18, 11, 9, RUST);
		b.f(18, 9, 9, 18, 9, 10, RUST);
		// 焚き口と、巻き上げの滑車
		b.f(1, 12, 13, X - 1, 12, 14, GIRDER);
		gear(6, 11, 12.4, 2, 6, 28);
		gear(26, 11, 12.4, 2, 6, 28);
		cart(23, 13, true, COAL);
		track(3, 14, 21, 14, true);
		hearth(0, 11, 9, 5);
		hearth(1, 9, 5, 5);
		hearth(3, 10, 4, 5);
		truss(8);
		for (int x : new int[] {6, 16, 25}) hangLamp(x, 11, 4);
		hangLamp(4, 10, 19);
		hangLamp(27, 10, 19);
		focus(22, 1, 5);
	}

	/** 焼けた鉄を浸ける高い水槽2つ。蒸気に乗って、頭上の吊り桁へ。 */
	private void quench() {
		works(DEEPTILE, TEAL);
		lane(1, 1, X - 1, 6);
		lane(1, 17, X - 1, 22);
		for (int x : new int[] {5, 18}) {
			b.f(x, 1, 8, x + 8, 1, 13, IRON);
			b.f(x, 2, 8, x + 8, 2, 13, WATER);
			b.ring(x, 8, x + 8, 13, 2, COPPER_GREEN);
			for (int px : new int[] {x, x + 8}) for (int z : new int[] {8, 13}) b.f(px, 1, z, px, 2, z, GIRDER);
			for (int px = x + 2; px <= x + 6; px += 4) {
				b.s(px, 1, 8, BULB);
				b.s(px, 1, 13, BULB);
			}
			// 吊った焼け棒
			for (int px : new int[] {x + 2, x + 6}) {
				b.f(px, 5, 10, px, 6, 10, CHAIN);
				b.f(px, 3, 9, px, 4, 12, r.nextBoolean() ? SHROOM : RUST);
			}
		}
		// 吊り桁の道（高さ7）
		deck(3, 9, 28, 12, 7);
		b.f(14, 7, 10, 17, 7, 11, AIR);
		for (int x : new int[] {3, 13, 18, 28}) for (int z : new int[] {9, 12}) b.f(x, 8, z, x, T - 1, z, CHAIN);
		legs(7, new int[][] {{3, 9}, {3, 12}, {28, 9}, {28, 12}});
		gadget(Kind.STEAM, 16, 1, 11, 1, 9, 1, 0, 1, 0);
		b.f(15, 0, 10, 16, 0, 11, CHISEL);
		// 上の配管の束。足場にもなる
		b.f(1, 11, 7, X - 1, 12, 8, COPPER_GREEN);
		b.f(1, 11, 16, X - 1, 12, 17, COPPER);
		for (int x = 4; x < X; x += 8) for (int z : new int[] {7, 16}) b.f(x, 11, z, x, 12, z + 1, BRASS);
		gear(1.9, 7, 12, 0, 6, 30);
		gear(X - 0.9, 7, 12, 0, 6, -30);
		hearth(0, 13, 6, 5);
		hearth(2, 13, 6, 5);
		hangLamp(8, 11, 4);
		hangLamp(23, 11, 4);
		hangLamp(8, 11, 19);
		hangLamp(23, 11, 19);
		focus(16, 1, 18);
	}

	/** 鍛冶場の長屋。一続きの屋根裏が2階の道になり、まん中に大金床の島。 */
	private void forges() {
		works(TUFF, BRICK);
		lane(1, 1, X - 1, 6);
		// 4軒の鍛冶場。屋根は通しの板敷き
		for (int i = 0; i < 4; i++) {
			int x = 7 + i * 7;
			b.f(x, 1, Z - 1, x + 4, 5, Z - 1, BRICK);
			b.f(x, 1, Z - 3, x + 4, 2, Z - 2, BRICK);
			b.f(x + 1, 2, Z - 3, x + 3, 2, Z - 2, SHROOM);
			b.f(x + 1, 3, Z - 1, x + 3, 4, Z - 1, SHROOM);
			b.f(x + 5, 1, 18, x + 5, 5, Z - 1, i % 2 == 0 ? SOOT : RUST);
			b.f(x + 1, 6, Z - 2, x + 3, 9, Z - 1, MUD);
			b.f(x + 2, 10, Z - 1, x + 2, T - 1, Z - 1, COPPER);
			b.f(x + 1, 8, Z - 2, x + 3, 8, Z - 2, AMBER);
		}
		b.f(6, 1, 18, 6, 5, Z - 1, SOOT);
		b.f(6, 5, 17, 34, 5, Z - 1, SPRUCE);
		b.f(6, 5, 17, 34, 5, 17, RUST);
		for (int i = 0; i < 4; i++) {
			b.f(8 + i * 7, 5, Z - 2, 10 + i * 7, 9, Z - 1, MUD);
			b.f(8 + i * 7, 7, Z - 2, 10 + i * 7, 8, Z - 2, SHROOM);
		}
		for (int x = 6; x <= 34; x += 7) b.f(x, 1, 17, x, 4, 17, GIRDER);
		// 屋根への広い階段
		b.flight(4, 13, 1, 3, 1, 5, ST_SOOT, SOOT);
		b.f(9, 1, 13, 12, 5, 16, SOOT);
		b.f(9, 5, 13, 12, 5, 16, DEEPTILE);
		// 大金床の島と、道具の作業台
		block(15, 9, 23, 13, 2, SOOT, TUFF);
		b.f(17, 3, 10, 21, 3, 12, IRON);
		b.f(18, 4, 10, 20, 4, 12, IRON);
		b.f(16, 5, 10, 22, 5, 12, SMOOTH);
		b.f(18, 5, 11, 20, 5, 11, SHROOM);
		b.f(28, 1, 10, 33, 3, 12, SPRUCE);
		b.f(28, 3, 10, 33, 3, 12, RUST);
		b.f(29, 2, 10, 32, 2, 10, COPPER);
		// 横木と大きな跳ね槌
		b.f(1, 10, 11, X - 1, 10, 12, BEAM_LIGHT, 1);
		b.f(18, 9, 11, 20, 9, 12, CHAIN);
		gear(24.5, 11, 9, 2, 6, 40);
		truss(8);
		hearth(0, 17, 6, 5);
		hearth(0, 33, 4, 5);
		hearth(0, 2, 4, 5);
		hangLamp(8, 11, 5);
		hangLamp(20, 11, 4);
		hangLamp(32, 11, 5);
		hangLamp(37, 11, 14);
		focus(26, 1, 5);
	}

	/** 砂型ならし場。2つの高い砂床に大きな歯車と鍵の形が焼き付き、上を長いならし梁が渡る。 */
	private void sand() {
		works(SAND, MUD);
		lane(1, 1, 6, Z - 1);
		lane(25, 1, X - 1, Z - 1);
		int[][] beds = {{1, 9, 3}, {14, 22, 2}};
		for (int i = 0; i < 2; i++) {
			int z0 = beds[i][0], z1 = beds[i][1], h = beds[i][2];
			b.f(9, 1, z0, 22, h, z1, SAND);
			b.ring(9, z0, 22, z1, h, BEAM_LIGHT);
			for (int x : new int[] {9, 15, 22}) for (int z : new int[] {z0, z1}) b.f(x, 1, z, x, h, z, GIRDER);
			// 焼き付いた型：歯車／鍵
			if (i == 0) {
				for (int k = 0; k < 8; k++) {
					double a = Math.PI * k / 4;
					b.s((int) Math.floor(16 + Math.cos(a) * 3.6), h, (int) Math.floor(5.5 + Math.sin(a) * 3.2), COPPER);
				}
				b.disc(16, 5.5, 2.9, h, COPPER);
				b.disc(16, 5.5, 1.3, h, SHROOM);
			} else {
				b.disc(13, 18.5, 2.3, h, COPPER);
				b.disc(13, 18.5, 1.1, h, SHROOM);
				b.f(15, h, 18, 20, h, 18, COPPER);
				b.f(18, h, 19, 18, h, 20, COPPER);
				b.f(20, h, 19, 20, h, 20, COPPER);
			}
		}
		b.flight(9, 10, 1, 1, 1, 2, ST_SOOT, SOOT);
		b.f(11, 1, 10, 12, 2, 10, SOOT);
		b.flight(20, 13, 3, 1, 1, 1, ST_SOOT, null);
		// ならし梁の天秤（高さ7と9の段ちがい）
		b.f(15, 7, 2, 16, 7, 21, BEAM_LIGHT);
		b.f(8, 9, 11, 23, 9, 12, BEAM_LIGHT, 1);
		b.f(15, 10, 11, 16, T - 1, 12, GIRDER);
		for (int x : new int[] {9, 22}) {
			b.f(x, 6, 11, x, 8, 11, CHAIN);
			b.f(x - 1, 5, 10, x + 1, 5, 12, RUST);
			b.s(x, 5, 11, BULB);
		}
		// 頭上の砂つぼ
		b.f(12, 11, 1, 19, T - 1, 3, COPPER_OLD);
		b.f(13, 10, 1, 18, 10, 3, RUST);
		gear(16, 10, 12.8, 2, 5, 24);
		truss(8);
		hearth(3, 10, 4, 5);
		hearth(1, 10, 4, 5);
		hearth(2, 13, 6, 6);
		hangLamp(4, 10, 6);
		hangLamp(4, 10, 17);
		hangLamp(27, 10, 6);
		hangLamp(27, 10, 17);
		focus(5, 1, 12);
	}

	/** 大管。両端の輪は継ぎ目。3×3 で上に乗れる。 */
	private void pipe(int x0, int y0, int z0, int x1, int y1, int z1, Mat m) {
		b.f(x0, y0, z0, x1, y1, z1, m);
		int dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
		int n = Math.max(dx, Math.max(dy, dz));
		for (int i = 0; i <= n; i += 5) {
			if (dx == n) b.f(x0 + i, y0, z0, x0 + i, y1, z1, RUST);
			else if (dz == n) b.f(x0, y0, z0 + i, x1, y1, z0 + i, RUST);
			else b.f(x0, y0 + i, z0, x1, y0 + i, z1, RUST);
		}
	}

	/** 太い管の森。床の管を跳び、宙の管をくぐり、立ち管の間を縫う。両わきはまっすぐ抜ける。 */
	private void pipes() {
		works(DEEPTILE, DEEPBRICK);
		b.f(7, 0, 1, 24, 0, Z - 1, GRATE);
		lane(1, 1, 6, Z - 1);
		lane(25, 1, X - 1, Z - 1);
		// 床を這う管（高さ3）と、宙を渡る管（下を4でくぐる）
		pipe(9, 1, 5, 18, 3, 7, COPPER_OLD);
		pipe(13, 1, 1, 15, 3, 4, COPPER_GREEN);
		pipe(13, 1, 24, 22, 3, 26, COPPER);
		pipe(16, 1, 27, 18, 3, Z - 1, COPPER_OLD);
		pipe(8, 5, 9, 23, 7, 11, COPPER);
		pipe(8, 5, 20, 23, 7, 22, COPPER_GREEN);
		// 立ち管（太さ3）
		for (int[] p : new int[][] {{21, 5}, {8, 24}}) {
			pipe(p[0], 1, p[1], p[0] + 2, T - 1, p[1] + 2, COPPER_OLD);
			b.f(p[0], 6, p[1], p[0] + 2, 6, p[1] + 2, BULB);
		}
		for (int[] p : new int[][] {{8, 9}, {21, 9}, {8, 20}, {21, 20}}) {
			b.f(p[0], 1, p[1] + 1, p[0], 4, p[1] + 1, GIRDER);
			b.f(p[0] + 2, 1, p[1] + 1, p[0] + 2, 4, p[1] + 1, GIRDER);
		}
		// 頭の上を越える管は y=9 より上
		pipe(1, 10, 14, X - 1, 12, 16, COPPER_GREEN);
		pipe(9, 10, 8, 11, 12, Z - 1, COPPER);
		pipe(20, 10, 1, 22, 12, 13, COPPER_OLD);
		b.disc(16, 15.5, 4.4, 0, RUST);
		b.disc(16, 15.5, 3.4, 0, IRON);
		b.f(15, 9, 14, 16, 9, 16, BULB);
		gadget(Kind.STEAM, 12.5, 1, 13.5, 1, 9, 1, 0, 1, 30);
		b.s(12, 0, 13, CHISEL);
		gadget(Kind.STEAM, 19.5, 1, 28.5, 1, 9, 1, 0, 1, 80);
		b.s(19, 0, 28, CHISEL);
		gear(16, 6, 12.6, 2, 5, 40);
		gear(16, 6, 19.4, 2, 5, -40);
		hearth(0, 9, 3, 4);
		hearth(2, 20, 3, 4);
		hearth(1, 9, 5, 5);
		hearth(3, 10, 4, 5);
		for (int[] l : new int[][] {{4, 7}, {4, 24}, {27, 7}, {27, 24}}) hangLamp(l[0], 11, l[1]);
		focus(17, 1, 16);
	}

	/** 中2階に硝子張りの帳場。広い階段と、向かいの棚の頭をつなぐ梁。 */
	private void office() {
		works(SPRUCE, MUD);
		lane(1, 1, X - 1, 6);
		b.f(1, 8, 14, X - 1, 8, Z - 1, SPRUCE);
		b.f(1, 8, 14, X - 1, 8, 14, RUST);
		b.f(1, 9, 14, 17, 12, 14, GLASS);
		for (int x : new int[] {1, 5, 9, 13, 17}) b.f(x, 9, 14, x, 12, 14, DARKWOOD);
		b.f(1, 12, 14, X - 1, 12, 14, DARKWOOD);
		b.f(6, 9, 14, 8, 11, 14, AIR);
		b.flight(10, 11, 1, 3, 1, 8, ST_SOOT, null);
		b.f(18, 8, 11, 21, 8, 13, SPRUCE);
		legs(8, new int[][] {{1, 14}, {9, 14}, {18, 14}, {21, 11}});
		// 帳場：長机と帳簿棚、秤
		b.f(3, 9, 18, 9, 9, 19, TOP_DARK);
		b.s(4, 10, 18, CANDLES);
		b.s(8, 10, 19, CANDLES);
		b.s(6, 9, 20, ST_DARK, 2);
		b.f(1, 9, 16, 1, 12, 21, SHELF);
		b.f(10, 9, Z - 1, 15, 12, Z - 1, SHELF);
		b.f(14, 9, 17, 16, 9, 18, BRASS);
		b.s(15, 10, 17, COPPER);
		// 1階：書類箱の島と金庫
		b.f(10, 1, 18, 15, 3, 20, SPRUCE);
		b.ring(10, 18, 15, 20, 3, RUST);
		b.f(11, 2, 18, 14, 2, 18, BRASS);
		b.f(9, 1, Z - 1, 14, 5, Z - 1, SHELF);
		b.f(10, 7, 16, 14, 7, 16, BULB);
		b.f(3, 7, 17, 3, 7, 19, BULB);
		b.f(20, 7, 17, 20, 7, 19, BULB);
		// 向かいの壁の高い棚と、そこへ渡る梁
		b.f(9, 10, 1, 14, 10, 3, RUST);
		b.f(10, 11, 1, 13, 12, 1, SHELF);
		b.f(3, 9, 4, 4, 9, 13, GIRDER);
		gear(18.5, 11, 1.8, 2, 5, 12);
		truss(8);
		hearth(3, 9, 4, 5);
		hearth(0, 10, 4, 5);
		hangLamp(6, 12, 8);
		hangLamp(16, 12, 6);
		b.f(8, T - 1, 18, 14, T - 1, 18, BULB);
		focus(5, 1, 9);
	}

	/** 職人の詰所。まん中に2段の寝台の塔、上は屋根裏の物干し場。 */
	private void lockers() {
		works(SPRUCE, MUD);
		// 両側へ落ちる屋根裏の垂木
		for (int x = 1; x < X; x++) {
			int drop = Math.max(0, 4 - Math.min(x, X - x));
			if (drop > 0) b.f(x, T - drop, 1, x, T - 1, Z - 1, SPRUCE);
			for (int z : new int[] {4, 12, 19}) b.s(x, T - 1 - drop, z, BEAM, 1);
		}
		lane(1, 1, 6, Z - 1);
		lane(17, 1, X - 1, Z - 1);
		// 寝台の塔（3・6の段で登れる）
		b.f(8, 3, 2, 15, 3, 8, DARKWOOD);
		b.f(10, 6, 2, 15, 6, 8, DARKWOOD);
		for (int x : new int[] {8, 15}) for (int z : new int[] {2, 8}) b.f(x, 1, z, x, x == 8 ? 3 : 6, z, BEAM_LIGHT);
		for (int z : new int[] {2, 8}) b.f(10, 4, z, 10, 6, z, BEAM_LIGHT);
		b.f(11, 1, 3, 14, 2, 7, SPRUCE);
		b.f(11, 1, 3, 14, 1, 7, SHELF);
		b.f(11, 7, 3, 14, 7, 4, RED_CARPET);
		b.f(11, 7, 6, 14, 7, 7, BLUE_CARPET);
		b.f(11, 4, 3, 14, 4, 4, GREEN_CARPET);
		b.f(11, 4, 6, 14, 4, 7, RED_CARPET);
		b.f(8, 1, 9, 9, 1, 9, SPRUCE);
		b.f(8, 1, 7, 9, 2, 8, SPRUCE);
		// まるい火鉢と、天井へ抜ける煙突
		b.disc(12, 13, 3.4, 0, TUFF);
		b.f(11, 1, 12, 12, 2, 13, SOOT);
		b.f(11, 1, 12, 12, 1, 12, FURNACE, 0);
		b.s(11, 2, 12, SHROOM);
		b.f(12, 3, 13, 12, T - 1, 13, RUST);
		// 長卓と道具棚の島
		b.f(9, 1, 17, 14, 1, 18, DARKWOOD);
		b.s(10, 2, 17, CANDLES);
		b.s(13, 2, 18, CANDLES);
		b.f(8, 1, Z - 2, 15, 3, Z - 1, BEAM_LIGHT);
		for (int x = 8; x <= 14; x += 2) b.f(x, 2, Z - 2, x, 2, Z - 2, new Mat[] {CRIMSON, NAVY, COPPER, OLIVE}[x / 2 % 4]);
		// 屋根裏の物干しの板道
		b.f(7, 9, 16, 16, 9, Z - 1, SPRUCE);
		b.f(7, 9, 16, 16, 9, 16, RUST);
		b.f(13, 9, 9, 14, 9, 15, BEAM_LIGHT);
		b.f(3, 9, 17, 6, 9, 18, BEAM_LIGHT, 1);
		b.f(8, 12, 17, 15, 12, 17, FENCE);
		for (int x = 9; x <= 14; x += 2) b.f(x, 11, 17, x, 11, 17, new Mat[] {WHITE, CRIMSON, OLIVE, NAVY}[x / 2 % 4]);
		hearth(1, 9, 5, 5);
		hearth(3, 9, 4, 5);
		hearth(0, 10, 3, 5);
		gear(16.6, 11, 12, 0, 5, 24);
		hangLamp(6, 10, 5);
		hangLamp(17, 10, 5);
		hangLamp(17, 10, 18);
		hangLamp(4, 10, 13);
		focus(5, 1, 13);
	}

	/** 家ほどもある革張りの大ふいご。斜めの背を駆け上がって、送風管と梁へ。 */
	private void bellows() {
		works(DEEPTILE, BRICK);
		lane(1, 1, X - 1, 6);
		lane(16, 7, 23, Z - 1);
		// 大ふいご：南へ行くほど開く。背は一段ずつ高くなり、歩いて登れる
		for (int i = 0; i < 12; i++) {
			int z = 9 + i, top = 1 + Math.min(7, i * 2 / 3 + 1);
			b.f(3, 1, z, 13, top, z, i % 2 == 0 ? CRIMSON : ROSEWOOD);
			b.f(3, 1, z, 13, 1, z, BEAM_LIGHT);
			b.f(3, top, z, 13, top, z, BEAM_LIGHT, 1);
			for (int x : new int[] {3, 13}) b.s(x, top, z, RUST);
			if (i % 3 == 1) b.f(8, top, z, 8, top, z, BRASS);
		}
		b.f(7, 1, 7, 9, 2, 8, COPPER);
		b.f(4, 2, 20, 12, 7, 20, BEAM_LIGHT, 1);
		for (int x : new int[] {4, 12}) b.f(x, 3, 20, x, 6, 20, BRASS);
		// 小さい立ちふいご2つ
		for (int z0 : new int[] {9, 16}) {
			for (int y = 1; y <= 5; y++) {
				int in = y % 2;
				b.f(25 + in, y, z0 + in, 30, y, z0 + 5 - in, in == 1 ? CRIMSON : BEAM_LIGHT);
			}
			b.f(25, 6, z0, 30, 6, z0 + 5, RUST);
			b.f(26, 6, z0 + 1, 29, 6, z0 + 4, DARKWOOD);
			b.f(24, 1, z0 + 1, 24, 2, z0 + 3, SOOT);
			b.f(24, 1, z0 + 4, 24, 1, z0 + 4, SOOT);
			b.f(24, 4, z0 + 2, 25, 4, z0 + 3, BRASS);
		}
		// 押し棒と大歯車
		b.f(1, 12, 16, X - 1, 12, 17, GIRDER);
		b.f(7, 9, 19, 9, 11, 19, GIRDER);
		b.f(28, 7, 12, 28, 11, 12, GIRDER);
		gear(20, 11, 15, 2, 9, 26);
		gear(14, 12, 15, 2, 6, -39);
		// 風の抜ける太い管（筋の上 9〜11）
		b.f(1, 9, 1, X - 1, 11, 2, COPPER);
		for (int x = 4; x < X; x += 6) b.f(x, 9, 1, x, 11, 2, RUST);
		b.f(7, 9, 3, 9, 11, 12, COPPER);
		b.f(7, 9, 7, 9, 11, 7, RUST);
		b.f(24, 9, 7, X - 1, 9, 8, GIRDER);
		gadget(Kind.STEAM, 18.5, 1, 9.5, 1, 11, 1, 0, 1, 0);
		b.s(18, 0, 9, CHISEL);
		truss(8);
		hearth(0, 11, 9, 5);
		hearth(1, 10, 4, 5);
		hearth(3, 10, 6, 6);
		hearth(2, 25, 5, 5);
		hangLamp(6, 12, 5);
		hangLamp(16, 12, 4);
		hangLamp(26, 12, 5);
		hangLamp(20, 10, 19);
		focus(19, 1, 14);
	}

	/** 型彫りの作業場。机の島と、木型を並べた中2階。 */
	private void bench() {
		works(SPRUCE, MUD);
		lane(1, 1, 6, Z - 1);
		lane(16, 1, X - 1, Z - 1);
		b.f(8, 1, 7, 14, 1, 8, TOP_DARK);
		b.s(12, 2, 8, CANDLES);
		b.s(14, 2, 7, CANDLES);
		b.s(7, 1, 7, TABLE);
		b.s(8, 1, 7, TABLE);
		b.f(9, 1, 1, 14, 5, 1, BEAM_LIGHT);
		for (int x = 10; x <= 13; x++) for (int y = 2; y <= 4; y += 2) b.s(x, y, 1, (x + y) % 3 == 0 ? BRASS : COPPER);
		// 中2階（高さ5）と幅広の階段
		b.f(8, 5, 14, 14, 5, Z - 1, SPRUCE);
		b.ring(8, 14, 14, Z - 1, 5, RUST);
		for (int[] p : new int[][] {{8, 14}, {14, 14}}) b.f(p[0], 1, p[1], p[0], 4, p[1], GIRDER);
		b.flight(10, 10, 2, 4, 1, 4, ST_SOOT, null);
		b.f(10, 5, 14, 13, 5, 14, ST_SOOT, 2);
		b.f(9, 1, Z - 3, 13, 4, Z - 1, BRICK);
		b.f(10, 1, Z - 3, 12, 3, Z - 3, SHROOM);
		b.f(8, 6, Z - 1, 14, 9, Z - 1, BEAM_LIGHT);
		b.f(9, 7, Z - 1, 13, 8, Z - 1, COPPER);
		b.f(10, 6, 18, 12, 6, 19, SAND);
		b.s(11, 7, 18, BRASS);
		// 吊った大きな木型と渡りの梁
		b.f(7, 9, 1, 8, 9, 20, BEAM_LIGHT);
		b.f(9, 9, 11, X - 1, 9, 12, BEAM_LIGHT, 1);
		gear(12, 11, 6, 2, 6, 24);
		gear(12, 11, 7.6, 2, 3, -45);
		truss(8);
		hearth(1, 9, 5, 5);
		hearth(3, 9, 5, 5);
		hangLamp(4, 11, 6);
		hangLamp(4, 11, 17);
		hangLamp(19, 11, 6);
		hangLamp(19, 11, 18);
		focus(18, 1, 11);
	}

	/** 大火床の間。鉄の広い円の奥に、天井まで届く火床の大口。両わきの高い石積みには、壁から落ちる真鍮の樋。 */
	private void lair() {
		works(BLACKTILE, MUD);
		b.checker(1, 1, X - 1, Z - 1, 0, 4, TUFF, CINDER);
		// 広場：歯の付いた輪と、まん中に槌の紋
		hoop(32, 30, 18.2, 19.4, 0, BRASS);
		hoop(32, 30, 0, 18.2, 0, TUFF);
		hoop(32, 30, 16.4, 17.2, 0, RUST);
		for (int k = 0; k < 24; k++) {
			double a = Math.PI * k / 12;
			for (double q = k % 2 == 0 ? 10.5 : 13; q < 16; q += 0.4) b.s((int) Math.floor(32 + Math.cos(a) * q), 0, (int) Math.floor(30 + Math.sin(a) * q), k % 6 == 0 ? BRASS : k % 2 == 0 ? IRON : RUST);
		}
		hoop(32, 30, 8.4, 9.4, 0, BRASS);
		hoop(32, 30, 0, 8.4, 0, SOOT);
		b.f(27, 0, 24, 36, 0, 28, IRON);
		b.f(26, 0, 25, 37, 0, 27, IRON);
		b.f(31, 0, 29, 32, 0, 36, COPPER);
		b.f(31, 0, 24, 32, 0, 28, BRASS);
		lane(24, 1, 39, 11);
		// 両わきの石積み（高さ6）。前の面は端から端まで平ら
		two(1, 1, 10, 8, 6, 52, MUD);
		two(8, 1, 10, 8, 1, 52, SOOT);
		two(8, 5, 10, 8, 5, 52, RUST);
		two(1, 6, 10, 8, 6, 52, DEEPTILE);
		two(8, 6, 10, 8, 6, 52, RUST);
		for (int z = 13; z < 50; z += 6) {
			two(7, 3, z, 7, 4, z + 2, SHROOM);
			two(8, 3, z, 8, 4, z + 2, AMBER);
			two(8, 6, z + 1, 8, 6, z + 1, BULB);
		}
		for (int x : new int[] {3, X - 7}) {
			b.flight(x, 4, 2, 5, 1, 6, ST_SOOT, SOOT);
			b.flight(x, 58, 0, 5, 1, 6, ST_SOOT, SOOT);
		}
		// 壁の口から樋へ落ちる真鍮
		two(1, 6, 12, 2, 6, 50, MOLTEN);
		two(1, 6, 11, 3, 6, 11, RUST);
		two(1, 6, 51, 3, 6, 51, RUST);
		two(3, 6, 12, 3, 6, 50, RUST);
		two(3, 7, 12, 3, 7, 50, SL_SOOT);
		for (int z : new int[] {19, 27, 35, 43}) {
			two(0, 7, z - 1, 0, 24, z + 2, RUST);
			two(0, 7, z, 0, 23, z + 1, MOLTEN);
			two(0, 25, z - 1, 1, 26, z + 2, GIRDER);
		}
		furnace();
		// 太い鋳鉄の柱（角を落とす）。棚(12)から走行梁(18)へ
		for (int x : new int[] {12, X - 16}) for (int z : new int[] {11, 44}) {
			bigPillar(x, z, 5, T - 1, 12, GIRDER, RUST, GRATE);
			for (int[] c : new int[][] {{0, 0}, {4, 0}, {0, 4}, {4, 4}}) for (int y = 1; y < T; y++) if (y < 11 || y > 13) b.s(x + c[0], y, z + c[1], AIR);
			for (int y : new int[] {7, 20}) {
				b.f(x, y, z + 1, x + 4, y + 1, z + 3, BULB);
				b.f(x + 1, y, z, x + 3, y + 1, z + 4, BULB);
			}
		}
		two(13, 18, 1, 15, 18, 55, GIRDER);
		for (int x : new int[] {13, 15}) two(x, 18, 1, x, 18, 55, RUST);
		b.f(16, 18, 12, X - 16, 18, 13, GIRDER, 1);
		// 鎖で吊った鉄板と、地金の踏み段
		for (int x : new int[] {9, X - 13}) {
			for (int z : new int[] {20, 35}) {
				deck(x, z, x + 4, z + 4, 10);
				for (int i : new int[] {x, x + 4}) for (int k : new int[] {z, z + 4}) for (int y = 11; y < T; y++) if (b.get(i, y, k) == AIR) b.s(i, y, k, CHAIN);
			}
			ingots(x == 9 ? 9 : X - 12, 28, 4, 4, 3);
		}
		ladle(21, 17, 6, T - 1);
		ladle(X - 21, 17, 6, T - 1);
		truss(16);
		hoop(32, 30, 9, 10.4, T, BULB);
		hoop(32, 30, 10.4, 11.4, T, BRASS);
		// 扉の上の歯車
		b.f(22, 9, 0, 41, 10, 0, BRASS);
		gear(32, 17, 1.6, 2, 13, 10);
		gear(23, 14, 1.4, 2, 7, -18);
		gear(41, 14, 1.4, 2, 7, -18);
		for (int[] l : new int[][] {{10, 7}, {22, 47}, {10, 56}}) for (int x : new int[] {l[0], X - l[0]}) hangLamp(x, 13, l[1]);
		footlights();
		focus(32, 1, 30);
	}

	/** 奥の大火床：石の大口、燃える奥、金床の座、煙道、両わきの大ふいご。 */
	private void furnace() {
		block(18, 53, X - 18, Z - 1, 2, SOOT, DEEPTILE);
		b.flight(26, 51, 2, 12, 1, 2, ST_SOOT, SOOT);
		for (int x = 1; x < X; x++) for (int y = 3; y < T; y++) {
			double dx = x + 0.5 - 32, q = Math.hypot(dx, y - 4);
			boolean arch = q < 15 && (y >= 4 || Math.abs(dx) < 15);
			if (q < 11 || y < 4 && Math.abs(dx) < 11) {
				// 炎：芯は白く、外へ赤い舌
				double f = Math.hypot(dx * 1.1, y - 3) + 1.6 * Math.sin(x * 1.3) + Math.sin(x * 0.6 + y);
				b.f(x, y, Z - 1, x, y, Z, f < 4.5 ? FROG : f < 8 ? SHROOM : f < 10 ? MOLTEN : AMBER);
				if (f >= 10) b.s(x, y, Z, SHROOM);
			} else if (arch) {
				int wedge = (int) Math.floor(Math.atan2(y - 3.5, dx) / Math.PI * 17);
				Mat m = q < 12 ? BRASS : q > 14 ? RUST : wedge % 2 == 0 ? BRICK : SOOT;
				b.f(x, y, 57, x, y, Z - 1, m);
			} else if (y > 10 && Math.abs(dx) < Math.max(7, 17 - (y - 10) * 0.6)) {
				b.f(x, y, 59, x, y, Z - 1, y % 6 == 0 ? RUST : Math.abs(Math.abs(dx) - Math.max(7, 17 - (y - 10) * 0.6)) < 1.1 ? GIRDER : (x / 2 + y) % 4 == 0 ? BRICK : MUD);
			}
		}
		// 煙道の前：交差した大槌
		for (int i = 0; i < 11; i++) for (int s = 0; s < 2; s++) {
			int x = s == 0 ? 26 + i : 36 - i;
			b.f(x, 18 + i * 2 / 3, 58, x + 1, 18 + i * 2 / 3, 58, COPPER);
		}
		for (int s = 0; s < 2; s++) {
			int x = s == 0 ? 35 : 24;
			b.f(x, 22, 57, x + 4, 26, 58, IRON);
			b.f(x + 1, 22, 57, x + 3, 26, 57, SMOOTH);
		}
		// 金床の座
		b.f(28, 3, 58, 35, 3, 60, GIRDER);
		b.f(30, 4, 58, 33, 4, 60, GIRDER);
		b.f(27, 5, 57, 36, 6, 60, IRON);
		b.f(37, 6, 58, 38, 6, 59, IRON);
		b.f(27, 6, 57, 36, 6, 57, SMOOTH);
		// 大ふいご
		for (int s = 0; s < 2; s++) for (int i = 0; i < 12; i++) {
			int x = s == 0 ? 3 + i : X - 3 - i;
			double h = 5.5 - i * 0.36;
			for (int y = (int) Math.round(15 - h); y <= Math.round(15 + h); y++) b.f(x, y, Z - 3, x, y, Z - 1, i == 0 || Math.abs(y - 15) >= h - 0.8 ? DARKWOOD : i % 2 == 0 ? CRIMSON : BARREL);
			if (i > 9) b.f(x, 14, Z - 4, x, 16, Z - 1, BRASS);
		}
		noWindows(2, 0, 3);
	}
}
