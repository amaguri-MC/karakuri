package amaguri.karakuri;

import java.util.Map;

/** 歯車の効果を言葉にする。画面と手帳の両方がここを使う。 */
public final class GearText {
	private GearText() {}

	public static String name(Stat s) {
		return switch (s) {
			case SLIDE_DISTANCE -> "滑る距離";
			case JUMP_HEIGHT -> "大ジャンプの高さ";
			case GLIDE_TIME -> "滑空の時間";
			case NOISE -> "音の届く距離";
			case DETECT_TIME -> "見つかるまでの時間";
			case ESCAPE_TIME -> "逃走戦の時間";
			case MELEE_DAMAGE -> "近接の威力";
			case MELEE_SPEED -> "近接の速さ";
			case SMOKE_TIME -> "煙幕の時間";
			case ENERGY_REGEN -> "からくり力の回復";
			case MOVE_SPEED -> "移動の速さ";
			case TREASURE_VALUE -> "密書の額";
			case SKILL_TIME -> "道具の時間";
			case SKILL_RANGE -> "道具の範囲";
			case SKILL_POWER -> "道具の威力";
			case SKILL_COST -> "道具の消費";
			case ENERGY_MAX -> "からくり力の上限";
			case HEALTH -> "体力の上限";
			case DAMAGE_TAKEN -> "受ける傷";
			case GUN_DAMAGE -> "銃の威力";
			case FIRE_RATE -> "撃つ速さ";
			case RELOAD -> "装填の時間";
			case MAG -> "弾の数";
			case CRIT_CHANCE -> "会心の出やすさ";
			case CRIT_DAMAGE -> "会心の威力";
			case MELEE_REACH -> "近接の間合い";
			case STATUS_TIME -> "弱らせる時間";
			case ROLL_DISTANCE -> "受け身の距離";
			case HACK_TIME -> "錠の持ち時間";
			case ORB_VALUE -> "拾う玉の効き";
			case LUCK -> "歯車と油の出やすさ";
		};
	}

	/** 減るほどうれしい値か。 */
	public static boolean lessIsGood(Stat s) {
		return s == Stat.NOISE || s == Stat.ESCAPE_TIME || s == Stat.SKILL_COST || s == Stat.DAMAGE_TAKEN || s == Stat.RELOAD;
	}

	/** その増減が得か。 */
	public static boolean good(Stat s, double change) {
		return change > 0 != lessIsGood(s);
	}

	public static String percent(double v) {
		long n = Math.round(v * 100);
		return (n > 0 ? "+" : "") + n + "%";
	}

	/** 今のレベルと噛み合いを入れた効果の文。 */
	public static String line(GearType k, int level, double mesh) {
		StringBuilder s = new StringBuilder();
		for (Map.Entry<Stat, Double> e : k.effects.entrySet()) {
			if (!s.isEmpty()) s.append("／");
			s.append(name(e.getKey())).append(' ').append(percent(GearMath.value(k, e.getValue(), level, mesh)));
		}
		return s.toString();
	}

	public static String colors(GearType k) {
		return k.second == null ? k.color.jaName : k.color.jaName + "・" + k.second.jaName;
	}
}
