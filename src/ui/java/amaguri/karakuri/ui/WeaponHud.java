package amaguri.karakuri.ui;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.AmmoPayload;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** ホットバーの左: 武器名・残弾・装填の進み・ため。 */
final class WeaponHud implements HudElement {
	private static final int H = 29;

	private AmmoPayload seen;
	private long seenAt;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		Weapon w = WeaponClientInit.held(mc.player);
		if (w == null) return;
		long time = mc.player.level().getGameTime();
		AmmoPayload a = ClientState.ammo;
		if (a != seen) {
			seen = a;
			seenAt = time;
		}
		boolean mine = a.weapon() == w.ordinal();

		Font font = mc.font;
		// 左手に何か持っている時の枠(29px)も避ける
		int right = g.guiWidth() / 2 - 91 - (mc.player.getOffhandItem().isEmpty() ? 3 : 32);
		int width = Math.min(96, right - 2);
		int x = right - width, y = g.guiHeight() - H - 2;
		if (width < 62) {
			// 狭い画面ではホットバーの上の左端へ
			width = 76;
			x = 2;
			y = g.guiHeight() - 52 - H;
		}
		Draw.paper(g, x, y, width, H);
		Draw.text(g, w.jaName, x + 5, y + 4, Draw.fit(w.jaName, width - 10, 1f), Draw.INK, false);

		if (w.mag <= 0) {
			g.text(font, "近接", x + 5, y + 16, Draw.INK_SOFT, false);
			return;
		}
		int ammo = mine ? a.ammo() : w.mag;
		String count = ammo + "/" + w.mag;
		g.text(font, count, x + width - 5 - font.width(count), y + 16, ammo == 0 ? Draw.RED : Draw.INK, false);
		int barW = width - 14 - font.width(count);
		if (barW < 8) return;

		int reloadLeft = mine ? (int) Math.max(0, a.reloadLeft() - (time - seenAt)) : 0;
		int charge = 0;
		if (w == Weapon.ENRAI && reloadLeft == 0 && ammo > 0) {
			charge = Math.max(mine ? a.charge() : 0, Math.min(100, WeaponClientInit.heldTicks(w) * 100 / 20));
		}
		if (reloadLeft > 0) {
			bar(g, x + 5, y + 17, barW, 1f - reloadLeft / (float) Math.max(1, w.reload), Draw.BRASS_DARK);
			Draw.centered(g, "装填", x + 5 + barW / 2f, y + 16, barW, 1f, Draw.WHITE);
		} else if (charge > 0) {
			bar(g, x + 5, y + 17, barW, charge / 100f, charge >= 100 ? Draw.RED : Draw.BRASS);
		} else {
			bar(g, x + 5, y + 17, barW, ammo / (float) w.mag, Draw.BRASS);
		}
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, int w, float part, int color) {
		g.fill(x, y, x + w, y + 7, Draw.WOOD);
		g.fill(x, y, x + (int) (w * Math.max(0f, Math.min(1f, part))), y + 7, color);
	}
}
