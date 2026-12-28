package amaguri.karakuri.bossclient;

import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.boss.BossKind;
import amaguri.karakuri.boss.BossRules;
import amaguri.karakuri.boss.Zone;
import amaguri.karakuri.boss.ZonesPayload;
import amaguri.karakuri.fx.Shake;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** 攻撃の予兆と本体・弱点の印・煙・倒れた時の破片。クライアントスレッド専用。 */
final class BossFx {
	private static final class Mark {
		final int boss;
		final Zone zone;
		double t, old;

		Mark(int boss, Zone zone) {
			this.boss = boss;
			this.zone = zone;
		}
	}

	private static final class Piece {
		int kind, part;
		float[] m;
		/** 部品の中ほど（親方の足元から）。 */
		float[] mid;
		Vec3 at, old, vel;
		double floor;
		float ax, ay, spinX, spinY;
		int age;
	}

	private static final int PIECE_LIFE = 70;
	private static final List<Mark> MARKS = new ArrayList<>();
	private static final List<Piece> PIECES = new ArrayList<>();
	private static final Set<Integer> BURST = new HashSet<>();
	private static ClientLevel last;

	private BossFx() {}

	static void receive(ZonesPayload p) {
		if (p.clear()) MARKS.removeIf(m -> m.boss == p.boss());
		if (MARKS.size() > 600) return;
		for (Zone z : p.zones()) MARKS.add(new Mark(p.boss(), z));
	}

	/** もう破片になったか（本体は描かない）。 */
	static boolean burst(BossEntity e) {
		return BURST.contains(e.getId());
	}

	static void clear() {
		MARKS.clear();
		PIECES.clear();
		BURST.clear();
	}

