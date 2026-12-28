package amaguri.karakuri.outfit;

import amaguri.karakuri.Aim;
import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.net.HitPayload;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 見た目つきの効果（飴細工師・凧師・獅子舞）。終わり方によらず、出した見た目を片付ける。 */
abstract class Craft extends Effect {
	private static int nextId;
	final ServerLevel world;
	private final List<Integer> shown = new ArrayList<>();

	Craft(ServerPlayer p, int duration) {
		super(p, duration);
		world = p.level();
	}

	/** init から1度だけ。 */
	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(CraftPayload.TYPE, CraftPayload.CODEC);
		CandyBridgeBlock.init();
		Lion.init();
	}

	// ===== 見た目 =====

	/** この効果が続く間だけの見た目。 */
	int show(int kind, Entity owner, Entity target, int ticks, double size, Vec3... points) {
		int id = send(world, kind, owner, target, ticks, size, points);
		shown.add(id);
		return id;
	}

	/** 見せっぱなし（画面側が ticks で自分で消す）。 */
	static int send(ServerLevel level, int kind, Entity owner, Entity target, int ticks, double size, Vec3... points) {
		int id = ++nextId;
		tell(level, new CraftPayload(id, kind, owner == null ? -1 : owner.getId(), target == null ? -1 : target.getId(), ticks, (float) size, List.of(points)));
		return id;
	}

	/** 出した見た目を1つだけ先に終える。 */
	void hide(int id) {
		if (shown.remove((Integer) id)) tell(world, new CraftPayload(id, CraftPayload.STOP, -1, -1, 0, 0, List.of()));
	}

	/** 動いている見た目の位置を知らせる。 */
	void moved(int id, Vec3 at) {
		tell(world, new CraftPayload(id, CraftPayload.MOVE, -1, -1, 0, 0, List.of(at)));
	}

	/** 見た目に手応えを出す（屏風が受けた時）。 */
	void knocked(int id, Vec3 at) {
		tell(world, new CraftPayload(id, CraftPayload.KNOCK, -1, -1, 0, 0, List.of(at)));
	}

	private static void tell(ServerLevel level, CraftPayload payload) {
		for (ServerPlayer q : level.players()) {
			if (q.connection != null && ServerPlayNetworking.canSend(q, CraftPayload.TYPE)) ServerPlayNetworking.send(q, payload);
		}
	}

	@Override
	void end() {
		for (int id : shown) tell(world, new CraftPayload(id, CraftPayload.STOP, -1, -1, 0, 0, List.of()));
		shown.clear();
	}

	// ===== 狙い =====

	/** 照準の先の床。range より遠ければ、その手前の床。床が無ければ null。 */
	static Vec3 floorAhead(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition(), dir = Aim.dir(p);
		BlockHitResult hit = clip(p, eye, eye.add(dir.scale(range)));
		if (hit.getType() != HitResult.Type.MISS && hit.getDirection() == Direction.UP) return hit.getLocation();
		Vec3 at = hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(dir.scale(0.35));
		return floorBelow(p, at, 10);
	}

	static Vec3 floorBelow(Entity p, Vec3 at, double depth) {
		BlockHitResult hit = clip(p, at.add(0, 0.1, 0), at.add(0, -depth, 0));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	static BlockHitResult clip(Entity p, Vec3 from, Vec3 to) {
		return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
	}

	/** 頭上の空き（limit まで）。 */
	static double headroom(Entity p, Vec3 from, double limit) {
		return clip(p, from, from.add(0, limit, 0)).getLocation().y - from.y;
	}

	static double[] arr(Vec3 v) {
		return new double[] {v.x, v.y, v.z};
	}

	static Vec3 vec(double[] v) {
		return new Vec3(v[0], v[1], v[2]);
	}

	// ===== 傷 =====

	/** 飛び道具のように当てる。盾の正面では防がれ、背後の一撃にもならない。quiet なら気づかれない。 */
	static void strike(ServerLevel level, ServerPlayer p, GuardEntity g, float amount, boolean quiet) {
		if (!fair(g)) return;
		DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ARROW), null, p);
		hit(level, p, g, source, amount, quiet);
	}

	/** 爆ぜる力で当てる。盾を崩す。 */
	static void blast(ServerLevel level, ServerPlayer p, GuardEntity g, float amount) {
		if (!fair(g)) return;
		hit(level, p, g, level.damageSources().explosion(null, p), amount, false);
	}

	/** 手を出してよい相手か（不意打ちの最中と、起き切っていない親方は除く）。 */
	static boolean fair(GuardEntity g) {
		return g.isAlive() && !g.isRemoved() && !g.seized()
			&& !(g instanceof BossEntity b && (b.state() == BossEntity.SLEEP || b.state() == BossEntity.WAKE));
	}

	private static void hit(ServerLevel level, ServerPlayer p, GuardEntity g, DamageSource source, float amount, boolean quiet) {
		float before = g.getHealth();
		Vec3 motion = g.getDeltaMovement();
		g.invulnerableTime = 0;
		if (quiet) g.hurtQuietly(level, source, amount);
		else g.hurtServer(level, source, amount);
		g.setDeltaMovement(motion);
		if (g.getHealth() < before) Marks.struck(p, g);
		if (p.connection == null || !ServerPlayNetworking.canSend(p, HitPayload.TYPE)) return;
		float dealt = before - Math.max(0, g.getHealth());
		Vec3 at = Targets.center(g);
		ServerPlayNetworking.send(p, new HitPayload(g.getId(), Math.max(0, dealt), !g.isAlive() ? 2 : dealt <= 0 ? 3 : 0, at.x, at.y, at.z));
	}

	// ===== 動けなくする =====

	/** 30秒のうち人形を止めておける長さ（親方は12秒）と、60秒のうち隠れていられる長さ。歯車なしでは届かない。 */
	private static final Budget GRIP = new Budget(600, 480), GRIP_BOSS = new Budget(600, 240);
	static final Budget STEALTH = new Budget(1200, 900), DARK = new Budget(600, 480), SHAKE = new Budget(1200, 600);

	/** 止めてよい長さ。永久には止められない。 */
	static int grip(GuardEntity g, int ticks) {
		return (g.isBoss() ? GRIP_BOSS : GRIP).grant(g.getUUID(), g.level().getGameTime(), ticks);
	}

	static int gripRoom(GuardEntity g) {
		return (g.isBoss() ? GRIP_BOSS : GRIP).room(g.getUUID(), g.level().getGameTime());
	}

	static void forgetAll() {
		for (Budget b : new Budget[] {GRIP, GRIP_BOSS, STEALTH, DARK, SHAKE}) b.clear();
	}

	/** 人形1体の動きを止める（親方は鈍るだけ）。1体につき1つで、長く残る方が勝つ。 */
	static final class Hold extends Craft {
		private static final Map<GuardEntity, Hold> HELD = new IdentityHashMap<>();
		final GuardEntity guard;
		final int kind;

		private Hold(ServerPlayer p, GuardEntity g, int kind, int ticks) {
			super(p, ticks);
			guard = g;
			this.kind = kind;
			show(kind, p, g, ticks, 1);
		}

		static void on(ServerPlayer p, GuardEntity g, int kind, int ticks) {
			if (!fair(g)) return;
			ticks = CraftMath.holdTicks(ticks, g.isLeader(), g.isBoss());
			Hold old = HELD.get(g);
			if (old != null) {
				if (old.duration - old.age >= ticks) return;
			}
			ticks = grip(g, ticks);
			if (ticks < 5) return;
			if (old != null) Effects.remove(old);
			Hold h = new Hold(p, g, kind, ticks);
			HELD.put(g, h);
			Marks.put(g, h.mark(), 1, ticks, p);
			g.getNavigation().stop();
			Effects.add(h);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			return guard.isAlive() && !guard.isRemoved() && !guard.seized();
		}

		private Mark mark() {
			return kind == CraftPayload.COAT ? Mark.CANDY : kind == CraftPayload.COWER ? Mark.COWER : Mark.STAGGER;
		}

		@Override
		void end() {
			if (HELD.remove(guard, this)) Marks.clear(guard, mark());
			super.end();
		}
	}

	/** 飴・咆え・受け返し・けんか凧で動けないか。 */
	static boolean held(Entity guard) {
		return guard instanceof GuardEntity g && (Hold.HELD.containsKey(g) || Kite.TOWED.containsKey(g));
	}

	/** 目付け凧の印と、固まった飴の分だけ脆くなる。 */
	static float frailty(Entity guard) {
		if (!(guard instanceof GuardEntity g)) return 1;
		float k = 1;
		Hold h = Hold.HELD.get(g);
		if (h != null && h.kind == CraftPayload.COAT) k *= (float) (1 + SkillMath.coatRate(h.tune, g.isBoss()));
		if (h != null && h.kind == CraftPayload.COWER) k *= (float) SkillMath.frail(h.tune, 0.25, g.isBoss());
		k *= (float) (1 + Kite.marked(g));
		return k;
	}
}
