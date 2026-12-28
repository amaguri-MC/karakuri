package amaguri.karakuri.hideout;

import java.util.ArrayList;
import java.util.List;

/**
 * 飛行船の設計図（MC非依存・決定的）。座標は原点からの相対で、y=0 が床ブロック、人は y=1 に立つ。
 * 船内は x=-6..6 / z=1..31 / y=1..7、その後ろ z=33..43 が甲板の試し場。
 * 甲板の反対側は、前室 z=-2..-1、からくり扉 z=-4..-3（動きは GatePlan）、操り座敷 x=-5..5 / z=-14..-5 / y=1..9。
 * 扉の開口部は、設計図では開いた形（空気）。
 */
public final class HideoutPlan {
	/** 形を変えたら上げる（建て直しの合図）。 */
	public static final int VERSION = 6;
	/** 原点（y=0）を置くワールドの高さ。 */
	public static final int BASE_Y = 64;
	// 建て直しはこの範囲を全部上書きする。版1の範囲より狭くしないこと
	public static final int MIN_X = -11, MAX_X = 11, MIN_Y = -3, MAX_Y = 27, MIN_Z = -21, MAX_Z = 47;

	public enum Mat {
		AIR, LIGHT,
		// 壁と床と天井
		FLOOR, BOARD, PLASTER, BRASS, BAND, PILLAR, BEAM, CEILING, TILE, HULL, HULL_DARK, GOLD,
		// 布（敷物・反物・旗・気嚢）
		WOOL_WHITE, WOOL_BLACK, WOOL_BROWN, WOOL_RED, WOOL_ORANGE, WOOL_YELLOW, WOOL_GREEN, WOOL_CYAN, WOOL_BLUE, WOOL_PURPLE, WOOL_PINK,
		ENVELOPE_RED,
		// 窓と細い物
		GLASS, TINT_GLASS, FENCE, DARK_FENCE, BARS, CHAIN, ROD, HANGING_LANTERN, LANTERN, CANDLE, HAT_RED, HAT_BLACK,
		CHAIR_NORTH, CHAIR_WEST, CHAIR_EAST,
		// 家具
		MAP_TABLE, GLOBE, LOOM, ARROW_BENCH, GRATE, TARGET, BARREL, SMITHING, ANVIL, CRAFT, CUTTER, FURNACE, BRICK, SHELF, CRATE,
		GEAR, GEAR_OLD, GEAR_GREEN, GEAR_HUB, DOOR_LOW, DOOR_HIGH, BLADE,
		// 操り座敷
		ARM, STEEL, RIB, SHOJI, PULLEY, PIPE_X, PIPE_Z;

		/** 人が通り抜けられる。 */
		public boolean passable() {
			return this == AIR || this == LIGHT;
		}

		/** 柵や鉄格子がつながる相手。 */
		public boolean joinable() {
			return switch (this) {
				case AIR, LIGHT, HANGING_LANTERN, LANTERN, CANDLE, CHAIN, ROD, HAT_RED, HAT_BLACK,
					CHAIR_NORTH, CHAIR_WEST, CHAIR_EAST, ARM, PULLEY, PIPE_X, PIPE_Z -> false;
				default -> true;
			};
		}
	}

	/** 右クリックする設備。screen は OpenBoardPayload の番号（出口は -1）。 */
	public enum Facility {
		WORK(1, "作戦室（仕事を選ぶ）"), DRESS(2, "傀儡部屋（乗り換え）"), ARMORY(3, "武器庫（武器を選ぶ）"),
		GEAR(0, "歯車工房（歯車）"), TRAINING(4, "稽古場の入口（練習）"), EXIT(-1, "出口（元の世界へ帰る）");

		public final int screen;
		public final String label;

		Facility(int screen, String label) {
			this.screen = screen;
			this.label = label;
		}
	}

	public record Spot(int x, int y, int z) {}

	/** 看板の位置。 */
	public record Sign(double x, double y, double z, String text) {}

	/** 操り椅子。(x,1,z) が座面、yaw は座る人の向き。 */
	public record Seat(int x, int z, float yaw) {}

	/** 天井の糸の輪（BASE からの相対）。3席の糸はここへ集まり、船の外の人形へ伸びていく。 */
	public static final double RING_X = 0.5, RING_Y = 7.88, RING_Z = -6.5;
	/** 扇形の3脚（左・中・右）。先に入った人は中の椅子から。 */
	public static final List<Seat> SEATS = List.of(new Seat(0, -11, 0f), new Seat(-3, -10, -30f), new Seat(3, -10, 30f));

	/** その床位置が椅子（肘掛けと背もたれを含む）なら番号、違えば -1。 */
	public static int seatAt(int x, int z) {
		for (int i = 0; i < SEATS.size(); i++) {
			Seat s = SEATS.get(i);
			if (Math.abs(x - s.x()) <= 1 && z >= s.z() - 1 && z <= s.z() + (x == s.x() ? 1 : 0)) return i;
		}
		return -1;
	}

	public static final Spot SPAWN = new Spot(0, 1, 8);
	/** 出た時に作戦室の机を向く。 */
	public static final float SPAWN_YAW = 180f;
	public static final List<Spot> DUMMIES = List.of(new Spot(-4, 1, 39), new Spot(0, 1, 41), new Spot(4, 1, 39));

	private static final int SX = MAX_X - MIN_X + 1, SY = MAX_Y - MIN_Y + 1, SZ = MAX_Z - MIN_Z + 1;
	private static final Mat[] BLOCKS = build();

