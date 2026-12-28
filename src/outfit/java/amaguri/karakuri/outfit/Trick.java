package amaguri.karakuri.outfit;

import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.guard.Act;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Tactics;
import amaguri.karakuri.net.HitPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 墨師と奈落番の共通の道具。見た目の知らせと、当て方。サーバースレッド専用。 */
public final class Trick {
	private static final double FAR = 128;
	private static int last;

	private Trick() {}

	/** 見た目を始める。戻り値は、動かす時と終わらせる時の番号。 */
	public static int show(ServerLevel level, int kind, int actor, int ticks, Vec3 at, float yaw, double size, int data) {
		last = last + 1 & 0xFFFFFF;
		send(level, new TrickPayload(last, kind, actor, ticks, at.x, at.y, at.z, yaw, (float) size, data));
		return last;
	}

	static void move(ServerLevel level, int id, Vec3 at, float yaw, int data) {
		send(level, new TrickPayload(id, TrickPayload.MOVE, 0, 0, at.x, at.y, at.z, yaw, 0, data));
	}

	public static void end(ServerLevel level, int id, int data) {
		send(level, new TrickPayload(id, TrickPayload.END, 0, 0, 0, 0, 0, 0, 0, data));
	}

	private static void send(ServerLevel level, TrickPayload payload) {
		// 動きと終わりは、始まりを見た人に必ず届くよう距離で切らない
		boolean all = payload.kind() == TrickPayload.MOVE || payload.kind() == TrickPayload.END;
		for (ServerPlayer p : level.players()) {
			if (p.connection == null || !all && p.distanceToSqr(payload.x(), payload.y(), payload.z()) > FAR * FAR) continue;
			if (ServerPlayNetworking.canSend(p, TrickPayload.TYPE)) ServerPlayNetworking.send(p, payload);
		}
	}

	/** 手を出してよい相手か（眠っている親方・不意打ちの最中・倒れた人形は除く）。 */
	static boolean fair(GuardEntity g) {
		return g.isAlive() && !g.isRemoved() && !g.seized()
			&& !(g instanceof BossEntity b && (b.state() == BossEntity.SLEEP || b.state() == BossEntity.WAKE));
	}

	/** 本人の手柄として当てる。当てた数字も出す。 */
	static void hit(ServerLevel level, ServerPlayer p, GuardEntity g, float amount) {
		float before = g.getHealth();
		Targets.hurt(level, p, g, amount);
		report(p, g, before);
	}

	/** 与えた傷の数字を本人へ。 */
	private static void report(ServerPlayer p, GuardEntity g, float before) {
		float dealt = before - Math.max(0, g.getHealth());
		if (dealt > 0) Marks.struck(p, g);
		if (dealt <= 0 || p.connection == null || !ServerPlayNetworking.canSend(p, HitPayload.TYPE)) return;
		Vec3 at = Targets.center(g);
		ServerPlayNetworking.send(p, new HitPayload(g.getId(), dealt, g.isAlive() ? 0 : 2, at.x, at.y, at.z));
	}

	/** 誰の仕業か悟らせずに当てる。倒れる一撃だけは本人の手柄になる。残った人形は物音として怪しむ。 */
	static void sly(ServerLevel level, ServerPlayer p, GuardEntity g, float amount) {
		float real = OutfitInit.guardDamage(g, amount) * (g.act() == Act.STUN ? (float) Tactics.STUN_DAMAGE : 1);
		if (real >= g.getHealth()) {
			hit(level, p, g, amount);
			return;
		}
		float before = g.getHealth();
		Targets.hurt(level, null, g, amount);
		report(p, g, before);
		if (g.isAlive()) g.hear(g.position());
	}

	static BlockHitResult clip(ServerLevel level, Vec3 from, Vec3 to, Entity who) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
	}

	/** 真下の床の高さ。depth までに無ければ null。 */
	static Vec3 floor(ServerLevel level, Vec3 at, double depth, Entity who) {
		BlockHitResult hit = clip(level, at.add(0, 0.3, 0), at.add(0, -depth, 0), who);
		return hit.getType() == HitResult.Type.MISS ? null : new Vec3(at.x, hit.getLocation().y, at.z);
	}

	static float yaw(Vec3 d) {
		return Tactics.yawTo(d.x, d.z);
	}
}
