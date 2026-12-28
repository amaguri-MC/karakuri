package amaguri.karakuri.ui;

import amaguri.karakuri.Alert;
import amaguri.karakuri.MissionType;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Realms;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.MissionSyncPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

/** 仕事中だけ出すHUD。画面中央には何も置かない。 */
final class MissionHud implements HudElement {
	private static final long GLOW_MS = 700;

	private LocalPlayer watched;
	private float lastHealth, lastEnergy;
	private long healedAt, chargedAt;
	private int healed;

	/** 増えた瞬間を覚える。からくり力は自然回復では光らせない。 */
	private void watch(Minecraft mc) {
		float health = mc.player.getHealth(), energy = ClientState.energy;
		if (watched == mc.player) {
			long now = System.currentTimeMillis();
			if (health >= lastHealth + 2) {
				healedAt = now;
				healed = Math.round(health - lastHealth);
			}
			if (energy >= lastEnergy + 8) chargedAt = now;
		} else {
			healedAt = chargedAt = 0;
		}
		watched = mc.player;
		lastHealth = health;
		lastEnergy = energy;
	}

	/** 0〜1。光り終わったら0。 */
	private static float glow(long since) {
		return Math.max(0f, 1f - (System.currentTimeMillis() - since) / (float) GLOW_MS);
	}

	private void hearts(GuiGraphicsExtractor g, Font font) {
		float k = glow(healedAt);
		if (k <= 0) return;
		int x = g.guiWidth() / 2 - 92, y = g.guiHeight() - 40;
		g.fill(x, y, x + 83, y + 11, (int) (k * 110) << 24 | 0xFFF0A0);
		g.outline(x - 1, y - 1, 85, 13, (int) (k * 255) << 24 | 0xFFE060);
		Draw.outlined(g, "+" + healed, x + 86, y - 2 - (1f - k) * 6, 1f, 0xFFFFE060);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		MissionSyncPayload m = ClientState.mission;
		if (mc.player == null) return;
		// 稽古場では道具とからくり力だけを出す
		boolean drill = Realms.training(mc.player.level());
		if (!m.active() && !drill) {
			watched = null;
			return;
		}
		watch(mc);
		if (mc.gui.hud.isHidden()) return;
		if (m.active()) {
			if (!mc.getDebugOverlay().showDebugScreen()) order(g, mc.font, m);
			alert(g, mc.font, m);
		}
		tools(g, mc.font, Outfit.get(mc.player).skills);
		hearts(g, mc.font);
		if (m.active() && m.hasMarker()) marker(g, mc, m);
	}

	private void order(GuiGraphicsExtractor g, Font font, MissionSyncPayload m) {
		int w = Math.max(96, Math.min(150, g.guiWidth() / 2 - 30));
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
		if (m.seconds() >= 0) {
			String s = "残り " + m.seconds() + "秒";
			Draw.outlined(g, s, cx - font.width(s) / 2f, 9 + 9 * scale, 1f, a == Alert.ALARM ? color : Draw.WHITE);
		}
	}

	private void tools(GuiGraphicsExtractor g, Font font, Outfit.Skill[] skills) {
		int sw = g.guiWidth(), sh = g.guiHeight();
		int rowW = 66;
		int hotbarRight = sw / 2 + 91;
		// ホットバーの右に入らない時だけ、上へ逃がす
		boolean beside = sw - hotbarRight >= rowW + 2;
		int x = beside ? Math.min(hotbarRight + 6, sw - rowW - 2) : sw - rowW - 2;
		int bottom = beside ? sh - 2 : sh - 52;
		int top = bottom - skills.length * 11;
		for (int i = 0; i < skills.length; i++) {
			Outfit.Skill a = skills[i];
			boolean usable = ClientState.energy >= a.cost();
			int y = top + i * 11;
			g.fill(x, y, x + rowW, y + 10, usable ? Draw.PAPER : 0xC0453A2C);
			String key = i < MoveClientInit.ABILITY_KEYS.length
				? MoveClientInit.ABILITY_KEYS[i].getTranslatedKeyMessage().getString() : "";
			key = font.plainSubstrByWidth(key, 9);
			g.fill(x, y, x + 11, y + 10, usable ? Draw.WOOD : Draw.WOOD_DARK);
			g.text(font, key, x + 6 - font.width(key) / 2, y + 1, usable ? Draw.BRASS_LIGHT : 0xFF80705A, false);
			Draw.text(g, a.jaName(), x + 12, y + 1, Draw.fit(a.jaName(), rowW - 12, 1f), usable ? Draw.INK : 0xFF9A8C74, false);
		}
		float k = glow(chargedAt);
		if (k > 0) {
			Draw.disc(g, x + rowW / 2, top - 18, 16 + (int) (4 * (1f - k)), (int) (k * 190) << 24 | 0xFFE060);
		}
		clock(g, font, x + rowW / 2, top - 18, ClientState.energy);
	}

	/** 懐中時計の形のからくり力。12時から右回りに満ちる。 */
	private void clock(GuiGraphicsExtractor g, Font font, int cx, int cy, float energy) {
		int r = 13;
		double part = Math.max(0, Math.min(100, energy)) / 100.0;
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
