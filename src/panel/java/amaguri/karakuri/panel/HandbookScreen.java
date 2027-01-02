package amaguri.karakuri.panel;

import amaguri.karakuri.Outfit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Pose;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 密偵手帳。左に今の人形、右にタブ付きの説明。Escで開き、左上のボタンからゲームメニューへ行ける。 */
final class HandbookScreen extends Screen {
	private static final String[] TABS = {"道具", "武器", "歯車", "操作"};
	private static final int TAB_H = 15;
	/** 開き直しても同じページにする。 */
	private static int tab;

	private final float[] scroll = new float[TABS.length];
	private Pages pages;
	private int bx, by, bw, bh, spine;
	/** 右ページの本文の枠。 */
	private int cx, cy, cw, ch;
	private float turn = 20;
	private boolean turning, barDrag;

	HandbookScreen() {
		super(Component.literal("密偵手帳"));
	}

	@Override
	protected void init() {
		bw = Math.min(width - 8, 430);
		bh = Math.min(height - 28, 260);
		bx = (width - bw) / 2;
		by = Math.max(24, (height - bh) / 2);
		addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("≡ ゲームメニュー"),
			b -> Minecraft.getInstance().gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true))).bounds(4, 3, 96, 18).build());
		spine = bx + Math.max(94, Math.min(144, bw * 33 / 100));
		cx = spine + 8;
		cy = by + 8 + TAB_H + 3;
		cw = bx + bw - 14 - cx;
		ch = by + bh - 9 - cy;
	}

	@Override
	public boolean isPauseScreen() {
		// 1人の時はバニラのメニューと同じく世界が止まる
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (Minecraft.getInstance().options.keyInventory.matches(e)) {
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0x90100A06);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		super.extractRenderState(g, mx, my, partial);
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return;
		// 題字。左上のボタンと重ならない幅で右へ寄せる
		String title = "Puppeteers -糸を引くものたち-";
		int tw = Math.min(width - 112, font.width(title));
		Pen.fit(g, title, width - 6 - tw, 8, tw, 1f, Pen.BRASS_LIGHT);
		Pen.book(g, bx, by, bw, bh, spine);
		drawDoll(g, p);
		drawTabs(g);
		pages = Pages.build(tab, p, cw);
		scroll[tab] = Math.max(0, Math.min(maxScroll(), scroll[tab]));
		g.enableScissor(cx - 1, cy, cx + cw + 1, cy + ch);
		pages.draw(g, cx, cy - (int) scroll[tab], cy, cy + ch);
		g.disableScissor();
		if (maxScroll() > 0) {
			int x = cx + cw + 3;
			int len = Math.max(12, ch * ch / pages.height());
			int y = cy + (int) ((ch - len) * scroll[tab] / maxScroll());
			g.fill(x, cy, x + 3, cy + ch, Pen.SHADE);
			g.fill(x, y, x + 3, y + len, Pen.BRASS_DARK);
		}
	}

	private int maxScroll() {
		return pages == null ? 0 : Math.max(0, pages.height() - ch);
	}

	private void drawDoll(GuiGraphicsExtractor g, LocalPlayer p) {
		Outfit o = Outfit.get(p);
		int x = bx + 9, w = spine - x - 7, y = by + 10;
		Pen.fit(g, o.jaName, x, y, w, 1.25f, Pen.RED);
		Pen.fit(g, o.text, x, y + 13, w, 1f, Pen.INK);
		Pen.fit(g, "向いている仕事", x, y + 25, w, 1f, Pen.SOFT);
		Pen.fit(g, o.best == null ? "どれでも" : o.best.jaName, x, y + 35, w, 1f, Pen.INK);
		int top = y + 47, bottom = by + bh - 20;
		if (bottom - top < 30) return;
		g.fill(x, top, x + w, bottom, Pen.SHADE);
		g.outline(x, top, w, bottom - top, Pen.BRASS_DARK);
		g.fill(x + 6, bottom - 7, x + w - 6, bottom - 5, Pen.BRASS);

		EntityRenderState s = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(p, 1.0f);
		s.lightCoords = 15728880;
		s.shadowPieces.clear();
		s.outlineColor = 0;
		s.nameTag = null;
		if (s instanceof LivingEntityRenderState l) {
			l.bodyRot = 180 + turn;
			l.yRot = 0;
			l.xRot = 0;
			l.pose = Pose.STANDING;
			l.isInvisible = false;
			l.boundingBoxHeight /= l.scale;
			l.scale = 1;
		}
		int size = Math.max(10, (int) Math.min((bottom - top - 12) / 2.3f, w / 1.4f));
		g.enableScissor(x + 1, top + 1, x + w - 1, bottom - 1);
		g.entity(s, size, new Vector3f(0, s.boundingBoxHeight / 2 + 0.0625f, 0),
			new Quaternionf().rotateZ((float) Math.PI), new Quaternionf(), x, top, x + w, bottom);
		g.disableScissor();
		Pen.fit(g, "ドラッグで回す", x, bottom + 3, w, 1f, Pen.SOFT);
	}

	private void drawTabs(GuiGraphicsExtractor g) {
		for (int i = 0; i < TABS.length; i++) {
			int x0 = tabX(i), x1 = tabX(i + 1) - 2;
			boolean on = i == tab;
			g.fill(x0, by + 6, x1, by + 8 + TAB_H - (on ? 0 : 2), on ? Pen.RED : Pen.LEATHER);
			g.fill(x0 + 1, by + 6, x1 - 1, by + 7, Pen.BRASS_LIGHT);
			Pen.fit(g, TABS[i], (x0 + x1 - font.width(TABS[i])) / 2f, by + 10, x1 - x0 - 2, 1f, on ? Pen.PAPER : Pen.SHADE);
		}
		g.fill(cx - 1, cy - 2, cx + cw + 6, cy - 1, Pen.BRASS);
	}

	private int tabX(int i) {
		return cx + i * (cw + 6) / TABS.length;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.keyInventory.matchesMouse(e)) {
			onClose();
			return true;
		}
		if (e.button() != 0) return super.mouseClicked(e, doubleClick);
		double x = e.x(), y = e.y();
		if (y >= by + 6 && y < by + 8 + TAB_H) {
			for (int i = 0; i < TABS.length; i++) {
				if (x >= tabX(i) && x < tabX(i + 1) - 2) {
					tab = i;
					pages = null;
					mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1f));
					return true;
				}
			}
		}
		if (x >= bx && x < spine && y >= by && y < by + bh) {
			turning = true;
			return true;
		}
		if (x >= cx + cw + 1 && x < cx + cw + 8 && y >= cy && y < cy + ch) {
			barDrag = true;
			return true;
		}
		if (pages != null && x >= cx && x < cx + cw && y >= cy && y < cy + ch && pages.click(y - cy + (int) scroll[tab])) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (turning) {
			turn += (float) dx * 2.5f;
			return true;
		}
		if (barDrag && pages != null) {
			scroll[tab] += (float) (dy * pages.height() / ch);
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		turning = false;
		barDrag = false;
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (x < spine) turn += (float) scrollY * 20;
		else scroll[tab] = (float) Math.max(0, Math.min(maxScroll(), scroll[tab] - scrollY * 20));
		return true;
	}
}
