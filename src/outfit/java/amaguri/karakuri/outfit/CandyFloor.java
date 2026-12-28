package amaguri.karakuri.outfit;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 床に広がる飴。サーバーの当たりと画面の絵で同じ物を使う。 */
public final class CandyFloor {
	private CandyFloor() {}

	/** 床の高さを調べる物差し。サーバーと画面で同じ答えになる。 */
	private static CraftMath.Floor floor(Level level) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		return (x, z, near) -> {
			int top = (int) Math.floor(near + 0.6);
			for (int y = top; y >= top - 3; y--) {
				var shape = level.getBlockState(p.set(x, y, z)).getCollisionShape(level, p);
				if (shape.isEmpty()) continue;
				double h = y + shape.max(Direction.Axis.Y);
				if (h > near + 0.6) return Double.NaN;
				// すぐ上がふさがっている所には流れ込まない
				p.set(x, (int) Math.floor(h + 0.01), z);
				return p.getY() != y && !level.getBlockState(p).getCollisionShape(level, p).isEmpty() ? Double.NaN : h;
			}
			return Double.NaN;
		};
	}

	/** 飴が床づたいに広がるマス。 */
	public static Map<Long, CraftMath.Cell> spread(Level level, Vec3 at, double radius) {
		return CraftMath.spread(floor(level), at.x, at.y, at.z, radius);
	}
}
