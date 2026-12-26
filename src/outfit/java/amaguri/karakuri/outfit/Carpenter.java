package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.guard.GuardEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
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
				Effects.sound(level, p.position(), SoundEvents.CHAIN_PLACE, 1f, 1.3f);
				yield true;
			}
			case 2 -> {
				Effects.replace(new Drum(p), Drum.class);
				Effects.sound(level, p.position(), SoundEvents.WOOD_PLACE, 1f, 0.8f);
				yield true;
			}
			default -> {
				Effects.replace(new Pillar(p), Pillar.class);
				Effects.sound(level, p.position(), SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
				yield true;
			}
		};
	}

	private static boolean screen(ServerPlayer p) {
		ServerLevel level = p.level();
		Direction dir = p.getDirection();
		double x = Math.floor(p.getX()) + 0.5 + dir.getStepX() * 2;
		double y = Math.floor(p.getY() + 0.01);
		double z = Math.floor(p.getZ()) + 0.5 + dir.getStepZ() * 2;
		if (!level.noCollision(new AABB(x - 0.4, y + 0.1, z - 0.4, x + 0.4, y + 0.9, z + 0.4))) return false;
		Effects.replace(new Screen(p, new OutfitMath.Wall(dir.getStepZ() != 0, x, y, z)), Screen.class);
		Effects.sound(level, new Vec3(x, y, z), SoundEvents.WOOD_PLACE, 1.5f, 0.6f);
		return true;
	}

	/** 組み屏風。10秒・耐久60。人形の移動と視線だけを止める（実体なので怪盗は通れる）。 */
	static final class Screen extends Effect {
		final OutfitMath.Wall wall;
		private int durability = 60;
		private final List<Display.ItemDisplay> panels = new ArrayList<>();
		private final Map<UUID, Integer> nextHit = new HashMap<>();

		Screen(ServerPlayer p, OutfitMath.Wall wall) {
			super(p, 200);
			this.wall = wall;
			for (int i = -2; i <= 2; i++) {
				for (int h = 0; h < 3; h++) {
					Vec3 at = new Vec3(wall.x() + (wall.alongX() ? i : 0), wall.y() + h + 0.5, wall.z() + (wall.alongX() ? 0 : i));
					panels.add(Effects.prop(p.level(), at, h == 1 ? Items.BAMBOO_MOSAIC : Items.DARK_OAK_PLANKS));
				}
			}
		}

		/** 人形がぶつかった。1体につき1秒に1回削れる。 */
		void bumped(GuardEntity g) {
			if (age < nextHit.getOrDefault(g.getUUID(), 0)) return;
			nextHit.put(g.getUUID(), age + 20);
			durability -= (int) g.getAttributeValue(Attributes.ATTACK_DAMAGE);
			Effects.sound((ServerLevel) g.level(), g.position(), SoundEvents.WOOD_PLACE, 1f, 0.5f);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			return durability > 0;
		}

		@Override
		void end() {
			for (Display.ItemDisplay d : panels) Effects.discard(d);
		}
	}

	/** まきびし床。半径4・12秒、人形の速さ40%と毎秒2。 */
	private static final class Caltrops extends Effect {
		private final Vec3 center;
		private final Map<UUID, GuardEntity> slowed = new HashMap<>();

		Caltrops(ServerPlayer p) {
			super(p, 240);
			center = p.position();
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			List<GuardEntity> inside = Targets.around(level, center, 6);
			inside.removeIf(g -> !OutfitMath.onFloor(center, g.position(), 4));
			slowed.values().removeIf(g -> {
				if (inside.contains(g)) return false;
				release(g);
				return true;
			});
			for (GuardEntity g : inside) {
				AttributeInstance speed = g.getAttribute(Attributes.MOVEMENT_SPEED);
				// 実速度は属性の2乗に比例する
				if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("caltrops"),
					Math.sqrt(0.4) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				slowed.put(g.getUUID(), g);
				if (age % 20 == 0) Targets.hurt(level, null, g, 2);
			}
			if (age % 10 == 1) {
				Effects.ring(level, ParticleTypes.CRIT, center, 4);
				Effects.particles(level, ParticleTypes.CRIT, center.add(0, 0.1, 0), 40, 1.8, 0);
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
		}
	}

	/** からくり太鼓。15秒、2秒ごとに半径5の人形を約3ブロック押し返す。 */
	private static final class Drum extends Effect {
		private final Vec3 center;
		private final Display.ItemDisplay body;

		Drum(ServerPlayer p) {
			super(p, 300);
			center = p.position();
			body = Effects.prop(p.level(), center.add(0, 0.5, 0), Items.NOTE_BLOCK);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 40 != 1) return true;
			Effects.sound(level, center, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 3f, 0.6f);
			Effects.ring(level, ParticleTypes.NOTE, center, 2.5);
			Effects.ring(level, ParticleTypes.CLOUD, center, 5);
			for (GuardEntity g : Targets.around(level, center, 5)) {
				Vec3 away = g.position().subtract(center).multiply(1, 0, 1);
				if (away.lengthSqr() < 1.0e-4) away = new Vec3(1, 0, 0);
				double power = 0.55 * (1 - g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				Vec3 push = away.normalize().scale(power);
				g.getNavigation().stop();
				g.setDeltaMovement(push.x, 0.25, push.z);
				g.hurtMarked = true;
			}
			return true;
		}

		@Override
		void end() {
			Effects.discard(body);
		}
	}

	/** 大黒柱。半径6・10秒、怪盗の被ダメージ半分と毎秒1回復。 */
	static final class Pillar extends Effect {
		final Vec3 center;
		private final List<Display.ItemDisplay> logs = new ArrayList<>();

		Pillar(ServerPlayer p) {
			super(p, 200);
			center = p.position();
			for (int h = 0; h < 3; h++) logs.add(Effects.prop(p.level(), center.add(0, h + 0.5, 0), Items.STRIPPED_SPRUCE_LOG));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 10 == 1) Effects.ring(level, ParticleTypes.WAX_OFF, center, 6);
			if (age % 20 == 0) {
				for (ServerPlayer q : level.players()) {
					if (q.isAlive() && !q.isSpectator() && OutfitMath.onFloor(center, q.position(), 6)) q.heal(1);
				}
			}
			return true;
		}

		@Override
		void end() {
			for (Display.ItemDisplay d : logs) Effects.discard(d);
		}
	}
}
