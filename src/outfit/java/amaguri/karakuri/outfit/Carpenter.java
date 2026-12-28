package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 棟梁。 */
final class Carpenter {
	private Carpenter() {}

	static boolean use(ServerPlayer p, int skill) {
		ServerLevel level = p.level();
		return switch (skill) {
			case 0 -> screen(p);
			case 1 -> {
				Effects.replace(new Caltrops(p), Caltrops.class);
				Effects.sound(level, p.position(), SoundEvents.CHAIN_PLACE, 1.4f, 1.3f);
				Effects.sound(level, p.position(), SoundEvents.IRON_TRAPDOOR_OPEN, 1f, 1.7f);
				yield true;
			}
			case 2 -> {
				Effects.replace(new Drum(p), Drum.class);
				Effects.sound(level, p.position(), SoundEvents.WOOD_PLACE, 1.6f, 0.5f);
				Effects.sound(level, p.position(), SoundEvents.CHAIN_PLACE, 1f, 0.7f);
				yield true;
			}
			default -> {
				Effects.replace(new Pillar(p), Pillar.class);
				Effects.sound(level, p.position(), SoundEvents.CHAIN_BREAK, 1.6f, 0.5f);
				yield true;
			}
		};
	}

	/** 造り物を置く床。向いている方へ ahead だけ離し、ふさがっていれば足元。 */
	private static Vec3 footing(ServerPlayer p, double ahead) {
		Vec3 from = p.position().add(0, 0.5, 0), to = from.add(Vec3.directionFromRotation(0, p.getYRot()).scale(ahead));
		if (ahead > 0 && p.level().noCollision(new AABB(to, to).inflate(0.6, 0.4, 0.6)) && Effects.visible(p.level(), from, to, p)) {
			Vec3 floor = Craft.floorBelow(p, to, 1.6);
			if (floor != null) return floor;
		}
		Vec3 floor = Craft.floorBelow(p, from, 6);
		return floor == null ? p.position() : floor;
	}

	// ===== 組み屏風 =====

	private static boolean screen(ServerPlayer p) {
		ServerLevel level = p.level();
		Direction dir = p.getDirection();
		double x = Math.floor(p.getX()) + 0.5 + dir.getStepX() * 2;
		double y = Math.floor(p.getY() + 0.01);
		double z = Math.floor(p.getZ()) + 0.5 + dir.getStepZ() * 2;
		if (!level.noCollision(new AABB(x - 0.4, y + 0.1, z - 0.4, x + 0.4, y + 0.9, z + 0.4))) return Marks.no("屏風を立てる空きがない");
		Effects.replace(new Screen(p, new OutfitMath.Wall(dir.getStepZ() != 0, x, y, z, SkillMath.screenSide(Tune.of(p)) + 0.5)), Screen.class);
		Effects.sound(level, new Vec3(x, y, z), SoundEvents.WOOD_PLACE, 1.8f, 0.6f);
		Effects.sound(level, new Vec3(x, y, z), SoundEvents.BAMBOO_WOOD_DOOR_OPEN, 1.6f, 0.7f);
		return true;
	}

	/** 組み屏風。人形の移動と視線と矢だけを止める（実体なので怪盗は通れる）。 */
	static final class Screen extends Craft {
		final OutfitMath.Wall wall;
		private int durability = SkillMath.screenHard(tune);
		private final Map<UUID, Integer> nextHit = new HashMap<>();
		private final int prop;

		Screen(ServerPlayer p, OutfitMath.Wall wall) {
			super(p, SkillMath.screenTicks(Tune.of(p)));
			this.wall = wall;
			prop = show(CraftPayload.SCREEN, p, null, duration, SkillMath.screenSide(tune), at(), new Vec3(wall.alongX() ? 1 : 0, 0, 0));
		}

		private Vec3 at() {
			return new Vec3(wall.x(), wall.y(), wall.z());
		}

