package amaguri.karakuri;

import java.util.Map;

/** 歯車12種。effects は Lv1・噛み合いなしの増減（0.15 = +15%）。 */
public enum GearType {
	SLIDE("すべり車", Color.GREEN, 1, 1, 2, Map.of(Stat.SLIDE_DISTANCE, 0.15), "スライディング距離 +15%"),
	SPRING("はね車", Color.GREEN, 2, 1, 3, Map.of(Stat.JUMP_HEIGHT, 0.15), "大ジャンプの高さ +15%"),
	WIND("風切り車", Color.GREEN, 2, 1, 3, Map.of(Stat.GLIDE_TIME, 0.25), "滑空の時間 +25%"),
	COTTON("綿くるみ", Color.BLUE, 1, 1, 2, Map.of(Stat.NOISE, -0.10), "足音の届く距離 -10%"),
	SHADOW("影ぼうし", Color.BLUE, 2, 1, 4, Map.of(Stat.DETECT_TIME, 0.15), "見つかるまでの時間 +15%"),
	QUICK_CHANGE("早がわり", Color.BLUE, 2, 2, 5, Map.of(Stat.ESCAPE_TIME, -0.08), "逃走戦の時間 -8%"),
	TIGHT_SPRING("かたゼンマイ", Color.RED, 1, 1, 2, Map.of(Stat.MELEE_DAMAGE, 0.15), "近接の威力 +15%"),
	CHAIN("連ね車", Color.RED, 2, 1, 4, Map.of(Stat.MELEE_SPEED, 0.10), "近接の速さ +10%"),
	PUFF("もくもく車", Color.GOLD, 1, 1, 2, Map.of(Stat.SMOKE_TIME, 0.15), "煙幕の時間 +15%"),
	STORE("蓄え車", Color.GOLD, 2, 1, 4, Map.of(Stat.ENERGY_REGEN, 0.15), "からくり力の回復 +15%"),
	WILD_HORSE("暴れ馬", Color.WILD, 2, 1, 3, Map.of(Stat.MOVE_SPEED, 0.30, Stat.NOISE, 1.0), "移動速度 +30%／足音2倍"),
	SHOW_OFF("目立ちたがり", Color.WILD, 1, 1, 1, Map.of(Stat.TREASURE_VALUE, 0.40, Stat.DETECT_TIME, -0.5), "お宝の額 +40%／すぐ見つかる");

	public enum Color {
		GREEN(0xFF5E9C5A), BLUE(0xFF4F7FB0), RED(0xFFB5523F), GOLD(0xFFC79A3B), WILD(0xFF8A5AA0);

		public final int argb;

		Color(int argb) {
			this.argb = argb;
		}
	}

	public final String jaName;
	public final Color color;
	public final int w;
	public final int h;
	public final int cost;
	public final Map<Stat, Double> effects;
	public final String text;

	GearType(String jaName, Color color, int w, int h, int cost, Map<Stat, Double> effects, String text) {
		this.jaName = jaName;
		this.color = color;
		this.w = w;
		this.h = h;
		this.cost = cost;
		this.effects = effects;
		this.text = text;
	}

	public boolean wild() {
		return color == Color.WILD;
	}
}
