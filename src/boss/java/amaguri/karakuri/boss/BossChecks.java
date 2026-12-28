package amaguri.karakuri.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 避けられること・数値の確かめ（MC非依存。BossTests と手元の両方から呼ぶ）。 */
final class BossChecks {
	private static final double HALF = 30;

	private BossChecks() {}

	private static void check(boolean ok, String what) {
		if (!ok) throw new IllegalStateException(what);
	}

	private static BossRules.Scene scene(int phase, long seed, double... target) {
		return new BossRules.Scene(0, 0, 0, 0, 0, 0, HALF, phase, 16, List.of(target), new Random(seed));
	}

	/** その場に立ったままの人が、いつか当たるか。step は何番目の予兆か。y は足の高さの変化。 */
	private static boolean struck(List<Zone> zones, double x, double z, double height, java.util.function.IntToDoubleFunction y) {
		for (int t = 0; t < 400; t++) for (Zone q : zones) if (q.hits(t, 1, x, y.applyAsDouble(t), z, height)) return true;
		return false;
	}

	static void rules() {
		check(BossRules.health(1) == BossRules.HEALTH && BossRules.health(4) > BossRules.health(3) && BossRules.health(9) == BossRules.health(4), "体力");
		check(BossRules.floor(0, 1000) == 660 && BossRules.floor(1, 1000) == 330 && BossRules.floor(2, 1000) == 0, "段階の境");
		check(BossRules.pace(true, true, true) > 0 && BossRules.pace(false, true, false) < 1 && BossRules.pace(false, false, false) == 1, "足止めの効き");
		for (BossKind k : BossKind.values()) {
			List<BossMove> all = BossMove.of(k);
			check(all.size() >= 5 && all.stream().filter(m -> m.big).count() >= 3 && k.weak.length >= 2 && k.height >= 5 && k.height <= 7, "技の数 " + k);
			check(all.stream().anyMatch(m -> m.max >= 60 && !m.big), "遠くへ届く技 " + k);
			for (int phase = 0; phase < 3; phase++) {
				Random r = new Random(7);
				BossMove last = null, lastBig = null;
				int normals = 0;
				for (int i = 0; i < 4000; i++) {
					double dist = r.nextDouble() * 40;
					BossMove m = BossRules.pick(k, phase, dist, last, lastBig, normals, r);
					check(m != last && m.kind == k && m.phase <= phase, "同じ技が続いた " + m);
					check(!m.big || last != null && !last.big, "大技が続いた " + m);
					normals = m.big ? 0 : normals + 1;
					check(normals <= 4, "大技が出ない " + k + phase);
					if (m.big) lastBig = m;
					last = m;
				}
			}
		}
	}

	/** どの技も、予兆が0.7秒以上あり、一撃では倒れず、技の途中で次の手が切れない。 */
	static void telegraphs() {
		for (BossMove m : BossMove.values()) for (int phase = m.phase; phase < 3; phase++) for (int s = 0; s < m.steps.length; s++) {
			List<Zone> zones = BossRules.zones(m, s, scene(phase, s, 4, 0, 8));
			check(!zones.isEmpty() && zones.size() < 200, "予兆がない " + m);
			check(m.steps[s] < m.ticks, "手順の時刻 " + m);
			for (Zone z : zones) {
				check(z.start() >= 14 && z.end() >= z.start(), "予兆が短い " + m + " " + z);
				check(z.damage() * 1.2 < 10, "重すぎる " + m);
				check(Double.isFinite(z.x() + z.y() + z.z() + z.yaw() + z.a() + z.c()), "値 " + m);
			}
		}
	}

