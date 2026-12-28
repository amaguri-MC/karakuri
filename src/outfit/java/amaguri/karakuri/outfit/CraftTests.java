package amaguri.karakuri.outfit;

import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** 飴細工師・凧師・獅子舞の道具の試験。 */
public class CraftTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	/** 橋は歩いて渡れる段差だけでつながり、水平なら足元と同じ高さになる。 */
	@GameTest
	public void bridge(GameTestHelper h) {
		for (int deg = 0; deg < 360; deg += 23) for (double slope : new double[] {-0.5, 0, 0.3, 0.5}) {
			double dx = Math.cos(Math.toRadians(deg)), dz = Math.sin(Math.toRadians(deg));
			List<CraftMath.Plank> all = CraftMath.planks(0.4, 64, 0.7, dx, dz, 14, slope);
			for (CraftMath.Plank a : all) {
				check(h, a.step() >= 1 && a.step() <= 4, "段の範囲");
				if (slope == 0) check(h, a.y() == 63 && a.step() == 4, "水平の高さ");
				for (CraftMath.Plank b : all) {
					if (Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()) == 1)
						check(h, Math.abs(a.y() + a.step() / 4.0 - b.y() - b.step() / 4.0) <= 0.51, "歩いて上がれない段 " + deg + " " + slope);
				}
			}
			check(h, all.size() <= 120 && all.get(all.size() - 1).along() > 12.5, "長さ " + all.size());
		}
		for (CraftMath.Plank k : CraftMath.planks(0.5, 64, 0.5, 1, 0, 14, CraftMath.BRIDGE_RAMP)) {
			check(h, k.along() > 1 || k.y() == 63 && k.step() == 4, "足元がふさがる");
			check(h, k.along() < 2 || k.y() >= 64, "床に埋まる");
		}
		check(h, CraftMath.slope(20, 4) == 0.5 && CraftMath.slope(-1, 4) == -0.25, "傾きの限り");
		h.succeed();
	}

	/** 飴は壁を越えず、段を少しだけ上り、低い方へ流れる。 */
	@GameTest
	public void spread(GameTestHelper h) {
		Map<Long, CraftMath.Cell> open = CraftMath.spread((x, z, near) -> 0, 0.5, 0, 0.5, 12);
		check(h, open.size() > 400 && open.size() < 480, "広さ " + open.size());
		Map<Long, CraftMath.Cell> wall = CraftMath.spread((x, z, near) -> x >= 3 ? Double.NaN : x <= -3 ? -1 : 0, 0.5, 0, 0.5, 12);
		check(h, !wall.containsKey(CraftMath.key(3, 0)) && !wall.containsKey(CraftMath.key(8, 0)), "壁の向こう");
		check(h, wall.get(CraftMath.key(-5, 0)).y() == -1, "低い方へ");
		check(h, !CraftMath.spread((x, z, near) -> x > 0 ? 1 : 0, 0.5, 0, 0.5, 5).containsKey(CraftMath.key(2, 0)), "高い段");
		h.succeed();
	}

	/** 効果のなくなった橋の板は、自分から消える。 */
	@GameTest(maxTicks = 40)
	public void plankVanishes(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos live = h.absolutePos(new BlockPos(1, 2, 1)), left = h.absolutePos(new BlockPos(3, 2, 1));
		check(h, CandyBridgeBlock.place(level, live, 2, 4), "置けない");
		check(h, !CandyBridgeBlock.place(level, live, 2, 4), "二重に置ける");
		// 途中で落ちて置き去りになった板の代わり
		level.setBlock(left, CandyBridgeBlock.BLOCK.defaultBlockState(), CandyBridgeBlock.FLAGS);
		level.scheduleTick(left, CandyBridgeBlock.BLOCK, 4);
		h.runAfterDelay(12, () -> {
			check(h, level.getBlockState(left).isAir(), "置き去りの板が残った");
			check(h, level.getBlockState(live).is(CandyBridgeBlock.BLOCK), "使っている板が消えた");
			CandyBridgeBlock.remove(level, live);
			check(h, level.getBlockState(live).isAir(), "片付かない");
			h.succeed();
		});
	}

	@GameTest
	public void rules(GameTestHelper h) {
		check(h, CraftMath.holdTicks(60, false, false) == 60 && CraftMath.holdTicks(60, true, false) == 36 && CraftMath.holdTicks(60, false, true) == 30, "止める長さ");
		check(h, CraftMath.facing(0, 0, 3, 65) && CraftMath.facing(0, 2, 1.2, 65) && !CraftMath.facing(0, 0, -3, 65) && !CraftMath.facing(90, 3, 0, 65), "受ける向き");
		double[] a = {0, 1, 0}, b = {10, 1, 4};
		for (int lane = 0; lane < 3; lane++) {
			double[] s = CraftMath.arc(a, b, 0, lane), e = CraftMath.arc(a, b, 1, lane);
			check(h, Math.abs(s[0]) < 1e-9 && Math.abs(e[0] - 10) < 1e-9 && Math.abs(e[2] - 4) < 1e-9, "小鳥の道");
		}
		h.succeed();
	}
}
