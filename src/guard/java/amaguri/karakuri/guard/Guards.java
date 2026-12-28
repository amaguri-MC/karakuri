package amaguri.karakuri.guard;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Karakuri;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;

/** からくり人形の公開API。 */
public final class Guards {
	private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Karakuri.id("guard"));

	public static final EntityType<GuardEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
		EntityType.Builder.<GuardEntity>of(GuardEntity::new, MobCategory.MONSTER)
			.sized(0.6f, 1.55f)
			.eyeHeight(1.3f)
			.clientTrackingRange(10)
			.noLootTable()
			.build(KEY));

	private static final ResourceKey<EntityType<?>> BOLT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Karakuri.id("guard_bolt"));

	/** 弓曳き人形の矢。 */
	public static final EntityType<GuardBolt> BOLT = Registry.register(BuiltInRegistries.ENTITY_TYPE, BOLT_KEY,
		EntityType.Builder.<GuardBolt>of(GuardBolt::new, MobCategory.MISC)
			.sized(0.25f, 0.25f)
			.clientTrackingRange(6)
			.updateInterval(10)
			.noSave()
			.noLootTable()
			.build(BOLT_KEY));

	private Guards() {}

	static void init() {}

	/** 人形を出す。patrol は巡回地点（空なら出現位置で見張る）。boss は親方。 */
	public static GuardEntity spawn(ServerLevel level, Vec3 pos, boolean boss, List<Vec3> patrol) {
		return spawn(level, pos, boss, patrol, 1);
	}

	/** 種類を選んで出す。 */
	public static GuardEntity spawn(ServerLevel level, Vec3 pos, GuardKind kind, List<Vec3> patrol) {
		return spawn(level, pos, kind, false, false, patrol, 1);
	}

	/** 班長。体力4倍・大きさ1.4・色違いの襷と旗。 */
	public static GuardEntity spawnLeader(ServerLevel level, Vec3 pos, List<Vec3> patrol) {
		return spawn(level, pos, GuardKind.SENTRY, false, true, patrol, 1);
	}

	/** players は参加人数（親方の体力に使う）。 */
	public static GuardEntity spawn(ServerLevel level, Vec3 pos, boolean boss, List<Vec3> patrol, int players) {
		return spawn(level, pos, GuardKind.SENTRY, boss, false, patrol, players);
	}

	private static GuardEntity spawn(ServerLevel level, Vec3 pos, GuardKind kind, boolean boss, boolean leader, List<Vec3> patrol, int players) {
		GuardEntity g = TYPE.create(level, EntitySpawnReason.EVENT);
		if (g == null) throw new IllegalStateException("からくり人形を作れません");
		float yaw = 0;
		for (Vec3 p : patrol) {
			Vec3 d = p.subtract(pos);
			if (d.horizontalDistance() > 1) {
				yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
				break;
			}
		}
		g.snapTo(pos.x, pos.y, pos.z, yaw, 0);
		g.setYHeadRot(yaw);
		g.setYBodyRot(yaw);
		g.setup(pos, kind, boss, leader, patrol, players);
		level.addFreshEntity(g);
		return g;
	}
}
