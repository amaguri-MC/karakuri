package amaguri.karakuri.loot;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Stat;
import amaguri.karakuri.move.MoveInit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 箱を壊して玉を出す。サーバースレッド専用。player は null でもよい。 */
public final class Crates {
	/** 薬棚に最後に当たった時刻。散弾や上下2段への同時当たりを1発に数える。 */
	private static final Map<GlobalPos, Long> LOCKER_HITS = new HashMap<>();

	private Crates() {}

	static void clear() {
		LOCKER_HITS.clear();
	}

	private static boolean isCrate(BlockState s) {
		return s.getBlock() instanceof CrateBlock || s.getBlock() instanceof LockerBlock;
	}

	/** 攻撃がブロックに当たった。箱に効いたら true。 */
	public static boolean hit(ServerLevel level, BlockPos pos, ServerPlayer player, float damage) {
		if (!(damage > 0)) return false;
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof CrateBlock) {
			smash(level, pos, player);
			return true;
		}
		if (!(state.getBlock() instanceof LockerBlock)) return false;
		BlockPos base = base(pos, state);
		GlobalPos key = GlobalPos.of(level.dimension(), base.immutable());
		long now = level.getGameTime();
		Long last = LOCKER_HITS.get(key);
		if (last != null && last == now) return true;
		if (level.getBlockState(base).getBlock() instanceof LockerBlock && !level.getBlockState(base).getValue(LockerBlock.DAMAGED)) {
			LOCKER_HITS.put(key, now);
			for (BlockPos p : List.of(base, base.above())) {
				BlockState s = level.getBlockState(p);
				if (s.getBlock() instanceof LockerBlock) level.setBlock(p, s.setValue(LockerBlock.DAMAGED, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
			level.playSound(null, base, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1.0f, 0.8f);
		} else {
			smash(level, base, player);
		}
		return true;
	}

	/** 薬棚を右クリックで開ける。 */
	static void open(ServerLevel level, BlockPos pos, ServerPlayer player) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof LockerBlock) || player != null && player.distanceToSqr(Vec3.atCenterOf(pos)) > 36) return;
		smash(level, base(pos, state), player);
	}

	private static BlockPos base(BlockPos pos, BlockState state) {
		return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
	}

	/** 近接の振り。前方の扇の中の見えている箱を壊す。 */
	public static void sweep(ServerLevel level, ServerPlayer player, float yaw, double range, double arc, float damage) {
		Vec3 eye = player.getEyePosition();
		BlockPos c = player.blockPosition();
		int r = (int) Math.ceil(range);
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 2, r))) {
			if (!isCrate(level.getBlockState(p))) continue;
			double dx = p.getX() + 0.5 - player.getX();
			double dz = p.getZ() + 0.5 - player.getZ();
			double flat = Math.sqrt(dx * dx + dz * dz);
			if (flat - 0.4 > range) continue;
			if (flat > 0.8) {
				double diff = Math.toDegrees(Math.atan2(-dx, dz)) - yaw;
				diff = ((diff % 360) + 540) % 360 - 180;
				if (Math.abs(diff) > arc / 2) continue;
			}
			BlockPos at = p.immutable();
			if (visible(level, player, eye, at)) hit(level, at, player, damage);
		}
	}

	/** 爆発などの範囲攻撃。壁の向こうは壊れない。 */
	public static void blast(ServerLevel level, Vec3 center, double radius, ServerPlayer player, float damage) {
		BlockPos c = BlockPos.containing(center);
		int r = (int) Math.ceil(radius);
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (!isCrate(level.getBlockState(p)) || Vec3.atCenterOf(p).distanceToSqr(center) > (radius + 0.5) * (radius + 0.5)) continue;
			BlockPos at = p.immutable();
			if (player == null || visible(level, player, center, at)) hit(level, at, player, damage);
		}
	}

	private static boolean visible(ServerLevel level, ServerPlayer player, Vec3 from, BlockPos pos) {
		BlockHitResult hit = level.clip(new ClipContext(from, Vec3.atCenterOf(pos).add(0, -0.1, 0),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS || isCrate(level.getBlockState(hit.getBlockPos()));
	}

	/** pos は箱（薬棚は下段）。先に消してから中身を出すので二重には出ない。 */
	private static void smash(ServerLevel level, BlockPos pos, ServerPlayer player) {
		BlockState state = level.getBlockState(pos);
		if (!isCrate(state)) return;
		boolean tall = state.getBlock() instanceof LockerBlock;
		int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		if (tall) {
			if (level.getBlockState(pos.above()).getBlock() instanceof LockerBlock) level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), flags);
			LOCKER_HITS.remove(GlobalPos.of(level.dimension(), pos.immutable()));
		}
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);

		level.playSound(null, pos, SoundEvents.SCAFFOLDING_BREAK, SoundSource.BLOCKS, 1.2f, 0.9f);
		level.playSound(null, pos, SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.8f, 0.7f);
		CrateBreakPayload payload = new CrateBreakPayload(pos.immutable(), tall);
		for (ServerPlayer p : PlayerLookup.tracking(level, pos)) {
			if (ServerPlayNetworking.canSend(p, CrateBreakPayload.TYPE)) ServerPlayNetworking.send(p, payload);
		}

		RandomSource random = level.getRandom();
		boolean rare = Realms.mission(level) && !level.players().isEmpty();
		float health = player == null ? 20 : player.getHealth();
		float max = player == null ? 20 : player.getMaxHealth();
		float energy = player == null ? LootRules.MAX_ENERGY : MoveInit.energy(player);
		Vec3 at = Vec3.atBottomCenterOf(pos).add(0, tall ? 0.9 : 0.5, 0);
		double luck = player == null ? 1 : Loadout.stat(player, Stat.LUCK);
		for (LootKind kind : LootRules.roll(random::nextDouble, health, max, energy, rare, luck)) scatter(level, at, kind);
	}

	/** 玉を1つ弾けさせる。油と歯車は1人に1つずつ。 */
	private static void scatter(ServerLevel level, Vec3 at, LootKind kind) {
		RandomSource random = level.getRandom();
		int amount = LootRules.amount(kind, random.nextDouble());
		if (kind.shared()) {
			for (ServerPlayer p : level.players()) LootOrb.spawn(level, at, kind, amount, p.getUUID(), velocity(random));
		} else {
			LootOrb.spawn(level, at, kind, amount, null, velocity(random));
		}
	}

	private static Vec3 velocity(RandomSource random) {
		double a = random.nextDouble() * Math.PI * 2;
		double s = 0.07 + random.nextDouble() * 0.09;
		return new Vec3(Math.cos(a) * s, 0.22 + random.nextDouble() * 0.12, Math.sin(a) * s);
	}

	/** 倒れた人形から。太鼓と鍋ぶたは必ず、他は25%で小さい玉1つ。 */
	static void guardDrop(ServerLevel level, Vec3 pos, GuardKind kind) {
		RandomSource random = level.getRandom();
		if (kind != GuardKind.DRUMMER && kind != GuardKind.SHIELD && random.nextDouble() >= LootRules.GUARD_CHANCE) return;
		ServerPlayer near = null;
		for (ServerPlayer p : level.players()) {
			if (p.isAlive() && !p.isSpectator() && (near == null || p.distanceToSqr(pos) < near.distanceToSqr(pos))) near = p;
		}
		double heal = 1, energy = 1;
		if (near != null) {
			if (near.getHealth() <= near.getMaxHealth() / 2) heal = 2;
			if (MoveInit.energy(near) <= LootRules.LOW_ENERGY) energy = 2;
		}
		LootKind drop = random.nextDouble() * (heal + energy) < heal ? LootKind.HEAL_S : LootKind.ENERGY_S;
		scatter(level, pos.add(0, 0.7, 0), drop);
	}
}
