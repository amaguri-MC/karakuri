package amaguri.karakuri.fx;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guardclient.GuardRenderer;
import amaguri.karakuri.guardclient.KindMeshes;
import amaguri.karakuri.guardclient.KindModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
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
	private static final int MAX = 110;
	private static final int LIFE = 50;
	private static final int SHRINK = 12;
	private static final class Piece {
		GuardKind kind;
		KindMeshes.Part part;
		Vec3 pos, old, vel;
		float yaw, pitch, roll, oldPitch, oldRoll, spinPitch, spinRoll, scale;
		int age;
	}

	private static final Deque<Piece> PIECES = new ArrayDeque<>();
	private static final Set<Integer> DONE = new HashSet<>();
	/** 盾の割れた人形。 */
	private static final Set<Integer> SHIELDED = new HashSet<>();
	private static final Map<GuardKind, ModelPart> ROOTS = new EnumMap<>(GuardKind.class);

	private Debris() {}

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		Set<Integer> present = new HashSet<>();
		for (Entity e : level.entitiesForRendering()) {
			// 親方の崩れ方は bossclient が描く
			if (!(e instanceof GuardEntity g) || g.isBoss()) continue;
			present.add(g.getId());
			if (g.isDeadOrDying() && DONE.add(g.getId())) burst(mc, g);
			if (g.kind() == GuardKind.SHIELD) {
				if (g.shield() > 0) SHIELDED.add(g.getId());
				else if (SHIELDED.remove(g.getId()) && g.isAlive()) shatter(mc, g);
			}
		}
		DONE.retainAll(present);
		SHIELDED.retainAll(present);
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

	/** 倒れた: 種類ごとの部品に分かれる。割れた盾は飛ばさない。 */
	private static void burst(Minecraft mc, GuardEntity g) {
		for (KindMeshes.Part part : KindMeshes.parts(g.kind())) {
			if (!part.name().equals("shield") || g.shield() > 0) throwPart(mc, g, part, 1);
		}
		float scale = g.getScale();
		Vec3 mid = g.position().add(0, g.getBbHeight() / 2, 0);
		Effects.flash(mid, 0.8f * scale, 0xFFC060, 160);
		Effects.sparks(mid, 14, 0.3, 0xFFC860);
		Effects.chips(mid, 12, 0x9A6B3C);
		mc.level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.25f, 1.6f, false);
		mc.level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 0.9f, 0.8f, false);
		mc.level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.7f, 0.6f, false);
	}

	/** 盾が割れた: 蓋が前へ跳ね飛び、板くずが散る。 */
	private static void shatter(Minecraft mc, GuardEntity g) {
		for (KindMeshes.Part part : KindMeshes.parts(g.kind())) if (part.name().equals("shield")) throwPart(mc, g, part, 1.6f);
		double yaw = Math.toRadians(g.yBodyRot);
		Vec3 at = g.position().add(-Math.sin(yaw) * 0.6, 0.8, Math.cos(yaw) * 0.6);
		Effects.flash(at, 0.9f, 0xFFE0A0, 160);
		Effects.sparks(at, 18, 0.4, 0xFFC860);
		Effects.chips(at, 16, 0xAA7442);
	}

	private static void throwPart(Minecraft mc, GuardEntity g, KindMeshes.Part part, float power) {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		float scale = g.getScale();
		double rad = Math.toRadians(g.yBodyRot);
		Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad)), front = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
		Vec3 away = g.position().subtract(mc.player.position()).multiply(1, 0, 1);
		away = away.lengthSqr() < 1.0e-4 ? Vec3.ZERO : away.normalize();
		Vec3 offset = right.scale(-part.x() / 16.0).add(0, (24 - part.y()) / 16.0, 0).add(front.scale(-part.z() / 16.0)).scale(scale);
		Piece p = new Piece();
		p.kind = g.kind();
		p.part = part;
		p.pos = g.position().add(offset);
		p.old = p.pos;
		p.vel = away.scale(0.16).add(offset.x * 0.3 + r.nextDouble(-0.12, 0.12), r.nextDouble(0.2, 0.45),
			offset.z * 0.3 + r.nextDouble(-0.12, 0.12)).scale(power);
		p.yaw = g.yBodyRot;
		p.spinPitch = r.nextFloat(-30, 30);
		p.spinRoll = r.nextFloat(-30, 30);
		p.scale = scale;
		Effects.push(PIECES, p, MAX);
	}

	static void submit(SubmitNodeCollector out, PoseStack pose, Vec3 cam, float partial) {
		if (PIECES.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		for (Piece p : PIECES) {
			Vec3 at = p.old.lerp(p.pos, partial);
			BlockPos block = BlockPos.containing(at);
			int light = LightCoordsUtil.pack(mc.level.getBrightness(LightLayer.BLOCK, block), mc.level.getBrightness(LightLayer.SKY, block));
			float s = p.scale * Math.min(1, (LIFE - p.age - partial) / SHRINK);
			if (s <= 0) continue;
			ModelPart model = ROOTS.computeIfAbsent(p.kind, k -> bake(mc, k)).getChild(p.part.name());
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			pose.mulPose(Axis.YP.rotationDegrees(180 - p.yaw));
			pose.mulPose(Axis.XP.rotationDegrees(p.oldPitch + (p.pitch - p.oldPitch) * partial));
			pose.mulPose(Axis.ZP.rotationDegrees(p.oldRoll + (p.roll - p.oldRoll) * partial));
			pose.scale(-s, -s, s);
			pose.translate(-p.part.x() / 16f, -p.part.y() / 16f, -p.part.z() / 16f);
			out.submitModelPart(model, pose, RenderTypes.entityCutout(GuardRenderer.texture(p.kind, 2)), light,
				OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}

	private static ModelPart bake(Minecraft mc, GuardKind kind) {
		ModelPart root = mc.getEntityModels().bakeLayer(KindModel.layer(kind));
		if (kind == GuardKind.SENTRY) {
			// 班長の飾りは普段は隠れている
			root.getChild("body").getChild("sash").visible = false;
			root.getChild("body").getChild("banner").visible = false;
		}
		return root;
	}

	static void clear() {
		PIECES.clear();
		DONE.clear();
		SHIELDED.clear();
		ROOTS.clear();
	}
}
