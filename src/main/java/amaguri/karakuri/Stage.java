package amaguri.karakuri;

/** 仕事の舞台。番号 -1 はおまかせ。 */
public enum Stage {
	MANSION("からくり屋敷", "大広間と温室、時計塔の館"),
	FOUNDRY("火床の鋳造所", "溶けた真鍮と巨大な槌、吊り荷の工場"),
	STATION("雲上の停車場", "雲の上に浮かぶ駅舎と貨車の列");

	public final String jaName;
	public final String text;

	Stage(String jaName, String text) {
		this.jaName = jaName;
		this.text = text;
	}

	/** 範囲外なら null（おまかせ）。 */
	public static Stage byIndex(int i) {
		return i >= 0 && i < values().length ? values()[i] : null;
	}
}
