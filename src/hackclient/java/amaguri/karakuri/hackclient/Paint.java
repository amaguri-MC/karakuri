package amaguri.karakuri.hackclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** 真鍮と硝子の部品を図形で描く。色はARGB。 */
final class Paint {
	static final int INK = 0xFF2E2216;
	static final int BRASS = 0xFFB8913E;
	static final int BRASS_LIGHT = 0xFFE9CD80;
	static final int BRASS_DARK = 0xFF6E531F;
	static final int COPPER = 0xFFB86A44;
	static final int STEEL = 0xFF8FA3A6;
	static final int WOOD = 0xFF4A3424;
	static final int WOOD_DARK = 0xFF241810;
	static final int CREAM = 0xFFF4E8C6;
	static final int RED = 0xFFE0503C;
	static final int GREEN = 0xFF7BD08A;

	private Paint() {}

	static int shade(int argb, float f) {
		int r = Math.min(255, (int) ((argb >> 16 & 255) * f));
		int g = Math.min(255, (int) ((argb >> 8 & 255) * f));
		int b = Math.min(255, (int) ((argb & 255) * f));
		return argb & 0xFF000000 | r << 16 | g << 8 | b;
	}

	static int alpha(int argb, double a) {
		return (int) (Math.max(0, Math.min(1, a)) * 255) << 24 | argb & 0xFFFFFF;
	}

	static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		g.text(Minecraft.getInstance().font, s, x, y, color, false);
	}

	static int width(String s) {
		return Minecraft.getInstance().font.width(s);
	}

	/** 中央寄せ。maxW に入らない時は縮める。 */
	static void centered(GuiGraphicsExtractor g, String s, float cx, float y, int maxW, int color) {
		int w = Math.max(1, width(s));
		float scale = Math.min(1f, (float) maxW / w);
		g.pose().pushMatrix();
		g.pose().translate(cx - w * scale / 2f, y);
		g.pose().scale(scale, scale);
		text(g, s, 0, 0, color);
		g.pose().popMatrix();
	}

	/** 面取りした真鍮枠の板。 */
	static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int inside) {
		g.fill(x + 1, y, x + w - 1, y + h, WOOD_DARK);
		g.fill(x, y + 1, x + w, y + h - 1, WOOD_DARK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BRASS);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, BRASS_LIGHT);
		g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, BRASS_DARK);
		g.fill(x + 3, y + 3, x + w - 3, y + h - 3, inside);
	}

	/** 硝子の映り込み。 */
	static void glare(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fillGradient(x, y, x + w, y + h / 3, 0x24FFFFFF, 0x04FFFFFF);
		g.fill(x, y, x + w, y + 1, 0x38FFFFFF);
	}

	static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int dx = (int) Math.sqrt(r * r + r - dy * dy);
			g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
		}
	}

	/** 歯車。回転は行列で掛けるので、なめらかに回る。 */
	static void gear(GuiGraphicsExtractor g, float cx, float cy, int r, float angle, int color) {
		int teeth = Math.max(6, r);
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		for (int i = 0; i < teeth; i++) {
			g.pose().pushMatrix();
			g.pose().rotate(angle + (float) (Math.PI * 2 * i / teeth));
			g.fill(r - 1, -1, r + 2, 1, color);
			g.pose().popMatrix();
		}
		disc(g, 0, 0, r, color);
		disc(g, 0, 0, Math.max(1, r - 2), shade(color, 0.62f));
		for (int i = 0; i < 2; i++) {
			g.pose().pushMatrix();
			g.pose().rotate(angle + (float) (Math.PI / 2 * i));
			g.fill(-r + 1, -1, r - 1, 1, color);
			g.pose().popMatrix();
		}
		disc(g, 0, 0, Math.max(1, r / 4), WOOD_DARK);
		g.fill(0, 0, 1, 1, BRASS_LIGHT);
		g.pose().popMatrix();
	}

	private static void dot(GuiGraphicsExtractor g, double x, double y, int color) {
		int px = (int) Math.floor(x), py = (int) Math.floor(y);
		g.fill(px, py, px + 2, py + 2, color);
	}

	/** 回る向きの矢印（clockwise=右回り）。 */
	static void turnArrow(GuiGraphicsExtractor g, int cx, int cy, int r, boolean clockwise, int color) {
		int sign = clockwise ? 1 : -1;
		for (int i = 0; i <= 14; i++) {
			double a = -Math.PI / 2 + sign * (i / 14.0) * Math.PI * 1.45;
			dot(g, cx + Math.cos(a) * r - 0.5, cy + Math.sin(a) * r - 0.5, color);
		}
		double end = -Math.PI / 2 + sign * Math.PI * 1.45;
		double ex = cx + Math.cos(end) * r, ey = cy + Math.sin(end) * r;
		// 進む向き（接線）
		double tx = -Math.sin(end) * sign, ty = Math.cos(end) * sign;
		for (int i = 0; i < 4; i++) {
			for (int j = -i; j <= i; j++) {
				dot(g, ex + tx * (3 - i) - ty * j * 0.8 - 0.5, ey + ty * (3 - i) + tx * j * 0.8 - 0.5, color);
			}
		}
	}

	static void sound(SoundEvent s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	static void sound(Holder<SoundEvent> s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}
}
