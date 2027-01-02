package amaguri.karakuri;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 歯車78種。effects は Lv1・噛み合いなしの増減（0.15 = +15%）。
 * 名前（英字）は保存され、番号は3択の通信に使うので、足す時は末尾へ。
 */
public enum GearType {
	SLIDE("すべり車", Color.GREEN, 1, 1, 2, "滑り込みで遠くまで", fx(Stat.SLIDE_DISTANCE, 0.15)),
	SPRING("はね車", Color.GREEN, 2, 1, 3, "大ジャンプで二階へ", fx(Stat.JUMP_HEIGHT, 0.15)),
	WIND("風切り車", Color.GREEN, 2, 1, 3, "谷を越えて滑空", fx(Stat.GLIDE_TIME, 0.25)),
	COTTON("綿くるみ", Color.BLUE, 1, 1, 2, "足音も銃声も小さく", fx(Stat.NOISE, -0.10)),
	SHADOW("影ぼうし", Color.BLUE, 2, 1, 4, "見られても気づかれにくい", fx(Stat.DETECT_TIME, 0.15)),
	QUICK_CHANGE("早がわり", Color.BLUE, 2, 2, 5, "追われる時間を縮める", fx(Stat.ESCAPE_TIME, -0.08)),
	TIGHT_SPRING("かたゼンマイ", Color.RED, 1, 1, 2, "近接がひと回り重く", fx(Stat.MELEE_DAMAGE, 0.15)),
	CHAIN("連ね車", Color.RED, 2, 1, 4, "振りの間を詰める", fx(Stat.MELEE_SPEED, 0.10)),
	PUFF("もくもく車", Color.GOLD, 1, 1, 2, "見習い密偵の煙幕だけに", fx(Stat.SMOKE_TIME, 0.15)),
	STORE("蓄え車", Color.GOLD, 2, 1, 4, "からくり力が早くたまる", fx(Stat.ENERGY_REGEN, 0.15)),
	WILD_HORSE("暴れ馬", Color.WILD, 2, 1, 3, "速いが、足音が響く", fx(Stat.MOVE_SPEED, 0.30, Stat.NOISE, 1.0)),
	SHOW_OFF("目立ちたがり", Color.WILD, 1, 1, 1, "稼げるが、すぐ見つかる", fx(Stat.TREASURE_VALUE, 0.40, Stat.DETECT_TIME, -0.5)),

	// ===== 道具: 続く時間・範囲・威力・消費・上限・回復 =====
	LONG_WICK("長もち芯", Color.GOLD, 1, 1, 2, "道具が少し長く続く", fx(Stat.SKILL_TIME, 0.10)),
	SPARE_SPRING("継ぎぜんまい", Color.GOLD, 2, 1, 4, "切れる前にもうひと巻き", fx(Stat.SKILL_TIME, 0.20)),
	SAND_BARREL("砂時計の胴", Color.GOLD, 2, 2, 7, "落ちる砂を大きく", fx(Stat.SKILL_TIME, 0.36)),
	SMALL_FAN("ひろげ骨", Color.GOLD, 1, 1, 2, "扇の骨を一本足す", fx(Stat.SKILL_RANGE, 0.08)),
	SPYGLASS("遠見の筒", Color.GOLD, 2, 1, 4, "道具が遠くまで届く", fx(Stat.SKILL_RANGE, 0.16)),
	EIGHT_WAYS("八方ひろげ", Color.GOLD, 2, 2, 7, "広間の隅まで", fx(Stat.SKILL_RANGE, 0.28)),
	EMBER_CORE("埋み火", Color.GOLD, 1, 1, 2, "道具の奥に火種を", fx(Stat.SKILL_POWER, 0.10)),
	WEIGHTED("錘つき車", Color.GOLD, 2, 1, 4, "回るほど重く効く", fx(Stat.SKILL_POWER, 0.20)),
	GREAT_WEIGHT("大錘の心棒", Color.GOLD, 2, 2, 7, "からくりの芯を太く", fx(Stat.SKILL_POWER, 0.36)),
	OILED("油ひき", Color.GOLD, 1, 1, 2, "すべりを良くして力を節約", fx(Stat.SKILL_COST, -0.06)),
	THRIFTY("倹約歯", Color.GOLD, 2, 1, 4, "一つの力で二度まわす", fx(Stat.SKILL_COST, -0.12)),
	BOOKKEEPER("つましい番頭", Color.GOLD, 2, 2, 7, "無駄な力は出させない", fx(Stat.SKILL_COST, -0.20)),
	SIDE_POUCH("胴巻き", Color.GOLD, 1, 1, 2, "力のしまい場所を一つ", fx(Stat.ENERGY_MAX, 0.12)),
	DEEP_VAULT("深蔵", Color.GOLD, 2, 2, 6, "大技を続けて構える蓄え", fx(Stat.ENERGY_MAX, 0.36)),
	HAND_PUMP("汲み上げ車", Color.GOLD, 1, 1, 2, "ちびちび力を汲む", fx(Stat.ENERGY_REGEN, 0.08)),
	WATER_WHEEL("水車まわし", Color.GOLD, 2, 2, 7, "休まず力を汲む", fx(Stat.ENERGY_REGEN, 0.28)),

