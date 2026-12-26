package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import java.util.*;

/**
 * 屋敷の設計図（MC非依存・seed と仕事で決まる）。
 * 座標は屋敷の原点からの相対。y=0 が床ブロックで、人は y=1 に立つ。
 */
public final class MansionPlan {
	public static final int GRID = 4;
	public static final int ROOM = 16;
	public static final int SIZE = GRID * ROOM;
	public static final int MIN_Y = -3;
	public static final int MAX_Y = 8;

	public enum RoomType { ENTRANCE, CORRIDOR, STUDY, GREENHOUSE, CLOCK, KITCHEN, BALLROOM, WORKBENCH, TREASURY, BOSS }

	public enum Mat {
		AIR, FLOOR, TILE, PAPER, WALL, PILLAR, CEILING, BEAM, SHELF, STONE, CRATE, MOSS, BRASS, COPPER, DIAL,
		LANTERN, LAMP, GLOW, EXIT, LADDER_SOUTH, LADDER_NORTH, TABLE, LEVER_SOUTH_WALL, LEVER_EAST_WALL, BOSS_DOOR, CAGE;

		/** 人が通り抜けられる。 */
		public boolean passable() {
			return this == AIR || this == LEVER_SOUTH_WALL || this == LEVER_EAST_WALL;
		}

		public boolean solidFloor() {
			return this != AIR && this != LADDER_SOUTH && this != LADDER_NORTH && !passable();
		}
	}

	public record Spot(int x, int y, int z) {}

	/** cell は gx + gz*GRID。doors は「小さい方*100+大きい方」。 */
	public final MissionType mission;
	public final Map<Integer, RoomType> rooms = new LinkedHashMap<>();
	public final Set<Integer> doors = new LinkedHashSet<>();
	public final int entrance;
	public final int boss;
	public final int workbench;
	/** WIND: 大時計3つ / HEIST: お宝3つ / BOSS: 鍵2つ / SWEEP: なし。 */
	public final List<Integer> targets = new ArrayList<>();
	/** WIND のぜんまいが最初にある部屋（他の仕事は -1）。 */
	public final int spring;
	/** HEIST の仕掛け。true=スイッチ、false=光る床（targets と同じ順）。 */
	public final boolean[] switchTrap = new boolean[3];
	private final boolean[] mirrored = new boolean[3];
	private final Set<Integer> crawl = new HashSet<>();

