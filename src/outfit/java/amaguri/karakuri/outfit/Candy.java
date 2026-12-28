package amaguri.karakuri.outfit;

import amaguri.karakuri.Aim;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Tune;
import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.loot.CrateBlock;
import amaguri.karakuri.loot.Crates;
import amaguri.karakuri.loot.LockerBlock;
import amaguri.karakuri.mission.MansionBlocks;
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
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 飴細工師。絡めて固める。 */
final class Candy {
	private Candy() {}

	static boolean use(ServerPlayer p, int skill) {
		if (!Realms.ours(p.level())) return Marks.no("ここでは使えない");
		return switch (skill) {
			case 0 -> pool(p);
			case 1 -> birds(p);
			case 2 -> bridge(p);
			default -> pot(p);
		};
	}

	/** 糸を引く飴のかけら。 */
	static void crumbs(ServerLevel level, Vec3 at, int count, double spread) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, CandyBridgeBlock.BLOCK.defaultBlockState()), at.x, at.y, at.z, count, spread, spread * 0.6, spread, 0.12);
	}

	// ===== 絡む床（練り飴・橋・飴の海で共通） =====

	/** 踏んだ人形を鈍らせる床。範囲を出た人形と、終わった時の全員は必ず元の速さへ戻す。 */
	private abstract static class Sticky extends Craft {
		Map<Long, CraftMath.Cell> cells = new HashMap<>();
		private final Identifier mark;
		private final double speed, reach;
		final Vec3 center;
		private final Map<UUID, GuardEntity> slowed = new HashMap<>();
		/** 続けて踏んでいる tick。 */
		private final Map<UUID, Integer> sunk = new HashMap<>();

		Sticky(ServerPlayer p, int duration, Vec3 center, double reach, double speed, String mark) {
			super(p, duration);
			this.center = center;
			this.reach = reach;
			this.speed = speed;
			this.mark = Karakuri.id(mark);
		}

		/** 足が床の飴に触れているか。spread はいま広がっている半径。 */
		private boolean touches(GuardEntity g, double spread) {
			if (!g.isBoss() && !g.isNoAi() && !g.onGround()) return false;
			double half = g.getBbWidth() / 2;
			for (int i = 0; i < 5; i++) {
				double x = g.getX() + (i == 1 ? half : i == 2 ? -half : 0), z = g.getZ() + (i == 3 ? half : i == 4 ? -half : 0);
				CraftMath.Cell c = cells.get(CraftMath.key((int) Math.floor(x), (int) Math.floor(z)));
				if (c != null && c.far() <= spread && Math.abs(g.getY() - c.y()) < 0.7) return true;
			}
			return false;
		}

		/** 2tickごとに調べて、いま踏んでいる人形を返す。 */
		List<GuardEntity> stick(ServerLevel level, double spread) {
			List<GuardEntity> inside = new ArrayList<>();
			for (GuardEntity g : Targets.around(level, center, reach + 3)) if (touches(g, spread)) inside.add(g);
			slowed.values().removeIf(g -> {
				if (inside.contains(g)) return false;
				release(g);
				sunk.remove(g.getUUID());
				return true;
			});
			for (GuardEntity g : inside) {
				AttributeInstance a = g.getAttribute(Attributes.MOVEMENT_SPEED);
				// 実速度は属性の2乗に比例する
				if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(mark, Math.sqrt(speed) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				slowed.put(g.getUUID(), g);
				Marks.put(g, Mark.SLOW, 1, 20, null);
				sunk.merge(g.getUUID(), 2, Integer::sum);
			}
			return inside;
		}

		int sunk(GuardEntity g) {
			return sunk.getOrDefault(g.getUUID(), 0);
		}

		private void release(GuardEntity g) {
			AttributeInstance a = g.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a != null) a.removeModifier(mark);
		}

		@Override
		void end() {
			slowed.values().forEach(this::release);
			super.end();
		}
	}

	// ===== 練り飴 =====

	private static boolean pool(ServerPlayer p) {
		Vec3 at = Craft.floorAhead(p, SkillMath.poolThrow(Tune.of(p)));
		if (at == null) return Marks.no("床がない");
		Effects.replace(new Pool(p, at), Pool.class);
		Effects.sound(p.level(), p.position(), SoundEvents.HONEY_BLOCK_SLIDE, 1.2f, 1.3f);
		return true;
	}

	/** 練った飴を放り、落ちた所に絡む床を作る。踏み続けた人形は足を取られて止まる。 */
	private static final class Pool extends Sticky {
		private final double radius;

		Pool(ServerPlayer p, Vec3 at) {
			super(p, CraftMath.GLOB_TICKS + SkillMath.poolTicks(Tune.of(p)), at, SkillMath.poolRadius(Tune.of(p)), SkillMath.stickySpeed(Tune.of(p)), "candy_pool");
			radius = SkillMath.poolRadius(tune);
			show(CraftPayload.POOL, p, null, duration, radius, at, p.getEyePosition().add(0, -0.35, 0));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			int t = age - CraftMath.GLOB_TICKS;
			if (t < 0) return true;
			if (t == 0) {
				cells = CandyFloor.spread(level, center, radius);
				Effects.sound(level, center, SoundEvents.HONEY_BLOCK_FALL, 1.6f, 0.7f);
				Effects.sound(level, center, SoundEvents.SLIME_BLOCK_PLACE, 0.8f, 0.6f);
				crumbs(level, center.add(0, 0.2, 0), 10, 0.5);
			}
			if (age % 2 != 0) return true;
			for (GuardEntity g : stick(level, 0.8 + t * 0.35)) {
				if (g.isBoss() || sunk(g) % 100 != CraftMath.POOL_STICK) continue;
				Craft.Hold.on(p, g, CraftPayload.STAGGER, SkillMath.poolRoot(tune));
				Effects.sound(level, g.position(), SoundEvents.HONEY_BLOCK_SLIDE, 1f, 0.6f);
			}
			if (age % 30 == 0) Effects.sound(level, center, SoundEvents.HONEY_BLOCK_STEP, 0.5f, 0.6f);
			return true;
		}
	}

	// ===== 飴の小鳥 =====

	private static boolean birds(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition(), look = Aim.dir(p);
		List<GuardEntity> found = new ArrayList<>();
		for (GuardEntity g : Targets.around(level, eye, SkillMath.birdRange(Tune.of(p)))) {
			if (Craft.fair(g) && Targets.center(g).subtract(eye).normalize().dot(look) > 0.1 && p.hasLineOfSight(g)) found.add(g);
		}
		if (found.isEmpty()) return Marks.no("見える所に人形がいない");
		// 照準に近い順。1羽ずつ別の人形へ向かい、余った鳥は先頭から重ねて飛ぶ
		found.sort(Comparator.comparingDouble(g -> -Targets.center(g).subtract(eye).normalize().dot(look) + eye.distanceTo(g.position()) * 0.01));
		for (int i = 0; i < CraftMath.BIRDS; i++) Effects.add(new Bird(p, found.get(i % found.size()), i));
		Effects.sound(level, eye, SoundEvents.BOTTLE_FILL, 0.8f, 1.7f);
		return true;
	}

	/** 飴の小鳥1羽。当たると人形を飴で固める。見つかっていなければ、当てても居場所はばれない。 */
	private static final class Bird extends Craft {
		private final GuardEntity guard;
		private final int lane, start;
		private final Vec3 from;

		Bird(ServerPlayer p, GuardEntity guard, int lane) {
			this(p, guard, lane, p.getEyePosition().add(Vec3.directionFromRotation(0, p.getYRot()).scale(0.5)).add(0, -0.2, 0));
		}

		private Bird(ServerPlayer p, GuardEntity guard, int lane, Vec3 from) {
			super(p, 1 + lane * CraftMath.BIRD_GAP + CraftMath.birdTicks(from.distanceTo(Targets.center(guard))));
			this.guard = guard;
			this.lane = lane;
			this.from = from;
			start = 1 + lane * CraftMath.BIRD_GAP;
			show(CraftPayload.BIRD, p, guard, duration, lane, from, Targets.center(guard));
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == start) {
				Effects.sound(level, from, SoundEvents.PARROT_FLY, 0.9f, 1.5f + lane * 0.15f);
				Effects.sound(level, from, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.4f + lane * 0.2f);
			}
			return guard.isAlive() && !guard.isRemoved();
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			Vec3 at = Targets.center(guard);
			// 途中で物陰に入られたら、手前で砕ける
			Vec3 near = Craft.vec(CraftMath.arc(Craft.arr(from), Craft.arr(at), 0.8, lane));
			boolean reached = Effects.visible(level, near, at, p) || Effects.visible(level, from, at, p);
			Vec3 burst = reached ? at : near;
			Craft.send(level, CraftPayload.SHATTER, p, null, 12, 0.7, burst);
			Effects.sound(level, burst, SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.5f);
			if (!reached) return;
			Craft.strike(level, p, guard, tune.hit(CraftMath.BIRD_DAMAGE, guard.isBoss()), true);
			if (!guard.isAlive()) return;
			Craft.Hold.on(p, guard, CraftPayload.COAT, SkillMath.coatTicks(tune));
			Effects.sound(level, at, SoundEvents.HONEY_BLOCK_PLACE, 1.4f, 0.8f);
		}
	}

	// ===== 飴の橋 =====

	private static boolean bridge(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition(), dir = Aim.dir(p);
		Vec3 flat = dir.multiply(1, 0, 1);
		if (flat.lengthSqr() < 0.01) flat = Vec3.directionFromRotation(0, p.getYRot());
		flat = flat.normalize();
		double most = SkillMath.bridgeLength(Tune.of(p));
		BlockHitResult hit = Craft.clip(p, eye, eye.add(dir.scale(most + 2)));
		boolean ledge = hit.getType() != HitResult.Type.MISS && hit.getDirection() == Direction.UP;
		double length = Math.min(most, hit.getLocation().subtract(eye).multiply(1, 0, 1).length() + (ledge ? 0.5 : -0.1));
		if (length < 2) return Marks.no("壁が近すぎる");
		// 床の上を狙えばその高さへ、壁や空を狙えば視線の傾きのとおりに
		double goal = ledge ? hit.getLocation().y : hit.getLocation().y - p.getEyeHeight();
		double y = p.onGround() ? p.getY() : p.getY() - 0.1;
		List<CraftMath.Plank> planks = lay(level, p, y, flat, length, CraftMath.slope(goal - y, length - 1));
		if (planks.isEmpty()) {
			// 平らな床では橋が床に埋まってしまうので、照準の方へ上がる坂にする
			planks = lay(level, p, y, flat, length, CraftMath.BRIDGE_RAMP);
		}
		if (planks.isEmpty()) return Marks.no("橋を架ける空きがない");
		Effects.replace(new Bridge(p, planks, new Vec3(p.getX(), y, p.getZ()), flat, length), Bridge.class);
		Effects.sound(level, p.position(), SoundEvents.HONEY_BLOCK_SLIDE, 1.4f, 1.6f);
		return true;
	}

	/** 架けられる板。 */
	private static List<CraftMath.Plank> lay(ServerLevel level, ServerPlayer p, double y, Vec3 flat, double length, double slope) {
		List<CraftMath.Plank> planks = new ArrayList<>();
		// 眠っている親方のまわりには掛けない（起きる時に床を調べるため）
		List<BossEntity> asleep = level.getEntitiesOfClass(BossEntity.class, p.getBoundingBox().inflate(48), b -> b.state() == BossEntity.SLEEP);
		for (CraftMath.Plank k : CraftMath.planks(p.getX(), y, p.getZ(), flat.x, flat.z, length, slope)) {
			BlockPos at = new BlockPos(k.x(), k.y(), k.z());
			if (!free(level, at)) continue;
			boolean near = false;
			for (BossEntity b : asleep) near |= Math.abs(b.getX() - k.x()) < 22 && Math.abs(b.getZ() - k.z()) < 22;
			if (!near) planks.add(k);
		}
		return planks;
	}

	/** 板を置いてよい空気か。扉・錠・箱・風の通り道に接する所は避ける。 */
	private static boolean free(ServerLevel level, BlockPos at) {
		if (!level.isInWorldBounds(at) || !level.getBlockState(at).isAir()) return false;
		for (Direction d : Direction.values()) {
			BlockState s = level.getBlockState(at.relative(d));
			if (s.hasBlockEntity() || s.getBlock() instanceof DoorBlock || s.getBlock() instanceof MansionBlocks.Fixture && !(s.getBlock() instanceof MansionBlocks.Belt)
				|| s.getBlock() instanceof CrateBlock || s.getBlock() instanceof LockerBlock || s.is(MansionBlocks.DRAFT)) return false;
		}
		return true;
	}

	/** 引き伸ばした飴の橋。怪盗は歩け、人形は足を取られる。 */
	private static final class Bridge extends Sticky {
		private final List<CraftMath.Plank> planks;
		private final Set<BlockPos> placed = new HashSet<>();
		private int next;

		Bridge(ServerPlayer p, List<CraftMath.Plank> planks, Vec3 from, Vec3 dir, double length) {
			super(p, SkillMath.bridgeTicks(Tune.of(p)), from.add(dir.scale(length / 2)), length / 2 + 2, SkillMath.stickySpeed(Tune.of(p)), "candy_bridge");
			this.planks = planks;
			Vec3[] points = new Vec3[Math.min(220, planks.size())];
			for (int i = 0; i < points.length; i++) {
				CraftMath.Plank k = planks.get(i);
				points[i] = new Vec3(k.x(), k.y() + k.step() / 4.0, k.z());
			}
			show(CraftPayload.BRIDGE, p, null, duration, Math.toDegrees(Math.atan2(-dir.x, dir.z)), points);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			for (; next < planks.size() && planks.get(next).along() <= age * 2.4; next++) {
				CraftMath.Plank k = planks.get(next);
				BlockPos at = new BlockPos(k.x(), k.y(), k.z());
				AABB box = new AABB(at.getX(), at.getY() + (k.step() - 1) / 4.0, at.getZ(), at.getX() + 1, at.getY() + k.step() / 4.0, at.getZ() + 1).deflate(0.02);
				// 人・人形・落ちている宝をふさがない
				if (!free(level, at) || !level.getEntities((net.minecraft.world.entity.Entity) null, box, e -> e instanceof LivingEntity && !e.isSpectator() || e instanceof ItemEntity).isEmpty()) continue;
				if (!CandyBridgeBlock.place(level, at, k.step(), duration - age + 20)) continue;
				placed.add(at);
				cells.put(CraftMath.key(at.getX(), at.getZ()), new CraftMath.Cell(at.getX(), at.getZ(), at.getY() + k.step() / 4.0, 0));
				if (next % 6 == 0) Effects.sound(level, Vec3.atCenterOf(at), SoundEvents.HONEY_BLOCK_PLACE, 0.8f, 1f + (float) k.along() * 0.05f);
			}
			if (next >= planks.size() && placed.isEmpty()) return false;
			if (age % 2 == 0) stick(level, 1);
			if (age == duration - 30) Effects.sound(level, center, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.6f);
			return true;
		}

		@Override
		void end() {
			if (!placed.isEmpty()) Effects.sound(world, center, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5f, 0.8f);
			for (BlockPos at : placed) CandyBridgeBlock.remove(world, at);
			placed.clear();
			super.end();
		}
	}

	// ===== 大鍋返し =====

	private static boolean pot(ServerPlayer p) {
		if (Effects.has(Pot.class, p.getUUID()) || Effects.has(Sea.class, p.getUUID())) return Marks.no("まだ続いている");
		Vec3 at = Craft.floorBelow(p, p.position().add(0, 0.3, 0), 10);
		if (at == null) return Marks.no("床がない");
		Effects.add(new Pot(p, at));
		Effects.sound(p.level(), at, SoundEvents.CHAIN_PLACE, 1.6f, 0.6f);
		return true;
	}

	/** 天井から大鍋が降りて、傾く。 */
	private static final class Pot extends Craft {
		private final Vec3 at;

		Pot(ServerPlayer p, Vec3 at) {
			super(p, CraftMath.POT_CHARGE);
			this.at = at;
			double top = Math.max(2.6, Craft.headroom(p, at.add(0, 0.2, 0), 9) - 1.4);
			// 鍋は海が広がり切るまで残るので、片付けは画面側に任せる
			Craft.send(world, CraftPayload.POT, p, null, CraftMath.POT_CHARGE + 34, top, at);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age == 6) Effects.sound(level, at, SoundEvents.CAMPFIRE_CRACKLE, 2f, 0.8f);
			if (age == 14) Effects.sound(level, at, SoundEvents.CHAIN_BREAK, 1.6f, 0.6f);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			Effects.add(new Sea(p, at));
		}
	}

	/** 飴の海。触れた人形を一度くるみ、鈍らせながら傷め、最後に固まって割れる。 */
	private static final class Sea extends Sticky {
		private final Set<UUID> met = new HashSet<>();
		private final double radius;

		Sea(ServerPlayer p, Vec3 at) {
			super(p, SkillMath.seaTicks(Tune.of(p)), at, SkillMath.seaRadius(Tune.of(p)), SkillMath.seaSpeed(Tune.of(p)), "candy_sea");
			radius = SkillMath.seaRadius(tune);
			cells = CandyFloor.spread(world, at, radius);
			show(CraftPayload.POOL, null, null, duration, radius, at);
			Effects.sound(world, at, SoundEvents.BUCKET_EMPTY_LAVA, 2.5f, 0.6f);
			Effects.sound(world, at, SoundEvents.HONEY_BLOCK_FALL, 3f, 0.5f);
			Targets.noise(world, at, 20);
		}

		private float power(GuardEntity g, float amount) {
			return tune.hit(amount, g.isBoss()) * (g.isBoss() ? CraftMath.BOSS_RATE : 1);
		}

		@Override
		boolean tick(ServerLevel level, ServerPlayer p) {
			if (age % 2 != 0) return true;
			List<GuardEntity> inside = stick(level, 0.8 + age * 0.55);
			for (GuardEntity g : inside) {
				if (met.add(g.getUUID())) {
					Craft.strike(level, p, g, power(g, CraftMath.SEA_FIRST), false);
					Craft.Hold.on(p, g, CraftPayload.COAT, CraftMath.SEA_COAT);
				} else if (age % 20 == 0) {
					// 足元から効くので盾では防げない
					Targets.hurt(level, null, g, power(g, CraftMath.SEA_TICK));
				}
			}
			if (age % 24 == 0) Effects.sound(level, center, SoundEvents.HONEY_BLOCK_SLIDE, 1.2f, 0.5f);
			if (age == duration - 16) Effects.sound(level, center, SoundEvents.AMETHYST_BLOCK_RESONATE, 2.5f, 0.6f);
			return true;
		}

		@Override
		void finish(ServerLevel level, ServerPlayer p) {
			Effects.sound(level, center, SoundEvents.GLASS_BREAK, 3f, 0.6f);
			Effects.sound(level, center, SoundEvents.AMETHYST_CLUSTER_BREAK, 3f, 0.7f);
			Effects.sound(level, center, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.4f);
			Craft.send(level, CraftPayload.SHATTER, p, null, 26, radius, center);
			for (GuardEntity g : stick(level, radius)) Craft.blast(level, p, g, power(g, CraftMath.SEA_BURST));
			Crates.blast(level, center.add(0, 1, 0), radius, p, tune.hit(CraftMath.SEA_BURST));
			Targets.noise(level, center, 28);
		}
	}
}
