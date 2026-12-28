package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.fx.Shake;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.CandyFloor;
import amaguri.karakuri.outfit.CraftMath;
import amaguri.karakuri.outfit.CraftPayload;
import amaguri.karakuri.outfit.SkillMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** 飴細工師・凧師・獅子舞の道具の見た目を受けて動かす。絵は CraftArt。クライアントスレッド専用。 */
public final class CraftFx {
	private static final Identifier WHITE = Karakuri.id("textures/entity/loot_white.png");
	private static final int MAX = 160;
	private static final int TRAIL = 14;

	private static final class Live {
		final CraftArt.Prop prop = new CraftArt.Prop();
		int age;
		List<Entity> near = List.of();
		final List<double[]> trail = new ArrayList<>();
		/** 最後に見えていた相手と使った人。消えた後もしばらくそこに描く。 */
		CraftArt.Body owner, target;
		boolean stopped;
		/** 動いている物の、前の知らせと次の知らせの位置。 */
		double[] from, to;
		int since;
	}

	private static final List<Live> ALL = new ArrayList<>();
	private static ClientLevel last;

	private CraftFx() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(CraftPayload.TYPE, (p, c) -> receive(p));
		ClientTickEvents.END_CLIENT_TICK.register(CraftFx::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(ALL::clear));
		LevelRenderEvents.COLLECT_SUBMITS.register(CraftFx::render);
	}

	/** 凧に乗っている残り tick。乗っていなければ 0。 */
	static int riding(Entity e) {
		for (Live l : ALL) if (l.prop.kind == CraftPayload.RIDE && l.prop.ownerId == e.getId() && !l.stopped) return Math.max(0, l.prop.ticks - l.age);
		return 0;
	}

	/** 凧に乗ってからの tick。 */
	static int rode(Entity e) {
		for (Live l : ALL) if (l.prop.kind == CraftPayload.RIDE && l.prop.ownerId == e.getId() && !l.stopped) return l.age;
		return 0;
	}

	private static void receive(CraftPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (mc.level != last) {
			last = mc.level;
			ALL.clear();
		}
		if (p.kind() == CraftPayload.STOP) {
			for (Live l : List.copyOf(ALL)) if (l.prop.id == p.id()) stop(l);
			return;
		}
		if (p.kind() == CraftPayload.MOVE || p.kind() == CraftPayload.KNOCK) {
			if (p.points().isEmpty()) return;
			Vec3 v = p.points().get(0);
			for (Live l : ALL) {
				if (l.prop.id != p.id()) continue;
				if (p.kind() == CraftPayload.KNOCK) {
					List<double[]> hits = new ArrayList<>(l.prop.bites);
					hits.add(new double[] {0, v.x, v.y, v.z, -1});
					l.prop.bites = hits;
					continue;
				}
				l.from = l.prop.points[0].clone();
				l.to = new double[] {v.x, v.y, v.z};
				l.since = 0;
				l.trail.add(0, l.from);
				while (l.trail.size() > TRAIL) l.trail.remove(l.trail.size() - 1);
				l.prop.trail = List.copyOf(l.trail);
			}
			return;
		}
		if (p.kind() == CraftPayload.TWIN_BITE) {
			for (Live l : ALL) if (l.prop.kind == CraftPayload.TWIN && l.prop.ownerId == p.owner()) {
				List<double[]> bites = new ArrayList<>(l.prop.bites);
				Entity e = mc.level.getEntity(p.target());
				if (e != null) bites.add(new double[] {0, e.getX(), e.getY(), e.getZ(), p.target()});
				l.prop.bites = bites;
			}
			return;
		}
		Live l = add(p.kind(), p.ticks(), p.size(), p.points().stream().map(v -> new double[] {v.x, v.y, v.z}).toArray(double[][]::new));
		l.prop.id = p.id();
		l.prop.ownerId = p.owner();
		l.prop.targetId = p.target();
		// 点の足りない知らせは描かない
		if (l.prop.points.length < need(p.kind())) {
			ALL.remove(l);
			return;
		}
		if (p.kind() == CraftPayload.POOL || p.kind() == CraftPayload.SPIKES) {
			double[] c = l.prop.points[0];
			// 丸い縁まで描けるように、少し広めに調べる
			l.prop.cells = CandyFloor.spread(mc.level, new Vec3(c[0], c[1], c[2]), p.size() + 0.8);
		}
		if (p.kind() == CraftPayload.BURST) jolt(mc, l.prop.points[0], p.size() > 3 ? 1.1f : 0.45f, 12);
		if (p.kind() == CraftPayload.BLOOM) jolt(mc, l.prop.points[1], 2.6f, 34);
		if (p.kind() == CraftPayload.SHATTER && p.size() > 6) jolt(mc, l.prop.points[0], 2.2f, 20);
		if (p.kind() == CraftPayload.ROAR) jolt(mc, l.prop.points[0], 1.6f, 16);
		if (p.kind() == CraftPayload.COUNTER && mc.player != null && p.owner() == mc.player.getId()) Shake.add(1.1f);
	}

	private static int need(int kind) {
		return switch (kind) {
			case CraftPayload.BIRD, CraftPayload.EYE, CraftPayload.DIVE, CraftPayload.COUNTER,
				CraftPayload.CRACKER, CraftPayload.FUSE, CraftPayload.BLOOM, CraftPayload.SCREEN, CraftPayload.RUIN, CraftPayload.DRUM, CraftPayload.PILLAR -> 2;
			case CraftPayload.POOL, CraftPayload.BRIDGE, CraftPayload.POT, CraftPayload.STORM, CraftPayload.BITE, CraftPayload.ROAR, CraftPayload.SHATTER,
				CraftPayload.BURST, CraftPayload.MOUSE, CraftPayload.MORTAR, CraftPayload.SPIKES, CraftPayload.EMBER -> 1;
			default -> 0;
		};
	}

	private static Live add(int kind, int ticks, double size, double[]... points) {
		while (ALL.size() >= MAX) ALL.remove(0);
		Live l = new Live();
		l.prop.kind = kind;
		l.prop.ticks = Math.max(1, ticks);
		l.prop.size = size;
		l.prop.points = points;
		ALL.add(l);
		return l;
	}

	private static void jolt(Minecraft mc, double[] at, float power, double reach) {
		if (mc.player == null) return;
		double d = Math.sqrt(mc.player.distanceToSqr(at[0], at[1], at[2]));
		if (d < reach) Shake.add((float) (power * (1 - d / reach)));
	}

	/** 終わりの知らせ。飴は砕け、ほかは短く薄れて消える。 */
	private static void stop(Live l) {
		if (l.stopped) return;
		l.stopped = true;
		CraftArt.Prop p = l.prop;
		switch (p.kind) {
			case CraftPayload.COAT -> {
				if (l.target != null) add(CraftPayload.SHATTER, 14, 0.9, new double[] {l.target.x(), l.target.y() + l.target.tall() * 0.55, l.target.z()});
				ALL.remove(l);
			}
			case CraftPayload.BRIDGE -> {
				for (int i = 0; i < p.points.length; i += 3) {
					if (l.age * 2.4 > i / 2.0) add(CraftPayload.SHATTER, 14, 0.6, new double[] {p.points[i][0] + 0.5, p.points[i][1], p.points[i][2] + 0.5});
				}
				ALL.remove(l);
			}
			case CraftPayload.FIGHT, CraftPayload.BITE, CraftPayload.BIRD, CraftPayload.CRACKER, CraftPayload.MOUSE, CraftPayload.FUSE -> ALL.remove(l);
			case CraftPayload.SCREEN -> {
				// 破られた時は、倒れる絵に任せる
				boolean broken = false;
				for (Live o : ALL) broken |= o.prop.kind == CraftPayload.RUIN && java.util.Arrays.equals(o.prop.points[0], p.points[0]);
				if (broken) ALL.remove(l);
				else p.ticks = Math.min(p.ticks, l.age + 7);
			}
			case CraftPayload.PILLAR -> p.ticks = Math.min(p.ticks, l.age + 12);
			// 薄れ方は残り時間で決まるので、残りだけを縮める
			default -> p.ticks = Math.min(p.ticks, l.age + 6);
		}
	}

	private static int after(int kind) {
		return kind == CraftPayload.DIVE ? 14 : kind == CraftPayload.WHIRL ? 8 : 0;
	}

	private static void tick(Minecraft mc) {
		if (mc.level != last) {
			last = mc.level;
			ALL.clear();
		}
		if (mc.level == null || mc.isPaused()) return;
		for (Live l : List.copyOf(ALL)) {
			CraftArt.Prop p = l.prop;
			l.age++;
			l.since++;
			if (l.age > p.ticks + after(p.kind)) {
				// 終わりの知らせが遅れても残さない
				if ((p.kind == CraftPayload.COAT || p.kind == CraftPayload.BRIDGE) && l.age < p.ticks + 10) continue;
				ALL.remove(l);
				continue;
			}
			if ((p.kind == CraftPayload.POOL || p.kind == CraftPayload.SPIKES) && l.age % 2 == 0) l.near = near(mc, p.points[0], p.size + 1, false);
			if (p.kind == CraftPayload.EYE && l.age % 5 == 0) l.near = near(mc, p.points[0], p.size, true);
			if (p.kind == CraftPayload.FIGHT && l.target != null) {
				l.trail.add(0, new double[] {l.target.x(), l.target.y(), l.target.z()});
				while (l.trail.size() > TRAIL) l.trail.remove(l.trail.size() - 1);
				p.trail = List.copyOf(l.trail);
			}
			if (!p.bites.isEmpty()) {
				List<double[]> next = new ArrayList<>();
				for (double[] b : p.bites) {
					if (b[0] >= 14) continue;
					Entity e = mc.level.getEntity((int) b[4]);
					next.add(e != null && b[0] < 7 ? new double[] {b[0] + 1, e.getX(), e.getY(), e.getZ(), b[4]} : new double[] {b[0] + 1, b[1], b[2], b[3], b[4]});
				}
				p.bites = next;
			}
			if (p.kind == CraftPayload.DRUM && l.age > 9 && l.age % SkillMath.DRUM_GAP == 10) jolt(mc, p.points[0], 0.7f, p.size + 3);
			if (p.kind == CraftPayload.PILLAR && l.age == (int) p.points[1][0]) jolt(mc, p.points[0], 2.4f, 20);
			if (p.kind == CraftPayload.DIVE && l.age == p.ticks) jolt(mc, p.points[1], 1.1f, 12);
			if (p.kind == CraftPayload.BITE && l.age == CraftMath.BITE_AT && mc.player != null && p.ownerId == mc.player.getId()) Shake.add(0.8f);
			if (p.kind == CraftPayload.WHIRL && l.age == p.ticks && l.owner != null) jolt(mc, new double[] {l.owner.x(), l.owner.y(), l.owner.z()}, 1.8f, 14);
		}
	}

	private static List<Entity> near(Minecraft mc, double[] at, double radius, boolean marked) {
		List<Entity> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (out.size() >= 16) break;
			if (e instanceof GuardEntity g && g.isAlive() && g.distanceToSqr(at[0], at[1], at[2]) < (radius + 1) * (radius + 1) && (!marked || g.isCurrentlyGlowing())) out.add(g);
		}
		return out;
	}

	private static CraftArt.Body body(Entity e, float partial) {
		Vec3 at = e.getPosition(partial);
		return new CraftArt.Body(at.x, at.y, at.z, e.getViewYRot(partial), e.getViewXRot(partial), e.getBbWidth(), e.getBbHeight());
	}

	// ===== 描く =====

	private record Face(int color, int light, double[] v) {}

	private record Glow(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {}

	private static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ALL.isEmpty()) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.isPaused() ? 1 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<Face> solid = new ArrayList<>(), glass = new ArrayList<>();
		List<Glow> glow = new ArrayList<>();
		int[] light = {0};
		CraftArt art = new CraftArt(new CraftArt.Pen() {
			@Override
			public void solid(int color, double[] v) {
				solid.add(new Face(color | 0xFF000000, light[0], v));
			}

			@Override
			public void glass(int color, double[] v) {
				if (color >>> 24 > 3) glass.add(new Face(color, light[0], v));
			}

			@Override
			public void glow(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
				glow.add(new Glow(a, b, c, d, ca, cb, cc, cd));
			}
		});
		for (Live l : ALL) {
			CraftArt.Prop p = l.prop;
			Entity owner = p.ownerId < 0 ? null : mc.level.getEntity(p.ownerId), target = p.targetId < 0 ? null : mc.level.getEntity(p.targetId);
			if (owner != null) l.owner = body(owner, partial);
			if (target != null) l.target = body(target, partial);
			p.owner = l.owner;
			p.target = l.target;
			if (l.to != null) {
				// 知らせは2tickごと
				double k = Math.min(1, (l.since + partial) / 2);
				for (int i = 0; i < 3; i++) p.points[0][i] = l.from[i] + (l.to[i] - l.from[i]) * k;
			}
			p.t = l.age + partial;
			List<CraftArt.Body> near = new ArrayList<>();
			for (Entity e : l.near) if (!e.isRemoved()) near.add(body(e, partial));
			p.near = near;
			CraftArt.Body on = target != null ? l.target : l.owner;
			double[] at = p.points.length > 0 && p.kind != CraftPayload.BITE ? p.points[0] : on == null ? null : new double[] {on.x(), on.y(), on.z()};
			if (at == null || cam.distanceToSqr(at[0], at[1], at[2]) > 96 * 96) continue;
			light[0] = light(mc.level, at);
			art.draw(p);
		}
		SubmitNodeCollector out = context.submitNodeCollector();
		if (!solid.isEmpty()) out.submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(WHITE), (pose, vc) -> {
			for (Face f : solid) face(pose, vc, f, cam);
		});
		if (!glass.isEmpty()) out.submitCustomGeometry(context.poseStack(), RenderTypes.entityTranslucent(WHITE), (pose, vc) -> {
			for (Face f : glass) face(pose, vc, f, cam);
		});
		if (!glow.isEmpty()) out.submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
			for (Glow g : glow) {
				double[][] p = {g.a, g.b, g.c, g.d, g.d, g.c, g.b, g.a};
				int[] c = {g.ca, g.cb, g.cc, g.cd, g.cd, g.cc, g.cb, g.ca};
				for (int i = 0; i < 8; i++) vc.addVertex(pose, (float) (p[i][0] - cam.x), (float) (p[i][1] - cam.y), (float) (p[i][2] - cam.z)).setColor(c[i]);
			}
		});
	}

	/** 暗い広間でも形が読めるように、少し明るめに描く。 */
	private static int light(ClientLevel level, double[] at) {
		BlockPos pos = BlockPos.containing(at[0], at[1] + 0.6, at[2]);
		return LightCoordsUtil.pack(Math.max(11, level.getBrightness(LightLayer.BLOCK, pos)), level.getBrightness(LightLayer.SKY, pos));
	}

	private static void face(PoseStack.Pose pose, VertexConsumer vc, Face f, Vec3 cam) {
		float[] v = new float[12];
		for (int i = 0; i < 12; i += 3) {
			v[i] = (float) (f.v[i] - cam.x);
			v[i + 1] = (float) (f.v[i + 1] - cam.y);
			v[i + 2] = (float) (f.v[i + 2] - cam.z);
		}
		float ax = v[6] - v[0], ay = v[7] - v[1], az = v[8] - v[2], bx = v[9] - v[3], by = v[10] - v[4], bz = v[11] - v[5];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len < 1.0e-9f) return;
		// 紙や布は裏からも見るので、陰はいつも見ている側で付ける
		if (nx * v[0] + ny * v[1] + nz * v[2] > 0) len = -len;
		for (int i = 0; i < 12; i += 3) {
			vc.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(f.color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(f.light).setNormal(pose, nx / len, ny / len, nz / len);
		}
	}
}
