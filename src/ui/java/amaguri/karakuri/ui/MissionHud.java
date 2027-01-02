package amaguri.karakuri.ui;

import amaguri.karakuri.Alert;
import amaguri.karakuri.MissionType;
import amaguri.karakuri.bossclient.BossHud;
import amaguri.karakuri.bossclient.Cinema;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.MissionSyncPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 仕事中だけ出すHUD。画面中央には何も置かない。 */
final class MissionHud implements HudElement {
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		MissionSyncPayload m = ClientState.mission;
		if (mc.player == null) return;
		if (!m.active() || mc.gui.hud.isHidden() || Cinema.active()) return;
		if (!mc.getDebugOverlay().showDebugScreen()) order(g, mc.font, m);
		// 親方の札がある間は、上中央をゆずる
		if (!BossHud.showing()) alert(g, mc.font, m);
		if (m.seal() > 0) seal(g, mc.font, m);
		if (m.hasMarker()) marker(g, mc, m);
	}

	private void order(GuiGraphicsExtractor g, Font font, MissionSyncPayload m) {
		int w = Math.max(96, Math.min(BossHud.showing() ? 104 : 150, g.guiWidth() / 2 - 30));
		MissionType type = MissionType.byIndex(m.mission());
		String objective = m.objective().isEmpty() ? type.goal : m.objective();
		int lines = Math.max(1, Math.min(3, font.split(net.minecraft.network.chat.Component.literal(objective), w - 12).size()));
		int h = 20 + lines * 10 + (m.total() > 0 ? 12 : 2);
		Draw.paper(g, 4, 4, w, h);
		g.text(font, type.jaName, 10, 9, Draw.RED, false);
		g.fill(9, 19, 4 + w - 6, 20, Draw.BRASS);
		int y = Draw.wrapped(g, objective, 10, 23, w - 12, 3, Draw.INK);
		if (m.total() > 0) {
			String count = m.progress() + "/" + m.total();
			int barW = w - 18 - font.width(count);
			int fill = barW * Math.max(0, Math.min(m.progress(), m.total())) / m.total();
			g.fill(10, y + 1, 10 + barW, y + 7, Draw.WOOD);
			g.fill(10, y + 1, 10 + fill, y + 7, Draw.BRASS);
			g.text(font, count, 14 + barW, y, Draw.INK, false);
		}
	}

	private void alert(GuiGraphicsExtractor g, Font font, MissionSyncPayload m) {
		Alert[] all = Alert.values();
		Alert a = all[Math.max(0, Math.min(all.length - 1, m.alert()))];
		String label;
		float scale;
		int color;
		switch (a) {
			case ALARM -> { label = "警報"; scale = 2.2f; color = 0xFFFF4A38; }
			case SEARCH -> { label = "捜索中"; scale = 1.3f; color = 0xFFF0B040; }
			default -> { label = "平穏"; scale = 1f; color = Draw.WHITE; }
		}
		float cx = g.guiWidth() / 2f;
		Draw.outlined(g, label, cx - font.width(label) * scale / 2f, 6, scale, color);
		if (m.seconds() >= 0 && m.seal() != 2) {
			String s = "残り " + m.seconds() + "秒";
			Draw.outlined(g, s, cx - font.width(s) / 2f, 9 + 9 * scale, 1f, a == Alert.ALARM ? color : Draw.WHITE);
		}
	}

	/** 封鎖区域の札。中にいる間は赤い縁、封鎖が進むと残り秒を大きく出す。 */
	private static void seal(GuiGraphicsExtractor g, Font font, MissionSyncPayload m) {
		boolean hot = m.seal() == 2;
		int sw = g.guiWidth(), sh = g.guiHeight(), cx = sw / 2, y = 50;
		boolean blink = System.currentTimeMillis() / 300 % 2 == 0;
		int edge = hot ? blink ? 0xD0FF4A38 : 0x70FF4A38 : 0x60E0362A;
		g.fill(0, 0, sw, 2, edge);
		g.fill(0, sh - 2, sw, sh, edge);
		g.fill(0, 0, 2, sh, edge);
		g.fill(sw - 2, 0, sw, sh, edge);
		String title = hot ? "封鎖まで " + Math.max(0, m.seconds()) + "秒" : "封鎖区域";
		String note = hot ? "密書を奪うか、警報盤で止めろ" : "ここで警報が鳴ると 密書の封鎖が始まる";
		float scale = hot ? 1.6f : 1.2f;
		int w = Math.max((int) (font.width(title) * scale), font.width(note)) + 16;
		int h = (int) (9 * scale) + 17;
		g.fill(cx - w / 2, y, cx + w / 2, y + h, 0xD02A1010);
		// 上下の縞
		for (int x = 0; x < w; x += 8) {
			int to = Math.min(w, x + 4);
			g.fill(cx - w / 2 + x, y, cx - w / 2 + to, y + 2, Draw.RED);
			g.fill(cx - w / 2 + x, y + h - 2, cx - w / 2 + to, y + h, Draw.RED);
		}
		Draw.text(g, title, cx - font.width(title) * scale / 2f, y + 5, scale, hot ? 0xFFFFC840 : 0xFFFF7A60, false);
		g.text(font, note, cx - font.width(note) / 2, y + h - 11, Draw.WHITE, false);
	}

	/** 目標の方角を画面の端に出す（上=前、下=後ろ）。 */
	private void marker(GuiGraphicsExtractor g, Minecraft mc, MissionSyncPayload m) {
		double dx = m.mx() - mc.player.getX();
		double dy = m.my() - mc.player.getY();
		double dz = m.mz() - mc.player.getZ();
		double rel = Math.toRadians(Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot());
		double sin = Math.sin(rel), cos = Math.cos(rel);
		int sw = g.guiWidth(), sh = g.guiHeight();
		double cx = sw / 2.0, cy = sh / 2.0;
		// 左上の指令書と右下の道具に重ならない内側
		double left = 20, right = sw - 20, top = 68, bottom = sh - 90;
		double t = Double.MAX_VALUE;
		if (sin > 1e-6) t = Math.min(t, (right - cx) / sin);
		if (sin < -1e-6) t = Math.min(t, (left - cx) / sin);
		if (cos > 1e-6) t = Math.min(t, (top - cy) / -cos);
		if (cos < -1e-6) t = Math.min(t, (bottom - cy) / -cos);
		float x = (float) (cx + sin * t), y = (float) (cy - cos * t);
		arrow(g, x, y, sin, -cos, 3, Draw.WOOD_DARK);
		arrow(g, x, y, sin, -cos, 1, Draw.BRASS_LIGHT);
		String s = Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz)) + "m" + (dy > 3 ? " 上" : dy < -3 ? " 下" : "");
		int tw = mc.font.width(s);
		Draw.outlined(g, s, Math.max(2, Math.min(sw - tw - 2, x - tw / 2f)), y + 8, 1f, Draw.WHITE);
	}

	/** (ux,uy) を向く矢じり。小さい四角を並べて描く。 */
	private static void arrow(GuiGraphicsExtractor g, float x, float y, double ux, double uy, int size, int color) {
		for (int i = 0; i <= 7; i++) {
			for (int j = -i; j <= i; j++) {
				int px = (int) Math.round(x + ux * (4 - i) - uy * j * 0.7);
				int py = (int) Math.round(y + uy * (4 - i) + ux * j * 0.7);
				g.fill(px - size / 2, py - size / 2, px - size / 2 + size, py - size / 2 + size, color);
			}
		}
	}
}
