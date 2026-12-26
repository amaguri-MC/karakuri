package amaguri.karakuri.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 軌跡の帯・斬撃の弧・銃口の光・火花・破片。どれも上限があり、超えたら古い物から消す。 */
final class Effects {
	static final int MAX_STREAKS = 64;
	static final int MAX_ARCS = 16;
	static final int MAX_FLASHES = 24;
	static final int MAX_SPARKS = 300;
	static final int MAX_CHIPS = 100;
	private static final int ARC_SEGMENTS = 18;

	private record Streak(Vec3 from, Vec3 to, float width, int color, long born, int life) {}

	/** u,v は弧の面。angle0→angle1 へ掃く。owner に追従する。 */
	private record Arc(int owner, double height, Vec3 u, Vec3 v, double inner, double outer, double angle0, double angle1,
		int color, long born, int sweep, int life) {}

	private record Flash(Vec3 at, float size, int color, long born, int life) {}

	private static final class Spark {
		Vec3 pos, old, vel;
		final int color, life;
		final float size;
		int age;

		Spark(Vec3 pos, Vec3 vel, int color, int life, float size) {
			this.pos = pos;
			this.old = pos;
			this.vel = vel;
			this.color = color;
			this.life = life;
			this.size = size;
		}
	}

	private static final Deque<Streak> STREAKS = new ArrayDeque<>();
	private static final Deque<Arc> ARCS = new ArrayDeque<>();
	private static final Deque<Flash> FLASHES = new ArrayDeque<>();
	private static final Deque<Spark> SPARKS = new ArrayDeque<>();
	private static final Deque<Spark> CHIPS = new ArrayDeque<>();

	private Effects() {}

	static <T> void push(Deque<T> q, T item, int max) {
		while (q.size() >= max) q.removeFirst();
		q.addLast(item);
	}

	static void streak(Vec3 from, Vec3 to, float width, int color, int life) {
		push(STREAKS, new Streak(from, to, width, color, HitStop.now(), life), MAX_STREAKS);
	}

	static void arc(int owner, double height, Vec3 u, Vec3 v, double inner, double outer, double angle0, double angle1,
			int color, int sweep, int life) {
		push(ARCS, new Arc(owner, height, u, v, inner, outer, angle0, angle1, color, HitStop.now(), sweep, life), MAX_ARCS);
	}

	static void flash(Vec3 at, float size, int color, int life) {
		push(FLASHES, new Flash(at, size, color, HitStop.now(), life), MAX_FLASHES);
	}

	private static Vec3 scatter(double speed) {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		return new Vec3(r.nextDouble() - 0.5, r.nextDouble() - 0.3, r.nextDouble() - 0.5).normalize()
			.scale(speed * (0.5 + r.nextDouble()));
	}

	static void sparks(Vec3 at, int count, double speed, int color) {
		for (int i = 0; i < count; i++) push(SPARKS, new Spark(at, scatter(speed), color, 5 + i % 5, 0.022f), MAX_SPARKS);
	}

	static void chips(Vec3 at, int count, int color) {
		for (int i = 0; i < count; i++) {
			push(CHIPS, new Spark(at, scatter(0.18).add(0, 0.08, 0), color, 10 + i % 8, 0.04f + 0.01f * (i % 3)), MAX_CHIPS);
		}
	}

	private static void step(Deque<Spark> q, double gravity) {
		q.removeIf(s -> {
			s.old = s.pos;
			s.pos = s.pos.add(s.vel);
			s.vel = s.vel.scale(0.88).add(0, -gravity, 0);
			return ++s.age >= s.life;
		});
	}

	static void tick() {
		step(SPARKS, 0.03);
		step(CHIPS, 0.045);
		long now = HitStop.now();
		STREAKS.removeIf(s -> now - s.born >= s.life);
		ARCS.removeIf(a -> now - a.born >= a.life);
		FLASHES.removeIf(f -> now - f.born >= f.life);
	}

	static void clear() {
		STREAKS.clear();
		ARCS.clear();
		FLASHES.clear();
		SPARKS.clear();
		CHIPS.clear();
	}

	static boolean hasGlow() {
		return !STREAKS.isEmpty() || !ARCS.isEmpty() || !FLASHES.isEmpty() || !SPARKS.isEmpty();
	}

	static boolean hasSolid() {
		return !CHIPS.isEmpty();
	}

	// ===== 描画（座標はカメラからの相対） =====

	private static int alpha(int color, double a) {
		return (color & 0xFFFFFF) | (int) (255 * Math.max(0, Math.min(1, a))) << 24;
	}

