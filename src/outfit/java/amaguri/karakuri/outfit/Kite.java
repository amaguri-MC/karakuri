package amaguri.karakuri.outfit;

import amaguri.karakuri.Aim;
import amaguri.karakuri.Anim;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import amaguri.karakuri.boss.BossInit;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import amaguri.karakuri.move.MoveMath;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** 凧師。空から攻める。 */
final class Kite {
	/** けんか凧で引き回されている人形。 */
	static final Map<GuardEntity, Fight> TOWED = new IdentityHashMap<>();

	private Kite() {}

	static boolean use(ServerPlayer p, int skill) {
		if (!Realms.ours(p.level())) return false;
		return switch (skill) {
			case 0 -> ride(p);
			case 1 -> eye(p);
			case 2 -> fight(p);
			default -> storm(p);
		};
	}

	// ===== 凧乗り =====

	/** 乗っている間にもう一度使うと降りる（力は減らない）。 */
	static boolean dismount(ServerPlayer p) {
		if (!Effects.has(Ride.class, p.getUUID())) return false;
		Effects.drop(Ride.class, p.getUUID());
		return true;
	}

	private static boolean ride(ServerPlayer p) {
		if (p.isPassenger() || p.isInWater() || p.getAbilities().flying) return false;
		Effects.add(new Ride(p));
		Effects.sound(p.level(), p.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.7f, 1.5f);
		Effects.sound(p.level(), p.position(), SoundEvents.LEAD_TIED, 1f, 0.9f);
		return true;
	}

	/** 大きな凧に吊られて宙を動く。動かすのは本人の画面で、ここでは重さを消して時間を計る（浮いたままでも飛行とみなされない）。 */
	private static final class Ride extends Craft {
		private static final AttributeModifier LIGHT = new AttributeModifier(Karakuri.id("kite_ride"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		private final ServerPlayer player;

		Ride(ServerPlayer p) {
			super(p, CraftMath.RIDE_TICKS);
			player = p;
			AttributeInstance a = p.getAttribute(Attributes.GRAVITY);
			if (a != null) a.addOrUpdateTransientModifier(LIGHT);
			show(CraftPayload.RIDE, p, null, duration, 1);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (p != player || p.isPassenger() || p.isInWater() || p.getAbilities().flying || BossInit.busy(p)) return false;
			p.resetFallDistance();
			// 道具を出す動きの後は、吊られた姿勢を続ける
			if (age == 12 || age == 56) Anim.play(p, Anim.SKILL, duration - age, MoveMath.RIDE_POSE);
			if (age % 26 == 13) Effects.sound(level, p.position().add(0, 2, 0), SoundEvents.PHANTOM_FLAP, 0.45f, 0.7f);
			if (age == duration - 24) Effects.sound(level, p.position(), SoundEvents.LEAD_BREAK, 1f, 0.7f);
			return true;
		}

		@Override
		void end() {
			AttributeInstance a = player.getAttribute(Attributes.GRAVITY);
			if (a != null) a.removeModifier(LIGHT.id());
			player.resetFallDistance();
			if (player.isAlive() && player.level() == world) Anim.play(player, Anim.NONE, 0, 0);
			Effects.sound(world, player.position(), SoundEvents.PHANTOM_FLAP, 0.6f, 1.4f);
			super.end();
		}
	}

	// ===== 目付け凧 =====

	private static boolean eye(ServerPlayer p) {
		Vec3 from = p.getEyePosition();
		double up = Math.max(0.6, Craft.headroom(p, from, CraftMath.EYE_HEIGHT) - 0.9);
		Effects.replace(new Eye(p, from.add(0, up, 0)), Eye.class);
		Effects.sound(p.level(), from, SoundEvents.PHANTOM_FLAP, 0.9f, 1.3f);
		Effects.sound(p.level(), from, SoundEvents.SPYGLASS_USE, 1f, 0.8f);
		return true;
	}

	static boolean marked(GuardEntity g) {
		for (Eye e : Effects.all(Eye.class)) if (e.marks.getOrDefault(g, 0) > e.age) return true;
		return false;
	}

	/** 天井近くに揚げた凧。見えている人形に印を付け、受ける傷を増やす。 */
	static final class Eye extends Craft {
		private final Vec3 at;
		/** 印の切れる age。 */
		private final Map<GuardEntity, Integer> marks = new IdentityHashMap<>();

		Eye(ServerPlayer p, Vec3 at) {
			super(p, CraftMath.EYE_TICKS);
			this.at = at;
			Vec3 ground = Craft.floorBelow(p, at, 14);
			show(CraftPayload.EYE, p, null, duration, CraftMath.EYE_RADIUS, at, ground == null ? at.add(0, -8, 0) : ground);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 10 != 0) return true;
			marks.entrySet().removeIf(e -> e.getValue() <= age || !e.getKey().isAlive() || e.getKey().isRemoved());
			boolean fresh = false;
			for (GuardEntity g : Targets.around(level, at, CraftMath.EYE_RADIUS)) {
				if (!Effects.visible(level, at, Targets.center(g), p)) continue;
				fresh |= marks.put(g, age + 30) == null;
				g.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
			}
			if (fresh) Effects.sound(level, at, SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 1.7f);
			return true;
		}

		@Override
		void end() {
			marks.clear();
			super.end();
		}
	}

