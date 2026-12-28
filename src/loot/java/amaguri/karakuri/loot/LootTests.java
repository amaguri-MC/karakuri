package amaguri.karakuri.loot;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;

/** 担当: loot のゲームテスト。 */
public class LootTests {
	private static void check(boolean cond, String msg) {
		if (!cond) throw new IllegalStateException("LootTests: " + msg);
	}

	@GameTest
	public void odds(GameTestHelper h) {
		check(LootRules.count(0) == 1 && LootRules.count(0.5) == 2 && LootRules.count(0.99) == 3, "count");
		check(LootRules.weight(LootKind.HEAL_S, 10, 20, 100, true) == 2 * LootKind.HEAL_S.weight, "low health");
		check(LootRules.weight(LootKind.HEAL_S, 11, 20, 100, true) == LootKind.HEAL_S.weight, "healthy");
		check(LootRules.weight(LootKind.ENERGY_L, 20, 20, 30, true) == 2 * LootKind.ENERGY_L.weight, "low energy");
		check(LootRules.weight(LootKind.OIL, 20, 20, 100, false) == 0, "no oil outside");
		check(LootRules.pick(0, 20, 20, 100, true) == LootKind.HEAL_S, "first");
		check(LootRules.pick(0.999999, 20, 20, 100, true) == LootKind.OIL, "last");
		// 乱数が常に0なら歯車の抽選に通る
		check(LootRules.roll(() -> 0, 20, 20, 100, true).equals(List.of(LootKind.GEAR)), "gear");
		check(!LootRules.roll(() -> 0, 20, 20, 100, false).contains(LootKind.GEAR), "no gear outside");
		check(LootRules.roll(() -> 0.5, 20, 20, 100, true).size() == 2, "two");
		check(LootRules.amount(LootKind.OIL, 0) == 3 && LootRules.amount(LootKind.OIL, 0.999) == 6, "oil");
		check(LootRules.amount(LootKind.HEAL_L, 0) == 10 && LootRules.amount(LootKind.ENERGY_S, 0) == 15, "amount");
		h.succeed();
	}

	@GameTest
	public void wants(GameTestHelper h) {
		check(!LootRules.wants(LootKind.HEAL_S, 20, 20, 0), "full health");
		check(LootRules.wants(LootKind.HEAL_L, 19, 20, 100), "hurt");
		check(!LootRules.wants(LootKind.ENERGY_S, 1, 20, 100), "full energy");
		check(LootRules.wants(LootKind.ENERGY_L, 20, 20, 50), "tired");
		check(LootRules.wants(LootKind.OIL, 20, 20, 100) && LootRules.wants(LootKind.GEAR, 20, 20, 100), "shared");
		h.succeed();
	}

	private static int orbs(GameTestHelper h, BlockPos at) {
		return h.getLevel().getEntitiesOfClass(LootOrb.class, new AABB(at).inflate(1.5)).size();
	}

	@GameTest
	public void onceOnly(GameTestHelper h) {
		BlockPos rel = new BlockPos(2, 2, 2);
		h.setBlock(rel, LootInit.CRATE);
		BlockPos at = h.absolutePos(rel);
		check(Crates.hit(h.getLevel(), at, null, 1), "break");
		int n = orbs(h, at);
		check(n >= 1 && n <= 3, "count " + n);
		check(!Crates.hit(h.getLevel(), at, null, 1), "twice");
		check(orbs(h, at) == n, "duplicated");
		h.succeed();
	}

	@GameTest
	public void lockerTakesTwo(GameTestHelper h) {
		BlockPos rel = new BlockPos(2, 2, 2);
		BlockPos at = h.absolutePos(rel);
		LockerBlock.place(h.getLevel(), at, Direction.SOUTH);
		check(Crates.hit(h.getLevel(), at, null, 1), "first");
		// 同じ瞬間の上段への当たりは数えない
		check(Crates.hit(h.getLevel(), at.above(), null, 1), "same tick");
		check(h.getLevel().getBlockState(at).is(LootInit.LOCKER), "still there");
		h.runAfterDelay(2, () -> {
			check(Crates.hit(h.getLevel(), at.above(), null, 1), "second");
			check(h.getLevel().getBlockState(at).isAir() && h.getLevel().getBlockState(at.above()).isAir(), "both halves");
			check(!Crates.hit(h.getLevel(), at, null, 1), "gone");
			h.succeed();
		});
	}
}
