package amaguri.karakuri.ui;

import amaguri.karakuri.GearType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;

/** 紙と真鍮の見た目の部品。色はすべてARGB。 */
final class Draw {
	static final int PAPER = 0xFFEADFC2;
	static final int PAPER_DARK = 0xFFD6C59C;
	static final int INK = 0xFF2E2216;
	static final int INK_SOFT = 0xFF6B573D;
	static final int BRASS = 0xFFB8913E;
	static final int BRASS_LIGHT = 0xFFE2C373;
	static final int BRASS_DARK = 0xFF6E531F;
	static final int WOOD = 0xFF4A3424;
	static final int WOOD_DARK = 0xFF2A1C12;
	static final int RED = 0xFFA8362A;
	static final int WHITE = 0xFFF8F1DE;

	private Draw() {}

	static int darken(int argb, float f) {
		int r = (int) ((argb >> 16 & 255) * f);
		int g = (int) ((argb >> 8 & 255) * f);
		int b = (int) ((argb & 255) * f);
		return argb & 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** 紙の札。真鍮の細い枠と四隅の鋲。 */
	static void paper(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, WOOD_DARK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BRASS);
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, PAPER);
		rivet(g, x + 1, y + 1);
		rivet(g, x + w - 3, y + 1);
		rivet(g, x + 1, y + h - 3);
		rivet(g, x + w - 3, y + h - 3);
	}

	private static void rivet(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + 2, y + 2, BRASS_DARK);
		g.fill(x, y, x + 1, y + 1, BRASS_LIGHT);
	}

	static void text(GuiGraphicsExtractor g, String s, float x, float y, float scale, int color, boolean shadow) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(Minecraft.getInstance().font, s, 0, 0, color, shadow);
		g.pose().popMatrix();
	}

	/** 縁取り文字（x,y は左上）。 */
	static void outlined(GuiGraphicsExtractor g, String s, float x, float y, float scale, int color) {
		Font font = Minecraft.getInstance().font;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (dx != 0 || dy != 0) g.text(font, s, dx, dy, WOOD_DARK, false);
			}
		}
		g.text(font, s, 0, 0, color, false);
		g.pose().popMatrix();
	}

	/** maxW に収まる倍率（max まで）。 */
	static float fit(String s, float maxW, float max) {
		return Math.min(max, maxW / Math.max(1, Minecraft.getInstance().font.width(s)));
	}

	static void centered(GuiGraphicsExtractor g, String s, float cx, float y, float maxW, float scale, int color) {
		float sc = fit(s, maxW, scale);
		text(g, s, cx - Minecraft.getInstance().font.width(s) * sc / 2f, y, sc, color, false);
	}

	/** 折り返して最大 maxLines 行。次の行の y を返す。 */
	static int wrapped(GuiGraphicsExtractor g, String s, int x, int y, int w, int maxLines, int color) {
		Font font = Minecraft.getInstance().font;
		var lines = font.split(Component.literal(s), Math.max(8, w));
		for (int i = 0; i < lines.size() && i < maxLines; i++) {
			g.text(font, lines.get(i), x, y, color, false);
			y += 10;
		}
		return y;
	}

	static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int dx = (int) Math.sqrt(r * r + r - dy * dy);
			g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
		}
	}

	private static void dot(GuiGraphicsExtractor g, double x, double y, int size, int color) {
		int px = (int) Math.round(x - size / 2.0 + 0.5), py = (int) Math.round(y - size / 2.0 + 0.5);
		g.fill(px, py, px + size, py + size, color);
	}

	/** 歯車1枚。angle はラジアン。 */
	static void wheel(GuiGraphicsExtractor g, int cx, int cy, int r, float angle, int color) {
		int teeth = r >= 14 ? 12 : 8;
		int tooth = Math.max(1, r / 6);
		int dark = darken(color, 0.55f);
		for (int i = 0; i < teeth; i++) {
			double t = angle + Math.PI * 2 * i / teeth;
			dot(g, cx + Math.cos(t) * r, cy + Math.sin(t) * r, tooth * 2, color);
		}
		disc(g, cx, cy, r, color);
		disc(g, cx, cy, Math.max(1, r * 2 / 3), darken(color, 0.78f));
		for (int i = 0; i < 4; i++) {
			double t = angle + Math.PI / 2 * i;
			for (int d = 1; d < r - 1; d++) dot(g, cx + Math.cos(t) * d, cy + Math.sin(t) * d, 2, color);
		}
		disc(g, cx, cy, Math.max(1, r / 4), dark);
	}

	/** 盤の上の歯車（cw×ch マス）。 */
	static void gearPlate(GuiGraphicsExtractor g, GearType kind, int x, int y, int cw, int ch, int cell, float angle) {
		// 合わせ歯車は、片方の輪をもう一つの色にする
		int c = kind.color.argb, c2 = kind.second == null ? c : kind.second.argb;
		int w = cw * cell, h = ch * cell;
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, darken(c, 0.35f));
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, darken(c, 0.5f));
		int r = Math.max(4, cell * 3 / 8);
		if (cw == 2 && ch == 2) {
			wheel(g, x + cell, y + cell, r * 2, angle * 0.5f, c);
		} else {
			wheel(g, x + cell / 2, y + cell / 2, r, angle, c);
			if (cw == 2) wheel(g, x + cell * 3 / 2, y + cell / 2, r, -angle + 0.39f, c2);
			if (ch == 2) wheel(g, x + cell / 2, y + cell * 3 / 2, r, -angle + 0.39f, c2);
		}
	}

	static float spin() {
		return (System.currentTimeMillis() % 12566L) / 2000f;
	}

	static void sound(SoundEvent s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	static void sound(Holder<SoundEvent> s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}
}
