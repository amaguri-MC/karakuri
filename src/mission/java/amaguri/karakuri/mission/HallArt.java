package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import java.util.Random;

/** つなぎ通路の造り（1マス 8×8×8、MC非依存）。 */
final class HallArt {
	enum Style {
		/** 肖像の廊下 */ GALLERY, /** 石の列柱 */ ARCADE, /** 書棚の小路 */ BOOKS, /** 硝子の渡り */ GLASSWAY, /** 蔦のあずまや */ PERGOLA,
		/** 配管路 */ PIPES, /** 梁くぐり */ BARRICADE, /** 水の隧道 */ CANAL, /** 樽の穴蔵 */ BARRELS, /** 夜時計の渡り */ CLOCKWALK,
		/** 煉瓦の煙道 */ FLUE, /** 格子床の点検路 */ IRONWALK, /** 荷車の軌道 */ CARTWAY, /** 湯道のわき */ SLUICEWAY,
		/** 駅の通い廊下 */ CONCOURSE, /** 連結された車両 */ CARRIAGE, /** 雲の上の渡り */ CLOUDWALK, /** 切符と広告の廊下 */ POSTERS
	}

	static Style[] of(amaguri.karakuri.Stage stage) {
		return switch (stage) {
			case FOUNDRY -> new Style[] {Style.FLUE, Style.IRONWALK, Style.CARTWAY, Style.SLUICEWAY};
			case STATION -> new Style[] {Style.CONCOURSE, Style.CARRIAGE, Style.CLOUDWALK, Style.CLOUDWALK, Style.POSTERS};
			default -> new Style[] {Style.CANAL, Style.BARRELS, Style.ARCADE};
		};
	}

	private final Style style;
	private final Mat floor, wall, dado, trim, ceil, post, stair;

	private HallArt(Style s) {
		style = s;
		Mat[] m = switch (s) {
			case GALLERY -> new Mat[] {PARQUET, PLASTER, ROSEWOOD, GILT, DARKWOOD, PILLAR, ST_DARK};
			case ARCADE -> new Mat[] {MARBLE, PLASTER, ANDESITE, MARBLE, PLASTER, PILLAR_PALE, ST_MARBLE};
			case BOOKS -> new Mat[] {SPRUCE, SHELF, DARKWOOD, DARKWOOD, DARKWOOD, PILLAR, ST_DARK};
			case GLASSWAY -> new Mat[] {PALE, GLASS, SPRUCE, BEAM_LIGHT, DARKWOOD, PILLAR_PALE, ST_DARK};
			case PERGOLA -> new Mat[] {MOSSBRICK, GLASS, MOSSBRICK, COPPER_GREEN, GLASS, COPPER_GREEN, ST_STONE};
			case PIPES -> new Mat[] {DEEPTILE, DEEPBRICK, DEEPTILE, COPPER, DEEPBRICK, COPPER, ST_COPPER};
			case BARRICADE -> new Mat[] {SPRUCE, BRICK, DEEPBRICK, PILLAR, DARKWOOD, PILLAR, ST_DARK};
			case CANAL -> new Mat[] {STONEBRICK, STONEBRICK, MOSSBRICK, TUFF, STONEBRICK, MOSSBRICK, ST_STONE};
			case BARRELS -> new Mat[] {ANDESITE, BRICK, BRICK, PILLAR, BRICK, PILLAR, ST_STONE};
			case CLOCKWALK -> new Mat[] {BLACKTILE, NAVY, DEEPBRICK, BRASS, NAVY, PILLAR, ST_DEEP};
			case FLUE -> new Mat[] {CINDER, MUD, SOOT, RUST, SOOT, SOOT, ST_SOOT};
			case IRONWALK -> new Mat[] {GRATE, CINDER, SOOT, IRON, SOOT, IRON, ST_COPPER};
			case CARTWAY -> new Mat[] {TUFF, BRICK, SOOT, RUST, CINDER, BEAM_LIGHT, ST_SOOT};
			case SLUICEWAY -> new Mat[] {SOOT, SOOT, CINDER, COPPER, SOOT, MUD, ST_SOOT};
			case CONCOURSE -> new Mat[] {TILE, ENAMEL, PAINT, BRASS, PAINT, PAINT, ST_PAINT};
			case CARRIAGE -> new Mat[] {PARQUET, ROSEWOOD, ROSEWOOD, BRASS, ENAMEL, BRASS, ST_DARK};
			case CLOUDWALK -> new Mat[] {SPRUCE, ENAMEL, PAINT, PAINT, PAINT, PAINT, ST_PAINT};
			case POSTERS -> new Mat[] {BLACKTILE, TEAL, PAINT, BRASS, ENAMEL, PAINT, ST_PAINT};
		};
		floor = m[0];
		wall = m[1];
		dado = m[2];
		trim = m[3];
		ceil = m[4];
		post = m[5];
		stair = m[6];
	}

