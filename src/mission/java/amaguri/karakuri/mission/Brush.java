package amaguri.karakuri.mission;

import java.util.Random;

/**
 * 部屋や通路の中を、部屋ごとの座標で塗る筆（MC非依存）。回転と左右反転を吸収する。
 * 部屋の座標は x=0..W-1, z=0..D-1, y=0 が床。
 */
final class Brush {
	final Grid grid;
	final int ox, oy, oz;
	/** 部屋の座標での広さ。 */
	final int W, D, H;
	final int rot;
	final boolean mirror;
	final Random r;

	Brush(Grid grid, int ox, int oy, int oz, int w, int d, int h, int rot, boolean mirror, Random r) {
		this.grid = grid;
		this.ox = ox;
		this.oy = oy;
		this.oz = oz;
		this.W = w;
		this.D = d;
		this.H = h;
		this.rot = rot;
		this.mirror = mirror;
		this.r = r;
	}

	/** 部屋の座標 → 屋敷の座標 {x, z}。連続値にも使う（マスの中央は +0.5）。 */
	double[] map(double x, double z) {
		if (mirror) x = W - x;
		return switch (rot) {
			case 0 -> new double[] {ox + x, oz + z};
			case 1 -> new double[] {ox + D - z, oz + x};
			case 2 -> new double[] {ox + W - x, oz + D - z};
			default -> new double[] {ox + z, oz + W - x};
		};
	}

	Spot spot(int x, int y, int z) {
		double[] p = map(x + 0.5, z + 0.5);
		return new Spot((int) Math.floor(p[0]), oy + y, (int) Math.floor(p[1]));
	}

	int dir(int d) {
		if (mirror && (d & 1) == 1) d ^= 2;
		return d + rot & 3;
	}

	void s(int x, int y, int z, Mat m, int d, boolean flip) {
		if (x < 0 || z < 0 || x >= W || z >= D || y < -1 || y >= H + 2) return;
		Spot p = spot(x, y, z);
		grid.set(p.x(), p.y(), p.z(), m, dir(d), flip);
	}

	void s(int x, int y, int z, Mat m, int d) {
		s(x, y, z, m, d, false);
	}

	void s(int x, int y, int z, Mat m) {
		s(x, y, z, m, 0, false);
	}

	Mat get(int x, int y, int z) {
		Spot p = spot(x, y, z);
		return grid.get(p.x(), p.y(), p.z());
	}

	void f(int x0, int y0, int z0, int x1, int y1, int z1, Mat m, int d) {
		for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
				for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) s(x, y, z, m, d);
	}

	void f(int x0, int y0, int z0, int x1, int y1, int z1, Mat m) {
		f(x0, y0, z0, x1, y1, z1, m, 0);
	}

	/** 四角い縁（同じ高さの輪）。 */
	void ring(int x0, int z0, int x1, int z1, int y, Mat m) {
		f(x0, y, z0, x1, y, z0, m);
		f(x0, y, z1, x1, y, z1, m);
		f(x0, y, z0, x0, y, z1, m);
		f(x1, y, z0, x1, y, z1, m);
	}

	/** 市松の床。 */
	void checker(int x0, int z0, int x1, int z1, int y, int n, Mat a, Mat b) {
		for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) s(x, y, z, (x / n + z / n) % 2 == 0 ? a : b);
	}

	/**
	 * 階段。(x,z) は1段目の左端、d は登る向き、width は x か z の正の向きへの幅。
	 * y0 は1段目の高さ、n 段。下は under で埋め（null なら空ける）、上は空ける。
	 */
	void flight(int x, int z, int d, int width, int y0, int n, Mat stair, Mat under) {
		boolean alongZ = d == 0 || d == 2;
		for (int i = 0; i < n; i++) for (int w = 0; w < width; w++) {
			int px = x + Grid.DX[d] * i + (alongZ ? w : 0), pz = z + Grid.DZ[d] * i + (alongZ ? 0 : w);
			f(px, y0 + i + 1, pz, px, y0 + i + 3, pz, Mat.AIR);
			s(px, y0 + i, pz, stair, d);
			if (under != null) f(px, y0 - 1, pz, px, y0 + i - 1, pz, under);
			else if (i > 0) s(px, y0 + i - 1, pz, stair, d + 2 & 3, true);
		}
	}

	/** 吊り下げた輪の燭台。y は輪の高さ。 */
	void chandelier(int x, int y, int z, int radius, int ceiling) {
		f(x, y + 1, z, x, ceiling - 1, z, Mat.CHAIN);
		s(x, y, z, Mat.BRASS);
		for (int d = 0; d < 4; d++) for (int i = 1; i <= radius; i++) s(x + Grid.DX[d] * i, y, z + Grid.DZ[d] * i, i == radius ? Mat.GILT : Mat.FENCE);
		for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
			double len = Math.sqrt(dx * dx + dz * dz);
			if (Math.abs(len - radius) >= 0.5 || dx == 0 || dz == 0) continue;
			s(x + dx, y, z + dz, Mat.GILT);
			s(x + dx, y + 1, z + dz, Mat.CANDLES);
		}
		for (int d = 0; d < 4; d++) {
			s(x + Grid.DX[d] * radius, y + 1, z + Grid.DZ[d] * radius, Mat.CANDLES);
			s(x + Grid.DX[d] * radius, y - 1, z + Grid.DZ[d] * radius, Mat.HANG_LANTERN);
		}
		s(x, y - 1, z, Mat.HANG_LANTERN);
	}

	/** 丸い板。 */
	void disc(double cx, double cz, double radius, int y, Mat m) {
		for (int z = (int) (cz - radius) - 1; z <= cz + radius + 1; z++) for (int x = (int) (cx - radius) - 1; x <= cx + radius + 1; x++)
			if ((x + 0.5 - cx) * (x + 0.5 - cx) + (z + 0.5 - cz) * (z + 0.5 - cz) <= radius * radius) s(x, y, z, m);
	}

	/** 立てた丸い板（z の面）。 */
	void discZ(double cx, double cy, double radius, int z, Mat m) {
		for (int y = (int) (cy - radius) - 1; y <= cy + radius + 1; y++) for (int x = (int) (cx - radius) - 1; x <= cx + radius + 1; x++)
			if ((x + 0.5 - cx) * (x + 0.5 - cx) + (y + 0.5 - cy) * (y + 0.5 - cy) <= radius * radius) s(x, y, z, m);
	}

	/** 長椅子。d は背もたれの向き。 */
	void sofa(int x, int z, int d, int n, int y) {
		for (int i = 0; i < n; i++) s(x + (d == 0 || d == 2 ? i : 0), y, z + (d == 0 || d == 2 ? 0 : i), Mat.ST_DARK, d);
	}
}
