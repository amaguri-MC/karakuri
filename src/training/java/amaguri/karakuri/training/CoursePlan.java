package amaguri.karakuri.training;

import java.util.ArrayList;
import java.util.List;

/**
 * 稽古場「怪盗団の稽古場」の設計図（MC非依存・決定的）。芝居小屋の舞台裏を +Z へ1本道で進む。
 * 座標は人ごとの原点からの相対。床ブロックの高さ f の上（y=f+1）に立つ。
 */
public final class CoursePlan {
	/** 通れる内側は |x| <= HALF。壁は |x| = HALF+1。 */
	public static final int HALF = 5;
	public static final int CEILING = 18;
	private static final int MIN_Y = -8;

	/** 技の寸法。TrainingTests が技の数値と突き合わせる。 */
	public static final int LOW_GAP_DEPTH = 3;
	public static final int BIG_GAP = 9;
	public static final int STEP_UP = 2;
	public static final int SHAFT_RISE = 4;
	public static final int GLIDE_GAP = 14;
	public static final int GLIDE_DROP = 4;
	/** 幕が開く高さ（床の上）。 */
	public static final int CURTAIN = 7;

	public enum Mat {
		AIR, LIGHT,
		FLOOR, FLOOR_DARK, EDGE, PAD, CHALK, CUSHION,
		POST, BEAM, BOARD, CEILING, LOW_SLAB,
		SKY, STAR, MOON, HOUSE_RED, HOUSE_TEAL, HOUSE_PALE, ROOF, WINDOW,
		CURTAIN_RED, CURTAIN_DARK, GILT, PINE,
		FENCE, CHAIN, HANGING_LANTERN, SANDBAG,
		VENT, CONSOLE, GATE, CRATE;

		/** 人が通り抜けられる。 */
		public boolean passable() {
			return this == AIR || this == LIGHT;
		}
	}

	/** 課題。keys は翻訳キーのカンマ区切り。need は達成数。 */
	public enum Lesson {
		RUN("走る", "金の床まで、ダッシュで駆け抜けろ", "key.forward,key.sprint", 1, 22),
		SLIDE("滑り込み", "走りながらしゃがむと滑る。低い梁をくぐれ", "key.sprint,key.sneak", 1, 14),
		BIG_JUMP("大ジャンプ", "滑っている間に跳ぶと遠くへ飛ぶ。谷を越えろ", "key.sprint,key.sneak,key.jump", 1, 28),
		DOUBLE_JUMP("二段ジャンプ", "空中でもう一度跳ぶ。高い台へ上がれ", "key.jump", 1, 16),
		WALL_KICK("壁蹴り", "壁に触れたまま空中で跳ぶと蹴り上がる（3回まで）", "key.jump", 1, 13),
		GLIDE("滑空", "跳んで、もう一度押したまま離さない。長い谷を渡れ", "key.jump", 1, 28),
		SHOOT("狙って撃つ", "構えて撃つ。人形の的を3つ射抜け", "key.karakuri.swap,key.use,key.attack", 3, 16),
		RELOAD("装填", "弾をこめ直せ（満タンなら1発撃ってから）", "key.karakuri.reload", 1, 8),
		COMBO("近接3連", "長押しで近接に持ち替え、間を空けずに3回振れ", "key.karakuri.swap,key.attack", 3, 11),
		HEAVY("ため攻撃", "長く押して離す。盾の人形を打ち崩せ", "key.attack", 1, 11),
		BACKSTAB("背後から一撃", "気づいていない人形は、背後から一撃で止まる", "key.attack", 1, 13),
		SKILL("道具", "道具をどれかひとつ使え（からくり力を使う）", "key.karakuri.ability1,key.karakuri.ability2,key.karakuri.ability3,key.karakuri.ability4", 1, 10),
		CRATE("箱と玉", "葛籠を3つ壊せ。こぼれた玉は体力と力になる", "key.attack", 3, 13),
		VENT("換気口", "格子を叩き壊して、ダクトを抜けろ", "key.attack", 1, 13),
		LOCK("からくり錠", "錠の台を使い、盤を解いて格子を開けろ", "key.use", 1, 9),
		FIGHT("卒業の実戦", "人形5体をすべて止めろ", "key.attack", 5, 22),
		EXIT("出口", "金の床へ。稽古はこれで終わり", "key.forward", 1, 9);