	private HideoutPlan() {}

	public static Mat get(int x, int y, int z) {
		if (x < MIN_X || x > MAX_X || y < MIN_Y || y > MAX_Y || z < MIN_Z || z > MAX_Z) return Mat.AIR;
		return BLOCKS[index(x, y, z)];
	}

	/** その座標の設備。なければ null。ブロックの種類でなく座標で決める。 */
	public static Facility facilityAt(int x, int y, int z) {
		if (y == 1 && x >= -2 && x <= 2 && z >= 4 && z <= 5) return Facility.WORK;
		if ((y == 1 || y == 2) && x == -6 && z >= 14 && z <= 16) return Facility.DRESS;
		if ((y == 1 || y == 2) && x == 6 && z >= 14 && z <= 16) return Facility.ARMORY;
		if (y == 1 && x == -6 && z >= 25 && z <= 26) return Facility.GEAR;
		if ((y == 1 || y == 2) && x == 7 && z == 25) return Facility.EXIT;
		if (y >= 1 && y <= 3 && x == 7 && z >= 28 && z <= 29) return Facility.TRAINING;
		return null;
	}

	public static List<Sign> signs() {
		List<Sign> out = new ArrayList<>();
		out.add(new Sign(0.5, 2.8, 5.0, Facility.WORK.label));
		out.add(new Sign(-5.2, 3.4, 15.5, Facility.DRESS.label));
		out.add(new Sign(6.2, 3.4, 15.5, Facility.ARMORY.label));
		out.add(new Sign(-5.2, 2.8, 26.0, Facility.GEAR.label));
		out.add(new Sign(6.6, 3.3, 25.5, Facility.EXIT.label));
		out.add(new Sign(6.4, 3.7, 29.0, Facility.TRAINING.label));
		out.add(new Sign(0.5, 6.4, 34.5, "甲板の試し場（練習人形）"));
		out.add(new Sign(0.5, 6.4, 1.3, "操り座敷"));
		return out;
	}

	private static int index(int x, int y, int z) {
		return ((y - MIN_Y) * SZ + (z - MIN_Z)) * SX + (x - MIN_X);
	}

	private static void put(Mat[] b, int x, int y, int z, Mat m) {
		b[index(x, y, z)] = m;
	}

	private static void fill(Mat[] b, int x1, int y1, int z1, int x2, int y2, int z2, Mat m) {
		for (int y = y1; y <= y2; y++)
			for (int z = z1; z <= z2; z++)
				for (int x = x1; x <= x2; x++) put(b, x, y, z, m);
	}

	private static Mat[] build() {
		Mat[] b = new Mat[SX * SY * SZ];
		java.util.Arrays.fill(b, Mat.AIR);
		hull(b);
		windows(b);
		floors(b);
		ceiling(b);
		commandRoom(b);
		dressingRoom(b);
		armory(b);
		corridor(b);
		workshop(b);
		deck(b);
		bowAndStern(b);
		puppetRoom(b);
		balloon(b);
		lights(b);
		return b;
	}

	/** 内壁の1本の柱状の模様（下から腰板・真鍮の帯・漆喰・梁）。 */
	private static Mat wall(int y) {
		return y <= 2 ? Mat.BOARD : y == 3 ? Mat.BRASS : y <= 6 ? Mat.PLASTER : Mat.BOARD;
	}

	private static void hull(Mat[] b) {
		// 船底（下へいくほど細く、前後の端はすぼむ）
		int[][] keel = {{-1, 7, -16, 44}, {-2, 5, -14, 41}, {-3, 2, -10, 37}};
		for (int[] k : keel)
			for (int z = k[2]; z <= k[3]; z++) {
				int w = Math.min(k[1], 2 + Math.min(z - k[2], k[3] - z));
				for (int x = -w; x <= w; x++)
					put(b, x, k[0], z, k[0] == -3 ? Mat.HULL_DARK : Math.abs(x) == w ? (k[0] == -1 ? Mat.BAND : Mat.HULL_DARK) : Mat.HULL);
			}
		for (int y = 1; y <= 7; y++) {
			for (int z = 0; z <= 32; z++) {
				Mat m = z % 4 == 0 ? Mat.PILLAR : wall(y);
				put(b, -7, y, z, m);
				put(b, 7, y, z, m);
			}
			for (int x = -6; x <= 6; x++) {
				Mat m = Math.abs(x) == 2 || Math.abs(x) == 6 ? Mat.PILLAR : wall(y);
				put(b, x, y, 0, m);
				put(b, x, y, 32, m);
				put(b, x, y, -1, y == 3 || y == 7 ? Mat.BAND : Mat.HULL);
			}
			put(b, -7, y, -1, Mat.HULL_DARK);
			put(b, 7, y, -1, Mat.HULL_DARK);
		}
		// 外板
		for (int z = 0; z <= 32; z++)
			for (int side : new int[] {-8, 8}) {
				// 前後へ反り上がる帯
				int sheer = 1 + (int) Math.round(4 * Math.pow((z - 16) / 16.0, 2));
				for (int y = 1; y <= 7; y++) put(b, side, y, z, y == sheer ? Mat.BRASS : y < sheer ? Mat.HULL_DARK : Mat.HULL);
				put(b, side, 0, z, Mat.BAND);
				put(b, side, 8, z, Mat.BAND);
				put(b, side, 9, z, Mat.DARK_FENCE);
			}
		// 屋根の両端を一段ずつ反らせる
		for (int side : new int[] {-8, 8})
			for (int i = 0; i < 4; i++) {
				fill(b, side, 9, i, side, 12 - i - 1, i, Mat.HULL_DARK);
				fill(b, side, 9, 32 - i, side, 12 - i - 1, 32 - i, Mat.HULL_DARK);
				put(b, side, 12 - i, i, Mat.BRASS);
				put(b, side, 12 - i, 32 - i, Mat.BRASS);
			}
		for (int x = -7; x <= 7; x++) {
			put(b, x, 0, -1, Mat.BAND);
			put(b, x, 8, -1, Mat.BAND);
		}
		// 甲板への出口
		fill(b, -1, 1, 32, 1, 4, 32, Mat.AIR);
		fill(b, -2, 5, 32, 2, 5, 32, Mat.BAND);
	}

