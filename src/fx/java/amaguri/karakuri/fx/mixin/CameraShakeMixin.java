package amaguri.karakuri.fx.mixin;

import amaguri.karakuri.fx.Shake;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 画面の揺れ。照準（プレイヤーの向き）は変えずカメラだけを回す。3人称カメラの後に掛ける。 */
@Mixin(value = Camera.class, priority = 1100)
abstract class CameraShakeMixin {
	@Shadow private float xRot;
	@Shadow private float yRot;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "update", at = @At("TAIL"))
	private void karakuri$shake(DeltaTracker delta, CallbackInfo ci) {
		float[] o = Shake.offset();
		if (o != null) setRotation(yRot + o[0], xRot + o[1]);
	}
}
