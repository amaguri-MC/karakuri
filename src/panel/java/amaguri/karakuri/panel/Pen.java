package amaguri.karakuri.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 手帳の描画部品。色はすべて ARGB。 */
final class Pen {
	static final int PAPER = 0xFFEDE3C8;
	static final int SHADE = 0xFFD9C9A0;
	static final int INK = 0xFF2E2216;
	static final int SOFT = 0xFF705C40;
	static final int BRASS = 0xFFB8913E;
	static final int BRASS_LIGHT = 0xFFE6CA7E;
	static final int BRASS_DARK = 0xFF6E531F;
	static final int LEATHER = 0xFF4A2F22;
	static final int LEATHER_DARK = 0xFF24150D;
	static final int RED = 0xFF9E3428;

	private Pen() {}

	static Font font() {
		return Minecraft.getInstance().font;
	}

	/** maxW に収まるよう縮めて書く。 */
	static void fit(GuiGraphicsExtractor g, String s, float x, float y, float maxW, float scale, int color) {
		float sc = Math.min(scale, maxW / Math.max(1, font().width(s)));
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(sc, sc);
		g.text(font(), s, 0, 0, color, false);
		g.pose().popMatrix();
	}

	static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int dx = (int) Math.sqrt(r * r + r - dy * dy);
			g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
		}
	}

	/** 真鍮の小さな歯車。 */
	static void cog(GuiGraphicsExtractor g, int cx, int cy, int r, double angle, int color) {
		for (int i = 0; i < 8; i++) {
			double a = angle + Math.PI * i / 4;
			int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
			g.fill(x - 1, y - 1, x + 2, y + 2, color);
		}
		disc(g, cx, cy, r - 1, color);
		disc(g, cx, cy, Math.max(1, r / 3), LEATHER_DARK);
	}

	/** 開いた手帳。革の表紙、左右の紙、綴じ目の真鍮の輪。 */
	static void book(GuiGraphicsExtractor g, int x, int y, int w, int h, int spine) {
		g.fill(x + 3, y, x + w - 3, y + h, LEATHER_DARK);
		g.fill(x, y + 3, x + w, y + h - 3, LEATHER_DARK);
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, LEATHER);
		page(g, x + 4, y + 4, spine - x - 6, h - 8);
		page(g, spine + 2, y + 4, x + w - spine - 6, h - 8);
		for (int ry = y + 16; ry < y + h - 12; ry += 26) {
			g.fill(spine - 5, ry, spine + 5, ry + 4, BRASS_DARK);
			g.fill(spine - 5, ry + 1, spine + 5, ry + 2, BRASS_LIGHT);
		}
		cog(g, x + 5, y + 5, 4, 0.2, BRASS);
		cog(g, x + w - 6, y + 5, 4, 0.6, BRASS);
		cog(g, x + 5, y + h - 6, 4, 0.6, BRASS);
		cog(g, x + w - 6, y + h - 6, 4, 0.2, BRASS);
	}

	private static void page(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, SHADE);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 2, PAPER);
	}
}
