package amaguri.karakuri.boss;

import amaguri.karakuri.Stage;

/** 親方。舞台ごとに1体。 */
public enum BossKind {
	CLERK(Stage.MANSION, "大座敷の絡繰り番頭", "八重蔵", 0xF2B84A, 3.4f, 6.4f,
		new Weak("胸の歯車", 0, 3.5, 1.5, 0.8), new Weak("腰の銭箱", -1.9, 2.35, 0.1, 0.75), new Weak("背のぜんまい", 0, 3.35, -1.6, 0.8)),
	SMITH(Stage.FOUNDRY, "火床を背負う鍛冶頭", "焔坐", 0xFF8A3A, 3.8f, 6.0f,
		new Weak("胴の覗き窓", 0, 3.2, 1.75, 0.8), new Weak("左肩の圧力罐", 1.75, 5.1, 0.1, 0.8), new Weak("背の火床", 0, 3.45, -2.7, 0.85)),
	STATION(Stage.STATION, "終着の駅長機", "黒鐘六号", 0x7FD8C0, 3.4f, 6.8f,
		new Weak("煙室の扉", 0, 3.45, 1.7, 1.0), new Weak("左手の合図灯", 1.75, 1.6, 0.1, 0.8), new Weak("背の圧力計", 0, 3.4, -2.4, 0.8));

	/** 弱点。x は本人の左、y は足元から、z は正面へのブロック数（まっすぐ立った姿勢）。 */
	public record Weak(String name, double x, double y, double z, double r) {}

	public final Stage stage;
	public final String title;
	public final String jaName;
	/** 目と予兆に使う色。 */
	public final int color;
	public final float width;
	public final float height;
	public final Weak[] weak;

	BossKind(Stage stage, String title, String jaName, int color, float width, float height, Weak... weak) {
		this.stage = stage;
		this.title = title;
		this.jaName = jaName;
		this.color = color;
		this.width = width;
		this.height = height;
		this.weak = weak;
	}

	public static BossKind of(Stage s) {
		for (BossKind k : values()) if (k.stage == s) return k;
		return CLERK;
	}

	public static BossKind byIndex(int i) {
		return i >= 0 && i < values().length ? values()[i] : CLERK;
	}
}
