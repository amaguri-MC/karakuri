package amaguri.karakuri.hack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 影の鍵穴。3枚の透かし板を回し（90度ずつ）、左右にずらして（-1〜1）、重なった影を鍵の形にする。
 * 板の状態 = 回転(0〜3)×3 + ずれ+1。手の番号 = 板×4 + (0=右回し 1=左回し 2=左へ 3=右へ)。
 */
public final class ShadowBoard extends HackBoard {
	public static final int SIZE = 11;
	public static final int PLATES = 3;
	private static final int STATES = 12;

	/** 板ごとの透かし（回転0・ずれ0 のときのマス。y*SIZE+x）。 */
	private final int[][] cells = new int[PLATES][];
	private final BitSet target = new BitSet(SIZE * SIZE);
	/** 鋲で止めた板（動かせない）。無ければ -1。 */
	public final int pinned;
	private final int[] state = new int[PLATES];
	/** 鍵の形になる状態の組。 */
	private final List<int[]> answers = new ArrayList<>();

	ShadowBoard(Random r, int level) {
		super(level);
		List<Integer> key = keyShape(r);
		for (int c : key) target.set(c);
		int want = level * 2;
		pinned = level == 1 ? r.nextInt(PLATES) : -1;
		while (true) {
			// 鍵を上から下へ3枚に分ける。順番は板ごとに入れ替える
			List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2));
			Collections.shuffle(order, r);
			int cut1 = key.size() / 3 + r.nextInt(3) - 1;
			int cut2 = key.size() * 2 / 3 + r.nextInt(3) - 1;
			int[] answer = new int[PLATES];
			int[] from = {0, cut1, cut2};
			int[] to = {cut1, cut2, key.size()};
			for (int k = 0; k < PLATES; k++) {
				int p = order.get(k);
				int rot = r.nextInt(4), shift = r.nextInt(3) - 1;
				answer[p] = rot * 3 + shift + 1;
				cells[p] = new int[to[k] - from[k]];
				for (int i = from[k]; i < to[k]; i++) {
					int c = key.get(i);
					cells[p][i - from[k]] = rotate(c % SIZE - shift, c / SIZE, 4 - rot);
				}
			}
			findAnswers();
			// 最短がちょうど want 手になる始まりを選ぶ
			List<int[]> starts = new ArrayList<>();
			for (int s = 0; s < STATES * STATES * STATES; s++) {
				int[] st = {s % STATES, s / STATES % STATES, s / STATES / STATES};
				if (pinned >= 0 && st[pinned] != answer[pinned]) continue;
				if (cost(st) == want) starts.add(st);
			}
			if (!starts.isEmpty()) {
				System.arraycopy(starts.get(r.nextInt(starts.size())), 0, state, 0, PLATES);
				return;
			}
		}
	}

	/** 鍵の形（持ち手の輪・軸・歯）。上の行から順のマス番号。 */
	private static List<Integer> keyShape(Random r) {
		BitSet s = new BitSet(SIZE * SIZE);
		int bow = r.nextInt(3);
		int[][][] bows = {
			{{4, 2}, {5, 2}, {6, 2}, {4, 3}, {6, 3}, {4, 4}, {5, 4}, {6, 4}},
			{{5, 2}, {4, 3}, {6, 3}, {3, 4}, {7, 4}, {4, 4}, {5, 4}, {6, 4}},
			{{3, 2}, {4, 2}, {6, 2}, {7, 2}, {3, 3}, {5, 3}, {7, 3}, {4, 4}, {5, 4}, {6, 4}},
		};
		for (int[] c : bows[bow]) s.set(c[1] * SIZE + c[0]);
		for (int y = 5; y <= 8; y++) s.set(y * SIZE + 5);
		int side = r.nextBoolean() ? 1 : -1;
		// 歯は下の段に必ず1本、ほかに1本。長さは1〜2
		int other = 6 + r.nextInt(2);
		for (int y : new int[] {8, other}) {
			int len = 1 + r.nextInt(2);
			for (int i = 1; i <= len; i++) s.set(y * SIZE + 5 + side * i);
		}
		List<Integer> out = new ArrayList<>();
		for (int i = s.nextSetBit(0); i >= 0; i = s.nextSetBit(i + 1)) out.add(i);
		return out;
	}

	/** 中心まわりに右へ times 回まわしたマス番号。 */
	private static int rotate(int x, int y, int times) {
		for (int i = 0; i < (times & 3); i++) {
			int nx = SIZE - 1 - y;
			y = x;
			x = nx;
		}
		return y * SIZE + x;
	}

	private BitSet shadowOf(int plate, int st) {
		BitSet b = new BitSet(SIZE * SIZE);
		int shift = st % 3 - 1;
		for (int c : cells[plate]) {
			int turned = rotate(c % SIZE, c / SIZE, st / 3);
			b.set(turned + shift);
		}
		return b;
	}

	private void findAnswers() {
		answers.clear();
		BitSet[][] all = new BitSet[PLATES][STATES];
		boolean[][] inside = new boolean[PLATES][STATES];
		for (int p = 0; p < PLATES; p++) {
			for (int s = 0; s < STATES; s++) {
				all[p][s] = shadowOf(p, s);
				BitSet out = (BitSet) all[p][s].clone();
				out.andNot(target);
				inside[p][s] = out.isEmpty();
			}
		}
		for (int a = 0; a < STATES; a++) {
			if (!inside[0][a]) continue;
			for (int b = 0; b < STATES; b++) {
				if (!inside[1][b]) continue;
				for (int c = 0; c < STATES; c++) {
					if (!inside[2][c]) continue;
					BitSet u = (BitSet) all[0][a].clone();
					u.or(all[1][b]);
					u.or(all[2][c]);
					if (u.equals(target)) answers.add(new int[] {a, b, c});
				}
			}
		}
	}

	private static int distance(int a, int b) {
		int turn = Math.floorMod(a / 3 - b / 3, 4);
		return Math.min(turn, 4 - turn) + Math.abs(a % 3 - b % 3);
	}

	private int cost(int[] st) {
		int best = Integer.MAX_VALUE;
		for (int[] a : answers) {
			if (pinned >= 0 && a[pinned] != st[pinned]) continue;
			best = Math.min(best, distance(st[0], a[0]) + distance(st[1], a[1]) + distance(st[2], a[2]));
		}
		return best;
	}

	public int[] cells(int plate) {
		return cells[plate];
	}

	public int rotation(int plate) {
		return state[plate] / 3;
	}

	public int shift(int plate) {
		return state[plate] % 3 - 1;
	}

	public boolean isTarget(int cell) {
		return target.get(cell);
	}

	public int targetCount() {
		return target.cardinality();
	}

	/** 今の影。 */
	public BitSet shadow() {
		BitSet u = shadowOf(0, state[0]);
		u.or(shadowOf(1, state[1]));
		u.or(shadowOf(2, state[2]));
		return u;
	}

	@Override
	public int kind() {
		return SHADOW;
	}

	@Override
	public boolean apply(int move) {
		if (move < 0 || move >= PLATES * 4) return false;
		int p = move / 4, op = move % 4;
		if (p == pinned) return false;
		int rot = state[p] / 3, s = state[p] % 3;
		switch (op) {
			case 0 -> rot = (rot + 1) & 3;
			case 1 -> rot = (rot + 3) & 3;
			case 2 -> s--;
			default -> s++;
		}
		if (s < 0 || s > 2) return false;
		state[p] = rot * 3 + s;
		return true;
	}

	@Override
	public boolean solved() {
		return shadow().equals(target);
	}

	@Override
	public int[] solve() {
		int[] best = null;
		int bestCost = Integer.MAX_VALUE;
		for (int[] a : answers) {
			if (pinned >= 0 && a[pinned] != state[pinned]) continue;
			int c = distance(state[0], a[0]) + distance(state[1], a[1]) + distance(state[2], a[2]);
			if (c < bestCost) {
				bestCost = c;
				best = a;
			}
		}
		if (best == null) return new int[0];
		List<Integer> moves = new ArrayList<>();
		for (int p = 0; p < PLATES; p++) {
			int turn = Math.floorMod(best[p] / 3 - state[p] / 3, 4);
			if (turn == 3) moves.add(p * 4 + 1);
			else for (int i = 0; i < turn; i++) moves.add(p * 4);
			int d = best[p] % 3 - state[p] % 3;
			for (int i = 0; i < Math.abs(d); i++) moves.add(p * 4 + (d < 0 ? 2 : 3));
		}
		return moves.stream().mapToInt(Integer::intValue).toArray();
	}
}
