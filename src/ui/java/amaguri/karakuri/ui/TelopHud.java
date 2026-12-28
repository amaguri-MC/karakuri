package amaguri.karakuri.ui;

import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.TelopPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** テロップを順に2秒ずつ。中央より上に出す。 */
final class TelopHud implements HudElement {
	private static final long SHOW_MS = 2000;
	private TelopPayload current;
	private long start;
	private net.minecraft.world.level.Level level;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			current = null;
			return;
		}
		// 場所が変わったら、出している途中の知らせは消す
		if (level != mc.level) {
			level = mc.level;
			current = null;
		}
		long now = System.currentTimeMillis();
		if (current != null && now - start >= SHOW_MS) current = null;
		if (current == null) {
			// 画面を開いている間は取り出さずに待つ
			if (mc.gui.screen() != null || amaguri.karakuri.bossclient.Cinema.active()) return;
			while (ClientState.TELOPS.size() > 5) ClientState.TELOPS.pollFirst();
			current = ClientState.TELOPS.pollFirst();
			if (current == null) return;
			start = now;
		}
		if (mc.gui.hud.isHidden() || amaguri.karakuri.bossclient.Cinema.active()) return;
		int color = switch (current.style()) {
			case 1 -> 0xFFF2CB55;
			case 2 -> 0xFFFF5340;
			default -> Draw.WHITE;
		};
		String s = current.text();
		float pop = 1f + 0.35f * Math.max(0f, 1f - (now - start) / 150f);
		float scale = Draw.fit(s, g.guiWidth() * 0.62f / pop, 2.2f) * pop;
		float x = g.guiWidth() / 2f - mc.font.width(s) * scale / 2f;
		float y = Math.max(58f, g.guiHeight() * 0.3f) - 4.5f * scale;
		Draw.outlined(g, s, x, y, scale, color);
	}
}
