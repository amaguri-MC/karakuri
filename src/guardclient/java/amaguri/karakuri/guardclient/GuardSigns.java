package amaguri.karakuri.guardclient;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.guard.Act;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Tactics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** 攻撃の予告と太鼓の応援の光。狙いの線・突進の道・落ちて来る場所・目の光。 */
final class GuardSigns {
	private static final int AMBER = 0xFFB030, RED = 0xFF3420, ORANGE = 0xFF8A28, BRASS = 0xE8C870;
	private static final double RANGE = 64;

	private GuardSigns() {}

	static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<GuardEntity> shown = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof GuardEntity g && g.isAlive() && g.distanceToSqr(cam) < RANGE * RANGE
				&& (g.act() != Act.NONE || g.boosted() || g.kind() == GuardKind.DRUMMER && g.mood() == GuardEntity.SPOTTED)) shown.add(g);
		}
		if (shown.isEmpty()) return;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
			for (GuardEntity g : shown) draw(pose, vc, g, cam, partial);
		});
	}

	private static void draw(PoseStack.Pose pose, VertexConsumer vc, GuardEntity g, Vec3 cam, float partial) {
		Vec3 feet = g.getPosition(partial).subtract(cam);
		float age = g.actAge(partial), time = g.tickCount + partial;
		Act act = g.act();
		float t = Math.max(0, Math.min(1, age / Math.max(1, Tactics.ticks(g.kind(), act))));
		boolean locked = Tactics.ticks(g.kind(), act) - age <= Tactics.LOCK_TICKS;
		switch (act) {
			case AIM -> {
				double yaw = Math.toRadians(g.face());
				Vec3 from = feet.add(-Math.sin(yaw) * 0.6, 1.35, Math.cos(yaw) * 0.6);
				Vec3 to = g.aim().subtract(cam);
				Vec3 end = to.add(to.subtract(from).normalize().scale(1.5));
				int color = locked ? RED : AMBER;
				double a = locked ? 0.95 : 0.25 + 0.4 * t;
				beam(pose, vc, from, end, locked ? 0.05 : 0.012 + 0.03 * t, argb(color, a), argb(color, a * 0.6));
				if (locked) beam(pose, vc, from, end, 0.014, argb(0xFFF0D0, 1), argb(0xFFF0D0, 0.7));
				glint(pose, vc, from, 0.1 + 0.18 * t, color);
				glint(pose, vc, to, 0.08 + (locked ? 0.16 : 0.3 * (1 - t)), color);
			}
			case SPIN -> {
				// 突進の道。奥へ流れる山形で向きを見せる
				double yaw = Math.toRadians(g.face());
				Vec3 dir = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(dir.z, 0, -dir.x);
				double length = Tactics.ramLength(g.aim().subtract(g.position()).horizontalDistance());
				Vec3 floor = feet.add(0, 0.07, 0);
				int color = locked ? RED : AMBER;
				double a = locked ? 0.75 : 0.2 + 0.35 * t;
				Vec3 far = floor.add(dir.scale(length));
				quad(pose, vc, floor.add(side.scale(0.55)), far.add(side.scale(0.55)), far.subtract(side.scale(0.55)), floor.subtract(side.scale(0.55)),
					argb(color, a * 0.55), argb(color, 0), argb(color, 0), argb(color, a * 0.55));
				for (int i = 0; i < 5; i++) {
					double at = (i + (time * 0.14) % 1) / 5 * length;
					Vec3 tip = floor.add(dir.scale(at + 0.5)).add(0, 0.01, 0), back = floor.add(dir.scale(at)).add(0, 0.01, 0);
					int c = argb(color, a * (1 - at / length));
					for (int s = -1; s <= 1; s += 2) {
						Vec3 out = back.add(side.scale(0.5 * s));
						quad(pose, vc, tip, tip.subtract(dir.scale(0.22)), out.subtract(dir.scale(0.22)), out, c, c, c, c);
					}
				}
			}
			case CLIMB, CLING, READY -> {
				if (act == Act.READY) {
					Vec3 mark = g.aim().subtract(cam).add(0, 0.08, 0);
					double r = 0.6 + 1.2 * (1 - t);
					ring(pose, vc, mark, r, 0.09, argb(locked ? RED : AMBER, 0.85));
					ring(pose, vc, mark, 0.5, 0.05, argb(RED, 0.4 + 0.5 * t));
				}
				if (act == Act.CLIMB) {
					// 天井へ投げた鎖
					Vec3 from = g.getPosition(partial).add(0, 0.5, 0);
					Vec3 top = g.level().clip(new ClipContext(from, from.add(0, 10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, g)).getLocation();
					beam(pose, vc, from.subtract(cam), top.subtract(cam), 0.03, argb(BRASS, 0.9), argb(BRASS, 0.9));
				} else if (g.onCeiling()) {
					// 真下に落ちる影の代わりの細い光
					Vec3 from = g.getPosition(partial);
					Vec3 low = g.level().clip(new ClipContext(from, from.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, g)).getLocation();
					beam(pose, vc, from.subtract(cam), low.subtract(cam), 0.012, argb(RED, 0.5), argb(RED, 0.15));
				}
			}
			default -> {}
		}
		if (act == Act.STRIKE || act == Act.SPIN || act == Act.READY || act == Act.CLING) eye(pose, vc, g, feet, partial, act == Act.CLING ? 0.4f : t);
		if (g.kind() == GuardKind.DRUMMER && g.mood() == GuardEntity.SPOTTED) {
			// 1打ごとに広がる輪。届く範囲がそのまま応援の範囲
			for (int i = 0; i < 2; i++) {
				double k = ((time + i * 20) % 40) / 40;
				ring(pose, vc, feet.add(0, 0.09, 0), Tactics.DRUM_RADIUS * k, 0.1 + 0.12 * k, argb(ORANGE, 0.7 * (1 - k)));
			}
			ring(pose, vc, feet.add(0, 0.08, 0), Tactics.DRUM_RADIUS, 0.04, argb(ORANGE, 0.22));
		}
		if (g.boosted()) {
			double w = 0.45 + g.getBbWidth() / 2;
			ring(pose, vc, feet.add(0, 0.08, 0), w, 0.07, argb(ORANGE, 0.55 + 0.25 * Math.sin(time * 0.4)));
			for (int i = 0; i < 3; i++) {
				double a = time * 0.16 + Math.PI * 2 * i / 3, up = (time * 0.05 + i / 3.0) % 1;
				glint(pose, vc, feet.add(Math.cos(a) * w, 0.1 + up * g.getBbHeight(), Math.sin(a) * w), 0.07 * (1 - up) + 0.02, ORANGE);
			}
		}
	}

	/** 目の光。横に筋が走る。 */
	private static void eye(PoseStack.Pose pose, VertexConsumer vc, GuardEntity g, Vec3 feet, float partial, float t) {
		double[] at = switch (g.kind()) {
			case SWEEPER -> new double[] {0.84, 0.36};
			case SHIELD -> new double[] {1.09, 0.36};
			case ARCHER -> new double[] {1.53, 0.3};
			case RAMMER -> new double[] {1.22, 0.36};
			case CRAWLER -> new double[] {0.47, 0.72};
			default -> new double[] {1.53, 0.36};
		};
		double yaw = Math.toRadians(g.getViewYRot(partial)), h = g.onCeiling() ? g.getBbHeight() - at[0] : at[0];
		Vec3 p = feet.add(-Math.sin(yaw) * at[1], h, Math.cos(yaw) * at[1]);
		glint(pose, vc, p, 0.08 + 0.18 * t, RED);
		glint(pose, vc, p, 0.03 + 0.06 * t, 0xFFE0C0);
		Vec3 side = p.cross(new Vec3(0, 1, 0));
		if (side.lengthSqr() < 1.0e-6) return;
		side = side.normalize().scale(0.3 + 0.7 * t);
		Vec3 up = new Vec3(0, 0.02 + 0.02 * t, 0);
		quad(pose, vc, p.subtract(side), p.add(up), p.add(side), p.subtract(up), argb(RED, 0), argb(0xFFA080, 0.9), argb(RED, 0), argb(0xFFA080, 0.9));
	}

	static int argb(int rgb, double a) {
		return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb;
	}

	/** 床に寝た輪。 */
	private static void ring(PoseStack.Pose pose, VertexConsumer vc, Vec3 c, double r, double width, int color) {
		int n = 40;
		double inner = Math.max(0, r - width);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			quad(pose, vc, c.add(Math.cos(a) * r, 0, Math.sin(a) * r), c.add(Math.cos(b) * r, 0, Math.sin(b) * r),
				c.add(Math.cos(b) * inner, 0, Math.sin(b) * inner), c.add(Math.cos(a) * inner, 0, Math.sin(a) * inner),
				color, color, color & 0xFFFFFF, color & 0xFFFFFF);
		}
	}

	/** カメラを向いた帯。点はカメラ相対。 */
	static void beam(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, double width, int ca, int cb) {
		Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5));
		if (side.lengthSqr() < 1.0e-10) return;
		side = side.normalize().scale(width);
		quad(pose, vc, a.add(side), b.add(side), b.subtract(side), a.subtract(side), ca, cb, cb, ca);
	}

	/** 光る点。 */
	static void glint(PoseStack.Pose pose, VertexConsumer vc, Vec3 at, double size, int rgb) {
		Vec3 right = at.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-8 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(at).normalize().scale(size);
		right = right.scale(size);
		int rim = argb(rgb, 0.12), core = argb(rgb, 0.95);
		quad(pose, vc, at, at.add(right), at.add(up), at.subtract(right), core, rim, rim, rim);
		quad(pose, vc, at, at.subtract(right), at.subtract(up), at.add(right), core, rim, rim, rim);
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
}