	public MansionPlan(long seed, MissionType mission) {
		this.mission = mission;
		Random r = new Random(seed * 31 + mission.ordinal());
		int n = 10 + r.nextInt(5);
		// 2×2 を核にすると必ず輪が作れる
		int bx = r.nextInt(GRID - 1), bz = r.nextInt(GRID - 1);
		List<Integer> core = List.of(bx + bz * GRID, bx + 1 + bz * GRID, bx + (bz + 1) * GRID, bx + 1 + (bz + 1) * GRID);
		Set<Integer> cells = new LinkedHashSet<>(core);
		while (cells.size() < n) {
			List<Integer> front = new ArrayList<>();
			for (int c : cells) for (int o : neighbors(c)) if (!cells.contains(o)) front.add(o);
			cells.add(front.get(r.nextInt(front.size())));
		}
		entrance = core.get(r.nextInt(4));

		// 親方の間は、抜いても他がつながったままの部屋のうち玄関から遠いもの
		Map<Integer, Integer> dist = distances(cells, entrance);
		List<Integer> candidates = new ArrayList<>();
		int best = -1;
		for (int c : cells) {
			if (core.contains(c)) continue;
			Set<Integer> rest = new LinkedHashSet<>(cells);
			rest.remove(c);
			if (distances(rest, entrance).size() != rest.size()) continue;
			if (dist.get(c) > best) {
				best = dist.get(c);
				candidates.clear();
			}
			if (dist.get(c) == best) candidates.add(c);
		}
		boss = candidates.get(r.nextInt(candidates.size()));

		// 親方の間以外を全域木でつなぎ、輪を1〜3本足す
		Set<Integer> done = new HashSet<>(Set.of(entrance));
		while (done.size() < n - 1) {
			List<int[]> edges = new ArrayList<>();
			for (int c : done) for (int o : neighbors(c)) if (cells.contains(o) && o != boss && !done.contains(o)) edges.add(new int[] {c, o});
			int[] e = edges.get(r.nextInt(edges.size()));
			doors.add(edge(e[0], e[1]));
			done.add(e[1]);
		}
		List<Integer> extra = new ArrayList<>();
		for (int c : cells) for (int o : neighbors(c))
			if (c < o && c != boss && o != boss && cells.contains(o) && !doors.contains(edge(c, o))) extra.add(edge(c, o));
		Collections.shuffle(extra, r);
		int loops = 1 + r.nextInt(3);
		for (int i = 0; i < Math.min(loops, extra.size()); i++) doors.add(extra.get(i));
		List<Integer> bossSide = new ArrayList<>();
		for (int o : neighbors(boss)) if (cells.contains(o)) bossSide.add(o);
		doors.add(edge(boss, bossSide.get(r.nextInt(bossSide.size()))));

		List<Integer> others = new ArrayList<>(cells);
		others.remove(Integer.valueOf(entrance));
		others.remove(Integer.valueOf(boss));
		Collections.shuffle(others, r);
		workbench = others.remove(0);
		RoomType[] cycle = {RoomType.TREASURY, RoomType.CLOCK, RoomType.CORRIDOR, RoomType.STUDY, RoomType.GREENHOUSE, RoomType.KITCHEN, RoomType.BALLROOM};
		for (int c : cells) rooms.put(c, RoomType.CORRIDOR);
		for (int i = 0; i < others.size(); i++) rooms.put(others.get(i), cycle[i % cycle.length]);
		rooms.put(entrance, RoomType.ENTRANCE);
		rooms.put(boss, RoomType.BOSS);
		rooms.put(workbench, RoomType.WORKBENCH);

		List<Integer> pick = new ArrayList<>(others);
		Collections.shuffle(pick, r);
		RoomType prefer = mission == MissionType.WIND ? RoomType.CLOCK : mission == MissionType.HEIST ? RoomType.TREASURY : null;
		if (prefer != null) pick.sort(Comparator.comparingInt(c -> rooms.get(c) == prefer ? 0 : 1));
		int count = switch (mission) {
			case SWEEP -> 0;
			case WIND, HEIST -> 3;
			case BOSS -> 2;
		};
		targets.addAll(pick.subList(0, count));
		spring = mission == MissionType.WIND ? pick.get(count + r.nextInt(pick.size() - count)) : -1;
		boolean first = r.nextBoolean();
		for (int i = 0; i < 3; i++) {
			switchTrap[i] = (i % 2 == 0) == first;
			mirrored[i] = r.nextBoolean();
		}
		for (int c : others) if (r.nextInt(5) < 2 && !(mission == MissionType.HEIST && targets.contains(c))) crawl.add(c);
	}

	public static int edge(int a, int b) {
		return Math.min(a, b) * 100 + Math.max(a, b);
	}

	public static List<Integer> neighbors(int c) {
		int x = c % GRID, z = c / GRID;
		List<Integer> out = new ArrayList<>(4);
		if (x > 0) out.add(c - 1);
		if (x < GRID - 1) out.add(c + 1);
		if (z > 0) out.add(c - GRID);
		if (z < GRID - 1) out.add(c + GRID);
		return out;
	}

	private static Map<Integer, Integer> distances(Set<Integer> cells, int from) {
		Map<Integer, Integer> d = new HashMap<>();
		d.put(from, 0);
		ArrayDeque<Integer> q = new ArrayDeque<>(List.of(from));
		while (!q.isEmpty()) {
			int c = q.poll();
			for (int o : neighbors(c)) if (cells.contains(o) && !d.containsKey(o)) {
				d.put(o, d.get(c) + 1);
				q.add(o);
			}
		}
		return d;
	}

