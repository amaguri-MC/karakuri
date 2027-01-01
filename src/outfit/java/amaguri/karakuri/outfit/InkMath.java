package amaguri.karakuri.outfit;

import net.minecraft.world.phys.Vec3;

/** 墨師と奈落番の数値と計算（純粋関数）。手帳の説明もここを見る。 */
public final class InkMath {
	/** 残りがこれ以下なら、もう一度使うと潜り直す。 */
	public static final int DIVE_AGAIN = 60;

	public static final int DIVE_TICKS = 150;
	public static final double DIVE_SPEED = 1.6;
	public static final double SURFACE_RADIUS = 4;
	public static final int SURFACE_BLIND = 60;

	public static final int HOUND_TICKS = 250, HOUND_DRAW = 10, HOUND_BITE_EVERY = 14;
	public static final double HOUND_RANGE = 25, HOUND_SPEED = 0.42, HOUND_SLOW = 0.4;
	public static final float HOUND_BITE = 9;

	public static final double SPLASH_RADIUS = 4;
	public static final int BLIND_TICKS = 180;

	public static final int DRAGON_DRAW = 12, DRAGON_BLIND = 90;
	public static final double DRAGON_RANGE = 35, DRAGON_RISE = 8, DRAGON_SPEED = 1.5, DRAGON_WIDTH = 2.3, DRAGON_NOISE = 24;
	public static final float DRAGON_DAMAGE = 80;

	public static final int RISER_TICKS = 240, RISER_HEIGHT = 3;
	public static final double RISER_RANGE = 15, RISER_SPEED = 0.5;
	public static final float RISER_DAMAGE = 18;

	public static final int PIT_TICKS = 240, PIT_ARM = 6, PIT_CLOSE = 24;
	public static final double PIT_RANGE = 23, PIT_RADIUS = 2.25;
	public static final float PIT_DAMAGE = 80, PIT_BOSS = 45;

	public static final double SWAP_RANGE = 26;
	public static final int SWAP_AT = 4;

	public static final int FINALE_SHUT = 26, FINALE_OPEN = 44;
	public static final double FINALE_RADIUS = 15, FINALE_NOISE = 24;
	public static final float FINALE_DAMAGE = 76;

	private InkMath() {}

	/** 目がふさがる長さ。班長は6割。親方は鈍る長さとして使う（3分の1）。 */
	public static int blindTicks(int ticks, boolean boss, boolean leader) {
		return boss ? ticks / 3 : leader ? ticks * 3 / 5 : ticks;
	}

	/** 線分 a→b と、x,z に立つ高さ lo〜hi の棒との、だいたいの距離。 */
	public static double away(Vec3 a, Vec3 b, double lo, double hi, double x, double z) {
		Vec3 d = b.subtract(a);
		double flat = d.x * d.x + d.z * d.z;
		double t = flat < 1.0e-9 ? 0 : Math.max(0, Math.min(1, ((x - a.x) * d.x + (z - a.z) * d.z) / flat));
		Vec3 p = a.add(d.scale(t));
		// 真上へ昇る時は、線分の中でいちばん近い高さを使う
		double low = flat < 1.0e-9 ? Math.min(a.y, b.y) : p.y, high = flat < 1.0e-9 ? Math.max(a.y, b.y) : p.y;
		double dy = Math.max(0, Math.max(lo - high, low - hi));
		return Math.sqrt((p.x - x) * (p.x - x) + dy * dy + (p.z - z) * (p.z - z));
	}

	/** 龍の傾き（ラジアン）と昇る高さ、太さの倍率を1つの数に。 */
	public static int packDragon(double pitch, double rise, double wide) {
		return (int) Math.round(Math.max(0, Math.min(3, wide)) * 40) << 24 | (int) Math.round((pitch + 2) * 1000) << 12 | (int) Math.round(Math.max(0, Math.min(40, rise)) * 100);
	}

	public static double dragonPitch(int data) {
		return (data >>> 12 & 4095) / 1000.0 - 2;
	}

	public static double dragonWide(int data) {
		return (data >>> 24) / 40.0;
	}

	public static double dragonRise(int data) {
		return (data & 4095) / 100.0;
	}

	/** せりの形。mask は 3x3 の柱（x+1 + (z+1)*3 の順）、height は高さ。 */
	public static int packRiser(int mask, int height) {
		return mask | height << 9;
	}

	/** 拍子木を打つ tick か。間がだんだん詰まる。 */
	public static boolean clap(int age) {
		return age == 1 || age == 9 || age == 15 || age == 19 || age == 22 || age == 24 || age == FINALE_SHUT;
	}

	/** 照準の床を選んだとみなすか。down は狙いの向きの上下（下が負）、flat は足元からの水平の長さ。 */
	public static boolean aimsFloor(double down, double flat) {
		return down < -0.2 && flat > 1.5;
	}

	/** 柱の i 段目（0が一番下）を置いてよくなる tick。 */
	public static int layerAt(int i) {
		return (int) Math.ceil((i + 1) / RISER_SPEED);
	}
}
