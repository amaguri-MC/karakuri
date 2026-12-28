package amaguri.karakuri.mission;

/** 屋敷の素材（MC非依存）。見た目への対応は MansionBuilder。 */
public enum Mat {
	AIR(Form.OPEN, 0, 0),
	// 床と壁
	SPRUCE(Form.FULL, 0, 0x73552F), DARKWOOD(Form.FULL, 0, 0x432B14), PALE(Form.FULL, 0, 0xC5B47B), PARQUET(Form.FULL, 0, 0xA2834F),
	MARBLE(Form.FULL, 0, 0xECE6DF), ANDESITE(Form.FULL, 0, 0x848785), BLACKTILE(Form.FULL, 0, 0x35313A), PLASTER(Form.FULL, 0, 0xDFD6AA),
	ROSEWOOD(Form.FULL, 0, 0x763631), TEAL(Form.FULL, 0, 0x335B4B), NAVY(Form.FULL, 0, 0x2C2E8F), BRICK(Form.FULL, 0, 0x966153),
	STONEBRICK(Form.FULL, 0, 0x7A7A7A), MOSSBRICK(Form.FULL, 0, 0x73796A), DEEPBRICK(Form.FULL, 0, 0x464647), DEEPTILE(Form.FULL, 0, 0x363637),
	TUFF(Form.FULL, 0, 0x62675F), COPPER(Form.FULL, 0, 0xBF6A50), COPPER_OLD(Form.FULL, 0, 0x6D916B), COPPER_GREEN(Form.FULL, 0, 0x4F997E),
	CHISEL(Form.FULL, 0, 0xB8644A), GRATE(Form.GLASS, 0, 0xC36C54), BRASS(Form.FULL, 0, 0xF5CC3C), GILT(Form.FULL, 0, 0xC1AD50),
	IRON(Form.FULL, 0, 0xDCDCDC), SMOOTH(Form.FULL, 0, 0x9E9E9E), PILLAR(Form.FULL, 0, 0x5E4A32), PILLAR_PALE(Form.FULL, 0, 0xEBE5DD),
	BEAM(Form.FULL, 0, 0x4A3A24), BEAM_LIGHT(Form.FULL, 0, 0x745A36), SHELF(Form.FULL, 0, 0x755F3B),
	GLASS(Form.GLASS, 0, 0xCFE6EA), AMBER(Form.GLASS, 0, 0xD87F33), RUBY(Form.GLASS, 0, 0x993333), SKY(Form.GLASS, 0, 0x6699D8), JADE(Form.GLASS, 0, 0x7FCC19),
	MOSS(Form.FULL, 0, 0x596E2D), SOIL(Form.FULL, 0, 0x866043), GRASS(Form.FULL, 0, 0x6A9A40), LEAF(Form.GLASS, 0, 0x5A732C), BLOSSOM(Form.GLASS, 0, 0x8B6F7B),
	TRUNK(Form.FULL, 0, 0x55441A), PETAL_RED(Form.FULL, 0, 0xA12722), PETAL_PINK(Form.FULL, 0, 0xED8DAC), WHITE(Form.FULL, 0, 0xE9ECEC), GREEN(Form.FULL, 0, 0x546D1B),
	BLUE(Form.FULL, 0, 0x35399D), BLACK(Form.FULL, 0, 0x141519), CRIMSON(Form.FULL, 0, 0x7A1F1F),
	// 鋳造所
	SOOT(Form.FULL, 0, 0x302B32), MUD(Form.FULL, 0, 0x89674F), CINDER(Form.FULL, 0, 0x48484E), SAND(Form.FULL, 0, 0xB5621F), COAL(Form.FULL, 0, 0x17171A), RUST(Form.FULL, 0, 0x9B7A65), GIRDER(Form.FULL, 0, 0x63636A),
	// 停車場
	TILE(Form.FULL, 0, 0xEBE5DE), ENAMEL(Form.FULL, 0, 0xCFD5D6), PAINT(Form.FULL, 0, 0x2B6963), OLIVE(Form.FULL, 0, 0x495B24), BALLAST(Form.FULL, 0, 0x888889), CALCITE(Form.FULL, 0, 0xDFE0DC),
	/** 溶けた真鍮。触れると熱い（安全な所へ戻す）。 */
	MOLTEN(Form.PIT, 15, 0xF6951E),
	/** 雲海。すり抜けて落ちる（安全な所へ戻す）。 */
	CLOUD(Form.PIT, 0, 0xF6F9FC),
	/** 向きへ運ぶ送り帯。 */
	BELT(Form.FULL, 0, 0x3A3430),
	/** 低い線路（向きに長い）。 */
	RAILBAR(Form.OPEN, 0, 0xA9ADB3),
	/** 風や昇降台の通り道。目に見えず、すり抜ける（宙に浮いた人を「飛行」と誤認させないための印）。 */
	DRAFT(Form.OPEN, 0, 0),
	// 段差
	ST_DARK(Form.STAIR, 0, 0x4A3018), ST_MARBLE(Form.STAIR, 0, 0xE6E0D8), ST_STONE(Form.STAIR, 0, 0x7A7A7A), ST_COPPER(Form.STAIR, 0, 0xBF6A50), ST_DEEP(Form.STAIR, 0, 0x3C3C3D), ST_SOOT(Form.STAIR, 0, 0x302B32), ST_PAINT(Form.STAIR, 0, 0x2B6963),
	SL_DARK(Form.SLAB, 0, 0x432B14), SL_MARBLE(Form.SLAB, 0, 0xECE6DF), SL_STONE(Form.SLAB, 0, 0x7A7A7A), SL_COPPER(Form.SLAB, 0, 0xBF6A50), SL_SOOT(Form.SLAB, 0, 0x302B32), SL_PAINT(Form.SLAB, 0, 0x2B6963),
	TOP_DARK(Form.TOP, 0, 0x432B14), TOP_MARBLE(Form.TOP, 0, 0xECE6DF), TOP_STONE(Form.TOP, 0, 0x7A7A7A), TOP_COPPER(Form.TOP, 0, 0xBF6A50), TOP_SOOT(Form.TOP, 0, 0x302B32), TOP_PAINT(Form.TOP, 0, 0x2B6963),
	// 薄い物
	RED_CARPET(Form.OPEN, 0, 0xA12722), GOLD_CARPET(Form.OPEN, 0, 0xF8C527), GREEN_CARPET(Form.OPEN, 0, 0x546D1B), BLUE_CARPET(Form.OPEN, 0, 0x35399D), MOSS_CARPET(Form.OPEN, 0, 0x596E2D),
	FENCE(Form.THIN, 0, 0x432B14), BARS(Form.THIN, 0, 0xB9674F), CHAIN(Form.THIN, 0, 0x3E4453), PANE(Form.THIN, 0, 0xCFE6EA), IRONBARS(Form.THIN, 0, 0x888B88),
	VINE(Form.OPEN, 0, 0x4C7A2A), FERN(Form.OPEN, 0, 0x6B8F44), FLOWER_RED(Form.OPEN, 0, 0xC23B22), FLOWER_BLUE(Form.OPEN, 0, 0x4169B0), FLOWER_WHITE(Form.OPEN, 0, 0xD8DDE0),
	WATER(Form.WATER, 0, 0x3F76E4), LILY(Form.OPEN, 0, 0x208030), LADDER(Form.LADDER, 0, 0x7C6137),
	// 明かり
	LANTERN(Form.THIN, 15, 0xF2B75A), HANG_LANTERN(Form.THIN, 15, 0xF2B75A), SEA(Form.FULL, 15, 0xACC8BE), BULB(Form.FULL, 15, 0xF0A860), CANDLES(Form.OPEN, 9, 0xF6E2B0),
	ROD(Form.THIN, 14, 0xF5EFE4), SHROOM(Form.FULL, 15, 0xF09248), FROG(Form.FULL, 15, 0xF9E9B2), PEARL(Form.FULL, 15, 0xF5F0EF), LIGHT(Form.OPEN, 13, 0),
	// 家具
	BARREL(Form.FULL, 0, 0x86643A), HAY(Form.FULL, 0, 0xA68B0C), TABLE(Form.FULL, 0, 0x3A2A2C), FURNACE(Form.FULL, 13, 0x6B6A6B), CAULDRON(Form.THIN, 0, 0x4A494A),
	PICTURE_SKY(Form.FULL, 0, 0x5EA4D0), PICTURE_RED(Form.FULL, 0, 0xB53C35), PICTURE_GOLD(Form.FULL, 0, 0xEAC058), PICTURE_GREEN(Form.FULL, 0, 0x758E43),
	// 仕掛け
	/** 光る床（踏むと警報）。 */
	GLOW(Form.FULL, 15, 0xBFF7E8),
	/** 光る前の合図。 */
	GLOW_SOON(Form.FULL, 0, 0xE0A23A),
	GLOW_OFF(Form.FULL, 0, 0x4C5A5A),
	/** 見えない壁（中庭の空をふさぐ）。 */
	BARRIER(Form.GLASS, 0, 0),
	VENT(Form.THIN, 0, 0x8E8E94), GATE(Form.THIN, 0, 0xE2B84A), CONSOLE(Form.THIN, 7, 0xE8B64C), CHEST(Form.THIN, 0, 0xA5722A), FOOTHOLD(Form.FULL, 0, 0xE0A070), EXIT(Form.FULL, 0, 0xFFD94A),
	// 壊せる箱（loot 担当のブロック）
	LOOT_CRATE(Form.THIN, 0, 0xB98A4A), LOOT_BARREL(Form.THIN, 0, 0xC9743C), LOOT_LOCKER(Form.THIN, 0, 0x8C5A36),
	/** 薬棚の上半分（下を置く時に一緒に置かれる）。 */
	LOCKER_TOP(Form.THIN, 0, 0x8C5A36);

	/** PIT は落ちたら戻される所。歩けず、上にも立てない扱い。 */
	enum Form { OPEN, FULL, GLASS, STAIR, SLAB, TOP, THIN, WATER, LADDER, PIT }

	private static final Mat[] ALL = values();

	final Form form;
	final int light;
	/** 確認用の絵の色。 */
	final int color;

	Mat(Form form, int light, int color) {
		this.form = form;
		this.light = light;
		this.color = color;
	}

	static Mat of(int ordinal) {
		return ALL[ordinal];
	}

	/** 人が通り抜けられる。 */
	public boolean passable() {
		return form == Form.OPEN || form == Form.WATER || form == Form.LADDER;
	}

	/** 上に立てる。 */
	public boolean standable() {
		return form == Form.FULL || form == Form.GLASS || form == Form.STAIR || form == Form.SLAB || form == Form.TOP;
	}

	/** 光を止める。 */
	boolean opaque() {
		return form == Form.FULL;
	}
}
