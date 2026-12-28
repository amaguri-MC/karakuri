package amaguri.karakuri.fx;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.fx.ArtShapes.Frame;
import amaguri.karakuri.fx.ArtShapes.V;
import amaguri.karakuri.weapon.ArtPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** 続く帯・飛ぶ玉・糸・豆・火の画面側。知らせを覚えておき、毎コマ ArtShapes の形で描く。途切れた物は自分で消える。 */
public final class ArtFx {
	private static final Identifier WHITE = Karakuri.id("textures/entity/loot_white.png");
	private static final double SEEN = 72;
	/** 帯の知らせが途切れてから、止めたとみなすまで。 */
	private static final int STREAM_GAP = 230, STREAM_FADE = 170;
	private static final int WATER_SPEED = 34;

	private record Sample(long at, Vec3 end) {}

	private static final class Stream {
		Weapon weapon;
		/** 体から見た筒先と、その時の向き。 */
		Vec3 offset, end, shown;
		float yaw;
		double heat, heatShown, turn;
		int hit;
		long born, last, drawn;
		final Deque<Sample> past = new ArrayDeque<>();
	}

	private static final class Flyer {
		Weapon weapon;
		Vec3 old, pos, vel;
		boolean floor;
		long at, born;
		final Deque<Vec3> trail = new ArrayDeque<>();
	}

	private static final class Ball {
		static final int OUT = 0, BACK = 1, HOME = 2;
		int state, level, ticks;
		Vec3 from, vel;
		long at;
		/** 受けた・取り損ねた時の印。 */
		int result;
		long resultAt;
	}

	private static final class Tie {
		int a, b;
		long until, hum;
		/** 伝わる光の始まり。負なら b から a へ。 */
		final List<Long> beads = new ArrayList<>();
	}

	private record Bean(int guard, Vec3 at, Vec3 normal, long until) {}

	private record Pop(long at, Vec3 pos, int seed) {}

	private record Mark(long until, long length) {}

	private static final Map<Integer, Stream> STREAMS = new HashMap<>();
	private static final Map<Integer, Flyer> FLYERS = new HashMap<>();
	private static final Map<Integer, Ball> BALLS = new HashMap<>();
	private static final Map<Long, Tie> TIES = new HashMap<>();
	private static final Map<Integer, Bean> BEANS = new HashMap<>();
	private static final List<Pop> POPS = new ArrayList<>();
	private static final Map<Integer, Mark> BURNS = new HashMap<>(), WETS = new HashMap<>();
	private static int beans;

	private ArtFx() {}

	private static long now() {
		return System.currentTimeMillis();
	}

	static void clear() {
		STREAMS.clear();
		FLYERS.clear();
		BALLS.clear();
		TIES.clear();
		BEANS.clear();
		POPS.clear();
		BURNS.clear();
		WETS.clear();
		beans = 0;
	}

	// ===== ほかの画面から見る値 =====

	/** 一番星の玉が手から離れているか（手の模型は糸だけにする）。 */
	public static boolean ballAway(int player) {
		Ball b = BALLS.get(player);
		return b != null && b.state != Ball.HOME;
	}

	/** 貼ってある豆の数（本人の分）。 */
	public static int beans() {
		return beans;
	}

	/** 照準のそばの拍子の印。left は手に着くまでのtick（着いた後は負）、level は強まり、result は 1=受けた 2=取り損ねた。 */
	public record Beat(boolean back, float left, int level, int result, int resultAge) {}

	/** 本人の一番星。玉を投げたことがなければ null。 */
	public static Beat beat() {
		Minecraft mc = Minecraft.getInstance();
		Ball b = mc.player == null ? null : BALLS.get(mc.player.getId());
		if (b == null) return null;
		int age = (int) Math.min(100000, now() - b.resultAt);
		return new Beat(b.state == Ball.BACK, b.state == Ball.BACK ? b.ticks - (now() - b.at) / 50f : 0, b.level, b.result, age);
	}