	private static Brush side(Grid g, int cx, int layer, int cz, int side, Random r) {
		return new Brush(g, cx * 8, layer * 8, cz * 8, 8, 8, 8, side, false, r);
	}

	/** open: 隣の通路へ開く辺 / door: 部屋の扉（幅4）の辺 / outside: 外が空いている辺。 */
	static void flat(Grid g, Style s, int cx, int layer, int cz, boolean[] open, boolean[] door, boolean[] outside, Random r) {
		HallArt a = new HallArt(s);
		Brush b = side(g, cx, layer, cz, 0, r);
		b.f(0, 0, 0, 7, 0, 7, a.floor);
		b.f(0, 7, 0, 7, 7, 7, a.ceil);
		for (int x : new int[] {0, 7}) for (int z : new int[] {0, 7}) b.f(x, 1, z, x, 6, z, a.post);
		for (int d = 0; d < 4; d++) a.wall(side(g, cx, layer, cz, d, r), open[d], door[d], outside[d], r);
		boolean ns = open[0] && open[2] && !open[1] && !open[3] && !door[1] && !door[3];
		boolean ew = open[1] && open[3] && !open[0] && !open[2] && !door[0] && !door[2];
		a.inside(side(g, cx, layer, cz, ew ? 1 : 0, r), ns || ew, r);
	}