	/** 扉でつながる隣の部屋。 */
	public List<Integer> linked(int cell) {
		List<Integer> out = new ArrayList<>();
		for (int o : neighbors(cell)) if (doors.contains(edge(cell, o))) out.add(o);
		return out;
	}

	/** 部屋の中の相対座標を屋敷の座標に。 */
	public static Spot at(int cell, int x, int y, int z) {
		return new Spot(cell % GRID * ROOM + x, y, cell / GRID * ROOM + z);
	}

	/** 台座・大時計・ぜんまいを置く場所（部屋の中央）。 */
	public static Spot center(int cell) {
		return at(cell, 7, 1, 7);
	}

	/** 人形が歩く点（必ず空いている）。 */
	public static List<Spot> patrolPoints(int cell) {
		return List.of(at(cell, 7, 1, 3), at(cell, 12, 1, 7), at(cell, 7, 1, 12), at(cell, 3, 1, 7));
	}

	/** スイッチの位置（i=0,1）。 */
	public static Spot lever(int cell, int i) {
		return i == 0 ? at(cell, 3, 2, 14) : at(cell, 14, 2, 3);
	}

	/** 全ブロックを作る。添字は index()。 */
	public Mat[] blueprint() {
		Mat[] b = new Mat[SIZE * SIZE * (MAX_Y - MIN_Y + 1)];
		Arrays.fill(b, Mat.AIR);
		for (var e : rooms.entrySet()) room(b, e.getKey(), e.getValue());
		for (int d : doors) {
			int a = d / 100, c = d % 100;
			boolean locked = mission == MissionType.BOSS && (a == boss || c == boss);
			for (Spot s : doorway(a, c)) set(b, s.x, s.y, s.z, locked ? Mat.BOSS_DOOR : Mat.AIR);
		}
		return b;
	}

	/** 2部屋の間の扉の穴（壁2枚ぶん）。 */
	public static List<Spot> doorway(int a, int b) {
		int lo = Math.min(a, b);
		boolean alongX = Math.abs(a - b) == 1;
		List<Spot> out = new ArrayList<>();
		for (int w = 15; w <= 16; w++) for (int i = 6; i <= 9; i++) for (int y = 1; y <= 3; y++)
			out.add(alongX ? at(lo, w, y, i) : at(lo, i, y, w));
		return out;
	}

	public static int index(int x, int y, int z) {
		return ((y - MIN_Y) * SIZE + z) * SIZE + x;
	}

	public static Mat get(Mat[] b, int x, int y, int z) {
		if (x < 0 || z < 0 || y < MIN_Y || x >= SIZE || z >= SIZE || y > MAX_Y) return Mat.AIR;
		return b[index(x, y, z)];
	}

	private static void set(Mat[] b, int x, int y, int z, Mat m) {
		b[index(x, y, z)] = m;
	}

	private static void put(Mat[] b, int cell, int x, int y, int z, Mat m) {
		Spot s = at(cell, x, y, z);
		set(b, s.x, s.y, s.z, m);
	}

