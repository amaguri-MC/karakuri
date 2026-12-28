package amaguri.karakuri.boss;

import java.util.ArrayList;
import java.util.List;

/**
 * 親方の技。ticks=全体の長さ、min〜max=相手までの間合い、phase=使い始める段階(0〜2)、weight=選ばれやすさ。
 * big は広い間を使う大技。center は間の中央へ寄ってから出す。steps は予兆を置く時刻。
 */
public enum BossMove {
	// 番頭
	TRAY(BossKind.CLERK, "盆払い", 42, 0, 9, 0, 3, false, false, 0),
	BEADS(BossKind.CLERK, "珠弾き", 62, 6, 60, 0, 3, false, false, 0, 16),
	SLIPS(BossKind.CLERK, "取り立て札", 74, 0, 60, 0, 2, false, false, 0, 13, 26),
	CARRY(BossKind.CLERK, "お運び突進", 74, 8, 60, 0, 2, false, false, 0),
	LEDGER(BossKind.CLERK, "総勘定", 118, 0, 60, 0, 1, true, true, 0),
	TEATIME(BossKind.CLERK, "大茶の湯", 104, 0, 60, 0, 1, true, true, 0),
	TALLY(BossKind.CLERK, "珠の大渦", 132, 0, 60, 1, 1, true, true, 0),
	// 鍛冶頭
	SLAM(BossKind.SMITH, "大槌落とし", 56, 0, 11, 0, 3, false, false, 0),
	SWEEP(BossKind.SMITH, "横薙ぎ", 42, 0, 9, 0, 3, false, false, 0),
	COALS(BossKind.SMITH, "焼け玉", 68, 6, 60, 0, 3, false, false, 0, 16),
	LEAP(BossKind.SMITH, "跳び槌", 76, 9, 60, 0, 1, true, false, 0),
	QUAKE(BossKind.SMITH, "三連地鳴り", 104, 0, 60, 0, 1, true, true, 0),
	BREATH(BossKind.SMITH, "火床の息", 168, 0, 60, 0, 1, true, true, 0),
	// 駅長機
	ARM(BossKind.STATION, "腕木打ち", 54, 0, 12, 0, 3, false, false, 0, 13),
	STEAM(BossKind.STATION, "蒸気払い", 42, 0, 7, 0, 3, false, false, 0),
	LAMPS(BossKind.STATION, "信号弾", 64, 5, 60, 0, 3, false, false, 0, 16),
	DEPART(BossKind.STATION, "発車", 76, 8, 60, 0, 2, false, false, 0),
	EXPRESS(BossKind.STATION, "急行通過", 132, 0, 60, 0, 1, true, true, 0, 40),
	WHISTLE(BossKind.STATION, "終電の汽笛", 92, 0, 60, 0, 1, true, true, 0),
	ARMS(BossKind.STATION, "腕木回し", 186, 0, 60, 1, 1, true, true, 0);

	public final BossKind kind;
	public final String jaName;
	public final int ticks;
	public final double min;
	public final double max;
	public final int phase;
	public final int weight;
	public final boolean big;
	public final boolean center;
	public final int[] steps;

	BossMove(BossKind kind, String jaName, int ticks, double min, double max, int phase, int weight, boolean big, boolean center, int... steps) {
		this.kind = kind;
		this.jaName = jaName;
		this.ticks = ticks;
		this.min = min;
		this.max = max;
		this.phase = phase;
		this.weight = weight;
		this.big = big;
		this.center = center;
		this.steps = steps;
	}

	public static List<BossMove> of(BossKind kind) {
		List<BossMove> out = new ArrayList<>();
		for (BossMove m : values()) if (m.kind == kind) out.add(m);
		return out;
	}

	public static BossMove byIndex(int i) {
		return i >= 0 && i < values().length ? values()[i] : null;
	}
}
