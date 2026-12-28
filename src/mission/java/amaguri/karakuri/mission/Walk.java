package amaguri.karakuri.mission;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 実際のブロックの上を歩く計算と、明るさの計算（MC非依存）。 */
final class Walk {
	private Walk() {}

	private static boolean open(Grid g, int x, int y, int z, boolean gates) {
		Mat m = g.get(x, y, z);
		return m.passable() || gates && m == Mat.GATE;
	}

	private static boolean stand(Grid g, int x, int y, int z, boolean gates) {
		return y > Grid.MIN_Y && open(g, x, y, z, gates) && open(g, x, y + 1, z, gates) && g.get(x, y - 1, z).standable();
	}

	/** 段差1までで歩いて届く場所と歩数（届かない所は -1）。跳躍技もはしごも使わない。gates=true で錠前格子を通れるとみなす。 */
	static int[] flood(Grid g, Spot from, boolean gates) {
		return flood(g, from, gates, new int[g.length()]);
	}

	/** dist は使い回す配列（中身は全部書き直す）。 */
	static int[] flood(Grid g, Spot from, boolean gates, int[] dist) {
		Arrays.fill(dist, -1);
		if (!stand(g, from.x(), from.y(), from.z(), gates)) return dist;
		int[] queue = new int[1 << 16];
		int head = 0, tail = 0;
		int start = Grid.index(from.x(), from.y(), from.z());
		dist[start] = 0;
		queue[tail++] = start;
		while (head < tail) {
			int i = queue[head++];
			int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / (Grid.SIZE * Grid.SIZE) + Grid.MIN_Y;
			for (int d = 0; d < 4; d++) {
				int nx = x + Grid.DX[d], nz = z + Grid.DZ[d];
				if (nx < 0 || nz < 0 || nx >= Grid.SIZE || nz >= Grid.SIZE) continue;
				int ny;
				if (stand(g, nx, y, nz, gates)) ny = y;
				else if (stand(g, nx, y + 1, nz, gates) && open(g, x, y + 2, z, gates)) ny = y + 1;
				else if (stand(g, nx, y - 1, nz, gates) && open(g, nx, y + 1, nz, gates)) ny = y - 1;
				else continue;
				int n = Grid.index(nx, ny, nz);
				if (dist[n] >= 0) continue;
				dist[n] = dist[i] + 1;
				if (tail == queue.length) queue = Arrays.copyOf(queue, tail * 2);
				queue[tail++] = n;
			}
		}
		return dist;
	}

	/** 歩ける床だけを抜き出した網。同じ床の上で何度も道のりを測る時に、全体の配列を作らずに済む。 */
	static final class Net {
		/** 床の添字（昇順）と、その番号。 */
		private int[] sorted, order;
		private int[] cells = new int[1 << 16];
		/** 番号×8。前の4つは横（段差1まで）、後の4つは斜め。無ければ -1。 */
		private int[] next;
		private int n;

		/** 床の番号（歩けない所は -1）。 */
		int id(Spot s) {
			if (!Grid.inside(s.x(), s.y(), s.z())) return -1;
			int k = Arrays.binarySearch(sorted, Grid.index(s.x(), s.y(), s.z()));
			return k < 0 ? -1 : order[k];
		}

		private void index() {
			long[] pair = new long[n];
			for (int i = 0; i < n; i++) pair[i] = (long) cells[i] << 32 | i;
			Arrays.sort(pair);
			sorted = new int[n];
			order = new int[n];
			for (int i = 0; i < n; i++) {
				sorted[i] = (int) (pair[i] >> 32);
				order[i] = (int) pair[i];
			}
		}

		/** 番号ごとの歩数（届かない所は -1）。shut のマスは通れない。from が床でなければ null。 */
		int[] steps(Spot from, Set<Spot> shut) {
			int start = id(from);
			if (start < 0) return null;
			int[] dist = new int[n], queue = new int[n];
			Arrays.fill(dist, -1);
			for (Spot s : shut) {
				int k = id(s);
				if (k >= 0) dist[k] = -2;
			}
			int head = 0, tail = 0;
			if (dist[start] == -2) return null;
			dist[start] = 0;
			queue[tail++] = start;
			while (head < tail) {
				int i = queue[head++];
				for (int d = i * 8; d < i * 8 + 4; d++) {
					int k = next[d];
					if (k < 0 || dist[k] != -1) continue;
					dist[k] = dist[i] + 1;
					queue[tail++] = k;
				}
			}
			return dist;
		}

		/** 斜め歩きも含めた道のり（ブロック×5、届かない所は -1）。横1=5、斜め=7。 */
		int[] measure(Spot from) {
			int[] dist = new int[n];
			Arrays.fill(dist, -1);
			int start = id(from);
			if (start < 0) return dist;
			int[][] bucket = new int[8][256];
			int[] size = new int[8];
			dist[start] = 0;
			bucket[0][size[0]++] = start;
			int left = 1;
			for (int cost = 0; left > 0; cost++) {
				int b = cost & 7;
				for (int k = 0; k < size[b]; k++) {
					int i = bucket[b][k];
					left--;
					if (dist[i] != cost) continue;
					for (int d = 0; d < 8; d++) {
						int j = next[i * 8 + d];
						if (j < 0) continue;
						int c = cost + (d >= 4 ? 7 : 5);
						if (dist[j] >= 0 && dist[j] <= c) continue;
						dist[j] = c;
						int t = c & 7;
						if (size[t] == bucket[t].length) bucket[t] = Arrays.copyOf(bucket[t], size[t] * 2);
						bucket[t][size[t]++] = j;
						left++;
					}
				}
				size[b] = 0;
			}
			return dist;
		}
	}

