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

	/** 見つかった時と同じ処理を起こす。 */
	public static void spotted(ServerPlayer p) {
		((Job) field(null, MissionInit.class, "job")).spotted(p);
	}

	/** {鳴っているか, 走者がいるか, 場の人形の数} */
	public static int[] bell() {
		Object job = field(null, MissionInit.class, "job");
		if (job == null) return new int[] {-1, 0, 0};
		return new int[] {(Boolean) field(job, Job.class, "ringing") ? 1 : 0, field(job, Job.class, "runner") != null ? 1 : 0,
			((List<?>) field(job, Job.class, "guards")).size()};
	}

	/** 人形を1体、プレイヤーの足元へ連れてくる。 */
	public static void bring(ServerPlayer p) {
		Object job = field(null, MissionInit.class, "job");
		for (Object g : (List<?>) field(job, Job.class, "guards")) if (g instanceof amaguri.karakuri.guard.GuardEntity e && e.isAlive()) {
			e.relocate(p.position());
			return;
		}
	}

	/** 走者の {プレイヤーまでの距離, 見えているか, 行き先までの距離}。いなければ null。 */
	public static double[] runner(ServerPlayer p) {
		Object job = field(null, MissionInit.class, "job");
		if (job == null || !(field(job, Job.class, "runner") instanceof amaguri.karakuri.guard.GuardEntity e)) return null;
		return new double[] {e.distanceTo(p), e.hasLineOfSight(p) ? 1 : 0, e.position().distanceTo((Vec3) field(job, Job.class, "runnerTo"))};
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

	/** 鍵を2つとも取ったことにして、親方の間の扉を開ける。 */
	public static void openBoss() {
		Object job = field(null, MissionInit.class, "job");
		boolean[] taken = (boolean[]) field(job, Job.class, "taken");
		taken[0] = taken[1] = true;
		try {
			var f = Job.class.getDeclaredField("goals");
			f.setAccessible(true);
			f.setInt(job, 2);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** 親方の間の中央の床。 */
	public static Vec3 bossCenter() {
		Object job = field(null, MissionInit.class, "job");
		MansionPlan plan = (MansionPlan) field(job, Job.class, "plan");
		return at((Integer) field(job, Job.class, "originX"), plan.boss.focus);
	}

	/** 扉の少し外（inside が false）か、入ってすぐ（true）。 */
	public static Vec3 bossGate(boolean inside) {
		Object job = field(null, MissionInit.class, "job");
		try {
			var m = Job.class.getDeclaredMethod("insideBoss", double.class, double.class);
			m.setAccessible(true);
			return (Vec3) m.invoke(job, inside ? 5.0 : 1.5, 0.0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
