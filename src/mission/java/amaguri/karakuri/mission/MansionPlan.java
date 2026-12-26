package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import amaguri.karakuri.mission.RoomKind.Socket;
import amaguri.karakuri.mission.RoomKind.Wing;
import java.util.*;

/**
 * 屋敷の設計図（MC非依存・seed と仕事で決まる）。160×160×48 を 8 ブロックの升目 20×20×6 で組む。
 * 部屋の型を置き、升目の経路探索で通路と階段を通し、最後に実際のブロックの上を歩けるか確かめる。
 */
public final class MansionPlan {
	static final int N = 20, L = 6, CELL = 8;
	/** 1階（庭）の床の高さ。 */
	static final int GROUND = 8;
	static final int MIN_TOUR = 120, MAX_TOUR = 250;
	private static final int HALL = -2, STAIR = -3;

	/** 錠前格子や仕掛けを操る台。target は種類ごとの番号（GATE なら gates の添字、HAZARD なら部屋）。 */
	enum ConsoleKind { GATE, ALARM, HAZARD, POSTS, BONUS }

	record Console(ConsoleKind kind, Spot pos, int dir, int room, int target) {}

	/** 錠前格子。blocks は幅4×高さ4。 */
	record Gate(int room, List<Spot> blocks) {}

	/** 換気扇。x,y,z は羽根の中心、axis は 0=x 2=z、outward は部屋の内側へ向く符号。 */
	record Fan(int room, List<Spot> cells, double x, double y, double z, int axis, int outward, int size, Spot front) {}

	record Duct(Fan a, Fan b, Set<Spot> inside, int length, int walk, List<Spot> peeks, Spot chest) {}

	static final class Room {
		final int index, cx, cz, layer, rot;
		final boolean mirror;
		final RoomKind kind;
		Brush brush;
		RoomArt.Out out;
		Spot focus;
		final List<Door> doors = new ArrayList<>();
		/** 人形の持ち場（床の上、4つ以内）。 */
		final List<Spot> posts = new ArrayList<>();
		final Set<Integer> links = new TreeSet<>();

		Room(int index, RoomKind kind, int cx, int cz, int layer, int rot, boolean mirror) {
			this.index = index;
			this.kind = kind;
			this.cx = cx;
			this.cz = cz;
			this.layer = layer;
			this.rot = rot;
			this.mirror = mirror;
		}

		/** 向きを変えた後の升目の広さ。 */
		int w() {
			return (rot & 1) == 0 ? kind.w : kind.d;
		}

		int d() {
			return (rot & 1) == 0 ? kind.d : kind.w;
		}

		boolean contains(double x, double y, double z) {
			return x >= cx * CELL && x < (cx + w()) * CELL && z >= cz * CELL && z < (cz + d()) * CELL && y >= layer * CELL && y < (layer + kind.h) * CELL;
		}
	}

	/** 扉。hx,hz,layer は外側の升目、side は部屋から見た外の向き（屋敷の向き）。 */
	record Door(Socket socket, int hx, int hz, int layer, int side) {}

	private static final class Failed extends RuntimeException {
		Failed(String why) {
			super(why, null, false, false);
		}
	}

	private static final class Hall {
		HallArt.Style style;
		final boolean[] open = new boolean[4], door = new boolean[4];
		int stairDir = -1;
	}

	public final MissionType mission;
	private final List<RoomKind> vaults;
	/** ダクトが通る 4 ブロックの升目。 */
	private final Set<Integer> ductCells = new HashSet<>();
	final Grid grid = new Grid();
	final List<Room> rooms = new ArrayList<>();
	final Room entrance, boss, workshop;
	/** WIND: 大時計3つ / HEIST: 宝物庫3つ / BOSS: 鍵2つ / SWEEP: 掃除する部屋4つ（回る順）。 */
	final List<Room> targets = new ArrayList<>();
	/** WIND のぜんまいの部屋（他は null）。 */
	final Room spring;
	final List<Gadget> gadgets = new ArrayList<>();
	final List<Gate> gates = new ArrayList<>();
	/** 親方の間の扉（BOSS の時だけ閉まる）。 */
	final List<Spot> bossDoor = new ArrayList<>();
	final List<Console> consoles = new ArrayList<>();
	final List<Duct> ducts = new ArrayList<>();
	final List<Spot> chests = new ArrayList<>();
	Spot table;
	/** 玄関から目標を順に回る道のり（ブロック、斜め歩き込み）。 */
	final int tour;
	final int attempts;

	private final int[] occ;
	private final Map<Integer, Hall> halls;
	private final Random r;
	/** お宝泥棒で、玄関と宝物庫3つをつなぐ部屋。 */
	private Room hub;
	private final Set<Integer> usedHallStyles = new TreeSet<>();
	/** 玄関からの歩数（格子は閉じた状態）。 */
	int[] walk;
	private final Map<Room, int[]> floods = new HashMap<>();

	public MansionPlan(long seed, MissionType mission) {
		this(seed, mission, 0);
	}

	/** variant は同じ種・同じ宝物庫での別の組み方。 */
	MansionPlan(long seed, MissionType mission, int variant) {
		this.mission = mission;
		this.vaults = vaults(seed, mission);
		MansionPlan good = null;
		int n = 0;
		while (good == null) {
			if (n > 5000) throw new IllegalStateException("屋敷を組めない seed=" + seed);
			try {
				good = new MansionPlan(new Random(seed * 1_000_003L + mission.ordinal() * 7919L + variant * 15_485_863L + n * 104_729L), mission, n + 1, vaults);
			} catch (Failed e) {
				if (TRACE != null) TRACE.merge(e.getMessage(), 1, Integer::sum);
				n++;
			}
		}
		// 当たりの試行をそのまま使う
		System.arraycopy(good.grid.raw(), 0, grid.raw(), 0, grid.length());
		rooms.addAll(good.rooms);
		entrance = good.entrance;
		boss = good.boss;
		workshop = good.workshop;
		targets.addAll(good.targets);
		spring = good.spring;
		gadgets.addAll(good.gadgets);
		gates.addAll(good.gates);
		bossDoor.addAll(good.bossDoor);
		consoles.addAll(good.consoles);
		ducts.addAll(good.ducts);
		ductCells.addAll(good.ductCells);
		chests.addAll(good.chests);
		table = good.table;
		tour = good.tour;
		attempts = good.attempts;
		occ = good.occ;
		halls = good.halls;
		usedHallStyles.addAll(good.usedHallStyles);
		walk = good.walk;
		r = null;
	}

	/** 失敗の理由を数える（手元の確認用）。 */
	static Map<String, Integer> TRACE;

	private MansionPlan(Random r, MissionType mission, int attempt, List<RoomKind> vaults) {
		this.mission = mission;
		this.vaults = vaults;
		this.r = r;
		this.attempts = attempt;
		occ = new int[N * N * L];
		halls = new TreeMap<>();
		placeRooms();
		entrance = find(RoomKind.ENTRANCE);
		boss = find(RoomKind.BOSS_HALL);
		workshop = find(RoomKind.WORKSHOP);
		connect();
		paint();
		sealWater();
		walk = Walk.flood(grid, spawn(), true);
		for (Room m : rooms) settleFocus(m);
		spring = mission == MissionType.WIND ? pickSpring() : null;
		tour = pickTargets();
		placeGates();
		placeProps();
		walk = Walk.flood(grid, spawn(), false);
		for (Room m : rooms) if (m != boss) for (Door d : m.doors) if (at(walk, inside(m, d)) < 0) throw new Failed("歩けない扉 " + m.kind);
		for (Room m : rooms) posts(m);
		digDucts();
		placeConsoles();
		coverSky();
		garden();
		sealWater();
		lights();
		walk = Walk.flood(grid, spawn(), false);
		verify();
	}

	private Room find(RoomKind k) {
		for (Room m : rooms) if (m.kind == k) return m;
		return null;
	}

	// ===== 部屋の配置 =====

	private static int key(int x, int z, int l) {
		return (l * N + z) * N + x;
	}

	private boolean free(int x, int z, int l) {
		return x >= 0 && z >= 0 && x < N && z < N && l >= 0 && l < L && occ[key(x, z, l)] == 0;
	}

	/** 宝物庫の顔ぶれ。組み直しても変えず、4種が均等に出るよう種だけで決める。 */
	static List<RoomKind> vaults(long seed, MissionType mission) {
		List<RoomKind> all = new ArrayList<>(List.of(RoomKind.VAULT_BEAM, RoomKind.VAULT_BELL, RoomKind.VAULT_BLADE, RoomKind.VAULT_GLOW));
		Collections.shuffle(all, new Random((seed ^ 0x5DEECE66DL) * 0x9E3779B97F4A7C15L + mission.ordinal()));
		return List.copyOf(all.subList(0, mission == MissionType.HEIST ? 3 : 1));
	}

	/** 刃車の縦穴は登る分だけ道が長いので、その時だけ上限をゆるめる。 */
	int maxTour() {
		return mission == MissionType.HEIST && vaults.contains(RoomKind.VAULT_BLADE) ? 310 : MAX_TOUR;
	}

