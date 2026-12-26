package amaguri.karakuri.hideout;

import amaguri.karakuri.guard.Guards;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** 飛行船の建築と、看板・練習人形の世話。サーバースレッド専用。 */
final class HideoutShip {
	static final int BASE_Y = 64;
	private static final long BUDGET_NANOS = 10_000_000L;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final String TAG = "karakuri_hideout";
	private static final int DUMMY_DELAY = 100;

	/** 次に置くマスの通し番号。-1 は建築していない。 */
	private static int next = -1;

	private static final List<Entity> ORPHANS = new ArrayList<>();
	private static final Entity[] DUMMIES = new Entity[HideoutPlan.DUMMIES.size()];
	private static final int[] WAIT = new int[HideoutPlan.DUMMIES.size()];
	private static final List<Entity> SIGNS = new ArrayList<>();

	private HideoutShip() {}

	static void reset() {
		next = -1;
		ORPHANS.clear();
		SIGNS.clear();
		java.util.Arrays.fill(DUMMIES, null);
		java.util.Arrays.fill(WAIT, 0);
	}

	static boolean ready() {
		return next < 0;
	}

	static void startBuild(ServerLevel level) {
		next = 0;
		force(level, true);
	}

	private static void force(ServerLevel level, boolean on) {
		for (int x = HideoutPlan.MIN_X >> 4; x <= HideoutPlan.MAX_X >> 4; x++)
			for (int z = HideoutPlan.MIN_Z >> 4; z <= HideoutPlan.MAX_Z >> 4; z++) level.setChunkForced(x, z, on);
	}

	/** 少しずつ置く（古い版の残りは空気で消す）。建て終わった tick に true。 */
	static boolean step(ServerLevel level) {
		if (next < 0) return false;
		int sx = HideoutPlan.MAX_X - HideoutPlan.MIN_X + 1;
		int sz = HideoutPlan.MAX_Z - HideoutPlan.MIN_Z + 1;
		int total = sx * sz * (HideoutPlan.MAX_Y - HideoutPlan.MIN_Y + 1);
		long start = System.nanoTime();
		while (next < total) {
			int x = HideoutPlan.MIN_X + next % sx;
			int z = HideoutPlan.MIN_Z + next / sx % sz;
			int y = HideoutPlan.MIN_Y + next / sx / sz;
			next++;
			BlockPos pos = new BlockPos(x, BASE_Y + y, z);
			BlockState state = state(x, y, z);
			if (level.getBlockState(pos) != state) level.setBlock(pos, state, FLAGS);
			if (System.nanoTime() - start > BUDGET_NANOS) break;
		}
		if (next < total) return false;
		next = -1;
		force(level, false);
		return true;
	}

