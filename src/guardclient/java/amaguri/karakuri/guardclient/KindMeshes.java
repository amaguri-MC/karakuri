package amaguri.karakuri.guardclient;

import amaguri.karakuri.GuardKind;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** 種類ごとの箱モデル。agent/art/guards.py が形とテクスチャを同時に書き出すので、手で直さない。 */
public final class KindMeshes {
	/** 飛び散る部品。x,y,z は模型の座標での中心。 */
	public record Part(String name, float x, float y, float z) {}

	private KindMeshes() {}

	static LayerDefinition create(GuardKind kind) {
		return switch (kind) {
			case SENTRY -> GuardModel.createLayer();
			case SWEEPER -> sweeper();
			case SHIELD -> shield();
			case ARCHER -> archer();
			case RAMMER -> rammer();
			case CRAWLER -> crawler();
			case DRUMMER -> drummer();
		};
	}

	public static Part[] parts(GuardKind kind) {
		return switch (kind) {
			case SENTRY -> new Part[] {new Part("head", 0, 3, 0), new Part("body", 0, 11, 0), new Part("key", 0, 11, 5.5f),
				new Part("left_arm", 5, 11, 0), new Part("right_arm", -5, 11, 0), new Part("left_leg", 2, 19.5f, 0), new Part("right_leg", -2, 19.5f, 0)};
			case SWEEPER -> new Part[] {new Part("skirt", 0, 18.5f, 0), new Part("head", 0, 10.5f, -1), new Part("right_arm", -4.5f, 16.5f, 0), new Part("left_arm", 4.5f, 16.5f, 0)};
			case SHIELD -> new Part[] {new Part("right_leg", -3, 21, -0.5f), new Part("left_leg", 3, 21, -0.5f), new Part("body", 0, 14, 0), new Part("head", 0, 4.5f, -0.5f), new Part("right_arm", -7, 14, -4.25f), new Part("left_arm", 6.75f, 12.5f, -2.75f), new Part("shield", 0, 13, -9)};
			case ARCHER -> new Part[] {new Part("right_leg", -2, 17.5f, -1), new Part("left_leg", 2, 17.5f, -1), new Part("body", 0, 7.5f, 0), new Part("head", 0, -2, 0), new Part("right_arm", -4, 7.5f, 0), new Part("left_arm", 4, 7.5f, 0)};
			case RAMMER -> new Part[] {new Part("cone", 0, 20, 0), new Part("belt", 0, 14, 0), new Part("cap", 0, 9.5f, 0), new Part("head", 0, 2, -1)};
			case CRAWLER -> new Part[] {new Part("body", 0, 16, 2), new Part("head", 0, 17, -8), new Part("leg_r0", -8, 17, -3), new Part("leg_r1", -8, 17, 1), new Part("leg_r2", -8, 17, 5), new Part("leg_l0", 8, 17, -3), new Part("leg_l1", 8, 17, 1), new Part("leg_l2", 8, 17, 5)};
			case DRUMMER -> new Part[] {new Part("right_leg", -3, 20.5f, -0.5f), new Part("left_leg", 3, 20.5f, -0.5f), new Part("body", 0, 10, -0.5f), new Part("halo", 0, 7, 5), new Part("head", 0, -2.5f, -0.75f), new Part("right_arm", -9, 10.75f, -4.25f), new Part("left_arm", 9, 10.75f, -4.25f)};
		};
	}

