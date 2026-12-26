package amaguri.karakuri.mission;

import amaguri.karakuri.guard.GuardEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 換気扇。叩くと壊れ、つながった格子が全部開いてダクトへ入れる。サーバースレッド専用。 */
public final class Vents {
	public static final float DURABILITY = 20f;
	/** 壊れた音が届く距離。 */
	static final double NOISE = 14;

	private static final class Vent {
		MansionPlan.Fan fan;
		List<BlockPos> cells;
		Vec3 center;
		float left = DURABILITY;
	}

	private static final List<Vent> VENTS = new ArrayList<>();
	private static ServerLevel world;
	private static Machines machines;

	private Vents() {}

	static void begin(ServerLevel level, MansionPlan plan, int originX, Machines m) {
		clear();
		world = level;
		machines = m;
		for (MansionPlan.Duct d : plan.ducts) for (MansionPlan.Fan f : List.of(d.a(), d.b())) {
			Vent v = new Vent();
			v.fan = f;
			v.cells = f.cells().stream().map(s -> new BlockPos(originX + s.x(), MansionBuilder.BASE_Y + s.y(), s.z())).toList();
			v.center = new Vec3(originX + f.x(), MansionBuilder.BASE_Y + f.y(), f.z());
			VENTS.add(v);
		}
	}

	static void clear() {
		VENTS.clear();
		world = null;
		machines = null;
	}

	/** 攻撃がブロックに当たった。換気扇に効いたら true。 */
	public static boolean hit(ServerLevel level, BlockPos pos, ServerPlayer player, float damage) {
		if (level != world || !(damage > 0)) return false;
		for (Vent v : VENTS) {
			if (!v.cells.contains(pos)) continue;
			v.left -= damage;
			level.playSound(null, pos, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.BLOCKS, 0.9f, v.left > 0 ? 1.3f : 0.7f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.center.x, v.center.y, v.center.z, 8, 0.5, 0.5, 0.5, 0.1);
			if (v.left <= 0) {
				VENTS.remove(v);
				open(level, v);
			}
			return true;
		}
		return false;
	}

	private static void open(ServerLevel level, Vent v) {
		for (BlockPos p : v.cells) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.playSound(null, v.cells.get(0), SoundEvents.COPPER_GRATE_BREAK, SoundSource.BLOCKS, 1.4f, 0.7f);
		level.playSound(null, v.cells.get(0), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5f, 1.7f);
		level.sendParticles(ParticleTypes.POOF, v.center.x, v.center.y, v.center.z, 14, 0.6, 0.6, 0.6, 0.05);
		if (machines != null) machines.blowOff(v.fan);
		for (GuardEntity g : level.getEntitiesOfClass(GuardEntity.class, new AABB(v.center, v.center).inflate(NOISE))) g.hear(v.center);
	}
}
