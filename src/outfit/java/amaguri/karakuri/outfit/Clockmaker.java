package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.move.MoveInit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 時計職人。 */
final class Clockmaker {
	/** 3秒前を覚える長さ。 */
	private static final int HISTORY = 61;

	private record Snap(ResourceKey<Level> dim, Vec3 pos, float health) {}

	private static final Map<UUID, Deque<Snap>> PAST = new HashMap<>();

	private Clockmaker() {}

	static void record(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive() || p.isSpectator() || Outfit.get(p) != Outfit.CLOCKMAKER) {
				forget(p.getUUID());
				continue;
			}
			Deque<Snap> past = PAST.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
			if (!past.isEmpty() && !past.peekLast().dim.equals(p.level().dimension())) past.clear();
			past.addLast(new Snap(p.level().dimension(), p.position(), p.getHealth()));
			while (past.size() > HISTORY) past.removeFirst();
		}
	}

	static void forget(UUID id) {
		PAST.remove(id);
	}

	static void forgetAll() {
		PAST.clear();
	}

	static boolean use(ServerPlayer p, int skill) {
		return switch (skill) {
			case 0 -> loosen(p);
			case 1 -> rewind(p);
			case 2 -> {
				Effects.drop(Haste.class, p.getUUID());
				Effects.add(new Haste(p));
				Effects.sound(p.level(), p.position(), SoundEvents.LEVER_CLICK, 1f, 2f);
				yield true;
			}
			default -> {
				if (Effects.has(Chime.class, p.getUUID()) || front(p) == null) yield false;
				Effects.add(new Chime(p));
				yield true;
			}
		};
	}

	private static boolean loosen(ServerPlayer p) {
		GuardEntity g = Targets.aimed(p, 24);
		if (g == null) return false;
		int stacks = 1;
		for (Rust r : Effects.all(Rust.class)) {
			if (r.guard != g) continue;
			stacks = Math.min(OutfitMath.RUST_MAX, r.stacks + 1);
			Effects.remove(r);
		}
		Effects.add(new Rust(p, g, stacks));
		Effects.sound(p.level(), g.position(), SoundEvents.LEVER_CLICK, 1.5f, 0.6f + 0.3f * stacks);
		return true;
	}

	/** ゆるみネジ。8秒。 */
	static final class Rust extends Effect {
		final GuardEntity guard;
		final int stacks;

		Rust(ServerPlayer p, GuardEntity guard, int stacks) {
			super(p, 160);
			this.guard = guard;
			this.stacks = stacks;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 10 == 0) Effects.particles(level, ParticleTypes.CRIT, Targets.center(guard), stacks * 4, 0.3, 0.02);
			return guard.isAlive();
		}
	}

	/** 巻き戻し。戻り先がふさがっていれば不発。 */
	private static boolean rewind(ServerPlayer p) {
		if (p.isPassenger()) return false;
		ServerLevel level = p.level();
		Deque<Snap> past = PAST.get(p.getUUID());
		if (past == null || past.size() < HISTORY) return false;
		Snap s = past.peekFirst();
		if (!s.dim.equals(level.dimension()) || !Shadow.fits(p, s.pos)) return false;
		Vec3 from = p.position();
		if (!p.teleportTo(level, s.pos.x, s.pos.y, s.pos.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) return false;
		p.setHealth(Math.min(p.getMaxHealth(), s.health));
		p.resetFallDistance();
		past.clear();
		Effects.particles(level, ParticleTypes.PORTAL, from.add(0, 1, 0), 40, 0.3, 0.5);
		Effects.particles(level, ParticleTypes.END_ROD, s.pos.add(0, 1, 0), 20, 0.4, 0.05);
		Effects.sound(level, s.pos, SoundEvents.BELL_RESONATE, 0.8f, 1.8f);
		return true;
	}

	/** 早回し。6秒、攻撃速度+40%・移動+20%。 */
	private static final class Haste extends Effect {
		private final ServerPlayer player;

		Haste(ServerPlayer p) {
			super(p, 120);
			player = p;
			set(p, Attributes.ATTACK_SPEED, 0.4);
			set(p, Attributes.MOVEMENT_SPEED, 0.2);
		}

		private static void set(ServerPlayer p, Holder<Attribute> attribute, double add) {
			AttributeInstance a = p.getAttribute(attribute);
			if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("haste"), add,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 4 == 0) Effects.particles(level, ParticleTypes.END_ROD, p.position().add(0, 0.3, 0), 2, 0.3, 0.01);
			return true;
		}

		@Override
		void end() {
			for (Holder<Attribute> attribute : java.util.List.of(Attributes.ATTACK_SPEED, Attributes.MOVEMENT_SPEED)) {
				AttributeInstance a = player.getAttribute(attribute);
				if (a != null) a.removeModifier(Karakuri.id("haste"));
			}
		}
	}

	/** 前方5以内でいちばん近い人形。 */
	private static GuardEntity front(ServerPlayer p) {
		GuardEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (GuardEntity g : Targets.around(p.level(), p.getEyePosition(), 6.5)) {
			double sq = Targets.center(g).distanceToSqr(p.getEyePosition());
			if (sq < bestSq && OutfitMath.inFront(p.getEyePosition(), amaguri.karakuri.Aim.dir(p), Targets.center(g), 5 + g.getBbWidth() / 2)
				&& p.hasLineOfSight(g)) {
				best = g;
				bestSq = sq;
			}
		}
		return best;
	}

	/** 十二時の鐘。1.5秒ためて120。空振りなら力は戻る。 */
	private static final class Chime extends Effect {
		Chime(ServerPlayer p) {
			super(p, 30);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 10 == 1) Effects.sound(level, p.position(), SoundEvents.BELL_BLOCK, 1.5f, 0.6f + age * 0.02f);
			Effects.particles(level, ParticleTypes.ENCHANT, p.position().add(0, 1.8, 0), 6, 0.3, 0.5);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			GuardEntity g = front(p);
			if (g == null) {
				MoveInit.addEnergy(p, Outfit.CLOCKMAKER.skills[3].cost());
				return;
			}
			Effects.particles(level, ParticleTypes.EXPLOSION, Targets.center(g), 3, 0.3, 0);
			Effects.sound(level, g.position(), SoundEvents.BELL_BLOCK, 3f, 0.5f);
			Effects.sound(level, g.position(), SoundEvents.ANVIL_LAND, 1f, 0.8f);
			Targets.hurt(level, p, g, 120);
		}
	}
}
