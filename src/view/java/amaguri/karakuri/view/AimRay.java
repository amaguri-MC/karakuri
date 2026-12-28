package amaguri.karakuri.view;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.net.AimPayload;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 画面中央から世界へ引く照準の線。 */
public final class AimRay {
	private static final double RANGE = 96;
	/** サーバーの Aim と同じ。視線からこれ以上外れた点は使われない。 */
	private static final double MIN_DOT = 0.66;
	private static boolean blocked;

	private AimRay() {}

	/** 照準が指す点。本人と仲間は素通りする。 */
	static Vec3 target(LocalPlayer p) {
		if (ViewCam.peek != 0) {
			// 撮影でカメラだけ横へ回している間は、目からまっすぐ狙う
			Vec3 eye = p.getEyePosition();
			return block(p, eye, eye.add(p.getLookAngle().scale(RANGE)));
		}
		Vec3 cam = ViewCam.position();
		double[] f = ViewCam.forward();
		Vec3 dir = new Vec3(f[0], f[1], f[2]);
		Vec3 eye = p.getEyePosition();
		double skip = CameraMath.skip(new double[] {cam.x, cam.y, cam.z}, new double[] {eye.x, eye.y, eye.z}, f);
		Vec3 from = cam.add(dir.scale(skip));
		// 低く回り込んで見上げている時は、線の始まりが天井の向こうになることがある
		if (block(p, eye, from).distanceToSqr(from) > 1.0e-4) return block(p, eye, eye.add(dir.scale(RANGE)));
		Vec3 to = cam.add(dir.scale(RANGE));
		Vec3 end = block(p, from, to);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, from, end, new AABB(from, end).inflate(1),
			e -> !(e instanceof Player) && e.isPickable(), from.distanceToSqr(end));
		if (hit != null) end = hit.getLocation();
		// 目のすぐ横を指す時は、目からの視線の先に直す
		Vec3 d = end.subtract(eye);
		if (d.lengthSqr() < 0.3 || d.normalize().dot(dir) < MIN_DOT) return block(p, eye, eye.add(dir.scale(RANGE)));
		return end;
	}

	private static Vec3 block(LocalPlayer p, Vec3 from, Vec3 to) {
		BlockHitResult hit = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
	}

	/** 毎tick、引き金より先に送る。 */
	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		blocked = false;
		if (p == null || !p.isAlive() || mc.isPaused() || !ViewCam.placed()) return;
		Vec3 at = target(p);
		if (ClientPlayNetworking.canSend(AimPayload.TYPE)) ClientPlayNetworking.send(new AimPayload(at.x, at.y, at.z));
		Weapon w = WeaponClientInit.held(p);
		if (w == null || w.slot == Weapon.Slot.MELEE) return;
		// 銃口は目の右前。壁ぎわでは目から撃つので、その時は目からの線で見る
		Vec3 eye = p.getEyePosition();
		Vec3 dir = at.subtract(eye).normalize();
		double[] r = CameraMath.right(Math.toDegrees(Math.atan2(-dir.x, dir.z)));
		Vec3 muzzle = eye.add(r[0] * 0.35, -0.3, r[2] * 0.35).add(dir.scale(0.5));
		if (block(p, eye, muzzle).distanceToSqr(muzzle) > 1.0e-4 || at.distanceToSqr(eye) < 4) muzzle = eye;
		Vec3 stop = block(p, muzzle, at);
		blocked = stop.distanceToSqr(at) > 0.36 && stop.distanceTo(muzzle) < w.range;
	}

	/** 触る・話すなどの対象も、画面中央の物にそろえる。 */
	public static void pick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || !ViewCam.placed()) return;
		Vec3 eye = p.getEyePosition();
		Vec3 dir = target(p).subtract(eye);
		if (dir.lengthSqr() < 1.0e-6) return;
		dir = dir.normalize();
		BlockHitResult block = p.level().clip(new ClipContext(eye, eye.add(dir.scale(p.blockInteractionRange())),
			ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
		double reach = p.entityInteractionRange();
		if (block.getType() != HitResult.Type.MISS) reach = Math.min(reach, block.getLocation().distanceTo(eye));
		Vec3 end = eye.add(dir.scale(reach));
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(1),
			(Entity e) -> !e.isSpectator() && e.isPickable(), reach * reach);
		mc.hitResult = hit != null ? hit : block;
		mc.crosshairPickEntity = hit != null ? hit.getEntity() : null;
	}

	/** 手前の物に当たる時だけ、照準に小さな×。照準そのものは WeaponHud が描く。 */
	static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!blocked || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		for (int pass = 0; pass < 2; pass++) {
			for (int i = -3; i <= 3; i++) {
				int grow = 1 - pass, color = pass == 0 ? 0x90000000 : 0xFFE8604A;
				g.fill(cx + i - grow, cy + i - grow, cx + i + 1 + grow, cy + i + 1 + grow, color);
				g.fill(cx + i - grow, cy - i - grow, cx + i + 1 + grow, cy - i + 1 + grow, color);
			}
		}
	}
}
