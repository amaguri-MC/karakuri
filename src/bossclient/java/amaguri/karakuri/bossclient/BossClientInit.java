package amaguri.karakuri.bossclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.boss.BossInit;
import amaguri.karakuri.boss.CinemaPayload;
import amaguri.karakuri.boss.ZonesPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

/** 担当: boss のクライアント入口。 */
public final class BossClientInit {
	private BossClientInit() {}

	public static void init() {
		EntityRendererRegistry.register(BossInit.TYPE, BossRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(ZonesPayload.TYPE, (p, c) -> BossFx.receive(p));
		ClientPlayNetworking.registerGlobalReceiver(CinemaPayload.TYPE, (p, c) -> Cinema.start(p));
		// 移動技や武器の入力より先に、ムービーの進みを決める
		var early = Karakuri.id("boss_early");
		ClientTickEvents.START_CLIENT_TICK.addPhaseOrdering(early, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
		ClientTickEvents.START_CLIENT_TICK.register(early, Cinema::tick);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			BossFx.tick(mc);
			BossHud.tick(mc);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(BossFx::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("boss_hud"), BossHud::draw);
		HudElementRegistry.addLast(Karakuri.id("boss_cinema"), Cinema::draw);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
			Cinema.clear();
			BossFx.clear();
		}));
	}
}
