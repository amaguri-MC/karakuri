package amaguri.karakuri.weapon;

import amaguri.karakuri.Aim;
import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import amaguri.karakuri.mission.Vents;
import java.util.ArrayList;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 近接の新しい4種。打出=当てるほど熱が上がる、十尺=一列に届き、ためで手繰る、一筆=線が残って遅れて斬る、
 * 幕引き=拍に合わせると響きが広がる。サーバースレッド専用。
 */
final class Strikes {
	/** 1人分の熱と拍。時刻はその次元の gameTime。 */
	private static final class Flow {
		int heat, beat;
		long warm, struck = Long.MIN_VALUE / 2;
	}

	/** 宙に残っている線。 */
	private record Ink(UUID owner, ResourceKey<Level> level, List<Vec3> points, long at, float damage, boolean heavy) {}

	private static final int INK_LIMIT = 6;
	private static final Map<UUID, Flow> FLOWS = new HashMap<>();
	private static final List<Ink> INKS = new ArrayList<>();
	/** WeaponInit の tick。遅れて鳴る音に使う。 */
	private static long now;

	private Strikes() {}

	private static Flow flow(ServerPlayer p) {
		return FLOWS.computeIfAbsent(p.getUUID(), k -> new Flow());
	}

	private static int heat(ServerPlayer p) {
		Flow f = FLOWS.get(p.getUUID());
		return f == null || p.level().getGameTime() - f.warm > StrikeRules.HEAT_KEEP ? 0 : f.heat;
	}

	/** 歯車を掛ける前の振る間隔。打出だけは熱で縮む。 */
	static int interval(ServerPlayer p, Weapon w) {
		return w == Weapon.UCHIDE ? StrikeRules.heatInterval(w.interval, heat(p)) : w.interval;
	}

	static void swing(ServerPlayer p, Weapon w, MeleeRules.Move move, int stage) {
		p.swing(InteractionHand.MAIN_HAND, true);
		Vec3 aim = Aim.dir(p);
		float yaw = MeleeRules.yawOf(aim, p.getYRot());
		float base = (float) (w.damage * Loadout.stat(p, Stat.MELEE_DAMAGE));
		int kind = switch (move) {
			case COMBO -> ShotPayload.COMBO;
			case HEAVY -> ShotPayload.HEAVY;
			case AIR -> ShotPayload.AIR;
			case SLIDE -> ShotPayload.SLIDE;
		};
		if (move == MeleeRules.Move.SLIDE) Combat.push(p, yaw, 2);
		boolean any = switch (w) {
			case UCHIDE -> mallets(p, move, stage, kind, aim, yaw, base);
			case JUSSHAKU -> ruler(p, move, stage, kind, aim, yaw, base);
			case HITOFUDE -> brush(p, move, stage, kind, aim, yaw, base);
			default -> clappers(p, move, stage, kind, aim, yaw, base);
		};
		if (any) Combat.ping(p, stage >= 3 || move == MeleeRules.Move.HEAVY ? 1.6f : 1.0f);
		if (w != Weapon.MAKUHIKI) Combat.noise(p, p.position(), w.noise);
	}

	// ===== 打出 =====

