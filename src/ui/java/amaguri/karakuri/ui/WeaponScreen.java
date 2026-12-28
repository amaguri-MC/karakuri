package amaguri.karakuri.ui;

import amaguri.karakuri.Realms;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.net.WeaponSelectPayload;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/** 武器棚。左に枠のタブと8種、中央に大きな見本、右に比較。 */
final class WeaponScreen extends TabScreen {
	private static final int ROWS = 8;
	private static final int SLOT_H = 16;

	private int lx, lw, mx0, mw, rx, rw, top, h;
	private Weapon selected;
	private Button equip;

	WeaponScreen() {
		super("武器棚", 3);
	}

	@Override
	protected void init() {
		lw = 100;
		mw = Math.max(64, Math.min(110, width / 5));
		rw = Math.min(180, width - lw - mw - 16);
		lx = (width - (lw + mw + rw + 8)) / 2;
		mx0 = lx + lw + 4;
		rx = mx0 + mw + 4;
		h = Math.min(190, height - TABS - 6);
		int y = Math.max(2, (height - (TABS + h)) / 2);
		addTabs(y);
		top = y + TABS;
		if (selected == null) selected = equipped(Weapon.Slot.PRIMARY);
		equip = addRenderableWidget(Button.builder(Component.literal("装備"), b -> choose())
			.bounds(mx0 + 3, top + h - 23, mw - 6, 20).build());
	}

	/** 1行の高さ。8種が収まるように縮める。 */
	private int row() {
		return Math.max(12, Math.min(24, (h - SLOT_H + 1) / ROWS));
	}

	private static Weapon equipped(Weapon.Slot slot) {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? Weapon.of(slot).get(0) : Weapon.get(p, slot);
	}

