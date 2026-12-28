package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import amaguri.karakuri.Stage;
import amaguri.karakuri.mission.Gadget.Kind;

/** 屋敷に後から増えた部屋（MC非依存）。 */
final class ManorArt extends RoomArt {
	ManorArt(Brush b, int room, Stage stage) {
		super(b, room, stage);
	}

	@Override
	void draw(RoomKind kind) {
		switch (kind) {
			case THEATER -> theater();
			case KITCHEN -> kitchen();
			case BATHHOUSE -> bathhouse();
			case BOOK_MAZE -> bookMaze();
			case MUSIC_BOX -> musicBox();
			case SPECIMEN -> specimen();
			case WINE_VAULT -> wineVault();
			case ROOFTOP -> rooftop();
			default -> super.draw(kind);
		}
	}

	/** 客席は北、舞台は南。桟敷から梁を渡って舞台の上へ出られる。 */
	private void theater() {
		shell(PARQUET, ROSEWOOD, CRIMSON, GILT, NAVY);
		b.f(14, 1, 3, 17, 1, 25, RED_CARPET);
		// 扇に並ぶ客席。中央と両端が通路
		for (int z = 12; z <= 24; z += 2) {
			int in = Math.max(0, (24 - z) / 6);
			b.sofa(5 + in, z, 0, 8 - in, 1);
			b.sofa(19, z, 0, 8 - in, 1);
		}
		// 桟敷（コの字）
		b.f(1, 8, 1, X - 1, 8, 8, PARQUET);
		b.f(1, 8, 9, 3, 8, 25, PARQUET);
		b.f(X - 3, 8, 9, X - 1, 8, 25, PARQUET);
		b.f(4, 7, 8, X - 4, 7, 8, TOP_DARK);
		for (int z = 9; z <= 25; z += 4) for (int x : new int[] {3, X - 3}) {
			b.f(x, 1, z, x, 7, z, PILLAR);
			b.f(x, 9, z, x, 12, z, PILLAR);
			b.f(x, 7, z + 1, x, 7, Math.min(25, z + 3), GILT);
			b.s(x, 13, z, LANTERN);
		}
		rail(4, 8, X - 4, 8, 9, FENCE);
		for (int x : new int[] {3, X - 3}) for (int z = 9; z <= 25; z++) if (b.get(x, 9, z) == AIR) b.s(x, 9, z, FENCE);
		b.f(1, 9, 25, 3, 9, 25, FENCE);
		b.f(X - 3, 9, 25, X - 1, 9, 25, FENCE);
		for (int x : new int[] {8, 23}) b.f(x, 1, 8, x, 7, 8, PILLAR);
		b.flight(4, 17, 0, 2, 1, 8, ST_DARK, null);
		b.f(4, 8, 8, 5, 8, 9, PARQUET);
		b.f(4, 9, 8, 5, 9, 9, AIR);
		rail(6, 9, 6, 9, 9, FENCE);
		// 舞台・額縁・幕
		b.f(5, 1, 28, X - 5, 1, Z - 1, SPRUCE);
		b.f(5, 1, 27, X - 5, 1, 27, ST_DARK, 2);
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 4 : X - 6, x1 = x0 + 2;
			b.f(x0, 1, 27, x1, T - 1, 28, PILLAR);
			b.f(x0, 1, 27, x1, 1, 27, BRASS);
			b.f(x0, 9, 27, x1, 9, 27, GILT);
			int c0 = s == 0 ? 7 : X - 9;
			b.f(c0, 2, 29, c0 + 2, 15, 29, CRIMSON);
			b.f(c0 + (s == 0 ? 2 : 0), 2, 29, c0 + (s == 0 ? 2 : 0), 7, 29, AIR);
			b.f(c0, 2, 29, c0 + 2, 2, 29, GILT);
		}
		for (int x = 7; x <= X - 7; x++) {
			int drop = (int) Math.round(3 + 2.2 * Math.abs(Math.sin((x - 7) * Math.PI / 6)));
			b.f(x, T - 1 - drop, 28, x, T - 1, 28, CRIMSON);
			b.s(x, T - 2 - drop, 28, GILT);
		}
		// 書き割り：大きな月と町の影、手前に木の波
		b.f(5, 2, Z - 1, X - 5, 17, Z - 1, NAVY);
		b.discZ(18.5, 11.5, 4.2, Z - 1, FROG);
		b.discZ(20.6, 12.6, 3.4, Z - 1, NAVY);
		int[] roofs = {6, 7, 5, 4, 8, 9, 6, 5, 7, 10, 7, 4, 6, 8, 5, 6, 7, 5, 4, 6, 5, 4};
		for (int i = 0; i < roofs.length; i++) if (5 + i <= X - 5) {
			b.f(5 + i, 2, Z - 2, 5 + i, roofs[i] - 1, Z - 2, BLACK);
			if (i % 3 == 1) b.s(5 + i, roofs[i] - 2, Z - 2, AMBER);
		}
		for (int x = 10; x <= X - 10; x++) if (x < 14 || x > 17) b.f(x, 2, 34, x, x % 4 < 2 ? 3 : 2, 34, x % 2 == 0 ? TEAL : BLUE);
		// 梁の近道（桟敷の上から舞台の真上へ）と吊り物
		b.f(1, 16, 10, X - 1, 16, 10, BEAM, 1);
		b.f(1, 16, 20, X - 1, 16, 20, BEAM, 1);
		for (int x : new int[] {9, 22}) b.f(x, 16, 1, x, 16, Z - 1, BEAM, 0);
		gear(16, 17, 31.5, 2, 6, 16);
		gear(11.6, 18.4, 31.5, 2, 4, -24);
		b.chandelier(16, 13, 15, 5, 16);
		b.f(16, T - 6, 15, 16, T - 1, 15, CHAIN);
		for (int x : new int[] {12, 19}) b.s(x, 2, 28, LANTERN);
		for (int x : new int[] {7, 24}) b.s(x, 7, 4, HANG_LANTERN);
		shadow(1, 28, 4, Z - 1);
		focus(15, 2, 31);
	}

	private void kitchen() {
		shell(ANDESITE, BRICK, PLASTER, COPPER, DARKWOOD);
		b.checker(1, 1, X - 1, Z - 1, 0, 1, MARBLE, ANDESITE);
		// 奥の壁いっぱいの大かまどと、煙を吸う傘
		for (int s = 0; s < 2; s++) {
			int x = s == 0 ? 2 : 16;
			b.f(x, 1, Z - 1, x + 5, 3, Z - 1, BRICK);
			b.f(x + 1, 1, Z - 1, x + 4, 1, Z - 1, FURNACE, 0);
			b.f(x, 4, Z - 2, x + 5, 4, Z - 1, COPPER);
			b.f(x + 1, 5, Z - 2, x + 4, 5, Z - 1, COPPER_OLD);
			b.f(x + 2, 6, Z - 1, x + 3, 6, Z - 1, COPPER_GREEN);
			b.s(x + 5, 1, Z - 2, CAULDRON);
		}
		// 調理台の島：まん中に切れ目（くぐれる）
		for (int x = 5; x <= 18; x++) if (x != 11 && x != 12) b.f(x, 1, 7, x, 1, 8, x % 4 == 1 ? BARREL : TOP_DARK);
		b.f(11, 2, 7, 12, 2, 8, TOP_DARK);
		Mat[] food = {CANDLES, HAY, CAULDRON, GOLD_CARPET, LEAF, SHROOM};
		for (int x = 5; x <= 18; x += 2) if (x != 11) b.s(x, 2, 7 + r.nextInt(2), food[r.nextInt(food.length)]);
		// 吊り下げた鍋と乾かした草
		b.f(3, T - 1, 7, X - 3, T - 1, 7, BEAM, 1);
		for (int x = 4; x <= X - 4; x += 3) {
			b.s(x, T - 2, 7, CHAIN);
			b.s(x, T - 3, 7, x % 2 == 0 ? CAULDRON : HANG_LANTERN);
		}
		// 食料棚
		b.f(8, 1, 1, 14, 1, 1, BARREL);
		b.f(8, 2, 1, 14, 2, 1, SL_DARK);
		b.f(9, 4, 1, 13, 4, 1, SHELF);
		b.s(8, 3, 1, FERN);
		crates(1, 6, 1, 2);
		crates(21, 7, 1, 2);
		focus(11, 1, 4);
	}

	/** 丸い湯船。まん中の島へは飛び石か橋で渡る。 */
	private void bathhouse() {
		shell(TILE, TEAL, MARBLE, BRASS, TEAL);
		b.checker(1, 1, X - 1, Z - 1, 0, 2, TILE, ANDESITE);
		b.disc(12, 12, 8.4, 0, TEAL);
		b.disc(12, 12, 7.5, 0, WATER);
		b.disc(12, 12, 2.6, 0, MARBLE);
		b.f(11, 0, 4, 12, 0, 20, PALE);
		for (int[] p : new int[][] {{6, 9}, {8, 11}, {15, 14}, {17, 13}}) b.s(p[0], 0, p[1], ANDESITE);
		// 島の湯口：真鍮の花
		b.f(9, 1, 11, 9, 2, 12, BRASS);
		b.f(14, 1, 11, 14, 2, 12, BRASS);
		for (int z : new int[] {11, 12}) {
			b.s(9, 3, z, SEA);
			b.s(14, 3, z, SEA);
		}
		vault(TEAL);
		// 柱の輪と腰掛け、洗い場の桶
		for (int i = 0; i < 8; i++) {
			double a = Math.PI * (i + 0.5) / 4;
			int x = (int) Math.round(11.5 + Math.cos(a) * 9.4), z = (int) Math.round(11.5 + Math.sin(a) * 9.4);
			b.f(x, 1, z, x, 6, z, PILLAR_PALE);
			b.s(x, 1, z, BRASS);
			b.s(x, 4, z, BULB);
		}
		for (int x : new int[] {8, 9, 14, 15}) {
			b.s(x, 1, 1, SL_MARBLE);
			b.s(x, 1, Z - 1, BARREL);
		}
		for (int z : new int[] {4, 5, 18, 19}) b.s(1, 1, z, SL_MARBLE);
		// 仕切りの衝立
		b.f(X - 1, 1, 6, X - 1, 3, 8, PALE);
		b.f(X - 1, 1, 16, X - 1, 3, 18, PALE);
		plant(1, 1, 1);
		plant(X - 1, Z - 1, 1);
		for (int[] l : new int[][] {{7, 7}, {16, 7}, {7, 16}, {16, 16}}) b.s(l[0], 5, l[1], HANG_LANTERN);
		for (int[] l : new int[][] {{7, 7}, {16, 7}, {7, 16}, {16, 16}}) b.s(l[0], 6, l[1], CHAIN);
		focus(12, 1, 3);
	}

	/** 本棚の迷路。棚の下をくぐる穴、上を渡る梁。 */
	private void bookMaze() {
		shell(SPRUCE, SHELF, SHELF, DARKWOOD, DARKWOOD);
		b.f(1, 0, 1, X - 1, 0, Z - 1, PARQUET);
		maze(SHELF, DARKWOOD, 4, TOP_DARK);
		b.f(9, 0, 9, 14, 0, 14, NAVY);
		b.disc(12, 12, 2.4, 0, GILT);
		// まん中の読書机
		b.s(9, 1, 9, TOP_DARK);
		b.s(9, 2, 9, CANDLES);
		b.s(14, 1, 14, TOP_DARK);
		b.s(14, 2, 14, CANDLES);
		gear(12, 5.6, 12, 1, 5, 15);
		b.f(1, 6, 7, X - 1, 6, 7, BEAM, 1);
		b.f(1, 6, 16, X - 1, 6, 16, BEAM, 1);
		for (int x = 4; x < X; x += 5) for (int z : new int[] {7, 16}) b.s(x, 5, z, HANG_LANTERN);
		focus(12, 1, 11);
	}

	/** 部屋ごと鳴る大きなオルゴール。胴の下をくぐれる。 */
	private void musicBox() {
		shell(PARQUET, ROSEWOOD, NAVY, GILT, DARKWOOD);
		pilasters(PILLAR, BRASS, TOP_DARK);
		b.disc(12, 12, 9, 0, DARKWOOD);
		b.disc(12, 12, 8, 0, ROSEWOOD);
		// 突起の並ぶ胴
		for (int x = 5; x <= 18; x++) for (int y = 4; y <= 12; y++) for (int z = 7; z <= 16; z++) {
			double q = Math.hypot(y - 8, z - 11.5);
			if (q > 4.3) continue;
			boolean skin = q > 3.3;
			b.s(x, y, z, skin ? (x * 5 + y * 3 + z * 7) % 9 == 0 ? BRASS : x == 5 || x == 18 ? GILT : COPPER : x == 5 || x == 18 ? CHISEL : COPPER);
		}
		// 支えの脚と、櫛の歯
		for (int x : new int[] {4, 19}) {
			b.f(x, 1, 10, x, 8, 13, PILLAR);
			b.f(x, 8, 11, x, 8, 12, BRASS);
			b.f(x, 1, 10, x, 1, 13, BRASS);
			b.f(x, 2, 11, x, 4, 12, AIR);
		}
		for (int x = 6; x <= 17; x++) b.f(x, 8, 17, x, 8, 17 + (x - 6) / 3, x % 2 == 0 ? IRON : SMOOTH);
		b.f(6, 7, 21, 17, 8, 21, DARKWOOD);
		for (int x : new int[] {6, 17}) b.f(x, 1, 21, x, 6, 21, PILLAR);
		gear(3.4, 8, 12, 0, 7, 24);
		gear(20.6, 8, 12, 0, 7, 24);
		gear(20.8, 12.2, 8, 0, 4, -40);
		gear(3.2, 12.2, 16, 0, 4, -40);
		// 楽譜の巻き紙が壁を流れる
		for (int x = 2; x < X - 1; x++) {
			int y = 11 + (int) Math.round(Math.sin(x * 0.7) * 1.5);
			b.f(x, y, 0, x, y + 1, 0, WHITE);
			if (x % 3 == 0) b.s(x, y, 0, BLACK);
		}
		b.chandelier(12, 13, 4, 2, T);
		for (int x : new int[] {8, 15}) b.s(x, 3, 12, HANG_LANTERN);
		for (int[] l : new int[][] {{2, 2}, {21, 21}, {21, 2}, {2, 21}}) lampPost(l[0], l[1], 1, 2, FENCE);
		focus(12, 1, 5);
	}

	/** 硝子の箱に収めた、ぜんまい仕掛けの生き物の骨組み。天井に大きな魚。 */
	private void specimen() {
		shell(PALE, DARKWOOD, TEAL, GILT, NAVY);
		pilasters(PILLAR, BRASS, null);
		for (int x : new int[] {6, 15}) for (int z : new int[] {4, 9}) {
			b.f(x, 1, z, x + 2, 1, z + 2, DARKWOOD);
			b.f(x, 2, z, x + 2, 4, z + 2, GLASS);
			b.f(x + 1, 2, z + 1, x + 1, 3, z + 1, AIR);
			b.s(x + 1, 2, z + 1, new Mat[] {COPPER, BLOSSOM, CHISEL, PETAL_PINK}[r.nextInt(4)]);
			b.s(x + 1, 3, z + 1, r.nextBoolean() ? BULB : BRASS);
			b.f(x, 5, z, x + 2, 5, z + 2, SL_DARK);
		}
		// 空を泳ぐ骨の魚
		for (int x = 3; x <= 20; x++) {
			b.s(x, 11, 8, CALCITE);
			double k = Math.sin((x - 3) / 17.0 * Math.PI);
			int len = (int) Math.round(3.2 * k);
			if (x % 2 == 1) for (int i = 1; i <= len; i++) for (int s = -1; s <= 1; s += 2) {
				b.s(x, 11 - (i > 1 ? i - 1 : 0), 8 + s * Math.min(i, 2), CALCITE);
			}
		}
		b.f(19, 10, 7, 21, 12, 9, CALCITE);
		b.s(20, 11, 7, BULB);
		b.s(20, 11, 9, BULB);
		b.f(2, 10, 8, 2, 13, 8, COPPER_GREEN);
		for (int x : new int[] {6, 17}) b.f(x, 12, 8, x, T - 1, 8, CHAIN);
		gear(12, 11.5, 8.5, 0, 5, 20);
		// 壁の引き出し棚
		b.f(8, 1, 1, 15, 3, 1, BEAM_LIGHT, 1);
		b.f(8, 1, Z - 1, 15, 3, Z - 1, BEAM_LIGHT, 1);
		for (int x : new int[] {9, 14}) for (int z : new int[] {1, Z - 1}) b.s(x, 4, z, LANTERN);
		for (int x : new int[] {3, 20}) {
			b.f(x, 8, 4, x, T - 1, 4, CHAIN);
			b.s(x, 7, 4, HANG_LANTERN);
		}
		focus(11, 1, 7);
	}

	private void wineVault() {
		shell(ANDESITE, BRICK, BRICK, PILLAR, BRICK);
		for (int i = 0; i < 60; i++) b.s(1 + r.nextInt(X - 1), 0, 1 + r.nextInt(Z - 1), r.nextBoolean() ? TUFF : MOSSBRICK);
		// 交差した低い天井を支える太い柱
		for (int x : new int[] {8, 15, 22}) for (int z : new int[] {7, 15}) {
			b.f(x, 1, z, x + 1, 6, z + 1, BRICK);
			b.f(x, 1, z, x + 1, 1, z + 1, ANDESITE);
			b.ring(x - 1, z - 1, x + 2, z + 2, 6, TOP_STONE);
			b.f(x, 6, 1, x + 1, 6, Z - 1, BRICK);
			b.f(1, 6, z, X - 1, 6, z + 1, BRICK);
			b.f(x + 2, 3, z, x + 2, 3, z, TOP_STONE);
			b.s(x + 2, 4, z, LANTERN);
		}
		// 寝かせた大樽の列
		for (int x = 2; x <= X - 6; x += 5) for (int z : new int[] {1, Z - 2}) {
			if (x == 2 || x >= 27) continue;
			b.f(x, 1, z, x + 2, 3, z + 1, BEAM_LIGHT, 0);
			int face = z == 1 ? 2 : Z - 2;
			b.f(x, 1, face, x + 2, 3, face, BARREL);
			b.s(x + 1, 2, face, CHISEL);
			for (int[] c : new int[][] {{x, 3}, {x + 2, 3}}) b.f(c[0], c[1], z, c[0], c[1], z + 1, AIR);
		}
		// ひときわ大きな仕込み桶
		b.disc(16, 11.9, 3, 0, SPRUCE);
		b.f(18, 1, 11, 20, 3, 12, BEAM_LIGHT, 1);
		b.f(18, 1, 11, 18, 3, 12, BARREL);
		b.disc(5, 12, 1.7, 0, WATER);
		// 瓶の壁
		b.f(1, 1, 5, 1, 4, 7, SHELF);
		b.f(X - 1, 1, 16, X - 1, 4, 18, SHELF);
		for (int x : new int[] {5, 12, 19, 26}) b.s(x, 6, 11, HANG_LANTERN);
		shadow(1, 1, 6, 6);
		focus(13, 1, 12);
	}

	/** 屋根の上の庭。腰壁の向こうに棟々の屋根が見える。 */
	private void rooftop() {
		b.f(0, 0, 0, X, 0, Z, MOSSBRICK);
		b.f(3, 0, 3, X - 3, 0, Z - 3, GRASS);
		b.f(1, 0, 10, X - 1, 0, 13, STONEBRICK);
		b.f(10, 0, 1, 13, 0, Z - 1, STONEBRICK);
		b.f(18, 0, 1, 21, 0, Z - 1, STONEBRICK);
		b.ring(0, 0, X, Z, 1, STONEBRICK);
		b.ring(0, 0, X, Z, 2, SL_STONE);
		for (int x = 0; x <= X; x += 8) for (int z : new int[] {0, Z}) lamp(x, z);
		for (int z = 0; z <= Z; z += 8) for (int x : new int[] {0, X}) lamp(x, z);
		// 水盤と天球儀
		b.disc(16, 12, 3.2, 0, MARBLE);
		b.disc(16, 12, 2.3, 0, WATER);
		b.f(15, 0, 11, 16, 0, 12, MARBLE);
		b.f(15, 1, 11, 16, 2, 12, PILLAR_PALE);
		gear(16, 5.6, 12, 0, 5, 22);
		gear(16, 5.6, 12, 1, 6.4, -14);
		b.f(15, 3, 11, 16, 3, 12, BRASS);
		// 藤棚
		for (int s = 0; s < 2; s++) {
			int x0 = s == 0 ? 3 : 23;
			for (int x : new int[] {x0, x0 + 5}) for (int z : new int[] {15, 20}) b.f(x, 1, z, x, 4, z, PILLAR);
			for (int z = 15; z <= 20; z++) for (int x = x0; x <= x0 + 5; x++) if ((x + z) % 2 == 0 || z == 15 || z == 20) b.s(x, 5, z, z % 2 == 0 ? BEAM : r.nextInt(3) == 0 ? BLOSSOM : LEAF, 1);
			b.s(x0 + 2, 4, 17, HANG_LANTERN);
			b.sofa(x0 + 1, 18, 2, 3, 1);
		}
		tree(6, 6, 1, 5, 3, BLOSSOM);
		tree(26, 6, 1, 4, 3, LEAF);
		// 刈り込みの列（隠れ場所）
		for (int x : new int[] {15, 23}) b.f(x, 1, 3, x + 1, 2, 7, LEAF);
		for (int x : new int[] {15, 8}) b.f(x, 1, 17, x + 1, 2, 20, LEAF);
		for (int i = 0; i < 70; i++) {
			int x = 3 + r.nextInt(X - 5), z = 3 + r.nextInt(Z - 5);
			if (b.get(x, 0, z) == GRASS && b.get(x, 1, z) == AIR) b.s(x, 1, z, new Mat[] {FLOWER_RED, FLOWER_BLUE, FLOWER_WHITE, FERN}[r.nextInt(4)]);
		}
		// 望遠鏡
		b.f(27, 1, 11, 27, 2, 11, COPPER);
		b.s(28, 3, 11, BRASS);
		b.s(27, 3, 11, COPPER_GREEN);
		b.s(26, 2, 11, COPPER_GREEN);
		focus(16, 1, 8);
	}

	private void lamp(int x, int z) {
		b.f(x, 1, z, x, 3, z, STONEBRICK);
		b.s(x, 4, z, LANTERN);
	}
}
