package amaguri.karakuri.hack;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** 担当: hack のゲームテスト。純粋関数だけを確認する。 */
public class HackTests {
	private static final int SEEDS = 2000;

	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	private static long seed(int i) {
		return i * 0x9E3779B97F4A7C15L + 12345;
	}

	/** 盤が解けていない状態で始まり、最短手数が難度どおりで、その手順で解ける。 */
	private static void verify(GameTestHelper h, int kind) {
		for (int i = 0; i < SEEDS; i++) {
			for (int level = 1; level <= 3; level++) {
				HackBoard b = HackBoard.create(seed(i), level, kind);
				String at = " kind=" + kind + " seed=" + i + " level=" + level;
				check(h, !b.solved(), "最初から解けている" + at);
				int[] path = b.solve();
				int want = kind == HackBoard.GEARS ? level : level * 2;
				check(h, path.length == want, "最短手数 " + path.length + at);
				for (int m : path) check(h, b.apply(m), "手が通らない" + at);
				check(h, b.solved(), "解けない" + at);
			}
		}
		h.succeed();
	}

	@GameTest
	public void gearBoards(GameTestHelper h) {
		verify(h, HackBoard.GEARS);
	}

	@GameTest
	public void shadowBoards(GameTestHelper h) {
		verify(h, HackBoard.SHADOW);
	}

	@GameTest
	public void sameSeedAndBadMoves(GameTestHelper h) {
		int gears = 0;
		for (int i = 0; i < 200; i++) {
			HackBoard a = HackBoard.create(seed(i), 3), b = HackBoard.create(seed(i), 3);
			check(h, a.kind() == b.kind() && java.util.Arrays.equals(a.solve(), b.solve()), "同じ種で盤が違う " + i);
			if (a.kind() == HackBoard.GEARS) gears++;
			check(h, !a.apply(-1) && !a.apply(1000) && !a.apply(Integer.MIN_VALUE), "範囲外の手が通った " + i);
		}
		check(h, gears > 60 && gears < 140, "盤の種類が偏っている " + gears);
		check(h, HackBoard.limitTicks(1) == 600 && HackBoard.limitTicks(2) == 800 && HackBoard.limitTicks(3) == 1000, "制限時間");
		h.succeed();
	}
}
