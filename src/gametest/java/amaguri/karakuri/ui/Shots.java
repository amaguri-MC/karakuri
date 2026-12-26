package amaguri.karakuri.ui;

import amaguri.karakuri.GearType;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.net.ChoicePayload;
import amaguri.karakuri.net.ResultPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 実機の見た目を撮るだけのテスト（配布 jar には入らない）。 */
public class Shots implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext c) {
		try (TestSingleplayerContext w = c.worldBuilder().create()) {
			TestServerContext s = w.getServer();
			w.getConnection().waitForChunksDownload();
			s.runCommand("difficulty peaceful");
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			c.waitTicks(20);
			for (Outfit o : Outfit.values()) {
				s.runOnServer(m -> player(m).setAttached(Outfit.TYPE, o.ordinal()));
				for (CameraType t : new CameraType[] {CameraType.THIRD_PERSON_BACK, CameraType.THIRD_PERSON_FRONT}) {
					c.runOnClient(mc -> mc.options.setCameraType(t));
					c.waitTicks(10);
					c.takeScreenshot("outfit_" + o.name().toLowerCase() + "_" + (t == CameraType.THIRD_PERSON_BACK ? "back" : "front"));
				}
			}
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(3));
				GuardEntity g = Guards.spawn(p.level(), at, false, List.of(at));
				g.setNoAi(true);
				g.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
			});
			c.waitTicks(15);
			c.takeScreenshot("guard");
			s.runCommand("kill @e[type=karakuri:guard]");
			for (GearType g : new GearType[] {GearType.SPRING, GearType.SHADOW, GearType.QUICK_CHANGE, GearType.WILD_HORSE})
				s.runCommand("execute as @p run karakuri_gear give " + g.name().toLowerCase() + " 2");
			c.waitTicks(5);
			c.setScreen(BoardScreen::new);
			c.waitTicks(5);
			c.takeScreenshot("ui_board");
			c.setScreen(MissionScreen::new);
			c.waitTicks(5);
			c.takeScreenshot("ui_missions");
			c.setScreen(OutfitScreen::new);
			c.waitTicks(5);
			c.takeScreenshot("ui_outfits");
			c.setScreen(() -> new ChoiceScreen(new ChoicePayload(0, 5, 10)));
			c.waitTicks(5);
			c.takeScreenshot("ui_choice");
			c.setScreen(() -> new ResultScreen(new ResultPayload(true, 2, List.of("止めた人形", "見つかった回数", "倒れた回数", "稼いだ油"),
				List.of("7体", "4回", "1回", "60"), "一番やらかした人: テスト（見つかった4回）")));
			c.waitTicks(200);
			c.takeScreenshot("ui_result");
			c.setScreen(() -> null);

			for (int i = 0; i < 4; i++) {
				int n = i;
				s.runCommand("execute as @p run karakuri start " + n);
				c.waitFor(mc -> ClientState.mission.active() && mc.level != null
					&& mc.level.dimension().identifier().getPath().equals("mansion"), 2400);
				c.waitTicks(80);
				c.takeScreenshot("mission_" + n + "_start");
				s.runOnServer(m -> {
					ServerPlayer p = player(m);
					var guards = p.level().getEntitiesOfClass(GuardEntity.class, p.getBoundingBox().inflate(300));
					amaguri.karakuri.Karakuri.LOGGER.info("SHOTS mission {} guards={} pos={}", n, guards.size(), p.position());
					if (!guards.isEmpty()) {
						Vec3 g = guards.get(0).position();
						p.teleportTo(p.level(), g.x + 1.5, g.y, g.z + 1.5, java.util.Set.of(), 135f, 5f, true);
					}
				});
				c.waitTicks(60);
				c.takeScreenshot("mission_" + n + "_play");
				s.runCommand("execute as @p run karakuri stop");
				c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("overworld"), 400);
				c.waitTicks(30);
				c.setScreen(() -> null);
			}
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer m) {
		return m.getPlayerList().getPlayers().get(0);
	}
}
