package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;

/**
 * からくり屋敷と宝物庫の部屋（MC非依存・全部この屋敷のための設計）。
 * 扉の前から扉の前へ、何も置かない助走路（小部屋 5×18、大部屋 7×32、高さ8）を必ず残し、家具は島と壁ぎわにまとめる。
 */
final class ManorArt extends RoomArt {
	ManorArt(Brush b, int room, Stage stage) {
		super(b, room, stage);
	}

	@Override
	void draw(RoomKind kind) {
		switch (kind) {
			case ENTRANCE -> entrance();
			case BALLROOM -> ballroom();
			case THEATER -> theater();
			case DINING -> dining();
			case LOUNGE -> lounge();
			case PORTRAIT -> portrait();
			case KITCHEN -> kitchen();
			case BATHHOUSE -> bathhouse();
			case LIBRARY -> library();
			case BOOK_MAZE -> bookMaze();
			case MUSIC_BOX -> musicBox();
			case SPECIMEN -> specimen();
			case WORKSHOP -> workshop();
			case GLASSHOUSE -> glasshouse();
			case WATER_GARDEN -> waterGarden();
			case NURSERY -> nursery();
			case GREAT_GEAR -> greatGear();
			case BOILER -> boiler();
			case BELT -> belt();
			case CLOCK_TOWER -> clockTower();
			case DIAL -> dial();
			case CISTERN -> cistern();
			case SLUICE -> sluice();
			case CELLAR -> cellar();
			case WINE_VAULT -> wineVault();
			case CHASM -> chasm();
			case DOLL_STORE -> dollStore();
			case COURTYARD -> courtyard();
			case ROOFTOP -> rooftop();
			case BOSS_HALL -> bossHall();
			case VAULT_BEAM -> vaultBeam();
			case VAULT_BELL -> vaultBell();
			case VAULT_BLADE -> vaultBlade();
			case VAULT_GLOW -> vaultGlow();
			default -> super.draw(kind);
		}
	}

	// ===== 屋敷の部品 =====

	/** 壁と同じ面に埋めた柱と羽目板。出っ張りがないので、壁走りの邪魔をしない。 */
	private void bays(Mat column, Mat foot, Mat panel) {
		for (int side = 0; side < 4; side++) {
			int len = (side & 1) == 0 ? X : Z;
			for (int u = 7; u < len; u += 8) for (int k = 0; k < 2; k++) {
				for (int y = 1; y < T; y++) wall(side, u + k, y, y <= 2 ? foot : y % 8 == 7 ? BULB : column);
			}
			for (int u = 0; u < len; u += 8) for (int y0 = 8; y0 + 7 <= T; y0 += 8) for (int i = 2; i <= 5; i++) for (int y = 2; y <= 5; y++) wall(side, u + i, y0 + y, panel);
		}
	}

	private void wall(int side, int u, int y, Mat m) {
		switch (side) {
			case 0 -> b.s(u, y, 0, m);
			case 1 -> b.s(X, y, u, m);
			case 2 -> b.s(u, y, Z, m);
			default -> b.s(0, y, u, m);
		}
	}

	/** 升目の境に架かる、肩の付いた天井の梁（x 方向に渡す）。 */
	private void ribs(Mat m) {
		for (int z = 7; z < Z; z += 8) {
			b.f(1, T - 1, z, X - 1, T - 1, z + 1, m, 1);
			for (int i = 0; i < 4; i++) for (int x : new int[] {1 + i, X - 1 - i}) b.f(x, T - 4 + i, z, x, T - 1, z + 1, m, 1);
		}
	}

	/** 台座の島。side の側（0=北 1=東 2=南 3=西、-1 はなし）の u0..u1 に、床から登る段を付ける。 */
	private void island(int x0, int z0, int x1, int z1, int h, Mat body, Mat top, int side, int u0, int u1, Mat stair) {
		b.f(x0, 1, z0, x1, h, z1, body);
		b.f(x0, h, z0, x1, h, z1, top);
		int w = u1 - u0 + 1;
		switch (side) {
			case 0 -> b.flight(u0, z0 - h, 2, w, 1, h, stair, body);
			case 1 -> b.flight(x1 + h, u0, 3, w, 1, h, stair, body);
			case 2 -> b.flight(u0, z1 + h, 0, w, 1, h, stair, body);
			case 3 -> b.flight(x0 - h, u0, 1, w, 1, h, stair, body);
			default -> {
			}
		}
	}

	/** 宙の床。縁の下に飾りの桟。 */
	private void loft(int x0, int z0, int x1, int z1, int y, Mat floor, Mat edge) {
		b.f(x0, y, z0, x1, y, z1, floor);
		b.ring(x0, z0, x1, z1, y - 1, edge);
	}

	/** 天井から鎖で下げた灯り。 */
	private void lamp(int x, int z, int y) {
		for (int i = y + 1; i < T; i++) if (b.get(x, i, z) == AIR) b.s(x, i, z, CHAIN);
		b.s(x, y, z, HANG_LANTERN);
	}

	/** 天井から4本の鎖で下げた丸い足場。 */
	private void dish(int x, int z, int y, int radius, Mat floor, Mat rim) {
		b.disc(x + 0.5, z + 0.5, radius + 0.4, y, rim);
		b.disc(x + 0.5, z + 0.5, radius - 0.6, y, floor);
		for (int d = 0; d < 4; d++) for (int i = y + 1; i < T; i++) if (b.get(x + Grid.DX[d] * radius, i, z + Grid.DZ[d] * radius) == AIR) b.s(x + Grid.DX[d] * radius, i, z + Grid.DZ[d] * radius, CHAIN);
		b.s(x, y - 1, z, HANG_LANTERN);
	}

	/** 2×2 の太い柱。上下に帯。 */
	private void pillar(int x, int z, int y1, Mat m, Mat band) {
		b.f(x, 1, z, x + 1, y1, z + 1, m);
		b.f(x, 1, z, x + 1, 1, z + 1, band);
		b.f(x, y1, z, x + 1, y1, z + 1, band);
	}

	/** 北か南の壁に埋めた大きな絵。金の縁の中に、地平線と日輪。 */
	private void painting(boolean north, int x0, int y0, int w, int h) {
		int z = north ? 0 : Z;
		Mat[] art = {PICTURE_SKY, PICTURE_RED, PICTURE_GOLD, PICTURE_GREEN};
		int k = r.nextInt(4);
		for (int i = -1; i <= w; i++) for (int j = -1; j <= h; j++) b.s(x0 + i, y0 + j, z, i < 0 || j < 0 || i == w || j == h ? GILT : art[j < h / 2 - 1 + (i / 2 + k) % 2 ? k : k + 1 & 3], r.nextInt(4));
		b.f(x0 + w / 2, y0 + h - 3, z, x0 + w / 2 + 1, y0 + h - 2, z, FROG);
	}

	/** 横に寝かせた大樽（z 方向に長い）。cx は中心のブロックの境。 */
	private void cask(int cx, double cy, double radius, int z0, int z1, boolean faceSouth) {
		int face = faceSouth ? z1 : z0;
		for (int z = z0; z <= z1; z++) {
			boolean hoop = z == z0 + 1 || z == z1 - 1;
			b.discZ(cx, cy, radius, z, z == face ? BARREL : hoop ? COPPER_OLD : BEAM_LIGHT);
		}
		b.discZ(cx, cy, 1.2, face, CHISEL);
		b.f(cx - (int) radius, 1, z0 + 1, cx + (int) radius - 1, 1, z0 + 1, DARKWOOD);
		b.f(cx - (int) radius, 1, z1 - 1, cx + (int) radius - 1, 1, z1 - 1, DARKWOOD);
	}

	// ===== 迎賓棟 =====

