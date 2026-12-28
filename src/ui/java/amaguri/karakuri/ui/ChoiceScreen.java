package amaguri.karakuri.ui;

import amaguri.karakuri.GearText;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.net.ChoicePayload;
import amaguri.karakuri.net.GearActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 成功報酬の3択。閉じても UiInit に残り、歯車盤のキーで開き直せる。 */
final class ChoiceScreen extends Screen {
	private final ChoicePayload data;
	private final GearType[] kinds;
	private int x, y, cw, ch;

	ChoiceScreen(ChoicePayload data) {
		super(Component.literal("報酬"));
		this.data = data;
		GearType[] all = GearType.values();
		kinds = new GearType[] {all[Math.floorMod(data.a(), all.length)], all[Math.floorMod(data.b(), all.length)], all[Math.floorMod(data.c(), all.length)]};
	}

	@Override
	protected void init() {
		cw = Math.min(120, (width - 20) / 3);
		ch = Math.min(150, height - 70);
		x = (width - (cw * 3 + 8)) / 2;
		y = Math.max(22, (height - ch - 26) / 2);
		addRenderableWidget(Button.builder(Component.literal("あとで選ぶ"), b -> onClose())
			.bounds(width / 2 - 104, y + ch + 6, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("歯車盤を見る"), b -> Minecraft.getInstance().gui.setScreen(new BoardScreen()))
			.bounds(width / 2 + 4, y + ch + 6, 100, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static boolean owned(GearType k) {
		var p = Minecraft.getInstance().player;
		return p != null && Loadout.get(p).gears().stream().anyMatch(g -> g.kind() == k);
	}

	private int cardAt(double mx, double my) {
		for (int i = 0; i < 3; i++) {
			int cx = x + i * (cw + 4);
			if (mx >= cx && mx < cx + cw && my >= y && my < y + ch) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		int i = cardAt(e.x(), e.y());
		if (e.button() != 0 || i < 0 || UiInit.pendingChoice != data) return false;
		UiInit.pendingChoice = null;
		ClientPlayNetworking.send(new GearActionPayload(3, 0, i, 0, false));
		Draw.sound(SoundEvents.PLAYER_LEVELUP, 1.4f);
		onClose();
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0xB0100A06);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		String head = "報酬の歯車をひとつ選ぶ";
		Draw.outlined(g, head, width / 2f - font.width(head) / 2f, y - 14, 1f, Draw.BRASS_LIGHT);
		int hover = cardAt(mx, my);
		for (int i = 0; i < 3; i++) {
			GearType k = kinds[i];
			int cx = x + i * (cw + 4);
			Draw.paper(g, cx, y, cw, ch);
			if (i == hover) g.outline(cx - 2, y - 2, cw + 4, ch + 4, Draw.WHITE);
			Draw.wheel(g, cx + cw / 2, y + 24, 14, i == hover ? Draw.spin() : 0f, k.color.argb);
			if (k.second != null) Draw.wheel(g, cx + cw / 2 + 15, y + 32, 7, i == hover ? -Draw.spin() : 0f, k.second.argb);
			Draw.centered(g, k.jaName, cx + cw / 2f, y + 45, cw - 8, 1.2f, Draw.INK);
			Draw.centered(g, GearText.colors(k) + " " + k.w + "×" + k.h + " 動力" + k.cost + (owned(k) ? "" : " 初めて"), cx + cw / 2f, y + 58, cw - 8, 1f, Draw.INK_SOFT);
			int next = Draw.wrapped(g, GearText.line(k, 1, 0).replace('／', '\n'), cx + 6, y + 72, cw - 12, Math.max(1, (ch - 76) / 10), Draw.INK);
			Draw.wrapped(g, k.note, cx + 6, next + 3, cw - 12, Math.max(0, (y + ch - next - 6) / 10), Draw.INK_SOFT);
		}
		super.extractRenderState(g, mx, my, partial);
	}
}
