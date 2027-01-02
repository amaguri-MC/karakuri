package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import java.util.HashSet;
import java.util.Set;

/** できた設計図を、組み立てとは別の見方で確かめる（テスト用・MC非依存）。 */
final class PlanCheck {
	/** 手元の確認用：戻れない場所を全部集める。 */
	static java.util.List<Spot> traps;

	private PlanCheck() {}

	/** 問題があれば内容、無ければ null。 */
	static String problem(MansionPlan p) {
		Grid g = p.grid;
		int[] closed = Walk.flood(g, p.spawn(), false), open = Walk.flood(g, p.spawn(), true);
		// 部屋の重なり
		Set<Integer> used = new HashSet<>();
		for (MansionPlan.Room m : p.rooms) for (int y = m.layer; y < m.layer + m.kind.h; y++) for (int z = m.cz; z < m.cz + m.d(); z++) for (int x = m.cx; x < m.cx + m.w(); x++) {
			if (x < 0 || z < 0 || x >= MansionPlan.N || z >= MansionPlan.N || y >= MansionPlan.L) return "はみ出し " + m.kind;
			if (!used.add((y * MansionPlan.N + z) * MansionPlan.N + x)) return "部屋の重なり " + m.kind;
		}
		int links = 0;
		for (MansionPlan.Room m : p.rooms) links += m.links.size();
		if (links / 2 < p.rooms.size()) return "輪がない";
		boolean locked = p.mission == MissionType.BOSS;
		for (MansionPlan.Room m : p.rooms) {
			int[] reach = locked && m == p.boss ? open : closed;
			if (!beside(g, reach, m.focus)) return "目標へ歩けない " + m.kind;
			if (m.posts.isEmpty()) return "持ち場がない " + m.kind;
			for (Spot s : m.posts) {
				if (!g.stand(s.x(), s.y(), s.z())) return "持ち場が床の上でない " + m.kind;
				if (reach[Grid.index(s.x(), s.y(), s.z())] < 0) return "持ち場へ歩けない " + m.kind;
				if (!m.contains(s.x(), s.y(), s.z())) return "持ち場が部屋の外 " + m.kind;
			}
			if (m.links.size() == 1 && m != p.entrance && !m.kind.vault() && m != p.boss) {
				boolean gift = false;
				for (Spot c : p.chests) gift |= m.contains(c.x(), c.y(), c.z());
				for (MansionPlan.Duct d : p.ducts) gift |= d.a().room() == m.index || d.b().room() == m.index;
				if (!gift) return "行き止まりに何もない " + m.kind;
			}
		}
		if (locked && beside(g, closed, p.boss.focus)) return "親方の間が開いている";
		int need = switch (p.mission) {
			case SWEEP -> 4;
			case WIND, HEIST -> 3;
			case BOSS -> 2;
		};
		if (new HashSet<>(p.targets).size() != need) return "目標の数";
		if (p.mission == MissionType.HEIST && p.targets.stream().map(m -> m.kind).distinct().count() != 3) return "密書庫が同じ";
		if (p.tour < MansionPlan.MIN_TOUR || p.tour > MansionPlan.MAX_TOUR) return "道のり " + p.tour;
		if (p.ducts.size() < 3 || p.ducts.size() > 7) return "ダクトの数";
		for (MansionPlan.Duct d : p.ducts) {
			if (!p.passes(d)) return "ダクトが通じない";
			if (d.length() >= d.walk()) return "ダクトが近道でない";
			for (MansionPlan.Fan f : new MansionPlan.Fan[] {d.a(), d.b()}) {
				if (closed[Grid.index(f.front().x(), f.front().y(), f.front().z())] < 0) return "換気扇の前へ行けない";
				// 入口は床と同じ高さで、幅2・高さ2以上
				int low = 0;
				for (Spot s : f.cells()) {
					if (g.get(s.x(), s.y(), s.z()) != Mat.VENT) return "換気扇が欠けている";
					if (s.y() == f.front().y()) low++;
				}
				if (low < 2 || f.cells().size() < 4) return "入口が狭い";
			}
		}
		if (p.gates.isEmpty()) return "錠前格子がない";
		for (MansionPlan.Gate q : p.gates) if (q.blocks().size() != 30) return "格子の大きさ";
		for (MansionPlan.Console c : p.consoles) if (!beside(g, open, c.pos())) return "台へ行けない " + c.kind();
		if (!beside(g, closed, p.table)) return "作業台へ行けない";
		// 壊せる箱：数と、床に置かれて手が届くこと
		if (p.crates.size() < 90 || p.crates.size() > 120) return "箱の数 " + p.crates.size();
		for (Spot s : p.crates) {
			if (g.get(s.x(), s.y(), s.z()).form != Mat.Form.THIN || !g.get(s.x(), s.y() - 1, s.z()).standable()) return "箱が床の上でない";
			if (!beside(g, closed, s)) return "箱へ行けない";
		}
		// 大掃除の出どころ：60か所以上、歩いて行けて、部屋に散っている
		if (p.sweepPosts.size() < 60) return "出どころの数 " + p.sweepPosts.size();
		Set<Integer> where = new HashSet<>();
		for (Spot s : p.sweepPosts) {
			if (!g.stand(s.x(), s.y(), s.z()) || closed[Grid.index(s.x(), s.y(), s.z())] < 0) return "出どころへ歩けない";
			MansionPlan.Room m = p.roomAt(s.x(), s.y(), s.z());
			if (m == null || m.kind.vault() || m == p.entrance) return "出どころの場所";
			where.add(m.index);
		}
		if (where.size() < 12) return "出どころが偏る " + where.size();
		for (MansionPlan.Room m : p.rooms) if (!m.kind.vault() && !m.kind.in(p.stage)) return "よその舞台の部屋 " + m.kind;
		return escape(p, closed);
	}