	// ===== 銃と副武器 =====
	POWDER_SPOON("火薬のさじ", Color.STEEL, 1, 1, 2, "ひとさじ多めに", fx(Stat.GUN_DAMAGE, 0.08)),
	DOUBLE_BARREL("重ね筒", Color.STEEL, 2, 1, 4, "筒を二重に巻く", fx(Stat.GUN_DAMAGE, 0.16)),
	FIRE_BELL("早鐘の撃ち金", Color.STEEL, 2, 1, 4, "撃つ間を縮める", fx(Stat.FIRE_RATE, 0.10)),
	HIP_BAG("手早い腰袋", Color.STEEL, 1, 1, 2, "装填を少し早く", fx(Stat.RELOAD, -0.10)),
	FEEDER("弾くり車", Color.STEEL, 2, 1, 3, "弾が自分から入る", fx(Stat.RELOAD, -0.18)),
	BEADS("数珠つなぎ", Color.STEEL, 2, 1, 3, "弾をもうひとつなぎ", fx(Stat.MAG, 0.20)),
	DEEP_MAGAZINE("底なし弾箱", Color.STEEL, 2, 2, 6, "撃っても撃っても", fx(Stat.MAG, 0.45)),
	MONOCLE("見切りの片眼鏡", Color.STEEL, 1, 1, 2, "近接にも銃にも", fx(Stat.CRIT_CHANCE, 0.25)),
	VITAL_NEEDLE("急所の針", Color.STEEL, 2, 1, 4, "継ぎ目を見抜く", fx(Stat.CRIT_CHANCE, 0.50)),
	FINISHING_TOUCH("仕上げの一打", Color.STEEL, 2, 1, 4, "会心がもっと深く入る", fx(Stat.CRIT_DAMAGE, 0.18)),
	SOAKED_OIL("染み込み油", Color.STEEL, 1, 1, 2, "濡れ・燃え・鈍り・糸が長く", fx(Stat.STATUS_TIME, 0.15)),

	// ===== 近接 =====
	GRIP_EXTENSION("継ぎ柄", Color.RED, 1, 1, 2, "半歩先まで", fx(Stat.MELEE_REACH, 0.07)),
	LONG_HANDLE("長柄しこみ", Color.RED, 2, 1, 4, "一歩先まで", fx(Stat.MELEE_REACH, 0.14)),
	LAYERED_BLADE("重ね刃", Color.RED, 2, 2, 7, "刃を三枚重ねる", fx(Stat.MELEE_DAMAGE, 0.42)),
	SPINNING_ARM("こま回しの腕", Color.RED, 1, 1, 2, "手首で回す", fx(Stat.MELEE_SPEED, 0.05)),

	// ===== 身を守る =====
	THICK_PLATE("厚い胴板", Color.WHITE, 1, 1, 2, "傀儡の胴を厚く", fx(Stat.HEALTH, 0.10)),
	DOUBLE_PLATE("二枚胴", Color.WHITE, 2, 2, 6, "倒れにくい体", fx(Stat.HEALTH, 0.32)),
	PADDED_COAT("綿入れ羽織", Color.WHITE, 1, 1, 2, "当たりをやわらげる", fx(Stat.DAMAGE_TAKEN, -0.05)),
	IRON_SASH("鉄の帯", Color.WHITE, 2, 1, 4, "腹を守る", fx(Stat.DAMAGE_TAKEN, -0.10)),
	MEDICINE_BAG("薬玉の袋", Color.WHITE, 1, 1, 2, "拾った玉がよく効く", fx(Stat.ORB_VALUE, 0.20)),

