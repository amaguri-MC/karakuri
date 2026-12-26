package amaguri.karakuri.guard;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/** 担当: guard のゲームテスト。 */
public class GuardTests {
	private static void check(boolean cond, String msg) {
		if (!cond) throw new IllegalStateException("GuardTests: " + msg);
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1.0e-6;
	}

	@GameTest
	public void detectTime(GameTestHelper h) {
		check(near(GuardLogic.detectTicks(0, 1), 8), "0m");
		check(near(GuardLogic.detectTicks(5, 1), 8), "5m");
		check(near(GuardLogic.detectTicks(10.5, 1), 16), "middle");
		check(near(GuardLogic.detectTicks(16, 1), 24), "16m");
		check(near(GuardLogic.detectTicks(16, 1.15), 27.6), "gear");
		h.succeed();
	}

	@GameTest
	public void view(GameTestHelper h) {
		// yaw 0 は +Z が正面
		check(GuardLogic.inView(0, 0, 0, 15, false), "front");
		check(!GuardLogic.inView(0, 0, 0, 17, false), "too far");
		check(!GuardLogic.inView(0, 0, 0, 13, true), "crouch far");
		check(GuardLogic.inView(0, 0, 0, 11, true), "crouch near");
		check(GuardLogic.inView(0, Math.sin(Math.toRadians(49)) * 5, 0, Math.cos(Math.toRadians(49)) * 5, false), "49deg");
		check(!GuardLogic.inView(0, Math.sin(Math.toRadians(51)) * 5, 0, Math.cos(Math.toRadians(51)) * 5, false), "51deg");
		check(!GuardLogic.inView(0, 0, 0, -3, false), "behind");
		check(!GuardLogic.inView(0, 0, 8, 1, false), "above");
		check(GuardLogic.inView(90, -5, 0, 0, false), "yaw 90 is -X");
		h.succeed();
	}

	@GameTest
	public void backstab(GameTestHelper h) {
		check(GuardLogic.isBehind(0, 0, -2), "back");
		check(GuardLogic.isBehind(180, 0, 2), "back rotated");
		check(!GuardLogic.isBehind(0, 2, 0), "side");
		check(GuardLogic.isBehind(0, Math.sin(Math.toRadians(121)), Math.cos(Math.toRadians(121))), "121deg");
		check(!GuardLogic.isBehind(0, Math.sin(Math.toRadians(119)), Math.cos(Math.toRadians(119))), "119deg");
		check(GuardLogic.backstab(true, true, false), "stop");
		check(!GuardLogic.backstab(true, true, true), "alerted");
		check(!GuardLogic.backstab(false, true, false), "arrow");
		h.succeed();
	}

	@GameTest
	public void numbers(GameTestHelper h) {
		check(near(GuardLogic.bossHealth(0), 200), "boss 0");
		check(near(GuardLogic.bossHealth(1), 200), "boss 1");
		check(near(GuardLogic.bossHealth(4), 500), "boss 4");
		double s = GuardLogic.speed(1, true);
		check(near(s * s, 0.3), "slow");
		check(GuardLogic.stompHits(4.9, 0, true), "stomp");
		check(!GuardLogic.stompHits(4.9, 0, false), "jump");
		check(!GuardLogic.stompHits(5.1, 0, true), "outside");
		h.succeed();
	}

	@GameTest
	public void spawns(GameTestHelper h) {
		GuardEntity g = Guards.spawn(h.getLevel(), h.absoluteVec(new Vec3(1.5, 2, 1.5)), false, List.of());
		check(g.isAlive() && g.getMaxHealth() == 40, "health");
		check(!g.removeWhenFarAway(1.0e9), "persistent");
		check(Guards.TYPE.isAllowedInPeaceful(), "peaceful");
		g.discard();
		h.succeed();
	}
}
