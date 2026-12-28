package amaguri.karakuri.ui;

import amaguri.karakuri.MissionType;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Progress;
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
	private int seen = -1;
	/** 初めて開いた時だけ、いま挑む舞台を選んでおく。 */
	private boolean picked;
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
		if (!picked) {
			picked = true;
			for (Stage s : Stage.values()) if (Progress.open(mask(), s)) stage = s.ordinal();
		}
		int sw = (w - (stages.length - 1) * 2) / stages.length;
		for (int i = 0; i < stages.length; i++) {
			int value = i - 1;
			String name = value < 0 ? "おまかせ" : Stage.values()[value].jaName;
			stages[i] = addRenderableWidget(Button.builder(Component.literal(name), b -> {
				stage = value;
				refresh();
			}).bounds(x + i * (sw + 2), y, sw, 16).build());
		}
		refresh();
		y += 18;
		start = addRenderableWidget(Button.builder(Component.literal("この仕事を始める"), b -> begin())
			.bounds(width / 2 - 70, y, 140, 20).build());
	}

	private static int mask() {
		var p = net.minecraft.client.Minecraft.getInstance().player;
		return p == null ? 0 : Progress.mask(p);
	}

	/** 開いている舞台だけ押せる。 */
	private void refresh() {
		seen = mask();
		if (stage >= 0 && !Progress.open(seen, Stage.values()[stage])) stage = -1;
		for (int k = 0; k < stages.length; k++) {
			Stage s = k == 0 ? null : Stage.values()[k - 1];
			boolean open = s == null || Progress.open(seen, s);
			stages[k].active = open && k != stage + 1;
			if (s != null) stages[k].setMessage(Component.literal(open ? (Progress.count(seen, s) == MissionType.values().length ? "済 " : "") + s.jaName : "？ 未開放"));
		}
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
		if (seen != mask()) refresh();
		String head = busy ? "仕事の最中だ" : "今夜の指令書";
		for (Stage s : Stage.values()) {
			if (busy || Progress.open(seen, s)) continue;
			Stage before = Stage.values()[s.ordinal() - 1];
			head = before.jaName + "の仕事をすべて成功させると、次の舞台が開く（" + Progress.count(seen, before) + "/" + MissionType.values().length + "）";
			break;
		}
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
			StringBuilder names = new StringBuilder();
			for (Outfit o : Outfit.values()) if (o.best == types[i]) names.append(names.isEmpty() ? "" : "・").append(o.jaName);
			if (!names.isEmpty()) {
				String rec = "お勧め傀儡: " + names;
				int left = x + 15 + font.width(types[i].jaName);
				float sc = Draw.fit(rec, x + w - 12 - font.width(no) - left, 1f);
				Draw.text(g, rec, left, y + 5, sc, Draw.INK_SOFT, false);
			}
			// 右下: 舞台ごとの判子。成功=朱の「済」、まだ=空の枠、未開放=薄い枠
			Stage[] all = Stage.values();
			for (int k = 0; k < all.length; k++) {
				boolean done = Progress.cleared(seen, all[k], types[i]), open = Progress.open(seen, all[k]);
				int bx = x + w - 8 - (all.length - k) * 25, by = y + h - 16;
				int edge = done ? Draw.RED : open ? Draw.INK_SOFT : 0x506B573D;
				if (done) g.fill(bx, by, bx + 23, by + 12, Draw.RED);
				g.outline(bx, by, 23, 12, edge);
				if (k == stage) g.outline(bx - 1, by - 1, 25, 14, Draw.BRASS);
				String mark = (all[k] == Stage.MANSION ? "屋" : all[k] == Stage.FOUNDRY ? "鋳" : "停") + (done ? "済" : "");
				g.text(font, mark, bx + (23 - font.width(mark)) / 2, by + 2, done ? Draw.WHITE : edge, false);
			}
			Draw.wrapped(g, types[i].goal, x + 11, y + 15, w - 96, (h - 14) / 10, Draw.INK);
		}
		start.active = selected >= 0 && !busy;
		super.extractRenderState(g, mx, my, partial);
	}
}
