package amaguri.karakuri.view.mixin;

import amaguri.karakuri.view.AimRay;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 触る対象を、目の正面ではなく画面中央の物にする。 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "pick", at = @At("RETURN"))
	private void karakuri$pick(float partial, CallbackInfo ci) {
		AimRay.pick((Minecraft) (Object) this);
	}
}
