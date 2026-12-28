package amaguri.karakuri.guard;

import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.outfit.OutfitInit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 弓曳き人形の矢。まっすぐ飛び、避けられる。保存しない。 */
public class GuardBolt extends Entity {
	private static final int LIFE = 50;

	private int age;
	private float damage = Tactics.BOLT_DAMAGE;
	private GuardEntity shooter;
	private boolean slowed;

	public GuardBolt(EntityType<? extends GuardBolt> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	static void shoot(ServerLevel level, GuardEntity from, Vec3 at, Vec3 velocity, float damage) {
		GuardBolt b = new GuardBolt(Guards.BOLT, level);
		b.shooter = from;
		b.damage = damage;
		b.setPos(at.x, at.y, at.z);
		b.setDeltaMovement(velocity);
		b.setYRot(Tactics.yawTo(velocity.x, velocity.z));
		b.setXRot((float) -Math.toDegrees(Math.atan2(velocity.y, velocity.horizontalDistance())));
		level.addFreshEntity(b);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 from = position();
		Vec3 to = from.add(getDeltaMovement());
		if (level() instanceof ServerLevel level) {
			if (++age > LIFE) {
				discard();
				return;
			}
			boolean slow = MoveInit.inSlow(level, from);
			if (slow != slowed) {
				slowed = slow;
				setDeltaMovement(getDeltaMovement().scale(slow ? 0.3 : 1 / 0.3));
				needsSync = true;
				to = from.add(getDeltaMovement());
			}
			BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			boolean stuck = wall.getType() != HitResult.Type.MISS || OutfitInit.sightBlocked(level, from, to);
			if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
			ServerPlayer hit = null;
			double best = Double.MAX_VALUE;
			for (ServerPlayer p : level.players()) {
				if (!GuardEntity.eligible(p)) continue;
				var box = p.getBoundingBox().inflate(0.12);
				Vec3 at = box.contains(from) ? from : box.clip(from, to).orElse(null);
				if (at != null && at.distanceToSqr(from) < best) {
					best = at.distanceToSqr(from);
					hit = p;
				}
			}
			if (hit != null && shooter != null) {
				shooter.strike(level, hit, damage, from.subtract(getDeltaMovement()));
				playSound(SoundEvents.CROSSBOW_HIT, 1.0f, 1.1f);
				discard();
				return;
			}
			if (stuck) {
				playSound(SoundEvents.CROSSBOW_HIT, 0.7f, 1.4f);
				level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 6, 0.05, 0.05, 0.05, 0.1);
				discard();
				return;
			}
		}
		setPos(to.x, to.y, to.z);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {}
}