	/** 側面の丸窓。内側は十字のガラス、外板は真鍮の輪。 */
	private static void windows(Mat[] b) {
		for (int c : new int[] {6, 14, 22, 30})
			for (int side : new int[] {-1, 1})
				for (int dz = -2; dz <= 2; dz++)
					for (int dy = -2; dy <= 2; dy++) {
						int far = Math.max(Math.abs(dz), Math.abs(dy)), sum = Math.abs(dz) + Math.abs(dy);
						if (far <= 1) {
							put(b, side * 7, 5 + dy, c + dz, sum == 2 ? Mat.BAND : Mat.GLASS);
							put(b, side * 8, 5 + dy, c + dz, sum == 2 ? Mat.BAND : Mat.AIR);
						} else if (sum < 4 && c + dz <= 32) {
							put(b, side * 8, 5 + dy, c + dz, Mat.BAND);
						}
					}
	}

	/** 敷物は床に埋め込む（通路の高さを変えない）。 */
	private static void rug(Mat[] b, int x1, int z1, int x2, int z2, Mat edge, Mat inside) {
		for (int z = z1; z <= z2; z++)
			for (int x = x1; x <= x2; x++)
				put(b, x, 0, z, x == x1 || x == x2 || z == z1 || z == z2 ? edge : inside);
	}

	private static void floors(Mat[] b) {
		fill(b, -7, 0, 0, 7, 0, 44, Mat.FLOOR);
		rug(b, -4, 2, 4, 8, Mat.WOOL_YELLOW, Mat.WOOL_BLUE);
		rug(b, -5, 12, -3, 18, Mat.WOOL_PURPLE, Mat.WOOL_PINK);
		rug(b, 3, 12, 5, 18, Mat.WOOL_BLACK, Mat.WOOL_RED);
		for (int z = 9; z <= 31; z++) put(b, 0, 0, z, z % 4 == 0 ? Mat.WOOL_YELLOW : Mat.WOOL_RED);
		for (int z = 23; z <= 28; z++)
			for (int x = -6; x <= -3; x++) put(b, x, 0, z, (x + z) % 2 == 0 ? Mat.TILE : Mat.BOARD);
		rug(b, 4, 23, 6, 27, Mat.WOOL_YELLOW, Mat.WOOL_GREEN);
	}

	private static void ceiling(Mat[] b) {
		fill(b, -7, 8, 0, 7, 8, 32, Mat.CEILING);
		for (int z = 0; z <= 32; z++) {
			put(b, -7, 8, z, Mat.BAND);
			put(b, 7, 8, z, Mat.BAND);
		}
		// 屋根の継ぎ目と中央の棟
		for (int z = 4; z <= 28; z += 8) fill(b, -6, 8, z, 6, 8, z, Mat.BAND);
		fill(b, 0, 9, 1, 0, 9, 31, Mat.HULL);
		for (int z : new int[] {4, 8, 12, 16, 24, 28}) fill(b, -6, 7, z, 6, 7, z, Mat.BEAM);
		// 仕切り
		for (int z : new int[] {10, 20}) {
			for (int y = 1; y <= 7; y++)
				for (int x = -6; x <= 6; x++) put(b, x, y, z, Math.abs(x) == 2 || Math.abs(x) == 6 ? Mat.PILLAR : wall(y));
			fill(b, -1, 1, z, 1, 4, z, Mat.AIR);
			fill(b, -1, 5, z, 1, 5, z, Mat.BRASS);
		}
		for (int x : new int[] {-2, 2}) {
			for (int y = 1; y <= 7; y++)
				for (int z = 11; z <= 19; z++) put(b, x, y, z, wall(y));
			fill(b, x, 1, 14, x, 4, 16, Mat.AIR);
			fill(b, x, 1, 13, x, 7, 13, Mat.PILLAR);
			fill(b, x, 1, 17, x, 7, 17, Mat.PILLAR);
			fill(b, x, 5, 14, x, 5, 16, Mat.BRASS);
		}
		// 吊りランタン
		for (int z : new int[] {3, 7, 13, 17, 23, 27})
			for (int x : new int[] {-4, 0, 4}) {
				put(b, x, 7, z, Mat.CHAIN);
				put(b, x, 6, z, Mat.HANGING_LANTERN);
			}
	}

