package amaguri.karakuri.ui;

import amaguri.karakuri.Realms;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.net.OutfitPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 着替え。左に傀儡の一覧、中央に自分の姿、右に説明と道具。 */
final class OutfitScreen extends TabScreen {
	/** 1行の高さ。数が増えても一覧が収まるように縮める。 */
	private int row = 26;

	private int lx, lw, mx0, mw, rx, rw, top, h;
	private Outfit selected;
	private Button wear;

	OutfitScreen() {
		super("傀儡", 2);
	}

	@Override
	protected void init() {
		lw = Math.max(76, Math.min(100, width / 4));
		mw = Math.max(70, Math.min(110, width / 4));
		rw = Math.min(190, width - lw - mw - 16);
		lx = (width - (lw + mw + rw + 8)) / 2;
		mx0 = lx + lw + 4;
		rx = mx0 + mw + 4;
		h = Math.min(190, height - TABS - 6);
		int y = Math.max(2, (height - (TABS + h)) / 2);
		addTabs(y);
		top = y + TABS;
		if (selected == null) selected = worn();
		wear = addRenderableWidget(Button.builder(Component.literal("乗り換える"), b -> change())
			.bounds(mx0 + 3, top + h - 23, mw - 6, 20).build());
	}

	private static Outfit worn() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? Outfit.NOVICE : Outfit.get(p);
	}

	private static boolean inMansion() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && Realms.mission(p.level());
	}

	private void change() {
		if (inMansion() || selected == worn()) return;
		ClientPlayNetworking.send(new OutfitPayload(selected.ordinal()));
		Draw.sound(SoundEvents.BOOK_PAGE_TURN, 0.8f);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		Outfit[] all = Outfit.values();
		for (int i = 0; i < all.length; i++) {
			int y = top + i * row;
			if (e.button() == 0 && e.x() >= lx && e.x() < lx + lw && e.y() >= y && e.y() < y + row - 2) {
				selected = all[i];
				Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1.2f);
				return true;
			}
		}
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		Outfit now = worn();
		boolean locked = inMansion();
		Outfit[] all = Outfit.values();
		row = Math.max(12, Math.min(26, (h + 2) / all.length));
		for (int i = 0; i < all.length; i++) {
			Outfit o = all[i];
			int y = top + i * row;
			Draw.paper(g, lx, y, lw, row - 2);
			if (o == selected) g.outline(lx - 1, y - 1, lw + 2, row, Draw.WHITE);
			g.fill(lx + 4, y + 4, lx + 10, y + row - 6, o.main);
			g.fill(lx + 4, y + 4, lx + 10, y + 9, o.accent);
			Draw.text(g, o.jaName, lx + 14, y + 4, Draw.fit(o.jaName, lw - 18, 1f), Draw.INK, false);
			if (o == now) {
				if (row >= 22) Draw.text(g, "操作中", lx + 14, y + 12, 1f, Draw.RED, false);
				else g.fill(lx + lw - 8, y + 4, lx + lw - 4, y + row - 6, Draw.RED);
			}
		}

		// 中央: 選んでいる傀儡の見本
		Draw.paper(g, mx0, top, mw, h);
		Draw.centered(g, selected == now ? "操作中の傀儡" : "見本", mx0 + mw / 2f, top + 5, mw - 8, 1f, Draw.INK_SOFT);
		LocalPlayer p = Minecraft.getInstance().player;
		int y0 = top + 15, y1 = top + h - (locked ? 48 : 27);
		if (p != null) {
			int size = Math.max(10, Math.min(Math.min((int) ((y1 - y0) / 2.3f), (int) (mw / 1.4f)), 60));
			amaguri.karakuri.outfitclient.Puppets.sample = selected;
			try {
				InventoryScreen.extractEntityInInventoryFollowsMouse(g, mx0 + 4, y0, mx0 + mw - 4, y1, size, 0.0625f, mouseX, mouseY, p);
			} finally {
				amaguri.karakuri.outfitclient.Puppets.sample = null;
			}
		}
		if (locked) Draw.wrapped(g, "屋敷の中では乗り換えられない", mx0 + 5, top + h - 45, mw - 10, 2, Draw.RED);

		drawInfo(g, selected);
		wear.active = !locked && selected != now;
		wear.setMessage(Component.literal(selected == now ? "操作中" : "乗り換える"));
		super.extractRenderState(g, mouseX, mouseY, partial);
	}

	private void drawInfo(GuiGraphicsExtractor g, Outfit o) {
		Draw.paper(g, rx, top, rw, h);
		int x = rx + 6, w = rw - 12;
		Draw.text(g, o.jaName, x, top + 5, Draw.fit(o.jaName, w, 1.2f), Draw.RED, false);
		Draw.text(g, o.text, x, top + 18, Draw.fit(o.text, w, 1f), Draw.INK, false);
		String best = "この仕事で映える: " + (o.best == null ? "どれでも" : o.best.jaName);
		Draw.text(g, best, x, top + 29, Draw.fit(best, w, 1f), Draw.INK_SOFT, false);
		g.fill(x, top + 40, x + w, top + 41, Draw.BRASS);
		int step = Math.min(30, (h - 46) / o.skills.length);
		for (int i = 0; i < o.skills.length; i++) {
			Outfit.Skill s = o.skills[i];
			int y = top + 45 + i * step;
			LocalPlayer me = Minecraft.getInstance().player;
			String cost = "力" + (me == null ? s.cost() : Loadout.cost(me, s));
			g.text(font, cost, x + w - font.width(cost), y, Draw.BRASS_DARK, false);
			Draw.text(g, s.jaName(), x, y, Draw.fit(s.jaName(), w - font.width(cost) - 4, 1f), Draw.INK, false);
			Draw.text(g, s.text(), x + 4, y + 10, Draw.fit(s.text(), w - 4, 1f), Draw.INK_SOFT, false);
		}
	}
}