	private static boolean mallets(ServerPlayer p, MeleeRules.Move move, int stage, int kind, Vec3 aim, float yaw, float base) {
		Weapon w = Weapon.UCHIDE;
		ServerLevel level = p.level();
		Flow f = flow(p);
		int heat = heat(p);
		boolean heavy = move == MeleeRules.Move.HEAVY, jackpot = StrikeRules.jackpot(move, stage, heat);
		Combat.show(p, w, kind, ShotPayload.longer(StrikeRules.pack(stage, heat, 0), Combat.reach(p)), p.position(), aim);
		Vec3 front = front(p, yaw);
		float hot = heat / (float) StrikeRules.HEAT_MAX;
		play(level, front, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.8f, (stage == 2 ? 0.8f : 0.7f) + 0.6f * hot);
		play(level, front, SoundEvents.WOOD_HIT, 0.9f, 0.7f + 0.5f * hot);
		if (hot >= 0.5f) play(level, front, SoundEvents.BELL_BLOCK, 0.12f + 0.2f * hot, 1.5f + 0.3f * hot);
		if (heavy || jackpot || move == MeleeRules.Move.AIR) {
			play(level, front, SoundEvents.MACE_SMASH_GROUND, 0.9f, heavy ? 0.7f : 1.1f);
			play(level, front, SoundEvents.BELL_BLOCK, 0.5f, heavy ? 0.6f : 0.9f);
		}
		float damage = base * StrikeRules.heatPower(move, heat);
		Set<GuardEntity> hit = sweep(p, w, move, yaw, MeleeRules.range(w.range, move) * Combat.reach(p), MeleeRules.arc(90, move), damage, aim, move != MeleeRules.Move.SLIDE);
		if (heavy || jackpot) {
			// 床を打った響きが、まわりの足元をすくう
			Vec3 at = p.position().add(Vec3.directionFromRotation(0, yaw).scale(1.8));
			double r = (heavy ? StrikeRules.SLAM_HEAVY_RADIUS : StrikeRules.SLAM_RADIUS) * Combat.reach(p);
			for (GuardEntity g : around(p, at.add(0, 0.6, 0), r)) {
				if (Math.abs(g.getY() - p.getY()) > 1.5) continue;
				if (!hit.contains(g)) hurt(p, g, damage / 2, null, 0);
				shove(g, g.position().subtract(p.position()), 0.7, 0.32);
				hit.add(g);
			}
			Crates.blast(level, at.add(0, 0.6, 0), r, p, damage / 2);
		}
		if (heavy) f.heat = 0;
		else if (!hit.isEmpty()) {
			f.heat = Math.min(StrikeRules.HEAT_MAX, heat + 1);
			f.warm = level.getGameTime();
		}
		return !hit.isEmpty();
	}

	// ===== 十尺 =====

	private static boolean ruler(ServerPlayer p, MeleeRules.Move move, int stage, int kind, Vec3 aim, float yaw, float base) {
		Weapon w = Weapon.JUSSHAKU;
		ServerLevel level = p.level();
		Vec3 front = front(p, yaw);
		boolean heavy = move == MeleeRules.Move.HEAVY;
		float damage = base * MeleeRules.power(move, stage);
		// 折れ目が順に開く音
		for (int i = 0; i < 4; i++) {
			Arts.later(now + i, level, front, i % 2 == 0 ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.BAMBOO_WOOD_HIT, 0.4f, 1.3f + 0.15f * i);
		}
		play(level, front, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, heavy ? 0.8f : 1.5f);
		if (move == MeleeRules.Move.AIR || move == MeleeRules.Move.COMBO && stage == 2) {
			Combat.show(p, w, kind, ShotPayload.longer(StrikeRules.pack(stage, 0, 0), Combat.reach(p)), p.position(), aim);
			// 半ばまで開いて払う
			return !sweep(p, w, move, yaw, (move == MeleeRules.Move.AIR ? 4.5 : 5) * Combat.reach(p), move == MeleeRules.Move.AIR ? 360 : 120, damage, aim, false).isEmpty();
		}
		double reach = StrikeRules.reach(kind) * Combat.reach(p);
		Vec3 eye = p.getEyePosition(), end = eye.add(aim.scale(reach));
		// 箱は突き抜け、壁で止まる
		for (int i = 0; i < 4; i++) {
			BlockHitResult wall = clip(p, eye, eye.add(aim.scale(reach)));
			end = wall.getType() == HitResult.Type.MISS ? eye.add(aim.scale(reach)) : wall.getLocation();
			if (wall.getType() == HitResult.Type.MISS) break;
			Vents.hit(level, wall.getBlockPos(), p, damage);
			if (!Crates.hit(level, wall.getBlockPos(), p, damage) || !level.getBlockState(wall.getBlockPos()).isAir()) break;
		}
		Combat.show(p, w, kind, ShotPayload.longer(StrikeRules.pack(stage, Math.min(15, (int) Math.ceil(end.distanceTo(eye) / Combat.reach(p))), 0), Combat.reach(p)), p.position(), aim);
		boolean any = false;
		double wide = heavy ? 0.7 : 0.5;
		for (GuardEntity g : Combat.guards(level, new AABB(eye, end).inflate(2))) {
			// 背の低い人形にも届くよう、上下だけ広く見る
			AABB box = g.getBoundingBox().inflate(wide, 0.7, wide);
			if (!box.contains(eye) && box.clip(eye, end).isEmpty() || !p.hasLineOfSight(g)) continue;
			double flat = Combat.flat(p, g);
			hurt(p, g, flat - g.getBbWidth() / 2 >= StrikeRules.TIP ? damage * StrikeRules.TIP_POWER : damage, aim, reach);
			if (heavy && g.isAlive() && !g.isBoss() && !g.isNoGravity()) {
				// 先のかぎで手繰り寄せる
				Vec3 back = p.position().subtract(g.position()).multiply(1, 0, 1);
				double pull = StrikeRules.haul(flat) * weight(g);
				if (back.lengthSqr() > 1.0e-4) back = back.normalize().scale(pull);
				g.setDeltaMovement(back.x, pull > 0.1 ? 0.2 : 0, back.z);
			}
			any = true;
		}
		if (heavy) Arts.later(now + 9, level, front, SoundEvents.WOODEN_TRAPDOOR_CLOSE, 0.8f, 0.9f);
		if (any) play(level, end, SoundEvents.BAMBOO_WOOD_HIT, 1.0f, 0.8f);
		return any;
	}