	private static BlockState state(int x, int y, int z) {
		return switch (HideoutPlan.get(x, y, z)) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case FLOOR -> Blocks.SPRUCE_PLANKS.defaultBlockState();
			case WALL -> Blocks.OAK_PLANKS.defaultBlockState();
			case RIB -> Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
			case CEILING -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case TRIM -> Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
			case GLASS -> Blocks.GLASS.defaultBlockState();
			case CANVAS -> Blocks.WOOL.white().defaultBlockState();
			case STRIPE -> Blocks.WOOL.brown().defaultBlockState();
			case FENCE -> Blocks.SPRUCE_FENCE.defaultBlockState()
				.setValue(BlockStateProperties.NORTH, joins(x, y, z - 1))
				.setValue(BlockStateProperties.SOUTH, joins(x, y, z + 1))
				.setValue(BlockStateProperties.WEST, joins(x - 1, y, z))
				.setValue(BlockStateProperties.EAST, joins(x + 1, y, z));
			case HANGING_LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			case LANTERN -> Blocks.LANTERN.defaultBlockState();
			case LIGHT -> Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
			case MAP_TABLE -> Blocks.CARTOGRAPHY_TABLE.defaultBlockState();
			case LOOM -> Blocks.LOOM.defaultBlockState();
			case DYE_BOLT -> Blocks.WOOL.red().defaultBlockState();
			case ARROW_BENCH -> Blocks.FLETCHING_TABLE.defaultBlockState();
			case GRATE -> Blocks.COPPER_GRATE.waxed().unaffected().defaultBlockState();
			case SMITHING -> Blocks.SMITHING_TABLE.defaultBlockState();
			case DOOR_LOW -> door(DoubleBlockHalf.LOWER);
			case DOOR_HIGH -> door(DoubleBlockHalf.UPPER);
			case CRATE -> Blocks.HAY_BLOCK.defaultBlockState();
			case SHELF -> Blocks.BOOKSHELF.defaultBlockState();
			case BLADE -> Blocks.SPRUCE_PLANKS.defaultBlockState();
		};
	}

	private static boolean joins(int x, int y, int z) {
		HideoutPlan.Mat m = HideoutPlan.get(x, y, z);
		return m != HideoutPlan.Mat.AIR && m != HideoutPlan.Mat.LIGHT && m != HideoutPlan.Mat.LANTERN;
	}

	private static BlockState door(DoubleBlockHalf half) {
		return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, half);
	}

	static Vec3 spawnPoint() {
		return vec(HideoutPlan.SPAWN);
	}

	private static Vec3 vec(HideoutPlan.Spot s) {
		return new Vec3(s.x() + 0.5, BASE_Y + s.y(), s.z() + 0.5);
	}

	/** 自分で出している最中（読み込みと区別する）。 */
	private static boolean SPAWNING;

	/** 保存から戻った看板・人形を見つける（消すのは次の tick）。 */
	static void onLoad(Entity e) {
		if (!e.entityTags().contains(TAG)) return;
		// 実体そのもので照合する（同じ UUID でも、保存から戻った古い実体は片付ける）
		boolean current = SPAWNING || SIGNS.contains(e) && !e.isRemoved();
		for (Entity d : DUMMIES) current |= d == e && !e.isRemoved();
		if (!current) ORPHANS.add(e);
	}

	/** 飛行船に人がいる間、看板と練習人形を揃える。 */
	static void upkeep(ServerLevel level) {
		ORPHANS.forEach(Entity::discard);
		ORPHANS.clear();
		if (!ready() || level.players().isEmpty()) return;
		if (SIGNS.isEmpty() || SIGNS.stream().anyMatch(Entity::isRemoved)) {
			SIGNS.forEach(Entity::discard);
			SIGNS.clear();
			SPAWNING = true;
			for (HideoutPlan.Sign s : HideoutPlan.signs()) sign(level, s);
			SPAWNING = false;
		}
		for (int i = 0; i < DUMMIES.length; i++) {
			Entity e = DUMMIES[i];
			if (e != null) {
				if (e.isAlive()) continue;
				// 倒された時だけ待つ。チャンクが外れただけならすぐ出し直す
				boolean unloaded = e.isRemoved() && e.getRemovalReason() != Entity.RemovalReason.KILLED;
				DUMMIES[i] = null;
				WAIT[i] = unloaded ? 0 : DUMMY_DELAY;
			}
			if (WAIT[i] > 0) {
				WAIT[i]--;
				continue;
			}
			var g = Guards.spawn(level, vec(HideoutPlan.DUMMIES.get(i)), false, List.of());
			// 出口側（船の方）を向かせる
			g.setYRot(180f);
			g.setYHeadRot(180f);
			g.setYBodyRot(180f);
			g.setNoAi(true);
			g.addTag(TAG);
			DUMMIES[i] = g;
		}
	}

	private static void sign(ServerLevel level, HideoutPlan.Sign s) {
		Entity e = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.EVENT);
		if (e == null) return;
		CompoundTag tag = new CompoundTag();
		tag.putString("billboard", "center");
		var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		ComponentSerialization.CODEC.encodeStart(ops, Component.literal(s.text())).result().ifPresent(t -> tag.put("text", t));
		e.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
		e.snapTo(s.x(), BASE_Y + s.y(), s.z(), 0f, 0f);
		e.addTag(TAG);
		level.addFreshEntity(e);
		SIGNS.add(e);
	}
}
