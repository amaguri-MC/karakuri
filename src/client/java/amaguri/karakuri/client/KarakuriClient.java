package amaguri.karakuri.client;

import amaguri.karakuri.fx.FxInit;
import amaguri.karakuri.guardclient.GuardClientInit;
import amaguri.karakuri.hackclient.HackClientInit;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.outfitclient.OutfitClientInit;
import amaguri.karakuri.ui.UiInit;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import amaguri.karakuri.view.ViewInit;
import net.fabricmc.api.ClientModInitializer;

public class KarakuriClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientState.register();
		GuardClientInit.init();
		MoveClientInit.init();
		OutfitClientInit.init();
		WeaponClientInit.init();
		ViewInit.init();
		FxInit.init();
		HackClientInit.init();
		UiInit.init();
	}
}
