package amaguri.karakuri.hack;

import java.util.Random;

/** からくり錠の盤（純粋な計算）。同じ seed と level なら、サーバーと画面で同じ盤になる。 */
public abstract class HackBoard {
	public static final int GEARS = 0;
	public static final int SHADOW = 1;

	public static int kindFor(long seed) {
		long z = (seed ^ (seed >>> 33)) * 0xff51afd7ed558ccdL;
		z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return (int) ((z >>> 40) & 1);
	}

	public static int clampLevel(int level) {
		return Math.max(1, Math.min(3, level));
	}

	/** 制限時間（tick）。 */
	public static int limitTicks(int level) {
		return (20 + clampLevel(level) * 10) * 20;
	}

	public static HackBoard create(long seed, int level) {
		return create(seed, level, kindFor(seed));
	}

	public static HackBoard create(long seed, int level, int kind) {
		int l = clampLevel(level);
		Random r = new Random(seed * 31 + l);
		return kind == GEARS ? new GearBoard(r, l) : new ShadowBoard(r, l);
	}

	public final int level;

	HackBoard(int level) {
		this.level = level;
	}

	public abstract int kind();

	/** 1手。範囲外や何も変わらない手は false（盤はそのまま）。 */
	public abstract boolean apply(int move);

	public abstract boolean solved();

	/** 今の状態から解くための最短の手順。 */
	public abstract int[] solve();
}
