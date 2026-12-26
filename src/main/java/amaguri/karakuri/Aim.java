package amaguri.karakuri;

import amaguri.karakuri.net.AimPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 3人称の照準。目から照準の座標へ向かう方向を返す。視線から大きく外れた申告は使わない。 */
public final class Aim {
	private record Point(Vec3 at, long time) {}

	private static final Map<UUID, Point> POINTS = new HashMap<>();

	private Aim() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(AimPayload.TYPE, (a, c) -> {
			Vec3 v = new Vec3(a.x(), a.y(), a.z());
			if (Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z)) POINTS.put(c.player().getUUID(), new Point(v, c.player().level().getGameTime()));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			UUID id = h.getPlayer().getUUID();
			server.execute(() -> POINTS.remove(id));
		});
	}

	/** 撃つ・振る向き（長さ1）。 */
	public static Vec3 dir(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Point t = POINTS.get(p.getUUID());
		if (t == null || Math.abs(p.level().getGameTime() - t.time) > 10) return look;
		Vec3 d = t.at.subtract(p.getEyePosition());
		if (d.lengthSqr() < 0.25) return look;
		d = d.normalize();
		return d.dot(look) > 0.64 ? d : look;
	}
}