	private static boolean onShip() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && Realms.ship(p.level());
	}

	private void choose() {
		if (!onShip() || selected == equipped(selected.slot)) return;
		ClientPlayNetworking.send(new WeaponSelectPayload(selected.ordinal()));
		Draw.sound(SoundEvents.ANVIL_USE, 1.7f);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		if (e.button() != 0 || e.x() < lx || e.x() >= lx + lw || e.y() < top) return false;
		Weapon.Slot[] slots = Weapon.Slot.values();
		if (e.y() < top + SLOT_H) {
			int i = Math.min(slots.length - 1, (int) ((e.x() - lx) * slots.length / lw));
			if (slots[i] != selected.slot) pick(equipped(slots[i]));
			return true;
		}
		List<Weapon> list = Weapon.of(selected.slot);
		int i = (int) (e.y() - top - SLOT_H - 1) / row();
		if (i >= 0 && i < list.size()) {
			pick(list.get(i));
			return true;
		}
		return false;
	}

	private void pick(Weapon w) {
		selected = w;
		Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1.2f);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		drawList(g);
		drawPreview(g);
		drawInfo(g);
		boolean ship = onShip();
		boolean now = selected == equipped(selected.slot);
		equip.active = ship && !now;
		equip.setMessage(Component.literal(now ? "装備中" : "装備"));
		super.extractRenderState(g, mouseX, mouseY, partial);
	}

	private void drawList(GuiGraphicsExtractor g) {
		Weapon.Slot[] slots = Weapon.Slot.values();
		for (int i = 0; i < slots.length; i++) {
			int x0 = lx + i * lw / slots.length, x1 = lx + (i + 1) * lw / slots.length;
			boolean on = slots[i] == selected.slot;
			g.fill(x0, top, x1 - 1, top + SLOT_H - 1, on ? Draw.PAPER : Draw.WOOD);
			Draw.centered(g, slots[i].jaName, (x0 + x1 - 1) / 2f, top + 4, x1 - x0 - 3, 1f, on ? Draw.RED : Draw.PAPER_DARK);
		}
		List<Weapon> list = Weapon.of(selected.slot);
		Weapon now = equipped(selected.slot);
		for (int i = 0; i < list.size(); i++) {
			Weapon w = list.get(i);
			int y = top + SLOT_H + 1 + i * row();
			Draw.paper(g, lx, y, lw, row() - 2);
			if (w == selected) g.outline(lx - 1, y - 1, lw + 2, row(), Draw.WHITE);
			g.fakeItem(new ItemStack(WeaponInit.item(w)), lx + 3, y + 3);
			Draw.text(g, w.jaName, lx + 21, y + (w == now ? 3 : 7), Draw.fit(w.jaName, lw - 25, 1f), Draw.INK, false);
			if (w == now) Draw.text(g, "装備中", lx + 21, y + 12, 1f, Draw.RED, false);
		}
	}

	private void drawPreview(GuiGraphicsExtractor g) {
		Draw.paper(g, mx0, top, mw, h);
		boolean ship = onShip();
		int bottom = top + h - (ship ? 27 : 48);
		float scale = Math.max(1f, Math.min(5f, Math.min(mw - 8, bottom - top - 8) / 16f));
		g.pose().pushMatrix();
		g.pose().translate(mx0 + mw / 2f - 8 * scale, (top + bottom) / 2f - 8 * scale);
		g.pose().scale(scale, scale);
		g.fakeItem(new ItemStack(WeaponInit.item(selected)), 0, 0);
		g.pose().popMatrix();
		if (!ship) Draw.wrapped(g, "飛行船でだけ変えられる", mx0 + 5, top + h - 45, mw - 10, 2, Draw.RED);
	}

	private void drawInfo(GuiGraphicsExtractor g) {
		Weapon w = selected, now = equipped(w.slot);
		Draw.paper(g, rx, top, rw, h);
		int x = rx + 6, iw = rw - 12;
		Draw.text(g, w.jaName, x, top + 5, Draw.fit(w.jaName, iw, 1.2f), Draw.RED, false);
		int y = Draw.wrapped(g, w.text, x, top + 18, iw, 3, Draw.INK) + 1;
		g.fill(x, y, x + iw, y + 1, Draw.BRASS);
		y += 4;
		int step = Math.max(12, Math.min(22, (top + h - 13 - y) / 4));
		row(g, x, y, iw, "威力", pellets(w) > 1 ? num(w.damage) + "×" + pellets(w) : num(w.damage),
			power(w) / 45f, power(now) / 45f);
		row(g, x, y + step, iw, "間隔", num(w.interval / 20f) + "秒", w.interval / 45f, now.interval / 45f);
		row(g, x, y + step * 2, iw, "弾", w.slot == Weapon.Slot.MELEE ? "近接" : w.mag == 0 ? "玉1つ（戻る）" : w.mag + "発 装填" + num(w.reload / 20f) + "秒",
			w.mag / 30f, now.mag / 30f);
		row(g, x, y + step * 3, iw, "音", w.noise == 0 ? "無音" : num((float) w.noise) + "m",
			(float) w.noise / 30f, (float) now.noise / 30f);
		if (w != now) Draw.text(g, "赤い印=装備中の値", x, top + h - 11, Draw.fit("赤い印=装備中の値", iw, 1f), Draw.INK_SOFT, false);
	}

	private void row(GuiGraphicsExtractor g, int x, int y, int w, String name, String value, float part, float nowPart) {
		g.text(font, name, x, y, Draw.INK_SOFT, false);
		int room = w - font.width(name) - 4;
		float sc = Draw.fit(value, room, 1f);
		Draw.text(g, value, x + w - font.width(value) * sc, y, sc, Draw.INK, false);
		g.fill(x, y + 9, x + w, y + 11, Draw.PAPER_DARK);
		g.fill(x, y + 9, x + (int) (w * Math.min(1f, part)), y + 11, Draw.BRASS_DARK);
		int mark = x + (int) ((w - 1) * Math.min(1f, nowPart));
		g.fill(mark, y + 8, mark + 1, y + 12, Draw.RED);
	}

	private static int pellets(Weapon w) {
		return w == Weapon.TOORIAME ? 8 : 1;
	}

	private static float power(Weapon w) {
		return w.damage * pellets(w);
	}

	private static String num(float v) {
		if (v == (int) v) return Integer.toString((int) v);
		String s = String.format(java.util.Locale.ROOT, "%.2f", v);
		return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
	}
}
