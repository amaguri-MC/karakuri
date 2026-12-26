package amaguri.karakuri.ui;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.GearActionPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 歯車盤。左に4×4の盤、右に持ち物、下に説明。変更はサーバーに頼むだけ。 */
final class BoardScreen extends TabScreen {
	private static final int ROW = 20;
	private static final int BOTTOM = 70;

	private int cell, bx, by, lx, lw, lh, px, pw, bottomY;
	private int scroll;
	private int selected = -1;
	private int dragUid = -1;
	private boolean dragFromBoard;
	private boolean dragRot;
	private double grabX, grabY;
	private int mouseX, mouseY;
	private Button upgrade;

	BoardScreen() {
		super("歯車盤", 0);
	}

	@Override
	protected void init() {
		cell = Math.max(16, Math.min(40, Math.min((height - 4 - TABS - 4 - BOTTOM) / 4, (width / 2 - 10) / 4)));
		int board = cell * 4;
		lw = Math.max(80, Math.min(200, width - board - 20));
		pw = board + 8 + lw;
		px = (width - pw) / 2;
		int top = Math.max(2, (height - (TABS + board + 4 + BOTTOM)) / 2);
		bx = px;
		by = top + TABS;
		addTabs(top);
		lx = bx + board + 8;
		lh = board;
		bottomY = by + board + 4;
		upgrade = addRenderableWidget(Button.builder(Component.literal("強化"), b -> upgrade())
			.bounds(px + pw - 88, bottomY + BOTTOM - 21, 84, 18).build());
	}

	private Loadout loadout() {
		var p = Minecraft.getInstance().player;
		return p == null ? Loadout.EMPTY : Loadout.get(p);
	}

	private static Gear byUid(Loadout l, int uid) {
		for (Gear g : l.gears()) if (g.uid() == uid) return g;
		return null;
	}

	private static List<Gear> sorted(Loadout l) {
		List<Gear> list = new ArrayList<>(l.gears());
		list.sort(Comparator.<Gear>comparingInt(g -> g.kind().color.ordinal())
			.thenComparingInt(g -> g.kind().ordinal())
			.thenComparingInt(g -> -g.level())
			.thenComparingInt(Gear::uid));
		return list;
	}

	private boolean overBoard(double x, double y) {
		return x >= bx && y >= by && x < bx + cell * 4 && y < by + cell * 4;
	}

	private boolean overList(double x, double y) {
		return x >= lx && y >= by && x < lx + lw && y < by + lh;
	}

	private Gear boardGearAt(Loadout l, double x, double y) {
		if (!overBoard(x, y)) return null;
		int cx = (int) (x - bx) / cell, cy = (int) (y - by) / cell;
		for (Gear g : l.gears()) {
			if (g.placed() && cx >= g.x() && cy >= g.y() && cx < g.x() + g.w() && cy < g.y() + g.h()) return g;
		}
		return null;
	}

	private Gear listGearAt(Loadout l, double x, double y) {
		if (!overList(x, y)) return null;
		int i = (int) (y - by + scroll) / ROW;
		List<Gear> list = sorted(l);
		return i >= 0 && i < list.size() ? list.get(i) : null;
	}

	/** ドラッグ中の歯車を今の位置に置いた場合の姿。 */
	private Gear candidate(Gear g, double x, double y) {
		return g.at((int) Math.round((x - grabX - bx) / cell), (int) Math.round((y - grabY - by) / cell), dragRot);
	}

	private void centerGrab(Gear g) {
		Gear r = g.at(0, 0, dragRot);
		grabX = r.w() * cell / 2.0;
		grabY = r.h() * cell / 2.0;
	}

	private void send(int action, int uid, int x, int y, boolean rot) {
		ClientPlayNetworking.send(new GearActionPayload(action, uid, x, y, rot));
	}

	private void upgrade() {
		Loadout l = loadout();
		Gear g = byUid(l, selected);
		if (g == null || !canUpgrade(l, g)) return;
		send(2, g.uid(), 0, 0, false);
		Draw.sound(SoundEvents.ANVIL_USE, 1.6f);
	}

	private static boolean canUpgrade(Loadout l, Gear g) {
		int oil = GearMath.oilFor(g.level());
		return !g.kind().wild() && oil > 0 && l.oil() >= oil;
	}

