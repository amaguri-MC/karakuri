package amaguri.karakuri.mission;

import java.util.Arrays;

/** 舞台全体のブロック（MC非依存）。1マス = 素材 + 向き。y は -1 から。 */
public final class Grid {
	public static final int SIZE = 288;
	public static final int MIN_Y = -1;
	public static final int MAX_Y = 73;
	private static final int LAYERS = MAX_Y - MIN_Y + 1;
	/** 向き 0=北(-z) 1=東(+x) 2=南(+z) 3=西(-x)。 */
	static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};

	private final short[] cells = new short[SIZE * SIZE * LAYERS];

	static int index(int x, int y, int z) {
		return ((y - MIN_Y) * SIZE + z) * SIZE + x;
	}

	static boolean inside(int x, int y, int z) {
		return x >= 0 && z >= 0 && x < SIZE && z < SIZE && y >= MIN_Y && y <= MAX_Y;
	}

	public Mat get(int x, int y, int z) {
		return inside(x, y, z) ? Mat.of(cells[index(x, y, z)] & 0xFFF) : Mat.AIR;
	}

	Mat at(int index) {
		return Mat.of(cells[index] & 0xFFF);
	}

	int dir(int index) {
		return cells[index] >> 12 & 3;
	}

	/** 階段などの上下逆さ。 */
	boolean flipped(int index) {
		return (cells[index] >> 14 & 1) != 0;
	}

	void set(int x, int y, int z, Mat m, int dir, boolean flip) {
		if (inside(x, y, z)) cells[index(x, y, z)] = (short) (m.ordinal() | dir << 12 | (flip ? 1 << 14 : 0));
	}

	void set(int x, int y, int z, Mat m) {
		set(x, y, z, m, 0, false);
	}

	/** 立てる場所か（足元の座標）。 */
	public boolean stand(int x, int y, int z) {
		return get(x, y, z).passable() && get(x, y + 1, z).passable() && get(x, y - 1, z).standable();
	}

	public int count() {
		int n = 0;
		for (short c : cells) if (c != 0) n++;
		return n;
	}

	void clear() {
		Arrays.fill(cells, (short) 0);
	}

	int length() {
		return cells.length;
	}

	@Override public boolean equals(Object o) {
		return o instanceof Grid g && Arrays.equals(cells, g.cells);
	}

	@Override public int hashCode() {
		return Arrays.hashCode(cells);
	}
}
