package amaguri.karakuri.view;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.AnimPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** 担当: view の入口。3人称カメラ・照準・全身の動き。 */
public final class ViewInit {
	private static KeyMapping shoulderKey;

	private ViewInit() {}

	public static void init() {
		shoulderKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.karakuri.shoulder", InputConstants.Type.KEYSYM, InputConstants.KEY_B, MoveClientInit.BOARD_KEY.getCategory()));
		ClientPlayNetworking.registerGlobalReceiver(AnimPayload.TYPE, (p, c) -> Anims.receive(p));
		// 不意打ちの間は、移動技や道具より先にキーを引き取る
		Identifier early = Karakuri.id("finisher");
		ClientTickEvents.START_CLIENT_TICK.addPhaseOrdering(early, Event.DEFAULT_PHASE);
		ClientTickEvents.START_CLIENT_TICK.register(early, Finisher::tick);
		// 照準は同じ tick の引き金（END）より先に届ける
		ClientTickEvents.START_CLIENT_TICK.register(AimRay::tick);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (shoulderKey.consumeClick()) if (ViewCam.active() && mc.gui.screen() == null) ViewCam.swapShoulder();
			ViewCam.tick(mc);
			Anims.tick(mc);
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("aim_blocked"), (g, delta) -> AimRay.draw(g));
	}
}
