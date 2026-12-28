package amaguri.karakuri.outfit;

import net.minecraft.world.phys.Vec3;

/** 墨師と奈落番の数値と計算（純粋関数）。手帳の説明もここを見る。 */
public final class InkMath {
	public static final int DIVE_TICKS = 100;
	public static final double DIVE_SPEED = 1.5;
	public static final double SURFACE_RADIUS = 3;
	public static final int SURFACE_BLIND = 40;

	public static final int HOUND_TICKS = 170, HOUND_DRAW = 10, HOUND_BITE_EVERY = 14;
	public static final double HOUND_RANGE = 20, HOUND_SPEED = 0.42, HOUND_SLOW = 0.5;
	public static final float HOUND_BITE = 6;

	public static final double SPLASH_RADIUS = 3;
	public static final int BLIND_TICKS = 120;

	public static final int DRAGON_DRAW = 12, DRAGON_BLIND = 60;
	public static final double DRAGON_RANGE = 28, DRAGON_RISE = 8, DRAGON_SPEED = 1.5, DRAGON_WIDTH = 1.8, DRAGON_NOISE = 24;
	public static final float DRAGON_DAMAGE = 46;

	public static final int RISER_TICKS = 160, RISER_HEIGHT = 3;
	public static final double RISER_RANGE = 12, RISER_SPEED = 0.5;
	public static final float RISER_DAMAGE = 10;

	public static final int PIT_TICKS = 160, PIT_ARM = 6, PIT_CLOSE = 24;
	public static final double PIT_RANGE = 18, PIT_RADIUS = 1.8;
	public static final float PIT_DAMAGE = 50, PIT_BOSS = 25;

	public static final double SWAP_RANGE = 20;
	public static final int SWAP_AT = 4;

	public static final int FINALE_SHUT = 26, FINALE_OPEN = 44;
	public static final double FINALE_RADIUS = 12, FINALE_NOISE = 24;
	public static final float FINALE_DAMAGE = 44;

	private InkMath() {}

	/** 目がふさがる長さ。班長は半分。親方は鈍る長さとして使う（3分の1）。 */
	public static int blindTicks(int ticks, boolean boss, boolean leader) {
		return boss ? ticks / 3 : leader ? ticks / 2 : ticks;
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

	/** 龍の傾き（ラジアン）と昇る高さを1つの数に。 */
	public static int packDragon(double pitch, double rise) {
		return (int) Math.round((pitch + 2) * 1000) << 12 | (int) Math.round(Math.max(0, Math.min(40, rise)) * 100);
	}

	public static double dragonPitch(int data) {
		return (data >>> 12) / 1000.0 - 2;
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

	/** 柱の i 段目（0が一番下）を置いてよくなる tick。 */
	public static int layerAt(int i) {
		return (int) Math.ceil((i + 1) / RISER_SPEED);
	}
}
