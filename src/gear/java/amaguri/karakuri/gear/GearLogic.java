package amaguri.karakuri.gear;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** 歯車の抽選と持ち物の更新（純粋関数）。できない操作は null を返す。 */
public final class GearLogic {
	public static final int MAX_GEARS = 100;
	public static final int OVERFLOW_OIL = 10;
	public static final double WILD_CHANCE = 0.15;

	private GearLogic() {}

	/** 1種類が当たる重み（全種の合計は1）。 */
	public static double weight(GearType kind) {
		int wild = 0;
		for (GearType t : GearType.values()) if (t.wild()) wild++;
		return kind.wild() ? WILD_CHANCE / wild : (1 - WILD_CHANCE) / (GearType.values().length - wild);
	}

	/** r は 0以上1未満。excluded を除いた中から重みどおりに選ぶ。 */
	public static GearType roll(double r, Set<GearType> excluded) {
		double total = 0;
		for (GearType t : GearType.values()) if (!excluded.contains(t)) total += weight(t);
		double left = r * total;
		GearType last = null;
		for (GearType t : GearType.values()) {
			if (excluded.contains(t)) continue;
			last = t;
			left -= weight(t);
			if (left < 0) break;
		}
		return last;
	}

	/** 異なる3種。 */
	public static List<GearType> pickThree(DoubleSupplier random) {
		Set<GearType> picked = EnumSet.noneOf(GearType.class);
		List<GearType> out = new ArrayList<>(3);
		while (out.size() < 3) {
			GearType t = roll(random.getAsDouble(), picked);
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
		if (g == null || x < 0 || y < 0 || x >= GearMath.BOARD || y >= GearMath.BOARD) return null;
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