	private static void commandRoom(Mat[] b) {
		// 操り座敷の入口の両脇に、左右に分けた地図（架空の島々）
		String[] map = {"BBGGYB", "BGGBBG", "BBYGGB", "YBBBGB"};
		for (int row = 0; row < map.length; row++)
			for (int i = 0; i < 6; i++) {
				char c = map[row].charAt(i);
				put(b, i < 3 ? i - 6 : i + 1, 6 - row, 0, c == 'G' ? Mat.WOOL_GREEN : c == 'Y' ? Mat.WOOL_YELLOW : Mat.WOOL_CYAN);
			}
		for (int side : new int[] {-1, 1}) {
			fill(b, side < 0 ? -6 : 4, 1, 0, side < 0 ? -4 : 6, 1, 0, Mat.BOARD);
			fill(b, side < 0 ? -6 : 4, 2, 0, side < 0 ? -4 : 6, 2, 0, Mat.BAND);
			fill(b, side < 0 ? -6 : 4, 7, 0, side < 0 ? -4 : 6, 7, 0, Mat.BAND);
		}
		fill(b, -2, 1, 4, 2, 1, 5, Mat.MAP_TABLE);
		put(b, -2, 2, 4, Mat.CANDLE);
		put(b, 2, 2, 4, Mat.CANDLE);
		put(b, 2, 2, 5, Mat.CANDLE);
		for (int z = 4; z <= 5; z++) {
			put(b, -3, 1, z, Mat.CHAIR_WEST);
			put(b, 3, 1, z, Mat.CHAIR_EAST);
		}
		put(b, -1, 1, 3, Mat.CHAIR_NORTH);
		put(b, 1, 1, 3, Mat.CHAIR_NORTH);
		for (int x : new int[] {-6, -5, 5, 6}) {
			fill(b, x, 1, 1, x, 2, 1, Mat.SHELF);
			if (Math.abs(x) == 6) put(b, x, 3, 1, Mat.CANDLE);
		}
		// 地球儀
		put(b, -5, 1, 3, Mat.DARK_FENCE);
		put(b, -5, 2, 3, Mat.GLOBE);
		put(b, -5, 3, 3, Mat.ROD);
		put(b, 5, 1, 3, Mat.BARREL);
		put(b, 6, 1, 3, Mat.BARREL);
		put(b, 5, 2, 3, Mat.CANDLE);
	}

	private static void dressingRoom(Mat[] b) {
		// 色とりどりの反物
		Mat[] cloth = {Mat.WOOL_RED, Mat.WOOL_YELLOW, Mat.WOOL_CYAN, Mat.WOOL_PURPLE, Mat.WOOL_GREEN, Mat.WOOL_ORANGE, Mat.WOOL_PINK};
		for (int y = 1; y <= 3; y++)
			for (int x = -6; x <= -3; x++)
				if (y < 3 || x < -4) put(b, x, y, 11, cloth[Math.floorMod(x + y * 3, cloth.length)]);
		fill(b, -6, 1, 14, -6, 1, 16, Mat.LOOM);
		put(b, -6, 2, 14, Mat.WOOL_RED);
		put(b, -6, 2, 15, Mat.WOOL_YELLOW);
		put(b, -6, 2, 16, Mat.WOOL_CYAN);
		// 垂れ布（窓はふさがない）
		for (int z : new int[] {12, 17, 18})
			fill(b, -6, 4, z, -6, 6, z, z == 17 ? Mat.WOOL_PINK : Mat.WOOL_PURPLE);
		// 姿見
		fill(b, -5, 1, 19, -3, 4, 19, Mat.BAND);
		fill(b, -4, 1, 19, -4, 3, 19, Mat.TINT_GLASS);
		// 帽子掛け
		put(b, -3, 1, 12, Mat.DARK_FENCE);
		put(b, -3, 2, 12, Mat.HAT_RED);
		put(b, -5, 1, 18, Mat.DARK_FENCE);
		put(b, -5, 2, 18, Mat.HAT_BLACK);
		put(b, -6, 1, 18, Mat.BARREL);
		put(b, -6, 2, 18, Mat.CANDLE);
	}

	private static void armory(Mat[] b) {
		// 格子の棚
		fill(b, 3, 2, 11, 6, 3, 11, Mat.BARS);
		fill(b, 3, 4, 11, 6, 4, 11, Mat.BEAM);
		fill(b, 4, 1, 11, 6, 1, 11, Mat.BARREL);
		fill(b, 6, 1, 14, 6, 1, 16, Mat.ARROW_BENCH);
		fill(b, 6, 2, 14, 6, 2, 16, Mat.GRATE);
		fill(b, 6, 3, 14, 6, 3, 16, Mat.BARS);
		put(b, 6, 4, 12, Mat.TARGET);
		put(b, 6, 4, 18, Mat.TARGET);
		// 的
		put(b, 3, 1, 19, Mat.DARK_FENCE);
		put(b, 3, 2, 19, Mat.TARGET);
		fill(b, 4, 1, 19, 5, 1, 19, Mat.CRATE);
		put(b, 5, 2, 19, Mat.TARGET);
		put(b, 4, 3, 19, Mat.TARGET);
		put(b, 4, 2, 19, Mat.CRATE);
		fill(b, 6, 1, 18, 6, 2, 19, Mat.BARREL);
	}

	private static void corridor(Mat[] b) {
		// 廊下から部屋をのぞく丸窓
		for (int x : new int[] {-2, 2})
			for (int c : new int[] {12, 18})
				for (int dz = -1; dz <= 1; dz++)
					for (int dy = -1; dy <= 1; dy++)
						put(b, x, 4 + dy, c + dz, dz != 0 && dy != 0 ? Mat.BAND : Mat.GLASS);
	}