	/** 大技の避け方。 */
	static void dodges() {
		// 立ったままなら当たる
		for (BossMove m : new BossMove[] {BossMove.TEATIME, BossMove.QUAKE, BossMove.LEDGER, BossMove.BREATH, BossMove.WHISTLE, BossMove.ARMS}) {
			check(struck(BossRules.zones(m, 0, scene(0, 1, 5, 0, 8)), 5, 8, 1.8, t -> 0), "当たらない大技 " + m);
		}
		// 茶の湯: 中二階（高さ6）と、二段跳び＋糸吊りで越えられる
		List<Zone> tea = BossRules.zones(BossMove.TEATIME, 0, scene(0, 1, 5, 0, 8));
		check(!struck(tea, 5, 8, 1.8, t -> 6), "中二階");
		check(!struck(tea, 5, 8, 1.8, t -> t < 52 ? 0 : t < 60 ? (t - 52) * 0.35 : Math.max(0, 2.8 - (t - 60) * 0.035)), "糸吊り");
		// 地鳴りと低い珠: 届いた時に跳べば当たらない
		for (Zone z : BossRules.zones(BossMove.QUAKE, 0, scene(2, 1, 5, 0, 8))) check(jumpable(z, 5, 8), "跳べない " + z);
		// 総勘定: 低い列は跳び、高い列はしゃがみの高さ（滑り）でくぐる
		for (Zone z : BossRules.zones(BossMove.LEDGER, 0, scene(2, 3, 5, 0, 8))) {
			if (z.lo() > 0) check(!struck(List.of(z), 5, 8, 1.5, t -> 0) && struck(List.of(z), 5, 8, 1.8, t -> 0), "くぐれない " + z);
			else check(jumpable(z, 5, 8), "跳べない " + z);
		}
		// 腕木: 低い腕は跳び、高い腕はくぐる
		List<Zone> arms = BossRules.zones(BossMove.ARMS, 0, scene(2, 3, 5, 0, 8));
		check(jumpable(arms.get(0), 5, 8) && !struck(List.of(arms.get(1)), 5, 8, 1.5, t -> 0), "腕木");
		// 汽笛: 懐の緑の輪の中は安全
		check(!struck(BossRules.zones(BossMove.WHISTLE, 0, scene(0, 1, 5, 0, 8)), 0, 3, 1.8, t -> 0), "懐");
		// 急行: 1回ごとに、間のどこかに広い安全な帯がある
		for (int phase = 0; phase < 3; phase++) for (int step = 0; step < 2; step++) for (int seed = 0; seed < 6; seed++) {
			List<Zone> trains = BossRules.zones(BossMove.EXPRESS, step, scene(phase, seed, 5, 0, 8));
			int safe = 0;
			for (int x = -18; x <= 18; x += 2) for (int z = -18; z <= 18; z += 2) if (!struck(trains, x, z, 1.8, t -> 0)) safe++;
			check(safe > 100 && safe < 361, "急行の逃げ場 " + safe);
			check(!struck(trains, 0, 28, 1.8, t -> 6), "急行と中二階");
		}
		// 突進: 横へ3歩で外れる
		check(!struck(BossRules.zones(BossMove.CARRY, 0, scene(0, 1, 0, 0, 10)), 2.6, 8, 1.8, t -> 0) && struck(BossRules.zones(BossMove.CARRY, 0, scene(0, 1, 0, 0, 10)), 0.5, 8, 1.8, t -> 0), "突進");
	}

	/** ふつうの跳び（頂点1.25、足が離れて約12tick）を一番よい時に出せば、1度も当たらないか。 */
	private static boolean jumpable(Zone z, double x, double pz) {
		int first = -1, last = -1;
		for (int t = 0; t < 400; t++) if (z.hits(t, 1, x, 0, pz, 1.8)) {
			if (first < 0) first = t;
			// 回る腕は1周目だけを見る
			if (last < 0 || t - last <= 2) last = t;
		}
		if (first < 0) return true;
		double[] arc = arc();
		for (int start = first - 11; start <= first; start++) {
			boolean ok = true;
			for (int t = first - 2; t <= last + 2 && ok; t++) {
				int k = t - start;
				ok = !z.hits(t, 1, x, k > 0 && k < arc.length ? arc[k] : 0, pz, 1.8);
			}
			if (ok) return true;
		}
		return false;
	}

	private static double[] arc() {
		List<Double> out = new ArrayList<>(List.of(0.0));
		double y = 0, v = 0.42;
		while (true) {
			y += v;
			v = (v - 0.08) * 0.98;
			if (y <= 0) break;
			out.add(y);
		}
		return out.stream().mapToDouble(d -> d).toArray();
	}

	static void ground() {
		int n = 41;
		boolean[] open = new boolean[n * n];
		java.util.Arrays.fill(open, true);
		// 中心から東へ10の所に2マス角の柱
		for (int z = 19; z <= 21; z++) for (int x = 30; x <= 31; x++) open[z * n + x] = false;
		Ground g = new Ground(0.5, 0.5, 17, Ground.erode(open, n, 2));
		check(g.fits(0.5, 0.5) && !g.fits(10.5, 0.5) && !g.fits(8.6, 0.5) && !g.fits(0.5, 18), "床");
		double run = g.run(0.5, 0.5, -90, 34);
		check(run > 5 && run < 9, "柱の手前で止まる " + run);
		// 柱へ向かって歩き続けても、回り込んで先へ進み、間から出ない
		double x = 0.5, z = 0.7;
		for (int i = 0; i < 400; i++) {
			double dx = 15 - x, dz = 0.5 - z, d = Math.hypot(dx, dz);
			if (d < 0.4) break;
			double[] to = g.step(x, z, dx / d * 0.2, dz / d * 0.2);
			check(g.fits(to[0], to[1]), "間の外");
			x = to[0];
			z = to[1];
		}
		check(x > 12, "柱に引っかかった " + x + "," + z);
		double[] far = g.nearest(40, 0);
		check(g.fits(far[0], far[1]) && far[0] > 12, "一番近い床");
	}

	static void all() {
		rules();
		telegraphs();
		dodges();
		ground();
	}
}