	private void wall(Brush b, boolean open, boolean door, boolean outside, Random r) {
		if (open) {
			// 隣とつながる口は、上に飾りの桁
			b.f(1, 6, 0, 6, 6, 0, trim);
			return;
		}
		b.f(1, 1, 0, 6, 1, 0, dado);
		b.f(1, 2, 0, 6, 5, 0, wall == GLASS && !outside ? trim : wall);
		b.f(1, 6, 0, 6, 6, 0, trim);
		if (door) {
			b.f(1, 1, 0, 6, 5, 0, trim);
			b.f(2, 1, 0, 5, 4, 0, AIR);
			return;
		}
		switch (style) {
			case GALLERY -> {
				Mat art = new Mat[] {PICTURE_SKY, PICTURE_RED, PICTURE_GOLD, PICTURE_GREEN}[r.nextInt(4)];
				b.f(2, 2, 0, 5, 5, 0, GILT);
				b.f(3, 3, 0, 4, 4, 0, art);
			}
			case ARCADE -> {
				b.f(2, 1, 0, 5, 4, 0, outside ? SKY : ANDESITE);
				b.f(3, 5, 0, 4, 5, 0, outside ? SKY : ANDESITE);
				if (outside) b.f(2, 1, 0, 5, 1, 0, MARBLE);
			}
			case BOOKS -> {
				b.f(1, 3, 0, 6, 3, 0, DARKWOOD);
				b.s(1 + r.nextInt(6), 4, 0, DARKWOOD);
			}
			case GLASSWAY, PERGOLA -> {
				b.s(3, 5, 0, trim);
				b.s(4, 5, 0, trim);
				if (style == Style.PERGOLA) for (int x = 1; x <= 6; x += 2) for (int y = 5; y > 5 - r.nextInt(4); y--) b.s(x, y, 1, VINE, 0);
			}
			case PIPES -> {
				b.f(1, 5, 1, 6, 5, 1, COPPER_OLD);
				b.f(1, 1, 1, 6, 1, 1, r.nextBoolean() ? COPPER : AIR);
				b.s(1 + r.nextInt(6), 5, 1, CHISEL);
			}
			case BARRICADE -> {
				if (outside) b.f(3, 3, 0, 4, 4, 0, AMBER);
				if (r.nextBoolean()) b.s(1, 1, 1, BARREL);
			}
			case CANAL, BARRELS -> {
				b.f(1, 6, 1, 6, 6, 1, wall);
				b.f(1, 5, 1, 6, 5, 1, TOP_STONE);
				if (style == Style.BARRELS) b.f(2, 1, 1, 5, 1, 1, r.nextInt(3) == 0 ? AIR : BARREL);
			}
			case CLOCKWALK -> {
				if (outside) {
					for (int x = 2; x <= 5; x++) for (int y = 2; y <= 5; y++) if (!((x == 2 || x == 5) && (y == 2 || y == 5))) b.s(x, y, 0, SKY);
				} else {
					b.f(2, 2, 0, 5, 5, 0, BRASS);
					b.f(3, 2, 0, 4, 5, 0, WHITE);
					b.f(2, 3, 0, 5, 4, 0, WHITE);
					b.f(3, 3, 0, 3, 4, 0, BLACK);
				}
			}
			case FLUE -> {
				// 肩の丸い壁と、のぞき火
				b.f(1, 6, 1, 6, 6, 1, MUD);
				b.f(1, 5, 1, 6, 5, 1, TOP_SOOT);
				if (r.nextInt(3) == 0) {
					b.f(3, 2, 0, 4, 3, 0, SHROOM);
					b.f(3, 2, 1, 4, 3, 1, IRONBARS);
				}
			}
			case IRONWALK -> {
				b.f(1, 4, 1, 6, 4, 1, COPPER);
				b.f(1, 6, 1, 6, 6, 1, RUST);
				b.s(1 + r.nextInt(6), 4, 1, CHISEL);
				if (outside) for (int x = 2; x <= 5; x++) b.f(x, 2, 0, x, 3, 0, x % 2 == 0 ? AMBER : IRONBARS);
			}
			case CARTWAY -> {
				if (outside) b.f(3, 3, 0, 4, 4, 0, RUBY);
				b.f(3, 1, 1, 4, 1, 1, r.nextInt(3) == 0 ? COAL : AIR);
			}
			case SLUICEWAY -> {
				b.f(1, 2, 0, 6, 2, 0, RUST);
				b.s(2, 4, 0, CHISEL);
				b.s(5, 4, 0, CHISEL);
			}
			case CONCOURSE -> {
				b.f(2, 2, 0, 5, 5, 0, outside ? GLASS : ENAMEL);
				b.f(3, 5, 0, 4, 5, 0, outside ? SKY : BRASS);
				if (r.nextInt(3) == 0) for (int x = 3; x <= 4; x++) b.s(x, 1, 1, ST_PAINT, 0);
			}
			case CARRIAGE -> {
				b.f(1, 3, 0, 6, 4, 0, outside ? GLASS : NAVY);
				b.f(1, 5, 1, 6, 5, 1, TOP_DARK);
				b.f(1, 2, 0, 6, 2, 0, BRASS);
			}
			case CLOUDWALK -> {
				if (outside) {
					// 吹きさらし。落ちないよう見えない壁で受ける
					b.f(1, 1, 0, 6, 1, 0, BARS);
					b.f(1, 2, 0, 6, 5, 0, BARRIER);
					b.s(3, 5, 0, PAINT);
					b.s(4, 5, 0, PAINT);
				}
			}
			case POSTERS -> {
				for (int x : new int[] {1, 4}) {
					Mat art = new Mat[] {PICTURE_SKY, PICTURE_RED, PICTURE_GOLD, PICTURE_GREEN}[r.nextInt(4)];
					b.f(x, 3, 0, x + 1, 4, 0, art);
				}
				b.s(3, 5, 0, BULB);
			}
		}
	}

