package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;

/** 雲上の停車場の部屋（MC非依存）。白い琺瑯と深緑の鉄骨。空の下の部屋は床の高さが 8、雲の面が 2。 */
final class StationArt extends RoomArt {
	/** 空の下の部屋の床。 */
	private static final int F = 8;
	private static final int CLOUDS = 2;

	StationArt(Brush b, int room) {
		super(b, room, Stage.STATION);
	}

	@Override
	void draw(RoomKind kind) {
		switch (kind) {
			case S_GATE -> gate();
			case S_DOME -> dome();
			case S_PLATFORM -> platform();
			case S_YARD -> yard();
			case S_BRIDGE -> bridge();
			case S_TERRACE -> terrace();
			case S_TURNTABLE -> turntable();
			case S_SIGNAL -> signal();
			case S_LIFT -> lifts();
			case S_MILL -> mill();
			case S_SHED -> shed();
			case S_OVERPASS -> overpass();
			case S_SLEEPER -> sleeper();
			case S_DINER -> diner();
			case S_BAGGAGE -> baggage();
			case S_CAFE -> cafe();
			case S_CONTROL -> control();
			case S_MAIL -> mail();
			case S_LAMP -> lamps();
			case S_MASTER -> master();
			case S_CLOCK -> clocks();
			case S_WORK -> bench();
			case S_BOSS -> lair();
			default -> super.draw(kind);
		}
	}

	// ===== 部品 =====