		public final String title;
		public final String text;
		public final String keys;
		public final int need;
		final int length;

		Lesson(String title, String text, String keys, int need, int length) {
			this.title = title;
			this.text = text;
			this.keys = keys;
			this.need = need;
			this.length = length;
		}

		/** 金の床に着けば達成する課題か。 */
		public boolean reachGoal() {
			return ordinal() <= GLIDE.ordinal() || this == VENT || this == EXIT;
		}
	}

	/** 区画。z0〜z1-1 が中、z1 が幕。f0=入口の床、f1=出口の床。 */
	public record Section(int z0, int z1, int f0, int f1) {
		/** やり直しで戻る立ち位置の z（中心）。 */
		public double startZ() {
			return z0 + 1.5;
		}

		/** これより下がったら落ちた。 */
		public double fallY() {
			return Math.min(f0, f1) - 1;
		}

		/** 金の床の手前の端。 */
		public int goalZ() {
			return z1 - 3;
		}
	}

	public record Spot(int x, int y, int z) {}

	private static final List<Section> SECTIONS = layout();
	public static final int LENGTH = SECTIONS.get(SECTIONS.size() - 1).z1() + 1;
	public static final int MIN_X = -HALF - 1, MAX_X = HALF + 1, MIN_Z = -1, MAX_Z = LENGTH, MAX_Y = CEILING;
	public static final int LOW_Y = MIN_Y;
	private static final int SX = MAX_X - MIN_X + 1, SY = MAX_Y - MIN_Y + 1, SZ = MAX_Z - MIN_Z + 1;
	private static final Mat[] BLOCKS = build();

	private CoursePlan() {}

	public static Section section(Lesson l) {
		return SECTIONS.get(l.ordinal());
	}

	public static Mat get(int x, int y, int z) {
		if (x < MIN_X || x > MAX_X || y < MIN_Y || y > MAX_Y || z < MIN_Z || z > MAX_Z) return Mat.AIR;
		return BLOCKS[index(x, y, z)];
	}

	private static int index(int x, int y, int z) {
		return ((y - MIN_Y) * SZ + (z - MIN_Z)) * SX + (x - MIN_X);
	}

	private static List<Section> layout() {
		List<Section> out = new ArrayList<>();
		int z = 0, f = 0;
		for (Lesson l : Lesson.values()) {
			int up = switch (l) {
				case DOUBLE_JUMP -> STEP_UP * 2;
				case WALL_KICK -> SHAFT_RISE;
				case GLIDE -> -GLIDE_DROP;
				default -> 0;
			};
			out.add(new Section(z, z + l.length, f, f + up));
			z += l.length + 1;
			f += up;
		}
		return List.copyOf(out);
	}

	// ---- 区画ごとの置き場所 ----

	/** 幕（錠の区画では格子）。開くと消える。下の段から順。 */
	public static List<Spot> curtain(Lesson l) {
		List<Spot> out = new ArrayList<>();
		Section s = section(l);
		for (int y = s.f1() + 1; y <= s.f1() + CURTAIN; y++)
			for (int x = -HALF + 1; x <= HALF - 1; x++) out.add(new Spot(x, y, s.z1()));
		return out;
	}

	/** 壊す換気口の格子。 */
	public static List<Spot> vent() {
		Section s = section(Lesson.VENT);
		List<Spot> out = new ArrayList<>();
		for (int x = -1; x <= 0; x++)
			for (int y = s.f0() + 1; y <= s.f0() + 2; y++) out.add(new Spot(x, y, s.z0() + 4));
		return out;
	}

	public static List<Spot> crates() {
		Section s = section(Lesson.CRATE);
		return List.of(new Spot(-2, s.f0() + 1, s.z0() + 6), new Spot(0, s.f0() + 1, s.z0() + 8), new Spot(2, s.f0() + 1, s.z0() + 6));
	}

	public static Spot console() {
		Section s = section(Lesson.LOCK);
		return new Spot(2, s.f0() + 1, s.z1() - 3);
	}

