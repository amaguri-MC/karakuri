package amaguri.karakuri.guardclient;

import amaguri.karakuri.Karakuri;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * 箱モデル。丸い木の頭にひとつ目のレンズ、樽の胴、背中のぜんまい鍵、細い脚。
 * 正面は -Z、y は下向きで足元が 24。箱の寸法と texOffs は agent/art/guard_texture.py と揃える。
 */
public class GuardModel extends EntityModel<GuardRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Karakuri.id("guard"), "main");

	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart key;
	private final ModelPart leftLeg;
	private final ModelPart rightLeg;
	private final ModelPart leftArm;
	private final ModelPart rightArm;
	/** 班長だけが付ける襷と旗。 */
	private final ModelPart sash;
	private final ModelPart banner;

	/** 腰の高さ（模型の座標）。 */
	private static final float HIP = 16;

	public GuardModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		body = root.getChild("body");
		key = root.getChild("key");
		leftLeg = root.getChild("left_leg");
		rightLeg = root.getChild("right_leg");
		leftArm = root.getChild("left_arm");
		rightArm = root.getChild("right_arm");
		sash = body.getChild("sash");
		banner = body.getChild("banner");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-4, -7, -4, 8, 6, 8)
			.texOffs(32, 0).addBox(-3, -8, -3, 6, 8, 6)
			.texOffs(0, 38).addBox(-2, -6, -5, 4, 4, 1)
			.texOffs(10, 38).addBox(-1, -5, -6, 2, 2, 1), PartPose.offset(0, 7, 0));
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 14).addBox(-4, -9, -3, 8, 8, 6)
			.texOffs(28, 14).addBox(-5, -7, -4, 10, 4, 8)
			.texOffs(0, 28).addBox(-3, -1, -2, 6, 1, 4), PartPose.offset(0, HIP, 0));
		body.addOrReplaceChild("sash", CubeListBuilder.create()
			.texOffs(0, 44).addBox(-6, -1, -4.5f, 12, 2, 9), PartPose.offsetAndRotation(0, -5, 0, 0, 0, 0.7f));
		body.addOrReplaceChild("banner", CubeListBuilder.create()
			.texOffs(42, 44).addBox(-0.5f, -14, -0.5f, 1, 14, 1)
			.texOffs(46, 44).addBox(0.5f, -14, -0.5f, 7, 9, 1), PartPose.offsetAndRotation(-3, -7, 4.5f, -0.15f, 0, -0.12f));
		root.addOrReplaceChild("key", CubeListBuilder.create()
			.texOffs(16, 38).addBox(-0.5f, -0.5f, 0, 1, 1, 2)
			.texOffs(28, 38).addBox(-1, -1, 2, 2, 2, 1)
			.texOffs(22, 38).addBox(-3, -2, 2, 2, 4, 1)
			.texOffs(22, 38).addBox(1, -2, 2, 2, 4, 1), PartPose.offset(0, 11, 4));
		CubeListBuilder leg = CubeListBuilder.create()
			.texOffs(20, 28).addBox(-1, -1, -1, 2, 8, 2)
			.texOffs(28, 28).addBox(-1.5f, 7, -2, 3, 1, 4);
		root.addOrReplaceChild("right_leg", leg, PartPose.offset(-2, 16, 0));
		root.addOrReplaceChild("left_leg", leg, PartPose.offset(2, 16, 0));
		CubeListBuilder arm = CubeListBuilder.create()
			.texOffs(42, 28).addBox(-1, -1, -1, 2, 8, 2)
			.texOffs(50, 28).addBox(-1.5f, 7, -1.5f, 3, 2, 3);
		root.addOrReplaceChild("right_arm", arm, PartPose.offset(-5, 8, 0));
		root.addOrReplaceChild("left_arm", arm, PartPose.offset(5, 8, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(GuardRenderState state) {
		super.setupAnim(state);
		root.resetPose();
		sash.visible = state.leader;
		banner.visible = state.leader;
		float age = state.ageInTicks;
		float move = Math.min(1, state.walkAnimationSpeed * 1.6f);
		boolean run = state.mood == 2 && move > 0.3f;
		head.yRot = (float) Math.toRadians(state.yRot);
		head.xRot = (float) Math.toRadians(state.xRot);

		// 脚。歩きは小さく、走りは大股
		float phase = state.walkAnimationPos * (run ? 1.1f : 0.9f);
		float swing = (float) Math.cos(phase) * (run ? 0.85f : 0.5f) * move;
		leftLeg.xRot = swing;
		rightLeg.xRot = -swing;
		leftArm.xRot = -swing * 0.8f;
		rightArm.xRot = swing * 0.8f;

		// からくりらしい上下動と首の揺れ
		float bob = Math.abs((float) Math.sin(phase)) * move * (run ? 1.2f : 0.6f);
		float lean = run ? 0.32f : 0.07f * move;
		head.zRot = (float) Math.sin(phase) * 0.08f * move;
		body.zRot = (float) Math.sin(phase) * 0.05f * move;
		if (run) {
			leftArm.xRot = 0.9f - swing * 0.3f;
			rightArm.xRot = 0.9f + swing * 0.3f;
			leftArm.zRot = -0.25f;
			rightArm.zRot = 0.25f;
		} else if (move < 0.1f && state.mood != 2) {
			// 立ち止まると見回す（首はカクッと止まる）
			float t = (float) Math.sin(age * 0.045f);
			float look = Math.max(-1, Math.min(1, t * 1.8f));
			head.yRot += look * (state.mood == 1 ? 0.5f : 0.3f);
			leftArm.zRot = -0.05f - (float) Math.sin(age * 0.08f) * 0.03f;
			rightArm.zRot = -leftArm.zRot;
		}

		// 予備動作: 体を反らして右腕を振り上げる
		float w = state.windup;
		if (w > 0) {
			float e = 1 - (1 - w) * (1 - w);
			rightArm.xRot = -2.8f * e;
			rightArm.zRot = 0.35f * e;
			leftArm.xRot = -0.7f * e;
			head.yRot -= 0.15f * e;
			lean -= 0.22f * e;
			bob -= e;
		} else if (state.attack > 0) {
			// 打ち下ろし
			float t = Math.min(1, state.attack * 2.5f);
			rightArm.xRot = -2.8f + 2.5f * t;
			lean += 0.4f * (float) Math.sin(state.attack * Math.PI);
		}
		// 被弾: のけぞる
		if (state.hurt > 0) {
			float h = state.hurt * state.hurt;
			lean -= 0.5f * h;
			head.xRot -= 0.5f * h;
			leftArm.xRot -= 0.9f * h;
			leftArm.zRot -= 0.6f * h;
			rightArm.zRot += 0.6f * h;
		}
		if (state.stomp) {
			rightLeg.y -= 3;
			leftArm.zRot = -2.0f;
			rightArm.zRot = 2.0f;
		}
		for (ModelPart part : new ModelPart[] {head, body, key, leftArm, rightArm}) {
			lean(part, lean);
			part.y -= bob;
		}
		key.zRot = age * (state.mood == 2 ? 0.5f : 0.12f);
		Taken.apply(root, state);
	}

	/** 腰を軸に前（-Z）へ a だけ傾ける。 */
	private static void lean(ModelPart part, float a) {
		float dy = part.y - HIP, z = part.z;
		float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
		part.y = HIP + dy * cos - z * sin;
		part.z = dy * sin + z * cos;
		part.xRot += a;
	}
}
