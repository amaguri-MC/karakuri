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
	private final ModelPart key;
	private final ModelPart leftLeg;
	private final ModelPart rightLeg;
	private final ModelPart leftArm;
	private final ModelPart rightArm;

	public GuardModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		key = root.getChild("key");
		leftLeg = root.getChild("left_leg");
		rightLeg = root.getChild("right_leg");
		leftArm = root.getChild("left_arm");
		rightArm = root.getChild("right_arm");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-4, -7, -4, 8, 6, 8)
			.texOffs(32, 0).addBox(-3, -8, -3, 6, 8, 6)
			.texOffs(0, 38).addBox(-2, -6, -5, 4, 4, 1)
			.texOffs(10, 38).addBox(-1, -5, -6, 2, 2, 1), PartPose.offset(0, 7, 0));
		root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 14).addBox(-4, 7, -3, 8, 8, 6)
			.texOffs(28, 14).addBox(-5, 9, -4, 10, 4, 8)
			.texOffs(0, 28).addBox(-3, 15, -2, 6, 1, 4), PartPose.ZERO);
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
		head.yRot = (float) Math.toRadians(state.yRot);
		head.xRot = (float) Math.toRadians(state.xRot);
		// 脚の振りは 0.5 までにして足先が地面に潜らないようにする
		float swing = (float) Math.cos(state.walkAnimationPos * 0.9f) * 0.5f * Math.min(1, state.walkAnimationSpeed);
		leftLeg.xRot = swing;
		rightLeg.xRot = -swing;
		leftArm.xRot = -swing;
		rightArm.xRot = swing;
		if (state.attack > 0) rightArm.xRot = -1.8f * (float) Math.sin(state.attack * Math.PI);
		if (state.stomp) {
			rightLeg.y -= 3;
			leftArm.zRot = -2.0f;
			rightArm.zRot = 2.0f;
		}
		key.zRot = state.ageInTicks * (state.mood == 2 ? 0.5f : 0.12f);
	}
}
