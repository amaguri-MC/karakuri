package amaguri.karakuri.fx;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guardclient.GuardModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 倒れた人形が部品に分かれて飛び散り、床で弾んで消える（クライアントだけ）。 */
final class Debris {
	private static final int MAX = 60;
	private static final int LIFE = 50;
	private static final int SHRINK = 12;
	private static final Identifier TEXTURE = Karakuri.id("textures/entity/guard_spotted.png");

	/** 部品名と、模型の座標でのその部品の中心。 */
	private static final String[] NAMES = {"head", "body", "key", "left_arm", "right_arm", "left_leg", "right_leg"};
	private static final float[][] CENTERS = {{0, 3, 0}, {0, 11, 0}, {0, 11, 5.5f}, {5, 11, 0}, {-5, 11, 0}, {2, 19.5f, 0}, {-2, 19.5f, 0}};

	private static final class Piece {
		int part;
		Vec3 pos, old, vel;
		float yaw, pitch, roll, oldPitch, oldRoll, spinPitch, spinRoll, scale;
		int age;
	}

	private static final Deque<Piece> PIECES = new ArrayDeque<>();
	private static final Set<Integer> DONE = new HashSet<>();
	private static ModelPart root;

	private Debris() {}

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		Set<Integer> present = new HashSet<>();
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof GuardEntity g)) continue;
			present.add(g.getId());
			if (g.isDeadOrDying() && DONE.add(g.getId())) burst(mc, g);
		}
		DONE.retainAll(present);
		PIECES.removeIf(p -> {
			p.old = p.pos;
			p.oldPitch = p.pitch;
			p.oldRoll = p.roll;
			p.vel = p.vel.add(0, -0.045, 0).scale(0.98);
			Vec3 next = p.pos.add(p.vel);
			BlockHitResult hit = level.clip(new ClipContext(p.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() == HitResult.Type.MISS) {
				p.pos = next;
			} else {
				Vec3 n = hit.getDirection().getUnitVec3();
				double into = p.vel.dot(n);
				if (into < -0.12) level.playLocalSound(p.pos.x, p.pos.y, p.pos.z, SoundEvents.WOOD_HIT, SoundSource.HOSTILE,
					0.3f, 1.3f, false);
				p.vel = p.vel.subtract(n.scale(into * 1.45)).scale(0.72);
				p.pos = hit.getLocation().add(n.scale(0.08));
				p.spinPitch *= 0.6f;
				p.spinRoll *= 0.6f;
			}
			p.pitch += p.spinPitch;
			p.roll += p.spinRoll;
			return ++p.age >= LIFE;
		});
	}

	private static void burst(Minecraft mc, GuardEntity g) {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		float scale = g.getScale();
		float yaw = g.yBodyRot;
		double rad = Math.toRadians(yaw);
		Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad)), front = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
		Vec3 away = g.position().subtract(mc.player.position()).multiply(1, 0, 1);
		away = away.lengthSqr() < 1.0e-4 ? Vec3.ZERO : away.normalize();
		for (int i = 0; i < NAMES.length; i++) {
			float[] c = CENTERS[i];
			Vec3 offset = right.scale(-c[0] / 16.0).add(0, (24 - c[1]) / 16.0, 0).add(front.scale(-c[2] / 16.0)).scale(scale);
			Piece p = new Piece();
			p.part = i;
			p.pos = g.position().add(offset);
			p.old = p.pos;
			p.vel = away.scale(0.16).add(offset.x * 0.3 + r.nextDouble(-0.12, 0.12), r.nextDouble(0.2, 0.45),
				offset.z * 0.3 + r.nextDouble(-0.12, 0.12));
			p.yaw = yaw;
			p.spinPitch = r.nextFloat(-30, 30);
			p.spinRoll = r.nextFloat(-30, 30);
			p.scale = scale;
			Effects.push(PIECES, p, MAX);
		}
		Vec3 mid = g.position().add(0, g.getBbHeight() / 2, 0);
		Effects.flash(mid, 0.8f * scale, 0xFFC060, 160);
		Effects.sparks(mid, 14, 0.3, 0xFFC860);
		Effects.chips(mid, 12, 0x9A6B3C);
		mc.level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.25f, 1.6f, false);
		mc.level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 0.9f, 0.8f, false);
		mc.level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.7f, 0.6f, false);
	}

	static void submit(SubmitNodeCollector out, PoseStack pose, Vec3 cam, float partial) {
		if (PIECES.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (root == null) root = mc.getEntityModels().bakeLayer(GuardModel.LAYER);
		for (Piece p : PIECES) {
			Vec3 at = p.old.lerp(p.pos, partial);
			BlockPos block = BlockPos.containing(at);
			int light = LightCoordsUtil.pack(mc.level.getBrightness(LightLayer.BLOCK, block), mc.level.getBrightness(LightLayer.SKY, block));
			float s = p.scale * Math.min(1, (LIFE - p.age - partial) / SHRINK);
			if (s <= 0) continue;
			float[] c = CENTERS[p.part];
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			pose.mulPose(Axis.YP.rotationDegrees(180 - p.yaw));
			pose.mulPose(Axis.XP.rotationDegrees(p.oldPitch + (p.pitch - p.oldPitch) * partial));
			pose.mulPose(Axis.ZP.rotationDegrees(p.oldRoll + (p.roll - p.oldRoll) * partial));
			pose.scale(-s, -s, s);
			pose.translate(-c[0] / 16f, -c[1] / 16f, -c[2] / 16f);
			out.submitModelPart(root.getChild(NAMES[p.part]), pose, RenderTypes.entityCutout(TEXTURE), light,
				OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}

	static void clear() {
		PIECES.clear();
		DONE.clear();
		root = null;
	}
}
