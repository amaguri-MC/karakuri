package amaguri.karakuri.outfit;

import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Tune;
import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.Crates;
import amaguri.karakuri.mission.MansionBlocks;
import amaguri.karakuri.mission.MissionInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.move.MoveMath;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 奈落番。舞台の床・回り戸・幕を操る。 */
final class StageHand {
	private StageHand() {}

	static void init() {
		RiserBlock.init();
	}

	static boolean use(ServerPlayer p, int skill) {
		if (!Realms.ours(p.level())) return Marks.no("ここでは使えない");
		return switch (skill) {
			case 0 -> rise(p);
			case 1 -> pit(p);
			case 2 -> swap(p);
			default -> finale(p);
		};
	}

	// ===== せり上がり =====

	/** 下を狙っていればその床（12m以内）、そうでなければ足元の床から。 */
	private static boolean rise(ServerPlayer p) {
		if (p.isPassenger()) return Marks.no("ここでは使えない");
		ServerLevel level = p.level();
		// 前のせりは先に下ろす（置き場所の空きを見る前に）
		Effects.drop(Riser.class, p.getUUID());
		Vec3 eye = p.getEyePosition();
		BlockHitResult hit = Trick.clip(level, eye, eye.add(amaguri.karakuri.Aim.dir(p).scale(SkillMath.riserRange(Tune.of(p)))), p);
		Riser r = null;
		// ふつうに前を見ている時は足元。はっきり下を狙った時だけ、その床へ
		if (hit.getType() != HitResult.Type.MISS && hit.getDirection() == Direction.UP
			&& InkMath.aimsFloor(hit.getLocation().subtract(eye).normalize().y, hit.getLocation().subtract(p.position()).horizontalDistance())) r = Riser.plan(p, level, hit.getBlockPos());
		if (r == null) {
			Vec3 under = Trick.floor(level, p.position(), 3, p);
			if (under == null) return Marks.no("足元に床がない");
			r = Riser.plan(p, level, BlockPos.containing(under.x, under.y - 0.01, under.z));
		}
		if (r == null) return Marks.no("ここにはせりを出せない");
		Effects.add(r);
		r.start();
		return true;
	}

	/** そこに今も使っているせりがあるか（ブロックが自分で消えるかを決める）。 */
	static boolean holds(ServerLevel level, BlockPos pos) {
		for (Riser r : Effects.all(Riser.class)) if (r.level == level && r.placed.contains(pos)) return true;
		return false;
	}

	/** せり。上の者を押し上げ、体が抜けた所から順に固める。8秒で下がり、置いた所だけを空気へ戻す。 */
	private static final class Riser extends Effect {
		final ServerLevel level;
		final Set<BlockPos> placed = new HashSet<>();
		private final List<BlockPos> columns;
		private final BlockPos base;
		private final int height;
		private final int mask;
		private int id = -1;

		private Riser(ServerPlayer p, ServerLevel level, BlockPos base, List<BlockPos> columns, int mask, int height) {
			super(p, SkillMath.riserTicks(Tune.of(p)));
			this.level = level;
			this.base = base;
			this.columns = columns;
			this.mask = mask;
			this.height = height;
		}

		/** 置ける柱を選ぶ。真ん中が使えない・狭すぎる・設備や扉口のそばなら null。 */
		static Riser plan(ServerPlayer p, ServerLevel level, BlockPos floor) {
			BlockPos base = floor.above();
			int most = SkillMath.riserHeight(Tune.of(p));
			if (MissionInit.doorway(level, Vec3.atBottomCenterOf(base))) return null;
			for (BlockPos q : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, most, 2))) {
				BlockState s = level.getBlockState(q);
				if (s.is(MansionBlocks.CONSOLE) || s.is(MansionBlocks.GATE) || s.is(MansionBlocks.VENT) || s.is(MansionBlocks.DRAFT)
					|| s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof LadderBlock) return null;
			}
			// 宝・昇降台・仕掛けは、飾りの実体で置いてある
			AABB zone = new AABB(base).inflate(1, 0, 1).expandTowards(0, most, 0);
			if (!level.getEntitiesOfClass(Display.class, zone.inflate(0.5), d -> !(d instanceof Display.TextDisplay) && !d.entityTags().contains(Effects.TAG)).isEmpty()) return null;
			if (!level.getEntitiesOfClass(BossEntity.class, zone).isEmpty()) return null;