	private void placeRooms() {
		List<RoomKind> pick = new ArrayList<>(List.of(RoomKind.ENTRANCE, RoomKind.CLOCK_TOWER, RoomKind.BALLROOM, RoomKind.GLASSHOUSE, RoomKind.GREAT_GEAR, RoomKind.BOSS_HALL,
			RoomKind.CISTERN, RoomKind.CHASM, RoomKind.LIBRARY, RoomKind.WORKSHOP));
		List<RoomKind> extra = new ArrayList<>(List.of(RoomKind.DINING, RoomKind.LOUNGE, RoomKind.PORTRAIT, RoomKind.WATER_GARDEN, RoomKind.NURSERY, RoomKind.BOILER, RoomKind.BELT,
			RoomKind.DIAL, RoomKind.SLUICE, RoomKind.CELLAR, RoomKind.DOLL_STORE, RoomKind.COURTYARD));
		Collections.shuffle(extra, r);
		pick.addAll(extra.subList(0, 8));
		pick.addAll(vaults);
		RoomKind first = pick.get(0);
		// 玄関、宝物庫（お宝泥棒）、大きい部屋の順に場所を取る
		pick.sort(Comparator.comparingInt((RoomKind k) -> k == first ? -10000 : k.vault() && mission == MissionType.HEIST ? -5000 : -k.w * k.d * k.h));
		boolean flipX = r.nextBoolean(), swap = r.nextBoolean();
		if (mission == MissionType.HEIST) {
			// 大部屋を5つ置いたら、玄関に近い大部屋のすぐ隣に宝物庫を並べる
			List<RoomKind> v = new ArrayList<>(pick.subList(1, 4));
			pick.removeAll(v);
			for (RoomKind k : pick.subList(0, 5)) if (!place(k, flipX, swap)) throw new Failed("置けない " + k);
			hub = rooms.stream().filter(m -> m.index > 0 && m.kind != RoomKind.BOSS_HALL).min(Comparator.comparingDouble(m -> gap(m, rooms.get(0)))).orElseThrow();
			// 遠い配置は、塗って測る前にやめる
			if (gap(rooms.get(0), hub) > 2.5) throw new Failed("中継が遠い");
			for (RoomKind k : v) if (!placeNear(k, hub)) throw new Failed("置けない " + k);
			pick = pick.subList(5, pick.size());
		}
		for (RoomKind k : pick) if (!place(k, flipX, swap)) throw new Failed("置けない " + k);
	}

	/** 中継の部屋にいちばん近い空きへ置く。 */
	private boolean placeNear(RoomKind k, Room near) {
		Room best = null;
		double score = 1e9;
		for (int l = Math.max(0, near.layer - 1); l <= near.layer + 1; l++) for (int z = 0; z < N; z++) for (int x = 0; x < N; x++) {
			int rot = r.nextInt(4), w = (rot & 1) == 0 ? k.w : k.d, d = (rot & 1) == 0 ? k.d : k.w;
			if (!fits(k, x, z, l, w, d)) continue;
			Room m = new Room(rooms.size(), k, x, z, l, rot, r.nextBoolean());
			double q = gap(m, near) + 0.4 * gap(m, rooms.get(0)) + r.nextDouble() * 1.5;
			if (q < score) {
				score = q;
				best = m;
			}
		}
		if (best == null) return false;
		add(best);
		return true;
	}

	private void add(Room m) {
		rooms.add(m);
		int top = m.kind == RoomKind.COURTYARD ? L : m.layer + m.kind.h;
		for (int y = m.layer; y < top; y++) for (int i = m.cx; i < m.cx + m.w(); i++) for (int j = m.cz; j < m.cz + m.d(); j++) occ[key(i, j, y)] = m.index + 1;
	}

	/** 棟ごとのおおよその区画 {x0,z0,x1,z1}（反転・入れ替えの前）。玄関は z=0 側の中央。 */
	private static int[] zone(RoomKind k) {
		if (k == RoomKind.ENTRANCE) return new int[] {7, 0, 12, 2};
		if (k == RoomKind.BOSS_HALL) return new int[] {9, 12, 19, 19};
		return switch (k.wing) {
			case GUEST -> new int[] {2, 0, 17, 11};
			case GREEN -> new int[] {0, 4, 8, 19};
			case ENGINE -> new int[] {11, 4, 19, 19};
			case TOWER -> new int[] {5, 6, 15, 19};
			case WATER, VAULT -> new int[] {1, 1, 18, 18};
		};
	}

	private int layerFor(RoomKind k) {
		return switch (k) {
			case CISTERN, SLUICE, CELLAR -> 0;
			case VAULT_BLADE -> r.nextInt(2);
			case VAULT_BEAM, VAULT_BELL, VAULT_GLOW -> new int[] {0, 0, 2, 3}[r.nextInt(4)];
			case DIAL -> 3 + r.nextInt(2);
			case LOUNGE, PORTRAIT, DOLL_STORE, WORKSHOP -> 1 + r.nextInt(3);
			case NURSERY, LIBRARY -> 1 + r.nextInt(2);
			case BOSS_HALL -> r.nextInt(3) == 0 ? 3 : 1;
			default -> 1;
		};
	}

	private boolean place(RoomKind k, boolean flipX, boolean swap) {
		int[] zone = zone(k);
		for (int t = 0; t < 160; t++) {
			int[] q = t < 90 || k == RoomKind.ENTRANCE ? zone : new int[] {0, 1, N - 1, N - 1};
			int turn = k == RoomKind.ENTRANCE ? 0 : r.nextInt(4);
			// 入れ替え（x と z）を含めた向き。反転は型の左右反転で吸収する
			int w = (turn & 1) == 0 ? k.w : k.d, d = (turn & 1) == 0 ? k.d : k.w;
			int x = q[0] + r.nextInt(Math.max(1, q[2] - q[0] + 2 - w)), z = q[1] + r.nextInt(Math.max(1, q[3] - q[1] + 2 - d));
			if (k == RoomKind.ENTRANCE) z = 0;
			int l = layerFor(k);
			if (flipX) x = N - x - w;
			boolean mirror = r.nextBoolean();
			int rot = turn;
			if (swap) {
				int o = x;
				x = z;
				z = o;
				o = w;
				w = d;
				d = o;
				// 北向きの玄関は西向きになる
				rot = turn + 3 & 3;
			}
			if (!fits(k, x, z, l, w, d)) continue;
			// 庭は空を空けておく（add の中）
			add(new Room(rooms.size(), k, x, z, l, rot, mirror));
			return true;
		}
		return false;
	}

	/** 同じ高さの部屋とは1升あける（通路の通り道）。 */
	private boolean fits(RoomKind k, int x, int z, int l, int w, int d) {
		if (x < 0 || z < 0 || x + w > N || z + d > N || l + k.h > L) return false;
		int top = k == RoomKind.COURTYARD ? L : l + k.h;
		for (int y = l; y < top; y++) for (int i = Math.max(0, x - 1); i <= Math.min(N - 1, x + w); i++) for (int j = Math.max(0, z - 1); j <= Math.min(N - 1, z + d); j++)
			if (occ[key(i, j, y)] != 0) return false;
		return true;
	}

	// ===== 通路 =====

	private Brush brush(Room m) {
		if (m.brush == null) m.brush = new Brush(grid, m.cx * CELL, m.layer * CELL, m.cz * CELL, m.kind.w * CELL, m.kind.d * CELL, m.kind.h * CELL, m.rot, m.mirror, r);
		return m.brush;
	}

	/** 扉の幅の中の点。depth=0 が壁、正が部屋の中。i は 0..7。 */
	private Spot doorSpot(Room m, Socket s, int i, int y, int depth) {
		Brush b = brush(m);
		int u = s.cell() * CELL + i, h = s.level() * CELL + y;
		return switch (s.side()) {
			case 0 -> b.spot(u, h, depth);
			case 1 -> b.spot(b.W - 1 - depth, h, u);
			case 2 -> b.spot(u, h, b.D - 1 - depth);
			default -> b.spot(depth, h, u);
		};
	}

	private Door door(Room m, Socket s) {
		Spot wall = doorSpot(m, s, 3, 0, 0);
		int side = brush(m).dir(s.side());
		int hx = Math.floorDiv(wall.x(), CELL) + Grid.DX[side], hz = Math.floorDiv(wall.z(), CELL) + Grid.DZ[side];
		return new Door(s, hx, hz, m.layer + s.level(), side);
	}

	/** 扉のすぐ内側の足元。 */
	private Spot inside(Room m, Door d) {
		return doorSpot(m, d.socket, 3, 1, 1);
	}

	/** 扉が使えるかを見る足元。閉じた親方の間だけは外側で見る。 */
	private Spot approach(Room m, Door d) {
		return m == boss && mission == MissionType.BOSS ? doorSpot(m, d.socket, 3, 1, -2) : inside(m, d);
	}

	private boolean leaf(Room m) {
		return m == boss || m.kind.vault() || m.kind == RoomKind.BOSS_HALL;
	}

	private double gap(Room a, Room b) {
		double dx = Math.max(0, Math.max(a.cx - b.cx - b.w(), b.cx - a.cx - a.w()));
		double dz = Math.max(0, Math.max(a.cz - b.cz - b.d(), b.cz - a.cz - a.d()));
		return dx + dz + 1.5 * Math.abs(a.layer - b.layer);
	}