	/** 画面にいる親方。いなければ null。 */
	static BossEntity find(Minecraft mc) {
		if (mc.level == null || mc.player == null) return null;
		BossEntity best = null;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof BossEntity b && (best == null || b.distanceToSqr(mc.player) < best.distanceToSqr(mc.player))) best = b;
		}
		return best;
	}

	static void tick(Minecraft mc) {
		if (mc.level != last) {
			last = mc.level;
			clear();
		}
		if (mc.level == null || mc.player == null || mc.isPaused()) return;
		MARKS.removeIf(m -> {
			m.old = m.t;
			m.t += mc.level.getEntity(m.boss) instanceof BossEntity b ? b.pace() : 1;
			if (m.old < m.zone.start() && m.t >= m.zone.start()) jolt(mc, m.zone);
			return m.t > m.zone.end() + 10;
		});
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof BossEntity b) live(mc, b);
		PIECES.removeIf(p -> {
			p.old = p.at;
			p.vel = p.vel.add(0, -0.05, 0).scale(0.98);
			p.at = p.at.add(p.vel);
			p.ax += p.spinX;
			p.ay += p.spinY;
			if (p.at.y + p.mid[1] < p.floor + 0.3 && p.vel.y < 0) {
				p.at = new Vec3(p.at.x, p.floor + 0.3 - p.mid[1], p.at.z);
				p.vel = new Vec3(p.vel.x * 0.55, -p.vel.y * 0.35, p.vel.z * 0.55);
				p.spinX *= 0.5f;
				p.spinY *= 0.5f;
			}
			return ++p.age > PIECE_LIFE;
		});
	}

	/** 大きな一撃は、近いほど画面が揺れる。 */
	private static void jolt(Minecraft mc, Zone z) {
		if (z.look() != Zone.Look.HAMMER && z.look() != Zone.Look.SHOCK && z.look() != Zone.Look.SOUND && z.look() != Zone.Look.TRAIN) return;
		double d = Math.sqrt(mc.player.distanceToSqr(z.x(), z.y(), z.z()));
		if (z.look() == Zone.Look.TRAIN) d = 14;
		float power = (float) (1.8 * Math.max(0, 1 - d / 34));
		if (power > 0.1f) Shake.add(power);
	}

	private static Vec3 world(BossEntity b, float[] m, double x, double y, double z) {
		float[] v = Rig.apply(m, (float) x, (float) y, (float) z);
		double r = Math.toRadians(-b.yBodyRot);
		return b.position().add(Math.cos(r) * v[0] + Math.sin(r) * v[2], v[1], -Math.sin(r) * v[0] + Math.cos(r) * v[2]);
	}

	private static void puff(ClientLevel level, net.minecraft.core.particles.ParticleOptions p, Vec3 at, double up) {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		level.addParticle(p, at.x + r.nextGaussian() * 0.12, at.y, at.z + r.nextGaussian() * 0.12, r.nextGaussian() * 0.01, up, r.nextGaussian() * 0.01);
	}

	private static void live(Minecraft mc, BossEntity b) {
		float[][] m = BossRenderer.matrices(b);
		if (b.isDeadOrDying()) {
			if (b.deathTime == 44) Shake.add(2.2f);
			if (b.deathTime >= BossRules.DYING - 3 && m != null && BURST.add(b.getId())) shatter(b, m);
			return;
		}
		int state = b.state();
		if (m == null || state == BossEntity.SLEEP) return;
		int age = (int) b.actionAge;
		if (state == BossEntity.WAKE && age == 70 || state == BossEntity.SHIFT && age == 32) Shake.add(2.4f);
		if (state == BossEntity.KNEEL && age == 13) Shake.add(1.6f);
		boolean hard = state == BossEntity.SHIFT || state == BossEntity.MOVE && b.move() != null && b.move().big;
		if (b.tickCount % (hard ? 1 : 4 - Math.min(2, b.phase())) != 0) return;
		switch (b.bossKind()) {
			case CLERK -> puff(mc.level, ParticleTypes.CLOUD, world(b, m[Rig.HAND_L], 0, 0.5, 0.75), 0.06);
			case SMITH -> {
				puff(mc.level, ParticleTypes.LARGE_SMOKE, world(b, m[Rig.BACK], 0.45, 4.5, -0.6), 0.1);
				if (hard || b.phase() > 0) puff(mc.level, ParticleTypes.FLAME, world(b, m[Rig.BACK], 0.45, 4.4, -0.6), 0.12);
			}
			case STATION -> {
				puff(mc.level, ParticleTypes.CLOUD, world(b, m[Rig.HEAD], 0, 2.7, -0.05), hard ? 0.25 : 0.1);
				if (hard) puff(mc.level, ParticleTypes.CLOUD, world(b, m[Rig.HIPS], b.tickCount % 2 == 0 ? 1.4 : -1.4, -0.2, 1.8), 0.02);
			}
		}
		// 壊れた弱点からは火花と煙
		for (int i = 0; i < 3; i++) if (b.weak(i) <= 0) {
			Vec3 at = b.weakAt(i);
			puff(mc.level, ParticleTypes.SMOKE, at, 0.05);
			if (b.tickCount % 3 == 0) puff(mc.level, ParticleTypes.ELECTRIC_SPARK, at, 0.1);
		}
	}

	private static void shatter(BossEntity b, float[][] m) {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		Rig rig = BossMeshes.of(b.bossKind().ordinal());
		double yaw = Math.toRadians(-b.yBodyRot), c = Math.cos(yaw), s = Math.sin(yaw);
		for (int p = 0; p < Rig.PARTS; p++) {
			List<Rig.Quad> quads = rig.quads.get(p);
			if (quads.isEmpty()) continue;
			// 親方の向きを掛けた行列にしておく
			float[] a = m[p], w = new float[12];
			for (int k = 0; k < 4; k++) {
				w[k] = (float) (c * a[k] + s * a[8 + k]);
				w[4 + k] = a[4 + k];
				w[8 + k] = (float) (-s * a[k] + c * a[8 + k]);
			}
			float x = 0, y = 0, z = 0;
			for (Rig.Quad q : quads) {
				x += q.v()[0];
				y += q.v()[1];
				z += q.v()[2];
			}
			Piece n = new Piece();
			n.kind = b.bossKind().ordinal();
			n.part = p;
			n.m = w;
			n.mid = Rig.apply(w, x / quads.size(), y / quads.size(), z / quads.size());
			n.at = n.old = b.position();
			n.floor = b.getY();
			n.vel = new Vec3(n.mid[0] * 0.09 + r.nextGaussian() * 0.06, 0.28 + r.nextDouble() * 0.3, n.mid[2] * 0.09 + r.nextGaussian() * 0.06);
			n.spinX = (float) r.nextGaussian() * 11;
			n.spinY = (float) r.nextGaussian() * 9;
			PIECES.add(n);
		}
		Shake.add(2.6f);
	}

	// ===== 描く =====

	static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<BossEntity> bosses = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof BossEntity b && b.isAlive() && b.state() != BossEntity.SLEEP && b.state() != BossEntity.WAKE) bosses.add(b);
		if (!MARKS.isEmpty() || !bosses.isEmpty()) {
			List<Mark> marks = List.copyOf(MARKS);
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
				ZoneArt art = new ZoneArt((a, b, c, d, ca, cb, cc, cd) -> quad(pose, vc, a, b, c, d, ca, cb, cc, cd), (rig, part, m) -> {}, cam.x, cam.y, cam.z);
				for (Mark m : marks) mark(mc, art, m, partial);
				for (BossEntity b : bosses) weak(art, b, partial);
			});
			if (!marks.isEmpty()) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), Solid.type(), (pose, vc) -> {
				ZoneArt art = new ZoneArt((a, b, c, d, ca, cb, cc, cd) -> {}, (rig, part, m) -> Solid.part(pose, vc, rig.quads.get(part), part, m, LightCoordsUtil.pack(13, 15), 0, null), cam.x, cam.y, cam.z);
				for (Mark m : marks) mark(mc, art, m, partial);
			});
		}
		if (PIECES.isEmpty()) return;
		List<Piece> pieces = List.copyOf(PIECES);
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), Solid.type(), (pose, vc) -> {
			for (Piece p : pieces) piece(mc, pose, vc, p, cam, partial);
		});
	}

	private static void mark(Minecraft mc, ZoneArt art, Mark m, float partial) {
		Vec3 at = mc.level.getEntity(m.boss) instanceof BossEntity b ? b.getPosition(partial) : new Vec3(m.zone.x(), m.zone.y(), m.zone.z());
		art.draw(m.zone, m.old + (m.t - m.old) * partial, at.x, at.y, at.z, 5);
	}

	/** 弱点の印。残っている所だけ、脈打つ光。 */
	private static void weak(ZoneArt art, BossEntity b, float partial) {
		Vec3 move = b.getPosition(partial).subtract(b.position());
		double beat = 0.5 + 0.5 * Math.sin((b.tickCount + partial) * 0.3);
		for (int i = 0; i < 3; i++) {
			if (b.weak(i) <= 0) continue;
			Vec3 at = b.weakAt(i).add(move);
			art.glint(at.x, at.y, at.z, b.bossKind().weak[i].r() * (1.0 + 0.25 * beat), BossKind.byIndex(b.bossKind().ordinal()).color, 0.16 + 0.16 * beat);
		}
	}

	private static void piece(Minecraft mc, PoseStack.Pose pose, VertexConsumer vc, Piece p, Vec3 cam, float partial) {
		Vec3 at = p.old.lerp(p.at, partial).subtract(cam);
		float scale = Math.min(1, (PIECE_LIFE - p.age - partial) / 14);
		if (scale <= 0) return;
		double x = Math.toRadians(p.ax + p.spinX * partial), y = Math.toRadians(p.ay + p.spinY * partial);
		double cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y);
		double[][] r = {{cy, sy * sx, sy * cx}, {0, cx, -sx}, {-sy, cy * sx, cy * cx}};
		float[] m = new float[12];
		for (int i = 0; i < 3; i++) {
			for (int k = 0; k < 3; k++) m[i * 4 + k] = (float) ((r[i][0] * p.m[k] + r[i][1] * p.m[4 + k] + r[i][2] * p.m[8 + k]) * scale);
			double dx = p.m[3] - p.mid[0], dy = p.m[7] - p.mid[1], dz = p.m[11] - p.mid[2];
			m[i * 4 + 3] = (float) ((r[i][0] * dx + r[i][1] * dy + r[i][2] * dz) * scale + p.mid[i] + (i == 0 ? at.x : i == 1 ? at.y : at.z));
		}
		BlockPos block = BlockPos.containing(p.at.x + p.mid[0], p.at.y + p.mid[1] + 0.5, p.at.z + p.mid[2]);
		int light = LightCoordsUtil.pack(Math.max(8, mc.level.getBrightness(LightLayer.BLOCK, block)), mc.level.getBrightness(LightLayer.SKY, block));
		Solid.part(pose, vc, BossMeshes.of(p.kind).quads.get(p.part), p.part, m, light, 0, (part, n, color) -> 0x2A2422);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer vc, double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
		vertex(pose, vc, a, ca);
		vertex(pose, vc, b, cb);
		vertex(pose, vc, c, cc);
		vertex(pose, vc, d, cd);
		vertex(pose, vc, d, cd);
		vertex(pose, vc, c, cc);
		vertex(pose, vc, b, cb);
		vertex(pose, vc, a, ca);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, double[] p, int color) {
		vc.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(color);
	}
}
