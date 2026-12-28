package amaguri.karakuri.panel.mixin;

import amaguri.karakuri.panel.KeySwap;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 入れ替え中でも options.txt には元の割り当てを書く。 */
@Mixin(Options.class)
abstract class OptionsSaveMixin {
	@Unique
	private boolean karakuri$swapped;

	@Inject(method = "save", at = @At("HEAD"))
	private void karakuri$before(CallbackInfo ci) {
		karakuri$swapped = KeySwap.beforeSave();
	}

	@Inject(method = "save", at = @At("RETURN"))
	private void karakuri$after(CallbackInfo ci) {
		if (karakuri$swapped) KeySwap.afterSave();
		karakuri$swapped = false;
	}
}
