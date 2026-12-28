package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 時間をかけて進む玉: 喧嘩独楽（床を回って跳ね返る）と折り鶴（追いかける）。実体は置かず、場所だけ画面へ送る。 */
final class Flyers {
	private static final int VANISH = 0, WALL = 1, HIT = 2;
	private static final double STEP_UP = 0.65;

	private abstract static class Flyer {
		final int id = Arts.id();
		final UUID owner;
		final ResourceKey<Level> level;
		final Weapon weapon;
		Vec3 pos, vel;
		GuardEntity target;
		int age;
		boolean floor;

		Flyer(ServerPlayer p, Weapon weapon, Vec3 pos, Vec3 vel) {
			this.owner = p.getUUID();
			this.level = p.level().dimension();
			this.weapon = weapon;
			this.pos = pos;
			this.vel = vel;
		}

		/** 1tick。終わったら終わり方、続くなら -1。 */
		abstract int step(ServerPlayer p, ServerLevel level);

		void show(ServerLevel level) {
			Arts.send(level, pos, weapon, ArtPayload.FLY, id, floor ? 1 : 0, 0, pos, vel);
		}

		void end(ServerLevel level, int how) {
			Arts.send(level, pos, weapon, ArtPayload.FLY_END, id, how, 0, pos, vel);
		}

		boolean lost() {
			return target != null && (!target.isAlive() || target.isRemoved() || target.seized());
		}
	}

	private static final List<Flyer> ALL = new ArrayList<>();
	/** 鶴を左右交互に放つ。 */
	private static boolean flip;

	private Flyers() {}

	static void launch(ServerPlayer p, Weapon w, Vec3 from, Vec3 look) {
		Flyer f;
		if (w == Weapon.KENKA) {
			int own = 0;
			Flyer oldest = null;
			for (Flyer o : ALL) if (o instanceof Top && o.owner.equals(p.getUUID()) && own++ == 0) oldest = o;
			if (own >= GunRules.TOP_MAX) {
				ALL.remove(oldest);
				oldest.end(p.level(), VANISH);
			}
			f = new Top(p, from, look.scale(1.5));
		} else {
			GuardEntity prey = prey(p, from, look, w.range, GunRules.CRANE_LOOK);
			flip = !flip;
			// 相手がいれば横へふくらませて放ち、弧を描いて寄せる
			Vec3 dir = prey == null || from.distanceToSqr(Combat.center(prey)) < 16 ? look : look.yRot((float) Math.toRadians(flip ? 14 : -14));
			f = new Crane(p, from, dir.scale(GunRules.CRANE_SPEED), prey);
		}
		ALL.add(f);
		f.show(p.level());
	}

	private static BlockHitResult clip(ServerPlayer p, Vec3 a, Vec3 b) {
		return p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
	}

	/** 向きから degrees 以内で、一番まっすぐ狙っている人形。見えない相手は選ばない。 */
	private static GuardEntity prey(ServerPlayer p, Vec3 from, Vec3 look, double range, double degrees) {
		GuardEntity best = null;
		double bestDot = Math.cos(Math.toRadians(degrees));
		for (GuardEntity g : Combat.guards(p.level(), new AABB(from, from).inflate(range))) {
			// 大きい相手は、照準に近い所で比べる
			double dist = Math.sqrt(g.getBoundingBox().distanceToSqr(from));
			Vec3 to = Beams.nearest(g.getBoundingBox(), from.add(look.scale(dist + g.getBbWidth() / 2))).subtract(from);
			if (dist > range || to.lengthSqr() < 1.0e-6) continue;
			double dot = to.normalize().dot(look);
			if (dot > bestDot && Combat.clear(p, from, Combat.center(g))) {
				best = g;
				bestDot = dot;
			}
		}
		return best;
	}

	/** a から b までに触れる一番手前の人形と、触れた場所。 */
	private record Touch(GuardEntity guard, Vec3 at) {}

	private static Touch touch(ServerLevel level, Vec3 a, Vec3 b, double fat, java.util.function.Predicate<GuardEntity> ok) {
		Touch best = null;
		double bestSq = Double.MAX_VALUE;
		for (GuardEntity g : Combat.guards(level, new AABB(a, b).inflate(fat + 1))) {
			if (!ok.test(g)) continue;
			AABB box = g.getBoundingBox().inflate(fat);
			Vec3 at = box.contains(a) ? a : box.clip(a, b).orElse(null);
			if (at != null && at.distanceToSqr(a) < bestSq) {
				best = new Touch(g, at);
				bestSq = at.distanceToSqr(a);
			}
		}
		return best;
	}

	// ===== 折り鶴 =====

