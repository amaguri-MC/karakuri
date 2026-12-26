package amaguri.karakuri.outfitclient;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** 外装の箱。agent/art/outfits.py から生成（テクスチャと UV を揃えるため、直接は直さない）。 */
final class OutfitMeshes {
	private OutfitMeshes() {}

	static LayerDefinition novice() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition hat_ = head.addOrReplaceChild("hat", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-8f, -1f, -8f, 16f, 1f, 16f)
			.texOffs(64, 0).addBox(-4f, -5f, -4f, 8f, 4f, 8f)
			.texOffs(64, 12).addBox(-4.5f, -2.5f, -4.5f, 9f, 2f, 9f),
			PartPose.offsetAndRotation(0f, -8f, 0f, -0.09f, 0f, 0.07f));
		hat_.addOrReplaceChild("feather", CubeListBuilder.create()
			.texOffs(96, 0).addBox(0f, -7f, 0f, 1f, 7f, 2f)
			.texOffs(102, 0).addBox(0f, -5f, 2f, 1f, 4f, 1f),
			PartPose.offsetAndRotation(4.5f, -2f, 1f, -0.5f, 0f, 0.35f));
		body.addOrReplaceChild("collar", CubeListBuilder.create()
			.texOffs(0, 17).addBox(-6f, -0.6f, -2.8f, 12f, 2f, 6f)
			.texOffs(116, 0).addBox(-1f, 0.4f, -3.4f, 2f, 2f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		PartDefinition cape1_ = body.addOrReplaceChild("cape1", CubeListBuilder.create()
			.texOffs(36, 23).addBox(-7f, 0f, 0f, 14f, 7f, 1f),
			PartPose.offsetAndRotation(0f, 0.5f, 2.8f, 0f, 0f, 0f));
		cape1_.addOrReplaceChild("cape2", CubeListBuilder.create()
			.texOffs(66, 23).addBox(-8.5f, 0f, 0f, 17f, 7f, 1f),
			PartPose.offsetAndRotation(0f, 6.6f, 0.1f, 0f, 0f, 0f));
		body.addOrReplaceChild("watch", CubeListBuilder.create()
			.texOffs(100, 9).addBox(-4.5f, 9.6f, -2.7f, 9f, 1f, 5f)
			.texOffs(106, 0).addBox(0f, 11f, -3.6f, 4f, 4f, 1f)
			.texOffs(116, 3).addBox(1.5f, 10f, -3.2f, 1f, 1f, 1f)
			.texOffs(122, 0).addBox(-2f, 10.6f, -3f, 1f, 2f, 1f)
			.texOffs(120, 3).addBox(-1f, 12f, -3f, 1f, 1f, 1f)
			.texOffs(124, 3).addBox(0f, 12.6f, -3f, 1f, 1f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		return LayerDefinition.create(mesh, 128, 64);
	}

	static LayerDefinition firework() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("hat", CubeListBuilder.create()
			.texOffs(48, 0).addBox(-8f, -1.5f, -8f, 16f, 1f, 16f)
			.texOffs(48, 17).addBox(-6f, -3.5f, -6f, 12f, 2f, 12f)
			.texOffs(0, 24).addBox(-4f, -5.5f, -4f, 8f, 2f, 8f)
			.texOffs(112, 0).addBox(-2f, -7.5f, -2f, 4f, 2f, 4f)
			.texOffs(112, 6).addBox(-1f, -8.5f, -1f, 2f, 1f, 2f),
			PartPose.offsetAndRotation(0f, -8f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("harness", CubeListBuilder.create()
			.texOffs(20, 19).addBox(-5f, 6f, 2.1f, 10f, 4f, 1f)
			.texOffs(32, 31).addBox(-4.5f, 7f, -2.7f, 9f, 1f, 5f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("tube_big", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-2.5f, -19f, 0f, 5f, 19f, 5f)
			.texOffs(120, 6).addBox(-0.5f, -21f, 2f, 1f, 2f, 1f)
			.texOffs(116, 9).addBox(0.5f, -22f, 2f, 1f, 1f, 1f),
			PartPose.offsetAndRotation(-1.5f, 10f, 3f, 0.12f, 0f, -0.55f));
		body.addOrReplaceChild("tube_mid", CubeListBuilder.create()
			.texOffs(20, 0).addBox(-2f, -15f, 0f, 4f, 15f, 4f)
			.texOffs(124, 6).addBox(-0.5f, -17f, 1.5f, 1f, 2f, 1f)
			.texOffs(120, 9).addBox(0.5f, -18f, 1.5f, 1f, 1f, 1f),
			PartPose.offsetAndRotation(0.5f, 10f, 3.6f, 0.12f, 0f, 0.05f));
		body.addOrReplaceChild("tube_small", CubeListBuilder.create()
			.texOffs(36, 0).addBox(-1.5f, -15f, 0f, 3f, 15f, 3f)
			.texOffs(112, 9).addBox(-0.5f, -17f, 1f, 1f, 2f, 1f)
			.texOffs(124, 9).addBox(0.5f, -18f, 1f, 1f, 1f, 1f),
			PartPose.offsetAndRotation(2f, 10f, 3.2f, 0.12f, 0f, 0.6f));
		body.addOrReplaceChild("apron", CubeListBuilder.create()
			.texOffs(96, 17).addBox(-5f, 0f, -0.5f, 10f, 11f, 1f),
			PartPose.offsetAndRotation(0f, 9f, -2.9f, 0f, 0f, 0f));
		body.addOrReplaceChild("sash", CubeListBuilder.create()
			.texOffs(96, 29).addBox(-5f, 8f, -3f, 10f, 2f, 6f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		return LayerDefinition.create(mesh, 128, 64);
	}

	static LayerDefinition carpenter() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition hachimaki_ = head.addOrReplaceChild("hachimaki", CubeListBuilder.create()
			.texOffs(48, 0).addBox(-5f, -7.6f, -5f, 10f, 2f, 10f)
			.texOffs(18, 13).addBox(2f, -8.6f, -6f, 3f, 3f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		hachimaki_.addOrReplaceChild("tail1", CubeListBuilder.create()
			.texOffs(98, 8).addBox(0f, -5f, 0f, 2f, 5f, 1f),
			PartPose.offsetAndRotation(4f, -7f, -5.4f, 0f, 0f, -0.9f));
		hachimaki_.addOrReplaceChild("tail2", CubeListBuilder.create()
			.texOffs(116, 8).addBox(0f, -4f, 0f, 2f, 4f, 1f),
			PartPose.offsetAndRotation(4.5f, -7f, -5.3f, 0f, 0f, -1.7f));
		body.addOrReplaceChild("mallet", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-1f, -10f, -1f, 2f, 19f, 2f)
			.texOffs(8, 0).addBox(-7f, -17f, -2.5f, 14f, 7f, 6f)
			.texOffs(84, 12).addBox(-1.5f, 8f, -1.5f, 3f, 2f, 3f),
			PartPose.offsetAndRotation(0f, 6f, 4f, 0f, 0f, -0.62f));
		body.addOrReplaceChild("blueprint", CubeListBuilder.create()
			.texOffs(48, 12).addBox(-7.5f, -1.5f, -1.5f, 15f, 3f, 3f),
			PartPose.offsetAndRotation(0f, 10.5f, 4.2f, 0f, 0f, 0.12f));
		body.addOrReplaceChild("belt", CubeListBuilder.create()
			.texOffs(98, 0).addBox(-4.5f, 9.4f, -2.8f, 9f, 2f, 6f)
			.texOffs(104, 8).addBox(-5.2f, 10.5f, -4.3f, 4f, 4f, 2f)
			.texOffs(8, 13).addBox(1.6f, 10.5f, -4.2f, 3f, 3f, 2f)
			.texOffs(88, 9).addBox(-4.6f, 8.5f, -3.8f, 1f, 2f, 1f)
			.texOffs(122, 8).addBox(-2.8f, 8f, -3.8f, 1f, 3f, 1f)
			.texOffs(92, 9).addBox(2.6f, 8.5f, -3.7f, 1f, 2f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("apron", CubeListBuilder.create()
			.texOffs(88, 0).addBox(-2f, 0f, -0.5f, 4f, 8f, 1f),
			PartPose.offsetAndRotation(0f, 11f, -2.9f, 0f, 0f, 0f));
		return LayerDefinition.create(mesh, 128, 64);
	}

	static LayerDefinition shadow() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("mask", CubeListBuilder.create()
			.texOffs(70, 17).addBox(-5f, -6f, -5.2f, 10f, 4f, 1f)
			.texOffs(0, 0).addBox(-4.9f, -4.5f, -4.2f, 1f, 1f, 9f)
			.texOffs(20, 0).addBox(3.9f, -4.5f, -4.2f, 1f, 1f, 9f)
			.texOffs(26, 18).addBox(-3.9f, -4.5f, 4f, 8f, 1f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("mantle", CubeListBuilder.create()
			.texOffs(40, 0).addBox(-7f, -0.7f, -3f, 14f, 3f, 6f)
			.texOffs(0, 18).addBox(-6f, -3.5f, 2.2f, 12f, 3f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		PartDefinition cape1_ = body.addOrReplaceChild("cape1", CubeListBuilder.create()
			.texOffs(80, 0).addBox(-6f, 0f, 0f, 12f, 8f, 1f),
			PartPose.offsetAndRotation(0f, 1f, 2.9f, 0f, 0f, 0f));
		PartDefinition cape2_ = cape1_.addOrReplaceChild("cape2", CubeListBuilder.create()
			.texOffs(40, 9).addBox(-7f, 0f, 0f, 14f, 8f, 1f),
			PartPose.offsetAndRotation(0f, 7.6f, 0.1f, 0f, 0f, 0f));
		cape2_.addOrReplaceChild("cape3", CubeListBuilder.create()
			.texOffs(70, 9).addBox(-8f, 0f, 0f, 16f, 7f, 1f),
			PartPose.offsetAndRotation(0f, 7.6f, 0.1f, 0f, 0f, 0f));
		body.addOrReplaceChild("sash", CubeListBuilder.create()
			.texOffs(0, 10).addBox(-4.6f, 9.2f, -2.8f, 9f, 2f, 6f)
			.texOffs(30, 10).addBox(-8f, 9.6f, -3.4f, 4f, 1f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("lantern", CubeListBuilder.create()
			.texOffs(122, 0).addBox(-0.5f, 0f, -0.5f, 1f, 2f, 1f)
			.texOffs(104, 9).addBox(-2.5f, 2f, -2.5f, 5f, 1f, 5f)
			.texOffs(106, 0).addBox(-2f, 3f, -2f, 4f, 5f, 4f)
			.texOffs(104, 15).addBox(-2.5f, 8f, -2.5f, 5f, 1f, 5f),
			PartPose.offsetAndRotation(-7f, 10.4f, -3.4f, 0f, 0f, 0f));
		return LayerDefinition.create(mesh, 128, 64);
	}

	static LayerDefinition clockmaker() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("monocle", CubeListBuilder.create()
			.texOffs(116, 0).addBox(-4.5f, -6f, -5.6f, 5f, 5f, 1f)
			.texOffs(14, 11).addBox(-3.5f, -5f, -7.4f, 3f, 3f, 2f)
			.texOffs(4, 17).addBox(0.5f, -4.2f, -4.8f, 4f, 1f, 1f)
			.texOffs(36, 0).addBox(3.9f, -4.2f, -4.6f, 1f, 1f, 9f)
			.texOffs(56, 0).addBox(-4.9f, -4.2f, -4.6f, 1f, 1f, 9f)
			.texOffs(20, 21).addBox(-3.9f, -4.2f, 3.9f, 8f, 1f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		head.addOrReplaceChild("cap", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-4.5f, -9.3f, -4.5f, 9f, 2f, 9f)
			.texOffs(50, 16).addBox(-4.5f, -8f, -6.8f, 9f, 1f, 3f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("dial", CubeListBuilder.create()
			.texOffs(50, 20).addBox(-4f, -4f, 2.4f, 8f, 2f, 2f)
			.texOffs(70, 20).addBox(-6f, -2f, 2.4f, 12f, 2f, 2f)
			.texOffs(76, 15).addBox(-8f, 0f, 2.4f, 16f, 3f, 2f)
			.texOffs(36, 10).addBox(-9f, 3f, 2.4f, 18f, 4f, 2f)
			.texOffs(14, 16).addBox(-8f, 7f, 2.4f, 16f, 3f, 2f)
			.texOffs(98, 20).addBox(-6f, 10f, 2.4f, 12f, 2f, 2f)
			.texOffs(0, 21).addBox(-4f, 12f, 2.4f, 8f, 2f, 2f)
			.texOffs(24, 11).addBox(-1.5f, -6f, 2.4f, 3f, 2f, 2f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("hand_hour", CubeListBuilder.create()
			.texOffs(76, 9).addBox(-1f, -4f, -0.2f, 2f, 5f, 1f),
			PartPose.offsetAndRotation(0f, 5f, 4.7f, 0f, 0f, 0f));
		body.addOrReplaceChild("hand_min", CubeListBuilder.create()
			.texOffs(76, 0).addBox(-0.5f, -6.5f, -0.2f, 1f, 8f, 1f),
			PartPose.offsetAndRotation(0f, 5f, 5.1f, 0f, 0f, -2.1f));
		body.addOrReplaceChild("pin", CubeListBuilder.create()
			.texOffs(112, 14).addBox(-1f, -1f, -0.2f, 2f, 2f, 1f),
			PartPose.offsetAndRotation(0f, 5f, 5.6f, 0f, 0f, 0f));
		body.addOrReplaceChild("pendulum", CubeListBuilder.create()
			.texOffs(82, 9).addBox(-0.5f, 0f, 0f, 1f, 5f, 1f)
			.texOffs(0, 11).addBox(-2.5f, 5f, -0.5f, 5f, 4f, 2f)
			.texOffs(118, 14).addBox(-1.5f, 9f, -0.4f, 3f, 1f, 2f),
			PartPose.offsetAndRotation(0f, 14f, 3f, 0f, 0f, 0f));
		right_arm.addOrReplaceChild("gear_r", CubeListBuilder.create()
			.texOffs(80, 0).addBox(-4f, -4f, -0.5f, 8f, 8f, 1f),
			PartPose.offsetAndRotation(-1.8f, -3.2f, -0.5f, 0f, 0f, 0f));
		left_arm.addOrReplaceChild("gear_l", CubeListBuilder.create()
			.texOffs(98, 0).addBox(-3f, -3f, -0.5f, 6f, 6f, 1f),
			PartPose.offsetAndRotation(1.4f, -2.6f, -0.5f, 0f, 0f, 0f));
		body.addOrReplaceChild("vest", CubeListBuilder.create()
			.texOffs(98, 7).addBox(-4.6f, 9.4f, -2.7f, 9f, 2f, 5f)
			.texOffs(112, 0).addBox(-3f, 4f, -2.9f, 1f, 6f, 1f)
			.texOffs(112, 17).addBox(-2f, 9f, -3f, 4f, 1f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("tools", CubeListBuilder.create()
			.texOffs(86, 9).addBox(2f, 10.5f, -4f, 3f, 4f, 2f)
			.texOffs(0, 17).addBox(2.5f, 8.5f, -3.6f, 1f, 2f, 1f),
			PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
		return LayerDefinition.create(mesh, 128, 64);
	}
}
