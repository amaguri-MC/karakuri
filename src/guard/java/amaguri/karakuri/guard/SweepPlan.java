package amaguri.karakuri.guard;

import amaguri.karakuri.GuardKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** 大掃除の段階・部隊・出す場所の計算（純粋関数）。 */
public final class SweepPlan {
	public static final int STAGES = 5;
	/** 段階の間の息つぎ。 */
	public static final int BREATHER = 8 * 20;
	public static final double NEAR = 18;
	public static final double FAR = 45;
	/** 残りがこの数以下なら印を出す。 */
	public static final int LAST = 5;

	/** 段階ごとの割合（GuardKind の順）。 */
	private static final double[][] MIX = {
		{40, 60, 0, 0, 0, 0, 0},
		{28, 40, 0, 32, 0, 0, 0},
		{16, 26, 24, 10, 0, 24, 0},
		{12, 26, 10, 10, 24, 8, 10},
		{16, 26, 14, 14, 12, 10, 8},
	};

	private SweepPlan() {}

	private static int players(int n) {
		return Math.max(1, Math.min(4, n));
	}

	/** 合計 60・80・100・120。 */
	public static int total(int players) {
		return 40 + 20 * players(players);
	}

	/** 同時に場にいる数の上限。 */
	public static int cap(int players) {
		return new int[] {14, 18, 21, 24}[players(players) - 1];
	}

	/** その段階の数。最後の段階は班長を含む。 */
	public static int stageSize(int stage, int players) {
		return total(players) / STAGES;
	}

	/** 次の段階へ進む残り数。最後の段階は全部倒すまで。 */
	public static int carry(int players) {
		return 1 + players(players);
	}

	/** 種類ごとの数。割合の端数は大きい方から配るので、合計は必ず size。 */
	public static int[] kinds(int stage, int size) {
		double[] mix = MIX[Math.max(0, Math.min(STAGES - 1, stage))];
		int[] out = new int[mix.length];
		double sum = 0;
		for (double m : mix) sum += m;
		int left = size;
		double[] rest = new double[mix.length];
		for (int i = 0; i < mix.length; i++) {
			double want = mix[i] / sum * size;
			out[i] = (int) want;
			rest[i] = mix[i] == 0 ? -1 : want - out[i];
			left -= out[i];
		}
		while (left-- > 0) {
			int best = 0;
			for (int i = 1; i < rest.length; i++) if (rest[i] > rest[best]) best = i;
			out[best]++;
			rest[best] -= 1;
		}
		return out;
	}

	/** 1段階ぶんの部隊。ほうきは群れ（4〜6）で、他は種類を混ぜた3〜5体で組む。 */
	public static List<List<GuardKind>> squads(int stage, int size, Random random) {
		int[] count = kinds(stage, size);
		List<List<GuardKind>> out = new ArrayList<>();
		int brooms = count[GuardKind.SWEEPER.ordinal()];
		while (brooms >= 4) {
			int n = brooms <= 6 ? brooms : brooms < 8 ? 4 : 4 + random.nextInt(Math.min(3, brooms - 7));
			List<GuardKind> flock = new ArrayList<>();
			for (int i = 0; i < n; i++) flock.add(GuardKind.SWEEPER);
			out.add(flock);
			brooms -= n;
		}
		List<GuardKind> rest = new ArrayList<>();
		// 同じ種類が固まらないように1体ずつ順に取る
		GuardKind[] order = {GuardKind.SHIELD, GuardKind.ARCHER, GuardKind.SENTRY, GuardKind.RAMMER, GuardKind.CRAWLER, GuardKind.SWEEPER};
		count[GuardKind.SWEEPER.ordinal()] = brooms;
		for (boolean any = true; any;) {
			any = false;
			for (GuardKind k : order) if (count[k.ordinal()] > 0) {
				count[k.ordinal()]--;
				rest.add(k);
				any = true;
			}
		}
		int drums = count[GuardKind.DRUMMER.ordinal()];
		int groups = Math.max(Math.max(1, drums), (int) Math.ceil((rest.size() + drums) / 5.0));
		List<List<GuardKind>> mixed = new ArrayList<>();
		for (int i = 0; i < groups; i++) mixed.add(new ArrayList<>());
		for (int i = 0; i < drums; i++) mixed.get(i).add(GuardKind.DRUMMER);
		for (GuardKind k : rest) {
			List<GuardKind> small = mixed.get(0);
			for (List<GuardKind> m : mixed) if (m.size() < small.size()) small = m;
			small.add(k);
		}
		mixed.removeIf(List::isEmpty);
		out.addAll(mixed);
		java.util.Collections.shuffle(out, random);
		return out;
	}

	/** 出す場所の良さ。負なら使えない。dist は一番近い密偵まで、toGoal は目標まで、dy は高さの差。 */
	public static double score(double dist, double dy, double toGoal, boolean seen, boolean relaxed) {
		double far = relaxed ? FAR * 1.6 : FAR;
		if (seen || dist < NEAR || dist > far) return -1;
		// 近い階・目標の側・30ブロック前後が良い
		return 100 - Math.abs(dist - 28) * 0.8 - Math.min(40, Math.abs(dy) * 3) - Math.min(40, toGoal * 0.35);
	}

	/** 段階の最後の部隊を、密偵が目標へ近づくまで伏せておくか。来なければ limit で出る。 */
	public static boolean holds(int waiting, double toGoal, int ticks, int limit) {
		return waiting == 1 && toGoal > FAR && ticks < limit;
	}

	/** 画面に入る向きか（左右80度）。見える所には出さない。 */
	public static boolean inFront(double yaw, double dx, double dz) {
		return GuardLogic.angleFromForward(yaw, dx, dz) <= 80;
	}

	/** 段階ごとの目標。始まりから遠い方へ順に、前の目標から離れた所を選ぶ。 */
	public static List<Vec3> goals(List<Vec3> posts, Vec3 start, Random random) {
		List<Vec3> out = new ArrayList<>();
		if (posts.isEmpty()) {
			for (int i = 0; i < STAGES; i++) out.add(start);
			return out;
		}
		List<Vec3> sorted = new ArrayList<>(posts);
		sorted.sort(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(start)));
		Vec3 last = start;
		for (int s = 0; s < STAGES; s++) {
			int from = sorted.size() * (s + 1) / (STAGES + 2), to = Math.max(from + 1, sorted.size() * (s + 2) / (STAGES + 1));
			Vec3 best = null;
			double bestScore = -1;
			for (int i = 0; i < 8; i++) {
				Vec3 p = sorted.get(Math.min(sorted.size() - 1, from + random.nextInt(to - from)));
				double score = Math.min(70, p.distanceTo(last)) + random.nextDouble() * 8;
				if (score > bestScore) {
					best = p;
					bestScore = score;
				}
			}
			out.add(best);
			last = best;
		}
		return out;
	}

	public static String title(int stage) {
		return switch (stage) {
			case 0 -> "ほうきの群れだ！";
			case 1 -> "弓曳きが混じる！ 光の線から逃げろ";
			case 2 -> "鍋ぶたは背後から！ 天井の蜘蛛足に注意";
			case 3 -> "独楽の突進を壁へ誘え！ 太鼓を先に止めろ";
			default -> "総力戦！ 班長が来る";
		};
	}
}
