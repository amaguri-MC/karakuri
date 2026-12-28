package amaguri.karakuri.ui;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.fx.StrikeFx;
import amaguri.karakuri.weapon.StrikeRules;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 照準の下の印。幕引きは、左右から寄る二本の拍子木が重なった時が拍。打出は、当てるほど並ぶ熱。 */
final class StrikeMark {
	private static final int SHADE = 0x90000000, PAPER = 0xFFF8F1DE, GOLD = 0xFFFFD040, HOT = 0xFFFF6A38;

	private StrikeMark() {}

	private static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, SHADE);
		g.fill(x, y, x + w, y + h, color);
	}

	static void draw(GuiGraphicsExtractor g, int cx, int cy, Weapon w, float partial) {
		int y = cy + 19;
		if (w == Weapon.UCHIDE) {
			int heat = StrikeFx.heat();
			if (heat == 0) return;
			for (int i = 0; i < StrikeRules.HEAT_MAX; i++) {
				// まん中へ向かって高くなる山
				int h = 3 + Math.min(i, StrikeRules.HEAT_MAX - 1 - i);
				bar(g, cx - 14 + i * 5, y + 5 - h, 3, h, i >= heat ? 0xFF5A4C40 : heat >= StrikeRules.HEAT_MAX ? HOT : GOLD);
			}
			return;
		}
		if (w != Weapon.MAKUHIKI) return;
		double left = StrikeFx.untilBeat(partial);
		int level = StrikeFx.beats();
		if (!Double.isNaN(left)) {
			boolean now = left <= StrikeRules.BEAT_EARLY && left >= -StrikeRules.BEAT_LATE;
			int away = (int) Math.round(Math.max(0, left) * 1.6);
			int color = now ? GOLD : PAPER;
			bar(g, cx - 4 - away, y - 3, 3, 9, color);
			bar(g, cx + 1 + away, y - 3, 3, 9, color);
			if (now) {
				g.fill(cx - 8, y + 1, cx - 5, y + 2, GOLD);
				g.fill(cx + 5, y + 1, cx + 8, y + 2, GOLD);
			}
		}
		for (int i = 0; i < level; i++) bar(g, cx - level * 3 + i * 6 + 1, y + 10, 4, 3, level >= StrikeRules.BEAT_MAX ? HOT : GOLD);
	}
}
