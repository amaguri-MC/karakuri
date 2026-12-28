package amaguri.karakuri.outfit;

import amaguri.karakuri.Outfit;
import amaguri.karakuri.Realms;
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
		if (!Realms.ours(p.level())) return false;
		return switch (skill) {
			case 0 -> rise(p);
			case 1 -> pit(p);
			case 2 -> swap(p);
			default -> finale(p);
		};
	}

	// ===== せり上がり =====

	/** 照準が見える床（12m以内）ならそこへ、そうでなければ足元の床へ。 */
	private static boolean rise(ServerPlayer p) {
		if (p.isPassenger()) return false;
		ServerLevel level = p.level();
		// 前のせりは先に下ろす（置き場所の空きを見る前に）
		Effects.drop(Riser.class, p.getUUID());
		Vec3 eye = p.getEyePosition();
		BlockHitResult hit = Trick.clip(level, eye, eye.add(amaguri.karakuri.Aim.dir(p).scale(InkMath.RISER_RANGE)), p);
		BlockPos floor;
		if (hit.getType() != HitResult.Type.MISS && hit.getDirection() == Direction.UP && hit.getLocation().subtract(p.position()).horizontalDistance() > 1.5) {
			floor = hit.getBlockPos();
		} else {
			Vec3 under = Trick.floor(level, p.position(), 3, p);
			if (under == null) return false;
			floor = BlockPos.containing(under.x, under.y - 0.01, under.z);
		}
		Riser r = Riser.plan(p, level, floor);
		if (r == null) return false;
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
			super(p, InkMath.RISER_TICKS);
			this.level = level;
			this.base = base;
			this.columns = columns;
			this.mask = mask;
			this.height = height;
		}

		/** 置ける柱を選ぶ。真ん中が使えない・狭すぎる・設備や扉口のそばなら null。 */
		static Riser plan(ServerPlayer p, ServerLevel level, BlockPos floor) {
			BlockPos base = floor.above();
			if (MissionInit.doorway(level, Vec3.atBottomCenterOf(base))) return null;
			for (BlockPos q : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, InkMath.RISER_HEIGHT, 2))) {
				BlockState s = level.getBlockState(q);
				if (s.is(MansionBlocks.CONSOLE) || s.is(MansionBlocks.GATE) || s.is(MansionBlocks.VENT) || s.is(MansionBlocks.DRAFT)
					|| s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof LadderBlock) return null;
			}
			// 宝・昇降台・仕掛けは、飾りの実体で置いてある
			AABB zone = new AABB(base).inflate(1, 0, 1).expandTowards(0, InkMath.RISER_HEIGHT, 0);
			if (!level.getEntitiesOfClass(Display.class, zone.inflate(0.5), d -> !(d instanceof Display.TextDisplay) && !d.entityTags().contains(Effects.TAG)).isEmpty()) return null;
			if (!level.getEntitiesOfClass(BossEntity.class, zone).isEmpty()) return null;

			int height = InkMath.RISER_HEIGHT, mask = 0;
			List<BlockPos> columns = new ArrayList<>();
			for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) {
				BlockPos foot = base.offset(x, 0, z);
				int room = level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP) ? space(level, foot) : 0;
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
				if (space(level, foot) >= height) continue;
				it.remove();
				mask &= ~(1 << foot.getX() - base.getX() + 1 + (foot.getZ() - base.getZ() + 1) * 3);
			}
			return columns.size() < 4 ? null : new Riser(p, level, base.immutable(), columns, mask, height);
		}

		/** 上に人が立てる分を残して、何段まで上がれるか。全部が空気の所だけ。 */
		private static int space(ServerLevel level, BlockPos foot) {
			int free = 0;
			while (free < InkMath.RISER_HEIGHT + 2 && level.getBlockState(foot.above(free)).isAir()) free++;
			return Math.max(0, free - 2);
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
					Trick.sly(level, owner(), g, InkMath.RISER_DAMAGE);
				}
				Vec3 v = e.getDeltaMovement();
				e.setDeltaMovement(v.x * 0.4, up, v.z * 0.4);
				e.hurtMarked = true;
				e.resetFallDistance();
			}
			Vec3 at = Vec3.atBottomCenterOf(base);
			Crates.blast(level, at.add(0, 0.6, 0), 1.6, owner(), InkMath.RISER_DAMAGE);
			Effects.particles(level, ParticleTypes.POOF, at.add(0, 0.1, 0), 24, 1.2, 0.02);
			Effects.sound(level, at, SoundEvents.PISTON_EXTEND, 1.2f, 0.6f);
			Effects.sound(level, at, SoundEvents.CHAIN_PLACE, 1.2f, 0.7f);
		}

		private ServerPlayer owner() {
			return level.getServer().getPlayerList().getPlayer(owner);
		}

		private boolean over(Entity e) {
			for (BlockPos c : columns) if (new AABB(c).expandTowards(0, 1, 0).intersects(e.getBoundingBox())) return true;
			return false;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == 6) Effects.sound(level, Vec3.atBottomCenterOf(base), SoundEvents.WOOD_PLACE, 1.4f, 0.5f);
			if (age > duration - 12) return true;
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
		GuardEntity g = Targets.aimed(p, InkMath.PIT_RANGE);
		if (g != null && (!Trick.fair(g) || g.onCeiling())) g = null;
		Vec3 at;
		if (g != null) {
			at = Trick.floor(level, g.position(), 2.5, g);
		} else {
			Vec3 eye = p.getEyePosition();
			BlockHitResult hit = Trick.clip(level, eye, eye.add(amaguri.karakuri.Aim.dir(p).scale(InkMath.PIT_RANGE)), p);
			at = hit.getType() == HitResult.Type.MISS || hit.getDirection() != Direction.UP ? null : hit.getLocation();
		}
		if (at == null) return false;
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
		private final int id;
		private int opened = -1;
		private final List<GuardEntity> falling = new ArrayList<>();

		Pit(ServerPlayer p, Vec3 at) {
			super(p, InkMath.PIT_TICKS + InkMath.PIT_CLOSE);
			level = p.level();
			this.at = at;
			id = Trick.show(level, TrickPayload.PIT, 0, duration, at, Math.round(p.getYRot() / 90) * 90f, InkMath.PIT_RADIUS, 0);
		}

		private boolean on(GuardEntity g) {
			Vec3 d = g.position().subtract(at);
			return Trick.fair(g) && !g.onCeiling() && d.horizontalDistance() <= InkMath.PIT_RADIUS + (g.isBoss() ? g.getBbWidth() / 2 : 0.1) && Math.abs(d.y) < 1.2;
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			for (GuardEntity g : falling) if (!g.isRemoved()) g.setPos(g.getX() + (at.x - g.getX()) * 0.2, g.getY() - 0.24, g.getZ() + (at.z - g.getZ()) * 0.2);
			if (opened < 0) {
				if (age < InkMath.PIT_ARM) return true;
				if (age > InkMath.PIT_TICKS) return false;
				List<GuardEntity> on = Targets.around(level, at, InkMath.PIT_RADIUS + 5);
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
			Crates.blast(level, at.add(0, 0.6, 0), InkMath.PIT_RADIUS, p, InkMath.PIT_DAMAGE);
			for (GuardEntity g : on) {
				if (g.isBoss()) {
					// 親方は落ちない。踏み抜いた分だけ
					Trick.hit(level, p, g, InkMath.PIT_BOSS);
					continue;
				}
				Trick.sly(level, p, g, InkMath.PIT_DAMAGE);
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
		if (p.isPassenger() || Effects.has(Swap.class, p.getUUID())) return false;
		GuardEntity g = Targets.aimed(p, InkMath.SWAP_RANGE);
		if (g == null || !Swap.can(p, g)) return false;
		Effects.add(new Swap(p, g));
		Effects.sound(p.level(), p.position(), SoundEvents.BARREL_OPEN, 1f, 0.7f);
		return true;
	}

	/** 両方の足元から回り戸が立ち、半回転した所で入れ替わる。間に合わなければ力は戻る。 */
	private static final class Swap extends Effect {
		private final GuardEntity guard;

		Swap(ServerPlayer p, GuardEntity guard) {
			super(p, 20);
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
			Vec3 to = can(p, guard) && p.hasLineOfSight(guard) && here.distanceToSqr(there) < 24 * 24 ? stand(p, guard) : null;
			if (to == null || !p.teleportTo(level, there.x, there.y, there.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), false)) {
				MoveInit.addEnergy(p, Outfit.STAGE.skills[2].cost());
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
			guard.drowse(30);
			Effects.sound(level, there, SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, 1f, 0.8f);
			Effects.sound(level, to, SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, 1f, 0.6f);
			return false;
		}
	}

	// ===== 大詰め =====

	private static boolean finale(ServerPlayer p) {
		if (Effects.has(Finale.class, p.getUUID())) return false;
		Effects.add(new Finale(p));
		return true;
	}

	/** 大詰め。1.3秒で幕が閉じ、2.2秒で開く。開いた時、幕の内の人形が全員崩れる。 */
	private static final class Finale extends Effect {
		private final ServerLevel level;
		private final Vec3 at;
		private final int id;
		private boolean done;

		Finale(ServerPlayer p) {
			super(p, InkMath.FINALE_OPEN);
			level = p.level();
			Vec3 floor = Trick.floor(level, p.position(), 6, p);
			at = floor != null ? floor : p.position();
			id = Trick.show(level, TrickPayload.CURTAIN, p.getId(), InkMath.FINALE_OPEN, at, p.getYRot(), InkMath.FINALE_RADIUS, 0);
		}

		/** 幕の内か。壁の向こうには効かない。 */
		private List<GuardEntity> cast(ServerPlayer p) {
			Vec3 eye = at.add(0, 1.6, 0);
			List<GuardEntity> out = Targets.around(level, at, InkMath.FINALE_RADIUS + 4);
			out.removeIf(g -> {
				Vec3 d = g.position().subtract(at);
				return !Trick.fair(g) || d.horizontalDistance() > InkMath.FINALE_RADIUS || Math.abs(d.y) > 6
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
			for (GuardEntity g : cast(p)) {
				Trick.hit(level, p, g, InkMath.FINALE_DAMAGE);
				if (g.isBoss()) g.drowse(60);
				else g.topple();
			}
			Crates.blast(level, at.add(0, 1.2, 0), InkMath.FINALE_RADIUS, p, InkMath.FINALE_DAMAGE);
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
