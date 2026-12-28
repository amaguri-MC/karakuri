package amaguri.karakuri.ui;

import amaguri.karakuri.Realms;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.HideoutPayload;
import amaguri.karakuri.net.TrainingPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** 歯車盤・仕事選び・着替え・武器棚の共通部分。上のタブで行き来し、アジトへの出入りもできる。 */
abstract class TabScreen extends Screen {
	/** タブの列が使う高さ。 */
	static final int TABS = 19;

	private final int tab;

	TabScreen(String title, int tab) {
		super(Component.literal(title));
		this.tab = tab;
	}

	protected void addTabs(int y) {
		String[] names = {"歯車盤", "仕事選び", "着替え", "武器"};
		int x0 = width / 2 - 158;
		for (int i = 0; i < names.length; i++) {
			int to = i;
			Button t = addRenderableWidget(Button.builder(Component.literal(names[i]), x -> Minecraft.getInstance().gui.setScreen(create(to)))
				.bounds(x0 + i * 45, y, 43, 16).build());
			// 今いるタブは押せない
			t.active = i != tab;
		}
		var p = Minecraft.getInstance().player;
		boolean home = p != null && Realms.ship(p.level());
		boolean training = p != null && Realms.training(p.level());
		Button drill = addRenderableWidget(Button.builder(Component.literal(training ? "飛ばす" : "稽古場へ"), x -> {
			ClientPlayNetworking.send(new TrainingPayload(training ? 2 : 0));
			onClose();
		}).bounds(x0 + 182, y, 48, 16).build());
		drill.active = !ClientState.mission.active();
		Button move = addRenderableWidget(Button.builder(Component.literal(training ? "稽古をやめる" : home ? "元の世界へ帰る" : "アジトへ行く"), x -> {
			if (training) ClientPlayNetworking.send(new TrainingPayload(1));
			else ClientPlayNetworking.send(new HideoutPayload(!home));
			onClose();
		}).bounds(x0 + 233, y, 83, 16).build());
		move.active = !ClientState.mission.active();
	}

	/** 0=歯車盤 1=仕事選び 2=着替え 3=武器棚（OpenBoardPayload と同じ番号）。 */
	static TabScreen create(int tab) {
		return switch (tab) {
			case 1 -> new MissionScreen();
			case 2 -> new OutfitScreen();
			case 3 -> new WeaponScreen();
			default -> new BoardScreen();
		};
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
