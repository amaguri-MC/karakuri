package amaguri.karakuri.view.mixin;

import amaguri.karakuri.bossclient.Cinema;
import amaguri.karakuri.view.ViewCam;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 肩越しカメラ。位置は視錐台を作る前に差し替えるので、カメラの後ろへ回った所でも生き物が間引かれない。
 * fx の揺れ（update の末尾）はこの後に掛かる。
 */
@Mixin(value = Camera.class, priority = 900)
abstract class CameraMixin {
	@Shadow private float xRot;
	@Shadow private float yRot;
	@Shadow private float eyeHeight;
	@Shadow private float eyeHeightOld;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("RETURN"))
	private void karakuri$shoulder(float partial, CallbackInfo ci) {
		double[] cinema = Cinema.camera(partial);
		if (cinema != null) {
			setRotation((float) cinema[3], (float) cinema[4]);
			setPosition(new Vec3(cinema[0], cinema[1], cinema[2]));
			return;
		}
		if (!ViewCam.active()) return;
		Vec3 at = ViewCam.place(partial, Mth.lerp(partial, eyeHeightOld, eyeHeight), yRot, xRot);
		// 不意打ちの間だけ、視点とは別の向きから見る
		if (ViewCam.turned()) setRotation(ViewCam.yaw(), ViewCam.pitch());
		setPosition(at);
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void karakuri$fov(float partial, CallbackInfoReturnable<Float> cir) {
		if (ViewCam.active() && !Cinema.active()) cir.setReturnValue(ViewCam.fov(cir.getReturnValueF()));
	}
}
