package amaguri.karakuri.weapon;

import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.GuardLogic;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 弾と斬撃。当たるのは人形だけ（怪盗どうしには当たらない）。サーバースレッド専用。 */
final class Combat {
	private static final int BELL_TICKS = 120;
	private static final int DROWSY_TICKS = 60;

	private record Hit(Vec3 end, GuardEntity guard) {}

	private record Bell(UUID owner, ResourceKey<Level> level, Vec3 pos, long until) {}

	private static final List<Bell> BELLS = new ArrayList<>();

	private Combat() {}

	// ===== 共通 =====

	private static List<GuardEntity> guards(ServerLevel level, AABB box) {
		return level.getEntitiesOfClass(GuardEntity.class, box, g -> g.isAlive());
	}

	private static Vec3 center(GuardEntity g) {
		return g.position().add(0, g.getBbHeight() / 2, 0);
	}

	private static boolean clear(ServerPlayer p, Vec3 from, Vec3 to) {
		return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
			.getType() == HitResult.Type.MISS;
	}

	/** 壁で止まるレイ。一番手前の人形を返す。 */
	private static Hit ray(ServerPlayer p, Vec3 from, Vec3 dir, double range) {
		ServerLevel level = p.level();
		Vec3 to = from.add(dir.scale(range));
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		GuardEntity best = null;
		Vec3 bestAt = end;
		double bestSq = from.distanceToSqr(end);
		for (GuardEntity g : guards(level, new AABB(from, end).inflate(1))) {
			AABB box = g.getBoundingBox().inflate(0.25);
			Vec3 at = box.contains(from) ? from : box.clip(from, end).orElse(null);
			if (at != null && from.distanceToSqr(at) <= bestSq) {
				best = g;
				bestAt = at;
				bestSq = from.distanceToSqr(at);
			}
		}
		return new Hit(bestAt, best);
	}

	private static void trail(ServerLevel level, ParticleOptions type, Vec3 from, Vec3 to, double step) {
		Vec3 line = to.subtract(from);
		double len = line.length();
		if (len < 1.0e-4) return;
		Vec3 dir = line.scale(1 / len);
		for (double d = 1; d < len; d += step) {
			Vec3 at = from.add(dir.scale(d));
			level.sendParticles(type, at.x, at.y - 0.15, at.z, 1, 0, 0, 0, 0);
		}
	}