	/** 歯車の絵。# が歯と輪、o が軸。上の行から。 */
	private static void gear(Mat[] b, int left, int top, int z, Mat m, String... rows) {
		for (int r = 0; r < rows.length; r++)
			for (int i = 0; i < rows[r].length(); i++) {
				char c = rows[r].charAt(i);
				if (c != '.') put(b, left + i, top - r, z, c == 'o' ? Mat.GEAR_HUB : m);
			}
	}

	private static void workshop(Mat[] b) {
		// 歯車が映える暗い板の下地
		fill(b, -6, 1, 32, -2, 7, 32, Mat.BOARD);
		fill(b, 2, 1, 32, 6, 7, 32, Mat.BOARD);
		gear(b, -6, 6, 32, Mat.GEAR, ".#.#.", "#####", ".#o#.", "#####", ".#.#.");
		gear(b, 3, 6, 32, Mat.GEAR_OLD, ".#.", "#o#", ".#.");
		gear(b, 4, 3, 32, Mat.GEAR_GREEN, ".#.", "#o#", ".#.");
		// 炉と煙突（屋根の上まで）
		fill(b, -6, 2, 22, -6, 11, 22, Mat.BRICK);
		put(b, -6, 1, 22, Mat.FURNACE);
		put(b, -6, 12, 22, Mat.BAND);
		put(b, -6, 1, 24, Mat.ANVIL);
		fill(b, -6, 1, 25, -6, 1, 26, Mat.SMITHING);
		put(b, -6, 1, 27, Mat.CRAFT);
		put(b, -6, 1, 28, Mat.CUTTER);
		put(b, -6, 2, 27, Mat.CANDLE);
		// 工具掛けと配管
		fill(b, -6, 3, 24, -6, 3, 28, Mat.BARS);
		fill(b, -6, 4, 24, -6, 4, 28, Mat.GEAR_OLD);
		fill(b, -6, 1, 30, -5, 2, 31, Mat.CRATE);
		fill(b, 5, 1, 30, 6, 1, 31, Mat.CRATE);
		put(b, 6, 2, 31, Mat.LANTERN);
		fill(b, 6, 1, 21, 6, 1, 22, Mat.BARREL);
		put(b, 6, 2, 21, Mat.BARREL);
		// 出口の扉と真鍮の枠
		fill(b, 7, 1, 24, 7, 3, 26, Mat.BAND);
		fill(b, 8, 1, 24, 8, 3, 26, Mat.BAND);
		put(b, 8, 1, 25, Mat.AIR);
		put(b, 8, 2, 25, Mat.AIR);
		put(b, 7, 1, 25, Mat.DOOR_LOW);
		put(b, 7, 2, 25, Mat.DOOR_HIGH);
		// 稽古場の入口（舞台の幕と真鍮の枠）
		fill(b, 7, 1, 28, 7, 3, 28, Mat.WOOL_RED);
		fill(b, 7, 1, 29, 7, 3, 29, Mat.WOOL_PURPLE);
		fill(b, 7, 4, 28, 7, 4, 29, Mat.GOLD);
	}

	private static void deck(Mat[] b) {
		for (int z = 33; z <= 44; z++) {
			for (int side : new int[] {-1, 1}) {
				put(b, side * 6, 0, z, Mat.BOARD);
				put(b, side * 7, 1, z, Mat.FENCE);
				put(b, side * 8, 0, z, Mat.BAND);
			}
		}
		for (int x = -6; x <= 6; x++) {
			put(b, x, 0, 44, Mat.BOARD);
			put(b, x, 1, 44, Mat.FENCE);
		}
		for (int side : new int[] {-8, 8})
			for (int i = 0; i < 4; i++) {
				fill(b, side, 1, 41 + i, side, 1 + i, 41 + i, Mat.HULL);
				put(b, side, 2 + i, 41 + i, Mat.BRASS);
			}
		// 床の方位印
		rug(b, -1, 35, 1, 37, Mat.WOOL_BLUE, Mat.WOOL_YELLOW);
		put(b, 0, 0, 34, Mat.WOOL_RED);
		put(b, 0, 0, 38, Mat.WOOL_WHITE);
		for (int z : new int[] {33, 37, 41, 44})
			for (int x : new int[] {-7, 7}) put(b, x, 2, z, Mat.LANTERN);
		put(b, -3, 2, 44, Mat.LANTERN);
		put(b, 3, 2, 44, Mat.LANTERN);
		// 樽と木箱
		fill(b, -6, 1, 33, -5, 1, 34, Mat.BARREL);
		put(b, -6, 2, 33, Mat.BARREL);
		fill(b, 6, 1, 33, 6, 1, 34, Mat.CRATE);
		put(b, 5, 1, 33, Mat.BARREL);
		// 舵輪
		String[] wheel = {".###.", "#.|.#", "#|o|#", "#.|.#", ".###."};
		for (int r = 0; r < wheel.length; r++)
			for (int i = 0; i < 5; i++) {
				char c = wheel[r].charAt(i);
				if (c != '.') put(b, i - 2, 5 - r, 43, c == '#' ? Mat.BOARD : c == 'o' ? Mat.GEAR_HUB : Mat.DARK_FENCE);
			}
		// 舵輪の握り
		put(b, -3, 3, 43, Mat.GOLD);
		put(b, 3, 3, 43, Mat.GOLD);
		put(b, 0, 6, 43, Mat.GOLD);
		// 旗
		for (int x : new int[] {-6, 6}) {
			fill(b, x, 1, 43, x, 8, 43, Mat.PILLAR);
			fill(b, x, 6, 40, x, 8, 42, Mat.WOOL_PURPLE);
			fill(b, x, 7, 40, x, 7, 42, Mat.WOOL_YELLOW);
			put(b, x, 7, 40, Mat.AIR);
			put(b, x, 9, 43, Mat.GOLD);
		}
	}

