package amaguri.karakuri;

import amaguri.karakuri.boss.BossInit;
import amaguri.karakuri.gear.GearInit;
import amaguri.karakuri.guard.GuardInit;
import amaguri.karakuri.hack.HackInit;
import amaguri.karakuri.hideout.HideoutInit;
import amaguri.karakuri.loot.LootInit;
import amaguri.karakuri.mission.MissionInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.net.Net;
import amaguri.karakuri.outfit.OutfitInit;
import amaguri.karakuri.training.TrainingInit;
import amaguri.karakuri.weapon.WeaponInit;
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
		Progress.init();
		Weapon.init();
		GuardInit.init();
		BossInit.init();
		GearInit.init();
		MoveInit.init();
		OutfitInit.init();
		Aim.init();
		HackInit.init();
		WeaponInit.init();
		HideoutInit.init();
		LootInit.init();
		TrainingInit.init();
		MissionInit.init();
	}
}
