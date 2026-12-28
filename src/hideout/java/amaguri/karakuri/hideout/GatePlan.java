package amaguri.karakuri.hideout;

import java.util.ArrayList;
import java.util.List;

/**
 * 操り座敷のからくり扉の設計と動き（MC非依存・決定的）。座標は HideoutPlan と同じ原点。
 * 開き具合 p は 0（閉）〜LENGTH（開）。歯車錠が回る→左右の板が引く→上下の歯が抜ける、の順。閉じる時は逆。
 */
public final class GatePlan {
	/** 開き切るまでの tick。 */
	public static final int LENGTH = 26;
	/** これ以上開いたら通れる。 */
	public static final int PASS = 21;
	/** 人が離れてから閉じ始めるまでの tick。 */
	public static final int HOLD = 15;
	/** 開口部のマス（両端を含む）。 */
	public static final int X1 = -2, X2 = 2, Y1 = 1, Y2 = 5, Z1 = -4, Z2 = -3;
	private static final double MID_X = 0.5, MID_Y = 3.5, MID_Z = -3.0;

	public enum Skin { WOOD, METAL, TRIM, GOLD, GEAR }

	/**
	 * 部品1つ。(x,y,z) は閉じている時の中心、(w,h,d) は大きさ（GEAR は w が半径、d が厚み、h は使わない）。
	 * from〜to の間に (slideX,slideY) だけ動き、spinFrom〜spinTo の間に spin 度回る。sideways の歯車は軸が東西。
	 */
	public record Part(Skin skin, double x, double y, double z, double w, double h, double d, double slideX, double slideY,
			int from, int to, double spin, int spinFrom, int spinTo, boolean sideways) {
		public double dx(int p) {
			return slideX * ease(p, from, to);
		}

		public double dy(int p) {
			return slideY * ease(p, from, to);
		}

		/** 度。 */
		public double turn(int p) {
			return spin * ease(p, spinFrom, spinTo);
		}

		/** 開いた時に壁の中へ引っ込む部品か。 */
		public boolean leaf() {
			return slideX != 0 || slideY != 0;
		}
	}

	public static final List<Part> PARTS = build();

	private GatePlan() {}

	static double ease(int p, int from, int to) {
		double t = to <= from ? 0 : Math.max(0, Math.min(1, (p - from) / (double) (to - from)));
		return t * t * (3 - 2 * t);
	}

	private static Part slab(Skin skin, double x, double y, double z, double w, double h, double d, double sx, double sy, int from, int to) {
		return new Part(skin, x, y, z, w, h, d, sx, sy, from, to, 0, 0, 0, false);
	}

	private static Part gear(double x, double y, double z, double radius, double thick, double spin, boolean sideways) {
		return new Part(Skin.GEAR, x, y, z, radius, radius, thick, 0, 0, 0, 0, spin, 0, LENGTH, sideways);
	}

	private static List<Part> build() {
		List<Part> out = new ArrayList<>();
		// 芯: 上下から噛み合う5列の歯
		double[] top = {3, 2, 3, 2, 3};
		int[] order = {4, 1, 0, 1, 4};
		for (int i = 0; i < 5; i++) {
			double x = X1 + i + 0.5, up = top[i], low = 5 - up, d = i % 2 == 0 ? 0.7 : 0.6;
			int from = 9 + order[i], to = 18 + order[i] + (order[i] == 4 ? 3 : 2);
			out.add(slab(Skin.WOOD, x, 6 - up / 2, MID_Z, 0.98, up - 0.18, d, 0, up + 0.05, from, to));
			out.add(slab(Skin.TRIM, x, 6 - up + 0.09, MID_Z, 0.98, 0.18, d + 0.06, 0, up + 0.05, from, to));
			out.add(slab(Skin.WOOD, x, 1 + low / 2, MID_Z, 0.98, low - 0.18, d, 0, -low - 0.05, from, to));
			out.add(slab(Skin.TRIM, x, 1 + low - 0.09, MID_Z, 0.98, 0.18, d + 0.06, 0, -low - 0.05, from, to));
		}
		// 表と裏: 左右から出る段違いの板と、中央の歯車錠
		double[] left = {3.1, 1.2, 1.5, 1.2, 1.9};
		int[] delay = {4, 2, 0, 2, 4};
		for (int face : new int[] {-1, 1}) {
			for (int side : new int[] {-1, 1})
				for (int r = 0; r < 5; r++) {
					double len = left[side < 0 ? r : 4 - r], edge = MID_X + side * 2.5, d = r % 2 == 0 ? 0.32 : 0.26;
					double go = side * (len + 0.05), z = MID_Z + face * 0.54;
					int from = 5 + delay[r], to = 13 + delay[r];
					out.add(slab(Skin.METAL, edge - side * (len - 0.2) / 2, r + 1.5, z, len - 0.2, 0.97, d, go, 0, from, to));
					out.add(slab(Skin.GOLD, edge - side * (len - 0.1), r + 1.5, z, 0.2, 0.97, d + 0.05, go, 0, from, to));
				}
			// 錠は回り終えてから、上の歯と一緒に上がる
			out.add(new Part(Skin.GEAR, MID_X, MID_Y, MID_Z + face * 0.78, 1.15, 1.15, 0.16, 0, 3.72, 9, 21, 270 * face, 0, 9, false));
			out.add(new Part(Skin.GEAR, MID_X, MID_Y, MID_Z + face * 0.92, 0.6, 0.6, 0.12, 0, 3.72, 9, 21, -270 * face, 0, 9, false));
		}
		// 扉と一緒に回る駆動の歯車（動くのは回転だけ）
		for (int side : new int[] {-1, 1}) {
			out.add(gear(MID_X + side * 2.1, 6.5, -1.92, 0.42, 0.14, side * 540, false));
			out.add(gear(MID_X + side * 3.4, 3.5, -1.0, 0.9, 0.18, side * 250, true));
			out.add(gear(MID_X + side * 4.1, 3.5, -4.12, 1.25, 0.2, side * 180, false));
			out.add(gear(MID_X + side * 3.5, 5.3, -4.12, 0.65, 0.2, side * -346, false));
			out.add(gear(MID_X + side * 5.38, 4.8, -9.5, 1.25, 0.2, side * 180, true));
		}
		return List.copyOf(out);
	}

	// ===== 開け閉めの判断 =====

	/** 扉が反応する範囲。表は前室とその手前、裏は座敷の手前半分。wide は開いたままにする少し広い範囲。 */
	static boolean near(double x, double y, double z, boolean wide) {
		double more = wide ? 1 : 0;
		return Math.abs(x - MID_X) <= 4 + more && y >= -1 && y <= 8 && z >= -8 - more && z <= 3 + more;
	}

	/** 体が開口部にかかっているか（触れているだけなら含まない）。 */
	static boolean inside(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		double e = 0.01;
		return maxX > X1 + e && minX < X2 + 1 - e && maxY > Y1 + e && minY < Y2 + 1 - e && maxZ > Z1 + e && minZ < Z2 + 1 - e;
	}

	/** 開けておく残り tick。0 なら閉じる。 */
	static int hold(int hold, boolean near, boolean wide) {
		if (near) return HOLD;
		return hold > 0 && wide ? hold : Math.max(0, hold - 1);
	}

	/** 次の tick の開き具合。人が開口部にいる間は、通れる所より閉じない。 */
	static int step(int p, int hold, boolean occupied) {
		int next = Math.max(0, Math.min(LENGTH, hold > 0 || occupied ? p + 1 : p - 1));
		return occupied ? Math.max(next, PASS) : next;
	}

	static boolean solid(int p) {
		return p < PASS;
	}
}
