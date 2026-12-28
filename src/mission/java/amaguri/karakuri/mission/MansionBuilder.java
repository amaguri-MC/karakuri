package amaguri.karakuri.mission;

import amaguri.karakuri.loot.LockerBlock;
import amaguri.karakuri.loot.LootInit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** 設計図をワールドに少しずつ置く／片付ける。 */
final class MansionBuilder {
	/** 設計図の y=0 の高さ。1階の床は 64。 */
	static final int BASE_Y = 56;
	static final int SPACING = 1024;
	private static final long BUILD_NANOS = 20_000_000L;
	private static final long CLEAN_NANOS = 4_000_000L;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	private static final int CHUNKS = Grid.SIZE >> 4;
	private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	/** チャンクごとの設計図の添字（下の段から）。空のチャンクは持たない。 */
	private record Part(int cx, int cz, int[] cells) {}

	private final Grid grid;
	private final int originX;
	private final List<Part> parts = new ArrayList<>();
	private final int total;
	private int part, next, placed, asked;

	/** ワールドには触らないので、別スレッドで作れる。 */
	MansionBuilder(Grid grid, int slot) {
		this.grid = grid;
		originX = slot * SPACING;
		int count = 0;
		int[] buffer = new int[16 * 16 * (Grid.MAX_Y - Grid.MIN_Y + 1)];
		for (int cz = 0; cz < CHUNKS; cz++) for (int cx = 0; cx < CHUNKS; cx++) {
			int n = 0;
			for (int y = Grid.MIN_Y; y <= Grid.MAX_Y; y++) for (int z = cz * 16; z < cz * 16 + 16; z++) for (int x = cx * 16; x < cx * 16 + 16; x++) {
				int i = Grid.index(x, y, z);
				if (grid.at(i) != Mat.AIR) buffer[n++] = i;
			}
			if (n > 0) parts.add(new Part(cx, cz, java.util.Arrays.copyOf(buffer, n)));
			count += n;
		}
		total = count;
	}

	/** 置き終わったら true。使うチャンクだけを、置く直前に読み込んで固定する。 */
	boolean step(ServerLevel level) {
		long start = System.nanoTime();
		// 先の分まで読み込みを頼んでおき、用意できたチャンクから置く（読み込み待ちでサーバーを止めない）
		for (int k = 0; k < 3 && asked < parts.size(); k++, asked++) {
			Part a = parts.get(asked);
			// setChunkForced は読み込み終わるまで待つので、頼むだけの方を使う（固定は置き終わりに登録する）
			level.getChunkSource().updateChunkForced(new net.minecraft.world.level.ChunkPos((originX >> 4) + a.cx, a.cz), true);
		}
		while (part < parts.size()) {
			Part p = parts.get(part);
			if (part >= asked || level.getChunkSource().getChunkNow((originX >> 4) + p.cx, p.cz) == null) return false;
			while (next < p.cells.length) {
				int i = p.cells[next++];
				int x = i % Grid.SIZE, z = i / Grid.SIZE % Grid.SIZE, y = i / (Grid.SIZE * Grid.SIZE) + Grid.MIN_Y;
				Mat m = grid.at(i);
				BlockPos at = new BlockPos(originX + x, BASE_Y + y, z);
				// 薬棚は上下を一緒に置く
				if (m == Mat.LOOT_LOCKER) LockerBlock.place(level, at, DIRS[grid.dir(i)]);
				else if (m != Mat.LOCKER_TOP) level.setBlock(at, state(grid, x, y, z), FLAGS);
				placed++;
				if ((next & 15) == 0 && System.nanoTime() - start > BUILD_NANOS) return false;
			}
			level.setChunkForced((originX >> 4) + p.cx, p.cz, true);
			part++;
			next = 0;
			if (System.nanoTime() - start > BUILD_NANOS) break;
		}
		return part >= parts.size();
	}

	int percent() {
		return total == 0 ? 100 : (int) (100L * placed / total);
	}

	/** 終わった屋敷を少しずつ消して、読み込みの固定も外す。 */
	static final class Demolition {
		final int slot;
		private int chunk, section, cell;

		Demolition(int slot) {
			this.slot = slot;
		}

