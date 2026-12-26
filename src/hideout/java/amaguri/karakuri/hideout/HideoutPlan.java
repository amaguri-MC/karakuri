package amaguri.karakuri.hideout;

import java.util.ArrayList;
import java.util.List;

/**
 * 飛行船の設計図（MC非依存・決定的）。座標は原点からの相対で、y=0 が床ブロック、人は y=1 に立つ。
 * 船内は x=-6..6 / z=1..31 / y=1..7、その後ろ z=33..43 が甲板の試し場。
 */
public final class HideoutPlan {
	/** 形を変えたら上げる（建て直しの合図）。 */
	public static final int VERSION = 1;
	public static final int MIN_X = -10, MAX_X = 10, MIN_Y = -3, MAX_Y = 25, MIN_Z = -3, MAX_Z = 45;

	public enum Mat {
		AIR, FLOOR, WALL, RIB, CEILING, TRIM, GLASS, CANVAS, STRIPE, FENCE, HANGING_LANTERN, LANTERN, LIGHT,
		MAP_TABLE, LOOM, DYE_BOLT, ARROW_BENCH, GRATE, SMITHING, DOOR_LOW, DOOR_HIGH, CRATE, SHELF, BLADE;

		/** 人が通り抜けられる。 */
		public boolean passable() {
			return this == AIR || this == LIGHT;
		}
	}

	/** 右クリックする設備。screen は OpenBoardPayload の番号（出口は -1）。 */
	public enum Facility {
		WORK(1, "作戦室（仕事を選ぶ）"), DRESS(2, "衣装部屋（着替え）"), ARMORY(3, "武器庫（武器を選ぶ）"),
		GEAR(0, "歯車工房（歯車）"), EXIT(-1, "出口（元の世界へ帰る）");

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
		return null;
	}

	public static List<Sign> signs() {
		List<Sign> out = new ArrayList<>();
		out.add(new Sign(0.5, 2.8, 5.0, Facility.WORK.label));
		out.add(new Sign(-5.2, 3.4, 15.5, Facility.DRESS.label));
		out.add(new Sign(6.2, 3.4, 15.5, Facility.ARMORY.label));
		out.add(new Sign(-5.2, 2.8, 26.0, Facility.GEAR.label));
		out.add(new Sign(6.6, 3.3, 25.5, Facility.EXIT.label));
		out.add(new Sign(0.5, 3.2, 34.5, "甲板の試し場（練習人形）"));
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
		rooms(b);
		deck(b);
		propellers(b);
		balloon(b);
		return b;
	}

	private static void hull(Mat[] b) {
		// 船底（下へいくほど細い）
		fill(b, -5, -1, 1, 5, -1, 40, Mat.WALL);
		fill(b, -3, -2, 4, 3, -2, 36, Mat.WALL);
		fill(b, -1, -3, 8, 1, -3, 32, Mat.RIB);
		fill(b, -7, 0, 0, 7, 0, 32, Mat.FLOOR);
		for (int y = 1; y <= 7; y++) {
			for (int z = 0; z <= 32; z++) {
				Mat m = z % 4 == 0 ? Mat.RIB : Mat.WALL;
				put(b, -7, y, z, m);
				put(b, 7, y, z, m);
			}
			for (int x = -6; x <= 6; x++) {
				put(b, x, y, 0, Mat.WALL);
				put(b, x, y, 32, Mat.WALL);
			}
		}
		fill(b, -7, 8, 0, 7, 8, 32, Mat.CEILING);
		for (int z = 0; z <= 32; z++) {
			put(b, -7, 8, z, Mat.TRIM);
			put(b, 7, 8, z, Mat.TRIM);
		}
		// 丸窓（真鍮の枠に十字のガラス）
		for (int c : new int[] {6, 14, 22, 30}) {
			for (int side : new int[] {-7, 7}) {
				for (int dz = -1; dz <= 1; dz++)
					for (int dy = -1; dy <= 1; dy++)
						put(b, side, 4 + dy, c + dz, dz != 0 && dy != 0 ? Mat.TRIM : Mat.GLASS);
			}
		}
		// 甲板への出口
		fill(b, -1, 1, 32, 1, 4, 32, Mat.AIR);
	}

