package amaguri.karakuri.ui;

import amaguri.karakuri.MissionType;
import amaguri.karakuri.net.ResultPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 結果発表。1行ずつ出して、最後に一番やらかした人をためて出す。 */
final class ResultScreen extends Screen {
	private static final long STEP = 600;
	private static final long SUSPENSE = 2000;

	private final ResultPayload data;
	private final int rows;
	private long openedAt = System.currentTimeMillis();
	private int sounded;

	ResultScreen(ResultPayload data) {
		super(Component.literal("結果発表"));
		this.data = data;
		this.rows = Math.min(data.labels().size(), data.values().size());
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("閉じる"), b -> onClose())
			.bounds(width / 2 - 50, height - 26, 100, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** クリックで最後まで飛ばす。 */
	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		openedAt = Math.min(openedAt, System.currentTimeMillis() - (STEP * (rows + 1) + SUSPENSE));
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0xC0100A06);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		long age = System.currentTimeMillis() - openedAt;
		int w = Math.min(280, width - 16);
		int x = (width - w) / 2;
		int h = Math.min(220, height - 34);
		int y = Math.max(4, (height - 26 - h) / 2);
		Draw.paper(g, x, y, w, h);
		String title = data.success() ? "仕事は成功" : "仕事は失敗";
		Draw.centered(g, title, width / 2f, y + 8, w - 16, 2.2f, data.success() ? 0xFF2F6B32 : Draw.RED);
		Draw.centered(g, MissionType.byIndex(data.mission()).jaName, width / 2f, y + 30, w - 16, 1f, Draw.INK_SOFT);

		int listY = y + 44;
		int rowH = Math.max(9, Math.min(16, (h - 44 - 46) / Math.max(1, rows)));
		int shown = (int) Math.min(rows, age / STEP);
		for (int i = 0; i < shown; i++) {
			int ry = listY + i * rowH;
			g.text(font, data.labels().get(i), x + 14, ry, Draw.INK, false);
			String v = data.values().get(i);
			g.text(font, v, x + w - 14 - font.width(v), ry, Draw.INK, false);
			g.fill(x + 12, ry + rowH - 1, x + w - 12, ry + rowH, Draw.PAPER_DARK);
		}

		long suspenseAt = STEP * (rows + 1);
		boolean blunder = !data.blunder().isEmpty();
		boolean reveal = blunder && age >= suspenseAt + SUSPENSE;
		if (blunder && age >= suspenseAt) {
			int by = y + h - 40;
			g.fill(x + 12, by - 4, x + w - 12, by - 3, Draw.BRASS_DARK);
			String dots = "…".repeat(1 + (int) Math.min(2, (age - suspenseAt) / (SUSPENSE / 3)));
			Draw.centered(g, "一番やらかした人は" + (reveal ? "" : dots), width / 2f, by, w - 16, 1f, Draw.INK);
			if (reveal) {
				String name = data.blunder().replaceFirst("^一番やらかした人[:：]\\s*", "");
				float pop = 1f + 0.5f * Math.max(0f, 1f - (age - suspenseAt - SUSPENSE) / 250f);
				float sc = Draw.fit(name, (w - 20) / pop, 1.8f) * pop;
				Draw.text(g, name, width / 2f - font.width(name) * sc / 2f, by + 20 - 4.5f * sc, sc, Draw.RED, false);
			}
		}

		// 行・ため・発表の順に効果音（飛ばした分は鳴らさない）
		int stage = shown + (blunder && age >= suspenseAt ? 1 : 0) + (reveal ? 1 : 0);
		if (stage > sounded) {
			sounded = stage;
			if (reveal) Draw.sound(SoundEvents.ANVIL_USE, 0.8f);
			else if (stage > shown) Draw.sound(SoundEvents.NOTE_BLOCK_BASEDRUM, 0.8f);
			else Draw.sound(SoundEvents.NOTE_BLOCK_HAT, 1f);
		}
		super.extractRenderState(g, mx, my, partial);
	}
}
