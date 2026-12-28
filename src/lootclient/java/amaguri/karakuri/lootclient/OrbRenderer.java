package amaguri.karakuri.lootclient;

import amaguri.karakuri.loot.LootKind;
import amaguri.karakuri.loot.LootOrb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;

/** 回りながら浮かぶ光る玉。まわりに淡い光。 */
public class OrbRenderer extends EntityRenderer<LootOrb, OrbState> {
	public OrbRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.15f;
	}

	@Override
	protected float getShadowRadius(OrbState state) {
		return state.hidden ? 0 : shadowRadius;
	}

	@Override
	public OrbState createRenderState() {
		return new OrbState();
	}

	@Override
	public void extractRenderState(LootOrb orb, OrbState state, float partial) {
		super.extractRenderState(orb, state, partial);
		state.kind = orb.kind();
		state.id = orb.getId();
		int owner = orb.ownerId();
		state.hidden = owner >= 0 && (Minecraft.getInstance().player == null || Minecraft.getInstance().player.getId() != owner);
	}

	@Override
	public void submit(OrbState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		if (state.hidden) return;
		float t = state.ageInTicks + state.id * 7;
		LootKind kind = state.kind;
		pose.pushPose();
		pose.translate(0, 0.22 + Math.sin(t * 0.12) * 0.05, 0);

		// 光の輪（カメラ向き）
		pose.pushPose();
		pose.mulPose(camera.orientation);
		float pulse = 1 + (float) Math.sin(t * 0.2) * 0.12f;
		float r = (kind == LootKind.HEAL_L || kind == LootKind.ENERGY_L || kind == LootKind.GEAR ? 0.42f : 0.3f) * pulse;
		int rgb = kind.color;
		out.submitCustomGeometry(pose, RenderTypes.lightning(), (p, vc) -> {
			for (int i = 0; i < 12; i++) {
				double a = Math.PI * 2 * i / 12, b = Math.PI * 2 * (i + 1) / 12;
				float ax = (float) Math.cos(a) * r, ay = (float) Math.sin(a) * r;
				float bx = (float) Math.cos(b) * r, by = (float) Math.sin(b) * r;
				// 裏表どちらからも見えるように両向き
				vc.addVertex(p, 0, 0, 0).setColor(0x70000000 | rgb);
				vc.addVertex(p, ax, ay, 0).setColor(rgb);
				vc.addVertex(p, bx, by, 0).setColor(rgb);
				vc.addVertex(p, 0, 0, 0).setColor(0x70000000 | rgb);
				vc.addVertex(p, 0, 0, 0).setColor(0x70000000 | rgb);
				vc.addVertex(p, bx, by, 0).setColor(rgb);
				vc.addVertex(p, ax, ay, 0).setColor(rgb);
				vc.addVertex(p, 0, 0, 0).setColor(0x70000000 | rgb);
			}
		});
		pose.popPose();

		// 珍しい歯車は光の柱で目立たせる
		if (kind == LootKind.GEAR) {
			out.submitCustomGeometry(pose, RenderTypes.lightning(), (p, vc) -> {
				for (int i = 0; i < 4; i++) {
					double a = Math.PI / 2 * i, b = Math.PI / 2 * (i + 1);
					float ax = (float) Math.cos(a) * 0.06f, az = (float) Math.sin(a) * 0.06f;
					float bx = (float) Math.cos(b) * 0.06f, bz = (float) Math.sin(b) * 0.06f;
					vc.addVertex(p, ax, 0, az).setColor(0x90000000 | rgb);
					vc.addVertex(p, ax, 1.8f, az).setColor(rgb);
					vc.addVertex(p, bx, 1.8f, bz).setColor(rgb);
					vc.addVertex(p, bx, 0, bz).setColor(0x90000000 | rgb);
				}
			});
		}

		pose.mulPose(Axis.YP.rotationDegrees(t * 4));
		Mesh.submit(out, pose, OrbMeshes.of(kind), LightCoordsUtil.FULL_BRIGHT);
		pose.popPose();
		super.submit(state, pose, out, camera);
	}
}
