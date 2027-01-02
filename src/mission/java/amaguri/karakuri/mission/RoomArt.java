package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 部屋の造りの共通部品（MC非依存）。屋敷と密書庫は ManorArt、鋳造所は FoundryArt、停車場は StationArt。 */
abstract class RoomArt {
	/** 部屋を塗った結果、設計図へ渡す物。 */
	static final class Out {
		/** 目標を置く場所（足元）。 */
		Spot focus;
		final List<Gadget> gadgets = new ArrayList<>();
		/** わざと暗くする範囲 {x0,z0,x1,z1}（屋敷の座標）。 */
		final List<int[]> shadows = new ArrayList<>();
		/** 大槌の下や帯の上（人形や箱を置かない）。 */
		final List<int[]> hazards = new ArrayList<>();
	}

	final Brush b;
	final Random r;
	final int room;
	final Out out = new Out();
	final Stage stage;
	final int X, Z, T;

	RoomArt(Brush b, int room, Stage stage) {
		this.b = b;
		this.stage = stage;
		this.r = b.r;
		this.room = room;
		X = b.W - 1;
		Z = b.D - 1;
		T = b.H - 1;
	}

	static Out paint(RoomKind kind, Brush b, int room, Stage stage) {
		RoomArt a = switch (kind.wing) {
			case FORGE -> new FoundryArt(b, room);
			case RAIL -> new StationArt(b, room);
			default -> new ManorArt(b, room, stage);
		};
		a.draw(kind);
		return a.out;
	}

	void draw(RoomKind kind) {
		throw new IllegalStateException("造りがない " + kind);
	}

	// ===== 共通の部品 =====

	void focus(int x, int y, int z) {
		out.focus = b.spot(x, y, z);
	}

	void shadow(int x0, int z0, int x1, int z1) {
		Spot p = b.spot(x0, 0, z0), q = b.spot(x1, 0, z1);
		out.shadows.add(new int[] {Math.min(p.x(), q.x()), Math.min(p.z(), q.z()), Math.max(p.x(), q.x()), Math.max(p.z(), q.z())});
	}

	/** 人形の持ち場や箱を置かない範囲（部屋の座標）。 */
	void hazard(int x0, int z0, int x1, int z1) {
		Spot p = b.spot(x0, 0, z0), q = b.spot(x1, 0, z1);
		out.hazards.add(new int[] {Math.min(p.x(), q.x()), Math.min(p.z(), q.z()), Math.max(p.x(), q.x()), Math.max(p.z(), q.z())});
	}

	/** axis: 0=x 1=y 2=z（部屋の座標）。 */
	int axis(int a) {
		return a == 1 ? 1 : (b.rot & 1) == 0 ? a : 2 - a;
	}

	void gadget(Kind k, double x, double y, double z, int axis, double size, double speed, double reach, int moveAxis, int phase) {
		double[] p = b.map(x, z);
		// 反転・回転で進む向きが逆になる分は符号で持つ
		double sign = 1;
		if (moveAxis != 1) {
			double[] q = b.map(x + (moveAxis == 0 ? 1 : 0), z + (moveAxis == 2 ? 1 : 0));
			sign = Math.signum(q[0] - p[0] + q[1] - p[1]);
		}
		out.gadgets.add(new Gadget(k, room, p[0], b.oy + y, p[1], axis(axis), size, speed, reach * sign, axis(moveAxis), phase));
	}

	void gear(double x, double y, double z, int axis, double size, double speed) {
		gadget(Kind.GEAR, x, y, z, axis, size, speed, 0, 1, 0);
	}

	/** 床・壁・天井。壁は腰板・壁紙・上の帯の3段。 */
	void shell(Mat floor, Mat dado, Mat paper, Mat trim, Mat ceil) {
		b.f(0, 0, 0, X, 0, Z, floor);
		b.f(0, T, 0, X, T, Z, ceil);
		for (int y = 1; y < T; y++) {
			Mat m = y <= 2 ? dado : y == 3 || y == T - 1 || y % 8 == 0 ? trim : paper;
			b.ring(0, 0, X, Z, y, m);
		}
	}

