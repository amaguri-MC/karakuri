package amaguri.karakuri.ui;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearText;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.GearActionPayload;
import amaguri.karakuri.panel.Guide;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 歯車盤。左に6×5の盤、右に絞り込みと並べ替えの付いた持ち物、下に説明・合計・道具の数字。変更はサーバーに頼むだけ。 */
final class BoardScreen extends TabScreen {
	private static final int ROW = 21, BOTTOM = 80, CHIPS = 15, SORTS = 12;
	private static final int W = GearMath.BOARD_W, H = GearMath.BOARD_H;
	private static final String[] MODES = {"説明", "合計", "道具"}, ORDERS = {"種類順", "レベル順", "新しい順", "動力順"};

	/** 開き直しても同じ見方で始める。 */
	private static int filter, order, mode;

	private int cell, bx, by, lx, lw, lh, listY, px, pw, bottomY;
	private int scroll, panelScroll, panelLong;
	private int selected = -1;
	private int dragUid = -1;
	private boolean dragFromBoard;
	private boolean dragRot;
	private double grabX, grabY;
	private int mouseX, mouseY;
	private Button upgrade;

	/** 撮影用。mode は 0=説明 1=合計 2=道具。 */
	static BoardScreen showing(int filter, int mode, int uid) {
		BoardScreen s = new BoardScreen();
		BoardScreen.filter = filter;
		BoardScreen.mode = mode;
		s.selected = uid;
		return s;
	}

	BoardScreen() {
		super("歯車盤", 0);
	}

	@Override
	protected void init() {
		cell = Math.max(14, Math.min(36, Math.min((height - 4 - TABS - 6 - BOTTOM) / H, (width - 16) * 11 / 20 / W)));
		int bw = cell * W, bh = cell * H;
		lw = Math.max(90, Math.min(210, width - bw - 20));
		pw = bw + 8 + lw;
		px = (width - pw) / 2;
		int top = Math.max(2, (height - (TABS + bh + 4 + BOTTOM)) / 2);
		bx = px;
		by = top + TABS;
		addTabs(top);
		lx = bx + bw + 8;
		listY = by + CHIPS + SORTS;
		lh = bh - CHIPS - SORTS;
		bottomY = by + bh + 4;
		upgrade = addRenderableWidget(Button.builder(Component.literal("強化"), b -> upgrade())
			.bounds(px + pw - 88, bottomY + BOTTOM - 20, 84, 17).build());
	}

	private static LocalPlayer me() {
		return Minecraft.getInstance().player;
	}

	private Loadout loadout() {
		var p = me();
		return p == null ? Loadout.EMPTY : Loadout.get(p);
	}

	private static Gear byUid(Loadout l, int uid) {
		for (Gear g : l.gears()) if (g.uid() == uid) return g;
		return null;
	}

	/** 絞り込んで並べた持ち物。 */
	private static List<Gear> shown(Loadout l) {
		GearType.Color[] colors = GearType.Color.values();
		List<Gear> list = new ArrayList<>();
		for (Gear g : l.gears()) {
			if (filter == 0 || (filter > colors.length ? g.placed() : g.kind().has(colors[filter - 1]))) list.add(g);
		}
		Comparator<Gear> kind = Comparator.<Gear>comparingInt(g -> g.kind().color.ordinal()).thenComparingInt(g -> g.kind().ordinal()).thenComparingInt(g -> -g.level());
		Comparator<Gear> by = switch (order) {
			case 1 -> Comparator.<Gear>comparingInt(g -> -g.level()).thenComparing(kind);
			case 2 -> Comparator.comparingInt(g -> -g.uid());
			case 3 -> Comparator.<Gear>comparingInt(g -> g.kind().cost).thenComparing(kind);
			default -> kind;
		};
		list.sort(by.thenComparingInt(Gear::uid));
		return list;
	}

	private boolean overBoard(double x, double y) {
		return x >= bx && y >= by && x < bx + cell * W && y < by + cell * H;
	}

	private boolean overList(double x, double y) {
		return x >= lx && y >= listY && x < lx + lw && y < listY + lh;
	}