	private void room(Mat[] b, int c, RoomType kind) {
		Mat floor = switch (kind) {
			case KITCHEN, WORKBENCH -> Mat.STONE;
			case BALLROOM, CLOCK, TREASURY -> Mat.TILE;
			case GREENHOUSE -> Mat.MOSS;
			default -> Mat.FLOOR;
		};
		for (int x = 0; x < ROOM; x++) for (int z = 0; z < ROOM; z++) {
			put(b, c, x, 0, z, floor);
			put(b, c, x, MAX_Y, z, Mat.CEILING);
			boolean wall = x == 0 || z == 0 || x == 15 || z == 15;
			boolean post = (x == 0 || x == 15 || x == 5 || x == 10) && (z == 0 || z == 15 || z == 5 || z == 10);
			if (wall) for (int y = 1; y < MAX_Y; y++) put(b, c, x, y, z, post ? Mat.PILLAR : y <= 3 ? Mat.PAPER : Mat.WALL);
		}
		// 上の通り道：西の棚を階段にして梁へ
		for (int i = 1; i <= 14; i++) {
			put(b, c, i, 5, 1, Mat.BEAM);
			put(b, c, 13, 5, i, Mat.BEAM);
		}
		for (int h = 1; h <= 4; h++) for (int y = 1; y <= h; y++) put(b, c, 1, y, 6 - h, Mat.SHELF);
		for (int[] l : new int[][] {{4, 4}, {11, 4}, {4, 11}, {11, 11}, {7, 7}}) put(b, c, l[0], 7, l[1], Mat.LANTERN);
		// 物陰
		if (kind != RoomType.ENTRANCE) {
			Mat cover = switch (kind) {
				case STUDY, CORRIDOR, BOSS -> Mat.SHELF;
				case GREENHOUSE -> Mat.MOSS;
				case KITCHEN -> Mat.CRATE;
				case CLOCK, TREASURY -> Mat.COPPER;
				default -> Mat.BEAM;
			};
			for (int[] f : new int[][] {{3, 3}, {4, 3}, {10, 4}, {11, 4}, {3, 11}, {3, 12}, {10, 11}, {11, 11}})
				for (int y = 1; y <= 2; y++) put(b, c, f[0], y, f[1], cover);
		}
		if (kind == RoomType.WORKBENCH) put(b, c, 3, 1, 5, Mat.TABLE);
		if (kind == RoomType.ENTRANCE) for (int x = 7; x <= 8; x++) for (int z = 7; z <= 8; z++) put(b, c, x, 0, z, Mat.EXIT);
		if (crawl.contains(c)) {
			for (int z = 1; z <= 14; z++) {
				boolean end = z == 1 || z == 14;
				put(b, c, 12, -3, z, Mat.STONE);
				for (int y = -2; y <= -1; y++) {
					put(b, c, 11, y, z, Mat.STONE);
					put(b, c, 13, y, z, Mat.STONE);
					put(b, c, 12, y, z, end ? Mat.STONE : Mat.AIR);
				}
			}
			put(b, c, 11, -1, 7, Mat.LAMP);
			for (int y = -2; y <= 0; y++) {
				put(b, c, 12, y, 2, Mat.LADDER_SOUTH);
				put(b, c, 12, y, 13, Mat.LADDER_NORTH);
			}
		}
		int t = targets.indexOf(c);
		if (t < 0) return;
		if (mission == MissionType.WIND) {
			put(b, c, 7, 1, 7, Mat.COPPER);
			put(b, c, 7, 2, 7, Mat.COPPER);
			put(b, c, 7, 3, 7, Mat.DIAL);
			return;
		}
		put(b, c, 7, 1, 7, Mat.BRASS);
		if (mission != MissionType.HEIST) return;
		if (switchTrap[t]) {
			for (int x = 6; x <= 8; x++) for (int z = 6; z <= 8; z++)
				if (x != 7 || z != 7) for (int y = 1; y <= 2; y++) put(b, c, x, y, z, Mat.CAGE);
			put(b, c, 3, 2, 14, Mat.LEVER_SOUTH_WALL);
			put(b, c, 14, 2, 3, Mat.LEVER_EAST_WALL);
		} else {
			for (int x = 5; x <= 10; x++) for (int z = 5; z <= 10; z++) {
				int px = mirrored[t] ? 15 - x : x;
				boolean safe = px == 10 && (z == 9 || z == 8) || (px == 9 || px == 8) && z == 8 || x == 7 && z == 7;
				if (!safe) put(b, c, x, 0, z, Mat.GLOW);
			}
		}
	}
}
