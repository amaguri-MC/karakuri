package amaguri.karakuri;

/** 歯車で変わる値。Loadout.stat は「倍率」（変化なし=1.0）を返す。番号は使わないので、並びは自由。 */
public enum Stat {
	SLIDE_DISTANCE(1, 2), JUMP_HEIGHT(1, 2), GLIDE_TIME(1, 3), NOISE(0.4, 2.5), DETECT_TIME(0.4, 2.5),
	ESCAPE_TIME(0.6, 1), MELEE_DAMAGE(0.5, 3), MELEE_SPEED(0.7, 2), SMOKE_TIME(1, 3), ENERGY_REGEN(0.5, 3),
	MOVE_SPEED(0.8, 1.5), TREASURE_VALUE(1, 2),
	/** 道具（全傀儡の4つすべて）: 続く時間・届く範囲・威力や効き目・使うからくり力。 */
	SKILL_TIME(0.4, 2.75), SKILL_RANGE(0.4, 2.25), SKILL_POWER(0.4, 3), SKILL_COST(0.3, 1.75),
	/** からくり力の上限（100 が基準）。 */
	ENERGY_MAX(0.5, 3),
	/** 体力の上限（20 が基準）と、受ける傷の倍率。 */
	HEALTH(0.5, 3), DAMAGE_TAKEN(0.35, 1.75),
	/** 主武器・副武器。FIRE_RATE は撃つ速さ、RELOAD は装填にかかる時間、MAG は弾の数。 */
	GUN_DAMAGE(0.5, 3), FIRE_RATE(0.6, 2), RELOAD(0.35, 1.5), MAG(0.5, 3),
	/** 会心の出やすさと、会心の時の威力（どちらも武器の元の値に掛ける）。 */
	CRIT_CHANCE(0.5, 4), CRIT_DAMAGE(1, 2.5),
	MELEE_REACH(0.8, 1.8),
	/** 濡れ・燃え・鈍り・固まりなど、武器がつける状態の長さ。 */
	STATUS_TIME(0.5, 2.5),
	ROLL_DISTANCE(1, 1.8), HACK_TIME(1, 2.5),
	/** 玉（体力・からくり力）の回復量と、歯車や油の出やすさ。 */
	ORB_VALUE(1, 2.5), LUCK(1, 2);

	public final double min;
	public final double max;

	Stat(double min, double max) {
		this.min = min;
		this.max = max;
	}

	public double clamp(double v) {
		return Math.max(min, Math.min(max, v));
	}
}
