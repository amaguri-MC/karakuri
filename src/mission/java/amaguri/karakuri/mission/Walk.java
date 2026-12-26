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
		int[] dist = new int[g.length()];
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

	/** 斜め歩きも含めた道のり（ブロック×5、届かない所は -1）。横1=5、斜め=7。 */
	static int[] measure(Grid g, Spot from, boolean gates) {
		int[] dist = new int[g.length()];
		Arrays.fill(dist, -1);
		if (!stand(g, from.x(), from.y(), from.z(), gates)) return dist;
		int[][] bucket = new int[8][256];
		int[] size = new int[8];
		int start = Grid.index(from.x(), from.y(), from.z());
		dist[start] = 0;
		bucket[0][size[0]++] = start;
		int left = 1;
		for (int cost = 0; left > 0; cost++) {
			int b = cost & 7;
			for (int k = 0; k < size[b]; k++) {
				int i = bucket[b][k];
				left--;
				if (dist[i] != cost) continue;
				int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / (Grid.SIZE * Grid.SIZE) + Grid.MIN_Y;
				for (int d = 0; d < 8; d++) {
					int e = d & 3, f = e + 1 & 3;
					boolean diagonal = d >= 4;
					int nx = x + Grid.DX[e] + (diagonal ? Grid.DX[f] : 0), nz = z + Grid.DZ[e] + (diagonal ? Grid.DZ[f] : 0), ny = y;
					if (nx < 0 || nz < 0 || nx >= Grid.SIZE || nz >= Grid.SIZE) continue;
					if (diagonal) {
						if (!stand(g, nx, y, nz, gates) || !stand(g, x + Grid.DX[e], y, z + Grid.DZ[e], gates) || !stand(g, x + Grid.DX[f], y, z + Grid.DZ[f], gates)) continue;
					} else if (!stand(g, nx, y, nz, gates)) {
						if (stand(g, nx, y + 1, nz, gates) && open(g, x, y + 2, z, gates)) ny = y + 1;
						else if (stand(g, nx, y - 1, nz, gates) && open(g, nx, y + 1, nz, gates)) ny = y - 1;
						else continue;
					}
					int n = Grid.index(nx, ny, nz), c = cost + (diagonal ? 7 : 5);
					if (dist[n] >= 0 && dist[n] <= c) continue;
					dist[n] = c;
					int t = c & 7;
					if (size[t] == bucket[t].length) bucket[t] = Arrays.copyOf(bucket[t], size[t] * 2);
					bucket[t][size[t]++] = n;
					left++;
				}
			}
			size[b] = 0;
		}
		return dist;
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
	static byte[] light(Grid g) {
		byte[] light = new byte[g.length()];
		int[] sources = new int[1 << 14];
		int n = 0;
		for (int i = 0; i < light.length; i++) {
			int l = g.at(i).light;
			if (l == 0) continue;
			light[i] = (byte) l;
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
