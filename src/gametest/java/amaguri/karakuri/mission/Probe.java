package amaguri.karakuri.mission;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 撮影テスト用の覗き窓。 */
public final class Probe {
	public record Room(String name, Vec3 at) {}

	private static Object field(Object o, Class<?> c, String n) {
		try {
			var f = c.getDeclaredField(n);
			f.setAccessible(true);
			return f.get(o);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(n, e);
		}
	}

	private static Vec3 at(int ox, Spot s) {
		return new Vec3(ox + s.x() + 0.5, MansionBuilder.BASE_Y + s.y(), s.z() + 0.5);
	}

	/** 部屋ごとに、扉のすぐ内側（部屋が見渡せる位置）と焦点。 */
	public static List<Room> rooms() {
		Object job = field(null, MissionInit.class, "job");
		MansionPlan plan = (MansionPlan) field(job, Job.class, "plan");
		int ox = (Integer) field(job, Job.class, "originX");
		List<Room> out = new ArrayList<>();
		for (var r : plan.rooms) out.add(new Room(r.kind.name(), at(ox, r.focus)));
		return out;
	}

	/** 換気扇の中心・前方。 */
	public static Vec3[] fan() {
		Object job = field(null, MissionInit.class, "job");
		MansionPlan plan = (MansionPlan) field(job, Job.class, "plan");
		int ox = (Integer) field(job, Job.class, "originX");
		var f = plan.ducts.get(0).a();
		return new Vec3[] {new Vec3(ox + f.x(), MansionBuilder.BASE_Y + f.y(), f.z()), at(ox, f.front())};
	}

	/** 換気扇を本来の経路（攻撃）で壊す。 */
	public static boolean breakFan(ServerPlayer p) {
		Object job = field(null, MissionInit.class, "job");
		MansionPlan plan = (MansionPlan) field(job, Job.class, "plan");
		int ox = (Integer) field(job, Job.class, "originX");
		Spot s = plan.ducts.get(0).a().cells().get(0);
		BlockPos pos = new BlockPos(ox + s.x(), MansionBuilder.BASE_Y + s.y(), s.z());
		Vents.hit(p.level(), pos, p, 25f);
		return p.level().getBlockState(pos).getCollisionShape(p.level(), pos).isEmpty();
	}
}