	/** 琺瑯の壁に深緑の腰板。天井の中央は硝子の帯。 */
	private void hall(Mat floor, Mat inlay, Mat paper) {
		shell(floor, PAINT, paper, BRASS, PAINT);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, floor, inlay);
		b.ring(1, 1, X - 1, Z - 1, 0, PAINT);
		for (int x = 0; x <= X; x += 8) for (int z : new int[] {0, Z}) b.f(x, 1, z, x, T - 1, z, PAINT);
		for (int z = 0; z <= Z; z += 8) for (int x : new int[] {0, X}) b.f(x, 1, z, x, T - 1, z, PAINT);
	}

	private void skylight() {
		int c = b.D / 2;
		b.f(3, T, c - 3, X - 3, T, c + 2, GLASS);
		for (int x = 3; x <= X - 3; x += 4) b.f(x, T, c - 3, x, T, c + 2, PAINT);
	}

	/** 細い鉄骨のアーチを奥行き方向に並べる。 */
	private void ribs(int step) {
		for (int x = step / 2; x < X; x += step) for (int z = 1; z < Z; z++) {
			double u = Math.abs(z - Z / 2.0) / (Z / 2.0);
			int drop = (int) Math.round(Math.min(4, T - 6) * u * u);
			b.s(x, T - 1 - drop, z, PAINT);
			if (drop > 0 && z % 2 == 0) b.s(x, T - 1, z, IRONBARS);
		}
	}

	private void seat(int x, int z, int d, int n, int y) {
		for (int i = 0; i < n; i++) b.s(x + (d == 0 || d == 2 ? i : 0), y, z + (d == 0 || d == 2 ? 0 : i), ST_PAINT, d);
	}

	private void column(int x, int z, int y0, int y1) {
		b.f(x, y0, z, x, y1, z, PAINT);
		b.s(x, y0, z, BRASS);
		b.s(x, y1, z, BRASS);
	}

	/** 駅の柱時計（両面）。 */
	private void clockPost(int x, int z, int y) {
		b.f(x, y, z, x, y + 3, z, PAINT);
		for (int d = 0; d < 4; d++) b.s(x + Grid.DX[d], y + 4, z + Grid.DZ[d], WHITE);
		b.s(x, y + 4, z, PEARL);
		b.s(x, y + 5, z, BRASS);
	}

	private void trunk(int x, int z, int y) {
		Mat[] m = {BARREL, SPRUCE, CRIMSON, NAVY, HAY};
		int h = 1 + r.nextInt(2);
		b.f(x, y, z, x + 1, y, z, m[r.nextInt(m.length)]);
		if (h == 2) b.s(x + r.nextInt(2), y + 1, z, m[r.nextInt(m.length)]);
	}

	/** 雲の面と、床を支える橋脚。 */
	private void clouds() {
		b.f(0, CLOUDS, 0, X, CLOUDS, Z, CLOUD);
		for (int i = 0; i < b.W * b.D / 40; i++) {
			int x = 1 + r.nextInt(X - 4), z = 1 + r.nextInt(Z - 4);
			b.f(x, CLOUDS + 1, z, x + 1 + r.nextInt(3), CLOUDS + 1, z + 1 + r.nextInt(3), CLOUD);
		}
	}

	private void pier(int x, int z) {
		b.f(x, 1, z, x + 1, F - 1, z + 1, PAINT);
		for (int y = 3; y < F; y += 3) b.f(x, y, z, x + 1, y, z + 1, BRASS);
		b.f(x - 1, F - 1, z - 1, x + 2, F - 1, z + 2, TOP_PAINT);
	}

	private void deck(int x0, int z0, int x1, int z1, Mat m) {
		b.f(x0, F, z0, x1, F, z1, m);
	}

	private interface Pen {
		void put(int u, int y, int v, Mat m, int d);
	}

	/** 長さ方向 u・幅 v（0〜4）の車両を置く筆。d は 0=後ろ 1=右 2=前 3=左。 */
	private Pen pen(int x0, int z0, boolean alongX) {
		return (u, y, v, m, d) -> {
			if (alongX) b.s(x0 + u, y, z0 + v, m, d == 0 ? 3 : d == 2 ? 1 : d == 1 ? 2 : 0);
			else b.s(x0 + v, y, z0 + u, m, d == 0 ? 0 : d == 2 ? 2 : d);
		};
	}

	/**
	 * 貨車。y は地面の床の高さ。type 0=有蓋（中を通れる） 1=無蓋の石炭車 2=荷を積んだ平車 3=樽型。
	 * どれも幅5・床は地面より1段上。
	 */
	private void wagon(int x0, int z0, int len, boolean alongX, int y, int type) {
		Pen p = pen(x0, z0, alongX);
		Mat body = new Mat[] {CRIMSON, TEAL, OLIVE, NAVY, ROSEWOOD}[r.nextInt(5)];
		for (int u = 0; u < len; u++) for (int v = 0; v < 5; v++) {
			boolean wheel = (v == 0 || v == 4) && (u % (len - 3) == 1 || u % (len - 3) == 2 % (len - 3));
			p.put(u, y + 1, v, wheel ? BLACK : v == 0 || v == 4 ? SOOT : SPRUCE, 0);
		}
		int mid = len / 2;
		switch (type) {
			case 0 -> {
				for (int u = 0; u < len; u++) for (int v = 0; v < 5; v++) {
					boolean end = u == 0 || u == len - 1, side = v == 0 || v == 4;
					for (int h = 2; h <= 4; h++) {
						boolean door = side && u >= mid - 1 && u <= mid + 1 || end && v == 2 && h < 4;
						boolean rib = side && (end || u == mid - 2 || u == mid + 2);
						p.put(u, y + h, v, (end || side) && !door ? rib ? IRON : body : AIR, 0);
					}
					p.put(u, y + 5, v, side || end ? IRON : ENAMEL, 0);
				}
				for (int u = 1; u < len - 1; u++) p.put(u, y + 6, 2, SL_PAINT, 0);
				p.put(1, y + 2, 1, BARREL, 0);
				p.put(1, y + 3, 1, HAY, 0);
				p.put(len - 2, y + 2, 3, BARREL, 0);
				p.put(mid, y + 5, 2, BULB, 0);
			}
			case 1 -> {
				for (int u = 0; u < len; u++) for (int v = 0; v < 5; v++) {
					boolean edge = u == 0 || u == len - 1 || v == 0 || v == 4;
					p.put(u, y + 2, v, edge ? body : COAL, 0);
					p.put(u, y + 3, v, edge ? IRON : v == 2 && u > 1 && u < len - 2 ? COAL : AIR, 0);
				}
			}
			case 2 -> {
				for (int u = 1; u < len - 2; u += 3) {
					Mat m = new Mat[] {HAY, BARREL, COPPER, SPRUCE}[r.nextInt(4)];
					for (int i = 0; i < 2; i++) for (int v = 1; v < 4; v++) for (int h = 2; h <= 2 + (u + i) % 2; h++) p.put(u + i, y + h, v, m, 0);
				}
				for (int u : new int[] {0, len - 1}) for (int v : new int[] {0, 4}) p.put(u, y + 2, v, IRONBARS, 0);
			}
			default -> {
				for (int u = 0; u < len; u++) for (int v = 0; v < 5; v++) for (int h = 2; h <= 5; h++) {
					double q = Math.hypot(v - 2, h - 3.5);
					if (q < 2.3) p.put(u, y + h, v, u == 0 || u == len - 1 ? BRASS : u % 4 == 2 ? IRON : body == CRIMSON ? COPPER : COPPER_OLD, 0);
				}
				p.put(mid, y + 6, 2, BRASS, 0);
			}
		}
	}

	/** 機関車。前は u の大きい方。長さ15。 */
	private void loco(int x0, int z0, boolean alongX, int y) {
		Pen p = pen(x0, z0, alongX);
		for (int u = 0; u < 15; u++) for (int v = 0; v < 5; v++) p.put(u, y + 1, v, v == 0 || v == 4 ? u % 4 == 3 ? SOOT : BLACK : IRON, 0);
		// 運転台
		for (int u = 0; u < 5; u++) for (int v = 0; v < 5; v++) {
			boolean side = v == 0 || v == 4;
			p.put(u, y + 2, v, side && u != 1 && u != 2 ? OLIVE : AIR, 0);
			p.put(u, y + 3, v, side && u != 1 && u != 2 ? u == 3 ? GLASS : OLIVE : AIR, 0);
			p.put(u, y + 4, v, side && u != 1 && u != 2 ? OLIVE : AIR, 0);
			p.put(u, y + 5, v, side ? BRASS : OLIVE, 0);
		}
		// 罐
		for (int u = 5; u < 14; u++) for (int v = 0; v < 5; v++) for (int h = 2; h <= 6; h++) {
			double q = Math.hypot(v - 2, h - 4);
			if (q < 2.3) p.put(u, y + h, v, u == 13 ? q < 1.2 ? BRASS : SOOT : u % 3 == 1 ? BRASS : OLIVE, 0);
		}
		p.put(5, y + 3, 2, SHROOM, 0);
		p.put(4, y + 3, 2, IRONBARS, 0);
		for (int h = 7; h <= 9; h++) p.put(12, y + h, 2, h == 9 ? BRASS : SOOT, 0);
		p.put(9, y + 7, 2, BRASS, 0);
		p.put(7, y + 7, 2, CHISEL, 0);
		p.put(14, y + 4, 2, PEARL, 0);
		for (int v = 0; v < 5; v++) p.put(14, y + 2, v, v % 2 == 0 ? CRIMSON : AIR, 0);
		for (int s = 0; s < 2; s++) for (int u : new int[] {6, 10}) {
			double v = s == 0 ? -0.1 : 5.1;
			gear(alongX ? x0 + u : x0 + v, y + 2.2, alongX ? z0 + v : z0 + u, alongX ? 2 : 0, 3.4, 26);
		}
	}

	private void rails(int x0, int z0, int len, boolean alongX, int y) {
		for (int i = 0; i < len; i++) for (int v = 0; v < 5; v++) {
			int x = alongX ? x0 + i : x0 + v, z = alongX ? z0 + v : z0 + i;
			if (!b.get(x, y, z).standable()) continue;
			b.s(x, y, z, i % 3 == 1 ? DARKWOOD : BALLAST);
			if ((v == 1 || v == 3) && b.get(x, y + 1, z) == AIR) b.s(x, y + 1, z, RAILBAR, alongX ? 1 : 0);
		}
	}

	private void signalArm(int x, int z, int y, int h) {
		b.f(x, y, z, x, y + h, z, PAINT);
		b.f(x + 1, y + h, z, x + 3, y + h, z, CRIMSON);
		b.s(x + 3, y + h, z, WHITE);
		b.s(x, y + h - 1, z, BULB);
		b.s(x, y + h + 1, z, BRASS);
	}

	// ===== 大部屋 =====

	private void gate() {
		hall(TILE, CALCITE, ENAMEL);
		// 車止めの硝子扉（外へは開かない）
		b.f(6, 1, 0, 17, 11, 0, PAINT);
		for (int x = 7; x <= 16; x++) for (int y = 1; y <= 10; y++) if ((x - 7) % 5 != 4) b.s(x, y, 0, y > 7 && Math.abs(x - 11.5) + (y - 7) > 7 ? BRASS : y == 7 ? BRASS : SKY);
		b.disc(12, 7, 3.6, 0, BRASS);
		b.disc(12, 7, 2.9, 0, PAINT);
		b.f(11, 0, 6, 12, 0, 7, EXIT);
		// 切符売り場の島
		b.f(9, 1, 13, 14, 1, 15, PAINT);
		b.f(9, 2, 13, 14, 3, 15, GLASS);
		b.f(10, 2, 14, 13, 3, 14, AIR);
		for (int x : new int[] {9, 14}) for (int z : new int[] {13, 15}) b.f(x, 2, z, x, 3, z, BRASS);
		b.f(8, 4, 12, 15, 4, 16, SL_PAINT);
		b.f(10, 4, 13, 13, 4, 15, PEARL);
		clockPost(12, 14, 5);
		// 左右の階段と渡り廊下
		b.f(1, 8, 17, X - 1, 8, Z - 1, TILE);
		b.f(1, 7, 17, X - 1, 7, 17, TOP_PAINT);
		for (int s = 0; s < 2; s++) {
			int x = s == 0 ? 3 : X - 5;
			b.flight(x, 9, 2, 3, 1, 8, ST_PAINT, null);
			b.f(x, 9, 17, x + 2, 9, 17, AIR);
			for (int side : new int[] {x - 1, x + 3}) for (int i = 0; i < 8; i++) if (side > 0 && side < X && (side != x - 1 || s == 1) && (side != x + 3 || s == 0)) b.s(side, i + 2, 9 + i, BARS);
		}
		rail(6, 17, X - 6, 17, 9, BARS);
		rail(1, 17, 2, 17, 9, BARS);
		rail(X - 2, 17, X - 1, 17, 9, BARS);
		for (int x : new int[] {7, 16}) column(x, 17, 1, 7);
		// 壁の時刻表
		b.f(8, 11, Z, 15, 14, Z, BLACK);
		for (int x = 9; x <= 14; x++) for (int y = 12; y <= 13; y++) b.s(x, y, Z, r.nextInt(3) == 0 ? BULB : NAVY);
		skylight();
		ribs(8);
		for (int x : new int[] {6, 17}) {
			b.f(x, 11, 7, x, T - 1, 7, CHAIN);
			b.s(x, 10, 7, PEARL);
		}
		seat(9, 18, 0, 6, 1);
		trunk(19, 6, 1);
		trunk(4, 7, 1);
		trunk(18, 3, 1);
		for (int x : new int[] {8, 15}) b.s(x, 6, 18, HANG_LANTERN);
		focus(12, 1, 11);
	}

	/** 硝子の丸屋根の下の大広間。羅針の床と、四つ面の大時計。 */
	private void dome() {
		hall(TILE, ENAMEL, ENAMEL);
		// 15 から上は丸屋根。角は平らな屋根
		b.f(0, 16, 0, X, T, Z, AIR);
		for (int y = 15; y <= T; y++) for (int x = 0; x <= X; x++) for (int z = 0; z <= Z; z++) {
			if (inDome(x, y, z)) {
				b.s(x, y, z, AIR);
				continue;
			}
			boolean skin = y == 15;
			for (int d = 0; d < 6 && !skin; d++) skin = inDome(x + (d < 4 ? Grid.DX[d] : 0), y + (d == 4 ? 1 : d == 5 ? -1 : 0), z + (d < 4 ? Grid.DZ[d] : 0));
			if (!skin) continue;
			double a = Math.toDegrees(Math.atan2(z - 19.5, x - 19.5));
			double off = Math.abs(Math.IEEEremainder(a, 30)) / 57.3 * Math.hypot(x - 19.5, z - 19.5);
			b.s(x, y, z, y == 15 ? PAINT : off < 0.75 ? PAINT : y == 16 || y == 23 ? BRASS : GLASS);
		}
		// 羅針
		b.disc(20, 20, 11, 0, PAINT);
		b.disc(20, 20, 10.2, 0, TILE);
		for (int i = 0; i < 16; i++) {
			double a = Math.PI * i / 8, len = i % 4 == 0 ? 9.6 : i % 2 == 0 ? 7 : 4.5;
			for (double q = 2.5; q < len; q += 0.4) b.s((int) Math.floor(20 + Math.cos(a) * q), 0, (int) Math.floor(20 + Math.sin(a) * q), i % 4 == 0 ? BRASS : i % 2 == 0 ? NAVY : PAINT);
		}
		ledges(8, TILE, BARS, TOP_PAINT);
		climb(true, 9, 0, ST_PAINT, TILE, BARS);
		climb(false, Z - 9, 0, ST_PAINT, TILE, BARS);
		for (int i = 4; i <= 35; i++) if ((i - 4) % 8 == 0 || i == 35) for (int[] p : new int[][] {{i, 4}, {i, Z - 4}, {4, i}, {X - 4, i}}) if (!(i > 4 && i < 35 && (p[0] == 4 || p[0] == X - 4))) {
			column(p[0], p[1], 1, 7);
			b.s(p[0], 10, p[1], LANTERN);
		}
		// まん中の大時計。土台に腰掛け
		b.f(18, 1, 18, 21, 8, 21, PAINT);
		b.ring(17, 17, 22, 22, 1, SL_PAINT);
		b.f(17, 9, 17, 22, 14, 22, BRASS);
		for (int d = 0; d < 4; d++) for (int u = 0; u < 4; u++) for (int v = 0; v < 4; v++) {
			boolean hand = u == 1 && v >= 1 || v == 1 && u >= 1 && u < 3;
			Mat m = hand ? BLACK : (u == 0 || u == 3) && (v == 0 || v == 3) ? BRASS : PEARL;
			b.s(d == 1 ? 22 : d == 3 ? 17 : 18 + u, 10 + v, d == 2 ? 22 : d == 0 ? 17 : 18 + u, m);
		}
		b.f(19, 15, 19, 20, 17, 20, BRASS);
		b.s(19, 18, 19, PEARL);
		gear(20, 5, 17.2, 2, 5, 18);
		gear(20, 5, 22.8, 2, 5, -18);
		// 長椅子と荷物、旗
		for (int[] s : new int[][] {{10, 11}, {26, 11}, {10, 28}, {26, 28}}) {
			seat(s[0], s[1], 0, 4, 1);
			seat(s[0], s[1] + 1, 2, 4, 1);
			trunk(s[0] + 5, s[1], 1);
			lampPost(s[0] - 1, s[1], 1, 3, PAINT);
		}
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * (i + 0.5) / 3;
			int x = (int) Math.round(19.5 + Math.cos(a) * 12), z = (int) Math.round(19.5 + Math.sin(a) * 12);
			b.f(x, 20, z, x, 24, z, CHAIN);
			b.f(x, 15, z, x, 19, z, i % 2 == 0 ? NAVY : CRIMSON);
			b.s(x, 14, z, BRASS);
		}
		for (int[] l : new int[][] {{12, 20}, {27, 20}, {20, 12}, {20, 27}}) {
			b.f(l[0], 17, l[1], l[0], 24, l[1], CHAIN);
			b.s(l[0], 16, l[1], PEARL);
		}
		focus(20, 1, 13);
	}

	private boolean inDome(int x, int y, int z) {
		double q = Math.hypot(x - 19.5, z - 19.5) / 19.2, h = (y - 14.5) / 15.4;
		return y >= 15 && y < T && q * q + h * h < 1;
	}

	/** 止まった貨物列車をはさむ2本のホーム。車両の中と屋根が抜け道になる。 */
	private void platform() {
		clouds();
		// 列車の下の道床と2本のホーム、両端の広場
		deck(1, 9, X - 1, 13, BALLAST);
		deck(1, 3, X - 1, 8, TILE);
		deck(1, 14, X - 1, 19, TILE);
		deck(1, 1, 5, Z - 1, TILE);
		deck(X - 5, 1, X - 1, Z - 1, TILE);
		b.f(6, F, 8, X - 6, F, 8, GILT);
		b.f(6, F, 14, X - 6, F, 14, GILT);
		// 扉への渡し板（すき間から雲へ落ちる）
		for (int x : new int[] {1, 17, 33}) deck(x, 1, x + 5, 2, SPRUCE);
		for (int x : new int[] {9, 25}) deck(x, 20, x + 5, Z - 1, SPRUCE);
		rails(1, 9, X - 1, true, F);
		wagon(6, 9, 9, true, F, 0);
		wagon(17, 9, 7, true, F, 1 + r.nextInt(3));
		wagon(26, 9, 9, true, F, 0);
		// ホームの屋根：片持ちの鉄骨と硝子
		for (int s = 0; s < 2; s++) {
			int post = s == 0 ? 5 : 17, z0 = s == 0 ? 3 : 14, z1 = s == 0 ? 8 : 20;
			for (int x = 4; x < X; x += 8) {
				column(x, post, F + 1, F + 6);
				b.f(x, F + 7, z0, x, F + 7, z1, PAINT);
				b.f(x, F + 6, post - 1, x, F + 6, post + 1, BRASS);
				b.s(x, F + 4, post + 1, HANG_LANTERN);
				b.s(x, F + 5, post + 1, TOP_PAINT);
			}
			for (int x = 1; x < X; x++) if (x % 8 != 4) b.f(x, F + 7, z0, x, F + 7, z1, x % 8 == 0 ? PAINT : GLASS);
			b.f(1, F + 7, s == 0 ? z1 : z0, X - 1, F + 7, s == 0 ? z1 : z0, BRASS);
			for (int x : new int[] {8, 22}) seat(x, post, s == 0 ? 0 : 2, 4, F + 1);
			trunk(s == 0 ? 14 : 30, post, F + 1);
			clockPost(s == 0 ? 29 : 13, post, F + 1);
		}
		b.f(6, F + 1, 2, 16, F + 1, 2, BARS);
		b.f(23, F + 1, 2, 32, F + 1, 2, BARS);
		b.f(6, F + 1, 20, 8, F + 1, 20, BARS);
		b.f(31, F + 1, 20, 33, F + 1, 20, BARS);
		for (int x = 4; x < X; x += 10) for (int z : new int[] {5, 11, 17}) pier(x, z);
		// 風：ホームの外から屋根へ
		gadget(Kind.GUST, 20, CLOUDS, 21.5, 1, 15, 1, 0, 1, 0);
		signalArm(37, 7, F + 1, 7);
		focus(16, F + 1, 16);
	}

	/** 3本の線路に、形の違う貨車が並ぶ。 */
	private void yard() {
		clouds();
		deck(1, 1, X - 1, Z - 1, BALLAST);
		// 継ぎ目の抜けた所は雲
		b.f(10, F, 15, 12, F, 23, AIR);
		b.f(20, F, 9, 21, F, 14, AIR);
		b.f(20, F, 25, 21, F, 31, AIR);
		b.f(10, F, 18, 12, F, 19, SPRUCE);
		b.f(19, F, 11, 21, F, 12, SPRUCE);
		b.f(19, F, 27, 21, F, 28, SPRUCE);
		int i = 0;
		for (int x : new int[] {5, 14, 22}) {
			rails(x, 1, Z - 1, false, F);
			for (int z : new int[] {5, 16, 27}) {
				if (r.nextInt(6) > 0 || i % 3 == 0) wagon(x, z, 9, false, F, i % 3 == 0 ? 0 : 1 + r.nextInt(3));
				i++;
			}
		}
		// 給水の塔と信号
		b.f(28, F + 1, 17, 29, F + 7, 18, PAINT);
		b.disc(29, 18, 2.6, F + 8, SPRUCE);
		for (int y = 9; y <= 11; y++) b.disc(29, 18, 2.6, F + y, y == 10 ? BRASS : SPRUCE);
		b.disc(29, 18, 1.6, F + 12, PAINT);
		b.f(24, F + 8, 18, 26, F + 8, 18, COPPER);
		signalArm(2, 6, F + 1, 6);
		signalArm(11, 33, F + 1, 6);
		signalArm(2, 20, F + 1, 7);
		for (int[] l : new int[][] {{12, 4}, {3, 14}, {28, 8}, {12, 27}, {3, 31}, {28, 31}, {20, 20}}) lampPost(l[0], l[1], F + 1, 4, PAINT);
		// 上を渡る点検の橋
		b.f(3, F + 9, 20, 27, F + 9, 21, GRATE);
		b.f(3, F + 10, 19, 27, F + 10, 19, BARS);
		for (int x : new int[] {3, 27}) b.f(x, F + 1, 21, x, F + 8, 21, PAINT);
		b.f(4, F + 1, 21, 4, F + 9, 21, LADDER, 1);
		for (int x : new int[] {6, 15, 24}) for (int z : new int[] {6, 20, 33}) pier(x, z);
		trunk(12, 8, F + 1);
		trunk(19, 34, F + 1);
		focus(20, F + 1, 18);
	}

	/** 雲海を渡る長い鉄橋。弓なりの骨組みの上も歩ける。 */
	private void bridge() {
		clouds();
		deck(1, 1, 7, Z - 1, TILE);
		deck(X - 7, 1, X - 1, Z - 1, TILE);
		deck(8, 5, X - 8, 10, SPRUCE);
		rails(8, 5, X - 15, true, F);
		b.f(8, F, 10, X - 8, F, 10, SPRUCE);
		for (int z : new int[] {4, 11}) {
			b.f(8, F, z, X - 8, F, z, PAINT);
			int last = 0;
			for (int x = 7; x <= X - 7; x++) {
				double u = (x - X / 2.0) / (X / 2.0 - 7);
				int h = F + 2 + (int) Math.round(12 * (1 - u * u));
				b.s(x, h, z, PAINT);
				if (last > 0) for (int y = Math.min(h, last); y <= Math.max(h, last); y++) b.s(x, y, z, PAINT);
				last = h;
				if (x % 5 == 3) b.f(x, F + 1, z, x, h - 1, z, PAINT);
				else if (x > 7 && x < X - 7) {
					int k = Math.floorMod(x - 3, 5), y = F + 1 + k * 2;
					if (y < h) b.f(x, y, z, x, Math.min(h - 1, y + 1), z, RUST);
					b.s(x, F + 1, z, BARS);
				}
				if (x % 10 == 3) {
					b.f(x, h, 4, x, h, 11, PAINT);
					b.s(x, h - 1, 7, CHAIN);
					b.s(x, h - 2, 7, HANG_LANTERN);
				}
			}
		}
		// 置き去りの手漕ぎ車と、落ちた枕木のすき間
		b.f(20, F, 6, 21, F, 7, AIR);
		b.f(31, F, 8, 32, F, 9, AIR);
		b.f(26, F + 1, 6, 28, F + 1, 8, SL_DARK);
		b.s(27, F + 2, 7, BRASS);
		// 橋の外の風で弓の頂へ
		gadget(Kind.GUST, 24, CLOUDS, 13.5, 1, 24, 1, 0, 1, 0);
		gadget(Kind.GUST, 12, CLOUDS, 2.5, 1, 18, 1, 0, 1, 0);
		for (int x : new int[] {3, 14, 23, 33, 43}) for (int z : new int[] {5, 9}) pier(x, z);
		for (int x : new int[] {2, X - 2}) lampPost(x, 7, F + 1, 4, PAINT);
		signalArm(6, 2, F + 1, 8);
		seat(3, 13, 2, 3, F + 1);
		trunk(42, 3, F + 1);
		clockPost(43, 7, F + 1);
		focus(38, F + 1, 7);
	}

	/** 丸い見晴らし台。まん中の穴から風が吹き上げる。 */
	private void terrace() {
		clouds();
		b.disc(12, 12, 10.4, F, TILE);
		b.disc(12, 12, 9.4, F, ENAMEL);
		b.disc(12, 12, 7.4, F, PAINT);
		b.disc(12, 12, 6.6, F, TILE);
		deck(9, 1, 14, Z - 1, TILE);
		deck(1, 9, X - 1, 14, TILE);
		b.disc(12, 12, 3.4, F, BRASS);
		b.disc(12, 12, 2.5, F, AIR);
		gadget(Kind.GUST, 12, CLOUDS, 12, 1, 19, 1, 0, 1, 0);
		for (int i = 0; i < 40; i++) {
			double a = Math.PI * i / 20;
			int x = (int) Math.floor(12 + Math.cos(a) * 9.9), z = (int) Math.floor(12 + Math.sin(a) * 9.9);
			if (x >= 9 && x <= 14 || z >= 9 && z <= 14) continue;
			b.s(x, F + 1, z, BARS);
		}
		// 上の輪の足場（風で上がる）と帆布の日よけ
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) {
			double q = Math.hypot(x - 11.5, z - 11.5);
			if (q > 6.2 && q <= 8.2) b.s(x, F + 8, z, SPRUCE);
			if (q > 8.2 && q <= 10.6) b.s(x, F + 7, z, (int) Math.floor(Math.toDegrees(Math.atan2(z - 11.5, x - 11.5) + Math.PI) / 15) % 2 == 0 ? WHITE : TEAL);
		}
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			int x = (int) Math.round(11.5 + Math.cos(a) * 7.5), z = (int) Math.round(11.5 + Math.sin(a) * 7.5);
			column(x, z, F + 1, F + 7);
			if (i % 2 == 0) {
				b.s(x, F + 9, z, LANTERN);
				gadget(Kind.SAIL, x + 0.5, F + 11.5, z + 0.5, 2, 3, 120 + i * 10, 0, 1, 0);
				b.f(x, F + 9, z, x, F + 11, z, PAINT);
			}
		}
		for (int[] s : new int[][] {{6, 5}, {16, 18}}) seat(s[0], s[1], s[1] < 12 ? 0 : 2, 2, F + 1);
		// 望遠鏡
		b.f(18, F + 1, 6, 18, F + 2, 6, BRASS);
		b.s(19, F + 3, 5, COPPER);
		b.s(18, F + 3, 6, COPPER_GREEN);
		for (int[] p : new int[][] {{5, 11}, {17, 11}, {11, 5}, {11, 17}}) pier(p[0], p[1]);
		focus(17, F + 1, 12);
	}

	/** 機関車を載せて回す円い台。 */
	private void turntable() {
		clouds();
		b.disc(16, 16, 15.4, F, TILE);
		deck(1, 9, 5, 14, TILE);
		deck(9, 1, 14, 5, TILE);
		deck(17, Z - 5, 22, Z - 1, TILE);
		deck(X - 5, 17, X - 1, 22, TILE);
		b.disc(16, 16, 11.4, F, AIR);
		b.disc(16, 16, 11.4, F - 1, BALLAST);
		b.disc(16, 16, 10.4, F - 1, STONEBRICK);
		b.disc(16, 16, 3, F - 1, BRASS);
		for (int i = 0; i < 72; i++) {
			double a = Math.PI * i / 36;
			int x = (int) Math.floor(16 + Math.cos(a) * 9), z = (int) Math.floor(16 + Math.sin(a) * 9);
			b.s(x, F, z, RAILBAR, Math.abs(Math.cos(a)) > 0.7 ? 0 : 1);
		}
		// 回る桁の上に機関車
		b.f(5, F, 13, 26, F, 18, SPRUCE);
		b.f(5, F, 13, 26, F, 13, PAINT);
		b.f(5, F, 18, 26, F, 18, PAINT);
		loco(8, 13, true, F);
		for (int x : new int[] {5, 26}) for (int z : new int[] {12, 19}) if (b.get(x, F, z) == AIR) b.s(x, F, z, ST_PAINT, z == 12 ? 2 : 0);
		// 外周の街灯と操作の小屋
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			lampPost((int) Math.floor(16 + Math.cos(a) * 13.6), (int) Math.floor(16 + Math.sin(a) * 13.6), F + 1, 4, PAINT);
		}
		b.f(22, F + 1, 4, 25, F + 1, 6, PAINT);
		b.f(22, F + 2, 4, 25, F + 3, 6, GLASS);
		b.f(23, F + 1, 5, 24, F + 3, 5, AIR);
		b.f(22, F + 4, 4, 25, F + 4, 6, SL_PAINT);
		b.s(23, F + 4, 5, PEARL);
		signalArm(6, 24, F + 1, 7);
		for (int[] p : new int[][] {{5, 5}, {24, 5}, {5, 24}, {24, 24}, {15, 15}}) if (b.get(p[0], F, p[1]).standable() || p[0] == 15) b.f(p[0], 1, p[1], p[0] + 1, F - 2, p[1] + 1, PAINT);
		gadget(Kind.GUST, 2.5, CLOUDS, 28.5, 1, 16, 1, 0, 1, 0);
		focus(13, F, 9);
	}

	/** 腕木の信号を束ねる塔。まん中の昇降台で上がれる。 */
	private void signal() {
		shell(TILE, PAINT, ENAMEL, BRASS, PAINT);
		// 上へ行くほど硝子が多い
		for (int y = 9; y < T; y++) for (int i = 2; i < X - 1; i++) if (y % 8 != 0 && y % 8 != 7 && i % 4 != 0 && (y > 20 || i % 8 < 4))
			for (int[] p : new int[][] {{i, 0}, {i, Z}, {0, i}, {X, i}}) b.s(p[0], y, p[1], y > 30 ? SKY : GLASS);
		spiral(2, ST_PAINT, TILE, BARS, TOP_PAINT, LANTERN);
		b.disc(12, 12, 6.4, 0, NAVY);
		b.disc(12, 12, 5.6, 0, TILE);
		b.f(10, 0, 10, 13, 0, 13, BRASS);
		// 昇降台と、4階へ渡る板
		gadget(Kind.LIFT, 12, 0.94, 12, 1, 3.6, 1, 16, 1, 0);
		b.f(10, 16, 4, 13, 16, 9, GRATE);
		b.f(10, 17, 3, 13, 17, 3, AIR);
		b.f(9, 17, 4, 9, 17, 9, BARS);
		b.f(14, 17, 4, 14, 17, 9, BARS);
		for (int x : new int[] {9, 14}) for (int z : new int[] {9, 14}) b.f(x, 1, z, x, 22, z, PAINT);
		b.ring(9, 9, 14, 14, 22, BRASS);
		gear(12, 23.6, 12, 1, 5, 40);
		// 壁の信号の腕と、てこの列
		for (int i = 0; i < 5; i++) {
			int y = 11 + i * 5;
			b.f(X - 5 - i % 2, y, 6, X - 3, y, 6, i % 2 == 0 ? CRIMSON : BRASS);
			b.s(X - 6 - i % 2, y, 6, WHITE);
		}
		b.f(X - 2, 9, 6, X - 2, T - 5, 6, CHAIN);
		for (int x = 7; x <= 16; x += 2) if (x < 10 || x > 13) {
			b.s(x, 1, 5, PAINT);
			b.s(x, 2, 5, x % 4 == 3 ? ROD : IRONBARS);
		}
		// 塔の灯
		b.f(10, T - 4, 10, 13, T - 1, 13, GLASS);
		b.f(11, T - 3, 11, 12, T - 2, 12, PEARL);
		for (int d = 0; d < 4; d++) b.f(12 + Grid.DX[d] * 3, T - 4, 12 + Grid.DZ[d] * 3, 12 + Grid.DX[d] * 9, T - 4, 12 + Grid.DZ[d] * 9, PAINT);
		for (int[] l : new int[][] {{7, 7}, {16, 16}, {7, 16}}) b.s(l[0], 1, l[1], LANTERN);
		focus(12, 1, 17);
	}

	/** 3階ぶんの荷さばき。2台の昇降台が上下する。 */
	private void lifts() {
		hall(TILE, BALLAST, ENAMEL);
		ledges(8, SPRUCE, BARS, TOP_PAINT);
		ledges(16, SPRUCE, BARS, TOP_PAINT);
		climb(true, 9, 0, ST_PAINT, SPRUCE, BARS);
		climb(false, 21, 8, ST_PAINT, SPRUCE, BARS);
		// 昇降台の枠
		int i = 0;
		for (int[] c : new int[][] {{12, 7, 8}, {12, 25, 16}}) {
			for (int x : new int[] {c[0] - 3, c[0] + 2}) for (int z : new int[] {c[1] - 2, c[1] + 1}) b.f(x, 1, z, x, T - 2, z, PAINT);
			b.ring(c[0] - 3, c[1] - 2, c[0] + 2, c[1] + 1, T - 2, BRASS);
			b.f(c[0] - 2, 0, c[1] - 2, c[0] + 1, 0, c[1] + 1, IRON);
			gadget(Kind.LIFT, c[0], 0.94, c[1], 1, 3.6, 1, c[2], 1, i++ * 90);
			gear(c[0], T - 3.4, c[1], 0, 3, 40);
			for (int y : new int[] {8, 16}) {
				int z = c[1] < 16 ? 4 : Z - 4;
				b.f(c[0] - 2, y + 1, z, c[0] + 1, y + 1, z, AIR);
			}
		}
		// 荷物の山と計り
		for (int[] p : new int[][] {{9, 13}, {13, 16}, {9, 19}}) {
			trunk(p[0], p[1], 1);
			trunk(p[0], p[1] + 1, 1);
		}
		b.f(16, 1, 15, 17, 1, 16, BRASS);
		for (int[] p : new int[][] {{1, 8}, {21, 26}, {9, 1}, {13, Z - 1}}) for (int y : new int[] {9, 17}) trunk(p[0], p[1], y);
		for (int z : new int[] {4, 16, Z - 4}) for (int x : new int[] {4, X - 4}) b.f(x, 1, z, x, T - 1, z, PAINT);
		skylight();
		ribs(8);
		for (int y : new int[] {6, 14, 22}) for (int[] l : new int[][] {{2, 16}, {21, 13}, {8, 16}}) b.s(l[0], y, l[1], y == 22 ? PEARL : HANG_LANTERN);
		for (int[] l : new int[][] {{2, 16}, {21, 13}, {8, 16}}) b.f(l[0], 23, l[1], l[0], T - 1, l[1], CHAIN);
		focus(14, 1, 12);
	}

	/** 大風車を回す風の通り道。吹き上げに乗って上がる。 */
	private void mill() {
		shell(TILE, PAINT, CALCITE, BRASS, PAINT);
		for (int y = 9; y < T; y++) if (y % 8 != 0) for (int i = 5; i <= 18; i++) for (int[] p : new int[][] {{i, 0}, {i, Z}, {0, i}, {X, i}})
			if (y > 17 && i % 5 != 0) b.s(p[0], y, p[1], GLASS);
		spiral(1, ST_PAINT, SPRUCE, BARS, TOP_PAINT, LANTERN);
		b.disc(12, 12, 6.6, 0, PAINT);
		b.disc(12, 12, 5.6, 0, SMOOTH);
		b.disc(12, 12, 2.4, 0, IRON);
		b.f(11, 0, 11, 12, 0, 12, GRATE);
		gadget(Kind.GUST, 12, 1, 12, 1, 22, 1, 0, 1, 0);
		// 縦に3段の風車と、柱を貫く歯車
		gadget(Kind.SAIL, 12, 26, 12, 1, 15, 60, 0, 1, 0);
		gadget(Kind.SAIL, 12, 22, 5, 2, 7, 90, 0, 1, 0);
		gadget(Kind.SAIL, 12, 22, Z - 4, 2, 7, -90, 0, 1, 0);
		b.f(1, 28, 12, X - 1, 28, 12, PAINT);
		b.f(12, 28, 1, 12, 28, Z - 1, PAINT);
		b.f(12, 27, 12, 12, 27, 12, BRASS);
		gear(6, 11, 21, 2, 5, 40);
		gear(18, 10, 3, 2, 5, -40);
		// 粉でなく、風を袋に詰めている
		for (int[] p : new int[][] {{8, 5}, {17, 7}, {6, 17}, {17, 17}}) {
			b.f(p[0], 1, p[1], p[0] + 1, 2, p[1], WHITE);
			b.s(p[0], 3, p[1], WHITE);
		}
		for (int[] l : new int[][] {{7, 7}, {16, 16}, {7, 16}, {16, 7}}) {
			b.f(l[0], 13, l[1], l[0], 27, l[1], CHAIN);
			b.s(l[0], 12, l[1], HANG_LANTERN);
		}
		focus(12, 1, 17);
	}

	private void shed() {
		hall(BALLAST, TUFF, BRICK);
		rails(4, 9, X - 8, true, 0);
		// 線路の下の点検の溝（くぐれる）
		loco(17, 9, true, 0);
		wagon(6, 9, 9, true, 0, 1);
		// 整備の台と吊り上げ機
		b.f(8, 1, 4, 13, 1, 5, TOP_PAINT);
		b.s(9, 2, 4, CANDLES);
		b.f(20, 1, 18, 25, 1, 19, TOP_PAINT);
		b.s(22, 2, 18, BRASS);
		for (int z : new int[] {6, 17}) b.f(1, 12, z, X - 1, 12, z, PAINT);
		b.f(14, 13, 5, 14, 13, 18, BRASS);
		b.f(14, 9, 11, 14, 12, 11, CHAIN);
		gear(14, 8, 11.5, 2, 3, 30);
		// 壁ぞいの高い棚道
		b.f(2, 8, 20, X - 2, 8, Z - 1, GRATE);
		b.f(2, 9, 20, X - 2, 9, 20, BARS);
		b.f(1, 8, 20, 1, 8, Z - 1, GRATE);
		b.f(X - 1, 8, 20, X - 1, 8, Z - 1, GRATE);
		b.s(1, 9, 20, BARS);
		b.s(X - 1, 9, 20, BARS);
		b.flight(28, 18, 3, 2, 1, 8, ST_PAINT, null);
		b.f(19, 8, 18, 20, 8, 19, GRATE);
		b.f(19, 9, 20, 20, 9, 20, AIR);
		b.f(18, 9, 18, 18, 9, 19, BARS);
		b.f(19, 9, 17, 20, 9, 17, BARS);
		b.f(20, 1, 18, 20, 7, 18, PAINT);
		for (int x : new int[] {5, 13, 33}) b.f(x, 1, 20, x, 7, 20, PAINT);
		ribs(8);
		skylight();
		gear(3, 10, 1.4, 2, 6, 14);
		gear(36, 10, 1.4, 2, 6, -14);
		for (int x : new int[] {6, 20, 34}) for (int z : new int[] {4, 15}) {
			b.f(x, 11, z, x, T - 2, z, CHAIN);
			b.s(x, 10, z, PEARL);
		}
		crates(16, 1, 1, 2);
		crates(3, 17, 1, 2);
		trunk(34, 4, 1);
		focus(16, 1, 6);
	}

	// ===== 小部屋 =====

	private void overpass() {
		hall(TILE, CALCITE, ENAMEL);
		// 下を通る線路と、上の渡り廊下
		rails(1, 1, X - 1, true, 0);
		wagon(12, 1, 8, true, 0, 2);
		b.f(1, 8, 1, 4, 8, Z - 1, SPRUCE);
		b.f(X - 4, 8, 1, X - 1, 8, Z - 1, SPRUCE);
		b.f(5, 8, 6, X - 5, 8, 9, SPRUCE);
		for (int z : new int[] {5, 10}) {
			b.f(5, 9, z, X - 5, 9, z, BARS);
			b.f(5, 8, z, X - 5, 8, z, TOP_PAINT);
			for (int x = 7; x < X - 4; x += 6) b.f(x, 10, z, x, 12, z, PAINT);
			b.f(5, 12, z, X - 5, 12, z, BRASS);
		}
		b.f(4, 9, 1, 4, 9, 5, BARS);
		b.f(4, 9, 10, 4, 9, Z - 1, BARS);
		b.f(X - 4, 9, 1, X - 4, 9, 5, BARS);
		b.f(X - 4, 9, 10, X - 4, 9, Z - 1, BARS);
		b.flight(21, 12, 3, 3, 1, 8, ST_PAINT, null);
		b.f(12, 8, 10, 13, 8, 14, SPRUCE);
		b.f(12, 9, 10, 13, 9, 10, AIR);
		b.f(11, 9, 11, 11, 9, 14, BARS);
				b.f(14, 9, 11, 21, 9, 11, BARS);
		for (int x : new int[] {5, X - 5}) for (int z : new int[] {5, 10}) column(x, z, 1, 7);
		skylight();
		for (int x : new int[] {9, 16, 23}) {
			b.s(x, 7, 7, HANG_LANTERN);
			b.f(x, 14, 7, x, 14, 7, CHAIN);
			b.s(x, 13, 7, PEARL);
		}
		seat(6, Z - 2, 2, 3, 1);
		trunk(24, 11, 1);
		b.f(7, 11, 0, 24, 12, 0, SKY);
		focus(9, 1, 8);
	}

	/** 車両の内側：丸い屋根、窓の帯、木の床。 */
	private void carriage(Mat side, Mat line) {
		shell(SPRUCE, side, side, line, ENAMEL);
		b.f(1, 0, 1, X - 1, 0, Z - 1, PARQUET);
		b.f(1, 0, 3, X - 1, 0, 4, side);
		b.f(1, T - 1, 1, X - 1, T - 1, 1, ENAMEL);
		b.f(1, T - 1, Z - 1, X - 1, T - 1, Z - 1, ENAMEL);
		for (int x = 2; x < X; x++) if (x % 5 != 0) for (int z : new int[] {0, Z}) b.f(x, 3, z, x, 4, z, GLASS);
		for (int x = 0; x <= X; x += 10) for (int z : new int[] {1, Z - 1}) b.s(x == 0 ? 1 : x, 5, z, line);
		for (int x = 4; x < X; x += 6) b.s(x, T, 3, PEARL);
		for (int x = 4; x < X; x += 6) b.s(x, T, 4, PEARL);
	}

	private void sleeper() {
		carriage(NAVY, BRASS);
		// 片側に二段の寝台、反対に折りたたみの腰掛け
		for (int x : new int[] {5, 17, 22, 26}) {
			if (x + 3 >= X) continue;
			b.f(x, 1, 1, x + 2, 1, 1, SL_DARK);
			b.f(x, 2, 1, x + 2, 2, 1, x % 2 == 0 ? RED_CARPET : BLUE_CARPET);
			b.f(x, 4, 1, x + 2, 4, 1, TOP_DARK);
			b.f(x + 3, 1, 1, x + 3, 5, 1, CRIMSON);
		}
		for (int x : new int[] {5, 8, 12, 25}) seat(x, Z - 1, 2, 2, 1);
		b.s(15, 1, Z - 1, BARREL);
		for (int x = 7; x < X - 3; x += 8) b.s(x, 6, 4, HANG_LANTERN);
		focus(15, 1, 3);
	}

	private void diner() {
		carriage(ROSEWOOD, BRASS);
		for (int x : new int[] {5, 14, 24}) {
			b.s(x, 1, 1, ST_PAINT, 3);
			b.s(x + 1, 1, 1, TOP_DARK);
			b.s(x + 1, 2, 1, CANDLES);
			b.s(x + 2, 1, 1, ST_PAINT, 1);
		}
		for (int x : new int[] {5, 20, 26}) {
			b.s(x, 1, Z - 1, ST_PAINT, 3);
			b.s(x + 1, 1, Z - 1, TOP_DARK);
			b.s(x + 1, 2, Z - 1, x == 20 ? HAY : CANDLES);
			b.s(x + 2, 1, Z - 1, ST_PAINT, 1);
		}
		// 配膳の台
		b.f(16, 1, Z - 1, 18, 1, Z - 1, BRASS);
		b.s(17, 2, Z - 1, CAULDRON);
		for (int x = 7; x < X - 3; x += 8) b.s(x, 6, 3, HANG_LANTERN);
		focus(15, 1, 3);
	}

	private void baggage() {
		hall(TILE, BALLAST, ENAMEL);
		// 番号つきの棚と、荷を運ぶ帯
		for (int x = 8; x <= 14; x += 3) for (int z : new int[] {1, Z - 1}) {
			b.f(x, 1, z, x + 1, 1, z, r.nextBoolean() ? BARREL : NAVY);
			b.f(x, 2, z, x + 1, 2, z, SL_PAINT);
			b.f(x, 3, z, x + 1, 3, z, r.nextBoolean() ? CRIMSON : SPRUCE);
			b.f(x, 4, z, x + 1, 4, z, SL_PAINT);
		}
		b.f(4, 0, 7, X - 4, 0, 8, BELT, 1);
		hazard(4, 7, X - 4, 8);
		for (int k = 0; k < 3; k++) gadget(Kind.CARGO, 4, 1, 8, 0, 1, 2, X - 8, 0, k * 60);
		for (int x : new int[] {8, 15}) {
			b.f(x, 1, 6, x, 4, 6, PAINT);
			b.f(x, 1, 9, x, 4, 9, PAINT);
			b.f(x, 4, 7, x, 4, 8, BRASS);
			b.f(x, 3, 7, x, 3, 8, CRIMSON);
		}
		for (int[] p : new int[][] {{5, 4}, {17, 4}, {11, 11}, {4, 11}, {18, 11}}) trunk(p[0], p[1], 1);
		ribs(8);
		for (int x : new int[] {4, 12, 19}) b.s(x, 5, 4, HANG_LANTERN);
		for (int x : new int[] {4, 12, 19}) b.s(x, 6, 4, CHAIN);
		b.s(X - 1, 1, 7, BRASS);
		gear(1.5, 3, 8, 0, 3, 40);
		focus(12, 1, 4);
	}

	private void cafe() {
		hall(PARQUET, PALE, ENAMEL);
		vault(ENAMEL);
		// 長い給仕台と、背の棚
		b.f(8, 1, Z - 3, 19, 1, Z - 3, TOP_DARK);
		b.f(8, 1, Z - 3, 8, 1, Z - 3, BRASS);
		b.f(19, 1, Z - 3, 19, 1, Z - 3, BRASS);
		b.f(8, 1, Z - 1, 19, 3, Z - 1, SHELF);
		b.f(12, 2, Z - 1, 14, 3, Z - 1, COPPER);
		b.s(13, 4, Z - 1, CHISEL);
		b.s(10, 2, Z - 3, CANDLES);
		b.s(17, 2, Z - 3, CAULDRON);
		for (int x = 9; x <= 18; x += 3) b.s(x, 1, Z - 5, SL_PAINT);
		// 丸い卓と椅子
		for (int[] p : new int[][] {{6, 5}, {12, 4}, {18, 5}}) {
			b.s(p[0], 1, p[1], FENCE);
			b.s(p[0], 2, p[1], RED_CARPET);
			b.s(p[0] - 1, 1, p[1], ST_PAINT, 3);
			b.s(p[0] + 1, 1, p[1], ST_PAINT, 1);
			b.s(p[0], 6, p[1], CHAIN);
			b.s(p[0], 5, p[1], HANG_LANTERN);
		}
		for (int x = 2; x < X; x++) b.s(x, 5, Z - 3, x % 2 == 0 ? CRIMSON : WHITE);
		b.f(2, 6, Z - 3, X - 2, 6, Z - 3, PAINT);
		plant(2, 7, 1);
		plant(21, 7, 1);
		focus(15, 1, 7);
	}

	/** 壁一面の路線盤。灯りが駅を、真鍮の線が路線を示す。 */
	private void control() {
		hall(NAVY, BLACKTILE, ENAMEL);
		b.f(2, 5, Z - 1, X - 2, 13, Z - 1, BLACK);
		b.f(2, 14, Z - 1, X - 2, 14, Z - 1, BRASS);
		b.f(2, 4, Z - 1, X - 2, 4, Z - 1, BRASS);
		int y = 9;
		int y2 = 7;
		for (int x = 3; x <= X - 3; x++) {
			b.s(x, y, Z - 1, x % 5 == 0 ? BULB : BRASS);
			if (x % 4 == 2) y = Math.max(8, Math.min(12, y + r.nextInt(3) - 1));
			if (y2 != y) b.s(x, y2, Z - 1, x % 6 == 2 ? SHROOM : COPPER_GREEN);
			if (x % 5 == 3) y2 = 6 + r.nextInt(2);
		}
		// てこの列と、段になった指令卓
		for (int x = 7; x <= 16; x++) {
			b.s(x, 1, 16, x % 2 == 0 ? PAINT : IRON);
			b.s(x, 2, 16, x % 3 == 0 ? ROD : IRONBARS);
		}
		b.f(6, 1, 10, 17, 1, 10, TOP_PAINT);
		b.f(6, 1, 11, 17, 1, 11, SL_PAINT);
		for (int x = 7; x <= 16; x += 3) {
			b.s(x, 2, 10, x % 2 == 0 ? BULB : CANDLES);
			b.s(x, 1, 8, ST_PAINT, 0);
		}
		// 硝子の球の天気見
		b.f(11, 9, 10, 12, 10, 11, SKY);
		gear(12, 10, 11, 1, 5, 20);
		b.f(12, 12, 11, 12, T - 1, 11, CHAIN);
		ribs(8);
		skylight();
		for (int[] l : new int[][] {{5, 6}, {18, 6}, {5, 16}, {18, 16}}) {
			b.f(l[0], 9, l[1], l[0], T - 2, l[1], CHAIN);
			b.s(l[0], 8, l[1], PEARL);
		}
		focus(12, 1, 5);
	}

	private void mail() {
		hall(SPRUCE, PALE, CALCITE);
		// 仕分けの格子棚
		for (int x = 7; x <= 16; x++) for (int y = 1; y <= 5; y++) b.s(x, y, Z - 1, y == 5 ? BRASS : (x + y) % 2 == 0 ? BEAM_LIGHT : new Mat[] {WHITE, PALE, CALCITE}[r.nextInt(3)]);
		for (int x : new int[] {5, 13}) {
			b.f(x, 1, 5, x + 4, 1, 6, TOP_DARK);
			for (int i = 0; i < 5; i += 2) b.s(x + i, 2, 5 + r.nextInt(2), r.nextBoolean() ? GOLD_CARPET : BLUE_CARPET);
		}
		// 天井を走る送り管
		b.f(1, 6, 3, X - 1, 6, 3, COPPER);
		b.f(11, 6, 3, 11, 6, Z - 1, COPPER);
		for (int x = 4; x < X; x += 6) b.s(x, 6, 3, CHISEL);
		b.f(11, 5, 9, 11, 5, 9, BRASS);
		// 郵便袋
		for (int[] p : new int[][] {{3, 10}, {19, 10}, {20, 8}, {10, 10}}) {
			b.s(p[0], 1, p[1], HAY);
			if (r.nextBoolean()) b.s(p[0], 2, p[1], WHITE);
		}
		for (int x : new int[] {6, 17}) {
			b.s(x, 6, 8, CHAIN);
			b.s(x, 5, 8, HANG_LANTERN);
		}
		b.s(12, 5, 4, HANG_LANTERN);
		focus(12, 1, 9);
	}

	private void lamps() {
		hall(BLACKTILE, NAVY, PAINT);
		vault(NAVY);
		// 色硝子の合図灯が棚に並ぶ
		Mat[] glass = {RUBY, JADE, AMBER, SKY};
		int i = 0;
		for (int x : new int[] {7, 8}) for (int z : new int[] {1, Z - 1}) for (int y : new int[] {2, 4}) {
			b.s(x, y, z, glass[i++ % 4]);
			b.s(x, y - 1, z, BRASS);
			b.s(x, y, z == 1 ? 0 : Z, PEARL);
		}
		for (int z : new int[] {7, 8}) for (int x : new int[] {1, X - 1}) for (int y : new int[] {2, 4}) {
			b.s(x, y, z, glass[i++ % 4]);
			b.s(x, y - 1, z, BRASS);
			b.s(x == 1 ? 0 : X, y, z, PEARL);
		}
		b.f(6, 1, 7, 9, 1, 8, TOP_PAINT);
		b.s(7, 2, 7, RUBY);
		b.s(8, 2, 8, JADE);
		for (int[] l : new int[][] {{4, 4}, {11, 4}, {4, 11}, {11, 11}}) {
			b.s(l[0], 6, l[1], CHAIN);
			b.s(l[0], 5, l[1], r.nextBoolean() ? HANG_LANTERN : PEARL);
		}
		b.f(1, 6, 7, X - 1, 6, 8, BRASS);
		focus(8, 1, 11);
	}

	private void master() {
		hall(PARQUET, SPRUCE, TEAL);
		vault(PALE);
		b.disc(8, 8, 4, 0, NAVY);
		b.disc(8, 8, 2, 0, BRASS);
		b.f(6, 1, 11, 9, 1, 11, TOP_DARK);
		b.s(6, 2, 11, CANDLES);
		b.s(9, 2, 11, BRASS);
		b.s(7, 1, 12, ST_DARK, 2);
		b.f(3, 1, Z - 1, 5, 4, Z - 1, SHELF);
		b.f(10, 1, Z - 1, 12, 4, Z - 1, SHELF);
		b.f(7, 3, Z, 8, 4, Z, PICTURE_SKY);
		// 模型の線路
		b.ring(5, 4, 10, 6, 1, TOP_PAINT);
		b.s(6, 2, 4, OLIVE);
		b.s(7, 2, 4, CRIMSON);
		b.s(8, 2, 4, NAVY);
		clockPost(13, 8, 1);
		b.s(7, 6, 8, CHAIN);
		b.s(7, 5, 8, HANG_LANTERN);
		plant(1, 7, 1);
		focus(8, 1, 8);
	}

	/** 各地の時刻を刻む時計の壁。 */
	private void clocks() {
		hall(TILE, NAVY, ENAMEL);
		for (int side : new int[] {0, X}) for (int z : new int[] {4, 12, 19}) {
			int y = 11;
			for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) {
				double q = Math.hypot(u, v);
				if (q > 2.5) continue;
				b.s(side, y + v, z + u, q > 1.9 ? BRASS : u == 0 && v >= 0 || v == 0 && u == (z % 3) - 1 ? BLACK : PEARL);
			}
		}
		// 床から立つ標準時計：硝子の胴に振り子
		b.f(6, 1, 10, 9, 1, 13, BRASS);
		b.f(6, 2, 10, 9, 10, 13, GLASS);
		b.f(7, 2, 11, 8, 10, 12, AIR);
		for (int x : new int[] {6, 9}) for (int z : new int[] {10, 13}) b.f(x, 2, z, x, 10, z, PAINT);
		b.f(6, 11, 10, 9, 13, 13, PAINT);
		for (int z : new int[] {10, 13}) b.f(7, 11, z, 8, 13, z, PEARL);
		gadget(Kind.PENDULUM, 8, 10, 12, 0, 6, 1, 0, 1, 0);
		gear(8, 14.2, 12, 1, 5, 30);
		gear(3.4, 5, 8, 0, 4, 24);
		gear(12.6, 5, 16, 0, 4, -24);
		for (int[] l : new int[][] {{3, 3}, {12, 3}, {3, 20}, {12, 20}}) {
			b.f(l[0], 8, l[1], l[0], T - 1, l[1], CHAIN);
			b.s(l[0], 7, l[1], HANG_LANTERN);
		}
		seat(7, 6, 0, 2, 1);
		seat(7, 17, 2, 2, 1);
		focus(4, 1, 12);
	}

	private void bench() {
		hall(SPRUCE, BALLAST, BRICK);
		b.f(5, 1, 7, 10, 1, 8, TOP_PAINT);
		b.s(5, 2, 8, CANDLES);
		b.s(7, 1, 7, TABLE);
		b.s(8, 1, 7, TABLE);
		// 壁に立てかけた車輪と、工具の板
		gear(1.6, 3, 7.5, 0, 4, 12);
		gear(8, 5.4, Z - 1.4, 2, 3, -30);
		b.f(Z - 1, 2, 9, Z - 1, 4, 13, PAINT);
		for (int z = 9; z <= 13; z += 2) b.s(Z - 1, 3, z, z == 11 ? BRASS : IRON);
		b.f(10, 1, Z - 1, 13, 1, Z - 1, TOP_PAINT);
		b.s(12, 2, Z - 1, CAULDRON);
		b.f(1, 1, 2, 1, 2, 4, BARREL);
		ribs(8);
		for (int[] l : new int[][] {{7, 6}, {8, 11}}) {
			b.s(l[0], 6, l[1], CHAIN);
			b.s(l[0], 5, l[1], HANG_LANTERN);
		}
		focus(8, 1, 11);
	}

	/** 扇形の機関庫。奥に3台の機関車の顔が並び、まん中が広く空く。 */
	private void lair() {
		hall(BLACKTILE, SMOOTH, BRICK);
		b.disc(16, 16, 10.6, 0, BRASS);
		b.disc(16, 16, 9.6, 0, BALLAST);
		b.disc(16, 16, 3, 0, PAINT);
		// 庫へ延びる線路
		for (int x : new int[] {5, 14, 23}) {
			for (int z = 18; z < Z; z++) if (z % 2 == 0) b.f(x, 0, z, x + 4, 0, z, DARKWOOD);
			for (int z = 18; z < Z - 6; z++) for (int v : new int[] {1, 3}) b.s(x + v, 1, z, RAILBAR, 0);
			// 機関車の前半分
			for (int z = Z - 6; z < Z; z++) for (int dx = 0; dx < 5; dx++) for (int y = 2; y <= 6; y++) {
				double q = Math.hypot(dx - 2, y - 4);
				if (q < 2.3) b.s(x + dx, y, z, z == Z - 6 ? q < 1.2 ? BRASS : SOOT : z % 3 == 1 ? BRASS : x == 14 ? CRIMSON : OLIVE);
			}
			b.f(x, 1, Z - 6, x + 4, 1, Z - 1, BLACK);
			b.f(x + 2, 7, Z - 5, x + 2, 9, Z - 5, SOOT);
			b.s(x + 2, 10, Z - 5, BRASS);
			b.s(x + 2, 4, Z - 7, PEARL);
			b.f(x, 11, Z - 1, x + 4, 15, Z - 1, x == 14 ? RUBY : SKY);
		}
		for (int x : new int[] {4, 13, 19, 28}) if (x != 13 && x != 19) b.f(x, 1, Z - 7, x, T - 1, Z - 7, PAINT);
		for (int x : new int[] {11, 21}) b.f(x, 1, Z - 6, x, T - 1, Z - 1, PAINT);
		// 柱の輪
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * i / 3;
			int x = (int) Math.round(15.5 + Math.cos(a) * 12.2), z = (int) Math.round(13.5 + Math.sin(a) * 9.5);
			b.f(x, 1, z, x, T - 1, z, PAINT);
			b.s(x, 1, z, BRASS);
			b.s(x, 6, z, PEARL);
			b.s(x, 12, z, BRASS);
		}
		ribs(8);
		skylight();
		gear(16, 17, Z - 1.6, 2, 9, 12);
		gear(6, 17, 1.5, 2, 6, -18);
		gear(26, 17, 1.5, 2, 6, 18);
		for (int[] l : new int[][] {{10, 10}, {21, 10}, {10, 21}, {21, 21}}) {
			b.f(l[0], 13, l[1], l[0], T - 2, l[1], CHAIN);
			b.s(l[0], 12, l[1], PEARL);
		}
		focus(16, 1, 14);
	}
}
