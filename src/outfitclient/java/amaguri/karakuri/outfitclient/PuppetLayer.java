package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.view.Anims;
import amaguri.karakuri.view.PoseData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.time.LocalTime;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;

/** 人形の体と操り糸を描く。バニラの体は描かれず、6部位の姿勢だけを借りる。 */
final class PuppetLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** 仲間や自分にだけ見える透明の濃さ（バニラと同じ）。 */
	private static final int FAINT = 0x26FFFFFF;
	private static final float THREAD = 34f;

	/** [外装][PuppetMeshes.KINDS]。その種類の箱が無ければ null。 */
	private final PuppetModel[][] models = new PuppetModel[Outfit.values().length][PuppetMeshes.KINDS.length];
	private final PuppetRig.Spec[] specs = new PuppetRig.Spec[Outfit.values().length];
	private final Identifier[] textures = new Identifier[Outfit.values().length];

	PuppetLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		for (Outfit outfit : Outfit.values()) {
			int i = outfit.ordinal();
			for (int k = 0; k < models[i].length; k++)
				if (PuppetMeshes.has(i, k)) models[i][k] = new PuppetModel(context.bakeLayer(OutfitClientInit.layer(outfit, k)));
			specs[i] = PuppetRig.Spec.parse(PuppetData.TABLE[i].strip().split("\n")[0]);
			textures[i] = Karakuri.id("textures/entity/" + OutfitClientInit.name(outfit) + ".png");
		}
	}

	@Override
	public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		Puppets.Look look = Puppets.look(state);
		if (look == null || state.isSpectator) return;
		boolean faint = state.isInvisible && !state.isInvisibleToPlayer;
		if (state.isInvisible && !faint && !state.appearsGlowing()) return;

		int i = look.outfit();
		PoseData pose = Anims.pose(state);
		PuppetModel.Frame frame = frame(specs[i], state, pose, look.skill());
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
		RenderType type;
		if (state.isInvisible) type = faint ? RenderTypes.entityTranslucent(textures[i]) : RenderTypes.outline(textures[i]);
		else type = RenderTypes.entityCutout(textures[i]);
		int tint = faint ? FAINT : -1;
		// 道具を使うと、その強さだけ暗がりでも光る
		int lit = faint ? light : LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), Math.round(15 * Math.min(1, look.skill()))), LightCoordsUtil.sky(light));
		int[] lights = {light, faint ? light : LightCoordsUtil.FULL_BRIGHT, lit, lit};
		// 透ける所（KINDS の最後）は体の後に重ねる
		for (int k = 0; k < lights.length; k++) {
			if (models[i][k] == null) continue;
			RenderType t = k == PuppetMeshes.CLEAR && !state.isInvisible ? RenderTypes.entityTranslucent(textures[i]) : type;
			out.submitModel(models[i][k], frame, stack, t, lights[k], overlay, tint, null, state.outlineColor, null);
		}
		if (Puppets.threads && !state.isInvisible && state.deathTime <= 0) threads(stack, out, frame, pose, look.skill());
	}

	private PuppetModel.Frame frame(PuppetRig.Spec spec, AvatarRenderState s, PoseData pose, float skill) {
		PlayerModel m = getParentModel();
		m.setupAnim(s);
		ModelPart[] from = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
		double[][] parts = new double[6][];
		for (int i = 0; i < 6; i++) parts[i] = new double[] {from[i].x, from[i].y, from[i].z, from[i].xRot, from[i].yRot, from[i].zRot};
		double[] bend = new double[4];
		double[] grip = {1, 1};
		if (pose != null) {
			for (int i = 0; i < 4; i++) bend[i] = pose.bend(i);
			grip[0] = pose.grip(HumanoidArm.RIGHT);
			grip[1] = pose.grip(HumanoidArm.LEFT);
		}
		if (s.isPassenger) {
			// 腰掛けは膝を直角に折る。足先の向きは腿とすねの真ん中
			for (int i = 4; i < 6; i++) parts[i][3] = Math.min(0, parts[i][3] + 0.75);
			bend[2] = bend[3] = 82;
		}
		double slim = s.skin.model() == PlayerModelType.SLIM ? 0.5 : 0;
		double[][] bones = PuppetRig.solve(spec, parts, bend, grip, slim);
		LocalTime now = LocalTime.now();
		double minute = now.getMinute() + now.getSecond() / 60.0;
		double hang = pose == null ? -m.body.xRot : pose.hang();
		return new PuppetModel.Frame(bones, new PuppetSway.In(s.ageInTicks, Math.min(1, s.walkAnimationSpeed), s.walkAnimationPos,
			pose == null ? 0 : pose.wind(), hang, now.getHour() % 12 + minute / 60, minute, skill));
	}

	/** 背中と両手首から真上へ。上へ行くほど薄れて消える。道具を使うと光る。 */
	private static void threads(PoseStack stack, SubmitNodeCollector out, PuppetModel.Frame frame, PoseData pose, float skill) {
		double[][] b = frame.bones();
		double[][] from = {PuppetRig.point(b[PuppetRig.CHEST], 0, 1.5, 3), PuppetRig.point(b[PuppetRig.ARM_R + 1], 0, 4, 1.4),
			PuppetRig.point(b[PuppetRig.ARM_L + 1], 0, 4, 1.4)};
		float[] up = pose == null ? new float[] {0, -1, 0} : pose.up();
		// 糸の幅の向き。真上と直角な2方向の帯を十字に組む
		float[] a = Math.abs(up[1]) > 0.8f ? cross(up, new float[] {0, 0, 1}) : cross(up, new float[] {0, 1, 0});
		float[] c = cross(up, a);
		float width = 0.09f + 0.12f * skill;
		int alpha = (int) (70 + 170 * skill);
		int color = skill > 0.05f ? 0xFFF0B8 : 0xFFE6B4;
		double age = frame.sway().age();
		out.submitCustomGeometry(stack, RenderTypes.lightning(), (p, vc) -> {
			for (int t = 0; t < from.length; t++) {
				float sway = 0.5f * (float) Math.sin(age * 0.05 + t * 2);
				band(p, vc, from[t], up, a, c, width, sway, color, alpha);
				band(p, vc, from[t], up, c, a, width, sway, color, alpha);
			}
		});
	}

	private static void band(PoseStack.Pose p, VertexConsumer vc, double[] from, float[] up, float[] side, float[] drift, float width,
			float sway, int color, int alpha) {
		float x0 = (float) from[0] / 16, y0 = (float) from[1] / 16, z0 = (float) from[2] / 16;
		float w = width / 16, len = THREAD / 16, s = sway / 16;
		float x1 = x0 + up[0] * len + drift[0] * s, y1 = y0 + up[1] * len + drift[1] * s, z1 = z0 + up[2] * len + drift[2] * s;
		float dx = side[0] * w, dy = side[1] * w, dz = side[2] * w;
		int near = alpha << 24 | color;
		// 表と裏
		for (int f = -1; f <= 1; f += 2) {
			vc.addVertex(p, x0 - dx * f, y0 - dy * f, z0 - dz * f).setColor(near);
			vc.addVertex(p, x0 + dx * f, y0 + dy * f, z0 + dz * f).setColor(near);
			vc.addVertex(p, x1 + dx * f, y1 + dy * f, z1 + dz * f).setColor(color);
			vc.addVertex(p, x1 - dx * f, y1 - dy * f, z1 - dz * f).setColor(color);
		}
	}

	private static float[] cross(float[] a, float[] b) {
		float x = a[1] * b[2] - a[2] * b[1], y = a[2] * b[0] - a[0] * b[2], z = a[0] * b[1] - a[1] * b[0];
		float n = (float) Math.sqrt(x * x + y * y + z * z);
		return new float[] {x / n, y / n, z / n};
	}
}
