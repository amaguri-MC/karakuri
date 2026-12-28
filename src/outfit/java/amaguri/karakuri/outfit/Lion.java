package amaguri.karakuri.outfit;

import amaguri.karakuri.Aim;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 獅子舞。前に出て受ける。 */
final class Lion {
	private Lion() {}

	static void init() {
		// 頭振りの正面で受けた攻撃は通さず、次の刻みで返す
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer p) || !(source.getEntity() instanceof GuardEntity g) || amount <= 0) return true;
			for (Shake s : Effects.all(Shake.class)) if (s.owner.equals(p.getUUID()) && s.takes(p, g)) return false;
			return true;
		});
	}

	static boolean use(ServerPlayer p, int skill) {
		if (!Realms.ours(p.level())) return Marks.no("ここでは使えない");
		return switch (skill) {
			case 0 -> bite(p);
			case 1 -> shake(p);
			case 2 -> roar(p);
			default -> twin(p);
		};
	}

	/** 連獅子の間に受ける傷の割合。 */
	static float ward(ServerPlayer p) {
		float ward = 1;
		for (Twin t : Effects.all(Twin.class)) if (t.owner.equals(p.getUUID())) ward = (float) SkillMath.twinWard(t.tune);
		return ward;
	}

	private static float yaw(Vec3 dir) {
		return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
	}

	// ===== 噛みつき =====

	private static boolean bite(ServerPlayer p) {
		if (Effects.has(Bite.class, p.getUUID())) return Marks.no("");
		Vec3 dir = Aim.dir(p), flat = dir.multiply(1, 0, 1);
		flat = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
		// 踏み込み。着く先に床が無ければ、その場で噛む
		Vec3 to = p.position().add(flat.scale(2.3));
		if (!p.isPassenger() && !p.isInWater() && (!p.onGround() || Craft.clip(p, to.add(0, 0.6, 0), to.add(0, -1.5, 0)).getType() != HitResult.Type.MISS)) {
			double speed = p.onGround() ? 0.9 : 0.35;
			p.setDeltaMovement(flat.x * speed, Math.min(0.1, p.getKnownMovement().y), flat.z * speed);
			p.hurtMarked = true;
		}
		Effects.add(new Bite(p, dir));
		Effects.sound(p.level(), p.position(), SoundEvents.RAVAGER_ROAR, 0.5f, 1.8f);
		return true;
	}

	/** 獅子頭が飛び出して噛む。盾ごとくわえ、噛めた分だけ体力が戻る。 */
	private static final class Bite extends Craft {
		private final Vec3 dir;
		private final double reach;

		Bite(ServerPlayer p, Vec3 dir) {
			super(p, CraftMath.BITE_TICKS);
			this.dir = dir;
			reach = SkillMath.biteReach(tune);
			show(CraftPayload.BITE, p, null, duration, reach, dir);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age != CraftMath.BITE_AT) return true;
			Vec3 eye = p.getEyePosition().add(0, -0.3, 0);
			List<GuardEntity> near = new ArrayList<>();
			for (GuardEntity g : Targets.around(level, eye, reach + 4)) {
				double gap = Math.sqrt(g.getBoundingBox().distanceToSqr(eye));
				if (gap > reach || !Craft.fair(g) || !CraftMath.facing(yaw(dir), g.getX() - p.getX(), g.getZ() - p.getZ(), gap < 0.8 ? 90 : 50) || !p.hasLineOfSight(g)) continue;
				near.add(g);
			}
			near.sort(Comparator.comparingDouble(g -> g.distanceToSqr(p)));
			Vec3 jaw = eye.add(dir.scale(2));
			Effects.sound(level, jaw, SoundEvents.BAMBOO_WOOD_FALL, 1.8f, 0.6f);
			Effects.sound(level, jaw, SoundEvents.EVOKER_FANGS_ATTACK, 1f, 0.9f);
			boolean bit = false, boss = false;
			for (int i = 0; i < Math.min(CraftMath.BITE_TARGETS, near.size()); i++) {
				GuardEntity g = near.get(i);
				float before = g.getHealth();
				Craft.blast(level, p, g, tune.hit(CraftMath.BITE_DAMAGE, g.isBoss()));
				if (g.getHealth() >= before) continue;
				int daze = SkillMath.biteDaze(tune);
				if (daze > 0 && !g.isBoss()) Craft.Hold.on(p, g, CraftPayload.STAGGER, daze);
				bit = true;
				boss |= g.isBoss();
			}
			if (!bit) Marks.miss(p, "空を噛んだ");
			if (bit) {
				p.heal(SkillMath.biteHeal(tune, boss));
				Effects.sound(level, p.position(), SoundEvents.GENERIC_EAT.value(), 0.8f, 0.8f);
				Effects.particles(level, ParticleTypes.HEART, p.position().add(0, 1.9, 0), 2, 0.3, 0);
			}
			Crates.sweep(level, p, yaw(dir), reach, 100, tune.hit(CraftMath.BITE_DAMAGE));
			Targets.noise(level, p.position(), 10);
			return true;
		}
	}

	// ===== 頭振り =====

	private static boolean shake(ServerPlayer p) {
		// 1分のうち30秒まで。掛け直す時は、前の残りを使わなかったことにして数える
		long now = p.level().getServer().getTickCount();
		Effects.drop(Shake.class, p.getUUID());
		Craft.SHAKE.cut(p.getUUID(), now);
		if (Craft.SHAKE.room(p.getUUID(), now) < 30) return Marks.no("構え疲れた");
		Effects.replace(new Shake(p, Craft.SHAKE.grant(p.getUUID(), now, SkillMath.shakeTicks(Tune.of(p)))), Shake.class);
		Effects.sound(p.level(), p.position(), SoundEvents.BAMBOO_WOOD_HIT, 1.6f, 0.7f);
		Effects.sound(p.level(), p.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.9f);
		return true;
	}

	/** 正面の攻撃を受けて返す構え。返しは同じ相手に1秒に1度。 */
	private static final class Shake extends Craft {
		private final ServerPlayer player;
		private final Map<GuardEntity, Integer> next = new IdentityHashMap<>();
		private final List<GuardEntity> answer = new ArrayList<>();

		Shake(ServerPlayer p, int ticks) {
			super(p, ticks);
			player = p;
			show(CraftPayload.SHAKE, p, null, duration, SkillMath.shakeAngle(tune));
		}

		boolean takes(ServerPlayer p, GuardEntity g) {
			if (dead || p.level() != world || !CraftMath.facing(yaw(Aim.dir(p)), g.getX() - p.getX(), g.getZ() - p.getZ(), SkillMath.shakeAngle(tune))) return false;
			if (age >= next.getOrDefault(g, 0) && !answer.contains(g)) answer.add(g);
			return true;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
			if (age == 1 && a != null) a.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("lion_shake"), -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			if (age % 8 == 0) Effects.sound(level, p.position(), SoundEvents.BAMBOO_WOOD_STEP, 0.9f, age % 16 == 0 ? 0.7f : 0.9f);
			for (GuardEntity g : List.copyOf(answer)) {
				next.put(g, age + 20);
				if (!g.isAlive()) continue;
				Craft.send(level, CraftPayload.COUNTER, p, g, 10, 1, p.getEyePosition(), Targets.center(g));
				Craft.blast(level, p, g, tune.hit(CraftMath.SHAKE_DAMAGE, g.isBoss()));
				if (!g.isBoss()) Craft.Hold.on(p, g, CraftPayload.STAGGER, CraftMath.STAGGER_TICKS);
				Effects.sound(level, p.position(), SoundEvents.SHIELD_BLOCK.value(), 1.4f, 0.6f);
				Effects.sound(level, g.position(), SoundEvents.BAMBOO_WOOD_BREAK, 1.6f, 0.6f);
			}
			answer.clear();
			return true;
		}

		@Override
		void end() {
			AttributeInstance a = player.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a != null) a.removeModifier(Karakuri.id("lion_shake"));
			super.end();
		}
	}

	// ===== 咆え =====

	private static boolean roar(ServerPlayer p) {
		ServerLevel level = p.level();
		Tune tune = Tune.of(p);
		List<GuardEntity> near = new ArrayList<>();
		for (GuardEntity g : Targets.around(level, p.position().add(0, 1, 0), SkillMath.roarRadius(tune))) {
			if (Craft.fair(g) && p.hasLineOfSight(g)) near.add(g);
		}
		if (near.isEmpty()) return Marks.no("近くに人形がいない");
		Craft.send(level, CraftPayload.ROAR, p, null, 26, SkillMath.roarRadius(tune), p.position());
		for (GuardEntity g : near) Craft.Hold.on(p, g, CraftPayload.COWER, SkillMath.roarTicks(tune));
		Effects.sound(level, p.position(), SoundEvents.RAVAGER_ROAR, 2.2f, 0.7f);
		Effects.sound(level, p.position(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2.5f, 0.5f);
		Effects.sound(level, p.position(), SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.5f, 0.6f);
		Targets.noise(level, p.position(), 24);
		return true;
	}

	// ===== 連獅子 =====

	private static boolean twin(ServerPlayer p) {
		if (Effects.has(Twin.class, p.getUUID())) return Marks.no("まだ続いている");
		Effects.add(new Twin(p));
		Effects.sound(p.level(), p.position(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2.5f, 0.6f);
		Effects.sound(p.level(), p.position(), SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.8f, 1.2f);
		Effects.sound(p.level(), p.position(), SoundEvents.RAVAGER_ROAR, 1.2f, 1.2f);
		return true;
	}

	/** 赤い毛の獅子がもう一頭出て、近くの人形へ次々と噛みつく。最後は二頭で長い毛を振り回す。 */
	private static final class Twin extends Craft {
		private final ServerPlayer player;
		private GuardEntity prey;
		private int biteAt = -1;
		private int count;

		Twin(ServerPlayer p) {
			super(p, SkillMath.twinTicks(Tune.of(p)));
			player = p;
			AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("lion_twin"), 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			show(CraftPayload.TWIN, p, null, duration, 1, p.position());
		}

		private float power(GuardEntity g, float amount) {
			return tune.hit(amount, g.isBoss()) * (g.isBoss() ? CraftMath.BOSS_RATE : 1);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			int whirl = duration - CraftMath.TWIN_WHIRL;
			if (age % 20 == 0) Effects.sound(level, p.position(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.2f, age % 40 == 0 ? 0.7f : 0.9f);
			if (age == whirl) {
				Craft.send(level, CraftPayload.WHIRL, p, null, CraftMath.TWIN_WHIRL, SkillMath.whirlRadius(tune));
				Effects.sound(level, p.position(), SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.8f, 1.6f);
			}
			if (age > whirl && age % 6 == 0) Effects.sound(level, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
			if (biteAt == age && prey != null && prey.isAlive()) {
				Craft.blast(level, p, prey, power(prey, CraftMath.TWIN_DAMAGE));
				Effects.sound(level, prey.position().add(0, 1, 0), SoundEvents.BAMBOO_WOOD_FALL, 1.6f, 0.7f);
				Effects.sound(level, prey.position().add(0, 1, 0), SoundEvents.EVOKER_FANGS_ATTACK, 0.7f, 1.1f);
			}
			if (age < whirl - 6 && age >= CraftMath.TWIN_FIRST && (age - CraftMath.TWIN_FIRST) % CraftMath.TWIN_GAP == 0) {
				GuardEntity old = prey;
				prey = null;
				double best = Double.MAX_VALUE;
				for (GuardEntity g : Targets.around(level, p.position().add(0, 1, 0), SkillMath.twinRange(tune))) {
					// 同じ相手ばかり噛まない
					double d = g.distanceToSqr(p) + (g == old ? 30 : 0);
					if (d < best && Craft.fair(g) && p.hasLineOfSight(g)) {
						prey = g;
						best = d;
					}
				}
				if (prey != null) {
					biteAt = age + 6;
					Craft.send(level, CraftPayload.TWIN_BITE, p, prey, 12, count++);
				}
			}
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			Vec3 at = p.position().add(0, 1, 0);
			double r = SkillMath.whirlRadius(tune);
			for (GuardEntity g : Targets.around(level, at, r + 1.5)) {
				if (g.getBoundingBox().distanceToSqr(at) <= r * r && p.hasLineOfSight(g)) Craft.blast(level, p, g, power(g, CraftMath.WHIRL_DAMAGE));
			}
			Crates.blast(level, at, r, p, tune.hit(CraftMath.WHIRL_DAMAGE));
			Effects.sound(level, at, SoundEvents.RAVAGER_ROAR, 1.6f, 0.9f);
			Effects.sound(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.9f);
			Targets.noise(level, at, 24);
		}

		@Override
		void end() {
			AttributeInstance a = player.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a != null) a.removeModifier(Karakuri.id("lion_twin"));
			super.end();
		}
	}
}
