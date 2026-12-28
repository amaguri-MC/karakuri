package amaguri.karakuri.training;

import amaguri.karakuri.move.MoveMath;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** 担当: training のゲームテスト。コースの寸法が技の数値で必ず通れることを確かめる。 */
public class TrainingTests {
	/** バニラの跳び上がる初速。 */
	private static final double JUMP = 0.42;
	/** 走りながら跳んだ時の空中の速さの低めの見積もり（ブロック/tick）。 */
	private static final double AIR_SPEED = 0.26;

	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void techniquesFitTheCourse(GameTestHelper h) {
		double jump = MoveMath.apex(JUMP);
		double twice = MoveMath.apex(MoveMath.velocityForHeight(MoveMath.DOUBLE_JUMP_HEIGHT));
		// 滑り込みは梁より長く進む
		check(h, MoveMath.SLIDE_SPEED * MoveMath.SLIDE_TICKS > CoursePlan.LOW_GAP_DEPTH + 2, "滑りが足りない");
		// 走り跳びでは届かず、大ジャンプなら余裕がある谷
		double sprintJump = 0.36 * MoveMath.airTicks(JUMP);
		check(h, CoursePlan.BIG_GAP > sprintJump + 1 && CoursePlan.BIG_GAP + 2 <= MoveMath.BIG_JUMP_DISTANCE, "谷の幅 " + sprintJump);
		check(h, CoursePlan.STEP_UP > jump && CoursePlan.STEP_UP + 0.5 < jump + twice, "段の高さ");
		check(h, CoursePlan.SHAFT_RISE > jump + twice && CoursePlan.SHAFT_RISE + 1 < jump + MoveMath.MAX_WALL_KICKS * twice, "縦穴の高さ");
		// 滑空: 滑空時間の水平距離が谷より長く、その間に落ちる高さは段差と跳んだ高さで足りる
		double reach = AIR_SPEED * MoveMath.GLIDE_TICKS;
		check(h, reach > CoursePlan.GLIDE_GAP + 1, "滑空の距離 " + reach);
		double fallTicks = (jump + twice + CoursePlan.GLIDE_DROP) / MoveMath.GLIDE_FALL;
		check(h, Math.min(fallTicks, MoveMath.GLIDE_TICKS) * AIR_SPEED > CoursePlan.GLIDE_GAP + 1, "着地まで持たない");
		h.succeed();
	}

	/** 天井が跳躍の邪魔をせず、戻る場所は立てて、幕は通り道をふさぐ。 */
	@GameTest
	public void courseIsSound(GameTestHelper h) {
		for (CoursePlan.Lesson l : CoursePlan.Lesson.values()) {
			CoursePlan.Section s = CoursePlan.section(l);
			int sz = (int) Math.floor(s.startZ());
			check(h, !CoursePlan.get(0, s.f0(), sz).passable() && CoursePlan.get(0, s.f0() + 1, sz).passable()
				&& CoursePlan.get(0, s.f0() + 2, sz).passable(), "立てない " + l);
			check(h, Math.max(s.f0(), s.f1()) + MoveMath.BIG_JUMP_HEIGHT + 2 < CoursePlan.CEILING, "天井が低い " + l);
			if (l != CoursePlan.Lesson.EXIT) {
				Set<CoursePlan.Spot> curtain = new HashSet<>(CoursePlan.curtain(l));
				for (int x = -CoursePlan.HALF; x <= CoursePlan.HALF; x++)
					for (int y = s.f1() + 1; y < CoursePlan.CEILING; y++)
						check(h, !CoursePlan.get(x, y, s.z1()).passable(), "幕に隙間 " + l);
				for (CoursePlan.Spot c : curtain) check(h, c.z() == s.z1(), "幕の位置 " + l);
			}
			for (CoursePlan.Spot d : CoursePlan.dolls(l)) {
				check(h, !CoursePlan.get(d.x(), d.y() - 1, d.z()).passable() && CoursePlan.get(d.x(), d.y(), d.z()).passable()
					&& CoursePlan.get(d.x(), d.y() + 1, d.z()).passable(), "人形の足場 " + l);
			}
		}
		check(h, CoursePlan.MAX_X - CoursePlan.MIN_X < CourseBuilder.SPACING / 2, "隣と重なる");
		h.succeed();
	}

	/** 歩くだけの区画は、仕掛けを解けば金の床まで（横と後ろ以外は）通れる。 */
	@GameTest
	public void ventAndRoomsAreOpen(GameTestHelper h) {
		for (CoursePlan.Lesson l : CoursePlan.Lesson.values()) {
			switch (l) {
				case BIG_JUMP, DOUBLE_JUMP, WALL_KICK, GLIDE, SLIDE -> {}
				default -> check(h, walks(l), "先へ進めない " + l);
			}
		}
		h.succeed();
	}

	private static boolean walks(CoursePlan.Lesson l) {
		CoursePlan.Section s = CoursePlan.section(l);
		int y = s.f0() + 1;
		Set<CoursePlan.Spot> opened = new HashSet<>(CoursePlan.vent());
		opened.addAll(CoursePlan.fence());
		Set<CoursePlan.Spot> seen = new HashSet<>();
		ArrayDeque<CoursePlan.Spot> q = new ArrayDeque<>();
		q.add(new CoursePlan.Spot(0, y, s.z0() + 1));
		while (!q.isEmpty()) {
			CoursePlan.Spot c = q.poll();
			if (c.z() >= s.z1() - 1) return true;
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				CoursePlan.Spot n = new CoursePlan.Spot(c.x() + d[0], y, c.z() + d[1]);
				if (n.z() <= s.z0() - 1 || Math.abs(n.x()) > CoursePlan.HALF || !open(n, opened) || !seen.add(n)) continue;
				q.add(n);
			}
		}
		return false;
	}

	private static boolean open(CoursePlan.Spot p, Set<CoursePlan.Spot> opened) {
		for (int up = 0; up < 2; up++) {
			CoursePlan.Spot c = new CoursePlan.Spot(p.x(), p.y() + up, p.z());
			if (!opened.contains(c) && !CoursePlan.get(c.x(), c.y(), c.z()).passable()) return false;
		}
		return !CoursePlan.get(p.x(), p.y() - 1, p.z()).passable();
	}
}
