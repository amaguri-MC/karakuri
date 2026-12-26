package amaguri.karakuri;

import amaguri.karakuri.gear.GearInit;
import amaguri.karakuri.guard.GuardInit;
import amaguri.karakuri.mission.MissionInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.net.Net;
import amaguri.karakuri.outfit.OutfitInit;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Karakuri implements ModInitializer {
	public static final String MOD_ID = "karakuri";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Net.register();
		Loadout.init();
		Outfit.init();
		GuardInit.init();
		GearInit.init();
		MoveInit.init();
		OutfitInit.init();
		MissionInit.init();
	}
}
