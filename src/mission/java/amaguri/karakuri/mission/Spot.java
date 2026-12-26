package amaguri.karakuri.mission;

/** 屋敷の原点からのブロック座標。 */
public record Spot(int x, int y, int z) {
	Spot add(int dx, int dy, int dz) {
		return new Spot(x + dx, y + dy, z + dz);
	}

	double distance(Spot o) {
		return Math.sqrt((x - o.x) * (double) (x - o.x) + (y - o.y) * (double) (y - o.y) + (z - o.z) * (double) (z - o.z));
	}
}
