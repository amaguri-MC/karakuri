package amaguri.karakuri;

import java.util.function.ToDoubleFunction;
import net.minecraft.world.entity.player.Player;

/**
 * 道具に掛ける歯車の倍率（続く時間・範囲・威力）。使った時の値を、効果が終わるまで持ち続ける。
 * どの計算も、倍率が1なら元の値のまま。cap は歯車でも超えられない限り。
 */
public record Tune(double time, double range, double power) {
	public static final Tune PLAIN = new Tune(1, 1, 1);
	/** 親方には、歯車で増えた威力の半分だけが効く。 */
	public static final double BOSS_SHARE = 0.5;

	public static Tune of(ToDoubleFunction<Stat> stat) {
		return new Tune(stat.applyAsDouble(Stat.SKILL_TIME), stat.applyAsDouble(Stat.SKILL_RANGE), stat.applyAsDouble(Stat.SKILL_POWER));
	}

	public static Tune of(Player p) {
		return of(s -> Loadout.stat(p, s));
	}

	public int ticks(int base, int cap) {
		return Math.max(1, Math.min(Math.max(base, cap), (int) Math.round(base * time)));
	}

	public double far(double base, double cap) {
		return Math.min(Math.max(base, cap), base * range);
	}

	/** 増えた分だけを親方向けに弱める。 */
	public static double forBoss(double mult) {
		return mult > 1 ? 1 + (mult - 1) * BOSS_SHARE : mult;
	}

	public double might(boolean boss) {
		return boss ? forBoss(power) : power;
	}

	public float hit(float base) {
		return (float) (base * power);
	}

	public float hit(float base, boolean boss) {
		return (float) (base * might(boss));
	}

	/** 鈍らせた後に残る速さの割合。威力が高いほど小さいが、floor より下にはしない。 */
	public double keep(double base, double floor) {
		return Math.max(Math.min(base, floor), Math.min(0.95, 1 - (1 - base) * power));
	}

	/** 増える割合（0.3 = +30%）に威力を掛ける。 */
	public double bonus(double base, double cap) {
		return Math.min(Math.max(base, cap), base * power);
	}

	/** 威力の歯車がある時だけ出るおまけ。 */
	public float spark(double base) {
		return (float) (base * Math.max(0, power - 1));
	}

	/** 時間の歯車がある時だけ続くおまけ（tick）。 */
	public int linger(int base) {
		return (int) Math.round(base * Math.max(0, time - 1));
	}

	/** 範囲の歯車がある時だけ広がるおまけ。 */
	public double spread(double base) {
		return base * Math.max(0, range - 1);
	}
}
