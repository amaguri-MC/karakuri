package amaguri.karakuri.fx;

import amaguri.karakuri.guardclient.GuardRenderState;

/**
 * 当たった瞬間の止め。サーバーの時間は止めず、演出の時計と当てた相手の姿勢だけを止める。
 * 自分の体の動きを再生する側は時刻に now() を使うと一緒に止まる。
 */
public final class HitStop {
	/** 連射で止まりっぱなしにならないように、次の止めまで空ける時間。 */
	private static final long GAP = 100;

	private static long start, until, lost, lastEnd;
	private static int target = -1;
	private static float[] held;

	private HitStop() {}

	/** 止めている間は進まないミリ秒の時計。 */
	public static long now() {
		long t = System.currentTimeMillis();
		if (until != 0 && t >= until) {
			lost += until - start;
			lastEnd = until;
			until = 0;
			held = null;
		}
		return (until != 0 ? start : t) - lost;
	}

	public static boolean frozen() {
		now();
		return until != 0;
	}

	static void stop(int entity, int millis, boolean force) {
		now();
		long t = System.currentTimeMillis();
		if (until == 0) {
			if (!force && t - lastEnd < GAP) return;
			start = t;
			until = t + millis;
			held = null;
		} else if (!force) {
			return;
		} else {
			until = Math.max(until, Math.min(start + 80, t + millis));
		}
		target = entity;
	}

	/** 止めている相手なら、最初の姿勢を保つ。 */
	public static void freeze(int entity, GuardRenderState s) {
		if (!frozen() || entity != target) return;
		if (held == null) held = new float[] {s.ageInTicks, s.walkAnimationPos, s.attack, s.hurt, s.windup};
		s.ageInTicks = held[0];
		s.walkAnimationPos = held[1];
		s.attack = held[2];
		s.hurt = held[3];
		s.windup = held[4];
	}

	static void reset() {
		until = 0;
		held = null;
		target = -1;
	}
}
