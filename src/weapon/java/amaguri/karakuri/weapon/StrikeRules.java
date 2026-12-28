package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** 打出・十尺・一筆・幕引きの純粋関数。演出（fx）も同じ計算を使い、見える線と当たる線をそろえる。 */
public final class StrikeRules {
	/** 打出の熱の上限と、当てずに冷めるまで（tick）。 */
	public static final int HEAT_MAX = 6, HEAT_KEEP = 30;
	/** 幕引きの拍の上限と、拍の前後に許すずれ（tick）。 */
	public static final int BEAT_MAX = 4, BEAT_EARLY = 2, BEAT_LATE = 3;
	/** 一筆の線が斬るまで（tick）。 */
	public static final int INK_DELAY = 14, INK_HEAVY_DELAY = 18;
	/** 一筆の、線を描く瞬間と、線が斬る時の威力の割合。 */
	static final float INK_NOW = 0.55f, INK_LATER = 0.75f;
	/** 十尺の先端（ここより遠く）は威力が上がる。 */
	static final double TIP = 5;
	static final float TIP_POWER = 1.25f;
	static final double HAUL_REACH = 10;
	/** 打出の大当たり・ためが床を鳴らす半径。 */
	public static final double SLAM_RADIUS = 2.5, SLAM_HEAVY_RADIUS = 3.2;
	/** ここより遠い所は、背後からでも一撃にならない。 */
	static final double NEAR = 4;
	/** ShotPayload の arg の詰め方。 */
	private static final int LEVEL = 4, PERIOD = 8;

	private StrikeRules() {}

	static boolean mine(Weapon w) {
		return w == Weapon.UCHIDE || w == Weapon.JUSSHAKU || w == Weapon.HITOFUDE || w == Weapon.MAKUHIKI;
	}

	// ---- 演出へ渡す値 ----

	static int pack(int stage, int level, int period) {
		return stage | level << LEVEL | period << PERIOD;
	}

	public static int stage(int arg) {
		return arg & 15;
	}

	public static int level(int arg) {
		return arg >> LEVEL & 15;
	}

	public static int period(int arg) {
		return arg >> PERIOD & 255;
	}

	// ---- 打出 ----

	/** 熱3つごとに1tick 速くなる。 */
	static int heatInterval(int interval, int heat) {
		return interval - heat / 3;
	}

	static float heatPower(MeleeRules.Move m, int heat) {
		return m == MeleeRules.Move.HEAVY ? 2 + 0.16f * heat : (m == MeleeRules.Move.COMBO ? 1 : MeleeRules.power(m, 1)) * (1 + 0.04f * heat);
	}

	/** 熱が満ちた三段目。 */
	static boolean jackpot(MeleeRules.Move m, int stage, int heat) {
		return m == MeleeRules.Move.COMBO && stage >= 3 && heat >= HEAT_MAX;
	}

	// ---- 幕引き ----

	/** 拍の長さ。振る間隔の4/3。 */
	static int beatPeriod(int interval) {
		return Math.max(BEAT_EARLY + 2, Math.round(interval * 4 / 3f));
	}

	/** 前に打ってから since で打った時の、次の拍の数。 */
	static int beat(int level, long since, int period) {
		return since >= period - BEAT_EARLY && since <= period + BEAT_LATE ? Math.min(BEAT_MAX, level + 1) : 0;
	}

	static float beatPower(MeleeRules.Move m, int level) {
		return m == MeleeRules.Move.HEAVY ? 2 + 0.25f * level : (m == MeleeRules.Move.COMBO ? 1 : MeleeRules.power(m, 1)) * (1 + 0.25f * level);
	}

	/** 響きの半径。拍が無ければ 0。 */
	public static double echo(boolean heavy, int level) {
		return heavy ? 4 + level : level == 0 ? 0 : 3.2 + 0.9 * level;
	}

	static float echoPower(boolean heavy) {
		return heavy ? 0.6f : 0.4f;
	}