	/** b は通路の向きが南北になる筆。 */
	private void inside(Brush b, boolean straight, Random r) {
		switch (style) {
			case GALLERY -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, RED_CARPET);
				else b.f(2, 1, 2, 5, 1, 5, RED_CARPET);
				b.f(1, 6, 3, 6, 6, 3, BEAM, 1);
				b.s(3, 5, 3, HANG_LANTERN);
			}
			case ARCADE -> {
				b.checker(1, 1, 6, 6, 0, 1, MARBLE, ANDESITE);
				b.f(1, 6, 1, 6, 6, 1, TOP_MARBLE);
				b.f(1, 6, 6, 6, 6, 6, TOP_MARBLE);
				b.s(4, 6, 4, CHAIN);
				b.s(4, 5, 4, HANG_LANTERN);
			}
			case BOOKS -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, GREEN_CARPET);
				b.s(3, 6, 4, CHAIN);
				b.s(3, 5, 4, HANG_LANTERN);
			}
			case GLASSWAY -> {
				b.f(3, 0, 0, 4, 0, 7, straight ? SPRUCE : PALE);
				b.f(1, 6, 4, 6, 6, 4, BEAM_LIGHT, 1);
				b.s(1, 5, 4, HANG_LANTERN);
				b.s(6, 5, 4, HANG_LANTERN);
			}
			case PERGOLA -> {
				b.f(1, 0, 1, 1, 0, 6, MOSS);
				b.f(6, 0, 1, 6, 0, 6, MOSS);
				if (straight) for (int z = 1; z <= 6; z++) for (int x : new int[] {1, 6}) if (r.nextInt(3) > 0) b.s(x, 1, z, new Mat[] {FERN, FLOWER_RED, FLOWER_WHITE}[r.nextInt(3)]);
				b.s(4, 6, 4, HANG_LANTERN);
			}
			case PIPES -> {
				b.f(3, 0, 1, 4, 0, 6, GRATE);
				b.s(2, 7, 3, BULB);
				b.s(5, 7, 5, BULB);
				if (straight) b.f(3, 6, 0, 3, 6, 7, COPPER_GREEN);
			}
			case BARRICADE -> {
				b.s(4, 6, 6, HANG_LANTERN);
				if (!straight) return;
				// 倒れた梁。低い隙間を滑って抜けるか、端を回る
				b.f(1, 2, 3, 4, 2, 3, TOP_DARK);
				b.f(1, 3, 3, 4, 3, 3, BEAM, 1);
				b.s(1, 1, 3, BARREL);
				b.s(1, 4, 3, HAY);
				b.s(4, 1, 3, FENCE);
			}
			case CANAL -> {
				if (straight) {
					b.f(3, 0, 0, 4, 0, 7, WATER);
					b.s(1, 3, 3, TOP_STONE);
					b.s(1, 4, 3, LANTERN);
				}
				b.s(4, 6, 4, HANG_LANTERN);
			}
			case BARRELS -> {
				b.s(4, 6, 2, HANG_LANTERN);
				b.f(1, 6, 5, 6, 6, 5, BEAM, 1);
			}
			case CLOCKWALK -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, BLUE_CARPET);
				b.s(2, 7, 2, FROG);
				b.s(5, 7, 5, FROG);
			}
			case FLUE -> {
				b.s(3, 0, 3, SHROOM);
				b.f(3, 0, 4, 4, 0, 4, GRATE);
				b.s(4, 6, 4, BULB);
			}
			case IRONWALK -> {
				b.f(1, 6, 4, 6, 6, 4, IRON);
				b.s(4, 5, 4, BULB);
				b.s(2, 7, 2, BULB);
			}
			case CARTWAY -> {
				b.f(1, 6, 1, 6, 6, 1, BEAM_LIGHT, 1);
				b.f(1, 6, 6, 6, 6, 6, BEAM_LIGHT, 1);
				if (straight) for (int z = 0; z < 8; z++) for (int x : new int[] {2, 5}) b.s(x, 1, z, RAILBAR, 0);
				b.s(4, 6, 4, HANG_LANTERN);
			}
			case SLUICEWAY -> {
				if (straight) for (int x : new int[] {1, 6}) {
					// 壁ぎわの湯道。柵ごしに光る
					b.f(x, 0, 0, x, 0, 7, MOLTEN);
					b.f(x, 1, 0, x, 1, 7, IRONBARS);
				}
				b.s(4, 6, 4, BULB);
			}
			case CONCOURSE -> {
				b.checker(1, 1, 6, 6, 0, 1, TILE, CALCITE);
				b.f(1, 6, 1, 6, 6, 1, TOP_PAINT);
				b.f(1, 6, 6, 6, 6, 6, TOP_PAINT);
				b.s(3, 6, 4, CHAIN);
				b.s(3, 5, 4, PEARL);
			}
			case CARRIAGE -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, RED_CARPET);
				b.s(3, 7, 3, PEARL);
				b.s(4, 7, 3, PEARL);
			}
			case CLOUDWALK -> {
				b.f(2, 7, 2, 5, 7, 5, GLASS);
				b.f(3, 0, 1, 4, 0, 6, TILE);
				b.s(1, 5, 1, HANG_LANTERN);
				b.s(1, 6, 1, PAINT);
				b.s(6, 5, 6, HANG_LANTERN);
				b.s(6, 6, 6, PAINT);
			}
			case POSTERS -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, BLUE_CARPET);
				b.s(3, 6, 4, CHAIN);
				b.s(3, 5, 4, HANG_LANTERN);
			}
		}
	}

	/** 登り階段（2マス分の高さ）。d は登る向き。 */
	static void stairs(Grid g, Style s, int cx, int layer, int cz, int d, boolean[] outside, Random r) {
		HallArt a = new HallArt(s);
		Brush b = new Brush(g, cx * 8, layer * 8, cz * 8, 8, 8, 16, d + 2 & 3, false, r);
		b.f(0, 0, 0, 7, 0, 7, a.floor);
		for (int x : new int[] {0, 7}) {
			boolean out = outside[b.dir(x == 0 ? 3 : 1)];
			for (int z = 0; z < 8; z++) for (int y = 1; y < 15; y++) {
				boolean post = z == 0 || z == 7;
				Mat m = post ? a.post : y == 7 || y == 14 ? a.trim : y <= z + 2 ? a.dado : out && (z == 3 || z == 4) && y >= z + 4 && y <= z + 7 ? GLASS : a.wall == GLASS && !out ? a.trim : a.wall;
				b.s(x, y, z, m);
			}
		}
		// 入口の上と、出口の下の壁
		b.f(1, 8, 0, 6, 14, 0, a.wall == GLASS ? a.trim : a.wall);
		b.f(1, 7, 0, 6, 7, 0, a.ceil);
		b.f(1, 6, 0, 6, 6, 0, a.trim);
		b.f(1, 1, 7, 6, 7, 7, a.dado);
		b.f(1, 14, 7, 6, 14, 7, a.trim);
		b.f(0, 15, 0, 7, 15, 7, a.ceil);
		for (int z = 0; z < 8; z++) {
			for (int x = 1; x <= 6; x++) b.s(x, z + 1, z, a.stair, 2);
			if (z > 0) b.f(1, 1, z, 6, z, z, a.dado);
		}
		b.s(1, 11, 2, a.trim);
		b.s(1, 12, 2, LANTERN);
		b.s(6, 13, 5, a.trim);
		b.s(6, 12, 5, HANG_LANTERN);
	}
}