	// ===== 動き・忍び・稼ぎ =====
	ROLLING_BALL("転がり玉", Color.GREEN, 1, 1, 2, "受け身で遠くへ", fx(Stat.ROLL_DISTANCE, 0.12)),
	SWIFT_HEEL("駿足の踵", Color.GREEN, 2, 1, 4, "いつでも少し速い", fx(Stat.MOVE_SPEED, 0.05)),
	PATIENT_LOCK("ゆるり錠", Color.BLUE, 1, 1, 2, "錠と向き合う時間を延ばす", fx(Stat.HACK_TIME, 0.15)),
	SOOTY_SOCKS("煤染めの足袋", Color.BLUE, 2, 1, 4, "床鳴りも立てない", fx(Stat.NOISE, -0.20)),
	LUCKY_SCOOP("福ひろい", Color.COPPER, 2, 1, 4, "箱から歯車と油が出やすい", fx(Stat.LUCK, 0.12)),
	APPRAISER("目利きの皿", Color.COPPER, 1, 1, 2, "密書を高く売る", fx(Stat.TREASURE_VALUE, 0.06)),

	// ===== 合わせ歯車: 効果が2つで、2つの色のどちらとも噛み合う =====
	PARQUET("寄せ木の輪", Color.GOLD, Color.BLUE, 2, 1, 5, "広く、長く", fx(Stat.SKILL_TIME, 0.13, Stat.SKILL_RANGE, 0.10)),
	FIRE_AND_OIL("火と油", Color.GOLD, Color.RED, 2, 1, 5, "強く、軽く", fx(Stat.SKILL_POWER, 0.13, Stat.SKILL_COST, -0.07)),
	TWO_HANDED("両手づかい", Color.STEEL, Color.GOLD, 2, 1, 5, "銃と道具をかわるがわる", fx(Stat.GUN_DAMAGE, 0.10, Stat.SKILL_POWER, 0.12)),
	QUICK_DRAW("居合の早込め", Color.RED, Color.STEEL, 2, 1, 5, "斬って、込めて、撃つ", fx(Stat.MELEE_DAMAGE, 0.12, Stat.RELOAD, -0.12)),
	NIGHT_RUNNER("忍び走り", Color.GREEN, Color.BLUE, 2, 1, 4, "速いのに静か", fx(Stat.MOVE_SPEED, 0.03, Stat.NOISE, -0.12)),
	SHADOW_ROBE("影の長衣", Color.BLUE, Color.GOLD, 2, 1, 5, "隠れて長く仕込む", fx(Stat.DETECT_TIME, 0.12, Stat.SKILL_TIME, 0.10)),
	GUARDED_SPRING("守りの泉", Color.WHITE, Color.GOLD, 2, 1, 5, "倒れず、力も絶やさず", fx(Stat.HEALTH, 0.10, Stat.ENERGY_REGEN, 0.10)),
	MEASURED_STEP("間合い読み", Color.RED, Color.WHITE, 2, 1, 5, "届いて、受けない", fx(Stat.MELEE_REACH, 0.06, Stat.DAMAGE_TAKEN, -0.06)),
	KEEN_EYE("冴えた目", Color.STEEL, Color.COPPER, 2, 1, 5, "継ぎ目も落とし物も見逃さない", fx(Stat.CRIT_CHANCE, 0.25, Stat.LUCK, 0.06)),
	STICKY_BALL("粘り玉", Color.STEEL, Color.GREEN, 2, 1, 5, "弱らせてから回り込む", fx(Stat.STATUS_TIME, 0.15, Stat.ROLL_DISTANCE, 0.10)),

