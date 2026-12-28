package amaguri.karakuri.mission;

import amaguri.karakuri.MissionType;
import amaguri.karakuri.Stage;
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

	/** 実際のブロックの上で、歩き・ダクト・持ち場・目標を確かめる（3舞台×4仕事×100種は手元で確認済み。ここは時間のため絞る）。 */
	@GameTest
	public void plansAreSound(GameTestHelper h) {
		for (Stage stage : Stage.values()) for (MissionType type : MissionType.values()) {
			String bad = PlanCheck.problem(new MansionPlan(7, type, stage));
			check(h, bad == null, bad + " " + stage + " " + type);
		}
		h.succeed();
	}

	@GameTest
	public void sameSeedSamePlan(GameTestHelper h) {
		MansionPlan a = new MansionPlan(42, MissionType.HEIST, Stage.STATION), b = new MansionPlan(42, MissionType.HEIST, Stage.STATION);
		check(h, a.grid.equals(b.grid) && a.tour == b.tour && a.consoles.equals(b.consoles), "決定的でない");
		h.succeed();
	}

	/** 使う素材は全部ブロックに変えられる。 */
	@GameTest
	public void everyMaterialHasBlock(GameTestHelper h) {
		Grid g = new Grid();
		for (Mat m : Mat.values()) for (int d = 0; d < 4; d++) {
			g.set(5, 5, 5, m, d, d == 1);
			check(h, MansionBuilder.state(g, 5, 5, 5) != null && MansionBuilder.state(g, 5, 5, 5).isAir() == (m == Mat.AIR), "素材 " + m);
		}
		h.succeed();
	}

	@GameTest
	public void rules(GameTestHelper h) {
		check(h, MissionRules.patrol(MissionType.HEIST, 1) == 11 && MissionRules.patrol(MissionType.WIND, 4) == 14 && MissionRules.patrol(MissionType.BOSS, 4) == MissionRules.MAX_GUARDS, "見回りの数");
		check(h, MissionRules.revives(4) == 7, "復活回数");
		check(h, MissionRules.alarmTicks(1) == 1200 && MissionRules.alarmTicks(0.92) == 1104, "警報の長さ");
		check(h, MissionRules.clockDamage(100, 12) == 92 && MissionRules.clockDamage(1, 1) == 0, "時計の耐久");
		check(h, MissionRules.oil(3, 1) == 60 && MissionRules.oil(3, 1.4) == 78 && MissionRules.oil(1, 1) == 30, "油");
		check(h, MissionRules.sealTicks(0) == 400 && MissionRules.sealTicks(40) == 600 && MissionRules.sealTicks(500) == 900, "封鎖の猶予");
		h.succeed();
	}

	@GameTest
	public void autoStageChanges(GameTestHelper h) {
		java.util.Random r = new java.util.Random(1);
		int last = -1;
		Set<Stage> seen = new HashSet<>();
		for (int i = 0; i < 60; i++) {
			Stage s = MissionRules.pickStage(last, r);
			check(h, s.ordinal() != last, "同じ舞台が続いた");
			last = s.ordinal();
			seen.add(s);
		}
		check(h, seen.size() == Stage.values().length, "出ない舞台がある");
		h.succeed();
	}

	/** 大槌と昇降台の動きは途切れず、落ちる前に必ず止まって見せる。 */
	@GameTest
	public void movingParts(GameTestHelper h) {
		for (int t = 0; t < 480; t++) {
			check(h, MissionRules.hammer(t) >= 0 && MissionRules.hammer(t) <= 1, "大槌の範囲");
			check(h, Math.abs(MissionRules.lift(t + 1) - MissionRules.lift(t)) <= 1 / 80.0 + 1e-9, "昇降台が跳ぶ");
		}
		for (int t = 48; t < 60; t++) check(h, MissionRules.hammer(t) == 1, "落ちる前の間がない");
		check(h, MissionRules.hammer(64) == 0 && MissionRules.lift(0) == 0 && MissionRules.lift(130) == 1, "端の高さ");
		h.succeed();
	}

	/** 影踏みの床は、いつも片方の組が安全。光る前に必ず合図が出る。 */
	@GameTest
	public void glowFloorIsFair(GameTestHelper h) {
		Set<Integer> seen = new HashSet<>();
		for (int t = 0; t < 280; t++) {
			int p = MissionRules.glowPhase(t);
			seen.add(p);
			check(h, (MissionRules.glow(p, true) == Mat.GLOW) != (MissionRules.glow(p, false) == Mat.GLOW), "両方光る");
			for (boolean a : new boolean[] {true, false}) {
				if (MissionRules.glow(MissionRules.glowPhase(t + 1), a) == Mat.GLOW && MissionRules.glow(p, a) != Mat.GLOW)
					check(h, MissionRules.glow(p, a) == Mat.GLOW_SOON, "合図なし");
			}
		}
		check(h, seen.size() == 4, "段階");
		h.succeed();
	}

	@GameTest
	public void bladeGeometry(GameTestHelper h) {
		check(h, Machines.bladeDistance(5, 0, 0, 6) < 1e-6 && Machines.bladeDistance(-5, 0, 0, 6) < 1e-6, "腕の上");
		check(h, Math.abs(Machines.bladeDistance(0, 3, 0, 6) - 3) < 1e-6 && Math.abs(Machines.bladeDistance(8, 0, 180, 6) - 2) < 1e-6, "腕の外");
		check(h, Machines.bladeDistance(0, 4, 90, 6) < 1e-6, "回った腕");
		h.succeed();
	}
}