	// ===== 一筆 =====

	private static boolean brush(ServerPlayer p, MeleeRules.Move move, int stage, int kind, Vec3 aim, float yaw, float base) {
		Weapon w = Weapon.HITOFUDE;
		ServerLevel level = p.level();
		Vec3 front = front(p, yaw);
		boolean heavy = move == MeleeRules.Move.HEAVY;
		Combat.show(p, w, kind, ShotPayload.longer(StrikeRules.pack(stage, 0, 0), Combat.reach(p)), p.position(), aim);
		play(level, front, SoundEvents.BRUSH_GENERIC, 1.0f, heavy ? 0.6f : 0.9f + 0.15f * stage);
		play(level, front, SoundEvents.INK_SAC_USE, 0.5f, 0.8f);
		play(level, front, SoundEvents.PLAYER_ATTACK_SWEEP, 0.35f, 0.7f);
		float first = base * (heavy ? 0.3f : StrikeRules.INK_NOW * MeleeRules.power(move, stage));
		boolean any = !sweep(p, w, move, yaw, MeleeRules.range(w.range, move) * Combat.reach(p), MeleeRules.arc(110, move), first, aim, move != MeleeRules.Move.SLIDE).isEmpty();
		// 壁の向こうへ出た所は斬らない
		Vec3 eye = p.getEyePosition();
		List<Vec3> points = new ArrayList<>();
		for (Vec3 v : StrikeRules.ink(kind, stage, p.position(), aim, Combat.reach(p))) if (Combat.clear(p, eye, v)) points.add(v);
		if (INKS.stream().filter(i -> i.owner.equals(p.getUUID())).count() < INK_LIMIT && !points.isEmpty()) {
			INKS.add(new Ink(p.getUUID(), level.dimension(), points, level.getGameTime() + StrikeRules.inkDelay(kind),
				base * StrikeRules.inkLater(move, stage), heavy));
		}
		return any;
	}

