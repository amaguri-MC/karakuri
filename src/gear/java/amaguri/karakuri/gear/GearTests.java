package amaguri.karakuri.gear;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearText;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stage;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Tune;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

	/** 種類の数・名前・得と損・全部の値に歯車があること。 */
	@GameTest
	public void catalogue(GameTestHelper h) {
		int wild = 0, two = 0;
		Set<String> names = new HashSet<>();
		Set<Stat> covered = EnumSet.noneOf(Stat.class);
		for (GearType t : GearType.values()) {
			check(h, names.add(t.jaName), "同じ名前 " + t.jaName);
			check(h, t.w >= 1 && t.h >= 1 && t.w <= 2 && t.h <= 2 && t.cost >= 1 && t.cost <= 7, "大きさと動力 " + t);
			boolean good = false, bad = false;
			for (Map.Entry<Stat, Double> e : t.effects.entrySet()) {
				covered.add(e.getKey());
				if (GearText.good(e.getKey(), e.getValue())) good = true;
				else bad = true;
			}
			check(h, good, "得が無い " + t);
			check(h, t.wild() == bad, "損は暴れ歯車にだけ、必ずある " + t);
			check(h, !GearText.line(t, 1, 0).isEmpty() && !t.note.isEmpty(), "説明 " + t);
			if (t.wild()) wild++;
			if (t.second != null) {
				two++;
				check(h, t.effects.size() == 2 && !t.wild(), "合わせ歯車は2つの効果 " + t);
			}
		}
		check(h, GearType.values().length >= 48 && wild >= 12 && two >= 10, "種類の数");
		check(h, covered.size() == Stat.values().length, "歯車の無い値がある " + covered.size());
		h.succeed();
	}

	/** 0.6.0 までの12種・4×4 の盤・動力20の持ち物が、そのまま読めて同じ効果になる。 */
	@GameTest
	public void oldSave(GameTestHelper h) {
		String[] old = {"SLIDE", "SPRING", "WIND", "COTTON", "SHADOW", "QUICK_CHANGE", "TIGHT_SPRING", "CHAIN", "PUFF", "STORE", "WILD_HORSE", "SHOW_OFF"};
		for (int i = 0; i < old.length; i++) check(h, GearType.valueOf(old[i]).ordinal() == i, "番号が変わった " + old[i]);
		String json = "{\"gears\":[{\"uid\":3,\"kind\":\"CHAIN\",\"level\":5,\"x\":2,\"y\":3,\"rot\":false},{\"uid\":7,\"kind\":\"TIGHT_SPRING\",\"level\":3,\"x\":3,\"y\":2,\"rot\":false},"
			+ "{\"uid\":9,\"kind\":\"WIND\",\"level\":1,\"x\":0,\"y\":0,\"rot\":true},{\"uid\":10,\"kind\":\"SHOW_OFF\",\"level\":1,\"x\":-1,\"y\":-1,\"rot\":false}],\"oil\":44,\"power\":20,\"next_uid\":11}";
		Loadout l = Loadout.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
		check(h, l.gears().size() == 4 && l.oil() == 44 && l.power() == 20 && l.nextUid() == 11, "読めない");
		for (Gear g : l.gears()) if (g.placed()) check(h, GearMath.canPlace(l.gears(), g, l.power()), "今の盤に収まらない " + g.kind());
		check(h, near(GearMath.stat(l.gears(), Stat.MELEE_SPEED), 1 + 0.10 * 2 * 1.1), "強化と噛み合い");
		check(h, GearLogic.addPower(l, 1).power() == 21, "動力は20から先へ伸びる");
		h.succeed();
	}

	@GameTest
	public void placement(GameTestHelper h) {
		List<Gear> board = List.of(gear(1, GearType.SPRING, 1, 0, 0));
		check(h, GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 2, 0), 10), "空きマスには置ける");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 1, 0), 10), "重なりは置けない");
		check(h, GearMath.canPlace(board, gear(2, GearType.WIND, 1, 4, 4), 10), "広がった隅に置ける");
		check(h, !GearMath.canPlace(board, gear(2, GearType.WIND, 1, 5, 1), 10), "横のはみ出しは置けない");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 0, 5), 10), "縦のはみ出しは置けない");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SPRING, 1, 0, 2), 10), "同じ種類は2個置けない");
		check(h, !GearMath.canPlace(board, gear(2, GearType.SLIDE, 1, 2, 0), 4), "動力超過は置けない");
		check(h, GearMath.canPlace(board, gear(1, GearType.SPRING, 1, 1, 0), 3), "自分の古い位置は無視する");
		Loadout l = GearLogic.add(Loadout.EMPTY, GearType.SLIDE, 1);
		check(h, GearLogic.place(l, 1, Integer.MAX_VALUE, 0, false) == null, "巨大な座標は弾く");
		check(h, GearLogic.place(l, 1, 5, 4, false) != null && GearLogic.place(l, 1, 6, 4, false) == null, "盤の右下");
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
		// 合わせ歯車は両隣の違う色と噛み合う
		List<Gear> two = List.of(gear(1, GearType.TWO_HANDED, 1, 1, 0), gear(2, GearType.LONG_WICK, 1, 0, 0), gear(3, GearType.POWDER_SPOON, 1, 3, 0), gear(4, GearType.COTTON, 1, 1, 1));
		check(h, near(GearMath.mesh(two, two.get(0)), 0.2) && near(GearMath.mesh(two, two.get(1)), 0.1) && GearMath.mesh(two, two.get(3)) == 0, "2色の噛み合い");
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

	/** 全部を最大ではめても、どの値も限りの中。力は0にも、上限より高くもならない。 */
	@GameTest
	public void limits(GameTestHelper h) {
		for (int pass = 0; pass < 3; pass++) {
			List<Gear> all = new ArrayList<>();
			for (GearType t : GearType.values()) {
				if (pass == 0 || pass == 1 == t.wild()) all.add(gear(all.size() + 1, t, 5, all.size() * 3, 0));
			}
			for (Stat s : Stat.values()) {
				double v = GearMath.stat(all, s);
				check(h, v >= s.min && v <= s.max && v > 0, "限りの外 " + s + " " + v);
			}
			for (int base : new int[] {10, 35, 70}) {
				double max = Loadout.ENERGY * GearMath.stat(all, Stat.ENERGY_MAX);
				int cost = GearMath.cost(base, GearMath.stat(all, Stat.SKILL_COST), max);
				check(h, cost >= 1 && cost <= max, "力 " + cost);
			}
		}
		check(h, GearMath.cost(70, 1.75, 50) == 50 && GearMath.cost(10, 0.3, 100) == 3 && GearMath.cost(25, 1, 100) == 25, "力の計算");
		check(h, near(Tune.forBoss(3), 2) && near(Tune.forBoss(0.5), 0.5), "親方には増えた分の半分");
		h.succeed();
	}

	@GameTest
	public void drops(GameTestHelper h) {
		Set<GearType> some = EnumSet.of(GearType.SLIDE, GearType.COTTON, GearType.WILD_HORSE);
		for (Stage stage : new Stage[] {null, Stage.MANSION, Stage.FOUNDRY, Stage.STATION}) {
			for (Set<GearType> owned : List.of(Set.<GearType>of(), some, EnumSet.allOf(GearType.class))) {
				double[] w = GearLogic.weights(owned, stage);
				double wild = 0, total = 0;
				for (GearType t : GearType.values()) {
					check(h, w[t.ordinal()] > 0, "出ない歯車 " + t);
					total += w[t.ordinal()];
					if (t.wild()) wild += w[t.ordinal()];
				}
				check(h, near(total, 1) && near(wild, GearLogic.WILD_CHANCE), "暴れ歯車は合計15%");
			}
		}
		double[] w = GearLogic.weights(some, null), manor = GearLogic.weights(Set.of(), Stage.MANSION);
		check(h, near(w[GearType.ROLLING_BALL.ordinal()], w[GearType.SLIDE.ordinal()] * GearLogic.FRESH), "持っていない物が出やすい");
		check(h, near(manor[GearType.COTTON.ordinal()], manor[GearType.SLIDE.ordinal()] * GearLogic.FAVOURED), "舞台の得意な色");
		check(h, GearLogic.roll(0, Set.of(), w) != null && GearLogic.roll(0.999999, Set.of(), w) != null, "抽選の両端");
		for (double r : new double[] {0, 0.5, 0.999999}) {
			check(h, Set.copyOf(GearLogic.pickThree(() -> r, w)).size() == 3, "3択は異なる3種");
			GearType prize = GearLogic.wild(r, some);
			check(h, prize.wild() && prize != GearType.WILD_HORSE, "親方のほうびは持っていない暴れ歯車");
			check(h, GearLogic.wild(r, EnumSet.allOf(GearType.class)).wild(), "全部持っていても暴れ歯車");
		}
		Loadout l = Loadout.EMPTY;
		for (int i = 0; i < GearLogic.MAX_GEARS + 1; i++) l = GearLogic.add(l, GearType.SLIDE, 1);
		check(h, l.gears().size() == GearLogic.MAX_GEARS && l.oil() == GearLogic.OVERFLOW_OIL, "溢れたら油10");
		check(h, GearLogic.addPower(l, 999).power() == Loadout.MAX_POWER && Loadout.MAX_POWER == 30, "動力の上限は30");
		check(h, GearLogic.starter().gears().size() == 3, "最初は3個");
		h.succeed();
	}
}
