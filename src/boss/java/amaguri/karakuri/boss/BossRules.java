package amaguri.karakuri.boss;

import amaguri.karakuri.boss.Zone.Look;
import amaguri.karakuri.boss.Zone.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** 親方の数値・技選び・予兆の置き方（MC非依存の純粋関数）。 */
public final class BossRules {
	/**
	 * 1人の時の体力。武器の威力表から: 五月雨は 5×30発 を 90+40tick で毎秒23、早打ちは 8×12発 を 72+25tick で毎秒20、
	 * 黒猫は 9×平均1.2 を 7tick ごとで毎秒31、裁ち切りは 26×1.2 を 22tick ごとで毎秒28。会心(15%で2倍)で×1.15。
	 * 大きな体を避けながら当てていられるのは4〜6割なので、実際には毎秒 10〜24、ならして 16。弱点・ひざつき・道具で約1割増し。
	 * 2400 ÷ 24 = 1分40秒＋段階変化と大技の合間で約2分、÷ 16 で約2分半、÷ 10 で4分。
	 */
	// 0.7.0: 道具の強化と歯車の増量に合わせて 2400 から上げた（道具込みで毎秒およそ31 → 約1分40秒が約2分10秒）
	static final double HEALTH = 3200;
	/** 1人増えるごとの割り増し。狙いが分かれて手が空く分より少し軽くして、4人では約2割早く終わる。 */
	static final double EXTRA = 0.8;
	/** 弱点1つの丈夫さ（体力に対する割合）。 */
	static final double WEAK_SHARE = 0.05;
	static final float WEAK_POWER = 1.35f, KNEEL_POWER = 1.6f, BACK_POWER = 1.25f;
	public static final int KNEEL = 100, SHIFT = 64, WAKE = 104, DYING = 64;
	/** 弱点を壊した後、次の弱点が壊れない間。 */
	static final int GUARDED = 160;
	static final int NORMAL_REST = 16, BIG_REST = 34;
	/** 走り抜ける技の速さ。体も同じ速さで進む。 */
	static final double RUSH = 1.15;
	/** 走り出しと、跳び槌の踏み切り・着地の時刻。 */
	static final int RUSH_AT = 22, LEAP_UP = 18, LEAP_DOWN = 38;
	static final double LEAP_HEIGHT = 10;

	private BossRules() {}

	public static double health(int players) {
		return HEALTH * (1 + EXTRA * (Math.max(1, Math.min(4, players)) - 1));
	}

	/** その段階で体力が下がれる限り（3段階目は0）。 */
	public static double floor(int phase, double max) {
		return phase >= 2 ? 0 : max * (phase == 0 ? 0.66 : 0.33);
	}

	/** 道具の効きを合わせた、親方の時計の進む速さ。止まりはしない。 */
	static float pace(boolean bound, boolean slow, boolean drowsy) {
		return bound ? 0.3f : slow ? 0.6f : drowsy ? 0.75f : 1f;
	}

	/** 技の後の一息。段階が進むほど短い。 */
	static int rest(BossMove m, int phase) {
		return (m.big ? BIG_REST : NORMAL_REST) - phase * (m.big ? 6 : 4);
	}

	/** 段階の変わり目に呼ぶ手下の数。 */
	static int helpers(int players) {
		return players >= 3 ? 3 : 2;
	}

	/** 次の技。直前と同じ技は出さず、大技の前にはふつうの技をはさむ。dist は相手まで。 */
	static BossMove pick(BossKind kind, int phase, double dist, BossMove last, BossMove lastBig, int normals, RandomGenerator r) {
		boolean big = normals >= (phase == 0 ? 3 : 2);
		List<BossMove> all = new ArrayList<>();
		int total = 0;
		for (BossMove m : BossMove.of(kind)) {
			if (m == last || m.big != big || m.phase > phase || m == lastBig || dist < m.min || dist > m.max) continue;
			all.add(m);
			total += m.weight;
		}
		if (all.isEmpty()) {
			for (BossMove m : BossMove.of(kind)) if (m != last && m.phase <= phase && m.max >= 60 && !(m.big && last != null && last.big)) {
				all.add(m);
				total += m.weight;
			}
		}
		int at = r.nextInt(total);
		for (BossMove m : all) if ((at -= m.weight) < 0) return m;
		return all.get(0);
	}

