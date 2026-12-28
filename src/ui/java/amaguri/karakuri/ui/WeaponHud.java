package amaguri.karakuri.ui;

import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.fx.ArtFx;
import amaguri.karakuri.fx.HitFeed;
import amaguri.karakuri.net.AmmoPayload;
import amaguri.karakuri.weapon.GunRules;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** ホットバーの左: 武器名・残弾・装填の進み・ため。中央に照準と当たり印。 */
final class WeaponHud implements HudElement {
	private static final int H = 29;

	private AmmoPayload seen;
	private long seenAt;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden() || amaguri.karakuri.bossclient.Cinema.active()) return;
		Weapon w = WeaponClientInit.held(mc.player);
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		hitMark(g, cx, cy);
		if (w == null) return;
		long time = mc.player.level().getGameTime();
		AmmoPayload a = ClientState.ammo;
		if (a != seen) {
			seen = a;
			seenAt = time;
		}
		boolean mine = a.weapon() == w.ordinal();
		// 1人称ではバニラの照準が出る
		if (!mc.options.getCameraType().isFirstPerson() && mc.gui.screen() == null) {
			int charging = 0;
			if (w == Weapon.ENRAI) charging = drawn(w);
			// 近接の長押し（0.6秒）
			else if (w.slot == Weapon.Slot.MELEE) charging = Math.min(100, WeaponClientInit.heldTicks(w) * 100 / 12);
			crosshair(g, cx, cy, w, charging, mine && (a.reloadLeft() > 0 || w.mag > 0 && a.ammo() == 0));
		}

		if (mc.gui.screen() == null) {
			if (w == Weapon.ICHIBAN) beat(g, mc.font, cx, cy);
			else if (w == Weapon.FUKUWA) beans(g, mc.font, cx, cy);
			else StrikeMark.draw(g, cx, cy, w, delta.getGameTimeDeltaPartialTick(false));
		}
		if (!PlayHud.on(mc)) return;
		ammo(g, mc.font, w, mine, a, time);
	}

	private static double stat(Stat s) {
		return Loadout.stat(Minecraft.getInstance().player, s);
	}

	/** 遠雷のため（0〜100）。撃つ速さの歯車で早くたまる。 */
	private static int drawn(Weapon w) {
		return (int) Math.min(100, WeaponClientInit.heldTicks(w) * stat(Stat.FIRE_RATE) * 100 / 20);
	}

	/** 右下の大きな札: いま手にしている武器。 */
	private void ammo(GuiGraphicsExtractor g, Font font, Weapon w, boolean mine, AmmoPayload a, long time) {
		int width = PlayHud.side(g.guiWidth()), x = g.guiWidth() - width - 4, y = g.guiHeight() - H - 4;
		Draw.paper(g, x, y, width, H);
		g.fill(x, y, x + 3, y + H, Draw.RED);
		Draw.text(g, w.jaName, x + 7, y + 4, Draw.fit(w.jaName, width - 12, 1f), Draw.INK, false);
		if (w == Weapon.ICHIBAN) {
			// 弾の代わりに、受け続けた数の星
			ArtFx.Beat b = ArtFx.beat();
			int level = b == null ? 0 : b.level();
			for (int i = 0; i < 3; i++) star(g, x + 13 + i * 13, y + 20, i < level ? Draw.BRASS : Draw.PAPER_DARK);
			String s = level >= 3 ? "貫き" : level > 0 ? "威力+" + level * 25 + "%" : "玉を投げる";
			Draw.text(g, s, x + 50, y + 16, Draw.fit(s, width - 55, 1f), level >= 3 ? Draw.RED : Draw.INK_SOFT, false);
			return;
		}
		if (w.slot == Weapon.Slot.MELEE) {
			int held = Math.min(100, WeaponClientInit.heldTicks(w) * 100 / 12);
			bar(g, x + 7, y + 17, width - 12, held / 100f, held >= 100 ? Draw.RED : Draw.BRASS);
			Draw.centered(g, held > 0 ? "ため" : "近接", x + 7 + (width - 12) / 2f, y + 16, width - 12, 1f, Draw.WHITE);
			return;
		}
		int mag = GunRules.mag(w, stat(Stat.MAG)), ammo = mine ? a.ammo() : mag;
		String count = ammo + "/" + mag;
		g.text(font, count, x + width - 5 - font.width(count), y + 16, ammo == 0 ? Draw.RED : Draw.INK, false);
		int barW = width - 16 - font.width(count);
		if (barW < 8) return;

		int reloadLeft = mine ? (int) Math.max(0, a.reloadLeft() - (time - seenAt)) : 0;
		int charge = 0;
		if (w == Weapon.ENRAI && reloadLeft == 0 && ammo > 0) {
			charge = Math.max(mine ? a.charge() : 0, drawn(w));
		}
		if (reloadLeft > 0) {
			bar(g, x + 7, y + 17, barW, 1f - reloadLeft / (float) Math.max(1, GunRules.reload(w, stat(Stat.RELOAD))), Draw.BRASS_DARK);
			Draw.centered(g, "装填", x + 7 + barW / 2f, y + 16, barW, 1f, Draw.WHITE);
		} else if (charge > 0) {
			bar(g, x + 7, y + 17, barW, charge / 100f, charge >= 100 ? Draw.RED : Draw.BRASS);
		} else {
			bar(g, x + 7, y + 17, barW, ammo / (float) mag, Draw.BRASS);
		}
	}

	/** 五つの角の小さな星（中心 x,y）。 */
	private static void star(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x, y - 4, x + 1, y - 2, color);
		g.fill(x - 1, y - 2, x + 2, y - 1, color);
		g.fill(x - 4, y - 1, x + 5, y, color);
		g.fill(x - 3, y, x + 4, y + 1, color);
		g.fill(x - 2, y + 1, x + 3, y + 2, color);
		g.fill(x - 3, y + 2, x, y + 4, color);
		g.fill(x + 1, y + 2, x + 4, y + 4, color);
	}

	private static void ring(GuiGraphicsExtractor g, int x, int y, float r, int color) {
		int n = Math.max(12, (int) (r * 6));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			int px = Math.round(x + (float) Math.cos(a) * r), py = Math.round(y + (float) Math.sin(a) * r);
			g.fill(px, py, px + 1, py + 1, color);
		}
	}

	/** 一番星: 戻る玉の輪が、皿の輪まで縮んだら受け時（金色）。 */
	private static void beat(GuiGraphicsExtractor g, Font font, int cx, int cy) {
		ArtFx.Beat b = ArtFx.beat();
		if (b == null) return;
		int x = cx + 27, y = cy;
		if (b.back()) {
			boolean good = b.left() <= 3, missed = b.result() == 2 && b.resultAge() < 900;
			int color = missed ? 0xFFB06050 : good ? 0xFFFFD040 : 0xFFF8F1DE;
			ring(g, x, y, 7, 0x90000000);
			ring(g, x, y, 5, 0x90000000);
			ring(g, x, y, 6, color);
			if (good && !missed) g.fill(x - 2, y - 2, x + 3, y + 3, 0xFFFFD040);
			if (b.left() > 0) ring(g, x, y, 6 + Math.min(16, b.left() * 1.3f), color);
		}
		// 受けた・外したの知らせ
		if (b.result() != 0 && b.resultAge() < 450) {
			float k = b.resultAge() / 450f;
			int alpha = (int) (255 * (1 - k)) << 24;
			if (b.result() == 1) {
				ring(g, x, y, 6 + 14 * k, alpha | 0xFFD040);
				star(g, x, y, alpha | 0xFFE890);
			}
			if (k < 0.8f) Draw.outlined(g, b.result() == 1 ? "お見事" : "早い", x + 10, y - 13 - 5 * k, 1f, b.result() == 1 ? 0xFFFFE060 : 0xFFE8604A);
		}
		for (int i = 0; i < b.level(); i++) star(g, x - 10 + i * 10, y + 14, 0xFFFFD040);
	}

	/** 福は内: 貼ってある豆の数と、弾くキー。 */
	private static void beans(GuiGraphicsExtractor g, Font font, int cx, int cy) {
		int n = ArtFx.beans();
		if (n <= 0) return;
		int x = cx + 16, y = cy + 10;
		for (int i = 0; i < Math.min(24, n); i++) {
			int bx = x + i % 8 * 4, by = y + i / 8 * 4;
			g.fill(bx - 1, by - 1, bx + 3, by + 3, 0x90000000);
			g.fill(bx, by, bx + 2, by + 2, n >= 9 ? 0xFFFFD040 : 0xFFF4DC98);
		}
		String s = "[" + font.plainSubstrByWidth(WeaponClientInit.reloadKeyName(), 40) + "]で弾く";
		Draw.outlined(g, s, x, y + (Math.min(24, n) + 7) / 8 * 4 + 2, 1f, 0xFFF8F1DE);
	}

	private static void dot(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x90000000);
		g.fill(x, y, x + w, y + h, color);
	}

	/** 武器の種類ごとの照準。charge は 0〜100。 */
	private static void crosshair(GuiGraphicsExtractor g, int cx, int cy, Weapon w, int charge, boolean empty) {
		int color = empty ? 0xFFB06050 : 0xFFF8F1DE;
		if (w.slot == Weapon.Slot.MELEE) {
			dot(g, cx - 1, cy - 1, 2, 2, color);
			dot(g, cx - 8, cy, 3, 1, color);
			dot(g, cx + 5, cy, 3, 1, color);
		} else {
			int gap = w == Weapon.TOORIAME || w == Weapon.HINOKO ? 7 : w == Weapon.TAIRIN || w == Weapon.KENKA ? 5 : 3;
			dot(g, cx, cy, 1, 1, color);
			dot(g, cx - gap - 4, cy, 4, 1, color);
			dot(g, cx + gap + 1, cy, 4, 1, color);
			dot(g, cx, cy - gap - 4, 1, 4, color);
			dot(g, cx, cy + gap + 1, 1, 4, color);
		}
		if (charge > 10) {
			g.fill(cx - 11, cy + 12, cx + 11, cy + 15, 0x90000000);
			g.fill(cx - 10, cy + 13, cx - 10 + charge / 5, cy + 14, charge >= 100 ? 0xFFFF5040 : 0xFFE2C373);
		}
	}

	/** 当たった時の斜めの4本線。外へ開きながら消える。 */
	private static void hitMark(GuiGraphicsExtractor g, int cx, int cy) {
		int age = HitFeed.markAge();
		if (age < 0) return;
		int out = 4 + age * 4 / HitFeed.MARK_MILLIS;
		int len = HitFeed.markBig() ? 6 : 4;
		int color = HitFeed.markColor() & 0xFFFFFF | (255 - age * 200 / HitFeed.MARK_MILLIS) << 24;
		for (int i = 0; i < len; i++) {
			int d = out + i;
			g.fill(cx - d, cy - d, cx - d + 1, cy - d + 1, color);
			g.fill(cx + d, cy - d, cx + d + 1, cy - d + 1, color);
			g.fill(cx - d, cy + d, cx - d + 1, cy + d + 1, color);
			g.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, color);
		}
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, int w, float part, int color) {
		g.fill(x, y, x + w, y + 7, Draw.WOOD);
		g.fill(x, y, x + (int) (w * Math.max(0f, Math.min(1f, part))), y + 7, color);
	}
}