	/** 壁から張り出す柱（升目の境に2本ずつ。扉口 1..6 と角には置かない）と天井際の飾り。 */
	void pilasters(Mat m, Mat foot, Mat corniceTop) {
		for (int x = 7; x < X; x += 8) for (int px = x; px <= x + 1; px++) if (px < X - 1) for (int z : new int[] {1, Z - 1}) post(px, z, m, foot);
		for (int z = 7; z < Z; z += 8) for (int pz = z; pz <= z + 1; pz++) if (pz < Z - 1) for (int x : new int[] {1, X - 1}) post(x, pz, m, foot);
		if (corniceTop != null) b.ring(1, 1, X - 1, Z - 1, T - 1, corniceTop);
	}

	void post(int x, int z, Mat m, Mat foot) {
		b.f(x, 1, z, x, T - 1, z, m);
		b.s(x, 1, z, foot);
	}

	/** 格天井。 */
	void coffer(Mat beam, int step) {
		for (int x = step; x < X; x += step) b.f(x, T - 1, 1, x, T - 1, Z - 1, beam, 0);
		for (int z = step; z < Z; z += step) b.f(1, T - 1, z, X - 1, T - 1, z, beam, 1);
	}

	/** かまぼこ形の天井（x 方向に曲がる）。 */
	void vault(Mat m) {
		int half = b.W / 2;
		int rise = Math.min(Math.max(4, b.H / 3), b.H - 5);
		for (int x = 1; x < X; x++) {
			double u = Math.abs(x + 0.5 - half) / half;
			int drop = (int) Math.round(rise * (1 - Math.sqrt(Math.max(0, 1 - u * u))));
			if (drop > 0) b.f(x, T - drop, 1, x, T - 1, Z - 1, m);
		}
	}

	/** ピクチャーレール風の額。壁の内側 (x,z) に張る。 */
	void frame(int x, int y, int z, int d) {
		Mat[] art = {PICTURE_SKY, PICTURE_RED, PICTURE_GOLD, PICTURE_GREEN};
		Mat a = art[r.nextInt(4)];
		boolean along = d == 0 || d == 2;
		for (int i = -1; i <= 2; i++) for (int h = -1; h <= 2; h++) {
			boolean edge = i == -1 || i == 2 || h == -1 || h == 2;
			b.s(x + (along ? i : 0), y + h, z + (along ? 0 : i), edge ? GILT : a, r.nextInt(4));
		}
	}

	void plant(int x, int z, int y) {
		b.s(x, y, z, SOIL);
		b.s(x, y + 1, z, LEAF);
		if (r.nextBoolean()) b.s(x, y + 2, z, BLOSSOM);
	}

	void crates(int x, int z, int y, int n) {
		b.f(x, y, z, x + n - 1, y, z + n - 1, BARREL);
		b.s(x + r.nextInt(n), y + 1, z + r.nextInt(n), BARREL);
		if (n > 2) b.f(x, y + 1, z, x + 1, y + 1, z + 1, r.nextBoolean() ? HAY : BARREL);
	}

	/** 手すり（床の上、1段）。 */
	void rail(int x0, int z0, int x1, int z1, int y, Mat m) {
		b.f(x0, y, z0, x1, y, z1, m);
	}

