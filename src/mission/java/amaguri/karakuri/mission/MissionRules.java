package amaguri.karakuri.mission;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.MissionType;
import amaguri.karakuri.Stage;

/** 仕事の数値（MC非依存の純粋関数）。 */
public final class MissionRules {
	public static final int LIMIT_TICKS = 20 * 60 * 20;
	public static final int REVIVE_TICKS = 15 * 20;
	public static final int SEARCH_TICKS = 20 * 20;
	public static final int DEFEND_TICKS = 45 * 20;
	public static final int ESCAPE_TICKS = 100 * 20;
	public static final int CLOCK_HP = 100;
	public static final int MAX_GUARDS = 22;

	private MissionRules() {}

	private static int clampPlayers(int n) {
		return Math.max(1, Math.min(4, n));
	}

	/** 大掃除のほかの仕事で、はじめから見回っている人形の数。 */
	public static int patrol(MissionType type, int players) {
		int n = clampPlayers(players);
		return Math.round((type == MissionType.WIND ? 4 + n : 4 + 2 * n) * 1.8f);
	}

	/** 大時計を守る時に、5秒ごとに来る数。 */
	public static int wave(int players) {
		return 3 + clampPlayers(players) * 3 / 4;
	}

	/** 舞台ごとの顔ぶれ。i 番目に出す人形の種類。 */
	public static GuardKind kind(Stage stage, int i) {
		GuardKind[] k = switch (stage) {
			case MANSION -> new GuardKind[] {GuardKind.SENTRY, GuardKind.SENTRY, GuardKind.SHIELD, GuardKind.SWEEPER, GuardKind.ARCHER, GuardKind.SENTRY, GuardKind.CRAWLER, GuardKind.DRUMMER};
			case FOUNDRY -> new GuardKind[] {GuardKind.SENTRY, GuardKind.SHIELD, GuardKind.RAMMER, GuardKind.SENTRY, GuardKind.SWEEPER, GuardKind.SHIELD, GuardKind.DRUMMER, GuardKind.ARCHER};
			case STATION -> new GuardKind[] {GuardKind.SENTRY, GuardKind.ARCHER, GuardKind.SWEEPER, GuardKind.SENTRY, GuardKind.CRAWLER, GuardKind.RAMMER, GuardKind.ARCHER, GuardKind.DRUMMER};
		};
		return k[Math.floorMod(i, k.length)];
	}

	/** おまかせの舞台。直前（無ければ -1）とは違うものを選ぶ。 */
	public static Stage pickStage(int last, java.util.random.RandomGenerator random) {
		int n = Stage.values().length;
		if (last < 0 || last >= n) return Stage.values()[random.nextInt(n)];
		return Stage.values()[(last + 1 + random.nextInt(n - 1)) % n];
	}

	/** 大槌の高さ（0=金床の上、1=上がりきり）。4秒で1往復し、落ちるのは一瞬。 */
	public static double hammer(int time) {
		int t = Math.floorMod(time, 80);
		if (t < 16) return 0;
		if (t < 48) return (t - 16) / 32.0;
		if (t < 60) return 1;
		return t < 64 ? 1 - (t - 60) * (t - 60) / 16.0 : 0;
	}

	/** 昇降台の高さ（0〜1）。下と上で2秒ずつ止まる。 */
	public static double lift(int time) {
		int t = Math.floorMod(time, 240);
		return t < 40 ? 0 : t < 120 ? (t - 40) / 80.0 : t < 160 ? 1 : 1 - (t - 160) / 80.0;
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

	/** 見つかってから宝が封じられるまで（20〜45秒）。遠いほど猶予がある。 */
	public static int sealTicks(double distance) {
		return (int) Math.round(Math.max(20, Math.min(45, 20 + distance / 4)) * 20);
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