	private void connect() {
		// 端の部屋（宝物庫・親方の間）は枝の先にだけ付ける
		List<Room> inner = new ArrayList<>(), leaves = new ArrayList<>();
		for (Room m : rooms) (leaf(m) ? leaves : inner).add(m);
		List<Room> done = new ArrayList<>(List.of(entrance));
		List<Room> rest = new ArrayList<>(inner);
		rest.remove(entrance);
		Set<String> failed = new HashSet<>();
		while (!rest.isEmpty()) {
			Room ba = null, bb = null;
			double best = 1e9;
			for (Room a : done) for (Room b : rest) {
				double g = gap(a, b);
				if (g < best && !failed.contains(a.index + "-" + b.index)) {
					best = g;
					ba = a;
					bb = b;
				}
			}
			if (ba == null) throw new Failed("つながらない部屋");
			if (route(ba, bb)) {
				done.add(bb);
				rest.remove(bb);
			} else {
				failed.add(ba.index + "-" + bb.index);
			}
		}
		// お宝泥棒は、宝物庫3つと玄関のまん中にある部屋を中継にする
		if (hub != null) {
			if (!entrance.links.contains(hub.index) && !route(entrance, hub)) throw new Failed("中継の部屋");
		}
		for (Room m : leaves) {
			List<Room> near = new ArrayList<>(inner);
			if (m == boss || mission != MissionType.HEIST) near.remove(entrance);
			near.sort(Comparator.comparingDouble(o -> gap(m, o)));
			if (hub != null && m.kind.vault()) {
				near.remove(hub);
				near.add(0, hub);
			}
			boolean ok = false;
			for (int i = 0; i < Math.min(6, near.size()) && !ok; i++) ok = route(near.get(i), m);
			if (!ok) throw new Failed("つながらない端の部屋");
			if (hub != null && m.kind.vault() && !m.links.contains(hub.index)) throw new Failed("中継につながらない宝物庫");
		}
		// 輪を作る
		List<Room[]> pairs = new ArrayList<>();
		for (Room a : inner) for (Room b : inner) if (a.index < b.index && !a.links.contains(b.index) && gap(a, b) <= 9) pairs.add(new Room[] {a, b});
		Collections.shuffle(pairs, r);
		// 扉が1つしかない部屋を先に
		pairs.sort(Comparator.comparingInt(p -> Math.min(p[0].links.size(), p[1].links.size())));
		int want = 6 + r.nextInt(3), made = 0;
		for (Room[] p : pairs) {
			if (made >= want) break;
			if (p[0].links.size() >= 4 || p[1].links.size() >= 4) continue;
			if (route(p[0], p[1])) made++;
		}
		if (made < 4) throw new Failed("輪が足りない");
	}

	private record Step(int cell, int from, int stair, int stairDir, double cost) {}

	/** a と b を通路で結ぶ。既にある通路は安く再利用し、合流が枝分かれと輪になる。 */
	private boolean route(Room a, Room b) {
		Map<Integer, Door> starts = exits(a), ends = exits(b);
		if (starts.isEmpty() || ends.isEmpty()) return false;
		Map<Integer, Step> best = new HashMap<>();
		PriorityQueue<Step> q = new PriorityQueue<>(Comparator.comparingDouble(Step::cost));
		for (int c : starts.keySet()) q.add(new Step(c, -1, -1, 0, r.nextDouble() * 0.5));
		int goal = -1;
		while (!q.isEmpty()) {
			Step s = q.poll();
			if (best.putIfAbsent(s.cell, s) != null) continue;
			if (ends.containsKey(s.cell)) {
				goal = s.cell;
				break;
			}
			if (s.cost > 26) return false;
			int x = s.cell % N, z = s.cell / N % N, l = s.cell / N / N;
			for (int d = 0; d < 4; d++) {
				int nx = x + Grid.DX[d], nz = z + Grid.DZ[d];
				if (!usable(nx, nz, l)) continue;
				int nk = key(nx, nz, l);
				double turn = 1 + (occ[nk] == HALL ? -0.15 : 0) + 0.02 * r.nextInt(3);
				if (!best.containsKey(nk)) q.add(new Step(nk, s.cell, -1, 0, s.cost + turn));
				for (int up = -1; up <= 1; up += 2) {
					int low = Math.min(l, l + up);
					int ex = nx + Grid.DX[d], ez = nz + Grid.DZ[d];
					if (low < 0 || low + 1 >= L || !free(nx, nz, low) || !free(nx, nz, low + 1) || !usable(ex, ez, l + up)) continue;
					int ek = key(ex, ez, l + up);
					if (!best.containsKey(ek)) q.add(new Step(ek, s.cell, key(nx, nz, low), up > 0 ? d : d + 2 & 3, s.cost + 3));
				}
			}
		}
		if (goal < 0) return false;
		List<Step> path = new ArrayList<>();
		for (Step s = best.get(goal); s != null; s = s.from < 0 ? null : best.get(s.from)) path.add(s);
		Set<Integer> flats = new HashSet<>(), stairs = new HashSet<>();
		for (Step s : path) {
			flats.add(s.cell);
			if (s.stair >= 0 && (!stairs.add(s.stair) || !stairs.add(s.stair + N * N))) return false;
		}
		for (int s : stairs) if (flats.contains(s)) return false;
		HallArt.Style style = style(a, b);
		for (Step s : path) {
			hall(s.cell, style);
			if (s.from < 0) continue;
			hall(s.from, style);
			if (s.stair < 0) {
				join(s.from, s.cell);
				continue;
			}
			Hall h = new Hall();
			h.style = style;
			h.stairDir = s.stairDir;
			halls.put(s.stair, h);
			occ[s.stair] = occ[s.stair + N * N] = STAIR;
			// 上下の口：升目の辺を開ける
			openToward(s.from, s.stair);
			openToward(s.cell, s.stair);
		}
		use(a, starts.get(path.get(path.size() - 1).cell));
		use(b, ends.get(goal));
		a.links.add(b.index);
		b.links.add(a.index);
		return true;
	}

	private boolean usable(int x, int z, int l) {
		return x >= 0 && z >= 0 && x < N && z < N && l >= 0 && l < L && (occ[key(x, z, l)] == 0 || occ[key(x, z, l)] == HALL);
	}

	private Map<Integer, Door> exits(Room m) {
		Map<Integer, Door> out = new LinkedHashMap<>();
		if (leaf(m) && !m.doors.isEmpty()) return out;
		for (Socket s : m.kind.sockets) {
			Door d = door(m, s);
			if (usable(d.hx, d.hz, d.layer)) out.putIfAbsent(key(d.hx, d.hz, d.layer), d);
		}
		return out;
	}

	private void use(Room m, Door d) {
		if (!m.doors.contains(d)) m.doors.add(d);
		halls.get(key(d.hx, d.hz, d.layer)).door[d.side + 2 & 3] = true;
	}

	private void hall(int cell, HallArt.Style style) {
		if (halls.containsKey(cell)) return;
		Hall h = new Hall();
		h.style = style;
		halls.put(cell, h);
		occ[cell] = HALL;
	}

	private void join(int a, int b) {
		int d = toward(a, b);
		halls.get(a).open[d] = true;
		halls.get(b).open[d + 2 & 3] = true;
	}

	private void openToward(int cell, int stair) {
		halls.get(cell).open[toward(cell, stair)] = true;
	}

	private static int toward(int a, int b) {
		int dx = b % N - a % N, dz = b / N % N - a / N % N;
		return dx > 0 ? 1 : dx < 0 ? 3 : dz > 0 ? 2 : 0;
	}

	private HallArt.Style style(Room a, Room b) {
		Room m = r.nextBoolean() && a != entrance || b.kind.vault() ? a : b;
		HallArt.Style[] s = m.layer == 0 ? new HallArt.Style[] {HallArt.Style.CANAL, HallArt.Style.BARRELS} : switch (m.kind.wing) {
			case GUEST -> new HallArt.Style[] {HallArt.Style.GALLERY, HallArt.Style.ARCADE, HallArt.Style.BOOKS};
			case GREEN -> new HallArt.Style[] {HallArt.Style.PERGOLA, HallArt.Style.GLASSWAY};
			case ENGINE -> new HallArt.Style[] {HallArt.Style.PIPES, HallArt.Style.BARRICADE};
			case TOWER -> new HallArt.Style[] {HallArt.Style.CLOCKWALK, HallArt.Style.GLASSWAY, HallArt.Style.BOOKS};
			case WATER, VAULT -> new HallArt.Style[] {HallArt.Style.CANAL, HallArt.Style.BARRELS, HallArt.Style.ARCADE};
		};
		return s[r.nextInt(s.length)];
	}

	Set<Integer> hallStyles() {
		return usedHallStyles;
	}

	int hallCount() {
		return halls.size();
	}

	// ===== 塗る =====

