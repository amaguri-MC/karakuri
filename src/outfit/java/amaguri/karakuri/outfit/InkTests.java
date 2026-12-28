package amaguri.karakuri.outfit;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.move.MoveMath;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** 担当: 墨師と奈落番のゲームテスト。 */
public class InkTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void dragon(GameTestHelper h) {
		for (double pitch : new double[] {-1.5, -0.3, 0, 0.8, 1.5}) for (double rise : new double[] {0, 3.25, 8}) {
			int data = InkMath.packDragon(pitch, rise, 1.5);
			check(h, Math.abs(InkMath.dragonPitch(data) - pitch) < 0.002 && Math.abs(InkMath.dragonRise(data) - rise) < 0.02 && Math.abs(InkMath.dragonWide(data) - 1.5) < 0.02, "龍の詰め込み");
		}
		Vec3 a = new Vec3(0, 1.3, 0), b = new Vec3(0, 1.3, 10);
		check(h, Math.abs(InkMath.away(a, b, 0, 1.5, 1, 5) - 1) < 1.0e-6, "横の距離");
		check(h, Math.abs(InkMath.away(a, b, 3.3, 5, 0, 5) - 2) < 1.0e-6, "上の相手");
		check(h, Math.abs(InkMath.away(a, b, 0, 1.5, 0, 13) - 3) < 1.0e-6, "先の相手");
		check(h, Math.abs(InkMath.away(new Vec3(0, 1, 0), new Vec3(0, 6, 0), 4, 5, 1, 0) - 1) < 1.0e-6, "真上へ昇る間");
		h.succeed();
	}

	@GameTest
	public void lengths(GameTestHelper h) {
		check(h, InkMath.blindTicks(120, false, false) == 120 && InkMath.blindTicks(120, false, true) == 72 && InkMath.blindTicks(120, true, false) == 40, "目の墨の長さ");
		check(h, !InkMath.aimsFloor(-Math.sin(Math.toRadians(8)), 11.5) && InkMath.aimsFloor(-Math.sin(Math.toRadians(20)), 4.4) && !InkMath.aimsFloor(-1, 0.5), "せりを出す床の選び方");
		int claps = 0;
		for (int i = 0; i <= InkMath.FINALE_OPEN; i++) if (InkMath.clap(i)) claps++;
		check(h, claps == 7 && InkMath.clap(InkMath.FINALE_SHUT), "拍子木");
		// せりに乗った人は、いちばん上の段が固まるまでに抜けている
		double y = 0, v = MoveMath.velocityForHeight(InkMath.RISER_HEIGHT + 0.7);
		int over = 0;
		for (int t = 1; t <= 40; t++) {
			y += v;
			v = (v - MoveMath.GRAVITY) * MoveMath.DRAG_Y;
			if (t >= InkMath.layerAt(InkMath.RISER_HEIGHT - 1) && y > InkMath.RISER_HEIGHT) over++;
		}
		check(h, over >= 5, "せりの上に乗れる " + over);
		h.succeed();
	}

	/** せりの当たりは、使う人がいなければ自分で空気へ戻る。 */
	@GameTest(maxTicks = 120)
	public void riserFades(GameTestHelper h) {
		BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
		RiserBlock.place(h.getLevel(), at);
		check(h, h.getLevel().getBlockState(at).is(RiserBlock.BLOCK), "置ける");
		h.succeedWhen(() -> check(h, h.getLevel().getBlockState(at).isAir(), "せりが残った"));
	}

	/** 崩しは人形に効き、倒れたら何も起きない。 */
	@GameTest
	public void topple(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
		GuardEntity g = Guards.spawn(level, at, GuardKind.SENTRY, List.of(at));
		g.setNoAi(true);
		g.topple();
		boolean stunned = g.act() == amaguri.karakuri.guard.Act.STUN;
		g.discard();
		check(h, stunned, "崩れる");
		h.succeed();
	}
}
