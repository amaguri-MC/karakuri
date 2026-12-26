package amaguri.karakuri.view.mixin;

import amaguri.karakuri.view.Anims;
import amaguri.karakuri.view.PoseData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 姿勢を作って描画の材料に持たせ、全身の回転を描画の土台に掛ける。 */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("TAIL"))
	private void karakuri$pose(Avatar avatar, AvatarRenderState state, float partial, CallbackInfo ci) {
		if (avatar instanceof AbstractClientPlayer player) Anims.extract(player, state, partial);
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
		at = @At("TAIL"))
	private void karakuri$turn(AvatarRenderState state, PoseStack stack, float bodyRot, float scale, CallbackInfo ci) {
		PoseData pose = Anims.pose(state);
		if (pose != null) pose.turn(stack);
	}
}
