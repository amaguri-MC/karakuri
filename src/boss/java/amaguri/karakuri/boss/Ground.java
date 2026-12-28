package amaguri.karakuri.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** 親方が動ける床。間に入った時に一度だけ調べる。床が無い所・柱・壁ぎわへは体の幅ぶん近づかない。 */
final class Ground {
	/** 中心からの半分の広さ（マス）。 */
	private static final int HALF = 20;
	/** 頭上に要る高さ。 */
	private static final int TALL = 7;

	private final double cx, cz, reach;
	private final boolean[] ok;
	/** 柱を回り込む側。 */
	private int side = 1;

	Ground(double cx, double cz, double reach, boolean[] ok) {
		this.cx = cx;
		this.cz = cz;
		this.reach = reach;
		this.ok = ok;
	}

	static Ground scan(ServerLevel level, Vec3 center, double body) {
		int n = HALF * 2 + 1, y = (int) Math.round(center.y);
		BlockPos mid = BlockPos.containing(center.x, y, center.z);
		boolean[] open = new boolean[n * n];
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
			p.set(mid.getX() + x - HALF, y - 1, mid.getZ() + z - HALF);
			boolean free = !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
			for (int h = 0; h < TALL && free; h++) {
				p.setY(y + h);
				var shape = level.getBlockState(p).getCollisionShape(level, p);
				// 敷物くらいの段は平らとみなす
				free = shape.isEmpty() || h == 0 && shape.max(net.minecraft.core.Direction.Axis.Y) < 0.2;
			}
			open[z * n + x] = free;
		}
		return new Ground(center.x, center.z, HALF - 1 - body, erode(open, n, (int) Math.ceil(body)));
	}

	/** 体の半幅ぶん内側だけを残す。 */
	static boolean[] erode(boolean[] open, int n, int r) {
		boolean[] out = new boolean[n * n];
		for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
			boolean free = true;
			for (int dz = -r; dz <= r && free; dz++) for (int dx = -r; dx <= r && free; dx++) {
				if (dx * dx + dz * dz > r * r + 1) continue;
				int ax = x + dx, az = z + dz;
				free = ax >= 0 && az >= 0 && ax < n && az < n && open[az * n + ax];
			}
			out[z * n + x] = free;
		}
		return out;
	}

	boolean fits(double x, double z) {
		if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > reach * reach) return false;
		int ix = (int) Math.floor(x) - (int) Math.floor(cx) + HALF, iz = (int) Math.floor(z) - (int) Math.floor(cz) + HALF, n = HALF * 2 + 1;
		return ix >= 0 && iz >= 0 && ix < n && iz < n && ok[iz * n + ix];
	}

	/** 1歩。ふさがっていれば壁に沿って滑る。動けなければ元の位置。 */
	double[] step(double x, double z, double dx, double dz) {
		if (fits(x + dx, z + dz)) return new double[] {x + dx, z + dz};
		double len = Math.hypot(dx, dz);
		// 一度決めた側へ回り続ける（左右に迷って止まらないように）
		for (int turn = 0; turn < 2 && len > 0; turn++, side = -side) for (int deg = 15; deg <= 120; deg += 15) {
			double a = Math.toRadians(deg * side), ex = dx * Math.cos(a) - dz * Math.sin(a), ez = dx * Math.sin(a) + dz * Math.cos(a);
			if (fits(x + ex, z + ez)) return new double[] {x + ex, z + ez};
		}
		return new double[] {x, z};
	}

	/** その向きへまっすぐ何ブロック進めるか。 */
	double run(double x, double z, double yaw, double max) {
		double r = Math.toRadians(yaw), d = 0;
		while (d < max && fits(x - Math.sin(r) * (d + 0.5), z + Math.cos(r) * (d + 0.5))) d += 0.5;
		return d;
	}

	/** 目的地に一番近い、立てる所。中心から外へ線をたどる。 */
	double[] nearest(double x, double z) {
		if (fits(x, z)) return new double[] {x, z};
		double best = Double.MAX_VALUE;
		double[] out = {cx, cz};
		for (int i = 0; i < ok.length; i++) {
			if (!ok[i]) continue;
			int n = HALF * 2 + 1;
			double px = Math.floor(cx) - HALF + i % n + 0.5, pz = Math.floor(cz) - HALF + i / n + 0.5, d = Math.hypot(px - x, pz - z);
			if (d < best && fits(px, pz)) {
				best = d;
				out = new double[] {px, pz};
			}
		}
		return out;
	}
}