	/** 線が斬る。 */
	private static void cut(ServerPlayer p, Ink ink) {
		ServerLevel level = p.level();
		AABB all = new AABB(ink.points.get(0), ink.points.get(0));
		for (Vec3 v : ink.points) all = all.minmax(new AABB(v, v));
		Vec3 mid = all.getCenter();
		play(level, mid, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, ink.heavy ? 0.7f : 1.4f);
		play(level, mid, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, ink.heavy ? 0.6f : 0.9f);
		if (ink.heavy) play(level, mid, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
		boolean any = false;
		for (GuardEntity g : Combat.guards(level, all.inflate(1.2))) {
			AABB box = g.getBoundingBox().inflate(0.7);
			// 円は、くぐろうとした中の人形も斬る
			if (ink.points.stream().noneMatch(box::contains) && !(ink.heavy && box.contains(mid))) continue;
			hurt(p, g, ink.damage, null, 0);
			any = true;
		}
		Crates.blast(level, mid, ink.heavy ? 1.6 : 1.2, p, ink.damage);
		if (any) Combat.ping(p, 1.8f);
	}

	// ===== 幕引き =====

	private static boolean clappers(ServerPlayer p, MeleeRules.Move move, int stage, int kind, Vec3 aim, float yaw, float base) {
		Weapon w = Weapon.MAKUHIKI;
		ServerLevel level = p.level();
		Flow f = flow(p);
		long time = level.getGameTime();
		boolean heavy = move == MeleeRules.Move.HEAVY;
		int period = StrikeRules.beatPeriod(WeaponInit.interval(p, w));
		int beat = heavy ? time - f.struck <= period + StrikeRules.BEAT_LATE + 20 ? f.beat : 0 : StrikeRules.beat(f.beat, time - f.struck, period);
		f.beat = heavy ? 0 : beat;
		f.struck = time;
		Combat.show(p, w, kind, ShotPayload.longer(StrikeRules.pack(stage, beat, period), Combat.reach(p)), p.position(), aim);
		Vec3 front = front(p, yaw);
		play(level, front, SoundEvents.CHERRY_WOOD_HIT, 1.2f, 1.5f);
		play(level, front, SoundEvents.NOTE_BLOCK_HAT.value(), 1.0f, 0.7f);
		if (beat > 0) play(level, front, SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 0.9f, 0.6f + 0.2f * beat);
		if (heavy || beat >= StrikeRules.BEAT_MAX) play(level, front, SoundEvents.BELL_RESONATE, 0.7f, heavy ? 0.9f : 1.5f);
		float damage = base * StrikeRules.beatPower(move, beat);
		Set<GuardEntity> hit = sweep(p, w, move, yaw, MeleeRules.range(w.range, move) * Combat.reach(p), MeleeRules.arc(90, move), damage, aim, move != MeleeRules.Move.SLIDE);
		double echo = StrikeRules.echo(heavy, beat) * Combat.reach(p);
		if (echo > 0) {
			Vec3 at = p.position().add(0, 1, 0);
			for (GuardEntity g : around(p, at, echo)) {
				if (!hit.add(g)) continue;
				hurt(p, g, damage * StrikeRules.echoPower(heavy), null, 0);
				if (heavy || beat >= StrikeRules.BEAT_MAX) shove(g, g.position().subtract(p.position()), 0.5, 0.15);
			}
			Crates.blast(level, at, Math.min(4, echo), p, damage * StrikeRules.echoPower(heavy));
		}
		// 響きが広いほど、よく聞こえる
		Combat.noise(p, p.position(), w.noise + 2 * beat);
		return !hit.isEmpty();
	}

	// ===== 共通 =====

	private static Vec3 front(ServerPlayer p, float yaw) {
		return p.position().add(Vec3.directionFromRotation(0, yaw).scale(1.4)).add(0, 1.1, 0);
	}

	private static BlockHitResult clip(ServerPlayer p, Vec3 from, Vec3 to) {
		return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
	}

	/** 前の扇を打つ。近い相手へは吸い付き、箱と換気扇にも当たる。 */
	private static Set<GuardEntity> sweep(ServerPlayer p, Weapon w, MeleeRules.Move move, float yaw, double range, double arc, float damage, Vec3 aim, boolean lunges) {
		ServerLevel level = p.level();
		GuardEntity near = null;
		double lunge = 0;
		if (lunges && move != MeleeRules.Move.AIR) {
			near = Combat.lungeTarget(p, yaw, range);
			if (near != null) {
				lunge = MeleeRules.lunge(Combat.flat(p, near) - near.getBbWidth() / 2, range);
				if (lunge > 0.1) Combat.push(p, yaw, lunge);
			}
		}
		Set<GuardEntity> hit = new HashSet<>();
		for (GuardEntity g : Combat.guards(level, p.getBoundingBox().inflate(range + MeleeRules.MAX_LUNGE + 2))) {
			double dx = g.getX() - p.getX(), dz = g.getZ() - p.getZ(), flat = Combat.flat(p, g);
			AABB box = g.getBoundingBox();
			double reach = g == near ? range + lunge : range;
			if (flat - g.getBbWidth() / 2 > reach || box.maxY < p.getY() - (move == MeleeRules.Move.AIR ? 3 : 1) || box.minY > p.getY() + 3) continue;
			if (flat > 0.5 && !WeaponMath.inArc(yaw, dx, dz, arc) || !p.hasLineOfSight(g)) continue;
			hurt(p, g, damage, aim, reach);
			hit.add(g);
		}
		Vec3 eye = p.getEyePosition();
		BlockHitResult block = clip(p, eye, eye.add(aim.scale(range + 0.5)));
		if (block.getType() != HitResult.Type.MISS) {
			Vents.hit(level, block.getBlockPos(), p, damage);
			Crates.hit(level, block.getBlockPos(), p, damage);
		}
		Crates.sweep(level, p, yaw, range, arc, damage);
		return hit;
	}

	/** 中心から r 以内で、壁に隠れていない人形。 */
	private static List<GuardEntity> around(ServerPlayer p, Vec3 at, double r) {
		List<GuardEntity> out = Combat.guards(p.level(), new AABB(at, at).inflate(r + 0.5));
		out.removeIf(g -> g.getBoundingBox().distanceToSqr(at) > r * r || !Combat.clear(p, at, Combat.center(g)) && !p.hasLineOfSight(g));
		return out;
	}

	/** 1体を傷つける。aim があれば頭を見る。離れた所からの背後は、飛び道具と同じ2倍までで一撃にはならない。 */
	private static void hurt(ServerPlayer p, GuardEntity g, float amount, Vec3 aim, double reach) {
		if (!g.isAlive()) return;
		Vec3 eye = p.getEyePosition();
		Vec3 aimed = aim == null ? null : g.getBoundingBox().inflate(0.15).clip(eye, eye.add(aim.scale(reach + 3))).orElse(null);
		boolean head = aimed != null && Combat.head(g, aimed), crit = Combat.crit(p), behind = Combat.behind(p, g);
		Vec3 at = aimed != null ? aimed : Combat.center(g);
		if (behind && !g.isBoss() && Combat.flat(p, g) > StrikeRules.NEAR) {
			Combat.shot(p, g, head ? amount * MeleeRules.HEAD_POWER : amount, false, at, crit, head, Stat.MELEE_DAMAGE);
			return;
		}
		float before = g.getHealth();
		g.invulnerableTime = 0;
		g.hurtServer(p.level(), p.level().damageSources().playerAttack(p), MeleeRules.damage(amount * Combat.trim(p, g, Stat.MELEE_DAMAGE), crit, head, Combat.critPower(p, g)));
		Combat.tell(p, g, before - Math.max(0, g.getHealth()), at,
			(behind ? Combat.BEHIND : 0) | (crit ? Combat.CRIT : 0) | (head ? Combat.HEAD : 0));
	}

	/** 押したり引いたりした時の動きやすさ。親方は動かない。 */
	private static double weight(GuardEntity g) {
		return g.isBoss() ? 0 : g.isLeader() || g.kind() == GuardKind.RAMMER || g.kind() == GuardKind.SHIELD || g.kind() == GuardKind.DRUMMER ? 0.5 : 1;
	}

	private static void shove(GuardEntity g, Vec3 to, double power, double up) {
		double k = weight(g);
		Vec3 dir = to.multiply(1, 0, 1);
		if (k <= 0 || !g.isAlive() || g.isNoGravity() || dir.lengthSqr() < 1.0e-4) return;
		dir = dir.normalize().scale(power * k);
		g.push(dir.x, up * k, dir.z);
	}

	private static void play(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		Combat.sound(level, at, s, volume, pitch);
	}

	static void tick(MinecraftServer server, long weaponNow) {
		now = weaponNow;
		if (INKS.isEmpty()) return;
		for (Ink ink : List.copyOf(INKS)) {
			ServerPlayer p = Arts.owner(server, ink.owner, ink.level);
			if (p == null) {
				INKS.remove(ink);
			} else if (p.level().getGameTime() >= ink.at) {
				INKS.remove(ink);
				cut(p, ink);
			}
		}
	}

	static void clear(UUID id) {
		FLOWS.remove(id);
		INKS.removeIf(i -> i.owner.equals(id));
	}

	static void clearAll() {
		FLOWS.clear();
		INKS.clear();
	}
}
