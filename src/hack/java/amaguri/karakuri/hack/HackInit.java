package amaguri.karakuri.hack;

import amaguri.karakuri.Anim;
import amaguri.karakuri.net.HackMovePayload;
import amaguri.karakuri.net.HackOpenPayload;
import amaguri.karakuri.net.HackStatePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 担当: hack。からくり錠の進行。盤はサーバーが持ち、解けたかはサーバーが決める。 */
public final class HackInit {
	public interface Result {
		/** 成功・失敗・中断のどれでも1回だけ呼ぶ。中断と時間切れは success=false。 */
		void done(ServerPlayer p, boolean success);
	}

	private static final int SUCCESS = 1;
	private static final int FAIL = 2;
	private static final int ABORT = 3;
	/** 通信の遅れを見込んだ猶予（tick）。 */
	private static final int GRACE = 10;
	/** まとめて受け取れる手の数。1tickに1手ぶん回復する。 */
	private static final int BURST = 20;
	private static final int MAX_MOVES = 300;
	private static final double LEASH = 5.0;

	private static final class Session {
		int id;
		ServerPlayer player;
		HackBoard board;
		Result result;
		ResourceKey<Level> dimension;
		Vec3 at;
		int deadline;
		int lastMoveTick;
		int tokens = BURST;
		int moves;
		float health;
		boolean hurt;
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static int nextId = 1;

	private HackInit() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(HackMovePayload.TYPE, (payload, context) -> onMove(context.player(), payload));
		ServerTickEvents.END_SERVER_TICK.register(HackInit::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			// 後始末は tick でまとめて行う（ダメージ処理の途中で呼び出し先を動かさない）
			if (taken > 0 && entity instanceof ServerPlayer p) {
				Session s = SESSIONS.get(p.getUUID());
				if (s != null) s.hurt = true;
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.getPlayer();
			server.execute(() -> {
				Session s = SESSIONS.get(p.getUUID());
				// 切断はしくじりではないので、結果は知らせずに片付けるだけ
				if (s != null && s.player == p) SESSIONS.remove(p.getUUID(), s);
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SESSIONS.clear());
	}

	public static boolean busy(ServerPlayer p) {
		return SESSIONS.containsKey(p.getUUID());
	}

	/** 錠を開き始める。すでに別の錠に向かっている・倒れている・観戦中のときは何もしない。 */
	public static void start(ServerPlayer p, int level, String title, Result cb) {
		if (busy(p) || !p.isAlive() || p.isSpectator()) return;
		Session s = new Session();
		s.id = nextId++;
		s.player = p;
		long seed = p.getRandom().nextLong();
		int l = HackBoard.clampLevel(level);
		s.board = HackBoard.create(seed, l);
		s.result = cb;
		s.dimension = p.level().dimension();
		s.at = p.position();
		int now = p.level().getServer().getTickCount();
		int limit = HackBoard.limitTicks(l);
		s.deadline = now + limit + GRACE;
		s.lastMoveTick = now;
		s.health = p.getHealth() + p.getAbsorptionAmount();
		SESSIONS.put(p.getUUID(), s);
		ServerPlayNetworking.send(p, new HackOpenPayload(s.id, seed, l, limit, title));
		Anim.play(p, Anim.HACK, limit, 0);
	}

	private static void onMove(ServerPlayer p, HackMovePayload m) {
		Session s = SESSIONS.get(p.getUUID());
		if (s == null || s.id != m.session() || s.player != p) return;
		if (m.move() == -1) {
			finish(s, ABORT);
			return;
		}
		int now = p.level().getServer().getTickCount();
		if (now > s.deadline) return;
		s.tokens = Math.min(BURST, s.tokens + (now - s.lastMoveTick));
		s.lastMoveTick = now;
		// 連打が多すぎると画面と盤がずれるので、打ち切る
		if (s.tokens <= 0) {
			finish(s, ABORT);
			return;
		}
		s.tokens--;
		if (++s.moves > MAX_MOVES) {
			finish(s, FAIL);
			return;
		}
		if (s.board.apply(m.move()) && s.board.solved()) finish(s, SUCCESS);
	}

	private static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) return;
		int now = server.getTickCount();
		for (Session s : new ArrayList<>(SESSIONS.values())) {
			// 呼び出し先が先に片付けたものは飛ばす
			if (SESSIONS.get(s.player.getUUID()) != s) continue;
			ServerPlayer p = s.player;
			float health = p.getHealth() + p.getAbsorptionAmount();
			boolean lost = health < s.health - 0.01f;
			s.health = health;
			// 傷を受けても続けられる（倒れたら終わり）
			if (lost || !p.isAlive() || p.isRemoved() || p.isSpectator()
				|| !p.level().dimension().equals(s.dimension) || p.position().distanceToSqr(s.at) > LEASH * LEASH) {
				finish(s, ABORT);
			} else if (now > s.deadline) {
				finish(s, FAIL);
			}
		}
	}

	private static void finish(Session s, int state) {
		if (!SESSIONS.remove(s.player.getUUID(), s)) return;
		ServerPlayer p = s.player;
		if (!p.hasDisconnected()) {
			ServerPlayNetworking.send(p, new HackStatePayload(s.id, state));
			Anim.play(p, Anim.NONE, 0, 0);
		}
		s.result.done(p, state == SUCCESS);
	}
}