	/** 回転。ドラッグ中は向きを変え、盤の上の物はその場で置き直せるときだけ送る。 */
	private void rotate() {
		Loadout l = loadout();
		if (dragUid >= 0) {
			Gear g = byUid(l, dragUid);
			if (g == null) return;
			dragRot = !dragRot;
			centerGrab(g);
			Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1.4f);
			return;
		}
		Gear g = boardGearAt(l, mouseX, mouseY);
		if (g == null || g.kind().w == g.kind().h) return;
		selected = g.uid();
		Gear turned = g.at(g.x(), g.y(), !g.rot());
		if (GearMath.canPlace(l.gears(), turned, l.power())) {
			send(0, g.uid(), g.x(), g.y(), !g.rot());
			Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1.4f);
		} else {
			Draw.sound(SoundEvents.VILLAGER_NO, 1f);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		mouseX = (int) e.x();
		mouseY = (int) e.y();
		if (e.button() == 1) {
			rotate();
			return true;
		}
		if (e.button() != 0) return false;
		Loadout l = loadout();
		Gear g = boardGearAt(l, e.x(), e.y());
		boolean fromBoard = g != null;
		if (g == null) g = listGearAt(l, e.x(), e.y());
		if (g == null) return false;
		selected = g.uid();
		dragUid = g.uid();
		dragFromBoard = fromBoard;
		dragRot = g.rot();
		if (fromBoard) {
			grabX = e.x() - (bx + g.x() * cell);
			grabY = e.y() - (by + g.y() * cell);
		} else {
			centerGrab(g);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (e.button() != 0 || dragUid < 0) return super.mouseReleased(e);
		Loadout l = loadout();
		Gear g = byUid(l, dragUid);
		dragUid = -1;
		if (g == null) return true;
		if (overBoard(e.x(), e.y())) {
			Gear c = candidate(g, e.x(), e.y());
			if (c.equals(g)) return true;
			if (GearMath.canPlace(l.gears(), c, l.power())) {
				send(0, g.uid(), c.x(), c.y(), c.rot());
				Draw.sound(SoundEvents.NOTE_BLOCK_BELL, 1.2f);
			} else {
				Draw.sound(SoundEvents.VILLAGER_NO, 1f);
			}
		} else if (dragFromBoard) {
			send(1, g.uid(), 0, 0, false);
			Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 0.8f);
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (!overList(x, y)) return super.mouseScrolled(x, y, sx, sy);
		scroll -= (int) Math.round(sy * ROW);
		clampScroll(loadout());
		return true;
	}

	private void clampScroll(Loadout l) {
		scroll = Math.max(0, Math.min(scroll, l.gears().size() * ROW - lh));
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_R) {
			rotate();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		mouseX = mx;
		mouseY = my;
		Loadout l = loadout();
		clampScroll(l);
		Gear sel = byUid(l, selected);
		Gear drag = byUid(l, dragUid);

		drawBoard(g, l, drag);
		drawList(g, l);

		Gear shown = drag;
		if (shown == null) shown = boardGearAt(l, mx, my);
		if (shown == null) shown = listGearAt(l, mx, my);
		if (shown == null) shown = sel;
		drawInfo(g, l, shown, drag);

		int oil = sel == null ? -1 : GearMath.oilFor(sel.level());
		upgrade.active = sel != null && canUpgrade(l, sel);
		upgrade.setMessage(Component.literal(sel == null ? "強化" : sel.kind().wild() ? "強化不可" : oil < 0 ? "最大Lv" : "強化 油" + oil));
		super.extractRenderState(g, mx, my, partial);

		if (drag != null) {
			Gear r = drag.at(0, 0, dragRot);
			Draw.gearPlate(g, drag.kind(), (int) (mx - grabX), (int) (my - grabY), r.w(), r.h(), cell, Draw.spin());
		}
	}

	private void drawBoard(GuiGraphicsExtractor g, Loadout l, Gear drag) {
		int board = cell * 4;
		g.fill(bx - 2, by - 2, bx + board + 2, by + board + 2, Draw.BRASS);
		g.fill(bx - 1, by - 1, bx + board + 1, by + board + 1, Draw.WOOD_DARK);
		for (int i = 0; i < 4; i++) {
			for (int j = 0; j < 4; j++) {
				int x = bx + i * cell, y = by + j * cell;
				g.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, Draw.WOOD);
				Draw.disc(g, x + cell / 2, y + cell / 2, 1, Draw.BRASS_DARK);
			}
		}
		for (Gear gear : l.gears()) {
			if (!gear.placed() || gear.uid() == dragUid) continue;
			int x = bx + gear.x() * cell, y = by + gear.y() * cell;
			Draw.gearPlate(g, gear.kind(), x, y, gear.w(), gear.h(), cell, Draw.spin());
			Draw.outlined(g, "Lv" + gear.level(), x + 2, y + gear.h() * cell - 8, 0.7f, Draw.WHITE);
			if (gear.uid() == selected) g.outline(x, y, gear.w() * cell, gear.h() * cell, Draw.WHITE);
			if (GearMath.mesh(l.gears(), gear) > 0) meshMark(g, x + gear.w() * cell - 6, y + 6);
		}
		if (drag != null && overBoard(mouseX, mouseY)) {
			Gear c = candidate(drag, mouseX, mouseY);
			int color = GearMath.canPlace(l.gears(), c, l.power()) ? 0x9060E060 : 0x90F04030;
			int x0 = bx + Math.max(0, c.x()) * cell, y0 = by + Math.max(0, c.y()) * cell;
			int x1 = bx + Math.min(4, c.x() + c.w()) * cell, y1 = by + Math.min(4, c.y() + c.h()) * cell;
			if (x1 > x0 && y1 > y0) g.fill(x0, y0, x1, y1, color);
		}
	}

	/** 噛み合いの印（小さい光る歯）。 */
	private static void meshMark(GuiGraphicsExtractor g, int cx, int cy) {
		int color = System.currentTimeMillis() / 400 % 2 == 0 ? 0xFFFFF2A8 : 0xFFE2C373;
		g.fill(cx - 4, cy - 4, cx + 5, cy + 5, Draw.WOOD_DARK);
		g.fill(cx - 1, cy - 3, cx + 2, cy + 4, color);
		g.fill(cx - 3, cy - 1, cx + 4, cy + 2, color);
		g.fill(cx - 2, cy - 2, cx + 3, cy + 3, color);
		g.fill(cx, cy, cx + 1, cy + 1, Draw.WOOD_DARK);
	}

	private void drawList(GuiGraphicsExtractor g, Loadout l) {
		Draw.paper(g, lx - 2, by - 2, lw + 4, lh + 4);
		List<Gear> list = sorted(l);
		if (list.isEmpty()) Draw.wrapped(g, "歯車はまだ無い。仕事で手に入る。", lx + 4, by + 4, lw - 8, 3, Draw.INK_SOFT);
		g.enableScissor(lx, by, lx + lw, by + lh);
		for (int i = 0; i < list.size(); i++) {
			int y = by + i * ROW - scroll;
			if (y + ROW <= by || y >= by + lh) continue;
			Gear gear = list.get(i);
			if (gear.uid() == selected) g.fill(lx, y, lx + lw, y + ROW, Draw.BRASS_LIGHT);
			g.fill(lx, y + ROW - 1, lx + lw, y + ROW, Draw.PAPER_DARK);
			Draw.wheel(g, lx + 10, y + 9, 6, gear.placed() ? Draw.spin() : 0f, gear.kind().color.argb);
			String name = gear.kind().jaName + " Lv" + gear.level();
			Draw.text(g, name, lx + 21, y + 2, Draw.fit(name, lw - 24, 1f), Draw.INK, false);
			String sub = gear.kind().w + "×" + gear.kind().h + " 動力" + gear.kind().cost + (gear.placed() ? " 装着中" : "");
			Draw.text(g, sub, lx + 21, y + 11, Draw.fit(sub, lw - 24, 0.8f), gear.placed() ? Draw.RED : Draw.INK_SOFT, false);
		}
		g.disableScissor();
		int total = list.size() * ROW;
		if (total > lh) {
			int bar = Math.max(8, lh * lh / total);
			int y = by + (lh - bar) * scroll / (total - lh);
			g.fill(lx + lw - 2, y, lx + lw, y + bar, Draw.BRASS_DARK);
		}
	}

	private void drawInfo(GuiGraphicsExtractor g, Loadout l, Gear gear, Gear drag) {
		Draw.paper(g, px - 2, bottomY, pw + 4, BOTTOM);
		int x = px + 4, w = pw - 8, y = bottomY + 5;
		if (gear == null) {
			Draw.wrapped(g, "歯車をドラッグして盤へ。右クリックかRで回転。盤の外へ落とすと外す。同じ色が辺で接すると噛み合う。", x, y, w, 3, Draw.INK);
		} else {
			GearType k = gear.kind();
			String head = k.jaName + " Lv" + gear.level() + "　動力" + k.cost;
			double mesh = GearMath.mesh(l.gears(), gear);
			if (mesh > 0) head += "　噛み合い+" + Math.round(mesh * 100) + "%";
			Draw.text(g, head, x, y, Draw.fit(head, w, 1f), Draw.darken(k.color.argb, 0.65f), false);
			y = Draw.wrapped(g, effects(k, gear.level(), mesh), x, y + 11, w, 2, Draw.INK);
		}
		String warn = null;
		if (drag != null && overBoard(mouseX, mouseY)) {
			Gear c = candidate(drag, mouseX, mouseY);
			if (!GearMath.canPlace(l.gears(), c, l.power())) warn = "置けない（はみ出し・重なり・同じ種類・動力不足）";
		} else if (ClientState.mission.active()) {
			warn = "仕事中の付け替えは作業台の近くだけ";
		}
		if (warn != null) Draw.text(g, warn, x, bottomY + 37, Draw.fit(warn, w, 1f), Draw.RED, false);
		String stock = "動力 " + GearMath.usedPower(l.gears()) + "/" + l.power() + "　油 " + l.oil() + "　持ち物 " + l.gears().size();
		Draw.text(g, stock, x, bottomY + BOTTOM - 15, Draw.fit(stock, pw - 98, 1f), Draw.INK, false);
	}

	/** 今のレベルと噛み合いを反映した効果の文。 */
	private static String effects(GearType k, int level, double mesh) {
		if (k.wild()) return k.text;
		StringBuilder s = new StringBuilder();
		for (Map.Entry<Stat, Double> e : k.effects.entrySet()) {
			double v = e.getValue() * (1 + 0.25 * (level - 1)) * (1 + mesh);
			// 元の説明文の数字だけを差し替える
			s.append(k.text.replaceAll("[+-]\\d+%", (v >= 0 ? "+" : "-") + Math.round(Math.abs(v) * 100) + "%"));
		}
		return s.toString();
	}
}
