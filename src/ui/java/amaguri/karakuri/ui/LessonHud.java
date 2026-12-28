package amaguri.karakuri.ui;

import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.LessonPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 稽古の指令書。画面の上側の紙1枚。達成すると判子が押される。 */
final class LessonHud implements HudElement {
	private static final long STAMP_MS = 180;

	private int seenIndex = -1;
	private boolean stamped;
	private long changedAt;
	private long stampedAt;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LessonPayload l = ClientState.lesson;
		if (mc.player == null || l.index() < 0) {
			seenIndex = -1;
			stamped = false;
			return;
		}
		if (mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) return;
		long now = System.currentTimeMillis();
		if (l.index() != seenIndex) {
			seenIndex = l.index();
			stamped = false;
			changedAt = now;
		}
		if (l.need() > 0 && l.done() >= l.need() && !stamped) {
			stamped = true;
			stampedAt = now;
			Draw.sound(SoundEvents.ANVIL_LAND, 1.8f);
		}

		Font font = mc.font;
		int w = Math.min(264, g.guiWidth() - 16);
		int lines = Math.max(1, Math.min(2, font.split(net.minecraft.network.chat.Component.literal(l.text()), w - 14).size()));
		int h = 33 + lines * 10;
		int x = (g.guiWidth() - w) / 2;
		// 新しい札は上から降りてくる
		int y = 4 - (int) (h * Math.max(0f, 1f - (now - changedAt) / 220f));
		Draw.paper(g, x, y, w, h);

		String no = "稽古 " + (l.index() + 1) + "/" + l.total();
		g.text(font, no, x + w - 7 - font.width(no), y + 6, Draw.INK_SOFT, false);
		Draw.text(g, l.title(), x + 8, y + 5, Draw.fit(l.title(), w - 24 - font.width(no), 1.25f), Draw.RED, false);
		Draw.wrapped(g, l.text(), x + 8, y + 18, w - 14, 2, Draw.INK);
		keys(g, font, l.keys(), x + 8, y + 19 + lines * 10, w - 16 - (l.need() > 1 ? l.need() * 9 : 0));

		// 回数のある課題は丸で数える
		if (l.need() > 1) {
			for (int i = 0; i < l.need(); i++) {
				int cx = x + w - 11 - (l.need() - 1 - i) * 9, cy = y + h - 8;
				Draw.disc(g, cx, cy, 3, Draw.BRASS_DARK);
				Draw.disc(g, cx, cy, 2, i < l.done() ? Draw.RED : Draw.PAPER_DARK);
			}
		}
		if (stamped) stamp(g, font, x + w - 30, y + h / 2 + 2, now - stampedAt);
	}

	/** 実際に割り当てられているキーを小さな札で並べる。 */
	private static void keys(GuiGraphicsExtractor g, Font font, String keys, int x, int y, int maxW) {
		if (keys.isEmpty()) return;
		String[] names = keys.split(",");
		String[] labels = new String[names.length];
		int total = 0;
		for (int i = 0; i < names.length; i++) {
			labels[i] = KeyMapping.createNameSupplier(names[i]).get().getString();
			total += font.width(labels[i]) + 9;
		}
		float scale = Math.min(1f, maxW / (float) Math.max(1, total));
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		int at = 0;
		for (String s : labels) {
			int cw = font.width(s) + 6;
			g.fill(at, 0, at + cw, 11, Draw.WOOD_DARK);
			g.fill(at + 1, 1, at + cw - 1, 9, Draw.WOOD);
			g.text(font, s, at + 3, 1, Draw.BRASS_LIGHT, false);
			at += cw + 3;
		}
		g.pose().popMatrix();
	}

	private static void stamp(GuiGraphicsExtractor g, Font font, int cx, int cy, long age) {
		float scale = 1.2f + 1.8f * Math.max(0f, 1f - age / (float) STAMP_MS);
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		g.pose().rotate(-0.22f);
		Draw.disc(g, 0, 0, 12, Draw.RED);
		Draw.disc(g, 0, 0, 10, Draw.PAPER);
		Draw.disc(g, 0, 0, 8, Draw.RED);
		g.text(font, "済", -font.width("済") / 2, -4, Draw.WHITE, false);
		g.pose().popMatrix();
	}
}
