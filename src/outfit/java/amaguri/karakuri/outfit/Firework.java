package amaguri.karakuri.outfit;

import amaguri.karakuri.Aim;
import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 花火師。どれも壊すのは箱だけで、密偵には当たらない。 */
final class Firework {
	private Firework() {}

	static boolean use(ServerPlayer p, int skill) {
		return switch (skill) {
			case 0 -> {
				Effects.add(new Cracker(p));
				Effects.sound(p.level(), p.position(), SoundEvents.SNOWBALL_THROW, 1f, 0.7f);
				Effects.sound(p.level(), p.position(), SoundEvents.FIRECHARGE_USE, 0.7f, 1.6f);
				yield true;
			}
			case 1 -> mice(p);
			case 2 -> trail(p);
			default -> {
				if (Effects.has(BigShell.class, p.getUUID()) || Effects.has(Rain.class, p.getUUID())) yield Marks.no("まだ続いている");
				Effects.add(new BigShell(p));
				Effects.sound(p.level(), p.position(), SoundEvents.TNT_PRIMED, 1.5f, 0.6f);
				Effects.sound(p.level(), p.position(), SoundEvents.BAMBOO_WOOD_PLACE, 2f, 0.5f);
				yield true;
			}
		};
	}

	/** 花が1つ開く。look は色と形の番号。 */
	private static void burst(ServerLevel level, Vec3 at, double size, int look) {
		Craft.send(level, CraftPayload.BURST, null, null, 24, size, at, new Vec3(look, 0, 0));
	}

	/** 見えている人形をまとめて焼く。 */
	private static void scorch(ServerLevel level, ServerPlayer p, Vec3 at, double radius, float amount, Tune tune, Set<UUID> once) {
		for (GuardEntity g : Targets.around(level, at, radius)) {
			if (Craft.fair(g) && Effects.visible(level, at, Targets.center(g), p) && (once == null || once.add(g.getUUID()))) Craft.blast(level, p, g, tune.hit(amount, g.isBoss()));
		}
		Crates.blast(level, at, radius, p, tune.hit(amount));
	}

	// ===== かんしゃく玉 =====

	/** 放物線で飛び、壁か人形に当たると爆ぜて、火の輪が広がる。 */
	private static final class Cracker extends Craft {
		private Vec3 pos;
		private Vec3 vel;

		Cracker(ServerPlayer p) {
			super(p, 40);
			pos = p.getEyePosition().add(0, -0.2, 0);
			vel = Aim.dir(p).scale(SkillMath.crackerThrow(tune));
			show(CraftPayload.CRACKER, p, null, duration, 1, pos, vel);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			Vec3 next = pos.add(vel);
			BlockHitResult hit = Craft.clip(p, pos, next);
			if (hit.getType() != HitResult.Type.MISS) next = hit.getLocation().subtract(vel.normalize().scale(0.15));
			Vec3 step = next.subtract(pos);
			double len = step.length();
			boolean struck = false;
			if (len > 1.0e-4) {
				for (GuardEntity g : Targets.around(level, pos, len + 1.5)) {
					if (Craft.fair(g) && OutfitMath.aimDistance(pos, step.scale(1 / len), Targets.center(g), len, 0.5 + g.getBbWidth() / 2) >= 0) {
						next = Targets.center(g);
						struck = true;
						break;
					}
				}
			}
			pos = next;
			if (struck || hit.getType() != HitResult.Type.MISS || age >= duration) {
				explode(level, p);
				return false;
			}
			vel = vel.add(0, -0.05, 0);
			return true;
		}

		private void explode(ServerLevel level, ServerPlayer p) {
			double r = SkillMath.crackerBlast(tune);
			burst(level, pos, r, p.getRandom().nextInt(5));
			Effects.sound(level, pos, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2.2f, 1.1f);
			Effects.sound(level, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.5f);
			scorch(level, p, pos, r, SkillMath.CRACKER, tune, null);
			Embers.leave(p, List.of(pos), r * 0.8, tune);
			Targets.noise(level, pos, 16);
		}
	}

	// ===== ねずみ花火 =====