		boolean step(ServerLevel level) {
			long start = System.nanoTime();
			while (chunk < CHUNKS * CHUNKS) {
				int cx = (slot * SPACING >> 4) + chunk % CHUNKS, cz = chunk / CHUNKS;
				if (section == 0 && cell == 0) level.setChunkForced(cx, cz, true);
				LevelChunkSection[] sections = level.getChunk(cx, cz).getSections();
				while (section < sections.length) {
					if (cell == 0 && sections[section].hasOnlyAir()) {
						section++;
						continue;
					}
					int y = level.getMinY() + section * 16;
					while (cell < 4096) {
						// 上から消す
						int c = 4095 - cell++;
						if (!sections[section].getBlockState(c & 15, c >> 8, c >> 4 & 15).isAir())
							level.setBlock(new BlockPos(cx * 16 + (c & 15), y + (c >> 8), cz * 16 + (c >> 4 & 15)), Blocks.AIR.defaultBlockState(), FLAGS);
						if ((cell & 63) == 0 && System.nanoTime() - start > CLEAN_NANOS) return false;
					}
					cell = 0;
					section++;
				}
				level.setChunkForced(cx, cz, false);
				section = 0;
				chunk++;
				if (System.nanoTime() - start > CLEAN_NANOS) break;
			}
			return chunk >= CHUNKS * CHUNKS;
		}
	}

	/** 1マスだけの状態（途中で置き直す時にも使う）。 */
	static BlockState state(Grid g, int x, int y, int z) {
		int i = Grid.index(x, y, z);
		Mat m = g.at(i);
		Direction d = DIRS[g.dir(i)];
		boolean flip = g.flipped(i);
		return switch (m) {
			case BEAM, BEAM_LIGHT -> plain(m).setValue(BlockStateProperties.AXIS, d.getAxis());
			case ST_DARK, ST_MARBLE, ST_STONE, ST_COPPER, ST_DEEP, ST_SOOT, ST_PAINT -> plain(m).setValue(BlockStateProperties.HORIZONTAL_FACING, d).setValue(BlockStateProperties.HALF, flip ? Half.TOP : Half.BOTTOM);
			case FENCE, BARS, PANE, IRONBARS -> plain(m).setValue(BlockStateProperties.NORTH, joins(g, x, y, z - 1)).setValue(BlockStateProperties.SOUTH, joins(g, x, y, z + 1))
				.setValue(BlockStateProperties.WEST, joins(g, x - 1, y, z)).setValue(BlockStateProperties.EAST, joins(g, x + 1, y, z));
			case VINE -> {
				BlockState s = plain(m).setValue(switch (d) {
					case EAST -> BlockStateProperties.EAST;
					case SOUTH -> BlockStateProperties.SOUTH;
					case WEST -> BlockStateProperties.WEST;
					default -> BlockStateProperties.NORTH;
				}, true);
				yield s;
			}
			case LADDER, FURNACE, CHEST, VENT, GATE, CONSOLE, BELT, RAILBAR, LOOT_LOCKER, LOCKER_TOP, PICTURE_SKY, PICTURE_RED, PICTURE_GOLD, PICTURE_GREEN -> plain(m).setValue(BlockStateProperties.HORIZONTAL_FACING, d);
			default -> plain(m);
		};
	}

	private static boolean joins(Grid g, int x, int y, int z) {
		Mat m = g.get(x, y, z);
		return m == Mat.FENCE || m == Mat.BARS || m == Mat.IRONBARS || m == Mat.PANE || m.form == Mat.Form.FULL || m.form == Mat.Form.GLASS && m != Mat.BARRIER && m != Mat.LEAF && m != Mat.BLOSSOM;
	}