		/** 人形がぶつかった。1体につき1秒に1回削れる。 */
		void bumped(GuardEntity g) {
			if (age < nextHit.getOrDefault(g.getUUID(), 0)) return;
			nextHit.put(g.getUUID(), age + 20);
			durability -= (int) g.getAttributeValue(Attributes.ATTACK_DAMAGE);
			knocked(prop, g.position().add(0, 1, 0));
			Effects.sound(world, g.position(), SoundEvents.BAMBOO_WOOD_HIT, 1.4f, 0.6f);
			Effects.sound(world, g.position(), SoundEvents.SHIELD_BLOCK.value(), 0.5f, 1.3f);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == 7) Effects.sound(level, at(), SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, 1.8f, 0.6f);
			return durability > 0;
		}

		@Override
		void end() {
			// 破られた時は倒れて割れ、時間なら畳まれて消える
			if (durability <= 0) {
				Craft.send(world, CraftPayload.RUIN, null, null, 26, SkillMath.screenSide(tune), at(), new Vec3(wall.alongX() ? 1 : 0, 0, 0));
				Effects.sound(world, at(), SoundEvents.WOOD_BREAK, 2f, 0.6f);
				Effects.sound(world, at(), SoundEvents.BAMBOO_WOOD_BREAK, 2f, 0.7f);
			} else {
				Effects.sound(world, at(), SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, 1.2f, 0.9f);
			}
			super.end();
		}
	}

	// ===== まきびし床 =====

	/** まきびし床。踏んだ人形を鈍らせ、毎秒傷める。 */
	private static final class Caltrops extends Craft {
		private final Vec3 center;
		private final double radius;
		private final Map<UUID, GuardEntity> slowed = new HashMap<>();

		Caltrops(ServerPlayer p) {
			super(p, SkillMath.caltropTicks(Tune.of(p)));
			center = footing(p, 0);
			radius = SkillMath.caltropRadius(tune);
			show(CraftPayload.SPIKES, p, null, duration, radius, center);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age < 8) return true;
			if (age == 8) Effects.sound(level, center, SoundEvents.CHAIN_FALL, 1.8f, 1.5f);
			List<GuardEntity> inside = Targets.around(level, center, radius + 2);
			inside.removeIf(g -> !Craft.fair(g) || !OutfitMath.onFloor(center, g.position(), radius));
			slowed.values().removeIf(g -> {
				if (inside.contains(g)) return false;
				release(g);
				return true;
			});
			for (GuardEntity g : inside) {
				AttributeInstance speed = g.getAttribute(Attributes.MOVEMENT_SPEED);
				// 実速度は属性の2乗に比例する
				if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("caltrops"),
					Math.sqrt(SkillMath.caltropSpeed(tune)) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				if (slowed.put(g.getUUID(), g) == null) Effects.sound(level, g.position(), SoundEvents.CHAIN_HIT, 1.2f, 1.6f);
				Marks.put(g, Mark.SLOW, 1, 20, null);
				if (age % 20 == 0) {
					Targets.hurt(level, null, g, tune.hit(SkillMath.CALTROP, g.isBoss()));
					Effects.sound(level, g.position(), SoundEvents.CHAIN_STEP, 0.8f, 1.7f);
				}
			}
			return true;
		}

		private static void release(GuardEntity g) {
			AttributeInstance speed = g.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) speed.removeModifier(Karakuri.id("caltrops"));
		}

		@Override
		void end() {
			slowed.values().forEach(Caltrops::release);
			Effects.sound(world, center, SoundEvents.IRON_TRAPDOOR_CLOSE, 1f, 1.5f);
			super.end();
		}
	}

	// ===== からくり太鼓 =====

	/** からくり太鼓。ばちが打つたびに音の波が広がり、人形を傷めて押し返す。 */
	private static final class Drum extends Craft {
		private final Vec3 center;
		private final double radius;

		Drum(ServerPlayer p) {
			super(p, SkillMath.drumTicks(Tune.of(p)));
			center = footing(p, 1.8);
			radius = SkillMath.drumRadius(tune);
			show(CraftPayload.DRUM, p, null, duration, radius, center, new Vec3(p.getYRot(), 0, 0));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			int beat = age % SkillMath.DRUM_GAP;
			if (beat != 10) return true;
			boolean deep = age / SkillMath.DRUM_GAP % 2 == 0;
			Effects.sound(level, center, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 3f, deep ? 0.5f : 0.7f);
			Effects.sound(level, center, SoundEvents.WARDEN_HEARTBEAT, 2.2f, deep ? 0.7f : 1f);
			Effects.sound(level, center, SoundEvents.NOTE_BLOCK_BELL.value(), 0.6f, deep ? 0.6f : 0.8f);
			for (GuardEntity g : Targets.around(level, center.add(0, 1, 0), radius)) {
				if (!Craft.fair(g)) continue;
				Craft.blast(level, p, g, tune.hit(SkillMath.DRUM, g.isBoss()));
				Vec3 away = g.position().subtract(center).multiply(1, 0, 1);
				if (away.lengthSqr() < 1.0e-4) away = new Vec3(1, 0, 0);
				double power = (g.isBoss() ? 0.55 : SkillMath.drumPush(tune)) * (1 - g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				Vec3 push = away.normalize().scale(power);
				g.getNavigation().stop();
				g.setDeltaMovement(push.x, 0.25, push.z);
				g.hurtMarked = true;
			}
			return true;
		}

		@Override
		void end() {
			Effects.sound(world, center, SoundEvents.WOOD_BREAK, 1.2f, 0.7f);
			super.end();
		}
	}

	// ===== 大黒柱 =====

	/** 大黒柱。天井から落ちて人形を崩し、そばの怪盗を守りながら治す。 */
	static final class Pillar extends Craft {
		private static final int LAND = 9;
		final Vec3 center;
		final double radius;

		Pillar(ServerPlayer p) {
			super(p, LAND + SkillMath.pillarTicks(Tune.of(p)));
			center = footing(p, 2);
			radius = SkillMath.pillarRadius(tune);
			double top = Math.max(3, Craft.headroom(p, center.add(0, 0.2, 0), 7) + 0.2);
			show(CraftPayload.PILLAR, p, null, duration, radius, center, new Vec3(LAND, top, 0));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == LAND) land(level, p);
			if (age < LAND) return true;
			if (age % 60 == LAND) Effects.sound(level, center, SoundEvents.BELL_RESONATE, 0.7f, 0.7f);
			if (age % 20 == 0) {
				for (ServerPlayer q : level.players()) {
					if (q.isAlive() && !q.isSpectator() && OutfitMath.onFloor(center, q.position(), radius)) q.heal(SkillMath.pillarHeal(tune));
				}
			}
			return true;
		}

		private void land(ServerLevel level, ServerPlayer p) {
			Effects.sound(level, center, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3f, 0.6f);
			Effects.sound(level, center, SoundEvents.ANVIL_LAND, 1.6f, 0.5f);
			Effects.sound(level, center, SoundEvents.BELL_BLOCK, 2f, 0.5f);
			for (GuardEntity g : Targets.around(level, center.add(0, 1, 0), radius)) {
				if (!Craft.fair(g) || !Effects.visible(level, center.add(0, 1.5, 0), Targets.center(g), p)) continue;
				Craft.blast(level, p, g, tune.hit(SkillMath.PILLAR, g.isBoss()));
				if (g.isBoss() || !g.isAlive()) continue;
				g.topple();
				Marks.put(g, Mark.STUN, 1, g.kind() == amaguri.karakuri.GuardKind.RAMMER ? 40 : 30, p);
			}
			Crates.blast(level, center.add(0, 1, 0), radius, p, tune.hit(SkillMath.PILLAR));
			Targets.noise(level, center, 24);
		}

		@Override
		void end() {
			Effects.sound(world, center, SoundEvents.PISTON_CONTRACT, 1.6f, 0.5f);
			super.end();
		}
	}
}