	/** 立ったまま二段ジャンプで上がれる段差（助走も道具もいらない分だけを当てにする）。 */
	private static final int HOP = 2;

	private static boolean gap(Grid g, int x, int y, int z) {
		if (!Grid.inside(x, y, z)) return true;
		Mat m = g.get(x, y, z);
		return m.passable() || m == Mat.GATE || m == Mat.VENT;
	}

	private static boolean room(Grid g, int x, int y, int z) {
		return gap(g, x, y, z) && gap(g, x, y + 1, z);
	}

	private static boolean ground(Grid g, int x, int y, int z) {
		// 柵・台・箱の上（高くて1.5）にも乗れる。二段ジャンプで越えられる
		Mat below = g.get(x, y - 1, z);
		return room(g, x, y, z) && (below.standable() || below.form == Mat.Form.THIN || g.get(x, y, z) == Mat.LADDER);
	}

	/** 跳ぶ高さに限りがないとしても舞台の外へ出られず、降りられる所のどこからでも玄関へ戻れるか。 */
	private static String escape(MansionPlan p, int[] walk) {
		Grid g = p.grid;
		int area = Grid.SIZE * Grid.SIZE, n = walk.length;
		boolean[] air = new boolean[n], home = new boolean[n];
		int[] q = new int[n];
		int head = 0, tail = 0;
		Spot s = p.spawn();
		q[tail++] = Grid.index(s.x(), s.y(), s.z());
		air[q[0]] = true;
		while (head < tail) {
			int i = q[head++], x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / area + Grid.MIN_Y;
			if (!p.indoors(x + 0.5, y, z + 0.5)) return "屋敷の外へ出られる " + x + "," + y + "," + z;
			for (int d = 0; d < 6; d++) {
				int nx = x + (d < 4 ? Grid.DX[d] : 0), nz = z + (d < 4 ? Grid.DZ[d] : 0), ny = y + (d == 4 ? 1 : d == 5 ? -1 : 0);
				if (!Grid.inside(nx, ny, nz)) return "屋敷の端へ出られる";
				int k = Grid.index(nx, ny, nz);
				if (air[k] || !room(g, nx, ny, nz)) continue;
				air[k] = true;
				q[tail++] = k;
			}
		}
		// 歩いて玄関に着ける所から逆にたどり、そこへ移れる場所を広げる
		head = tail = 0;
		// 溶けた真鍮と雲は、落ちると安全な所へ戻されるので、帰れる所として扱う
		for (int i = 0; i < n; i++) if (walk[i] >= 0 || i >= area && air[i] && g.at(i - area).form == Mat.Form.PIT) {
			home[i] = true;
			q[tail++] = i;
		}
		while (head < tail) {
			int i = q[head++], x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / area + Grid.MIN_Y;
			for (int d = 0; d < 5; d++) {
				int nx = x + (d < 4 ? Grid.DX[d] : 0), nz = z + (d < 4 ? Grid.DZ[d] : 0);
				// 低い所から：真上が空いていれば2段、はしごなら続く限り
				for (int k = 1; nx >= 0 && nz >= 0 && nx < Grid.SIZE && nz < Grid.SIZE; k++) {
					int ny = y - k;
					if (ny < 0 || !room(g, nx, ny + 1, nz) || !room(g, nx, ny, nz)) break;
					boolean ladder = g.get(nx, ny, nz) == Mat.LADDER;
					if (k > HOP && !ladder) break;
					if (d == 4 && !ladder && g.get(x, y, z) != Mat.LADDER) break;
					tail = mark(g, home, q, tail, nx, ny, nz);
				}
				if (d == 4) continue;
				// 同じ高さか高い所から：こちらの列へ踏み出して落ちる
				for (int ny = y; ny <= Grid.MAX_Y && room(g, x, ny, z); ny++) if (Grid.inside(nx, ny, nz)) tail = mark(g, home, q, tail, nx, ny, nz);
			}
		}
		for (int i = 0; i < n; i++) {
			if (!air[i] || home[i]) continue;
			int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / area + Grid.MIN_Y;
			if (!ground(g, x, y, z)) continue;
			// 鍵のかかった親方の間の中は、扉が開くまで入れない
			MansionPlan.Room m = p.roomAt(x, y, z);
			if (p.mission == MissionType.BOSS && m == p.boss) continue;
			if (traps != null) {
				traps.add(new Spot(x, y, z));
				continue;
			}
			return "戻れない場所 " + (m == null ? "通路・ダクト" : m.kind.name()) + " " + x + "," + y + "," + z + " 床" + g.get(x, y - 1, z);
		}
		return null;
	}

	private static int mark(Grid g, boolean[] home, int[] q, int tail, int x, int y, int z) {
		int i = Grid.index(x, y, z);
		if (home[i] || !ground(g, x, y, z)) return tail;
		home[i] = true;
		q[tail] = i;
		return tail + 1;
	}

	private static boolean beside(Grid g, int[] reach, Spot s) {
		for (int dy = -1; dy <= 1; dy++) for (int d = 0; d < 4; d++) {
			int x = s.x() + Grid.DX[d], z = s.z() + Grid.DZ[d], y = s.y() + dy;
			if (Grid.inside(x, y, z) && reach[Grid.index(x, y, z)] >= 0) return true;
		}
		return false;
	}
}
