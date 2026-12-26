package amaguri.karakuri.outfitclient;

import amaguri.karakuri.view.Anims;
import amaguri.karakuri.view.PoseData;
import java.time.LocalTime;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** 小物のモデル。体の各部と同じ姿勢の土台に部品をぶら下げ、揺れ・回転を足す。 */
final class OutfitModel extends EntityModel<AvatarRenderState> {
	private final PlayerModel player;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;

	OutfitModel(ModelPart root, PlayerModel player) {
		super(root, RenderTypes::entityCutout);
		this.player = player;
		head = root.getChild("head");
		body = root.getChild("body");
		rightArm = root.getChild("right_arm");
		leftArm = root.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
	}

	@Override
	public void setupAnim(AvatarRenderState state) {
		super.setupAnim(state);
		// 描画は後回しで呼ばれるので、本体の姿勢をここで計算し直して写す
		player.setupAnim(state);
		head.loadPose(player.head.storePose());
		body.loadPose(player.body.storePose());
		rightArm.loadPose(player.rightArm.storePose());
		leftArm.loadPose(player.leftArm.storePose());
		rightLeg.loadPose(player.rightLeg.storePose());
		leftLeg.loadPose(player.leftLeg.storePose());

		float age = state.ageInTicks;
		float walk = Math.min(1f, state.walkAnimationSpeed);
		PoseData pose = Anims.pose(state);
		float wind = pose == null ? 0f : pose.wind();
		// 体が傾いた分だけ、布や下げ物は重力の向きへ残る
		float hang = pose == null ? -body.xRot : pose.hang();

		ModelPart cape = child(body, "cape1");
		if (cape != null) {
			// 走るほど後ろへなびかせ、脚が布を突き抜けないようにする
			float idle = 0.08f + 0.02f * (float) Math.sin(age * 0.07f);
			float run = walk * (0.7f + 0.06f * (float) Math.sin(state.walkAnimationPos * 1.2f));
			float lean = (float) Math.toRadians(state.capeLean * 0.5f + state.capeFlap);
			// 技の間は風を受けて大きくはためく
			float blow = wind * (0.55f + 0.1f * (float) Math.sin(age * 1.1f));
			float sway = pose == null ? Math.max(0.05f, Math.min(1.2f, idle + Math.max(run, lean)))
				: Math.max(0.05f, Math.min(2f, idle + Math.max(run * 0.6f, blow) + Math.max(0f, hang)));
			cape.xRot = sway * 0.75f;
			ModelPart middle = child(cape, "cape2");
			if (middle != null) {
				middle.xRot = sway * 0.18f;
				ModelPart end = child(middle, "cape3");
				if (end != null) end.xRot = sway * 0.12f;
			}
		}

		// 前掛けは前に出た脚に沿わせる
		ModelPart apron = child(body, "apron");
		if (apron != null) apron.xRot = Math.min(0f, Math.min(rightLeg.xRot, leftLeg.xRot)) - body.xRot;

		// ぶら下がる物は体が傾いても下を向く
		ModelPart lantern = child(body, "lantern");
		if (lantern != null) {
			lantern.xRot = Math.max(-1.4f, Math.min(1.4f, hang)) + walk * 0.15f * (float) Math.sin(state.walkAnimationPos * 0.9f);
			lantern.zRot = 0.04f * (float) Math.sin(age * 0.09f);
		}
		ModelPart pendulum = child(body, "pendulum");
		if (pendulum != null) {
			pendulum.xRot = Math.max(-0.2f, Math.min(1.6f, hang));
			pendulum.zRot = 0.25f * (float) Math.sin(age * 0.15f);
		}

		// 背中の時計は実時間（後ろから見て時計回り）
		ModelPart hour = child(body, "hand_hour");
		ModelPart minute = child(body, "hand_min");
		if (hour != null && minute != null) {
			LocalTime now = LocalTime.now();
			float m = now.getMinute() + now.getSecond() / 60f;
			float h = now.getHour() % 12 + m / 60f;
			hour.zRot = (float) (-Math.PI * 2 * h / 12);
			minute.zRot = (float) (-Math.PI * 2 * m / 60);
		}

		ModelPart rightGear = child(rightArm, "gear_r");
		if (rightGear != null) rightGear.zRot = age * 0.05f;
		ModelPart leftGear = child(leftArm, "gear_l");
		if (leftGear != null) leftGear.zRot = -age * 0.067f;

		ModelPart hachimaki = child(head, "hachimaki");
		if (hachimaki != null) {
			float flutter = (0.05f + walk * 0.25f) * (float) Math.sin(age * 0.3f);
			hachimaki.getChild("tail1").zRot += flutter;
			hachimaki.getChild("tail2").zRot -= flutter * 0.6f;
		}
	}

	private static ModelPart child(ModelPart parent, String name) {
		return parent.hasChild(name) ? parent.getChild(name) : null;
	}
}
