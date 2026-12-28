package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * せり上がりの当たり。目には見えず、形は画面側で描く。
 * 置いた時に予約した tick で自分が要るかを確かめ、要らなければ消える（予約は世界と一緒に保存されるので、途中で落ちても残らない）。
 */
final class RiserBlock extends Block {
	private static final MapCodec<RiserBlock> CODEC = simpleCodec(RiserBlock::new);
	private static final int RECHECK = 40;
	static final Block BLOCK = register();

	private RiserBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	private static Block register() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Karakuri.id("stage_riser"));
		return Registry.register(BuiltInRegistries.BLOCK, key, new RiserBlock(BlockBehaviour.Properties.of().setId(key)
			.strength(-1f, 3_600_000f).sound(SoundType.WOOD).noOcclusion().noLootTable()
			.isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));
	}

	static void init() {}

	static void place(ServerLevel level, BlockPos pos) {
		level.setBlock(pos, BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** まだ自分の物なら空気へ戻す（上から別の物が置かれていたら触らない）。 */
	static void clear(ServerLevel level, BlockPos pos) {
		if (level.getBlockState(pos).is(BLOCK)) level.removeBlock(pos, false);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (!level.isClientSide()) level.scheduleTick(pos, this, RECHECK);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (StageHand.holds(level, pos)) level.scheduleTick(pos, this, RECHECK);
		else level.removeBlock(pos, false);
	}
}