	static BlockState plain(Mat m) {
		return switch (m) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case SPRUCE -> Blocks.SPRUCE_PLANKS.defaultBlockState();
			case DARKWOOD -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case PALE -> Blocks.BIRCH_PLANKS.defaultBlockState();
			case PARQUET -> Blocks.OAK_PLANKS.defaultBlockState();
			case MARBLE -> Blocks.SMOOTH_QUARTZ.defaultBlockState();
			case ANDESITE -> Blocks.POLISHED_ANDESITE.defaultBlockState();
			case BLACKTILE -> Blocks.POLISHED_BLACKSTONE.defaultBlockState();
			case PLASTER -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
			case ROSEWOOD -> Blocks.MANGROVE_PLANKS.defaultBlockState();
			case TEAL -> Blocks.DARK_PRISMARINE.defaultBlockState();
			case NAVY -> Blocks.CONCRETE.blue().defaultBlockState();
			case BRICK -> Blocks.BRICKS.defaultBlockState();
			case STONEBRICK -> Blocks.STONE_BRICKS.defaultBlockState();
			case MOSSBRICK -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
			case DEEPBRICK -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
			case DEEPTILE -> Blocks.DEEPSLATE_TILES.defaultBlockState();
			case TUFF -> Blocks.TUFF_BRICKS.defaultBlockState();
			case COPPER -> Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
			case COPPER_OLD -> Blocks.CUT_COPPER.waxed().weathered().defaultBlockState();
			case COPPER_GREEN -> Blocks.CUT_COPPER.waxed().oxidized().defaultBlockState();
			case CHISEL, FOOTHOLD -> Blocks.CHISELED_COPPER.waxed().unaffected().defaultBlockState();
			case GRATE -> Blocks.COPPER_GRATE.waxed().unaffected().defaultBlockState();
			case BRASS, EXIT -> Blocks.GOLD_BLOCK.defaultBlockState();
			case GILT -> Blocks.STRIPPED_BAMBOO_BLOCK.defaultBlockState();
			case IRON -> Blocks.IRON_BLOCK.defaultBlockState();
			case SMOOTH -> Blocks.SMOOTH_STONE.defaultBlockState();
			case PILLAR, BEAM -> Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
			case PILLAR_PALE -> Blocks.QUARTZ_PILLAR.defaultBlockState();
			case BEAM_LIGHT -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
			case SHELF -> Blocks.BOOKSHELF.defaultBlockState();
			case GLASS -> Blocks.GLASS.defaultBlockState();
			case AMBER -> Blocks.STAINED_GLASS.orange().defaultBlockState();
			case RUBY -> Blocks.STAINED_GLASS.red().defaultBlockState();
			case SKY -> Blocks.STAINED_GLASS.lightBlue().defaultBlockState();
			case JADE -> Blocks.STAINED_GLASS.lime().defaultBlockState();
			case MOSS -> Blocks.MOSS_BLOCK.defaultBlockState();
			case SOIL -> Blocks.COARSE_DIRT.defaultBlockState();
			case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
			case LEAF -> Blocks.AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
			case BLOSSOM -> Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
			case TRUNK -> Blocks.JUNGLE_LOG.defaultBlockState();
			case PETAL_RED -> Blocks.WOOL.red().defaultBlockState();
			case PETAL_PINK -> Blocks.WOOL.pink().defaultBlockState();
			case WHITE -> Blocks.WOOL.white().defaultBlockState();
			case GREEN -> Blocks.WOOL.green().defaultBlockState();
			case BLUE -> Blocks.WOOL.blue().defaultBlockState();
			case BLACK -> Blocks.WOOL.black().defaultBlockState();
			case CRIMSON -> Blocks.CONCRETE.red().defaultBlockState();
			case ST_DARK -> Blocks.DARK_OAK_STAIRS.defaultBlockState();
			case ST_MARBLE -> Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState();
			case ST_STONE -> Blocks.STONE_BRICK_STAIRS.defaultBlockState();
			case ST_COPPER -> Blocks.CUT_COPPER_STAIRS.waxed().unaffected().defaultBlockState();
			case ST_DEEP -> Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
			case SL_DARK -> Blocks.DARK_OAK_SLAB.defaultBlockState();
			case SL_MARBLE -> Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
			case SL_STONE -> Blocks.STONE_BRICK_SLAB.defaultBlockState();
			case SL_COPPER -> Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState();
			case TOP_DARK -> top(Blocks.DARK_OAK_SLAB);
			case TOP_MARBLE -> top(Blocks.SMOOTH_QUARTZ_SLAB);
			case TOP_STONE -> top(Blocks.STONE_BRICK_SLAB);
			case TOP_COPPER -> top(Blocks.CUT_COPPER_SLAB.waxed().unaffected());
			case RED_CARPET -> Blocks.CARPET.red().defaultBlockState();
			case GOLD_CARPET -> Blocks.CARPET.yellow().defaultBlockState();
			case GREEN_CARPET -> Blocks.CARPET.green().defaultBlockState();
			case BLUE_CARPET -> Blocks.CARPET.blue().defaultBlockState();
			case MOSS_CARPET -> Blocks.MOSS_CARPET.defaultBlockState();
			case FENCE -> Blocks.DARK_OAK_FENCE.defaultBlockState();
			case BARS -> Blocks.COPPER_BARS.waxed().unaffected().defaultBlockState();
			case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState();
			case PANE -> Blocks.GLASS_PANE.defaultBlockState();
			case VINE -> Blocks.VINE.defaultBlockState();
			case FERN -> Blocks.FERN.defaultBlockState();
			case FLOWER_RED -> Blocks.POPPY.defaultBlockState();
			case FLOWER_BLUE -> Blocks.CORNFLOWER.defaultBlockState();
			case FLOWER_WHITE -> Blocks.AZURE_BLUET.defaultBlockState();
			case WATER -> Blocks.WATER.defaultBlockState();
			case LILY -> Blocks.LILY_PAD.defaultBlockState();
			case LADDER -> Blocks.LADDER.defaultBlockState();
			case LANTERN -> Blocks.LANTERN.defaultBlockState();
			case HANG_LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
			case SEA, GLOW -> Blocks.SEA_LANTERN.defaultBlockState();
			case BULB -> Blocks.COPPER_BULB.waxed().unaffected().defaultBlockState().setValue(BlockStateProperties.LIT, true);
			case CANDLES -> Blocks.DYED_CANDLE.white().defaultBlockState().setValue(BlockStateProperties.CANDLES, 3).setValue(BlockStateProperties.LIT, true);
			case ROD -> Blocks.END_ROD.defaultBlockState();
			case SHROOM -> Blocks.SHROOMLIGHT.defaultBlockState();
			case FROG -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
			case LIGHT -> Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
			case BARREL -> Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
			case HAY -> Blocks.HAY_BLOCK.defaultBlockState();
			case TABLE -> Blocks.SMITHING_TABLE.defaultBlockState();
			case FURNACE -> Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
			case CAULDRON -> Blocks.CAULDRON.defaultBlockState();
			case PICTURE_SKY -> Blocks.GLAZED_TERRACOTTA.lightBlue().defaultBlockState();
			case PICTURE_RED -> Blocks.GLAZED_TERRACOTTA.red().defaultBlockState();
			case PICTURE_GOLD -> Blocks.GLAZED_TERRACOTTA.yellow().defaultBlockState();
			case PICTURE_GREEN -> Blocks.GLAZED_TERRACOTTA.green().defaultBlockState();
			case GLOW_SOON -> Blocks.CONCRETE.orange().defaultBlockState();
			case GLOW_OFF -> Blocks.CONCRETE.gray().defaultBlockState();
			case BARRIER -> Blocks.BARRIER.defaultBlockState();
			case VENT -> MansionBlocks.VENT.defaultBlockState();
			case GATE -> MansionBlocks.GATE.defaultBlockState();
			case CONSOLE -> MansionBlocks.CONSOLE.defaultBlockState();
			case CHEST -> Blocks.CHEST.defaultBlockState();
			case SOOT -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
			case MUD -> Blocks.MUD_BRICKS.defaultBlockState();
			case CINDER -> Blocks.SMOOTH_BASALT.defaultBlockState();
			case SAND -> Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
			case COAL -> Blocks.COAL_BLOCK.defaultBlockState();
			case RUST -> Blocks.CUT_COPPER.waxed().exposed().defaultBlockState();
			case GIRDER -> Blocks.POLISHED_BASALT.defaultBlockState();
			case TILE -> Blocks.QUARTZ_BRICKS.defaultBlockState();
			case ENAMEL -> Blocks.CONCRETE.white().defaultBlockState();
			case PAINT -> Blocks.WARPED_PLANKS.defaultBlockState();
			case OLIVE -> Blocks.CONCRETE.green().defaultBlockState();
			case BALLAST -> Blocks.ANDESITE.defaultBlockState();
			case CALCITE -> Blocks.CALCITE.defaultBlockState();
			case MOLTEN -> MansionBlocks.MOLTEN.defaultBlockState();
			case CLOUD -> MansionBlocks.CLOUD.defaultBlockState();
			case BELT -> MansionBlocks.BELT.defaultBlockState();
			case RAILBAR -> MansionBlocks.RAILBAR.defaultBlockState();
			case DRAFT -> MansionBlocks.DRAFT.defaultBlockState();
			case ST_SOOT -> Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState();
			case ST_PAINT -> Blocks.WARPED_STAIRS.defaultBlockState();
			case SL_SOOT -> Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState();
			case SL_PAINT -> Blocks.WARPED_SLAB.defaultBlockState();
			case TOP_SOOT -> top(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
			case TOP_PAINT -> top(Blocks.WARPED_SLAB);
			case IRONBARS -> Blocks.IRON_BARS.defaultBlockState();
			case PEARL -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
			case LOOT_CRATE -> LootInit.CRATE.defaultBlockState();
			case LOOT_BARREL -> LootInit.BARREL.defaultBlockState();
			case LOOT_LOCKER, LOCKER_TOP -> LootInit.LOCKER.defaultBlockState();
		};
	}

	private static BlockState top(Block slab) {
		return slab.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP);
	}
}
