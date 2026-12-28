package amaguri.karakuri.outfit;

import amaguri.karakuri.Tune;
import amaguri.karakuri.guard.GuardEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 影絵師。影を渡り、縫い、闇を下ろす。見た目は TrickPayload で送り、形は NightArt が描く。 */
final class Shadow {
	/** とばりの中から攻撃した時刻（闇討ち）。 */
	static final Map<UUID, Long> AMBUSH = new HashMap<>();

	private Shadow() {}

	static boolean use(ServerPlayer p, int skill) {
		return switch (skill) {
			case 0 -> step(p);
			case 1 -> reveal(p);
			case 2 -> bind(p);
			default -> veil(p);
		};
	}

	/** 立った姿勢で pos に立ってもブロックに埋まらないか。 */
	static boolean fits(ServerPlayer p, Vec3 pos) {
		return p.level().noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(pos).deflate(1.0e-6));
	}

	// ===== 影渡り =====

	/** 見えている床の上面だけに移る（壁抜けしない）。元の場所には影が残り、すぐに弾ける。 */
	private static boolean step(ServerPlayer p) {
		if (p.isPassenger()) return Marks.no("ここでは使えない");
		ServerLevel level = p.level();
		Tune tune = Tune.of(p);
		Vec3 eye = p.getEyePosition();
		BlockHitResult hit = Trick.clip(level, eye, eye.add(amaguri.karakuri.Aim.dir(p).scale(SkillMath.stepRange(tune))), p);
		if (hit.getType() == HitResult.Type.MISS) return Marks.no("遠くて届かない");
		if (hit.getDirection() != Direction.UP) return Marks.no("床を狙う");
		Vec3 point = hit.getLocation();
		BlockPos block = hit.getBlockPos();
		Vec3 to = fits(p, point) ? point : new Vec3(block.getX() + 0.5, point.y, block.getZ() + 0.5);
		if (!fits(p, to)) return Marks.no("狭くて立てない");
		Vec3 from = p.position();
		if (!p.teleportTo(level, to.x, to.y, to.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) return Marks.no("移れなかった");
		p.resetFallDistance();
		Vec3 d = to.subtract(from);
		// size は床に沿った長さ、data は高さの差（cm、+1000m して正にする）
		Trick.show(level, TrickPayload.STEP, p.getId(), 26, from, Trick.yaw(d), Math.max(0.1, d.horizontalDistance()), (int) Math.round((d.y + 1000) * 100));
		Effects.replace(new Hush(p, SkillMath.stepHush(tune)), Hush.class);
		Effects.replace(new Slip(p), Slip.class);
		Effects.add(new Echo(p, from, SkillMath.stepBlast(tune)));
		Effects.sound(level, from, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7f, 0.7f);
		Effects.sound(level, to, SoundEvents.PHANTOM_FLAP, 0.6f, 1.5f);
		return true;
	}

	/** 影渡りの後、足音が消えている間。 */
	static final class Hush extends Effect {
		Hush(ServerPlayer p, int ticks) {
			super(p, ticks);
		}
	}

	/** 影から出た直後の、人形の目に映らない間。攻撃すると終わる。 */
	static final class Slip extends Effect {
		Slip(ServerPlayer p) {
			super(p, SkillMath.STEP_SLIP);
		}
	}

	/** 元いた所に残した影。0.6秒後に弾ける。誰の仕業かは分からない。 */
	private static final class Echo extends Effect {
		private final ServerLevel level;
		private final Vec3 at;
		private final double radius;

		Echo(ServerPlayer p, Vec3 at, double radius) {
			super(p, 12);
			level = p.level();
			this.at = at;
			this.radius = radius;
			Trick.show(level, TrickPayload.ECHO, p.getId(), 26, at, p.getYRot(), radius, 0);
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			Effects.sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.8f);
			Effects.sound(level, at, SoundEvents.PHANTOM_BITE, 1f, 0.8f);
			int hits = 0;
			for (GuardEntity g : Targets.around(level, at.add(0, 1, 0), radius)) {
				if (!Trick.fair(g) || !Effects.visible(level, at.add(0, 1, 0), Targets.center(g), p)) continue;
				Trick.sly(level, p, g, tune.hit(26, g.isBoss()));
				hits++;
			}
			if (hits > 0) Marks.good(p, "残した影が命中 " + hits + "体");
		}
	}

	// ===== 透かし絵 =====

	/** 透かして見えている人形。その間は脆い。 */
	static final class Seen extends Effect {
		final List<GuardEntity> guards;

		Seen(ServerPlayer p, List<GuardEntity> guards, int ticks) {
			super(p, ticks);
			this.guards = new ArrayList<>(guards);
		}

		@Override
		void end() {
			for (GuardEntity g : guards) Marks.clear(g, Mark.SEEN);
		}
	}

	private static boolean reveal(ServerPlayer p) {
		Tune tune = Tune.of(p);
		ServerLevel level = p.level();
		double radius = SkillMath.seeRange(tune);
		List<GuardEntity> guards = Targets.around(level, p.position(), radius);
		guards.removeIf(g -> !Trick.fair(g));
		if (guards.isEmpty()) return Marks.no("近くに人形がいない");
		int ticks = SkillMath.seeTicks(tune);
		Effects.replace(new Seen(p, guards, ticks), Seen.class);
		for (GuardEntity g : guards) {
			g.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
			Marks.put(g, Mark.SEEN, 1, ticks, p);
		}
		Trick.show(level, TrickPayload.SEE, p.getId(), 40, p.position(), p.getYRot(), radius, 0);
		Effects.sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.6f);
		Effects.sound(level, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.4f, 0.6f);
		Effects.sound(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.8f);
		return true;
	}

	// ===== 影ぬい =====

	/** 狙った1体と、そのそばの2体までの影を縫う。 */
	private static boolean bind(ServerPlayer p) {
		Tune tune = Tune.of(p);
		ServerLevel level = p.level();
		GuardEntity main = Targets.aimed(p, SkillMath.bindRange(tune));
		if (main == null) return false;
		List<GuardEntity> all = Targets.around(level, main.position(), SkillMath.bindReach(tune));
		all.removeIf(g -> g == main || !Trick.fair(g) || !Effects.visible(level, Targets.center(main), Targets.center(g), p));
		all.sort(Comparator.comparingDouble(g -> g.distanceToSqr(main)));
		all.add(0, main);
		int sewn = 0;
		for (GuardEntity g : all) {
			if (sewn >= SkillMath.BIND_COUNT) break;
			if (!Trick.fair(g)) continue;
			int want = SkillMath.bindTicks(tune, g.isBoss());
			int ticks = Craft.grip(g, g.isLeader() ? (int) (want * 0.6) : want);
			if (ticks < 10) continue;
			for (Bind old : Effects.all(Bind.class)) if (old.guard == g) Effects.remove(old);
			Effects.add(new Bind(p, g, ticks));
			g.getNavigation().stop();
			sewn++;
		}
		if (sewn == 0) return Marks.no("この影はもう縫えない");
		Effects.sound(level, main.position(), SoundEvents.TRIDENT_HIT_GROUND, 1.4f, 1.4f);
		Effects.sound(level, main.position(), SoundEvents.CHAIN_PLACE, 1.4f, 0.6f);
		Effects.sound(level, main.position(), SoundEvents.CROSSBOW_LOADING_END.value(), 1f, 0.7f);
		return true;
	}

	static final class Bind extends Effect {
		final GuardEntity guard;
		private final ServerLevel level;
		private final int id;

		Bind(ServerPlayer p, GuardEntity guard, int ticks) {
			super(p, ticks);
			this.guard = guard;
			level = p.level();
			id = Trick.show(level, TrickPayload.SEW, guard.getId(), ticks, guard.position(), guard.yBodyRot, Math.max(0.5, guard.getBbWidth()), 0);
			Marks.put(guard, Mark.STITCH, 1, ticks, p);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			return guard.isAlive() && !guard.isRemoved();
		}

		@Override
		void end() {
			Marks.clear(guard, Mark.STITCH);
			Trick.end(level, id, 1);
			Effects.sound(level, guard.position(), SoundEvents.LEAD_BREAK, 0.8f, 1.2f);
		}
	}

	// ===== 夜のとばり =====

	private static boolean veil(ServerPlayer p) {
		ServerLevel level = p.level();
		// 前のとばりを先に解かないと、掛け直した透明化まで消える
		Effects.drop(Veil.class, p.getUUID());
		long now = level.getGameTime();
		if (Craft.STEALTH.room(p.getUUID(), now) < 40) return Marks.no("隠れ続けすぎた");
		Veil veil = new Veil(p, Craft.STEALTH.grant(p.getUUID(), now, SkillMath.veilTicks(Tune.of(p))));
		int friends = 0;
		for (ServerPlayer q : level.players()) {
			if (!q.isAlive() || q.isSpectator() || !OutfitMath.within(p.position(), q.position(), veil.radius)) continue;
			veil.hidden.add(q.getUUID());
			q.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, veil.duration, 0, false, false));
			friends++;
		}
		Effects.add(veil);
		// 闇が下りた瞬間、まわりの人形は全員が相手を見失う
		OutfitInit.dazzle(p, p.getEyePosition(), veil.radius, SkillMath.VEIL_BLIND);
		Marks.good(p, friends > 1 ? "闇に隠れた " + friends + "人" : "闇に隠れた");
		Effects.sound(level, p.position(), SoundEvents.PHANTOM_AMBIENT, 1.4f, 0.5f);
		Effects.sound(level, p.position(), SoundEvents.WOOL_PLACE, 2f, 0.5f);
		Effects.sound(level, p.position(), SoundEvents.BELL_RESONATE, 1.2f, 0.5f);
		return true;
	}

	/** 夜のとばり。人形から見えず、最初の一撃が重い。攻撃した人は解ける。 */
	static final class Veil extends Effect {
		final Set<UUID> hidden = new HashSet<>();
		final double radius;
		private final ServerLevel level;
		private final int id;

		Veil(ServerPlayer p, int ticks) {
			super(p, ticks);
			level = p.level();
			radius = SkillMath.veilRadius(tune);
			id = Trick.show(level, TrickPayload.VEIL, p.getId(), ticks, p.position(), p.getYRot(), radius, 0);
		}

		void show(UUID id) {
			if (!hidden.remove(id)) return;
			if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer q) q.removeEffect(MobEffects.INVISIBILITY);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			// 残り1秒を音で知らせる
			if (age == duration - 20) Effects.sound(level, p.position(), SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 0.6f);
			return !hidden.isEmpty();
		}

		@Override
		void end() {
			for (UUID id : List.copyOf(hidden)) show(id);
			Craft.STEALTH.cut(owner, level.getGameTime());
			Trick.end(level, id, 1);
		}
	}
}