	private static final class Crane extends Flyer {
		Crane(ServerPlayer p, Vec3 pos, Vec3 vel, GuardEntity target) {
			super(p, Weapon.ORIZURU, pos, vel);
			this.target = target;
		}

		@Override
		int step(ServerPlayer p, ServerLevel level) {
			if (age * GunRules.CRANE_SPEED > weapon.range * 1.25) return VANISH;
			// 見失ったら、向いている先の近い相手へ移る
			if (lost()) target = prey(p, pos, vel.normalize(), 12, 70);
			if (target != null) {
				Vec3 want = Beams.nearest(target.getBoundingBox(), Combat.center(target)).subtract(pos);
				// 近いほどよく曲がるので、回り続けない
				vel = GunRules.steer(vel, want, GunRules.CRANE_TURN + age * 1.5 + (want.lengthSqr() < 9 ? 25 : 0));
			}
			Vec3 next = pos.add(vel);
			BlockHitResult wall = clip(p, pos, next);
			boolean blocked = wall.getType() != HitResult.Type.MISS;
			if (blocked) next = wall.getLocation();
			Touch t = touch(level, pos, next, 0.28, g -> true);
			if (t != null) {
				pos = t.at;
				Combat.strike(p, t.guard, Combat.gun(p, weapon.damage), false, t.at);
				Combat.ping(p, 1.7f);
				Combat.sound(level, pos, SoundEvents.BOOK_PAGE_TURN, 0.9f, 1.7f);
				Combat.sound(level, pos, SoundEvents.BAMBOO_WOOD_HIT, 0.5f, 1.8f);
				return HIT;
			}
			pos = next;
			if (!blocked) return -1;
			Combat.vent(p, new Combat.Hit(next, null, wall.getBlockPos()), Combat.gun(p, weapon.damage));
			Combat.sound(level, pos, SoundEvents.BOOK_PAGE_TURN, 0.5f, 1.3f);
			return WALL;
		}
	}

	// ===== 喧嘩独楽 =====

	private static final class Top extends Flyer {
		final Map<GuardEntity, Integer> hits = new HashMap<>();
		final Map<GuardEntity, Integer> rest = new HashMap<>();
		int touches;

		Top(ServerPlayer p, Vec3 pos, Vec3 vel) {
			super(p, Weapon.KENKA, pos, vel);
		}

		private boolean fresh(GuardEntity g) {
			return hits.getOrDefault(g, 0) < GunRules.TOP_SAME && rest.getOrDefault(g, 0) <= age;
		}

		@Override
		int step(ServerPlayer p, ServerLevel level) {
			if (age > GunRules.TOP_LIFE) return VANISH;
			if (lost() || target != null && !fresh(target) && rest.getOrDefault(target, 0) <= age) target = null;
			Vec3 before = pos;
			if (floor) roll(p, level);
			else fall(p, level);
			Vec3 up = new Vec3(0, 0.25, 0);
			Touch t = touch(level, before.add(up), pos.add(up), 0.35, this::fresh);
			if (t == null) return -1;
			strike(p, level, t);
			return touches >= GunRules.TOP_TOUCHES ? HIT : -1;
		}

		private void fall(ServerPlayer p, ServerLevel level) {
			vel = vel.add(0, -0.035, 0);
			BlockHitResult hit = clip(p, pos, pos.add(vel));
			if (hit.getType() == HitResult.Type.MISS) {
				pos = pos.add(vel);
				return;
			}
			Vec3 n = hit.getDirection().getUnitVec3();
			pos = hit.getLocation().add(n.scale(0.03));
			if (n.y > 0.5) {
				floor = true;
				Vec3 flat = vel.multiply(1, 0, 1);
				vel = (flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize()).scale(GunRules.TOP_SPEED);
				Combat.sound(level, pos, SoundEvents.BAMBOO_WOOD_FALL, 0.7f, 1.5f);
				Combat.sound(level, pos, SoundEvents.GRINDSTONE_USE, 0.3f, 1.9f);
			} else {
				bounce(p, level, hit, n, 0.55);
			}
		}

		private void bounce(ServerPlayer p, ServerLevel level, BlockHitResult hit, Vec3 n, double keep) {
			vel = GunRules.reflect(vel, n).scale(keep);
			Combat.vent(p, new Combat.Hit(hit.getLocation(), null, hit.getBlockPos()), Combat.gun(p, weapon.damage));
			Combat.sound(level, pos, SoundEvents.BAMBOO_WOOD_HIT, 0.6f, 1.6f);
		}

