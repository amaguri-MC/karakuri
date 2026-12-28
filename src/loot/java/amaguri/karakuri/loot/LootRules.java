package amaguri.karakuri.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/** 抽選と拾う条件の計算（純粋関数）。 */
public final class LootRules {
	public static final double GEAR_CHANCE = 0.02;
	public static final double GUARD_CHANCE = 0.25;
	public static final float LOW_ENERGY = 30f;
	public static final float MAX_ENERGY = 100f;

	private LootRules() {}

	/** 1箱から出る数（1〜3）。r は [0,1)。 */
	public static int count(double r) {
		return r < 0.45 ? 1 : r < 0.83 ? 2 : 3;
	}

	/** luck は油の出やすさの倍率（歯車）。 */
	private static double weight(LootKind k, double health, double maxHealth, double energy, boolean rare, double luck) {
		return weight(k, health, maxHealth, energy, rare) * (k == LootKind.OIL ? luck : 1);
	}

	/** 体力が半分以下なら薬玉、からくり力が30以下ならからくり玉の重みを2倍。rare=false では油を出さない。 */
	public static double weight(LootKind k, double health, double maxHealth, double energy, boolean rare) {
		if (k == LootKind.OIL && !rare) return 0;
		double w = k.weight;
		if (k.heal() && health <= maxHealth / 2) w *= 2;
		if (k.energy() && energy <= LOW_ENERGY) w *= 2;
		return w;
	}

	public static LootKind pick(double r, double health, double maxHealth, double energy, boolean rare) {
		return pick(r, health, maxHealth, energy, rare, 1);
	}

	static LootKind pick(double r, double health, double maxHealth, double energy, boolean rare, double luck) {
		double total = 0;
		for (LootKind k : LootKind.values()) total += weight(k, health, maxHealth, energy, rare, luck);
		double at = r * total;
		for (LootKind k : LootKind.values()) {
			at -= weight(k, health, maxHealth, energy, rare, luck);
			if (at < 0) return k;
		}
		return LootKind.ENERGY_S;
	}

	/** 1箱分。歯車は箱ごとに2%で、1個目と入れ替わる。 */
	public static List<LootKind> roll(DoubleSupplier random, double health, double maxHealth, double energy, boolean rare) {
		return roll(random, health, maxHealth, energy, rare, 1);
	}

	/** luck は歯車と油の出やすさの倍率。 */
	public static List<LootKind> roll(DoubleSupplier random, double health, double maxHealth, double energy, boolean rare, double luck) {
		int n = count(random.getAsDouble());
		boolean gear = random.getAsDouble() < GEAR_CHANCE * luck && rare;
		List<LootKind> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			out.add(i == 0 && gear ? LootKind.GEAR : pick(random.getAsDouble(), health, maxHealth, energy, rare, luck));
		}
		return out;
	}

	public static int amount(LootKind k, double r) {
		return switch (k) {
			case HEAL_S -> 4;
			case HEAL_L -> 10;
			case ENERGY_S -> 15;
			case ENERGY_L -> 40;
			case OIL -> 3 + Math.min(3, (int) (r * 4));
			case GEAR -> 1;
		};
	}

	/** 満タンの人は体力・からくり力の玉を拾わない。 */
	public static boolean wants(LootKind k, float health, float maxHealth, float energy) {
		return wants(k, health, maxHealth, energy, MAX_ENERGY);
	}

	public static boolean wants(LootKind k, float health, float maxHealth, float energy, float maxEnergy) {
		if (k.heal()) return health < maxHealth;
		if (k.energy()) return energy < maxEnergy - 0.5f;
		return true;
	}
}