	/** 人形の立ち位置（足元）。 */
	public static List<Spot> dolls(Lesson l) {
		Section s = section(l);
		int y = s.f0() + 1, z = s.z0();
		return switch (l) {
			case SHOOT -> List.of(new Spot(-3, y + 1, z + 11), new Spot(0, y + 1, z + 12), new Spot(3, y + 1, z + 11));
			case COMBO, HEAVY -> List.of(new Spot(0, y, z + 6));
			case BACKSTAB -> List.of(new Spot(0, y, z + 8));
			case FIGHT -> List.of(new Spot(-3, y, z + 11), new Spot(3, y, z + 11), new Spot(0, y, z + 14),
				new Spot(-3, y, z + 17), new Spot(3, y, z + 17));
			default -> List.of();
		};
	}

	/** 的の手前の柵の z。達成すると柵が消える。 */
	public static int fenceZ() {
		return section(Lesson.SHOOT).z0() + 6;
	}

	public static List<Spot> fence() {
		List<Spot> out = new ArrayList<>();
		int y = section(Lesson.SHOOT).f0() + 1;
		for (int x = -HALF; x <= HALF; x++) out.add(new Spot(x, y, fenceZ()));
		return out;
	}

	// ---- 建てる ----

	private static void put(Mat[] b, int x, int y, int z, Mat m) {
		b[index(x, y, z)] = m;
	}

	private static void fill(Mat[] b, int x1, int y1, int z1, int x2, int y2, int z2, Mat m) {
		for (int y = y1; y <= y2; y++)
			for (int z = z1; z <= z2; z++)
				for (int x = x1; x <= x2; x++) put(b, x, y, z, m);
	}

	private static Mat[] build() {
		Mat[] b = new Mat[SX * SY * SZ];
		java.util.Arrays.fill(b, Mat.AIR);
		// 前後の壁と天井
		fill(b, MIN_X, MIN_Y, -1, MAX_X, CEILING, -1, Mat.BOARD);
		fill(b, MIN_X, MIN_Y, MAX_Z, MAX_X, CEILING, MAX_Z, Mat.BOARD);
		fill(b, MIN_X, CEILING, 0, MAX_X, CEILING, MAX_Z, Mat.CEILING);
		for (Lesson l : Lesson.values()) {
			Section s = section(l);
			room(b, s);
			features(b, l, s);
			gate(b, l, s);
			wings(b, l, s);
		}
		lights(b);
		return b;
	}

	/** 平らな床と、書き割りの町並みの壁。 */
	private static void room(Mat[] b, Section s) {
		floor(b, s.z0(), s.z1(), s.f0());
		for (int z = s.z0(); z <= s.z1(); z++)
			for (int side : new int[] {MIN_X, MAX_X})
				for (int y = MIN_Y; y < CEILING; y++) put(b, side, y, z, backdrop(z, y - Math.min(s.f0(), s.f1()), side));
		// 舞台の上の梁と、吊り綱・砂袋
		for (int z = s.z0() + 3; z < s.z1(); z += 6) {
			fill(b, -HALF, CEILING - 2, z, HALF, CEILING - 2, z, Mat.BEAM);
			int x = (z / 6) % 2 == 0 ? -HALF + 1 : HALF - 1;
			for (int y = CEILING - 5; y < CEILING - 2; y++) put(b, x, y, z, Mat.CHAIN);
			put(b, x, CEILING - 6, z, Mat.SANDBAG);
		}
	}

	/** 壁の絵。木組みの柱の間に、月夜の町。 */
	private static Mat backdrop(int z, int h, int side) {
		int u = Math.floorMod(z + (side > 0 ? 3 : 0), 24);
		if (z % 6 == 0) return Mat.POST;
		if (h <= 0) return Mat.BOARD;
		int house = Math.floorMod(z / 6 * 5 + (side > 0 ? 2 : 0), 3);
		int eave = 3 + house + Math.floorMod(z / 6, 2);
		// 屋根は柱の間の中央が高い山形
		int peak = eave + 3 - Math.abs(Math.floorMod(z, 6) - 3);
		if (h <= eave) {
			if ((h == 2 || h == 5) && (z % 6 == 2 || z % 6 == 4)) return Mat.WINDOW;
			return house == 0 ? Mat.HOUSE_RED : house == 1 ? Mat.HOUSE_TEAL : Mat.HOUSE_PALE;
		}
		if (h <= peak) return Mat.ROOF;
		if (h == 12) return Mat.BEAM;
		if (u >= 9 && u <= 10 && h >= 10 && h <= 11) return Mat.MOON;
		return Math.floorMod(z * 7 + h * 13, 29) == 0 ? Mat.STAR : Mat.SKY;
	}

