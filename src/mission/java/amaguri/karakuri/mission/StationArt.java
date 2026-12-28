package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;

/** 雲上の停車場の部屋（MC非依存）。白い琺瑯と深緑の鉄骨。空の下の部屋は床の高さが 8、雲の面が 2。
 * 真鍮の縁の筋が助走路：扉から扉へ抜け、上は8以上空く。物は島と壁ぎわに寄せ、島の上・渡り廊下・梁が2本目の道になる。 */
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

	/** 琺瑯の壁に深緑の腰板。柱は壁と同じ面なので、端から端まで壁を走れる。柱の灯りは各階に1つ。 */
	private void hall(Mat floor, Mat inlay, Mat paper) {
		shell(floor, PAINT, paper, BRASS, PAINT);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, floor, inlay);
		b.ring(1, 1, X - 1, Z - 1, 0, PAINT);
		posts();
	}

	private void posts() {
		for (int x = 0; x <= X; x += 8) for (int z : new int[] {0, Z}) wallPost(x, z);
		for (int z = 0; z <= Z; z += 8) for (int x : new int[] {0, X}) wallPost(x, z);
		for (int[] c : new int[][] {{0, Z}, {X, 0}, {X, Z}}) b.f(c[0], 1, c[1], c[0], T - 1, c[1], PAINT);
	}

	private void wallPost(int x, int z) {
		b.f(x, 1, z, x, T - 1, z, PAINT);
		for (int y = 6; y < T; y += 8) b.s(x, y, z, BULB);
	}

	private void skylight() {
		int c = b.D / 2;
		b.f(3, T, c - 4, X - 3, T, c + 3, GLASS);
		for (int x = 3; x <= X - 3; x += 4) b.f(x, T, c - 4, x, T, c + 3, PAINT);
	}

	/** 細い鉄骨のアーチを奥行き方向に並べる。 */
	private void ribs(int step) {
		for (int x = step / 2; x < X; x += step) for (int z = 1; z < Z; z++) {
			double u = Math.abs(z - Z / 2.0) / (Z / 2.0);
			int drop = (int) Math.round(Math.min(4, T - 11) * u * u);
			b.s(x, T - 1 - drop, z, PAINT);
			if (drop > 0 && z % 2 == 0) b.s(x, T - 1, z, IRONBARS);
		}
	}

	/** 助走路。床に真鍮の縁と矢羽を埋めた、何も置かない筋。 */
	private void lane(int x0, int z0, int x1, int z1, int y, Mat m) {
		b.f(x0, y, z0, x1, y, z1, m);
		boolean alongX = x1 - x0 > z1 - z0;
		if (alongX) for (int z : new int[] {z0, z1}) b.f(x0, y, z, x1, y, z, GILT);
		else for (int x : new int[] {x0, x1}) b.f(x, y, z0, x, y, z1, GILT);
		int len = alongX ? x1 - x0 : z1 - z0, wide = alongX ? z1 - z0 : x1 - x0;
		for (int u = 5; u < len - 3; u += 8) for (int v = 1; v < wide; v++) {
			int k = u + Math.abs(2 * v - wide) / 2;
			b.s(alongX ? x0 + k : x0 + v, y, alongX ? z0 + v : z0 + k, PAINT);
		}
	}

	/** 張り出しの床。縁は深緑、下は梁。 */
	private void loft(int x0, int z0, int x1, int z1, int y, Mat m) {
		b.f(x0, y, z0, x1, y, z1, m);
		b.ring(x0, z0, x1, z1, y, PAINT);
		if (x1 - x0 >= z1 - z0) for (int x = x0 + 2; x < x1; x += 4) b.f(x, y - 1, z0, x, y - 1, z1, TOP_PAINT);
		else for (int z = z0 + 2; z < z1; z += 4) b.f(x0, y - 1, z, x1, y - 1, z, TOP_PAINT);
	}

	private void stairs(int x, int z, int d, int width, int y0, int n) {
		b.flight(x, z, d, width, y0, n, ST_PAINT, null);
	}

	/** 上を走れる鉄骨の梁。y が上の面、下に斜めの桟。 */
	private void truss(int x0, int z0, int x1, int z1, int y) {
		b.f(x0, y, z0, x1, y, z1, PAINT);
		boolean alongX = x1 - x0 > z1 - z0;
		int len = alongX ? x1 - x0 : z1 - z0;
		for (int u = 0; u <= len; u++) {
			int x = alongX ? x0 + u : x0, z = alongX ? z0 : z0 + u, ex = alongX ? x : x1, ez = alongX ? z1 : z;
			b.f(x, y - 2, z, ex, y - 2, ez, u % 6 == 3 ? BRASS : PAINT);
			if (u % 3 == 0) b.f(x, y - 1, z, ex, y - 1, ez, u % 6 == 0 ? PAINT : IRONBARS);
		}
	}

	/** 笠のついた吊り灯。 */
	private void pendant(int x, int z, int y) {
		b.f(x, y + 2, z, x, T - 1, z, CHAIN);
		b.f(x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, TOP_PAINT);
		b.s(x, y + 1, z, BRASS);
		b.s(x, y, z, PEARL);
	}

	private void seat(int x, int z, int d, int n, int y) {
		for (int i = 0; i < n; i++) b.s(x + (d == 0 || d == 2 ? i : 0), y, z + (d == 0 || d == 2 ? 0 : i), ST_PAINT, d);
	}

	/** 背中合わせの長椅子（x に長い・奥行き3）。背の上は細い花壇と灯り。 */
	private void benches(int x, int z, int n, int y) {
		b.f(x, y, z + 1, x + n - 1, y + 1, z + 1, PAINT);
		for (int i = 1; i < n - 1; i++) b.s(x + i, y + 1, z + 1, i % 3 == 1 ? BLOSSOM : LEAF);
		b.s(x + n / 2, y + 1, z + 1, PEARL);
		seat(x, z, 2, n, y);
		seat(x, z + 2, 0, n, y);
	}

	private void column(int x, int z, int y0, int y1) {
		b.f(x, y0, z, x, y1, z, PAINT);
		b.s(x, y0, z, BRASS);
		b.s(x, y1, z, BRASS);
		if (y1 - y0 >= 5) b.s(x, y0 + 4, z, PEARL);
	}

	/** 駅の柱時計（両面）。 */
	private void clockPost(int x, int z, int y) {
		b.f(x, y, z, x, y + 3, z, PAINT);
		for (int d = 0; d < 4; d++) b.s(x + Grid.DX[d], y + 4, z + Grid.DZ[d], WHITE);
		b.s(x, y + 4, z, PEARL);
		b.s(x, y + 5, z, BRASS);
	}

	/** 壁の大時計。side は 0=北 1=東 2=南 3=西、u は壁に沿った中心。 */
	private void wallClock(int side, int u, int y, double radius) {
		int n = (int) radius + 1;
		for (int i = -n; i <= n; i++) for (int k = -n; k <= n; k++) {
			double q = Math.hypot(i, k);
			if (q > radius + 0.3) continue;
			boolean hand = i == 0 && k >= 0 && k < radius - 1 || k == 0 && i <= 0 && i > -radius + 2;
			boolean tick = q > radius - 1.8 && (i == 0 || k == 0);
			Mat m = q > radius - 0.8 ? BRASS : hand || tick ? BLACK : PEARL;
			b.s(side == 0 || side == 2 ? u + i : side == 1 ? X : 0, y + k, side == 0 ? 0 : side == 2 ? Z : u + i, m);
		}
	}

	/** 壁の発車標。 */
	private void board(int x0, int y0, int x1, int y1, int z) {
		b.f(x0 - 1, y0 - 1, z, x1 + 1, y1 + 1, z, BRASS);
		b.f(x0, y0, z, x1, y1, z, BLACK);
		for (int y = y0; y <= y1; y += 2) for (int x = x0 + 1; x < x1; x++) if ((x - x0) % 5 != 0) b.s(x, y, z, r.nextInt(4) == 0 ? BULB : NAVY);
	}

	private static final Mat[] BAGS = {BARREL, SPRUCE, CRIMSON, NAVY, HAY, ROSEWOOD, TEAL};

	/** 荷の山。2×2 の束を段々に積み、いちばん高い所が h。(hx,hz) が頂の角の向き（0/1）。登れる。 */
	private void pile(int x0, int z0, int x1, int z1, int y, int h, int hx, int hz) {
		int nx = (x1 - x0 + 1) / 2, nz = (z1 - z0 + 1) / 2;
		for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) {
			int far = Math.max(hx == 0 ? i : nx - 1 - i, hz == 0 ? k : nz - 1 - k);
			int t = Math.max(1, h - far * 2 + ((i + k) % 2 == 0 ? 0 : 1) * (far == 0 ? 0 : 1));
			for (int q = 0; q < t; q += 2) {
				Mat m = BAGS[r.nextInt(BAGS.length)];
				b.f(x0 + i * 2, y + q, z0 + k * 2, x0 + i * 2 + 1, y + Math.min(t - 1, q + 1), z0 + k * 2 + 1, m);
			}
			b.f(x0 + i * 2, y + t - 1, z0 + k * 2, x0 + i * 2 + 1, y + t - 1, z0 + k * 2 + 1, t > 2 && (i + k) % 3 == 0 ? BRASS : t % 2 == 0 ? SPRUCE : BARREL);
		}
	}

	/** 灯りのともった硝子の売店。屋根に乗れる。h は屋根の高さ。 */
	private void booth(int x0, int z0, int x1, int z1, int y, int h, Mat dado) {
		b.f(x0, y, z0, x1, y + h - 1, z1, PAINT);
		b.f(x0 + 1, y, z0 + 1, x1 - 1, y + h - 1, z1 - 1, AIR);
		for (int x = x0 + 1; x < x1; x++) for (int z : new int[] {z0, z1}) {
			b.s(x, y, z, dado);
			b.f(x, y + 1, z, x, y + h - 1, z, (x - x0) % 4 == 0 ? BRASS : GLASS);
		}
		for (int z = z0 + 1; z < z1; z++) for (int x : new int[] {x0, x1}) {
			b.s(x, y, z, dado);
			b.f(x, y + 1, z, x, y + h - 1, z, (z - z0) % 4 == 0 ? BRASS : GLASS);
		}
		b.f(x0 + 1, y, z0 + 1, x1 - 1, y, z1 - 1, SHELF);
		for (int x = x0 + 2; x < x1; x += 4) b.s(x, y + 1, (z0 + z1) / 2, PEARL);
		b.f(x0, y + h, z0, x1, y + h, z1, ENAMEL);
		b.ring(x0, z0, x1, z1, y + h, PAINT);
	}

	/** 腰掛けになる縁と、背の高い木の花壇。 */
	private void garden(int x0, int z0, int x1, int z1, int y, int h) {
		b.f(x0, y, z0, x1, y, z1, SOIL);
		b.ring(x0, z0, x1, z1, y, SL_PAINT);
		for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) if (r.nextInt(3) == 0) b.s(x, y + 1, z, r.nextInt(3) == 0 ? BLOSSOM : LEAF);
		tree((x0 + x1 + 1) / 2, (z0 + z1 + 1) / 2, y + 1, h, 3, LEAF);
		for (int[] c : new int[][] {{x0, z0}, {x1, z1}}) lampPost(c[0], c[1], y, 3, PAINT);
	}

	/** 雲の面と、床を支える橋脚。 */
	private void clouds() {
		b.f(0, CLOUDS, 0, X, CLOUDS, Z, CLOUD);
		for (int i = 0; i < b.W * b.D / 40; i++) {
			int x = 1 + r.nextInt(X - 6), z = 1 + r.nextInt(Z - 6);
			b.f(x, CLOUDS + 1, z, x + 1 + r.nextInt(5), CLOUDS + 1, z + 1 + r.nextInt(5), CLOUD);
		}
	}

	private void pier(int x, int z) {
		b.f(x, 1, z, x + 1, F - 1, z + 1, PAINT);
		for (int y = 3; y < F; y += 3) b.f(x, y, z, x + 1, y, z + 1, BRASS);
		b.f(x - 1, F - 1, z - 1, x + 2, F - 1, z + 2, TOP_PAINT);
	}

	private void piers(int[] xs, int[] zs) {
		for (int x : xs) for (int z : zs) if (b.get(x, F, z).standable()) pier(x, z);
	}

	private void deck(int x0, int z0, int x1, int z1, Mat m) {
		b.f(x0, F, z0, x1, F, z1, m);
	}

	private interface Pen {
		void put(int u, int y, int v, Mat m, int d);
	}

	/** 長さ方向 u・幅 v（0〜6）の車両を置く筆。d は 0=後ろ 1=右 2=前 3=左。 */
	private Pen pen(int x0, int z0, boolean alongX) {
		return (u, y, v, m, d) -> {
			if (alongX) b.s(x0 + u, y, z0 + v, m, d == 0 ? 3 : d == 2 ? 1 : d == 1 ? 2 : 0);
			else b.s(x0 + v, y, z0 + u, m, d == 0 ? 0 : d == 2 ? 2 : d);
		};
	}

	/**
	 * 貨車。y は地面の床の高さ。type 0=有蓋（中を通れる） 1=無蓋の石炭車 2=荷を積んだ平車 3=樽型。
	 * どれも幅7・床は地面より1段上・屋根は6段上。
	 */
	private void wagon(int x0, int z0, int len, boolean alongX, int y, int type) {
		Pen p = pen(x0, z0, alongX);
		Mat body = new Mat[] {CRIMSON, TEAL, OLIVE, NAVY, ROSEWOOD}[r.nextInt(5)];
		for (int u = 0; u < len; u++) for (int v = 0; v < 7; v++) {
			boolean side = v == 0 || v == 6, wheel = side && (u >= 1 && u <= 2 || u >= len - 3 && u <= len - 2);
			p.put(u, y + 1, v, wheel ? BLACK : side ? SOOT : SPRUCE, 0);
		}
		int mid = len / 2;
		switch (type) {
			case 0 -> {
				for (int u = 0; u < len; u++) for (int v = 0; v < 7; v++) {
					boolean end = u == 0 || u == len - 1, side = v == 0 || v == 6;
					for (int h = 2; h <= 5; h++) {
						boolean door = side && u >= mid - 2 && u <= mid + 1 || end && v >= 2 && v <= 4 && h < 5;
						boolean rib = side && (end || u == mid - 3 || u == mid + 2) || end && side;
						p.put(u, y + h, v, (end || side) && !door ? rib ? IRON : h == 4 ? BRASS : body : AIR, 0);
					}
					p.put(u, y + 6, v, side || end ? IRON : v == 3 ? PAINT : ENAMEL, 0);
				}
				p.put(1, y + 2, 1, BARREL, 0);
				p.put(1, y + 3, 1, HAY, 0);
				p.put(1, y + 2, 5, NAVY, 0);
				p.put(len - 2, y + 2, 5, BARREL, 0);
				p.put(len - 2, y + 2, 1, HAY, 0);
				p.put(mid, y + 6, 3, BULB, 0);
				p.put(1, y + 6, 3, BULB, 0);
			}
			case 1 -> {
				for (int u = 0; u < len; u++) for (int v = 0; v < 7; v++) {
					boolean edge = u == 0 || u == len - 1 || v == 0 || v == 6;
					int heap = Math.min(Math.min(u, len - 1 - u), Math.min(v, 6 - v));
					for (int h = 2; h <= 4; h++) p.put(u, y + h, v, edge ? h == 4 ? IRON : u % 3 == 0 ? SOOT : body : h - 1 <= heap + 1 ? COAL : AIR, 0);
					if (heap == 3) p.put(u, y + 5, v, COAL, 0);
				}
			}
			case 2 -> {
				for (int u = 1; u < len - 2; u += 3) {
					Mat m = new Mat[] {HAY, BARREL, COPPER, SPRUCE}[r.nextInt(4)];
					int h = 3 + u / 3 % 2 * 2;
					for (int i = 0; i < 2; i++) for (int v = 1; v < 6; v++) for (int k = 2; k <= h; k++) p.put(u + i, y + k, v, k == h && v == 3 ? BRASS : m, 0);
				}
				for (int u : new int[] {0, len - 1}) for (int v : new int[] {0, 6}) for (int h = 2; h <= 3; h++) p.put(u, y + h, v, IRONBARS, 0);
			}
			default -> {
				for (int u = 0; u < len; u++) for (int v = 0; v < 7; v++) for (int h = 2; h <= 7; h++) {
					double q = Math.hypot(v - 3, h - 4.4);
					if (q < 3.1) p.put(u, y + h, v, u == 0 || u == len - 1 ? BRASS : u % 4 == 2 ? IRON : body == CRIMSON ? COPPER : COPPER_OLD, 0);
				}
				p.put(mid, y + 8, 3, BRASS, 0);
			}
		}
	}

	/** 機関車。前は u の大きい方。幅7、長さ len（17 以上）。運転台は左右に通り抜けられる。 */
	private void loco(int x0, int z0, boolean alongX, int y, int len) {
		Pen p = pen(x0, z0, alongX);
		for (int u = 0; u < len; u++) for (int v = 0; v < 7; v++) p.put(u, y + 1, v, v == 0 || v == 6 ? u % 4 == 3 ? SOOT : BLACK : IRON, 0);
		// 運転台
		for (int u = 0; u < 7; u++) for (int v = 0; v < 7; v++) {
			boolean side = v == 0 || v == 6, open = !side || u >= 1 && u <= 4;
			for (int h = 2; h <= 6; h++) p.put(u, y + h, v, open ? AIR : h == 4 && u == 5 ? GLASS : OLIVE, 0);
			p.put(u, y + 7, v, side || u == 0 ? BRASS : OLIVE, 0);
		}
		// 罐
		for (int u = 7; u < len - 1; u++) for (int v = 0; v < 7; v++) for (int h = 2; h <= 8; h++) {
			double q = Math.hypot(v - 3, h - 5);
			if (q < 3.3) p.put(u, y + h, v, u == len - 2 ? q < 1.5 ? BRASS : SOOT : u % 4 == 2 ? BRASS : OLIVE, 0);
		}
		for (int v = 2; v <= 4; v++) p.put(7, y + 3, v, SHROOM, 0);
		p.put(6, y + 3, 3, IRONBARS, 0);
		p.put(6, y + 5, 2, BRASS, 0);
		p.put(6, y + 5, 4, BULB, 0);
		for (int h = 9; h <= 11; h++) for (int u = len - 5; u <= len - 4; u++) for (int v = 3; v <= 4; v++) p.put(u, y + h, v, h == 11 ? BRASS : SOOT, 0);
		for (int u = 9; u <= 10; u++) for (int v = 2; v <= 4; v++) p.put(u, y + 9, v, BRASS, 0);
		p.put(len - 1, y + 5, 3, PEARL, 0);
		p.put(len - 1, y + 7, 3, PEARL, 0);
		for (int v = 0; v < 7; v++) p.put(len - 1, y + 2, v, v % 2 == 0 ? CRIMSON : AIR, 0);
		for (int s = 0; s < 2; s++) for (int u = 9; u < len - 3; u += 5) {
			double v = s == 0 ? -0.1 : 7.1;
			gear(alongX ? x0 + u : x0 + v, y + 2.7, alongX ? z0 + v : z0 + u, alongX ? 2 : 0, 4.6, 26);
		}
	}

	/** 線路。床に埋めた枕木の上に低い軌条（助走路には使わない）。 */
	private void rails(int x0, int z0, int len, boolean alongX, int y) {
		for (int i = 0; i < len; i++) for (int v = 0; v < 7; v++) {
			int x = alongX ? x0 + i : x0 + v, z = alongX ? z0 + v : z0 + i;
			if (!b.get(x, y, z).standable()) continue;
			b.s(x, y, z, i % 3 == 1 ? DARKWOOD : BALLAST);
			if ((v == 1 || v == 5) && b.get(x, y + 1, z) == AIR) b.s(x, y + 1, z, RAILBAR, alongX ? 1 : 0);
		}
	}

	private void signalArm(int x, int z, int y, int h) {
		b.f(x, y, z, x, y + h, z, PAINT);
		b.f(x + 1, y + h, z, x + 4, y + h, z, CRIMSON);
		b.s(x + 4, y + h, z, WHITE);
		b.s(x, y + h - 1, z, BULB);
		b.s(x, y + 3, z, BULB);
		b.s(x, y + h + 1, z, BRASS);
	}

	// ===== 大部屋 =====

	private void gate() {
		hall(TILE, CALCITE, ENAMEL);
		// 車止めの大きな硝子扉（外へは開かない）
		for (int x = 3; x <= 28; x++) for (int y = 1; y <= 13; y++) {
			double q = Math.hypot((x - 15.5) / 12.6, Math.max(0, y - 6) / 7.4);
			if (q <= 1) b.s(x, y, 0, q > 0.9 || y == 1 ? PAINT : (x - 3) % 5 == 0 ? PAINT : y == 6 ? BRASS : SKY);
		}
		lane(1, 17, X - 1, 22, 0, TILE);
		b.disc(12, 7, 3.6, 0, BRASS);
		b.disc(12, 7, 2.9, 0, PAINT);
		b.f(11, 0, 6, 12, 0, 7, EXIT);
		// 切符売り場の島。屋根から梁へ跳べる
		booth(16, 9, 26, 14, 1, 4, CRIMSON);
		b.f(17, 6, 12, 25, 8, 12, BLACK);
		for (int x = 18; x <= 24; x++) b.s(x, 7, 12, x % 3 == 0 ? BULB : NAVY);
		b.f(17, 9, 12, 25, 9, 12, BRASS);
		pile(27, 9, 30, 14, 1, 3, 0, 0);
		// 奥の中二階と、縁に沿って登る階段
		loft(1, 24, X - 1, Z - 1, 8, TILE);
		b.f(9, 7, 24, 16, 8, 26, AIR);
		stairs(9, 24, 1, 3, 1, 8);
		for (int x : new int[] {7, 18, 24}) column(x, 24, 1, 7);
		for (int x : new int[] {7, 24}) lampPost(x, 24, 9, 2, PAINT);
		// 中二階の下：荷の棚と腰掛け
		b.f(9, 1, Z - 1, 23, 1, Z - 1, NAVY);
		for (int x = 9; x <= 23; x++) b.f(x, 2, Z - 1, x, 5, Z - 1, x % 3 == 0 ? PAINT : BAGS[r.nextInt(BAGS.length)]);
		seat(18, 27, 2, 5, 1);
		for (int x : new int[] {11, 21}) b.s(x, 6, 28, HANG_LANTERN);
		// 天井近くを渡る2本の梁
		truss(1, 15, X - 1, 16, 12);
		truss(8, 1, 9, 23, 13);
		truss(23, 1, 24, 23, 13);
		board(8, 11, 15, 13, Z);
		skylight();
		for (int x = 4; x < X; x += 8) b.f(x, T - 1, 1, x, T - 1, Z - 1, PAINT);
		for (int[] l : new int[][] {{5, 9}, {16, 6}, {28, 6}, {5, 20}, {16, 20}, {28, 20}, {12, 28}}) pendant(l[0], l[1], 11);
		pile(1, 8, 2, 13, 1, 3, 0, 0);
		focus(7, 1, 13);
	}

	/** 硝子の丸屋根の下の大広間。まん中に四つ面の大時計、床には井の字の助走路。 */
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
			double a = Math.toDegrees(Math.atan2(z - 27.5, x - 27.5));
			double off = Math.abs(Math.IEEEremainder(a, 30)) / 57.3 * Math.hypot(x - 27.5, z - 27.5);
			b.s(x, y, z, y == 15 ? PAINT : off < 0.9 ? PAINT : y == 16 || y == 23 ? BRASS : GLASS);
		}
		for (int v : new int[] {16, 33}) lane(1, v, X - 1, v + 6, 0, TILE);
		for (int v : new int[] {16, 33}) lane(v, 1, v + 6, Z - 1, 0, TILE);
		for (int x : new int[] {16, 33}) for (int z : new int[] {16, 33}) {
			b.disc(x + 3.5, z + 3.5, 3.4, 0, NAVY);
			b.disc(x + 3.5, z + 3.5, 2.4, 0, TILE);
			b.disc(x + 3.5, z + 3.5, 1, 0, BRASS);
		}
		// 2階の回廊と、東西の階段
		for (int[] e : new int[][] {{1, 1, X - 1, 5}, {1, Z - 5, X - 1, Z - 1}, {1, 1, 5, Z - 1}, {X - 5, 1, X - 1, Z - 1}}) b.f(e[0], 8, e[1], e[2], 8, e[3], TILE);
		b.ring(5, 5, X - 5, Z - 5, 8, PAINT);
		b.ring(5, 5, X - 5, Z - 5, 7, TOP_PAINT);
		for (int i : new int[] {8, 14, 24, 31, 41, 47}) for (int[] p : new int[][] {{i, 5}, {i, Z - 5}, {5, i}, {X - 5, i}}) column(p[0], p[1], 1, 7);
		for (int i : new int[] {8, 14, 41, 47}) for (int[] p : new int[][] {{i, 5}, {i, Z - 5}, {5, i}, {X - 5, i}}) lampPost(p[0], p[1], 9, 2, PAINT);
		stairs(6, 23, 2, 3, 1, 8);
		loft(6, 31, 8, 32, 8, TILE);
		stairs(X - 8, 32, 0, 3, 1, 8);
		loft(X - 8, 23, X - 6, 24, 8, TILE);
		// まん中の大時計。下は待合、10 の高さに見晴らしの台
		b.f(25, 1, 25, 30, 9, 30, PAINT);
		for (int y : new int[] {1, 5, 9}) b.ring(25, 25, 30, 30, y, BRASS);
		b.ring(24, 24, 31, 31, 1, SL_PAINT);
		b.f(23, 10, 23, 32, 10, 32, TILE);
		b.ring(23, 23, 32, 32, 10, PAINT);
		for (int x : new int[] {23, 32}) for (int z : new int[] {23, 32}) {
			column(x, z, 1, 9);
			lampPost(x, z, 11, 2, PAINT);
		}
		b.f(25, 11, 25, 30, 20, 30, BRASS);
		for (int d = 0; d < 4; d++) for (int u = 0; u < 6; u++) for (int v = 0; v < 6; v++) {
			boolean hand = u == 2 && v >= 2 || v == 2 && u >= 2 && u < 5, corner = (u == 0 || u == 5) && (v == 0 || v == 5);
			b.s(d == 1 ? 30 : d == 3 ? 25 : 25 + u, 13 + v, d == 2 ? 30 : d == 0 ? 25 : 25 + u, corner ? BRASS : hand ? BLACK : PEARL);
		}
		b.f(26, 21, 26, 29, 22, 29, PAINT);
		b.f(27, 23, 27, 28, 25, 28, BRASS);
		b.f(27, 26, 27, 28, 26, 28, PEARL);
		for (double s : new double[] {24.8, 31.2}) {
			gear(28, 5, s, 2, 6, s < 28 ? 18 : -18);
			gear(s, 5, 28, 0, 6, s < 28 ? -18 : 18);
		}
		// 回廊から時計の台へ：南北は橋、東西は梁
		stairs(26, 6, 2, 4, 9, 2);
		loft(26, 8, 29, 22, 10, TILE);
		stairs(26, Z - 6, 0, 4, 9, 2);
		loft(26, 33, 29, Z - 8, 10, TILE);
		truss(6, 27, 22, 28, 12);
		truss(33, 27, X - 6, 28, 12);
		for (int[] p : new int[][] {{26, 13}, {29, 13}, {26, 42}, {29, 42}}) column(p[0], p[1], 1, 8);
		// 井の字の外の島：それぞれ別の造り
		pile(8, 8, 13, 13, 1, 6, 0, 0);
		clockPost(14, 14, 1);
		booth(42, 8, 47, 13, 1, 4, ROSEWOOD);
		for (int x = 41; x <= 48; x++) b.s(x, 5, 14, x % 2 == 0 ? CRIMSON : WHITE);
		garden(8, 42, 14, 47, 1, 8);
		b.f(41, 1, 41, 47, 3, 47, PAINT);
		b.f(41, 3, 41, 47, 3, 47, PARQUET);
		b.f(41, 1, 41, 43, 1, 47, SL_PAINT);
		b.f(41, 2, 41, 43, 3, 47, AIR);
		b.f(42, 1, 41, 43, 2, 47, PAINT);
		for (int z : new int[] {42, 46}) {
			b.s(45, 4, z, FENCE);
			b.s(45, 5, z, RED_CARPET);
			b.s(46, 4, z, ST_PAINT, 1);
		}
		lampPost(47, 44, 4, 3, PAINT);
		booth(24, 8, 25, 13, 1, 3, NAVY);
		booth(30, 8, 31, 13, 1, 3, NAVY);
		benches(24, 42, 2, 1);
		garden(24, 45, 31, 48, 1, 4);
		pile(10, 24, 13, 31, 1, 4, 0, 1);
		pile(42, 24, 45, 31, 1, 4, 1, 0);
		// 旗と吊り灯
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			int x = (int) Math.round(27.5 + Math.cos(a) * 17), z = (int) Math.round(27.5 + Math.sin(a) * 17);
			b.f(x, 22, z, x, 26, z, CHAIN);
			b.f(x, 15, z, x + 1, 21, z, i % 2 == 0 ? NAVY : CRIMSON);
			b.f(x, 14, z, x + 1, 14, z, BRASS);
		}
		for (int[] l : new int[][] {{19, 19}, {36, 19}, {19, 36}, {36, 36}}) {
			b.f(l[0], 17, l[1], l[0], 27, l[1], CHAIN);
			b.f(l[0] - 1, 16, l[1] - 1, l[0] + 1, 16, l[1] + 1, BRASS);
			b.f(l[0], 15, l[1], l[0], 15, l[1], PEARL);
		}
		focus(19, 1, 28);
	}

	private boolean inDome(int x, int y, int z) {
		double q = Math.hypot(x - 27.5, z - 27.5) / 27.2, h = (y - 14.5) / 15.4;
		return y >= 15 && y < T && q * q + h * h < 1;
	}

	/** 2本の貨物列車をはさむホーム。ホームは端から端まで助走路、車両の中・屋根・跨線橋が別の道。 */
	private void platform() {
		clouds();
		deck(1, 1, X - 1, 11, TILE);
		deck(1, 29, X - 1, Z - 1, TILE);
		deck(1, 1, 7, Z - 1, TILE);
		deck(X - 7, 1, X - 1, Z - 1, TILE);
		deck(8, 12, X - 8, 18, BALLAST);
		deck(8, 22, X - 8, 28, BALLAST);
		lane(1, 1, X - 1, 7, F, TILE);
		lane(1, Z - 7, X - 1, Z - 1, F, TILE);
		b.f(8, F, 11, X - 8, F, 11, GILT);
		b.f(8, F, 29, X - 8, F, 29, GILT);
		rails(8, 12, X - 15, true, F);
		rails(8, 22, X - 15, true, F);
		wagon(8, 12, 12, true, F, 0);
		wagon(22, 12, 10, true, F, 2);
		wagon(35, 12, 12, true, F, 0);
		wagon(9, 22, 10, true, F, 3);
		wagon(22, 22, 12, true, F, 0);
		wagon(37, 22, 10, true, F, 1);
		// 片持ちの屋根（跨線橋の階段の所は空ける）
		for (int s = 0; s < 2; s++) {
			int z0 = s == 0 ? 8 : 29, z1 = z0 + 2, post = z0 + 1;
			for (int[] run : s == 0 ? new int[][] {{8, 15}, {31, 47}} : new int[][] {{8, 24}, {41, 47}}) {
				for (int x = run[0]; x <= run[1]; x++) b.f(x, F + 7, z0, x, F + 7, z1, x % 4 == 0 ? PAINT : GLASS);
				for (int z : new int[] {z0, z1}) b.f(run[0], F + 7, z, run[1], F + 7, z, BRASS);
				for (int x = run[0] + 1; x <= run[1]; x += 7) {
					column(x, post, F + 1, F + 6);
					b.s(x + 1, F + 6, post, HANG_LANTERN);
				}
			}
		}
		benches(33, 8, 5, F + 1);
		benches(10, 29, 5, F + 1);
		pile(11, 9, 14, 10, F + 1, 3, 0, 0);
		pile(42, 29, 45, 30, F + 1, 3, 1, 0);
		clockPost(41, 9, F + 1);
		clockPost(17, 30, F + 1);
		// 跨線橋
		stairs(17, 8, 1, 3, F + 1, 9);
		stairs(38, 29, 3, 3, F + 1, 9);
		loft(26, 8, 29, 31, F + 9, SPRUCE);
		for (int z : new int[] {8, 31}) for (int x : new int[] {26, 29}) {
			column(x, z, F + 1, F + 7);
			lampPost(x, z, F + 10, 2, PAINT);
		}
		// 両端の広場
		booth(2, 16, 4, 23, F + 1, 4, CRIMSON);
		booth(X - 4, 16, X - 2, 23, F + 1, 4, NAVY);
		signalArm(X - 7, 9, F + 1, 9);
		signalArm(5, 30, F + 1, 9);
		// 列車の間のすき間を吹き上がる風で、屋根の上へ
		gadget(Kind.GUST, 20.5, CLOUDS, 20.5, 1, 17, 1, 0, 1, 0);
		gadget(Kind.GUST, 35.5, CLOUDS, 20.5, 1, 17, 1, 0, 1, 0);
		piers(new int[] {3, 13, 25, 37, 50}, new int[] {4, 14, 25, 35});
		focus(20, F + 1, 34);
	}

	/** 3本の線路に、形の違う貨車が並ぶ。車両の切れ目を縦横の助走路が貫く。 */
	private void yard() {
		clouds();
		deck(1, 1, X - 1, Z - 1, BALLAST);
		for (int x : new int[] {10, 20, 30}) rails(x, 1, Z - 1, false, F);
		for (int x : new int[] {1, 40}) {
			b.f(x, F + 1, 1, x + 6, F + 1, Z - 1, AIR);
			lane(x, 1, x + 6, Z - 1, F, SMOOTH);
		}
		for (int z : new int[] {16, 33}) {
			b.f(1, F + 1, z, X - 1, F + 1, z + 6, AIR);
			lane(1, z, X - 1, z + 6, F, SMOOTH);
		}
		// 継ぎ目の抜けた所は雲
		b.f(17, F, 3, 19, F, 13, AIR);
		b.f(27, F, 42, 29, F, 52, AIR);
		int spin = r.nextInt(3);
		for (int i = 0; i < 3; i++) {
			int x = 10 + i * 10;
			wagon(x, 2, 12, false, F, (i + spin) % 3 == 0 ? 0 : (i + spin) % 3 + 1);
			wagon(x, 42, 12, false, F, (i + spin) % 3 == 1 ? 0 : (i + spin) % 3 == 2 ? 1 : 2);
		}
		wagon(10, 24, 8, false, F, 0);
		// 給水の塔
		for (int x : new int[] {21, 25}) for (int z : new int[] {25, 29}) b.f(x, F + 1, z, x, F + 6, z, PAINT);
		b.disc(23.5, 27.5, 4.4, F + 7, PAINT);
		for (int y = 8; y <= 10; y++) b.disc(23.5, 27.5, 3.9, F + y, y == 9 ? BRASS : SPRUCE);
		b.disc(23.5, 27.5, 4.4, F + 11, PAINT);
		b.f(23, F + 1, 27, 23, F + 6, 27, COPPER);
		b.s(23, F + 3, 26, PEARL);
		// 石炭の積み台
		b.f(30, F + 1, 24, 36, F + 3, 31, SOOT);
		b.ring(30, 24, 36, 31, F + 3, IRON);
		b.f(31, F + 4, 25, 34, F + 4, 30, COAL);
		b.f(31, F + 5, 27, 33, F + 5, 30, COAL);
		b.f(30, F + 1, 24, 36, F + 1, 24, SL_SOOT);
		b.f(30, F + 2, 24, 36, F + 3, 24, AIR);
		// 上を渡る門形の起重機
		for (int x : new int[] {8, 38}) for (int z : new int[] {26, 29}) {
			b.f(x, F + 1, z, x, F + 12, z, PAINT);
			b.s(x, F + 5, z, PEARL);
		}
		truss(8, 26, 38, 26, F + 13);
		truss(8, 29, 38, 29, F + 13);
		b.f(32, F + 13, 26, 34, F + 13, 29, GRATE);
		b.f(33, F + 9, 27, 33, F + 12, 28, CHAIN);
		b.f(31, F + 7, 26, 35, F + 8, 29, CRIMSON);
		b.f(8, F + 1, 27, 8, F + 13, 27, LADDER, 1);
		b.f(7, F + 1, 27, 7, F + 13, 27, PAINT);
		for (int z : new int[] {15, 32}) signalArm(8, z, F + 1, 9);
		signalArm(38, 40, F + 1, 9);
		for (int[] l : new int[][] {{18, 15}, {28, 23}, {38, 15}, {18, 40}, {9, 40}, {28, 32}, {38, 32}, {18, 32}}) lampPost(l[0], l[1], F + 1, 4, PAINT);
		piers(new int[] {3, 12, 22, 32, 42}, new int[] {4, 18, 35, 51});
		focus(23, F + 1, 36);
	}

	/** 雲海を渡る2本の鉄橋。間は跳び石と風、弓なりの骨組みの上も走れる。 */
	private void bridge() {
		clouds();
		deck(1, 1, X - 1, 8, SPRUCE);
		deck(1, 23, X - 1, Z - 1, SPRUCE);
		deck(1, 1, 7, Z - 1, TILE);
		deck(X - 7, 1, X - 1, Z - 1, TILE);
		lane(1, 1, X - 1, 7, F, SPRUCE);
		lane(1, 24, X - 1, Z - 1, F, SPRUCE);
		for (int x = 8; x <= X - 8; x += 3) for (int z : new int[] {1, 24}) b.f(x, F, z + 1, x, F, z + 5, DARKWOOD);
		b.f(8, F - 1, 1, X - 8, F - 1, 8, TOP_PAINT);
		b.f(8, F - 1, 23, X - 8, F - 1, Z - 1, TOP_PAINT);
		// まん中の橋脚の島
		deck(26, 8, 37, 23, TILE);
		b.disc(32, 16, 5, F, PAINT);
		b.disc(32, 16, 4, F, TILE);
		b.disc(32, 16, 1.5, F, BRASS);
		// 弓（幅2）と吊り材
		for (int z : new int[] {8, 22}) {
			int last = 0;
			for (int x = 8; x <= X - 8; x++) {
				double u = (x - X / 2.0) / (X / 2.0 - 8);
				int h = F + 1 + (int) Math.round(14 * (1 - u * u));
				b.f(x, h, z, x, h, z + 1, x % 8 == 7 ? BRASS : PAINT);
				if (last > 0) for (int y = Math.min(h, last) + 1; y < Math.max(h, last); y++) b.f(x, y, z, x, y, z + 1, PAINT);
				last = h;
				int edge = z == 8 ? 8 : 23;
				if (x % 6 == 1 && (x < 25 || x > 38)) {
					b.f(x, F + 1, edge, x, h - 1, edge, PAINT);
					if (h > F + 6) b.s(x, F + 4, edge, PEARL);
				}
			}
		}
		// 弓どうしを結ぶ渡り梁（跳んで渡れる段違い）
		for (int x : new int[] {19, 24, 38, 43}) {
			double u = (x - X / 2.0) / (X / 2.0 - 8);
			int h = F + 1 + (int) Math.round(14 * (1 - u * u));
			truss(x, 8, x + 1, 23, h);
		}
		b.f(30, F + 15, 8, 33, F + 15, 23, GRATE);
		for (int z : new int[] {12, 19}) {
			b.f(31, F + 12, z, 31, F + 14, z, CHAIN);
			b.s(31, F + 11, z, PEARL);
		}
		// 跳び石：切れた桁の残り
		for (int[] p : new int[][] {{10, 14, 1}, {20, 13, 2}, {42, 14, 2}, {51, 13, 1}}) {
			b.f(p[0], F + p[2], p[1], p[0] + 3, F + p[2], p[1] + 3, RUST);
			b.ring(p[0], p[1], p[0] + 3, p[1] + 3, F + p[2], PAINT);
			b.f(p[0] + 1, 1, p[1] + 1, p[0] + 2, F + p[2] - 1, p[1] + 2, PAINT);
		}
		gadget(Kind.GUST, 16.5, CLOUDS, 18.5, 1, 24, 1, 0, 1, 0);
		gadget(Kind.GUST, 47.5, CLOUDS, 11.8, 1, 24, 1, 0, 1, 0);
		// 両端の広場
		booth(1, 12, 3, 19, F + 1, 4, CRIMSON);
		booth(X - 3, 12, X - 1, 19, F + 1, 4, NAVY);
		pile(5, 11, 6, 14, F + 1, 3, 0, 0);
		clockPost(X - 6, 16, F + 1);
		signalArm(27, 10, F + 1, 8);
		signalArm(34, 21, F + 1, 8);
		for (int[] p : new int[][] {{3, 4}, {18, 4}, {31, 4}, {44, 4}, {58, 4}, {3, 26}, {18, 26}, {31, 26}, {44, 26}, {58, 26}, {31, 15}}) pier(p[0], p[1]);
		focus(32, F + 1, 16);
	}

	/** 丸い見晴らし台。十字の助走路のまわりに、風の吹き上げる穴と上の輪。 */
	private void terrace() {
		clouds();
		b.disc(20, 20, 18.6, F, PAINT);
		b.disc(20, 20, 17.8, F, TILE);
		b.disc(20, 20, 12.4, F, ENAMEL);
		lane(1, 17, X - 1, 23, F, TILE);
		lane(17, 1, 23, Z - 1, F, TILE);
		b.disc(20.5, 20.5, 5.4, F, PAINT);
		b.disc(20.5, 20.5, 4.6, F, TILE);
		for (int i = 0; i < 8; i++) for (double q = 0.6; q < (i % 2 == 0 ? 4.4 : 2.8); q += 0.4)
			b.s((int) Math.floor(20.5 + Math.cos(Math.PI * i / 4) * q), F, (int) Math.floor(20.5 + Math.sin(Math.PI * i / 4) * q), i % 2 == 0 ? BRASS : NAVY);
		// 風の穴
		for (double c : new double[] {12.5, 27}) {
			b.disc(c, c, 3.6, F, BRASS);
			b.disc(c, c, 2.6, F, AIR);
			gadget(Kind.GUST, c, CLOUDS, c, 1, 19, 1, 0, 1, 0);
		}
		// 上の輪。北東の階段か風で上がる
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) {
			double q = Math.hypot(x - 19.5, z - 19.5);
			if (q > 14 && q <= 18) b.s(x, F + 9, z, q > 17 || q <= 14.9 ? PAINT : SPRUCE);
		}
		stairs(25, 12, 1, 3, F + 1, 9);
		b.f(34, F + 10, 12, 36, F + 12, 14, AIR);
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			int x = (int) Math.round(19.5 + Math.cos(a) * 16), z = (int) Math.round(19.5 + Math.sin(a) * 16);
			column(x, z, F + 1, F + 8);
			if (i % 2 == 0) {
				b.f(x, F + 10, z, x, F + 12, z, PAINT);
				gadget(Kind.SAIL, x + 0.5, F + 11.5, z + 1.6, 2, 5, 120 + i * 10, 0, 1, 0);
			} else lampPost(x, z, F + 10, 2, PAINT);
		}
		// 南西：帆布の茶店。屋根に乗れる
		b.f(8, F + 1, 26, 14, F + 1, 32, TOP_PAINT);
		b.f(8, F + 1, 26, 14, F + 1, 32, SL_PAINT);
		for (int x : new int[] {8, 14}) for (int z : new int[] {26, 32}) b.f(x, F + 1, z, x, F + 5, z, PAINT);
		for (int x = 7; x <= 15; x++) for (int z = 25; z <= 33; z++) b.s(x, F + 6, z, (x + z) / 2 % 2 == 0 ? WHITE : TEAL);
		b.f(10, F + 6, 28, 12, F + 6, 30, PAINT);
		b.s(11, F + 5, 29, PEARL);
		b.f(10, F + 1, 29, 12, F + 2, 29, SPRUCE);
		b.s(11, F + 3, 29, CAULDRON);
		// 北東：階段の下の望遠鏡
		b.f(28, F + 1, 7, 30, F + 2, 9, PAINT);
		b.f(29, F + 3, 8, 29, F + 4, 8, BRASS);
		b.f(30, F + 5, 7, 31, F + 5, 7, COPPER);
		b.s(29, F + 5, 8, COPPER_GREEN);
		pile(25, 15, 28, 16, F + 1, 3, 0, 1);
		// 北西と南東：風の穴のまわりの腰掛け
		seat(9, 6, 2, 4, F + 1);
		seat(28, 35, 0, 4, F + 1);
		lampPost(15, 15, F + 1, 4, PAINT);
		lampPost(24, 24, F + 1, 4, PAINT);
		lampPost(15, 25, F + 1, 4, PAINT);
		piers(new int[] {9, 19, 29}, new int[] {4, 19, 34});
		focus(20, F + 1, 20);
	}

	/** 機関車を載せて回す円い台。十字の助走路の外に、運転小屋と石炭の台。 */
	private void turntable() {
		clouds();
		deck(1, 1, X - 1, Z - 1, TILE);
		// 角を落とす
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) if (x + z < 10 || X - x + Z - z < 10 || x + Z - z < 10 || X - x + z < 10) b.s(x, F, z, AIR);
		lane(1, 20, X - 1, 26, F, TILE);
		lane(20, 1, 26, Z - 1, F, TILE);
		// 台と、まわりの細い堀
		b.disc(37, 37, 9.7, F, AIR);
		b.disc(37, 37, 8.3, F, SPRUCE);
		b.disc(37, 37, 8.3, F - 1, PAINT);
		b.f(36, 1, 36, 38, F - 2, 38, PAINT);
		for (int i = 0; i < 72; i++) {
			double a = Math.PI * i / 36;
			b.s((int) Math.floor(37 + Math.cos(a) * 7.8), F, (int) Math.floor(37 + Math.sin(a) * 7.8), BRASS);
		}
		b.f(27, F, 35, 29, F, 39, GRATE);
		b.f(35, F, 27, 39, F, 29, GRATE);
		loco(30, 34, true, F, 15);
		// 北東：高床の運転小屋
		b.f(30, F + 1, 3, 43, F + 3, 13, PAINT);
		b.f(31, F + 3, 4, 42, F + 3, 12, SPRUCE);
		for (int x = 31; x <= 42; x++) b.f(x, F + 1, 13, x, F + 2, 13, x % 4 == 0 ? BRASS : BRICK);
		stairs(27, 6, 1, 4, F + 1, 3);
		booth(34, 4, 41, 9, F + 4, 4, CRIMSON);
		b.f(42, F + 4, 5, 42, F + 5, 8, IRON);
		signalArm(32, 4, F + 4, 8);
		for (int x : new int[] {31, 42}) lampPost(x, 12, F + 4, 3, PAINT);
		// 北西：石炭と水
		pile(9, 8, 14, 13, F + 1, 5, 0, 0);
		b.f(4, F + 1, 9, 7, F + 5, 13, SOOT);
		b.f(5, F + 5, 10, 6, F + 6, 12, COAL);
		b.f(4, F + 3, 9, 7, F + 3, 13, IRON);
		b.f(9, F + 1, 5, 9, F + 8, 5, PAINT);
		b.f(10, F + 8, 5, 14, F + 8, 5, COPPER);
		b.f(14, F + 5, 5, 14, F + 7, 5, CHAIN);
		b.s(9, F + 4, 5, PEARL);
		// 南西：屋根だけの部品置き場。屋根から門形の信号橋へ
		for (int x : new int[] {3, 13}) for (int z : new int[] {26, 32, 38}) column(x, z, F + 1, F + 5);
		for (int x = 2; x <= 14; x++) b.f(x, F + 6, 25, x, F + 6, 39, x % 4 == 2 ? PAINT : GLASS);
		b.ring(2, 25, 14, 39, F + 6, BRASS);
		pile(4, 33, 7, 38, F + 1, 4, 0, 1);
		for (int z : new int[] {28, 30, 32}) gear(10, F + 2.8, z, 2, 3.6, 0);
		b.f(9, F + 1, 27, 10, F + 1, 33, IRON);
		b.f(13, F + 7, 28, 13, F + 10, 28, PAINT);
		b.f(28, F + 1, 28, 28, F + 10, 28, PAINT);
		truss(13, 28, 28, 28, F + 11);
		for (int x : new int[] {18, 23}) {
			b.s(x, F + 12, 28, BRASS);
			b.s(x, F + 13, 28, x == 18 ? RUBY : JADE);
			b.s(x, F + 9, 27, BULB);
		}
		for (int[] l : new int[][] {{15, 18}, {28, 18}, {18, 32}, {28, 14}, {44, 14}, {14, 44}, {18, 44}, {44, 18}}) lampPost(l[0], l[1], F + 1, 4, PAINT);
		piers(new int[] {8, 18, 38}, new int[] {6, 18, 42});
		focus(23, F + 1, 23);
	}

	/** 腕木の信号を束ねる塔。床は十字の助走路、壁ぎわの回廊が 16 と 32 にある。 */
	private void signal() {
		shell(TILE, PAINT, ENAMEL, BRASS, PAINT);
		posts();
		// 上へ行くほど硝子が多い
		for (int y = 9; y < T; y++) for (int i = 2; i < X - 1; i++) if (y % 8 != 0 && y % 8 != 7 && i % 8 != 0 && (y > 20 || i % 8 > 2 && i % 8 < 7))
			for (int[] p : new int[][] {{i, 0}, {i, Z}, {0, i}, {X, i}}) b.s(p[0], y, p[1], y > 32 ? SKY : GLASS);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, TILE, CALCITE);
		lane(1, 17, X - 1, 23, 0, TILE);
		lane(17, 1, 23, Z - 1, 0, TILE);
		b.disc(20.5, 20.5, 5.4, 0, NAVY);
		b.disc(20.5, 20.5, 4.5, 0, TILE);
		b.disc(20.5, 20.5, 2, 0, BRASS);
		// 2つの回廊
		for (int y : new int[] {16, 32}) {
			for (int[] e : new int[][] {{1, 1, X - 1, 5}, {1, Z - 5, X - 1, Z - 1}, {1, 1, 5, Z - 1}, {X - 5, 1, X - 1, Z - 1}}) b.f(e[0], y, e[1], e[2], y, e[3], TILE);
			b.ring(5, 5, X - 5, Z - 5, y, PAINT);
			b.ring(5, 5, X - 5, Z - 5, y - 1, TOP_PAINT);
			for (int i : new int[] {13, 26}) for (int[] p : new int[][] {{i, 5}, {i, Z - 5}, {5, i}, {X - 5, i}}) lampPost(p[0], p[1], y + 1, 2, PAINT);
		}
		// 北西の折り返し階段：0→8→16
		stairs(2, 6, 2, 4, 1, 8);
		loft(2, 14, 11, 16, 8, SPRUCE);
		stairs(8, 13, 0, 4, 9, 8);
		b.f(7, 1, 14, 7, 7, 14, PAINT);
		// 南東の折り返し階段：16→24→32
		stairs(30, 33, 0, 4, 17, 8);
		loft(26, 23, 33, 25, 24, SPRUCE);
		stairs(26, 26, 2, 4, 25, 8);
		// 昇降台：北東は床から 16 へ、南西は 16 から 32 へ
		gadget(Kind.LIFT, 30, 0.94, 10, 1, 3.6, 1, 15, 1, 0);
		b.f(28, 16, 6, 31, 16, 7, GRATE);
		b.f(28, 0, 8, 31, 0, 11, IRON);
		b.f(6, 16, 26, 13, 16, 33, SPRUCE);
		b.ring(6, 26, 13, 33, 16, PAINT);
		gadget(Kind.LIFT, 10, 16.94, 30, 1, 3.6, 1, 15, 1, 120);
		b.f(6, 32, 28, 7, 32, 31, GRATE);
		for (int x : new int[] {27, 32}) for (int z : new int[] {7, 12}) b.f(x, 1, z, x, z == 7 ? 15 : 20, z, PAINT);
		b.ring(27, 7, 32, 12, 20, BRASS);
		for (int x : new int[] {7, 12}) for (int z : new int[] {27, 32}) b.f(x, 1, z, x, 15, z, PAINT);
		// 塔の中を横切る梁：階段の踊り場から、別の角へ
		truss(12, 14, 26, 15, 11);
		truss(24, 25, 25, 34, 20);
		truss(14, 26, 25, 27, 20);
		truss(19, 6, 20, Z - 6, 28);
		// 床の四隅：てこの台、荷の山、信号の倉
		b.f(6, 1, 25, 14, 1, 26, PAINT);
		for (int x = 6; x <= 14; x++) b.f(x, 2, 25, x, 3, 25, x % 3 == 0 ? ROD : IRONBARS);
		b.f(8, 1, 29, 11, 3, 32, PAINT);
		b.f(8, 3, 29, 11, 3, 32, BRASS);
		pile(26, 26, 33, 33, 1, 6, 1, 1);
		pile(33, 13, 36, 14, 1, 3, 1, 0);
		// 壁の信号の腕
		for (int i = 0; i < 4; i++) {
			int y = 10 + i * 7;
			Mat m = i % 2 == 0 ? CRIMSON : JADE;
			b.f(X - 6, y + 1, 9, X - 2, y + 1, 9, m == JADE ? BRASS : m);
			b.s(X - 7, y + 1, 9, PEARL);
		}
		b.f(X - 1, 9, 9, X - 1, 15, 9, PAINT);
		gear(20, 32.6, 20, 1, 9, 30);
		gear(1.6, 24, 20, 0, 7, -20);
		// 塔の灯
		b.f(17, T - 5, 17, 22, T - 1, 22, GLASS);
		b.f(18, T - 4, 18, 21, T - 2, 21, PEARL);
		b.ring(17, 17, 22, 22, T - 5, BRASS);
		for (int d = 0; d < 4; d++) b.f(20 + Grid.DX[d] * 3, T - 1, 20 + Grid.DZ[d] * 3, 20 + Grid.DX[d] * 18, T - 1, 20 + Grid.DZ[d] * 18, PAINT);
		for (int[] l : new int[][] {{14, 20}, {26, 20}}) {
			b.f(l[0], 13, l[1], l[0], T - 6, l[1], CHAIN);
			b.f(l[0] - 1, 12, l[1] - 1, l[0] + 1, 12, l[1] + 1, TOP_PAINT);
			b.s(l[0], 12, l[1], BRASS);
			b.s(l[0], 11, l[1], PEARL);
		}
		focus(20, 1, 20);
	}

	/** 3階ぶんの荷さばき。両わきは助走路、まん中に吹き抜けのある倉と2台の昇降台。 */
	private void lifts() {
		hall(TILE, BALLAST, ENAMEL);
		lane(1, 1, 7, Z - 1, 0, TILE);
		lane(32, 1, 38, Z - 1, 0, TILE);
		// 2階：吹き抜けを囲む
		for (int[] e : new int[][] {{10, 1, 29, 14}, {10, 33, 29, Z - 1}, {10, 15, 14, 32}, {25, 15, 29, 32}}) loft(e[0], e[1], e[2], e[3], 8, SPRUCE);
		// 3階：細い回廊と、東西の扉への渡り
		for (int[] e : new int[][] {{10, 10, 29, 14}, {10, 33, 29, 37}, {10, 15, 14, 32}, {25, 15, 29, 32}, {1, 16, 9, 23}, {30, 24, X - 1, 31}}) loft(e[0], e[1], e[2], e[3], 16, SPRUCE);
		stairs(15, 31, 0, 3, 1, 8);
		loft(15, 22, 17, 23, 8, SPRUCE);
		stairs(22, 15, 2, 3, 9, 8);
		loft(22, 23, 24, 24, 16, SPRUCE);
		for (int x : new int[] {10, 29}) for (int z : new int[] {1, 14, 23, 33, Z - 1}) if (z != 23) {
			column(x, z, 1, 7);
			column(x, z, 9, z == 1 || z == Z - 1 ? T - 1 : 15);
		}
		// 昇降台の枠
		int i = 0;
		for (int[] c : new int[][] {{20, 17, 7}, {20, 31, 15}}) {
			b.f(18, 0, c[1] - 2, 21, 0, c[1] + 1, IRON);
			gadget(Kind.LIFT, c[0], 0.94, c[1], 1, 3.6, 1, c[2], 1, i++ * 90);
			gear(c[0], T - 3.4, c[1], 0, 5, 40);
		}
		// 倉の下：積み荷の棚
		for (int z : new int[] {3, 8, 36, 41}) for (int x = 13; x <= 26; x++) {
			if (x >= 17 && x <= 22) continue;
			boolean post = x == 13 || x == 16 || x == 23 || x == 26;
			for (int y = 1; y <= 5; y++) b.f(x, y, z, x, y, z + 1, post ? PAINT : y % 2 == 0 ? SPRUCE : BAGS[r.nextInt(BAGS.length)]);
		}
		b.f(23, 1, 28, 24, 3, 31, BARREL);
		b.f(23, 1, 26, 24, 1, 27, NAVY);
		// 2階と3階の荷
		pile(11, 5, 14, 8, 9, 5, 0, 1);
		pile(25, 40, 28, 43, 9, 5, 1, 0);
		pile(12, 34, 13, 37, 17, 3, 0, 1);
		pile(26, 10, 27, 13, 17, 3, 1, 0);
		b.f(18, 9, 10, 21, 9, 11, BRASS);
		clockPost(20, 42, 9);
		// 天井の走り梁：3階から乗れる
		truss(5, 1, 6, Z - 1, 21);
		truss(33, 1, 34, Z - 1, 21);
		truss(7, 19, 32, 20, 21);
		skylight();
		ribs(8);
		for (int[] l : new int[][] {{4, 8}, {4, 38}, {35, 10}, {35, 40}}) pendant(l[0], l[1], 13);
		for (int[] l : new int[][] {{20, 24}, {13, 24}, {27, 28}}) pendant(l[0], l[1], 22);
		for (int[] l : new int[][] {{20, 6}, {12, 12}, {27, 12}, {20, 39}, {12, 27}, {27, 20}, {12, 39}}) b.s(l[0], 6, l[1], HANG_LANTERN);
		for (int[] l : new int[][] {{20, 6}, {12, 12}, {27, 12}, {20, 39}, {12, 27}, {27, 20}, {12, 39}}) b.s(l[0], 7, l[1], PAINT);
		focus(5, 1, 36);
	}

	/** 大風車を回す風の通り道。塔のまわりを助走路が一周し、吹き上げで上の回廊へ。 */
	private void mill() {
		shell(TILE, PAINT, CALCITE, BRASS, PAINT);
		posts();
		for (int y = 18; y < T - 1; y++) if (y % 8 != 0 && y % 8 != 7) for (int i = 2; i < X - 1; i++) if (i % 8 != 0) for (int[] p : new int[][] {{i, 0}, {i, Z}, {0, i}, {X, i}}) b.s(p[0], y, p[1], GLASS);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, TILE, SMOOTH);
		lane(1, 1, X - 1, 7, 0, TILE);
		lane(1, Z - 7, X - 1, Z - 1, 0, TILE);
		lane(1, 1, 7, Z - 1, 0, TILE);
		lane(X - 7, 1, X - 1, Z - 1, 0, TILE);
		// 回廊
		for (int[] e : new int[][] {{1, 1, X - 1, 5}, {1, Z - 5, X - 1, Z - 1}, {1, 1, 5, Z - 1}, {X - 5, 1, X - 1, Z - 1}}) b.f(e[0], 16, e[1], e[2], 16, e[3], SPRUCE);
		b.ring(5, 5, X - 5, Z - 5, 16, PAINT);
		b.ring(5, 5, X - 5, Z - 5, 15, TOP_PAINT);
		// まん中の塔：四方に開いた口、8 と 16 に床、芯は風の通り道
		for (int y = 1; y <= 20; y++) for (int x = 11; x <= 28; x++) for (int z = 11; z <= 28; z++) {
			double q = Math.hypot(x - 19.5, z - 19.5);
			boolean way = Math.abs(x - 19.5) < 3 || Math.abs(z - 19.5) < 3;
			if (q > 7.4 && q <= 8.4 && !(way && (y < 7 || y > 8 && y < 14 || y > 16 && y < 20))) b.s(x, y, z, y % 8 == 0 || y == 20 ? BRASS : way ? PAINT : y <= 2 ? PAINT : y % 4 == 3 && !way ? AMBER : CALCITE);
			if ((y == 8 || y == 16) && q <= 7.4 && q > 3) b.s(x, y, z, q < 4 ? BRASS : SPRUCE);
			if (y == 20 && q <= 7.4 && q > 5.6) b.s(x, y, z, PAINT);
		}
		b.disc(20, 20, 7.4, 0, PAINT);
		b.disc(20, 20, 6.4, 0, SMOOTH);
		b.disc(20, 20, 2.6, 0, IRON);
		b.f(19, 0, 19, 20, 0, 20, GRATE);
		gadget(Kind.GUST, 20, 1, 20, 1, 25, 1, 0, 1, 0);
		for (int[] l : new int[][] {{15, 15}, {24, 15}, {15, 24}, {24, 24}}) for (int y : new int[] {7, 15}) b.s(l[0], y, l[1], PEARL);
		// 塔の外を巻く階段：西で 8 へ、南で 16 へ
		stairs(9, 11, 2, 3, 1, 8);
		loft(9, 19, 11, 30, 8, SPRUCE);
		b.f(12, 8, 18, 12, 8, 21, SPRUCE);
		stairs(12, 28, 1, 3, 9, 8);
		b.f(20, 16, 28, 25, 16, 33, SPRUCE);
		b.ring(20, 28, 25, 33, 16, PAINT);
		b.f(17, 16, 6, 22, 16, 11, SPRUCE);
		b.f(28, 16, 17, 33, 16, 22, SPRUCE);
		b.f(18, 16, 27, 21, 16, 28, SPRUCE);
		for (int z : new int[] {19, 30}) column(9, z, 1, 7);
		// 風車と歯車
		gadget(Kind.SAIL, 20, 27, 20, 1, 24, 40, 0, 1, 0);
		gadget(Kind.SAIL, 32, 24, 1.8, 2, 9, 90, 0, 1, 0);
		gadget(Kind.SAIL, 8, 24, Z - 0.8, 2, 9, -90, 0, 1, 0);
		b.f(1, 29, 19, X - 1, 29, 20, PAINT);
		b.f(19, 29, 1, 20, 29, Z - 1, PAINT);
		b.f(19, 28, 19, 20, 28, 20, BRASS);
		gear(28.8, 12, 25, 0, 6, 40);
		gear(28.8, 12, 14.6, 0, 5, -48);
		// 風を詰めた袋の山と、送り管
		for (int[] p : new int[][] {{27, 9, 30, 12}, {27, 27, 30, 30}}) {
			b.f(p[0], 1, p[1], p[2], 2, p[3], WHITE);
			b.f(p[0] + 1, 3, p[1] + 1, p[2], 4, p[3], SKY);
			b.f(p[0] + 2, 5, p[1] + 2, p[2], 5, p[3], WHITE);
			b.f(p[0], 2, p[1], p[2], 2, p[1], BRASS);
		}
		b.f(31, 1, 15, 31, 14, 15, COPPER);
		b.f(31, 14, 15, 31, 14, 25, COPPER);
		b.f(31, 1, 25, 31, 14, 25, COPPER);
		for (int z : new int[] {15, 25}) b.s(31, 5, z, BRASS);
		for (int[] l : new int[][] {{8, 8}, {31, 8}, {31, 31}, {8, 31}}) {
			b.f(l[0], 13, l[1], l[0], T - 1, l[1], CHAIN);
			b.f(l[0] - 1, 12, l[1] - 1, l[0] + 1, 12, l[1] + 1, TOP_PAINT);
			b.s(l[0], 12, l[1], BRASS);
			b.s(l[0], 11, l[1], PEARL);
		}
		for (int i : new int[] {13, 26}) for (int[] p : new int[][] {{i, 5}, {i, Z - 5}, {5, i}, {X - 5, i}}) lampPost(p[0], p[1], 17, 2, PAINT);
		focus(5, 1, 34);
	}

	/** 2本の整備線。ホームのような高い足場が機関車をはさみ、天井を起重機が渡る。 */
	private void shed() {
		hall(BALLAST, TUFF, BRICK);
		lane(1, 1, X - 1, 7, 0, SMOOTH);
		lane(1, Z - 7, X - 1, Z - 1, 0, SMOOTH);
		lane(16, 1, 22, Z - 1, 0, SMOOTH);
		rails(24, 12, X - 24, true, 0);
		rails(24, 21, X - 24, true, 0);
		loco(26, 12, true, 0, 22);
		wagon(25, 21, 10, true, 0, 3);
		wagon(37, 21, 12, true, 0, 1);
		// 足場：南北2本と、奥のつなぎ
		stairs(24, 8, 1, 3, 1, 9);
		loft(33, 8, 53, 10, 9, GRATE);
		loft(33, 29, 53, 31, 9, GRATE);
		loft(50, 11, 53, 28, 9, GRATE);
		stairs(24, 29, 1, 3, 1, 9);
		for (int x : new int[] {35, 44, 53}) for (int z : new int[] {10, 29}) column(x, z, 1, 8);
		b.f(39, 9, 11, 41, 9, 12, GRATE);
		// 西の整備広場
		b.disc(8.5, 19.5, 5.6, 0, PAINT);
		b.disc(8.5, 19.5, 4.8, 0, STONEBRICK);
		b.f(1, 1, 9, 12, 1, 11, TOP_PAINT);
		b.f(1, 1, 9, 12, 1, 9, PAINT);
		b.f(1, 2, 9, 12, 3, 9, PAINT);
		for (int x = 2; x <= 11; x += 2) b.s(x, 3, 9, x % 4 == 0 ? BRASS : IRON);
		for (int x : new int[] {3, 8}) b.s(x, 2, 10, x == 3 ? CANDLES : CAULDRON);
		for (int x : new int[] {2, 6, 10}) gear(x + 0.5, 3, 28.5, 0, 5, 0);
		b.f(1, 1, 28, 13, 1, 28, IRON);
		pile(1, 25, 4, 26, 1, 3, 0, 1);
		// 天井の起重機：走り梁は端から端まで走れる
		truss(1, 9, X - 1, 9, 15);
		truss(1, 30, X - 1, 30, 15);
		b.f(12, 15, 10, 13, 15, 29, PAINT);
		b.f(12, 16, 18, 13, 17, 21, BRASS);
		b.f(12, 10, 19, 12, 14, 19, CHAIN);
		b.f(12, 10, 20, 12, 14, 20, CHAIN);
		b.f(9, 8, 18, 15, 9, 21, OLIVE);
		b.f(10, 8, 18, 10, 9, 21, BRASS);
		b.f(14, 8, 18, 14, 9, 21, BRASS);
		ribs(8);
		skylight();
		gear(28, 14, 1.4, 2, 9, 14);
		gear(36.4, 14, 1.4, 2, 7, -18);
		for (int[] l : new int[][] {{8, 5}, {27, 5}, {47, 5}, {8, 34}, {27, 34}, {47, 34}, {19, 14}, {19, 25}, {37, 20}, {47, 20}, {4, 19}}) pendant(l[0], l[1], 12);
		for (int x : new int[] {38, 47}) for (int z : new int[] {9, 30}) {
			b.s(x, 8, z, PAINT);
			b.s(x, 7, z, HANG_LANTERN);
		}
		crates(48, 9, 1, 3);
		crates(37, 29, 1, 2);
		focus(8, 1, 19);
	}

	// ===== 小部屋 =====

	/** 2階どうしをつなぐ渡り廊下の下を、線路と助走路が抜ける。 */
	private void overpass() {
		hall(TILE, CALCITE, ENAMEL);
		lane(1, 1, X - 1, 7, 0, TILE);
		lane(1, 17, X - 1, 22, 0, TILE);
		loft(1, 1, 5, 14, 8, SPRUCE);
		loft(34, 9, X - 1, Z - 1, 8, SPRUCE);
		loft(6, 9, 33, 11, 8, SPRUCE);
		b.f(5, 8, 10, 6, 8, 10, SPRUCE);
		b.f(33, 8, 10, 34, 8, 10, SPRUCE);
		// 廊下のわきを登る階段
		stairs(12, 12, 1, 3, 1, 8);
		b.f(20, 8, 12, 22, 8, 14, SPRUCE);
		b.ring(20, 12, 22, 14, 8, PAINT);
		b.f(20, 8, 12, 22, 8, 12, SPRUCE);
		for (int x : new int[] {6, 33}) column(x, 9, 1, 7);
		column(22, 14, 1, 7);
		column(5, 14, 1, 7);
		// 廊下の下に止まった荷車と、売店
		booth(8, 9, 11, 13, 1, 4, CRIMSON);
		b.f(24, 1, 9, 32, 1, 14, SOOT);
		for (int x : new int[] {25, 30}) b.f(x, 1, 9, x + 1, 1, 14, BLACK);
		pile(25, 10, 32, 13, 2, 3, 1, 0);
		// 信号の門。廊下から跳び乗れる
		truss(1, 15, 33, 15, 12);
		for (int x : new int[] {9, 17, 25, 31}) {
			b.s(x, 13, 15, BRASS);
			b.s(x, 14, 15, x % 4 == 1 ? RUBY : JADE);
		}
		b.f(19, 12, 1, 20, 12, 14, PAINT);
		wallClock(2, 19, 9, 3);
		board(9, 10, 16, 12, 0);
		board(24, 10, 31, 12, 0);
		skylight();
		for (int[] l : new int[][] {{12, 5}, {27, 5}, {8, 20}, {19, 20}, {30, 20}}) pendant(l[0], l[1], 11);
		for (int x : new int[] {13, 28}) b.s(x, 7, 10, PEARL);
		focus(16, 1, 5);
	}

	/** 車両の内側：丸い屋根、窓の帯、木の床。扉の並ぶ側は端から端まで助走路。 */
	private void carriage(Mat side, Mat line) {
		shell(SPRUCE, side, side, line, ENAMEL);
		b.f(1, 0, 1, X - 1, 0, Z - 1, PARQUET);
		lane(1, 9, X - 1, Z - 1, 0, PARQUET);
		for (int z = 1; z < Z; z++) {
			double u = Math.abs(z - Z / 2.0) / (Z / 2.0);
			int drop = (int) Math.round(3 * u * u * u);
			if (drop > 0) b.f(1, T - drop, z, X - 1, T - 1, z, ENAMEL);
		}
		for (int x = 1; x < X; x++) {
			if (x % 8 == 0) {
				for (int z : new int[] {0, Z}) wallPost(x, z);
				for (int z = 3; z < Z - 2; z++) b.s(x, T - 1, z, line);
				continue;
			}
			if (x % 8 != 1 && x % 8 != 7) for (int z : new int[] {0, Z}) b.f(x, 9, z, x, 11, z, GLASS);
		}
		for (int x = 4; x < X; x += 8) b.f(x - 1, T, 7, x + 1, T, 8, PEARL);
	}

	/** 二階建ての寝台車。下は個室、上は寝台の並ぶ廊下。 */
	private void sleeper() {
		carriage(NAVY, BRASS);
		stairs(1, 5, 1, 3, 1, 7);
		loft(8, 1, X - 1, 7, 7, PARQUET);
		b.f(8, 7, 5, 8, 7, 7, PARQUET);
		// 下の個室：厚い仕切りの上は梁
		for (int x : new int[] {16, 23, 30, 37}) b.f(x, 1, 1, x, 6, 6, ROSEWOOD);
		for (int x : new int[] {17, 24, 31}) {
			b.f(x, 1, 1, x + 5, 1, 2, SL_DARK);
			b.f(x, 2, 1, x + 4, 2, 2, x % 2 == 0 ? RED_CARPET : BLUE_CARPET);
			b.f(x + 5, 1, 1, x + 5, 2, 2, WHITE);
			b.f(x, 4, 1, x + 5, 4, 1, TOP_DARK);
			b.f(x, 6, 7, x + 5, 6, 7, CRIMSON);
			b.s(x + 2, 6, 4, HANG_LANTERN);
		}
		b.s(11, 6, 5, HANG_LANTERN);
		pile(1, 1, 6, 4, 1, 3, 0, 0);
		// 上の寝台
		for (int x : new int[] {10, 18, 26, 34}) {
			b.f(x, 8, 1, x + 3, 8, 3, SL_DARK);
			b.f(x, 9, 1, x + 2, 9, 3, x % 4 == 2 ? BLUE_CARPET : RED_CARPET);
			b.f(x + 3, 8, 1, x + 3, 9, 3, WHITE);
			b.f(x + 4, 8, 1, x + 4, 11, 2, CRIMSON);
			b.s(x + 4, 12, 2, BRASS);
		}
		// 網棚の梁
		truss(8, 8, X - 1, 8, 12);
		for (int x : new int[] {12, 20, 28, 36}) b.s(x, 9, 8, HANG_LANTERN);
		pile(33, 5, 36, 6, 8, 2, 0, 0);
		focus(20, 1, 10);
	}

	/** 食堂車。窓ぎわは一段高い卓、まん中に大きな調理台、奥の上は展望の席。 */
	private void diner() {
		carriage(ROSEWOOD, BRASS);
		// 扉 N3 の上から東は、上の席
		stairs(X - 1, 5, 3, 3, 1, 7);
		loft(17, 1, 31, 7, 7, PALE);
		b.f(31, 7, 5, 31, 7, 7, PALE);
		// 調理台：胴の太い銅の釜と煙突
		b.f(13, 1, 1, 23, 1, 2, COPPER);
		b.f(14, 2, 1, 16, 5, 2, COPPER);
		b.f(15, 6, 1, 15, 12, 1, BRASS);
		for (int x : new int[] {18, 20, 22}) b.s(x, 1, 2, FURNACE, 2);
		b.f(17, 1, 5, 24, 1, 6, BRASS);
		b.f(17, 2, 5, 24, 2, 6, SL_DARK);
		for (int x : new int[] {17, 24}) b.f(x, 1, 5, x, 6, 5, PAINT);
		b.s(19, 5, 4, CHAIN);
		b.s(21, 6, 4, HANG_LANTERN);
		b.s(28, 6, 5, HANG_LANTERN);
		// 西の高床の卓
		b.f(1, 1, 1, 11, 1, 6, PARQUET);
		b.f(1, 1, 7, 11, 1, 7, ST_PAINT, 0);
		for (int x : new int[] {2, 7}) {
			b.f(x, 2, 1, x, 3, 4, CRIMSON);
			b.f(x + 1, 2, 1, x + 1, 2, 4, ST_DARK, 3);
			b.f(x + 2, 2, 1, x + 2, 2, 3, TOP_DARK);
			b.s(x + 2, 3, 2, CANDLES);
			b.f(x + 3, 2, 1, x + 3, 2, 4, ST_DARK, 1);
		}
		b.f(11, 2, 1, 11, 3, 4, CRIMSON);
		// 上の席
		for (int x : new int[] {18, 23, 28}) {
			b.f(x + 1, 8, 1, x + 1, 8, 2, FENCE);
			b.f(x + 1, 9, 1, x + 1, 9, 2, GOLD_CARPET);
			b.f(x, 8, 1, x, 8, 2, ST_DARK, 3);
			b.f(x + 2, 8, 1, x + 2, 8, 2, ST_DARK, 1);
		}
		truss(1, 8, 32, 8, 12);
		truss(5, 1, 6, 7, 10);
		for (int x : new int[] {4, 12, 20, 28}) b.s(x, 9, 8, HANG_LANTERN);
		focus(28, 1, 10);
	}

	/** 荷物預かり所。二段の棚の間を帯が流れ、上は預かり台帳の中二階。 */
	private void baggage() {
		hall(TILE, BALLAST, ENAMEL);
		lane(1, 1, X - 1, 6, 0, TILE);
		lane(1, 17, X - 1, 22, 0, TILE);
		// 帯と、荷を調べる門
		b.f(2, 0, 11, 20, 0, 12, BELT, 1);
		hazard(2, 11, 20, 12);
		for (int k = 0; k < 4; k++) gadget(Kind.CARGO, 2, 1, 12, 0, 1, 2, 18, 0, k * 48);
		// 棚の列
		for (int z : new int[] {8, 15}) for (int x = 8; x <= 20; x++) {
			boolean post = (x - 8) % 4 == 0;
			for (int y = 1; y <= 5; y++) b.s(x, y, z, post ? PAINT : y == 3 ? SPRUCE : BAGS[r.nextInt(BAGS.length)]);
		}
		// 中二階。西の階段から
		stairs(1, 8, 1, 2, 1, 9);
		loft(10, 8, 20, 15, 9, SPRUCE);
		for (int x : new int[] {10, 20}) for (int z : new int[] {8, 15}) column(x, z, 1, 8);
		for (int x : new int[] {13, 17}) b.s(x, 8, 12, PEARL);
		b.f(12, 10, 14, 17, 10, 15, NAVY);
		b.f(12, 11, 15, 17, 12, 15, BARREL);
		b.f(18, 10, 14, 19, 10, 15, SPRUCE);
		pile(2, 14, 5, 15, 1, 3, 0, 1);
		// 東の広場：吊り秤
		b.disc(26, 12, 4.6, 0, PAINT);
		b.disc(26, 12, 3.8, 0, TILE);
		b.disc(26, 12, 1.5, 0, BRASS);
		truss(21, 11, X - 1, 12, 12);
		b.f(26, 8, 11, 26, 9, 11, CHAIN);
		b.f(25, 7, 10, 27, 7, 12, BRASS);
		wallClock(1, 12, 10, 3);
		gear(1.5, 11, 12, 0, 6, 40);
		ribs(8);
		for (int[] l : new int[][] {{6, 4}, {16, 4}, {26, 4}, {6, 20}, {16, 20}, {26, 20}}) pendant(l[0], l[1], 10);
		focus(26, 1, 12);
	}

	/** 駅の喫茶室。まん中の丸い給仕台に銅の大釜、東は段になった席。 */
	private void cafe() {
		hall(PARQUET, PALE, ENAMEL);
		lane(1, 1, X - 1, 6, 0, PARQUET);
		lane(1, 17, X - 1, 22, 0, PARQUET);
		// 給仕台
		for (int x = 11; x <= 20; x++) for (int z = 8; z <= 15; z++) {
			double q = Math.hypot((x - 15.5) / 5.2, (z - 11.5) / 4.2);
			if (q <= 1 && q > 0.68) b.s(x, 1, z, (x + z) % 5 == 0 ? BRASS : ROSEWOOD);
			if (q <= 1.02 && q > 0.68) b.s(x, 2, z, SL_DARK);
		}
		b.f(14, 1, 10, 17, 1, 13, BRASS);
		b.f(14, 2, 10, 17, 6, 13, COPPER);
		for (int x : new int[] {14, 17}) for (int z : new int[] {10, 13}) b.f(x, 2, z, x, 6, z, BRASS);
		b.f(15, 3, 10, 16, 4, 10, SHROOM);
		b.f(15, 3, 13, 16, 4, 13, SHROOM);
		b.f(14, 7, 10, 17, 7, 13, BRASS);
		b.f(15, 8, 11, 16, T - 1, 12, COPPER);
		b.f(15, 10, 11, 16, 10, 12, BRASS);
		// 縞の日よけ：給仕台の上に張り出し、乗れる
		for (int x = 10; x <= 21; x++) for (int z = 8; z <= 15; z++) if (x < 14 || x > 17 || z < 10 || z > 13) b.s(x, 6, z, x / 2 % 2 == 0 ? CRIMSON : WHITE);
		for (int x : new int[] {10, 21}) for (int z : new int[] {8, 15}) {
			b.f(x, 1, z, x, 5, z, PAINT);
			b.s(x, 4, z, PEARL);
		}
		// 東の段になった席（3 と 6 の高さ）
		b.f(24, 1, 8, X - 1, 3, 15, SPRUCE);
		b.ring(24, 8, X - 1, 15, 3, PAINT);
		b.f(24, 1, 10, 26, 3, 13, AIR);
		stairs(24, 10, 1, 4, 1, 3);
		b.f(28, 4, 8, X - 1, 6, 10, PAINT);
		b.f(28, 6, 8, X - 1, 6, 10, PARQUET);
		b.f(28, 4, 11, X - 1, 4, 11, SL_PAINT);
		b.f(28, 5, 11, X - 1, 5, 11, SL_PAINT);
		b.f(28, 5, 11, X - 1, 5, 11, AIR);
		for (int[] p : new int[][] {{25, 8, 4}, {29, 13, 4}, {29, 9, 7}, {2, 9, 1}, {2, 14, 1}}) {
			b.s(p[0], p[2], p[1], FENCE);
			b.s(p[0], p[2] + 1, p[1], RED_CARPET);
			b.s(p[0] - 1, p[2], p[1], ST_PAINT, 3);
			if (p[0] == 29) b.s(p[0] + 1, p[2], p[1], ST_PAINT, 1);
		}
		// 天井近くの棚梁と花
		truss(1, 8, X - 1, 8, 12);
		truss(1, 15, X - 1, 15, 12);
		for (int x = 4; x < X; x += 8) for (int z : new int[] {8, 15}) if (x != 12 && x != 20) b.s(x, 13, z, r.nextBoolean() ? LEAF : BLOSSOM);
		wallClock(3, 11, 10, 3);
		skylight();
		for (int[] l : new int[][] {{5, 4}, {16, 4}, {26, 4}, {5, 20}, {16, 20}, {26, 20}, {5, 12}}) pendant(l[0], l[1], 10);
		focus(6, 1, 12);
	}

	/** 運行の指令室。南の壁一面の路線盤へ向かって、指令卓が段々に下りる。 */
	private void control() {
		hall(NAVY, BLACKTILE, ENAMEL);
		lane(1, 1, 6, Z - 1, 0, SMOOTH);
		lane(X - 6, 1, X - 1, Z - 1, 0, SMOOTH);
		lane(1, 1, X - 1, 6, 0, SMOOTH);
		b.f(7, 2, Z, 24, 13, Z, BLACK);
		b.ring(7, Z, 24, Z, 14, BRASS);
		b.f(7, 1, Z, 24, 1, Z, BRASS);
		int y = 10, y2 = 5;
		for (int x = 8; x <= 23; x++) {
			b.s(x, y, Z, x % 4 == 0 ? BULB : BRASS);
			b.s(x, y2, Z, x % 5 == 2 ? SHROOM : COPPER_GREEN);
			b.s(x, 8 - (x % 9 < 4 ? 0 : 1), Z, x % 7 == 3 ? PEARL : CRIMSON);
			if (x % 4 == 2) y = Math.max(9, Math.min(12, y + r.nextInt(3) - 1));
			if (x % 5 == 3) y2 = 3 + r.nextInt(3);
		}
		// 段々の指令卓。高い方から梁へ跳べる
		for (int i = 0; i < 4; i++) {
			int z0 = 8 + i * 3, h = 4 - i;
			b.f(9, 1, z0, 22, h, z0 + 2, PAINT);
			b.f(9, h, z0, 22, h, z0 + 2, SPRUCE);
			b.f(9, h, z0 + 2, 22, h, z0 + 2, BRASS);
			for (int x = 10; x <= 21; x++) if (x % 12 != 3 && x != 14 && x != 17) b.s(x, h + 1, z0 + 2, x % 4 == 0 ? BULB : x % 4 == 2 ? IRON : TOP_PAINT);
			for (int x = 11; x <= 20; x += 3) b.s(x, h + 1, z0 + 1, ST_PAINT, 0);
		}
		for (int x : new int[] {9, 22}) lampPost(x, 8, 5, 2, PAINT);
		// てこの列は両わきに
		for (int x : new int[] {8, 23}) for (int z = 9; z <= 18; z++) {
			b.s(x, 1, z, z % 2 == 0 ? PAINT : IRON);
			b.s(x, 2, z, z % 3 == 0 ? ROD : IRONBARS);
		}
		// 硝子の球の天気見と、まわりの足場
		b.f(14, 10, 17, 17, 13, 20, SKY);
		b.f(15, 11, 18, 16, 12, 19, PEARL);
		gear(16, 12, 19, 1, 8, 20);
		truss(1, 8, X - 1, 9, 11);
		truss(7, 10, 8, Z - 1, 11);
		truss(23, 10, 24, Z - 1, 11);
		ribs(8);
		skylight();
		for (int[] l : new int[][] {{4, 6}, {27, 6}, {4, 16}, {27, 16}, {4, 26}, {27, 26}, {16, 4}}) pendant(l[0], l[1], 10);
		focus(16, 1, 26);
	}

	/** 郵便の仕分け室。格子棚の島に、天井から送り管が集まる。 */
	private void mail() {
		hall(SPRUCE, PALE, CALCITE);
		lane(1, 1, X - 1, 6, 0, SPRUCE);
		lane(1, 17, X - 1, 22, 0, SPRUCE);
		// 仕分けの島：両面の格子棚。上を歩ける
		b.f(8, 1, 10, 19, 6, 13, BEAM_LIGHT);
		for (int x = 8; x <= 19; x++) for (int y = 1; y <= 5; y++) for (int z : new int[] {10, 13})
			b.s(x, y, z, y == 3 || (x - 8) % 3 == 0 ? BEAM_LIGHT : new Mat[] {WHITE, PALE, CALCITE, CRIMSON, NAVY}[r.nextInt(5)]);
		b.f(8, 6, 10, 19, 6, 13, SPRUCE);
		b.ring(8, 10, 19, 13, 6, BRASS);
		stairs(2, 11, 1, 2, 1, 6);
		// 島の前の仕分け台
		for (int z : new int[] {8, 15}) {
			b.f(9, 1, z, 13, 1, z, TOP_DARK);
			b.f(15, 1, z, 18, 1, z, TOP_DARK);
			for (int x = 9; x <= 18; x += 2) if (x != 14) b.s(x, 2, z, r.nextBoolean() ? GOLD_CARPET : BLUE_CARPET);
		}
		// 送り管：天井の太い管から島へ下りる
		b.f(1, 12, 11, X - 1, 13, 12, COPPER);
		for (int x = 4; x < X; x += 6) b.f(x, 12, 11, x, 13, 12, BRASS);
		for (int x : new int[] {10, 14, 18}) {
			b.f(x, 9, 11, x, 11, 11, COPPER);
			b.s(x, 8, 11, BRASS);
		}
		for (int z : new int[] {11, 12}) for (int x : new int[] {0, X}) b.f(x, 11, z, x, 14, z, BRASS);
		truss(20, 1, 21, Z - 1, 11);
		truss(6, 1, 7, Z - 1, 11);
		// 袋の山
		for (int[] p : new int[][] {{2, 8}, {2, 14}}) {
			b.f(p[0], 1, p[1], p[0] + 4, 1, p[1] + 1, HAY);
			b.f(p[0], 2, p[1], p[0] + 2, 2, p[1] + 1, WHITE);
			b.f(p[0], 3, p[1], p[0], 3, p[1] + 1, HAY);
		}
		b.disc(26, 12, 4.6, 0, BRASS);
		b.disc(26, 12, 3.8, 0, PALE);
		wallClock(1, 12, 9, 2.6);
		skylight();
		for (int[] l : new int[][] {{4, 4}, {14, 4}, {26, 4}, {4, 20}, {14, 20}, {26, 20}}) pendant(l[0], l[1], 10);
		focus(26, 1, 12);
	}

	/** 合図灯の倉。色硝子の灯を束ねた塔に、互い違いの足場。 */
	private void lamps() {
		hall(BLACKTILE, NAVY, CALCITE);
		lane(1, 1, 6, Z - 1, 0, SMOOTH);
		lane(17, 1, 22, Z - 1, 0, SMOOTH);
		Mat[] glass = {RUBY, JADE, AMBER, SKY};
		// 塔：4面に大きな合図灯
		b.f(8, 1, 9, 12, T - 1, 14, PAINT);
		b.f(9, 1, 10, 11, T - 1, 13, PEARL);
		for (int i = 0; i < 3; i++) {
			int y = 2 + i * 4;
			Mat g = glass[i % 4], h = glass[(i + 1) % 4];
			b.f(9, y, 9, 11, y + 2, 9, g);
			b.f(9, y, 14, 11, y + 2, 14, h);
			b.f(8, y, 10, 8, y + 2, 13, h);
			b.f(12, y, 10, 12, y + 2, 13, g);
			b.ring(8, 9, 12, 14, y + 3, BRASS);
		}
		// 塔のまわりの足場：3・6・9 と巻いて登る
		b.f(8, 3, 6, 12, 3, 8, GRATE);
		b.f(13, 6, 9, 14, 6, 11, GRATE);
		b.f(8, 9, 15, 12, 9, 17, GRATE);
		for (int x : new int[] {8, 12}) {
			b.f(x, 1, 6, x, 2, 6, PAINT);
			b.f(x, 1, 17, x, 8, 17, PAINT);
			b.s(x, 5, 17, PEARL);
		}
		pile(9, 18, 12, 21, 1, 4, 0, 1);
		// 棚に並ぶ合図灯（南北の壁ぎわ）
		for (int x = 8; x <= 15; x++) for (int z : new int[] {1, Z - 1}) {
			if (z != 1 && x < 13) continue;
			b.s(x, 1, z, BRASS);
			b.s(x, 2, z, x % 2 == 0 ? glass[x / 2 % 4] : IRONBARS);
			b.s(x, 3, z, SL_PAINT);
		}
		truss(1, 4, X - 1, 5, 11);
		truss(1, 18, X - 1, 19, 11);
		for (int z : new int[] {4, 5, 18, 19}) for (int x : new int[] {4, 19}) b.s(x, 8, z, z % 2 == 0 ? HANG_LANTERN : AIR);
		for (int[] l : new int[][] {{4, 12}, {19, 12}, {4, 21}, {19, 2}}) pendant(l[0], l[1], 10);
		focus(18, 1, 12);
	}

	/** 駅長室。模型の線路の大卓と、壁の書架へ渡る中二階。 */
	private void master() {
		hall(PARQUET, SPRUCE, PALE);
		lane(1, 1, X - 1, 6, 0, PARQUET);
		b.disc(17.5, 11.5, 5, 0, NAVY);
		b.disc(17.5, 11.5, 4, 0, PARQUET);
		b.disc(17.5, 11.5, 1.6, 0, BRASS);
		// 中二階（南）と、西の階段
		loft(1, 17, X - 1, Z - 1, 8, PARQUET);
		stairs(1, 15, 1, 2, 1, 8);
		b.f(9, 8, 15, 11, 8, 16, PARQUET);
		b.ring(9, 15, 11, 16, 8, PAINT);
		b.f(9, 8, 17, 11, 8, 17, PARQUET);
		for (int x : new int[] {7, 16}) column(x, 17, 1, 7);
		column(11, 15, 1, 7);
		for (int x = 7; x <= 16; x++) b.f(x, 9, Z - 1, x, 13, Z - 1, x % 5 == 2 ? PILLAR : SHELF);
		b.f(7, 14, Z - 1, 16, 14, Z - 1, BRASS);
		for (int x : new int[] {3, 20}) {
			b.f(x - 1, 9, Z - 1, x + 1, 9, Z - 1, TOP_DARK);
			b.s(x, 10, Z - 1, CANDLES);
		}
		// 模型の線路：山と駅のある卓
		b.f(1, 1, 8, 10, 2, 12, DARKWOOD);
		b.f(2, 2, 9, 9, 2, 11, GREEN);
		b.ring(2, 9, 9, 11, 3, RAILBAR);
		b.f(4, 3, 10, 6, 3, 10, MOSS);
		b.s(5, 4, 10, WHITE);
		b.s(3, 3, 9, CRIMSON);
		b.s(4, 3, 9, NAVY);
		b.s(9, 3, 10, BRASS);
		// 書き物机（南の中二階の下）と金庫
		b.f(12, 1, 20, 15, 1, 20, TOP_DARK);
		b.s(12, 2, 20, CANDLES);
		b.s(14, 1, 21, ST_DARK, 2);
		b.f(8, 1, 21, 10, 3, 22, IRON);
		b.s(9, 2, 21, BRASS);
		for (int x : new int[] {4, 13, 20}) {
			b.s(x, 7, 20, PAINT);
			b.s(x, 6, 20, HANG_LANTERN);
		}
		truss(11, 1, 12, 14, 12);
		b.f(13, 12, 7, X - 1, 12, 7, PAINT);
		wallClock(0, 12, 10, 3);
		for (int[] l : new int[][] {{5, 5}, {18, 4}, {18, 12}, {5, 12}}) pendant(l[0], l[1], 10);
		focus(17, 1, 11);
	}

	/** 各地の時刻を刻む時計の壁。まん中に背の高い標準時計。 */
	private void clocks() {
		hall(TILE, NAVY, ENAMEL);
		lane(1, 1, 6, Z - 1, 0, TILE);
		lane(17, 1, 22, Z - 1, 0, TILE);
		for (int side : new int[] {1, 3}) for (int z : new int[] {8, 26}) wallClock(side, z, 10, 3);
		wallClock(0, 12, 10, 4);
		// 標準時計：硝子の胴に振り子
		b.f(9, 1, 6, 14, 2, 11, PAINT);
		b.ring(9, 6, 14, 11, 2, BRASS);
		b.f(9, 3, 6, 14, 10, 11, GLASS);
		b.f(10, 3, 7, 13, 10, 10, AIR);
		for (int x : new int[] {9, 14}) for (int z : new int[] {6, 11}) b.f(x, 3, z, x, 10, z, PAINT);
		b.f(9, 11, 6, 14, 14, 11, PAINT);
		for (int[] f : new int[][] {{10, 6, 13, 6}, {10, 11, 13, 11}, {9, 7, 9, 10}, {14, 7, 14, 10}}) b.f(f[0], 11, f[1], f[2], 14, f[3], PEARL);
		gadget(Kind.PENDULUM, 12, 10.5, 9, 0, 6, 1, 0, 1, 0);
		// 段になった歯車の台：3・6 と登って、上の輪へ
		b.f(8, 1, 12, 15, 3, 14, PAINT);
		b.f(8, 3, 12, 15, 3, 14, BRASS);
		b.f(9, 2, 14, 14, 2, 14, IRON);
		b.f(7, 1, 7, 8, 6, 9, PAINT);
		b.f(7, 6, 7, 8, 6, 9, BRASS);
		gear(12, 2, 15.3, 2, 3.6, 24);
		gear(9, 2, 15.3, 2, 2.4, -36);
		// 上の足場：時計の文字盤の下を回る
		truss(1, 3, X - 1, 4, 11);
		truss(1, 14, X - 1, 15, 11);
		truss(1, 27, X - 1, 28, 11);
		b.f(7, 11, 5, 8, 11, 26, GRATE);
		b.f(15, 11, 5, 16, 11, 26, GRATE);
		for (int x : new int[] {8, 15}) b.f(x, 1, 27, x, 8, 27, PAINT);
		// 奥の待合
		benches(9, 27, 6, 1);
		b.disc(12, 20.5, 4.6, 0, NAVY);
		b.disc(12, 20.5, 3.8, 0, TILE);
		b.f(12, 0, 18, 12, 0, 20, BRASS);
		b.f(9, 0, 20, 11, 0, 20, BRASS);
		for (int[] l : new int[][] {{4, 9}, {19, 9}, {4, 22}, {19, 22}, {12, 21}}) pendant(l[0], l[1], 11);
		focus(12, 1, 20);
	}

	/** 車両整備の小部屋。(7,1,7) が作業台。 */
	private void bench() {
		hall(SPRUCE, BALLAST, BRICK);
		lane(1, 1, 6, Z - 1, 0, SPRUCE);
		lane(17, 1, 22, Z - 1, 0, SPRUCE);
		// 作業の島：台、工具の板、上は部品棚
		b.f(7, 1, 5, 15, 1, 8, TOP_PAINT);
		b.f(7, 1, 7, 8, 1, 7, TABLE);
		b.f(9, 1, 5, 15, 4, 5, PAINT);
		for (int x = 10; x <= 14; x++) b.s(x, 3, 5, x % 2 == 0 ? BRASS : IRON);
		b.f(9, 5, 4, 15, 5, 7, SPRUCE);
		b.ring(9, 4, 15, 7, 5, PAINT);
		for (int x : new int[] {9, 15}) b.f(x, 1, 7, x, 4, 7, PAINT);
		b.s(12, 4, 6, HANG_LANTERN);
		b.s(10, 2, 8, CANDLES);
		b.s(13, 2, 8, CAULDRON);
		b.f(13, 6, 4, 15, 7, 5, BARREL);
		b.s(11, 6, 4, COPPER);
		// 南の壁：吊った車輪と炉
		b.f(8, 1, Z - 1, 15, 1, Z - 1, BRICK);
		b.f(10, 1, Z - 1, 13, 3, Z - 1, BRICK);
		b.f(11, 1, Z - 1, 12, 1, Z - 1, FURNACE, 0);
		b.f(11, 4, Z - 1, 12, T - 1, Z - 1, SOOT);
		gear(8.4, 8, Z - 1.4, 2, 5, -30);
		gear(15.6, 8, Z - 1.4, 2, 5, 30);
		b.disc(12.5, 15.5, 4.8, 0, PAINT);
		b.disc(12.5, 15.5, 4, 0, STONEBRICK);
		// 天井の起重機と、吊った車軸
		truss(1, 9, X - 1, 9, 11);
		truss(1, 20, X - 1, 20, 11);
		truss(9, 10, 10, 19, 11);
		b.f(12, 9, 9, 12, 10, 9, CHAIN);
		for (double x : new double[] {9.5, 14.5}) gear(x, 7.4, 9.5, 0, 3.4, 0);
		b.f(10, 7, 9, 14, 7, 9, IRON);
		b.f(12, 8, 9, 12, 8, 9, CHAIN);
		ribs(8);
		for (int[] l : new int[][] {{4, 5}, {19, 5}, {4, 16}, {19, 16}, {13, 16}}) pendant(l[0], l[1], 10);
		focus(12, 1, 15);
	}

	/** 扇形の機関庫。広い転車台から線路が扇に開き、両わきの庫に罐の鼻先。奥は大機関車と大時計と腕木信号。 */
	private void lair() {
		hall(BLACKTILE, SMOOTH, ENAMEL);
		lane(24, 1, 39, 11, 0, SMOOTH);
		hoop(32, 30, 18.2, 19.4, 0, BRASS);
		hoop(32, 30, 0, 18.2, 0, BALLAST);
		// 扇に開く線路
		double[][] to = {{32, 53}, {20, 53}, {44, 53}, {8, 23}, {8, 39}, {56, 23}, {56, 39}};
		for (double[] t : to) {
			double dx = t[0] - 32, dz = t[1] - 30, len = Math.hypot(dx, dz);
			dx /= len;
			dz /= len;
			for (double q = 9; q < len; q += 0.35) for (double v = -2.4; v <= 2.4; v += 0.4) {
				boolean bar = Math.abs(Math.abs(v) - 1.6) < 0.3, sleeper = q % 3 < 0.9;
				if (bar || sleeper) {
					int x = (int) Math.floor(32 + dx * q - dz * v), z = (int) Math.floor(30 + dz * q + dx * v);
					if (bar || b.get(x, 0, z) != IRON) b.s(x, 0, z, bar ? IRON : DARKWOOD);
				}
			}
		}
		hoop(32, 30, 18.6, 19.4, 0, BRASS);
		hoop(32, 30, 9, 10, 0, BRASS);
		hoop(32, 30, 0, 9, 0, PAINT);
		hoop(32, 30, 7.4, 8.2, 0, GILT);
		b.f(28, 0, 22, 35, 0, 37, SMOOTH);
		for (int z = 22; z <= 37; z += 3) b.f(28, 0, z, 35, 0, z, DARKWOOD);
		for (int x : new int[] {29, 34}) b.f(x, 0, 21, x, 0, 38, IRON);
		b.disc(32, 30, 2.3, 0, BRASS);
		// 両わきの乗り場（高さ6）と、庫から顔を出す罐
		for (int x0 : new int[] {1, X - 6}) {
			loft(x0, 12, x0 + 5, Z - 1, 6, GRATE);
			stairs(x0 + 1, 6, 2, 4, 1, 6);
		}
		for (int z = 12; z <= 52; z += 8) for (int x : new int[] {6, X - 6}) {
			column(x, z, 1, 5);
			lampPost(x, z, 7, 2, PAINT);
		}
		for (int s = 0; s < 2; s++) for (int z : new int[] {23, 39}) nose(s, z, z == 23 == (s == 0) ? CRIMSON : OLIVE);
		// 奥の跨ぎ橋（高さ6）と段
		two(7, 6, 55, 18, 6, Z - 1, GRATE);
		two(7, 6, 55, 18, 6, 55, PAINT);
		two(18, 6, 55, 18, 6, Z - 1, PAINT);
		for (int x : new int[] {11, 18}) for (int m : new int[] {x, X - x}) column(m, 55, 1, 5);
		stairs(24, 57, 3, 4, 1, 6);
		stairs(X - 24, 57, 1, 4, 1, 6);
		engine();
		// 信号塔の柱4本。三色の灯り。棚(11)から渡り桁(15)へ
		for (int x : new int[] {11, X - 14}) for (int z : new int[] {17, 40}) {
			bigPillar(x, z, 4, T - 1, 11, ENAMEL, PAINT, GRATE);
			for (int[] c : new int[][] {{0, 0}, {3, 0}, {0, 3}, {3, 3}}) b.f(x + c[0], 1, z + c[1], x + c[0], T - 1, z + c[1], PAINT);
			for (int k = 0; k < 3; k++) {
				Mat lens = new Mat[] {JADE, AMBER, RUBY}[k];
				int y = 4 + k * 2;
				b.f(x + 1, y, z + 1, x + 2, y, z + 2, PEARL);
				b.f(x + 1, y, z, x + 2, y, z, lens);
				b.f(x + 1, y, z + 3, x + 2, y, z + 3, lens);
				b.f(x, y, z + 1, x, y, z + 2, lens);
				b.f(x + 3, y, z + 1, x + 3, y, z + 2, lens);
			}
			b.ring(x, z, x + 3, z + 3, 20, PEARL);
		}
		for (int x : new int[] {12, X - 13}) {
			truss(x, 1, x + 1, 16, 15);
			truss(x, 21, x + 1, 39, 15);
			truss(x, 44, x + 1, 56, 15);
		}
		truss(14, 8, X - 14, 9, 15);
		// 吊り荷台と荷の山
		for (int x : new int[] {8, X - 12}) for (int z : new int[] {28, 47}) {
			loft(x, z, x + 4, z + 4, 9, SPRUCE);
			for (int i : new int[] {x, x + 4}) for (int k : new int[] {z, z + 4}) for (int y = 10; y < T; y++) if (b.get(i, y, k) == AIR) b.s(i, y, k, CHAIN);
		}
		pile(8, 28, 11, 31, 1, 3, 0, 0);
		pile(X - 11, 28, X - 8, 31, 1, 3, 1, 0);
		// 扇の屋根
		b.f(4, T, 6, X - 4, T, 56, GLASS);
		for (int k = -8; k <= 8; k++) for (double q = 0; q < 70; q += 0.4) {
			int x = (int) Math.floor(32 + Math.sin(k * 0.17) * q), z = (int) Math.floor(58 - Math.cos(k * 0.17) * q);
			if (x > 0 && z > 0 && x < X) b.f(x, T - 1, z, x, T, z, PAINT);
		}
		for (double q = 14; q < 60; q += 14) for (double a = -1.5; a <= 1.5; a += 0.01) {
			int x = (int) Math.floor(32 + Math.sin(a) * q), z = (int) Math.floor(58 - Math.cos(a) * q);
			if (x > 0 && z > 0 && x < X) b.s(x, T - 1, z, (x + z) % 5 == 0 ? PEARL : BRASS);
		}
		// 北の壁：発車標と歯車
		board(20, 10, 43, 15, 0);
		gear(32, 22, 1.5, 2, 9, 12);
		gear(24, 21, 1.4, 2, 6, -18);
		gear(40, 21, 1.4, 2, 6, -18);
		for (int[] l : new int[][] {{8, 6}, {22, 12}, {22, 49}}) for (int x : new int[] {l[0], X - l[0]}) pendant(x, l[1], 14);
		for (int side : new int[] {1, 3}) wallClock(side, 32, 16, 4);
		footlights();
		focus(32, 1, 30);
	}

	/** 乗り場の下から顔を出す小さな罐。 */
	private void nose(int s, int z, Mat paint) {
		for (int i = 1; i <= 9; i++) {
			int x = s == 0 ? i : X - i;
			for (int dz = -2; dz <= 2; dz++) for (int y = 1; y <= 5; y++) {
				double q = Math.hypot(dz, y - 3);
				if (q < 2.5) b.s(x, y, z + dz, i == 9 ? q < 1.2 ? BRASS : SOOT : i % 4 == 0 ? BRASS : paint);
			}
			if (i == 9) b.s(x, 3, z, PEARL);
		}
		for (int dz : new int[] {-2, 2}) b.s(s == 0 ? 9 : X - 9, 1, z + dz, CRIMSON);
	}

	/** 奥の大機関車（親方の座）、その上の大時計、両わきの腕木信号。 */
	private void engine() {
		b.f(23, 1, 57, 40, 1, Z - 1, PAINT);
		for (int x = 24; x <= 39; x++) for (int y = 2; y <= 15; y++) {
			double q = Math.hypot(x + 0.5 - 32, y - 8);
			if (q > 7) continue;
			for (int z = 55; z < Z; z++) b.s(x, y, z, z == 55 ? q < 2 ? PEARL : q < 3 ? BRASS : q > 6 ? BRASS : SOOT : z == 58 || z == 61 ? BRASS : CRIMSON);
			if (q >= 3 && q <= 6) {
				double a = Math.toDegrees(Math.atan2(y - 8, x + 0.5 - 32)) + 360;
				if (Math.abs(a % 45 - 22.5) < 5 && q > 4.6) b.s(x, y, 55, IRON);
			}
		}
		// 緩衝器と排障器
		b.f(23, 2, 54, 40, 3, 56, CRIMSON);
		b.f(23, 2, 54, 40, 2, 54, BRASS);
		for (int x : new int[] {25, 37}) {
			b.f(x, 2, 53, x + 1, 3, 53, IRON);
			b.f(x, 11, 54, x + 1, 12, 54, FROG);
		}
		for (int i = 0; i < 3; i++) for (int x = 27 + i; x <= 36 - i; x++) b.f(x, 1, 53 - i, x, i == 0 ? 2 : 1, 53 - i, i == 2 || x % 2 == 0 ? IRON : BRASS);
		// 煙突
		b.f(30, 15, 57, 33, 16, 60, SOOT);
		b.ring(29, 56, 34, 61, 17, BRASS);
		b.f(30, 17, 57, 33, 17, 60, SOOT);
		// 大時計
		for (int x = 23; x <= 40; x++) for (int y = 15; y < T; y++) {
			double dx = x + 0.5 - 32, dy = y + 0.5 - 23, q = Math.hypot(dx, dy);
			if (q > 7.6) continue;
			double a = Math.abs(Math.toDegrees(Math.atan2(dy, dx)) % 30);
			b.s(x, y, Z, q > 6.7 ? BRASS : q > 5.2 && (a < 5 || a > 25) || Math.abs(dx) < 1 && dy > 0 && q < 5 || Math.abs(dx - dy) < 1.2 && dx < 0 && q < 4 ? BLACK : PEARL);
		}
		// 腕木信号
		for (int s = 0; s < 2; s++) {
			int x = s == 0 ? 20 : X - 21, out = s == 0 ? -1 : 1, root = s == 0 ? x : x + 1;
			b.f(x, 1, 61, x + 1, 27, 62, PAINT);
			b.f(x, 28, 61, x + 1, 28, 62, BRASS);
			for (int k = 0; k < 2; k++) {
				int y = 14 + k * 9;
				for (int i = 1; i <= 9; i++) {
					int up = k == 0 ? 0 : i / 2;
					if (y + up + 1 < T) b.f(root + out * i, y + up, 61, root + out * i, y + up + 1, 61, i == 7 ? WHITE : i > 8 ? BRASS : CRIMSON);
				}
				b.f(x, y, 60, x + 1, y + 1, 60, k == 0 ? RUBY : JADE);
				b.f(x, y, 61, x + 1, y + 1, 61, PEARL);
			}
		}
	}
}