	private static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch);
	}

	/** 当たった手応え。本人にだけ鳴らす。 */
	private static void ping(ServerPlayer p, float pitch) {
		if (p.connection == null) return;
		p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ARROW_HIT_PLAYER),
			SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.4f, pitch, p.getRandom().nextLong()));
	}

	private static void noise(ServerPlayer p, Vec3 at, double base) {
		double r = base * Loadout.stat(p, Stat.NOISE);
		if (r <= 0) return;
		for (GuardEntity g : guards(p.level(), new AABB(at, at).inflate(r))) {
			if (g.position().distanceToSqr(at) <= r * r) g.hear(at);
		}
	}

	/** 射撃のダメージ。背後からは2倍（近接扱いではないので一撃にはならない）。 */
	private static void shot(ServerPlayer p, GuardEntity g, float amount, boolean quiet) {
		if (!g.isAlive() || amount <= 0) return;
		ServerLevel level = p.level();
		if (GuardLogic.isBehind(g.yBodyRot, p.getX() - g.getX(), p.getZ() - g.getZ())) amount *= 2;
		DamageSource source = new DamageSource(
			level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ARROW), null, p);
		// 連射や同時の着弾が無敵時間で消えないようにする
		g.invulnerableTime = 0;
		Vec3 motion = g.getDeltaMovement();
		if (quiet) g.hurtQuietly(level, source, amount);
		else g.hurtServer(level, source, amount);
		g.setDeltaMovement(motion);
	}

	// ===== 射撃 =====

	/** charge は遠雷のためた tick。 */
	static void fire(ServerPlayer p, Weapon w, int charge, long now) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		p.swing(InteractionHand.MAIN_HAND, true);
		switch (w) {
			case SAMIDARE -> {
				sound(level, eye, SoundEvents.CROSSBOW_SHOOT, 0.5f, 1.6f);
				single(p, eye, look, w.range, w.damage, ParticleTypes.CRIT, 1.0, 1.4f);
			}
			case ENRAI -> {
				double power = WeaponMath.charge(charge);
				sound(level, eye, SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f, (float) (1.2 - 0.6 * power));
				single(p, eye, look, w.range, (float) (w.damage * power), ParticleTypes.END_ROD, 0.7, 0.7f);
			}
			case HAYAUCHI -> {
				sound(level, eye, SoundEvents.DISPENSER_LAUNCH, 0.8f, 1.5f);
				single(p, eye, look, w.range, w.damage, ParticleTypes.CRIT, 2.0, 1.1f);
			}
			case NEMURI -> {
				sound(level, eye, SoundEvents.SNOWBALL_THROW, 0.2f, 2.0f);
				Hit hit = ray(p, eye, look, w.range);
				trail(level, ParticleTypes.WHITE_SMOKE, eye, hit.end, 1.5);
				if (hit.guard != null) {
					hit.guard.drowse(DROWSY_TICKS);
					shot(p, hit.guard, w.damage, true);
					ping(p, 1.8f);
				}
			}
			case TAIRIN -> tairin(p, w, eye, look);
			case TOORIAME -> tooriame(p, w, eye, look);
			case MAWARI -> mawari(p, w, eye, look);
			case YOBISUZU -> yobisuzu(p, w, eye, look, now);
			default -> {}
		}
		noise(p, p.position(), w.noise);
	}

	private static void single(ServerPlayer p, Vec3 eye, Vec3 dir, double range, float damage,
			ParticleOptions particle, double step, float pitch) {
		Hit hit = ray(p, eye, dir, range);
		trail(p.level(), particle, eye, hit.end, step);
		if (hit.guard != null) {
			shot(p, hit.guard, damage, false);
			ping(p, pitch);
		}
	}

	private static void tairin(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look) {
		ServerLevel level = p.level();
		sound(level, eye, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.7f);
		Hit hit = ray(p, eye, look, w.range);
		trail(level, ParticleTypes.FIREWORK, eye, hit.end, 1.0);
		// 壁の中から爆ぜないように少し手前
		Vec3 at = hit.end.subtract(look.scale(0.2));
		for (int color : new int[] {0xE8473F, 0xF2B134, 0x4A8FE0}) {
			level.sendParticles(new DustParticleOptions(color, 1.6f), at.x, at.y, at.z, 20, 1.2, 1.2, 1.2, 0);
		}
		level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, 30, 0.1, 0.1, 0.1, 0.15);
		sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 2.0f, 1.0f);
		boolean any = false;
		for (GuardEntity g : guards(level, new AABB(at, at).inflate(WeaponMath.BLAST_RADIUS + 1))) {
			double ratio = WeaponMath.falloff(Math.sqrt(g.getBoundingBox().distanceToSqr(at)));
			if (ratio <= 0 || g != hit.guard && !clear(p, at, center(g))) continue;
			shot(p, g, (float) (w.damage * ratio), false);
			any = true;
		}
		if (any) ping(p, 0.9f);
		noise(p, at, w.noise);
	}

	private static void tooriame(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look) {
		ServerLevel level = p.level();
		sound(level, eye, SoundEvents.DISPENSER_LAUNCH, 1.0f, 0.6f);
		sound(level, eye, SoundEvents.BREEZE_JUMP, 0.5f, 1.8f);
		Map<GuardEntity, Float> total = new LinkedHashMap<>();
		for (int i = 0; i < WeaponMath.PELLETS; i++) {
			Hit hit = ray(p, eye, WeaponMath.pellet(look, i), w.range);
			trail(level, ParticleTypes.SMOKE, eye, hit.end, 2.0);
			if (hit.guard != null) total.merge(hit.guard, w.damage, Float::sum);
		}
		total.forEach((g, amount) -> shot(p, g, amount, false));
		if (!total.isEmpty()) ping(p, 1.0f);
	}

	private static void mawari(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look) {
		ServerLevel level = p.level();
		sound(level, eye, SoundEvents.SNOWBALL_THROW, 0.7f, 0.6f);
		Hit hit = ray(p, eye, look, w.range);
		trail(level, ParticleTypes.WAX_ON, eye, hit.end, 0.8);
		GuardEntity g = hit.guard;
		Set<GuardEntity> done = new HashSet<>();
		while (g != null) {
			done.add(g);
			Vec3 from = center(g);
			shot(p, g, w.damage, false);
			sound(level, from, SoundEvents.CHAIN_HIT, 0.6f, 1.2f + 0.2f * done.size());
			ping(p, 1.0f + 0.2f * done.size());
			if (done.size() >= WeaponMath.CHAIN_TARGETS) break;
			g = null;
			double best = WeaponMath.CHAIN_RADIUS * WeaponMath.CHAIN_RADIUS;
			for (GuardEntity next : guards(level, new AABB(from, from).inflate(WeaponMath.CHAIN_RADIUS))) {
				double d = center(next).distanceToSqr(from);
				if (d <= best && !done.contains(next) && clear(p, from, center(next))) {
					g = next;
					best = d;
				}
			}
			if (g != null) trail(level, ParticleTypes.WAX_ON, from, center(g), 0.8);
		}
	}

	private static void yobisuzu(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look, long now) {
		ServerLevel level = p.level();
		sound(level, eye, SoundEvents.SNOWBALL_THROW, 0.3f, 1.2f);
		Hit hit = ray(p, eye, look, w.range);
		trail(level, ParticleTypes.NOTE, eye, hit.end, 2.0);
		Vec3 at = hit.guard != null ? hit.guard.position() : hit.end.subtract(look.scale(0.3));
		// 床に落とす
		BlockHitResult floor = level.clip(new ClipContext(at, at.add(0, -16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (floor.getType() != HitResult.Type.MISS) at = floor.getLocation();
		removeBells(p.getUUID());
		BELLS.add(new Bell(p.getUUID(), level.dimension(), at, now + BELL_TICKS));
		sound(level, at, SoundEvents.BELL_BLOCK, 1.0f, 1.6f);
	}

	static void tickBells(MinecraftServer server, long now) {
		for (Bell b : List.copyOf(BELLS)) {
			ServerPlayer p = server.getPlayerList().getPlayer(b.owner);
			if (p == null || !p.isAlive() || p.isSpectator() || !p.level().dimension().equals(b.level)) {
				BELLS.remove(b);
				continue;
			}
			ServerLevel level = p.level();
			Vec3 at = b.pos.add(0, 0.6, 0);
			if (now < b.until) {
				if (now % 10 == 0) {
					level.sendParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 3, 0.3, 0.3, 0.3, 1);
					sound(level, at, SoundEvents.BELL_BLOCK, 0.7f, 1.8f);
				}
				continue;
			}
			BELLS.remove(b);
			level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, 40, 0.2, 0.2, 0.2, 0.2);
			sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.5f, 1.4f);
			boolean any = false;
			for (GuardEntity g : guards(level, new AABB(at, at).inflate(WeaponMath.BELL_RADIUS + 1))) {
				if (g.getBoundingBox().distanceToSqr(at) > WeaponMath.BELL_RADIUS * WeaponMath.BELL_RADIUS
					|| !clear(p, at, center(g))) continue;
				shot(p, g, Weapon.YOBISUZU.damage, true);
				any = true;
			}
			if (any) ping(p, 1.5f);
		}
	}

	static Vec3 bellNear(ServerLevel level, Vec3 pos, double r) {
		Vec3 best = null;
		double bestSq = r * r;
		for (Bell b : BELLS) {
			double sq = pos.distanceToSqr(b.pos);
			if (b.level.equals(level.dimension()) && sq <= bestSq) {
				best = b.pos;
				bestSq = sq;
			}
		}
		return best;
	}

	static void removeBells(UUID owner) {
		BELLS.removeIf(b -> b.owner.equals(owner));
	}

	static void clearBells() {
		BELLS.clear();
	}

	// ===== 近接 =====

	/** third は黒猫の3発目。 */
	static void swing(ServerPlayer p, Weapon w, boolean third) {
		ServerLevel level = p.level();
		p.swing(InteractionHand.MAIN_HAND, true);
		float damage = (float) (w.damage * Loadout.stat(p, Stat.MELEE_DAMAGE));
		if (third && w == Weapon.KURONEKO) damage *= 1.5f;
		effects(p, w, third);
		boolean any = false;
		for (GuardEntity g : guards(level, p.getBoundingBox().inflate(w.range + 2))) {
			double dx = g.getX() - p.getX();
			double dz = g.getZ() - p.getZ();
			double flat = Math.sqrt(dx * dx + dz * dz);
			AABB box = g.getBoundingBox();
			if (flat - g.getBbWidth() / 2 > w.range || box.maxY < p.getY() - 1 || box.minY > p.getY() + 3) continue;
			if (flat > 0.5 && !WeaponMath.inArc(p.getYRot(), dx, dz, WeaponMath.arc(w))) continue;
			if (!p.hasLineOfSight(g)) continue;
			g.invulnerableTime = 0;
			g.hurtServer(level, level.damageSources().playerAttack(p), damage);
			if (w == Weapon.KAZEKIRI && !g.isBoss() && flat > 1.0e-4) g.push(dx / flat * 1.2, 0.3, dz / flat * 1.2);
			any = true;
		}
		if (any) ping(p, third ? 1.6f : 1.0f);
		noise(p, p.position(), w.noise);
	}

	private static void effects(ServerPlayer p, Weapon w, boolean third) {
		ServerLevel level = p.level();
		Vec3 front = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(1.6)).add(0, 1.1, 0);
		switch (w) {
			case KURONEKO -> {
				sound(level, front, third ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, 0.6f, 1.5f);
				level.sendParticles(ParticleTypes.CRIT, front.x, front.y, front.z, third ? 14 : 5, 0.4, 0.2, 0.4, 0.05);
			}
			case TACHIKIRI -> {
				sound(level, front, SoundEvents.SHEEP_SHEAR, 1.0f, 0.6f);
				sound(level, front, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y, front.z, 3, 0.8, 0.1, 0.8, 0);
			}
			case FURIKO -> {
				sound(level, front, SoundEvents.CHAIN_HIT, 1.0f, 0.7f);
				for (int i = 0; i < 32; i++) {
					double a = Math.PI * 2 * i / 32;
					level.sendParticles(ParticleTypes.CRIT, p.getX() + Math.cos(a) * w.range, p.getY() + 1,
						p.getZ() + Math.sin(a) * w.range, 1, 0, 0, 0, 0);
				}
			}
			default -> {
				sound(level, front, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.5f);
				sound(level, front, SoundEvents.BREEZE_JUMP, 0.6f, 1.4f);
				level.sendParticles(ParticleTypes.SMALL_GUST, front.x, front.y, front.z, 5, 0.6, 0.3, 0.6, 0);
			}
		}
	}
}
