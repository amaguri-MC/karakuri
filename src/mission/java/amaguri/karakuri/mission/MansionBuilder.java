package amaguri.karakuri.mission;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

/** 設計図をワールドに少しずつ置く。 */
final class MansionBuilder {
	static final int BASE_Y = 64;
	static final int SPACING = 1024;
	/** 1tick に使う時間の上限。 */
	private static final long BUDGET_NANOS = 10_000_000L;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private record Placement(BlockPos pos, BlockState state) {}

	private final List<Placement> queue = new ArrayList<>();
	private int next;

	MansionBuilder(MansionPlan.Mat[] b, int originX) {
		// 下の段から置く
		for (int y = MansionPlan.MIN_Y; y <= MansionPlan.MAX_Y; y++)
			for (int z = 0; z < MansionPlan.SIZE; z++)
				for (int x = 0; x < MansionPlan.SIZE; x++) {
					MansionPlan.Mat m = MansionPlan.get(b, x, y, z);
					if (m != MansionPlan.Mat.AIR) queue.add(new Placement(new BlockPos(originX + x, BASE_Y + y, z), state(m)));
				}
		addLights(b, originX);
	}

	/** 動画で見やすいよう、部屋の空中に見えない明かりを足す。 */
	private void addLights(MansionPlan.Mat[] b, int originX) {
		BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
		for (int z = 3; z < MansionPlan.SIZE; z += 5)
			for (int x = 3; x < MansionPlan.SIZE; x += 5)
				if (MansionPlan.get(b, x, 0, z) != MansionPlan.Mat.AIR && MansionPlan.get(b, x, 4, z) == MansionPlan.Mat.AIR)
					queue.add(new Placement(new BlockPos(originX + x, BASE_Y + 4, z), light));
	}

	/** 置き終わったら true。 */
	boolean step(ServerLevel level) {
		long start = System.nanoTime();
		while (next < queue.size()) {
			Placement p = queue.get(next++);
			level.setBlock(p.pos, p.state, FLAGS);
			if (System.nanoTime() - start > BUDGET_NANOS) break;
		}
		return next >= queue.size();
	}

	/** 屋敷のチャンク（周囲1チャンクも）を読み込み固定する／外す。 */
	static void force(ServerLevel level, int slot, boolean on) {
		int cx = (slot * SPACING) >> 4;
		int n = MansionPlan.SIZE >> 4;
		for (int x = -1; x <= n; x++) for (int z = -1; z <= n; z++) level.setChunkForced(cx + x, z, on);
	}

	private static BlockState state(MansionPlan.Mat m) {
		return switch (m) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case FLOOR -> Blocks.SPRUCE_PLANKS.defaultBlockState();
			case TILE -> Blocks.POLISHED_ANDESITE.defaultBlockState();
			case PAPER -> Blocks.BIRCH_PLANKS.defaultBlockState();
			case WALL, CEILING -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case PILLAR -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
			case BEAM -> Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
			case SHELF -> Blocks.BOOKSHELF.defaultBlockState();
			case STONE -> Blocks.SMOOTH_STONE.defaultBlockState();
			case CRATE -> Blocks.HAY_BLOCK.defaultBlockState();
			case MOSS -> Blocks.MOSS_BLOCK.defaultBlockState();
			case BRASS, EXIT -> Blocks.GOLD_BLOCK.defaultBlockState();
			case COPPER -> Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
			case DIAL -> Blocks.CHISELED_COPPER.waxed().unaffected().defaultBlockState();
			case LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			case LAMP, GLOW -> Blocks.SEA_LANTERN.defaultBlockState();
			case LADDER_SOUTH -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			case LADDER_NORTH -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
			case TABLE -> Blocks.SMITHING_TABLE.defaultBlockState();
			case LEVER_SOUTH_WALL -> lever(Direction.NORTH);
			case LEVER_EAST_WALL -> lever(Direction.WEST);
			case BOSS_DOOR -> Blocks.IRON_BLOCK.defaultBlockState();
			case CAGE -> Blocks.COPPER_GRATE.waxed().unaffected().defaultBlockState();
		};
	}

	private static BlockState lever(Direction facing) {
		return Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, facing);
	}
}
