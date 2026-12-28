package amaguri.karakuri.outfit;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * 全傀儡・全武器で共通の「当たりの印」。付ける側は put を1行呼ぶだけで、頭の上の紋・重ねた数・残り時間の輪・
 * 本人の照準のそばの文と音まで出る。効果そのものは持たない（見せるだけ）。サーバースレッド専用。
 */
public final class Marks {
	/** 場の効果などで付け直しが続く時、残り時間を送り直す間隔。 */
	private static final int RESEND = 10;
	/** これより短い印は、見えるようにこの長さまで出す。 */
	private static final int LEAST = 14;

	private static final class Entry {
		int stacks;
		long until, sent;
	}

	private static final Map<Entity, EnumMap<Mark, Entry>> ALL = new WeakHashMap<>();
	private static String reason;
	/** この tick に技が傷を与えた相手の数え上げと、最後に知らせた時刻。 */
	private static final Map<UUID, Set<Entity>> STRUCK = new HashMap<>();
	private static final Map<UUID, Long> TOLD = new HashMap<>();
	/** 傷だけの知らせを出す間隔。続けて噛む犬などで、うるさくならないように。 */
	private static final int STRUCK_REST = 20;

	private Marks() {}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(MarkPayload.TYPE, MarkPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(NoticePayload.TYPE, NoticePayload.CODEC);
	}

	/**
	 * 印を付ける・延ばす。stacks は今の重なり（1から）、ticks は残り。
	 * by は狙って当てた人（照準のそばに「命中」が出る）。床や場に居続けて付くなら null（静かに紋だけ）。
	 */
	public static void put(Entity target, Mark mark, int stacks, int ticks, ServerPlayer by) {
		if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || ticks <= 0) return;
		long now = level.getGameTime();
		EnumMap<Mark, Entry> of = ALL.computeIfAbsent(target, k -> new EnumMap<>(Mark.class));
		Entry e = of.get(mark);
		boolean fresh = e == null || e.until <= now;
		if (e == null) of.put(mark, e = new Entry());
		int length = Math.max(LEAST, ticks);
		// 場に居続ける間の細かい付け直しは、間引いて送る
		if (by == null && !fresh && e.stacks == stacks && now - e.sent < RESEND) {
			e.until = Math.max(e.until, now + length);
			return;
		}
		e.stacks = Math.max(1, Math.min(mark.max, stacks));
		e.until = now + length;
		e.sent = now;
		if (by != null) TOLD.put(by.getUUID(), now);
		tell(level, new MarkPayload(target.getId(), mark.ordinal(), e.stacks, length, by == null ? -1 : by.getId()));
	}

	/** 早く終わった時に消す。時間どおりに終わる時は呼ばなくてよい。 */
	public static void clear(Entity target, Mark mark) {
		EnumMap<Mark, Entry> of = ALL.get(target);
		Entry e = of == null ? null : of.remove(mark);
		if (e == null || !(target.level() instanceof ServerLevel level)) return;
		if (e.until > level.getGameTime() + 2) tell(level, new MarkPayload(target.getId(), mark.ordinal(), 0, 0, -1));
	}

	/** 傷を与える技など、印の無い手応えを本人に知らせる（「命中 3体」）。 */
	public static void good(ServerPlayer p, String text) {
		notice(p, new NoticePayload(true, text));
	}

	/** 技が傷を与えた。同じ tick の分をまとめて「命中 3体」と知らせる（印や専用の文が出た時は、そちらに任せる）。 */
	static void struck(ServerPlayer p, Entity target) {
		if (p != null) STRUCK.computeIfAbsent(p.getUUID(), k -> new HashSet<>()).add(target);
	}

	/** 毎 tick の終わりに呼ぶ。 */
	static void flush(MinecraftServer server) {
		if (STRUCK.isEmpty()) return;
		for (Map.Entry<UUID, Set<Entity>> e : STRUCK.entrySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) continue;
			Long last = TOLD.get(e.getKey());
			if (last != null && Math.abs(p.level().getGameTime() - last) < STRUCK_REST) continue;
			int n = e.getValue().size();
			good(p, n > 1 ? "命中 " + n + "体" : "命中");
		}
		STRUCK.clear();
	}

	/** 外した・届かなかった。技が出た後でも使える。 */
	public static void miss(ServerPlayer p, String text) {
		notice(p, new NoticePayload(false, text));
	}

	/** 道具の不発の理由を残して false を返す。「return Marks.no("届かない");」と書く。空文字なら何も出さない。 */
	public static boolean no(String why) {
		reason = why;
		return false;
	}

	/** 道具を使う前に呼ぶ（前の理由を忘れる）。 */
	public static void begin() {
		reason = null;
	}

	/** 道具が不発だった。残した理由を本人へ。 */
	public static void failed(ServerPlayer p) {
		String why = reason == null ? "ここでは使えない" : reason;
		reason = null;
		if (!why.isEmpty()) miss(p, why);
	}

	private static void notice(ServerPlayer p, NoticePayload payload) {
		TOLD.put(p.getUUID(), p.level().getGameTime());
		if (p.connection != null && ServerPlayNetworking.canSend(p, NoticePayload.TYPE)) ServerPlayNetworking.send(p, payload);
	}

	private static void tell(ServerLevel level, CustomPacketPayload payload) {
		for (ServerPlayer q : level.players()) {
			if (q.connection != null && ServerPlayNetworking.canSend(q, MarkPayload.TYPE)) ServerPlayNetworking.send(q, payload);
		}
	}

	/** 倒れた・消えた相手を忘れる。 */
	static void prune() {
		for (Iterator<Entity> i = ALL.keySet().iterator(); i.hasNext();) {
			Entity e = i.next();
			if (e.isRemoved() || !e.isAlive()) i.remove();
		}
	}

	static void forgetAll() {
		ALL.clear();
		STRUCK.clear();
		TOLD.clear();
	}
}
