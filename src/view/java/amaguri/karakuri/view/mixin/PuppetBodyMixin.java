package amaguri.karakuri.view.mixin;

import amaguri.karakuri.outfitclient.Puppets;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 人形で描く人は、スキンの体を描かない（完全に透明な時と同じ扱い）。重ね描きの段階で人形を描く。 */
@Mixin(LivingEntityRenderer.class)
abstract class PuppetBodyMixin {
	@Inject(method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
		at = @At("HEAD"), cancellable = true)
	private void karakuri$noSkin(LivingEntityRenderState state, boolean visible, boolean translucent, boolean glowing,
			CallbackInfoReturnable<RenderType> cir) {
		if (Puppets.hidesBody(state)) cir.setReturnValue(null);
	}
}