	/** z0〜z1 の床を高さ f に敷く（下は舞台の木組みで埋める）。 */
	private static void floor(Mat[] b, int z0, int z1, int f) {
		for (int z = z0; z <= z1; z++)
			for (int x = -HALF; x <= HALF; x++) {
				fill(b, x, MIN_Y, z, x, f - 1, z, x % 5 == 0 && z % 4 == 0 ? Mat.POST : Mat.BOARD);
				put(b, x, f, z, Math.abs(x) == HALF ? Mat.EDGE : (x + 100) % 3 == 0 ? Mat.FLOOR_DARK : Mat.FLOOR);
			}
	}

	/** 床を抜いて谷にする。底には受け布。 */
	private static void pit(Mat[] b, int z0, int z1, int f) {
		fill(b, -HALF, MIN_Y + 1, z0, HALF, f + 8, z1, Mat.AIR);
		fill(b, -HALF, MIN_Y, z0, HALF, MIN_Y, z1, Mat.CUSHION);
	}

	private static void features(Mat[] b, Lesson l, Section s) {
		int z = s.z0(), f = s.f0();
		switch (l) {
			case RUN -> {
				for (int i = 3; i < 16; i += 4) chevron(b, f, z + i);
			}
			case SLIDE -> {
				chevron(b, f, z + 3);
				for (int zz = z + 7; zz < z + 7 + LOW_GAP_DEPTH; zz++) {
					fill(b, -HALF, f + 2, zz, HALF, f + 2, zz, Mat.LOW_SLAB);
					fill(b, -HALF, f + 3, zz, HALF, CEILING - 1, zz, zz == z + 7 ? Mat.CURTAIN_DARK : Mat.BOARD);
					fill(b, -HALF, f + 3, zz, HALF, f + 3, zz, Mat.BEAM);
				}
			}
			case BIG_JUMP -> {
				int lip = z + 11;
				pit(b, lip, lip + BIG_GAP - 1, f);
				// 踏み切りと着地の縁
				fill(b, -HALF, f, lip - 1, HALF, f, lip - 1, Mat.EDGE);
				fill(b, -HALF, f, lip + BIG_GAP, HALF, f, lip + BIG_GAP, Mat.EDGE);
				chevron(b, f, z + 3);
				chevron(b, f, z + 7);
			}
			case DOUBLE_JUMP -> {
				floor(b, z + 5, z + 9, f + STEP_UP);
				floor(b, z + 10, s.z1(), f + STEP_UP * 2);
				fill(b, -HALF, f + STEP_UP, z + 5, HALF, f + STEP_UP, z + 5, Mat.EDGE);
				fill(b, -HALF, f + STEP_UP * 2, z + 10, HALF, f + STEP_UP * 2, z + 10, Mat.EDGE);
			}
			case WALL_KICK -> {
				// 3×3の縦穴。手前は鴨居が後ろの壁になる
				for (int side : new int[] {-1, 1}) {
					int a = side < 0 ? -HALF : 2, c = side < 0 ? -2 : HALF;
					fill(b, a, f + 1, z + 3, c, CEILING - 1, z + 7, Mat.BOARD);
					fill(b, side * 2, f + 1, z + 3, side * 2, f + SHAFT_RISE + 5, z + 7, Mat.POST);
				}
				// 手前の面は塔の書き割り。縦穴の中は蹴る高さの目印に真鍮の帯
				for (int y = f + 1; y <= f + 14; y++)
					for (int x = -HALF + 1; x <= HALF - 1; x++)
						if (Math.abs(x) >= 3) put(b, x, y, z + 3, y % 4 == 2 && Math.abs(x) == 3 ? Mat.WINDOW : y % 4 == 0 ? Mat.ROOF : Mat.HOUSE_TEAL);
				for (int y = f + 2; y <= f + SHAFT_RISE + 4; y += 2)
					for (int side : new int[] {-2, 2}) fill(b, side, y, z + 4, side, y, z + 6, Mat.EDGE);
				fill(b, -1, f + 4, z + 3, 1, CEILING - 1, z + 3, Mat.BOARD);
				fill(b, -1, f + 4, z + 3, 1, f + 4, z + 3, Mat.GILT);
				floor(b, z + 7, s.z1(), f + SHAFT_RISE);
				for (int side : new int[] {-1, 1}) fill(b, side * 2, f + 1, z + 7, side * 2, f + SHAFT_RISE, z + 7, Mat.POST);
				fill(b, -1, f + SHAFT_RISE, z + 7, 1, f + SHAFT_RISE, z + 7, Mat.GILT);
				// 出口の面に上向きの矢羽根
				put(b, 0, f + 3, z + 7, Mat.CHALK);
				put(b, -1, f + 2, z + 7, Mat.CHALK);
				put(b, 1, f + 2, z + 7, Mat.CHALK);
				put(b, 0, f + SHAFT_RISE + 6, z + 6, Mat.HANGING_LANTERN);
				put(b, 0, f + SHAFT_RISE + 7, z + 6, Mat.CHAIN);
			}
			case GLIDE -> {
				int lip = z + 7;
				pit(b, lip, lip + GLIDE_GAP - 1, f);
				fill(b, -HALF, f, lip - 1, HALF, f, lip - 1, Mat.EDGE);
				fill(b, -HALF, s.f1() + 1, lip + GLIDE_GAP, HALF, f + 4, s.z1(), Mat.AIR);
				floor(b, lip + GLIDE_GAP, s.z1(), s.f1());
				fill(b, -HALF, s.f1(), lip + GLIDE_GAP, HALF, s.f1(), lip + GLIDE_GAP, Mat.EDGE);
				chevron(b, f, z + 2);
			}
			case SHOOT -> {
				for (Spot p : fence()) put(b, p.x(), p.y(), p.z(), Mat.FENCE);
				for (Spot p : dolls(l)) put(b, p.x(), p.y() - 1, p.z(), Mat.SANDBAG);
			}
			case VENT -> {
				for (int zz = z + 4; zz <= z + 8; zz++) {
					fill(b, -HALF, f + 1, zz, HALF, CEILING - 1, zz, Mat.BOARD);
					fill(b, -1, f + 1, zz, 0, f + 2, zz, Mat.AIR);
				}
				// 壁の面は館の書き割り
				for (int y = f + 1; y <= f + 10; y++)
					for (int x = -HALF; x <= HALF; x++)
						if (x < -2 || x > 1 || y > f + 3)
							put(b, x, y, z + 4, y > f + 7 ? Mat.ROOF : (y - f) % 3 == 2 && Math.floorMod(x, 3) == 0 ? Mat.WINDOW : Mat.HOUSE_RED);
				fill(b, -2, f + 3, z + 4, 1, f + 3, z + 4, Mat.EDGE);
				for (int y = f + 1; y <= f + 2; y++) {
					put(b, -2, y, z + 4, Mat.EDGE);
					put(b, 1, y, z + 4, Mat.EDGE);
				}
				for (Spot p : vent()) put(b, p.x(), p.y(), p.z(), Mat.VENT);
				put(b, -1, f + 2, z + 6, Mat.LIGHT);
			}
			case CRATE -> {
				for (Spot p : crates()) put(b, p.x(), p.y(), p.z(), Mat.CRATE);
			}
			case LOCK -> {
				Spot c = console();
				put(b, c.x(), c.y(), c.z(), Mat.CONSOLE);
				put(b, c.x(), c.y() - 1, c.z(), Mat.PAD);
			}
			case FIGHT -> {
				for (int side : new int[] {-1, 1}) {
					fill(b, side * 4, f + 1, z + 8, side * 4, f + 3, z + 8, Mat.POST);
					fill(b, side * 4, f + 1, z + 19, side * 4, f + 3, z + 19, Mat.POST);
					put(b, side * 2, f + 1, z + 13, Mat.SANDBAG);
				}
			}
			default -> {}
		}
		if (l.reachGoal()) {
			// 金の床（床を作り直した後に敷く）
			for (int zz = s.goalZ(); zz < s.z1(); zz++)
				for (int x = -2; x <= 2; x++) put(b, x, s.f1(), zz, Mat.PAD);
		}
	}

