package amaguri.karakuri.ui;

import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/** ホットバーの代わり。左下=懐中時計（からくり力）と体力、中央=道具の木札4枚、右下=武器の札。 */
final class PlayHud implements HudElement {
	private static final long GLOW_MS = 700;

	private LocalPlayer watched;
	private float lastHealth, lastEnergy, shown;
	private long healedAt, chargedAt, hurtAt;
	private int healed;

	/** バニラのホットバー・体力・経験値などを、この MOD の次元でだけ隠す。 */
	static void hideVanilla() {
		for (Identifier id : new Identifier[] {VanillaHudElements.HOTBAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR,
			VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP}) {
			HudElementRegistry.replaceElement(id, original -> (g, delta) -> {
				if (!on(Minecraft.getInstance())) original.extractRenderState(g, delta);
			});
		}
	}

	/** 専用の画面を使う場面か。 */
	static boolean on(Minecraft mc) {
		return mc.player != null && Realms.ours(mc.player.level()) && !mc.player.isCreative() && !mc.player.isSpectator();
	}

	/** 左右の札の幅。 */
	static int side(int screen) {
		return Math.max(84, Math.min(124, screen * 27 / 100));
	}

	/** 増えた瞬間を覚える。からくり力は自然回復では光らせない。 */
	private void watch(Minecraft mc) {
		float health = mc.player.getHealth(), energy = ClientState.energy;
		if (watched == mc.player) {
			long now = System.currentTimeMillis();
			if (health >= lastHealth + 2) {
				healedAt = now;
				healed = Math.round(health - lastHealth);
			}
			if (health < lastHealth - 0.01f) hurtAt = now;
			if (energy >= lastEnergy + 8) chargedAt = now;
		} else {
			healedAt = chargedAt = hurtAt = 0;
			shown = health;
		}
		watched = mc.player;
		lastHealth = health;
		lastEnergy = energy;
	}