	private static void bowAndStern(Mat[] b) {
		// 船首: 反り上がる舳先
		fill(b, -5, 0, 45, 5, 0, 45, Mat.HULL);
		fill(b, -3, -1, 45, 3, -1, 45, Mat.HULL_DARK);
		fill(b, -2, 0, 46, 2, 0, 46, Mat.HULL_DARK);
		fill(b, 0, -2, 43, 0, -1, 45, Mat.HULL_DARK);
		fill(b, 0, 0, 46, 0, 2, 46, Mat.HULL_DARK);
		fill(b, 0, 2, 47, 0, 5, 47, Mat.HULL_DARK);
		put(b, 0, 6, 47, Mat.GOLD);
		put(b, 0, 7, 46, Mat.GOLD);
		// 船尾: 高く巻く艫と舵
		fill(b, 0, -2, -17, 0, 3, -17, Mat.HULL_DARK);
		fill(b, 0, 3, -18, 0, 9, -18, Mat.HULL_DARK);
		fill(b, 0, 9, -19, 0, 11, -19, Mat.HULL_DARK);
		put(b, 0, 12, -19, Mat.GOLD);
		put(b, 0, 12, -18, Mat.GOLD);
		fill(b, 0, -3, -19, 0, 1, -18, Mat.WOOL_RED);
		// プロペラ
		for (int x : new int[] {-5, 5}) {
			put(b, x, 4, -17, Mat.PILLAR);
			put(b, x, 4, -18, Mat.GEAR_HUB);
			for (int i = 1; i <= 2; i++) {
				put(b, x + i, 4, -18, Mat.BLADE);
				put(b, x - i, 4, -18, Mat.BLADE);
				put(b, x, 4 + i, -18, Mat.BLADE);
				put(b, x, 4 - i, -18, Mat.BLADE);
			}
		}
	}

