package amaguri.karakuri.outfit;

import amaguri.karakuri.guard.GuardEntity;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 影絵師。 */
final class Shadow {
	private Shadow() {}

	static boolean use(ServerPlayer p, int skill) {
		return switch (skill) {
			case 0 -> step(p);
			case 1 -> reveal(p);
			case 2 -> bind(p);
			default -> veil(p);
		};
	}

	/** 立った姿勢で pos に立ってもブロックに埋まらないか。 */
	static boolean fits(ServerPlayer p, Vec3 pos) {
		return p.level().noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(pos).deflate(1.0e-6));
	}

	/** 影渡り。見えている床の上面だけに移る（壁抜けしない）。 */
	private static boolean step(ServerPlayer p) {
		if (p.isPassenger()) return false;
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(amaguri.karakuri.Aim.dir(p).scale(16)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (hit.getType() == HitResult.Type.MISS || hit.getDirection() != Direction.UP) return false;
		Vec3 point = hit.getLocation();
		BlockPos block = hit.getBlockPos();
		Vec3 to = fits(p, point) ? point : new Vec3(block.getX() + 0.5, point.y, block.getZ() + 0.5);
		if (!fits(p, to)) return false;
		Vec3 from = p.position();
		if (!p.teleportTo(level, to.x, to.y, to.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) return false;
		p.resetFallDistance();
		Effects.particles(level, ParticleTypes.SQUID_INK, from.add(0, 1, 0), 20, 0.3, 0.02);
		Effects.particles(level, ParticleTypes.SQUID_INK, to.add(0, 1, 0), 20, 0.3, 0.02);
		return true;
	}

	private static boolean reveal(ServerPlayer p) {
		List<GuardEntity> guards = Targets.around(p.level(), p.position(), 24);
		if (guards.isEmpty()) return false;
		for (GuardEntity g : guards) g.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, false, false));
		Effects.sound(p.level(), p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 0.8f);
		return true;
	}

	private static boolean bind(ServerPlayer p) {
		GuardEntity g = Targets.aimed(p, 24);
		if (g == null) return false;
		Effects.add(new Bind(p, g));
		g.getNavigation().stop();
		Effects.sound(p.level(), g.position(), SoundEvents.CHAIN_PLACE, 1f, 0.6f);
		return true;
	}

	/** 影ぬい。 */
	static final class Bind extends Effect {
		final GuardEntity guard;

		Bind(ServerPlayer p, GuardEntity guard) {
			super(p, OutfitMath.bindTicks(guard.isBoss()));
			this.guard = guard;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 5 == 0) Effects.ring(level, ParticleTypes.SQUID_INK, guard.position(), 0.7);
			return guard.isAlive();
		}
	}

	private static boolean veil(ServerPlayer p) {
		ServerLevel level = p.level();
		// 前のとばりを先に解かないと、掛け直した透明化まで消える
		Effects.drop(Veil.class, p.getUUID());
		Veil veil = new Veil(p);
		for (ServerPlayer q : level.players()) {
			if (!q.isAlive() || q.isSpectator() || !OutfitMath.within(p.position(), q.position(), 12)) continue;
			veil.hidden.add(q.getUUID());
			q.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, veil.duration, 0, false, false));
		}
		Effects.add(veil);
		Effects.particles(level, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1, 0), 80, 3, 0.01);
		Effects.sound(level, p.position(), SoundEvents.PHANTOM_AMBIENT, 0.6f, 0.6f);
		return true;
	}

	/** 夜のとばり。6秒間、人形から見えない。攻撃した人は解ける。 */
	static final class Veil extends Effect {
		final Set<UUID> hidden = new HashSet<>();
		private ServerLevel level;

		Veil(ServerPlayer p) {
			super(p, 120);
			level = p.level();
		}

		void show(UUID id) {
			if (!hidden.remove(id)) return;
			if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer q) q.removeEffect(MobEffects.INVISIBILITY);
		}

		@Override
		void end() {
			for (UUID id : List.copyOf(hidden)) show(id);
		}
	}
}
