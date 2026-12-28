package amaguri.karakuri.loot;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.Map;

/** 細長い薬棚（高さ2）。2発で壊れるか、右クリックで開く。 */
public final class LockerBlock extends Block {
	public static final BooleanProperty DAMAGED = BooleanProperty.create("damaged");
	public static final MapCodec<LockerBlock> CODEC = simpleCodec(LockerBlock::new);
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(2, 0, 3, 14, 16, 14));

	LockerBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any()
			.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
			.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER)
			.setValue(DAMAGED, false));
	}

	/** pos が下段。facing は正面の向き。 */
	public static void place(ServerLevel level, BlockPos pos, Direction facing) {
		Direction f = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
		BlockState state = LootInit.LOCKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f);
		level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.setBlock(pos.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
			Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.DOUBLE_BLOCK_HALF, DAMAGED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.isSpectator()) return InteractionResult.PASS;
		if (level instanceof ServerLevel server && player instanceof ServerPlayer p) Crates.open(server, pos, p);
		return InteractionResult.SUCCESS;
	}
}
