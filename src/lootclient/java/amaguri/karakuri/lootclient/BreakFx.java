package amaguri.karakuri.lootclient;

import amaguri.karakuri.loot.CrateBreakPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 壊れた箱の板と歯車が飛び散って弾む。 */
final class BreakFx {
	private static final int MAX = 120;
	private static final int LIFE = 36;

	private static final class Piece {
		Mesh.Quad[] mesh;
		Vec3 pos, old, vel;
		float yaw, pitch, oldPitch, spin;
		int age;
	}

	private static final Deque<Piece> PIECES = new ArrayDeque<>();

	private BreakFx() {}

	static void burst(CrateBreakPayload payload) {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		BlockPos pos = payload.pos();
		int planks = payload.tall() ? 14 : 9;
		int gears = payload.tall() ? 6 : 4;
		for (int i = 0; i < planks + gears; i++) {
			Piece p = new Piece();
			p.mesh = i < planks ? OrbMeshes.PLANK : OrbMeshes.COG;
			p.pos = new Vec3(pos.getX() + r.nextDouble(0.2, 0.8), pos.getY() + r.nextDouble(0.2, payload.tall() ? 1.7 : 0.8),
				pos.getZ() + r.nextDouble(0.2, 0.8));
			p.old = p.pos;
			p.vel = new Vec3(r.nextDouble(-0.18, 0.18), r.nextDouble(0.08, 0.38), r.nextDouble(-0.18, 0.18));
			p.yaw = r.nextFloat(0, 360);
			p.spin = r.nextFloat(-35, 35);
			PIECES.addLast(p);
		}
		while (PIECES.size() > MAX) PIECES.pollFirst();
	}

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		PIECES.removeIf(p -> {
			p.old = p.pos;
			p.oldPitch = p.pitch;
			p.vel = p.vel.add(0, -0.04, 0).scale(0.97);
			Vec3 next = p.pos.add(p.vel);
			BlockHitResult hit = level.clip(new ClipContext(p.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() == HitResult.Type.MISS) {
				p.pos = next;
			} else {
				Vec3 n = hit.getDirection().getUnitVec3();
				double into = p.vel.dot(n);
				if (into < -0.15) level.playLocalSound(p.pos.x, p.pos.y, p.pos.z, SoundEvents.BAMBOO_HIT, SoundSource.BLOCKS, 0.2f, 1.4f, false);
				p.vel = p.vel.subtract(n.scale(into * 1.45)).scale(0.65);
				p.pos = hit.getLocation().add(n.scale(0.04));
				p.spin *= 0.55f;
			}
			p.pitch += p.spin;
			return ++p.age >= LIFE;
		});
	}

	static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (PIECES.isEmpty() || mc.level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		PoseStack pose = context.poseStack();
		for (Piece p : PIECES) {
			Vec3 at = p.old.lerp(p.pos, partial);
			float s = Math.min(1, (LIFE - p.age - partial) / 8f);
			if (s <= 0) continue;
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			pose.mulPose(Axis.YP.rotationDegrees(p.yaw));
			pose.mulPose(Axis.XP.rotationDegrees(p.oldPitch + (p.pitch - p.oldPitch) * partial));
			pose.scale(s, s, s);
			Mesh.submit(context.submitNodeCollector(), pose, p.mesh, LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(at)));
			pose.popPose();
		}
	}

	static void clear() {
		PIECES.clear();
	}
}
