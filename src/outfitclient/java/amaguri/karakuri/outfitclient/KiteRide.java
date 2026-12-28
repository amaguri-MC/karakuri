package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Tune;
import amaguri.karakuri.outfit.CraftMath;
import amaguri.karakuri.outfit.SkillMath;
import amaguri.karakuri.view.Anims;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** 凧乗りの操作。前後左右は視点の向き、ジャンプで昇り、しゃがみで降りる。速さを決めるだけなので、壁は抜けない。 */
public final class KiteRide {
	private static boolean was;

	private KiteRide() {}

	/** 乗っている間は速さを決めて true（ほかの移動技は休み）。MoveController が毎 tick 呼ぶ。 */
	public static boolean steer(Minecraft mc, LocalPlayer p) {
		int left = CraftFx.riding(p);
		if (left <= 0) {
			if (was) Anims.localStop(Anim.SKILL);
			was = false;
			return false;
		}
		was = true;
		Vec2 move = p.input.getMoveVector();
		double x = move.x, z = move.y, len = Math.max(1, Math.sqrt(x * x + z * z)), yaw = Math.toRadians(p.getYRot());
		double speed = SkillMath.rideSpeed(Tune.of(p)) / len, vx = (x * Math.cos(yaw) - z * Math.sin(yaw)) * speed, vz = (z * Math.cos(yaw) + x * Math.sin(yaw)) * speed;
		int age = CraftFx.rode(p);
		double vy = 0.02 * Math.sin(age * 0.16);
		if (mc.gui.screen() == null) {
			if (mc.options.keyJump.isDown()) vy = CraftMath.RIDE_CLIMB;
			if (mc.options.keyShift.isDown()) vy = -CraftMath.RIDE_CLIMB;
		}
		// 乗り始めはふわりと浮き、終わりぎわは沈む
		if (age < 8) vy = 0.27;
		else if (left < 10) vy = Math.min(vy, -0.06);
		if (vy > 0 && height(p) > SkillMath.rideCeiling(Tune.of(p))) vy = 0;
		// 突き飛ばされた勢いは少し残す
		double grip = p.hurtTime > 0 ? 0.08 : 0.28;
		Vec3 v = p.getDeltaMovement();
		p.setDeltaMovement(v.x + (vx - v.x) * grip, v.y + (vy - v.y) * 0.35, v.z + (vz - v.z) * grip);
		return true;
	}

	/** 足の下の床までの高さ。深い穴の上では大きな値（それ以上は昇れない）。 */
	private static double height(LocalPlayer p) {
		Vec3 from = p.position().add(0, 0.05, 0);
		var hit = p.level().clip(new ClipContext(from, from.add(0, -16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? 16 : from.y - hit.getLocation().y;
	}
}