			int height = most, mask = 0;
			List<BlockPos> columns = new ArrayList<>();
			for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) {
				BlockPos foot = base.offset(x, 0, z);
				int room = level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP) ? space(level, foot, most) : 0;
				boolean center = x == 0 && z == 0;
				if (center && room < 1) return null;
				// 真ん中より低くしか上がれない柱は使わない（段を作らない）
				if (center) height = Math.min(height, room);
				if (room >= 1) {
					columns.add(foot);
					mask |= 1 << x + 1 + (z + 1) * 3;
				}
			}
			for (Iterator<BlockPos> it = columns.iterator(); it.hasNext();) {
				BlockPos foot = it.next();
				if (space(level, foot, most) >= height) continue;
				it.remove();
				mask &= ~(1 << foot.getX() - base.getX() + 1 + (foot.getZ() - base.getZ() + 1) * 3);
			}
			return columns.size() < 4 ? null : new Riser(p, level, base.immutable(), columns, mask, height);
		}

		/** 何段まで上がれるか。せりになる所は空気だけ、その上は跳ね上がった人の頭がつかえない3マスがあいていること。 */
		private static int space(ServerLevel level, BlockPos foot, int most) {
			int solid = 0, open = 0;
			while (solid < most && level.getBlockState(foot.above(solid)).isAir()) solid++;
			// 明かりなど、体の通る物は頭の上にあってよい
			while (open < most + 3 && level.getBlockState(foot.above(open)).getCollisionShape(level, foot.above(open)).isEmpty()) open++;
			return Math.max(0, Math.min(solid, open - 3));
		}

		void start() {
			id = Trick.show(level, TrickPayload.RISER, 0, duration, Vec3.atBottomCenterOf(base), 0, height, InkMath.packRiser(mask, height));
			double up = MoveMath.velocityForHeight(height + 0.7);
			for (Entity e : level.getEntities((Entity) null, new AABB(base).inflate(1, 0, 1).expandTowards(0, 1.5, 0),
				e -> !(e instanceof Display) && !e.isSpectator() && !e.isPassenger())) {
				if (!over(e)) continue;
				if (e instanceof GuardEntity g) {
					if (!Trick.fair(g) || g.isBoss()) continue;
					g.getNavigation().stop();
					g.drowse(40);
					Trick.sly(level, owner(), g, tune.hit(InkMath.RISER_DAMAGE));
				}
				Vec3 v = e.getDeltaMovement();
				e.setDeltaMovement(v.x * 0.4, up, v.z * 0.4);
				e.hurtMarked = true;
				e.resetFallDistance();
			}
			Vec3 at = Vec3.atBottomCenterOf(base);
			Crates.blast(level, at.add(0, 0.6, 0), 1.6, owner(), tune.hit(InkMath.RISER_DAMAGE));
			Effects.particles(level, ParticleTypes.POOF, at.add(0, 0.1, 0), 24, 1.2, 0.02);
			Effects.sound(level, at, SoundEvents.PISTON_EXTEND, 1.2f, 0.6f);
			Effects.sound(level, at, SoundEvents.CHAIN_PLACE, 1.2f, 0.7f);
		}

		private ServerPlayer owner() {
			return level.getServer().getPlayerList().getPlayer(owner);
		}

		private boolean over(Entity e) {
			for (BlockPos c : columns) if (new AABB(c).expandTowards(0, height - 1, 0).intersects(e.getBoundingBox())) return true;
			return false;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == 6) Effects.sound(level, Vec3.atBottomCenterOf(base), SoundEvents.WOOD_PLACE, 1.4f, 0.5f);
			if (age > duration - 12) return true;
			// 頭を打つなどして乗りそこねた者を、もう一度押し上げる
			if (age >= 12 && age <= 60 && age % 12 == 0) {
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(base).inflate(1, 0, 1).expandTowards(0, height - 1.01, 0), e -> !e.isSpectator() && !e.isPassenger())) {
					double left = base.getY() + height - e.getY();
					if (left < 0.05 || !over(e) || e instanceof GuardEntity g && (g.isBoss() || !Trick.fair(g))) continue;
					e.setDeltaMovement(0, MoveMath.velocityForHeight(left + 0.6), 0);
					e.hurtMarked = true;
				}
			}
			for (BlockPos c : columns) {
				for (int i = 0; i < height && age >= InkMath.layerAt(i); i++) {
					BlockPos at = c.above(i);
					if (placed.contains(at)) continue;
					// 誰かの体が残っている間は、その柱はまだ固めない
					if (!level.getBlockState(at).isAir() || !level.getEntitiesOfClass(LivingEntity.class, new AABB(at), e -> !e.isSpectator()).isEmpty()) break;
					placed.add(at.immutable());
					RiserBlock.place(level, at);
				}
			}
			return true;
		}

		@Override
		void end() {
			for (BlockPos at : placed) RiserBlock.clear(level, at);
			placed.clear();
			if (id < 0) return;
			Trick.end(level, id, 1);
			Effects.sound(level, Vec3.atBottomCenterOf(base), SoundEvents.PISTON_CONTRACT, 1f, 0.6f);
		}
	}

	// ===== 奈落落とし =====

	private static boolean pit(ServerPlayer p) {
		ServerLevel level = p.level();
		double range = SkillMath.pitRange(Tune.of(p));
		GuardEntity g = Targets.aimed(p, range);
		if (g != null && (!Trick.fair(g) || g.onCeiling())) g = null;
		Vec3 at;
		if (g != null) {
			at = Trick.floor(level, g.position(), 2.5, g);
		} else {
			Vec3 eye = p.getEyePosition();
			BlockHitResult hit = Trick.clip(level, eye, eye.add(amaguri.karakuri.Aim.dir(p).scale(range)), p);
			at = hit.getType() == HitResult.Type.MISS || hit.getDirection() != Direction.UP ? null : hit.getLocation();
		}
		if (at == null) return Marks.no("狙った先に床がない");
		if (g != null && !g.isBoss()) {
			// 足元の板が動いて、よろける
			g.getNavigation().stop();
			g.drowse(InkMath.PIT_ARM + 10);
		}
		Effects.replace(new Pit(p, at), Pit.class);
		Effects.sound(level, at, SoundEvents.TRIPWIRE_CLICK_ON, 1.2f, 0.6f);
		Effects.sound(level, at, SoundEvents.CHAIN_PLACE, 0.9f, 0.9f);
		return true;
	}

	/** 落とし戸。床は壊さない（穴は画面側の絵）。人形が乗ると開き、上の全部を飲んで閉じる。 */
	private static final class Pit extends Effect {
		private final ServerLevel level;
		private final Vec3 at;
		private final double radius;
		private final int id;
		private int opened = -1;
		private final List<GuardEntity> falling = new ArrayList<>();

		Pit(ServerPlayer p, Vec3 at) {
			super(p, SkillMath.pitTicks(Tune.of(p)) + InkMath.PIT_CLOSE);
			level = p.level();
			this.at = at;
			radius = SkillMath.pitRadius(tune);
			id = Trick.show(level, TrickPayload.PIT, 0, duration, at, Math.round(p.getYRot() / 90) * 90f, radius, 0);
		}

		private boolean on(GuardEntity g) {
			Vec3 d = g.position().subtract(at);
			return Trick.fair(g) && !g.onCeiling() && d.horizontalDistance() <= radius + (g.isBoss() ? g.getBbWidth() / 2 : 0.1) && Math.abs(d.y) < 1.2;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			for (GuardEntity g : falling) if (!g.isRemoved()) g.setPos(g.getX() + (at.x - g.getX()) * 0.2, g.getY() - 0.24, g.getZ() + (at.z - g.getZ()) * 0.2);
			if (opened < 0) {
				if (age < InkMath.PIT_ARM) return true;
				if (age > duration - InkMath.PIT_CLOSE) {
					Marks.miss(p, "落とし戸に誰も乗らなかった");
					return false;
				}
				List<GuardEntity> on = Targets.around(level, at, radius + 5);
				on.removeIf(g -> !on(g));
				if (!on.isEmpty()) open(p, on);
				return true;
			}
			if (age - opened == 9) sink();
			return age - opened < InkMath.PIT_CLOSE;
		}

		private void open(ServerPlayer p, List<GuardEntity> on) {
			opened = age;
			Trick.move(level, id, at, 0, 1);
			Effects.sound(level, at, SoundEvents.WOODEN_TRAPDOOR_OPEN, 1.6f, 0.5f);
			Effects.sound(level, at, SoundEvents.CHAIN_FALL, 1.4f, 0.6f);
			Crates.blast(level, at.add(0, 0.6, 0), radius, p, tune.hit(InkMath.PIT_DAMAGE));
			for (GuardEntity g : on) {
				if (g.isBoss()) {
					// 親方は落ちない。踏み抜いた分だけ
					Trick.hit(level, p, g, tune.hit(InkMath.PIT_BOSS, true));
					continue;
				}
				Trick.sly(level, p, g, tune.hit(InkMath.PIT_DAMAGE));
				if (g.isDeadOrDying()) {
					// 倒れた後の体だけを床の下へ沈める（倒した数や落とし物は、もう済んでいる）
					g.noPhysics = true;
					g.setNoGravity(true);
					g.setDeltaMovement(Vec3.ZERO);
					falling.add(g);
				} else {
					// 耐えた人形は、下から放り上げられる
					g.getNavigation().stop();
					g.drowse(60);
					g.setDeltaMovement(0, 0.75, 0);
					g.hurtMarked = true;
				}
			}
		}

		private void sink() {
			for (GuardEntity g : falling) if (!g.isRemoved()) g.discard();
			falling.clear();
		}

		@Override
		void end() {
			sink();
			Trick.end(level, id, 1);
			Effects.sound(level, at, SoundEvents.WOODEN_TRAPDOOR_CLOSE, 1.1f, 0.6f);
		}
	}

	// ===== どんでん返し =====

	private static boolean swap(ServerPlayer p) {
		if (p.isPassenger() || Effects.has(Swap.class, p.getUUID())) return Marks.no("");
		GuardEntity g = Targets.aimed(p, SkillMath.swapRange(Tune.of(p)));
		if (g == null) return false;
		if (!Swap.can(p, g)) return Marks.no(g.isBoss() ? "親方とは入れ替われない" : "入れ替わる空きがない");
		Effects.add(new Swap(p, g));
		Effects.sound(p.level(), p.position(), SoundEvents.BARREL_OPEN, 1f, 0.7f);
		return true;
	}

	/** 両方の足元から回り戸が立ち、半回転した所で入れ替わる。間に合わなければ力は戻る。 */
	private static final class Swap extends Effect {
		private final GuardEntity guard;
		private final int cost;

		Swap(ServerPlayer p, GuardEntity guard) {
			super(p, 20);
			cost = Loadout.cost(p, Outfit.STAGE.skills[2]);
			this.guard = guard;
			float yaw = Trick.yaw(guard.position().subtract(p.position()));
			Trick.show(p.level(), TrickPayload.PANEL, p.getId(), 15, p.position(), yaw, 1, 0);
			Trick.show(p.level(), TrickPayload.PANEL, guard.getId(), 15, guard.position(), yaw + 180, Math.max(1, guard.getScale()), 0);
		}

		/** 入れ替わった先で、どちらも埋まらないか。親方・天井・不意打ちの最中は不可。 */
		static boolean can(ServerPlayer p, GuardEntity g) {
			return Trick.fair(g) && !g.isBoss() && !g.isNoGravity() && !g.isPassenger() && Shadow.fits(p, g.position()) && stand(p, g) != null;
		}

		/** 人形が立つ所。本人が空中なら、その下の床。 */
		private static Vec3 stand(ServerPlayer p, GuardEntity g) {
			Vec3 at = Trick.floor(p.level(), p.position(), 4, p);
			return at != null && p.level().noCollision(g, g.getDimensions(g.getPose()).makeBoundingBox(at).deflate(1.0e-3)) ? at : null;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age < InkMath.SWAP_AT) return true;
			Vec3 here = p.position(), there = guard.position();
			double far = SkillMath.swapRange(tune) + 4;
			Vec3 to = can(p, guard) && p.hasLineOfSight(guard) && here.distanceToSqr(there) < far * far ? stand(p, guard) : null;
			if (to == null || !p.teleportTo(level, there.x, there.y, there.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) {
				MoveInit.addEnergy(p, cost);
				Marks.miss(p, "間に合わなかった（力は戻った）");
				return false;
			}
			p.resetFallDistance();
			// 見失わせて、入れ替わった場所の見張りにする。背中はこちらへ
			guard.relocate(to);
			float yaw = Trick.yaw(to.subtract(there));
			guard.setYRot(yaw);
			guard.setYHeadRot(yaw);
			guard.setYBodyRot(yaw);
			guard.setFace(yaw);
			guard.drowse(SkillMath.swapDaze(tune));
			Marks.good(p, "入れ替わった");
			float hurt = SkillMath.swapHurt(tune);
			if (hurt > 0) Trick.sly(level, p, guard, hurt);
			Effects.sound(level, there, SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, 1f, 0.8f);
			Effects.sound(level, to, SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, 1f, 0.6f);
			return false;
		}
	}

	// ===== 大詰め =====

	private static boolean finale(ServerPlayer p) {
		if (Effects.has(Finale.class, p.getUUID())) return Marks.no("まだ続いている");
		Effects.add(new Finale(p));
		return true;
	}

	/** 大詰め。1.3秒で幕が閉じ、2.2秒で開く。開いた時、幕の内の人形が全員崩れる。 */
	private static final class Finale extends Effect {
		private final ServerLevel level;
		private final Vec3 at;
		private final double radius;
		private final int id;
		private boolean done;

		Finale(ServerPlayer p) {
			super(p, InkMath.FINALE_OPEN);
			level = p.level();
			Vec3 floor = Trick.floor(level, p.position(), 6, p);
			at = floor != null ? floor : p.position();
			radius = SkillMath.finaleRadius(tune);
			id = Trick.show(level, TrickPayload.CURTAIN, p.getId(), InkMath.FINALE_OPEN, at, p.getYRot(), radius, 0);
		}

		/** 幕の内か。壁の向こうには効かない。 */
		private List<GuardEntity> cast(ServerPlayer p) {
			Vec3 eye = at.add(0, 1.6, 0);
			List<GuardEntity> out = Targets.around(level, at, radius + 4);
			out.removeIf(g -> {
				Vec3 d = g.position().subtract(at);
				return !Trick.fair(g) || d.horizontalDistance() > radius || Math.abs(d.y) > 6
					|| !Effects.visible(level, eye, Targets.center(g), p) && !Effects.visible(level, eye, g.getEyePosition(), p);
			});
			return out;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			// 拍子木。だんだん詰めて、閉まり切る所で一つ
			if (InkMath.clap(age)) Effects.sound(level, at.add(0, 1.5, 0), SoundEvents.NOTE_BLOCK_HAT.value(), 2.2f, 0.8f);
			if (age == 2 || age == 14) Effects.sound(level, at.add(0, 1.5, 0), SoundEvents.WOOL_PLACE, 1.8f, 0.5f);
			if (age % 5 == 0) for (GuardEntity g : cast(p)) g.drowse(8);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			done = true;
			if (cast(p).isEmpty()) Marks.miss(p, "幕の内に人形がいなかった");
			for (GuardEntity g : cast(p)) {
				Trick.hit(level, p, g, tune.hit(InkMath.FINALE_DAMAGE, g.isBoss()));
				if (g.isBoss()) {
					g.drowse(SkillMath.finaleDaze(tune));
				} else {
					g.topple();
					int linger = SkillMath.finaleLinger(tune);
					if (linger > 0) g.drowse(linger);
				}
			}
			Crates.blast(level, at.add(0, 1.2, 0), radius, p, tune.hit(InkMath.FINALE_DAMAGE));
			Effects.sound(level, at.add(0, 1.5, 0), SoundEvents.NOTE_BLOCK_HAT.value(), 3f, 0.55f);
			Effects.sound(level, at.add(0, 1.5, 0), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 3f, 0.6f);
			Effects.sound(level, at.add(0, 1.5, 0), SoundEvents.CHAIN_BREAK, 2f, 0.6f);
			Targets.noise(level, at, InkMath.FINALE_NOISE);
		}

		@Override
		void end() {
			Trick.end(level, id, done ? 1 : 0);
		}
	}
}
