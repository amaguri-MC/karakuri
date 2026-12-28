package amaguri.karakuri;

/** 人形の種類。health=体力、weight=部隊の中での重さ。 */
public enum GuardKind {
	SENTRY("見張り人形", 40, 1),
	SWEEPER("ほうき人形", 18, 0.5),
	SHIELD("鍋ぶた人形", 60, 2),
	ARCHER("弓曳き人形", 28, 1.5),
	RAMMER("独楽人形", 45, 2),
	CRAWLER("蜘蛛足人形", 22, 1),
	DRUMMER("太鼓人形", 50, 2.5);

	public final String jaName;
	public final double health;
	public final double weight;

	GuardKind(String jaName, double health, double weight) {
		this.jaName = jaName;
		this.health = health;
		this.weight = weight;
	}
}
