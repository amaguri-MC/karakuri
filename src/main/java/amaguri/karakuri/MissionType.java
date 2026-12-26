package amaguri.karakuri;

/** 4つの仕事。 */
public enum MissionType {
	SWEEP("大掃除", "屋敷のからくり人形をすべて止めろ"),
	WIND("時計まわし", "ぜんまいを3つの大時計へ運び、巻き終わるまで守れ"),
	HEIST("お宝泥棒", "見つからずにお宝を3つ盗め"),
	BOSS("親方くずし", "人形たちの親方を探して止めろ");

	public final String jaName;
	public final String goal;

	MissionType(String jaName, String goal) {
		this.jaName = jaName;
		this.goal = goal;
	}

	public static MissionType byIndex(int i) {
		MissionType[] v = values();
		return v[Math.floorMod(i, v.length)];
	}
}