	/** 舞台の袖の切り出し（松と塔を交互に）。端の列だけに立てる。 */
	private static void wings(Mat[] b, Lesson l, Section s) {
		for (int z = s.z0() + 2; z < s.z1() - 3; z += 6) {
			boolean tree = (z / 6 + l.ordinal()) % 2 == 0;
			for (int side : new int[] {-HALF, HALF}) {
				// 床のある所だけ（谷や段の途中には立てない）
				int f = s.f0();
				if (b[index(side, f, z)] == Mat.AIR || b[index(side, f + 1, z)] != Mat.AIR || b[index(side, f + 5, z)] != Mat.AIR) continue;
				for (int y = 1; y <= 5; y++) {
					put(b, side, f + y, z, tree ? (y == 1 ? Mat.POST : Mat.PINE) : y == 5 ? Mat.ROOF : y == 3 ? Mat.WINDOW : Mat.HOUSE_PALE);
					boolean wide = tree ? y == 2 || y == 4 : y == 5;
					if (wide && b[index(side, f + y, z + 1)] == Mat.AIR) put(b, side, f + y, z + 1, tree ? Mat.PINE : Mat.ROOF);
				}
			}
		}
	}

	/** 床の矢羽根（進む向き）。 */
	private static void chevron(Mat[] b, int f, int z) {
		put(b, 0, f, z + 1, Mat.CHALK);
		put(b, -1, f, z, Mat.CHALK);
		put(b, 1, f, z, Mat.CHALK);
	}