	/** 技を出す時の場面。targets は {x,y,z} で、先頭が狙う相手。half は間の中心から壁まで。run は正面へ何ブロック走れるか。 */
	record Scene(double x, double y, double z, float yaw, double cx, double cz, double half, int phase, double run, List<double[]> targets, RandomGenerator random) {}

	static float yawTo(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	private static Zone zone(Shape s, Look l, double x, double y, double z, double yaw, double a, double b, double c, double lo, double hi, int start, int end, double speed, double damage, int flags) {
		return new Zone(s, l, x, y, z, (float) yaw, (float) a, (float) b, (float) c, (float) lo, (float) hi, start, end, (float) speed, (float) damage, flags);
	}

	private static Zone ball(Look l, double[] from, double yaw, double pitch, double r, double range, int start, double speed, double damage) {
		return zone(Shape.BALL, l, from[0], from[1], from[2], yaw, range, r, pitch, 0, 0, start, start + (int) Math.ceil(range / speed), speed, damage, Zone.COVER);
	}

	private static double[] ahead(Scene s, double f, double up) {
		double r = Math.toRadians(s.yaw);
		return new double[] {s.x - Math.sin(r) * f, s.y + up, s.z + Math.cos(r) * f};
	}

	private static double[] aim(double[] from, double[] to) {
		double dx = to[0] - from[0], dy = to[1] + 1 - from[1], dz = to[2] - from[2];
		return new double[] {yawTo(dx, dz), Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
	}

	private static Zone rush(Scene s, double half) {
		double length = Math.max(4, Math.min(34, s.run));
		return zone(Shape.LANE, Look.WIND, s.x, s.y, s.z, s.yaw, length + 2, half, 4, -1, 4.5, RUSH_AT, RUSH_AT + (int) Math.ceil((length + 2) / RUSH), RUSH, 7, 0);
	}

	/** step 番目の予兆。どれも最初の当たりまで15tick(0.75秒)以上ある。 */
	static List<Zone> zones(BossMove m, int step, Scene s) {
		List<Zone> out = new ArrayList<>();
		double[] t = s.targets.get(0);
		RandomGenerator r = s.random;
		switch (m) {
			case TRAY -> out.add(zone(Shape.FAN, Look.WIND, s.x, s.y, s.z, s.yaw, 8.5, 80, 0, -1, 3.4, 17, 20, 0, 6, 0));
			case BEADS -> {
				double[] from = ahead(s, 1.6, 3.4), a = aim(from, t);
				int side = 2 + s.phase;
				for (int i = -side; i <= side; i++) out.add(ball(Look.BEAD, from, a[0] + (i + step * 0.5) * 11, a[1], 0.55, 46, 18, 0.9, 5));
				for (int i = 1; i < s.targets.size(); i++) {
					double[] o = aim(from, s.targets.get(i));
					out.add(ball(Look.BEAD, from, o[0], o[1], 0.55, 46, 18, 0.9, 5));
				}
			}
			case SLIPS -> {
				for (double[] o : s.targets) {
					out.add(zone(Shape.DISC, Look.PAPER, o[0], o[1], o[2], 0, 2.5, 0, 0, -1, 2.4, 20, 23, 0, 5, Zone.LOB));
					if (s.phase == 2) {
						double a = r.nextDouble() * Math.PI * 2;
						out.add(zone(Shape.DISC, Look.PAPER, o[0] + Math.cos(a) * 4.5, o[1], o[2] + Math.sin(a) * 4.5, 0, 2.2, 0, 0, -1, 2.4, 24, 27, 0, 5, Zone.LOB));
					}
				}
			}
			case CARRY -> out.add(rush(s, 2.1));
			case LEDGER -> {
				// 壁ぎわから珠の列が転がって来る。低い列は跳び、高い列は滑る
				int q = r.nextInt(4), rows = 4 + s.phase;
				for (int i = 0; i < rows; i++) {
					boolean high = i % 2 == 1;
					double yaw = (s.phase == 2 && i >= 3 ? q + 1 : q) * 90, k = Math.toRadians(yaw);
					int at = 34 + i * 26;
					out.add(zone(Shape.WALL, Look.BEAD, s.cx + Math.sin(k) * s.half, s.y, s.cz - Math.cos(k) * s.half, yaw, s.half * 2, s.half, 0.45,
						high ? 1.55 : -0.5, high ? 3.3 : 0.75, at, at + (int) (s.half * 2 / 0.6), 0.6, 6, 0));
				}
			}
			case TEATIME -> out.add(zone(Shape.DISC, Look.TEA, s.cx, s.y, s.cz, 0, s.half * 1.2, 0, 0, -1, 0.7, 56, 78, 0, 7, 0));
			case TALLY -> {
				// 渦のように回りながら放つ玉
				int arms = 3 + s.phase, turn = r.nextBoolean() ? 1 : -1;
				double[] from = {s.x, s.y + 1, s.z};
				for (int i = 0; i < 11; i++) for (int k = 0; k < arms; k++) out.add(ball(Look.BEAD, from, s.yaw + k * 360.0 / arms + i * 13 * turn, 0, 0.6, 34, 26 + i * 8, 0.55, 5));
			}
			case SLAM -> {
				double[] at = ahead(s, Math.max(3.6, Math.min(6.5, Math.hypot(t[0] - s.x, t[2] - s.z))), 0);
				out.add(zone(Shape.DISC, Look.HAMMER, at[0], s.y, at[2], 0, 4.2, 0, 0, -1, 3.4, 21, 24, 0, 8, 0));
				out.add(zone(Shape.RING, Look.SHOCK, at[0], s.y, at[2], 0, 13 + s.phase * 5, 0.5, 4.2, -1, 0.75, 22, 22 + (int) ((9 + s.phase * 5) / 0.6), 0.6, 5, 0));
			}
			case SWEEP -> out.add(zone(Shape.FAN, Look.WIND, s.x, s.y, s.z, s.yaw, 8.5, 112, 0, -1, 3.6, 18, 21, 0, 7, 0));
			case COALS -> {
				for (double[] o : s.targets) for (int i = 0; i <= s.phase; i++) {
					double a = r.nextDouble() * Math.PI * 2, d = i == 0 ? 0 : 4.5 + r.nextDouble() * 2;
					double x = o[0] + Math.cos(a) * d, z = o[2] + Math.sin(a) * d;
					out.add(zone(Shape.DISC, Look.COAL, x, o[1], z, 0, 2.8, 0, 0, -1, 2.6, 24 + i * 5, 27 + i * 5, 0, 5, Zone.LOB));
					out.add(zone(Shape.DISC, Look.FIRE, x, o[1], z, 0, 2.1, 0, 0, -1, 0.6, 36 + i * 5, 100 + i * 5, 0, 2, Zone.BURN));
				}
			}
			case LEAP -> {
				out.add(zone(Shape.DISC, Look.HAMMER, t[0], s.y, t[2], 0, 6, 0, 0, -1, 4, LEAP_DOWN, LEAP_DOWN + 3, 0, 8, 0));
				out.add(zone(Shape.RING, Look.SHOCK, t[0], s.y, t[2], 0, 24, 0.5, 6, -1, 0.75, LEAP_DOWN + 1, LEAP_DOWN + 31, 0.6, 5, 0));
			}
			case QUAKE -> {
				for (int i = 0; i < 3 + (s.phase == 2 ? 1 : 0); i++) {
					int at = 28 + i * 18;
					out.add(zone(Shape.RING, Look.SHOCK, s.x, s.y, s.z, 0, s.half * 1.3, 0.5, 2.5, -1, 0.75, at, at + (int) (s.half * 1.3 / 0.65), 0.65, 6, 0));
				}
			}
			case BREATH -> {
				int turn = r.nextBoolean() ? 1 : -1;
				out.add(zone(Shape.FAN, Look.FIRE, s.x, s.y, s.z, s.yaw - 75 * turn, 25, 15, 2, -1, 4.4, 36, 148, 2.3 * turn, 7, Zone.COVER | (s.phase == 2 ? Zone.TWIN : 0)));
			}
			case ARM -> {
				double yaw = yawTo(t[0] - s.x, t[2] - s.z);
				out.add(zone(Shape.LANE, Look.HAMMER, s.x, s.y, s.z, yaw, 11.5, 1.7, 0, -1, 4, 16, 19, 0, 6, 0));
				if (s.phase > 0) for (int k = -1; k <= 1; k += 2) out.add(zone(Shape.LANE, Look.HAMMER, s.x, s.y, s.z, yaw + k * 42, 11.5, 1.4, 0, -1, 4, 16, 19, 0, 6, 0));
			}
			case STEAM -> out.add(zone(Shape.DISC, Look.STEAM, s.x, s.y, s.z, 0, 7, 0, 0, -1, 3.5, 17, 22, 0, 5, 0));
			case LAMPS -> {
				double[] from = {s.x, s.y + 1.1, s.z}, high = ahead(s, 1, 4.4);
				int n = 10 + s.phase * 2;
				for (int i = 0; i < n; i++) out.add(ball(Look.LANTERN, from, s.yaw + (i + step * 0.5) * 360.0 / n, 0, 0.6, 32, 18, 0.55, 5));
				for (double[] o : s.targets) {
					double[] a = aim(high, o);
					out.add(ball(Look.LANTERN, high, a[0], a[1], 0.6, 48, 20, 0.95, 5));
				}
			}
			case DEPART -> out.add(rush(s, 2.2));
			case EXPRESS -> {
				// 5本の線路のうち、はじめは3本、次は残りの2本を通る
				double yaw = (s.phase == 2 && step == 1 ? 90 : 0) + (r.nextBoolean() ? 180 : 0), k = Math.toRadians(yaw);
				for (int i = -2; i <= 2; i++) {
					if ((i & 1) != step) continue;
					double off = i * s.half * 0.4;
					out.add(zone(Shape.LANE, Look.TRAIN, s.cx + Math.sin(k) * s.half + Math.cos(k) * off, s.y, s.cz - Math.cos(k) * s.half + Math.sin(k) * off, yaw,
						s.half * 2, s.half * 0.13, 17, -1, 5, 42, 42 + (int) ((s.half * 2 + 17) / 1.7), 1.7, 8, 0));
				}
			}
			case WHISTLE -> out.add(zone(Shape.DISC, Look.SOUND, s.x, s.y, s.z, 0, 48, 4.5, 0, -4, 40, 60, 62, 0, 8, Zone.COVER));
			case ARMS -> {
				int turn = r.nextBoolean() ? 1 : -1;
				out.add(zone(Shape.BAR, Look.HAMMER, s.x, s.y, s.z, s.yaw + 90, 21, 0.45, 2.6, -1, 0.75, 34, 170, 2.3 * turn, 5, Zone.TWIN));
				if (s.phase == 2) out.add(zone(Shape.BAR, Look.HAMMER, s.x, s.y, s.z, s.yaw, 21, 0.45, 2.6, 1.55, 3.2, 34, 170, 2.3 * turn, 5, Zone.TWIN));
			}
		}
		return out;
	}
}