	// ===== けんか凧 =====

	private static boolean fight(ServerPlayer p) {
		GuardEntity g = Targets.aimed(p, CraftMath.FIGHT_RANGE);
		if (g == null || !Craft.fair(g) || TOWED.containsKey(g)) return false;
		Effects.replace(new Fight(p, g), Fight.class);
		Effects.sound(p.level(), p.position(), SoundEvents.FISHING_BOBBER_THROW, 1f, 0.6f);
		Effects.sound(p.level(), p.position(), SoundEvents.PHANTOM_FLAP, 0.8f, 1.6f);
		return true;
	}

	/** 糸で吊り上げて自分のまわりを振り回し、照準の先へ投げる。重い相手（班長・親方）は切りつける。 */
	static final class Fight extends Craft {
		private final GuardEntity guard;
		private final boolean heavy;
		private double angle;
		private final Map<UUID, Integer> bumped = new HashMap<>();
		private int scraped = -100;
		private boolean slammed;

		Fight(ServerPlayer p, GuardEntity g) {
			super(p, g.isBoss() || g.isLeader() ? 30 : CraftMath.FIGHT_REACH + CraftMath.FIGHT_SPIN + CraftMath.FIGHT_THROW);
			guard = g;
			heavy = g.isBoss() || g.isLeader();
			show(CraftPayload.FIGHT, p, g, duration, heavy ? 1 : 0, p.getEyePosition());
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (!guard.isAlive() || guard.isRemoved() || guard.seized()) return false;
			int t = age - CraftMath.FIGHT_REACH;
			if (heavy) {
				if (t >= 0 && t % 8 == 0 && t <= 16) {
					if (t == 0) Craft.Hold.on(p, guard, CraftPayload.STAGGER, 30);
					Craft.strike(level, p, guard, CraftMath.FIGHT_SLASH, false);
					Effects.sound(level, guard.position().add(0, 1, 0), SoundEvents.SHEARS_SNIP, 1.6f, 0.7f + t * 0.02f);
				}
				return true;
			}
			if (t < 0) return true;
			if (t == 0) {
				if (guard.distanceToSqr(p) > 32 * 32) return false;
				TOWED.put(guard, this);
				guard.getNavigation().stop();
				angle = Math.atan2(guard.getZ() - p.getZ(), guard.getX() - p.getX());
				Effects.sound(level, guard.position(), SoundEvents.LEAD_TIED, 1.4f, 0.6f);
			}
			guard.resetFallDistance();
			if (t < CraftMath.FIGHT_SPIN) return spin(level, p, t);
			return fling(level, p, t - CraftMath.FIGHT_SPIN);
		}