	// ---- 一筆 ----

	/** 間合いを伸ばした線。使った人を中心に、水平に reach 倍、上下は控えめに広げる。 */
	public static List<Vec3> ink(int kind, int stage, Vec3 at, Vec3 aim, double reach) {
		List<Vec3> line = ink(kind, stage, at, aim);
		if (Math.abs(reach - 1) < 1.0e-6) return line;
		double up = 1 + (reach - 1) * 0.4;
		List<Vec3> out = new ArrayList<>();
		for (int i = 0; i < line.size(); i++) {
			Vec3 v = line.get(i).subtract(at), n = new Vec3(at.x + v.x * reach, at.y + v.y * up, at.z + v.z * reach);
			// 広げてもすき間ができないように、間の点を足す
			if (reach > 1.2 && i > 0) out.add(out.get(out.size() - 1).lerp(n, 0.5));
			out.add(n);
		}
		return out;
	}

	/** 宙に残る線。kind は ShotPayload の COMBO〜SLIDE、at は足元。 */
	public static List<Vec3> ink(int kind, int stage, Vec3 at, Vec3 aim) {
		Vec3 front = aim.multiply(1, 0, 1);
		front = front.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : front.normalize();
		Vec3 right = new Vec3(-front.z, 0, front.x);
		List<Vec3> out = new ArrayList<>();
		if (kind == ShotPayload.HEAVY) {
			// 正面に立つ円。下から右回りに一周と少し
			Vec3 c = at.add(front.scale(2.8)).add(0, 1.5, 0);
			for (int i = 0; i <= 18; i++) {
				double a = -Math.PI / 2 + Math.PI * 2.08 * i / 18, r = 1.75 - 0.012 * i;
				out.add(c.add(right.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r * 0.85, 0));
			}
			return out;
		}
		if (kind == ShotPayload.AIR) {
			for (int i = 0; i <= 18; i++) {
				double a = Math.PI * 2 * i / 18;
				out.add(at.add(front.scale(Math.cos(a) * 2.8)).add(right.scale(Math.sin(a) * 2.8)).add(0, 0.9 + 0.35 * Math.sin(a), 0));
			}
			return out;
		}
		boolean wide = kind == ShotPayload.SLIDE || stage >= 3;
		double half = Math.toRadians(wide ? 78 : 62), reach = wide ? 3.1 : 2.7, side = stage == 2 && !wide ? -1 : 1;
		for (int i = 0; i <= 12; i++) {
			double k = i / 12.0, a = side * (half - 2 * half * k);
			// 払いは右上から左下へ、返しは左下から右上へ、三段目は横一文字
			double y = wide ? 1.05 + 0.12 * Math.sin(k * Math.PI) : 1.15 + 0.85 * Math.sin(a) / Math.sin(half);
			out.add(at.add(front.scale(Math.cos(a) * reach)).add(right.scale(Math.sin(a) * reach)).add(0, y, 0));
		}
		return out;
	}

	public static int inkDelay(int kind) {
		return kind == ShotPayload.HEAVY ? INK_HEAVY_DELAY : INK_DELAY;
	}

	static float inkLater(MeleeRules.Move m, int stage) {
		return (m == MeleeRules.Move.HEAVY ? 1.95f : INK_LATER) * (m == MeleeRules.Move.HEAVY ? 1 : MeleeRules.power(m, stage));
	}

	// ---- 十尺 ----

	/** 尺の届く長さ。 */
	public static double reach(int kind) {
		return kind == ShotPayload.HEAVY ? HAUL_REACH : Weapon.JUSSHAKU.range;
	}

	/** 手繰り寄せる速さ。2.4 ブロック手前まで引く（地上は摩擦で速さの約2.2倍進む）。 */
	static double haul(double flat) {
		return Math.max(0, Math.min(1.9, (flat - 2.4) / 2.6));
	}
}
