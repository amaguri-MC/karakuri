package amaguri.karakuri.loot;

import amaguri.karakuri.move.MoveInit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 地面に弾んで散る光る玉。保存しない。 */
public final class LootOrb extends Entity {
	public static final int LIFE = 600;
	public static final int MAX = 120;
	private static final int DELAY = 12;
	private static final double MAGNET = 2.5;
	private static final double PICKUP = 0.7;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(LootOrb.class, EntityDataSerializers.INT);
	/** 受け取れる人の entity id（-1 は誰でも）。他の人の画面には出さない。 */
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(LootOrb.class, EntityDataSerializers.INT);
	private static final Deque<LootOrb> LIVE = new ArrayDeque<>();

	private final InterpolationHandler interpolation = new InterpolationHandler(this);
	private UUID owner;
	private int amount;
	private int age;

	public LootOrb(EntityType<? extends LootOrb> type, Level level) {
		super(type, level);
	}

	static void spawn(ServerLevel level, Vec3 pos, LootKind kind, int amount, UUID owner, Vec3 velocity) {
		LootOrb orb = new LootOrb(LootInit.ORB, level);
		orb.entityData.set(KIND, kind.ordinal());
		orb.amount = amount;
		orb.owner = owner;
		if (owner != null) {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
			if (p != null) orb.entityData.set(OWNER, p.getId());
		}
		orb.setPos(pos.x, pos.y, pos.z);
		orb.setDeltaMovement(velocity);
		if (!level.addFreshEntity(orb)) return;
		LIVE.addLast(orb);
		while (LIVE.size() > MAX) evict();
	}

	/** 上限を超えたら、古い体力・力の玉から消す。 */
	private static void evict() {
		for (Iterator<LootOrb> i = LIVE.iterator(); i.hasNext();) {
			LootOrb o = i.next();
			if (!o.kind().shared()) {
				i.remove();
				o.discard();
				return;
			}
		}
		LIVE.pollFirst().discard();
	}

	/** 誰もいなくなった次元の玉を消す。 */
	static void cleanup() {
		LIVE.removeIf(o -> {
			if (!o.isRemoved() && o.level() instanceof ServerLevel l && l.players().isEmpty()) o.discard();
			return o.isRemoved();
		});
	}

	static void clearAll() {
		for (LootOrb o : LIVE) o.discard();
		LIVE.clear();
	}

	public LootKind kind() {
		return LootKind.byIndex(entityData.get(KIND));
	}

	public int ownerId() {
		return entityData.get(OWNER);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
		builder.define(OWNER, -1);
	}

	@Override
	public InterpolationHandler getInterpolation() {
		return interpolation;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel server)) {
			if (interpolation.hasActiveInterpolation()) interpolation.interpolate();
			else fall();
			return;
		}
		if (++age >= LIFE) {
			discard();
			return;
		}
		ServerPlayer target = age >= DELAY ? nearest(server) : null;
		if (owner != null) {
			ServerPlayer p = server.getServer().getPlayerList().getPlayer(owner);
			if (p != null && p.getId() != ownerId()) entityData.set(OWNER, p.getId());
		}
		if (target == null) {
			fall();
			return;
		}
		Vec3 to = target.position().add(0, 0.7, 0).subtract(position());
		if (to.length() <= PICKUP) {
			collect(server, target);
			return;
		}
		setDeltaMovement(to.normalize().scale(Math.min(to.length(), 0.35)));
		move(MoverType.SELF, getDeltaMovement());
	}

	private void fall() {
		Vec3 v = getDeltaMovement().add(0, -0.04, 0);
		setDeltaMovement(v);
		move(MoverType.SELF, v);
		double x = horizontalCollision ? -v.x * 0.5 : v.x * 0.96;
		double z = horizontalCollision ? -v.z * 0.5 : v.z * 0.96;
		double y = v.y;
		if (verticalCollision) {
			// 弾む。小さくなったら止まって転がりも弱まる
			y = v.y < -0.12 ? -v.y * 0.55 : 0;
			x *= 0.7;
			z *= 0.7;
		}
		setDeltaMovement(x, y, z);
	}

	private boolean eligible(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && p.level() == level() && (owner == null || owner.equals(p.getUUID()))
			&& LootRules.wants(kind(), p.getHealth(), p.getMaxHealth(), MoveInit.energy(p), amaguri.karakuri.Loadout.energyMax(p));
	}

	/** 吸い寄せる相手。壁の向こうには引かれない。 */
	private ServerPlayer nearest(ServerLevel level) {
		ServerPlayer best = null;
		double bestSq = MAGNET * MAGNET;
		for (ServerPlayer p : level.players()) {
			Vec3 chest = p.position().add(0, 0.7, 0);
			double sq = chest.distanceToSqr(position());
			if (sq > bestSq || !eligible(p)) continue;
			if (level.clip(new ClipContext(position().add(0, 0.15, 0), chest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
				.getType() != HitResult.Type.MISS) continue;
			best = p;
			bestSq = sq;
		}
		return best;
	}

	private void collect(ServerLevel level, ServerPlayer p) {
		if (isRemoved()) return;
		LootKind kind = kind();
		// 体力とからくり力の玉は、歯車で効きが増す
		int amount = kind.heal() || kind.energy() ? (int) Math.round(this.amount * amaguri.karakuri.Loadout.stat(p, amaguri.karakuri.Stat.ORB_VALUE)) : this.amount;
		discard();
		if (kind.heal()) p.heal(amount);
		else if (kind.energy()) MoveInit.addEnergy(p, amount);
		else LootInit.hold(p, kind, amount);
		// 体を包む短い光
		DustParticleOptions dust = new DustParticleOptions(kind.color, 0.8f);
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * 2 * i / 12;
			level.sendParticles(dust, p.getX() + Math.cos(a) * 0.55, p.getY() + 0.2 + i * 0.13, p.getZ() + Math.sin(a) * 0.55, 1, 0, 0, 0, 0);
		}
		if (p.connection != null && ServerPlayNetworking.canSend(p, LootPickupPayload.TYPE)) {
			ServerPlayNetworking.send(p, new LootPickupPayload(kind.ordinal(), amount));
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