	/** 0〜1。光り終わったら0。 */
	private static float glow(long since) {
		return Math.max(0f, 1f - (System.currentTimeMillis() - since) / (float) GLOW_MS);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!on(mc)) {
			watched = null;
			return;
		}
		watch(mc);
		if (mc.gui.hud.isHidden() || amaguri.karakuri.bossclient.Cinema.active()) return;
		boolean work = ClientState.mission.active() || Realms.training(mc.player.level());
		life(g, mc, work);
		if (work) tags(g, mc.font, mc.player, Outfit.get(mc.player).skills);
		weapons(g, mc);
	}

	private void life(GuiGraphicsExtractor g, Minecraft mc, boolean work) {
		int w = side(g.guiWidth()), sh = g.guiHeight(), x = work ? 38 : 6, right = 4 + w, y = sh - 25;
		float max = Math.max(1, mc.player.getMaxHealth()), now = mc.player.getHealth();
		// 減った分は少し遅れて縮む
		shown = now > shown ? now : now + (shown - now) * 0.93f;
		int bar = right - x - 6;
		Draw.paper(g, x - 4, y - 4, right - x + 4, 25);
		g.text(mc.font, "体力", x + 1, y - 1, Draw.INK_SOFT, false);
		String n = Integer.toString((int) Math.ceil(now));
		boolean low = now <= max * 0.3f;
		g.text(mc.font, n, right - 5 - mc.font.width(n), y - 1, low ? Draw.RED : Draw.INK, false);
		int by = y + 10;
		g.fill(x, by - 1, x + bar + 2, by + 8, Draw.WOOD_DARK);
		g.fill(x + 1, by, x + 1 + (int) (bar * Math.min(1, shown / max)), by + 7, 0xFFF0B040);
		boolean blink = low && System.currentTimeMillis() / 250 % 2 == 0;
		g.fill(x + 1, by, x + 1 + (int) (bar * Math.min(1, now / max)), by + 7, blink ? 0xFFFF6A50 : Draw.RED);
		g.fill(x + 1, by, x + 1 + (int) (bar * Math.min(1, now / max)), by + 2, 0x50FFFFFF);
		// 五つに割る留め金
		for (int i = 1; i < 5; i++) g.fill(x + 1 + bar * i / 5, by, x + 2 + bar * i / 5, by + 7, Draw.WOOD_DARK);
		float extra = mc.player.getAbsorptionAmount();
		if (extra > 0) g.fill(x + 1, by + 5, x + 1 + (int) (bar * Math.min(1, extra / max)), by + 7, 0xFFFFE060);
		float k = glow(healedAt), hurt = glow(hurtAt);
		if (hurt > 0) g.outline(x - 5, y - 5, right - x + 6, 27, (int) (hurt * 255) << 24 | 0xFF4A38);
		if (k > 0) {
			g.outline(x - 5, y - 5, right - x + 6, 27, (int) (k * 255) << 24 | 0xFFE060);
			Draw.outlined(g, "+" + healed, x + 26, y - 14 - (1f - k) * 6, 1f, 0xFFFFE060);
		}
		if (!work) return;
		float c = glow(chargedAt);
		if (c > 0) Draw.disc(g, 18, sh - 18, 16 + (int) (4 * (1f - c)), (int) (c * 190) << 24 | 0xFFE060);
		clock(g, mc.font, 18, sh - 18, ClientState.energy);
	}

	private void tags(GuiGraphicsExtractor g, Font font, LocalPlayer p, Outfit.Skill[] skills) {
		int sw = g.guiWidth(), sh = g.guiHeight(), side = side(sw) + 8;
		int w = Math.max(28, Math.min(56, (sw - side * 2 - 6) / skills.length - 3)), h = 35;
		int x0 = sw / 2 - (skills.length * (w + 3) - 3) / 2, y = sh - h - 4;
		for (int i = 0; i < skills.length; i++) {
			Outfit.Skill a = skills[i];
			int need = Loadout.cost(p, a);
			boolean usable = ClientState.energy >= need;
			int x = x0 + i * (w + 3);
			// 絵馬のように上の角を落とした木札
			g.fill(x + 3, y - 2, x + w - 3, y, usable ? Draw.BRASS : Draw.WOOD_DARK);
			g.fill(x, y, x + w, y + h, usable ? Draw.WOOD : 0xD02A1C12);
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, usable ? Draw.PAPER : 0xC0453A2C);
			String key = font.plainSubstrByWidth(MoveClientInit.ABILITY_KEYS[i].getTranslatedKeyMessage().getString(), 16);
			int kw = Math.max(11, font.width(key) + 4);
			g.fill(x + 1, y + 1, x + 1 + kw, y + 12, usable ? Draw.WOOD : Draw.WOOD_DARK);
			g.text(font, key, x + 1 + (kw - font.width(key)) / 2, y + 3, usable ? Draw.BRASS_LIGHT : 0xFF80705A, false);
			String cost = Integer.toString(need);
			g.text(font, cost, x + w - 3 - font.width(cost), y + 3, !usable ? Draw.RED : need < a.cost() ? 0xFF3E7A46 : need > a.cost() ? 0xFFB0602A : Draw.INK_SOFT, false);
			int color = usable ? Draw.INK : 0xFF9A8C74;
			String name = a.jaName();
			if (font.width(name) <= w - 4) {
				Draw.centered(g, name, x + w / 2f, y + 19, w - 4, 1f, color);
			} else {
				// 長い名前は2行に割る
				int cut = (name.length() + 1) / 2;
				Draw.centered(g, name.substring(0, cut), x + w / 2f, y + 14, w - 4, 1f, color);
				Draw.centered(g, name.substring(cut), x + w / 2f, y + 24, w - 4, 1f, color);
			}
			if (!usable) {
				// 足りない間は、たまり具合を下に
				int fill = (int) ((w - 2) * Math.max(0, Math.min(1, ClientState.energy / Math.max(1, need))));
				g.fill(x + 1, y + h - 3, x + 1 + fill, y + h - 1, Draw.BRASS);
			}
		}
	}

	/** 手にしていない武器の細い札。持っている武器の札は WeaponHud。 */
	private void weapons(GuiGraphicsExtractor g, Minecraft mc) {
		Weapon now = WeaponClientInit.held(mc.player);
		int w = side(g.guiWidth()) * 4 / 5, x = g.guiWidth() - w - 4, y = g.guiHeight() - 48;
		KeyMapping swap = WeaponClientInit.SWAP_KEY;
		String key = mc.font.plainSubstrByWidth(swap.getTranslatedKeyMessage().getString(), 24);
		for (Weapon.Slot slot : new Weapon.Slot[] {Weapon.Slot.MELEE, Weapon.Slot.SECONDARY, Weapon.Slot.PRIMARY}) {
			if (now != null && now.slot == slot) continue;
			Weapon o = Weapon.get(mc.player, slot);
			if (o == null) continue;
			g.fill(x, y, x + w, y + 12, Draw.WOOD_DARK);
			g.fill(x + 1, y + 1, x + w - 1, y + 11, 0xE8DCCBA2);
			String tag = slot == Weapon.Slot.MELEE ? mc.font.plainSubstrByWidth(WeaponClientInit.MELEE_KEY.getTranslatedKeyMessage().getString(), 24) : slot.ordinal() == WeaponClientInit.nextGun(now) ? key : "";
			int tw = tag.isEmpty() ? 0 : mc.font.width(tag) + 4;
			if (tw > 0) {
				g.fill(x + 1, y + 1, x + 1 + tw, y + 11, Draw.WOOD);
				g.text(mc.font, tag, x + 3, y + 2, Draw.BRASS_LIGHT, false);
			}
			Draw.text(g, o.jaName, x + tw + 4, y + 2, Draw.fit(o.jaName, w - tw - 7, 1f), Draw.INK, false);
			y -= 14;
		}
	}

	/** 懐中時計の形のからくり力。12時から右回りに満ちる。 */
	private void clock(GuiGraphicsExtractor g, Font font, int cx, int cy, float energy) {
		int r = 13;
		double part = Math.max(0, Math.min(1, energy / ClientState.energyMax));
		g.fill(cx - 2, cy - r - 4, cx + 3, cy - r - 1, Draw.BRASS);
		Draw.disc(g, cx, cy, r + 2, Draw.WOOD_DARK);
		Draw.disc(g, cx, cy, r + 1, Draw.BRASS);
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.sqrt(r * r + r - dy * dy);
			int start = -half;
			boolean on = filled(start, dy, part);
			for (int dx = -half + 1; dx <= half + 1; dx++) {
				boolean next = dx <= half && filled(dx, dy, part);
				if (dx > half || next != on) {
					g.fill(cx + start, cy + dy, cx + dx, cy + dy + 1, on ? Draw.BRASS_LIGHT : Draw.PAPER_DARK);
					start = dx;
					on = next;
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			int tx = i == 1 ? r - 2 : i == 3 ? -r + 2 : 0;
			int ty = i == 0 ? -r + 2 : i == 2 ? r - 2 : 0;
			g.fill(cx + tx, cy + ty, cx + tx + 1, cy + ty + 1, Draw.INK);
		}
		String n = Integer.toString((int) energy);
		g.text(font, n, cx - font.width(n) / 2, cy - 4, Draw.INK, false);
	}

	private static boolean filled(int dx, int dy, double part) {
		double a = Math.atan2(dx, -dy) / (Math.PI * 2);
		if (a < 0) a += 1;
		return a < part;
	}
}
