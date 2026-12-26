package amaguri.karakuri;

/** 屋敷全体の警戒度（全員共通）。 */
public enum Alert {
	CALM("平穏"), SEARCH("捜索"), ALARM("警報");

	public final String jaName;

	Alert(String jaName) {
		this.jaName = jaName;
	}
}
