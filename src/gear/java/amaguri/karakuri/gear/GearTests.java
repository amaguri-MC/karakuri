package amaguri.karakuri.gear;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** 担当: gear のゲームテスト。純粋関数だけを確認する。 */
public class GearTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1e-9;
	}

	private static Gear gear(int uid, GearType kind, int level, int x, int y) {
		return new Gear(uid, kind, level, x, y, false);
	}

	@GameTest
	public void placement(GameTestHelper h) {
		List<Gear> board = List.of(gear(1, GearType.SPRING, 1, 0, 0));
		check(h, GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 2, 0), 10), "空きマスには置ける");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 1, 0), 10), "重なりは置けない");
		check(h, !GearMath.canPlace(board, gear(2, GearType.WIND, 1, 3, 1), 10), "はみ出しは置けない");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SPRING, 1, 0, 2), 10), "同じ種類は2個置けない");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 2, 0), 4), "動力超過は置けない");
		check(h, GearMath.canPlace(board, gear(1, GearType.SPRING, 1, 1, 0), 3), "自分の古い位置は無視する");
		Loadout l = GearLogic.add(Loadout.EMPTY, GearType.SLIDE, 1);
		check(h, GearLogic.place(l, 1, Integer.MAX_VALUE, 0, false) == null, "巨大な座標は弾く");
		check(h, GearLogic.place(l, 99, 0, 0, false) == null, "持っていない歯車は置けない");
		check(h, GearLogic.remove(l, 1) == null, "はめていない歯車は外せない");
		h.succeed();
	}

	@GameTest
	public void meshBonus(GameTestHelper h) {
		// 上限の確認用に、盤には置けない同じ種類の並びを直接渡す
		Gear center = gear(1, GearType.SLIDE, 1, 1, 1);
		List<Gear> gears = new ArrayList<>(List.of(center));
		int[][] around = {{0, 1}, {2, 1}, {1, 0}, {1, 2}};
		double[] expected = {0.1, 0.2, 0.3, 0.3};
		for (int i = 0; i < around.length; i++) {
			gears.add(gear(i + 2, GearType.SLIDE, 1, around[i][0], around[i][1]));
			check(h, near(GearMath.mesh(gears, center), expected[i]), "噛み合い " + (i + 1) + "個");
		}
		List<Gear> wild = List.of(gear(1, GearType.WILD_HORSE, 1, 0, 0), gear(2, GearType.SHOW_OFF, 1, 2, 0));
		check(h, GearMath.mesh(wild, wild.get(0)) == 0 && GearMath.mesh(wild, wild.get(1)) == 0, "暴れ歯車は噛み合わない");
		h.succeed();
	}

	@GameTest
	public void levels(GameTestHelper h) {
		double base = GearMath.stat(List.of(gear(1, GearType.SLIDE, 1, 0, 0)), Stat.SLIDE_DISTANCE) - 1;
		double max = GearMath.stat(List.of(gear(1, GearType.SLIDE, 5, 0, 0)), Stat.SLIDE_DISTANCE) - 1;
		check(h, near(max, base * 2), "Lv5は基本の2倍");
		Loadout l = GearLogic.addOil(GearLogic.add(Loadout.EMPTY, GearType.SLIDE, 1), 150);
		for (int i = 0; i < 4; i++) {
			l = GearLogic.upgrade(l, 1);
			check(h, l != null, "油150で最大まで上がる");
		}
		check(h, l.oil() == 0 && l.gears().get(0).level() == 5, "油の合計は150");
		check(h, GearLogic.upgrade(GearLogic.addOil(l, 500), 1) == null, "Lv5より上はない");
		Loadout wild = GearLogic.addOil(GearLogic.add(Loadout.EMPTY, GearType.WILD_HORSE, 1), 500);
		check(h, GearLogic.upgrade(wild, 1) == null, "暴れ歯車は強化できない");
		h.succeed();
	}

	@GameTest
	public void drops(GameTestHelper h) {
		double wild = 0, total = 0;
		for (GearType t : GearType.values()) {
			total += GearLogic.weight(t);
			if (t.wild()) wild += GearLogic.weight(t);
		}
		check(h, near(total, 1) && near(wild, 0.15), "暴れ歯車は合計15%");
		check(h, GearLogic.roll(0, Set.of()) != null && GearLogic.roll(0.999999, Set.of()) != null, "抽選の両端");
		for (double r : new double[] {0, 0.5, 0.999999}) {
			check(h, Set.copyOf(GearLogic.pickThree(() -> r)).size() == 3, "3択は異なる3種");
		}
		Loadout l = Loadout.EMPTY;
		for (int i = 0; i < GearLogic.MAX_GEARS + 1; i++) l = GearLogic.add(l, GearType.SLIDE, 1);
		check(h, l.gears().size() == GearLogic.MAX_GEARS && l.oil() == GearLogic.OVERFLOW_OIL, "溢れたら油10");
		check(h, GearLogic.addPower(l, 999).power() == Loadout.MAX_POWER, "動力の上限は20");
		check(h, GearLogic.starter().gears().size() == 3, "最初は3個");
		h.succeed();
	}
}
