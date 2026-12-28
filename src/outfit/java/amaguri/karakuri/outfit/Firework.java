package amaguri.karakuri.outfit;

import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 花火師。どれも壊すのは箱だけで、怪盗には当たらない。 */
final class Firework {
	private static final int[] COLORS = {0xE8473F, 0xF2B134, 0x4FB36B, 0x4A8FE0, 0xB56BD6};

	private Firework() {}

	static boolean use(ServerPlayer p, int skill) {
		return switch (skill) {
			case 0 -> {
				Effects.add(new Cracker(p));
				Effects.sound(p.level(), p.position(), SoundEvents.SNOWBALL_THROW, 1f, 0.7f);
				yield true;
			}
			case 1 -> mice(p);
			case 2 -> trail(p);
			default -> {
				if (Effects.has(BigShell.class, p.getUUID())) yield false;
				Effects.add(new BigShell(p));
				Effects.sound(p.level(), p.position(), SoundEvents.TNT_PRIMED, 1.5f, 0.6f);
				yield true;
			}
		};
	}

	private static void burst(ServerLevel level, Vec3 at, double size) {
		for (int color : COLORS) {
			Effects.particles(level, new DustParticleOptions(color, 1.6f), at, (int) (8 * size), size * 0.5, 0);
		}
		Effects.particles(level, ParticleTypes.FIREWORK, at, (int) (15 * size), 0.1, 0.08 * size);
	}

	/** かんしゃく玉。放物線で飛び、壁か人形に当たると爆ぜる。 */
	private static final class Cracker extends Effect {
		private Vec3 pos;
		private Vec3 vel;
		private final Display.ItemDisplay ball;

		Cracker(ServerPlayer p) {
			super(p, 40);
			pos = p.getEyePosition().add(0, -0.2, 0);
			vel = amaguri.karakuri.Aim.dir(p).scale(1.1);
			ball = Effects.prop(p.level(), pos, Items.FIRE_CHARGE);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			Vec3 next = pos.add(vel);
			BlockHitResult hit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.MISS) next = hit.getLocation().subtract(vel.normalize().scale(0.15));
			Vec3 step = next.subtract(pos);
			double len = step.length();
			boolean struck = false;
			if (len > 1.0e-4) {
				for (GuardEntity g : Targets.around(level, pos, len + 1.5)) {
					if (OutfitMath.aimDistance(pos, step.scale(1 / len), Targets.center(g), len, 0.5 + g.getBbWidth() / 2) >= 0) {
						next = Targets.center(g);
						struck = true;
						break;
					}
				}
			}
			pos = next;
			ball.setPos(pos.x, pos.y, pos.z);
			if (struck || hit.getType() != HitResult.Type.MISS || age >= duration) {
				explode(level, p);
				return false;
			}
			vel = vel.add(0, -0.05, 0);
			return true;
		}

		private void explode(ServerLevel level, ServerPlayer p) {
			burst(level, pos, 1.5);
			Effects.sound(level, pos, SoundEvents.FIREWORK_ROCKET_BLAST, 2f, 0.9f);
			for (GuardEntity g : Targets.around(level, pos, 3)) {
				if (Effects.visible(level, pos, Targets.center(g), p)) Targets.hurt(level, p, g, 12);
			}
			Crates.blast(level, pos, 3, p, 12);
			Targets.noise(level, pos, 16);
		}

