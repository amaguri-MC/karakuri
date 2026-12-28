package amaguri.karakuri.gear;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** 歯車の抽選と持ち物の更新（純粋関数）。できない操作は null を返す。 */
public final class GearLogic {
	public static final int MAX_GEARS = 200;
	public static final int OVERFLOW_OIL = 10;
	public static final double WILD_CHANCE = 0.15;

	private GearLogic() {}

	/** まだ持っていない物は2倍、その舞台の得意な色は1.8倍出やすい。 */
	public static final double FRESH = 2, FAVOURED = 1.8;

	/** その舞台で出やすい色。 */
	public static Set<GearType.Color> favoured(Stage stage) {
		if (stage == null) return Set.of();
		return switch (stage) {
			case MANSION -> EnumSet.of(GearType.Color.BLUE, GearType.Color.RED, GearType.Color.COPPER);
			case FOUNDRY -> EnumSet.of(GearType.Color.STEEL, GearType.Color.WHITE);
			case STATION -> EnumSet.of(GearType.Color.GOLD, GearType.Color.GREEN);
		};
	}

	/** 持っている種類。 */
	public static Set<GearType> kinds(Loadout l) {
		Set<GearType> out = EnumSet.noneOf(GearType.class);
		for (Gear g : l.gears()) out.add(g.kind());
		return out;
	}

	private static double raw(GearType t, Set<GearType> owned, Stage stage) {
		double w = t.wild() ? 1 : t.cost >= 6 ? 0.6 : t.second != null ? 0.75 : 1;
		if (!owned.contains(t)) w *= FRESH;
		for (GearType.Color c : favoured(stage)) if (t.has(c)) return w * FAVOURED;
		return w;
	}

	/** 番号順の当たる重み（全種の合計は1、暴れ歯車の合計はいつも WILD_CHANCE）。 */
	public static double[] weights(Set<GearType> owned, Stage stage) {
		GearType[] all = GearType.values();
		double[] out = new double[all.length];
		double wild = 0, tame = 0;
		for (GearType t : all) {
			out[t.ordinal()] = raw(t, owned, stage);
			if (t.wild()) wild += out[t.ordinal()];
			else tame += out[t.ordinal()];
		}
		for (GearType t : all) out[t.ordinal()] *= t.wild() ? WILD_CHANCE / wild : (1 - WILD_CHANCE) / tame;
		return out;
	}

	/** 親方のほうび。持っていない暴れ歯車から先に。 */
	public static GearType wild(double r, Set<GearType> owned) {
		List<GearType> fresh = new ArrayList<>(), all = new ArrayList<>();
		for (GearType t : GearType.values()) {
			if (!t.wild()) continue;
			all.add(t);
			if (!owned.contains(t)) fresh.add(t);
		}
		List<GearType> from = fresh.isEmpty() ? all : fresh;
		return from.get((int) Math.min(from.size() - 1, r * from.size()));
	}

	/** r は 0以上1未満。excluded を除いた中から重みどおりに選ぶ。 */
	public static GearType roll(double r, Set<GearType> excluded, double[] weights) {
		double total = 0;
		for (GearType t : GearType.values()) if (!excluded.contains(t)) total += weights[t.ordinal()];
		double left = r * total;
		GearType last = null;
		for (GearType t : GearType.values()) {
			if (excluded.contains(t)) continue;
			last = t;
			left -= weights[t.ordinal()];
			if (left < 0) break;
		}
		return last;
	}

	/** 異なる3種。 */
	public static List<GearType> pickThree(DoubleSupplier random, double[] weights) {
		Set<GearType> picked = EnumSet.noneOf(GearType.class);
		List<GearType> out = new ArrayList<>(3);
		while (out.size() < 3) {
			GearType t = roll(random.getAsDouble(), picked, weights);
			picked.add(t);
			out.add(t);
		}
		return out;
	}

	/** 歯車を1個加える。上限なら油に変える。 */
	public static Loadout add(Loadout l, GearType kind, int level) {
		if (l.gears().size() >= MAX_GEARS) return addOil(l, OVERFLOW_OIL);
		List<Gear> gears = new ArrayList<>(l.gears());
		gears.add(new Gear(l.nextUid(), kind, Math.max(1, Math.min(GearMath.MAX_LEVEL, level)), -1, -1, false));
		return new Loadout(List.copyOf(gears), l.oil(), l.power(), l.nextUid() + 1);
	}

	public static Loadout addOil(Loadout l, int amount) {
		int oil = (int) Math.min(Integer.MAX_VALUE, (long) l.oil() + Math.max(0, amount));
		return new Loadout(l.gears(), oil, l.power(), l.nextUid());
	}

	public static Loadout addPower(Loadout l, int amount) {
		int power = (int) Math.min(Loadout.MAX_POWER, (long) l.power() + Math.max(0, amount));
		return new Loadout(l.gears(), l.oil(), power, l.nextUid());
	}

	/** 初めての怪盗に渡す3個。 */
	public static Loadout starter() {
		Loadout l = add(Loadout.EMPTY, GearType.SLIDE, 1);
		l = add(l, GearType.COTTON, 1);
		return add(l, GearType.TIGHT_SPRING, 1);
	}

	public static Loadout place(Loadout l, int uid, int x, int y, boolean rot) {
		Gear g = find(l, uid);
		// 先に範囲を見る（巨大な値の足し算あふれを防ぐ）
		if (g == null || x < 0 || y < 0 || x >= GearMath.BOARD_W || y >= GearMath.BOARD_H) return null;
		Gear moved = g.at(x, y, rot);
		return GearMath.canPlace(l.gears(), moved, l.power()) ? replace(l, moved, l.oil()) : null;
	}

	public static Loadout remove(Loadout l, int uid) {
		Gear g = find(l, uid);
		return g == null || !g.placed() ? null : replace(l, g.at(-1, -1, g.rot()), l.oil());
	}

	public static Loadout upgrade(Loadout l, int uid) {
		Gear g = find(l, uid);
		if (g == null || g.kind().wild()) return null;
		int cost = GearMath.oilFor(g.level());
		if (cost < 0 || l.oil() < cost) return null;
		return replace(l, g.withLevel(g.level() + 1), l.oil() - cost);
	}

	private static Gear find(Loadout l, int uid) {
		for (Gear g : l.gears()) if (g.uid() == uid) return g;
		return null;
	}

	private static Loadout replace(Loadout l, Gear changed, int oil) {
		List<Gear> gears = new ArrayList<>(l.gears());
		gears.replaceAll(g -> g.uid() == changed.uid() ? changed : g);
		return new Loadout(List.copyOf(gears), oil, l.power(), l.nextUid());
	}
}
