package amaguri.karakuri.hackclient;

import amaguri.karakuri.net.HackOpenPayload;
import amaguri.karakuri.net.HackStatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** 担当: hack の画面側。サーバーの合図でからくり錠の画面を開き、結果を伝える。 */
public final class HackClientInit {
	private HackClientInit() {}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(HackOpenPayload.TYPE, (p, c) -> Minecraft.getInstance().gui.setScreen(new HackScreen(p)));
		ClientPlayNetworking.registerGlobalReceiver(HackStatePayload.TYPE, (p, c) -> {
			if (Minecraft.getInstance().gui.screen() instanceof HackScreen s) s.finish(p.session(), p.state());
		});
	}
}
