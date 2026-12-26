package amaguri.karakuri.fx;

import amaguri.karakuri.net.HitPayload;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.phys.Vec3;

/** 当たりの知らせ。照準の当たり印とダメージ数字の元。 */
public final class HitFeed {
	/** 当たり印を出す時間（ミリ秒）。 */
	public static final int MARK_MILLIS = 220;
	static final int NUMBER_MILLIS = 800;
	static final int MAX_NUMBERS = 40;

	record Number(Vec3 at, String text, int color, boolean crit, boolean head, long born, float drift) {}

	static final Deque<Number> NUMBERS = new ArrayDeque<>();
	private static long markAt;
	private static int markColor;
	private static boolean markBig;

	private HitFeed() {}

	static boolean crit(HitPayload p) {
		return (p.kind() & 4) != 0;
	}

	static boolean head(HitPayload p) {
		return (p.kind() & 8) != 0;
	}

	static void add(HitPayload p) {
		int base = p.kind() & 3;
		int color = base == 3 ? 0xFF9A9A9A : base == 2 ? 0xFFFF5040 : crit(p) ? 0xFFFFC830 : head(p) ? 0xFFFF9A40 : 0xFFF8F1DE;
		long time = System.currentTimeMillis();
		markAt = time;
		markColor = color;
		markBig = base == 2 || crit(p);
		String text = base == 3 ? "無効" : String.valueOf(Math.max(1, Math.round(p.damage())));
		if (NUMBERS.size() >= MAX_NUMBERS) NUMBERS.removeFirst();
		NUMBERS.addLast(new Number(new Vec3(p.x(), p.y(), p.z()), text, color, crit(p), head(p), time,
			ThreadLocalRandom.current().nextFloat() * 2 - 1));
	}

	/** 当たり印の経過（ミリ秒）。出ていなければ -1。 */
	public static int markAge() {
		long age = System.currentTimeMillis() - markAt;
		return age < MARK_MILLIS ? (int) age : -1;
	}

	public static int markColor() {
		return markColor;
	}

	public static boolean markBig() {
		return markBig;
	}

	/** 数字の倍率: 出た直後に大きく飛び出して縮む。 */
	static float scale(long age, boolean crit) {
		float base = crit ? 1.7f : 1f;
		float pop = age < 60 ? 0.6f + age / 60f * 1.2f : age < 180 ? 1.8f - (age - 60) / 120f * 0.8f : 1f;
		float fade = age > 600 ? Math.max(0.3f, 1 - (age - 600) / 280f) : 1f;
		return base * pop * fade;
	}

	static void clear() {
		NUMBERS.clear();
		markAt = 0;
	}
}
