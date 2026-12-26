package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import java.util.HashSet;
import java.util.Set;

/** できた設計図を、組み立てとは別の見方で確かめる（テスト用・MC非依存）。 */
final class PlanCheck {
	private PlanCheck() {}

	/** 問題があれば内容、無ければ null。 */
	static String problem(MansionPlan p) {
		Grid g = p.grid;
		int[] closed = Walk.flood(g, p.spawn(), false), open = Walk.flood(g, p.spawn(), true);
		// 部屋の重なり
		Set<Integer> used = new HashSet<>();
		for (MansionPlan.Room m : p.rooms) for (int y = m.layer; y < m.layer + m.kind.h; y++) for (int z = m.cz; z < m.cz + m.d(); z++) for (int x = m.cx; x < m.cx + m.w(); x++) {
			if (x < 0 || z < 0 || x >= MansionPlan.N || z >= MansionPlan.N || y >= MansionPlan.L) return "はみ出し " + m.kind;
			if (!used.add((y * 64 + z) * 64 + x)) return "部屋の重なり " + m.kind;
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
		if (p.mission == MissionType.HEIST && p.targets.stream().map(m -> m.kind).distinct().count() != 3) return "宝物庫が同じ";
		if (p.tour < MansionPlan.MIN_TOUR || p.tour > MansionPlan.MAX_TOUR) return "道のり " + p.tour;
		if (p.ducts.size() < 3 || p.ducts.size() > 6) return "ダクトの数";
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
		for (MansionPlan.Console c : p.consoles) if (!beside(g, open, c.pos())) return "台へ行けない " + c.kind();
		if (!beside(g, closed, p.table)) return "作業台へ行けない";
		return null;
	}

	private static boolean beside(Grid g, int[] reach, Spot s) {
		for (int dy = -1; dy <= 1; dy++) for (int d = 0; d < 4; d++) {
			int x = s.x() + Grid.DX[d], z = s.z() + Grid.DZ[d], y = s.y() + dy;
			if (Grid.inside(x, y, z) && reach[Grid.index(x, y, z)] >= 0) return true;
		}
		return false;
	}
}
