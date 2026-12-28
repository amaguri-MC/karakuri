package amaguri.karakuri.ui;

import amaguri.karakuri.MissionType;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stage;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.net.StartMissionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 仕事選び。紙の指令書を縦に4枚。 */
final class MissionScreen extends TabScreen {
	private int x, top, w, h;
	private int selected = -1;
	private Button start;
	/** 舞台。-1 はおまかせ。 */
	private int stage = -1;
	private final Button[] stages = new Button[Stage.values().length + 1];

	MissionScreen() {
		super("仕事選び", 1);
	}

	@Override
	protected void init() {
		int n = MissionType.values().length;
		w = Math.min(300, width - 16);
		x = (width - w) / 2;
		h = Math.max(30, Math.min(46, (height - TABS - 58) / n - 3));
		int head = Math.max(1, (height - (TABS + 13 + n * (h + 3) + 40)) / 2);
		addTabs(head);
		top = head + TABS + 13;
		int y = top + n * (h + 3) + 1;
		int sw = (w - (stages.length - 1) * 2) / stages.length;
		for (int i = 0; i < stages.length; i++) {
			int value = i - 1;
			String name = value < 0 ? "おまかせ" : Stage.values()[value].jaName;
			stages[i] = addRenderableWidget(Button.builder(Component.literal(name), b -> {
				stage = value;
				for (int k = 0; k < stages.length; k++) stages[k].active = k != stage + 1;
			}).bounds(x + i * (sw + 2), y, sw, 16).build());
			stages[i].active = value != stage;
		}
		y += 18;
		start = addRenderableWidget(Button.builder(Component.literal("この仕事を始める"), b -> begin())
			.bounds(width / 2 - 70, y, 140, 20).build());
	}

	private void begin() {
		if (selected < 0 || ClientState.mission.active()) return;
		ClientPlayNetworking.send(new StartMissionPayload(selected, stage));
		Draw.sound(SoundEvents.NOTE_BLOCK_BELL, 0.8f);
		onClose();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		for (int i = 0; i < MissionType.values().length; i++) {
			int y = top + i * (h + 3);
			if (e.button() == 0 && e.x() >= x && e.x() < x + w && e.y() >= y && e.y() < y + h) {
				selected = i;
				Draw.sound(SoundEvents.BOOK_PAGE_TURN, 1f);
				return true;
			}
		}
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		boolean busy = ClientState.mission.active();
		String head = busy ? "仕事の最中だ" : "今夜の指令書";
		Draw.outlined(g, head, width / 2f - font.width(head) / 2f, top - 13, 1f, Draw.BRASS_LIGHT);
		MissionType[] types = MissionType.values();
		for (int i = 0; i < types.length; i++) {
			int y = top + i * (h + 3);
			Draw.paper(g, x, y, w, h);
			if (i == selected) {
				g.outline(x - 2, y - 2, w + 4, h + 4, Draw.WHITE);
				g.fill(x + 3, y + 3, x + 7, y + h - 3, Draw.RED);
			}
			g.text(font, types[i].jaName, x + 11, y + 4, Draw.RED, false);
			String no = "指令 " + (i + 1);
			g.text(font, no, x + w - 6 - font.width(no), y + 4, Draw.INK_SOFT, false);
			for (Outfit o : Outfit.values()) {
				if (o.best != types[i]) continue;
				String rec = "おすすめ外装: " + o.jaName;
				int left = x + 15 + font.width(types[i].jaName);
				float sc = Draw.fit(rec, x + w - 12 - font.width(no) - left, 1f);
				Draw.text(g, rec, left, y + 5, sc, Draw.INK_SOFT, false);
			}
			Draw.wrapped(g, types[i].goal, x + 11, y + 15, w - 17, (h - 14) / 10, Draw.INK);
		}
		start.active = selected >= 0 && !busy;
		super.extractRenderState(g, mx, my, partial);
	}
}