		private boolean spin(ServerLevel level, ServerPlayer p, int t) {
			double[] o = CraftMath.orbit(angle, t);
			Vec3 to = p.position().add(o[0], o[1], o[2]), d = to.subtract(guard.position());
			double len = d.length(), max = t < 8 ? 1.4 : 1.1;
			// 動かすのは人形自身の移動なので、壁は抜けない
			guard.setDeltaMovement(len > max ? d.scale(max / len) : d);
			if (t % 9 == 0) Effects.sound(level, guard.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.6f + t * 0.012f);
			if (guard.horizontalCollision && age - scraped >= 10) {
				scraped = age;
				hurtTowed(level, p, CraftMath.FIGHT_SCRAPE);
				Effects.sound(level, guard.position(), SoundEvents.WOOD_HIT, 1.2f, 0.7f);
			}
			for (GuardEntity g : Targets.around(level, Targets.center(guard), 2.4)) {
				if (g == guard || !g.getBoundingBox().inflate(0.45).intersects(guard.getBoundingBox()) || age < bumped.getOrDefault(g.getUUID(), 0)) continue;
				bumped.put(g.getUUID(), age + 12);
				Craft.blast(level, p, g, CraftMath.FIGHT_BUMP);
				hurtTowed(level, p, CraftMath.FIGHT_SCRAPE);
				knock(g, g.position().subtract(p.position()), 0.7);
				Effects.sound(level, g.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.8f);
			}
			return guard.isAlive();
		}

		private boolean fling(ServerLevel level, ServerPlayer p, int t) {
			if (t == 0) {
				Vec3 dir = Aim.dir(p);
				guard.setDeltaMovement(dir.x * 1.5, Math.max(-0.5, dir.y * 1.3 + 0.22), dir.z * 1.5);
				guard.horizontalCollision = false;
				Effects.sound(level, guard.position(), SoundEvents.TRIDENT_THROW.value(), 1.2f, 0.8f);
				return true;
			}
			GuardEntity struck = null;
			for (GuardEntity g : Targets.around(level, Targets.center(guard), 2.6)) {
				if (g != guard && g.getBoundingBox().inflate(0.5).intersects(guard.getBoundingBox())) struck = g;
			}
			// 空気の抵抗で失速しないように、飛んでいる間は速さを保つ
			if (!guard.horizontalCollision && struck == null && !(t > 3 && guard.onGround())) {
				Vec3 v = guard.getDeltaMovement();
				guard.setDeltaMovement(v.x * 1.07, v.y, v.z * 1.07);
				return true;
			}
			slammed = true;
			hurtTowed(level, p, CraftMath.FIGHT_SLAM);
			if (struck != null) {
				Craft.blast(level, p, struck, CraftMath.FIGHT_SLAM);
				knock(struck, guard.getDeltaMovement(), 0.8);
			}
			Vec3 at = Targets.center(guard);
			Effects.particles(level, ParticleTypes.POOF, at, 14, 0.4, 0.05);
			Effects.sound(level, at, SoundEvents.ANVIL_LAND, 0.8f, 0.8f);
			Effects.sound(level, at, SoundEvents.WOOD_BREAK, 1.2f, 0.7f);
			Crates.blast(level, at, 1.6, p, CraftMath.FIGHT_SLAM);
			Targets.noise(level, at, 14);
			return false;
		}

		/** 引き回している本人への傷。盾は宙では構えられない。 */
		private void hurtTowed(ServerLevel level, ServerPlayer p, float amount) {
			Craft.blast(level, p, guard, amount);
		}