	// ===== 受け取る =====

	static void accept(ArtPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || p.weapon() < 0 || p.weapon() >= Weapon.values().length) return;
		Weapon w = Weapon.values()[p.weapon()];
		long now = now();
		boolean own = p.id() == mc.player.getId();
		switch (p.kind()) {
			case ArtPayload.STREAM -> stream(mc, p, w, own, now);
			case ArtPayload.FLY -> {
				Flyer f = FLYERS.get(p.id());
				if (f == null) {
					f = new Flyer();
					f.weapon = w;
					f.pos = p.from();
					f.born = now;
					FLYERS.put(p.id(), f);
					if (w == Weapon.KENKA) Effects.flash(p.from(), 0.3f, 0xFFD070, 70);
				}
				f.old = shown(f, now);
				f.pos = p.from();
				f.vel = p.to();
				f.floor = p.a() == 1;
				f.at = now;
				f.trail.addLast(p.from());
				while (f.trail.size() > 9) f.trail.removeFirst();
			}
			case ArtPayload.FLY_END -> {
				Flyer f = FLYERS.remove(p.id());
				if (f == null) return;
				if (w == Weapon.ORIZURU) {
					// 紙がほどけて散る
					Effects.chips(p.from(), p.a() == 2 ? 12 : 7, 0xF6F0E2);
					Effects.chips(p.from(), 3, 0xD8402E);
					Effects.flash(p.from(), p.a() == 2 ? 0.4f : 0.2f, 0xFFF0D8, 110);
				} else {
					Effects.chips(p.from().add(0, 0.3, 0), 8, 0xB03A2A);
					Effects.chips(p.from().add(0, 0.3, 0), 5, 0xD8A840);
					Effects.sparks(p.from().add(0, 0.3, 0), p.a() == 2 ? 14 : 5, 0.26, 0xFFD070);
				}
			}
			case ArtPayload.BALL_OUT -> {
				Ball b = BALLS.computeIfAbsent(p.id(), k -> new Ball());
				b.state = Ball.OUT;
				b.from = p.from();
				b.vel = p.to();
				b.level = p.b();
				b.at = now;
				if (own) Shake.add(0.12f + 0.12f * p.b());
			}
			case ArtPayload.BALL_BACK -> {
				Ball b = BALLS.computeIfAbsent(p.id(), k -> new Ball());
				b.state = Ball.BACK;
				b.from = p.from();
				b.vel = Vec3.ZERO;
				b.ticks = Math.max(1, p.a());
				b.level = p.b();
				b.at = now;
				Effects.sparks(p.from(), 6 + 4 * p.b(), 0.24, 0xFFD060);
			}
			case ArtPayload.BALL_CATCH -> {
				Ball b = BALLS.computeIfAbsent(p.id(), k -> new Ball());
				b.level = p.b();
				if (p.a() == 0) b.state = Ball.HOME;
				if (p.a() == 1 || p.a() == 2) {
					b.result = p.a();
					b.resultAt = now;
				}
				if (p.a() == 3) BALLS.remove(p.id());
			}
			case ArtPayload.TIE -> tie(p, now);
			case ArtPayload.THRUM -> thrum(p, now);
			case ArtPayload.BEAN -> {
				Vec3 out = p.a() < 0 ? p.to().scale(-1) : new Vec3(p.from().x, 0.15, p.from().z).normalize();
				BEANS.put(p.id(), new Bean(p.a(), p.from(), out, now + p.b() * 50L));
			}
			case ArtPayload.POP -> {
				BEANS.remove(p.id());
				if (p.a() < 0) Effects.chips(p.from(), 2, 0xE8C06A);
				else if (POPS.size() < 64) POPS.add(new Pop(now + p.a() * 26L, p.from(), p.id()));
			}
			case ArtPayload.BEANS -> beans = Math.max(0, p.a());
			case ArtPayload.BURN -> mark(BURNS, p, now);
			case ArtPayload.WET -> mark(WETS, p, now);
			default -> {}
		}
	}

	private static void mark(Map<Integer, Mark> all, ArtPayload p, long now) {
		if (p.a() <= 0) all.remove(p.id());
		else all.put(p.id(), new Mark(now + p.a() * 50L, p.a() * 50L));
	}

	private static void stream(Minecraft mc, ArtPayload p, Weapon w, boolean own, long now) {
		Entity e = mc.level.getEntity(p.id());
		if (e == null) return;
		Stream s = STREAMS.get(p.id());
		if (s == null || s.weapon != w || now - s.last > STREAM_GAP) {
			s = new Stream();
			s.weapon = w;
			s.born = s.drawn = now;
			s.shown = p.to();
			STREAMS.put(p.id(), s);
		}
		s.offset = p.from().subtract(e.position());
		s.yaw = e.getViewYRot(1);
		s.end = p.to();
		s.hit = p.a();
		s.heat = p.b() / 100.0;
		s.last = now;
		s.past.addLast(new Sample(now, p.to()));
		while (s.past.size() > 16) s.past.removeFirst();
		if (s.hit == 1 && w == Weapon.HINOKO) Effects.sparks(p.to(), 2, 0.16, 0xFFA040);
		if (own) Shake.add(w == Weapon.SOMATO ? 0.05f + 0.12f * (float) s.heat : w == Weapon.HINOKO ? 0.16f : 0.12f);
	}

	private static long key(int a, int b) {
		return (long) Math.min(a, b) << 32 | Math.max(a, b) & 0xFFFFFFFFL;
	}

	private static void tie(ArtPayload p, long now) {
		if (p.b() <= 0) {
			TIES.remove(key(p.id(), p.a()));
			return;
		}
		if (p.a() >= 0) {
			// 相手ができたので、垂れていた端はなくなる
			TIES.remove(key(p.id(), -1));
			TIES.remove(key(p.a(), -1));
		}
		Tie t = TIES.computeIfAbsent(key(p.id(), p.a()), k -> new Tie());
		if (t.until == 0) t.hum = now;
		t.a = p.id();
		t.b = p.a();
		t.until = now + p.b() * 50L;
	}

	private static void thrum(ArtPayload p, long now) {
		Tie direct = TIES.get(key(p.id(), p.a()));
		if (direct != null) {
			bead(direct, p.id() == direct.a, now);
			return;
		}
		// 間に人形をはさむ時は、受けた側へつながる糸を光らせる
		for (Tie t : TIES.values()) if (t.a == p.a() || t.b == p.a()) bead(t, t.b == p.a(), now + 90);
	}

	private static void bead(Tie t, boolean forward, long at) {
		t.hum = at;
		if (t.beads.size() < 4) t.beads.add(forward ? at : -at);
	}

	static void tick() {
		long now = now();
		STREAMS.values().removeIf(s -> now - s.last > STREAM_GAP + 900);
		FLYERS.values().removeIf(f -> now - f.at > 600);
		BALLS.values().removeIf(b -> now - b.at > 6000 && b.state != Ball.HOME);
		TIES.values().removeIf(t -> now > t.until);
		BEANS.values().removeIf(b -> now > b.until);
		BURNS.values().removeIf(m -> now > m.until);
		WETS.values().removeIf(m -> now > m.until);
		POPS.removeIf(p -> {
			if (now - p.at >= 0 && now - p.at < 60) Effects.chips(p.pos, 2, 0xF4DC98);
			return now - p.at > 380;
		});
	}

	// ===== 描く =====

	/** 1コマ分の面をためて、描き方ごとに出す。 */
	private static final class Batch implements ArtShapes.Out {
		final List<V> glow = new ArrayList<>(), veil = new ArrayList<>(), solid = new ArrayList<>();
		final List<Integer> glowColor = new ArrayList<>(), veilColor = new ArrayList<>(), solidColor = new ArrayList<>(), light = new ArrayList<>();
		int lit = LightCoordsUtil.FULL_BRIGHT;

		private static void add(List<V> v, List<Integer> c, V p, V q, V r, V s, int cp, int cq, int cr, int cs) {
			v.add(p);
			v.add(q);
			v.add(r);
			v.add(s);
			c.add(cp);
			c.add(cq);
			c.add(cr);
			c.add(cs);
		}

		@Override
		public void glow(V a, V b, V c, V d, int ca, int cb, int cc, int cd) {
			add(glow, glowColor, a, b, c, d, ca, cb, cc, cd);
		}

		@Override
		public void veil(V a, V b, V c, V d, int ca, int cb, int cc, int cd) {
			add(veil, veilColor, a, b, c, d, ca, cb, cc, cd);
		}

		@Override
		public void solid(V a, V b, V c, V d, int color) {
			solid.add(a);
			solid.add(b);
			solid.add(c);
			solid.add(d);
			solidColor.add(color);
			light.add(lit);
		}
	}

	/** 色だけの面を、表裏どちらからも見えるように。 */
	private static void flat(PoseStack.Pose pose, VertexConsumer vc, List<V> v, List<Integer> c) {
		for (int i = 0; i + 3 < v.size(); i += 4) {
			for (int k = 0; k < 4; k++) put(pose, vc, v.get(i + k), c.get(i + k));
			for (int k = 3; k >= 0; k--) put(pose, vc, v.get(i + k), c.get(i + k));
		}
	}

	private static void put(PoseStack.Pose pose, VertexConsumer vc, V p, int color) {
		vc.addVertex(pose, (float) p.x(), (float) p.y(), (float) p.z()).setColor(color);
	}

	private static void lit(PoseStack.Pose pose, VertexConsumer vc, Batch b) {
		for (int i = 0; i < b.solidColor.size(); i++) {
			V p = b.solid.get(i * 4), q = b.solid.get(i * 4 + 1), r = b.solid.get(i * 4 + 2), s = b.solid.get(i * 4 + 3);
			V n = r.sub(p).cross(s.sub(q));
			if (n.len() < 1.0e-9) continue;
			n = n.unit();
			// カメラの方を向いた面として照らす
			if (n.dot(p) > 0) n = n.mul(-1);
			for (V v : new V[] {p, q, r, s}) {
				vc.addVertex(pose, (float) v.x(), (float) v.y(), (float) v.z()).setColor(b.solidColor.get(i)).setUv(0.5f, 0.5f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(b.light.get(i)).setNormal(pose, (float) n.x(), (float) n.y(), (float) n.z());
			}
		}
	}

	private static V rel(Vec3 at, Vec3 cam) {
		return new V(at.x - cam.x, at.y - cam.y, at.z - cam.z);
	}

	private static int light(Minecraft mc, Vec3 at) {
		BlockPos p = BlockPos.containing(at);
		return LightCoordsUtil.pack(Math.max(4, mc.level.getBrightness(LightLayer.BLOCK, p)), mc.level.getBrightness(LightLayer.SKY, p));
	}

	private static Vec3 shown(Flyer f, long now) {
		if (f.old == null) return f.pos;
		return f.old.lerp(f.pos, Math.min(1.3, (now - f.at) / 50.0));
	}

	static void render(LevelRenderContext context, Vec3 cam, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || STREAMS.isEmpty() && FLYERS.isEmpty() && BALLS.isEmpty() && TIES.isEmpty() && BEANS.isEmpty()
			&& POPS.isEmpty() && BURNS.isEmpty() && WETS.isEmpty()) return;
		Batch out = new Batch();
		long now = now();
		double t = now % 1000000 / 1000.0;
		STREAMS.forEach((id, s) -> stream(mc, out, id, s, cam, partial, now, t));
		FLYERS.forEach((id, f) -> flyer(mc, out, id, f, cam, now, t));
		BALLS.forEach((id, b) -> ball(mc, out, id, b, cam, partial, now, t));
		ties(mc, out, cam, partial, now, t);
		BEANS.forEach((id, b) -> bean(mc, out, id, b, cam, partial, now, t));
		for (Pop p : POPS) ArtShapes.burst(out, rel(p.pos, cam), (now - p.at) / 380.0, p.seed % 97);
		BURNS.forEach((id, m) -> body(mc, id, cam, partial, (e, feet) -> ArtShapes.burning(out, feet, e.getBbWidth(), e.getBbHeight(), t, left(m, now), id % 53)));
		WETS.forEach((id, m) -> body(mc, id, cam, partial, (e, feet) -> ArtShapes.dripping(out, feet, e.getBbWidth(), e.getBbHeight(), t, left(m, now), id % 53)));
		if (!out.solid.isEmpty()) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(WHITE), (pose, vc) -> lit(pose, vc, out));
		if (!out.veil.isEmpty()) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(), (pose, vc) -> flat(pose, vc, out.veil, out.veilColor));
		if (!out.glow.isEmpty()) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> flat(pose, vc, out.glow, out.glowColor));
	}

	/** 消える前の0.5秒で薄くなる。 */
	private static double left(Mark m, long now) {
		return Math.max(0, Math.min(1, (m.until - now) / 500.0));
	}

	private interface OnBody {
		void draw(LivingEntity e, V feet);
	}

	private static void body(Minecraft mc, int id, Vec3 cam, float partial, OnBody draw) {
		if (!(mc.level.getEntity(id) instanceof LivingEntity e) || !e.isAlive() || e.distanceToSqr(cam) > SEEN * SEEN) return;
		draw.draw(e, rel(e.getPosition(partial), cam));
	}

	private static void stream(Minecraft mc, Batch out, int id, Stream s, Vec3 cam, float partial, long now, double t) {
		Entity e = mc.level.getEntity(id);
		if (e == null) return;
		long since = now - s.last, frame = Math.min(100, now - s.drawn);
		s.drawn = now;
		boolean on = since <= STREAM_GAP;
		s.shown = s.shown.lerp(s.end, 1 - Math.exp(-frame / 38.0));
		s.heatShown += (s.heat - s.heatShown) * (1 - Math.exp(-frame / 120.0));
		s.turn += frame / 1000.0 * (1.6 + 7 * s.heatShown);
		// 知らせの間に向きを変えた分だけ、筒先も回す
		Vec3 start = e.getPosition(partial).add(s.offset.yRot((float) -Math.toRadians(e.getViewYRot(partial) - s.yaw)));
		V from = rel(start, cam), to = rel(s.shown, cam);
		double length = to.sub(from).len();
		if (length < 0.05 || length > 80) return;
		double fade = on ? Math.min(1, (now - s.born) / 90.0) : Math.max(0, 1 - (since - STREAM_GAP) / (double) STREAM_FADE);
		switch (s.weapon) {
			case RYUTO -> {
				double k1 = Math.min(1, (now - s.born) / 1000.0 * WATER_SPEED / length);
				double k0 = on ? 0 : (since - STREAM_GAP) / 1000.0 * WATER_SPEED / length;
				ArtShapes.water(out, k -> {
					// 先へ出た水ほど、少し前に狙っていた方へ飛んでいる
					V end = rel(past(s, now - (long) (k * (1 - k) * 4 * length * 9)), cam).mix(to, k);
					return from.mix(end, k).add(0, Math.sin(Math.PI * k) * 0.02 * length, 0);
				}, length, k0, k1, t, s.hit != 0);
			}
			case SOMATO -> {
				double r = 0.75;
				if (s.hit == 2) {
					for (LivingEntity g : mc.level.getEntitiesOfClass(amaguri.karakuri.guard.GuardEntity.class, new net.minecraft.world.phys.AABB(s.shown, s.shown).inflate(0.6))) {
						r = Math.min(1.6, Math.max(r, g.getBbWidth() * 0.5 + 0.42));
					}
				}
				ArtShapes.lantern(out, from, to, s.heatShown, s.turn, t, fade, s.hit == 2, r);
			}
			default -> ArtShapes.flame(out, from, to, t, fade);
		}
	}

	private static Vec3 past(Stream s, long at) {
		Sample last = null;
		for (Sample p : s.past) {
			if (p.at >= at) {
				if (last == null) return p.end;
				return last.end.lerp(p.end, (at - last.at) / (double) Math.max(1, p.at - last.at));
			}
			last = p;
		}
		return s.shown;
	}

	private static void flyer(Minecraft mc, Batch out, int id, Flyer f, Vec3 cam, long now, double t) {
		if (now - f.at > 250) return;
		Vec3 at = shown(f, now);
		if (at.distanceToSqr(cam) > SEEN * SEEN) return;
		out.lit = light(mc, at.add(0, 0.2, 0));
		V[] path = new V[f.trail.size() + 1];
		int i = 0;
		double lift = f.weapon == Weapon.KENKA ? 0.12 : 0;
		for (Vec3 v : f.trail) path[i++] = rel(v, cam).add(0, lift, 0);
		path[i] = rel(at, cam).add(0, lift, 0);
		// 最後の点は今の場所より先のことがあるので、なめらかに置き換える
		if (i >= 1) path[i - 1] = i >= 2 ? path[i - 2].mix(path[i], 0.5) : path[i];
		if (f.weapon == Weapon.KENKA) {
			ArtShapes.trail(out, path, 0.17, 0xFFB040, 0.65);
			ArtShapes.top(out, rel(at, cam), t * 34 + id, f.floor ? 0.1 + 0.07 * Math.sin(t * 7 + id) : 0.35, 1.15, t + id * 0.37);
		} else {
			ArtShapes.trail(out, path, 0.09, 0xFFE8C0, 0.75);
			V dir = new V(f.vel.x, f.vel.y, f.vel.z);
			// 曲がる方へ体を傾ける
			double bank = 0;
			if (f.trail.size() >= 3) {
				V a = path[Math.max(0, i - 3)], turn = path[i].sub(path[i - 1]).unit().cross(path[i - 1].sub(a).unit());
				bank = Math.max(-0.8, Math.min(0.8, turn.y() * 3));
			}
			ArtShapes.crane(out, Frame.facing(rel(at, cam), dir, bank, 0.62), 0.25 + 0.6 * Math.sin(t * 26 + id));
		}
	}

	private static Vec3 hand(Entity e, float partial) {
		double yaw = Math.toRadians(e.getViewYRot(partial));
		return e.getPosition(partial).add(-Math.sin(yaw) * 0.45 - Math.cos(yaw) * 0.38, 1.15, Math.cos(yaw) * 0.45 - Math.sin(yaw) * 0.38);
	}

	private static void ball(Minecraft mc, Batch out, int id, Ball b, Vec3 cam, float partial, long now, double t) {
		Entity e = mc.level.getEntity(id);
		if (e == null || b.state == Ball.HOME) return;
		Vec3 hand = hand(e, partial), at;
		double sag = 0;
		if (b.state == Ball.OUT) {
			at = b.from.add(b.vel.scale(Math.min((now - b.at) / 50.0, Weapon.ICHIBAN.range / Math.max(0.1, b.vel.length()))));
		} else {
			double k = Math.min(1, (now - b.at) / (b.ticks * 50.0));
			// 弧を描いて戻り、手の上へ落ちてくる
			at = b.from.lerp(hand.add(0, 0.25, 0), k).add(0, Math.sin(Math.PI * k) * (0.5 + 0.05 * b.from.distanceTo(hand)), 0);
			sag = 0.25 * Math.sin(Math.PI * k);
			if (k >= 1) return;
		}
		out.lit = light(mc, at);
		V p = rel(at, cam);
		if (b.level >= 1 && b.state == Ball.OUT) {
			Vec3 back = b.vel.normalize().scale(-0.5 - 0.5 * b.level);
			V[] tail = new V[6];
			for (int i = 0; i < 6; i++) tail[i] = rel(at.add(back.scale(1 - i / 5.0)), cam);
			ArtShapes.trail(out, tail, 0.1 + 0.05 * b.level, 0xFFC040, 0.9);
		}
		ArtShapes.thread(out, rel(hand, cam), p, sag, 0, t, 0.008, 0xFFF0E2C0, 0x90FFFFFF);
		ArtShapes.ball(out, p, 0.17, t * 14, b.level, t);
	}

	private static V middle(Entity e, Vec3 cam, float partial) {
		return rel(e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0), cam);
	}

	private static void ties(Minecraft mc, Batch out, Vec3 cam, float partial, long now, double t) {
		if (TIES.isEmpty()) return;
		Map<Integer, Double> bound = new HashMap<>();
		for (Tie tie : TIES.values()) {
			Entity a = mc.level.getEntity(tie.a), b = tie.b < 0 ? null : mc.level.getEntity(tie.b);
			if (a == null || !a.isAlive() || tie.b >= 0 && (b == null || !b.isAlive()) || a.distanceToSqr(cam) > SEEN * SEEN) continue;
			double left = Math.min(1, (tie.until - now) / 700.0);
			bound.merge(tie.a, left, Math::max);
			V p = middle(a, cam, partial);
			if (b == null) {
				// 片端はまだ宙に揺れている
				V end = p.add(Math.sin(t * 2.1) * 0.5 + 0.4, -0.35 + 0.1 * Math.sin(t * 3), Math.cos(t * 1.7) * 0.5);
				ArtShapes.thread(out, p, end, -0.12, 0.02, t, 0.014, ArtShapes.alpha(0xF4F0FF, 0.9 * left), ArtShapes.alpha(0xD8C0FF, 0.9 * left));
				continue;
			}
			bound.merge(tie.b, left, Math::max);
			double hum = tie.hum > now ? 0 : Math.max(0, 1 - (now - tie.hum) / 420.0), bead = -1;
			tie.beads.removeIf(s -> now - Math.abs(s) > 230);
			for (long s : tie.beads) {
				double k = (now - Math.abs(s)) / 230.0;
				if (k >= 0 && k <= 1) bead = s > 0 ? k : 1 - k;
			}
			V q = middle(b, cam, partial);
			boolean flip = !tie.beads.isEmpty() && tie.beads.get(0) < 0;
			ArtShapes.web(out, flip ? q : p, flip ? p : q, t, left, hum, bead < 0 ? -1 : flip ? 1 - bead : bead);
		}
		bound.forEach((id, left) -> body(mc, id, cam, partial, (e, feet) -> ArtShapes.bound(out, feet, e.getBbWidth(), e.getBbHeight(), t, left)));
	}

	private static void bean(Minecraft mc, Batch out, int id, Bean b, Vec3 cam, float partial, long now, double t) {
		Vec3 at = b.at, normal = b.normal;
		if (b.guard >= 0) {
			if (!(mc.level.getEntity(b.guard) instanceof LivingEntity e) || !e.isAlive()) return;
			float turn = (float) -Math.toRadians(e.yBodyRotO + wrap(e.yBodyRot - e.yBodyRotO) * partial);
			at = e.getPosition(partial).add(b.at.yRot(turn));
			normal = b.normal.yRot(turn);
		}
		if (at.distanceToSqr(cam) > 48 * 48) return;
		out.lit = light(mc, at.add(normal.scale(0.2)));
		ArtShapes.bean(out, rel(at, cam), new V(normal.x, normal.y, normal.z), id * 1.3, t + id * 0.05, b.until - now < 3000);
	}

	private static float wrap(float d) {
		d %= 360;
		return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
	}
}
