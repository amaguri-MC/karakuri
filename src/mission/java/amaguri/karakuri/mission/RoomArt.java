package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 部屋の型ごとの造り（MC非依存・全部この屋敷のための設計）。 */
class RoomArt {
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
		RoomArt a = this;
		switch (kind) {
			case ENTRANCE -> a.entrance();
			case BALLROOM -> a.ballroom();
			case DINING -> a.dining();
			case LOUNGE -> a.lounge();
			case PORTRAIT -> a.portrait();
			case LIBRARY -> a.library();
			case WORKSHOP -> a.workshop();
			case GLASSHOUSE -> a.glasshouse();
			case WATER_GARDEN -> a.waterGarden();
			case NURSERY -> a.nursery();
			case GREAT_GEAR -> a.greatGear();
			case BOILER -> a.boiler();
			case BELT -> a.belt();
			case CLOCK_TOWER -> a.clockTower();
			case DIAL -> a.dial();
			case CISTERN -> a.cistern();
			case SLUICE -> a.sluice();
			case CELLAR -> a.cellar();
			case CHASM -> a.chasm();
			case DOLL_STORE -> a.dollStore();
			case COURTYARD -> a.courtyard();
			case VAULT_BEAM -> a.vaultBeam();
			case VAULT_BELL -> a.vaultBell();
			case VAULT_BLADE -> a.vaultBlade();
			case VAULT_GLOW -> a.vaultGlow();
			case BOSS_HALL -> a.bossHall();
			default -> throw new IllegalStateException("造りがない " + kind);
		}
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

	/** 壁から張り出す柱（8ブロックおき・扉を避ける）と天井際の飾り。 */
	void pilasters(Mat m, Mat foot, Mat corniceTop) {
		for (int x = 0; x <= X; x += 8) for (int s = 0; s < 2; s++) {
			// 低い部屋では1マス幅にして重くしない
			if (s == 1 && T < 8 && x + 7 < X) continue;
			int px = s == 0 ? Math.max(1, x) : Math.min(X - 1, x + 7);
			for (int z : new int[] {1, Z - 1}) post(px, z, m, foot);
		}
		for (int z = 0; z <= Z; z += 8) for (int s = 0; s < 2; s++) {
			if (s == 1 && T < 8 && z + 7 < Z) continue;
			int pz = s == 0 ? Math.max(1, z) : Math.min(Z - 1, z + 7);
			for (int x : new int[] {1, X - 1}) post(x, pz, m, foot);
		}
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
		int rise = Math.min(4, b.H - 5);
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

	/** 24×24 の床に、幅2の道の迷路を作る。まん中に広場、壁の所々に低い抜け穴。 */
	void maze(Mat wall, Mat post, int height, Mat lintel) {
		int n = 7;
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
		for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
			int x = 1 + i * 3, z = 1 + k * 3;
			if (i < n - 1 && !east[i][k] && r.nextInt(10) > 2) side(x + 2, z, x + 2, z + 1, wall, height, lintel);
			if (k < n - 1 && !south[i][k] && r.nextInt(10) > 2) side(x, z + 2, x + 1, z + 2, wall, height, lintel);
			if (i < n - 1 && k < n - 1) b.f(x + 2, 1, z + 2, x + 2, height, z + 2, post);
		}
		b.f(9, 1, 9, 14, height, 14, AIR);
	}

	private void side(int x0, int z0, int x1, int z1, Mat wall, int height, Mat lintel) {
		b.f(x0, 1, z0, x1, height, z1, wall);
		if (r.nextInt(6) > 0) return;
		b.f(x0, 1, z0, x1, 1, z1, AIR);
		b.f(x0, 2, z0, x1, 2, z1, lintel);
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

	// ===== 迎賓棟 =====

	void entrance() {
		shell(MARBLE, ROSEWOOD, PLASTER, GILT, DARKWOOD);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, MARBLE, ANDESITE);
		// 玄関の大扉（外へは開かない）
		b.f(7, 1, 0, 16, 9, 0, PILLAR);
		b.f(8, 1, 0, 15, 8, 0, DARKWOOD);
		b.f(11, 1, 0, 12, 8, 0, BRASS);
		for (int x : new int[] {9, 14}) for (int y : new int[] {3, 6}) b.f(x, y, 0, x, y + 1, 0, AMBER);
		// 脱出口の紋
		b.disc(12, 7, 3.6, 0, GILT);
		b.disc(12, 7, 2.9, 0, BLACKTILE);
		b.f(11, 0, 6, 12, 0, 7, EXIT);
		// 回廊と大階段
		b.f(1, 8, 20, X - 1, 8, Z - 1, PARQUET);
		b.f(1, 8, 8, 4, 8, 19, PARQUET);
		b.f(X - 4, 8, 8, X - 1, 8, 19, PARQUET);
		b.f(1, 7, 20, X - 1, 7, 20, TOP_DARK);
		b.f(8, 1, 19, 15, 7, 19, MARBLE);
		b.flight(9, 12, 2, 6, 1, 8, ST_MARBLE, MARBLE);
		b.f(8, 1, 12, 8, 7, 19, AIR);
		b.f(15, 1, 12, 15, 7, 19, AIR);
		for (int i = 0; i < 8; i++) for (int x : new int[] {8, 15}) {
			b.f(x, 1, 12 + i, x, i + 1, 12 + i, PILLAR);
			b.s(x, i + 2, 12 + i, FENCE);
		}
		rail(1, 8, 4, 8, 9, FENCE);
		rail(X - 4, 8, X - 1, 8, 9, FENCE);
		rail(4, 9, 4, 19, 9, FENCE);
		rail(X - 4, 9, X - 4, 19, 9, FENCE);
		rail(5, 20, 8, 20, 9, FENCE);
		rail(15, 20, X - 5, 20, 9, FENCE);
		for (int x : new int[] {4, X - 4}) for (int z : new int[] {8, 14, 20}) {
			b.f(x, 1, z, x, 7, z, PILLAR_PALE);
			b.s(x, 9, z, LANTERN);
		}
		pilasters(PILLAR, BRASS, TOP_DARK);
		coffer(BEAM, 6);
		b.chandelier(12, 10, 12, 4, T);
		rug(10, 9, 13, 11, RED_CARPET, null);
		b.f(10, 9, 20, 13, 9, 22, RED_CARPET);
		plant(6, 2, 1);
		plant(17, 2, 1);
		b.sofa(6, 10, 2, 2, 1);
		b.sofa(16, 10, 2, 2, 1);
		focus(12, 1, 9);
	}

