package amaguri.karakuri.loot;

/** 箱と人形から出る玉。weight は抽選の重み（歯車は別枠の抽選なので0）。 */
public enum LootKind {
	HEAL_S("体力", 34, 0xE8473F),
	HEAL_L("体力", 10, 0xFF6B5E),
	ENERGY_S("からくり力", 34, 0x5FD8C8),
	ENERGY_L("からくり力", 10, 0x8AF0E0),
	OIL("油", 12, 0xF2B134),
	GEAR("歯車", 0, 0xC79BFF);

	public final String jaName;
	public final int weight;
	public final int color;

	LootKind(String jaName, int weight, int color) {
		this.jaName = jaName;
		this.weight = weight;
		this.color = color;
	}

	public static LootKind byIndex(int i) {
		return i >= 0 && i < values().length ? values()[i] : HEAL_S;
	}

	public boolean heal() {
		return this == HEAL_S || this == HEAL_L;
	}

	public boolean energy() {
		return this == ENERGY_S || this == ENERGY_L;
	}

	/** 全員が1人ずつ受け取る物。 */
	public boolean shared() {
		return this == OIL || this == GEAR;
	}
}
