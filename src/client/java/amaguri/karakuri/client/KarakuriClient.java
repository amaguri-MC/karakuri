package amaguri.karakuri.client;

import amaguri.karakuri.guardclient.GuardClientInit;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.outfitclient.OutfitClientInit;
import amaguri.karakuri.ui.UiInit;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import net.fabricmc.api.ClientModInitializer;

public class KarakuriClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientState.register();
		GuardClientInit.init();
		MoveClientInit.init();
		OutfitClientInit.init();
		WeaponClientInit.init();
		UiInit.init();
	}
}