	/** 紋のある広間。南に大階段と回廊、東に大きな置き時計の島。 */
	private void entrance() {
		shell(MARBLE, ROSEWOOD, PLASTER, GILT, DARKWOOD);
		bays(PILLAR, BRASS, ROSEWOOD);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, MARBLE, ANDESITE);
		// 玄関の大扉（外へは開かない）。上は扇形の色硝子
		b.f(6, 1, 0, 17, 11, 0, PILLAR);
		b.f(7, 1, 0, 16, 8, 0, DARKWOOD);
		b.f(11, 1, 0, 12, 8, 0, BRASS);
		for (int x : new int[] {8, 14}) for (int y : new int[] {2, 5}) b.f(x, y, 0, x + 1, y + 1, 0, AMBER);
		for (int x = 7; x <= 16; x++) for (int y = 9; y <= 13; y++) {
			double q = Math.hypot(x + 0.5 - 12, y - 8.5);
			if (q < 5.4) b.s(x, y, 0, q > 4.3 ? BRASS : (x + y) % 3 == 0 ? RUBY : AMBER);
		}
		// 脱出口の紋
		b.disc(12, 7, 4.6, 0, GILT);
		b.disc(12, 7, 3.8, 0, BLACKTILE);
		b.disc(12, 7, 2.2, 0, GILT);
		b.f(11, 0, 6, 12, 0, 7, EXIT);
		// 南の回廊と大階段
		loft(1, 23, X - 1, Z - 1, 8, PARQUET, TOP_DARK);
		b.f(1, 9, 23, X - 1, 9, 23, FENCE);
		b.flight(8, 15, 2, 8, 1, 8, ST_MARBLE, MARBLE);
		b.f(8, 9, 23, 15, 9, 23, AIR);
		b.f(10, 9, 24, 13, 9, 29, RED_CARPET);
		for (int i = 0; i < 8; i++) for (int x : new int[] {7, 16}) {
			b.f(x, 1, 15 + i, x, i + 1, 15 + i, PILLAR);
			b.s(x, i + 2, 15 + i, i % 4 == 0 ? LANTERN : FENCE);
		}
		for (int x : new int[] {7, 23}) {
			b.f(x, 1, 23, x + 1, T - 1, 23, PILLAR_PALE);
			b.f(x, 9, 23, x + 1, 9, 23, GILT);
		}
		// 置き時計の島。台に乗れば回廊と梁へ跳べる
		island(20, 10, 27, 14, 3, ROSEWOOD, DARKWOOD, 3, 11, 13, ST_DARK);
		b.f(20, 1, 9, 27, 1, 9, BRASS);
		b.f(21, 4, 13, 26, 5, 14, PILLAR);
		b.discZ(24, 9, 4.6, 14, BRASS);
		b.discZ(24, 9, 3.7, 14, PEARL);
		b.f(24, 9, 14, 24, 12, 14, BLACK);
		b.f(21, 9, 14, 24, 9, 14, BLACK);
		gear(24, 5.4, 12.4, 2, 3, 30);
		// 広間を渡る梁
		for (int x : new int[] {5, 18}) b.f(x, 13, 1, x, 13, Z - 1, BEAM, 0);
		b.f(1, 13, 12, X - 1, 13, 12, BEAM, 1);
		ribs(BEAM);
		b.chandelier(12, 10, 9, 5, T);
		lamp(24, 20, 7);
		lamp(4, 12, 9);
		rug(10, 12, 13, 14, RED_CARPET, null);
		focus(12, 1, 9);
	}

	/** 花時計の床の大広間。2階の回廊から、吊り舞台と梁へ。 */
	private void ballroom() {
		shell(MARBLE, ROSEWOOD, PLASTER, GILT, PLASTER);
		bays(PILLAR_PALE, BRASS, CRIMSON);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, MARBLE, ROSEWOOD);
		b.disc(28, 24, 13.5, 0, GILT);
		b.disc(28, 24, 12.4, 0, NAVY);
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * i / 6;
			for (double q = 3; q < 11.5; q += 0.5) for (double w = -0.6; w <= 0.6; w += 0.6)
				if (Math.abs(w) < Math.sin((q - 3) / 8.5 * Math.PI)) b.s((int) Math.floor(28 + Math.cos(a) * q - Math.sin(a) * w), 0, (int) Math.floor(24 + Math.sin(a) * q + Math.cos(a) * w), i % 3 == 0 ? BRASS : MARBLE);
		}
		// 2階の回廊（幅6）
		for (int[] e : new int[][] {{1, 1, X - 1, 6}, {1, Z - 6, X - 1, Z - 1}, {1, 1, 6, Z - 1}, {X - 6, 1, X - 1, Z - 1}}) b.f(e[0], 8, e[1], e[2], 8, e[3], PARQUET);
		b.ring(6, 6, X - 6, Z - 6, 7, TOP_MARBLE);
		b.ring(6, 6, X - 6, Z - 6, 9, FENCE);
		for (int x : new int[] {15, 39}) for (int z : new int[] {5, Z - 6}) pillar(x, z, T - 1, PILLAR_PALE, GILT);
		for (int z : new int[] {14, 32}) for (int x : new int[] {5, X - 6}) pillar(x, z, T - 1, PILLAR_PALE, GILT);
		// 回廊へ登る2つの大階段
		b.flight(7, 33, 2, 4, 1, 8, ST_MARBLE, MARBLE);
		b.f(7, 9, 41, 10, 9, 41, AIR);
		b.flight(X - 10, 14, 0, 4, 1, 8, ST_MARBLE, MARBLE);
		b.f(X - 10, 9, 6, X - 7, 9, 6, AIR);
		// 楽団の島。銅と真鍮の笛が壁のように並ぶ
		island(12, 9, 21, 13, 3, DARKWOOD, PARQUET, 2, 14, 18, ST_DARK);
		for (int i = 0; i < 10; i++) b.f(12 + i, 4, 9, 12 + i, 8 + Math.abs(9 - 2 * i) / 2, 9, i % 2 == 0 ? COPPER : BRASS);
		b.f(15, 4, 11, 18, 4, 11, TOP_DARK);
		// 宴の島。長卓と燭台
		island(34, 34, 43, 38, 3, ROSEWOOD, MARBLE, 0, 37, 41, ST_MARBLE);
		b.f(36, 4, 37, 41, 4, 37, TOP_DARK);
		for (int x = 36; x <= 41; x += 2) b.s(x, 5, 37, CANDLES);
		for (int x : new int[] {34, 43}) lampPost(x, 38, 4, 2, GILT);
		// 吊り舞台と、天井下の梁
		for (int x : new int[] {17, 38}) b.f(x, 17, 1, x + 1, 17, Z - 1, BEAM, 0);
		b.f(1, 17, 24, X - 1, 17, 24, BEAM, 1);
		dish(14, 24, 12, 3, PARQUET, GILT);
		dish(41, 24, 12, 3, PARQUET, GILT);
		ribs(PILLAR_PALE);
		b.f(18, T, 12, 37, T, 35, GLASS);
		for (int x = 18; x <= 37; x += 5) b.f(x, T, 12, x, T, 35, BRASS);
		b.chandelier(28, 14, 24, 8, T);
		b.chandelier(28, 18, 24, 4, T);
		for (int[] l : new int[][] {{14, 14}, {41, 14}, {14, 33}, {41, 33}}) lamp(l[0], l[1], 13);
		shadow(1, 1, 5, 5);
		shadow(X - 5, Z - 5, X - 1, Z - 1);
		focus(28, 1, 24);
	}

	/** 客席は北、舞台は南。桟敷から照明の橋を渡って、舞台の上の足場へ出られる。 */
	private void theater() {
		shell(PARQUET, ROSEWOOD, CRIMSON, GILT, NAVY);
		bays(PILLAR, BRASS, ROSEWOOD);
		// 扉から扉への広い通路と、舞台へ下る中央の道
		b.f(7, 0, 17, X - 7, 0, 23, ROSEWOOD);
		b.f(22, 1, 9, 25, 1, 39, RED_CARPET);
		// 段々の客席：後ろの壁は高さ4
		for (int t = 0; t < 4; t++) for (int x0 : new int[] {8, 29}) {
			b.f(x0, 1, 26 + t * 3, x0 + 10, 4 - t, 28 + t * 3, t % 2 == 0 ? DARKWOOD : ROSEWOOD);
			b.sofa(x0 + 1, 27 + t * 3, 0, 4, 5 - t);
			b.sofa(x0 + 6, 27 + t * 3, 0, 4, 5 - t);
			b.f(x0, 1, 26 + t * 3, x0, 4 - t, 28 + t * 3, GILT);
			b.f(x0 + 10, 1, 26 + t * 3, x0 + 10, 4 - t, 28 + t * 3, GILT);
		}
		// 桟敷（コの字）と、そこへ登る2つの階段
		loft(1, 1, X - 1, 8, 8, PARQUET, TOP_DARK);
		for (int x0 : new int[] {1, X - 6}) loft(x0, 9, x0 + 5, 38, 8, PARQUET, GILT);
		b.f(7, 9, 8, X - 7, 9, 8, FENCE);
		for (int x : new int[] {6, X - 6}) b.f(x, 9, 9, x, 9, 38, FENCE);
		b.f(1, 9, 38, 6, 9, 38, FENCE);
		b.f(X - 6, 9, 38, X - 1, 9, 38, FENCE);
		for (int x : new int[] {7, X - 9}) {
			b.flight(x, 16, 0, 3, 1, 8, ST_DARK, DARKWOOD);
			b.f(x, 9, 8, x + 2, 9, 8, AIR);
		}
		for (int z : new int[] {24, 38}) for (int x : new int[] {5, X - 6}) pillar(x, z, 14, PILLAR, GILT);
		// 舞台・額縁・幕
		b.f(1, 1, 42, X - 1, 2, Z - 1, SPRUCE);
		b.f(1, 2, 42, X - 1, 2, 42, BRASS);
		b.flight(16, 40, 2, 16, 1, 2, ST_DARK, DARKWOOD);
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 1 : X - 6;
			b.f(x0, 3, 43, x0 + 5, T - 1, 44, CRIMSON);
			int p = s == 0 ? 6 : X - 8;
			b.f(p, 1, 41, p + 2, T - 1, 44, PILLAR);
			b.f(p, 1, 41, p + 2, 2, 44, BRASS);
			b.f(p, 10, 41, p + 2, 10, 44, GILT);
			b.f(x0, 3, 43, x0 + 5, 6, 44, AIR);
		}
		for (int x = 9; x <= X - 9; x++) {
			int drop = (int) Math.round(3 + 2.4 * Math.abs(Math.sin((x - 9) * Math.PI / 10)));
			b.f(x, T - 1 - drop, 42, x, T - 1, 43, CRIMSON);
			b.s(x, T - 2 - drop, 42, GILT);
		}
		// 書き割り：大きな月と町の影
		b.f(1, 3, Z - 1, X - 1, T - 1, Z - 1, NAVY);
		b.discZ(26, 13, 6.4, Z - 1, FROG);
		b.discZ(29, 14.6, 5.2, Z - 1, NAVY);
		int[] roofs = {5, 6, 6, 4, 4, 7, 8, 7, 4, 5, 5, 6, 4, 4, 3, 3, 4, 6, 7, 6, 4, 5, 5, 8, 9, 8, 5, 4, 4, 6, 6, 5};
		for (int i = 0; i < roofs.length; i++) {
			b.f(8 + i, 3, Z - 2, 8 + i, roofs[i], Z - 2, BLACK);
			if (i % 4 == 1) b.s(8 + i, roofs[i] - 1, Z - 2, AMBER);
		}
		// 登れる舞台装置：屋根の足場、その上の照明の橋
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 8 : 34;
			b.f(x0, 3, 49, x0 + 5, 6, 52, s == 0 ? TEAL : NAVY);
			b.f(x0, 6, 49, x0 + 5, 6, 52, BEAM_LIGHT, 1);
			b.f(x0 + 2, 7, 51, x0 + 3, 9, 52, BRICK);
		}
		b.f(1, 12, 47, X - 1, 12, 48, GRATE);
		for (int x = 5; x < X; x += 6) lamp(x, 47, 11);
		// 天井下の梁。桟敷から舞台まで通る
		for (int x : new int[] {11, 35}) b.f(x, 14, 9, x + 1, 14, 46, BEAM, 0);
		for (int z : new int[] {12, 30}) b.f(7, 14, z, X - 7, 14, z, BEAM, 1);
		gear(23.5, 18, 49, 2, 8, 16);
		gear(17.6, 19.4, 49, 2, 5, -26);
		ribs(PILLAR);
		b.chandelier(23, 13, 21, 7, T);
		for (int x : new int[] {12, 34}) lamp(x, 20, 10);
		shadow(1, 48, 5, Z - 2);
		focus(23, 3, 46);
	}

	/** 天井の高い食堂。北に長い食卓、南に楽士の中二階。 */
	private void dining() {
		Mat paper = r.nextBoolean() ? CRIMSON : TEAL;
		shell(PARQUET, DARKWOOD, paper, GILT, DARKWOOD);
		bays(PILLAR, BRASS, DARKWOOD);
		b.checker(1, 1, X - 1, Z - 1, 0, 3, PARQUET, SPRUCE);
		// 下を滑って抜けられる、長い食卓
		b.f(7, 2, 7, 24, 2, 9, TOP_DARK);
		for (int x : new int[] {7, 15, 16, 24}) b.f(x, 1, 8, x, 1, 8, PILLAR);
		b.f(7, 3, 8, 24, 3, 8, paper == CRIMSON ? RED_CARPET : GREEN_CARPET);
		for (int x = 8; x <= 23; x += 3) b.s(x, 3, 8, CANDLES);
		for (int x = 9; x <= 22; x += 3) for (int z : new int[] {6, 10}) b.s(x, 1, z, ST_DARK, z == 6 ? 0 : 2);
		// 食器棚は壁に埋める
		for (int x : new int[] {9, 18}) {
			b.f(x, 1, 0, x + 4, 5, 0, SHELF);
			b.f(x, 6, 0, x + 4, 6, 0, GILT);
		}
		painting(true, 14, 9, 4, 4);
		// 楽士の中二階（高さ5。東の段から上がる）
		loft(8, 18, 23, Z - 1, 5, PARQUET, TOP_DARK);
		b.f(8, 6, 18, 23, 6, 18, FENCE);
		b.f(14, 6, 18, 17, 6, 18, AIR);
		for (int x : new int[] {8, 23}) b.f(x, 1, 18, x, 4, 18, PILLAR);
		b.flight(9, 21, 1, 2, 1, 4, ST_DARK, DARKWOOD);
		b.f(13, 5, 21, 13, 5, 22, PARQUET);
		b.f(9, 5, 21, 12, 5, 22, AIR);
		b.f(9, 6, 20, 13, 6, 20, FENCE);
		for (int i = 0; i < 6; i++) b.f(17 + i, 6, Z - 1, 17 + i, 8 + (i * 5 + 2) % 4, Z - 1, i % 2 == 0 ? BRASS : COPPER);
		// 走れる梁と吊り灯り
		b.f(1, 11, 9, X - 1, 11, 9, BEAM, 1);
		b.f(1, 11, 14, X - 1, 11, 14, BEAM, 1);
		for (int x : new int[] {9, 22}) b.f(x, 11, 1, x, 11, Z - 1, BEAM, 0);
		ribs(BEAM);
		b.chandelier(16, 9, 14, 4, 11);
		for (int x : new int[] {4, 27}) for (int z : new int[] {9, 14}) lamp(x, z, 9);
		focus(16, 1, 14);
	}

	/** 天井まで届く暖炉と、両側の読書棚。 */
	private void lounge() {
		shell(PARQUET, DARKWOOD, TEAL, PILLAR, DARKWOOD);
		bays(PILLAR, BRASS, SHELF);
		// 暖炉（天井までの煙突）
		b.f(7, 1, Z - 2, 16, 5, Z - 1, BRICK);
		b.f(9, 1, Z - 2, 14, 3, Z - 2, AIR);
		b.f(9, 1, Z - 1, 14, 2, Z - 1, FURNACE, 0);
		b.f(6, 6, Z - 3, 17, 6, Z - 1, SL_DARK);
		b.f(9, 6, Z - 2, 14, T - 1, Z - 1, BRICK);
		b.discZ(12, 10, 2.6, Z - 3, BRASS);
		b.discZ(12, 10, 1.7, Z - 3, PEARL);
		for (int x : new int[] {7, 16}) b.s(x, 7, Z - 2, CANDLES);
		// 本棚の台と、その上の読書の席
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 1 : 19, inner = s == 0 ? 4 : 19;
			b.f(x0, 1, 8, x0 + 3, 4, 15, SHELF);
			b.f(x0, 5, 8, x0 + 3, 5, 15, PARQUET);
			b.f(inner, 6, 8, inner, 6, 10, FENCE);
			b.f(inner, 6, 13, inner, 6, 15, FENCE);
			b.f(s == 0 ? 1 : X - 1, 6, 9, s == 0 ? 1 : X - 1, 9, 14, SHELF);
			b.sofa(s == 0 ? 2 : X - 2, 11, s == 0 ? 3 : 1, 2, 6);
			b.s(s == 0 ? 2 : X - 2, 6, 13, LANTERN);
			// 本を積んだ段
			b.f(s == 0 ? 5 : 18, 1, 8, s == 0 ? 5 : 18, 2, 9, SHELF);
		}
		rug(7, 8, 16, 16, RED_CARPET, GOLD_CARPET);
		b.sofa(7, 17, 2, 3, 1);
		b.sofa(14, 17, 2, 3, 1);
		b.f(1, 10, 11, X - 1, 10, 12, BEAM, 1);
		b.f(7, 10, 1, 7, 10, Z - 3, BEAM, 0);
		b.f(16, 10, 1, 16, 10, Z - 3, BEAM, 0);
		ribs(BEAM);
		b.chandelier(12, 8, 11, 3, 10);
		for (int x : new int[] {4, 19}) lamp(x, 4, 9);
		painting(true, 9, 3, 6, 5);
		focus(12, 1, 12);
	}

	/** 両側を走り抜けられる大廊下。まん中に胸像の台と、上を渡る橋。 */
	private void portrait() {
		shell(PARQUET, DARKWOOD, CRIMSON, GILT, PLASTER);
		bays(PILLAR, BRASS, CRIMSON);
		vault(PLASTER);
		for (int z : new int[] {1, 17}) b.f(1, 0, z + 1, X - 1, 0, z + 4, ROSEWOOD);
		for (int x0 : new int[] {8, 26}) {
			island(x0, 9, x0 + 5, 14, 3, DARKWOOD, MARBLE, -1, 0, 0, null);
			b.ring(x0, 9, x0 + 5, 14, 1, BRASS);
			// 見上げる胸像
			Mat m = r.nextBoolean() ? COPPER_GREEN : PILLAR_PALE;
			b.f(x0 + 1, 4, 11, x0 + 4, 5, 12, m);
			b.f(x0 + 2, 6, 11, x0 + 3, 8, 12, m);
			b.f(x0 + 1, 7, 11, x0 + 4, 7, 12, m);
			b.f(x0 + 2, 9, 11, x0 + 3, 9, 12, BRASS);
		}
		b.flight(14, 11, 3, 2, 1, 3, ST_MARBLE, MARBLE);
		b.f(12, 1, 11, 13, 3, 12, MARBLE);
		b.f(14, 1, 11, 14, 1, 12, ST_MARBLE, 3);
		// 上の橋：台から跳び乗る
		loft(6, 11, 33, 12, 10, SPRUCE, TOP_DARK);
		for (int x = 6; x <= 33; x += 9) for (int z : new int[] {11, 12}) b.f(x, 11, z, x, T - 1, z, CHAIN);
		for (int x : new int[] {9, 18, 27}) {
			painting(true, x, 3, 5, 6);
			painting(false, x, 3, 5, 6);
		}
		for (int x : new int[] {16, 23}) lamp(x, 11, 8);
		for (int x : new int[] {5, 20, 34}) for (int z : new int[] {6, 17}) lamp(x, z, 9);
		focus(20, 1, 12);
	}

	/** 大かまどの塔と調理台の島。鍋の棚や荷上げの棚を跳び渡る。 */
	private void kitchen() {
		shell(ANDESITE, BRICK, PLASTER, COPPER, DARKWOOD);
		bays(BRICK, COPPER, BRICK);
		b.checker(1, 1, X - 1, Z - 1, 0, 1, MARBLE, ANDESITE);
		// 大かまど。傘から天井まで太い煙突
		b.f(6, 1, 19, 14, 5, Z - 1, BRICK);
		b.f(8, 1, 19, 12, 3, 20, AIR);
		b.f(8, 1, 21, 12, 2, 21, FURNACE, 0);
		b.f(5, 6, 18, 15, 6, Z - 1, COPPER);
		b.f(7, 7, 20, 13, 8, Z - 1, COPPER_OLD);
		b.f(9, 9, 20, 11, T - 1, Z - 1, COPPER_GREEN);
		b.ring(9, 20, 11, Z - 1, 11, BRASS);
		b.s(6, 7, 18, CAULDRON);
		b.s(14, 7, 18, CAULDRON);
		// 調理台の島：下は滑って抜ける
		for (int z0 : new int[] {8, 13}) {
			b.f(5, 2, z0, 13, 2, z0 + 2, TOP_STONE);
			for (int x : new int[] {5, 9, 13}) b.f(x, 1, z0 + 1, x, 1, z0 + 1, BARREL);
			Mat[] food = {CANDLES, HAY, CAULDRON, GOLD_CARPET, LEAF, SHROOM};
			for (int x = 5; x <= 13; x += 2) b.s(x, 3, z0 + r.nextInt(3), food[r.nextInt(food.length)]);
		}
		// 鍋を吊った棚（台の真上）
		loft(6, 9, 12, 14, 7, GRATE, TOP_COPPER);
		for (int x : new int[] {6, 12}) for (int z : new int[] {9, 14}) b.f(x, 8, z, x, T - 1, z, CHAIN);
		for (int x = 7; x <= 11; x += 2) for (int z : new int[] {10, 13}) b.s(x, 6, z, x == 9 ? HANG_LANTERN : CAULDRON);
		// 東の食料棚
		b.f(27, 1, 9, X - 1, 4, 14, BARREL);
		b.f(27, 5, 9, X - 1, 5, 14, SPRUCE);
		b.f(26, 1, 9, 26, 2, 10, HAY);
		b.f(X - 1, 6, 10, X - 1, 8, 13, SHELF);
		b.s(28, 6, 9, HAY);
		b.s(27, 6, 14, LANTERN);
		// 壁に埋めた皿の棚
		b.f(9, 1, 0, 22, 4, 0, SHELF);
		b.f(9, 5, 0, 22, 5, 0, COPPER);
		b.f(1, 10, 11, X - 1, 10, 12, BEAM, 1);
		b.f(20, 10, 1, 20, 10, Z - 1, BEAM, 0);
		ribs(BEAM);
		for (int[] l : new int[][] {{20, 11}, {20, 4}, {20, 18}}) b.s(l[0], 9, l[1], HANG_LANTERN);
		lamp(4, 4, 9);
		lamp(28, 18, 9);
		focus(20, 1, 12);
	}

	/** 丸い湯船のまん中に広い島。柱の輪の上を一周できる。 */
	private void bathhouse() {
		shell(TILE, TEAL, MARBLE, BRASS, TEAL);
		bays(PILLAR_PALE, BRASS, SKY);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, TILE, ANDESITE);
		vault(TEAL);
		b.disc(16, 16, 10.4, 0, TEAL);
		b.disc(16, 16, 9.4, 0, WATER);
		b.disc(16, 16, 5.4, 0, BRASS);
		b.disc(16, 16, 4.7, 0, MARBLE);
		b.f(14, 0, 5, 17, 0, 11, PALE);
		b.f(14, 0, 20, 17, 0, 26, PALE);
		for (int[] p : new int[][] {{8, 15}, {9, 17}, {22, 14}, {23, 16}}) b.f(p[0], 0, p[1], p[0] + 1, 0, p[1], ANDESITE);
		// 柱の輪と、その上の湯気見の回廊
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) {
			double q = Math.hypot(x + 0.5 - 16, z + 0.5 - 16);
			if (q > 7.7 && q <= 10) {
				b.s(x, 7, z, q > 9.2 || q < 8.4 ? MARBLE : TILE);
				if (q < 8.6) b.s(x, 6, z, TOP_MARBLE);
			}
		}
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			int x = (int) Math.round(15.5 + Math.cos(a) * 9), z = (int) Math.round(15.5 + Math.sin(a) * 9);
			b.f(x, 0, z, x, 9, z, PILLAR_PALE);
			b.s(x, 1, z, BRASS);
			b.s(x, 4, z, BULB);
			b.s(x, 10, z, SEA);
		}
		// 北の壁ぞいの階段で上へ
		b.flight(8, 1, 1, 3, 1, 7, ST_MARBLE, MARBLE);
		b.f(15, 7, 1, 17, 7, 6, MARBLE);
		b.f(18, 8, 1, 18, 8, 5, BARS);
		b.f(18, 7, 1, 18, 7, 5, TOP_MARBLE);
		// 天井から逆さに咲く湯口
		b.f(15, 11, 15, 16, T - 1, 16, COPPER_GREEN);
		b.disc(16, 16, 3.4, 11, BRASS);
		b.disc(16, 16, 2.4, 10, COPPER);
		b.disc(16, 16, 1.5, 9, SEA);
		// 洗い場
		for (int x = 9; x <= 22; x += 3) {
			b.s(x, 1, Z - 1, BARREL);
			b.s(x + 1, 1, Z - 1, SL_MARBLE);
		}
		for (int[] l : new int[][] {{4, 4}, {27, 4}, {4, 27}, {27, 27}}) lamp(l[0], l[1], 9);
		focus(16, 1, 16);
	}

	// ===== 時計塔のまわり =====

	/** 十字の広い通路と、四隅の本の塔。上の回廊は扉の上で途切れ、跳んで渡る。 */
	private void library() {
		shell(SPRUCE, DARKWOOD, PALE, PILLAR, DARKWOOD);
		bays(PILLAR, DARKWOOD, SHELF);
		b.f(16, 0, 1, 23, 0, Z - 1, PARQUET);
		b.f(1, 0, 16, X - 1, 0, 23, PARQUET);
		b.disc(20, 20, 5.4, 0, GILT);
		b.disc(20, 20, 4.6, 0, NAVY);
		// 2階：東西の回廊と、北と南の角の張り出し
		for (int x0 : new int[] {1, X - 5}) loft(x0, 1, x0 + 4, Z - 1, 8, SPRUCE, TOP_DARK);
		for (int x0 : new int[] {6, 25}) for (int z0 : new int[] {1, Z - 5}) loft(x0, z0, x0 + 8, z0 + 4, 8, SPRUCE, TOP_DARK);
		for (int x : new int[] {5, X - 5}) b.f(x, 9, 6, x, 9, Z - 6, FENCE);
		for (int z : new int[] {5, Z - 5}) {
			b.f(6, 9, z, 14, 9, z, FENCE);
			b.f(25, 9, z, 33, 9, z, FENCE);
		}
		// 階段は西と東に1つずつ
		b.flight(6, 25, 2, 3, 1, 8, ST_DARK, DARKWOOD);
		b.f(6, 8, 33, 8, 8, 33, SPRUCE);
		b.f(6, 9, Z - 5, 8, 9, Z - 5, AIR);
		b.f(5, 9, 33, 5, 9, 33, AIR);
		b.f(9, 9, 33, 9, 9, 33, FENCE);
		b.flight(X - 8, 14, 0, 3, 1, 8, ST_DARK, DARKWOOD);
		b.f(X - 8, 8, 6, X - 6, 8, 6, SPRUCE);
		b.f(X - 8, 9, 5, X - 6, 9, 5, AIR);
		b.f(X - 5, 9, 6, X - 5, 9, 6, AIR);
		// 四隅の本の塔。階段状に積み、下は滑って抜ける
		int[][] towers = {{10, 9, 5}, {25, 9, 11}, {10, 26, 11}, {25, 26, 5}};
		for (int[] t : towers) {
			int x = t[0], z = t[1], h = t[2];
			b.f(x, 1, z, x + 4, h, z + 4, SHELF);
			b.f(x, h + 1, z, x + 4, h + 1, z + 4, DARKWOOD);
			for (int[] c : new int[][] {{x, z}, {x + 4, z}, {x, z + 4}, {x + 4, z + 4}}) b.f(c[0], 1, c[1], c[0], h, c[1], PILLAR);
			b.f(x, 1, z + 2, x + 4, 1, z + 3, AIR);
			b.f(x, 2, z + 2, x + 4, 2, z + 3, TOP_DARK);
			b.s(x + 2, h + 2, z + 2, LANTERN);
		}
		// 高い塔のそばの低い書見台
		for (int[] p : new int[][] {{25, 14, 3}, {12, 24, 3}}) b.f(p[0], 1, p[1], p[0] + 2, p[2], p[1] + 1, SHELF);
		// 壁の本棚
		for (int side = 0; side < 4; side++) for (int u = 9; u <= 30; u++) if (u < 15 || u > 24) for (int y = 1; y <= 5; y++) wall(side, u, y, SHELF);
		// 天球儀と、渡り梁
		for (int x : new int[] {12, 27}) b.f(x, 16, 1, x, 16, Z - 1, BEAM, 0);
		for (int z : new int[] {12, 27}) b.f(1, 16, z, X - 1, 16, z, BEAM, 1);
		gear(20, 15, 20, 1, 13, 14);
		gear(20, 15, 20, 0, 9, -24);
		b.f(19, 14, 19, 20, 15, 20, BRASS);
		b.f(20, 16, 20, 20, T - 1, 20, CHAIN);
		ribs(BEAM);
		for (int[] l : new int[][] {{8, 20}, {31, 20}, {20, 8}, {20, 31}}) lamp(l[0], l[1], 10);
		shadow(X - 5, 1, X - 1, 5);
		focus(20, 1, 20);
	}

	/** 本棚の迷路。棚の上も走れて、上の橋へ跳べる。 */
	private void bookMaze() {
		shell(SPRUCE, SHELF, SHELF, DARKWOOD, DARKWOOD);
		b.f(1, 0, 1, X - 1, 0, Z - 1, PARQUET);
		maze(SHELF, DARKWOOD, 4, TOP_DARK);
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) if (b.get(x, 4, z) == SHELF) b.s(x, 5, z, SL_DARK);
		b.f(10, 0, 10, 21, 0, 21, NAVY);
		b.disc(16, 16, 5, 0, GILT);
		b.disc(16, 16, 4.2, 0, NAVY);
		// 上の橋（田の字）と、吊られた目録の輪
		for (int k : new int[] {8, 22}) {
			b.f(1, 9, k, X - 1, 9, k + 1, PARQUET);
			b.f(k, 9, 7, k + 1, 9, 24, PARQUET);
			for (int i = 1; i < X; i += 7) for (int z : new int[] {k}) b.f(i, 10, z, i, T - 1, z, CHAIN);
		}
		gear(16, 11, 16, 1, 9, 15);
		gear(16, 11, 16, 0, 6, -22);
		b.f(15, 10, 15, 16, 11, 16, BRASS);
		b.f(16, 12, 16, 16, T - 1, 16, CHAIN);
		for (int x : new int[] {8, 23}) for (int z : new int[] {8, 23}) b.s(x, 8, z, HANG_LANTERN);
		for (int x : new int[] {3, 28}) for (int z : new int[] {4, 16, 27}) lamp(x, z, 9);
		ribs(BEAM);
		focus(16, 1, 16);
	}

	/** 部屋ごと鳴る大きなオルゴール。胴の下をくぐり、胴の上を走る。 */
	private void musicBox() {
		shell(PARQUET, ROSEWOOD, NAVY, GILT, DARKWOOD);
		bays(PILLAR, BRASS, ROSEWOOD);
		b.disc(16, 9, 6.6, 0, GILT);
		b.disc(16, 9, 5.8, 0, ROSEWOOD);
		b.disc(16, 9, 2, 0, BRASS);
		// 突起の並ぶ胴
		for (int x = 8; x <= 23; x++) for (int y = 3; y <= 12; y++) for (int z = 16; z <= 25; z++) {
			double q = Math.hypot(y - 8, z + 0.5 - 21);
			if (q > 4.4) continue;
			boolean end = x == 8 || x == 23;
			b.s(x, y, z, q > 3.4 ? (x * 5 + y * 3 + z * 7) % 9 == 0 ? BRASS : end ? GILT : COPPER : end ? CHISEL : COPPER);
		}
		// 支えの脚：下は歩いて抜けられる
		for (int x : new int[] {7, 24}) {
			b.f(x, 1, 19, x, 8, 22, PILLAR);
			b.f(x, 8, 20, x, 8, 21, BRASS);
			b.f(x, 1, 20, x, 3, 21, AIR);
		}
		// 櫛の歯と響き板。胴の裏の高台
		for (int x = 9; x <= 22; x++) b.f(x, 8, 26, x, 8, 26 + (x - 9) / 5, x % 2 == 0 ? IRON : SMOOTH);
		b.f(8, 7, 28, 23, 8, Z - 1, DARKWOOD);
		for (int x : new int[] {8, 23}) b.f(x, 1, 28, x, 6, 28, PILLAR);
		gear(6.2, 8, 21, 0, 9, 24);
		gear(25.8, 8, 21, 0, 9, 24);
		// ぜんまいの巻き鍵の島と、胴へ渡る段
		island(8, 1, 14, 4, 3, ROSEWOOD, DARKWOOD, 2, 9, 12, ST_DARK);
		b.f(10, 4, 2, 11, 7, 2, BRASS);
		b.discZ(9.5, 9, 1.8, 2, BRASS);
		b.discZ(12.5, 9, 1.8, 2, BRASS);
		dish(8, 11, 7, 2, PARQUET, GILT);
		dish(24, 11, 7, 2, PARQUET, GILT);
		// 楽譜の巻き紙が壁を流れる
		for (int side : new int[] {1, 3}) for (int u = 1; u < Z; u++) {
			int y = 10 + (int) Math.round(Math.sin(u * 0.5) * 1.6);
			for (int k = 0; k < 3; k++) wall(side, u, y + k, k == 1 && u % 4 == 0 ? BLACK : WHITE);
		}
		ribs(BEAM);
		b.chandelier(16, 10, 9, 4, T);
		for (int x : new int[] {11, 20}) b.s(x, 3, 20, HANG_LANTERN);
		for (int x : new int[] {4, 27}) lamp(x, 27, 9);
		for (int x : new int[] {4, 27}) lamp(x, 5, 9);
		focus(16, 1, 10);
	}

	/** 硝子の大箱に収めた、ぜんまい仕掛けの生き物の骨組み。天井の骨の魚の背を渡れる。 */
	private void specimen() {
		shell(PALE, DARKWOOD, TEAL, GILT, NAVY);
		bays(PILLAR, BRASS, DARKWOOD);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, PALE, PARQUET);
		int which = r.nextInt(2);
		for (int k = 0; k < 2; k++) {
			int x = k == 0 ? 8 : 18;
			b.f(x, 1, 1, x + 5, 1, 6, DARKWOOD);
			b.f(x, 2, 1, x + 5, 6, 6, GLASS);
			b.f(x + 1, 2, 2, x + 4, 6, 5, AIR);
			b.f(x, 7, 1, x + 5, 7, 6, DARKWOOD);
			for (int cx : new int[] {x, x + 5}) for (int cz : new int[] {1, 6}) b.f(cx, 1, cz, cx, 7, cz, BRASS);
			b.s(x + 2, 6, 3, FROG);
			if (k == which) {
				// 真鍮の鳥
				b.f(x + 2, 2, 3, x + 2, 3, 3, COPPER);
				b.f(x + 1, 4, 3, x + 4, 4, 4, COPPER);
				b.s(x + 4, 5, 3, BRASS);
			} else {
				// 歯車の花
				b.f(x + 2, 2, 4, x + 2, 4, 4, COPPER_GREEN);
				for (int d = 0; d < 4; d++) b.s(x + 2 + Grid.DX[d], 4, 4 + Grid.DZ[d], PETAL_PINK);
				b.s(x + 2, 5, 4, BRASS);
			}
		}
		b.f(14, 1, 1, 17, 3, 3, BEAM_LIGHT, 1);
		b.f(14, 4, 1, 17, 4, 3, SL_DARK);
		// 南の引き出しの高台（階段つき）
		b.f(12, 1, 19, 22, 4, Z - 1, BEAM_LIGHT, 1);
		b.f(12, 5, 19, 22, 5, Z - 1, DARKWOOD);
		b.flight(7, 20, 1, 3, 1, 5, ST_DARK, DARKWOOD);
		for (int x = 13; x <= 21; x += 4) {
			b.s(x, 6, 22, DARKWOOD);
			b.s(x, 7, 22, x == 17 ? BULB : AMBER);
		}
		// 空を泳ぐ骨の魚。背骨は幅2の橋
		for (int x = 3; x <= 27; x++) {
			b.f(x, 11, 12, x, 11, 13, CALCITE);
			int len = (int) Math.round(4.4 * Math.sin((x - 3) / 24.0 * Math.PI));
			if (x % 3 == 1) for (int i = 1; i <= len; i++) for (int s = -1; s <= 1; s += 2) b.s(x, 11 - (i > 2 ? i - 2 : 0), (s < 0 ? 12 : 13) + s * Math.min(i, 3), CALCITE);
		}
		b.f(26, 10, 11, 29, 13, 14, CALCITE);
		for (int z : new int[] {11, 14}) b.s(28, 12, z, BULB);
		b.f(29, 11, 12, 30, 11, 13, AIR);
		b.f(1, 9, 12, 2, 13, 13, COPPER_GREEN);
		for (int x : new int[] {8, 20}) b.f(x, 12, 12, x, T - 1, 12, CHAIN);
		gear(15.5, 11.5, 13, 0, 6, 20);
		ribs(BEAM);
		for (int x : new int[] {4, 27}) for (int z : new int[] {5, 18}) lamp(x, z, 9);
		focus(16, 1, 12);
	}

	/** 柱のないまっすぐな縦穴を、広い坂と回廊が巡る。まん中を大振り子が行き来する。 */
	private void clockTower() {
		shell(ANDESITE, STONEBRICK, BRICK, GILT, DARKWOOD);
		bays(PILLAR, STONEBRICK, STONEBRICK);
		b.disc(20, 20, 11.5, 0, GILT);
		b.disc(20, 20, 10.6, 0, NAVY);
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * i / 6;
			b.disc(20 + Math.cos(a) * 9, 20 + Math.sin(a) * 9, i % 3 == 0 ? 1.4 : 0.8, 0, BRASS);
		}
		spiral(2, ST_DARK, PARQUET, FENCE, TOP_DARK, LANTERN);
		clockFace(0);
		clockFace(1);
		clockFace(2);
		// 大振り子と、上の機械
		gadget(Kind.PENDULUM, 20, T - 2, 20, 0, 31, 1, 0, 1, 0);
		b.f(1, T - 2, 20, X - 1, T - 2, 20, BEAM, 1);
		b.f(20, T - 2, 1, 20, T - 2, Z - 1, BEAM, 0);
		gear(20, 36, 9, 2, 10, 24);
		gear(27.4, 36, 9.4, 2, 6, -40);
		gear(20, 36, Z - 8, 2, 12, -20);
		gear(10, 36, 20, 0, 8, 28);
		// 壁蹴りの縦穴：向かい合う2枚の銅の壁
		for (int x : new int[] {28, 32}) b.f(x, 4, 27, x, 15, 32, x == 28 ? COPPER_OLD : COPPER);
		for (int x : new int[] {28, 32}) for (int z : new int[] {27, 32}) b.f(x, 1, z, x, 16, z, PILLAR);
		// 吹き抜けに浮かぶ、文字盤の皿（滑空の中継ぎ）
		dish(11, 28, 12, 3, PARQUET, BRASS);
		dish(28, 11, 21, 3, PARQUET, BRASS);
		dish(11, 11, 28, 3, PARQUET, BRASS);
		// 1階のぜんまい台の島
		island(27, 9, 32, 13, 3, STONEBRICK, COPPER, 3, 10, 12, ST_COPPER);
		b.f(30, 4, 10, 31, 6, 12, CHISEL);
		gear(29.4, 5.5, 11.5, 0, 4, 40);
		island(8, 27, 12, 31, 3, STONEBRICK, COPPER, 1, 28, 30, ST_COPPER);
		b.f(18, 0, 18, 21, 0, 21, SEA);
		for (int y : new int[] {14, 30}) for (int[] l : new int[][] {{11, 20}, {28, 20}}) b.s(l[0], y, l[1], BULB);
		for (int[] l : new int[][] {{11, 20}, {28, 20}}) b.f(l[0], 14, l[1], l[0], T - 4, l[1], CHAIN);
		for (int[] l : new int[][] {{11, 20}, {28, 20}}) for (int y : new int[] {14, 30}) b.s(l[0], y, l[1], BULB);
		focus(20, 1, 20);
	}

	private void clockFace(int side) {
		for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
			double q = Math.hypot(u, v);
			if (q > 7.3) continue;
			boolean hand = u == 0 && v >= 0 && v < 6 || v == 0 && u <= 0 && u > -5;
			wall(side, 20 + u, 24 + v, q > 6.3 ? BRASS : hand ? BLACK : q > 4.8 && (u == 0 || v == 0) ? GILT : AMBER);
		}
	}

	/** 奥の壁いっぱいの硝子の文字盤と、その前の半月の露台。 */
	private void dial() {
		shell(NAVY, STONEBRICK, NAVY, GILT, NAVY);
		bays(PILLAR, BRASS, STONEBRICK);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, NAVY, ANDESITE);
		for (int u = -8; u <= 7; u++) for (int v = -7; v <= 6; v++) {
			double du = u + 0.5, dv = v + 0.5, q = Math.hypot(du, dv);
			if (q > 7) continue;
			boolean mark = q > 5 && (Math.abs(du) < 1 || Math.abs(dv) < 1);
			boolean hand = u == 0 && v > 0 && v < 5 || v == u && u < 0 && u > -5;
			b.s(12 + u, 8 + v, Z, q > 6 ? BRASS : mark ? GILT : hand ? BLACK : SKY);
		}
		// 半月の露台（高さ6）
		b.disc(12, Z + 1, 7.4, 6, GRATE);
		for (int x = 1; x < X; x++) for (int z = 15; z < Z; z++) {
			double q = Math.hypot(x + 0.5 - 12, z + 0.5 - Z - 1);
			if (q <= 7.4 && q > 6.4) {
				b.s(x, 6, z, BRASS);
				b.s(x, 5, z, TOP_COPPER);
			}
		}
		b.f(12, 1, Z - 2, 12, 5, Z - 2, PILLAR);
		// 両側の機械の台：床から2段で登れる
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 1 : 19, step = s == 0 ? 5 : 18, back = s == 0 ? 1 : X - 1;
			b.f(x0, 1, 8, x0 + 3, 4, 15, COPPER);
			b.ring(x0, 8, x0 + 3, 15, 4, CHISEL);
			b.f(step, 1, 8, step, 2, 11, COPPER_OLD);
			b.f(back, 5, 10, back, 7, 13, COPPER_OLD);
			b.s(back, 8, 11, BULB);
			gear(s == 0 ? 2.6 : X - 1.6, 9, 12, 0, 6, s == 0 ? 30 : -30);
		}
		gear(5, 11.5, Z - 1.4, 2, 6, 30);
		gear(19.4, 11, Z - 1.6, 2, 7, -25);
		b.f(1, 10, 9, X - 1, 10, 9, BEAM, 1);
		b.f(12, 10, 1, 12, 10, 16, BEAM, 0);
		ribs(PILLAR);
		b.chandelier(12, 8, 9, 3, 10);
		for (int x : new int[] {4, 19}) lamp(x, 4, 9);
		focus(12, 1, 11);
	}

	/** 両岸は2階、折れた橋の間は11マス。谷底は走り抜けられる。 */
	private void chasm() {
		shell(ANDESITE, STONEBRICK, BRICK, GILT, DARKWOOD);
		bays(STONEBRICK, STONEBRICK, STONEBRICK);
		for (int s = 0; s < 2; s++) {
			int z0 = s == 0 ? 1 : Z - 9, z1 = s == 0 ? 9 : Z - 1, lip = s == 0 ? 9 : Z - 9;
			b.f(1, 1, z0, X - 1, 7, z1, STONEBRICK);
			b.f(1, 8, z0, X - 1, 8, z1, PARQUET);
			b.f(1, 7, lip, X - 1, 7, lip, MOSSBRICK);
			// 岸の下のアーチ
			b.f(16, 1, z0, 23, 6, z1, AIR);
			b.f(16, 6, z0, 16, 6, z1, STONEBRICK);
			b.f(23, 6, z0, 23, 6, z1, STONEBRICK);
			for (int z = z0; z <= z1; z += 4) b.f(17, 6, z, 22, 6, z, TOP_STONE);
			b.s(19, 6, (z0 + z1) / 2, HANG_LANTERN);
			b.f(1, 9, lip, 15, 9, lip, FENCE);
			b.f(24, 9, lip, X - 1, 9, lip, FENCE);
			for (int x : new int[] {15, 24}) {
				b.f(x, 9, lip, x, 11, lip, PILLAR);
				b.s(x, 12, lip, LANTERN);
			}
		}
		// 折れた橋
		b.f(16, 8, 10, 23, 8, 16, SPRUCE);
		b.f(16, 8, Z - 16, 23, 8, Z - 10, SPRUCE);
		for (int x : new int[] {17, 22}) {
			b.f(x, 7, 10, x, 7, 15, BEAM_LIGHT, 0);
			b.f(x, 7, Z - 15, x, 7, Z - 10, BEAM_LIGHT, 0);
		}
		for (int x = 16; x <= 23; x++) {
			if (x % 3 != 1) b.f(x, 8, 17, x, 8, 17, SPRUCE);
			if (x % 3 != 2) b.f(x, 8, Z - 17, x, 8, Z - 17, SPRUCE);
		}
		for (int z = 10; z <= 15; z++) for (int x : new int[] {16, 23}) {
			b.s(x, 9, z, FENCE);
			b.s(x, 9, Z - z, FENCE);
		}
		// 歩く人の道：谷底へ下りて反対側へ登る階段
		b.f(1, 9, 9, 4, 9, 9, AIR);
		b.flight(1, 17, 0, 4, 1, 8, ST_STONE, STONEBRICK);
		b.f(X - 4, 9, Z - 9, X - 1, 9, Z - 9, AIR);
		b.flight(X - 4, Z - 17, 2, 4, 1, 8, ST_STONE, STONEBRICK);
		// 落ちた橋桁の残骸：跳び戻るための段
		b.f(27, 1, 12, 32, 3, 16, STONEBRICK);
		b.f(28, 4, 12, 31, 5, 14, MOSSBRICK);
		b.f(7, 1, Z - 16, 12, 3, Z - 12, STONEBRICK);
		b.f(8, 4, Z - 14, 11, 5, Z - 12, MOSSBRICK);
		b.f(26, 1, 14, 26, 1, 16, ST_STONE, 1);
		b.f(13, 1, Z - 16, 13, 1, Z - 14, ST_STONE, 3);
		b.disc(33, 34, 2.6, 0, WATER);
		b.disc(7, 13.5, 2.4, 0, WATER);
		// 壁の石棚と、谷を縦に渡る梁
		for (int z : new int[] {18, 26}) {
			b.f(1, 11, z, 2, 11, z + 3, STONEBRICK);
			b.f(X - 2, 11, z, X - 1, 11, z + 3, STONEBRICK);
		}
		for (int x : new int[] {10, 29}) b.f(x, 14, 1, x + 1, 14, Z - 1, BEAM, 0);
		b.f(1, 14, 23, X - 1, 14, 24, BEAM, 1);
		gear(20, 17, 24, 0, 9, 24);
		gear(20, 17, 14, 0, 6, -36);
		ribs(BEAM);
		for (int z : new int[] {6, 24, 41}) for (int x : new int[] {13, 26}) lamp(x, z, 13);
		focus(12, 1, 23);
	}

	// ===== 温室棟 =====

	/** 広い十字の並木道と、四隅の高い花壇。木の上の道が2階の扉どうしを結ぶ。 */
	private void glasshouse() {
		shell(MOSS, STONEBRICK, GLASS, COPPER_GREEN, GLASS);
		for (int i = 0; i <= X; i++) if (i % 8 == 0 || i % 8 == 7) {
			b.f(i, 3, 0, i, T, 0, COPPER_GREEN);
			b.f(i, 3, Z, i, T, Z, COPPER_GREEN);
			b.f(0, 3, i, 0, T, i, COPPER_GREEN);
			b.f(X, 3, i, X, T, i, COPPER_GREEN);
			b.f(i, T, 0, i, T, Z, COPPER_GREEN);
		}
		b.f(1, 0, 16, X - 1, 0, 31, STONEBRICK);
		b.f(16, 0, 1, 31, 0, Z - 1, STONEBRICK);
		for (int i = 0; i < 90; i++) {
			int k = 1 + r.nextInt(X - 1), w = 16 + r.nextInt(16);
			b.s(k, 0, w, MOSSBRICK);
			b.s(w, 0, k, MOSSBRICK);
		}
		b.disc(24, 24, 9.4, 0, COPPER_GREEN);
		b.disc(24, 24, 8.4, 0, MARBLE);
		b.disc(24, 24, 5, 0, MOSSBRICK);
		// 並木道の外の細い水路
		for (int k : new int[] {15, 32}) for (int[] e : new int[][] {{1, 14}, {33, X - 1}}) for (int i = e[0]; i <= e[1]; i++) {
			b.s(i, 0, k, WATER);
			if (r.nextInt(5) == 0) b.s(i, 1, k, LILY);
		}
		// 四隅の花壇：低い段と高い段
		bed(3, 9, 7, 13, 4);
		bed(34, 11, 42, 14, 3);
		bed(14, 34, 14, 38, 3);
		bed(33, 34, 43, 43, 4);
		bed(36, 37, 41, 41, 6);
		tree(5, 11, 5, 9, 5, LEAF);
		tree(38, 39, 7, 8, 5, LEAF);
		giantFlower(41, 12, 4, 9, PETAL_RED);
		giantFlower(35, 13, 4, 6, WHITE);
		giantFlower(34, 42, 5, 7, PETAL_PINK);
		giantFlower(14, 36, 4, 5, PETAL_RED);
		giantFlower(5, 36, 1, 5, WHITE);
		// 木の上の道（高さ8）：北東の角から西を回って南西の角へ
		loft(X - 7, 1, X - 1, 9, 8, SPRUCE, TOP_DARK);
		loft(8, 3, X - 8, 6, 8, SPRUCE, TOP_DARK);
		loft(8, 7, 11, Z - 4, 8, SPRUCE, TOP_DARK);
		loft(1, Z - 7, 7, Z - 1, 8, SPRUCE, TOP_DARK);
		for (int[] p : new int[][] {{X - 7, 9}, {X - 1, 9}, {11, 14}, {11, 33}, {7, Z - 7}, {14, 6}, {33, 6}}) {
			b.f(p[0], 1, p[1], p[0], 7, p[1], BEAM_LIGHT, 0);
			b.s(p[0], 9, p[1], LANTERN);
		}
		b.flight(32, 7, 1, 3, 1, 8, ST_DARK, null);
		b.flight(12, 33, 2, 2, 1, 8, ST_DARK, null);
		b.f(12, 8, 41, 13, 8, 42, SPRUCE);
		for (int z = 9; z < 40; z++) if (z % 3 != 0) b.s(12, 7, z, b.get(12, 7, z) == AIR ? VINE : b.get(12, 7, z), 3);
		// 大きな葉の足場：木の道から上へ
		for (int[] l : new int[][] {{18, 11, 11}, {29, 13, 14}, {35, 26, 12}, {18, 36, 12}, {29, 34, 15}}) {
			b.disc(l[0] + 0.5, l[1] + 0.5, 2.7, l[2], LEAF);
			b.f(l[0], l[2] + 1, l[1], l[0], T - 1, l[1], CHAIN);
			b.s(l[0], l[2] - 1, l[1], HANG_LANTERN);
		}
		for (int i = 0; i < 200; i++) {
			int x = 1 + r.nextInt(X - 1), z = 1 + r.nextInt(Z - 1);
			if (b.get(x, 0, z) != MOSS || b.get(x, 1, z) != AIR) continue;
			b.s(x, 1, z, new Mat[] {FERN, FERN, MOSS_CARPET, FLOWER_RED, FLOWER_BLUE, FLOWER_WHITE}[r.nextInt(6)]);
		}
		// 天井の骨
		for (int z = 7; z < Z; z += 8) b.f(1, T - 1, z, X - 1, T - 1, z, COPPER_GREEN);
		for (int z = 8; z < Z; z += 16) b.f(1, 17, z, X - 1, 17, z, COPPER_OLD);
		for (int[] l : new int[][] {{24, 16}, {24, 32}, {4, 24}, {43, 24}}) lamp(l[0], l[1], 10);
		focus(24, 1, 24);
	}

	private void bed(int x0, int z0, int x1, int z1, int h) {
		b.f(x0, 1, z0, x1, h, z1, MOSSBRICK);
		b.f(x0, h, z0, x1, h, z1, STONEBRICK);
		if (x1 - x0 > 1 && z1 - z0 > 1) b.f(x0 + 1, h, z0 + 1, x1 - 1, h, z1 - 1, MOSS);
	}

	/** 苔の丸い島を池が囲む。北に段々の滝石、南に縁台。 */
	private void waterGarden() {
		shell(STONEBRICK, MOSSBRICK, GLASS, COPPER_GREEN, GLASS);
		bays(COPPER_GREEN, MOSSBRICK, GLASS);
		for (int x = 7; x <= X; x += 8) b.f(x, T, 0, x + 1, T, Z, COPPER_GREEN);
		b.f(8, 0, 3, 23, 0, 20, WATER);
		b.disc(16, 12, 5.6, 0, MOSSBRICK);
		b.disc(16, 12, 4.8, 0, MOSS);
		b.disc(16, 12, 2, 0, PALE);
		// 島へ渡る石の橋と飛び石
		b.f(7, 0, 10, 11, 0, 13, STONEBRICK);
		b.f(20, 0, 10, 24, 0, 13, STONEBRICK);
		// 北の滝石：段々に登れる
		b.f(10, 1, 1, 21, 3, 3, MOSSBRICK);
		b.f(12, 4, 1, 19, 6, 2, STONEBRICK);
		b.f(14, 7, 1, 17, 9, 1, MOSSBRICK);
		b.f(15, 1, 4, 16, 1, 4, MOSSBRICK);
		b.f(14, 0, 4, 17, 0, 4, SKY);
		for (int x : new int[] {15, 16}) {
			b.f(x, 1, 3, x, 3, 3, SKY);
			b.f(x, 4, 2, x, 6, 2, SKY);
			b.f(x, 7, 1, x, 9, 1, SKY);
		}
		b.f(8, 1, 1, 9, 1, 3, MOSSBRICK);
		b.f(22, 1, 1, 23, 2, 2, MOSSBRICK);
		// 南の縁台（高さ5）
		loft(8, 19, 23, Z - 1, 5, SPRUCE, TOP_DARK);
		for (int x : new int[] {8, 15, 16, 23}) b.f(x, 0, 19, x, 4, 19, PILLAR);
		b.f(8, 0, Z - 1, 23, 0, Z - 1, STONEBRICK);
		b.f(9, 6, 19, 13, 6, 19, FENCE);
		b.f(18, 6, 19, 22, 6, 19, FENCE);
		for (int x : new int[] {10, 21}) b.s(x, 4, 20, HANG_LANTERN);
		b.sofa(14, Z - 1, 2, 4, 6);
		b.f(20, 1, 20, 22, 2, 21, MOSSBRICK);
		// 睡蓮の葉の足場（硝子の大葉）
		for (int[] l : new int[][] {{9, 7, 6}, {22, 7, 9}, {16, 17, 10}}) {
			b.disc(l[0] + 0.5, l[1] + 0.5, 1.9, l[2], JADE);
			b.f(l[0], l[2] + 1, l[1], l[0], T - 1, l[1], CHAIN);
			b.s(l[0], l[2] - 1, l[1], HANG_LANTERN);
		}
		b.f(1, 12, 12, X - 1, 12, 12, BEAM_LIGHT, 1);
		for (int x = 8; x <= 23; x++) for (int z = 5; z <= 18; z++) if (b.get(x, 0, z) == WATER && r.nextInt(4) == 0) b.s(x, 1, z, LILY);
		for (int[] p : new int[][] {{12, 9}, {19, 15}, {12, 15}, {19, 9}}) b.s(p[0], 1, p[1], r.nextBoolean() ? FERN : FLOWER_WHITE);
		for (int x : new int[] {4, 27}) for (int z : new int[] {5, 18}) lamp(x, z, 9);
		focus(16, 1, 12);
	}

	/** 壁へ向かって段々になった苗床と、吊り鉢の足場。 */
	private void nursery() {
		shell(MOSSBRICK, BRICK, GLASS, BEAM_LIGHT, GLASS);
		bays(BEAM_LIGHT, BRICK, GLASS);
		for (int x = 7; x <= X; x += 8) b.f(x, T, 0, x + 1, T, Z, BEAM_LIGHT, 0);
		Mat[] crop = {FERN, FLOWER_RED, FLOWER_BLUE, FLOWER_WHITE, LEAF, BLOSSOM};
		for (int s = 0; s < 2; s++) for (int t = 0; t < 3; t++) {
			int x = s == 0 ? 5 - t * 2 : 18 + t * 2, x1 = s == 0 ? x - (t == 2 ? 0 : 1) : x + (t == 2 ? 0 : 1), h = 2 + t * 2;
			b.f(x, 1, 8, x1, h, 15, BRICK);
			b.f(x, h, 8, x1, h, 15, BEAM_LIGHT, 0);
			int in = s == 0 ? Math.min(x, x1) : Math.max(x, x1);
			for (int z = 9; z <= 14; z++) {
				b.s(in, h, z, SOIL);
				b.s(in, h + 1, z, crop[r.nextInt(6)]);
			}
		}
		// 南の水桶と道具棚
		b.f(7, 1, Z - 1, 14, 3, Z - 1, BARREL);
		b.f(7, 4, Z - 1, 14, 4, Z - 1, SL_DARK);
		b.s(8, 5, Z - 1, FERN);
		b.s(13, 5, Z - 1, LANTERN);
		b.f(9, 1, 0, 14, 4, 0, SHELF);
		// 吊り鉢
		int i = 0;
		for (int[] l : new int[][] {{8, 6, 8}, {15, 6, 10}, {8, 17, 10}, {15, 17, 8}, {11, 11, 11}}) {
			b.f(l[0], l[2], l[1], l[0] + 2, l[2], l[1] + 2, BEAM_LIGHT, 0);
			b.s(l[0] + 1, l[2], l[1] + 1, SOIL);
			b.s(l[0] + 1, l[2] + 1, l[1] + 1, crop[i++ % 4]);
			b.s(l[0] + 1, l[2] - 1, l[1] + 1, HANG_LANTERN);
			for (int[] c : new int[][] {{0, 0}, {2, 2}}) b.f(l[0] + c[0], l[2] + 1, l[1] + c[1], l[0] + c[0], T - 1, l[1] + c[1], CHAIN);
			for (int d = 0; d < 4; d++) b.s(l[0] + 1 + Grid.DX[d] * 2, l[2], l[1] + 1 + Grid.DZ[d] * 2, VINE, d);
		}
		b.disc(12, 12, 4.6, 0, MOSS);
		b.disc(12, 12, 2, 0, STONEBRICK);
		giantFlower(1, 11, 7, 3, PETAL_PINK);
		for (int x : new int[] {4, 19}) for (int z : new int[] {4, 19}) lamp(x, z, 9);
		focus(12, 1, 12);
	}

	/** 屋根のない庭。白砂の十字路と、四隅の築山・池・東屋・石組み。軒の上も道になる。 */
	private void courtyard() {
		b.f(0, 0, 0, X, 0, Z, GRASS);
		int top = 13;
		for (int y = 1; y < top; y++) b.ring(0, 0, X, Z, y, y == top - 1 ? GILT : y < 3 ? MOSSBRICK : y == 8 ? PILLAR : STONEBRICK);
		b.ring(0, 0, X, Z, top, SL_STONE);
		b.f(16, 0, 1, 23, 0, Z - 1, PALE);
		b.f(1, 0, 16, X - 1, 0, 23, PALE);
		b.disc(20, 20, 7, 0, PLASTER);
		b.disc(20, 20, 5.6, 0, PALE);
		b.disc(20, 20, 4.2, 0, PLASTER);
		b.disc(20, 20, 2.4, 0, PALE);
		// 縁側と軒。扉の前だけ切れているので、8マス跳んで渡る
		for (int side = 0; side < 4; side++) for (int[] e : new int[][] {{1, 14}, {25, X - 1}}) for (int u = e[0]; u <= e[1]; u++) for (int v = 1; v <= 4; v++) {
			int x = side == 0 || side == 2 ? u : side == 3 ? v : X - v, z = side == 0 ? v : side == 2 ? Z - v : u;
			b.s(x, 0, z, SPRUCE);
			b.s(x, 6, z, v == 4 ? BEAM : DEEPTILE, (side & 1) == 0 ? 1 : 0);
			if (v == 4 && u % 5 == 4) b.f(x, 1, z, x, 5, z, PILLAR);
			if (v == 2 && u % 5 == 2) b.s(x, 5, z, HANG_LANTERN);
		}
		// 北西：段の築山と大きな花の木
		b.f(6, 1, 6, 13, 2, 13, MOSSBRICK);
		b.f(6, 2, 6, 13, 2, 13, GRASS);
		b.f(7, 3, 7, 11, 4, 11, MOSSBRICK);
		b.f(7, 4, 7, 11, 4, 11, GRASS);
		b.f(14, 1, 8, 14, 1, 11, MOSSBRICK);
		b.f(12, 3, 9, 12, 3, 10, MOSSBRICK);
		tree(9, 9, 5, 6, 5, BLOSSOM);
		// 北東：池と飛び石
		b.disc(30.5, 10.5, 5.6, 0, MOSSBRICK);
		b.disc(30.5, 10.5, 4.8, 0, WATER);
		for (int[] p : new int[][] {{27, 12, 2}, {30, 9, 4}, {33, 12, 6}}) {
			b.f(p[0], 0, p[1], p[0] + 1, p[2], p[1] + 1, STONEBRICK);
			b.f(p[0], p[2], p[1], p[0] + 1, p[2], p[1] + 1, MOSSBRICK);
		}
		b.s(29, 1, 13, LILY);
		b.s(32, 1, 8, LILY);
		// 南西：二重屋根の東屋
		b.f(6, 1, 26, 13, 1, 33, SPRUCE);
		for (int x : new int[] {6, 13}) for (int z : new int[] {26, 33}) b.f(x, 1, z, x, 5, z, PILLAR);
		b.f(5, 6, 25, 14, 6, 34, DEEPTILE);
		b.f(7, 7, 27, 12, 8, 32, PLASTER);
		b.f(6, 9, 26, 13, 9, 33, DEEPTILE);
		b.f(9, 10, 29, 10, 10, 30, BRASS);
		b.s(9, 5, 29, HANG_LANTERN);
		b.f(14, 1, 28, 14, 1, 31, SL_DARK);
		b.f(9, 2, 29, 10, 2, 30, TOP_DARK);
		// 南東：石組みの山
		b.f(26, 1, 26, 33, 2, 33, TUFF);
		b.f(28, 3, 28, 33, 5, 33, MOSSBRICK);
		b.f(30, 6, 30, 32, 8, 32, TUFF);
		b.f(31, 9, 31, 31, 9, 31, LANTERN);
		b.f(26, 3, 31, 27, 3, 33, MOSSBRICK);
		b.f(25, 1, 28, 25, 1, 30, MOSSBRICK);
		for (int i = 0; i < 90; i++) {
			int x = 5 + r.nextInt(X - 9), z = 5 + r.nextInt(Z - 9);
			for (int y : new int[] {1, 3, 5}) if (b.get(x, y - 1, z) == GRASS && b.get(x, y, z) == AIR) b.s(x, y, z, r.nextInt(3) == 0 ? FLOWER_WHITE : FERN);
		}
		for (int[] l : new int[][] {{15, 15}, {24, 15}, {15, 24}, {24, 24}}) lampPost(l[0], l[1], 1, 2, MOSSBRICK);
		focus(20, 1, 20);
	}

	/** 屋根の上の庭。まっすぐな石畳の両側に、四つの高い遊び場。 */
	private void rooftop() {
		b.f(0, 0, 0, X, 0, Z, MOSSBRICK);
		b.f(3, 0, 3, X - 3, 0, Z - 3, GRASS);
		b.f(16, 0, 1, 31, 0, Z - 1, STONEBRICK);
		b.f(1, 0, 16, X - 1, 0, 23, STONEBRICK);
		b.disc(24, 20, 7, 0, MARBLE);
		b.disc(24, 20, 6, 0, NAVY);
		b.disc(24, 20, 4.6, 0, MARBLE);
		b.ring(0, 0, X, Z, 1, STONEBRICK);
		b.ring(0, 0, X, Z, 2, SL_STONE);
		for (int x = 7; x < X; x += 8) for (int z : new int[] {0, Z}) for (int k = 0; k < 2; k++) parapet(x + k, z);
		for (int z = 7; z < Z; z += 8) for (int x : new int[] {0, X}) for (int k = 0; k < 2; k++) parapet(x, z + k);
		// 北西：二階建ての藤棚
		for (int x : new int[] {3, 8, 13}) for (int z : new int[] {4, 9, 14}) b.f(x, 1, z, x, x == 3 ? 9 : 5, z, PILLAR);
		for (int x = 2; x <= 14; x++) for (int z = 3; z <= 15; z++) {
			b.s(x, 5, z, z % 2 == 1 ? BEAM : r.nextInt(3) == 0 ? BLOSSOM : LEAF, 1);
			if (x <= 7) b.s(x, 9, z, z % 2 == 1 ? BEAM : r.nextInt(3) == 0 ? BLOSSOM : LEAF, 1);
		}
		b.f(8, 6, 4, 8, 7, 14, AIR);
		for (int z : new int[] {4, 9, 14}) b.f(7, 6, z, 7, 8, z, PILLAR);
		for (int z : new int[] {6, 12}) {
			b.s(5, 4, z, HANG_LANTERN);
			b.s(11, 4, z, HANG_LANTERN);
		}
		b.f(14, 1, 5, 15, 2, 8, MOSSBRICK);
		// 北東：硝子の丸屋根の展望室。屋根に登れる
		b.f(34, 1, 4, 43, 1, 13, MARBLE);
		b.f(33, 1, 7, 33, 1, 10, SL_MARBLE);
		for (int y = 2; y <= 5; y++) b.ring(34, 4, 43, 13, y, GLASS);
		for (int x : new int[] {34, 43}) for (int z : new int[] {4, 13}) b.f(x, 2, z, x, 6, z, COPPER_GREEN);
		b.f(34, 2, 7, 34, 5, 10, AIR);
		b.f(37, 2, 13, 40, 5, 13, AIR);
		b.f(37, 1, 14, 40, 1, 14, SL_MARBLE);
		b.f(34, 6, 4, 43, 6, 13, COPPER_GREEN);
		b.f(36, 6, 6, 41, 6, 11, GLASS);
		b.f(37, 6, 7, 40, 8, 10, SKY);
		b.f(38, 9, 8, 39, 9, 9, BRASS);
		b.s(38, 5, 8, HANG_LANTERN);
		b.f(41, 1, 14, 43, 3, 15, MOSSBRICK);
		// 南西：煙突の群れ
		int[][] stacks = {{3, 26, 3}, {8, 25, 5}, {4, 31, 7}, {10, 32, 9}, {13, 27, 4}};
		for (int[] c : stacks) {
			b.f(c[0], 1, c[1], c[0] + 2, c[2], c[1] + 2, BRICK);
			b.f(c[0], c[2], c[1], c[0] + 2, c[2], c[1] + 2, DEEPTILE);
			b.f(c[0], Math.max(1, c[2] - 2), c[1], c[0] + 2, Math.max(1, c[2] - 2), c[1] + 2, COPPER_OLD);
		}
		b.s(5, 8, 32, LANTERN);
		b.s(11, 10, 33, LANTERN);
		b.s(9, 6, 26, LANTERN);
		// 南東：望遠鏡の塔（回り階段の段）
		b.f(35, 1, 26, 43, 3, 34, STONEBRICK);
		b.f(37, 4, 28, 43, 6, 34, MOSSBRICK);
		b.flight(32, 29, 1, 3, 1, 3, ST_STONE, STONEBRICK);
		b.flight(38, 27, 1, 1, 4, 3, ST_STONE, STONEBRICK);
		b.f(41, 4, 26, 43, 6, 27, MOSSBRICK);
		b.disc(40.5, 31.5, 1.6, 7, COPPER);
		for (int i = 0; i < 6; i++) b.f(40 - i / 2, 8 + i, 31, 40 - i / 2, 8 + i, 32, i == 5 ? BRASS : i % 2 == 0 ? COPPER : COPPER_GREEN);
		b.f(43, 7, 28, 43, 7, 34, FENCE);
		b.s(37, 7, 34, LANTERN);
		// 石畳の上を渡る綱橋（高さ9）
		b.f(8, 9, 8, 34, 9, 9, SPRUCE);
		b.f(33, 1, 5, 33, 9, 5, AIR);
		for (int z : new int[] {8, 9}) b.f(15, 8, z, 15, 8, z, TOP_DARK);
		// 天球儀は水盤の上に浮かぶ
		gear(24, 14, 20, 0, 9, 22);
		gear(24, 14, 20, 1, 11, -14);
		for (int[] h : new int[][] {{5, 15}, {5, 24}, {40, 15}, {40, 24}}) b.f(h[0], 1, h[1], h[0] + 2, 2, h[1], LEAF);
		for (int i = 0; i < 150; i++) {
			int x = 3 + r.nextInt(X - 5), z = 3 + r.nextInt(Z - 5);
			if (b.get(x, 0, z) == GRASS && b.get(x, 1, z) == AIR) b.s(x, 1, z, new Mat[] {FLOWER_RED, FLOWER_BLUE, FLOWER_WHITE, FERN}[r.nextInt(4)]);
		}
		for (int[] l : new int[][] {{15, 15}, {32, 15}, {15, 24}, {32, 24}}) lampPost(l[0], l[1], 1, 3, MOSSBRICK);
		focus(24, 1, 20);
	}

	private void parapet(int x, int z) {
		b.f(x, 1, z, x, 4, z, STONEBRICK);
		b.s(x, 5, z, LANTERN);
	}

	// ===== 機関棟 =====

	/** 四方どちらから見ても同じ配置（48×48 専用）。v は壁からの奥行き、u は壁に沿った位置。 */
	private void quad(int d, int u0, int y0, int v0, int u1, int y1, int v1, Mat m, int facing) {
		int[] p = turn(d, u0, v0), q = turn(d, u1, v1);
		b.f(p[0], y0, p[1], q[0], y1, q[1], m, facing + d & 3);
	}

	private int[] turn(int d, int u, int v) {
		return switch (d) {
			case 0 -> new int[] {u, v};
			case 1 -> new int[] {X - v, u};
			case 2 -> new int[] {X - u, Z - v};
			default -> new int[] {v, Z - u};
		};
	}

	/** 主役の大歯車を囲んで走る、幅8の周回路。上は歯車をはさむ高い輪。 */
	private void greatGear() {
		shell(DEEPTILE, DEEPBRICK, BRICK, COPPER, DEEPBRICK);
		bays(DEEPBRICK, COPPER, BRICK);
		b.checker(1, 1, X - 1, Z - 1, 0, 4, DEEPTILE, DEEPBRICK);
		b.ring(7, 7, 40, 40, 0, COPPER);
		b.ring(17, 17, 30, 30, 0, COPPER);
		for (int d = 0; d < 4; d++) {
			// 2階の露台と、壁ぞいの階段（4辺とも同じ）
			quad(d, 14, 8, 1, 32, 8, 4, GRATE, 0);
			quad(d, 14, 7, 4, 32, 7, 4, TOP_COPPER, 0);
			quad(d, 14, 9, 4, 32, 9, 4, BARS, 0);
			quad(d, 14, 9, 1, 14, 9, 4, BARS, 0);
			quad(d, 22, 9, 4, 25, 9, 4, AIR, 0);
			for (int i = 0; i < 8; i++) {
				quad(d, 40 - i, i + 1, 1, 40 - i, i + 1, 3, ST_COPPER, 3);
				if (i > 0) quad(d, 40 - i, 1, 1, 40 - i, i, 3, COPPER_OLD, 0);
				quad(d, 40 - i, i + 2, 1, 40 - i, i + 4, 3, AIR, 0);
			}
			quad(d, 32, 9, 4, 32, 9, 4, BARS, 0);
			for (int u : new int[] {14, 32}) quad(d, u, 1, 4, u, 7, 4, PILLAR, 0);
			quad(d, 20, 6, 3, 20, 6, 3, BULB, 0);
			quad(d, 27, 6, 3, 27, 6, 3, BULB, 0);
			// 歯車台の角の塔と、上の輪
			quad(d, 17, 1, 17, 19, 8, 19, DEEPBRICK, 0);
			quad(d, 17, 1, 17, 19, 1, 19, COPPER, 0);
			quad(d, 17, 5, 17, 19, 5, 19, BULB, 0);
			quad(d, 17, 8, 17, 30, 8, 19, GRATE, 0);
			quad(d, 20, 7, 17, 27, 7, 17, TOP_COPPER, 0);
		}
		// 台座と大歯車。輪の内側を床から天井まで立ち上がる
		b.f(20, 1, 20, 27, 3, 27, COPPER);
		b.ring(20, 20, 27, 27, 3, CHISEL);
		b.f(20, 4, 23, 20, 12, 24, PILLAR);
		b.f(27, 4, 23, 27, 12, 24, PILLAR);
		b.f(20, 13, 23, 27, 13, 24, BEAM, 1);
		b.f(20, 1, 18, 27, 1, 19, COPPER);
		b.f(20, 2, 19, 27, 2, 19, COPPER);
		gear(24, 13, 24, 0, 19, 12);
		gear(17, 19, 24, 2, 9, -26);
		gear(31, 19, 24, 2, 9, 26);
		gear(24, 21.4, 24, 1, 15, 18);
		// 壁の歯車の列
		for (int[] g : new int[][] {{8, 15, 7}, {40, 16, 6}}) {
			gear(g[0], g[1], 1.8, 2, g[2], 24);
			gear(g[0], g[1], Z - 0.8, 2, g[2], -24);
		}
		// 動く足場：露台から輪へ、輪の向こうの露台へ
		gadget(Kind.FOOTHOLD, 11.5, 8, 10.5, 0, 3, 1, 26, 2, 0);
		gadget(Kind.FOOTHOLD, 36.5, 8, 10.5, 0, 3, 1, 26, 2, 90);
		// 蒸気で上の梁へ
		gadget(Kind.STEAM, 9.5, 1, 40.5, 1, 12, 1, 0, 1, 0);
		b.s(9, 0, 40, CHISEL);
		gadget(Kind.STEAM, 38.5, 1, 7.5, 1, 12, 1, 0, 1, 50);
		b.s(38, 0, 7, CHISEL);
		for (int k : new int[] {11, 35}) {
			b.f(1, 14, k, X - 1, 14, k + 1, BEAM, 1);
			b.f(k, 14, 1, k + 1, 14, Z - 1, BEAM, 0);
		}
		for (int y : new int[] {18, 20}) {
			pipeX(1, y, 1, X - 1, y == 18 ? COPPER : COPPER_OLD);
			pipeX(Z - 1, y, 1, X - 1, y == 18 ? COPPER_GREEN : COPPER);
		}
		for (int[] l : new int[][] {{11, 11}, {36, 11}, {11, 36}, {36, 36}, {24, 11}, {24, 36}, {11, 24}, {36, 24}}) lamp(l[0], l[1], 11);
		shadow(1, Z - 6, 6, Z - 1);
		focus(24, 1, 12);
	}

	/** 横たわる大がま。上の足場がコの字に回り、蒸気で跳び上がれる。 */
	private void boiler() {
		shell(DEEPTILE, BRICK, BRICK, COPPER, DEEPBRICK);
		bays(DEEPBRICK, COPPER, BRICK);
		b.f(1, 0, 8, X - 1, 0, 14, GRATE);
		// 大がま（直径7、x 方向に寝かせる）
		for (int x = 8; x <= 15; x++) for (int y = 1; y <= 7; y++) for (int z = 16; z <= 22; z++) {
			double q = Math.hypot(y - 4, z - 19);
			if (q <= 3.6) b.s(x, y, z, x == 8 || x == 15 ? COPPER_OLD : x % 3 == 0 ? BRASS : COPPER);
		}
		for (int x : new int[] {9, 14}) b.f(x, 1, 16, x, 1, 22, IRON);
		b.f(10, 1, 15, 13, 2, 16, FURNACE, 0);
		b.f(9, 3, 15, 14, 3, 16, IRON);
		b.f(11, 8, 19, 12, T - 1, 20, COPPER_GREEN);
		b.ring(11, 19, 12, 20, 10, BRASS);
		// 2階の足場：北の露台、西の廊下、南西の扉
		loft(1, 1, 23, 4, 8, GRATE, TOP_COPPER);
		loft(1, 5, 4, Z - 1, 8, GRATE, TOP_COPPER);
		loft(5, 17, 7, Z - 1, 8, GRATE, TOP_COPPER);
		b.f(5, 9, 4, 23, 9, 4, BARS);
		b.f(23, 9, 1, 23, 9, 4, BARS);
		b.f(4, 9, 5, 4, 9, 16, BARS);
		b.f(5, 9, 17, 7, 9, 17, BARS);
		b.flight(24, 5, 3, 2, 1, 8, ST_COPPER, null);
		b.f(15, 8, 5, 16, 8, 6, GRATE);
		b.f(15, 9, 4, 16, 9, 4, AIR);
		b.f(14, 8, 5, 14, 8, 6, TOP_COPPER);
		b.f(14, 9, 5, 14, 9, 6, BARS);
		b.f(4, 9, 9, 4, 9, 11, AIR);
		for (int x : new int[] {8, 22}) b.f(x, 1, 4, x, 7, 4, PILLAR);
		// 蒸気の吹き上げ
		gadget(Kind.STEAM, 7.5, 1, 10.5, 1, 9, 1, 0, 1, 0);
		b.s(7, 0, 10, CHISEL);
		gadget(Kind.STEAM, 24.5, 1, 15.5, 1, 11, 1, 0, 1, 50);
		b.s(24, 0, 15, CHISEL);
		// 太い管の橋（高さ11）と歯車
		b.f(5, 11, 12, X - 1, 11, 13, COPPER_OLD);
		for (int x = 8; x < X; x += 6) b.f(x, 11, 12, x, 11, 13, BRASS);
		b.f(24, 12, 12, 25, T - 1, 13, COPPER_OLD);
		gear(X - 1, 8, 12, 0, 8, 36);
		gear(20, 11, Z - 1.2, 2, 7, -22);
		pipeX(Z - 1, 13, 1, X - 1, COPPER);
		// 石炭の山は北の露台の下へ
		b.f(9, 1, 1, 15, 1, 3, COAL);
		b.f(10, 2, 1, 14, 3, 2, COAL);
		b.f(12, 4, 1, 13, 4, 1, COAL);
		for (int x : new int[] {4, 12, 19}) b.s(x, 6, 2, HANG_LANTERN);
		for (int[] l : new int[][] {{18, 10}, {27, 4}, {27, 19}, {19, 18}}) lamp(l[0], l[1], 9);
		ribs(BEAM);
		focus(17, 1, 11);
	}

	/** 高い所を流れる2本の送り帯。下は広く、上は帯と吊り荷で渡る。 */
	private void belt() {
		shell(DEEPTILE, DEEPBRICK, BRICK, COPPER, DEEPBRICK);
		bays(DEEPBRICK, COPPER, BRICK);
		for (int z0 : new int[] {7, 15}) {
			int d = z0 == 7 ? 1 : 3;
			// 帯は高さ5。両端に荷の口の台
			b.f(8, 5, z0, 23, 5, z0 + 1, BELT, d);
			b.f(8, 4, z0, 23, 4, z0 + 1, TOP_COPPER);
			for (int x : new int[] {7, 24}) {
				b.f(x, 1, z0, x, 5, z0 + 1, COPPER_OLD);
				b.f(x, 5, z0, x, 5, z0 + 1, CHISEL);
				gear(x + 0.5, 4.4, z0 == 7 ? z0 - 0.4 : z0 + 2.4, 2, 4, z0 == 7 ? 60 : -60);
			}
			int step = z0 == 7 ? 25 : 5;
			b.f(step, 1, z0, step + 1, 2, z0 + 1, BARREL);
			gadget(Kind.CARGO, d == 1 ? 8.5 : 23.5, 6, z0 + 1, 0, 1, 1, d == 1 ? 14 : -14, 0, 30);
		}
		b.f(8, 0, 7, 23, 0, 8, GRATE);
		b.f(8, 0, 15, 23, 0, 16, GRATE);
		// 荷の山（壁ぎわにまとめる）
		b.f(1, 1, 8, 3, 3, 15, BARREL);
		b.f(1, 4, 9, 2, 5, 13, HAY);
		b.f(4, 1, 9, 4, 1, 14, BARREL);
		b.f(X - 3, 1, 8, X - 1, 3, 15, HAY);
		b.f(X - 2, 4, 10, X - 1, 5, 14, BARREL);
		b.f(X - 4, 1, 9, X - 4, 1, 14, HAY);
		// 吊り上げ機の線路（高さ11）と吊り荷
		b.f(1, 11, 11, X - 1, 11, 12, BEAM, 1);
		for (int x : new int[] {8, 23}) b.f(x, 11, 1, x, 11, Z - 1, BEAM, 0);
		gadget(Kind.LOAD, 8.5, 7, 11.5, 0, 4, 1, 14, 0, 0);
		pipeX(1, 13, 1, X - 1, COPPER_GREEN);
		pipeX(Z - 1, 13, 1, X - 1, COPPER_OLD);
		// 仕分け番号の札（壁に埋める）
		for (int x : new int[] {10, 15, 20}) for (int z : new int[] {0, Z}) {
			b.f(x, 3, z, x + 2, 6, z, COPPER_OLD);
			b.f(x + 1, 4, z, x + 1, 5, z, AMBER);
		}
		for (int x : new int[] {4, 16, 27}) for (int z : new int[] {4, 19}) lamp(x, z, 9);
		for (int x : new int[] {12, 19}) lamp(x, 11, 10);
		ribs(DEEPBRICK);
		focus(16, 1, 12);
	}

	/** 作りかけの歯車を吊った作業場。机は (7,1,7) に決まっている。 */
	private void workshop() {
		shell(SPRUCE, DARKWOOD, BRICK, COPPER, DARKWOOD);
		bays(PILLAR, COPPER, SHELF);
		b.checker(1, 1, X - 1, Z - 1, 0, 3, SPRUCE, PARQUET);
		// 机の島
		b.f(8, 1, 6, 15, 1, 8, TOP_DARK);
		b.f(7, 1, 6, 7, 1, 8, DARKWOOD);
		b.s(7, 1, 7, TABLE);
		b.s(8, 1, 7, TABLE);
		for (int x : new int[] {10, 15}) b.f(x, 1, 6, x, 1, 8, BARREL);
		b.s(10, 2, 6, CANDLES);
		b.s(13, 2, 7, LANTERN);
		b.s(15, 2, 8, CAULDRON);
		// 炉と道具の壁
		b.f(8, 1, 1, 15, 4, 2, BRICK);
		b.f(10, 1, 2, 13, 2, 2, FURNACE, 2);
		b.f(7, 5, 1, 16, 5, 3, SL_STONE);
		b.f(11, 5, 1, 12, T - 1, 2, BRICK);
		// 部品の中二階（高さ6）
		b.f(8, 1, 20, 15, 5, Z - 1, SHELF);
		loft(7, 19, 16, Z - 1, 6, PARQUET, TOP_DARK);
		b.f(8, 5, 20, 15, 5, 20, SHELF);
		b.f(7, 1, 21, 7, 3, Z - 1, BARREL);
		b.f(16, 1, 21, 16, 3, Z - 1, BARREL);
		b.f(9, 7, Z - 1, 11, 8, Z - 1, BARREL);
		b.s(14, 7, Z - 1, COPPER);
		b.s(14, 8, Z - 1, CHISEL);
		b.s(8, 7, 20, LANTERN);
		// 東西の部品棚は壁に埋める
		for (int side : new int[] {1, 3}) for (int u = 9; u <= 14; u++) for (int y = 1; y <= 4; y++) wall(side, u, y, SHELF);
		// 吊った歯車は足場にもなる
		dish(5, 11, 10, 2, COPPER, BRASS);
		dish(18, 12, 11, 2, COPPER, BRASS);
		gear(12, 11.4, 12, 1, 8, 22);
		gear(12, 8.5, 3.6, 2, 4, 40);
		b.f(1, 12, 15, X - 1, 12, 15, BEAM, 1);
		ribs(BEAM);
		for (int[] l : new int[][] {{4, 4}, {19, 4}, {4, 19}, {19, 19}, {12, 14}}) lamp(l[0], l[1], 9);
		focus(12, 1, 14);
	}

	/** 部品棚の間に人形が吊られた蔵。棚の上が高い道になる。 */
	private void dollStore() {
		shell(SPRUCE, DEEPBRICK, DARKWOOD, COPPER, DARKWOOD);
		bays(PILLAR, COPPER, DARKWOOD);
		for (int k = 0; k < 2; k++) {
			int z = k == 0 ? 4 : 23;
			// 大棚。3段の棚板に部品、下はくぐれる
			b.f(8, 1, z, 15, 5, z + 4, SHELF);
			b.f(8, 6, z, 15, 6, z + 4, PARQUET);
			b.f(8, 3, z, 15, 3, z + 4, DARKWOOD);
			for (int x : new int[] {8, 15}) for (int c : new int[] {z, z + 4}) b.f(x, 1, c, x, 6, c, PILLAR);
			b.f(11, 1, z, 12, 1, z + 4, AIR);
			b.f(11, 2, z, 12, 2, z + 4, TOP_DARK);
			for (int x : new int[] {9, 14}) b.f(x, 4, k == 0 ? z + 4 : z, x, 5, k == 0 ? z + 4 : z, BARREL);
			// 棚へ上がる木箱
			int side = k == 0 ? z + 5 : z - 2;
			b.f(8, 1, side, 9, 3, side + 1, BARREL);
			b.f(14, 7, z + 1, 14, 9, z + 2, BARREL);
			b.s(9, 7, z + 2, LANTERN);
		}
		// 棚どうしを結ぶ高い渡り（高さ9）と、吊られた胴体
		b.f(11, 10, 1, 12, 10, Z - 1, BEAM, 0);
		for (int z : new int[] {8, 15, 23}) b.f(1, 12, z, X - 1, 12, z, BEAM, 1);
		for (int z : new int[] {8, 23}) for (int x : new int[] {3, 6, 17, 20}) {
			b.f(x, 11, z, x, 11, z, CHAIN);
			b.f(x, 9, z, x, 10, z, r.nextBoolean() ? COPPER_OLD : BEAM_LIGHT, 0);
			b.s(x, 9, z, BRASS);
		}
		// 直しかけの大きな人形の胴（壁ぎわ）
		for (int x : new int[] {1, X - 1}) {
			b.f(x, 1, 9, x, 6, 14, COPPER_OLD);
			b.f(x, 4, 10, x, 5, 13, CHISEL);
			b.f(x, 7, 11, x, 8, 12, COPPER);
			b.s(x, 8, 11, BULB);
		}
		gear(1.8, 11, 24, 0, 6, 40);
		gear(X - 0.8, 11, 8, 0, 6, -40);
		b.disc(12, 16, 5, 0, COPPER);
		b.disc(12, 16, 4.2, 0, SPRUCE);
		for (int[] l : new int[][] {{4, 4}, {19, 4}, {4, 16}, {19, 16}, {4, 27}, {19, 27}}) lamp(l[0], l[1], 9);
		b.s(11, 9, 16, HANG_LANTERN);
		ribs(BEAM);
		shadow(17, 25, 22, 30);
		focus(12, 1, 16);
	}

	/** 帳場の大座敷。畳の広い円を縁側の中二階が囲み、奥の壁いっぱいに大算盤。柱の棚・吊り盆・梁が上の道。 */
	private void bossHall() {
		shell(PALE, ROSEWOOD, PLASTER, PILLAR, DARKWOOD);
		bays(PILLAR, BRASS, ROSEWOOD);
		// 畳。八つ割りの縁に、向きの違う二枚ずつ
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) {
			int u = x % 8, v = z % 8;
			boolean turn = (x / 8 + z / 8) % 2 == 0;
			b.s(x, 0, z, u == 0 || v == 0 ? DARKWOOD : (turn ? u : v) < 4 ? PALE : GILT);
		}
		hoop(32, 30, 18.2, 19.2, 0, BRASS);
		hoop(32, 30, 16.8, 18.2, 0, CRIMSON);
		hoop(32, 30, 16.2, 16.8, 0, BRASS);
		// まん中の紋：算盤の珠
		b.disc(32, 30, 7.2, 0, BRASS);
		b.disc(32, 30, 6.4, 0, BLACKTILE);
		b.f(31, 0, 24, 32, 0, 35, GILT);
		for (int dx = -5; dx < 5; dx++) for (int dz = -3; dz < 3; dz++) if (Math.abs(dx + 0.5) + Math.abs(dz + 0.5) * 1.5 < 5.2) b.s(32 + dx, 0, 30 + dz, Math.abs(dz + 0.5) < 1 ? BRASS : CRIMSON);
		// 入口から広場への赤い道
		b.f(29, 0, 1, 34, 0, 11, CRIMSON);
		for (int x : new int[] {28, 35}) b.f(x, 0, 1, x, 0, 11, BRASS);
		screens();
		// 縁側の中二階（高さ6）
		two(1, 6, 12, 6, 6, Z - 1, PARQUET);
		two(6, 5, 12, 6, 5, 53, TOP_DARK);
		for (int z = 12; z <= 53; z++) {
			int k = (z - 12) % 8;
			if (k == 0) {
				two(6, 1, z, 6, 6, z, PILLAR);
				two(6, 4, z, 6, 4, z, BULB);
				two(6, 7, z, 6, 7, z, PILLAR);
				two(6, 8, z, 6, 8, z, LANTERN);
			} else if (k == 1 || k == 7) two(6, 7, z, 6, 7, z, FENCE);
		}
		for (int x : new int[] {2, X - 5}) b.flight(x, 6, 2, 4, 1, 6, ST_DARK, ROSEWOOD);
		// 奥の回廊と、座へ下りる段
		two(7, 6, 54, 14, 6, Z - 1, PARQUET);
		two(7, 5, 54, 14, 5, 54, TOP_DARK);
		two(14, 1, 54, 14, 5, 54, PILLAR);
		b.flight(20, 56, 3, 4, 1, 6, ST_DARK, ROSEWOOD);
		b.flight(X - 20, 56, 1, 4, 1, 6, ST_DARK, ROSEWOOD);
		// 親方の座：帳場格子と座布団、大福帳の山
		island(22, 53, 41, Z - 1, 2, DARKWOOD, PARQUET, 0, 26, 37, ST_DARK);
		b.ring(22, 53, 41, Z - 1, 2, BRASS);
		b.f(28, 3, 58, 35, 3, 61, CRIMSON);
		for (int[] c : new int[][] {{28, 58}, {35, 58}, {28, 61}, {35, 61}}) b.s(c[0], 3, c[1], BRASS);
		for (int s = 0; s < 2; s++) {
			int x = s == 0 ? 24 : 39;
			b.f(x, 3, 56, x, 5, 61, FENCE);
			for (int z : new int[] {56, 61}) b.f(x, 3, z, x, 6, z, PILLAR);
			b.f(x, 6, 56, x, 6, 61, PILLAR);
			int w = s == 0 ? 25 : 37;
			for (int i = 0; i < 3; i++) b.f(w, 3 + i, 60 + i / 2, w + 1, 3 + i, 62, i % 2 == 0 ? WHITE : NAVY);
			andon(s == 0 ? 22 : 40, 53, 3);
		}
		abacus();
		// 大黒柱4本。棚(14)から梁(17)へ
		for (int x : new int[] {14, X - 17}) for (int z : new int[] {13, 43}) {
			bigPillar(x, z, 4, T - 1, 14, PILLAR, BRASS, PARQUET);
			b.f(x, 7, z + 1, x + 3, 8, z + 2, BULB);
			b.f(x + 1, 7, z, x + 2, 8, z + 3, BULB);
			b.ring(x - 1, z - 1, x + 4, z + 4, 13, TOP_DARK);
		}
		two(15, 17, 1, 16, 17, 60, BEAM);
		// 欄間の橋は入口側だけ（奥の大算盤を隠さない）
		b.f(15, 17, 14, X - 15, 17, 15, BEAM, 1);
		for (int x = 19; x <= X - 19; x++) b.f(x, x % 4 == 0 ? 18 : 19, 14, x, 19, 14, x % 4 == 0 ? PILLAR : FENCE);
		b.f(19, 20, 14, X - 19, 20, 15, DARKWOOD);
		// 吊り盆。ふたつには茶碗
		for (int x : new int[] {10, X - 10}) for (int z : new int[] {23, 36}) {
			dish(x, z, 10, 3, ROSEWOOD, BRASS);
			if (x < 32 != z < 30) continue;
			hoop(x + 0.5, z + 0.5, 0, 2.2, 11, TEAL);
			hoop(x + 0.5, z + 0.5, 0, 1.2, 11, MOSS);
		}
		for (int x : new int[] {22, X - 22}) dish(x, 6, 12, 3, ROSEWOOD, BRASS);
		// 格天井
		for (int x = 1; x < X; x++) for (int z = 1; z < Z; z++) b.s(x, T, z, x % 8 == 0 || z % 8 == 0 ? BEAM : (x % 8 == 4 && z % 8 == 4) ? FROG : (x / 8 + z / 8) % 2 == 0 ? CRIMSON : GILT);
		coffer(BEAM, 8);
		b.chandelier(32, 28, 30, 8, T);
		b.chandelier(32, 28, 30, 4, T);
		for (int[] l : new int[][] {{10, 6}, {10, 50}, {24, 50}}) for (int x : new int[] {l[0], X - l[0]}) lamp(x, l[1], 13);
		gear(12, 24, Z - 0.9, 2, 9, 16);
		gear(X - 11, 24, Z - 0.9, 2, 9, -16);
		footlights();
		focus(32, 1, 30);
	}

	/** 置き行灯。 */
	private void andon(int x, int z, int y) {
		b.f(x, y, z, x + 1, y + 3, z + 1, FROG);
		b.f(x, y, z, x + 1, y, z + 1, PILLAR);
		b.f(x, y + 4, z, x + 1, y + 4, z + 1, PILLAR);
	}

	/** 東西の壁：下は灯りの透ける障子、上は金地に月と山と波の大襖。北は扉の上に暖簾。 */
	private void screens() {
		for (int side = 1; side <= 3; side += 2) {
			double p = r.nextDouble() * 6;
			int moon = side == 1 ? 20 : 41;
			for (int u = 1; u < Z; u++) {
				if (u >= 12) for (int y = 1; y <= 5; y++) onWall(side, u, y, y == 1 || u % 8 == 4 ? PILLAR : u % 4 == 0 || y == 3 ? GILT : u % 8 == 2 && y == 4 ? FROG : WHITE);
				double far = 14.5 + 3.2 * Math.sin(u / 6.5 + p) + 1.6 * Math.sin(u / 2.7 + p * 2), near = 11 + 1.8 * Math.sin(u / 4.2 + p * 3), sea = 9.4 + 0.9 * Math.sin(u / 1.6);
				for (int y = 8; y <= 24; y++) {
					double q = Math.hypot(u - moon, y - 19.5), cloud = Math.sin(u / 5.0 + p) * 1.2 + 22;
					Mat m = y < sea ? NAVY : y < sea + 1 ? WHITE : y < near ? COPPER_GREEN : y < far ? TEAL : q < 3.6 ? side == 1 ? PEARL : CRIMSON : Math.abs(y - cloud) < 0.8 ? BRASS : GILT;
					if (u % 16 == 0 || u % 16 == 15 || y == 8 || y == 24) m = DARKWOOD;
					onWall(side, u, y, m);
				}
				if (u % 16 == 1 || u % 16 == 14) b.f(side == 1 ? X : 0, 13, u, side == 1 ? X : 0, 14, u, BRASS);
			}
			noWindows(side, 0, 2);
		}
		// 暖簾：濃紺に三つの珠
		b.f(20, 9, 0, 43, 16, 0, NAVY);
		b.f(18, 17, 0, 45, 17, 0, BRASS);
		for (int x = 25; x < 43; x += 6) b.f(x, 9, 0, x, 12, 0, PILLAR);
		for (int k = -1; k <= 1; k++) for (int dx = -3; dx < 3; dx++) for (int dy = -2; dy < 2; dy++) if (Math.abs(dx + 0.5) + Math.abs(dy + 0.5) * 1.5 < 3.4) b.s(32 + k * 8 + dx, 14 + dy, 0, k == 0 ? BRASS : WHITE);
		noWindows(0, 1, 1);
	}

	/** 奥の壁の大算盤。珠の並びは毎回違う。 */
	private void abacus() {
		b.f(15, 8, Z, 48, 29, Z, PLASTER);
		two(13, 7, Z - 2, 14, 30, Z - 1, ROSEWOOD);
		for (int y : new int[] {7, 23, 30}) b.f(13, y, Z - 2, 50, y, Z - 1, y == 23 ? BRASS : ROSEWOOD);
		two(13, 7, Z - 2, 14, 8, Z - 2, BRASS);
		two(13, 29, Z - 2, 14, 30, Z - 2, BRASS);
		for (int i = 0; i < 7; i++) {
			int x = 15 + i * 5;
			for (int y = 8; y <= 29; y++) if (y != 23) b.f(x + 1, y, Z - 1, x + 2, y, Z - 1, GILT);
			int up = r.nextInt(5);
			for (int k = 0; k < 4; k++) bead(x, 8 + k * 3 + (k >= 4 - up ? 3 : 0), i % 3 == 0);
			bead(x, r.nextBoolean() ? 24 : 27, i % 3 == 0);
			if (i < 6) for (int y = 10; y < 29; y += 6) b.s(x + 4, y, Z, FROG);
		}
		noWindows(2, 0, 3);
	}

	/** 算盤の珠（菱形・幅4・高さ3）。 */
	private void bead(int x, int y, boolean gold) {
		b.f(x, y + 1, Z - 2, x + 3, y + 1, Z - 1, gold ? BRASS : CRIMSON);
		for (int k = 0; k <= 2; k += 2) b.f(x + 1, y + k, Z - 2, x + 2, y + k, Z - 1, gold ? COPPER : ROSEWOOD);
	}

	// ===== 地下 =====

	/** 四方の岸を走り、水の上の石橋と水道橋で中央の島へ渡る。 */
	private void cistern() {
		shell(STONEBRICK, MOSSBRICK, STONEBRICK, TUFF, STONEBRICK);
		bays(MOSSBRICK, STONEBRICK, DEEPBRICK);
		b.f(9, 0, 9, X - 9, 0, Z - 9, WATER);
		b.ring(8, 8, X - 8, Z - 8, 0, MOSSBRICK);
		b.f(9, 0, 18, X - 9, 0, 21, STONEBRICK);
		b.f(22, 0, 9, 25, 0, Z - 9, STONEBRICK);
		b.disc(24, 20, 6.6, 0, MOSSBRICK);
		b.disc(24, 20, 5.6, 0, STONEBRICK);
		b.disc(24, 20, 2.2, 0, SEA);
		// 太い柱。腰の棚と頭の棚に跳び乗れる
		for (int x : new int[] {13, 32}) for (int z : new int[] {12, 25}) {
			b.f(x, 0, z, x + 2, T - 1, z + 2, r.nextBoolean() ? MOSSBRICK : STONEBRICK);
			b.f(x - 1, 4, z - 1, x + 3, 4, z + 3, TUFF);
			b.f(x - 1, 3, z - 1, x + 3, 3, z + 3, TOP_STONE);
			b.f(x, 2, z, x + 2, 2, z + 2, BULB);
			b.f(x - 1, 14, z - 1, x + 3, 14, z + 3, TUFF);
			for (int i = 0; i < 4; i++) {
				b.ring(x - 1 - i, z - 1 - i, x + 3 + i, z + 3 + i, T - 4 + i, STONEBRICK);
			}
		}
		// 水道橋（高さ9）：南北の2本を中央の橋が結ぶ。岸からは階段
		for (int z : new int[] {9, 28}) {
			b.f(8, 8, z, X - 8, 8, z + 2, STONEBRICK);
			for (int x = 8; x <= X - 8; x++) if (x % 4 == 0) for (int e : new int[] {z, z + 2}) b.s(x, 9, e, SL_STONE);
			for (int x : new int[] {8, 20, 27, X - 8}) {
				b.f(x, 1, z + 1, x, 7, z + 1, STONEBRICK);
				b.f(x - 1, 7, z + 1, x + 1, 7, z + 1, TOP_STONE);
			}
		}
		b.f(22, 8, 12, 25, 8, 13, STONEBRICK);
		b.f(22, 8, 26, 25, 8, 27, STONEBRICK);
		b.flight(8, 19, 0, 3, 1, 8, ST_STONE, MOSSBRICK);
		b.flight(X - 10, 20, 2, 3, 1, 8, ST_STONE, MOSSBRICK);
		for (int[] o : new int[][] {{8, 11}, {X - 10, 28}}) b.f(o[0], 9, o[1], o[0] + 2, 9, o[1], AIR);
		// 上の点検路と、割れた配水管
		for (int x : new int[] {4, X - 5}) b.f(x, 13, 1, x + 1, 13, Z - 1, COPPER_OLD);
		b.f(5, 13, 19, X - 5, 13, 20, COPPER_GREEN);
		b.f(20, 13, 19, 27, 13, 20, AIR);
		for (int i = 0; i < 40; i++) {
			int x = 9 + r.nextInt(X - 17), z = 9 + r.nextInt(Z - 17);
			if (b.get(x, 0, z) == WATER && b.get(x, 1, z) == AIR) b.s(x, 1, z, LILY);
		}
		for (int[] l : new int[][] {{24, 20}, {4, 20}, {43, 20}, {24, 4}, {24, 35}, {4, 4}, {43, 35}}) lamp(l[0], l[1], 11);
		shadow(X - 6, 1, X - 1, 6);
		focus(24, 1, 20);
	}

	/** 南北の大水門の間に渡した、金網の広場。 */
	private void sluice() {
		shell(STONEBRICK, MOSSBRICK, DEEPBRICK, COPPER_GREEN, STONEBRICK);
		bays(DEEPBRICK, STONEBRICK, MOSSBRICK);
		b.f(9, 0, 1, 22, 0, Z - 1, WATER);
		b.f(8, 0, 1, 8, 0, Z - 1, COPPER_GREEN);
		b.f(23, 0, 1, 23, 0, Z - 1, COPPER_GREEN);
		b.f(9, 0, 7, 22, 0, 16, GRATE);
		// 半分上がった水門
		for (int k = 0; k < 2; k++) {
			int z = k == 0 ? 1 : Z - 1;
			b.f(8, 1, z, 23, 12, z, COPPER_GREEN);
			b.f(10, 1, z, 21, 11, z, STONEBRICK);
			b.f(10, 4, z, 21, 9, z, IRON);
			b.f(10, 6, z, 21, 6, z, CHISEL);
			b.f(10, 1, z, 21, 3, z, BARS);
			for (int x : new int[] {12, 19}) b.f(x, 10, z, x, T - 1, z, CHAIN);
			// 巻き上げの露台（高さ5）
			int z0 = k == 0 ? 2 : Z - 4;
			b.f(8, 5, z0, 23, 5, z0 + 2, GRATE);
			b.f(8, 4, k == 0 ? 4 : Z - 4, 23, 4, k == 0 ? 4 : Z - 4, TOP_COPPER);
			for (int x : new int[] {8, 23}) b.f(x, 1, k == 0 ? 4 : Z - 4, x, 4, k == 0 ? 4 : Z - 4, COPPER_GREEN);
			gear(12, 9, k == 0 ? 2.6 : Z - 1.6, 2, 5, 20);
			gear(17, 10, k == 0 ? 2.6 : Z - 1.6, 2, 6, -17);
			b.s(k == 0 ? 21 : 10, 6, k == 0 ? 2 : Z - 2, BRASS);
			b.s(k == 0 ? 9 : 22, 6, z0 + 1, LANTERN);
		}
		// 露台へ上がる石の段
		b.f(7, 1, 6, 8, 2, 8, STONEBRICK);
		b.f(23, 1, 15, 24, 2, 17, STONEBRICK);
		// 高い鎖の橋と、太い水道管
		b.f(1, 10, 11, X - 1, 10, 12, COPPER_OLD);
		for (int x = 4; x < X; x += 7) b.f(x, 10, 11, x, 10, 12, BRASS);
		for (int z : new int[] {7, 16}) b.f(16, 9, z, 16, T - 1, z, CHAIN);
		dish(16, 7, 8, 2, GRATE, COPPER_GREEN);
		dish(16, 16, 8, 2, GRATE, COPPER_GREEN);
		vault(DEEPBRICK);
		for (int i = 0; i < 12; i++) b.s(9 + r.nextInt(14), 1, r.nextBoolean() ? 5 : 17 + r.nextInt(1), LILY);
		for (int x : new int[] {4, 27}) for (int z : new int[] {5, 18}) b.s(x, 9, z, HANG_LANTERN);
		for (int x : new int[] {4, 27}) for (int z : new int[] {5, 18}) for (int y = 10; y < T; y++) if (b.get(x, y, z) == AIR) b.s(x, y, z, CHAIN);
		for (int x : new int[] {11, 20}) b.s(x, 9, 11, HANG_LANTERN);
		focus(16, 1, 12);
	}

	/** 大樽を三段に積んだ酒蔵。南北の扉の筋は空ける。 */
	private void cellar() {
		shell(ANDESITE, BRICK, BRICK, PILLAR, BRICK);
		bays(PILLAR, STONEBRICK, BRICK);
		b.f(1, 0, 1, X - 1, 0, Z - 1, r.nextBoolean() ? SPRUCE : ANDESITE);
		b.checker(7, 7, 16, 16, 0, 2, PARQUET, SPRUCE);
		vault(BRICK);
		for (int k = 0; k < 2; k++) {
			int z0 = k == 0 ? 1 : 18, z1 = k == 0 ? 5 : Z - 1;
			cask(10, 3, 2.45, z0, z1, k == 0);
			cask(14, 3, 2.45, z0, z1, k == 0);
			b.f(8, 5, k == 0 ? 1 : 19, 15, 5, k == 0 ? 4 : Z - 1, PARQUET);
			cask(12, 8, 2.45, k == 0 ? 1 : 20, k == 0 ? 3 : Z - 1, k == 0);
			// 樽の段
			int s = k == 0 ? 6 : 16;
			b.f(k == 0 ? 7 : 15, 1, s, k == 0 ? 8 : 16, 2, s + 1, BARREL);
		}
		// 東西の壁に瓶棚を埋める
		for (int side : new int[] {1, 3}) for (int u = 9; u <= 14; u++) for (int y = 1; y <= 5; y++) wall(side, u, y, SHELF);
		// 荷を渡す梁の橋
		b.f(11, 10, 4, 12, 10, 19, BEAM, 0);
		b.f(1, 9, 11, X - 1, 9, 12, BEAM, 1);
		for (int[] l : new int[][] {{8, 11}, {15, 12}}) b.s(l[0], 8, l[1], HANG_LANTERN);
		for (int[] l : new int[][] {{4, 4}, {19, 4}, {4, 19}, {19, 19}}) lamp(l[0], l[1], 9);
		focus(12, 1, 12);
	}

	/** 寝かせた大樽が両側に並ぶ大酒蔵。樽の上の荷役道から、柱の棚へ。 */
	private void wineVault() {
		shell(ANDESITE, BRICK, BRICK, PILLAR, BRICK);
		bays(BRICK, STONEBRICK, BRICK);
		for (int i = 0; i < 160; i++) b.s(1 + r.nextInt(X - 1), 0, 1 + r.nextInt(Z - 1), r.nextBoolean() ? TUFF : MOSSBRICK);
		vault(BRICK);
		for (int k = 0; k < 2; k++) {
			int z0 = k == 0 ? 1 : 24, z1 = k == 0 ? 7 : Z - 1;
			for (int x : new int[] {11, 20, 29}) cask(x, 4.5, 3.5, z0, z1, k == 0);
			// 樽の間は枕木で詰める
			for (int x = 7; x <= 32; x++) for (int z = z0 + (k == 0 ? 0 : 1); z <= z1 - (k == 0 ? 1 : 0); z++) for (int y = 1; y <= 4; y++) if (b.get(x, y, z) == AIR) b.s(x, y, z, DARKWOOD);
			// 樽の上の荷役道（高さ8）
			b.f(7, 8, k == 0 ? 3 : 25, 32, 8, k == 0 ? 6 : 28, SPRUCE);
			b.f(7, 7, k == 0 ? 6 : 25, 32, 7, k == 0 ? 6 : 25, TOP_DARK);
			for (int x : new int[] {7, 15, 24, 32}) b.f(x, 1, k == 0 ? 6 : 25, x, 7, k == 0 ? 6 : 25, PILLAR);
			b.f(k == 0 ? 14 : 23, 1, k == 0 ? 7 : 23, k == 0 ? 16 : 25, 2, k == 0 ? 8 : 24, BARREL);
			b.f(k == 0 ? 15 : 24, 3, k == 0 ? 7 : 24, k == 0 ? 16 : 25, 4, k == 0 ? 7 : 24, BARREL);
		}
		// 交差する天井を支える太い柱
		for (int x : new int[] {12, 26}) for (int z : new int[] {11, 19}) {
			b.f(x, 1, z, x + 1, T - 1, z + 1, BRICK);
			b.f(x, 1, z, x + 1, 1, z + 1, ANDESITE);
			b.f(x - 1, 5, z - 1, x + 2, 5, z + 2, STONEBRICK);
			b.f(x, 4, z, x + 1, 4, z + 1, BULB);
			for (int i = 0; i < 4; i++) b.ring(x - 1 - i, z - 1 - i, x + 2 + i, z + 2 + i, T - 4 + i, BRICK);
		}
		// 上の渡りと、ひときわ大きな仕込み桶の床
		b.f(19, 10, 1, 20, 10, Z - 1, BEAM, 0);
		b.f(1, 10, 15, X - 1, 10, 16, BEAM, 1);
		b.disc(20, 16, 5.4, 0, SPRUCE);
		b.disc(20, 16, 4.5, 0, PARQUET);
		for (int[] l : new int[][] {{8, 15}, {19, 12}, {20, 19}, {31, 16}}) b.s(l[0], 9, l[1], HANG_LANTERN);
		for (int x : new int[] {4, 35}) for (int z : new int[] {5, 26}) lamp(x, z, 9);
		shadow(1, 1, 6, 6);
		focus(20, 1, 15);
	}

	// ===== 宝物庫 =====

	private void treasury(Mat paper) {
		switch (stage) {
			case MANSION -> {
				shell(BLACKTILE, DEEPBRICK, paper, BRASS, BLACKTILE);
				bays(DEEPBRICK, BRASS, DEEPBRICK);
			}
			// 鋳造所：鉄板を鋲で留めた金庫
			case FOUNDRY -> {
				shell(BLACKTILE, IRON, RUST, BRASS, SOOT);
				bays(CHISEL, IRON, RUST);
				for (int x = 3; x < X; x += 4) for (int z : new int[] {0, Z}) for (int y = 4; y < T - 1; y += 2) if (b.get(x, y, z) == RUST) b.s(x, y, z, SMOOTH);
			}
			// 停車場：白い琺瑯の金庫車
			case STATION -> {
				shell(BLACKTILE, PAINT, ENAMEL, BRASS, PAINT);
				bays(PAINT, BRASS, SKY);
			}
		}
	}

	private void hoard(int x, int z, int y) {
		b.s(x, y, z, BRASS);
		if (r.nextBoolean()) b.s(x, y + 1, z, r.nextBoolean() ? GOLD_CARPET : CANDLES);
	}

	/** 宝の山。壁ぎわに階段状に積む。 */
	private void heap(int x, int z, int y) {
		b.f(x, y, z, x + 2, y, z + 1, BRASS);
		b.f(x + 1, y + 1, z, x + 1, y + 1, z + 1, GILT);
		b.s(x + 2, y + 1, z, r.nextBoolean() ? GOLD_CARPET : CANDLES);
		b.s(x + 1, y + 2, z, LANTERN);
	}

	/** 光の糸。跳ぶ・かがむ・待つで抜ける。高い糸が、頭の上を跳び越すのを防ぐ。 */
	private void vaultBeam() {
		treasury(NAVY);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, BLACKTILE, NAVY);
		// {z, 高さ, 振れ幅, 振れる向き}
		double[][] beams = {{8.5, 1.35, 0, 1}, {8.5, 6.4, 1.8, 1}, {11.5, 2.75, 0, 1}, {11.5, 5.4, 0, 1}, {14.5, 1.0, 1.7, 1}, {14.5, 7.4, 1.8, 1}, {17.5, 1.35, 0, 1}, {17.5, 3.1, 0, 1}, {17.5, 6.4, 1.8, 1}, {19.4, 1.6, 1.4, 2}};
		int i = 0;
		for (double[] m : beams) gadget(Kind.BEAM, 12, m[1], m[0], 0, 22, 1, m[2], (int) m[3], i++ * 25);
		// 糸を出す門（壁に埋めた真鍮と、天井の幕板）
		for (int z : new int[] {8, 11, 14, 17}) {
			for (int side : new int[] {1, 3}) for (int y = 1; y < T; y++) wall(side, z, y, y % 3 == 1 ? BULB : BRASS);
			b.f(1, 10, z, X - 1, T - 1, z, z % 2 == 0 ? NAVY : DEEPBRICK);
			b.f(1, 10, z, X - 1, 10, z, BRASS);
		}
		b.f(5, 1, 22, 18, 1, Z - 1, DARKWOOD);
		b.f(5, 1, 21, 18, 1, 21, ST_DARK, 2);
		b.disc(12, 26.5, 4, 1, CRIMSON);
		for (int s : new int[] {1, X - 3}) heap(s, Z - 2, 1);
		for (int s : new int[] {1, X - 3}) heap(s, 23, 1);
		for (int x : new int[] {6, 17}) for (int z : new int[] {4, 27}) lamp(x, z, 9);
		lamp(12, 21, 9);
		focus(12, 2, 26);
	}

	/** 音で起きる床。絨毯の道と吊り盆は静か、板は鳴く。 */
	private void vaultBell() {
		treasury(CRIMSON);
		b.f(1, 0, 7, X - 1, 0, Z - 1, SPRUCE);
		for (int x = 1; x < X; x++) for (int z = 7; z < Z; z++) if ((x + z) % 5 == 0) b.s(x, 0, z, BEAM_LIGHT, 1);
		// 静かに歩ける絨毯の道（種で曲がる。幅2）
		int a = 3 + r.nextInt(3), c = 9 + r.nextInt(3), z1 = 15 + r.nextInt(5), z2 = 8 + r.nextInt(3), e = 16 + r.nextInt(2);
		int[][] way = {{a, 7}, {a, z1}, {c, z1}, {c, z2}, {e, z2}, {e, 16}, {20, 16}};
		for (int i = 0; i + 1 < way.length; i++) b.f(way[i][0], 1, way[i][1], way[i + 1][0] + 1, 1, way[i + 1][1] + 1, RED_CARPET);
		// 跳び渡れる吊り盆（銅は鳴かない）
		for (int[] p : new int[][] {{8, 12, 5}, {17, 19, 6}}) {
			b.f(p[0] - 1, p[2], p[1] - 1, p[0] + 1, p[2], p[1] + 1, COPPER);
			for (int[] q : new int[][] {{-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) b.f(p[0] + q[0], p[2] + 1, p[1] + q[1], p[0] + q[0], T - 1, p[1] + q[1], CHAIN);
			b.s(p[0], p[2] - 1, p[1], HANG_LANTERN);
		}
		// 宝の壇
		b.f(22, 1, 12, X - 1, 1, Z - 1, DARKWOOD);
		b.f(21, 1, 12, 21, 1, Z - 1, SL_DARK);
		b.disc(26.5, 17.5, 3.6, 1, ROSEWOOD);
		// 鈴を抱いて眠る人形の壁龕（壁に埋める）
		for (int x = 2; x < X - 2; x += 5) {
			b.f(x, 1, Z, x + 1, 2, Z, COPPER_OLD);
			b.f(x, 3, Z, x + 1, 3, Z, CHISEL);
			b.f(x, 4, Z, x + 1, 5, Z, BLACK);
			b.f(x, 8, Z - 1, x, T - 1, Z - 1, CHAIN);
			b.s(x, 7, Z - 1, HANG_LANTERN);
		}
		// 天蓋の幕と、鈴を吊った梁
		for (int z = 8; z <= Z - 2; z += 5) {
			b.f(1, 11, z, X - 1, 11, z, BEAM, 1);
			for (int x = 3; x < X; x += 3) b.s(x, 10, z, GILT);
		}
		for (int x = 1; x < X; x++) b.f(x, T - 1 - (int) Math.round(2 * Math.abs(Math.sin(x * Math.PI / 8))), 7, x, T - 1, 7, CRIMSON);
		heap(X - 3, Z - 2, 2);
		heap(X - 3, 12, 2);
		for (int x : new int[] {6, 16, 26}) lamp(x, 4, 9);
		focus(26, 2, 17);
	}

	/** 回る刃の縦穴。広い段を登って最上段の宝へ。 */
	private void vaultBlade() {
		treasury(TEAL);
		b.f(7, 0, 7, 16, 0, 16, WATER);
		b.ring(6, 6, 17, 17, 0, BRASS);
		// 1周目：東で5、南で5 上がって、西と北の回廊（高さ10）
		b.flight(X - 4, 6, 2, 4, 1, 5, ST_DEEP, null);
		b.f(X - 4, 5, 11, X - 1, 5, Z - 1, TUFF);
		b.flight(X - 5, Z - 4, 3, 4, 6, 5, ST_DEEP, null);
		b.f(1, 10, Z - 4, 13, 10, Z - 1, TUFF);
		b.f(1, 10, 1, 4, 10, Z - 1, TUFF);
		b.f(1, 10, 1, X - 1, 10, 4, TUFF);
		// 2周目：4ずつ上がって、宝の段（高さ18）
		b.flight(X - 4, 5, 2, 4, 11, 4, ST_DEEP, null);
		b.f(X - 4, 14, 9, X - 1, 14, Z - 1, TUFF);
		b.flight(X - 5, Z - 4, 3, 4, 15, 4, ST_DEEP, null);
		b.f(1, 18, Z - 4, 14, 18, Z - 1, TUFF);
		b.f(1, 18, 1, 4, 18, Z - 1, TUFF);
		b.f(1, 18, 1, X - 1, 18, 9, TUFF);
		b.f(5, 19, 10, X - 1, 19, 10, AIR);
		b.f(5, 18, 9, X - 1, 18, 9, BRASS);
		// 刃の腕は、道の内側の端まで届く
		gadget(Kind.BLADE, 12, 7.2, 12, 1, 8.8, 55, 0, 1, 0);
		gadget(Kind.BLADE, 12, 12.2, 12, 1, 8.8, -62, 0, 1, 45);
		gadget(Kind.BLADE, 12, 16.4, 12, 1, 8.8, 72, 0, 1, 90);
		b.f(11, 1, 11, 12, 1, 12, COPPER);
		b.f(12, 2, 12, 12, T - 1, 12, CHAIN);
		for (int y : new int[] {4, 9, 15, 21}) for (int side = 0; side < 4; side++) for (int u : new int[] {11, 12}) wall(side, u, y, BULB);
		heap(X - 3, 1, 19);
		heap(9, 1, 19);
		focus(16, 19, 5);
	}

	/** 影踏み。3×3 の市松の床が交互に光る。硝子の幕が、高い跳び越しをさえぎる。 */
	private void vaultGlow() {
		treasury(ROSEWOOD);
		for (int x = 1; x < X; x++) for (int z = 6; z <= 14; z++) b.s(x, 0, z, ((x - 1) / 3 + (z - 6) / 3) % 2 == 0 ? GLOW : GLOW_OFF);
		b.f(1, 0, 15, X - 1, 0, Z - 1, BLACKTILE);
		// 天井から下がる色硝子の幕。下は立って通れる
		for (int z : new int[] {8, 12}) {
			b.f(1, 5, z, X - 1, T - 1, z, AMBER);
			b.f(1, 4, z, X - 1, 4, z, BRASS);
			for (int x = 7; x < X; x += 8) b.f(x, 5, z, x + 1, T - 1, z, BRASS);
		}
		b.disc(16, 18.5, 4, 0, GILT);
		b.disc(16, 18.5, 3.2, 0, CRIMSON);
		for (int x : new int[] {1, 6, X - 8, X - 3}) heap(x, Z - 2, 1);
		for (int x : new int[] {4, 16, 27}) {
			lamp(x, 3, 9);
			lamp(x, 18, 9);
		}
		focus(16, 1, 18);
	}
}
