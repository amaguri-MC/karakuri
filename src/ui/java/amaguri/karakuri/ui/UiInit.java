package amaguri.karakuri.ui;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.ChoicePayload;
import amaguri.karakuri.net.OpenBoardPayload;
import amaguri.karakuri.net.ResultPayload;
import amaguri.karakuri.training.TrainingInit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** 担当: ui。HUDと画面の登録、サーバーからの合図で画面を開く。 */
public final class UiInit {
	/** まだ選んでいない3択（ESCで閉じても残る）。 */
	static ChoicePayload pendingChoice;
	private static boolean choiceFresh;
	private static ResultPayload pendingResult;

	private UiInit() {}

	public static void init() {
		PlayHud.hideVanilla();
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("play_hud"), new PlayHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("mission_hud"), new MissionHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("weapon_hud"), new WeaponHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Karakuri.id("telop_hud"), new TelopHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("lesson_hud"), new LessonHud());
		ClientTickEvents.END_CLIENT_TICK.register(UiInit::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null) {
			pendingChoice = null;
			pendingResult = null;
			choiceFresh = false;
			return;
		}
		if (ClientState.choice != null) {
			pendingChoice = ClientState.choice;
			choiceFresh = true;
			ClientState.choice = null;
		}
		if (ClientState.result != null) {
			pendingResult = ClientState.result;
			ClientState.result = null;
		}
		OpenBoardPayload open = ClientState.open;
		ClientState.open = null;

		boolean key = false;
		while (MoveClientInit.BOARD_KEY.consumeClick()) key = true;

		Screen current = mc.gui.screen();
		// 仕事が終わったら、開きっぱなしの盤や仕事選びより結果を優先する
		if (pendingResult != null && (current == null || current instanceof TabScreen)) {
			mc.gui.setScreen(new ResultScreen(pendingResult));
			pendingResult = null;
			return;
		}
		if (open != null && (current == null || current instanceof TabScreen)) {
			mc.gui.setScreen(open.screen() == TrainingInit.ASK_SCREEN ? new TrainingAskScreen() : TabScreen.create(open.screen()));
			return;
		}
		if (current != null) return;
		if (choiceFresh && pendingChoice != null) {
			choiceFresh = false;
			mc.gui.setScreen(new ChoiceScreen(pendingChoice));
		} else if (key) {
			mc.gui.setScreen(pendingChoice != null ? new ChoiceScreen(pendingChoice) : new BoardScreen());
		}
	}
}