	void ballroom() {
		shell(MARBLE, ROSEWOOD, PLASTER, GILT, PLASTER);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, MARBLE, ROSEWOOD);
		// 床の大きな花時計の模様
		b.disc(20, 16, 8.5, 0, GILT);
		b.disc(20, 16, 7.6, 0, NAVY);
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * i / 6;
			for (double q = 2; q < 7; q += 0.5) b.s((int) Math.floor(20 + Math.cos(a) * q), 0, (int) Math.floor(16 + Math.sin(a) * q), i % 3 == 0 ? BRASS : MARBLE);
		}
		// 2階の回廊
		for (int[] e : new int[][] {{1, 1, X - 1, 5}, {1, Z - 5, X - 1, Z - 1}, {1, 1, 5, Z - 1}, {X - 5, 1, X - 1, Z - 1}}) b.f(e[0], 8, e[1], e[2], 8, e[3], PARQUET);
		b.ring(5, 5, X - 5, Z - 5, 7, TOP_MARBLE);
		b.ring(5, 5, X - 5, Z - 5, 9, FENCE);
		for (int x = 5; x <= X - 5; x += X - 10) for (int z = 5; z <= Z - 5; z += 7) column(x, z);
		for (int x = 12; x <= X - 12; x += 15) for (int z = 5; z <= Z - 5; z += Z - 10) column(x, z);
		// 両側の階段（回廊に沿って登る）
		b.flight(6, 11, 2, 3, 1, 8, ST_MARBLE, MARBLE);
		b.f(6, 8, 19, 8, 8, 20, PARQUET);
		b.f(5, 9, 19, 5, 9, 20, AIR);
		rail(9, 19, 9, 21, 9, FENCE);
		rail(6, 21, 8, 21, 9, FENCE);
		b.flight(X - 8, 20, 0, 3, 1, 8, ST_MARBLE, MARBLE);
		b.f(X - 8, 8, 11, X - 6, 8, 12, PARQUET);
		b.f(X - 5, 9, 11, X - 5, 9, 12, AIR);
		rail(X - 9, 10, X - 9, 12, 9, FENCE);
		rail(X - 8, 10, X - 6, 10, 9, FENCE);
		// 梁の近道と燭台、天窓
		for (int x : new int[] {10, 20, 29}) b.f(x, 16, 1, x, 16, Z - 1, BEAM, 0);
		b.f(1, 16, 16, X - 1, 16, 16, BEAM, 1);
		vaultZ();
		b.f(14, T, 11, 25, T, 20, GLASS);
		for (int x = 14; x <= 25; x += 4) b.f(x, T, 11, x, T, 20, BRASS);
		b.chandelier(20, 11, 16, 5, 16);
		b.chandelier(10, 13, 9, 3, 16);
		b.chandelier(29, 13, 23, 3, 16);
		// 楽団の舞台と銅の笛
		b.f(15, 1, Z - 4, 24, 1, Z - 1, DARKWOOD);
		b.f(15, 1, Z - 5, 24, 1, Z - 5, ST_DARK, 2);
		for (int i = 0; i < 10; i++) if (i < 3 || i > 6) b.f(15 + i, 2, Z - 1, 15 + i, 3 + Math.abs(5 - i) % 5, Z - 1, i % 2 == 0 ? COPPER : BRASS);
		pilasters(PILLAR_PALE, BRASS, null);
		b.f(18, 1, 6, 21, 1, 7, RED_CARPET);
		for (int x : new int[] {12, 26}) {
			b.s(x, 1, 26, ST_DARK, 0);
			b.s(x, 1, 6, ST_DARK, 2);
		}
		shadow(1, 1, 4, 4);
		shadow(X - 4, Z - 4, X - 1, Z - 1);
		focus(20, 1, 16);
	}

	void column(int x, int z) {
		b.f(x, 1, z, x, 7, z, PILLAR_PALE);
		b.s(x, 1, z, GILT);
		b.s(x, 7, z, GILT);
		b.f(x, 9, z, x, 15, z, PILLAR_PALE);
		b.s(x, 10, z, GILT);
	}

	void vaultZ() {
		for (int i = 0; i < 4; i++) {
			int drop = 4 - i;
			b.f(1, T - drop, 1 + i, X - 1, T - 1, 1 + i, PLASTER);
			b.f(1, T - drop, Z - 1 - i, X - 1, T - 1, Z - 1 - i, PLASTER);
			b.f(1, T - drop - 1, 1 + i, X - 1, T - drop - 1, 1 + i, TOP_MARBLE);
			b.f(1, T - drop - 1, Z - 1 - i, X - 1, T - drop - 1, Z - 1 - i, TOP_MARBLE);
		}
	}

	void dining() {
		shell(PARQUET, DARKWOOD, r.nextBoolean() ? CRIMSON : TEAL, GILT, DARKWOOD);
		pilasters(PILLAR, BRASS, TOP_DARK);
		rug(4, 5, X - 4, Z - 5, r.nextBoolean() ? RED_CARPET : BLUE_CARPET, GOLD_CARPET);
		// 長い食卓
		for (int x = 7; x <= 16; x++) for (int z = 7; z <= 8; z++) b.s(x, 1, z, TOP_DARK);
		for (int x = 7; x <= 16; x++) if (x % 3 == 1) for (int z = 7; z <= 8; z++) b.s(x, 2, z, x % 2 == 0 ? CANDLES : GOLD_CARPET);
		for (int x = 7; x <= 16; x += 2) {
			b.s(x, 1, 6, ST_DARK, 0);
			b.s(x, 1, 9, ST_DARK, 2);
		}
		// 食器棚と配膳口
		for (int x : new int[] {9, 13}) {
			b.f(x, 1, 1, x + 1, 1, 1, BARREL);
			b.f(x, 3, 1, x + 1, 3, 1, SL_DARK);
			b.f(x, 1, Z - 1, x + 1, 2, Z - 1, SHELF);
		}
		b.f(1, T - 1, 4, X - 1, T - 1, 4, BEAM, 1);
		b.f(1, T - 1, 11, X - 1, T - 1, 11, BEAM, 1);
		for (int x : new int[] {8, 15}) {
			b.s(x, 6, 7, CHAIN);
			b.s(x, 5, 7, HANG_LANTERN);
			b.s(x, 6, 8, CHAIN);
			b.s(x, 5, 8, HANG_LANTERN);
		}
		focus(18, 1, 8);
	}

	void lounge() {
		shell(PARQUET, DARKWOOD, TEAL, PILLAR, DARKWOOD);
		pilasters(PILLAR, BRASS, null);
		// 暖炉と本棚（奥の壁いっぱい）
		b.f(5, 1, Z - 1, 10, 5, Z - 1, BRICK);
		b.f(6, 1, Z - 1, 9, 2, Z - 1, FURNACE, 0);
		b.f(5, 4, Z - 2, 10, 4, Z - 2, SL_DARK);
		b.f(6, 5, Z - 2, 6, 5, Z - 2, CANDLES);
		b.f(9, 5, Z - 2, 9, 5, Z - 2, CANDLES);
		b.f(2, 1, Z - 1, 4, 4, Z - 1, SHELF);
		b.f(11, 1, Z - 1, 13, 4, Z - 1, SHELF);
		rug(4, 6, 11, 11, RED_CARPET, GOLD_CARPET);
		b.sofa(6, 6, 0, 4, 1);
		b.sofa(4, 8, 3, 3, 1);
		b.sofa(11, 8, 1, 3, 1);
		b.f(1, T - 1, 5, X - 1, T - 1, 5, BEAM, 1);
		b.f(1, T - 1, 10, X - 1, T - 1, 10, BEAM, 1);
		b.s(7, 6, 7, CHAIN);
		b.s(7, 5, 7, HANG_LANTERN);
		plant(2, 1, 1);
		plant(13, 1, 1);
		focus(8, 1, 9);
	}

	void portrait() {
		shell(PARQUET, DARKWOOD, CRIMSON, GILT, PLASTER);
		pilasters(PILLAR, BRASS, TOP_DARK);
		vault(PLASTER);
		// 中央の島に胸像、両壁に大きな額
		for (int x = 8; x < X - 7; x += 5) {
			b.f(x, 1, 7, x + 1, 1, 8, MARBLE);
			b.f(x, 2, 7, x + 1, 2, 8, r.nextBoolean() ? COPPER_GREEN : QUARTZ());
			b.s(x, 3, 7, r.nextBoolean() ? COPPER_GREEN : MARBLE);
		}
		for (int x = 11; x <= X - 12; x += 5) {
			frame(x, 3, 0, 0);
			frame(x, 3, Z, 2);
		}
		rug(2, 3, X - 2, 5, RED_CARPET, GOLD_CARPET);
		rug(2, 10, X - 2, 12, RED_CARPET, GOLD_CARPET);
		for (int x = 5; x < X; x += 10) {
			b.s(x, 6, 8, HANG_LANTERN);
			b.s(x + 1, 6, 7, HANG_LANTERN);
		}
		focus(16, 1, 4);
	}

	Mat QUARTZ() {
		return PILLAR_PALE;
	}

	// ===== 時計塔のまわり =====

	void library() {
		shell(SPRUCE, DARKWOOD, PALE, PILLAR, DARKWOOD);
		// 中2階
		for (int[] e : new int[][] {{1, 1, X - 1, 4}, {1, Z - 4, X - 1, Z - 1}, {1, 1, 4, Z - 1}, {X - 4, 1, X - 1, Z - 1}}) b.f(e[0], 8, e[1], e[2], 8, e[3], SPRUCE);
		b.ring(4, 4, X - 4, Z - 4, 9, FENCE);
		b.ring(4, 4, X - 4, Z - 4, 7, TOP_DARK);
		for (int x : new int[] {4, X - 4}) for (int z : new int[] {4, Z - 4}) b.f(x, 1, z, x, T - 1, z, PILLAR);
		// 壁の本棚（扉の前は空ける）
		for (int y0 : new int[] {1, 9}) for (int i = 1; i < X; i++) {
			int k = i % 8;
			if (k >= 2 && k <= 5 && !(y0 == 1 && (i < 8 || i > 15))) continue;
			if (y0 == 9 && (i < 7 || i > 16)) continue;
			for (int[] p : new int[][] {{i, 1}, {i, Z - 1}, {1, i}, {X - 1, i}}) b.f(p[0], y0, p[1], p[0], y0 + 3, p[1], SHELF);
		}
		// 階段は中央の吹き抜けに
		b.flight(5, 17, 0, 2, 1, 8, ST_DARK, null);
		b.f(5, 8, 5, 6, 8, 9, SPRUCE);
		b.f(4, 9, 5, 4, 9, 8, AIR);
		rail(7, 5, 7, 9, 9, FENCE);
		// 低い本棚の島と、くぐれる隙間
		for (int z : new int[] {8, 13}) {
			b.f(10, 1, z, 17, 1, z, SHELF);
			b.f(10, 2, z, 17, 2, z, SHELF);
			b.s(13, 1, z, AIR);
			b.s(13, 2, z, TOP_DARK);
			b.s(14, 1, z, AIR);
			b.s(14, 2, z, TOP_DARK);
			b.s(11, 3, z, CANDLES);
			b.s(16, 3, z, CANDLES);
		}
		// 吹き抜けを渡る梁
		b.f(12, 8, 5, 12, 8, Z - 5, BEAM, 0);
		b.s(12, 9, 4, AIR);
		b.s(12, 9, Z - 4, AIR);
		// 大きな天球儀
		gear(12, 12.5, 12, 1, 7, 20);
		gear(12, 12.5, 12, 0, 5, -28);
		b.f(12, T - 1, 12, 12, T - 1, 12, CHAIN);
		coffer(BEAM, 6);
		for (int x : new int[] {7, 16}) for (int z : new int[] {7, 16}) {
			b.s(x, T - 2, z, HANG_LANTERN);
		}
		rug(9, 10, 18, 11, BLUE_CARPET, null);
		focus(12, 1, 18);
		shadow(X - 4, 1, X - 1, 4);
	}

	void clockTower() {
		shell(ANDESITE, STONEBRICK, BRICK, GILT, DARKWOOD);
		for (int y = 1; y < T; y++) for (int[] c : new int[][] {{1, 1}, {1, Z - 1}, {X - 1, 1}, {X - 1, Z - 1}}) b.s(c[0], y, c[1], PILLAR);
		b.disc(12, 12, 6.5, 0, GILT);
		b.disc(12, 12, 5.8, 0, NAVY);
		spiral(2, ST_DARK, PARQUET, FENCE, TOP_DARK, LANTERN);
		// 四面の文字盤（硝子）
		for (int d = 0; d < 4; d++) clockFace(d);
		// 振り子と大歯車
		gadget(Kind.PENDULUM, 12, T - 3, 12, 0, 24, 1, 0, 1, 0);
		gear(12, 36.5, 5.2, 2, 6, 24);
		gear(16.2, 36.5, 5.4, 2, 4, -36);
		gear(12, 36.5, Z - 5.2, 2, 7, -20);
		b.f(1, T - 3, 12, X - 1, T - 3, 12, BEAM, 1);
		b.f(12, T - 3, 1, 12, T - 3, Z - 1, BEAM, 0);
		// 壁蹴りの縦穴（北東の角、上の回廊まで）
		b.f(X - 6, 1, 4, X - 6, 13, 6, COPPER_OLD);
		b.f(X - 6, 1, 4, X - 6, 3, 6, AIR);
		// 吹き抜けの下は滑空の着地点
		b.f(11, 0, 11, 12, 0, 12, SEA);
		for (int[] l : new int[][] {{7, 7}, {16, 16}, {16, 7}}) {
			b.f(l[0], T - 8, l[1], l[0], T - 1, l[1], CHAIN);
			b.s(l[0], T - 9, l[1], HANG_LANTERN);
			b.s(l[0], 1, l[1], LANTERN);
		}
		focus(12, 1, 15);
	}

	Mat rampStair = ST_DARK, rampEdge = TOP_DARK, rampRail = FENCE, rampFloor = PARQUET;

	/** 24×24 の部屋の壁を回る階段。1周で16上がり、16ごとに扉の前の回廊がある。 */
	void spiral(int turns, Mat stair, Mat floor, Mat rail, Mat edge, Mat lamp) {
		rampStair = stair;
		rampEdge = edge;
		rampRail = rail;
		rampFloor = floor;
		// 壁に沿って回る階段。各階の踊り場は扉の前の回廊になる
		// 1周で8段ずつ4辺＝16上がる。2階(16)と4階(32)に回廊
		for (int turn = 0; turn < turns; turn++) {
			int base = turn * 16;
			// 西: 南へ、南: 東へ、東: 北へ、北: 西へ と登る（踊り場は角）
			ramp(1, 5, 2, base + 1, 5);
			landing(1, 10, 4, 14, base + 5);
			ramp(1, 15, 2, base + 6, 3);
			landing(1, 18, 5, Z - 1, base + 8);
			ramp(6, Z - 3, 1, base + 9, 4);
			landing(10, Z - 3, 13, Z - 1, base + 12);
			ramp(14, Z - 3, 1, base + 13, 4);
			landing(18, Z - 3, X - 1, Z - 1, base + 16);
			// 回廊
			for (int[] e : new int[][] {{1, 1, X - 1, 3}, {X - 3, 1, X - 1, Z - 1}}) b.f(e[0], base + 16, e[1], e[2], base + 16, e[3], floor);
			b.f(1, base + 16, 1, 3, base + 16, 4, floor);
			b.f(4, base + 17, 3, X - 4, base + 17, 3, rail);
			b.f(X - 3, base + 17, 4, X - 3, base + 17, Z - 4, rail);
			b.f(20, base + 17, Z - 3, X - 4, base + 17, Z - 3, rail);
			if (turn == 0) {
				// 南の扉へは、登ってきた坂の内側を回る板道で
				b.f(9, 16, Z - 6, 13, 16, Z - 1, floor);
				b.f(14, 16, Z - 6, 19, 16, Z - 5, floor);
				b.f(18, 16, Z - 4, 19, 16, Z - 4, floor);
				b.f(9, 17, Z - 7, 20, 17, Z - 7, rail);
				b.f(9, 16, Z - 7, 20, 16, Z - 7, edge);
				b.f(8, 17, Z - 7, 8, 17, Z - 1, rail);
				b.f(8, 16, Z - 7, 8, 16, Z - 1, edge);
				b.f(20, 16, Z - 6, 20, 16, Z - 4, edge);
				b.f(20, 17, Z - 6, 20, 17, Z - 3, rail);
				b.f(18, 17, Z - 4, 19, 17, Z - 3, AIR);
				b.f(9, 17, Z - 6, 13, 19, Z - 1, AIR);
			}
			b.f(1, base + 17, 4, 3, base + 17, 4, AIR);
			for (int lx : new int[] {4, X - 3}) b.s(lx, base + 17, 3, lamp);
		}
		if (turns >= 2) {
			// 西側の扉へ通じる3つ目の回廊（最上階）
			b.f(1, 32, 9, 3, 32, 14, floor);
			b.f(1, 32, 5, 3, 32, 8, floor);
			b.f(4, 33, 5, 4, 33, 14, rail);
			b.f(1, 33, 15, 3, 33, 15, rail);
			b.f(1, 33, 5, 3, 36, 14, AIR);
		}
	}

	/** 塔の壁ぞいの坂（幅3）。 */
	void ramp(int x, int z, int d, int y0, int n) {
		b.flight(x, z, d, 3, y0, n, rampStair, null);
		boolean alongZ = d == 0 || d == 2;
		for (int i = 0; i < n; i++) {
			int px = alongZ ? x + 3 : x + i, pz = alongZ ? z + i : z - 1;
			b.s(px, y0 + i, pz, rampEdge);
			b.s(px, y0 + i + 1, pz, rampRail);
		}
	}

	void landing(int x0, int z0, int x1, int z1, int y) {
		b.f(x0, y, z0, x1, y, z1, rampFloor);
		b.f(x0, y + 1, z0, x1, y + 3, z1, AIR);
	}

	void clockFace(int d) {
		for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
			double q = Math.sqrt(u * u + v * v);
			if (q > 5.3) continue;
			int y = 27 + v;
			Mat m = q > 4.4 ? BRASS : u == 0 && v >= 0 || v == 0 && u <= 0 && u > -4 ? BLACK : q > 3.4 && (u == 0 || v == 0) ? GILT : AMBER;
			switch (d) {
				case 0 -> b.s(12 + u, y, 0, m);
				case 1 -> b.s(X, y, 12 + u, m);
				case 2 -> b.s(12 + u, y, Z, m);
				default -> b.s(0, y, 12 + u, m);
			}
		}
	}

	void dial() {
		shell(NAVY, STONEBRICK, NAVY, GILT, NAVY);
		b.checker(1, 1, X - 1, Z - 1, 0, 1, NAVY, ANDESITE);
		// 奥の壁いっぱいの硝子の文字盤
		for (int u = -7; u <= 7; u++) for (int v = -6; v <= 6; v++) {
			double q = Math.sqrt(u * u + v * v);
			if (q > 6.6) continue;
			boolean mark = q > 4.8 && q <= 5.6 && (u == 0 || v == 0 || Math.abs(u) == Math.abs(v));
			boolean hand = u == 0 && v > 0 && v < 5 || v == u && u < 0 && u > -4;
			b.s(8 + u, 8 + v, Z, q > 5.7 ? BRASS : mark ? GILT : hand ? BLACK : SKY);
		}
		gear(5, 6, Z - 1.4, 2, 5, 30);
		gear(10.2, 8.5, Z - 1.6, 2, 6, -25);
		gear(8, 12.6, Z - 1.4, 2, 3, 50);
		pilasters(PILLAR, BRASS, TOP_DARK);
		b.f(2, 1, Z - 2, 4, 1, Z - 1, COPPER);
		b.f(11, 1, Z - 2, 13, 1, Z - 1, COPPER);
		b.f(3, 2, Z - 1, 3, 2, Z - 1, CHISEL);
		b.f(1, 8, 1, X - 1, 8, 3, GRATE);
		b.f(1, 9, 3, X - 1, 9, 3, BARS);
		b.f(1, 8, 5, X - 1, 8, 5, BEAM, 1);
		b.chandelier(8, 9, 7, 2, T);
		focus(8, 1, 8);
	}

	void chasm() {
		shell(ANDESITE, STONEBRICK, BRICK, GILT, DARKWOOD);
		// 両岸は2階、真ん中は1階の床。橋の中央 10 ブロックが落ちている
		b.f(1, 1, 1, X - 1, 7, 6, STONEBRICK);
		b.f(1, 1, Z - 6, X - 1, 7, Z - 1, STONEBRICK);
		b.f(1, 8, 1, X - 1, 8, 6, PARQUET);
		b.f(1, 8, Z - 6, X - 1, 8, Z - 1, PARQUET);
		// 1階どうしの抜け道（岸の下のアーチ）
		b.f(9, 1, 0, 14, 5, 6, AIR);
		b.f(9, 1, Z - 6, 14, 5, Z, AIR);
		b.ring(0, 0, X, Z, 1, STONEBRICK);
		for (int y = 1; y <= 7; y++) for (int z : new int[] {0, Z}) b.f(9, y, z, 14, y, z, STONEBRICK);
		b.f(10, 5, 1, 13, 5, 6, TOP_STONE);
		b.f(10, 5, Z - 6, 13, 5, Z - 1, TOP_STONE);
		// 折れた橋
		b.f(9, 8, 7, 14, 8, 10, SPRUCE);
		b.f(9, 8, Z - 10, 14, 8, Z - 7, SPRUCE);
		b.f(10, 7, 7, 10, 7, 9, BEAM_LIGHT, 0);
		b.f(13, 7, Z - 9, 13, 7, Z - 7, BEAM_LIGHT, 0);
		b.s(9, 8, 10, AIR);
		b.s(13, 8, 10, AIR);
		b.s(11, 8, Z - 10, AIR);
		b.s(14, 8, Z - 10, AIR);
		for (int z = 7; z <= 9; z++) for (int x : new int[] {9, 14}) {
			b.s(x, 9, z, FENCE);
			b.s(x, 9, Z - z, FENCE);
		}
		b.f(1, 9, 6, 8, 9, 6, FENCE);
		b.f(15, 9, 6, X - 1, 9, 6, FENCE);
		b.f(1, 9, Z - 6, 8, 9, Z - 6, FENCE);
		b.f(15, 9, Z - 6, X - 1, 9, Z - 6, FENCE);
		// 歩く人の遠回り：谷底へ下りて反対側へ登る階段
		b.f(1, 9, 6, 3, 9, 6, AIR);
		b.flight(1, 14, 0, 3, 1, 8, ST_STONE, STONEBRICK);
		b.f(X - 3, 9, Z - 6, X - 1, 9, Z - 6, AIR);
		b.flight(X - 3, Z - 14, 2, 3, 1, 8, ST_STONE, STONEBRICK);
		// 谷底：がれきと水たまり
		for (int i = 0; i < 14; i++) {
			int x = 6 + r.nextInt(12), z = 9 + r.nextInt(14);
			if (x >= 9 && x <= 14 && (z < 10 || z > 21)) continue;
			b.s(x, 1, z, r.nextInt(3) == 0 ? BRICK : SL_STONE);
		}
		b.disc(15.5, 17, 2.6, 0, WATER);
		// 天井の歯車と、綱代わりの梁
		b.f(4, 12, 1, 4, 12, Z - 1, BEAM, 0);
		b.f(X - 4, 12, 1, X - 4, 12, Z - 1, BEAM, 0);
		gear(12, 12, 16, 0, 5, 24);
		for (int z : new int[] {4, 12, 20, 28}) {
			b.f(12, 13, z, 12, T - 1, z, CHAIN);
			b.s(12, 12, z, HANG_LANTERN);
		}
		coffer(BEAM, 8);
		focus(12, 1, 13);
	}

	// ===== 温室棟 =====

	void glasshouse() {
		shell(MOSS, STONEBRICK, GLASS, COPPER_GREEN, GLASS);
		for (int i = 0; i <= X; i++) if (i % 4 == 0 || i == X) {
			b.f(i, 3, 0, i, T, 0, COPPER_GREEN);
			b.f(i, 3, Z, i, T, Z, COPPER_GREEN);
			b.f(0, 3, i, 0, T, i, COPPER_GREEN);
			b.f(X, 3, i, X, T, i, COPPER_GREEN);
			b.f(i, T, 0, i, T, Z, COPPER_GREEN);
		}
		// 十字の小道と中央の広場
		b.f(1, 0, 14, X - 1, 0, 17, STONEBRICK);
		b.f(14, 0, 1, 17, 0, Z - 1, STONEBRICK);
		for (int i = 1; i < X; i++) if (r.nextInt(3) == 0) b.s(i, 0, 14 + r.nextInt(4), MOSSBRICK);
		b.f(8, 0, 8, 23, 0, 23, STONEBRICK);
		b.disc(16, 16, 6, 0, MOSSBRICK);
		// 四角い水路（橋は小道）
		for (int k : new int[] {10, 21}) {
			canal(k, 1, k, Z - 1);
			canal(1, k, X - 1, k);
		}
		for (int[] p : new int[][] {{10, 14}, {21, 14}}) b.f(p[0], 0, p[1], p[0], 0, p[1] + 3, TOP_STONE);
		b.f(14, 0, 10, 17, 0, 10, TOP_STONE);
		b.f(14, 0, 21, 17, 0, 21, TOP_STONE);
		// 四隅の巨木と花
		tree(5, 5, 1, 8, 4, LEAF);
		tree(26, 26, 1, 9, 4, LEAF);
		giantFlower(26, 5, 1, 9, PETAL_RED);
		giantFlower(4, 27, 1, 7, PETAL_PINK);
		giantFlower(28, 9, 1, 5, WHITE);
		giantFlower(7, 23, 1, 5, PETAL_RED);
		for (int i = 0; i < 90; i++) {
			int x = 1 + r.nextInt(X - 1), z = 1 + r.nextInt(Z - 1);
			if (b.get(x, 0, z) != MOSS || b.get(x, 1, z) != AIR) continue;
			b.s(x, 1, z, new Mat[] {FERN, FERN, MOSS_CARPET, FLOWER_RED, FLOWER_BLUE, FLOWER_WHITE}[r.nextInt(6)]);
		}
		// 植え込みの壁（隠れ場所）
		for (int[] h : new int[][] {{12, 4}, {19, 4}, {12, 26}, {19, 26}, {4, 12}, {4, 19}, {26, 12}, {26, 19}}) b.f(h[0], 1, h[1], h[0] + (h[1] == 4 || h[1] == 26 ? 0 : 2), 2, h[1] + (h[1] == 4 || h[1] == 26 ? 2 : 0), LEAF);
		// 空中の木道：階段で上がり、2階の扉どうしを結ぶ
		b.f(X - 6, 8, 1, X - 1, 8, 6, SPRUCE);
		b.f(X - 6, 1, 1, X - 1, 7, 6, AIR);
		b.f(1, 8, Z - 6, 6, 8, Z - 1, SPRUCE);
		b.f(1, 1, Z - 6, 6, 7, Z - 1, AIR);
		for (int[] p : new int[][] {{X - 6, 6}, {X - 1, 6}, {X - 6, 1}, {6, Z - 6}, {1, Z - 6}, {6, Z - 1}}) b.f(p[0], 1, p[1], p[0], 7, p[1], BEAM_LIGHT, 0);
		b.f(13, 8, 5, X - 7, 8, 6, SPRUCE);
		b.f(12, 8, 5, 13, 8, Z - 6, SPRUCE);
		b.f(7, 8, Z - 6, 13, 8, Z - 5, SPRUCE);
		b.f(12, 7, 9, 12, 7, 9, BEAM_LIGHT, 0);
		b.f(7, 9, Z - 4, 7, 9, Z - 4, AIR);
		b.flight(18, 7, 1, 2, 1, 7, ST_DARK, null);
		b.f(X - 6, 8, 7, X - 6, 8, 8, SPRUCE);
		b.f(X - 6, 9, 5, X - 6, 9, 8, AIR);
		for (int z = 8; z < Z - 6; z += 6) b.f(13, 1, z, 13, 7, z, FENCE);
		for (int z = 9; z < Z - 7; z++) if (z % 7 != 0) b.s(14, 8, z, z % 2 == 0 ? VINE : AIR, 3);
		// 中央の噴水
		b.ring(14, 14, 17, 17, 1, SL_MARBLE);
		b.f(15, 0, 15, 16, 0, 16, WATER);
		b.f(15, 1, 15, 16, 1, 16, SEA);
		for (int[] l : new int[][] {{9, 9}, {22, 9}, {9, 22}, {22, 22}}) lampPost(l[0], l[1], 1, 3, FENCE);
		focus(16, 1, 12);
	}

	void canal(int x0, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			b.s(x, 0, z, WATER);
			if (r.nextInt(7) == 0 && b.get(x, 1, z) == AIR) b.s(x, 1, z, LILY);
		}
	}

	void waterGarden() {
		shell(STONEBRICK, MOSSBRICK, GLASS, COPPER_GREEN, GLASS);
		for (int x = 0; x <= X; x += 4) b.f(x, T, 0, x, T, Z, COPPER_GREEN);
		// 広い池に、曲がった飛び石と太鼓橋
		b.f(4, 0, 3, X - 4, 0, Z - 3, WATER);
		for (int x = 4; x <= X - 4; x++) {
			int z = (int) Math.round(7.5 + 2.6 * Math.sin(x * 0.6));
			b.f(x, 0, z, x, 0, z + 1, x % 2 == 0 ? MOSSBRICK : STONEBRICK);
		}
		b.f(11, 0, 3, 12, 0, Z - 3, SPRUCE);
		b.f(11, 1, 6, 12, 1, 9, SL_DARK);
		for (int z = 3; z <= Z - 3; z += 3) for (int x : new int[] {10, 13}) b.s(x, 1, z, z == 6 || z == 9 ? LANTERN : AIR);
		for (int i = 0; i < 26; i++) {
			int x = 4 + r.nextInt(X - 7), z = 3 + r.nextInt(Z - 5);
			if (b.get(x, 0, z) == WATER) b.s(x, 1, z, LILY);
		}
		giantFlower(5, 12, 1, 3, PETAL_PINK);
		giantFlower(18, 3, 1, 3, WHITE);
		b.s(5, 0, 12, MOSS);
		b.s(18, 0, 3, MOSS);
		for (int[] p : new int[][] {{9, 1}, {14, 1}, {9, Z - 1}, {14, Z - 1}}) plant(p[0], p[1], 1);
		b.f(1, T - 1, 7, X - 1, T - 1, 7, BEAM_LIGHT, 1);
		for (int x : new int[] {6, 17}) b.s(x, T - 2, 7, HANG_LANTERN);
		focus(15, 1, 8);
	}

	void nursery() {
		shell(MOSSBRICK, BRICK, GLASS, BEAM_LIGHT, GLASS);
		for (int x = 0; x <= X; x += 5) b.f(x, T, 0, x, T, Z, BEAM_LIGHT, 0);
		// 段々の苗床。間は人が通れる
		for (int z : new int[] {4, 7, 10}) for (int x = 3; x <= 12; x++) {
			if (x == 7 || x == 8) continue;
			b.s(x, 1, z, SOIL);
			b.s(x, 2, z, new Mat[] {FERN, FLOWER_RED, FLOWER_BLUE, FLOWER_WHITE, LEAF, BLOSSOM}[r.nextInt(6)]);
		}
		b.f(2, 1, 1, 5, 1, 1, BARREL);
		b.s(3, 2, 1, FERN);
		b.s(13, 1, Z - 1, CAULDRON);
		b.s(12, 1, Z - 1, BARREL);
		giantFlower(2, 12, 1, 4, PETAL_PINK);
		for (int x : new int[] {4, 11}) b.s(x, T - 1, 7, HANG_LANTERN);
		for (int z = 2; z < Z; z += 3) for (int y = 3; y < T; y++) b.s(X - 1, y, z, VINE, 1);
		focus(8, 1, 12);
	}

	void courtyard() {
		// 屋根のない庭。壁は蔦の石垣
		b.f(0, 0, 0, X, 0, Z, GRASS);
		for (int y = 1; y < T; y++) b.ring(0, 0, X, Z, y, y == T - 1 ? GILT : y < 3 ? MOSSBRICK : STONEBRICK);
		b.ring(0, 0, X, Z, T, SL_STONE);
		// 縁側の回廊
		b.ring(1, 1, X - 1, Z - 1, 0, SPRUCE);
		b.ring(2, 2, X - 2, Z - 2, 0, SPRUCE);
		b.ring(1, 1, X - 1, Z - 1, 5, TOP_DARK);
		b.ring(2, 2, X - 2, Z - 2, 5, TOP_DARK);
		b.ring(3, 3, X - 3, Z - 3, 5, SL_DARK);
		for (int i : new int[] {3, 8, 15, 20}) for (int[] p : new int[][] {{i, 3}, {i, Z - 3}, {3, i}, {X - 3, i}}) b.f(p[0], 1, p[1], p[0], 4, p[1], PILLAR);
		for (int i : new int[] {8, 15}) for (int[] p : new int[][] {{i, 2}, {i, Z - 2}, {2, i}, {X - 2, i}}) b.s(p[0], 4, p[1], HANG_LANTERN);
		// 砂紋と石、曲がり木
		b.disc(15, 15, 4.6, 0, PLASTER);
		b.disc(15, 15, 3.4, 0, PALE);
		b.f(14, 1, 15, 15, 1, 16, MOSSBRICK);
		b.s(15, 2, 15, STONEBRICK);
		b.disc(7.5, 14.5, 2.8, 0, WATER);
		b.s(7, 1, 14, LILY);
		tree(7, 7, 1, 5, 3, BLOSSOM);
		lampPost(16, 6, 1, 1, MOSSBRICK);
		lampPost(6, 18, 1, 1, MOSSBRICK);
		for (int i = 0; i < 40; i++) {
			int x = 4 + r.nextInt(X - 7), z = 4 + r.nextInt(Z - 7);
			if (b.get(x, 0, z) == GRASS && b.get(x, 1, z) == AIR) b.s(x, 1, z, r.nextInt(3) == 0 ? FLOWER_WHITE : FERN);
		}
		focus(12, 1, 11);
	}

	// ===== 機関棟 =====

	void greatGear() {
		shell(DEEPTILE, DEEPBRICK, BRICK, COPPER, DEEPBRICK);
		b.checker(1, 1, X - 1, Z - 1, 0, 3, DEEPTILE, DEEPBRICK);
		// 中央の歯車穴（2段下りる。階段で戻れる）
		b.f(9, 0, 9, 22, 0, 22, GRATE);
		b.ring(8, 8, 23, 23, 0, COPPER);
		// 2階の足場。北西と南東に大きな張り出し
		for (int[] e : new int[][] {{1, 1, X - 1, 4}, {1, Z - 4, X - 1, Z - 1}, {1, 1, 4, Z - 1}, {X - 4, 1, X - 1, Z - 1}}) b.f(e[0], 8, e[1], e[2], 8, e[3], GRATE);
		b.ring(4, 4, X - 4, Z - 4, 7, TOP_COPPER);
		b.ring(4, 4, X - 4, Z - 4, 9, BARS);
		for (int x : new int[] {4, 15, X - 4}) for (int z : new int[] {4, 15, Z - 4}) if (x != 15 || z != 15) {
			b.f(x, 1, z, x, T - 1, z, PILLAR);
			b.s(x, 1, z, COPPER);
			b.s(x, 10, z, BULB);
		}
		b.flight(5, 12, 2, 2, 1, 8, ST_COPPER, null);
		b.f(5, 8, 20, 6, 8, 21, GRATE);
		b.f(4, 9, 20, 4, 9, 21, AIR);
		rail(7, 20, 7, 22, 9, BARS);
		rail(5, 22, 6, 22, 9, BARS);
		b.flight(X - 6, 19, 0, 2, 1, 8, ST_COPPER, null);
		b.f(X - 6, 8, 10, X - 5, 8, 11, GRATE);
		b.f(X - 4, 9, 10, X - 4, 9, 11, AIR);
		rail(X - 7, 9, X - 7, 11, 9, BARS);
		rail(X - 6, 9, X - 5, 9, 9, BARS);
		// 主役の大歯車（床すれすれから天井へ立ち上がる）
		gear(16, 11, 16, 0, 17, 12);
		gear(18.5, 6, 25.2, 0, 7, -30);
		gear(13.5, 15, 6, 0, 8, -26);
		gear(16, 20.5, 16, 1, 11, 18);
		b.f(5, 11, 16, X - 5, 11, 16, BEAM, 1);
		b.s(16, 11, 16, CHISEL);
		b.f(1, 16, 8, X - 1, 16, 8, BEAM, 1);
		b.f(1, 16, 23, X - 1, 16, 23, BEAM, 1);
		// 動く足場：2階の南北を近道で結ぶ
		b.f(10, 9, 4, 12, 9, 4, AIR);
		b.f(10, 9, Z - 4, 12, 9, Z - 4, AIR);
		gadget(Kind.FOOTHOLD, 11.5, 8, 6.5, 0, 3, 1, 18, 2, 0);
		gadget(Kind.FOOTHOLD, 22.5, 8, 6.5, 0, 3, 1, 18, 2, 90);
		b.f(21, 9, 4, 23, 9, 4, AIR);
		b.f(21, 9, Z - 4, 23, 9, Z - 4, AIR);
		// 蒸気の吹き上げ：上の梁への近道
		b.s(6, 0, 25, CHISEL);
		gadget(Kind.STEAM, 26.5, 1, 6.5, 1, 7, 1, 0, 1, 0);
		b.s(26, 0, 6, CHISEL);
		pipeX(1, 13, 1, X - 1, COPPER_OLD);
		pipeX(1, 14, 1, X - 1, COPPER);
		pipeX(Z - 1, 13, 1, X - 1, COPPER);
		pipeX(Z - 1, 11, 1, X - 1, COPPER_GREEN);
		crates(9, 25, 1, 3);
		crates(19, 5, 1, 3);
		crates(25, 13, 1, 2);
		for (int[] l : new int[][] {{10, 10}, {21, 10}, {10, 21}, {21, 21}}) b.s(l[0], 0, l[1], SHROOM);
		for (int[] l : new int[][] {{8, 8}, {23, 23}, {8, 23}, {23, 8}}) {
			b.f(l[0], 17, l[1], l[0], T - 1, l[1], CHAIN);
			b.s(l[0], 16, l[1], BULB);
		}
		shadow(1, Z - 4, 6, Z - 1);
		focus(10, 1, 16);
	}

	void boiler() {
		shell(DEEPTILE, BRICK, BRICK, COPPER, DEEPBRICK);
		b.f(1, 0, 6, X - 1, 0, 9, GRATE);
		// 3つの蒸気がま（奥の壁）
		for (int x : new int[] {2, 17}) {
			b.f(x, 1, 9, x + 4, 6, 13, COPPER);
			b.f(x + 1, 7, 10, x + 3, 7, 12, COPPER_OLD);
			for (int[] c : new int[][] {{x, 9}, {x + 4, 9}, {x, 13}, {x + 4, 13}}) b.f(c[0], 1, c[1], c[0], 6, c[1], AIR);
			b.f(x + 1, 1, 9, x + 3, 2, 9, FURNACE, 0);
			b.ring(x + 1, 10, x + 3, 12, 4, BRASS);
			b.f(x + 2, 8, 11, x + 2, T - 1, 11, COPPER_GREEN);
		}
		// 上の足場と階段
		b.f(1, 8, 1, X - 1, 8, 4, GRATE);
		b.f(1, 9, 4, X - 1, 9, 4, BARS);
		b.f(1, 8, 5, 6, 8, 14, GRATE);
		b.f(2, 8, 10, 6, 8, 12, COPPER);
		b.s(4, 8, 11, COPPER_GREEN);
		b.f(7, 9, 5, 7, 9, 14, BARS);
		b.f(7, 8, 5, 7, 8, 14, TOP_COPPER);
		b.f(1, 9, 4, 6, 9, 4, AIR);
		b.s(7, 9, 4, BARS);
		b.flight(10, 6, 1, 2, 1, 8, ST_COPPER, null);
		b.f(18, 8, 5, 20, 8, 7, GRATE);
		b.f(18, 9, 4, 20, 9, 4, AIR);
		b.f(18, 9, 8, 20, 9, 8, BARS);
		b.f(21, 9, 5, 21, 9, 7, BARS);
		b.f(21, 8, 5, 21, 8, 7, TOP_COPPER);
		gadget(Kind.STEAM, 9.5, 1, 12.5, 1, 7, 1, 0, 1, 0);
		b.s(9, 0, 12, CHISEL);
		gadget(Kind.STEAM, 14.5, 1, 12.5, 1, 7, 1, 0, 1, 50);
		b.s(14, 0, 12, CHISEL);
		gear(22.4, 11, 11, 0, 6, 36);
		gear(12, 12, Z - 1.3, 2, 7, -22);
		pipeX(1, 6, 1, X - 1, COPPER_OLD);
		pipeX(Z - 1, 10, 1, X - 1, COPPER);
		for (int x : new int[] {4, 12, 19}) {
			b.s(x, T - 1, 3, CHAIN);
			b.s(x, T - 2, 3, HANG_LANTERN);
			b.s(x, 7, 2, HANG_LANTERN);
		}
		crates(1, 5, 1, 2);
		focus(9, 1, 4);
	}

	void belt() {
		shell(DEEPTILE, DEEPBRICK, BRICK, COPPER, DEEPBRICK);
		// 部屋を横切る2本の送り帯と、荷の下をくぐる隙間
		for (int z : new int[] {5, 10}) {
			b.f(4, 1, z, X - 4, 1, z, z == 5 ? COPPER_OLD : COPPER);
			for (int x = 5; x < X - 4; x += 3) b.s(x, 2, z, r.nextInt(3) == 0 ? HAY : BARREL);
			for (int x : new int[] {11, 12}) {
				b.s(x, 1, z, AIR);
				b.s(x, 2, z, TOP_COPPER);
			}
		}
		b.f(7, 0, 1, 8, 0, Z - 1, GRATE);
		b.f(15, 0, 1, 16, 0, Z - 1, GRATE);
		// 吊り上げ機の腕（梁の近道）
		b.f(2, 5, 7, X - 2, 5, 7, BEAM, 1);
		b.f(2, 5, 8, X - 2, 5, 8, BEAM, 1);
		b.f(9, 4, 8, 9, 4, 8, CHAIN);
		b.f(17, 4, 7, 17, 4, 7, CHAIN);
		for (int x : new int[] {4, 12, 19}) b.s(x, 4, 7, HANG_LANTERN);
		gear(3, 3.5, 5.5, 2, 3, 60);
		gear(21, 3.5, 5.5, 2, 3, 60);
		gear(3, 3.5, 10.5, 2, 3, -60);
		gear(21, 3.5, 10.5, 2, 3, -60);
		pipeX(1, 6, 1, X - 1, COPPER_GREEN);
		pipeX(Z - 1, 6, 1, X - 1, COPPER_OLD);
		pilasters(DEEPBRICK, COPPER, null);
		focus(12, 1, 8);
	}

	void workshop() {
		shell(SPRUCE, DARKWOOD, BRICK, COPPER, DARKWOOD);
		pilasters(PILLAR, COPPER, null);
		b.f(5, 1, 7, 10, 1, 8, TOP_DARK);
		b.s(5, 2, 7, CANDLES);
		b.s(7, 1, 7, TABLE);
		b.s(8, 1, 7, TABLE);
		b.f(Z - 1, 1, 9, Z - 1, 3, 13, SHELF);
		b.f(1, 1, 2, 1, 2, 5, BARREL);
		b.s(1, 3, 3, LANTERN);
		b.f(10, 1, Z - 1, 13, 1, Z - 1, COPPER);
		b.s(11, 2, Z - 1, CHISEL);
		b.s(12, 2, Z - 1, CAULDRON);
		// 天井から下がる作りかけの歯車
		gear(4, 5.2, 11, 1, 4, 30);
		gear(12, 5, 4, 1, 3, -45);
		b.f(1, T - 1, 4, X - 1, T - 1, 4, BEAM, 1);
		b.f(1, T - 1, 11, X - 1, T - 1, 11, BEAM, 1);
		b.s(7, T - 1, 7, CHAIN);
		b.s(7, T - 2, 7, HANG_LANTERN);
		b.s(9, T - 1, 8, CHAIN);
		b.s(9, T - 2, 8, HANG_LANTERN);
		focus(8, 1, 11);
	}

	void dollStore() {
		shell(SPRUCE, DEEPBRICK, DARKWOOD, COPPER, DARKWOOD);
		// 棚に並ぶ人形の部品と、吊られた胴体
		for (int z : new int[] {5, 11, 17}) {
			for (int x : new int[] {1, 10}) {
				b.f(x + (x == 1 ? 0 : 1), 1, z, x + 3, 1, z, SHELF);
				b.f(x + (x == 1 ? 0 : 1), 2, z, x + 3, 2, z, BARREL);
				b.f(x + (x == 1 ? 0 : 1), 3, z, x + 3, 3, z, SL_DARK);
			}
			b.f(1, T - 1, z, X - 1, T - 1, z, BEAM, 1);
			for (int x : new int[] {3, 7, 12}) {
				b.s(x, T - 2, z, CHAIN);
				if (x == 7) b.s(x, T - 3, z, HANG_LANTERN);
				else {
					b.s(x, T - 3, z, r.nextBoolean() ? COPPER_OLD : BEAM_LIGHT, 0);
				}
			}
		}
		for (int z : new int[] {8, 14}) {
			b.f(6, 1, z, 9, 1, z, TOP_DARK);
			b.s(7, 2, z, CANDLES);
		}
		crates(12, 1, 1, 2);
		gear(1.6, 5, 12, 0, 4, 40);
		shadow(11, 16, 14, 22);
		focus(8, 1, 11);
	}

	void bossHall() {
		shell(BLACKTILE, DEEPBRICK, CRIMSON, BRASS, DARKWOOD);
		b.checker(1, 1, X - 1, Z - 1, 0, 4, BLACKTILE, DEEPTILE);
		b.disc(16, 16, 9.5, 0, BRASS);
		b.disc(16, 16, 8.6, 0, CRIMSON);
		b.disc(16, 16, 3.5, 0, BRASS);
		// 柱の輪。陰に隠れて足踏みをかわす
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			int x = (int) Math.round(15.5 + Math.cos(a) * 11.5), z = (int) Math.round(15.5 + Math.sin(a) * 11.5);
			b.f(x, 1, z, x, T - 1, z, PILLAR);
			b.f(x, 1, z, x, 1, z, BRASS);
			b.s(x, 5, z, BULB);
			b.f(x, 6, z, x, 6, z, BRASS);
		}
		// 奥の玉座と、背負った大歯車
		b.f(11, 1, Z - 4, 20, 1, Z - 1, DARKWOOD);
		b.f(11, 1, Z - 5, 20, 1, Z - 5, ST_DARK, 2);
		b.f(14, 2, Z - 2, 17, 6, Z - 1, CRIMSON);
		b.f(15, 2, Z - 3, 16, 2, Z - 3, ST_DARK, 2);
		b.f(14, 7, Z - 2, 17, 7, Z - 1, BRASS);
		gear(16, 9, Z - 0.6, 2, 11, 14);
		gear(6, 9, Z - 0.6, 2, 6, -26);
		gear(26, 9, Z - 0.6, 2, 6, -26);
		coffer(BEAM, 7);
		pilasters(DEEPBRICK, BRASS, null);
		b.chandelier(16, 9, 16, 5, T);
		b.f(1, 9, 6, 1, 9, Z - 6, BEAM, 0);
		focus(16, 1, 16);
	}

	// ===== 地下 =====

	void cistern() {
		shell(STONEBRICK, MOSSBRICK, STONEBRICK, TUFF, STONEBRICK);
		b.f(3, 0, 3, X - 3, 0, Z - 3, WATER);
		// 十字の渡りと柱の森
		b.f(1, 0, 10, X - 1, 0, 13, STONEBRICK);
		b.f(14, 0, 1, 17, 0, Z - 1, STONEBRICK);
		for (int x = 6; x < X; x += 6) for (int z = 5; z < Z; z += 6) {
			if (x >= 14 && x <= 17 || z >= 10 && z <= 13) continue;
			b.f(x, 0, z, x + 1, 6, z + 1, r.nextInt(3) == 0 ? MOSSBRICK : STONEBRICK);
			b.ring(x - 1, z - 1, x + 2, z + 2, 6, TOP_STONE);
			b.s(x, 3, z, BULB);
		}
		// 天井近くの点検路（石棚）は人形から見えない近道
		b.f(1, 0, 1, X - 1, 0, 2, STONEBRICK);
		for (int i = 0; i < 12; i++) {
			int x = 4 + r.nextInt(X - 7), z = 4 + r.nextInt(Z - 7);
			if (b.get(x, 0, z) == WATER && b.get(x, 1, z) == AIR) b.s(x, 1, z, LILY);
		}
		for (int[] l : new int[][] {{15, 5}, {16, 18}, {5, 11}, {26, 12}}) b.s(l[0], 6, l[1], HANG_LANTERN);
		pilasters(MOSSBRICK, STONEBRICK, null);
		shadow(X - 5, 3, X - 1, 8);
		focus(19, 1, 12);
	}

	void sluice() {
		shell(STONEBRICK, MOSSBRICK, DEEPBRICK, COPPER_GREEN, STONEBRICK);
		vault(DEEPBRICK);
		// 中央を貫く水路と水門の歯車
		b.f(9, 0, 1, 14, 0, Z - 1, WATER);
		for (int z : new int[] {4, 11}) {
			b.f(9, 0, z, 14, 0, z, GRATE);
			b.f(9, 0, z + 1, 14, 0, z + 1, GRATE);
		}
		for (int z : new int[] {1, Z - 1}) {
			b.f(8, 1, z, 15, 5, z, COPPER_GREEN);
			b.f(10, 1, z, 13, 3, z, BARS);
		}
		b.f(8, 1, 7, 8, 5, 7, COPPER_GREEN);
		b.f(15, 1, 7, 15, 5, 7, COPPER_GREEN);
		b.f(8, 5, 7, 15, 5, 7, COPPER_GREEN);
		b.f(9, 3, 7, 14, 4, 7, IRON);
		gear(12, 5, 6.4, 2, 4, 20);
		gear(8.6, 5.2, 6.2, 2, 3, -26);
		for (int[] l : new int[][] {{4, 7}, {19, 7}}) b.s(l[0], 5, l[1], HANG_LANTERN);
		b.s(4, 6, 7, CHAIN);
		b.s(19, 6, 7, CHAIN);
		crates(2, 6, 1, 2);
		crates(20, 8, 1, 2);
		focus(5, 1, 8);
	}

	void cellar() {
		shell(PARQUET, BRICK, BRICK, PILLAR, BRICK);
		b.f(1, 0, 1, X - 1, 0, Z - 1, r.nextBoolean() ? SPRUCE : ANDESITE);
		vault(BRICK);
		for (int z : new int[] {6, 9}) {
			b.f(3, 1, z, 6, 2, z, BARREL);
			b.f(9, 1, z, 12, 2, z, BARREL);
			b.f(3, 3, z, 4, 3, z, r.nextBoolean() ? BARREL : AIR);
		}
		// 隅に積んだ大樽、瓶棚、試し飲みの卓
		for (int[] c : new int[][] {{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
			b.f(c[0], 1, c[1], c[0] + 1, 2, c[1] + 1, BARREL);
			b.s(c[0] + r.nextInt(2), 3, c[1] + r.nextInt(2), r.nextBoolean() ? CANDLES : BARREL);
		}
		b.f(7, 1, 1, 8, 3, 1, SHELF);
		b.f(7, 1, 14, 8, 3, 14, SHELF);
		b.f(3, 4, 7, 12, 4, 7, BEAM, 1);
		b.f(3, 4, 8, 12, 4, 8, BEAM, 1);
		b.s(7, 1, 7, TOP_DARK);
		b.s(8, 1, 7, TOP_DARK);
		b.s(7, 2, 7, CANDLES);
		b.f(7, 5, 3, 7, 5, 12, TOP_DARK);
		b.s(7, 6, 7, CHAIN);
		b.s(7, 5, 7, HANG_LANTERN);
		b.s(8, 6, 4, HANG_LANTERN);
		b.s(8, 6, 11, HANG_LANTERN);
		b.s(1, 1, 7, CAULDRON);
		b.s(X - 1, 1, 8, CAULDRON);
		focus(8, 1, 11);
	}

	// ===== 宝物庫 =====

	void treasury(Mat paper) {
		switch (stage) {
			case MANSION -> {
				shell(BLACKTILE, DEEPBRICK, paper, BRASS, BLACKTILE);
				pilasters(DEEPBRICK, BRASS, null);
			}
			// 鋳造所：鉄板を鋲で留めた金庫
			case FOUNDRY -> {
				shell(BLACKTILE, IRON, RUST, BRASS, SOOT);
				pilasters(CHISEL, IRON, TOP_SOOT);
				for (int x = 3; x < X; x += 4) for (int z : new int[] {0, Z}) for (int y = 4; y < T - 1; y += 2) b.s(x, y, z, SMOOTH);
			}
			// 停車場：白い琺瑯の金庫車
			case STATION -> {
				shell(BLACKTILE, PAINT, ENAMEL, BRASS, PAINT);
				pilasters(PAINT, BRASS, TOP_PAINT);
				for (int z = 3; z < Z; z += 4) for (int x : new int[] {0, X}) b.f(x, 5, z, x, 5, z + 1, SKY);
			}
		}
	}

	void hoard(int x, int z) {
		b.s(x, 1, z, BRASS);
		if (r.nextBoolean()) b.s(x, 2, z, r.nextBoolean() ? GOLD_CARPET : CANDLES);
	}

	/** 光の糸。跳ぶ・かがむ・待つで抜ける。 */
	void vaultBeam() {
		treasury(NAVY);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, BLACKTILE, NAVY);
		// 糸を出す真鍮の柱
		double[][] beams = {{6.5, 1.35, 0, 1}, {9.5, 2.75, 0, 1}, {12.5, 1.0, 1.7, 1}, {15.5, 1.35, 0, 1}, {15.5, 3.1, 0, 1}, {18, 1.6, 3, 2}};
		int i = 0;
		for (double[] m : beams) {
			gadget(Kind.BEAM, 8, m[1], m[0], 0, 14, 1, m[2], (int) m[3], i++ * 25);
			int z = (int) m[0];
			for (int x : new int[] {1, X - 1}) {
				b.f(x, 1, z, x, 4, z, BRASS);
				b.s(x, 5, z, BULB);
			}
		}
		b.f(4, 1, Z - 2, 11, 1, Z - 1, DARKWOOD);
		b.f(4, 1, Z - 3, 11, 1, Z - 3, SL_DARK);
		hoard(3, Z - 1);
		hoard(12, Z - 1);
		for (int x : new int[] {5, 10}) b.s(x, T - 1, Z - 3, HANG_LANTERN);
		b.s(8, T - 1, 3, HANG_LANTERN);
		b.s(7, T - 1, 12, HANG_LANTERN);
		focus(8, 2, Z - 2);
	}

	/** 音で起きる床。絨毯の飛び石は静か、板は鳴く。 */
	void vaultBell() {
		treasury(CRIMSON);
		b.f(1, 0, 5, X - 1, 0, Z - 1, SPRUCE);
		for (int x = 1; x < X; x++) for (int z = 5; z < Z; z++) if ((x + z) % 5 == 0) b.s(x, 0, z, BEAM_LIGHT, 1);
		// 静かに歩ける絨毯の道（種で曲がる）
		int x = 5 + r.nextInt(3);
		for (int z = 5; z <= 10; z++) {
			b.f(x, 1, z, x + 1, 1, z, RED_CARPET);
			int nx = Math.max(3, Math.min(18, x + (z % 2 == 0 ? 3 : 2)));
			if (z < 10) b.f(x, 1, z, nx + 1, 1, z, RED_CARPET);
			x = nx;
		}
		// 鈴を抱いて眠る人形の壁龕
		for (int nx : new int[] {4, 9, 14, 19}) {
			b.f(nx, 1, Z - 1, nx, 1, Z - 1, COPPER_OLD);
			b.f(nx, 2, Z - 1, nx, 2, Z - 1, CHISEL);
			b.s(nx, 5, Z - 2, CHAIN);
			b.s(nx, 6, Z - 2, CHAIN);
			b.s(nx, 4, Z - 2, HANG_LANTERN);
		}
		// 天蓋の幕と、鈴を吊った梁
		for (int bx : new int[] {6, 12, 17}) {
			b.f(bx, T - 1, 5, bx, T - 1, Z - 1, BEAM, 0);
			for (int z = 6; z < Z - 1; z += 3) b.s(bx, T - 2, z, GILT);
		}
		for (int z = 5; z <= 12; z += 7) b.f(2, 1, z, 2, 4, z, CRIMSON);
		b.f(1, 5, 5, 2, 5, 12, CRIMSON);
		b.f(X - 5, 1, 9, X - 3, 1, 11, DARKWOOD);
		b.f(X - 6, 1, 9, X - 6, 1, 11, SL_DARK);
		hoard(X - 1, 12);
		hoard(X - 1, 8);
		for (int lx : new int[] {5, 12}) b.s(lx, T - 1, 3, HANG_LANTERN);
		focus(X - 4, 2, 10);
	}

	/** 回る刃の縦穴。壁の段を登って最上段の宝へ。 */
	void vaultBlade() {
		treasury(TEAL);
		// 底は浅い水（落ちても痛くない）
		b.f(5, 0, 5, 10, 0, 10, WATER);
		// 壁ぞいに登る段（一周で8＋8）
		b.f(1, 0, 1, X - 1, 0, 3, BLACKTILE);
		for (int turn = 0; turn < 2; turn++) {
			int y = turn * 8;
			b.flight(X - 3, 3, 2, 3, y + 1, 4, ST_DEEP, null);
			b.f(X - 3, y + 4, 7, X - 1, y + 4, Z - 1, TUFF);
			b.flight(X - 4, Z - 3, 3, 3, y + 5, 4, ST_DEEP, null);
			b.f(1, y + 8, Z - 3, 7, y + 8, Z - 1, TUFF);
			b.f(1, y + 8, 1, 3, y + 8, Z - 1, TUFF);
			if (turn == 0) b.f(1, y + 8, 1, X - 1, y + 8, 3, TUFF);
			else b.f(1, y + 8, 1, X - 1, y + 8, 7, TUFF);
		}
		b.f(4, 17, 8, X - 1, 17, 8, BARS);
		gadget(Kind.BLADE, 8, 6.2, 8, 1, 6.6, 70, 0, 1, 0);
		gadget(Kind.BLADE, 8, 10.2, 8, 1, 6.6, -80, 0, 1, 45);
		gadget(Kind.BLADE, 8, 14.4, 8, 1, 6.6, 95, 0, 1, 90);
		b.f(8, 1, 8, 8, T - 1, 8, CHAIN);
		for (int y : new int[] {3, 11, 19}) for (int[] c : new int[][] {{0, 8}, {X, 8}, {8, Z}}) b.s(c[0], y + 1, c[1], BULB);
		b.f(X - 3, 17, 1, X - 1, 17, 2, DARKWOOD);
		hoard(X - 1, 1);
		b.s(X - 1, 1, 1, DEEPBRICK);
		b.s(X - 1, 18, 1, BRASS);
		focus(X - 4, 17, 4);
	}

	/** 影踏み。市松の床が交互に光る。 */
	void vaultGlow() {
		treasury(ROSEWOOD);
		for (int x = 1; x < X; x++) for (int z = 4; z <= 11; z++) b.s(x, 0, z, (x / 2 + z / 2) % 2 == 0 ? GLOW : GLOW_OFF);
		b.f(1, 0, 12, X - 1, 0, Z - 1, BLACKTILE);
		// 視界を切る硝子の屏風
		for (int px : new int[] {6, 13, 18}) {
			b.f(px, 1, 7, px, 3, 8, AMBER);
			b.f(px, 0, 7, px, 0, 8, BRASS);
		}
		for (int i = 2; i < X - 1; i += 5) hoard(i, Z - 1);
		for (int lx : new int[] {4, 12, 19}) b.s(lx, T - 1, 2, HANG_LANTERN);
		for (int lx : new int[] {8, 16}) b.s(lx, T - 1, 13, HANG_LANTERN);
		focus(12, 1, 13);
	}
}
