package amaguri.karakuri.training;

import amaguri.karakuri.loot.LootInit;
import amaguri.karakuri.mission.MansionBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/** 稽古場を1人分ずつ建てる。サーバースレッド専用。 */
final class CourseBuilder {
	static final int BASE_Y = 64;
	/** 人ごとの x の間隔。 */
	static final int SPACING = 512;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int SX = CoursePlan.MAX_X - CoursePlan.MIN_X + 1;
	private static final int SZ = CoursePlan.MAX_Z - CoursePlan.MIN_Z + 1;
	private static final int TOTAL = SX * SZ * (CoursePlan.MAX_Y - CoursePlan.LOW_Y + 1);

	private final int originX;
	private int next;
	private int asked;
	private boolean loaded;
	private final int slot;

	CourseBuilder(int slot) {
		this.slot = slot;
		originX = slot * SPACING;
	}

	/** deadline（nanoTime）まで置く。建て終わったら true。前の人の残り（開いた幕など）も上書きする。 */
	boolean step(ServerLevel level, long deadline) {
		if (!loaded && !(loaded = load(level))) return false;
		while (next < TOTAL) {
			int x = CoursePlan.MIN_X + next % SX;
			int z = CoursePlan.MIN_Z + next / SX % SZ;
			int y = CoursePlan.LOW_Y + next / SX / SZ;
			next++;
			BlockPos pos = new BlockPos(originX + x, BASE_Y + y, z);
			BlockState state = state(CoursePlan.get(x, y, z));
			if (level.getBlockState(pos) != state) level.setBlock(pos, state, FLAGS);
			if ((next & 63) == 0 && System.nanoTime() > deadline) break;
		}
		return next >= TOTAL;
	}

	/** 1tick に4つずつ読み込みを頼み、全部そろったら固定を登録する（待って止まらないように）。 */
	private boolean load(ServerLevel level) {
		int x0 = (originX + CoursePlan.MIN_X) >> 4, nx = ((originX + CoursePlan.MAX_X) >> 4) - x0 + 1;
		int z0 = CoursePlan.MIN_Z >> 4, nz = (CoursePlan.MAX_Z >> 4) - z0 + 1;
		var source = level.getChunkSource();
		for (int k = 0; k < 4 && asked < nx * nz; k++, asked++)
			source.updateChunkForced(new net.minecraft.world.level.ChunkPos(x0 + asked % nx, z0 + asked / nx), true);
		if (asked < nx * nz) return false;
		for (int i = 0; i < nx * nz; i++) if (source.getChunkNow(x0 + i % nx, z0 + i / nx) == null) return false;
		force(level, slot, true);
		return true;
	}

	static void force(ServerLevel level, int slot, boolean on) {
		int ox = slot * SPACING;
		for (int x = (ox + CoursePlan.MIN_X) >> 4; x <= (ox + CoursePlan.MAX_X) >> 4; x++)
			for (int z = CoursePlan.MIN_Z >> 4; z <= CoursePlan.MAX_Z >> 4; z++) level.setChunkForced(x, z, on);
	}

	static BlockState state(CoursePlan.Mat m) {
		return switch (m) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case LIGHT -> Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
			case FLOOR -> Blocks.SPRUCE_PLANKS.defaultBlockState();
			case FLOOR_DARK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case EDGE -> Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
			case PAD -> Blocks.GOLD_BLOCK.defaultBlockState();
			case CHALK -> Blocks.STRIPPED_BAMBOO_BLOCK.defaultBlockState();
			case CUSHION -> Blocks.WOOL.purple().defaultBlockState();
			case POST -> Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
			case BEAM -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
			case BOARD -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case CEILING -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case LOW_SLAB -> Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP);
			case SKY -> Blocks.CONCRETE.blue().defaultBlockState();
			case STAR -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
			case MOON -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
			case HOUSE_RED -> Blocks.DYED_TERRACOTTA.red().defaultBlockState();
			case HOUSE_TEAL -> Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
			case HOUSE_PALE -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
			case ROOF -> Blocks.DEEPSLATE_TILES.defaultBlockState();
			case WINDOW -> Blocks.SHROOMLIGHT.defaultBlockState();
			case CURTAIN_RED -> Blocks.WOOL.red().defaultBlockState();
			case CURTAIN_DARK -> Blocks.DYED_TERRACOTTA.red().defaultBlockState();
			case GILT -> Blocks.GOLD_BLOCK.defaultBlockState();
			case PINE -> Blocks.WOOL.green().defaultBlockState();
			case FENCE -> Blocks.SPRUCE_FENCE.defaultBlockState()
				.setValue(BlockStateProperties.WEST, true).setValue(BlockStateProperties.EAST, true);
			case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState();
			case HANGING_LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			case SANDBAG -> Blocks.WOOL.brown().defaultBlockState();
			case VENT -> MansionBlocks.VENT.defaultBlockState();
			case CONSOLE -> MansionBlocks.CONSOLE.defaultBlockState();
			case GATE -> MansionBlocks.GATE.defaultBlockState();
			case CRATE -> LootInit.CRATE.defaultBlockState();
		};
	}
}
