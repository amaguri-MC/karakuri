package amaguri.karakuri.ui;

import amaguri.karakuri.moveclient.MoveClientInit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** 歯車盤・仕事選び・着替えの共通部分。上のタブで行き来する。 */
abstract class TabScreen extends Screen {
	/** タブの列が使う高さ。 */
	static final int TABS = 19;

	private final int tab;

	TabScreen(String title, int tab) {
		super(Component.literal(title));
		this.tab = tab;
	}

	protected void addTabs(int y) {
		String[] names = {"歯車盤", "仕事選び", "着替え"};
		for (int i = 0; i < names.length; i++) {
			int to = i;
			Button b = addRenderableWidget(Button.builder(Component.literal(names[i]), x -> open(to))
				.bounds(width / 2 - 122 + i * 82, y, 80, 16).build());
			// 今いるタブは押せない
			b.active = i != tab;
		}
	}

	private static void open(int tab) {
		Screen next = tab == 0 ? new BoardScreen() : tab == 1 ? new MissionScreen() : new OutfitScreen();
		Minecraft.getInstance().gui.setScreen(next);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (MoveClientInit.BOARD_KEY.matches(e)) {
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0xB0100A06);
	}
}