	private boolean overPanel(double x, double y) {
		return x >= px && y >= bottomY && x < px + pw && y < bottomY + BOTTOM;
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
		int i = (int) (y - listY + scroll) / ROW;
		List<Gear> list = shown(l);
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

	// ===== 小さな押し所 =====

	/** 絞り込みの札の数: 全部・色ごと・装着中。 */
	private static int chips() {
		return GearType.Color.values().length + 2;
	}

	private int chipX(int i) {
		return lx + lw * i / chips();
	}

	/** 絞り込み・並べ替え・下の札を押したか。 */
	private boolean press(double x, double y) {
		if (x >= lx && x < lx + lw && y >= by && y < by + CHIPS + SORTS) {
			if (y < by + CHIPS) {
				for (int i = 0; i < chips(); i++) if (x < chipX(i + 1)) {
					filter = filter == i ? 0 : i;
					break;
				}
			} else {
				order = (order + 1) % ORDERS.length;
			}
			scroll = 0;
			Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1.2f);
			return true;
		}
		for (int i = 0; i < MODES.length; i++) {
			int mx = modeX(i);
			if (x >= mx && x < mx + 30 && y >= bottomY + 3 && y < bottomY + 15) {
				mode = i;
				panelScroll = 0;
				Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1.2f);
				return true;
			}
		}
		return false;
	}

	private int modeX(int i) {
		return px + pw - 4 - 32 * (MODES.length - i);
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
		if (press(e.x(), e.y())) return true;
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
		if (overPanel(x, y) && mode > 0) {
			panelScroll -= (int) Math.round(sy * 10);
			return true;
		}
		if (!overList(x, y)) return super.mouseScrolled(x, y, sx, sy);
		scroll -= (int) Math.round(sy * ROW);
		clampScroll(shown(loadout()).size());
		return true;
	}

	private void clampScroll(int rows) {
		scroll = Math.max(0, Math.min(scroll, rows * ROW - lh));
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_R) {
			rotate();
			return true;
		}
		return super.keyPressed(e);
	}

	// ===== 描く =====

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		mouseX = mx;
		mouseY = my;
		Loadout l = loadout();
		Gear sel = byUid(l, selected);
		Gear drag = byUid(l, dragUid);

		drawBoard(g, l, drag);
		drawFilters(g, l);
		drawList(g, l);

		Gear shown = drag;
		if (shown == null) shown = boardGearAt(l, mx, my);
		if (shown == null) shown = listGearAt(l, mx, my);
		if (shown == null) shown = sel;
		drawPanel(g, l, shown, drag);

		int oil = sel == null ? -1 : GearMath.oilFor(sel.level());
		upgrade.visible = mode == 0;
		upgrade.active = mode == 0 && sel != null && canUpgrade(l, sel);
		upgrade.setMessage(Component.literal(sel == null ? "強化" : sel.kind().wild() ? "強化不可" : oil < 0 ? "最大Lv" : "強化 油" + oil));
		super.extractRenderState(g, mx, my, partial);

		if (drag != null) {
			Gear r = drag.at(0, 0, dragRot);
			Draw.gearPlate(g, drag.kind(), (int) (mx - grabX), (int) (my - grabY), r.w(), r.h(), cell, Draw.spin());
		}
	}

	private void drawBoard(GuiGraphicsExtractor g, Loadout l, Gear drag) {
		int bw = cell * W, bh = cell * H;
		g.fill(bx - 2, by - 2, bx + bw + 2, by + bh + 2, Draw.BRASS);
		g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, Draw.WOOD_DARK);
		for (int i = 0; i < W; i++) {
			for (int j = 0; j < H; j++) {
				int x = bx + i * cell, y = by + j * cell;
				g.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, Draw.WOOD);
				Draw.disc(g, x + cell / 2, y + cell / 2, 1, Draw.BRASS_DARK);
			}
		}
		for (Gear gear : l.gears()) {
			if (!gear.placed() || gear.uid() == dragUid) continue;
			int x = bx + gear.x() * cell, y = by + gear.y() * cell;
			Draw.gearPlate(g, gear.kind(), x, y, gear.w(), gear.h(), cell, Draw.spin());
			Draw.outlined(g, gear.kind().wild() ? "暴" : "Lv" + gear.level(), x + 2, y + gear.h() * cell - 10, 1f, Draw.WHITE);
			if (gear.uid() == selected) g.outline(x, y, gear.w() * cell, gear.h() * cell, Draw.WHITE);
			if (GearMath.mesh(l.gears(), gear) > 0) meshMark(g, x + gear.w() * cell - 6, y + 6);
		}
		if (drag != null && overBoard(mouseX, mouseY)) {
			Gear c = candidate(drag, mouseX, mouseY);
			int color = GearMath.canPlace(l.gears(), c, l.power()) ? 0x9060E060 : 0x90F04030;
			int x0 = bx + Math.max(0, c.x()) * cell, y0 = by + Math.max(0, c.y()) * cell;
			int x1 = bx + Math.min(W, c.x() + c.w()) * cell, y1 = by + Math.min(H, c.y() + c.h()) * cell;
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

	/** 色の札と、並べ替え・集めた種類の行。 */
	private void drawFilters(GuiGraphicsExtractor g, Loadout l) {
		GearType.Color[] colors = GearType.Color.values();
		for (int i = 0; i < chips(); i++) {
			int x0 = chipX(i), x1 = chipX(i + 1) - 1;
			int c = i == 0 ? Draw.BRASS : i > colors.length ? Draw.RED : colors[i - 1].argb;
			boolean on = filter == i;
			g.fill(x0, by - 2, x1, by + CHIPS - 2, on ? Draw.WHITE : Draw.WOOD_DARK);
			g.fill(x0 + 1, by - 1, x1 - 1, by + CHIPS - 3, on ? c : Draw.darken(c, 0.62f));
			String s = i == 0 ? "全" : i > colors.length ? "着" : colors[i - 1].jaName.substring(0, 1);
			Draw.centered(g, s, (x0 + x1) / 2f, by + 1, x1 - x0 - 2, 1f, Draw.WHITE);
		}
		Set<GearType> kinds = new HashSet<>();
		for (Gear gear : l.gears()) kinds.add(gear.kind());
		int y = by + CHIPS;
		String name = filter == 0 ? "全部" : filter > colors.length ? "装着中" : colors[filter - 1].jaName;
		String left = name + "・" + ORDERS[order] + " ⇅", right = kinds.size() + "/" + GearType.values().length + "種";
		int rw = font.width(right);
		Draw.outlined(g, left, lx + 1, y, Draw.fit(left, lw - rw - 6, 1f), Draw.BRASS_LIGHT);
		Draw.outlined(g, right, lx + lw - rw - 1, y, 1f, Draw.WHITE);
	}

	private void drawList(GuiGraphicsExtractor g, Loadout l) {
		Draw.paper(g, lx - 2, listY - 2, lw + 4, lh + 4);
		List<Gear> list = shown(l);
		clampScroll(list.size());
		if (list.isEmpty()) Draw.wrapped(g, l.gears().isEmpty() ? "歯車はまだ無い。仕事で手に入る。" : "この色の歯車はまだ無い。", lx + 4, listY + 4, lw - 8, 3, Draw.INK_SOFT);
		g.enableScissor(lx, listY, lx + lw, listY + lh);
		for (int i = 0; i < list.size(); i++) {
			int y = listY + i * ROW - scroll;
			if (y + ROW <= listY || y >= listY + lh) continue;
			Gear gear = list.get(i);
			GearType k = gear.kind();
			if (gear.uid() == selected) g.fill(lx, y, lx + lw, y + ROW, Draw.BRASS_LIGHT);
			else if (gear.placed()) g.fill(lx, y, lx + lw, y + ROW, 0xFFE4D3A6);
			g.fill(lx, y + ROW - 1, lx + lw, y + ROW, Draw.PAPER_DARK);
			if (gear.placed()) g.fill(lx, y, lx + 2, y + ROW - 1, Draw.RED);
			float turn = gear.placed() ? Draw.spin() : 0f;
			Draw.wheel(g, lx + 11, y + 9, 6, turn, k.color.argb);
			if (k.second != null) Draw.wheel(g, lx + 16, y + 14, 4, -turn, k.second.argb);
			String size = k.w + "×" + k.h + " 動" + k.cost;
			int sw = font.width(size);
			Draw.text(g, size, lx + lw - sw - 4, y + 2, 1f, Draw.INK_SOFT, false);
			String name = k.jaName + (k.wild() ? "" : " Lv" + gear.level());
			Draw.text(g, name, lx + 23, y + 2, Draw.fit(name, lw - sw - 31, 1f), Draw.INK, false);
			String sub = GearText.line(k, gear.level(), GearMath.mesh(l.gears(), gear));
			Draw.text(g, sub, lx + 23, y + 11, Draw.fit(sub, lw - 28, 1f), Draw.darken(k.color.argb, 0.6f), false);
		}
		g.disableScissor();
		int total = list.size() * ROW;
		if (total > lh) {
			int bar = Math.max(8, lh * lh / total);
			int y = listY + (lh - bar) * scroll / (total - lh);
			g.fill(lx + lw - 2, y, lx + lw, y + bar, Draw.BRASS_DARK);
		}
	}

	// ===== 下の紙 =====

	private void drawPanel(GuiGraphicsExtractor g, Loadout l, Gear gear, Gear drag) {
		Draw.paper(g, px - 2, bottomY, pw + 4, BOTTOM);
		for (int i = 0; i < MODES.length; i++) {
			int x = modeX(i);
			g.fill(x, bottomY + 3, x + 30, bottomY + 15, i == mode ? Draw.RED : Draw.WOOD);
			Draw.centered(g, MODES[i], x + 15, bottomY + 5, 28, 1f, i == mode ? Draw.WHITE : Draw.PAPER_DARK);
		}
		if (mode == 0) {
			drawInfo(g, l, gear, drag);
			return;
		}
		// まだはめていない歯車を選んでいれば、はめた後の数字も並べる（噛み合いは抜き）
		Gear add = gear != null && !gear.placed() ? gear : null;
		List<Gear> after = null;
		if (add != null) {
			after = new ArrayList<>(l.gears());
			after.replaceAll(o -> o.uid() == add.uid() ? o.at(99, 99, false) : o);
		}
		String head = add != null ? add.kind().jaName + "をはめると" : mode == 1 ? "効果の合計" : "今の傀儡の道具";
		Draw.text(g, head, px + 4, bottomY + 5, Draw.fit(head, modeX(0) - px - 10, 1f), Draw.INK_SOFT, false);
		int top = bottomY + 18, room = BOTTOM - 22;
		panelScroll = Math.max(0, Math.min(panelScroll, panelLong - room));
		g.enableScissor(px, top, px + pw, top + room);
		int end = mode == 1 ? drawTotals(g, l.gears(), after, top - panelScroll) : drawSkills(g, l.gears(), after, top - panelScroll);
		g.disableScissor();
		panelLong = end - (top - panelScroll);
		if (panelLong > room) {
			int bar = Math.max(8, room * room / panelLong);
			int y = top + (room - bar) * panelScroll / (panelLong - room);
			g.fill(px + pw - 3, y, px + pw - 1, y + bar, Draw.BRASS_DARK);
		}
	}

	private static String times(double v) {
		return Math.abs(v - 1) < 0.005 ? "±0" : GearText.percent(v - 1);
	}

	/** 効果の合計。得な変化は緑、損は赤。限りに届いた値には印。 */
	private int drawTotals(GuiGraphicsExtractor g, List<Gear> now, List<Gear> after, int y) {
		int columns = Math.max(1, Math.min(3, (pw - 8) / 125)), w = (pw - 10) / columns, i = 0;
		for (Stat s : Stat.values()) {
			double a = GearMath.stat(now, s), b = after == null ? a : GearMath.stat(after, s);
			if (Math.abs(a - 1) < 0.005 && Math.abs(b - 1) < 0.005) continue;
			int x = px + 4 + i % columns * w, at = y + i / columns * 10;
			boolean full = b >= s.max - 1.0e-6 || b <= s.min + 1.0e-6;
			String v = (after != null && Math.abs(a - b) >= 0.005 ? times(a) + "→" + times(b) : times(b)) + (full ? "限" : "");
			int vw = font.width(v), color = Math.abs(b - 1) < 0.005 ? Draw.INK : GearText.good(s, b - 1) ? 0xFF2F6B3A : Draw.RED;
			String name = GearText.name(s);
			Draw.text(g, name, x, at, Draw.fit(name, w - vw - 10, 1f), Draw.INK, false);
			Draw.text(g, v, x + w - vw - 6, at, 1f, color, false);
			i++;
		}
		if (i == 0) {
			Draw.text(g, "まだ何も変わっていない。", px + 4, y, 1f, Draw.INK_SOFT, false);
			return y + 10;
		}
		return y + (i + columns - 1) / columns * 10;
	}

	/** 道具4つの今の数字。変わる時は下に、はめた後の数字を赤で並べる。 */
	private int drawSkills(GuiGraphicsExtractor g, List<Gear> now, List<Gear> after, int y) {
		LocalPlayer p = me();
		if (p == null) return y;
		Outfit o = Outfit.get(p);
		for (int i = 0; i < o.skills.length; i++) {
			Outfit.Skill s = o.skills[i];
			int cost = cost(now, s), next = after == null ? cost : cost(after, s);
			Draw.text(g, s.jaName() + "　力" + cost + (next == cost ? "" : "→" + next), px + 4, y, 1f, Draw.INK, false);
			String a = Guide.skill(o, i, x -> GearMath.stat(now, x))[2], b = after == null ? a : Guide.skill(o, i, x -> GearMath.stat(after, x))[2];
			y = Draw.wrapped(g, a, px + 10, y + 10, pw - 20, 4, Draw.INK_SOFT);
			if (!a.equals(b)) y = Draw.wrapped(g, "→ " + b, px + 10, y, pw - 20, 4, Draw.RED);
			y += 2;
		}
		return y;
	}

	private static int cost(List<Gear> gears, Outfit.Skill s) {
		return GearMath.cost(s.cost(), GearMath.stat(gears, Stat.SKILL_COST), Loadout.ENERGY * GearMath.stat(gears, Stat.ENERGY_MAX));
	}

	private void drawInfo(GuiGraphicsExtractor g, Loadout l, Gear gear, Gear drag) {
		int x = px + 4, w = pw - 8, y = bottomY + 5, headW = modeX(0) - px - 10;
		if (gear == null) {
			Draw.wrapped(g, "歯車をドラッグして盤へ。右クリックかRで回転。盤の外へ落とすと外す。同じ色が辺で接すると噛み合う。上の札で種類を絞れる。", x, y + 13, w, 3, Draw.INK);
		} else {
			GearType k = gear.kind();
			double mesh = GearMath.mesh(l.gears(), gear);
			String head = k.jaName + (k.wild() ? "" : " Lv" + gear.level()) + "　" + GearText.colors(k) + "　動力" + k.cost + (mesh > 0 ? "　噛み合い+" + Math.round(mesh * 100) + "%" : "");
			Draw.text(g, head, x, y, Draw.fit(head, headW, 1f), Draw.darken(k.color.argb, 0.6f), false);
			y = Draw.wrapped(g, GearText.line(k, gear.level(), mesh), x, y + 13, w, 2, Draw.INK);
			Draw.text(g, k.note, x, y, Draw.fit(k.note, w, 1f), Draw.INK_SOFT, false);
		}
		String warn = null;
		if (drag != null && overBoard(mouseX, mouseY)) {
			Gear c = candidate(drag, mouseX, mouseY);
			if (!GearMath.canPlace(l.gears(), c, l.power())) warn = "置けない（はみ出し・重なり・同じ種類・動力不足）";
		} else if (ClientState.mission.active()) {
			warn = "仕事中の付け替えは作業台の近くだけ";
		}
		if (warn != null) Draw.text(g, warn, x, bottomY + 50, Draw.fit(warn, w, 1f), Draw.RED, false);
		String stock = "動力 " + GearMath.usedPower(l.gears()) + "/" + l.power() + "　油 " + l.oil() + "　持ち物 " + l.gears().size();
		Draw.text(g, stock, x, bottomY + BOTTOM - 14, Draw.fit(stock, pw - 98, 1f), Draw.INK, false);
	}
}