	private void paint() {
		for (Room m : rooms) {
			m.out = RoomArt.paint(m.kind, brush(m), m.index);
			gadgets.addAll(m.out.gadgets);
			windows(m);
		}
		for (var e : halls.entrySet()) {
			int x = e.getKey() % N, z = e.getKey() / N % N, l = e.getKey() / N / N;
			Hall h = e.getValue();
			usedHallStyles.add(h.style.ordinal());
			boolean[] out = new boolean[4];
			for (int d = 0; d < 4; d++) {
				int nx = x + Grid.DX[d], nz = z + Grid.DZ[d];
				boolean clear = nx < 0 || nz < 0 || nx >= N || nz >= N || occ[key(nx, nz, l)] == 0;
				out[d] = l > 0 && clear;
			}
			if (h.stairDir >= 0) HallArt.stairs(grid, h.style, x, l, z, h.stairDir, out, r);
			else HallArt.flat(grid, h.style, x, l, z, h.open, h.door, out, r);
		}
		for (Room m : rooms) for (Door d : m.doors) carve(m, d);
	}

	/** 扉の穴。内側2マスは必ず空け、床を張る。 */
	private void carve(Room m, Door d) {
		Mat post = m.kind.vault() ? Mat.BRASS : Mat.PILLAR;
		for (int i = 1; i <= 6; i++) for (int y = 1; y <= 5; y++) {
			boolean hole = i >= 2 && i <= 5 && y <= 4;
			put(doorSpot(m, d.socket, i, y, 0), hole ? Mat.AIR : y == 5 ? Mat.GILT : post);
		}
		for (int i = 2; i <= 5; i++) {
			put(doorSpot(m, d.socket, i, 0, 0), Mat.GILT);
			for (int depth = 1; depth <= 2; depth++) {
				for (int y = 1; y <= 3; y++) {
					Spot s = doorSpot(m, d.socket, i, y, depth);
					if (!get(s).passable()) put(s, Mat.AIR);
				}
				Spot f = doorSpot(m, d.socket, i, 0, depth);
				if (!get(f).standable()) put(f, Mat.GILT);
			}
		}
	}

	private Mat get(Spot s) {
		return grid.get(s.x(), s.y(), s.z());
	}

	private void put(Spot s, Mat m) {
		grid.set(s.x(), s.y(), s.z(), m);
	}

	/** 外が空いている壁に窓を開け、遠くの棟や塔が見えるようにする。 */
	private void windows(Room m) {
		if (m.kind.vault() || m.kind == RoomKind.GLASSHOUSE || m.kind == RoomKind.WATER_GARDEN || m.kind == RoomKind.NURSERY || m.kind == RoomKind.COURTYARD) return;
		Mat glass = switch (m.kind.wing) {
			case GUEST -> m.kind == RoomKind.BALLROOM ? Mat.AMBER : Mat.GLASS;
			case TOWER -> Mat.SKY;
			case ENGINE -> m.kind == RoomKind.BOSS_HALL ? Mat.RUBY : Mat.AMBER;
			default -> Mat.GLASS;
		};
		for (int level = 0; level < m.kind.h; level++) {
			if (m.layer + level == 0) continue;
			for (int side = 0; side < 4; side++) for (int cell = 0; cell < ((side & 1) == 0 ? m.kind.w : m.kind.d); cell++) {
				Socket s = new Socket(side, cell, level);
				Door d = door(m, s);
				boolean clear = d.hx < 0 || d.hz < 0 || d.hx >= N || d.hz >= N || occ[key(d.hx, d.hz, d.layer)] == 0;
				boolean used = false;
				for (Door o : m.doors) used |= o.socket.equals(s);
				if (!clear || used) continue;
				boolean open = true;
				for (int i = 2; i <= 5; i++) for (int y = 3; y <= 5; y++) open &= get(doorSpot(m, s, i, y, 1)).passable() && get(doorSpot(m, s, i, y, 0)).opaque() && get(doorSpot(m, s, i, y, 0)) != Mat.GILT;
				if (!open) continue;
				for (int i = 2; i <= 5; i++) for (int y = 2; y <= 6; y++) {
					boolean corner = y == 6 && (i == 2 || i == 5);
					Spot p = doorSpot(m, s, i, y, 0);
					put(p, corner ? Mat.PILLAR : y == 2 ? Mat.GILT : glass);
				}
			}
		}
	}

	// ===== 目標 =====

	Spot spawn() {
		return entrance.brush.spot(12, 1, 4);
	}

	/** 脱出口の紋の中心（ブロックの角）。 */
	double[] exit() {
		double[] p = entrance.brush.map(12, 7);
		return new double[] {p[0], entrance.layer * CELL + 1, p[1]};
	}

	private static int at(int[] dist, Spot s) {
		return dist[Grid.index(s.x(), s.y(), s.z())];
	}

