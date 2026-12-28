package amaguri.karakuri.hideout.mixin;

import amaguri.karakuri.hideout.HideoutInit;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 操り椅子の本人には当たり判定がない（狙えない・押せない）。 */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = {"isPickable()Z", "isPushable()Z"}, at = @At("HEAD"), cancellable = true)
	private void karakuri$seated(CallbackInfoReturnable<Boolean> cir) {
		if (HideoutInit.seated((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}
}