	private static boolean mice(ServerPlayer p) {
		ServerLevel level = p.level();
		boolean any = false;
		for (GuardEntity g : Targets.around(level, p.position(), SkillMath.mouseSeek(Tune.of(p)))) any |= Craft.fair(g);
		if (!any) return Marks.no("近くに人形がいない");
		Effects.replace(new Mice(p), Mice.class);
		Effects.sound(level, p.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5f, 1.6f);
		Effects.sound(level, p.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.8f);
		Targets.noise(level, p.position(), 12);
		return true;
	}

	/** ねずみ花火5つ。火の輪を回しながら人形を追い、当たると小さな花になる。 */
	private static final class Mice extends Craft {
		private static final class Mouse {
			Vec3 pos;
			Vec3 dir;
			int prop, lane;
		}

		private final List<Mouse> mice = new ArrayList<>();

		Mice(ServerPlayer p) {
			super(p, SkillMath.mouseTicks(Tune.of(p)));
			for (int i = 0; i < 5; i++) {
				double a = Math.PI * 2 * i / 5;
				Mouse m = new Mouse();
				m.pos = p.position().add(0, 0.4, 0);
				m.dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				m.lane = i;
				m.prop = show(CraftPayload.MOUSE, p, null, duration + 4, i, m.pos);
				mice.add(m);
			}
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			mice.removeIf(m -> {
				GuardEntity target = null;
				double best = Double.MAX_VALUE;
				for (GuardEntity g : Targets.around(level, m.pos, SkillMath.mouseSeek(tune))) {
					double d = Targets.center(g).distanceToSqr(m.pos);
					if (d < best && Craft.fair(g) && Effects.visible(level, m.pos, Targets.center(g), p)) {
						target = g;
						best = d;
					}
				}
				double reach = target == null ? 0 : 1 + target.getBbWidth() / 2;
				if (target != null && best <= reach * reach) {
					Craft.blast(level, p, target, tune.hit(SkillMath.MOUSE, target.isBoss()));
					burst(level, m.pos.add(0, 0.4, 0), 1.7, m.lane);
					Crates.blast(level, m.pos, 1.5, p, tune.hit(SkillMath.MOUSE));
					Effects.sound(level, m.pos, SoundEvents.FIREWORK_ROCKET_BLAST, 1.3f, 1.3f + m.lane * 0.1f);
					hide(m.prop);
					return true;
				}
				Vec3 want = target == null ? m.dir : Targets.center(target).subtract(m.pos).normalize();
				double wobble = Math.sin(age * 0.9 + m.lane * 1.3) * 0.5;
				m.dir = want.add(-want.z * wobble, 0, want.x * wobble).normalize();
				Vec3 next = m.pos.add(m.dir.scale(0.5));
				if (Effects.visible(level, m.pos, next, p)) m.pos = next;
				else m.dir = new Vec3(-m.dir.z, 0, m.dir.x);
				if (age % 2 == 0) moved(m.prop, m.pos);
				if ((age + m.lane * 5) % 24 == 0) Effects.sound(level, m.pos, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.35f, 2f);
				return false;
			});
			return !mice.isEmpty();
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			for (Mouse m : mice) burst(level, m.pos.add(0, 0.3, 0), 1.2, m.lane);
		}
	}

	// ===== 火薬の道 =====