		@Override
		void end() {
			Effects.discard(ball);
		}
	}

	private static boolean mice(ServerPlayer p) {
		ServerLevel level = p.level();
		if (Targets.around(level, p.position(), 24).isEmpty()) return false;
		Effects.replace(new Mice(p), Mice.class);
		Effects.sound(level, p.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5f, 1.6f);
		Targets.noise(level, p.position(), 12);
		return true;
	}

	/** ねずみ花火5つ。 */
	private static final class Mice extends Effect {
		private static final class Mouse {
			Vec3 pos;
			Vec3 dir;
			Display.ItemDisplay body;
		}

		private final List<Mouse> mice = new ArrayList<>();

		Mice(ServerPlayer p) {
			super(p, 160);
			for (int i = 0; i < 5; i++) {
				double a = Math.PI * 2 * i / 5;
				Mouse m = new Mouse();
				m.pos = p.position().add(0, 0.5, 0);
				m.dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				m.body = Effects.prop(p.level(), m.pos, Items.FIREWORK_STAR);
				mice.add(m);
			}
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			mice.removeIf(m -> {
				GuardEntity target = null;
				double best = Double.MAX_VALUE;
				for (GuardEntity g : Targets.around(level, m.pos, 24)) {
					double d = Targets.center(g).distanceToSqr(m.pos);
					if (d < best && Effects.visible(level, m.pos, Targets.center(g), p)) {
						target = g;
						best = d;
					}
				}
				if (target != null && best <= 1) {
					Targets.hurt(level, p, target, 8);
					burst(level, m.pos, 0.8);
					Crates.blast(level, m.pos, 1.5, p, 8);
					Effects.sound(level, m.pos, SoundEvents.FIREWORK_ROCKET_BLAST, 1f, 1.5f);
					Effects.discard(m.body);
					return true;
				}
				Vec3 want = target == null ? m.dir : Targets.center(target).subtract(m.pos).normalize();
				double wobble = Math.sin(age * 0.9 + m.body.getId()) * 0.5;
				m.dir = want.add(-want.z * wobble, 0, want.x * wobble).normalize();
				Vec3 next = m.pos.add(m.dir.scale(0.45));
				if (Effects.visible(level, m.pos, next, p)) {
					m.pos = next;
				} else {
					m.dir = new Vec3(-m.dir.z, 0, m.dir.x);
				}
				m.body.setPos(m.pos.x, m.pos.y, m.pos.z);
				Effects.particles(level, ParticleTypes.FLAME, m.pos, 2, 0.05, 0.01);
				return false;
			});
			return !mice.isEmpty();
		}

		@Override
		void end() {
			for (Mouse m : mice) Effects.discard(m.body);
		}
	}

	/** 火薬の道。壁の手前まで最大8ブロック駆ける。 */
	private static boolean trail(ServerPlayer p) {
		if (p.isPassenger()) return false;
		ServerLevel level = p.level();
		double yaw = Math.toRadians(p.getYRot());
		Vec3 step = new Vec3(-Math.sin(yaw) * 0.5, 0, Math.cos(yaw) * 0.5);
		Vec3 start = p.position();
		Vec3 at = start;
		List<Vec3> points = new ArrayList<>();
		points.add(start);
		for (int i = 1; i <= 16; i++) {
			Vec3 next = at.add(step);
			if (!Shadow.fits(p, next)) {
				next = next.add(0, 0.6, 0);
				if (!Shadow.fits(p, next) || !Shadow.fits(p, at.add(0, 0.6, 0))) break;
			}
			at = next;
			if (i % 2 == 0) points.add(at);
		}
		if (at.distanceToSqr(start) < 1) return false;
		if (!p.teleportTo(level, at.x, at.y, at.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) return false;
		p.resetFallDistance();
		points.add(at);
		Effects.add(new Trail(p, points));
		Effects.sound(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5f, 0.8f);
		return true;
	}

	/** 0.6秒後から順に爆ぜる跡。1回の道で同じ人形に当たるのは1度。 */
	private static final class Trail extends Effect {
		private final List<Vec3> points;
		private final Set<UUID> hit = new HashSet<>();

		Trail(ServerPlayer p, List<Vec3> points) {
			super(p, 12 + points.size() * 2);
			this.points = points;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 4 == 0) {
				for (Vec3 v : points) Effects.particles(level, ParticleTypes.SMOKE, v.add(0, 0.1, 0), 2, 0.1, 0);
			}
			int i = age - 12;
			if (i < 0 || i % 2 != 0 || i / 2 >= points.size()) return true;
			Vec3 at = points.get(i / 2).add(0, 0.8, 0);
			burst(level, at, 1);
			Crates.blast(level, at, 2, p, 12);
			Effects.sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.5f, 1.1f);
			for (GuardEntity g : Targets.around(level, at, 2)) {
				if (Effects.visible(level, at, Targets.center(g), p) && hit.add(g.getUUID())) Targets.hurt(level, p, g, 12);
			}
			if (i == 0) Targets.noise(level, at, 16);
			return true;
		}
	}

	/** 大玉。1.2秒ためて打ち上げ、花が開いた時に当たる。 */
	private static final class BigShell extends Effect {
		BigShell(ServerPlayer p) {
			super(p, 24);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			Effects.particles(level, ParticleTypes.FLAME, p.position().add(0, 2.2, 0), 4, 0.15, 0.02);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			Vec3 from = p.getEyePosition();
			BlockHitResult ceiling = level.clip(new ClipContext(from, from.add(0, 8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			Vec3 top = ceiling.getLocation().add(0, -0.5, 0);
			burst(level, top, 6);
			for (int i = 0; i < 8; i++) {
				double a = Math.PI * 2 * i / 8;
				burst(level, top.add(Math.cos(a) * 6, -1, Math.sin(a) * 6), 2);
			}
			Effects.sound(level, top, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 4f, 0.7f);
			Effects.sound(level, top, SoundEvents.FIREWORK_ROCKET_TWINKLE, 3f, 1f);
			for (GuardEntity g : Targets.around(level, p.position(), 12)) Targets.hurt(level, p, g, 40);
			Crates.blast(level, p.position().add(0, 1, 0), 12, p, 40);
			Targets.noise(level, p.position(), 32);
		}
	}
}
