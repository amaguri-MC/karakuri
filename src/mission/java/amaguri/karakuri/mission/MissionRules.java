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

	/** 仕掛けの元栓を閉めている時間。 */
	public static final int HAZARD_TICKS = 90 * 20;
	/** 眠り鈴が鳴るまでの揺れ。 */
	public static final int BELL_LIMIT = 40;

	/** 見つかってから宝が封じられるまで（20〜40秒）。遠いほど猶予がある。 */
	public static int sealTicks(double distance) {
		return (int) Math.round(Math.max(20, Math.min(40, 20 + distance / 4)) * 20);
	}

	/** 影踏みの床の段階。0=A組が光る 1=次はB組 2=B組が光る 3=次はA組。1組 3.5 秒（最後の1秒が合図）。 */
	public static int glowPhase(int age) {
		int t = Math.floorMod(age, 140);
		return t < 50 ? 0 : t < 70 ? 1 : t < 120 ? 2 : 3;
	}

	/** その段階での床の見た目。0〜3 以外は止めている間。合図の間は次に光る組が橙色になり、いまの組はまだ光る。 */
	static Mat glow(int phase, boolean groupA) {
		return switch (phase) {
			case 0, 1 -> groupA ? Mat.GLOW : phase == 1 ? Mat.GLOW_SOON : Mat.GLOW_OFF;
			case 2, 3 -> !groupA ? Mat.GLOW : phase == 3 ? Mat.GLOW_SOON : Mat.GLOW_OFF;
			default -> Mat.GLOW_OFF;
		};
	}

	/** 大時計の耐久。近くの人形は4体ぶんまで効く。 */
	public static int clockDamage(int hp, int attackers) {
		return Math.max(0, hp - Math.min(4, attackers) * 2);
	}

	public static int oil(int goals, double treasureValue) {
		return 15 + (int) Math.round(15 * goals * treasureValue);
	}
}
