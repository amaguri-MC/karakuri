package amaguri.karakuri.move;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: move のゲームテスト（純粋関数のみ）。 */
public class MoveTests {
	private static void near(double actual, double expected, String what) {
		if (Math.abs(actual - expected) > Math.abs(expected) * 0.1) {
			throw new IllegalStateException("move test failed: " + what + " = " + actual + " (expected " + expected + ")");
		}
	}

	@GameTest
	public void slide(GameTestHelper h) {
		near(MoveMath.SLIDE_SPEED * 20, 9, "slide speed");
		near(MoveMath.SLIDE_SPEED * MoveMath.slideTicks(1), 7.2, "slide distance");
		near(MoveMath.SLIDE_SPEED * MoveMath.slideTicks(1.15), 7.2 * 1.15, "slide distance with gear");
		h.succeed();
	}

	@GameTest
	public void jumps(GameTestHelper h) {
		for (double mult : new double[] {1, 1.15, 2}) {
			double v = MoveMath.bigJumpVelocity(mult);
			near(MoveMath.apex(v), 5 * mult, "big jump height x" + mult);
			near(MoveMath.bigJumpSpeed(mult) * MoveMath.airTicks(v), 12, "big jump distance x" + mult);
		}
		near(MoveMath.apex(MoveMath.velocityForHeight(1.5)), 1.5, "double jump height");
		h.succeed();
	}

	@GameTest
	public void glideAndNoise(GameTestHelper h) {
		near(MoveMath.glideTicks(1), 60, "glide ticks");
		near(MoveMath.noiseBase(true, true, true, false), 8, "slide noise");
		near(MoveMath.noiseBase(false, true, true, false), 1, "sneak noise");
		near(MoveMath.noiseBase(false, true, false, false), 6, "walk noise");
		near(MoveMath.noiseBase(false, true, false, true), 12, "sprint noise");
		near(MoveMath.noiseBase(false, false, false, false), 0, "still noise");
		h.succeed();
	}

	@GameTest
	public void wire(GameTestHelper h) {
		double[] v = MoveMath.wireVelocity(12, 6, false);
		int t = 9;
		double x = 0, f = v[0];
		for (int i = 0; i < t; i++) {
			x += f;
			f *= MoveMath.AIR_FRICTION;
		}
		near(x, 12, "wire horizontal");
		near(MoveMath.heightAfter(v[1], t), 7, "wire height");
		h.succeed();
	}
}
