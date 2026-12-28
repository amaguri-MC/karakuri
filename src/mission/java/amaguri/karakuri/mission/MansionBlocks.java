package amaguri.karakuri.mission;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 舞台の設備のブロック。GEAR・FAN・RAY・SAW・ROD・HAMMER・DECK は回る部品の見た目に使うだけで、置かない。 */
public final class MansionBlocks {
	/** 向きのある設備（換気扇の格子・錠前格子・からくり錠の台）。 */
	public static class Fixture extends Block {
		public static final MapCodec<Fixture> CODEC = simpleCodec(p -> new Fixture(p, Shapes.block()));
		private final Map<Direction, VoxelShape> shapes;

		Fixture(BlockBehaviour.Properties props, VoxelShape north) {
			super(props);
			shapes = Shapes.rotateHorizontal(north);
			registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(BlockStateProperties.HORIZONTAL_FACING);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return shapes.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
		}
	}

	/** 溶けた真鍮。落ちても痛くない（熱さは Job が見て、安全な所へ戻す）。 */
	public static final class Molten extends Block {
		public static final MapCodec<Molten> CODEC = simpleCodec(Molten::new);
		private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

		Molten(BlockBehaviour.Properties props) {
			super(props);
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return SHAPE;
		}

		@Override
		public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {}
	}

	/** 雲海。見た目は詰まっているが、体はすり抜ける。 */
	public static final class Cloud extends Block {
		public static final MapCodec<Cloud> CODEC = simpleCodec(Cloud::new);

		Cloud(BlockBehaviour.Properties props) {
			super(props);
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return Shapes.empty();
		}
	}

	/** 目に見えない風の通り道。 */
	public static final class Draft extends Block {
		public static final MapCodec<Draft> CODEC = simpleCodec(Draft::new);

		Draft(BlockBehaviour.Properties props) {
			super(props);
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
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return Shapes.empty();
		}
	}

	/** 送り帯。乗った者を向きへ運ぶ（画面側でも同じ計算をするので、なめらかに動く）。 */
	public static final class Belt extends Fixture {
		private static final MapCodec<Belt> BELT_CODEC = simpleCodec(Belt::new);

		Belt(BlockBehaviour.Properties props) {
			super(props, Shapes.block());
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return BELT_CODEC;
		}

		@Override
		public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
			if (entity.onGround()) {
				Direction d = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
				entity.setDeltaMovement(entity.getDeltaMovement().add(d.getStepX() * 0.05, 0, d.getStepZ() * 0.05));
			}
			super.stepOn(level, pos, state, entity);
		}
	}

	public static final Block VENT = register("vent", p -> new Fixture(p, Block.box(0, 0, 6, 16, 16, 10)), metal());
	public static final Block GATE = register("lock_gate", p -> new Fixture(p, Block.box(0, 0, 5, 16, 16, 11)), metal());
	public static final Block CONSOLE = register("lock_console", p -> new Fixture(p, Block.box(2, 0, 2, 14, 15, 14)), metal().lightLevel(s -> 7));
	public static final Block GEAR = register("gear", Block::new, metal());
	public static final Block FAN = register("fan_blades", Block::new, metal());
	public static final Block RAY = register("light_thread", Block::new, metal());
	public static final Block SAW = register("saw_arm", Block::new, metal());
	public static final Block ROD = register("pendulum_rod", Block::new, metal());

	public static final Block MOLTEN = register("molten_brass", Molten::new, metal().sound(SoundType.BASALT).lightLevel(s -> 15));
	public static final Block CLOUD = register("cloud_sea", Cloud::new, BlockBehaviour.Properties.of().strength(-1f, 3_600_000f).sound(SoundType.WOOL).noLootTable());
	public static final Block BELT = register("send_belt", Belt::new, BlockBehaviour.Properties.of().strength(-1f, 3_600_000f).sound(SoundType.COPPER).noLootTable());
	public static final Block RAILBAR = register("rail_bar", p -> new Fixture(p, Block.box(6, 0, 0, 10, 3, 16)), metal());
	public static final Block DRAFT = register("draft", Draft::new, BlockBehaviour.Properties.of().noCollision().noOcclusion().strength(-1f, 3_600_000f).noLootTable());
	public static final Block HAMMER = register("drop_hammer", Block::new, metal());
	public static final Block DECK = register("lift_deck", Block::new, metal());

	private MansionBlocks() {}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().strength(-1f, 3_600_000f).sound(SoundType.COPPER).noOcclusion().noLootTable();
	}

	private static Block register(String path, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Karakuri.id(path));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	static void init() {
		// 人形が溶けた真鍮や雲へ歩いて行かないように
		LandPathTypeRegistry.register(MOLTEN, PathType.LAVA, null);
		LandPathTypeRegistry.register(CLOUD, PathType.LAVA, null);
	}
}
