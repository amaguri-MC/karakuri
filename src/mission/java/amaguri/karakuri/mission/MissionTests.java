package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** 担当: mission のゲームテスト（純粋関数の確認）。 */
public class MissionTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void plansAreConnected(GameTestHelper h) {
		for (long seed = 0; seed < 1000; seed++) {
			for (MissionType type : MissionType.values()) {
				MansionPlan p = new MansionPlan(seed, type);
				String at = " seed=" + seed + " " + type;
				int n = p.rooms.size();
				check(h, n >= 10 && n <= 14, "部屋数" + at);
				check(h, p.doors.size() >= n, "輪がない" + at);
				check(h, reachRooms(p, -1).size() == n, "非連結" + at);
				check(h, p.linked(p.boss).size() == 1, "親方の間の扉は1つ" + at);
				check(h, p.rooms.values().stream().filter(r -> r == MansionPlan.RoomType.WORKBENCH).count() == 1, "作業台の部屋" + at);
				for (MansionPlan.RoomType r : MansionPlan.RoomType.values()) check(h, p.rooms.containsValue(r), r + "がない" + at);
				check(h, new HashSet<>(p.targets).size() == p.targets.size(), "目標の重複" + at);
				check(h, !p.targets.contains(p.entrance) && !p.targets.contains(p.boss), "目標の場所" + at);
				check(h, reachRooms(p, p.boss).containsAll(p.targets), "親方の間を通らず届かない" + at);
				if (type == MissionType.WIND) check(h, p.spring >= 0 && !p.targets.contains(p.spring), "ぜんまいの部屋" + at);
			}
		}
		h.succeed();
	}

	/** 実際のブロックを歩いて目標に届くか。 */
	@GameTest
	public void goalsAreWalkable(GameTestHelper h) {
		for (long seed = 0; seed < 50; seed++) {
			for (MissionType type : MissionType.values()) {
				MansionPlan p = new MansionPlan(seed, type);
				String at = " seed=" + seed + " " + type;
				MansionPlan.Mat[] b = p.blueprint();
				Set<Integer> open = walk(p, b, true);
				for (int cell : p.rooms.keySet())
					for (MansionPlan.Spot s : MansionPlan.patrolPoints(cell)) check(h, open.contains(key(s.x(), s.z())), "歩く点" + at);
				for (int cell : p.targets) check(h, open.contains(key(MansionPlan.center(cell).x() + 1, MansionPlan.center(cell).z() + 1)), "目標" + at);
				if (type == MissionType.HEIST) for (int t = 0; t < 3; t++) {
					if (!p.switchTrap[t]) continue;
					MansionPlan.Spot a = MansionPlan.lever(p.targets.get(t), 0), c = MansionPlan.lever(p.targets.get(t), 1);
					check(h, open.contains(key(a.x(), a.z())) && open.contains(key(c.x(), c.z())), "スイッチ" + at);
				}
				if (type == MissionType.BOSS) {
					Set<Integer> closed = walk(p, b, false);
					for (int cell : p.targets) check(h, closed.contains(key(MansionPlan.center(cell).x() + 1, MansionPlan.center(cell).z() + 1)), "鍵" + at);
					MansionPlan.Spot s = MansionPlan.center(p.boss);
					check(h, !closed.contains(key(s.x(), s.z())) && open.contains(key(s.x(), s.z())), "親方の扉" + at);
				}
			}
		}
		h.succeed();
	}

	@GameTest
	public void sameSeedSamePlan(GameTestHelper h) {
		MansionPlan a = new MansionPlan(42, MissionType.HEIST), b = new MansionPlan(42, MissionType.HEIST);
		check(h, a.rooms.equals(b.rooms) && a.doors.equals(b.doors) && a.targets.equals(b.targets), "決定的でない");
		check(h, java.util.Arrays.equals(a.blueprint(), b.blueprint()), "ブロックが違う");
		h.succeed();
	}

	@GameTest
	public void rules(GameTestHelper h) {
		check(h, List.of(MissionRules.sweepTotal(1), MissionRules.sweepTotal(2), MissionRules.sweepTotal(3), MissionRules.sweepTotal(4))
			.equals(List.of(8, 12, 16, 20)), "大掃除の数");
		check(h, MissionRules.revives(4) == 7, "復活回数");
		check(h, MissionRules.alarmTicks(1) == 1200 && MissionRules.alarmTicks(0.92) == 1104, "警報の長さ");
		check(h, MissionRules.switchesNeeded(1) == 1 && MissionRules.switchesNeeded(3) == 2, "スイッチ");
		check(h, MissionRules.clockDamage(100, 12) == 92 && MissionRules.clockDamage(1, 1) == 0, "時計の耐久");
		check(h, MissionRules.oil(3, 1) == 60 && MissionRules.oil(3, 1.4) == 78, "油");
		h.succeed();
	}

	private static Set<Integer> reachRooms(MansionPlan p, int without) {
		Set<Integer> seen = new HashSet<>(Set.of(p.entrance));
		ArrayDeque<Integer> q = new ArrayDeque<>(seen);
		while (!q.isEmpty()) for (int o : p.linked(q.poll())) if (o != without && seen.add(o)) q.add(o);
		return seen;
	}

	private static int key(int x, int z) {
		return z * MansionPlan.SIZE + x;
	}

	/** 1階を歩いて届く場所。檻は開いた後として扱う。 */
	private static Set<Integer> walk(MansionPlan p, MansionPlan.Mat[] b, boolean bossDoorOpen) {
		MansionPlan.Spot start = MansionPlan.at(p.entrance, 7, 1, 4);
		Set<Integer> seen = new HashSet<>(Set.of(key(start.x(), start.z())));
		ArrayDeque<Integer> q = new ArrayDeque<>(seen);
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		while (!q.isEmpty()) {
			int k = q.poll();
			for (int[] d : dirs) {
				int x = k % MansionPlan.SIZE + d[0], z = k / MansionPlan.SIZE + d[1];
				if (x < 0 || z < 0 || x >= MansionPlan.SIZE || z >= MansionPlan.SIZE) continue;
				if (!MansionPlan.get(b, x, 0, z).solidFloor()) continue;
				if (!free(MansionPlan.get(b, x, 1, z), bossDoorOpen) || !free(MansionPlan.get(b, x, 2, z), bossDoorOpen)) continue;
				if (seen.add(key(x, z))) q.add(key(x, z));
			}
		}
		return seen;
	}

	private static boolean free(MansionPlan.Mat m, boolean bossDoorOpen) {
		return m.passable() || m == MansionPlan.Mat.CAGE || bossDoorOpen && m == MansionPlan.Mat.BOSS_DOOR;
	}
}