	private static void rooms(Mat[] b) {
		// 作戦室の後ろと、歯車工房の手前の仕切り
		for (int z : new int[] {10, 20}) {
			fill(b, -6, 1, z, 6, 7, z, Mat.WALL);
			fill(b, -1, 1, z, 1, 4, z, Mat.AIR);
		}
		// 衣装部屋と武器庫（中央は廊下）
		for (int x : new int[] {-2, 2}) {
			fill(b, x, 1, 11, x, 7, 19, Mat.WALL);
			fill(b, x, 1, 14, x, 4, 16, Mat.AIR);
		}
		// 明かり
		for (int z : new int[] {3, 7, 13, 17, 23, 28})
			for (int x : new int[] {-4, 0, 4}) put(b, x, 7, z, Mat.HANGING_LANTERN);
		for (int z = 2; z <= 30; z += 4)
			for (int x = -5; x <= 5; x += 5)
				if (get(b, x, 5, z) == Mat.AIR) put(b, x, 5, z, Mat.LIGHT);

		// 作戦室: 広い地図の机
		fill(b, -2, 1, 4, 2, 1, 5, Mat.MAP_TABLE);
		fill(b, -6, 1, 1, -5, 2, 1, Mat.SHELF);
		fill(b, 5, 1, 1, 6, 2, 1, Mat.SHELF);
		// 衣装部屋
		fill(b, -6, 1, 14, -6, 1, 16, Mat.LOOM);
		fill(b, -6, 2, 14, -6, 2, 16, Mat.DYE_BOLT);
		// 武器庫
		fill(b, 6, 1, 14, 6, 1, 16, Mat.ARROW_BENCH);
		fill(b, 6, 2, 14, 6, 2, 16, Mat.GRATE);
		// 歯車工房
		fill(b, -6, 1, 25, -6, 1, 26, Mat.SMITHING);
		fill(b, -6, 1, 30, -5, 2, 31, Mat.CRATE);
		fill(b, 5, 1, 30, 6, 1, 31, Mat.CRATE);
		// 出口の扉
		put(b, 7, 1, 25, Mat.DOOR_LOW);
		put(b, 7, 2, 25, Mat.DOOR_HIGH);
	}

	private static void deck(Mat[] b) {
		fill(b, -7, 0, 33, 7, 0, 44, Mat.FLOOR);
		for (int z = 33; z <= 44; z++) {
			put(b, -7, 1, z, Mat.FENCE);
			put(b, 7, 1, z, Mat.FENCE);
		}
		for (int x = -6; x <= 6; x++) put(b, x, 1, 44, Mat.FENCE);
		for (int z : new int[] {34, 39, 44})
			for (int x : new int[] {-7, 7}) put(b, x, 2, z, Mat.LANTERN);
		for (int z = 35; z <= 43; z += 4)
			for (int x = -4; x <= 4; x += 4) put(b, x, 5, z, Mat.LIGHT);
	}

	private static void propellers(Mat[] b) {
		for (int x : new int[] {-4, 4}) {
			put(b, x, 4, -1, Mat.RIB);
			put(b, x, 4, -2, Mat.TRIM);
			for (int i = 1; i <= 2; i++) {
				put(b, x + i, 4, -2, Mat.BLADE);
				put(b, x - i, 4, -2, Mat.BLADE);
				put(b, x, 4 + i, -2, Mat.BLADE);
				put(b, x, 4 - i, -2, Mat.BLADE);
			}
		}
	}

	private static boolean inBalloon(int x, int y, int z) {
		double dx = x / 9.0, dy = (y - 19) / 6.0, dz = (z - 22) / 22.0;
		return dx * dx + dy * dy + dz * dz <= 1.0;
	}

	private static void balloon(Mat[] b) {
		for (int y = 13; y <= 25; y++)
			for (int z = 0; z <= 44; z++)
				for (int x = -9; x <= 9; x++) {
					if (!inBalloon(x, y, z)) continue;
					if (inBalloon(x - 1, y, z) && inBalloon(x + 1, y, z) && inBalloon(x, y - 1, z)
						&& inBalloon(x, y + 1, z) && inBalloon(x, y, z - 1) && inBalloon(x, y, z + 1)) continue;
					put(b, x, y, z, z % 9 < 2 ? Mat.STRIPE : Mat.CANVAS);
				}
		// 気嚢を吊る綱
		int[][] ropes = {{-5, 9, 8}, {5, 9, 8}, {-5, 9, 24}, {5, 9, 24}, {-6, 1, 36}, {6, 1, 36}};
		for (int[] r : ropes)
			for (int y = r[1]; y < MAX_Y && !inBalloon(r[0], y, r[2]); y++) put(b, r[0], y, r[2], Mat.FENCE);
	}

	private static Mat get(Mat[] b, int x, int y, int z) {
		return b[index(x, y, z)];
	}
}