	/** 表裏どちらからも見える四角。 */
	static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
		vertex(pose, vc, a, ca);
		vertex(pose, vc, b, cb);
		vertex(pose, vc, c, cc);
		vertex(pose, vc, d, cd);
		vertex(pose, vc, d, cd);
		vertex(pose, vc, c, cc);
		vertex(pose, vc, b, cb);
		vertex(pose, vc, a, ca);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 p, int color) {
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color);
	}

	/** カメラを向いた帯。a,b はカメラ相対。 */
	private static void ribbon(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, float width, int ca, int cb) {
		Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5));
		if (side.lengthSqr() < 1.0e-10) return;
		side = side.normalize().scale(width);
		quad(pose, vc, a.add(side), b.add(side), b.subtract(side), a.subtract(side), ca, cb, cb, ca);
	}

	/** 光る点。カメラを向いたひし形。 */
	static void diamond(PoseStack.Pose pose, VertexConsumer vc, Vec3 at, double size, int color) {
		Vec3 right = at.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-8 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(at).normalize();
		quad(pose, vc, at.add(right.scale(size)), at.add(up.scale(size)), at.subtract(right.scale(size)),
			at.subtract(up.scale(size)), color, color, color, color);
	}

	static void drawGlow(PoseStack.Pose pose, VertexConsumer vc, Vec3 cam, float partial) {
		long now = HitStop.now();
		for (Streak s : STREAKS) {
			double age = (now - s.born) / (double) s.life;
			// 先端が素早く伸び、尾が追いかける
			double head = Math.min(1, age * 3 + 0.25), tail = Math.max(0, age * 1.8 - 0.5);
			if (tail >= head) continue;
			Vec3 a = s.from.lerp(s.to, tail).subtract(cam), b = s.from.lerp(s.to, head).subtract(cam);
			ribbon(pose, vc, a, b, s.width * 2.5f, alpha(s.color, 0), alpha(s.color, 0.3 * (1 - age)));
			ribbon(pose, vc, a, b, s.width, alpha(s.color, 0.1), alpha(0xFFFFFF, 1 - age * 0.6));
		}
		Minecraft mc = Minecraft.getInstance();
		for (Arc r : ARCS) {
			Entity owner = mc.level == null ? null : mc.level.getEntity(r.owner);
			if (owner == null) continue;
			Vec3 center = owner.getPosition(partial).add(0, r.height, 0).subtract(cam);
			long age = now - r.born;
			double lead = Math.min(1, age / (double) r.sweep);
			double trail = Math.max(0, (age - r.sweep * 0.6) / Math.max(1.0, r.life - r.sweep * 0.6));
			Vec3 pi = null, po = null;
			int ci = 0, co = 0;
			for (int i = 0; i <= ARC_SEGMENTS; i++) {
				double k = i / (double) ARC_SEGMENTS;
				double f = trail + (lead - trail) * k;
				double ang = r.angle0 + (r.angle1 - r.angle0) * f;
				Vec3 dir = r.u.scale(Math.cos(ang)).add(r.v.scale(Math.sin(ang)));
				// 尾へ行くほど細く薄く
				Vec3 vi = center.add(dir.scale(r.outer - (r.outer - r.inner) * (0.2 + 0.8 * k)));
				Vec3 vo = center.add(dir.scale(r.outer));
				int ni = alpha(r.color, 0.05 * k), no = alpha(r.color, 0.85 * k * (1 - trail * 0.6));
				if (pi != null) quad(pose, vc, pi, po, vo, vi, ci, co, no, ni);
				pi = vi;
				po = vo;
				ci = ni;
				co = no;
			}
		}
		for (Flash f : FLASHES) {
			double left = 1 - (now - f.born) / (double) f.life;
			if (left <= 0) continue;
			Vec3 at = f.at.subtract(cam);
			diamond(pose, vc, at, f.size * (0.6 + 0.4 * left), alpha(f.color, 0.7 * left));
			diamond(pose, vc, at, f.size * 0.45 * left, alpha(0xFFFFFF, left));
		}
		float t = HitStop.frozen() ? 1 : partial;
		for (Spark s : SPARKS) {
			Vec3 at = s.old.lerp(s.pos, t).subtract(cam);
			double fade = 1 - (s.age + t) / s.life;
			ribbon(pose, vc, at.subtract(s.vel.scale(0.9)), at, s.size, alpha(s.color, 0), alpha(s.color, fade + 0.2));
		}
	}

	static void drawSolid(PoseStack.Pose pose, VertexConsumer vc, Vec3 cam, float partial) {
		for (Spark s : CHIPS) {
			Vec3 at = s.old.lerp(s.pos, partial).subtract(cam);
			diamond(pose, vc, at, s.size, 0xFF000000 | s.color);
		}
	}
}
