package amaguri.karakuri.mission;

import static amaguri.karakuri.mission.Mat.*;

import java.util.Random;

/** つなぎ通路の造り（MC非依存）。1升は幅8×奥行8。高さは8、吹き抜けなら16。壁の内側は走って蹴れるよう平らにし、飾りは壁の面と天井際に置く。 */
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

	/**
	 * 1升の開き方（向きは屋敷の向き）。open: 隣の通路へ開く辺 / door: 部屋の扉の辺 / wide: 2升幅の相方の辺 / outside: 外が空いている辺。
	 * high: 上の階まで吹き抜け。upper と outsideUpper はその上半分での open と outside。bare: 柱を抜く角（辺 d と d+1 の間）。
	 */
	record Cell(boolean[] open, boolean[] door, boolean[] wide, boolean[] outside, boolean high, boolean[] upper, boolean[] outsideUpper, boolean[] bare) {}

	static void flat(Grid g, Style s, int cx, int layer, int cz, Cell c, Random r) {
		HallArt a = new HallArt(s);
		int top = c.high ? 15 : 7;
		Brush b = new Brush(g, cx * 8, layer * 8, cz * 8, 8, 8, top + 1, 0, false, r);
		b.f(0, 0, 0, 7, 0, 7, a.floor);
		b.f(0, top, 0, 7, top, 7, a.ceil);
		int[][] corner = {{7, 0}, {7, 7}, {0, 7}, {0, 0}};
		for (int d = 0; d < 4; d++) if (!c.bare[d]) b.f(corner[d][0], 1, corner[d][1], corner[d][0], top - 1, corner[d][1], a.post);
		for (int d = 0; d < 4; d++) {
			Brush w = new Brush(g, cx * 8, layer * 8, cz * 8, 8, 8, top + 1, d, false, r);
			a.wall(w, c.open[d] || c.wide[d], c.door[d], c.outside[d], top, r);
			if (c.high) a.upperWall(w, c.upper[d], c.wide[d], c.outsideUpper[d]);
		}
		boolean ns = c.open[0] && c.open[2] && !c.open[1] && !c.open[3] && !c.door[1] && !c.door[3];
		boolean ew = c.open[1] && c.open[3] && !c.open[0] && !c.open[2] && !c.door[0] && !c.door[2];
		Brush in = new Brush(g, cx * 8, layer * 8, cz * 8, 8, 8, top + 1, ew ? 1 : 0, false, r);
		a.inside(in, ns || ew, c.wide[in.dir(3)], c.wide[in.dir(1)], top, r);
	}

	/** 吹き抜けの上半分の壁。外に面していれば高窓。 */
	private void upperWall(Brush b, boolean open, boolean wide, boolean outside) {
		if (open) {
			if (!wide) b.f(1, 14, 0, 6, 14, 0, trim);
			return;
		}
		Mat m = wall == GLASS && !outside ? trim : wall;
		b.f(1, 7, 0, 6, 7, 0, trim);
		b.f(1, 8, 0, 6, 13, 0, m);
		b.f(1, 14, 0, 6, 14, 0, trim);
		if (style == Style.CLOUDWALK && outside) {
			b.f(1, 7, 0, 6, 13, 0, BARRIER);
			return;
		}
		if (!outside) {
			switch (style) {
				case BOOKS -> b.f(1, 11, 0, 6, 11, 0, DARKWOOD);
				case CONCOURSE, CARRIAGE, POSTERS -> b.f(1, 10, 0, 6, 10, 0, BRASS);
				case PIPES, IRONWALK, SLUICEWAY -> b.f(1, 10, 0, 6, 10, 0, COPPER);
				case FLUE, CARTWAY -> b.f(1, 11, 0, 6, 11, 0, RUST);
				case GALLERY -> b.f(2, 9, 0, 5, 12, 0, ROSEWOOD);
				case ARCADE, CANAL -> b.f(2, 9, 0, 5, 12, 0, dado);
				default -> b.f(3, 9, 0, 4, 12, 0, dado);
			}
			return;
		}
		Mat pane = switch (style) {
			case ARCADE, CLOCKWALK -> SKY;
			case GALLERY, BARRICADE, BARRELS, FLUE, IRONWALK, SLUICEWAY -> AMBER;
			case CARTWAY -> RUBY;
			default -> GLASS;
		};
		b.f(2, 9, 0, 5, 12, 0, pane);
		b.f(3, 13, 0, 4, 13, 0, pane);
	}

	private void wall(Brush b, boolean open, boolean door, boolean outside, int top, Random r) {
		if (open) return;
		b.f(1, 1, 0, 6, 1, 0, dado);
		b.f(1, 2, 0, 6, 5, 0, wall == GLASS && !outside ? trim : wall);
		b.f(1, 6, 0, 6, 6, 0, trim);
		if (door) {
			b.f(1, 1, 0, 6, 5, 0, AIR);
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
				if (style == Style.PERGOLA) for (int x = 1; x <= 6; x += 2) for (int y = top - 2; y > top - 2 - r.nextInt(4); y--) b.s(x, y, 1, VINE, 0);
			}
			case PIPES -> {
				b.f(1, top - 1, 1, 6, top - 1, 1, COPPER_OLD);
				b.f(1, 4, 0, 6, 4, 0, r.nextBoolean() ? COPPER : COPPER_OLD);
				b.s(1 + r.nextInt(6), 4, 0, CHISEL);
			}
			case BARRICADE -> {
				if (outside) b.f(3, 3, 0, 4, 4, 0, AMBER);
				if (r.nextBoolean()) b.s(1, 1, 1, BARREL);
			}
			case CANAL, BARRELS -> {
				b.f(1, top - 1, 1, 6, top - 1, 1, top > 7 ? wall : TOP_STONE);
				if (top > 7) b.f(1, top - 2, 1, 6, top - 2, 1, TOP_STONE);
				// 樽は壁にはめ込む
				if (style == Style.BARRELS && r.nextInt(3) > 0) b.f(2, 1, 0, 5, 2, 0, BARREL);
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
				b.f(1, top - 1, 1, 6, top - 1, 1, top > 7 ? MUD : TOP_SOOT);
				if (top > 7) b.f(1, top - 2, 1, 6, top - 2, 1, TOP_SOOT);
				if (r.nextInt(3) == 0) b.f(3, 2, 0, 4, 3, 0, SHROOM);
			}
			case IRONWALK -> {
				b.f(1, 4, 0, 6, 4, 0, COPPER);
				b.f(1, top - 1, 1, 6, top - 1, 1, RUST);
				b.s(1 + r.nextInt(6), 4, 0, CHISEL);
				if (outside) for (int x = 2; x <= 5; x++) b.f(x, 2, 0, x, 3, 0, x % 2 == 0 ? AMBER : IRONBARS);
			}
			case CARTWAY -> {
				if (outside) b.f(3, 3, 0, 4, 4, 0, RUBY);
				if (r.nextInt(3) == 0) b.f(3, 1, 0, 4, 1, 0, COAL);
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
				b.f(1, top - 1, 1, 6, top - 1, 1, TOP_DARK);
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

	/** 天井から鎖で下げた明かり。吹き抜けでも跳んで頭を打たない高さに留める。 */
	private static void hang(Brush b, int x, int z, int top, Mat lamp) {
		if (top > 7) b.s(x, top - 1, z, CHAIN);
		b.s(x, top > 7 ? top - 2 : top - 1, z, lamp);
	}

	/** b は通路の向きが南北になる筆。left と right は、その側（x=0 と x=7）が2升幅の相方へ開いているか。 */
	private void inside(Brush b, boolean straight, boolean left, boolean right, int top, Random r) {
		boolean wide = left || right;
		int hi = top - 1;
		// 溝は片側の壁ぎわだけ。残りの幅5を走れる
		int gutter = left ? 6 : 1;
		switch (style) {
			case GALLERY -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, RED_CARPET);
				else b.f(2, 1, 2, 5, 1, 5, RED_CARPET);
				b.f(wide && left ? 0 : 1, hi, 3, wide && right ? 7 : 6, hi, 3, BEAM, 1);
				b.s(3, hi - 1, 3, HANG_LANTERN);
			}
			case ARCADE -> {
				b.checker(1, 1, 6, 6, 0, 1, MARBLE, ANDESITE);
				b.f(1, hi, 1, 6, hi, 1, TOP_MARBLE);
				b.f(1, hi, 6, 6, hi, 6, TOP_MARBLE);
				hang(b, 4, 4, top, HANG_LANTERN);
			}
			case BOOKS -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, GREEN_CARPET);
				hang(b, 3, 4, top, HANG_LANTERN);
			}
			case GLASSWAY -> {
				b.f(3, 0, 0, 4, 0, 7, straight ? SPRUCE : PALE);
				b.f(1, hi, 4, 6, hi, 4, BEAM_LIGHT, 1);
				if (!left) b.s(1, hi - 1, 4, HANG_LANTERN);
				if (!right) b.s(6, hi - 1, 4, HANG_LANTERN);
			}
			case PERGOLA -> {
				if (!left) b.f(1, 0, 1, 1, 0, 6, MOSS);
				if (!right) b.f(6, 0, 1, 6, 0, 6, MOSS);
				if (straight) for (int z = 1; z <= 6; z++) for (int x : new int[] {1, 6}) if (r.nextInt(3) > 0 && !(x == 1 ? left : right)) b.s(x, 1, z, new Mat[] {FERN, FLOWER_RED, FLOWER_WHITE}[r.nextInt(3)]);
				hang(b, 4, 4, top, HANG_LANTERN);
			}
			case PIPES -> {
				b.f(3, 0, 1, 4, 0, 6, GRATE);
				b.s(2, top, 3, BULB);
				b.s(5, top, 5, BULB);
				if (straight) b.f(3, hi, 0, 3, hi, 7, COPPER_GREEN);
			}
			case BARRICADE -> {
				hang(b, 4, 6, top, HANG_LANTERN);
				if (!straight || wide || r.nextBoolean()) return;
				// 倒れた梁。低い隙間を滑って抜けるか、端を回る
				b.f(1, 2, 3, 4, 2, 3, TOP_DARK);
				b.f(1, 3, 3, 4, 3, 3, BEAM, 1);
				b.s(1, 1, 3, BARREL);
				b.s(4, 1, 3, FENCE);
			}
			case CANAL -> {
				if (straight) {
					b.f(gutter, 0, 0, gutter, 0, 7, WATER);
					b.f(gutter == 1 ? 2 : 5, 0, 0, gutter == 1 ? 2 : 5, 0, 7, MOSSBRICK);
				}
				hang(b, 4, 4, top, HANG_LANTERN);
			}
			case BARRELS -> {
				hang(b, 4, 2, top, HANG_LANTERN);
				b.f(1, hi, 5, 6, hi, 5, BEAM, 1);
			}
			case CLOCKWALK -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, BLUE_CARPET);
				b.s(2, top, 2, FROG);
				b.s(5, top, 5, FROG);
			}
			case FLUE -> {
				b.s(3, 0, 3, SHROOM);
				b.f(3, 0, 4, 4, 0, 4, GRATE);
				b.s(4, top, 4, BULB);
			}
			case IRONWALK -> {
				b.f(1, hi, 4, 6, hi, 4, IRON);
				b.s(4, hi, 4, BULB);
				b.s(2, top, 2, BULB);
			}
			case CARTWAY -> {
				b.f(1, hi, 1, 6, hi, 1, BEAM_LIGHT, 1);
				b.f(1, hi, 6, 6, hi, 6, BEAM_LIGHT, 1);
				if (straight) for (int z = 0; z < 8; z++) for (int x : new int[] {2, 5}) b.s(x, 1, z, RAILBAR, 0);
				hang(b, 4, 4, top, HANG_LANTERN);
			}
			case SLUICEWAY -> {
				if (straight) {
					// 壁ぎわの湯道。柵ごしに光る
					b.f(gutter, 0, 0, gutter, 0, 7, MOLTEN);
					b.f(gutter, 1, 0, gutter, 1, 7, IRONBARS);
				}
				b.s(4, top, 4, BULB);
			}
			case CONCOURSE -> {
				b.checker(1, 1, 6, 6, 0, 1, TILE, CALCITE);
				b.f(1, hi, 1, 6, hi, 1, TOP_PAINT);
				b.f(1, hi, 6, 6, hi, 6, TOP_PAINT);
				hang(b, 3, 4, top, PEARL);
			}
			case CARRIAGE -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, RED_CARPET);
				b.s(3, top, 3, PEARL);
				b.s(4, top, 3, PEARL);
			}
			case CLOUDWALK -> {
				b.f(2, top, 2, 5, top, 5, GLASS);
				b.f(3, 0, 1, 4, 0, 6, TILE);
				b.s(1, hi - 1, 1, HANG_LANTERN);
				b.s(1, hi, 1, PAINT);
				b.s(6, hi - 1, 6, HANG_LANTERN);
				b.s(6, hi, 6, PAINT);
			}
			case POSTERS -> {
				if (straight) b.f(3, 1, 0, 4, 1, 7, BLUE_CARPET);
				hang(b, 3, 4, top, HANG_LANTERN);
			}
		}
	}

	/** 登り階段（2升分の高さ）。d は登る向き。tall なら下の口が吹き抜けの通路に面し、上まで開く。 */
	static void stairs(Grid g, Style s, int cx, int layer, int cz, int d, boolean[] outside, boolean tall, Random r) {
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
		if (!tall) {
			b.f(1, 8, 0, 6, 14, 0, a.wall == GLASS ? a.trim : a.wall);
			b.f(1, 7, 0, 6, 7, 0, a.ceil);
			b.f(1, 6, 0, 6, 6, 0, a.trim);
		}
		b.f(1, 1, 7, 6, 7, 7, a.dado);
		b.f(1, 14, 7, 6, 14, 7, a.trim);
		b.f(0, 15, 0, 7, 15, 7, a.ceil);
		for (int z = 0; z < 8; z++) {
			for (int x = 1; x <= 6; x++) b.s(x, z + 1, z, a.stair, 2);
			if (z > 0) b.f(1, 1, z, 6, z, z, a.dado);
		}
		b.s(1, 14, 2, HANG_LANTERN);
		b.s(6, 14, 5, HANG_LANTERN);
	}
}
