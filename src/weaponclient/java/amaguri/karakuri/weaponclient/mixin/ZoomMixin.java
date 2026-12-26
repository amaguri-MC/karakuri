package amaguri.karakuri.weaponclient.mixin;

import amaguri.karakuri.weaponclient.WeaponClientInit;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 長筒 遠雷の遠眼鏡。自分が覗いている間だけ視野を狭める。 */
@Mixin(AbstractClientPlayer.class)
abstract class ZoomMixin {
	@Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
	private void karakuri$zoom(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> cir) {
		if (firstPerson && (Object) this == net.minecraft.client.Minecraft.getInstance().player && WeaponClientInit.zooming()) {
			cir.setReturnValue(cir.getReturnValueF() * 0.3f);
		}
	}
}
