package amaguri.karakuri.guardclient;

import amaguri.karakuri.guard.GuardBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** 弓曳き人形の矢。竹の軸・真鍮の矢じり・白い羽根と、赤い尾。 */
public class BoltRenderer extends EntityRenderer<GuardBolt, BoltRenderer.State> {
	public static class State extends EntityRenderState {
		Vec3 dir = new Vec3(0, 0, 1);
	}

	public BoltRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(GuardBolt entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		Vec3 v = entity.getDeltaMovement();
		if (v.lengthSqr() > 1.0e-6) state.dir = v.normalize();
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		super.submit(state, pose, out, camera);
		Vec3 dir = state.dir;
		Vec3 side = dir.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 a = side, b = side.cross(dir).normalize();
		out.submitCustomGeometry(pose, RenderTypes.debugQuads(), (p, vc) -> {
			rod(p, vc, dir, a, b, -0.45, 0.4, 0.022, 0xFFA8B060);
			rod(p, vc, dir, a, b, 0.36, 0.55, 0.045, 0xFFE0B850);
			for (Vec3 s : new Vec3[] {a, b}) {
				Vec3 back = dir.scale(-0.5), front = dir.scale(-0.22);
				quad(p, vc, front, back.add(s.scale(0.13)), back.add(dir.scale(0.06)), back.subtract(s.scale(0.13)), 0xFFF2ECDC);
			}
		});
		Vec3 eye = new Vec3(state.x, state.y, state.z).subtract(camera.pos);
		out.submitCustomGeometry(pose, RenderTypes.lightning(), (p, vc) -> {
			Vec3 s = dir.cross(eye);
			if (s.lengthSqr() < 1.0e-6) return;
			s = s.normalize().scale(0.05);
			Vec3 tail = dir.scale(-2.4);
			int hot = 0xB0FF5030, cold = 0x00FF5030;
			GuardSigns.quad(p, vc, s, tail, tail, s.scale(-1), hot, cold, cold, hot);
		});
	}

	private static void rod(PoseStack.Pose p, VertexConsumer vc, Vec3 dir, Vec3 a, Vec3 b, double from, double to, double r, int color) {
		Vec3 f = dir.scale(from), t = dir.scale(to);
		Vec3[] c = {a.add(b).scale(r), a.subtract(b).scale(r), a.add(b).scale(-r), b.subtract(a).scale(r)};
		int dark = 0xFF000000 | (color >> 1 & 0x7F7F7F);
		for (int i = 0; i < 4; i++) {
			Vec3 u = c[i], v = c[(i + 1) % 4];
			quad(p, vc, f.add(u), t.add(u), t.add(v), f.add(v), i % 2 == 0 ? color : dark);
		}
		quad(p, vc, t.add(c[0]), t.add(c[1]), t.add(c[2]), t.add(c[3]), color);
	}

	private static void quad(PoseStack.Pose p, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
		GuardSigns.quad(p, vc, a, b, c, d, color, color, color, color);
	}
}