	/** 目標の足元を、周り1マスが空いた場所へ寄せる。 */
	private void settleFocus(Room m) {
		Spot want = m.out.focus;
		Spot best = null;
		for (int ring = 0; ring <= 6 && best == null; ring++) for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
			if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
			Spot s = want.add(dx, 0, dz);
			if (!m.contains(s.x(), s.y(), s.z()) || !roomy(s)) continue;
			if (best == null || s.distance(want) < best.distance(want)) best = s;
		}
		if (best == null) throw new Failed("目標の場所 " + m.kind);
		m.focus = best;
	}

	private boolean roomy(Spot s) {
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
			Spot p = s.add(dx, 0, dz);
			if (!grid.stand(p.x(), p.y(), p.z()) || at(walk, p) < 0) return false;
		}
		return true;
	}

	private int far(Room a, Room b) {
		int[] f = floods.computeIfAbsent(a, k -> Walk.measure(grid, k == entrance ? spawn() : k.focus, true));
		return at(f, b.focus) / 5;
	}

	private Room pickSpring() {
		List<Room> c = new ArrayList<>();
		for (Room m : rooms) if (m != entrance && !leaf(m)) {
			int d = far(entrance, m);
			if (d >= 20 && d <= 90) c.add(m);
		}
		if (c.isEmpty()) throw new Failed("ぜんまいの部屋");
		return c.get(r.nextInt(c.size()));
	}

	/** 歩く道のりが 120〜250 になる組を選ぶ。 */
	private int pickTargets() {
		int count = switch (mission) {
			case SWEEP -> 4;
			case WIND, HEIST -> 3;
			case BOSS -> 2;
		};
		List<Room> pool = new ArrayList<>();
		for (Room m : rooms) {
			if (m == entrance || m == spring || m == boss) continue;
			if (m.kind.vault() == (mission == MissionType.HEIST)) pool.add(m);
		}
		List<Room> best = null;
		double score = 1e9;
		int bestLen = 0, shortest = 1 << 30, longest = 0;
		for (int t = 0; t < 80; t++) {
			List<Room> pick = new ArrayList<>(), rest = new ArrayList<>(pool);
			int len = 0;
			Room at = entrance;
			if (spring != null) {
				len = far(entrance, spring);
				at = spring;
			}
			// いまいる部屋から近い順に並べ、近い方の数部屋から次を選ぶ
			while (pick.size() < count) {
				Room here = at;
				rest.sort(Comparator.comparingInt(m -> far(here, m)));
				Room next = rest.remove(r.nextInt(Math.min(t < 40 ? 4 : 2, rest.size())));
				len += far(here, next);
				pick.add(next);
				at = next;
			}
			if (mission == MissionType.BOSS) len += far(at, boss);
			shortest = Math.min(shortest, len);
			longest = Math.max(longest, len);
			if (len < MIN_TOUR || len > maxTour()) continue;
			// 見せ場（塔・大広間・大歯車・温室）を多く通り、長めの道を好む
			double s = -len / 60.0 + r.nextDouble();
			for (Room m : pick) if (m.kind.w * m.kind.d * m.kind.h >= 24) s -= 1;
			if (s < score) {
				score = s;
				best = pick;
				bestLen = len;
			}
		}
		if (best == null) throw new Failed("道のりが範囲外 " + mission + (longest < MIN_TOUR ? " 短い" : " 長い " + shortest / 50 * 50));
		targets.addAll(best);
		return bestLen;
	}

	// ===== 錠前格子と台 =====

	private List<Spot> doorway(Room m, Door d) {
		List<Spot> out = new ArrayList<>();
		for (int i = 2; i <= 5; i++) for (int y = 1; y <= 4; y++) out.add(doorSpot(m, d.socket, i, y, 0));
		return out;
	}

	private void gate(List<Spot> blocks, int side) {
		for (Spot s : blocks) grid.set(s.x(), s.y(), s.z(), Mat.GATE, side, false);
	}

	/** 閉めても全部の部屋へ別の道で行ける扉だけを錠前格子にする。 */
	private void placeGates() {
		if (mission == MissionType.BOSS) {
			bossDoor.addAll(doorway(boss, boss.doors.get(0)));
			gate(bossDoor, boss.doors.get(0).side);
		}
		List<Object[]> pick = new ArrayList<>();
		for (Room m : rooms) if (m != entrance && m.doors.size() >= 2) for (Door d : m.doors) pick.add(new Object[] {m, d});
		Collections.shuffle(pick, r);
		for (Object[] p : pick) {
			if (gates.size() >= 3) break;
			Room m = (Room) p[0];
			Door d = (Door) p[1];
			boolean once = true;
			for (Gate g : gates) once &= g.room != m.index;
			if (!once) continue;
			List<Spot> blocks = doorway(m, d);
			gate(blocks, d.side);
			int[] f = Walk.flood(grid, spawn(), false);
			boolean ok = true;
			for (Room o : rooms) for (Door e : o.doors) ok &= at(f, approach(o, e)) >= 0;
			if (ok) {
				gates.add(new Gate(m.index, blocks));
				// 台は扉の両側
				Spot in = doorSpot(m, d.socket, 6, 1, 1), outside = doorSpot(m, d.socket, 6, 1, -2);
				consoles.add(new Console(ConsoleKind.GATE, in, d.side + 2 & 3, m.index, gates.size() - 1));
				consoles.add(new Console(ConsoleKind.GATE, outside, d.side, -1, gates.size() - 1));
			} else {
				for (Spot s : blocks) put(s, Mat.AIR);
			}
		}
		if (gates.isEmpty()) throw new Failed("錠前格子がない");
		for (Console c : consoles) setConsole(c);
	}

	private void setConsole(Console c) {
		grid.set(c.pos.x(), c.pos.y(), c.pos.z(), Mat.CONSOLE, c.dir, false);
		Spot up = c.pos.add(0, 1, 0), floor = c.pos.add(0, -1, 0);
		if (!get(up).passable()) put(up, Mat.AIR);
		if (!get(floor).standable()) put(floor, Mat.GILT);
	}

	/** 仕事ごとの目標物。 */
	private void placeProps() {
		for (int t = 0; t < targets.size(); t++) {
			Spot s = targets.get(t).focus;
			switch (mission) {
				case WIND -> {
					put(s, Mat.BRASS);
					put(s.add(0, 1, 0), Mat.CHISEL);
					put(s.add(0, 2, 0), Mat.BRASS);
					gadgets.add(new Gadget(Gadget.Kind.GEAR, targets.get(t).index, s.x() + 0.5, s.y() + 3.6, s.z() + 0.5, 1, 2.6, 40, 0, 1, 0));
				}
				case BOSS -> put(s, Mat.BRASS);
				case HEIST -> put(s, Mat.CONSOLE);
				default -> {
				}
			}
		}
		if (mission != MissionType.HEIST) for (Room m : rooms) if (m.kind.vault()) {
			// 仕事の外の宝物庫は、おまけの宝箱つき
			consoles.add(new Console(ConsoleKind.BONUS, m.focus, 0, m.index, m.index));
			put(m.focus, Mat.CONSOLE);
		}
	}

	/** 人形の持ち場：歩いて届き、周りも空いた床から、互いに離れた4点。 */
	private void posts(Room m) {
		List<Spot> all = new ArrayList<>();
		int x0 = m.cx * CELL, z0 = m.cz * CELL;
		for (int y = m.layer * CELL + 1; y < (m.layer + m.kind.h) * CELL - 1; y++)
			for (int z = z0 + 2; z < z0 + m.d() * CELL - 2; z++) for (int x = x0 + 2; x < x0 + m.w() * CELL - 2; x++) {
				Spot s = new Spot(x, y, z);
				if (grid.get(x, y - 1, z).form != Mat.Form.FULL && grid.get(x, y - 1, z) != Mat.GRATE) continue;
				if (grid.get(x, y, z) == Mat.WATER || y % CELL != 1) continue;
				boolean ok = m == boss && mission == MissionType.BOSS || at(walk, s) >= 0;
				for (int d = 0; d < 4 && ok; d++) ok = grid.stand(x + Grid.DX[d], y, z + Grid.DZ[d]);
				if (ok && grid.stand(x, y, z)) all.add(s);
			}
		if (all.isEmpty()) {
			m.posts.add(m.focus.add(1, 0, 0));
			return;
		}
		m.posts.add(all.get(r.nextInt(all.size())));
		while (m.posts.size() < 4) {
			Spot best = null;
			double far = 2.5;
			for (Spot s : all) {
				double near = 1e9;
				for (Spot p : m.posts) near = Math.min(near, s.distance(p));
				// 巡回の1区間は長すぎないように
				if (near > far && near < 22) {
					far = near;
					best = s;
				}
			}
			if (best == null) break;
			m.posts.add(best);
		}
	}

	/** 壁ぎわで、置いても道をふさがない場所。 */
	private Spot wallSpot(Room m, int[] dirOut) {
		List<int[]> c = new ArrayList<>();
		int x0 = m.cx * CELL, z0 = m.cz * CELL;
		for (int l = 0; l < m.kind.h; l++) for (int z = z0 + 1; z < z0 + m.d() * CELL - 1; z++) for (int x = x0 + 1; x < x0 + m.w() * CELL - 1; x++) {
			int y = (m.layer + l) * CELL + 1;
			Spot s = new Spot(x, y, z);
			if (at(walk, s) < 0 || get(s) == Mat.WATER || !grid.stand(x, y, z) || s.distance(m.focus) < 4) continue;
			boolean far = true;
			for (Door d : m.doors) far &= s.distance(inside(m, d)) > 4;
			for (Duct d : ducts) far &= s.distance(d.a.front) > 4 && s.distance(d.b.front) > 4;
			for (Console o : consoles) far &= s.distance(o.pos) > 3;
			for (Spot o : chests) far &= s.distance(o) > 3;
			for (Spot p : m.posts) far &= s.distance(p) > 1.5;
			if (!far) continue;
			for (int d = 0; d < 4; d++) {
				Mat wall = grid.get(x + Grid.DX[d], y, z + Grid.DZ[d]);
				if (wall.passable() || !grid.get(x + Grid.DX[d], y + 1, z + Grid.DZ[d]).opaque()) continue;
				int ex = Grid.DX[d + 1 & 3], ez = Grid.DZ[d + 1 & 3], fx = -Grid.DX[d], fz = -Grid.DZ[d];
				if (grid.stand(x + ex, y, z + ez) && grid.stand(x - ex, y, z - ez) && grid.stand(x + fx, y, z + fz) && grid.stand(x + fx + ex, y, z + fz + ez) && grid.stand(x + fx - ex, y, z + fz - ez))
					c.add(new int[] {x, y, z, d + 2 & 3});
			}
		}
		if (c.isEmpty()) return null;
		int[] p = c.get(r.nextInt(c.size()));
		dirOut[0] = p[3];
		return new Spot(p[0], p[1], p[2]);
	}

	private boolean console(ConsoleKind k, Room m, int target) {
		int[] dir = new int[1];
		Spot s = wallSpot(m, dir);
		if (s == null) return false;
		Console c = new Console(k, s, dir[0], m.index, target);
		consoles.add(c);
		setConsole(c);
		return true;
	}

	private void placeConsoles() {
		List<Room> open = new ArrayList<>();
		for (Room m : rooms) if (m != entrance && m != workshop && !leaf(m)) open.add(m);
		Collections.shuffle(open, r);
		int alarms = 0, moves = 0;
		for (Room m : open) {
			if (alarms < 3) {
				if (console(ConsoleKind.ALARM, m, 0)) alarms++;
			} else if (moves < 2 && console(ConsoleKind.POSTS, m, m.index)) moves++;
		}
		if (alarms < 2 || moves < 1) throw new Failed("台を置けない");
		// 宝物庫の入口には、仕掛けを止める台
		for (Room m : rooms) if (m.kind.vault()) {
			Door d = m.doors.get(0);
			Console c = new Console(ConsoleKind.HAZARD, doorSpot(m, d.socket, 6, 1, 1), d.side + 2 & 3, m.index, m.index);
			consoles.add(c);
			setConsole(c);
		}
		int[] dir = new int[1];
		// 作業台の部屋の机は型に入っている
		Brush b = workshop.brush;
		table = b.spot(7, 1, 7);
		// 行き止まりには必ず隠し宝箱。残りは奥まった部屋に
		List<Room> order = new ArrayList<>(rooms);
		order.sort(Comparator.comparingInt(m -> m.links.size()));
		for (Room m : order) {
			boolean end = m.links.size() == 1;
			if (m == entrance || m == boss && mission == MissionType.BOSS || m.kind.vault()) continue;
			if (!end && (chests.size() >= 8 || r.nextInt(4) > 0)) continue;
			Spot s = wallSpot(m, dir);
			if (s == null) {
				boolean near = false;
				for (Duct d : ducts) near |= d.a.room == m.index || d.b.room == m.index;
				if (end && !near) throw new Failed("行き止まりに何もない");
				continue;
			}
			chests.add(s);
			grid.set(s.x(), s.y(), s.z(), Mat.CHEST, dir[0], false);
		}
	}

	// ===== ダクト =====

	private static final int DN = N * 2, DL = L * 2;

	private static int dkey(int x, int z, int l) {
		return (l * DN + z) * DN + x;
	}

	private boolean ductFree(int x, int z, int l, Set<Integer> used) {
		return x >= 0 && z >= 0 && x < DN && z < DN && l >= 0 && l < DL && occ[key(x / 2, z / 2, l / 2)] == 0 && !used.contains(dkey(x, z, l));
	}

	private record Mouth(Room room, int cell, int side, Spot front) {}

	/** 部屋の壁で、換気扇を付けられる所。side は部屋から外への向き。 */
	private List<Mouth> mouths(Room m, Set<Integer> used) {
		List<Mouth> out = new ArrayList<>();
		if (m == boss && mission == MissionType.BOSS || m == entrance || m.kind == RoomKind.COURTYARD) return out;
		int x0 = m.cx * 2, z0 = m.cz * 2, w = m.w() * 2, d = m.d() * 2, l = m.layer * 2;
		for (int side = 0; side < 4; side++) for (int i = 0; i < ((side & 1) == 0 ? w : d); i++) {
			int x = side == 1 ? x0 + w : side == 3 ? x0 - 1 : x0 + i, z = side == 2 ? z0 + d : side == 0 ? z0 - 1 : z0 + i;
			if (!ductFree(x, z, l, used)) continue;
			boolean ok = true;
			Spot front = null;
			// 壁の内側2マスが、幅2・高さ2で空いて歩けること
			for (int u = 1; u <= 2 && ok; u++) {
				Spot wall = wallCell(x, z, l, side, u, 1, 0);
				for (int depth = 1; depth <= 2 && ok; depth++) {
					Spot s = wall.add(-Grid.DX[side] * depth, 0, -Grid.DZ[side] * depth);
					ok = grid.stand(s.x(), s.y(), s.z()) && at(walk, s) >= 0 && get(s) != Mat.WATER;
					if (depth == 2) front = s;
				}
				for (int y = 0; y < 2 && ok; y++) {
					Mat a = get(wall.add(0, y, 0));
					ok = a != Mat.GATE && a != Mat.AIR && a != Mat.VENT;
				}
			}
			if (!ok) continue;
			for (Door e : m.doors) ok &= front.distance(inside(m, e)) > 5;
			for (Console c : consoles) ok &= front.distance(c.pos) > 3;
			ok &= front.distance(m.focus) > 3;
			if (ok) out.add(new Mouth(m, dkey(x, z, l), side, front));
		}
		return out;
	}

	/** ダクトの升 (x,z,l) に面した部屋の壁のマス。u は壁に沿った 0..3、y は 0..3。depth は壁の外へ。 */
	private static Spot wallCell(int x, int z, int l, int side, int u, int y, int depth) {
		int bx = x * 4, bz = z * 4;
		return switch (side) {
			case 0 -> new Spot(bx + u, l * 4 + y, bz + 4 - depth);
			case 1 -> new Spot(bx - 1 + depth, l * 4 + y, bz + u);
			case 2 -> new Spot(bx + u, l * 4 + y, bz - 1 + depth);
			default -> new Spot(bx + 4 - depth, l * 4 + y, bz + u);
		};
	}

	private void digDucts() {
		Set<Integer> used = new HashSet<>();
		List<Room[]> pairs = new ArrayList<>();
		for (Room a : rooms) for (Room b : rooms) if (a.index < b.index && gap(a, b) <= 8) pairs.add(new Room[] {a, b});
		Collections.shuffle(pairs, r);
		// 錠のかかった部屋と宝物庫への抜け道を優先する
		Set<Integer> locked = new HashSet<>();
		for (Gate g : gates) locked.add(g.room);
		pairs.sort(Comparator.comparingInt(p -> -(locked.contains(p[0].index) || locked.contains(p[1].index) ? 2 : 0) - (p[0].kind.vault() || p[1].kind.vault() ? 1 : 0)));
		Map<Integer, Integer> ends = new HashMap<>();
		int want = 4 + r.nextInt(3), tries = 0;
		for (Room[] p : pairs) {
			if (ducts.size() >= want || tries > 60) break;
			if (ends.getOrDefault(p[0].index, 0) >= 2 || ends.getOrDefault(p[1].index, 0) >= 2) continue;
			tries++;
			if (dig(p[0], p[1], used)) for (Room m : p) ends.merge(m.index, 1, Integer::sum);
		}
		if (ducts.size() < 3) throw new Failed("ダクトが足りない");
	}

	private boolean dig(Room a, Room b, Set<Integer> used) {
		List<Mouth> ma = mouths(a, used), mb = mouths(b, used);
		if (ma.isEmpty() || mb.isEmpty()) return false;
		Collections.shuffle(ma, r);
		Collections.shuffle(mb, r);
		Map<Integer, Mouth> goal = new HashMap<>();
		for (Mouth m : mb) goal.putIfAbsent(m.cell, m);
		// {升, 来た升, 来た向き(0-3 横, 4 上, 5 下)}
		Map<Integer, double[]> best = new HashMap<>();
		PriorityQueue<double[]> q = new PriorityQueue<>(Comparator.comparingDouble(s -> s[2]));
		Map<Integer, Mouth> start = new HashMap<>();
		for (Mouth m : ma.subList(0, Math.min(8, ma.size()))) if (start.putIfAbsent(m.cell, m) == null) q.add(new double[] {m.cell, -1, 0});
		int end = -1;
		while (!q.isEmpty()) {
			double[] s = q.poll();
			int c = (int) s[0];
			if (best.putIfAbsent(c, s) != null) continue;
			if (goal.containsKey(c) && !start.containsKey(c)) {
				end = c;
				break;
			}
			if (s[2] > 40) return false;
			int x = c % DN, z = c / DN % DN, l = c / DN / DN;
			for (int d = 0; d < 6; d++) {
				int nx = x + (d < 4 ? Grid.DX[d] : 0), nz = z + (d < 4 ? Grid.DZ[d] : 0), nl = l + (d == 4 ? 1 : d == 5 ? -1 : 0);
				if (!ductFree(nx, nz, nl, used)) continue;
				int k = dkey(nx, nz, nl);
				if (best.containsKey(k)) continue;
				// 部屋の屋根の上を好む（格子から覗ける）
				boolean over = nl % 2 == 0 && nl > 0 && occ[key(nx / 2, nz / 2, nl / 2 - 1)] > 0;
				q.add(new double[] {k, c, s[2] + (d < 4 ? over ? 0.45 : 1 : 1.3) + r.nextDouble() * 0.2});
			}
		}
		if (end < 0) return false;
		List<Integer> path = new ArrayList<>();
		for (int c = end; c >= 0; c = (int) best.get(c)[1]) path.add(0, c);
		if (path.size() < 3) return false;
		Mouth from = start.get(path.get(0)), to = goal.get(end);
		int length = path.size() * 4;
		int[] f = Walk.flood(grid, from.front, false);
		int walkLength = at(f, to.front);
		if (walkLength < 0) walkLength = 999;
		if (length + 4 > walkLength * 0.8) return false;
		// 枝分かれの行き止まり（宝箱）
		Map<Integer, Set<Integer>> joins = new HashMap<>();
		for (int i = 1; i < path.size(); i++) link(joins, path.get(i - 1), path.get(i));
		Set<Integer> mine = new LinkedHashSet<>(path);
		int treasure = -1;
		for (int t = 0; t < 30 && treasure < 0; t++) {
			int c = path.get(1 + r.nextInt(path.size() - 2)), d = r.nextInt(4);
			// 縦穴の途中からは枝を出さない（足場がなく、宝箱へ渡れない）
			if (joins.get(c).contains(c + DN * DN) || joins.get(c).contains(c - DN * DN)) continue;
			int x1 = c % DN + Grid.DX[d], z1 = c / DN % DN + Grid.DZ[d], x2 = x1 + Grid.DX[d], z2 = z1 + Grid.DZ[d], l = c / DN / DN;
			if (!ductFree(x1, z1, l, used) || !ductFree(x2, z2, l, used)) continue;
			int k1 = dkey(x1, z1, l), k2 = dkey(x2, z2, l);
			if (mine.contains(k1) || mine.contains(k2)) continue;
			mine.add(k1);
			mine.add(k2);
			link(joins, c, k1);
			link(joins, k1, k2);
			treasure = k2;
		}
		used.addAll(mine);
		ductCells.addAll(mine);
		Set<Spot> inside = new HashSet<>();
		for (int c : mine) shell(c, joins.getOrDefault(c, Set.of()), c == path.get(0) ? from.side + 2 & 3 : c == end ? to.side + 2 & 3 : -1, inside);
		ladders(path, joins, from, to);
		List<Spot> peeks = new ArrayList<>();
		for (int c : mine) peek(c, peeks, joins);
		for (int c : path) if (peeks.isEmpty()) sidePeek(c, peeks, joins, from, to);
		Spot chest = null;
		if (treasure >= 0) {
			chest = new Spot(treasure % DN * 4 + 1, treasure / DN / DN * 4 + 1, treasure / DN % DN * 4 + 1);
			grid.set(chest.x(), chest.y(), chest.z(), Mat.CHEST, r.nextInt(4), false);
			inside.remove(chest);
			chests.add(chest);
		}
		Fan fa = fan(from, inside), fb = fan(to, inside);
		ducts.add(new Duct(fa, fb, inside, length, walkLength, peeks, chest));
		return true;
	}

	private static void link(Map<Integer, Set<Integer>> joins, int a, int b) {
		joins.computeIfAbsent(a, k -> new HashSet<>()).add(b);
		joins.computeIfAbsent(b, k -> new HashSet<>()).add(a);
	}

	/** 外寸4・内寸2の銅の管。 */
	private void shell(int c, Set<Integer> next, int mouthSide, Set<Spot> inside) {
		int x = c % DN, z = c / DN % DN, l = c / DN / DN;
		boolean[] open = new boolean[6];
		for (int n : next) {
			int nx = n % DN, nz = n / DN % DN, nl = n / DN / DN;
			if (nl != l) open[nl > l ? 4 : 5] = true;
			else open[nx > x ? 1 : nx < x ? 3 : nz > z ? 2 : 0] = true;
		}
		if (mouthSide >= 0) open[mouthSide] = true;
		for (int i = 0; i < 4; i++) for (int y = 0; y < 4; y++) for (int k = 0; k < 4; k++) {
			boolean ix = i == 1 || i == 2, iy = y == 1 || y == 2, iz = k == 1 || k == 2;
			boolean hollow = ix && iy && iz
				|| iy && ix && (k == 0 && open[0] || k == 3 && open[2])
				|| iy && iz && (i == 3 && open[1] || i == 0 && open[3])
				|| ix && iz && (y == 3 && open[4] || y == 0 && open[5]);
			Spot s = new Spot(x * 4 + i, l * 4 + y, z * 4 + k);
			boolean edge = (i == 0 || i == 3 ? 1 : 0) + (y == 0 || y == 3 ? 1 : 0) + (k == 0 || k == 3 ? 1 : 0) >= 2;
			put(s, hollow ? Mat.AIR : edge ? Mat.COPPER_OLD : (x + z + l) % 4 == 0 && y == 3 ? Mat.BULB : Mat.COPPER);
			if (hollow) inside.add(s);
		}
	}

	/** 縦の区間にはしご。上の口は、はしごの1マスだけ残して床を張る（＝落とし穴）。 */
	private void ladders(List<Integer> path, Map<Integer, Set<Integer>> joins, Mouth from, Mouth to) {
		for (int i = 0; i < path.size(); i++) {
			int c = path.get(i);
			boolean down = joins.getOrDefault(c, Set.of()).contains(c - DN * DN), up = joins.getOrDefault(c, Set.of()).contains(c + DN * DN);
			if (down || !up) continue;
			// c が縦穴の一番下
			int top = c;
			Set<Integer> column = new LinkedHashSet<>(List.of(c));
			while (joins.getOrDefault(top, Set.of()).contains(top + DN * DN)) {
				top += DN * DN;
				column.add(top);
			}
			boolean[] busy = new boolean[4];
			for (int k : column) {
				for (int n : joins.get(k)) if (Math.abs(n - k) < DN * DN) busy[toward40(k, n)] = true;
				if (k == from.cell) busy[from.side + 2 & 3] = true;
				if (k == to.cell) busy[to.side + 2 & 3] = true;
			}
			int side = 0;
			while (side < 3 && busy[side]) side++;
			int x = c % DN * 4, z = c / DN % DN * 4, y0 = c / DN / DN * 4 + 1, y1 = top / DN / DN * 4 + 1;
			int lx = side == 1 ? 2 : 1, lz = side == 2 ? 2 : 1;
			// 上の升の床を、はしごの所だけ残して張り直す
			for (int a = 1; a <= 2; a++) for (int b = 1; b <= 2; b++) if (a != lx || b != lz) grid.set(x + a, y1 - 1, z + b, Mat.COPPER);
			for (int y = y0; y <= y1; y++) grid.set(x + lx, y, z + lz, Mat.LADDER, side + 2 & 3, false);
			for (int y = y0; y <= y1; y++) if (busy[side]) throw new Failed("はしごの壁");
		}
	}

	private static int toward40(int a, int b) {
		int dx = b % DN - a % DN, dz = b / DN % DN - a / DN % DN;
		return dx > 0 ? 1 : dx < 0 ? 3 : dz > 0 ? 2 : 0;
	}

	/** 部屋の屋根の上を通る所は、床に格子をはめて下を覗けるようにする。 */
	private void peek(int c, List<Spot> peeks, Map<Integer, Set<Integer>> joins) {
		int x = c % DN, z = c / DN % DN, l = c / DN / DN;
		if (l == 0 || l % 2 != 0 || occ[key(x / 2, z / 2, l / 2 - 1)] <= 0) return;
		for (int n : joins.getOrDefault(c, Set.of())) if (n / DN / DN != l) return;
		int y = l * 4;
		boolean clear = false;
		for (int i = 1; i <= 2; i++) for (int k = 1; k <= 2; k++) clear |= grid.get(x * 4 + i, y - 2, z * 4 + k).passable();
		if (!clear) return;
		for (int i = 1; i <= 2; i++) for (int k = 1; k <= 2; k++) {
			grid.set(x * 4 + i, y, z * 4 + k, Mat.GRATE);
			grid.set(x * 4 + i, y - 1, z * 4 + k, Mat.GRATE);
		}
		peeks.add(new Spot(x * 4 + 1, y, z * 4 + 1));
	}

	/** 部屋の壁に沿って走る所は、壁ごしに中を覗ける格子をはめる。 */
	private void sidePeek(int c, List<Spot> peeks, Map<Integer, Set<Integer>> joins, Mouth from, Mouth to) {
		if (c == from.cell || c == to.cell) return;
		int x = c % DN, z = c / DN % DN, l = c / DN / DN;
		for (int n : joins.getOrDefault(c, Set.of())) if (n / DN / DN != l) return;
		for (int side = 0; side < 4; side++) {
			int nx = x + Grid.DX[side], nz = z + Grid.DZ[side];
			if (nx < 0 || nz < 0 || nx >= DN || nz >= DN) continue;
			int o = occ[key(nx / 2, nz / 2, l / 2)];
			if (o <= 0 || joins.get(c).contains(dkey(nx, nz, l)) || rooms.get(o - 1).kind == RoomKind.COURTYARD) continue;
			// wallCell は部屋から見た向きなので、反対側を渡す
			int out = side + 2 & 3;
			boolean ok = true;
			for (int u = 1; u <= 2; u++) for (int y = 1; y <= 2; y++) {
				Spot wall = wallCell(x, z, l, out, u, y, 0);
				ok &= get(wall).opaque() && get(wall.add(Grid.DX[side], 0, Grid.DZ[side])).passable();
			}
			if (!ok) continue;
			for (int u = 1; u <= 2; u++) for (int y = 1; y <= 2; y++) {
				put(wallCell(x, z, l, out, u, y, 0), Mat.GRATE);
				put(wallCell(x, z, l, out, u, y, 1), Mat.GRATE);
			}
			peeks.add(wallCell(x, z, l, out, 1, 1, 1));
			return;
		}
	}

	private Fan fan(Mouth m, Set<Spot> inside) {
		int x = m.cell % DN, z = m.cell / DN % DN, l = m.cell / DN / DN;
		// 広く空いた壁なら 3×3 の大きな羽根にする
		int extra = -1;
		for (int u : new int[] {0, 3}) {
			boolean ok = true;
			for (int y = 1; y <= 3; y++) for (int v = Math.min(u, 1); v <= Math.max(u, 2); v++) {
				Spot wall = wallCell(x, z, l, m.side, v, y, 0);
				ok &= get(wall).opaque() || get(wall).form == Mat.Form.GLASS;
				for (int depth = 1; depth <= 2; depth++) ok &= get(wall.add(-Grid.DX[m.side] * depth, 0, -Grid.DZ[m.side] * depth)).passable();
			}
			for (Fan f : fans()) for (Spot s : f.cells) ok &= !s.equals(wallCell(x, z, l, m.side, u, 1, 0));
			if (ok) extra = u;
		}
		int u0 = extra == 0 ? 0 : 1, u1 = extra == 3 ? 3 : 2, y1 = extra < 0 ? 2 : 3;
		List<Spot> cells = new ArrayList<>();
		for (int y = 1; y <= y1; y++) for (int u = u0; u <= u1; u++) {
			Spot s = wallCell(x, z, l, m.side, u, y, 0);
			grid.set(s.x(), s.y(), s.z(), Mat.VENT, m.side, false);
			cells.add(s);
			inside.add(s);
		}
		Spot p = cells.get(0), q = cells.get(cells.size() - 1);
		int in = m.side == 1 || m.side == 2 ? -1 : 1;
		boolean alongX = (m.side & 1) == 0;
		double cx = (p.x() + q.x() + 1) / 2.0, cy = (p.y() + q.y() + 1) / 2.0, cz = (p.z() + q.z() + 1) / 2.0;
		return new Fan(m.room.index, cells, cx + (alongX ? 0 : in * 0.62), cy, cz + (alongX ? in * 0.62 : 0), alongX ? 2 : 0, in, extra < 0 ? 2 : 3, m.front);
	}

	private List<Fan> fans() {
		List<Fan> out = new ArrayList<>();
		for (Duct d : ducts) {
			out.add(d.a);
			out.add(d.b);
		}
		return out;
	}

	// ===== 外まわり・水・明かり =====

	/** 部屋・通路・ダクトの中か（庭や屋根の上は外）。 */
	boolean indoors(double x, double y, double z) {
		int bx = (int) Math.floor(x), by = (int) Math.floor(y + 0.01), bz = (int) Math.floor(z);
		if (bx < 0 || bz < 0 || by < 0 || bx >= Grid.SIZE || bz >= Grid.SIZE || by >= L * CELL) return false;
		return occ[key(bx / CELL, bz / CELL, by / CELL)] != 0 || ductCells.contains(dkey(bx / 4, bz / 4, by / 4));
	}

	/** 中庭の壁の上から空までを、見えない壁で囲う。 */
	private void coverSky() {
		for (Room m : rooms) {
			if (m.kind != RoomKind.COURTYARD) continue;
			int x0 = m.cx * CELL, z0 = m.cz * CELL, x1 = x0 + m.w() * CELL - 1, z1 = z0 + m.d() * CELL - 1, y0 = (m.layer + 1) * CELL, y1 = y0 + 7;
			for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++)
				if ((y == y1 || x == x0 || x == x1 || z == z0 || z == z1) && grid.get(x, y, z) == Mat.AIR) grid.set(x, y, z, Mat.BARRIER);
		}
	}

	private void garden() {
		for (int cz = 0; cz < N; cz++) for (int cx = 0; cx < N; cx++) {
			if (occ[key(cx, cz, 1)] != 0) continue;
			int x0 = cx * CELL, z0 = cz * CELL;
			for (int x = x0; x < x0 + CELL; x++) for (int z = z0; z < z0 + CELL; z++) if (grid.get(x, GROUND, z) == Mat.AIR) grid.set(x, GROUND, z, (x + z) % 13 == 0 ? Mat.MOSS : Mat.GRASS);
			int kind = r.nextInt(6);
			int x = x0 + 3, z = z0 + 3;
			if (kind == 0 && clearColumn(x, z, 9)) {
				for (int y = 1; y <= 5; y++) grid.set(x, GROUND + y, z, Mat.TRUNK);
				for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 4; dy <= 7; dy++)
					if (dx * dx + dz * dz + (dy - 5) * (dy - 5) <= 5 && grid.get(x + dx, GROUND + dy, z + dz) == Mat.AIR) grid.set(x + dx, GROUND + dy, z + dz, Mat.LEAF);
			} else if (kind <= 2 && clearColumn(x, z, 5)) {
				for (int y = 1; y <= 3; y++) grid.set(x, GROUND + y, z, Mat.FENCE);
				grid.set(x, GROUND + 4, z, Mat.LANTERN);
			} else {
				for (int i = 0; i < 6; i++) {
					int px = x0 + r.nextInt(CELL), pz = z0 + r.nextInt(CELL);
					if (grid.get(px, GROUND + 1, pz) == Mat.AIR && grid.get(px, GROUND, pz) == Mat.GRASS) grid.set(px, GROUND + 1, pz, r.nextBoolean() ? Mat.LEAF : Mat.FLOWER_WHITE);
				}
			}
		}
		// 屋根の縁と、宙に浮いた升を支える柱
		for (int l = 1; l < L; l++) for (int cz = 0; cz < N; cz++) for (int cx = 0; cx < N; cx++) {
			int o = occ[key(cx, cz, l)];
			if (o == 0) continue;
			if (l + 1 < L && occ[key(cx, cz, l + 1)] == 0) roof(cx, cz, l);
			if (l > 1 && occ[key(cx, cz, l - 1)] == 0) {
				for (int y = l * CELL - 1; y > GROUND; y--) {
					if (!get(new Spot(cx * CELL + 3, y, cz * CELL + 3)).equals(Mat.AIR)) break;
					for (int i = 3; i <= 4; i++) for (int k = 3; k <= 4; k++) if (grid.get(cx * CELL + i, y, cz * CELL + k) == Mat.AIR) grid.set(cx * CELL + i, y, cz * CELL + k, Mat.STONEBRICK);
				}
			}
		}
	}

	private boolean clearColumn(int x, int z, int h) {
		for (int y = 1; y <= h; y++) if (grid.get(x, GROUND + y, z) != Mat.AIR) return false;
		return occ[key(x / CELL, z / CELL, 2)] == 0;
	}

	private void roof(int cx, int cz, int l) {
		int y = (l + 1) * CELL, o = occ[key(cx, cz, l)];
		if (o > 0 && rooms.get(o - 1).kind == RoomKind.COURTYARD) return;
		for (int d = 0; d < 4; d++) {
			int nx = cx + Grid.DX[d], nz = cz + Grid.DZ[d];
			boolean same = nx >= 0 && nz >= 0 && nx < N && nz < N && (occ[key(nx, nz, l)] == o || o < 0 && occ[key(nx, nz, l)] < 0);
			if (same) continue;
			Brush b = new Brush(grid, cx * CELL, y, cz * CELL, CELL, CELL, CELL, d, false, r);
			for (int i = 0; i < CELL; i++) {
				if (b.get(i, 0, 0) == Mat.AIR) b.s(i, 0, 0, Mat.ST_DEEP, 2);
				if (b.get(i, 0, 1) == Mat.AIR) b.s(i, 0, 1, Mat.DEEPTILE);
				if (o > 0 && b.get(i, 1, 1) == Mat.AIR) b.s(i, 1, 1, Mat.ST_DEEP, 2);
			}
		}
	}

	/** 水がこぼれないよう、水の下と横を塞ぐ。 */
	private void sealWater() {
		for (int y = 0; y <= Grid.MAX_Y; y++) for (int z = 0; z < Grid.SIZE; z++) for (int x = 0; x < Grid.SIZE; x++) {
			if (grid.get(x, y, z) != Mat.WATER) continue;
			if (!grid.get(x, y - 1, z).standable()) grid.set(x, y - 1, z, Mat.MOSSBRICK);
			for (int d = 0; d < 4; d++) if (grid.get(x + Grid.DX[d], y, z + Grid.DZ[d]) == Mat.AIR) grid.set(x + Grid.DX[d], y, z + Grid.DZ[d], Mat.MOSSBRICK);
		}
	}

	/** 歩ける床の明るさを 9 以上にする（わざと暗くした所を除く）。 */
	private void lights() {
		byte[] light = Walk.light(grid);
		boolean[] dark = new boolean[Grid.SIZE * Grid.SIZE];
		for (Room m : rooms) for (int[] s : m.out.shadows) for (int x = s[0]; x <= s[2]; x++) for (int z = s[1]; z <= s[3]; z++) dark[z * Grid.SIZE + x] = true;
		int[] reach = Walk.flood(grid, spawn(), true);
		int area = Grid.SIZE * Grid.SIZE;
		for (int i = 0; i < reach.length; i++) {
			if (reach[i] < 0 || light[i] >= 9 || dark[i % area]) continue;
			int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / area + Grid.MIN_Y;
			int up = grid.get(x, y + 2, z) == Mat.AIR ? 2 : grid.get(x, y + 1, z) == Mat.AIR ? 1 : grid.get(x, y, z) == Mat.AIR ? 0 : -1;
			if (up < 0) continue;
			grid.set(x, y + up, z, Mat.LIGHT);
			int k = i + up * area;
			light[k] = 13;
			Walk.spread(grid, light, new int[] {k}, 1);
		}
	}

	// ===== 仕上げの確認 =====

	private void verify() {
		for (Room m : rooms) {
			for (Door d : m.doors) if (at(walk, approach(m, d)) < 0) throw new Failed("塞がった扉 " + m.kind);
			if (m == boss && mission == MissionType.BOSS) continue;
			for (Spot p : m.posts) if (!grid.stand(p.x(), p.y(), p.z()) || at(walk, p) < 0) throw new Failed("持ち場 " + m.kind);
			if (!touch(m.focus)) throw new Failed("届かない目標 " + m.kind);
		}
		for (Duct d : ducts) if (!passes(d)) throw new Failed("ダクトが通じない");
		if (!grid.get(table.x(), table.y(), table.z()).equals(Mat.TABLE)) throw new Failed("作業台");
	}

	/** 換気扇を外せば、どちらの端からも反対の端まで行ける。 */
	boolean passes(Duct d) {
		Set<Spot> way = new HashSet<>(d.inside);
		for (Fan f : List.of(d.a, d.b)) {
			way.add(f.front);
			way.add(f.front.add(f.axis == 0 ? -f.outward : 0, 0, f.axis == 2 ? -f.outward : 0));
		}
		if (!Walk.crawl(grid, d.a.front, d.b.front, way) || !Walk.crawl(grid, d.b.front, d.a.front, way)) return false;
		if (d.chest == null) return true;
		// 枝の宝箱の隣まで行って、戻れる
		for (int k = 0; k < 4; k++) {
			Spot n = d.chest.add(Grid.DX[k], 0, Grid.DZ[k]);
			if (d.inside.contains(n) && Walk.crawl(grid, d.a.front, n, way) && Walk.crawl(grid, n, d.a.front, way)) return true;
		}
		return false;
	}

	/** 隣まで歩いて行ける。 */
	boolean touch(Spot s) {
		if (at(walk, s) >= 0) return true;
		for (int d = 0; d < 4; d++) if (at(walk, s.add(Grid.DX[d], 0, Grid.DZ[d])) >= 0) return true;
		return false;
	}

	/** 歩く道で近い順の部屋（自分を除く。玄関・鍵のかかった親方の間・宝物庫も除く）。 */
	List<Room> nearRooms(Room from) {
		List<Room> out = new ArrayList<>();
		for (Room m : rooms) if (m != from && m != entrance && m != boss && !m.kind.vault()) out.add(m);
		out.sort(Comparator.comparingDouble(m -> gap(from, m)));
		return out;
	}

	/** 部屋の扉の内側の足元。 */
	List<Spot> entries(Room m) {
		List<Spot> out = new ArrayList<>();
		for (Door d : m.doors) if (at(walk, inside(m, d)) >= 0) out.add(inside(m, d));
		return out;
	}

	Room roomAt(double x, double y, double z) {
		for (Room m : rooms) if (m.contains(x, y, z)) return m;
		return null;
	}
}
