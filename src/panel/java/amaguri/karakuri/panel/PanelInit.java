package amaguri.karakuri.panel;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Realms;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** 担当: panel の入口。Escの密偵手帳と操作の設定。 */
public final class PanelInit {
	private PanelInit() {}

	public static void init() {
		PanelConfig.load();
		ClientTickEvents.START_CLIENT_TICK.register(PanelInit::tick);
		// 設定画面を開く時は、その場で元のキーに戻す（入れ替えた状態を割り当て直させない）
		ScreenEvents.BEFORE_INIT.register((mc, screen, w, h) -> {
			if (KeySwap.optionsScreen(screen)) KeySwap.suspend(mc);
		});
		// ダメージ数字は fx の描画を包んでオンオフする
		try {
			HudElementRegistry.replaceElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.FOOD_BAR, original -> (g, delta) -> {
				net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance();
				if (m.level == null || !amaguri.karakuri.Realms.ours(m.level)) original.extractRenderState(g, delta);
			});
			HudElementRegistry.replaceElement(Karakuri.id("damage_numbers"), original -> (g, delta) -> {
				if (PanelConfig.damageNumbers) original.extractRenderState(g, delta);
			});
		} catch (RuntimeException e) {
			Karakuri.LOGGER.warn("ダメージ数字の切り替えをつなげません", e);
		}
	}

	/** 画面に出すキーの名前。入れ替え中は入れ替え後のキーになる。 */
	public static String keyName(KeyMapping mapping) {
		return mapping.getTranslatedKeyMessage().getString();
	}

	private static void tick(Minecraft mc) {
		KeySwap.update(mc);
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || !Realms.ours(mc.level) || p.isCreative() || p.isSpectator()
			|| mc.gui.screen() != null || mc.gui.overlay() != null) return;
		// 持ち物画面は使わない（Eはクイック近接）
		while (mc.options.keyInventory.consumeClick()) {}
	}

	/** Esc を押した時、ゲームメニューの代わりに手帳を開く。開いたら true。 */
	public static boolean pause(Minecraft mc) {
		if (mc.player == null || mc.level == null || !Realms.ours(mc.level) || mc.gui.screen() != null || !mc.player.isAlive()) return false;
		mc.gui.setScreen(new HandbookScreen());
		return true;
	}
}
