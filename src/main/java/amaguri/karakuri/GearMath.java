package amaguri.karakuri;

import java.util.List;

/** 歯車盤の計算（MC非依存の純粋関数）。 */
public final class GearMath {
	/** 盤のマス。左上が 0,0（0.6.0 までの 4×4 はそのまま左上に収まる）。 */
	public static final int BOARD_W = 6, BOARD_H = 5;
	public static final int MAX_LEVEL = 5;
	private static final int[] OIL = {10, 20, 40, 80};

	private GearMath() {}

	/** level から次へ上げる油。最大なら -1。 */
	public static int oilFor(int level) {
		return level < 1 || level >= MAX_LEVEL ? -1 : OIL[level - 1];
	}

	public static int usedPower(List<Gear> gears) {
		int n = 0;
		for (Gear g : gears) if (g.placed()) n += g.kind().cost;
		return n;
	}

	private static boolean overlap(Gear a, Gear b) {
		return a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h();
	}

	/** candidate（置く先の座標入り）をはめられるか。同じ uid の古い位置は無視する。 */
	public static boolean canPlace(List<Gear> gears, Gear candidate, int power) {
		if (!candidate.placed() || candidate.x() + candidate.w() > BOARD_W || candidate.y() + candidate.h() > BOARD_H) return false;
		int used = candidate.kind().cost;
		for (Gear g : gears) {
			if (!g.placed() || g.uid() == candidate.uid()) continue;
			if (g.kind() == candidate.kind() || overlap(g, candidate)) return false;
			used += g.kind().cost;
		}
		return used <= power;
	}

	/** 辺で接しているか。 */
	public static boolean touching(Gear a, Gear b) {
		boolean spanX = a.x() < b.x() + b.w() && b.x() < a.x() + a.w();
		boolean spanY = a.y() < b.y() + b.h() && b.y() < a.y() + a.h();
		return spanY && (a.x() + a.w() == b.x() || b.x() + b.w() == a.x())
			|| spanX && (a.y() + a.h() == b.y() || b.y() + b.h() == a.y());
	}

	/** 噛み合いボーナス 0〜0.3。 */
	public static double mesh(List<Gear> gears, Gear g) {
		if (!g.placed() || g.kind().wild()) return 0;
		int n = 0;
		for (Gear o : gears) if (o.uid() != g.uid() && o.placed() && o.kind().meshes(g.kind()) && touching(o, g)) n++;
		return Math.min(0.3, n * 0.1);
	}

	/** 1つの効果の、レベルと噛み合いを入れた増減。 */
	public static double value(GearType kind, double base, int level, double mesh) {
		return kind.wild() ? base : base * (1 + 0.25 * (level - 1)) * (1 + mesh);
	}

	/** 道具を使うのに要るからくり力。0 にはならず、上限より高くて使えなくなることもない。 */
	public static int cost(int base, double mult, double max) {
		return (int) Math.max(1, Math.min(Math.floor(max), Math.round(base * mult)));
	}

	/** 値の倍率（変化なし=1）。 */
	public static double stat(List<Gear> gears, Stat stat) {
		double v = 1;
		for (Gear g : gears) {
			Double e = g.placed() ? g.kind().effects.get(stat) : null;
			if (e == null) continue;
			v += value(g.kind(), e, g.level(), mesh(gears, g));
		}
		return stat.clamp(v);
	}
}