	// ===== 暴れ歯車: 強いが、必ず大きな欠点がある。強化も噛み合いもしない =====
	BIG_CLOTH("大風呂敷", Color.WILD, 2, 2, 5, "広げるほど薄くなる", fx(Stat.SKILL_RANGE, 0.80, Stat.SKILL_POWER, -0.40)),
	NAIL_FLAME("爪に火", Color.WILD, 2, 1, 4, "ためずに小出しで使う", fx(Stat.SKILL_COST, -0.50, Stat.ENERGY_MAX, -0.45)),
	DAWDLER("のんき者", Color.WILD, 2, 1, 5, "狭い所でいつまでも", fx(Stat.SKILL_TIME, 1.0, Stat.SKILL_RANGE, -0.35)),
	HOT_TEMPER("癇癪持ち", Color.WILD, 2, 1, 5, "力まかせで息が切れる", fx(Stat.SKILL_POWER, 0.90, Stat.SKILL_COST, 0.45)),
	BARE_CORE("捨て身の芯", Color.WILD, 2, 2, 6, "胴を抜いて刃と筒へ", fx(Stat.GUN_DAMAGE, 0.60, Stat.MELEE_DAMAGE, 0.60, Stat.HEALTH, -0.50)),
	ONE_SHOT("一発勝負", Color.WILD, 2, 1, 4, "次の弾は無いと思え", fx(Stat.GUN_DAMAGE, 0.90, Stat.MAG, -0.50, Stat.FIRE_RATE, -0.25)),
	BULLET_RAIN("ばらまき屋", Color.WILD, 2, 1, 4, "数で押し切る", fx(Stat.FIRE_RATE, 0.50, Stat.MAG, 0.60, Stat.GUN_DAMAGE, -0.35)),
	TURTLE_SHELL("亀の甲", Color.WILD, 2, 2, 5, "硬いが、のろい", fx(Stat.DAMAGE_TAKEN, -0.40, Stat.MOVE_SPEED, -0.20)),
	GAMBLER("さいころ目", Color.WILD, 2, 1, 5, "会心が出なければ、ただの紙つぶて", fx(Stat.CRIT_CHANCE, 2.0, Stat.CRIT_DAMAGE, 0.50, Stat.GUN_DAMAGE, -0.35, Stat.MELEE_DAMAGE, -0.35)),
	HOLED_TUB("穴あき桶", Color.WILD, 2, 2, 5, "たっぷり入るが、なかなか満ちない", fx(Stat.ENERGY_MAX, 1.2, Stat.ENERGY_REGEN, -0.45)),
	FLASH_BLOOM("刹那の花", Color.WILD, 2, 1, 5, "大きく咲いて、すぐ散る", fx(Stat.SKILL_POWER, 0.70, Stat.SKILL_RANGE, 0.30, Stat.SKILL_TIME, -0.50)),
	LONG_MANIA("長物狂い", Color.WILD, 2, 1, 4, "届くが、振りが重い", fx(Stat.MELEE_REACH, 0.60, Stat.MELEE_SPEED, -0.25)),
	HOT_BLOOD("血の気の輪", Color.WILD, 2, 1, 5, "力はわくが、守りはお留守", fx(Stat.ENERGY_REGEN, 1.0, Stat.DAMAGE_TAKEN, 0.50)),
	NIGHT_FLIGHT("夜逃げ支度", Color.WILD, 2, 1, 4, "見つからない。見つかれば終わり", fx(Stat.NOISE, -0.50, Stat.DETECT_TIME, 1.0, Stat.HEALTH, -0.35));

	/** 同じ色が辺で接すると噛み合う。並びは一覧の順。 */
	public enum Color {
		GOLD("道具", 0xFFC79A3B), STEEL("銃", 0xFF7C8FA0), RED("近接", 0xFFB5523F), WHITE("守り", 0xFFB9AE96), GREEN("動き", 0xFF5E9C5A),
		BLUE("忍び", 0xFF4F7FB0), COPPER("稼ぎ", 0xFFC0703A), WILD("暴れ", 0xFF8A5AA0);

		public final String jaName;
		public final int argb;

		Color(String jaName, int argb) {
			this.jaName = jaName;
			this.argb = argb;
		}
	}

	public final String jaName;
	public final Color color;
	/** 合わせ歯車のもう一つの色。無ければ null。 */
	public final Color second;
	public final int w;
	public final int h;
	public final int cost;
	/** 一言。数値は GearText が effects から作る。 */
	public final String note;
	public final Map<Stat, Double> effects;

	GearType(String jaName, Color color, int w, int h, int cost, String note, Map<Stat, Double> effects) {
		this(jaName, color, null, w, h, cost, note, effects);
	}

	GearType(String jaName, Color color, Color second, int w, int h, int cost, String note, Map<Stat, Double> effects) {
		this.jaName = jaName;
		this.color = color;
		this.second = second;
		this.w = w;
		this.h = h;
		this.cost = cost;
		this.note = note;
		this.effects = effects;
	}

	/** {種類, 増減} の並び。書いた順に見せる。 */
	private static Map<Stat, Double> fx(Object... pairs) {
		Map<Stat, Double> out = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2) out.put((Stat) pairs[i], (Double) pairs[i + 1]);
		return Collections.unmodifiableMap(out);
	}

	public boolean wild() {
		return color == Color.WILD;
	}

	public boolean has(Color c) {
		return color == c || second == c;
	}

	/** 隣り合った時に噛み合う相手か。 */
	public boolean meshes(GearType o) {
		return !wild() && !o.wild() && (has(o.color) || o.second != null && has(o.second));
	}
}