	/** 壁の手前まで一気に駆ける。 */
	private static boolean trail(ServerPlayer p) {
		if (p.isPassenger()) return Marks.no("ここでは駆けられない");
		ServerLevel level = p.level();
		double yaw = Math.toRadians(p.getYRot());
		Vec3 step = new Vec3(-Math.sin(yaw) * 0.5, 0, Math.cos(yaw) * 0.5);
		Vec3 start = p.position();
		Vec3 at = start;
		List<Vec3> points = new ArrayList<>();
		points.add(start);
		for (int i = 1, steps = SkillMath.trailSteps(Tune.of(p)); i <= steps; i++) {
			Vec3 next = at.add(step);
			if (!Shadow.fits(p, next)) {
				next = next.add(0, 0.6, 0);
				if (!Shadow.fits(p, next) || !Shadow.fits(p, at.add(0, 0.6, 0))) break;
			}
			at = next;
			if (i % 2 == 0) points.add(at);
		}
		if (at.distanceToSqr(start) < 1) return Marks.no("前がふさがっている");
		if (!p.teleportTo(level, at.x, at.y, at.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) return false;
		p.resetFallDistance();
		points.add(at);
		Effects.add(new Trail(p, points));
		Effects.sound(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.6f, 0.8f);
		Effects.sound(level, start, SoundEvents.FLINTANDSTEEL_USE, 1.4f, 0.8f);
		return true;
	}

	/** 0.6秒後から、導火線を火が走って順に爆ぜる。1回の道で同じ人形に当たるのは1度。 */
	private static final class Trail extends Craft {
		private final List<Vec3> points;
		private final Set<UUID> hit = new HashSet<>();

		Trail(ServerPlayer p, List<Vec3> points) {
			super(p, 12 + points.size() * 2);
			this.points = points;
			show(CraftPayload.FUSE, p, null, duration, 1, points.toArray(new Vec3[0]));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == 4) Effects.sound(level, points.get(0), SoundEvents.CREEPER_PRIMED, 0.8f, 1.7f);
			int i = age - 12;
			if (i < 0 || i % 2 != 0 || i / 2 >= points.size()) return true;
			Vec3 at = points.get(i / 2).add(0, 0.8, 0);
			double r = SkillMath.trailBlast(tune);
			burst(level, at, r, i / 2);
			Effects.sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.5f, 0.8f + i * 0.02f);
			scorch(level, p, at, r, SkillMath.TRAIL, tune, hit);
			if (i == 0) Targets.noise(level, at, 16);
			if (i / 2 == points.size() - 1) Embers.leave(p, points, r * 0.8, tune);
			return true;
		}
	}

	// ===== 大玉打ち上げ =====

	/** 竹筒を据えて1.2秒ため、天井へ打ち上げる。花が開いた時に当たる。 */
	private static final class BigShell extends Craft {
		private final Vec3 base;
		private final double top;

		BigShell(ServerPlayer p) {
			super(p, 24);
			Vec3 floor = Craft.floorBelow(p, p.position().add(0, 0.3, 0), 6);
			base = floor == null ? p.position() : floor;
			top = Math.max(2.6, Craft.headroom(p, base.add(0, 0.2, 0), 11) - 0.8);
			Craft.send(world, CraftPayload.MORTAR, p, null, 40, top, base);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 6 == 0) Effects.sound(level, base, SoundEvents.CAMPFIRE_CRACKLE, 2f, 0.9f + age * 0.04f);
			if (age == 16) Effects.sound(level, base, SoundEvents.FIREWORK_ROCKET_LAUNCH, 3f, 0.5f);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			double r = SkillMath.shellRadius(tune);
			Vec3 sky = base.add(0, top, 0);
			Craft.send(level, CraftPayload.BLOOM, p, null, 76, r, sky, base);
			Effects.sound(level, sky, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, 5f, 0.6f);
			Effects.sound(level, sky, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 4f, 0.7f);
			Effects.sound(level, sky, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.7f);
			// 花の光は壁の陰まで届く
			for (GuardEntity g : Targets.around(level, base, r)) if (Craft.fair(g)) Craft.blast(level, p, g, tune.hit(SkillMath.SHELL, g.isBoss()));
			Crates.blast(level, base.add(0, 1, 0), r, p, tune.hit(SkillMath.SHELL));
			Embers.leave(p, List.of(base.add(0, 0.5, 0)), r / 2, tune);
			Targets.noise(level, base, 32);
			Effects.add(new Rain(p, base, sky, r));
		}
	}

	/** 花の名残の火の粉が2.5秒降り、下の人形を5回焼く。 */
	private static final class Rain extends Effect {
		private final Vec3 base, sky;
		private final double radius;

		Rain(ServerPlayer p, Vec3 base, Vec3 sky, double radius) {
			super(p, 52);
			this.base = base;
			this.sky = sky;
			this.radius = radius;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == 8 || age == 15 || age == 22) Effects.sound(level, sky, SoundEvents.FIREWORK_ROCKET_BLAST, 2.5f, 0.7f + age * 0.02f);
			if (age % 12 == 4) Effects.sound(level, sky, SoundEvents.FIREWORK_ROCKET_TWINKLE, 2.4f, 0.9f + age * 0.006f);
			if (age % 10 != 0) return true;
			for (GuardEntity g : Targets.around(level, base, radius)) {
				if (Craft.fair(g)) Targets.hurt(level, null, g, tune.hit(SkillMath.SHELL_RAIN, g.isBoss()));
			}
			return true;
		}
	}
}