	private static LayerDefinition sweeper() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("skirt", CubeListBuilder.create()
			.texOffs(0, 22).addBox(-3.5f, -11, -2.5f, 7, 1, 5)
			.texOffs(36, 12).addBox(-3, -10, -2, 6, 3, 4)
			.texOffs(8, 12).addBox(-4, -7, -3, 8, 3, 6)
			.texOffs(0, 0).addBox(-5, -4, -4, 10, 4, 8), PartPose.offset(0, 24, 0));
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(36, 0).addBox(-3, -5, -3, 6, 5, 6)
			.texOffs(44, 22).addBox(-2, -4.5f, -4, 4, 4, 1)
			.texOffs(12, 28).addBox(-1, -3.5f, -5, 2, 2, 1), PartPose.offset(0, 13, 0));
		head.addOrReplaceChild("pole", CubeListBuilder.create()
			.texOffs(0, 12).addBox(-1, -8, -1, 2, 8, 2)
			.texOffs(0, 28).addBox(-1.5f, -9, -1.5f, 3, 1, 3), PartPose.offsetAndRotation(0, -5, 0, -0.12f, 0, 0));
		root.addOrReplaceChild("right_arm", CubeListBuilder.create()
			.texOffs(36, 22).addBox(-1, -1, -1, 2, 4, 2)
			.texOffs(24, 22).addBox(-1.5f, 3, -1.5f, 3, 3, 3), PartPose.offset(-4.5f, 14, 0));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
			.texOffs(36, 22).addBox(-1, -1, -1, 2, 4, 2)
			.texOffs(24, 22).addBox(-1.5f, 3, -1.5f, 3, 3, 3), PartPose.offset(4.5f, 14, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	private static LayerDefinition shield() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
			.texOffs(0, 27).addBox(-1.5f, -1, -1.5f, 3, 5, 3)
			.texOffs(102, 27).addBox(-2, 4, -3, 4, 1, 5), PartPose.offset(-3, 19, 0));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
			.texOffs(0, 27).addBox(-1.5f, -1, -1.5f, 3, 5, 3)
			.texOffs(102, 27).addBox(-2, 4, -3, 4, 1, 5), PartPose.offset(3, 19, 0));
		root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(80, 0).addBox(-6, -10, -5, 12, 1, 10)
			.texOffs(0, 0).addBox(-5, -9, -4, 10, 8, 8)
			.texOffs(36, 0).addBox(-6, -7, -5, 12, 5, 10)
			.texOffs(22, 27).addBox(-4, -1, -3, 8, 1, 6), PartPose.offset(0, 19, 0));
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-3, -5, -3, 6, 5, 6)
			.texOffs(68, 16).addBox(-4, -6, -4, 8, 1, 8)
			.texOffs(50, 27).addBox(-3, -7, -3, 6, 1, 6)
			.texOffs(22, 35).addBox(-1, -9, -1, 2, 2, 2)
			.texOffs(0, 35).addBox(-2, -4.5f, -4, 4, 4, 1)
			.texOffs(18, 40).addBox(-1, -3.5f, -5, 2, 2, 1), PartPose.offset(0, 9, 0));
		root.addOrReplaceChild("right_arm", CubeListBuilder.create()
			.texOffs(24, 16).addBox(-1, -1, -1.5f, 2, 7, 3)
			.texOffs(74, 27).addBox(-0.5f, 4.5f, -7, 1, 1, 6)
			.texOffs(88, 27).addBox(-2, 3, -10, 4, 4, 3), PartPose.offset(-7, 11, 0));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
			.texOffs(12, 27).addBox(-1, -1, -1.5f, 2, 5, 3)
			.texOffs(100, 16).addBox(-1.5f, 2, -7, 2, 2, 7), PartPose.offset(7, 11, 0));
		root.addOrReplaceChild("shield", CubeListBuilder.create()
			.texOffs(0, 40).addBox(-4, -8, -4, 8, 2, 1)
			.texOffs(56, 35).addBox(-6, -6, -4, 12, 2, 1)
			.texOffs(34, 16).addBox(-8, -4, -4, 16, 8, 1)
			.texOffs(30, 35).addBox(-6, 4, -4, 12, 2, 1)
			.texOffs(108, 35).addBox(-4, 6, -4, 8, 2, 1)
			.texOffs(82, 35).addBox(-6, -1, -3, 12, 2, 1)
			.texOffs(10, 35).addBox(-2, -1, -6, 4, 2, 2), PartPose.offset(0, 13, -5));
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static LayerDefinition archer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
			.texOffs(102, 0).addBox(-1, -1, -1, 2, 12, 2)
			.texOffs(62, 32).addBox(-1.5f, 11, -3, 3, 1, 4), PartPose.offset(-2, 12, 0));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
			.texOffs(102, 0).addBox(-1, -1, -1, 2, 12, 2)
			.texOffs(62, 32).addBox(-1.5f, 11, -3, 3, 1, 4), PartPose.offset(2, 12, 0));
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(24, 32).addBox(-2, -3, -1.5f, 4, 3, 3)
			.texOffs(48, 21).addBox(-3, -9, -2, 6, 5, 4)
			.texOffs(84, 21).addBox(-3.5f, -5, -2.5f, 7, 3, 5), PartPose.offset(0, 12, 0));
		body.addOrReplaceChild("quiver", CubeListBuilder.create()
			.texOffs(110, 0).addBox(-1.5f, -5, 0, 3, 9, 3)
			.texOffs(94, 32).addBox(-1, -8, 0.5f, 2, 3, 2), PartPose.offsetAndRotation(0, -6, 2, 0, 0, 0.45f));
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(110, 32).addBox(-1, -1, -1, 2, 1, 2)
			.texOffs(68, 21).addBox(-2, -6, -2, 4, 5, 4)
			.texOffs(42, 0).addBox(-7, -7, -7, 14, 1, 14)
			.texOffs(0, 21).addBox(-5, -8, -5, 10, 1, 10)
			.texOffs(0, 32).addBox(-3, -9, -3, 6, 1, 6)
			.texOffs(118, 32).addBox(-1, -10, -1, 2, 1, 2)
			.texOffs(76, 32).addBox(-2, -5.5f, -3, 4, 4, 1)
			.texOffs(0, 39).addBox(-1, -4.5f, -4, 2, 2, 1), PartPose.offset(0, 3, 0));
		PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
			.texOffs(40, 21).addBox(-1, -1, -1, 2, 9, 2), PartPose.offset(-4, 4, 0));
		right_arm.addOrReplaceChild("arrow", CubeListBuilder.create()
			.texOffs(98, 0).addBox(-0.5f, -1, -0.5f, 1, 14, 1)
			.texOffs(102, 32).addBox(-1, 13, -1, 2, 2, 2), PartPose.offset(0, 8, 0));
		PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
			.texOffs(40, 21).addBox(-1, -1, -1, 2, 9, 2), PartPose.offset(4, 4, 0));
		PartDefinition bow = left_arm.addOrReplaceChild("bow", CubeListBuilder.create()
			.texOffs(50, 32).addBox(-1, -1, -2, 2, 2, 4)
			.texOffs(38, 32).addBox(-0.5f, -1, -7, 1, 1, 5)
			.texOffs(38, 32).addBox(-0.5f, -1, 2, 1, 1, 5)
			.texOffs(86, 32).addBox(-0.5f, -3, -10, 1, 2, 3)
			.texOffs(86, 32).addBox(-0.5f, -3, 7, 1, 2, 3), PartPose.offset(0, 8, 0));
		bow.addOrReplaceChild("string", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-0.5f, -0.5f, -10, 1, 1, 20), PartPose.offset(0, -3.5f, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static LayerDefinition rammer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("cone", CubeListBuilder.create()
			.texOffs(66, 44).addBox(-1, -2, -1, 2, 2, 2)
			.texOffs(0, 44).addBox(-2, -4, -2, 4, 2, 4)
			.texOffs(84, 34).addBox(-4, -6, -4, 8, 2, 8)
			.texOffs(0, 20).addBox(-6, -8, -6, 12, 2, 12), PartPose.offset(0, 24, 0));
		root.addOrReplaceChild("belt", CubeListBuilder.create()
			.texOffs(52, 0).addBox(-7, -12, -7, 14, 4, 14)
			.texOffs(0, 34).addBox(-9, -11, -4, 18, 2, 8)
			.texOffs(0, 0).addBox(-4, -11, -9, 8, 2, 18), PartPose.offset(0, 24, 0));
		root.addOrReplaceChild("cap", CubeListBuilder.create()
			.texOffs(48, 20).addBox(-6, -14, -6, 12, 2, 12)
			.texOffs(52, 34).addBox(-4, -16, -4, 8, 2, 8)
			.texOffs(24, 44).addBox(-2, -17, -2, 4, 1, 4), PartPose.offset(0, 24, 0));
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(96, 20).addBox(-3, -5, -3, 6, 5, 6)
			.texOffs(40, 44).addBox(-2, -6, -2, 4, 1, 4)
			.texOffs(16, 44).addBox(-1, -10, -1, 2, 4, 2)
			.texOffs(56, 44).addBox(-2, -4.5f, -4, 4, 4, 1)
			.texOffs(74, 44).addBox(-1, -3.5f, -5, 2, 2, 1), PartPose.offset(0, 7, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static LayerDefinition crawler() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-4, -4, 0, 8, 6, 8)
			.texOffs(20, 14).addBox(-5, -3, 2, 10, 4, 2)
			.texOffs(0, 23).addBox(-3, -3, 8, 6, 4, 1)
			.texOffs(40, 0).addBox(-3, -2, -5, 6, 4, 5), PartPose.offset(0, 17, 0));
		body.addOrReplaceChild("key", CubeListBuilder.create()
			.texOffs(28, 28).addBox(-0.5f, -2, -0.5f, 1, 2, 1)
			.texOffs(44, 23).addBox(-3, -5, -0.5f, 2, 3, 1)
			.texOffs(44, 23).addBox(1, -5, -0.5f, 2, 3, 1)
			.texOffs(16, 28).addBox(-1, -4, -0.5f, 2, 2, 1), PartPose.offset(0, -4, 4));
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 14).addBox(-3, -3, -4, 6, 5, 4)
			.texOffs(32, 28).addBox(-3, -4, -5, 1, 1, 1)
			.texOffs(32, 28).addBox(2, -4, -5, 1, 1, 1)
			.texOffs(28, 28).addBox(-2, 2, -4, 1, 2, 1)
			.texOffs(28, 28).addBox(1, 2, -4, 1, 2, 1)
			.texOffs(0, 28).addBox(-3, -4, -4, 6, 1, 2)
			.texOffs(14, 23).addBox(-2, -2.5f, -5, 4, 4, 1)
			.texOffs(22, 28).addBox(-1, -1.5f, -6, 2, 2, 1), PartPose.offset(0, 17, -5));
		PartDefinition leg_r0 = root.addOrReplaceChild("leg_r0", CubeListBuilder.create()
			.texOffs(44, 14).addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offsetAndRotation(-3, 17, -3, 0, 2.5916f, 0));
		PartDefinition thigh_r0 = leg_r0.addOrReplaceChild("thigh_r0", CubeListBuilder.create()
			.texOffs(24, 23).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.611f));
		thigh_r0.addOrReplaceChild("shin_r0", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-1, -1, -1, 2, 11, 2)
			.texOffs(28, 28).addBox(-0.5f, 10, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(8, 0, 0, 0, 0, 0.35f));
		PartDefinition leg_r1 = root.addOrReplaceChild("leg_r1", CubeListBuilder.create()
			.texOffs(44, 14).addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offsetAndRotation(-3, 17, 1, 0, 3.1416f, 0));
		PartDefinition thigh_r1 = leg_r1.addOrReplaceChild("thigh_r1", CubeListBuilder.create()
			.texOffs(24, 23).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.611f));
		thigh_r1.addOrReplaceChild("shin_r1", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-1, -1, -1, 2, 11, 2)
			.texOffs(28, 28).addBox(-0.5f, 10, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(8, 0, 0, 0, 0, 0.35f));
		PartDefinition leg_r2 = root.addOrReplaceChild("leg_r2", CubeListBuilder.create()
			.texOffs(44, 14).addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offsetAndRotation(-3, 17, 5, 0, 3.6916f, 0));
		PartDefinition thigh_r2 = leg_r2.addOrReplaceChild("thigh_r2", CubeListBuilder.create()
			.texOffs(24, 23).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.611f));
		thigh_r2.addOrReplaceChild("shin_r2", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-1, -1, -1, 2, 11, 2)
			.texOffs(28, 28).addBox(-0.5f, 10, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(8, 0, 0, 0, 0, 0.35f));
		PartDefinition leg_l0 = root.addOrReplaceChild("leg_l0", CubeListBuilder.create()
			.texOffs(44, 14).addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offsetAndRotation(3, 17, -3, 0, 0.55f, 0));
		PartDefinition thigh_l0 = leg_l0.addOrReplaceChild("thigh_l0", CubeListBuilder.create()
			.texOffs(24, 23).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.611f));
		thigh_l0.addOrReplaceChild("shin_l0", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-1, -1, -1, 2, 11, 2)
			.texOffs(28, 28).addBox(-0.5f, 10, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(8, 0, 0, 0, 0, 0.35f));
		PartDefinition leg_l1 = root.addOrReplaceChild("leg_l1", CubeListBuilder.create()
			.texOffs(44, 14).addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offset(3, 17, 1));
		PartDefinition thigh_l1 = leg_l1.addOrReplaceChild("thigh_l1", CubeListBuilder.create()
			.texOffs(24, 23).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.611f));
		thigh_l1.addOrReplaceChild("shin_l1", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-1, -1, -1, 2, 11, 2)
			.texOffs(28, 28).addBox(-0.5f, 10, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(8, 0, 0, 0, 0, 0.35f));
		PartDefinition leg_l2 = root.addOrReplaceChild("leg_l2", CubeListBuilder.create()
			.texOffs(44, 14).addBox(-1, -1.5f, -1.5f, 2, 3, 3), PartPose.offsetAndRotation(3, 17, 5, 0, -0.55f, 0));
		PartDefinition thigh_l2 = leg_l2.addOrReplaceChild("thigh_l2", CubeListBuilder.create()
			.texOffs(24, 23).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.611f));
		thigh_l2.addOrReplaceChild("shin_l2", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-1, -1, -1, 2, 11, 2)
			.texOffs(28, 28).addBox(-0.5f, 10, -0.5f, 1, 2, 1), PartPose.offsetAndRotation(8, 0, 0, 0, 0, 0.35f));
		return LayerDefinition.create(mesh, 64, 64);
	}

	private static LayerDefinition drummer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("right_leg", CubeListBuilder.create()
			.texOffs(0, 47).addBox(-2, -1, -2, 4, 4, 4)
			.texOffs(8, 55).addBox(-1.5f, 3, -1.5f, 3, 2, 3)
			.texOffs(32, 47).addBox(-2, 5, -3, 4, 1, 5), PartPose.offset(-3, 18, 0));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create()
			.texOffs(0, 47).addBox(-2, -1, -2, 4, 4, 4)
			.texOffs(8, 55).addBox(-1.5f, 3, -1.5f, 3, 2, 3)
			.texOffs(32, 47).addBox(-2, 5, -3, 4, 1, 5), PartPose.offset(3, 18, 0));
		root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 28).addBox(-4, -16, -4, 8, 2, 8)
			.texOffs(24, 16).addBox(-6, -14, -4, 12, 2, 8)
			.texOffs(0, 0).addBox(-8, -12, -4, 16, 8, 8)
			.texOffs(24, 16).addBox(-6, -4, -4, 12, 2, 8)
			.texOffs(0, 28).addBox(-4, -2, -4, 8, 2, 8)
			.texOffs(30, 38).addBox(-6, -12, -5, 12, 8, 1)
			.texOffs(0, 61).addBox(-4, -14, -5, 8, 2, 1)
			.texOffs(0, 61).addBox(-4, -4, -5, 8, 2, 1), PartPose.offset(0, 18, 0));
		PartDefinition halo = root.addOrReplaceChild("halo", CubeListBuilder.create()
			.texOffs(38, 55).addBox(-1, -1, -1, 2, 2, 2), PartPose.offset(0, 7, 5));
		halo.addOrReplaceChild("small0", CubeListBuilder.create()
			.texOffs(50, 47).addBox(-2, -16, -1, 4, 4, 2)
			.texOffs(54, 55).addBox(-1.5f, -15.5f, -2, 3, 3, 1)
			.texOffs(28, 47).addBox(-0.5f, -12, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -1.2566f));
		halo.addOrReplaceChild("small1", CubeListBuilder.create()
			.texOffs(50, 47).addBox(-2, -16, -1, 4, 4, 2)
			.texOffs(54, 55).addBox(-1.5f, -15.5f, -2, 3, 3, 1)
			.texOffs(28, 47).addBox(-0.5f, -12, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, -0.6283f));
		halo.addOrReplaceChild("small2", CubeListBuilder.create()
			.texOffs(50, 47).addBox(-2, -16, -1, 4, 4, 2)
			.texOffs(54, 55).addBox(-1.5f, -15.5f, -2, 3, 3, 1)
			.texOffs(28, 47).addBox(-0.5f, -12, -0.5f, 1, 6, 1), PartPose.offset(0, 0, 0));
		halo.addOrReplaceChild("small3", CubeListBuilder.create()
			.texOffs(50, 47).addBox(-2, -16, -1, 4, 4, 2)
			.texOffs(54, 55).addBox(-1.5f, -15.5f, -2, 3, 3, 1)
			.texOffs(28, 47).addBox(-0.5f, -12, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0.6283f));
		halo.addOrReplaceChild("small4", CubeListBuilder.create()
			.texOffs(50, 47).addBox(-2, -16, -1, 4, 4, 2)
			.texOffs(54, 55).addBox(-1.5f, -15.5f, -2, 3, 3, 1)
			.texOffs(28, 47).addBox(-0.5f, -12, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 1.2566f));
		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-3, -6, -3, 6, 6, 6)
			.texOffs(0, 38).addBox(-4, -6, -3.5f, 8, 2, 7)
			.texOffs(30, 55).addBox(-1, -9, -1, 2, 3, 2)
			.texOffs(20, 55).addBox(-2, -4.5f, -4, 4, 4, 1)
			.texOffs(18, 61).addBox(-1, -3.5f, -5, 2, 2, 1), PartPose.offset(0, 2, 0));
		root.addOrReplaceChild("right_arm", CubeListBuilder.create()
			.texOffs(16, 47).addBox(-1.5f, -1.5f, -1.5f, 3, 5, 3)
			.texOffs(0, 55).addBox(-1, 3, -1, 2, 4, 2)
			.texOffs(32, 28).addBox(-0.5f, 5.5f, -8, 1, 1, 9)
			.texOffs(46, 55).addBox(-1, 5, -10, 2, 2, 2), PartPose.offset(-9, 8, 0));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
			.texOffs(16, 47).addBox(-1.5f, -1.5f, -1.5f, 3, 5, 3)
			.texOffs(0, 55).addBox(-1, 3, -1, 2, 4, 2)
			.texOffs(32, 28).addBox(-0.5f, 5.5f, -8, 1, 1, 9)
			.texOffs(46, 55).addBox(-1, 5, -10, 2, 2, 2), PartPose.offset(9, 8, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}
}
