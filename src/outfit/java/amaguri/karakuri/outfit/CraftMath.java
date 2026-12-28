package amaguri.karakuri.outfit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 飴細工師・凧師・獅子舞の道具の数値と計算（MC非依存。サーバーと画面の両方が使う）。 */
public final class CraftMath {
	// ===== 飴細工師 =====
	public static final int GLOB_TICKS = 7, POOL_TICKS = 200, POOL_STICK = 40, POOL_ROOT = 30;
	public static final double POOL_RANGE = 14, POOL_RADIUS = 3.5, POOL_SPEED = 0.35;
	public static final int BIRDS = 3, BIRD_GAP = 4, COAT_TICKS = 60;
	public static final double BIRD_RANGE = 24;
	public static final float BIRD_DAMAGE = 6, COAT_FRAILTY = 1.3f, COAT_FRAILTY_BOSS = 1.1f;
	public static final double BRIDGE_LENGTH = 14, BRIDGE_SLOPE = 0.5, BRIDGE_HALF = 0.9;
	public static final int BRIDGE_TICKS = 240;
	public static final int POT_CHARGE = 22, SEA_TICKS = 160, SEA_COAT = 30;
	public static final double SEA_RADIUS = 12, SEA_SPEED = 0.3;
	public static final float SEA_FIRST = 6, SEA_TICK = 3, SEA_BURST = 20;
	/** 大技は親方には弱めて効く。 */
	public static final float BOSS_RATE = 0.7f;

	// ===== 凧師 =====
	public static final int RIDE_TICKS = 120;
	/** 凧乗りの速さ（ブロック/tick）と、床からの高さの限り。 */
	public static final double RIDE_SPEED = 0.42, RIDE_CLIMB = 0.24, RIDE_CEILING = 7;
	public static final int EYE_TICKS = 400;
	public static final double EYE_RADIUS = 18, EYE_HEIGHT = 6;
	public static final float EYE_FRAILTY = 1.15f, EYE_FRAILTY_BOSS = 1.08f;
	public static final double FIGHT_RANGE = 22, FIGHT_RADIUS = 3.6;
	public static final int FIGHT_REACH = 6, FIGHT_SPIN = 36, FIGHT_THROW = 16;
	public static final float FIGHT_BUMP = 10, FIGHT_SCRAPE = 4, FIGHT_SLAM = 14, FIGHT_SLASH = 9;
	public static final int STORM_KITES = 10, STORM_CHARGE = 16, STORM_GAP = 5, DIVE_TICKS = 8;
	public static final double STORM_RADIUS = 15, STORM_BLAST = 3;
	public static final float STORM_DAMAGE = 13;
	/** 1体に当たる凧の数の限り。 */
	public static final int STORM_HITS = 3, STORM_HITS_BOSS = 4;

	// ===== 獅子舞 =====
	public static final int BITE_AT = 4, BITE_TICKS = 11, BITE_TARGETS = 3;
	public static final double BITE_REACH = 3.8;
	public static final float BITE_DAMAGE = 16, BITE_HEAL = 3, BITE_HEAL_BOSS = 2;
	public static final int SHAKE_TICKS = 40, STAGGER_TICKS = 30;
	public static final double SHAKE_ANGLE = 65;
	public static final float SHAKE_DAMAGE = 16;
	public static final int ROAR_TICKS = 50;
	public static final double ROAR_RADIUS = 9;
	public static final int TWIN_TICKS = 170, TWIN_GAP = 16, TWIN_FIRST = 20, TWIN_WHIRL = 24;
	public static final double TWIN_RANGE = 10, WHIRL_RADIUS = 6;
	public static final float TWIN_DAMAGE = 11, WHIRL_DAMAGE = 20, TWIN_WARD = 0.65f;

	private CraftMath() {}

	/** 班長は半分、親方は1.5秒まで（親方は止まらず、動きが鈍るだけ）。 */
	public static int holdTicks(int ticks, boolean leader, boolean boss) {
		return boss ? Math.min(30, ticks) : leader ? ticks / 2 : ticks;
	}

	/** 飴の小鳥が飛ぶ長さ。 */
	public static int birdTicks(double distance) {
		return (int) Math.max(8, Math.min(26, Math.round(6 + distance * 0.8)));
	}

	/** 小鳥の道。横へふくらんで飛ぶ。a から b へ、k は 0〜1。lane は何羽目か。 */
	public static double[] arc(double[] a, double[] b, double k, int lane) {
		double dx = b[0] - a[0], dz = b[2] - a[2], len = Math.max(1.0e-6, Math.hypot(dx, dz));
		double w = 4 * k * (1 - k), side = (lane - 1) * Math.min(2.4, len * 0.3), up = Math.min(2.2, 0.6 + len * 0.12);
		return new double[] {a[0] + dx * k - dz / len * side * w, a[1] + (b[1] - a[1]) * k + up * w, a[2] + dz * k + dx / len * side * w};
	}