		/** 床を進む。低い段は越え、壁では跳ね返り、縁からは落ちる。 */
		private void roll(ServerPlayer p, ServerLevel level) {
			if (target == null && age % 5 == 0) target = next(p, level, null);
			if (target != null) vel = GunRules.steer(vel, Combat.center(target).subtract(pos).multiply(1, 0, 1), touches == 0 ? 8 : 16);
			Vec3 lift = new Vec3(0, STEP_UP, 0);
			BlockHitResult low = clip(p, pos.add(0, 0.12, 0), pos.add(vel).add(0, 0.12, 0));
			if (low.getType() != HitResult.Type.MISS) {
				boolean step = clip(p, pos.add(0, 0.12, 0), pos.add(lift)).getType() == HitResult.Type.MISS
					&& clip(p, pos.add(lift), pos.add(lift).add(vel)).getType() == HitResult.Type.MISS;
				if (!step) {
					bounce(p, level, low, low.getDirection().getUnitVec3(), 1);
					vel = vel.multiply(1, 0, 1);
					if (vel.lengthSqr() < 1.0e-4) vel = new Vec3(GunRules.TOP_SPEED, 0, 0);
					vel = vel.normalize().scale(GunRules.TOP_SPEED);
					return;
				}
			}
			Vec3 to = pos.add(vel);
			BlockHitResult ground = clip(p, to.add(lift), to.add(0, -STEP_UP, 0));
			if (ground.getType() == HitResult.Type.MISS) {
				pos = to;
				floor = false;
				return;
			}
			pos = new Vec3(to.x, ground.getLocation().y + 0.03, to.z);
			if (age % 9 == 0) Combat.sound(level, pos, SoundEvents.GRINDSTONE_USE, 0.12f, 2f);
		}

		private void strike(ServerPlayer p, ServerLevel level, Touch t) {
			GuardEntity g = t.guard;
			int n = hits.merge(g, 1, Integer::sum);
			touches++;
			// 同じ相手への2回目は勢いが半分
			Combat.shot(p, g, Combat.gun(p, n > 1 ? weapon.damage / 2 : weapon.damage), false, t.at, Combat.crit(p), false);
			Combat.ping(p, 0.9f + 0.15f * touches);
			Combat.sound(level, pos, SoundEvents.CHAIN_HIT, 0.6f, 1.1f + 0.15f * touches);
			Combat.sound(level, pos, SoundEvents.BAMBOO_WOOD_BREAK, 0.6f, 1.4f + 0.1f * touches);
			Combat.noise(p, pos, 8);
			rest.put(g, age + 12);
			target = next(p, level, g);
			Vec3 away = pos.subtract(g.position()).multiply(1, 0, 1);
			if (target != null && target != g) {
				away = target.position().subtract(pos).multiply(1, 0, 1);
			} else if (g.isAlive() && hits.get(g) < GunRules.TOP_SAME) {
				// ほかにいなければ、弾かれてから弧を描いて戻る
				target = g;
			}
			if (away.lengthSqr() < 1.0e-4) away = vel.multiply(-1, 0, -1);
			if (away.lengthSqr() < 1.0e-4) away = new Vec3(1, 0, 0);
			vel = away.normalize().scale(GunRules.TOP_SPEED).add(0, floor ? 0 : 0.2, 0);
		}

		/** 次に向かう相手。当てた回数の少ない順、近い順。 */
		private GuardEntity next(ServerPlayer p, ServerLevel level, GuardEntity not) {
			GuardEntity best = null;
			double bestScore = Double.MAX_VALUE;
			for (GuardEntity g : Combat.guards(level, new AABB(pos, pos).inflate(GunRules.TOP_SEEK))) {
				double d = Math.sqrt(g.getBoundingBox().distanceToSqr(pos));
				double score = d + 100 * hits.getOrDefault(g, 0);
				if (g != not && fresh(g) && d <= GunRules.TOP_SEEK && Math.abs(g.getY() - pos.y) < 2 && score < bestScore
					&& Combat.clear(p, pos.add(0, 0.4, 0), Combat.center(g))) {
					best = g;
					bestScore = score;
				}
			}
			return best;
		}
	}

	static void tick(MinecraftServer server) {
		for (Flyer f : List.copyOf(ALL)) {
			ServerPlayer p = Arts.owner(server, f.owner, f.level);
			if (p == null) {
				drop(f);
				continue;
			}
			f.age++;
			int end = f.step(p, p.level());
			if (end < 0) {
				f.show(p.level());
			} else {
				ALL.remove(f);
				f.end(p.level(), end);
			}
		}
	}

	private static void drop(Flyer f) {
		ALL.remove(f);
		ServerLevel level = Arts.level(f.level);
		if (level != null) f.end(level, VANISH);
	}

	static void clear(UUID owner) {
		for (Flyer f : List.copyOf(ALL)) if (f.owner.equals(owner)) drop(f);
	}

	static void clearAll() {
		ALL.clear();
	}
}
