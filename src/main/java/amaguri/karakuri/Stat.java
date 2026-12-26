package amaguri.karakuri;

/** 歯車で変わる値。Loadout.stat は「倍率」（変化なし=1.0）を返す。 */
public enum Stat {
	SLIDE_DISTANCE(1, 2), JUMP_HEIGHT(1, 2), GLIDE_TIME(1, 3), NOISE(0.4, 2.5), DETECT_TIME(0.4, 2.5),
	ESCAPE_TIME(0.6, 1), MELEE_DAMAGE(1, 3), MELEE_SPEED(1, 2), SMOKE_TIME(1, 3), ENERGY_REGEN(1, 3),
	MOVE_SPEED(1, 1.5), TREASURE_VALUE(1, 2);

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