		private static void knock(GuardEntity g, Vec3 dir, double power) {
			if (g.isBoss()) return;
			Vec3 d = dir.multiply(1, 0, 1);
			if (d.lengthSqr() < 1.0e-4) return;
			d = d.normalize().scale(power * (1 - g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
			g.setDeltaMovement(d.x, 0.28, d.z);
		}

		@Override
		void end() {
			if (TOWED.remove(guard, this) && guard.isAlive()) {
				guard.resetFallDistance();
				Vec3 v = guard.getDeltaMovement();
				guard.setDeltaMovement(v.x * 0.2, Math.min(0, v.y), v.z * 0.2);
				if (slammed && world.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer p) Craft.Hold.on(p, guard, CraftPayload.STAGGER, CraftMath.STAGGER_TICKS);
			}
			super.end();
		}
	}

	// ===== 大凧の陣 =====

	private static boolean storm(ServerPlayer p) {
		if (Effects.has(Storm.class, p.getUUID())) return false;
		Effects.add(new Storm(p));
		Effects.sound(p.level(), p.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 0.9f);
		Effects.sound(p.level(), p.position(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2f, 0.7f);
		return true;
	}

	/** 凧を輪に揚げ、1つずつ人形へ突っ込ませて爆ぜさせる。 */
	private static final class Storm extends Craft {
		/** 突っ込んでいる凧。 */
		private record Fall(int at, Vec3 from, GuardEntity guard, Vec3 floor) {}

		private final Vec3 center;
		private final double height;
		private final int prop;
		private final List<Fall> falls = new ArrayList<>();
		private final Map<UUID, Integer> hits = new HashMap<>();
		private final Map<UUID, Integer> aimed = new HashMap<>();
		private int sent;

		Storm(ServerPlayer p) {
			super(p, CraftMath.STORM_CHARGE + CraftMath.STORM_KITES * CraftMath.STORM_GAP + CraftMath.DIVE_TICKS + 2);
			center = p.position();
			height = Math.max(2.2, Craft.headroom(p, center.add(0, 0.3, 0), 9) - 0.7);
			prop = show(CraftPayload.STORM, p, null, duration, height, center);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			for (Fall f : List.copyOf(falls)) {
				if (age < f.at) continue;
				falls.remove(f);
				burst(level, p, f.guard != null && f.guard.isAlive() ? Targets.center(f.guard) : f.floor);
			}
			int t = age - CraftMath.STORM_CHARGE;
			if (t == -8) Effects.sound(level, center.add(0, height, 0), SoundEvents.PHANTOM_FLAP, 1.4f, 0.6f);
			if (t < 0 || t % CraftMath.STORM_GAP != 0 || sent >= CraftMath.STORM_KITES) return true;
			Vec3 from = center.add(Craft.vec(CraftMath.perch(sent, height, age)));
			GuardEntity g = pick(level, p, from);
			Vec3 floor;
			if (g != null) {
				aimed.merge(g.getUUID(), 1, Integer::sum);
				floor = g.position().add(0, 0.4, 0);
			} else {
				double a = sent * 2.4, r = 3 + sent % 4 * 1.7;
				Vec3 to = center.add(Math.cos(a) * r, 0.5, Math.sin(a) * r);
				Vec3 down = Craft.floorBelow(p, to, 6);
				floor = down == null ? to : down.add(0, 0.2, 0);
			}
			falls.add(new Fall(age + CraftMath.DIVE_TICKS, from, g, floor));
			Craft.send(level, CraftPayload.DIVE, p, g, CraftMath.DIVE_TICKS, sent, from, floor, new Vec3(prop, 0, 0));
			Effects.sound(level, from, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.4f, 1.3f);
			sent++;
			return true;
		}

		/** まだ凧の少ない人形から順に狙う。 */
		private GuardEntity pick(ServerLevel level, ServerPlayer p, Vec3 from) {
			return Targets.around(level, center, CraftMath.STORM_RADIUS).stream()
				.filter(g -> Craft.fair(g) && aimed.getOrDefault(g.getUUID(), 0) < limit(g) && Effects.visible(level, from, Targets.center(g), p))
				.min(Comparator.comparingDouble(g -> aimed.getOrDefault(g.getUUID(), 0) * 100 + g.position().distanceTo(center))).orElse(null);
		}

		private static int limit(GuardEntity g) {
			return g.isBoss() ? CraftMath.STORM_HITS_BOSS : CraftMath.STORM_HITS;
		}

		private void burst(ServerLevel level, ServerPlayer p, Vec3 at) {
			for (GuardEntity g : Targets.around(level, at, CraftMath.STORM_BLAST)) {
				if (hits.getOrDefault(g.getUUID(), 0) >= limit(g) || !Effects.visible(level, at.add(0, 0.3, 0), Targets.center(g), p)) continue;
				hits.merge(g.getUUID(), 1, Integer::sum);
				Craft.blast(level, p, g, CraftMath.STORM_DAMAGE);
			}
			Crates.blast(level, at.add(0, 0.4, 0), CraftMath.STORM_BLAST, p, CraftMath.STORM_DAMAGE);
			Effects.sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.8f, 0.8f);
			Effects.sound(level, at, SoundEvents.BOOK_PAGE_TURN, 1.4f, 0.6f);
			Targets.noise(level, at, 18);
		}
	}
}
