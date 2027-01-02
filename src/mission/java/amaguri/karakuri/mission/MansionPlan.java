package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.RoomKind.Socket;
import amaguri.karakuri.mission.RoomKind.Use;
import amaguri.karakuri.mission.RoomKind.Wing;
import java.util.*;

/**
 * 舞台の設計図（MC非依存・seed と仕事と舞台で決まる）。288×288×72 を 8 ブロックの升目 36×36×9 で組む。
 * 部屋の型を置き、升目の経路探索で通路と階段を通し、最後に実際のブロックの上を歩けるか確かめる。
 */
public final class MansionPlan {
	static final int N = 36, L = 9, CELL = 8;
	/** 1階（庭）の床の高さ。 */
	static final int GROUND = 8;
	static final int MIN_TOUR = 260, MAX_TOUR = 480;
	/** 升目での見積もりがこれより長ければ、塗らずに組み直す。 */
	private static final int MAX_GUESS = 410;
	/** 停車場の雲の面（この高さより下は、落ちたら戻される）。 */
	static final int CLOUD_Y = 10;
	private static final int HALL = -2, STAIR = -3, /** 吹き抜けの通路の上半分。 */ LOFT = -4;

	/** 錠前格子や仕掛けを操る台。target は種類ごとの番号（GATE なら gates の添字、HAZARD なら部屋）。 */
	enum ConsoleKind { GATE, ALARM, HAZARD, POSTS, BONUS }

	record Console(ConsoleKind kind, Spot pos, int dir, int room, int target) {}