	/** from から歩いて届く床の網（錠前格子は通れるとみなす）。ids には番号が入る（0以上なら届く）。 */
	static Net net(Grid g, Spot from, int[] ids) {
		Net net = new Net();
		Arrays.fill(ids, -1);
		net.next = new int[1 << 19];
		if (stand(g, from.x(), from.y(), from.z(), true)) {
			int start = Grid.index(from.x(), from.y(), from.z());
			ids[start] = 0;
			net.cells[net.n++] = start;
		}
		for (int head = 0; head < net.n; head++) {
			int i = net.cells[head];
			int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / (Grid.SIZE * Grid.SIZE) + Grid.MIN_Y;
			if (net.next.length < head * 8 + 8) net.next = Arrays.copyOf(net.next, net.next.length * 2);
			boolean[] flat = new boolean[4];
			for (int d = 0; d < 8; d++) {
				net.next[head * 8 + d] = -1;
				int e = d & 3, f = e + 1 & 3;
				boolean diagonal = d >= 4;
				int nx = x + Grid.DX[e] + (diagonal ? Grid.DX[f] : 0), nz = z + Grid.DZ[e] + (diagonal ? Grid.DZ[f] : 0), ny = y;
				if (nx < 0 || nz < 0 || nx >= Grid.SIZE || nz >= Grid.SIZE) continue;
				if (diagonal) {
					if (!flat[e] || !flat[f] || !stand(g, nx, y, nz, true)) continue;
				} else if (!(flat[d] = stand(g, nx, y, nz, true))) {
					if (stand(g, nx, y + 1, nz, true) && open(g, x, y + 2, z, true)) ny = y + 1;
					else if (stand(g, nx, y - 1, nz, true) && open(g, nx, y + 1, nz, true)) ny = y - 1;
					else continue;
				}
				int k = Grid.index(nx, ny, nz);
				if (ids[k] < 0) {
					if (net.n == net.cells.length) net.cells = Arrays.copyOf(net.cells, net.n * 2);
					ids[k] = net.n;
					net.cells[net.n++] = k;
				}
				net.next[head * 8 + d] = ids[k];
			}
		}
		net.index();
		return net;
	}

	/** はしごも使い、換気扇を外したダクトの中（tunnel）だけを通って行けるか。 */
	static boolean crawl(Grid g, Spot from, Spot to, Set<Spot> tunnel) {
		ArrayDeque<Spot> q = new ArrayDeque<>();
		Set<Spot> seen = new HashSet<>();
		q.add(from);
		seen.add(from);
		while (!q.isEmpty()) {
			Spot s = q.poll();
			if (s.equals(to)) return true;
			boolean climb = g.get(s.x(), s.y(), s.z()) == Mat.LADDER;
			Mat below = g.get(s.x(), s.y() - 1, s.z());
			boolean ground = climb || below.standable() || below == Mat.LADDER;
			for (int d = 0; d < 6; d++) {
				if (d == 4 && !climb || d < 4 && !ground) continue;
				Spot n = d < 4 ? s.add(Grid.DX[d], 0, Grid.DZ[d]) : s.add(0, d == 4 ? 1 : -1, 0);
				if (!tunnel.contains(n) && !n.equals(to)) continue;
				Mat m = g.get(n.x(), n.y(), n.z()), head = g.get(n.x(), n.y() + 1, n.z());
				if (!m.passable() && m != Mat.VENT || !head.passable() && head != Mat.VENT) continue;
				if (seen.add(n)) q.add(n);
			}
		}
		return false;
	}

	/** ブロックの明かりだけの明るさ（空の光は数えない）。 */
	static byte[] light(Grid g, byte[] light) {
		int[] sources = new int[1 << 14];
		int n = 0;
		for (int i = 0; i < light.length; i++) {
			int l = g.at(i).light;
			light[i] = (byte) l;
			if (l == 0) continue;
			if (n == sources.length) sources = Arrays.copyOf(sources, n * 2);
			sources[n++] = i;
		}
		spread(g, light, sources, n);
		return light;
	}

	static void spread(Grid g, byte[] light, int[] from, int count) {
		int[] queue = Arrays.copyOf(from, Math.max(count, 1024));
		int head = 0, tail = count;
		int layer = Grid.SIZE * Grid.SIZE;
		while (head < tail) {
			int i = queue[head++];
			int l = light[i] - 1;
			if (l <= 0) continue;
			int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE;
			for (int d = 0; d < 6; d++) {
				int n = switch (d) {
					case 0 -> x > 0 ? i - 1 : -1;
					case 1 -> x < Grid.SIZE - 1 ? i + 1 : -1;
					case 2 -> z > 0 ? i - Grid.SIZE : -1;
					case 3 -> z < Grid.SIZE - 1 ? i + Grid.SIZE : -1;
					case 4 -> i - layer;
					default -> i + layer < light.length ? i + layer : -1;
				};
				if (n < 0 || light[n] >= l || g.at(n).opaque()) continue;
				light[n] = (byte) l;
				if (tail == queue.length) queue = Arrays.copyOf(queue, tail * 2);
				queue[tail++] = n;
			}
		}
	}
}
