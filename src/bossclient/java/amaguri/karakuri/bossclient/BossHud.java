package amaguri.karakuri.bossclient;

import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.boss.BossKind;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 上中央の親方の札: 名前・体力（2か所の留め金が段階の境）・弱点3つ・ひざをついた印。 */
public final class BossHud {
	private static final int DARK = 0xFF2A1C12, BRASS = 0xFFB8913E, BRASS_LIGHT = 0xFFE2C373, PAPER = 0xFFF8F1DE, RED = 0xFFB8362A;

	private static BossEntity boss;
	private static float shown = 1;
	private static int lastPhase;
	private static long phaseAt;

	private BossHud() {}

	/** 親方の札を出しているか（ほかの表示が場所をゆずる）。 */
	public static boolean showing() {
		return boss != null && !Cinema.active();
	}

	static void tick(Minecraft mc) {
		BossEntity b = BossFx.find(mc);
		if (b != null && (b.state() == BossEntity.SLEEP || b.state() == BossEntity.WAKE || !b.isAlive() || b.distanceToSqr(mc.player) > 90 * 90)) b = null;
		if (b != boss) {
			shown = b == null ? 1 : b.getHealth() / b.lifeMax();
			lastPhase = b == null ? 0 : b.phase();
		}
		boss = b;
		if (b == null) return;
		float now = b.getHealth() / b.lifeMax();
		shown = now > shown ? now : shown + (now - shown) * 0.12f;
		if (b.phase() != lastPhase) {
			lastPhase = b.phase();
			phaseAt = System.currentTimeMillis();
		}
	}

	static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!showing() || mc.player == null || mc.gui.hud.isHidden()) return;
		Font font = mc.font;
		BossKind kind = boss.bossKind();
		int sw = g.guiWidth(), w = Math.max(130, Math.min(260, sw - 236)), x = (sw - w) / 2, y = 18;
		boolean down = boss.state() == BossEntity.KNEEL, blink = System.currentTimeMillis() / 160 % 2 == 0;
		String name = kind.jaName;
		text(g, font, name, x + 1, 5, 1.2f, PAPER);
		int nw = (int) (font.width(name) * 1.2f) + 6;
		if (nw + font.width(kind.title) * 0.8f < w - 2) text(g, font, kind.title, x + nw, 8, 0.8f, 0xFFC8B890);
		// 体力
		float now = boss.getHealth() / boss.lifeMax();
		int inner = w - 4;
		g.fill(x, y, x + w, y + 9, DARK);
		g.fill(x + 1, y + 1, x + w - 1, y + 8, BRASS);
		g.fill(x + 2, y + 2, x + w - 2, y + 7, 0xFF1A1410);
		g.fill(x + 2, y + 2, x + 2 + (int) (inner * shown), y + 7, 0xFFF0C860);
		boolean guard = boss.state() == BossEntity.SHIFT;
		int fill = guard ? 0xFF8A8A94 : down && blink ? 0xFFFFD860 : RED;
		g.fill(x + 2, y + 2, x + 2 + (int) Math.ceil(inner * now), y + 7, fill);
		g.fill(x + 2, y + 2, x + 2 + (int) Math.ceil(inner * now), y + 3, 0x50FFFFFF);
		for (int i = 0; i < 2; i++) {
			int at = x + 2 + (int) (inner * (i == 0 ? 0.66f : 0.33f));
			boolean past = boss.phase() > i;
			g.fill(at - 1, y - 2, at + 2, y + 11, DARK);
			g.fill(at, y - 1, at + 1, y + 10, past ? 0xFF6E531F : BRASS_LIGHT);
		}
		// 弱点の札
		int by = y + 13;
		for (int i = 0; i < 3; i++) {
			int bx = x + i * 15;
			float left = boss.weak(i);
			g.fill(bx, by, bx + 12, by + 7, DARK);
			if (left <= 0) {
				// 割れた印
				for (int k = 0; k < 5; k++) {
					g.fill(bx + 3 + k, by + 1 + k, bx + 4 + k, by + 2 + k, 0xFFE05040);
					g.fill(bx + 7 - k, by + 1 + k, bx + 8 - k, by + 2 + k, 0xFFE05040);
				}
			} else {
				g.fill(bx + 1, by + 1, bx + 11, by + 6, 0xFF4A3A28);
				g.fill(bx + 1, by + 1, bx + 1 + (int) Math.ceil(10 * left), by + 6, 0xFF000000 | kind.color);
			}
		}
		String state = down ? "ひざをついた！ 今だ" : guard ? "段階" + (boss.phase() + 1) : "";
		if (!state.isEmpty()) text(g, font, state, x + 50, by, 1, down ? blink ? 0xFFFFE070 : 0xFFFFB040 : 0xFFD8D8E0);
		// 段階が変わった光
		float k = 1 - (System.currentTimeMillis() - phaseAt) / 900f;
		if (k > 0) g.outline(x - 2, y - 2, w + 4, 13, (int) (k * 255) << 24 | 0xFFE060);
	}

	private static void text(GuiGraphicsExtractor g, Font font, String s, float x, float y, float scale, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		for (int i = 0; i < 4; i++) g.text(font, s, i == 0 ? -1 : i == 1 ? 1 : 0, i == 2 ? -1 : i == 3 ? 1 : 0, DARK, false);
		g.text(font, s, 0, 0, color, false);
		g.pose().popMatrix();
	}
}
