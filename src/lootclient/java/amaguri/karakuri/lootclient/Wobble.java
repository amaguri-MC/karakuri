package amaguri.karakuri.lootclient;

import amaguri.karakuri.loot.CrateBlock;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** 近くの箱をときどきカタカタ揺らす（このクライアントの見た目だけ）。 */
final class Wobble {
	private static final int[] STEPS = {1, 1, 2, 2, 1, 2, 0};
	private static final Map<BlockPos, Integer> ACTIVE = new HashMap<>();

	private Wobble() {}

	static void start(Level level, BlockPos pos) {
		if (!level.isClientSide() || ACTIVE.size() >= 24 || ACTIVE.putIfAbsent(pos, 0) != null) return;
		level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.LADDER_STEP, SoundSource.BLOCKS,
			0.25f, 1.6f, false);
	}

	static void tick(ClientLevel level) {
		ACTIVE.entrySet().removeIf(e -> {
			BlockState state = level.getBlockState(e.getKey());
			if (!(state.getBlock() instanceof CrateBlock)) return true;
			int i = e.getValue();
			level.setBlock(e.getKey(), state.setValue(CrateBlock.WOBBLE, STEPS[i]), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			e.setValue(i + 1);
			return i + 1 >= STEPS.length;
		});
	}

	static void clear() {
		ACTIVE.clear();
	}
}