	/** 錠前格子。blocks は幅6×高さ5。 */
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
		/** open=隣の通路へ開く辺 door=扉の辺 wide=2升幅の相方の辺（壁も柱もない）。 */
		final boolean[] open = new boolean[4], door = new boolean[4], wide = new boolean[4];
		int stairDir = -1;
		/** 上の階まで吹き抜け。階段では、下の口の上が開いている。 */
		boolean high;
	}

	public final MissionType mission;
	public final Stage stage;
	private final Theme theme;
	private final List<RoomKind> vaults;
	/** ダクトが通る 4 ブロックの升目。 */
	private final Set<Integer> ductCells = new HashSet<>();
	final Grid grid;
	final List<Room> rooms = new ArrayList<>();
	final Room entrance, boss, workshop;
	/** WIND: 大時計3つ / HEIST: 密書庫3つ / BOSS: 鍵2つ / SWEEP: 掃除する部屋4つ（回る順）。 */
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
	private Spot spawn;
	private double[] exit;
	/** 玄関から目標を順に回る道のり（ブロック、斜め歩き込み）。 */
	final int tour;
	final int attempts;

	private final int[] occ;
	private final Map<Integer, Hall> halls;
	private final Random r;
	/** 壊せる箱。 */
	final List<Spot> crates = new ArrayList<>();
	/** 大掃除の人形の出どころ：歩いて行ける床で、部屋ごとに散らす。 */
	final List<Spot> sweepPosts = new ArrayList<>();
	private final Set<Integer> usedHallStyles = new TreeSet<>();
	/** 玄関からの歩数（格子は閉じた状態）。組んでいる間だけ持つ。 */
	private int[] walk;
	/** 玄関から歩いて行ける所。 */
	private final BitSet reached;
	private final Pool pool;
	/** 歩ける床のつながり（格子は通れるとみなす）。 */
	private Walk.Net net;
	private final Map<Room, int[]> floods = new HashMap<>();
	private final Map<Room, List<Spot>> curtains = new HashMap<>();

	/** 大きな配列。組み直しのたびに作らず使い回す。 */
	private static final class Pool {
		final Grid grid = new Grid();
		final int[] walk = new int[grid.length()], spare = new int[grid.length()];
		final byte[] light = new byte[grid.length()];
	}

	public MansionPlan(long seed, MissionType mission, Stage stage) {
		this(seed, mission, stage, 0);
	}

	/** variant は同じ種・同じ密書庫での別の組み方。 */
	MansionPlan(long seed, MissionType mission, Stage stage, int variant) {
		this.mission = mission;
		this.stage = stage;
		this.theme = Theme.of(stage);
		this.vaults = vaults(seed, mission);
		MansionPlan good = null;
		Pool pool = new Pool();
		int n = 0;
		while (good == null) {
			if (n > 5000) throw new IllegalStateException("舞台を組めない seed=" + seed);
			try {
				good = new MansionPlan(new Random(seed * 1_000_003L + mission.ordinal() * 7919L + stage.ordinal() * 6_700_417L + variant * 15_485_863L + n * 104_729L), mission, stage, n + 1, vaults, pool);
			} catch (Failed e) {
				if (TRACE != null) TRACE.merge(e.getMessage(), 1, Integer::sum);
				n++;
			}
		}
		// 当たりの試行をそのまま使う
		grid = good.grid;
		this.pool = null;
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
		crates.addAll(good.crates);
		sweepPosts.addAll(good.sweepPosts);
		tour = good.tour;
		attempts = good.attempts;
		occ = good.occ;
		halls = good.halls;
		usedHallStyles.addAll(good.usedHallStyles);
		table = good.table;
		spawn = good.spawn;
		exit = good.exit;
		reached = new BitSet(grid.length());
		for (int i = 0; i < good.walk.length; i++) if (good.walk[i] >= 0) reached.set(i);
		r = null;
	}

	/** 失敗の理由を数える（手元の確認用）。 */
	static Map<String, Integer> TRACE;

	private MansionPlan(Random r, MissionType mission, Stage stage, int attempt, List<RoomKind> vaults, Pool pool) {
		this.mission = mission;
		this.stage = stage;
		this.theme = Theme.of(stage);
		this.vaults = vaults;
		this.r = r;
		this.pool = pool;
		grid = pool.grid;
		grid.clear();
		walk = pool.walk;
		reached = null;
		this.attempts = attempt;
		occ = new int[N * N * L];
		halls = new TreeMap<>();
		placeRooms();
		entrance = find(RoomKind.only(stage, Use.GATE));
		boss = find(RoomKind.only(stage, Use.LAIR));
		workshop = find(RoomKind.only(stage, Use.BENCH));
		connect();
		if (mission == MissionType.HEIST && guessTour() > MAX_GUESS) throw new Failed("密書庫が遠い");
		broaden();
		paint();
		marks();
		sealWater();
		net = Walk.net(grid, spawn(), walk);
		for (Room m : rooms) settleFocus(m);
		spring = mission == MissionType.WIND ? pickSpring() : null;
		tour = pickTargets();
		placeGates();
		placeProps();
		Walk.flood(grid, spawn(), false, walk);
		for (Room m : rooms) if (m != boss) for (Door d : m.doors) if (at(walk, inside(m, d)) < 0) throw new Failed("歩けない扉 " + m.kind);
		for (Room m : rooms) posts(m);
		digDucts();
		placeConsoles();
		coverSky();
		// 屋根や木がダクトの中へ入り込まないよう、空いていた所は元に戻す
		List<Spot> hollow = new ArrayList<>();
		for (Duct d : ducts) for (Spot p : d.inside) if (get(p) == Mat.AIR) hollow.add(p);
		outside();
		for (Spot p : hollow) put(p, Mat.AIR);
		sealWater();
		placeCrates();
		Walk.flood(grid, spawn(), false, walk);
		pickSweepPosts();
		lights();
		Walk.flood(grid, spawn(), false, walk);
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

	/** 密書庫の顔ぶれ。組み直しても変えず、4種が均等に出るよう種だけで決める。 */
	static List<RoomKind> vaults(long seed, MissionType mission) {
		List<RoomKind> all = new ArrayList<>(List.of(RoomKind.VAULT_BEAM, RoomKind.VAULT_BELL, RoomKind.VAULT_BLADE, RoomKind.VAULT_GLOW));
		Collections.shuffle(all, new Random((seed ^ 0x5DEECE66DL) * 0x9E3779B97F4A7C15L + mission.ordinal()));
		return List.copyOf(all.subList(0, mission == MissionType.HEIST ? 3 : 1));
	}

	/** 仕事ごとの {使う広さ（升）, 部屋の数の下限, 上限}。大掃除は広く大部屋を多く、密書奪取は狭い中に入り組ませる。 */
	private int[] scale() {
		return switch (mission) {
			case SWEEP -> new int[] {30, 18, 22};
			case WIND -> new int[] {30, 20, 24};
			case HEIST -> new int[] {29, 22, 26};
			case BOSS -> new int[] {30, 20, 23};
		};
	}

	private void placeRooms() {
		int[] scale = scale();
		int count = scale[1] + r.nextInt(scale[2] - scale[1] + 1);
		List<RoomKind> must = new ArrayList<>(), big = new ArrayList<>(), small = new ArrayList<>(), open = new ArrayList<>();
		for (RoomKind k : RoomKind.values()) if (k.in(stage)) switch (k.use) {
			case BENCH, LAIR -> must.add(k);
			case BIG -> big.add(k);
			case SKY -> open.add(k);
			case SMALL -> small.add(k);
			default -> {
			}
		}
		for (List<RoomKind> l : List.of(big, open, small)) Collections.shuffle(l, r);
		RoomKind gate = RoomKind.only(stage, Use.GATE);
		// 大部屋の数は仕事で変える。空の下の部屋は停車場では主役、屋敷では1つか2つ
		int bigs = Math.min(big.size(), switch (mission) {
			case SWEEP -> 6;
			case WIND, BOSS -> 5;
			case HEIST -> 4;
		}), skies = Math.min(open.size(), stage == Stage.STATION ? mission == MissionType.HEIST ? 2 : 3 : 1 + r.nextInt(2));
		List<RoomKind> pick = new ArrayList<>(must);
		pick.addAll(big.subList(0, Math.min(bigs, big.size())));
		pick.addAll(open.subList(0, skies));
		pick.addAll(vaults);
		// 残りは小部屋。ひと回りしたら2つ目（向き・飾りは種で変わる）
		for (int i = 0; pick.size() < count - 1; i++) {
			if (i == small.size() && big.size() > bigs) pick.addAll(big.subList(bigs, Math.min(big.size(), bigs + 2)));
			if (pick.size() < count - 1) pick.add(small.get(i % small.size()));
		}
		// 玄関、空の下、大きい順に場所を取る
		pick.sort(Comparator.comparingInt(k -> (k.sky() ? -5000 : 0) - k.w * k.d * k.h));
		pick.add(0, gate);
		boolean flipX = r.nextBoolean(), swap = r.nextBoolean();
		// 密書奪取の密書庫3つは、玄関からほどよく離れた大部屋のまわりへ集める（道のりを範囲に収める）
		List<RoomKind> near = mission == MissionType.HEIST ? vaults : List.of();
		pick.removeAll(near);
		int first = Math.min(pick.size(), 1 + skies + 3);
		for (RoomKind k : pick.subList(0, first)) if (!place(k, flipX, swap, scale[0])) throw new Failed("置けない " + k);
		if (!near.isEmpty()) {
			Room gateRoom = rooms.get(0);
			Room hub = rooms.stream().filter(m -> m.index > 0 && !leafKind(m.kind)).min(Comparator.comparingDouble(m -> Math.abs(gap(m, gateRoom) - 5))).orElseThrow();
			for (RoomKind k : near) if (!placeNear(k, hub, scale[0])) throw new Failed("置けない " + k);
		}
		for (RoomKind k : pick.subList(first, pick.size())) if (!place(k, flipX, swap, scale[0])) throw new Failed("置けない " + k);
	}

	private static boolean leafKind(RoomKind k) {
		return k.vault() || k.use == Use.LAIR;
	}

	/** near のそばの、いちばん良い空きへ置く。 */
	private boolean placeNear(RoomKind k, Room near, int span) {
		Room best = null;
		double score = 1e9;
		int edge = (N - span) / 2;
		for (int l = Math.max(lowest(), near.layer - 1); l <= near.layer + 2; l++) for (int z = edge; z < N - edge; z++) for (int x = edge; x < N - edge; x++) {
			int rot = r.nextInt(4), w = (rot & 1) == 0 ? k.w : k.d, d = (rot & 1) == 0 ? k.d : k.w;
			if (!fits(k, x, z, l, w, d)) continue;
			Room m = new Room(rooms.size(), k, x, z, l, rot, r.nextBoolean());
			double q = Math.max(1, gap(m, near)) + 0.1 * gap(m, rooms.get(0)) + r.nextDouble() * 1.5;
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
		int top = m.kind.sky() ? L : m.layer + m.kind.h;
		for (int y = m.layer; y < top; y++) for (int i = m.cx; i < m.cx + m.w(); i++) for (int j = m.cz; j < m.cz + m.d(); j++) occ[key(i, j, y)] = m.index + 1;
	}

	/** 棟ごとのおおよその区画 {x0,z0,x1,z1}（反転・入れ替えの前）。玄関は z=0 側の中央。 */
	private int[] zone(RoomKind k) {
		if (k.use == Use.GATE) return new int[] {13, 0, 22, 2};
		if (stage != Stage.MANSION) return k.use == Use.LAIR ? new int[] {5, 18, 30, 35} : new int[] {0, 1, N - 1, N - 1};
		return switch (k.wing) {
			case GUEST -> new int[] {2, 0, 33, 21};
			case GREEN -> new int[] {0, 6, 16, 35};
			case ENGINE -> k.use == Use.LAIR ? new int[] {16, 20, 35, 35} : new int[] {19, 6, 35, 35};
			case TOWER -> new int[] {7, 8, 29, 35};
			default -> new int[] {1, 1, 34, 34};
		};
	}

	private int layerFor(RoomKind k) {
		int l = k.layers[r.nextInt(k.layers.length)];
		// 停車場は雲の上だけ
		return stage == Stage.STATION && !k.sky() ? Math.max(2, l) + (k.vault() ? r.nextInt(3) : 0) : l;
	}

	/** この舞台で部屋と通路を置ける一番下の階。 */
	private int lowest() {
		return stage == Stage.STATION ? 2 : 0;
	}

	private boolean place(RoomKind k, boolean flipX, boolean swap, int span) {
		int[] zone = zone(k);
		int edge = (N - span) / 2;
		for (int t = 0; t < 260; t++) {
			int[] q = t < 120 || k.use == Use.GATE ? zone : new int[] {0, 1, N - 1, N - 1};
			int turn = k.use == Use.GATE ? 0 : r.nextInt(4);
			// 入れ替え（x と z）を含めた向き。反転は型の左右反転で吸収する
			int w = (turn & 1) == 0 ? k.w : k.d, d = (turn & 1) == 0 ? k.d : k.w;
			int x = q[0] + r.nextInt(Math.max(1, q[2] - q[0] + 2 - w)), z = q[1] + r.nextInt(Math.max(1, q[3] - q[1] + 2 - d));
			if (k.use == Use.GATE) z = 0;
			x = Math.max(edge, Math.min(N - edge - w, x));
			z = Math.max(edge, Math.min(N - edge - d, z));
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
		int top = k.sky() ? L : l + k.h;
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

	/** 封鎖区域の入口に下ろす光の幕（扉口の上下の縁と両脇）。 */
	List<Spot> curtain(Room m) {
		return curtains.computeIfAbsent(m, k -> {
			List<Spot> out = new ArrayList<>();
			for (Door d : m.doors) for (int i = 1; i <= 6; i++) for (int y = 1; y <= 5; y++)
				if (i == 1 || i == 6 || y == 1 || y == 5) out.add(doorSpot(m, d.socket, i, y, 0));
			return out;
		});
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
		return m == boss || m.kind.vault();
	}

	private double gap(Room a, Room b) {
		double dx = Math.max(0, Math.max(a.cx - b.cx - b.w(), b.cx - a.cx - a.w()));
		double dz = Math.max(0, Math.max(a.cz - b.cz - b.d(), b.cz - a.cz - a.d()));
		return dx + dz + 1.5 * Math.abs(a.layer - b.layer);
	}

	private void connect() {
		// 端の部屋（密書庫・親方の間）は枝の先にだけ付ける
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
		for (Room m : leaves) {
			List<Room> near = new ArrayList<>(inner);
			if (m == boss || mission != MissionType.HEIST) near.remove(entrance);
			near.sort(Comparator.comparingDouble(o -> gap(m, o)));
			boolean ok = false;
			for (int i = 0; i < Math.min(6, near.size()) && !ok; i++) ok = route(near.get(i), m);
			if (!ok) throw new Failed("つながらない端の部屋");
		}
		// 輪を作る
		List<Room[]> pairs = new ArrayList<>();
		for (Room a : inner) for (Room b : inner) if (a.index < b.index && !a.links.contains(b.index) && gap(a, b) <= 10) pairs.add(new Room[] {a, b});
		Collections.shuffle(pairs, r);
		// 扉が1つしかない部屋を先に
		pairs.sort(Comparator.comparingInt(p -> Math.min(p[0].links.size(), p[1].links.size())));
		int want = mission == MissionType.SWEEP ? 10 : 8 + r.nextInt(3), made = 0;
		for (Room[] p : pairs) {
			if (made >= want) break;
			if (p[0].links.size() >= 4 || p[1].links.size() >= 4) continue;
			if (route(p[0], p[1])) made++;
		}
		if (made < 4) throw new Failed("輪が足りない");
	}

	/** 玄関から密書庫3つを一番短く回る道のりを、升目だけでおおまかに測る（塗ってから捨てる無駄を減らす）。 */
	private int guessTour() {
		List<Room> v = new ArrayList<>();
		for (Room m : rooms) if (m.kind.vault()) v.add(m);
		int[] start = guessFrom(entrance);
		int[][] from = {guessFrom(v.get(0)), guessFrom(v.get(1)), guessFrom(v.get(2))};
		int best = Integer.MAX_VALUE;
		for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) if (a != b) best = Math.min(best, start[v.get(a).index] + from[a][v.get(b).index] + from[b][v.get(3 - a - b).index]);
		return best;
	}

	/** 部屋 a の真ん中から各部屋の真ん中までの、升目での道のり（ブロック）。 */
	private int[] guessFrom(Room a) {
		int[] dist = new int[occ.length], out = new int[rooms.size()];
		Arrays.fill(dist, Integer.MAX_VALUE);
		PriorityQueue<int[]> q = new PriorityQueue<>(Comparator.comparingInt(s -> s[1]));
		q.add(new int[] {key(a.cx + a.w() / 2, a.cz + a.d() / 2, a.layer), 0});
		while (!q.isEmpty()) {
			int[] s = q.poll();
			int c = s[0], o = occ[c];
			if (dist[c] <= s[1]) continue;
			dist[c] = s[1];
			Hall h = halls.get(o == STAIR && !halls.containsKey(c) ? c - N * N : c);
			int x = c % N, z = c / N % N, l = c / N / N;
			for (int d = 0; d < 4; d++) {
				int nx = x + Grid.DX[d], nz = z + Grid.DZ[d];
				if (nx < 0 || nz < 0 || nx >= N || nz >= N) continue;
				int n = key(nx, nz, l), to = occ[n];
				boolean ok;
				if (o > 0) ok = to == o || to == HALL && halls.get(n).door[d + 2 & 3];
				else if (o == HALL) ok = h.open[d] || h.door[d];
				else ok = d == (halls.containsKey(c) ? h.stairDir + 2 & 3 : h.stairDir);
				if (ok && dist[n] == Integer.MAX_VALUE) q.add(new int[] {n, s[1] + CELL});
			}
			if (o > 0) {
				if (l + 1 < L && occ[c + N * N] == o) q.add(new int[] {c + N * N, s[1] + CELL});
				if (l > 0 && occ[c - N * N] == o) q.add(new int[] {c - N * N, s[1] + CELL});
			} else if (o == STAIR) q.add(new int[] {halls.containsKey(c) ? c + N * N : c - N * N, s[1]});
		}
		for (Room m : rooms) out[m.index] = Math.min(10_000, dist[key(m.cx + m.w() / 2, m.cz + m.d() / 2, m.layer)]);
		return out;
	}

	/** 空いている所まで通路を広げる：長い直線は2升幅に、上の階が空いていれば吹き抜けにする。 */
	private void broaden() {
		for (int along = 1; along <= 2; along++) {
			int step = along == 1 ? 1 : N, back = along + 2 & 3;
			for (int c : new ArrayList<>(halls.keySet())) {
				Hall h = halls.get(c);
				if (h.stairDir >= 0 || !h.open[along] || h.open[back] && occ[c - step] == HALL) continue;
				List<Integer> run = new ArrayList<>(List.of(c));
				for (int k = c; halls.get(k).open[along] && occ[k + step] == HALL; k += step) run.add(k + step);
				if (run.size() < 3) continue;
				int side = r.nextBoolean() ? along + 1 & 3 : along + 3 & 3;
				if (!pair(run, along, side)) pair(run, along, side + 2 & 3);
			}
		}
		for (var e : halls.entrySet()) {
			int up = e.getKey() + N * N;
			if (e.getValue().stairDir >= 0 || up >= occ.length || occ[up] != 0) continue;
			e.getValue().high = true;
			occ[up] = LOFT;
		}
		// 階段の下の口が吹き抜けに面していれば、上の壁も抜く
		for (var e : halls.entrySet()) {
			Hall h = e.getValue();
			if (h.stairDir < 0) continue;
			int d = h.stairDir + 2 & 3;
			Hall low = halls.get(e.getKey() + Grid.DX[d] + Grid.DZ[d] * N);
			h.high = low != null && low.high;
		}
	}

	/** 直線 run のとなりに同じ長さの通路を並べる。空いている一番長い所（3升以上）だけ。 */
	private boolean pair(List<Integer> run, int along, int side) {
		int best = 0, from = 0;
		for (int i = 0, n = 0; i < run.size(); i++) {
			int c = run.get(i), x = c % N + Grid.DX[side], z = c / N % N + Grid.DZ[side];
			boolean ok = free(x, z, c / N / N) && !wideAny(halls.get(c));
			n = ok ? n + 1 : 0;
			if (n > best) {
				best = n;
				from = i - n + 1;
			}
		}
		if (best < 3) return false;
		int last = -1;
		for (int i = from; i < from + best; i++) {
			int c = run.get(i), n = c + Grid.DX[side] + Grid.DZ[side] * N;
			hall(n, halls.get(c).style);
			halls.get(c).wide[side] = true;
			halls.get(n).wide[side + 2 & 3] = true;
			if (last >= 0) join(last, n);
			last = n;
		}
		return true;
	}

	private static boolean wideAny(Hall h) {
		return h.wide[0] || h.wide[1] || h.wide[2] || h.wide[3];
	}

	private boolean wideAt(int x, int z, int l, int side) {
		Hall h = halls.get(key(x, z, l));
		return h != null && h.wide[side];
	}

	private HallArt.Cell cell(int key, Hall h) {
		int x = key % N, z = key / N % N, l = key / N / N;
		boolean[] out = new boolean[4], up = new boolean[4], outUp = new boolean[4], bare = new boolean[4];
		for (int d = 0; d < 4; d++) {
			int nx = x + Grid.DX[d], nz = z + Grid.DZ[d];
			boolean in = nx >= 0 && nz >= 0 && nx < N && nz < N;
			out[d] = l > 0 && (!in || occ[key(nx, nz, l)] == 0);
			outUp[d] = l + 1 < L && (!in || occ[key(nx, nz, l + 1)] == 0);
			Hall o = in ? halls.get(key(nx, nz, l)) : null;
			up[d] = h.high && o != null && o.high && (h.open[d] && (o.stairDir < 0 || o.stairDir == d) || h.wide[d]);
			// 角（辺 d と次の辺の間）の柱は、2升幅の筋の途中では抜く
			int e = d + 1 & 3;
			bare[d] = h.wide[d] && h.open[e] && wideAt(x + Grid.DX[e], z + Grid.DZ[e], l, d)
				|| h.wide[e] && h.open[d] && wideAt(nx, nz, l, e);
		}
		return new HallArt.Cell(h.open, h.door, h.wide, out, h.high, up, outUp, bare);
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
			if (s.cost > 34) return false;
			int x = s.cell % N, z = s.cell / N % N, l = s.cell / N / N;
			for (int d = 0; d < 4; d++) {
				int nx = x + Grid.DX[d], nz = z + Grid.DZ[d];
				if (!usable(nx, nz, l)) continue;
				int nk = key(nx, nz, l);
				// 曲がりは嫌う（走り抜けられる長い直線にする）
				boolean bend = s.from >= 0 && (s.from % N != x || Grid.DX[d] != 0) && (s.from / N % N != z || Grid.DZ[d] != 0);
				double turn = 1 + (occ[nk] == HALL ? -0.15 : 0) + (bend ? 0.6 : 0) + 0.02 * r.nextInt(3);
				if (!best.containsKey(nk)) q.add(new Step(nk, s.cell, -1, 0, s.cost + turn));
				for (int up = -1; up <= 1; up += 2) {
					int low = Math.min(l, l + up);
					int ex = nx + Grid.DX[d], ez = nz + Grid.DZ[d];
					if (low < lowest() || low + 1 >= L || !free(nx, nz, low) || !free(nx, nz, low + 1) || !usable(ex, ez, l + up)) continue;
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
		return x >= 0 && z >= 0 && x < N && z < N && l >= lowest() && l < L && (occ[key(x, z, l)] == 0 || occ[key(x, z, l)] == HALL);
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
		HallArt.Style[] s = m.layer == 0 && stage == Stage.MANSION ? new HallArt.Style[] {HallArt.Style.CANAL, HallArt.Style.BARRELS} : switch (m.kind.wing) {
			case GUEST -> new HallArt.Style[] {HallArt.Style.GALLERY, HallArt.Style.ARCADE, HallArt.Style.BOOKS};
			case GREEN -> new HallArt.Style[] {HallArt.Style.PERGOLA, HallArt.Style.GLASSWAY};
			case ENGINE -> new HallArt.Style[] {HallArt.Style.PIPES, HallArt.Style.BARRICADE};
			case TOWER -> new HallArt.Style[] {HallArt.Style.CLOCKWALK, HallArt.Style.GLASSWAY, HallArt.Style.BOOKS};
			case WATER -> new HallArt.Style[] {HallArt.Style.CANAL, HallArt.Style.BARRELS, HallArt.Style.ARCADE};
			default -> HallArt.of(stage);
		};
		return s[r.nextInt(s.length)];
	}

	Set<Integer> hallStyles() {
		return usedHallStyles;
	}

	/** 通路の端から先を見る場所 {x,y,z,向き,様式,広さ(1=吹き抜け 2=2升幅)}（手元の確認用）。 */
	List<int[]> hallViews() {
		List<int[]> out = new ArrayList<>();
		for (var e : halls.entrySet()) {
			Hall h = e.getValue();
			int c = e.getKey();
			for (int d = 0; d < 4; d++) if (h.stairDir < 0 && h.open[d] && !h.open[d + 2 & 3])
				out.add(new int[] {c % N * 8 + 4 - Grid.DX[d] * 2, c / N / N * 8 + 1, c / N % N * 8 + 4 - Grid.DZ[d] * 2, d, h.style.ordinal(), (h.high ? 1 : 0) + (wideAny(h) ? 2 : 0)});
		}
		return out;
	}

	int hallCount() {
		return halls.size();
	}

	// ===== 塗る =====

	private void paint() {
		for (Room m : rooms) {
			m.out = RoomArt.paint(m.kind, brush(m), m.index, stage);
			if (m.kind.sky() && m.kind != RoomKind.COURTYARD) sealSky(m);
			gadgets.addAll(m.out.gadgets);
			windows(m);
		}
		for (var e : halls.entrySet()) {
			int x = e.getKey() % N, z = e.getKey() / N % N, l = e.getKey() / N / N;
			Hall h = e.getValue();
			usedHallStyles.add(h.style.ordinal());
			HallArt.Cell c = cell(e.getKey(), h);
			if (h.stairDir >= 0) HallArt.stairs(grid, h.style, x, l, z, h.stairDir, c.outside(), h.high, r);
			else HallArt.flat(grid, h.style, x, l, z, c, r);
		}
		for (Room m : rooms) for (Door d : m.doors) carve(m, d);
		// 風と昇降台の通り道
		for (Gadget g : gadgets) {
			if (g.kind() != Gadget.Kind.GUST && g.kind() != Gadget.Kind.LIFT) continue;
			double half = g.kind() == Gadget.Kind.LIFT ? g.size() / 2 : 1.4, up = g.kind() == Gadget.Kind.LIFT ? Math.abs(g.reach()) + 2 : g.size();
			for (int x = (int) Math.floor(g.x() - half); x < g.x() + half; x++) for (int z = (int) Math.floor(g.z() - half); z < g.z() + half; z++)
				for (int y = (int) g.y(); y <= g.y() + up; y++) if (grid.get(x, y, z) == Mat.AIR) grid.set(x, y, z, Mat.DRAFT);
		}
	}

	/** 扉の穴（幅6×高さ5）。内側3マスは必ず空け、床を張る。 */
	private void carve(Room m, Door d) {
		Mat post = m.kind.vault() ? Mat.BRASS : theme.post;
		for (int i = 0; i <= 7; i++) for (int y = 1; y <= 6; y++) {
			boolean hole = i >= 1 && i <= 6 && y <= 5;
			put(doorSpot(m, d.socket, i, y, 0), hole ? Mat.AIR : y == 6 ? theme.sill : post);
		}
		boolean zone = mission == MissionType.HEIST && m.kind.vault();
		for (int i = 1; i <= 6; i++) {
			// 封鎖区域の境目は赤と黒の縞
			put(doorSpot(m, d.socket, i, 0, 0), zone ? i % 2 == 0 ? Mat.BLACK : Mat.PETAL_RED : theme.sill);
			for (int depth = 1; depth <= 3; depth++) {
				for (int y = 1; y <= 5; y++) {
					Spot s = doorSpot(m, d.socket, i, y, depth);
					if (!get(s).passable()) put(s, Mat.AIR);
				}
				Spot f = doorSpot(m, d.socket, i, 0, depth);
				if (!get(f).standable()) put(f, theme.sill);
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
		if (m.kind.vault() || m.kind.sky() || m.kind == RoomKind.GLASSHOUSE || m.kind == RoomKind.WATER_GARDEN || m.kind == RoomKind.NURSERY) return;
		Mat glass = switch (m.kind.wing) {
			case GUEST -> m.kind == RoomKind.BALLROOM ? Mat.AMBER : Mat.GLASS;
			case TOWER -> Mat.SKY;
			case ENGINE -> m.kind == RoomKind.BOSS_HALL ? Mat.RUBY : Mat.AMBER;
			case FORGE -> (m.index & 1) == 0 ? Mat.AMBER : Mat.RUBY;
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
				for (int i = 2; i <= 5; i++) for (int y = 3; y <= 5; y++) open &= get(doorSpot(m, s, i, y, 1)).passable() && get(doorSpot(m, s, i, y, 0)).opaque() && get(doorSpot(m, s, i, y, 0)) != theme.sill;
				if (!open) continue;
				for (int i = 2; i <= 5; i++) for (int y = 2; y <= 6; y++) {
					Spot p = doorSpot(m, s, i, y, 0);
					// 屋敷は肩の丸い窓、鋳造所は鉄の桟の入った窓、停車場は角ばった大窓
					put(p, y == 2 ? theme.sill : switch (stage) {
						case MANSION -> y == 6 && (i == 2 || i == 5) ? Mat.PILLAR : glass;
						case FOUNDRY -> y == 4 || y == 6 ? Mat.IRONBARS : glass;
						case STATION -> y == 6 ? Mat.SKY : glass;
					});
				}
			}
		}
	}

	// ===== 目標 =====

	/** 型の中の印（脱出口の紋・作業台）から、出発点・脱出口・机の場所を決める。 */
	private void marks() {
		int[] e = find(entrance.brush, 0, Mat.EXIT), t = find(workshop.brush, 1, Mat.TABLE);
		if (e == null || t == null) throw new IllegalStateException("印がない " + stage);
		double cx = (e[0] + e[2] + 1) / 2.0, cz = (e[1] + e[3] + 1) / 2.0;
		double[] p = entrance.brush.map(cx, cz);
		exit = new double[] {p[0], entrance.layer * CELL + 1, p[1]};
		table = workshop.brush.spot(t[0], 1, t[1]);
		for (int back = 3; back >= 0 && spawn == null; back--) {
			Spot s = entrance.brush.spot((int) cx, 1, (int) cz - back);
			if (grid.stand(s.x(), s.y(), s.z())) spawn = s;
		}
		if (spawn == null) throw new Failed("出発点");
	}

	/** 高さ y にある素材 m の範囲 {x0,z0,x1,z1}（部屋の座標）。無ければ null。 */
	private static int[] find(Brush b, int y, Mat m) {
		int[] out = null;
		for (int z = 0; z < b.D; z++) for (int x = 0; x < b.W; x++) {
			if (b.get(x, y, z) != m) continue;
			if (out == null) out = new int[] {x, z, x, z};
			out[0] = Math.min(out[0], x);
			out[2] = Math.max(out[2], x);
			out[3] = z;
		}
		return out;
	}

	Spot spawn() {
		return spawn;
	}

	/** 脱出口の紋の中心（ブロックの角）。 */
	double[] exit() {
		return exit.clone();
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
		// 全体の歩数は大きいので、部屋までの数だけ残す
		return floods.computeIfAbsent(a, k -> {
			int[] f = net.measure(k == entrance ? spawn() : k.focus);
			int[] out = new int[rooms.size()];
			for (Room m : rooms) out[m.index] = f[net.id(m.focus)] / 5;
			return out;
		})[b.index];
	}

	private Room pickSpring() {
		List<Room> c = new ArrayList<>();
		for (Room m : rooms) if (m != entrance && !leaf(m)) {
			int d = far(entrance, m);
			if (d >= 40 && d <= 170) c.add(m);
		}
		if (c.isEmpty()) throw new Failed("ぜんまいの部屋");
		return c.get(r.nextInt(c.size()));
	}

	/** 歩く道のりが範囲（MIN_TOUR〜MAX_TOUR）に入る組を選ぶ。 */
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
				Room next = rest.remove(r.nextInt(Math.min(t < 40 ? 6 : 2, rest.size())));
				len += far(here, next);
				pick.add(next);
				at = next;
			}
			if (mission == MissionType.BOSS) len += far(at, boss);
			shortest = Math.min(shortest, len);
			longest = Math.max(longest, len);
			if (len < MIN_TOUR || len > MAX_TOUR) continue;
			// 見せ場（塔・大広間・大歯車・温室）を多く通り、長めの道を好む
			double s = -len / 60.0 + r.nextDouble();
			for (Room m : pick) if (m.kind.w * m.kind.d * m.kind.h >= 75) s -= 1;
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
		for (int i = 1; i <= 6; i++) for (int y = 1; y <= 5; y++) out.add(doorSpot(m, d.socket, i, y, 0));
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
		Set<Spot> shut = new HashSet<>(bossDoor);
		List<Object[]> pick = new ArrayList<>();
		for (Room m : rooms) if (m != entrance && m.doors.size() >= 2) for (Door d : m.doors) pick.add(new Object[] {m, d});
		Collections.shuffle(pick, r);
		for (Object[] p : pick) {
			if (gates.size() >= 4) break;
			Room m = (Room) p[0];
			Door d = (Door) p[1];
			boolean once = true;
			for (Gate g : gates) once &= g.room != m.index;
			if (!once) continue;
			List<Spot> blocks = doorway(m, d);
			shut.addAll(blocks);
			int[] f = net.steps(spawn(), shut);
			boolean ok = true;
			for (Room o : rooms) for (Door e : o.doors) ok &= net.id(approach(o, e)) >= 0 && f[net.id(approach(o, e))] >= 0;
			if (ok) {
				gate(blocks, d.side);
				gates.add(new Gate(m.index, blocks));
				// 台は扉の両側
				consoles.add(new Console(ConsoleKind.GATE, jamb(m, d), d.side + 2 & 3, m.index, gates.size() - 1));
				consoles.add(hallConsole(m, d, gates.size() - 1));
			} else {
				shut.removeAll(blocks);
			}
		}
		if (gates.isEmpty()) throw new Failed("錠前格子がない");
		for (Console c : consoles) setConsole(c);
	}

	/** 扉口の横の壁ぎわ（部屋の中）。通り道の幅6はふさがない。 */
	private Spot jamb(Room m, Door d) {
		for (int i : new int[] {8, -1, 9, -2, 10, -3, 11, -4}) {
			Spot s = doorSpot(m, d.socket, i, 1, 1), front = doorSpot(m, d.socket, i, 1, 2), wall = doorSpot(m, d.socket, i, 1, 0);
			if (m.contains(s.x(), s.y(), s.z()) && grid.stand(s.x(), s.y(), s.z()) && grid.stand(front.x(), front.y(), front.z()) && at(walk, front) >= 0
				&& get(s) != Mat.WATER && get(wall).opaque() && !risky(m, s.x(), s.z())) return s;
		}
		// 柱の根もとをくり抜く
		int last = ((d.socket.side() & 1) == 0 ? m.kind.w : m.kind.d) - 1;
		return doorSpot(m, d.socket, d.socket.cell() == last ? 0 : 7, 1, 1);
	}

	/** 扉の外の通路の、横の壁ぎわ。 */
	private Console hallConsole(Room m, Door d, int gate) {
		for (int depth = -5; depth <= -4; depth++) for (int i : new int[] {6, 1}) {
			Spot s = doorSpot(m, d.socket, i, 1, depth), wall = doorSpot(m, d.socket, i == 6 ? 7 : 0, 1, depth);
			if (!get(wall).opaque() || !grid.stand(s.x(), s.y(), s.z())) continue;
			int dir = 0;
			while (Grid.DX[dir] != s.x() - wall.x() || Grid.DZ[dir] != s.z() - wall.z()) dir++;
			return new Console(ConsoleKind.GATE, s, dir, -1, gate);
		}
		return new Console(ConsoleKind.GATE, doorSpot(m, d.socket, 6, 1, -2), d.side, -1, gate);
	}

	private void setConsole(Console c) {
		grid.set(c.pos.x(), c.pos.y(), c.pos.z(), Mat.CONSOLE, c.dir, false);
		Spot up = c.pos.add(0, 1, 0), floor = c.pos.add(0, -1, 0);
		if (!get(up).passable()) put(up, Mat.AIR);
		if (!get(floor).standable()) put(floor, theme.sill);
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
			// 仕事の外の密書庫は、おまけの宝箱つき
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
				if (grid.get(x, y - 1, z).form != Mat.Form.FULL && grid.get(x, y - 1, z) != Mat.GRATE || grid.get(x, y - 1, z) == Mat.BELT) continue;
				if (grid.get(x, y, z) == Mat.WATER || y % CELL != 1 || risky(m, x, z)) continue;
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
				if (near > far && near < 28) {
					far = near;
					best = s;
				}
			}
			if (best == null) break;
			m.posts.add(best);
		}
	}

	/** 大槌の下や送り帯の上か。 */
	private static boolean risky(Room m, int x, int z) {
		for (int[] h : m.out.hazards) if (x >= h[0] && z >= h[1] && x <= h[2] && z <= h[3]) return true;
		return false;
	}

	/** 壁ぎわで、置いても道をふさがない場所。 */
	private Spot wallSpot(Room m, int[] dirOut) {
		List<int[]> c = new ArrayList<>();
		int x0 = m.cx * CELL, z0 = m.cz * CELL;
		for (int l = 0; l < m.kind.h; l++) for (int z = z0 + 1; z < z0 + m.d() * CELL - 1; z++) for (int x = x0 + 1; x < x0 + m.w() * CELL - 1; x++) {
			int y = (m.layer + l) * CELL + 1;
			Spot s = new Spot(x, y, z);
			if (at(walk, s) < 0 || get(s) == Mat.WATER || !grid.stand(x, y, z) || s.distance(m.focus) < 5 || risky(m, x, z)) continue;
			boolean far = true;
			for (Door d : m.doors) far &= s.distance(inside(m, d)) > 5.5;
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
		// 密書奪取では、密書庫の隣に必ず1つずつ置こうとする
		if (mission == MissionType.HEIST) {
			List<Room> first = new ArrayList<>();
			for (Room m : open) for (Room v : targets) if (m.links.contains(v.index) && !first.contains(m)) first.add(m);
			open.removeAll(first);
			open.addAll(0, first);
		}
		int bells = mission == MissionType.SWEEP ? 4 : 8;
		for (Room m : open) {
			if (alarms < bells) {
				if (console(ConsoleKind.ALARM, m, 0)) alarms++;
			} else if (mission != MissionType.SWEEP && moves < 2 && console(ConsoleKind.POSTS, m, m.index)) moves++;
		}
		// 大掃除の人形は次々に来るので、持ち場盤は出さない
		if (alarms < (mission == MissionType.SWEEP ? 2 : 5) || moves < 1 && mission != MissionType.SWEEP) throw new Failed("台を置けない");
		// 密書庫の入口には、仕掛けを止める台
		for (Room m : rooms) if (m.kind.vault()) {
			Door d = m.doors.get(0);
			Console c = new Console(ConsoleKind.HAZARD, jamb(m, d), d.side + 2 & 3, m.index, m.index);
			consoles.add(c);
			setConsole(c);
		}
		int[] dir = new int[1];
		// 行き止まりには必ず隠し宝箱。残りは奥まった部屋に
		List<Room> order = new ArrayList<>(rooms);
		order.sort(Comparator.comparingInt(m -> m.links.size()));
		for (Room m : order) {
			boolean end = m.links.size() == 1;
			if (m == entrance || m == boss && mission == MissionType.BOSS || m.kind.vault()) continue;
			if (!end && (chests.size() >= 10 || r.nextInt(4) > 0)) continue;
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
		return x >= 0 && z >= 0 && x < DN && z < DN && l >= lowest() * 2 && l < DL && occ[key(x / 2, z / 2, l / 2)] == 0 && !used.contains(dkey(x, z, l));
	}

	private record Mouth(Room room, int cell, int side, Spot front) {}

	/** 部屋の壁で、換気扇を付けられる所。side は部屋から外への向き。 */
	private List<Mouth> mouths(Room m, Set<Integer> used) {
		List<Mouth> out = new ArrayList<>();
		if (m == boss && mission == MissionType.BOSS || m == entrance || m.kind.sky()) return out;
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
			for (Door e : m.doors) ok &= front.distance(inside(m, e)) > 6;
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
		// 錠のかかった部屋と密書庫への抜け道を優先する
		Set<Integer> locked = new HashSet<>();
		for (Gate g : gates) locked.add(g.room);
		pairs.sort(Comparator.comparingInt(p -> -(locked.contains(p[0].index) || locked.contains(p[1].index) ? 2 : 0) - (p[0].kind.vault() || p[1].kind.vault() ? 1 : 0)));
		Map<Integer, Integer> ends = new HashMap<>();
		int want = 5 + r.nextInt(3), tries = 0;
		for (Room[] p : pairs) {
			if (ducts.size() >= want || tries > 80) break;
			if (ends.getOrDefault(p[0].index, 0) >= 2 || ends.getOrDefault(p[1].index, 0) >= 2) continue;
			tries++;
			if (dig(p[0], p[1], used)) for (Room m : p) ends.merge(m.index, 1, Integer::sum);
		}
		if (ducts.size() < 3) throw new Failed("ダクトが足りない");
	}

	private Set<Spot> closed;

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
			if (s[2] > 46) return false;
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
		if (closed == null) {
			closed = new HashSet<>(bossDoor);
			for (Gate g : gates) closed.addAll(g.blocks);
		}
		int[] f = net.steps(from.front, closed);
		int end2 = net.id(to.front), walkLength = f == null || end2 < 0 ? -1 : f[end2];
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

	/** 外寸4・内寸2の管。 */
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
			put(s, hollow ? Mat.AIR : edge ? theme.ductEdge : (x + z + l) % 4 == 0 && y == 3 ? Mat.BULB : theme.duct);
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
			for (int a = 1; a <= 2; a++) for (int b = 1; b <= 2; b++) if (a != lx || b != lz) grid.set(x + a, y1 - 1, z + b, theme.duct);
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
			if (o <= 0 || joins.get(c).contains(dkey(nx, nz, l)) || rooms.get(o - 1).kind.sky()) continue;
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
			int x0 = m.cx * CELL, z0 = m.cz * CELL, x1 = x0 + m.w() * CELL - 1, z1 = z0 + m.d() * CELL - 1, y0 = (m.layer + 1) * CELL, y1 = (m.layer + m.kind.h) * CELL - 1;
			for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++)
				if ((y == y1 || x == x0 || x == x1 || z == z0 || z == z1) && grid.get(x, y, z) == Mat.AIR) grid.set(x, y, z, Mat.BARRIER);
		}
	}

	/** 空の下の部屋は、箱の側面と上を見えない壁で囲う（扉を開ける前に呼ぶ）。 */
	private void sealSky(Room m) {
		int x0 = m.cx * CELL, z0 = m.cz * CELL, x1 = x0 + m.w() * CELL - 1, z1 = z0 + m.d() * CELL - 1, y0 = m.layer * CELL, y1 = y0 + m.kind.h * CELL - 1;
		for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++)
			if ((y == y1 || x == x0 || x == x1 || z == z0 || z == z1) && grid.get(x, y, z).passable()) grid.set(x, y, z, Mat.BARRIER);
	}

	private void outside() {
		switch (stage) {
			case MANSION -> garden();
			case FOUNDRY -> yard();
			case STATION -> clouds();
		}
		for (Room m : rooms) crown(m);
		// 屋根の縁と、宙に浮いた升の支え
		for (int l = 1; l < L; l++) for (int cz = 0; cz < N; cz++) for (int cx = 0; cx < N; cx++) {
			int o = occ[key(cx, cz, l)];
			if (o == 0 || o > 0 && rooms.get(o - 1).kind.sky()) continue;
			if (l + 1 < L && occ[key(cx, cz, l + 1)] == 0) roof(cx, cz, l);
			if (l > 1 && occ[key(cx, cz, l - 1)] == 0) support(cx, cz, l);
		}
	}

	/** 上が空いている部屋に、舞台ごとの形の屋根を載せる（屋敷=寄せ棟、鋳造所=のこぎり屋根、停車場=硝子のかまぼこ屋根）。 */
	private void crown(Room m) {
		int l = m.layer + m.kind.h;
		if (m.kind.sky() || m.kind == RoomKind.S_DOME || m.kind == RoomKind.GLASSHOUSE || l >= L) return;
		for (int x = m.cx; x < m.cx + m.w(); x++) for (int z = m.cz; z < m.cz + m.d(); z++) if (occ[key(x, z, l)] != 0) return;
		int w = m.w() * CELL, d = m.d() * CELL, x0 = m.cx * CELL, z0 = m.cz * CELL, y0 = l * CELL;
		boolean alongX = w >= d;
		int len = alongX ? w : d, wide = alongX ? d : w;
		for (int u = 2; u < len - 2; u++) {
			int last = 0;
			for (int v = 2; v < wide - 2; v++) {
				int h;
				Mat a;
				switch (stage) {
					case MANSION -> {
						h = Math.min(6, Math.min(Math.min(u, len - 1 - u), Math.min(v, wide - 1 - v)) - 1);
						a = h == 6 ? Mat.GILT : Mat.DEEPTILE;
					}
					case FOUNDRY -> {
						int k = (u - 2) % 8;
						h = 5 - k * 5 / 8;
						a = k == 0 ? Mat.AMBER : Mat.RUST;
						if (v == 2 || v == wide - 3) {
							// 妻は下まで塞ぐ
							for (int y = 0; y < h; y++) crownSet(alongX, x0, z0, u, y0 + y, v, Mat.SOOT);
						} else if (k == 0) for (int y = 0; y < h; y++) crownSet(alongX, x0, z0, u, y0 + y, v, v % 4 == 0 ? Mat.GIRDER : Mat.AMBER);
					}
					default -> {
						double q = Math.abs(v + 0.5 - wide / 2.0) / (wide / 2.0 - 2);
						h = (int) Math.round(6 * Math.sqrt(Math.max(0, 1 - q * q)));
						a = u % 4 == 2 || Math.abs(v * 2 + 1 - wide) <= 1 ? Mat.PAINT : Mat.GLASS;
						// 段差の間も塞ぐ
						for (int y = Math.min(h, last); y < Math.max(h, last); y++) crownSet(alongX, x0, z0, u, y0 + y, h > last ? v : v - 1, a);
						last = h;
					}
				}
				crownSet(alongX, x0, z0, u, y0 + h, v, a);
			}
		}
	}

	private void crownSet(boolean alongX, int x0, int z0, int u, int y, int v, Mat m) {
		int x = x0 + (alongX ? u : v), z = z0 + (alongX ? v : u);
		if (grid.get(x, y, z) == Mat.AIR) grid.set(x, y, z, m);
	}

	private void support(int cx, int cz, int l) {
		int x0 = cx * CELL, z0 = cz * CELL, y0 = l * CELL;
		boolean long_ = stage != Stage.STATION || (cx * 3 + cz * 5) % 4 == 0;
		if (stage == Stage.STATION) {
			// 逆さの段々の底。雲から浮いて見える
			for (int k = 1; k <= 3; k++) for (int x = x0 + k; x < x0 + CELL - k; x++) for (int z = z0 + k; z < z0 + CELL - k; z++)
				if (grid.get(x, y0 - k, z) == Mat.AIR) grid.set(x, y0 - k, z, k == 2 ? Mat.BRASS : Mat.PAINT);
			if (!long_ && grid.get(x0 + 3, y0 - 4, z0 + 3) == Mat.AIR) grid.set(x0 + 3, y0 - 4, z0 + 3, Mat.HANG_LANTERN);
		}
		if (!long_) return;
		int from = stage == Stage.STATION ? y0 - 4 : y0 - 1, to = stage == Stage.STATION ? CLOUD_Y : GROUND;
		for (int y = from; y > to; y--) {
			if (grid.get(x0 + 3, y, z0 + 3) != Mat.AIR) break;
			for (int i = 3; i <= 4; i++) for (int k = 3; k <= 4; k++) if (grid.get(x0 + i, y, z0 + k) == Mat.AIR) grid.set(x0 + i, y, z0 + k, theme.prop);
		}
	}

	/** 鋳造所のまわり：灰の庭に煙突・石炭の山・こぼれた火。 */
	private void yard() {
		for (int cz = 0; cz < N; cz++) for (int cx = 0; cx < N; cx++) {
			if (occ[key(cx, cz, 1)] != 0) continue;
			int x0 = cx * CELL, z0 = cz * CELL;
			for (int x = x0; x < x0 + CELL; x++) for (int z = z0; z < z0 + CELL; z++) if (grid.get(x, GROUND, z) == Mat.AIR) {
				int h = Math.floorMod(x * 73 + z * 151 + x * z % 7, 19);
				grid.set(x, GROUND, z, h == 0 ? Mat.COAL : h < 5 ? Mat.TUFF : h == 5 && (x * 5 + z * 3) % 7 == 0 ? Mat.SHROOM : Mat.CINDER);
			}
			boolean tall = true;
			for (int l = 2; l < L; l++) tall &= occ[key(cx, cz, l)] == 0;
			int kind = r.nextInt(7), x = x0 + 3, z = z0 + 3;
			if (kind == 0 && tall && clearColumn(x, z, 20)) {
				int h = 22 + r.nextInt(24);
				for (int y = 1; y <= h && GROUND + y <= Grid.MAX_Y; y++) for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
					boolean wide = y < 6 || y > h - 2;
					int q = Math.max(Math.abs(i), Math.abs(k)), a = Math.abs(i) + Math.abs(k);
					if (q > (wide ? 2 : 1) || a > (wide ? 3 : 2) || a < (wide ? 2 : 1)) continue;
					if (grid.get(x + i, GROUND + y, z + k) == Mat.AIR) grid.set(x + i, GROUND + y, z + k, y % 7 == 0 ? Mat.RUST : y > h - 2 ? Mat.SOOT : Mat.MUD);
				}
				grid.set(x, GROUND + Math.min(h - 1, Grid.MAX_Y - GROUND - 1), z, Mat.SHROOM);
			} else if (kind <= 3 && clearColumn(x, z, 5)) {
				for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) for (int y = 1; y <= 3 - Math.max(Math.abs(i), Math.abs(k)); y++) if (grid.get(x + i, GROUND + y, z + k) == Mat.AIR) grid.set(x + i, GROUND + y, z + k, kind == 2 ? Mat.COAL : r.nextInt(5) == 0 ? Mat.SHROOM : Mat.TUFF);
			} else if (kind == 4 && clearColumn(x, z, 5)) {
				for (int y = 1; y <= 4; y++) grid.set(x, GROUND + y, z, Mat.IRONBARS);
				grid.set(x, GROUND + 5, z, Mat.BULB);
			}
		}
	}

	/** 停車場のまわり：一面の雲と、ところどころの盛り上がり。 */
	private void clouds() {
		double a = r.nextDouble() * 6, c = r.nextDouble() * 6;
		for (int z = 0; z < Grid.SIZE; z++) for (int x = 0; x < Grid.SIZE; x++) {
			int o = occ[key(x / CELL, z / CELL, 1)];
			if (o != 0) continue;
			double h = Math.sin(x * 0.11 + a) + Math.sin(z * 0.13 + c) + Math.sin((x + z) * 0.071 + a * 2) + 0.7 * Math.sin((x - z) * 0.19 + c);
			int top = h > 2.4 ? 3 : h > 1.7 ? 2 : h > 0.9 ? 1 : 0;
			for (int y = top == 0 ? 0 : top - 1; y <= top; y++) if (grid.get(x, CLOUD_Y + y, z) == Mat.AIR) grid.set(x, CLOUD_Y + y, z, Mat.CLOUD);
			if (grid.get(x, CLOUD_Y, z) == Mat.AIR) grid.set(x, CLOUD_Y, z, Mat.CLOUD);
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
	}

	private boolean clearColumn(int x, int z, int h) {
		for (int y = 1; y <= h; y++) if (grid.get(x, GROUND + y, z) != Mat.AIR) return false;
		return occ[key(x / CELL, z / CELL, 2)] == 0;
	}

	private void roof(int cx, int cz, int l) {
		int y = (l + 1) * CELL, o = occ[key(cx, cz, l)];
		if (o > 0 && rooms.get(o - 1).kind.sky()) return;
		for (int d = 0; d < 4; d++) {
			int nx = cx + Grid.DX[d], nz = cz + Grid.DZ[d];
			boolean same = nx >= 0 && nz >= 0 && nx < N && nz < N && (occ[key(nx, nz, l)] == o || o < 0 && occ[key(nx, nz, l)] < 0);
			if (same) continue;
			Brush b = new Brush(grid, cx * CELL, y, cz * CELL, CELL, CELL, CELL, d, false, r);
			for (int i = 0; i < CELL; i++) {
				// 丸屋根の角など、下に何もない所には軒を付けない
				if (b.get(i, -1, 0) == Mat.AIR) continue;
				if (b.get(i, 0, 0) == Mat.AIR) b.s(i, 0, 0, theme.eave, 2);
				if (b.get(i, 0, 1) == Mat.AIR) b.s(i, 0, 1, theme.roof);
				if (o > 0 && b.get(i, 1, 1) == Mat.AIR) b.s(i, 1, 1, theme.eave, 2);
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

	// ===== 壊せる箱と、大掃除の出どころ =====

	/** (x,y,z) に物を置いても、まわりの床どうしのつながりが切れないか。段差のそばは避ける。 */
	private boolean harmless(int x, int y, int z) {
		boolean[] open = new boolean[8];
		for (int d = 0; d < 4; d++) {
			int nx = x + Grid.DX[d], nz = z + Grid.DZ[d], e = d + 1 & 3;
			open[d * 2] = grid.stand(nx, y, nz);
			if (!open[d * 2] && (grid.stand(nx, y + 1, nz) || grid.stand(nx, y - 1, nz))) return false;
			open[d * 2 + 1] = grid.stand(nx + Grid.DX[e], y, nz + Grid.DZ[e]);
		}
		int sides = 0, links = 0;
		for (int d = 0; d < 4; d++) {
			if (open[d * 2]) sides++;
			if (open[d * 2] && open[d * 2 + 1] && open[(d * 2 + 2) & 7]) links++;
		}
		return sides > 0 && (sides - links <= 1);
	}

	/** 部屋の広さに合わせて 90〜120 個。壁や棚に寄せ、ときどき2〜3個かたまる。 */
	private void placeCrates() {
		List<Room> open = new ArrayList<>();
		int area = 0;
		for (Room m : rooms) if (!m.kind.vault() && !(m == boss && mission == MissionType.BOSS)) {
			open.add(m);
			area += m.kind.w * m.kind.d;
		}
		int want = 98 + r.nextInt(20);
		Walk.flood(grid, spawn(), false, walk);
		Map<Room, List<int[]>> all = new LinkedHashMap<>();
		for (Room m : open) all.put(m, crateSpots(m));
		for (int round = 0; round < 6 && crates.size() < want; round++) for (Room m : open) {
			int n = round == 0 ? Math.max(1, Math.round((float) want * m.kind.w * m.kind.d / area)) : 1;
			for (int i = 0; i < n && crates.size() < want; ) {
				int put = crateGroup(m, all.get(m), Math.min(want - crates.size(), 1 + r.nextInt(3)));
				if (put == 0) break;
				i += put;
			}
		}
		if (crates.size() < 90) throw new Failed("箱が足りない");
	}

	/** {x, y, z, 壁の向き}。 */
	private List<int[]> crateSpots(Room m) {
		List<int[]> out = new ArrayList<>();
		int x0 = m.cx * CELL, z0 = m.cz * CELL;
		for (int y = m.layer * CELL + 1; y < (m.layer + m.kind.h) * CELL - 2; y++) for (int z = z0 + 1; z < z0 + m.d() * CELL - 1; z++) for (int x = x0 + 1; x < x0 + m.w() * CELL - 1; x++) {
			if (grid.get(x, y, z) != Mat.AIR || !grid.stand(x, y, z) || at(walk, new Spot(x, y, z)) < 0 || risky(m, x, z)) continue;
			Mat floor = grid.get(x, y - 1, z);
			if (floor.form == Mat.Form.STAIR || floor == Mat.BELT || floor == Mat.EXIT) continue;
			for (int d = 0; d < 4; d++) {
				if (!grid.get(x + Grid.DX[d], y, z + Grid.DZ[d]).opaque() || !grid.get(x + Grid.DX[d], y + 1, z + Grid.DZ[d]).opaque()) continue;
				// 前に2マスの通り道が残る
				if (!grid.stand(x - Grid.DX[d], y, z - Grid.DZ[d]) || !grid.stand(x - 2 * Grid.DX[d], y, z - 2 * Grid.DZ[d])) continue;
				Spot s = new Spot(x, y, z);
				boolean ok = s.distance(m.focus) > 4.5 && !(m == entrance && Math.hypot(x + 0.5 - exit()[0], z + 0.5 - exit()[2]) < 5) && s.distance(spawn()) > 3;
				for (Door e : m.doors) ok &= s.distance(inside(m, e)) > 5;
				for (Duct e : ducts) ok &= s.distance(e.a.front) > 3 && s.distance(e.b.front) > 3;
				for (Console c : consoles) ok &= s.distance(c.pos) > 2;
				for (Spot c : chests) ok &= s.distance(c) > 2;
				for (Spot p : m.posts) ok &= s.distance(p) > 1.5;
				if (ok) out.add(new int[] {x, y, z, d});
				break;
			}
		}
		return out;
	}

	private int crateGroup(Room m, List<int[]> spots, int size) {
		if (spots.isEmpty()) return 0;
		// ほかの箱から離れた所を選ぶ
		int[] first = null;
		double far = -1;
		for (int t = 0; t < 12; t++) {
			int[] c = spots.get(r.nextInt(spots.size()));
			double near = 60;
			for (Spot o : crates) near = Math.min(near, o.distance(new Spot(c[0], c[1], c[2])));
			if (near > far && grid.get(c[0], c[1], c[2]) == Mat.AIR && harmless(c[0], c[1], c[2])) {
				far = near;
				first = c;
			}
		}
		if (first == null || far < 1.5) return 0;
		int put = 0;
		for (int[] c : spots) {
			if (put >= size) break;
			if (Math.abs(c[0] - first[0]) + Math.abs(c[2] - first[2]) > 2 || c[1] != first[1] || c[3] != first[3]) continue;
			if (grid.get(c[0], c[1], c[2]) != Mat.AIR || !harmless(c[0], c[1], c[2])) continue;
			int k = r.nextInt(10);
			boolean tall = grid.get(c[0], c[1] + 1, c[2]) == Mat.AIR && k < (stage == Stage.STATION ? 4 : 2);
			if (tall) {
				grid.set(c[0], c[1], c[2], Mat.LOOT_LOCKER, c[3] + 2 & 3, false);
				grid.set(c[0], c[1] + 1, c[2], Mat.LOCKER_TOP, c[3] + 2 & 3, false);
			} else {
				grid.set(c[0], c[1], c[2], k < (stage == Stage.FOUNDRY ? 8 : 6) ? Mat.LOOT_BARREL : Mat.LOOT_CRATE, c[3] + 2 & 3, false);
			}
			crates.add(new Spot(c[0], c[1], c[2]));
			put++;
		}
		return put;
	}

	/** 部屋の広さに合わせて、互いに離れた床を選ぶ。玄関・密書庫・閉まった親方の間は使わない。 */
	private void pickSweepPosts() {
		for (Room m : rooms) {
			if (m == entrance || m.kind.vault() || m == boss && mission == MissionType.BOSS) continue;
			List<Spot> all = new ArrayList<>();
			int x0 = m.cx * CELL, z0 = m.cz * CELL;
			for (int y = m.layer * CELL + 1; y < (m.layer + m.kind.h) * CELL - 1; y += CELL) for (int z = z0 + 2; z < z0 + m.d() * CELL - 2; z++) for (int x = x0 + 2; x < x0 + m.w() * CELL - 2; x++) {
				Mat floor = grid.get(x, y - 1, z);
				if (at(walk, new Spot(x, y, z)) < 0 || floor.form != Mat.Form.FULL && floor != Mat.GRATE || floor == Mat.BELT || grid.get(x, y, z) == Mat.WATER || risky(m, x, z)) continue;
				boolean ok = grid.stand(x, y, z);
				for (int d = 0; d < 4 && ok; d++) ok = grid.stand(x + Grid.DX[d], y, z + Grid.DZ[d]);
				if (ok) all.add(new Spot(x, y, z));
			}
			if (all.isEmpty()) continue;
			List<Spot> pick = new ArrayList<>(List.of(all.get(r.nextInt(all.size()))));
			int n = 2 + m.kind.w * m.kind.d / 4;
			while (pick.size() < n) {
				Spot best = null;
				double far = 4;
				for (Spot s : all) {
					double near = 1e9;
					for (Spot p : pick) near = Math.min(near, s.distance(p));
					if (near > far) {
						far = near;
						best = s;
					}
				}
				if (best == null) break;
				pick.add(best);
			}
			sweepPosts.addAll(pick);
		}
		if (sweepPosts.size() < 60) throw new Failed("出どころが足りない");
	}

	/** 歩ける床の明るさを 9 以上にする（わざと暗くした所を除く）。 */
	private void lights() {
		byte[] light = Walk.light(grid, pool.light);
		boolean[] dark = new boolean[Grid.SIZE * Grid.SIZE];
		for (Room m : rooms) for (int[] s : m.out.shadows) for (int x = s[0]; x <= s[2]; x++) for (int z = s[1]; z <= s[3]; z++) dark[z * Grid.SIZE + x] = true;
		int[] reach = Walk.flood(grid, spawn(), true, pool.spare);
		int area = Grid.SIZE * Grid.SIZE;
		for (int i = 0; i < reach.length; i++) {
			if (reach[i] < 0 || light[i] >= 9 || dark[i % area]) continue;
			int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / area + Grid.MIN_Y;
			int up = 2;
			while (up >= 0 && grid.get(x, y + up, z) != Mat.AIR && grid.get(x, y + up, z) != Mat.DRAFT) up--;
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
	private boolean touch(Spot s) {
		if (at(walk, s) >= 0) return true;
		for (int d = 0; d < 4; d++) if (at(walk, s.add(Grid.DX[d], 0, Grid.DZ[d])) >= 0) return true;
		return false;
	}

	/** 歩く道で近い順の部屋（自分を除く。玄関・鍵のかかった親方の間・密書庫も除く）。 */
	List<Room> nearRooms(Room from) {
		List<Room> out = new ArrayList<>();
		for (Room m : rooms) if (m != from && m != entrance && m != boss && !m.kind.vault()) out.add(m);
		out.sort(Comparator.comparingDouble(m -> gap(from, m)));
		return out;
	}

	/** from から扉をたどって各部屋へ行く道のりの目安（升。部屋の真ん中どうしを結ぶ）。つながらなければ無限大。 */
	double[] roads(int from) {
		double[] out = new double[rooms.size()];
		java.util.Arrays.fill(out, Double.POSITIVE_INFINITY);
		out[from] = 0;
		boolean[] done = new boolean[out.length];
		while (true) {
			int at = -1;
			for (int i = 0; i < out.length; i++) if (!done[i] && out[i] < Double.POSITIVE_INFINITY && (at < 0 || out[i] < out[at])) at = i;
			if (at < 0) return out;
			done[at] = true;
			Room a = rooms.get(at);
			for (int next : a.links) {
				Room b = rooms.get(next);
				double far = Math.abs(a.cx + a.w() / 2.0 - b.cx - b.w() / 2.0) + Math.abs(a.cz + a.d() / 2.0 - b.cz - b.d() / 2.0);
				out[next] = Math.min(out[next], out[at] + far);
			}
		}
	}

	/** 部屋の扉の内側の足元。 */
	List<Spot> entries(Room m) {
		List<Spot> out = new ArrayList<>();
		for (Door d : m.doors) {
			Spot s = inside(m, d);
			if (reached.get(Grid.index(s.x(), s.y(), s.z()))) out.add(s);
		}
		return out;
	}

	Room roomAt(double x, double y, double z) {
		for (Room m : rooms) if (m.contains(x, y, z)) return m;
		return null;
	}
}