	/** 甲板と反対側の操り座敷。金属の帯と太い梁で包んだ、糸の金庫。 */
	private static void puppetRoom(Mat[] b) {
		// 船体の延長
		fill(b, -7, 0, -16, 7, 0, -1, Mat.FLOOR);
		for (int z = -16; z <= -1; z++)
			for (int side : new int[] {-7, 7}) {
				for (int y = 1; y <= 6; y++) put(b, side, y, z, y <= 2 ? Mat.HULL_DARK : Mat.HULL);
				put(b, side, 0, z, Mat.BAND);
				put(b, side, 7, z, Mat.BRASS);
				put(b, side, 8, z, Mat.BAND);
			}
		for (int y = 0; y <= 8; y++) fill(b, -7, y, -16, 7, y, -16, y == 0 || y == 8 ? Mat.BAND : y == 7 ? Mat.BRASS : Mat.HULL);
		// 内壁: 厚い鋼板に金属の帯、梁の所に柱
		for (int y = 1; y <= 7; y++) {
			Mat m = y == 1 || y == 3 || y == 7 ? Mat.BAND : Mat.STEEL;
			for (int side : new int[] {-6, 6}) {
				fill(b, side, y, -15, side, y, -1, m);
				for (int z : new int[] {-12, -8}) put(b, side, y, z, Mat.PILLAR);
			}
			fill(b, -5, y, -15, 5, y, -15, m);
		}
		fill(b, -5, 1, -14, 5, 7, -1, Mat.AIR);
		// 天井: 両脇は低く、中央は越屋根で高い
		fill(b, -7, 8, -16, 7, 8, -1, Mat.CEILING);
		fill(b, -5, 8, -14, 5, 9, -2, Mat.AIR);
		for (int y = 8; y <= 9; y++) {
			for (int z = -15; z <= -1; z++)
				for (int x : new int[] {-6, 6}) put(b, x, y, z, y == 9 && Math.floorMod(z, 3) != 0 ? Mat.GLASS : Mat.BOARD);
			fill(b, -5, y, -15, 5, y, -15, Mat.BOARD);
			fill(b, -5, y, -1, 5, y, -1, Mat.BOARD);
		}
		fill(b, -6, 10, -15, 6, 10, -1, Mat.CEILING);
		for (int z = -15; z <= -1; z++) {
			put(b, -6, 10, z, Mat.BAND);
			put(b, 6, 10, z, Mat.BAND);
		}
		// 越屋根の窓は内側から格子で守る
		for (int side : new int[] {-5, 5}) fill(b, side, 9, -14, side, 9, -5, Mat.BARS);

		antechamber(b);

		// 床板と緋毛氈、中央の歯車の紋（平らで、上を歩ける）
		fill(b, -5, 0, -14, 5, 0, -5, Mat.BOARD);
		for (int z = -14; z <= -5; z++) {
			put(b, -5, 0, z, Mat.BAND);
			put(b, 5, 0, z, Mat.BAND);
		}
		rug(b, -4, -13, 4, -10, Mat.WOOL_BROWN, Mat.WOOL_RED);
		String[] crest = {".#t#.", "##g##", "tgogt", "##g##", ".#t#."};
		for (int r = 0; r < 5; r++)
			for (int i = 0; i < 5; i++) {
				char c = crest[r].charAt(i);
				put(b, i - 2, 0, r - 9, c == '#' ? Mat.GEAR_OLD : c == 't' ? Mat.TILE : c == 'g' ? Mat.GOLD : c == 'o' ? Mat.GEAR_HUB : Mat.BOARD);
			}

		// 円い障子窓。金属の輪ではめ込む
		// 格子は Operators が細い桟の飾りで重ねる
		for (int x = -4; x <= 4; x++)
			for (int y = 2; y <= 9; y++) {
				int d = x * x + (y - 6) * (y - 6);
				if (d <= 10) put(b, x, y, -15, Mat.SHOJI);
				else if (d <= 17) put(b, x, y, -15, Mat.GEAR_OLD);
			}

		// 幕（奥の両脇と一文字幕）
		for (int side : new int[] {-1, 1}) {
			fill(b, side * 5, 1, -14, side * 5, 6, -14, Mat.WOOL_PURPLE);
			fill(b, side * 5, 1, -13, side * 5, 6, -13, Mat.WOOL_BLACK);
		}
		fill(b, -5, 9, -14, 5, 9, -14, Mat.WOOL_PURPLE);

		// 部屋を締める2本の太い枠（柱・方杖・天井の梁）と、間の細い梁
		for (int z : new int[] {-12, -8}) {
			for (int side : new int[] {-1, 1}) {
				fill(b, side * 5, 1, z, side * 5, 8, z, Mat.PILLAR);
				put(b, side * 5, 3, z, Mat.GEAR_HUB);
				put(b, side * 4, 8, z, Mat.RIB);
			}
			fill(b, -5, 9, z, 5, 9, z, Mat.RIB);
			for (int x : new int[] {-4, 0, 4}) put(b, x, 9, z, Mat.BAND);
		}
		for (int z : new int[] {-10, -6}) fill(b, -4, 9, z, 4, 9, z, Mat.BEAM);

		// 機関: 壁を走る配管、かまど、樽、計器
		for (int side : new int[] {-1, 1}) {
			for (int z = -11; z <= -5; z++) if (z != -8) put(b, side * 5, 6, z, Mat.PIPE_Z);
			fill(b, side * 5, 2, -11, side * 5, 5, -11, Mat.ROD);
			put(b, side * 5, 1, -11, Mat.GEAR_OLD);
			put(b, side * 5, 1, -6, Mat.BARREL);
			put(b, side * 5, 2, -6, Mat.CANDLE);
			put(b, side * 5, 1, -7, Mat.FURNACE);
			fill(b, side * 5, 2, -7, side * 5, 5, -7, Mat.GEAR_OLD);
			put(b, side * 6, 5, -6, Mat.GEAR_HUB);
		}

		// 奥の梁の滑車群
		for (int x : new int[] {-4, -2, 0, 2, 4}) {
			if (x % 4 == 0) {
				put(b, x, 8, -12, Mat.CHAIN);
				put(b, x, 7, -12, Mat.PULLEY);
			} else {
				put(b, x, 8, -12, Mat.PULLEY);
			}
		}
		// 糸の輪の軸
		fill(b, 0, 8, -7, 0, 9, -7, Mat.GEAR_HUB);

		// 操り椅子
		for (Seat s : SEATS) {
			put(b, s.x(), 1, s.z(), Mat.CHAIR_NORTH);
			put(b, s.x() - 1, 1, s.z(), Mat.ARM);
			put(b, s.x() + 1, 1, s.z(), Mat.ARM);
			put(b, s.x(), 1, s.z() - 1, Mat.BOARD);
			put(b, s.x(), 2, s.z() - 1, Mat.WOOL_RED);
			put(b, s.x(), 3, s.z() - 1, Mat.ARM);
			// 頭上の滑車（糸が通る）
			put(b, s.x(), 8, s.z() + 1, Mat.PULLEY);
			put(b, s.x(), 9, s.z() + 1, Mat.BEAM);
		}

		// 灯り
		for (int x : new int[] {-4, 4})
			for (int z : new int[] {-11, -6}) {
				fill(b, x, 6, z, x, z == -6 ? 8 : 9, z, Mat.CHAIN);
				put(b, x, 5, z, Mat.HANGING_LANTERN);
			}
		for (int z : new int[] {-12, -8, -5})
			for (int x = -3; x <= 3; x += 3)
				if (get(b, x, 5, z) == Mat.AIR) put(b, x, 5, z, Mat.LIGHT);
		put(b, 0, 5, -1, Mat.LIGHT);
	}

