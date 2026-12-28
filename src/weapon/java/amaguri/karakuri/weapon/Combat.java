package amaguri.karakuri.weapon;

import amaguri.karakuri.Aim;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Tune;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.Mark;
import amaguri.karakuri.outfit.Marks;
import amaguri.karakuri.guard.GuardLogic;
import amaguri.karakuri.loot.Crates;
import amaguri.karakuri.mission.Vents;
import amaguri.karakuri.net.HitPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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

	/** block は壁で止まった時のブロック。 */
	record Hit(Vec3 end, GuardEntity guard, BlockPos block) {}

	/** HitPayload の kind に足す印。FINISH は不意打ちの止め、LIGHT は続く傷（画面を止めない）。 */
	static final int BEHIND = 1, CRIT = 4, HEAD = 8, FINISH = 16, LIGHT = 32;

	private record Bell(UUID owner, ResourceKey<Level> level, Vec3 pos, long until) {}

	private static final List<Bell> BELLS = new ArrayList<>();
	/** 爆ぜる一撃（大輪・よび鈴）を当てている最中。盾を崩す。 */
	static boolean burst;

	private Combat() {}

	// ===== 共通 =====

	static List<GuardEntity> guards(ServerLevel level, AABB box) {
		return level.getEntitiesOfClass(GuardEntity.class, box, g -> g.isAlive() && !g.seized());
	}

	static Vec3 center(GuardEntity g) {
		return g.position().add(0, g.getBbHeight() / 2, 0);
	}

	static boolean clear(ServerPlayer p, Vec3 from, Vec3 to) {
		return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
			.getType() == HitResult.Type.MISS;
	}

	/** 壁で止まるレイ。一番手前の人形を返す。 */
	static Hit ray(ServerPlayer p, Vec3 from, Vec3 dir, double range) {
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
		BlockPos block = best == null && wall.getType() != HitResult.Type.MISS ? wall.getBlockPos() : null;
		return new Hit(bestAt, best, block);
	}

	/** 本人と周りの画面へ演出を送る。 */
	static void show(ServerPlayer p, Weapon w, int kind, int arg, Vec3 from, Vec3 to) {
		ShotPayload payload = new ShotPayload(p.getId(), w.ordinal(), kind, arg, from, to);
		if (p.connection != null && ServerPlayNetworking.canSend(p, ShotPayload.TYPE)) ServerPlayNetworking.send(p, payload);
		for (ServerPlayer o : PlayerLookup.tracking(p)) {
			if (o != p && ServerPlayNetworking.canSend(o, ShotPayload.TYPE)) ServerPlayNetworking.send(o, payload);
		}
	}

	static void tracer(ServerPlayer p, Weapon w, Vec3 from, Hit hit) {
		show(p, w, ShotPayload.TRACER, hit.guard != null ? 2 : hit.block != null ? 1 : 0, from, hit.end);
	}

	static boolean crit(ServerPlayer p) {
		return p.getRandom().nextDouble() < GunRules.critChance(Loadout.stat(p, Stat.CRIT_CHANCE));
	}

	/** 会心の時の倍率。親方には、歯車で増えた分の半分。 */
	static float critPower(ServerPlayer p, GuardEntity g) {
		double k = Loadout.stat(p, Stat.CRIT_DAMAGE);
		return (float) (MeleeRules.CRIT_POWER * (g.isBoss() ? Tune.forBoss(k) : k));
	}

	/** 銃と副武器の1発（歯車込み）。 */
	static float gun(ServerPlayer p, float base) {
		return (float) (base * Loadout.stat(p, Stat.GUN_DAMAGE));
	}

	/** 威力の歯車を入れた値を、親方に当てる分へ直す割合。 */
	static float trim(ServerPlayer p, GuardEntity g, Stat stat) {
		double k = Loadout.stat(p, stat);
		return g.isBoss() ? (float) (Tune.forBoss(k) / k) : 1;
	}

	/** 弱らせる長さ（歯車込み）。 */
	static int status(ServerPlayer p, GuardEntity g, int base) {
		return GunRules.status(base, Loadout.stat(p, Stat.STATUS_TIME), g != null && g.isBoss());
	}

	static double reach(ServerPlayer p) {
		return Loadout.stat(p, Stat.MELEE_REACH);
	}

	static boolean head(GuardEntity g, Vec3 at) {
		return MeleeRules.headshot(at.y, g.getY(), g.getBbHeight());
	}

	/** 実際に減った体力を本人の画面へ。 */
	private static void report(ServerPlayer p, GuardEntity g, float before, Vec3 at, boolean behind, boolean crit, boolean head) {
		tell(p, g, before - Math.max(0, g.getHealth()), at, (behind ? BEHIND : 0) | (crit ? CRIT : 0) | (head ? HEAD : 0));
	}

	/** flags は BEHIND・CRIT・HEAD・LIGHT。 */
	static void tell(ServerPlayer p, GuardEntity g, float dealt, Vec3 at, int flags) {
		if (p.connection == null || !ServerPlayNetworking.canSend(p, HitPayload.TYPE)) return;
		int kind = !g.isAlive() ? 2 : dealt <= 0 ? 3 : flags & BEHIND;
		if (dealt > 0) kind |= flags & (CRIT | HEAD);
		kind |= flags & LIGHT;
		ServerPlayNetworking.send(p, new HitPayload(g.getId(), Math.max(0, dealt), kind, at.x, at.y, at.z));
	}

	/** 不意打ちの止めの手応え。 */
	static void finished(ServerPlayer p, GuardEntity g, float before, boolean down) {
		if (p.connection == null || !ServerPlayNetworking.canSend(p, HitPayload.TYPE)) return;
		Vec3 at = center(g);
		ServerPlayNetworking.send(p, new HitPayload(g.getId(), before, (down ? 2 : 1) | FINISH, at.x, at.y, at.z));
	}

	/** 当たった手応え。本人にだけ鳴らす。 */
	static void ping(ServerPlayer p, float pitch) {
		if (p.connection == null) return;
		p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ARROW_HIT_PLAYER),
			SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.4f, pitch, p.getRandom().nextLong()));
	}

	static void noise(ServerPlayer p, Vec3 at, double base) {
		double r = base * Loadout.stat(p, Stat.NOISE);
		if (r <= 0) return;
		for (GuardEntity g : guards(p.level(), new AABB(at, at).inflate(r))) {
			if (g.position().distanceToSqr(at) <= r * r) g.hear(at);
		}
	}

	/** 射撃のダメージ。背後からは2倍（近接扱いではないので一撃にはならない）。会心と頭は呼び出し側の値。amount は歯車込み。 */
	static void shot(ServerPlayer p, GuardEntity g, float amount, boolean quiet, Vec3 at, boolean crit, boolean head) {
		shot(p, g, amount, quiet, at, crit, head, Stat.GUN_DAMAGE);
	}

	/** from は amount に掛けた歯車（離れた背後への近接は MELEE_DAMAGE）。 */
	static void shot(ServerPlayer p, GuardEntity g, float amount, boolean quiet, Vec3 at, boolean crit, boolean head, Stat from) {
		amount *= trim(p, g, from);
		if (!g.isAlive() || amount <= 0) return;
		boolean behind = behind(p, g);
		float before = g.getHealth();
		wound(p, g, MeleeRules.damage(behind ? amount * 2 : amount, crit, false, critPower(p, g)), quiet);
		report(p, g, before, at, behind, crit, head);
	}

	static boolean behind(ServerPlayer p, GuardEntity g) {
		return GuardLogic.isBehind(g.yBodyRot, p.getX() - g.getX(), p.getZ() - g.getZ());
	}

	/** 射撃としての傷。値はそのまま通し、知らせは出さない。減った体力を返す。 */
	static float wound(ServerPlayer p, GuardEntity g, float amount, boolean quiet) {
		if (!g.isAlive() || amount <= 0) return 0;
		ServerLevel level = p.level();
		DamageSource source = new DamageSource(
			level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ARROW), null, p);
		// 連射や同時の着弾が無敵時間で消えないようにする
		g.invulnerableTime = 0;
		float before = g.getHealth();
		Vec3 motion = g.getDeltaMovement();
		if (quiet) g.hurtQuietly(level, source, amount);
		else g.hurtServer(level, source, amount);
		g.setDeltaMovement(motion);
		return before - Math.max(0, g.getHealth());
	}

	/** 会心と頭を抽選・判定して撃ち込む。 */
	static void strike(ServerPlayer p, GuardEntity g, float amount, boolean quiet, Vec3 at) {
		boolean head = head(g, at);
		shot(p, g, head ? amount * MeleeRules.HEAD_POWER : amount, quiet, at, crit(p), head);
	}

	// ===== 射撃 =====

	/** 銃口と、そこから照準の指す点への向き。 */
	private record Line(Vec3 from, Vec3 dir) {}

	private static Line line(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = Aim.dir(p);
		Vec3 target = ray(p, eye, dir, range).end;
		Vec3 muzzle = MeleeRules.muzzle(p.position(), p.getEyeHeight(), MeleeRules.yawOf(dir, p.getYRot()));
		// 壁に張り付いている時や目の前を狙う時は目から
		if (!clear(p, eye, muzzle) || target.distanceToSqr(eye) < 4) return new Line(eye, dir);
		return new Line(muzzle, target.subtract(muzzle).normalize());
	}

	/** charge は遠雷のためた tick。loud が false なら、出し続けている帯の途中（音と手の動きを出さない）。 */
	static void fire(ServerPlayer p, Weapon w, int charge, long now, boolean loud) {
		ServerLevel level = p.level();
		Line line = line(p, w.range);
		Vec3 from = line.from;
		Vec3 look = line.dir;
		if (loud) p.swing(InteractionHand.MAIN_HAND, true);
		double power = WeaponMath.charge(charge);
		float base = gun(p, w.damage);
		if (loud) WeaponSounds.use(level, from, w, w == Weapon.ENRAI ? (float) power : Beams.heat(p, w));
		switch (w) {
			case SAMIDARE -> single(p, w, from, look, base, 1.4f);
			case ENRAI -> single(p, w, from, look, (float) (base * power), 0.7f);
			case HAYAUCHI -> single(p, w, from, look, base, 1.1f);
			case NEMURI -> {
				Hit hit = ray(p, from, look, w.range + 1);
				tracer(p, w, from, hit);
				if (hit.guard != null) {
					hit.guard.drowse(status(p, hit.guard, DROWSY_TICKS));
					Marks.put(hit.guard, Mark.SLEEP, 1, status(p, hit.guard, DROWSY_TICKS), p);
					strike(p, hit.guard, base, true, hit.end);
					ping(p, 1.8f);
				}
				vent(p, hit, base);
			}
			case TAIRIN -> tairin(p, w, from, look);
			case TOORIAME -> tooriame(p, w, from, look);
			case MAWARI -> mawari(p, w, from, look);
			case YOBISUZU -> yobisuzu(p, w, from, look, now);
			case RYUTO, SOMATO, HINOKO -> Beams.fire(p, w, from, look, now);
			case KENKA, ORIZURU -> Flyers.launch(p, w, from, look);
			case ICHIBAN -> Kendama.cast(p, from, look);
			case KUMODE -> Webs.fire(p, w, from, look, now);
			case FUKUWA -> Beans.fire(p, w, from, look, now);
			default -> {}
		}
		if (loud) noise(p, p.position(), w.noise);
	}

	static void vent(ServerPlayer p, Hit hit, float damage) {
		if (hit.block != null) {
			Vents.hit(p.level(), hit.block, p, damage);
			Crates.hit(p.level(), hit.block, p, damage);
		}
	}

	private static void single(ServerPlayer p, Weapon w, Vec3 from, Vec3 dir, float damage, float pitch) {
		Hit hit = ray(p, from, dir, w.range + 1);
		tracer(p, w, from, hit);
		if (hit.guard != null) {
			strike(p, hit.guard, damage, false, hit.end);
			ping(p, pitch);
		}
		vent(p, hit, damage);
	}

	private static void tairin(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look) {
		ServerLevel level = p.level();
		float damage = gun(p, w.damage);
		Hit hit = ray(p, eye, look, w.range + 1);
		tracer(p, w, eye, hit);
		vent(p, hit, damage);
		// 壁の中から爆ぜないように少し手前
		Vec3 at = hit.end.subtract(look.scale(0.2));
		for (int color : new int[] {0xE8473F, 0xF2B134, 0x4A8FE0}) {
			level.sendParticles(new DustParticleOptions(color, 1.6f), at.x, at.y, at.z, 20, 1.2, 1.2, 1.2, 0);
		}
		level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, 30, 0.1, 0.1, 0.1, 0.15);
		sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 2.0f, 1.0f);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 1.1f);
		show(p, w, ShotPayload.BLAST, 0, at, at);
		boolean any = false;
		for (GuardEntity g : guards(level, new AABB(at, at).inflate(WeaponMath.BLAST_RADIUS + 1))) {
			double ratio = WeaponMath.falloff(Math.sqrt(g.getBoundingBox().distanceToSqr(at)));
			if (ratio <= 0 || g != hit.guard && !clear(p, at, center(g))) continue;
			burst = true;
			shot(p, g, (float) (damage * ratio), false, center(g), crit(p), false);
			burst = false;
			any = true;
		}
		Crates.blast(level, at, WeaponMath.BLAST_RADIUS, p, damage);
		if (any) ping(p, 0.9f);
		noise(p, at, w.noise);
	}

	private static void tooriame(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look) {
		float damage = gun(p, w.damage);
		Map<GuardEntity, Float> total = new LinkedHashMap<>();
		Map<GuardEntity, Vec3> where = new LinkedHashMap<>();
		Set<GuardEntity> heads = new HashSet<>();
		Map<BlockPos, Float> blocks = new LinkedHashMap<>();
		for (int i = 0; i < WeaponMath.PELLETS; i++) {
			Hit hit = ray(p, eye, WeaponMath.pellet(look, i), w.range);
			tracer(p, w, eye, hit);
			if (hit.block != null) blocks.merge(hit.block, damage, Float::sum);
			if (hit.guard == null) continue;
			boolean head = head(hit.guard, hit.end);
			total.merge(hit.guard, head ? damage * MeleeRules.HEAD_POWER : damage, Float::sum);
			where.putIfAbsent(hit.guard, hit.end);
			if (head) heads.add(hit.guard);
		}
		total.forEach((g, amount) -> shot(p, g, amount, false, where.get(g), crit(p), heads.contains(g)));
		blocks.forEach((pos, amount) -> {
			Vents.hit(p.level(), pos, p, amount);
			Crates.hit(p.level(), pos, p, amount);
		});
		if (!total.isEmpty()) ping(p, 1.0f);
	}

	private static void mawari(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look) {
		ServerLevel level = p.level();
		Hit hit = ray(p, eye, look, w.range + 1);
		tracer(p, w, eye, hit);
		vent(p, hit, gun(p, w.damage));
		GuardEntity g = hit.guard;
		Vec3 at = hit.end;
		Set<GuardEntity> done = new HashSet<>();
		while (g != null) {
			done.add(g);
			Vec3 from = center(g);
			strike(p, g, gun(p, w.damage), false, at);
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
			if (g != null) {
				at = center(g);
				show(p, w, ShotPayload.TRACER, 2, from, at);
			}
		}
	}

	private static void yobisuzu(ServerPlayer p, Weapon w, Vec3 eye, Vec3 look, long now) {
		ServerLevel level = p.level();
		Hit hit = ray(p, eye, look, w.range + 1);
		tracer(p, w, eye, hit);
		vent(p, hit, gun(p, w.damage));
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
				burst = true;
				shot(p, g, gun(p, Weapon.YOBISUZU.damage), true, center(g), crit(p), false);
				burst = false;
				any = true;
			}
			Crates.blast(level, at, WeaponMath.BELL_RADIUS, p, gun(p, Weapon.YOBISUZU.damage));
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

	static void swing(ServerPlayer p, Weapon w, MeleeRules.Move move, int stage) {
		if (StrikeRules.mine(w)) {
			Strikes.swing(p, w, move, stage);
			return;
		}
		ServerLevel level = p.level();
		p.swing(InteractionHand.MAIN_HAND, true);
		Vec3 aim = Aim.dir(p);
		float yaw = MeleeRules.yawOf(aim, p.getYRot());
		double longer = reach(p), range = MeleeRules.range(w.range, move) * longer;
		double arc = MeleeRules.arc(WeaponMath.arc(w), move);
		float damage = (float) (w.damage * Loadout.stat(p, Stat.MELEE_DAMAGE)) * MeleeRules.power(move, stage);
		Vec3 front = p.position().add(Vec3.directionFromRotation(0, yaw).scale(1.6)).add(0, 1.1, 0);
		WeaponSounds.use(level, front, w, move == MeleeRules.Move.HEAVY ? 1 : (stage - 1) / 2f);
		if (move == MeleeRules.Move.HEAVY || move == MeleeRules.Move.AIR) WeaponSounds.impact(level, front);
		show(p, w, switch (move) {
			case COMBO -> ShotPayload.COMBO;
			case HEAVY -> ShotPayload.HEAVY;
			case AIR -> ShotPayload.AIR;
			case SLIDE -> ShotPayload.SLIDE;
		}, ShotPayload.longer(stage, longer), p.position(), aim);

		// 吸い付き・滑り込み。速度で動かすので壁は抜けない
		GuardEntity near = null;
		double lunge = 0;
		if (move == MeleeRules.Move.SLIDE) {
			push(p, yaw, 2);
		} else if (move != MeleeRules.Move.AIR) {
			near = lungeTarget(p, yaw, range);
			if (near != null) {
				lunge = MeleeRules.lunge(flat(p, near) - near.getBbWidth() / 2, range);
				if (lunge > 0.1) push(p, yaw, lunge);
			}
		}

		Vec3 eye = p.getEyePosition();
		boolean any = false;
		for (GuardEntity g : guards(level, p.getBoundingBox().inflate(range + MeleeRules.MAX_LUNGE + 2))) {
			double dx = g.getX() - p.getX();
			double dz = g.getZ() - p.getZ();
			double flat = Math.sqrt(dx * dx + dz * dz);
			AABB box = g.getBoundingBox();
			double reach = g == near ? range + lunge : range;
			if (flat - g.getBbWidth() / 2 > reach || box.maxY < p.getY() - (move == MeleeRules.Move.AIR ? 3 : 1)
				|| box.minY > p.getY() + 3) continue;
			if (flat > 0.5 && !WeaponMath.inArc(yaw, dx, dz, arc)) continue;
			if (!p.hasLineOfSight(g)) continue;
			// 照準が頭を通っていれば頭
			Vec3 aimed = box.inflate(0.15).clip(eye, eye.add(aim.scale(reach + 3))).orElse(null);
			boolean head = aimed != null && head(g, aimed);
			boolean crit = crit(p);
			boolean behind = GuardLogic.isBehind(g.yBodyRot, p.getX() - g.getX(), p.getZ() - g.getZ());
			float before = g.getHealth();
			g.invulnerableTime = 0;
			g.hurtServer(level, level.damageSources().playerAttack(p), MeleeRules.damage(damage * trim(p, g, Stat.MELEE_DAMAGE), crit, head, critPower(p, g)));
			report(p, g, before, aimed != null ? aimed : center(g), behind, crit, head);
			if (w == Weapon.KAZEKIRI && !g.isBoss() && flat > 1.0e-4) g.push(dx / flat * 1.2, 0.3, dz / flat * 1.2);
			any = true;
		}
		// 換気扇などのブロック
		BlockHitResult block = level.clip(new ClipContext(eye, eye.add(aim.scale(range + 0.5)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (block.getType() != HitResult.Type.MISS) {
			Vents.hit(level, block.getBlockPos(), p, damage);
			Crates.hit(level, block.getBlockPos(), p, damage);
		}
		Crates.sweep(level, p, yaw, range, arc, damage);
		if (any) ping(p, stage >= 3 || move == MeleeRules.Move.HEAVY ? 1.6f : 1.0f);
		noise(p, p.position(), w.noise);
	}

	static double flat(ServerPlayer p, GuardEntity g) {
		double dx = g.getX() - p.getX();
		double dz = g.getZ() - p.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** 正面（左右45度）で、吸い付けば届く一番近い相手。 */
	static GuardEntity lungeTarget(ServerPlayer p, float yaw, double range) {
		GuardEntity best = null;
		double bestFlat = range + MeleeRules.MAX_LUNGE;
		for (GuardEntity g : guards(p.level(), p.getBoundingBox().inflate(bestFlat + 1))) {
			double f = flat(p, g);
			if (f <= bestFlat && Math.abs(g.getY() - p.getY()) < 1.5
				&& WeaponMath.inArc(yaw, g.getX() - p.getX(), g.getZ() - p.getZ(), 90) && p.hasLineOfSight(g)) {
				best = g;
				bestFlat = f;
			}
		}
		return best;
	}

	/** およそ distance ブロック前へ。地上で着く先に床が無ければ動かさない。 */
	static void push(ServerPlayer p, float yaw, double distance) {
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		if (p.onGround()) {
			Vec3 to = p.position().add(dir.scale(distance + 0.3));
			if (p.level().clip(new ClipContext(to.add(0, 0.5, 0), to.add(0, -1.5, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return;
		}
		// 地上は摩擦で速さの約2.2倍、空中は約8倍進む
		double speed = distance * (p.onGround() ? 0.45 : 0.14);
		p.setDeltaMovement(dir.x * speed, Math.min(0, p.getKnownMovement().y), dir.z * speed);
		p.hurtMarked = true;
	}

	static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, net.minecraft.sounds.SoundSource.PLAYERS, volume, pitch);
	}
}
