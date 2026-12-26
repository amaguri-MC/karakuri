package amaguri.karakuri.view.mixin;

import amaguri.karakuri.view.ViewCam;
import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 屋敷と飛行船では3人称固定。設定そのものは変えないので、外へ出れば元の視点に戻る。 */
@Mixin(Options.class)
abstract class OptionsMixin {
	@Inject(method = "getCameraType", at = @At("HEAD"), cancellable = true)
	private void karakuri$fixed(CallbackInfoReturnable<CameraType> cir) {
		if (ViewCam.active()) cir.setReturnValue(CameraType.THIRD_PERSON_BACK);
	}

	@Inject(method = "setCameraType", at = @At("HEAD"), cancellable = true)
	private void karakuri$noToggle(CameraType type, CallbackInfo ci) {
		if (ViewCam.active()) ci.cancel();
	}
}
