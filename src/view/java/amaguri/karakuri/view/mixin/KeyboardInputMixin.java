package amaguri.karakuri.view.mixin;

import amaguri.karakuri.bossclient.Cinema;
import amaguri.karakuri.view.Finisher;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 不意打ちと親方のムービーの間は歩けない・跳べない。キーの状態そのものは変えないので、終わればそのまま動き出せる。 */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void karakuri$hold(CallbackInfo ci) {
		if (!Finisher.busy() && !Cinema.active()) return;
		keyPresses = Input.EMPTY;
		moveVector = Vec2.ZERO;
	}
}