	/** 作戦室からの入口、短い前室、厚さ2の扉の壁。開口部は設計図では空けておき、閉じるのは Gate。 */
	private static void antechamber(Mat[] b) {
		// 作戦室の側の枠
		fill(b, -3, 1, 0, 3, 5, 0, Mat.PILLAR);
		fill(b, -3, 6, 0, 3, 7, 0, Mat.RIB);
		for (int side : new int[] {-3, 3})
			for (int y : new int[] {1, 3, 6}) put(b, side, y, 0, Mat.GEAR_HUB);
		fill(b, -2, 1, 0, 2, 5, 0, Mat.AIR);
		// 前室の壁と天井（中は x=-3..3 / y=1..6）
		for (int side : new int[] {-1, 1})
			for (int y = 1; y <= 9; y++) {
				Mat m = y == 1 || y == 6 ? Mat.BAND : Mat.STEEL;
				fill(b, side < 0 ? -5 : 4, y, -2, side < 0 ? -4 : 5, y, -1, m);
			}
		fill(b, -3, 7, -2, 3, 9, -1, Mat.RIB);
		// 扉の壁
		fill(b, -5, 1, -4, 5, 9, -3, Mat.STEEL);
		fill(b, -5, 7, -4, 5, 7, -3, Mat.BAND);
		fill(b, -5, 1, -4, 5, 1, -3, Mat.BAND);
		fill(b, -3, 1, -4, 3, 6, -3, Mat.STEEL);
		fill(b, -3, 6, -4, 3, 6, -3, Mat.BAND);
		for (int side : new int[] {-3, 3})
			for (int y : new int[] {1, 6}) fill(b, side, y, -4, side, y, -3, Mat.GEAR_HUB);
		fill(b, GatePlan.X1, GatePlan.Y1, GatePlan.Z1, GatePlan.X2, GatePlan.Y2, GatePlan.Z2, Mat.AIR);
		// 床: 敷居は鋼板、前室は市松に赤い筋
		fill(b, -5, 0, -4, 5, 0, -3, Mat.GEAR_OLD);
		for (int z = -2; z <= 0; z++)
			for (int x = -3; x <= 3; x++) put(b, x, 0, z, x == 0 ? Mat.WOOL_RED : (x + z) % 2 == 0 ? Mat.TILE : Mat.BOARD);
	}

	/** 気嚢の太さ（0〜1）。両端がとがる紡錘形。 */
	private static double girth(int z) {
		double t = (z - 21) / 24.5;
		return Math.abs(t) >= 1 ? 0 : Math.pow(1 - t * t, 0.7);
	}

	private static boolean inBalloon(int x, int y, int z) {
		double r = girth(z);
		if (r <= 0) return false;
		double dx = x / (10.0 * r), dy = (y - 19) / (7.0 * r);
		return dx * dx + dy * dy <= 1.0;
	}

	private static void balloon(Mat[] b) {
		for (int y = 12; y <= 26; y++)
			for (int z = -3; z <= 45; z++)
				for (int x = -10; x <= 10; x++) {
					if (!inBalloon(x, y, z)) continue;
					if (inBalloon(x - 1, y, z) && inBalloon(x + 1, y, z) && inBalloon(x, y - 1, z)
						&& inBalloon(x, y + 1, z) && inBalloon(x, y, z - 1) && inBalloon(x, y, z + 1)) continue;
					double angle = Math.atan2((y - 19) / 7.0, Math.abs(x) / 10.0);
					int panel = (int) Math.floor((angle + Math.PI / 2) / (Math.PI / 7));
					Mat m = z <= -2 || z >= 44 ? Mat.GOLD
						: z == 7 || z == 21 || z == 35 ? Mat.WOOL_BROWN
						: panel == 3 ? Mat.BAND
						: panel % 2 == 0 ? Mat.WOOL_WHITE : Mat.ENVELOPE_RED;
					put(b, x, y, z, m);
				}
		// 尾翼（上・下・左右）
		for (int z = -3; z <= 8; z++) {
			int half = (int) Math.round(7 * girth(z)), wide = (int) Math.round(10 * girth(z));
			int reach = Math.min(8, 10 - Math.max(0, z));
			for (int d = half + 1; d <= reach; d++) {
				put(b, 0, 19 + d, z, d == reach ? Mat.BAND : Mat.ENVELOPE_RED);
				put(b, 0, 19 - d, z, d == reach ? Mat.BAND : Mat.ENVELOPE_RED);
			}
			int side = Math.min(11, 12 - Math.max(0, z));
			for (int d = wide + 1; d <= side; d++) {
				put(b, d, 19, z, d == side ? Mat.BAND : Mat.ENVELOPE_RED);
				put(b, -d, 19, z, d == side ? Mat.BAND : Mat.ENVELOPE_RED);
			}
		}
		// 気嚢を吊る綱（内側へ斜めに張る）
		for (int side : new int[] {-1, 1}) {
			rope(b, side, 8, 9, 6, 7);
			rope(b, side, 8, 9, 6, 21);
			rope(b, side, 7, 2, 4, 38);
		}
	}

	private static void rope(Mat[] b, int side, int fromX, int fromY, int toX, int z) {
		int x = fromX;
		for (int y = fromY; y < MAX_Y && !inBalloon(side * x, y, z); y++) {
			put(b, side * x, y, z, Mat.FENCE);
			if (x > toX && y % 2 == 0) put(b, side * --x, y, z, Mat.FENCE);
		}
	}

	private static void lights(Mat[] b) {
		for (int z = 2; z <= 30; z += 4)
			for (int x = -5; x <= 5; x += 5)
				if (get(b, x, 5, z) == Mat.AIR) put(b, x, 5, z, Mat.LIGHT);
		for (int z = 35; z <= 43; z += 4)
			for (int x = -4; x <= 4; x += 4)
				if (get(b, x, 5, z) == Mat.AIR) put(b, x, 5, z, Mat.LIGHT);
	}

	private static Mat get(Mat[] b, int x, int y, int z) {
		return b[index(x, y, z)];
	}
}
