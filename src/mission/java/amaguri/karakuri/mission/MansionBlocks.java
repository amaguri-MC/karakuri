package amaguri.karakuri.mission;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 屋敷の設備のブロック。GEAR 以下は回る部品の見た目に使うだけで、置かない。 */
public final class MansionBlocks {
	/** 向きのある設備（換気扇の格子・錠前格子・からくり錠の台）。 */
	public static final class Fixture extends Block {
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

	public static final Block VENT = register("vent", p -> new Fixture(p, Block.box(0, 0, 6, 16, 16, 10)), metal());
	public static final Block GATE = register("lock_gate", p -> new Fixture(p, Block.box(0, 0, 5, 16, 16, 11)), metal());
	public static final Block CONSOLE = register("lock_console", p -> new Fixture(p, Block.box(2, 0, 2, 14, 15, 14)), metal().lightLevel(s -> 7));
	public static final Block GEAR = register("gear", Block::new, metal());
	public static final Block FAN = register("fan_blades", Block::new, metal());
	public static final Block RAY = register("light_thread", Block::new, metal());
	public static final Block SAW = register("saw_arm", Block::new, metal());
	public static final Block ROD = register("pendulum_rod", Block::new, metal());

	private MansionBlocks() {}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().strength(-1f, 3_600_000f).sound(SoundType.COPPER).noOcclusion().noLootTable();
	}

	private static Block register(String path, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Karakuri.id(path));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	static void init() {}
}
