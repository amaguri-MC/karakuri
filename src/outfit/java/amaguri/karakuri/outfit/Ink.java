package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 墨師。目をふさぎ、墨に紛れて、描いた物に戦わせる。 */
final class Ink {
	private Ink() {}

	static boolean use(ServerPlayer p, int skill) {
		if (!Realms.ours(p.level())) return Marks.no("ここでは使えない");
		return switch (skill) {
			case 0 -> dive(p);
			case 1 -> hound(p);
			case 2 -> splash(p);
			default -> dragon(p);
		};
	}

	// ===== 墨潜り =====

	private static boolean dive(ServerPlayer p) {
		// 潜っている時にもう一度使うと浮き上がる（力は減らない）
		if (Effects.has(Dive.class, p.getUUID())) {
			Effects.drop(Dive.class, p.getUUID());
			return Marks.no("");
		}
		if (p.isPassenger() || Trick.floor(p.level(), p.position(), 1.2, p) == null) return Marks.no("足元に床がない");
		long now = p.level().getGameTime();
		if (Craft.STEALTH.room(p.getUUID(), now) < 40) return Marks.no("隠れ続けすぎた");
		Effects.add(new Dive(p, Craft.STEALTH.grant(p.getUUID(), now, SkillMath.diveTicks(Tune.of(p)))));
		Effects.sound(p.level(), p.position(), SoundEvents.BUCKET_FILL, 0.5f, 0.6f);
		return true;
	}

	static boolean submerged(UUID id) {
		return Effects.has(Dive.class, id);
	}

	/** 攻撃などで浮き上がる。 */
	static void surface(UUID id) {
		Effects.drop(Dive.class, id);
	}

	/**
	 * 墨潜り。体の大きさも当たりもそのままなので、壁は抜けない。姿と足音が消え、速くなるだけ。
	 * 跳ぶ・攻撃する・傷を受けると浮き上がる。
	 */
	private static final class Dive extends Effect {
		private final ServerPlayer player;
		private final ServerLevel level;
		private final int id;
		private float health;
		private double floor;
		private int air;
		private boolean cut = true;

		Dive(ServerPlayer p, int ticks) {
			super(p, ticks);
			player = p;
			level = p.level();
			health = p.getHealth();
			floor = p.getY();
			set(p, Attributes.MOVEMENT_SPEED, SkillMath.diveSpeed(tune), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			set(p, Attributes.STEP_HEIGHT, 0.5, AttributeModifier.Operation.ADD_VALUE);
			id = Trick.show(level, TrickPayload.DIVE, p.getId(), duration, p.position(), p.getYRot(), 1, 0);
		}

		private static void set(ServerPlayer p, Holder<Attribute> attribute, double add, AttributeModifier.Operation how) {
			AttributeInstance a = p.getAttribute(attribute);
			if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("ink_dive"), add, how));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (p.getHealth() < health - 0.01f || p.isPassenger()) return false;
			health = p.getHealth();
			if (p.onGround()) {
				air = 0;
				floor = p.getY();
			} else if (++air > 12 || air > 2 && p.getY() > floor + 0.45) {
				return false;
			}
			if (age % 14 == 0) Effects.sound(level, p.position(), SoundEvents.BUBBLE_POP, 0.25f, 0.6f);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			cut = false;
		}

