package amaguri.karakuri.hack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 歯車列。軸の「歯車箱」を替えの箱と入れ替えて、錠へ目標の速さと向きを伝える。
 * 箱の番号 0〜5: 速さは 番号%3-1（2の何乗か: -1=半分 0=そのまま 1=2倍）、3未満は向きそのまま、3以上は逆向き。
 * 手の番号 = 軸 × 替えの数 + 替えの位置。
 */
public final class GearBoard extends HackBoard {
	public final int sockets;
	public final int spares;
	/** 途中の軸で許される速さ（2の何乗まで）。 */
	public final int heat;
	/** 難度3の中ほどの留め金の位置（何番目の箱の後か）。無ければ -1。 */
	public final int mid;
	/** 先頭 sockets 個が軸、残りが替え。 */
	private final int[] boxes;
	/** 目標。{最後の速さ, 最後の向き(0/1), 中の速さ, 中の向き} */
	private final int[] goal;

	GearBoard(Random r, int level) {
		super(level);
		sockets = level + 1;
		spares = level == 3 ? 4 : 3;
		heat = 2;
		mid = level == 3 ? 2 : -1;
		boxes = new int[sockets + spares];
		while (true) {
			for (int i = 0; i < boxes.length; i++) boxes[i] = r.nextInt(6);
			// level 手以内で作れる目標をすべて調べ、ちょうど level 手かかるものから選ぶ
			List<int[]> goals = goalsAt(boxes, level);
			if (goals.isEmpty()) continue;
			goal = goals.get(r.nextInt(goals.size()));
			return;
		}
	}

	public static int exp(int box) {
		return box % 3 - 1;
	}

	public static boolean reverses(int box) {
		return box >= 3;
	}

	public int socket(int i) {
		return boxes[i];
	}

	public int spare(int i) {
		return boxes[sockets + i];
	}

	public int targetExp() {
		return goal[0];
	}

	public boolean targetReverse() {
		return goal[1] == 1;
	}

	public int midExp() {
		return goal[2];
	}

	public boolean midReverse() {
		return goal[3] == 1;
	}

	/** 先頭から n 個の箱を通ったあとの速さ（2の何乗か）。 */
	public int expAfter(int n) {
		int e = 0;
		for (int i = 0; i < n; i++) e += exp(boxes[i]);
		return e;
	}

	public boolean reverseAfter(int n) {
		boolean v = false;
		for (int i = 0; i < n; i++) v ^= reverses(boxes[i]);
		return v;
	}

	/** n 番目の軸までのどこかで焼き付いているか。 */
	public boolean overheatedAt(int n) {
		return Math.abs(expAfter(n)) > heat;
	}

	@Override
	public int kind() {
		return GEARS;
	}

	@Override
	public boolean apply(int move) {
		if (move < 0 || move >= sockets * spares) return false;
		int a = move / spares, b = sockets + move % spares;
		if (boxes[a] == boxes[b]) return false;
		swap(boxes, a, b);
		return true;
	}

	@Override
	public boolean solved() {
		return fits(boxes, goal);
	}

	@Override
	public int[] solve() {
		int[] p = search(boxes, goal, 8);
		return p == null ? new int[0] : p;
	}

	/** その並びが作る目標。途中で焼き付くなら null。 */
	private int[] outcome(int[] b) {
		int[] out = new int[4];
		int e = 0, v = 0;
		for (int i = 0; i < sockets; i++) {
			e += exp(b[i]);
			if (reverses(b[i])) v ^= 1;
			if (Math.abs(e) > heat) return null;
			if (i + 1 == mid) {
				out[2] = e;
				out[3] = v;
			}
		}
		out[0] = e;
		out[1] = v;
		return out;
	}

	private boolean fits(int[] b, int[] want) {
		return Arrays.equals(outcome(b), want);
	}

	private static void swap(int[] a, int i, int j) {
		int t = a[i];
		a[i] = a[j];
		a[j] = t;
	}

	private static int key(int[] b) {
		int k = 0;
		for (int v : b) k = k * 6 + v;
		return k;
	}

	/** 最短がちょうど depth 手になる目標の一覧。 */
	private List<int[]> goalsAt(int[] start, int depth) {
		Set<Integer> seen = new HashSet<>();
		Set<List<Integer>> reached = new HashSet<>();
		List<int[]> found = new ArrayList<>();
		List<int[]> layer = new ArrayList<>(List.of(start.clone()));
		seen.add(key(start));
		for (int d = 0; d <= depth; d++) {
			List<int[]> next = new ArrayList<>();
			for (int[] cur : layer) {
				int[] o = outcome(cur);
				if (o != null && reached.add(List.of(o[0], o[1], o[2], o[3])) && d == depth) found.add(o);
				if (d == depth) continue;
				for (int m = 0; m < sockets * spares; m++) {
					int[] n = cur.clone();
					swap(n, m / spares, sockets + m % spares);
					if (seen.add(key(n))) next.add(n);
				}
			}
			layer = next;
		}
		return found;
	}

	/** 幅優先で最短の手順を探す。max 手で届かなければ null。 */
	private int[] search(int[] start, int[] want, int max) {
		if (fits(start, want)) return new int[0];
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		ArrayDeque<int[]> paths = new ArrayDeque<>();
		Set<Integer> seen = new HashSet<>();
		queue.add(start.clone());
		paths.add(new int[0]);
		seen.add(key(start));
		while (!queue.isEmpty()) {
			int[] cur = queue.poll();
			int[] path = paths.poll();
			if (path.length >= max) continue;
			for (int m = 0; m < sockets * spares; m++) {
				int[] next = cur.clone();
				swap(next, m / spares, sockets + m % spares);
				if (!seen.add(key(next))) continue;
				int[] np = Arrays.copyOf(path, path.length + 1);
				np[path.length] = m;
				if (fits(next, want)) return np;
				queue.add(next);
				paths.add(np);
			}
		}
		return null;
	}
}
