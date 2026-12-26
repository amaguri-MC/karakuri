package amaguri.karakuri.mission;

/** 仕事の数値（MC非依存の純粋関数）。 */
public final class MissionRules {
	public static final int LIMIT_TICKS = 15 * 60 * 20;
	public static final int REVIVE_TICKS = 15 * 20;
	public static final int SEARCH_TICKS = 20 * 20;
	public static final int DEFEND_TICKS = 45 * 20;
	public static final int ESCAPE_TICKS = 60 * 20;
	public static final int CLOCK_HP = 100;
	public static final int MAX_GUARDS = 12;

	private MissionRules() {}

	private static int clampPlayers(int n) {
		return Math.max(1, Math.min(4, n));
	}

	public static int sweepTotal(int players) {
		return 4 + 4 * clampPlayers(players);
	}

	public static int revives(int players) {
		return 3 + players;
	}

	public static int alarmTicks(double minEscapeTime) {
		return (int) Math.round(60 * 20 * minEscapeTime);
	}

	public static int switchesNeeded(int players) {
		return players >= 2 ? 2 : 1;
	}

	/** 大時計の耐久。近くの人形は4体ぶんまで効く。 */
	public static int clockDamage(int hp, int attackers) {
		return Math.max(0, hp - Math.min(4, attackers) * 2);
	}

	public static int oil(int goals, double treasureValue) {
		return 15 + (int) Math.round(15 * goals * treasureValue);
	}
}
