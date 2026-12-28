package amaguri.karakuri.outfit;

import amaguri.karakuri.Outfit;
import java.util.Arrays;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** 担当: outfit のゲームテスト（純粋関数のみ）。 */
public class OutfitTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void costs(GameTestHelper h) {
		int[][] expected = {{25, 25, 10, 50}, {15, 25, 25, 60}, {25, 20, 35, 60}, {20, 20, 25, 60}, {15, 35, 30, 70},
			{20, 25, 15, 65}, {25, 20, 25, 65}, {15, 25, 30, 70}, {20, 30, 20, 65}, {15, 35, 20, 70}};
		for (Outfit o : Outfit.values()) {
			int[] actual = Arrays.stream(o.skills).mapToInt(Outfit.Skill::cost).toArray();
			check(h, Arrays.equals(actual, expected[o.ordinal()]), "費用 " + o.jaName);
		}
		h.succeed();
	}

	@GameTest
	public void ranges(GameTestHelper h) {
		Vec3 o = Vec3.ZERO;
		check(h, OutfitMath.within(o, new Vec3(3, 0, 0), 3) && !OutfitMath.within(o, new Vec3(3, 1, 0), 3), "球の範囲");
		check(h, OutfitMath.onFloor(o, new Vec3(4, 2, 0), 4) && !OutfitMath.onFloor(o, new Vec3(0, 3, 0), 4), "床の範囲");
		Vec3 look = new Vec3(0, 0, 1);
		check(h, OutfitMath.aimDistance(o, look, new Vec3(0.5, 0, 10), 24, 1) == 10, "照準");
		check(h, OutfitMath.aimDistance(o, look, new Vec3(0, 0, -2), 24, 1) < 0, "後ろは狙えない");
		check(h, OutfitMath.inFront(o, look, new Vec3(0, 0, 5), 5) && !OutfitMath.inFront(o, look, new Vec3(3, 0, 1), 5), "前方");
		h.succeed();
	}

	@GameTest
	public void modifiers(GameTestHelper h) {
		check(h, Math.abs(OutfitMath.rusted(100, 1) - 120) < 0.01f, "ネジ1回");
		check(h, Math.abs(OutfitMath.rusted(100, 9) - 160) < 0.01f, "ネジは3回まで");
		check(h, OutfitMath.sheltered(6, true) == 3 && OutfitMath.sheltered(6, false) == 6, "大黒柱");
		check(h, OutfitMath.bindTicks(false) == 180 && OutfitMath.bindTicks(true) == 60, "影ぬいの長さ");
		h.succeed();
	}

	@GameTest
	public void screen(GameTestHelper h) {
		OutfitMath.Wall wall = new OutfitMath.Wall(true, 0, 0, 0);
		check(h, wall.blocksSight(new Vec3(0, 1.3, -3), new Vec3(0, 1.6, 3)), "視線を止める");
		check(h, !wall.blocksSight(new Vec3(4, 1.3, -3), new Vec3(4, 1.6, 3)), "横は見える");
		check(h, !wall.blocksSight(new Vec3(0, 5, -3), new Vec3(0, 5, 3)), "上は見える");
		check(h, wall.blocksMove(new Vec3(0, 0, -0.35), new Vec3(0, 0, -0.25), 0.3, 1.5), "進めない");
		check(h, !wall.blocksMove(new Vec3(0, 0, -0.25), new Vec3(0, 0, -0.35), 0.3, 1.5), "離れられる");
		check(h, wall.blocksMove(new Vec3(0, 0, -1), new Vec3(0, 0, 1), 0.3, 1.5), "飛び越せない");
		h.succeed();
	}

	/** 強くした値の約束。手帳と見た目もこの値を使う。 */
	@GameTest
	public void strong(GameTestHelper h) {
		amaguri.karakuri.Tune t = amaguri.karakuri.Tune.PLAIN;
		check(h, Math.abs(SkillMath.rustRate(t, 3, false) - 0.6) < 1.0e-6 && Math.abs(SkillMath.rustRate(t, 9, true) - 0.45) < 1.0e-6, "ネジ3本");
		check(h, SkillMath.slowFrail(t, true) < SkillMath.slowFrail(t, false) && SkillMath.seeFrail(t, true) < SkillMath.seeFrail(t, false), "親方には弱く");
		check(h, SkillMath.bindTicks(t, true) * 3 <= SkillMath.bindTicks(t, false), "親方は長く縫えない");
		check(h, SkillMath.CHIME_HIT * 1.6 < 2400 * 0.2, "鐘だけで親方が倒れない");
		h.succeed();
	}

	/** 印は、付けた数の上限を守り、消した後も落ちない。 */
	@GameTest
	public void marks(GameTestHelper h) {
		Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
		amaguri.karakuri.guard.GuardEntity g = amaguri.karakuri.guard.Guards.spawn(h.getLevel(), at, false, java.util.List.of());
		g.setNoAi(true);
		for (Mark m : Mark.values()) Marks.put(g, m, 99, 40, null);
		Marks.clear(g, Mark.RUST);
		Marks.clear(g, Mark.RUST);
		g.discard();
		Marks.put(g, Mark.INK, 1, 0, null);
		check(h, Mark.byIndex(-1) == null && Mark.byIndex(Mark.values().length) == null, "番号の外");
		h.succeed();
	}
}
