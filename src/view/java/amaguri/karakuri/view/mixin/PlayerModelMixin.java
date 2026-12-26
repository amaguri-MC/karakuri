package amaguri.karakuri.view.mixin;

import amaguri.karakuri.view.Anims;
import amaguri.karakuri.view.PoseData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** バニラの姿勢が決まった後に、怪盗の姿勢へ置き換える。 */
@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void karakuri$pose(AvatarRenderState state, CallbackInfo ci) {
		PoseData pose = Anims.pose(state);
		if (pose != null) pose.apply((PlayerModel) (Object) this);
	}

	@Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
		at = @At("TAIL"))
	private void karakuri$wrist(AvatarRenderState state, HumanoidArm arm, PoseStack stack, CallbackInfo ci) {
		PoseData pose = Anims.pose(state);
		if (pose != null && arm == state.mainArm) pose.wrist(stack);
	}
}
