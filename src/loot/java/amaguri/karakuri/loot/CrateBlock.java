package amaguri.karakuri.loot;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 行商の葛籠とぜんまい樽。wobble はクライアントが揺らす時だけ変える見た目。 */
public final class CrateBlock extends Block {
	public static final IntegerProperty WOBBLE = IntegerProperty.create("wobble", 0, 2);
	public static final MapCodec<CrateBlock> CODEC = simpleCodec(p -> new CrateBlock(p, Block.box(1, 0, 2, 15, 13, 14)));
	private final VoxelShape shape;

	CrateBlock(BlockBehaviour.Properties props, VoxelShape shape) {
		super(props);
		this.shape = shape;
		registerDefaultState(stateDefinition.any().setValue(WOBBLE, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(WOBBLE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shape;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) LootInit.clientAnimate.accept(level, pos.immutable());
	}
}
