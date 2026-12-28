package amaguri.karakuri.opsclient.mixin;

import amaguri.karakuri.hideout.HideoutInit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 操り椅子の本人を座らせ、糸を操る手つきをつける。
 * 様子はサーバーが首の角度で伝える（10=ふだん、-20=技、45=倒れた）。途中の角度はそのまま移り変わりになる。
 */
@Mixin(PlayerModel.class)
abstract class OperatorPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void karakuri$sit(AvatarRenderState state, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Entity e = mc.level.getEntity(state.id);
		if (e == null || !HideoutInit.seated(e)) return;
		PlayerModel m = (PlayerModel) (Object) this;
		float t = state.ageInTicks + state.id * 37;
		float busy = Math.max(0f, Math.min(1f, (10f - state.xRot) / 30f));
		float down = Math.max(0f, Math.min(1f, (state.xRot - 10f) / 35f));
		float awake = 1f - down;

		m.rightLeg.xRot = -1.41f;
		m.rightLeg.yRot = 0.31f;
		m.rightLeg.zRot = 0.08f;
		m.leftLeg.xRot = -1.41f;
		m.leftLeg.yRot = -0.31f;
		m.leftLeg.zRot = -0.08f;

		// 両手は逆の拍で糸車の上をゆっくり。技の時は大きく素早く
		float slow = (float) Math.sin(t * 0.09f) * 0.12f;
		float fast = (float) Math.sin(t * 0.8f) * 0.55f;
		float wave = slow * (1 - busy) + fast * busy;
		float lift = -0.95f - 0.85f * busy;
		m.rightArm.xRot = (lift + wave) * awake - 0.15f * down;
		m.leftArm.xRot = (lift - wave) * awake - 0.15f * down;
		m.rightArm.yRot = (-0.12f + slow * 0.5f) * awake;
		m.leftArm.yRot = (0.12f + slow * 0.5f) * awake;
		m.rightArm.zRot = 0.08f + 0.35f * busy + 0.1f * down;
		m.leftArm.zRot = -0.08f - 0.35f * busy - 0.1f * down;

		m.head.yRot = (float) Math.sin(t * 0.031f) * 0.16f * awake;
		m.head.xRot = (0.16f + (float) Math.sin(t * 0.047f) * 0.05f) * awake + 0.85f * down;
		m.head.zRot = 0.18f * down;

		// うなだれる: 腰を動かさず上体だけ前へ
		m.body.yRot = 0;
		m.body.xRot = 0.3f * down;
		float forward = -3.5f * down;
		m.body.z += forward;
		m.head.z += forward;
		m.rightArm.z += forward;
		m.leftArm.z += forward;
		m.body.y += 0.5f * down;
		m.head.y += 0.8f * down;
		m.rightArm.y += 0.8f * down;
		m.leftArm.y += 0.8f * down;
	}
}