	/** 区画の終わりの額縁と幕。開くのは curtain() のマスだけ。 */
	private static void gate(Mat[] b, Lesson l, Section s) {
		int z = s.z1(), f = s.f1();
		if (l == Lesson.EXIT) {
			fill(b, -HALF, f + 1, z, HALF, CEILING - 1, z, Mat.CURTAIN_DARK);
			fill(b, -2, f + 1, z, 2, f + 4, z, Mat.GILT);
			fill(b, -1, f + 1, z, 1, f + 3, z, Mat.WINDOW);
			return;
		}
		fill(b, -HALF, f + 1, z, HALF, CEILING - 1, z, Mat.CURTAIN_DARK);
		for (int side : new int[] {-HALF, HALF}) fill(b, side, f + 1, z, side, f + CURTAIN + 1, z, Mat.GILT);
		fill(b, -HALF, f + CURTAIN + 1, z, HALF, f + CURTAIN + 1, z, Mat.GILT);
		for (Spot p : curtain(l)) put(b, p.x(), p.y(), p.z(), l == Lesson.LOCK ? Mat.GATE : p.x() % 2 == 0 ? Mat.CURTAIN_RED : Mat.CURTAIN_DARK);
	}

	private static void lights(Mat[] b) {
		for (Section s : SECTIONS) {
			for (int z = s.z0() + 1; z < s.z1(); z += 4)
				for (int x : new int[] {-3, 3})
					for (int y : new int[] {Math.max(s.f0(), s.f1()) + 5, Math.min(s.f0(), s.f1()) + 3}) {
						if (y < CEILING && b[index(x, y, z)] == Mat.AIR) put(b, x, y, z, Mat.LIGHT);
					}
			// 吊りランタン
			for (int x : new int[] {-HALF, HALF}) {
				int y = Math.max(s.f0(), s.f1()) + 5;
				if (y + 1 < CEILING && b[index(x, y, s.z1() - 1)] == Mat.AIR) {
					put(b, x, y, s.z1() - 1, Mat.HANGING_LANTERN);
					put(b, x, y + 1, s.z1() - 1, Mat.BEAM);
				}
			}
		}
	}
}
