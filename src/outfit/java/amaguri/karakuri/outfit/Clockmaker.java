package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.move.MoveInit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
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
	/** 前の姿を覚える長さ。時間の歯車で、最大6秒前まで戻れる。 */
	private static final int HISTORY = 121;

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
			case 2 -> haste(p);
			default -> {
				if (Effects.has(Chime.class, p.getUUID())) yield Marks.no("");
				boolean any = false;
				for (GuardEntity g : Targets.around(p.level(), p.position(), SkillMath.chimeReach(Tune.of(p)) + 6)) any |= Trick.fair(g);
				if (!any) yield Marks.no("近くに人形がいない");
				Effects.add(new Chime(p));
				yield true;
			}
		};
	}

	// ===== ゆるみネジ =====

	private static boolean loosen(ServerPlayer p) {
		Tune tune = Tune.of(p);
		ServerLevel level = p.level();
		GuardEntity g = Targets.aimed(p, SkillMath.rustRange(tune));
		if (g == null) return false;
		if (!Trick.fair(g)) return Marks.no("今は効かない");
		int before = 0;
		for (Rust r : Effects.all(Rust.class)) {
			if (r.guard != g) continue;
			before = r.stacks;
			Effects.remove(r);
		}
		int stacks = Math.min(OutfitMath.RUST_MAX, before + 1);
		Rust rust = new Rust(p, g, stacks);
		Effects.add(rust);
		Marks.put(g, Mark.RUST, stacks, rust.duration, p);
		Vec3 at = Targets.center(g);
		// 重ねるほど高く鳴る
		Effects.sound(level, at, SoundEvents.LEVER_CLICK, 2f, 0.6f + 0.35f * stacks);
		Effects.sound(level, at, SoundEvents.SPYGLASS_USE, 1.6f, 0.7f + 0.3f * stacks);
		Effects.sound(level, at, SoundEvents.IRON_TRAPDOOR_OPEN, 0.9f, 1.1f + 0.3f * stacks);
		if (stacks == OutfitMath.RUST_MAX && before < stacks) {
			// 3本目で部品が弾け飛び、崩れる
			Effects.sound(level, at, SoundEvents.CHAIN_BREAK, 2f, 0.7f);
			Effects.sound(level, at, SoundEvents.ANVIL_LAND, 0.7f, 1.6f);
			Trick.hit(level, p, g, SkillMath.rustBurst(tune, g.isBoss()));
			g.topple();
		}
		return true;
	}

	/** ゆるみネジ。重ねた本数だけ、体のまわりにネジが浮く。 */
	static final class Rust extends Effect {
		final GuardEntity guard;
		final int stacks;
		private final ServerLevel level;
		private final int id;

		Rust(ServerPlayer p, GuardEntity guard, int stacks) {
			super(p, SkillMath.rustTicks(Tune.of(p)));
			this.guard = guard;
			this.stacks = stacks;
			level = p.level();
			id = Trick.show(level, TrickPayload.SCREW, guard.getId(), duration, p.getEyePosition().add(0, -0.4, 0), 0, Math.max(0.5, guard.getBbWidth()), stacks);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 20 == 0) Effects.sound(level, guard.position(), SoundEvents.CHAIN_STEP, 0.5f, 1.2f + 0.2f * stacks);
			return guard.isAlive() && !guard.isRemoved();
		}

		@Override
		void end() {
			Trick.end(level, id, 1);
			if (age >= duration) Marks.clear(guard, Mark.RUST);
		}
	}

	// ===== 巻き戻し =====

	/** 戻り先がふさがっていれば不発。体力は今と前の多い方へ戻り、両方の場所から時の波が広がる。 */
	private static boolean rewind(ServerPlayer p) {
		if (p.isPassenger()) return Marks.no("ここでは使えない");
		ServerLevel level = p.level();
		Deque<Snap> past = PAST.get(p.getUUID());
		Tune tune = Tune.of(p);
		int back = SkillMath.rewindTicks(tune);
		if (past == null || past.size() <= back) return Marks.no("まだ戻れる時がない");
		java.util.List<Snap> all = new java.util.ArrayList<>(past);
		int first = all.size() - 1 - back;
		Snap s = all.get(first);
		if (!s.dim.equals(level.dimension()) || !Shadow.fits(p, s.pos)) return Marks.no("戻り先がふさがっている");
		Vec3 from = p.position();
		if (!p.teleportTo(level, s.pos.x, s.pos.y, s.pos.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) return Marks.no("戻れなかった");
		p.setHealth(Math.min(p.getMaxHealth(), Math.max(p.getHealth(), s.health) + SkillMath.rewindHeal(tune)));
		p.resetFallDistance();
		// 通って来た道に、逆回しの残像を並べる
		for (int i = 0; i < 7; i++) {
			Snap g = all.get(first + (back * (i + 1)) / 8);
			Trick.show(level, TrickPayload.GHOST, p.getId(), 26, g.pos, p.getYRot(), 1, i);
		}
		past.clear();
		double wave = SkillMath.rewindWave(tune);
		int hits = 0;
		java.util.Set<GuardEntity> once = new java.util.HashSet<>();
		for (Vec3 at : new Vec3[] {from, s.pos}) {
			Trick.show(level, TrickPayload.REWIND, p.getId(), 30, at, p.getYRot(), wave, at == from ? 0 : 1);
			for (GuardEntity g : Targets.around(level, at.add(0, 1, 0), wave)) {
				if (!Trick.fair(g) || !once.add(g) || !Effects.visible(level, at.add(0, 1.2, 0), Targets.center(g), p)) continue;
				Trick.sly(level, p, g, SkillMath.rewindHurt(tune, g.isBoss()));
				if (g.isAlive()) g.drowse(SkillMath.REWIND_DAZE);
				hits++;
			}
		}
		Marks.good(p, hits > 0 ? "時の波が命中 " + hits + "体" : "巻き戻した");
		Effects.sound(level, s.pos, SoundEvents.BELL_RESONATE, 1.6f, 1.8f);
		Effects.sound(level, s.pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2f, 1.5f);
		Effects.sound(level, from, SoundEvents.BEACON_DEACTIVATE, 1.2f, 1.6f);
		return true;
	}

	// ===== 早回し =====

	private static boolean haste(ServerPlayer p) {
		Effects.drop(Haste.class, p.getUUID());
		Haste h = new Haste(p);
		Effects.add(h);
		Marks.good(p, h.players.size() > 1 ? "早回し " + h.players.size() + "人" : "早回し");
		Effects.sound(p.level(), p.position(), SoundEvents.SPYGLASS_USE, 2f, 0.6f);
		Effects.sound(p.level(), p.position(), SoundEvents.GRINDSTONE_USE, 0.9f, 1.8f);
		Effects.sound(p.level(), p.position(), SoundEvents.BREEZE_WHIRL, 1f, 1.5f);
		return true;
	}

	/** 早回し。攻撃と足が速くなる。そばの仲間にも掛かる。 */
	private static final class Haste extends Effect {
		private final java.util.List<ServerPlayer> players = new java.util.ArrayList<>();
		private final java.util.List<Integer> ids = new java.util.ArrayList<>();
		private final ServerLevel level;

		Haste(ServerPlayer p) {
			super(p, SkillMath.hasteTicks(Tune.of(p)));
			level = p.level();
			double share = SkillMath.hasteShare(tune);
			for (ServerPlayer q : p.level().players()) {
				if (q != p && (!q.isAlive() || q.isSpectator() || q.distanceToSqr(p) > share * share)) continue;
				players.add(q);
				set(q, Attributes.ATTACK_SPEED, SkillMath.hasteAttack(tune));
				set(q, Attributes.MOVEMENT_SPEED, SkillMath.hasteMove(tune));
				ids.add(Trick.show(level, TrickPayload.HASTE, q.getId(), duration, q.position(), q.getYRot(), 1, 0));
			}
		}

		private static void set(ServerPlayer p, Holder<Attribute> attribute, double add) {
			AttributeInstance a = p.getAttribute(attribute);
			if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("haste"), add,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 10 == 0) Effects.sound(level, p.position(), SoundEvents.LEVER_CLICK, 0.35f, age % 20 == 0 ? 1.9f : 1.6f);
			return true;
		}

		@Override
		void end() {
			for (Holder<Attribute> attribute : java.util.List.of(Attributes.ATTACK_SPEED, Attributes.MOVEMENT_SPEED)) {
				for (ServerPlayer q : players) {
					AttributeInstance a = q.getAttribute(attribute);
					if (a != null) a.removeModifier(Karakuri.id("haste"));
				}
			}
			for (int id : ids) Trick.end(level, id, 1);
			for (ServerPlayer q : players) if (q.level() == level) Effects.sound(level, q.position(), SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.6f);
		}
	}

	// ===== 十二時の鐘 =====

	/** 正面でいちばん近い人形。 */
	private static GuardEntity front(ServerPlayer p) {
		double reach = SkillMath.chimeReach(Tune.of(p));
		GuardEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (GuardEntity g : Targets.around(p.level(), p.getEyePosition(), reach + 3)) {
			double sq = Targets.center(g).distanceToSqr(p.getEyePosition());
			if (sq < bestSq && Trick.fair(g) && OutfitMath.inFront(p.getEyePosition(), amaguri.karakuri.Aim.dir(p), Targets.center(g), reach + g.getBbWidth() / 2)
				&& p.hasLineOfSight(g)) {
				best = g;
				bestSq = sq;
			}
		}
		return best;
	}

	/** 1.2秒ためて大鐘を落とす。正面の1体に渾身の一撃、まわりにも響いて崩れる。誰にも当たらなければ力は戻る。 */
	private static final class Chime extends Effect {
		private final int cost;
		private final ServerLevel level;
		private final int id;

		Chime(ServerPlayer p) {
			super(p, SkillMath.CHIME_CHARGE);
			cost = Loadout.cost(p, Outfit.CLOCKMAKER.skills[3]);
			level = p.level();
			id = Trick.show(level, TrickPayload.CHIME, p.getId(), duration, p.position(), p.getYRot(), 1, 0);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			// 針が12へ向かって刻む。だんだん速く
			if (age == 1 || age == 7 || age == 12 || age == 16 || age == 19 || age == 21 || age == 23) Effects.sound(level, p.position(), SoundEvents.LEVER_CLICK, 1.6f, 0.7f + age * 0.05f);
			return true;
		}

		@Override
		void end() {
			Trick.end(level, id, 0);
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			GuardEntity main = front(p);
			Vec3 ahead = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(3));
			Vec3 at = main != null ? main.position() : ahead;
			Vec3 floor = Trick.floor(level, at, 4, p);
			if (floor != null) at = floor;
			double wave = SkillMath.chimeWave(tune);
			Trick.show(level, TrickPayload.TOLL, p.getId(), 34, at, p.getYRot(), wave, main != null && main.isBoss() ? 1 : 0);
			Effects.sound(level, at, SoundEvents.BELL_BLOCK, 4f, 0.5f);
			Effects.sound(level, at, SoundEvents.BELL_RESONATE, 3f, 0.6f);
			Effects.sound(level, at, SoundEvents.ANVIL_LAND, 1.6f, 0.5f);
			Effects.sound(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.7f);
			int hits = 0;
			for (GuardEntity g : Targets.around(level, at.add(0, 1, 0), wave + 1)) {
				if (g != main && (!Trick.fair(g) || !Effects.visible(level, at.add(0, 1.5, 0), Targets.center(g), p))) continue;
				Trick.hit(level, p, g, tune.hit(g == main ? SkillMath.CHIME_HIT : SkillMath.CHIME_WAVE, g.isBoss()));
				hits++;
				if (!g.isAlive()) continue;
				g.topple();
				g.drowse(g.isBoss() ? SkillMath.chimeDaze(tune) / 2 : SkillMath.chimeDaze(tune));
			}
			if (hits == 0) {
				MoveInit.addEnergy(p, cost);
				Marks.miss(p, "鐘は空を打った（力は戻った）");
				return;
			}
			amaguri.karakuri.loot.Crates.blast(level, at.add(0, 1, 0), wave, p, SkillMath.CHIME_WAVE);
			Targets.noise(level, at, 28);
			Marks.good(p, "鐘が命中 " + hits + "体");
		}
	}
}
