package amaguri.karakuri.lootclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.loot.CrateBreakPayload;
import amaguri.karakuri.loot.LootInit;
import amaguri.karakuri.loot.LootPickupPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** 担当: loot の描画・知らせ・破片・箱の揺れ。 */
public final class LootClientInit {
	private static ClientLevel lastLevel;

	private LootClientInit() {}

	public static void init() {
		EntityRendererRegistry.register(LootInit.ORB, OrbRenderer::new);
		LootInit.clientAnimate = Wobble::start;
		ClientPlayNetworking.registerGlobalReceiver(LootPickupPayload.TYPE, (p, c) -> LootHud.add(p));
		ClientPlayNetworking.registerGlobalReceiver(CrateBreakPayload.TYPE, (p, c) -> BreakFx.burst(p));
		ClientTickEvents.END_CLIENT_TICK.register(LootClientInit::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(LootClientInit::clear));
		LevelRenderEvents.COLLECT_SUBMITS.register(BreakFx::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("loot_hud"), new LootHud());
	}

	private static void tick(Minecraft mc) {
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			clear();
		}
		if (mc.level == null || mc.isPaused()) return;
		Wobble.tick(mc.level);
		BreakFx.tick(mc);
	}

	private static void clear() {
		Wobble.clear();
		BreakFx.clear();
		LootHud.clear();
	}
}
