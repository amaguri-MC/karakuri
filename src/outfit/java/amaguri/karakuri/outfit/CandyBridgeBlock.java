package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.MapCodec;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 飴の橋の板。上面の高さを4分の1ブロックずつ変えられる。橋の効果が消えていれば、予約した刻みで自分から消える（途中で落ちても残らない）。 */
public final class CandyBridgeBlock extends Block {
	public static final MapCodec<CandyBridgeBlock> CODEC = simpleCodec(CandyBridgeBlock::new);
	public static final IntegerProperty STEP = IntegerProperty.create("step", 1, 4);
	private static final VoxelShape[] SHAPES = {Block.box(0, 0, 0, 16, 4, 16), Block.box(0, 4, 0, 16, 8, 16), Block.box(0, 8, 0, 16, 12, 16), Block.box(0, 12, 0, 16, 16, 16)};
	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, Karakuri.id("candy_bridge"));
	static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	/** いま効果が続いている板。サーバースレッド専用。 */
	private static final Set<GlobalPos> LIVE = new HashSet<>();

	static final Block BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY, new CandyBridgeBlock(
		BlockBehaviour.Properties.of().strength(-1f, 3_600_000f).sound(SoundType.HONEY_BLOCK).noOcclusion().noLootTable().lightLevel(s -> 5).setId(KEY)));

	private CandyBridgeBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(STEP, 4));
	}

	static void init() {}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STEP);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES[state.getValue(STEP) - 1];
	}

	/** 板を1枚置く。空気の所だけ。 */
	static boolean place(ServerLevel level, BlockPos pos, int step, int ticks) {
		if (!level.getBlockState(pos).isAir() || !level.setBlock(pos, BLOCK.defaultBlockState().setValue(STEP, step), FLAGS)) return false;
		LIVE.add(GlobalPos.of(level.dimension(), pos));
		level.scheduleTick(pos, BLOCK, ticks);
		return true;
	}

	/** 板を1枚片付ける。ほかの物に置き換わっていれば触らない。 */
	static void remove(ServerLevel level, BlockPos pos) {
		LIVE.remove(GlobalPos.of(level.dimension(), pos));
		if (level.getBlockState(pos).is(BLOCK)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (LIVE.contains(GlobalPos.of(level.dimension(), pos))) level.scheduleTick(pos, this, 40);
		else level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
	}
}
