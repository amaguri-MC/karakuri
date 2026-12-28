package amaguri.karakuri.panel.mixin;

import amaguri.karakuri.panel.PanelInit;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** この MOD の次元では、Esc（と窓を離れた時）に手帳を開く。F3+Esc の「画面なしで止める」はそのまま。 */
@Mixin(Minecraft.class)
abstract class PauseMixin {
	@Inject(method = "pauseGame", at = @At("HEAD"), cancellable = true)
	private void karakuri$handbook(boolean quiet, CallbackInfo ci) {
		if (!quiet && PanelInit.pause((Minecraft) (Object) this)) ci.cancel();
	}
}