		/** 浮き上がりざまの墨しぶきで、すぐそばの人形の目がふさがる。 */
		@Override
		void end() {
			for (Holder<Attribute> attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.STEP_HEIGHT)) {
				AttributeInstance a = player.getAttribute(attribute);
				if (a != null) a.removeModifier(Karakuri.id("ink_dive"));
			}
			Craft.STEALTH.cut(owner, level.getGameTime());
			boolean here = !player.hasDisconnected() && player.isAlive() && player.level() == level;
			Trick.end(level, id, here ? 1 : 0);
			if (!here) return;
			Vec3 at = player.position().add(0, 1, 0);
			for (GuardEntity g : Targets.around(level, at, SkillMath.diveSplash(tune))) {
				if (Trick.fair(g) && Effects.visible(level, at, Targets.center(g), player)) blind(player, g, Math.round(tune.hit(InkMath.SURFACE_BLIND)));
			}
			Effects.sound(level, at, SoundEvents.BUCKET_EMPTY, 0.5f, cut ? 0.9f : 0.7f);
		}
	}

	// ===== 筆の獣 =====

	private static boolean hound(ServerPlayer p) {
		boolean any = false;
		for (GuardEntity g : Targets.around(p.level(), p.position(), SkillMath.houndRange(Tune.of(p)))) any |= Trick.fair(g);
		if (!any || Trick.floor(p.level(), p.position(), 2, p) == null) return Marks.no(any ? "足元に床がない" : "近くに人形がいない");
		surface(p.getUUID());
		Effects.replace(new Hound(p), Hound.class);
		Effects.sound(p.level(), p.position(), SoundEvents.BRUSH_GENERIC, 1.4f, 0.7f);
		return true;
	}

	/** 墨の犬。床を走り、いちばん近い人形に噛みつく。噛まれた人形は足が鈍る。 */
	private static final class Hound extends Effect {
		private static final double HALF = 0.32, TALL = 0.8;
		private final ServerLevel level;
		private final int id;
		private Vec3 pos;
		private double fall;
		private float yaw;
		private GuardEntity target;
		private GuardEntity held;
		private int cool;
		private int bite;
		private double mark = Double.MAX_VALUE;
		private final Set<UUID> lost = new HashSet<>();

		Hound(ServerPlayer p) {
			super(p, SkillMath.houndTicks(Tune.of(p)));
			level = p.level();
			yaw = p.getYRot();
			Vec3 front = Vec3.directionFromRotation(0, yaw);
			pos = p.position().add(front.scale(1.2));
			if (!level.noCollision(box(pos)) || !Effects.visible(level, p.getEyePosition(), pos.add(0, 0.5, 0), p)) pos = p.position();
			id = Trick.show(level, TrickPayload.HOUND, p.getId(), duration, pos, yaw, 1, 0);
		}

		private static AABB box(Vec3 at) {
			return new AABB(at.x - HALF, at.y + 0.01, at.z - HALF, at.x + HALF, at.y + TALL, at.z + HALF);
		}

		private void pick(ServerPlayer p) {
			target = null;
			double best = Double.MAX_VALUE, leash = Math.max(32, SkillMath.houndRange(tune) + 6);
			for (GuardEntity g : Targets.around(level, pos, SkillMath.houndRange(tune))) {
				if (!Trick.fair(g) || g.onCeiling() || lost.contains(g.getUUID()) || p.distanceToSqr(g) > leash * leash) continue;
				double d = g.position().distanceToSqr(pos);
				// 見えない相手は後回し
				if (!Effects.visible(level, pos.add(0, 0.6, 0), Targets.center(g), p)) d += 400;
				if (d < best) {
					best = d;
					target = g;
				}
			}
			mark = Double.MAX_VALUE;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			// 描き上がるまで
			if (age <= InkMath.HOUND_DRAW) return true;
			if (cool > 0) cool--;
			if (bite > 0) bite--;
			if (target == null ? age % 10 == 0 : !Trick.fair(target) || target.onCeiling()) pick(p);
			Vec3 goal = target != null ? target.position() : p.position();
			Vec3 d = goal.subtract(pos);
			double flat = d.horizontalDistance(), reach = target != null ? 0.75 + target.getBbWidth() / 2 : 2.2;
			if (flat > 0.05) yaw = Trick.yaw(d);
			boolean near = flat <= reach && Math.abs(d.y) < 1.8;
			Vec3 before = pos;
			step(near ? Vec3.ZERO : new Vec3(d.x / Math.max(flat, 1.0e-4), 0, d.z / Math.max(flat, 1.0e-4)).scale(Math.min(InkMath.HOUND_SPEED, flat)));
			if (near && target != null && cool == 0) snap(p);
			if (age % 20 == 0 && !near) {
				// 進めない時は、持ち主の足元へ描き直す。届かない相手はあきらめる
				double left = goal.distanceTo(pos);
				if (left > mark - 1.2) {
					if (target != null) lost.add(target.getUUID());
					target = null;
					if (p.onGround()) pos = p.position();
					Effects.particles(level, ParticleTypes.SQUID_INK, pos.add(0, 0.4, 0), 10, 0.3, 0.02);
					pick(p);
				} else {
					mark = left;
				}
			}
			Trick.move(level, id, pos, yaw, bite > 0 ? 2 : pos.subtract(before).horizontalDistance() > 0.05 ? 1 : 0);
			return true;
		}

		/** 段差1までを上がり、床へ落ちる。壁にはめり込まない。 */
		private void step(Vec3 go) {
			AABB box = box(pos);
			Vec3 moved = Entity.collideBoundingBox((Entity) null, go, box, level, List.of());
			if (go.lengthSqr() > 1.0e-6 && moved.lengthSqr() < go.lengthSqr() * 0.8) {
				Vec3 up = Entity.collideBoundingBox((Entity) null, new Vec3(0, 1.05, 0), box, level, List.of());
				Vec3 over = Entity.collideBoundingBox((Entity) null, go, box.move(up), level, List.of());
				if (over.lengthSqr() > moved.lengthSqr() + 1.0e-4) {
					moved = over.add(up);
					fall = 0;
				}
			}
			box = box.move(moved);
			fall = Math.min(0.9, fall + 0.08);
			Vec3 down = Entity.collideBoundingBox((Entity) null, new Vec3(0, -fall - (moved.y > 0 ? 1.05 : 0), 0), box, level, List.of());
			if (down.y > -fall + 1.0e-4) fall = 0;
			pos = pos.add(moved).add(0, down.y, 0);
		}

		private void snap(ServerPlayer p) {
			cool = InkMath.HOUND_BITE_EVERY;
			bite = 7;
			hold(target);
			Marks.put(target, Mark.SLOW, 1, InkMath.HOUND_BITE_EVERY * 2, null);
			Vec3 at = Targets.center(target);
			Trick.sly(level, p, target, tune.hit(InkMath.HOUND_BITE, target.isBoss()));
			Effects.particles(level, ParticleTypes.SQUID_INK, at, 6, 0.2, 0.03);
			Effects.sound(level, at, SoundEvents.WOLF_SHAKE, 0.7f, 1.3f);
			Effects.sound(level, at, SoundEvents.WOOD_HIT, 0.8f, 0.7f);
		}

		private void hold(GuardEntity g) {
			if (held == g) return;
			let();
			held = g;
			AttributeInstance speed = g.getAttribute(Attributes.MOVEMENT_SPEED);
			// 実速度は属性の2乗に比例する。親方は自分で効きを65%までに抑える
			if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(Karakuri.id("ink_hound"),
				Math.sqrt(SkillMath.houndSlow(tune)) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}

		private void let() {
			if (held == null) return;
			AttributeInstance speed = held.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) speed.removeModifier(Karakuri.id("ink_hound"));
			held = null;
		}

		@Override
		void end() {
			let();
			Trick.end(level, id, 1);
		}
	}

	// ===== 塗りつぶし =====

	private static boolean splash(ServerPlayer p) {
		surface(p.getUUID());
		Effects.add(new Glob(p));
		Effects.sound(p.level(), p.position(), SoundEvents.SNOWBALL_THROW, 0.7f, 0.6f);
		return true;
	}

	/** 目をふさがれた人形の、威力の歯車で付くおまけの脆さ。 */
	static float frailty(Entity guard, boolean boss) {
		for (Blind b : Effects.all(Blind.class)) if (b.guard == guard) return (float) SkillMath.frail(b.tune, 0.25, boss);
		return 1;
	}

	static boolean blinded(Entity guard) {
		for (Blind b : Effects.all(Blind.class)) if (b.guard == guard) return true;
		return false;
	}

	/** 目をふさぐ。親方は、しばらく動きが鈍るだけ。 */
	static void blind(ServerPlayer p, GuardEntity g, int ticks) {
		if (g.isBoss()) {
			g.drowse(InkMath.blindTicks(ticks, true, false));
			return;
		}
		int length = InkMath.blindTicks(ticks, false, g.isLeader());
		for (Blind b : Effects.all(Blind.class)) {
			if (b.guard != g) continue;
			if (b.duration - b.age >= length) return;
			Effects.remove(b);
		}
		// 30秒のうち24秒まで。ずっとふさいではおけない
		length = Craft.DARK.grant(g.getUUID(), g.level().getGameTime(), length);
		if (length < 5) return;
		Effects.add(new Blind(p, g, length));
		Marks.put(g, Mark.INK, 1, length, p);
	}

	private static final class Blind extends Effect {
		final GuardEntity guard;
		private final ServerLevel level;
		private final int id;

		Blind(ServerPlayer p, GuardEntity guard, int ticks) {
			super(p, ticks);
			this.guard = guard;
			level = p.level();
			id = Trick.show(level, TrickPayload.BLIND, guard.getId(), ticks, guard.position(), 0, guard.getBbWidth(), 0);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			return guard.isAlive() && guard.level() == level;
		}

		@Override
		void end() {
			Marks.clear(guard, Mark.INK);
			Trick.end(level, id, 1);
		}
	}

	/** 墨つぶて。放物線で飛び、当たった所でまわりの人形の目をふさぐ。 */
	private static final class Glob extends Effect {
		private final ServerLevel level;
		private final int id;
		private Vec3 pos;
		private Vec3 vel;
		private boolean burst;

		Glob(ServerPlayer p) {
			super(p, 40);
			level = p.level();
			vel = amaguri.karakuri.Aim.dir(p).scale(1.35);
			pos = p.getEyePosition().add(0, -0.25, 0);
			id = Trick.show(level, TrickPayload.GLOB, p.getId(), duration, pos, Trick.yaw(vel), SkillMath.splashRadius(tune), 0);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			Vec3 next = pos.add(vel);
			BlockHitResult hit = Trick.clip(level, pos, next, p);
			boolean wall = hit.getType() != HitResult.Type.MISS;
			if (wall) next = hit.getLocation();
			Vec3 step = next.subtract(pos);
			double len = step.length();
			GuardEntity struck = null;
			double first = Double.MAX_VALUE;
			if (len > 1.0e-4) for (GuardEntity g : Targets.around(level, pos, len + 4)) {
				double d = OutfitMath.aimDistance(pos, step.scale(1 / len), Targets.center(g), len, 0.4 + g.getBbWidth() / 2);
				if (d >= 0 && d < first && Trick.fair(g)) {
					first = d;
					struck = g;
				}
			}
			pos = struck != null ? pos.add(step.scale(first / len)) : next;
			if (struck != null || wall || age >= duration - 1) {
				// 床や壁なら、その面に墨が残る
				int face = struck == null && wall ? 1 + hit.getDirection().get3DDataValue() : 0;
				Trick.move(level, id, pos, 0, face);
				open(p, struck, struck == null && wall ? Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()).scale(0.2) : Vec3.ZERO);
				return false;
			}
			vel = vel.add(0, -0.045, 0);
			Trick.move(level, id, pos, Trick.yaw(vel), 0);
			return true;
		}

		private void open(ServerPlayer p, GuardEntity struck, Vec3 off) {
			burst = true;
			int hits = struck != null ? 1 : 0;
			Vec3 at = pos.add(off);
			int ticks = SkillMath.blindTicks(tune);
			if (struck != null) blind(p, struck, ticks);
			for (GuardEntity g : Targets.around(level, at, SkillMath.splashRadius(tune))) {
				if (g != struck && Trick.fair(g) && Effects.visible(level, at, Targets.center(g), p)) {
					blind(p, g, ticks);
					hits++;
				}
			}
			if (hits == 0) Marks.miss(p, "誰にもかからなかった");
			Effects.particles(level, ParticleTypes.SQUID_INK, at, 14, 0.4, 0.06);
			Effects.sound(level, at, SoundEvents.SLIME_BLOCK_BREAK, 1.2f, 0.6f);
			Effects.sound(level, at, SoundEvents.BUCKET_EMPTY, 0.6f, 1.2f);
		}

		@Override
		void end() {
			Trick.end(level, id, burst ? 1 : 0);
		}
	}

	// ===== 昇り龍 =====

	private static boolean dragon(ServerPlayer p) {
		if (Effects.has(Dragon.class, p.getUUID())) return Marks.no("まだ続いている");
		surface(p.getUUID());
		Effects.add(new Dragon(p));
		Effects.sound(p.level(), p.position(), SoundEvents.BRUSH_GENERIC, 1.6f, 0.5f);
		return true;
	}

	/** 昇り龍。0.6秒で描き、照準の先へまっすぐ駆け、突き当たりで天井へ昇る。壁は抜けない。 */
	private static final class Dragon extends Effect {
		private final ServerLevel level;
		private final int well;
		private int id = -1;
		private Vec3 from;
		private Vec3 dir;
		private double length;
		private double rise;
		private double gone;
		private final Set<UUID> hit = new HashSet<>();

		Dragon(ServerPlayer p) {
			super(p, 200);
			level = p.level();
			well = Trick.show(level, TrickPayload.WELL, p.getId(), InkMath.DRAGON_DRAW, p.position(), p.getYRot(), 1, 0);
		}

		private Vec3 at(double s) {
			return s <= length ? from.add(dir.scale(s)) : from.add(dir.scale(length)).add(0, s - length, 0);
		}

		private void launch(ServerPlayer p) {
			dir = amaguri.karakuri.Aim.dir(p);
			from = p.getEyePosition().add(0, -0.3, 0);
			double range = SkillMath.dragonRange(tune);
			BlockHitResult wall = Trick.clip(level, from, from.add(dir.scale(range)), p);
			length = Math.max(0.5, wall.getType() == HitResult.Type.MISS ? range : wall.getLocation().distanceTo(from) - 0.8);
			Vec3 end = at(length);
			BlockHitResult roof = Trick.clip(level, end, end.add(0, InkMath.DRAGON_RISE, 0), p);
			rise = roof.getType() == HitResult.Type.MISS ? InkMath.DRAGON_RISE : Math.max(0, roof.getLocation().y - end.y - 0.4);
			id = Trick.show(level, TrickPayload.DRAGON, p.getId(), (int) Math.ceil((length + rise) / InkMath.DRAGON_SPEED), from, Trick.yaw(dir), length,
				InkMath.packDragon(Math.asin(Math.max(-1, Math.min(1, dir.y))), rise, SkillMath.dragonWidth(tune) / InkMath.DRAGON_WIDTH));
			Effects.sound(level, from, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.6f, 0.6f);
			Effects.sound(level, from, SoundEvents.ENDER_DRAGON_FLAP, 1.6f, 0.7f);
			Targets.noise(level, from, InkMath.DRAGON_NOISE);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age < InkMath.DRAGON_DRAW) return true;
			if (age == InkMath.DRAGON_DRAW) launch(p);
			double next = Math.min(length + rise, gone + InkMath.DRAGON_SPEED);
			// 曲がり角をまたぐ時は、角までと角からの2本で見る
			if (gone < length && next > length) {
				bite(p, at(gone), at(length));
				bite(p, at(length), at(next));
			} else {
				bite(p, at(gone), at(next));
			}
			gone = next;
			if (gone < length + rise - 1.0e-6) return true;
			if (hit.isEmpty()) Marks.miss(p, "龍は誰にも当たらなかった");
			Vec3 top = at(gone);
			Effects.particles(level, ParticleTypes.SQUID_INK, top, 40, 1.2, 0.08);
			Effects.sound(level, top, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4f, 0.5f);
			return false;
		}

		private void bite(ServerPlayer p, Vec3 a, Vec3 b) {
			if (age % 2 == 0) Crates.blast(level, b, SkillMath.dragonWidth(tune) + 0.2, p, tune.hit(InkMath.DRAGON_DAMAGE));
			for (GuardEntity g : Targets.around(level, b, SkillMath.dragonWidth(tune) + 5)) {
				Vec3 c = Targets.center(g);
				double w = SkillMath.dragonWidth(tune) + g.getBbWidth() / 2;
				if (hit.contains(g.getUUID()) || !Trick.fair(g) || InkMath.away(a, b, g.getY(), g.getY() + g.getBbHeight(), c.x, c.z) > w) continue;
				if (!Effects.visible(level, b, c, p) && !Effects.visible(level, a, c, p)) continue;
				hit.add(g.getUUID());
				// 目をふさいでから当てるので、残った人形も誰の仕業か分からない
				blind(p, g, SkillMath.dragonBlind(tune));
				Trick.hit(level, p, g, tune.hit(InkMath.DRAGON_DAMAGE, g.isBoss()));
				Effects.sound(level, c, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.6f);
			}
		}

		@Override
		void end() {
			Trick.end(level, well, 0);
			// 飛び終えた龍は、尾が抜け切るまで画面側で描く
			if (id >= 0 && gone < length + rise - 1.0e-6) Trick.end(level, id, 0);
		}
	}
}
