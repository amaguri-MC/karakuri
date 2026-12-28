package amaguri.karakuri.outfit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 「直前の window tick のうち、合わせて most tick まで」の限り。
 * 歯車で時間を延ばし、消費を下げても、人形の足止めや隠れ身が永久に続かないようにする。歯車なしで使える量は超えない大きさ。
 */
public final class Budget {
	private static final class Span {
		final long from;
		long to;

		Span(long from, long to) {
			this.from = from;
			this.to = to;
		}
	}

	private final int window, most;
	private final Map<UUID, List<Span>> spans = new HashMap<>();

	public Budget(int window, int most) {
		this.window = window;
		this.most = most;
	}

	/** これから使える長さ。 */
	public int room(UUID id, long now) {
		long used = 0;
		List<Span> all = spans.get(id);
		if (all != null) for (Span s : all) used += Math.max(0, s.to - Math.max(s.from, now - window));
		return (int) Math.max(0, most - used);
	}

	/** 今から ticks だけ使う。認めた長さを返す（重なる分は二重に数えない）。 */
	public int grant(UUID id, long now, int ticks) {
		prune(now);
		List<Span> all = spans.computeIfAbsent(id, k -> new ArrayList<>());
		long last = now;
		for (Span s : all) last = Math.max(last, s.to);
		if (now + ticks <= last) return ticks;
		long end = Math.min(now + ticks, last + room(id, now));
		if (end > last) all.add(new Span(last, end));
		return (int) Math.max(0, end - now);
	}

	/** 途中でやめた。残りは使わなかったことにする。 */
	public void cut(UUID id, long now) {
		List<Span> all = spans.get(id);
		if (all != null) for (Span s : all) s.to = Math.min(s.to, Math.max(s.from, now));
	}

	private void prune(long now) {
		for (Iterator<List<Span>> i = spans.values().iterator(); i.hasNext();) {
			List<Span> all = i.next();
			// 世界を替えて時刻が戻った分も捨てる
			all.removeIf(s -> s.to <= now - window || s.from > now + window);
			if (all.isEmpty()) i.remove();
		}
	}

	public void clear() {
		spans.clear();
	}
}
