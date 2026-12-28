package amaguri.karakuri.weapon;

import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

/** けん玉 一番星。投げた玉は糸で戻り、手に着く拍子で引き金を引くと、強めてすぐ投げ直す。 */
final class Kendama {
	private static final int OUT = 0, BACK = 1, HOME = 2;

	private static final class Ball {
		final ResourceKey<Level> level;
		int state = HOME, power;
		Vec3 pos, vel;
		double flown;
		final Set<GuardEntity> hit = new HashSet<>();
		/** 手に着く時刻と、次を投げられる時刻。 */
		long arrive = -1000, ready;
		boolean fumbled;

		Ball(ResourceKey<Level> level) {
			this.level = level;
		}
	}

	private static final Map<UUID, Ball> BALLS = new HashMap<>();

	private Kendama() {}

	/** 引き金を引いた。投げてよいなら true（続けて cast が呼ばれる）。 */
	static boolean press(ServerPlayer p, long now) {
		Ball b = BALLS.get(p.getUUID());
		if (b == null || !b.level.equals(p.level().dimension())) {
			BALLS.put(p.getUUID(), b = new Ball(p.level().dimension()));
			return true;
		}
		if (b.state == OUT || b.fumbled && now < b.ready) return false;
		GunRules.Beat beat = GunRules.beat(now, b.arrive);
		if (b.state == BACK) {
			if (b.fumbled) return false;
			if (beat == GunRules.Beat.EARLY) {
				// 早すぎると玉が皿の縁で跳ね、強まりも消える
				b.fumbled = true;
				b.power = 0;
				b.ready = b.arrive + GunRules.BALL_FUMBLE;
				tell(p, 2, 0);
				Combat.sound(p.level(), p.getEyePosition(), SoundEvents.WOOD_HIT, 0.5f, 0.7f);
				return false;
			}
		}
		if (b.fumbled || beat != GunRules.Beat.GOOD) {
			b.power = 0;
		} else {
			b.power = Math.min(GunRules.BALL_LEVELS, b.power + 1);
			tell(p, 1, b.power);
			Combat.sound(p.level(), p.getEyePosition(), SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 0.8f, 1f + 0.26f * b.power);
			if (b.power >= GunRules.BALL_LEVELS) Combat.sound(p.level(), p.getEyePosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.35f, 1.8f);
		}
		return true;
	}

	static void cast(ServerPlayer p, Vec3 from, Vec3 look) {
		Ball b = BALLS.computeIfAbsent(p.getUUID(), k -> new Ball(p.level().dimension()));
		b.state = OUT;
		b.fumbled = false;
		b.pos = from;
		b.vel = look.scale(GunRules.BALL_SPEED * Loadout.stat(p, Stat.FIRE_RATE));
		b.flown = 0;
		b.hit.clear();
		Arts.send(p.level(), from, Weapon.ICHIBAN, ArtPayload.BALL_OUT, p.getId(), 0, b.power, from, b.vel);
	}

	private static void tell(ServerPlayer p, int what, int power) {
		Arts.send(p.level(), p.position(), Weapon.ICHIBAN, ArtPayload.BALL_CATCH, p.getId(), what, power, p.position(), Vec3.ZERO);
	}

	static void tick(MinecraftServer server, long now) {
		for (UUID id : List.copyOf(BALLS.keySet())) {
			Ball b = BALLS.get(id);
			ServerPlayer p = Arts.owner(server, id, b.level);
			if (p == null || WeaponInit.of(p.getMainHandItem()) != Weapon.ICHIBAN) {
				// 持ち替えたら玉はしまう
				BALLS.remove(id);
				if (p != null) tell(p, 3, 0);
				continue;
			}
			if (b.state == OUT) {
				fly(p, b, now);
			} else if (b.state == BACK && now >= b.arrive) {
				b.state = HOME;
				tell(p, 0, b.power);
				Combat.sound(p.level(), p.getEyePosition(), SoundEvents.BAMBOO_WOOD_HIT, 0.35f, 1.9f);
			} else if (b.state == HOME && b.power > 0 && now > b.arrive + GunRules.BALL_LATE) {
				b.power = 0;
				tell(p, 0, 0);
			}
		}
	}

	private static void fly(ServerPlayer p, Ball b, long now) {
		ServerLevel level = p.level();
		Weapon w = Weapon.ICHIBAN;
		// 撃つ速さは玉の速さ、弾の数は糸の長さ、装填は戻る速さに効く
		double speed = Math.max(0.1, b.vel.length()), left = GunRules.ballRange(Loadout.stat(p, Stat.MAG)) - b.flown;
		Vec3 next = b.pos.add(left < speed ? b.vel.scale(Math.max(0, left) / speed) : b.vel);
		BlockHitResult wall = level.clip(new ClipContext(b.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		boolean end = left <= speed;
		if (wall.getType() != HitResult.Type.MISS) {
			next = wall.getLocation();
			Combat.vent(p, new Combat.Hit(next, null, wall.getBlockPos()), Combat.gun(p, w.damage));
			Combat.sound(level, next, SoundEvents.BAMBOO_WOOD_HIT, 0.6f, 1.3f);
			end = true;
		}
		boolean pierce = b.power >= GunRules.BALL_LEVELS;
		for (GuardEntity g : Combat.guards(level, new AABB(b.pos, next).inflate(1.5)).stream()
			.sorted(java.util.Comparator.comparingDouble(o -> o.getBoundingBox().distanceToSqr(p.getEyePosition()))).toList()) {
			AABB box = g.getBoundingBox().inflate(0.35);
			Vec3 at = box.contains(b.pos) ? b.pos : box.clip(b.pos, next).orElse(null);
			if (at == null || !b.hit.add(g)) continue;
			Combat.strike(p, g, (float) (Combat.gun(p, w.damage) * GunRules.ballPower(b.power)), false, at);
			Combat.ping(p, 1f + 0.2f * b.power);
			Combat.sound(level, at, SoundEvents.WOOD_HIT, 0.9f, 1.5f);
			Combat.sound(level, at, SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 0.6f, 0.8f + 0.2f * b.power);
			if (pierce) continue;
			next = at;
			end = true;
			break;
		}
		b.flown += next.distanceTo(b.pos);
		b.pos = next;
		if (!end) return;
		b.state = BACK;
		int ticks = GunRules.ballBack(next.distanceTo(p.getEyePosition()), Loadout.stat(p, Stat.FIRE_RATE) / Loadout.stat(p, Stat.RELOAD));
		b.arrive = now + ticks;
		Arts.send(level, next, w, ArtPayload.BALL_BACK, p.getId(), ticks, b.power, next, Vec3.ZERO);
	}

	static void clear(UUID id) {
		BALLS.remove(id);
	}

	static void clearAll() {
		BALLS.clear();
	}
}