	/** 幅5前後の道と厚み1の壁の迷路（真四角の部屋）。東西の端の道は北から南までまっすぐ抜け、まん中は 12×12 の広場。 */
	void maze(Mat wall, Mat post, int height, Mat lintel) {
		int n = (b.W - 2) / 6;
		boolean[][] east = new boolean[n][n], south = new boolean[n][n], seen = new boolean[n][n];
		java.util.ArrayDeque<int[]> stack = new java.util.ArrayDeque<>();
		stack.push(new int[] {0, 0});
		seen[0][0] = true;
		while (!stack.isEmpty()) {
			int[] c = stack.peek();
			List<Integer> to = new ArrayList<>();
			for (int d = 0; d < 4; d++) {
				int x = c[0] + Grid.DX[d], z = c[1] + Grid.DZ[d];
				if (x >= 0 && z >= 0 && x < n && z < n && !seen[x][z]) to.add(d);
			}
			if (to.isEmpty()) {
				stack.pop();
				continue;
			}
			int d = to.get(r.nextInt(to.size())), x = c[0] + Grid.DX[d], z = c[1] + Grid.DZ[d];
			if (d == 1) east[c[0]][c[1]] = true;
			if (d == 3) east[x][z] = true;
			if (d == 2) south[c[0]][c[1]] = true;
			if (d == 0) south[x][z] = true;
			seen[x][z] = true;
			stack.push(new int[] {x, z});
		}
		// 壁の位置。扉口（升の 1..6）にかからないよう、端の道だけ幅6
		int[] cut = new int[n + 1];
		for (int i = 1; i < n; i++) cut[i] = 7 + Math.round((i - 1) * (b.W - 15f) / (n - 2));
		cut[n] = X;
		for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
			int x0 = cut[i] + 1, x1 = cut[i + 1] - 1, z0 = cut[k] + 1, z1 = cut[k + 1] - 1;
			if (i < n - 1 && !east[i][k] && r.nextInt(10) > 1) side(x1 + 1, z0, x1 + 1, z1, wall, height, lintel);
			if (i > 0 && i < n - 1 && k < n - 1 && !south[i][k] && r.nextInt(10) > 1) side(x0, z1 + 1, x1, z1 + 1, wall, height, lintel);
			if (i < n - 1 && k < n - 1) b.f(x1 + 1, 1, z1 + 1, x1 + 1, height, z1 + 1, post);
		}
		int c = b.W / 2;
		b.f(c - 6, 1, c - 6, c + 5, height, c + 5, AIR);
	}

	private void side(int x0, int z0, int x1, int z1, Mat wall, int height, Mat lintel) {
		b.f(x0, 1, z0, x1, height, z1, wall);
		if (r.nextInt(3) > 0) return;
		// まん中の3マスだけ、滑り込みでくぐれる穴
		int ex = x1 > x0 ? 1 : 0, ez = z1 > z0 ? 1 : 0;
		b.f(x0 + ex, 1, z0 + ez, x1 - ex, 1, z1 - ez, AIR);
		b.f(x0 + ex, 2, z0 + ez, x1 - ex, 2, z1 - ez, lintel);
	}

	/** 壁ぞいの4辺の張り出し（幅4）と手すり。 */
	void ledges(int y, Mat floor, Mat rail, Mat edge) {
		for (int[] e : new int[][] {{1, 1, X - 1, 4}, {1, Z - 4, X - 1, Z - 1}, {1, 1, 4, Z - 1}, {X - 4, 1, X - 1, Z - 1}}) b.f(e[0], y, e[1], e[2], y, e[3], floor);
		b.ring(4, 4, X - 4, Z - 4, y - 1, edge);
		b.ring(4, 4, X - 4, Z - 4, y + 1, rail);
	}

	/** 張り出しの内側を1階ぶん登る階段（幅2）。西側は南へ z から、東側は北へ z から登る。y は登り口の床。 */
	void climb(boolean west, int z, int y, Mat stair, Mat floor, Mat rail) {
		int x0 = west ? 5 : X - 6, x1 = x0 + 1, s = west ? 1 : -1, ledge = west ? 4 : X - 4, open = west ? 7 : X - 7, end = z + 8 * s;
		if (y > 0) {
			b.f(x0, y, z - 2 * s, x1, y, z - s, floor);
			b.f(open, y + 1, z - 3 * s, open, y + 1, z - s, rail);
			b.f(x0, y + 1, z - 3 * s, x1, y + 1, z - 3 * s, rail);
			b.f(ledge, y + 1, z - 2 * s, ledge, y + 1, z - s, AIR);
		}
		b.flight(x0, z, west ? 2 : 0, 2, y + 1, 8, stair, null);
		b.f(x0, y + 8, end, x1, y + 8, end + s, floor);
		b.f(ledge, y + 9, end, ledge, y + 9, end + s, AIR);
		b.f(open, y + 9, end, open, y + 9, end + 2 * s, rail);
		b.f(x0, y + 9, end + 2 * s, x1, y + 9, end + 2 * s, rail);
	}

	void lampPost(int x, int z, int y, int h, Mat m) {
		b.f(x, y, z, x, y + h - 1, z, m);
		b.s(x, y + h, z, LANTERN);
	}

	void tree(int x, int z, int y, int h, int radius, Mat leaf) {
		for (int i = 0; i < h; i++) b.s(x, y + i, z, TRUNK);
		for (int d = 0; d < 4; d++) b.s(x + Grid.DX[d], y, z + Grid.DZ[d], TRUNK);
		for (int dy = -1; dy <= radius; dy++) for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
			double q = dx * dx + dz * dz + dy * dy * 1.7;
			if (q > radius * radius + 0.8 || q > radius * radius - 1 && r.nextInt(3) == 0) continue;
			int px = x + dx, py = y + h + dy, pz = z + dz;
			if (px > 0 && pz > 0 && px < X && pz < Z && py < T && b.get(px, py, pz) == AIR) b.s(px, py, pz, r.nextInt(6) == 0 ? BLOSSOM : leaf);
		}
	}

	/** 見上げるほどの花。 */
	void giantFlower(int x, int z, int y, int h, Mat petal) {
		for (int i = 0; i < h; i++) b.s(x, y + i, z, GREEN);
		int t = y + h;
		b.s(x, t, z, SHROOM);
		for (int d = 0; d < 4; d++) {
			int dx = Grid.DX[d], dz = Grid.DZ[d], ex = Grid.DX[d + 1 & 3], ez = Grid.DZ[d + 1 & 3];
			b.s(x + dx, t, z + dz, petal);
			b.s(x + dx * 2, t + 1, z + dz * 2, petal);
			b.s(x + dx * 3, t + 1, z + dz * 3, petal);
			b.s(x + dx * 2 + ex, t + 1, z + dz * 2 + ez, petal);
			b.s(x + dx + ex, t, z + dz + ez, petal);
			b.s(x + dx, y + h / 2, z + dz, LEAF);
			b.s(x + dx * 2, y + h / 2, z + dz * 2, LEAF);
		}
	}

	/** 壁ぎわの配管。 */
	void pipeX(int z, int y, int x0, int x1, Mat m) {
		b.f(x0, y, z, x1, y, z, m);
		for (int x = x0 + 2; x < x1; x += 5) b.s(x, y, z, CHISEL);
	}

	/** 絨毯（床の上に置く。物があれば避ける）。 */
	void rug(int x0, int z0, int x1, int z1, Mat m, Mat edge) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			if (b.get(x, 1, z) != AIR || !b.get(x, 0, z).standable()) continue;
			b.s(x, 1, z, edge != null && (x == x0 || x == x1 || z == z0 || z == z1) ? edge : m);
		}
	}

	void pedestalSteps(int x, int z, int radius, int y, Mat step, Mat top) {
		b.ring(x - radius, z - radius, x + radius, z + radius, y, step);
		b.f(x - radius + 1, y, z - radius + 1, x + radius - 1, y, z + radius - 1, top);
	}

	void column(int x, int z) {
		b.f(x, 1, z, x, 7, z, PILLAR_PALE);
		b.s(x, 1, z, GILT);
		b.s(x, 7, z, GILT);
		b.f(x, 9, z, x, 15, z, PILLAR_PALE);
		b.s(x, 10, z, GILT);
	}

	Mat rampStair = ST_DARK, rampEdge = TOP_DARK, rampRail = FENCE, rampFloor = PARQUET;

	/**
	 * 塔の壁を回る道（幅4＋手すり）。1周で16上がる：西の坂 z=6..13 で8、西の廊下、南の坂 x=6..13 で8、南・東・北の回廊。
	 * 16ごとの回廊が上の扉の前を通る。最後の周は西へも回廊を延ばす。床の広さは部屋に合わせる（40×40 が基準）。
	 */
	void spiral(int turns, Mat stair, Mat floor, Mat rail, Mat edge, Mat lamp) {
		rampStair = stair;
		rampEdge = edge;
		rampRail = rail;
		rampFloor = floor;
		for (int turn = 0; turn < turns; turn++) {
			int base = turn * 16, mid = base + 8, top = base + 16;
			landing(1, 14, 5, Z - 1, mid);
			b.f(5, mid, 14, 5, mid, Z - 5, edge);
			b.f(5, mid + 1, 14, 5, mid + 1, Z - 5, rail);
			landing(14, Z - 5, X - 1, Z - 1, top);
			landing(X - 5, 1, X - 1, Z - 1, top);
			landing(1, 1, X - 1, 5, top);
			b.f(14, top + 1, Z - 5, X - 5, top + 1, Z - 5, rail);
			b.f(X - 5, top + 1, 5, X - 5, top + 1, Z - 5, rail);
			b.f(5, top + 1, 5, X - 5, top + 1, 5, rail);
			ramp(1, 6, 2, base + 1, 8);
			ramp(6, Z - 4, 1, base + 9, 8);
			if (turn == turns - 1) {
				int end = b.D / 2 + 3;
				landing(1, 6, 5, end, top);
				b.f(5, top + 1, 6, 5, top + 1, end, rail);
				b.f(1, top + 1, end, 5, top + 1, end, rail);
			}
			for (int[] c : new int[][] {{5, 5}, {X - 5, 5}, {X - 5, Z - 5}}) b.s(c[0], top + 1, c[1], lamp);
			b.s(5, mid + 1, Z - 5, lamp);
		}
	}

	/** 塔の壁ぞいの坂（幅4と、内側の手すり1）。 */
	void ramp(int x, int z, int d, int y0, int n) {
		b.flight(x, z, d, 4, y0, n, rampStair, null);
		boolean alongZ = d == 0 || d == 2;
		for (int i = 0; i < n; i++) {
			int px = alongZ ? x + 4 : x + i, pz = alongZ ? z + i : z - 1;
			b.s(px, y0 + i, pz, rampEdge);
			b.s(px, y0 + i + 1, pz, rampRail);
		}
	}

	void landing(int x0, int z0, int x1, int z1, int y) {
		b.f(x0, y, z0, x1, y, z1, rampFloor);
		b.f(x0, y + 1, z0, x1, y + 3, z1, AIR);
	}

	// ===== 親方の間の共通部品（64×64×32。まん中は (32,30) の広い円） =====

	/** 床の輪。r0〜r1 の間だけを塗る。 */
	void hoop(double cx, double cz, double r0, double r1, int y, Mat m) {
		for (int z = (int) (cz - r1) - 1; z <= cz + r1 + 1; z++) for (int x = (int) (cx - r1) - 1; x <= cx + r1 + 1; x++) {
			double q = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
			if (q >= r0 && q < r1) b.s(x, y, z, m);
		}
	}

	/** 東西に同じ物を1つずつ。 */
	void two(int x0, int y0, int z0, int x1, int y1, int z1, Mat m) {
		b.f(x0, y0, z0, x1, y1, z1, m);
		b.f(X - x1, y0, z0, X - x0, y1, z1, m);
	}

	/** 太い柱（n×n）と、途中の棚。棚は1マス張り出して乗れる。 */
	void bigPillar(int x, int z, int n, int top, int shelf, Mat body, Mat band, Mat step) {
		int e = n - 1;
		b.f(x, 1, z, x + e, top, z + e, body);
		for (int y : new int[] {1, 2, shelf - 1, top}) b.ring(x, z, x + e, z + e, y, band);
		b.ring(x - 1, z - 1, x + n, z + n, shelf, step);
		for (int[] c : new int[][] {{0, 0}, {e, 0}, {0, e}, {e, e}}) b.s(x + c[0], shelf + 1, z + c[1], band);
	}

	/** 広場・中二階・上の足場を照らす見えない明かり。 */
	void footlights() {
		for (int x = 2; x < X; x += 4) for (int z = 2; z < Z; z += 4) {
			boolean edge = x < 9 || x > X - 9 || z > 52, wide = x % 8 == 2 && z % 8 == 2;
			for (int y : edge ? new int[] {2, 8, 16} : wide ? new int[] {2, 11, 20} : new int[] {2}) if (b.get(x, y, z) == AIR) b.s(x, y, z, LIGHT);
		}
	}

	/** 壁の絵を、外の窓が切り抜かないようにする（窓は桟と同じ素材がある所を避ける）。 */
	void noWindows(int side, int from, int to) {
		Mat sill = Theme.of(stage).sill;
		for (int c = 0; c < ((side & 1) == 0 ? b.W : b.D) / 8; c++) for (int l = from; l <= to; l++) {
			boolean has = false;
			for (int i = 2; i <= 5; i++) for (int y = 3; y <= 5; y++) has |= at(side, c * 8 + i, l * 8 + y) == sill;
			if (!has) onWall(side, c * 8 + 2 + r.nextInt(4), l * 8 + 3 + r.nextInt(3), sill);
		}
	}

	private Mat at(int side, int u, int y) {
		return side == 0 ? b.get(u, y, 0) : side == 1 ? b.get(X, y, u) : side == 2 ? b.get(u, y, Z) : b.get(0, y, u);
	}

	void onWall(int side, int u, int y, Mat m) {
		b.s(side == 1 ? X : side == 3 ? 0 : u, y, side == 0 ? 0 : side == 2 ? Z : u, m);
	}
}