	// ===== 飴の橋 =====

	/** 橋の1マス。step は上面の高さ（1〜4、1段=4分の1ブロック）、along は始点からの距離。 */
	public record Plank(int x, int y, int z, int step, double along) {}

	/** 目的の高さまでの傾き（歩いて上がれる範囲）。 */
	public static double slope(double rise, double length) {
		return length < 1.0e-6 ? 0 : Math.max(-BRIDGE_SLOPE, Math.min(BRIDGE_SLOPE, rise / length));
	}

	/** 足元 (x,y,z) から水平の向き (dx,dz) へ length 伸ばした橋のマス。手前から順。 */
	public static List<Plank> planks(double x, double y, double z, double dx, double dz, double length, double slope) {
		Map<Long, Plank> out = new LinkedHashMap<>();
		for (double s = 0; s <= length; s += 0.25) for (double w = -BRIDGE_HALF; w <= BRIDGE_HALF + 1.0e-9; w += BRIDGE_HALF / 2) {
			int cx = (int) Math.floor(x + dx * s - dz * w), cz = (int) Math.floor(z + dz * s + dx * w);
			long key = (long) cx << 32 ^ cz & 0xFFFFFFFFL;
			if (out.containsKey(key)) continue;
			double along = Math.max(0, (cx + 0.5 - x) * dx + (cz + 0.5 - z) * dz);
			int top = (int) Math.round((y + slope * along) * 4), cy = Math.floorDiv(top + 3, 4) - 1;
			out.put(key, new Plank(cx, cy, cz, top - cy * 4, along));
		}
		return new ArrayList<>(out.values());
	}

	// ===== 床に広がる飴 =====

	/** 床を1マス調べる。near くらいの高さの床の高さ。無い・ふさがっている時は NaN。 */
	public interface Floor {
		double at(int x, int z, double near);
	}

	/** 飴の広がったマス。 */
	public record Cell(int x, int z, double y, double far) {}

	public static long key(int x, int z) {
		return (long) x << 32 ^ z & 0xFFFFFFFFL;
	}

	/** 真ん中から床づたいに広がるマス。壁は越えず、段は少しだけ上り、低い方へは流れ落ちる。 */
	public static Map<Long, Cell> spread(Floor floor, double x, double y, double z, double radius) {
		Map<Long, Cell> out = new LinkedHashMap<>();
		Set<Long> seen = new HashSet<>();
		Deque<Cell> next = new ArrayDeque<>();
		int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
		double first = floor.at(cx, cz, y);
		if (Double.isNaN(first)) return out;
		next.add(new Cell(cx, cz, first, 0));
		seen.add(key(cx, cz));
		while (!next.isEmpty()) {
			Cell c = next.poll();
			out.put(key(c.x, c.z), c);
			for (int i = 0; i < 4; i++) {
				int nx = c.x + (i == 0 ? 1 : i == 1 ? -1 : 0), nz = c.z + (i == 2 ? 1 : i == 3 ? -1 : 0);
				double far = Math.hypot(nx + 0.5 - x, nz + 0.5 - z);
				if (far > radius || !seen.add(key(nx, nz))) continue;
				double h = floor.at(nx, nz, c.y);
				if (!Double.isNaN(h) && h - c.y <= 0.6 && c.y - h <= 1.5) next.add(new Cell(nx, nz, h, far));
			}
		}
		return out;
	}

	// ===== 凧 =====

	/** けんか凧で振り回される相手の、使った人から見た位置。t は振り始めてからの tick。 */
	public static double[] orbit(double startAngle, double t) {
		double k = Math.max(0, Math.min(1, t / 8)), a = startAngle + Math.PI * 4 * t / FIGHT_SPIN;
		return new double[] {Math.cos(a) * FIGHT_RADIUS, 0.4 + 1.1 * k, Math.sin(a) * FIGHT_RADIUS};
	}

	/** 大凧の陣で i 番目の凧が控える位置（中心から）。h は高さ。 */
	public static double[] perch(int i, double h, double t) {
		double a = Math.PI * 2 * i / STORM_KITES + t * 0.03, k = Math.max(0, Math.min(1, t / STORM_CHARGE));
		k = 1 - (1 - k) * (1 - k);
		return new double[] {Math.cos(a) * 4.5 * k, 1.4 + (h - 1.4) * k + 0.25 * Math.sin(t * 0.2 + i), Math.sin(a) * 4.5 * k};
	}

	// ===== 獅子 =====

	/** 向き yaw の正面 half 度以内か（上下は見ない）。 */
	public static boolean facing(double yaw, double dx, double dz, double half) {
		double len = Math.hypot(dx, dz);
		if (len < 1.0e-4) return true;
		double r = Math.toRadians(yaw);
		return (-Math.sin(r) * dx + Math.cos(r) * dz) / len >= Math.cos(Math.toRadians(half));
	}
}
