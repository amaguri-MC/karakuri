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
			// 屋敷4つと鋳造所1つを成功させた状態
			s.runOnServer(m -> player(m).setAttached(amaguri.karakuri.Progress.TYPE, 0b11111));
			c.waitTicks(5);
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

			// 飛行船の外観（乗船前に、預かりのない観戦者として撮る）
			Vec3 before = s.computeOnServer(m -> player(m).position());
			s.runCommand("gamemode spectator @p");
			String[][] outside = {{"ship_outside", "66 82 22 90 2"}, {"ship_outside_bow", "42 92 70 138 12"}, {"ship_outside_stern", "34 88 -34 30 7"}};
			for (String[] o : outside) {
				s.runCommand("execute in karakuri:hideout run tp @p " + o[1]);
				c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("hideout"), 400);
				w.getConnection().waitForChunksDownload();
				c.waitTicks(60);
				c.takeScreenshot(o[0]);
			}
			s.runCommand("execute in minecraft:overworld run tp @p " + before.x + " " + before.y + " " + before.z);
			c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("overworld"), 400);
			s.runCommand("gamemode survival @p");
			w.getConnection().waitForChunksDownload();

			// 飛行船アジト
			s.runCommand("give @p diamond 7");
			s.runOnServer(m -> player(m).setAttached(Outfit.TYPE, 0));
			c.waitTicks(20);
			s.runCommand("execute as @p run karakuri lobby");
			c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("hideout"), 2400);
			c.waitTicks(60);
			c.takeScreenshot("ship_spawn");
			float[][] views = {{0.5f, 8.5f, 180, 5}, {0.5f, 8.5f, 0, 5}, {0.5f, 18.5f, 0, 5}, {0.5f, 27.5f, 0, 5}, {0.5f, 34.5f, 0, 5}};
			for (int i = 0; i < views.length; i++) {
				float[] v = views[i];
				s.runOnServer(m -> player(m).teleportTo(player(m).level(), v[0], player(m).getY(), v[1], java.util.Set.of(), v[2], v[3], true));
				c.waitTicks(15);
				c.takeScreenshot("ship_" + i);
			}
			c.setScreen(() -> null);
			c.waitTicks(10);
			c.setScreen(() -> null);
			// 操り座敷（椅子に座る本人）
			String[] gateShots = {"ship_gate_shut", "ship_gate_opening", "ship_ops", "ship_gate_inside"};
			float[][] gateSpots = {{8.5f, 180, 0, 40}, {2.5f, 180, 0, 12}, {-5.5f, 180, 4, 30}, {-8.7f, 0, 0, 45}};
			for (int i = 0; i < gateShots.length; i++) {
				float[] at = gateSpots[i];
				s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), at[0], java.util.Set.of(), at[1], at[2], true));
				c.waitTicks((int) at[3]);
				c.takeScreenshot(gateShots[i]);
			}
			// 怪盗人形5体と手帳
			for (Outfit o : Outfit.values()) {
				s.runOnServer(m -> {
					ServerPlayer p = player(m);
					p.setAttached(Outfit.TYPE, o.ordinal());
					p.teleportTo(p.level(), 0.5, p.getY(), 36.5, java.util.Set.of(), 0f, 6f, true);
				});
				c.waitTicks(15);
				c.takeScreenshot("puppet_" + o.name().toLowerCase());
				c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
				c.waitTicks(8);
				c.takeScreenshot("book_" + o.name().toLowerCase());
				c.setScreen(() -> null);
			}
			s.runOnServer(m -> player(m).setAttached(Outfit.TYPE, 0));
			// クイック近接: 銃のまま E で斬り、銃へ戻る
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				GuardEntity g = Guards.spawn(p.level(), p.position().add(0, 0, 2.2), false, List.of(p.position()));
				g.setNoAi(true);
				g.addTag("quick");
				g.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
			});
			c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
			c.waitTicks(10);
			c.getInput().pressKey(amaguri.karakuri.weaponclient.WeaponClientInit.MELEE_KEY);
			c.waitTicks(4);
			c.takeScreenshot("quick_melee");
			c.waitTicks(40);
			int back = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
			float hp = s.computeOnServer(m -> {
				for (var e : player(m).level().getAllEntities()) if (e instanceof GuardEntity g && g.entityTags().contains("quick")) return g.getHealth();
				return -1f;
			});
			amaguri.karakuri.Karakuri.LOGGER.info("SHOTS quick slot={} hp={}", back, hp);
			s.runCommand("kill @e[tag=quick]");
			// 部屋の中（傀儡部屋・武器庫・歯車工房）
			float[][] rooms = {{-1.6f, 14.6f, 100, 10}, {2.6f, 16.4f, -100, 10}, {1.5f, 21.5f, 24, 4}};
			for (int i = 0; i < rooms.length; i++) {
				float[] v = rooms[i];
				s.runOnServer(m -> player(m).teleportTo(player(m).level(), v[0], player(m).getY(), v[1], java.util.Set.of(), v[2], v[3], true));
				c.waitTicks(15);
				c.takeScreenshot("ship_room_" + i);
			}
			s.runCommand("execute as @p run karakuri lobby");
			c.waitTicks(20);
			c.setScreen(WeaponScreen::new);
			c.waitTicks(5);
			c.takeScreenshot("ui_weapons");
			c.setScreen(() -> null);
			for (amaguri.karakuri.Weapon w2 : amaguri.karakuri.Weapon.values()) {
				s.runOnServer(m -> {
					ServerPlayer p = player(m);
					java.util.List<Integer> l = new java.util.ArrayList<>(java.util.List.of(0, 4, 8));
					l.set(w2.slot.ordinal(), w2.ordinal());
					p.setAttached(amaguri.karakuri.Weapon.TYPE, java.util.List.copyOf(l));
					amaguri.karakuri.weapon.WeaponInit.equip(p);
				});
				c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(w2.slot.ordinal()));
				c.waitTicks(15);
				c.takeScreenshot("weapon_" + w2.name().toLowerCase());
				c.runOnClient(mc -> mc.options.keyUse.setDown(true));
				c.waitTicks(12);
				c.takeScreenshot("aim_" + w2.name().toLowerCase());
				c.runOnClient(mc -> mc.options.keyUse.setDown(false));
			}

			// 近接の動き（その場で再生）
			for (amaguri.karakuri.Anim an : new amaguri.karakuri.Anim[] {amaguri.karakuri.Anim.SWING_A, amaguri.karakuri.Anim.SWING_B, amaguri.karakuri.Anim.SWING_C, amaguri.karakuri.Anim.SPIN}) {
				s.runOnServer(m -> amaguri.karakuri.Anim.play(player(m), an, 24, 8));
				c.waitTicks(9);
				c.takeScreenshot("anim_" + an.name().toLowerCase());
				c.waitTicks(24);
			}
			strikes(c, s);
			// 移動技は実際のキー操作で撮る（船の長い廊下）
			for (int run = 0; run < 3; run++) {
				s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), 9.5, java.util.Set.of(), 0f, 6f, true));
				c.waitTicks(20);
				c.getInput().holdKey(o -> o.keyUp);
				c.getInput().holdKey(o -> o.keySprint);
				c.waitTicks(9);
				c.takeScreenshot("move" + run + "_run");
				c.getInput().holdKey(o -> o.keyShift);
				c.waitTicks(6);
				c.takeScreenshot("move" + run + "_slide");
				c.getInput().releaseKey(o -> o.keyShift);
				c.getInput().holdKey(o -> o.keyJump);
				c.waitTicks(5);
				c.takeScreenshot("move" + run + "_bigjump");
				c.getInput().releaseKey(o -> o.keyJump);
				c.waitTicks(2);
				c.getInput().holdKey(o -> o.keyJump);
				c.waitTicks(run == 0 ? 4 : 10);
				c.takeScreenshot("move" + run + "_double_glide");
				c.getInput().releaseKey(o -> o.keyJump);
				c.getInput().releaseKey(o -> o.keyUp);
				c.getInput().releaseKey(o -> o.keySprint);
				c.waitTicks(20);
			}
			// 受け身と糸吊り
			c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
			s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), 9.5, java.util.Set.of(), 0f, 6f, true));
			c.waitTicks(20);
			c.getInput().holdKey(o -> o.keyUp);
			c.waitTicks(5);
			c.getInput().holdKeyFor(o -> o.keySprint, 2);
			c.waitTicks(3);
			c.takeScreenshot("roll_a");
			c.waitTicks(3);
			c.takeScreenshot("roll_b");
			c.getInput().releaseKey(o -> o.keyUp);
			c.waitTicks(25);
			s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), 36.5, java.util.Set.of(), 0f, 6f, true));
			c.waitTicks(20);
			c.getInput().holdKeyFor(o -> o.keyJump, 2);
			c.waitTicks(5);
			c.getInput().holdKey(o -> o.keyUse);
			double[] ya = {c.computeOnClient(mc -> mc.player.getY())};
			c.waitTicks(9);
			c.takeScreenshot("hang");
			double yb = c.computeOnClient(mc -> mc.player.getY());
			amaguri.karakuri.Karakuri.LOGGER.info("SHOTS hang dy={}", yb - ya[0]);
			// 狙いは変えずに、カメラだけ横へ回して見る
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 90);
			c.waitTicks(9);
			c.takeScreenshot("hang_side");
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 0);
			c.getInput().releaseKey(o -> o.keyUse);
			c.waitTicks(30);
			// 自由なカメラ: 立ち止まって回り込む・手前へ走る
			s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), 33.5, java.util.Set.of(), 0f, 6f, true));
			c.waitTicks(20);
			c.getInput().holdKey(o -> o.keyUp);
			c.waitTicks(10);
			c.getInput().releaseKey(o -> o.keyUp);
			c.waitTicks(10);
			c.runOnClient(mc -> {
				mc.player.setYRot(160f);
				mc.player.setXRot(4f);
			});
			c.waitTicks(10);
			c.takeScreenshot("cam_face");
			c.runOnClient(mc -> mc.player.setXRot(-25f));
			c.waitTicks(10);
			c.takeScreenshot("cam_face_low");
			c.runOnClient(mc -> {
				mc.player.setYRot(0f);
				mc.player.setXRot(6f);
			});
			c.getInput().holdKey(o -> o.keyDown);
			c.waitTicks(12);
			c.takeScreenshot("cam_toward");
			c.getInput().releaseKey(o -> o.keyDown);
			c.waitTicks(10);
			// 不意打ち。気づいていない人形の背中へ、近接8種
			for (int mw : new int[] {8, 9, 10, 11, 20, 21, 22, 23}) {
				int melee = mw;
				s.runOnServer(m -> {
					ServerPlayer p = player(m);
					p.setAttached(amaguri.karakuri.Weapon.TYPE, java.util.List.of(0, 4, melee));
					amaguri.karakuri.weapon.WeaponInit.equip(p);
					p.teleportTo(p.level(), 0.5, p.getY(), 34.0, java.util.Set.of(), 0f, 6f, true);
					GuardEntity prey = Guards.spawn(p.level(), new Vec3(0.5, p.getY(), 36.8), false, List.of());
					prey.setNoAi(true);
					prey.addTag("shots_prey");
				});
				c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(2));
				c.waitTicks(20);
				c.getInput().holdKeyFor(o -> o.keyAttack, 2);
				c.waitTicks(6);
				c.takeScreenshot("takedown_" + melee + "_a");
				c.waitTicks(3);
				c.takeScreenshot("takedown_" + melee + "_b");
				c.waitTicks(30);
				int left = s.computeOnServer(m -> {
					var prey = player(m).level().getEntitiesOfClass(GuardEntity.class, player(m).getBoundingBox().inflate(20),
						e -> e.entityTags().contains("shots_prey"));
					prey.forEach(net.minecraft.world.entity.Entity::discard);
					return prey.size();
				});
				amaguri.karakuri.Karakuri.LOGGER.info("SHOTS takedown {} left={}", melee, left);
				if (left != 0) throw new IllegalStateException("不意打ちで倒れない " + melee);
			}
			tricks(c, s);
			// 練習人形を実際に撃つ・斬る
			s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), 38.0, java.util.Set.of(), 0f, 4f, true));
			for (int slot = 0; slot < 3; slot++) {
				int sl = slot;
				c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(sl));
				c.waitTicks(15);
				c.getInput().holdKey(o -> o.keyAttack);
				c.waitTicks(slot == 2 ? 3 : 6);
				c.takeScreenshot("fight_" + slot + "_a");
				c.waitTicks(4);
				c.takeScreenshot("fight_" + slot + "_b");
				c.getInput().releaseKey(o -> o.keyAttack);
				c.waitTicks(30);
			}
			guns(c, s);
			crafts(c, s);
			// からくり錠
			for (int lv = 1; lv <= 9; lv++) {
				int level = (lv - 1) % 3 + 1;
				s.runOnServer(m -> amaguri.karakuri.hack.HackInit.start(player(m), level, "見本の錠", (p, ok) -> {}));
				c.waitTicks(25);
				c.takeScreenshot("hack_" + lv);
				c.runOnClient(mc -> { if (mc.gui.screen() != null) mc.gui.screen().onClose(); });
				c.waitTicks(20);
				c.setScreen(() -> null);
			}

			for (int i = 0; i < 6; i++) {
				int n = i % 4, stage = i % 3, shot = i;
				s.runCommand("execute as @p run karakuri start " + n + " " + stage);
				c.waitFor(mc -> ClientState.mission.active() && mc.level != null
					&& mc.level.dimension().identifier().getPath().equals("mansion"), 2400);
				c.waitTicks(80);
				c.takeScreenshot("mission_" + shot + "_start");
				if (shot == 3) {
					// 半鐘: 見つかる→走者→鳴る→増援
					s.runCommand("effect give @a minecraft:resistance 200 4");
					s.runOnServer(m -> amaguri.karakuri.mission.Probe.spotted(player(m)));
					int guards0 = s.computeOnServer(m -> amaguri.karakuri.mission.Probe.bell())[2];
					boolean ran = false, rang = false;
					for (int k = 0; k < 60 && !rang; k++) {
						c.waitTicks(20);
						if (k % 5 == 0) s.runOnServer(m -> amaguri.karakuri.mission.Probe.spotted(player(m)));
						int[] b = s.computeOnServer(m -> amaguri.karakuri.mission.Probe.bell());
						if (b[0] < 0) break;
						ran |= b[1] == 1;
						rang = b[0] == 1;
					}
					c.waitTicks(420);
					int after = s.computeOnServer(m -> amaguri.karakuri.mission.Probe.bell())[2];
					amaguri.karakuri.Karakuri.LOGGER.info("SHOTS bell ran={} rang={} guards {} -> {}", ran, rang, guards0, after);
					c.takeScreenshot("bell");
				}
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
				c.takeScreenshot("mission_" + shot + "_play");
				if (shot == 2) {
					s.runCommand("kill @e[type=karakuri:guard]");
					Vec3[] fan = s.computeOnServer(m -> amaguri.karakuri.mission.Probe.fan());
					for (int k = 0; k < 2; k++) {
						s.runOnServer(m -> {
							ServerPlayer p = player(m);
							p.teleportTo(p.level(), fan[1].x, fan[1].y, fan[1].z, java.util.Set.of(), 0f, 0f, true);
							p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, fan[0]);
						});
						c.waitTicks(30);
						c.takeScreenshot(k == 0 ? "vent_closed" : "vent_open");
						if (k == 0 && !s.computeOnServer(m -> amaguri.karakuri.mission.Probe.breakFan(player(m)))) throw new IllegalStateException("換気扇が開かない");
					}
				}
				if (shot < 3) {
					s.runCommand("kill @e[type=karakuri:guard]");
					var rooms2 = s.computeOnServer(m -> amaguri.karakuri.mission.Probe.rooms());
					int k = 0;
					for (var room : rooms2) {
						if (k >= 14) break;
						s.runOnServer(m -> {
							ServerPlayer p = player(m);
							p.teleportTo(p.level(), room.at().x, room.at().y, room.at().z, java.util.Set.of(), 30f, -4f, true);
						});
						c.waitTicks(25);
						c.takeScreenshot("room" + shot + "_" + (k++) + "_" + room.name().toLowerCase());
					}
				}
				s.runCommand("execute as @p run karakuri stop");
				c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("hideout"), 400);
				c.waitTicks(30);
				c.setScreen(() -> null);
			}
			for (int st = 0; st < 3; st++) boss(c, s, st);
			// 稽古場
			c.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new amaguri.karakuri.net.TrainingPayload(0)));
			c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("training"), 1200);
			for (int k = 0; k < 17; k++) {
				c.waitTicks(35);
				c.takeScreenshot("lesson_" + k);
				c.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new amaguri.karakuri.net.TrainingPayload(2)));
			}
			c.waitTicks(40);
			c.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new amaguri.karakuri.net.TrainingPayload(1)));
			c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("hideout"), 600);
			c.setScreen(() -> null);
			c.waitTicks(40);
			s.runOnServer(m -> {
				int n = player(m).level().getEntitiesOfClass(GuardEntity.class, player(m).getBoundingBox().inflate(100)).size();
				amaguri.karakuri.Karakuri.LOGGER.info("SHOTS dummies={}", n);
				if (n != 3) throw new IllegalStateException("練習人形が " + n + "体");
			});
			// 帰ったら持ち物が元どおりで、武器は残らない
			s.runCommand("execute as @p run karakuri home");
			c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("overworld"), 400);
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				int diamonds = 0, others = 0;
				for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
					var st = p.getInventory().getItem(i);
					if (st.is(net.minecraft.world.item.Items.DIAMOND)) diamonds += st.getCount();
					else others += st.getCount();
				}
				amaguri.karakuri.Karakuri.LOGGER.info("SHOTS home diamonds={} others={}", diamonds, others);
				if (diamonds != 7 || others != 0) throw new IllegalStateException("持ち物が違う " + diamonds + "/" + others);
			});
		}
	}

	/** 飴細工師・凧師・獅子舞の道具12種を、動かない人形の前で実際に使う。 */
	private static void crafts(ClientGameTestContext c, TestServerContext s) {
		int[][] wait = {{34, 14, 26, 34}, {40, 34, 24, 34}, {4, 14, 10, 34}};
		for (int o = 5; o < 8; o++) for (int k = 0; k < 4; k++) {
			int outfit = o, skill = k;
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				p.setAttached(Outfit.TYPE, outfit);
				p.teleportTo(p.level(), 0.5, p.getY(), 24.5, java.util.Set.of(), 0f, skill == 0 && outfit == 5 ? 20f : 5f, true);
				amaguri.karakuri.move.MoveInit.addEnergy(p, 100);
				for (double x : new double[] {0.5, -0.9}) {
					GuardEntity g = Guards.spawn(p.level(), new Vec3(x, p.getY(), x > 0 ? 27.6 : 28.6), false, List.of());
					g.setNoAi(true);
					g.addTag("shots_prey");
				}
			});
			c.waitTicks(14);
			String name = "skill_" + Outfit.byIndex(o).name().toLowerCase() + "_" + (k + 1);
			double y0 = c.computeOnClient(mc -> mc.player.getY());
			c.getInput().pressKey(amaguri.karakuri.moveclient.MoveClientInit.ABILITY_KEYS[k]);
			c.waitTicks(wait[o - 5][k] / 2);
			c.takeScreenshot(name + "_a");
			c.waitTicks(wait[o - 5][k] - wait[o - 5][k] / 2);
			// 狙いは変えずに、カメラだけ横へ回す
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 60);
			c.waitTicks(6);
			c.takeScreenshot(name + "_b");
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 0);
			if (o == 6 && k == 0) {
				double y1 = c.computeOnClient(mc -> mc.player.getY());
				amaguri.karakuri.Karakuri.LOGGER.info("SHOTS kite ride dy={}", y1 - y0);
				if (y1 - y0 < 0.8) throw new IllegalStateException("凧で浮かない " + (y1 - y0));
				c.waitTicks(4);
				c.getInput().pressKey(amaguri.karakuri.moveclient.MoveClientInit.ABILITY_KEYS[0]);
			}
			c.waitTicks(o == 5 && k == 3 ? 190 : o == 7 && k == 3 ? 160 : 70);
			s.runOnServer(m -> player(m).level().getEntitiesOfClass(GuardEntity.class, player(m).getBoundingBox().inflate(60), e -> e.entityTags().contains("shots_prey"))
				.forEach(net.minecraft.world.entity.Entity::discard));
		}
		s.runOnServer(m -> player(m).setAttached(Outfit.TYPE, 0));
		c.waitTicks(10);
	}

	/** 0.7.0 の撃つ武器8種を、練習人形へ実際に撃つ。 */
	private static void guns(ClientGameTestContext c, TestServerContext s) {
		s.runOnServer(m -> player(m).teleportTo(player(m).level(), 0.5, player(m).getY(), 38.0, java.util.Set.of(), 0f, 4f, true));
		for (int i = 12; i < 20; i++) {
			var gun = amaguri.karakuri.Weapon.values()[i];
			String name = "shot_" + gun.name().toLowerCase();
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				java.util.List<Integer> l = new java.util.ArrayList<>(java.util.List.of(0, 4, 8));
				l.set(gun.slot.ordinal(), gun.ordinal());
				p.setAttached(amaguri.karakuri.Weapon.TYPE, java.util.List.copyOf(l));
				amaguri.karakuri.weapon.WeaponInit.equip(p);
			});
			c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(gun.slot.ordinal()));
			c.waitTicks(20);
			// 帯は少し横から見る。狙いは変わらない
			boolean band = amaguri.karakuri.weapon.GunRules.stream(gun);
			if (band) c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 50);
			c.getInput().holdKey(o -> o.keyAttack);
			c.waitTicks(gun == amaguri.karakuri.Weapon.SOMATO ? 56 : gun == amaguri.karakuri.Weapon.FUKUWA ? 44 : band ? 24 : gun == amaguri.karakuri.Weapon.KENKA ? 7 : gun == amaguri.karakuri.Weapon.KUMODE ? 9 : 5);
			c.takeScreenshot(name);
			c.getInput().releaseKey(o -> o.keyAttack);
			if (gun == amaguri.karakuri.Weapon.FUKUWA) {
				c.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new amaguri.karakuri.net.TriggerPayload(2)));
				c.waitTicks(4);
				c.takeScreenshot(name + "_pop");
			}
			if (gun == amaguri.karakuri.Weapon.ICHIBAN) {
				// 戻って来る所と、拍子の輪
				c.waitTicks(4);
				c.takeScreenshot(name + "_back");
			}
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 0);
			c.waitTicks(50);
		}
	}

	/** 墨師と奈落番の道具を、甲板で人形を相手に1つずつ使う。 */
	private static void tricks(ClientGameTestContext c, TestServerContext s) {
		int[][][] at = {{{3, 16}, {6, 30}, {5, 14}, {8, 20, 30}}, {{5, 14}, {8, 13}, {3, 9}, {14, 34, 52}}};
		for (int k = 0; k < 2; k++) for (int i = 0; i < 4; i++) {
			Outfit o = k == 0 ? Outfit.INK : Outfit.STAGE;
			int skill = i;
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				p.setAttached(Outfit.TYPE, o.ordinal());
				p.teleportTo(p.level(), 0.5, p.getY(), 33.5, java.util.Set.of(), 0f, 8f, true);
				for (int n = -1; n <= 1; n++) {
					GuardEntity prey = Guards.spawn(p.level(), new Vec3(0.5 + n * 1.6, p.getY(), 38.5 + Math.abs(n)), false, List.of());
					prey.setNoAi(true);
					prey.addTag("shots_prey");
				}
				amaguri.karakuri.move.MoveInit.addEnergy(p, 100);
			});
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 35);
			c.waitTicks(20);
			double y = c.computeOnClient(mc -> mc.player.getY());
			c.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new amaguri.karakuri.net.AbilityPayload(skill)));
			if (k == 0 && i == 0) c.getInput().holdKey(x -> x.keyUp);
			int old = 0;
			for (int t : at[k][i]) {
				c.waitTicks(t - old);
				old = t;
				c.takeScreenshot("trick_" + o.name().toLowerCase() + "_" + i + "_" + t);
			}
			if (k == 0 && i == 0) c.getInput().releaseKey(x -> x.keyUp);
			if (k == 1 && i == 0) {
				c.waitTicks(12);
				double up = c.computeOnClient(mc -> mc.player.getY()) - y;
				c.takeScreenshot("trick_stage_0_top");
				amaguri.karakuri.Karakuri.LOGGER.info("SHOTS riser up={}", up);
			}
			s.runOnServer(m -> player(m).level().getEntitiesOfClass(GuardEntity.class, player(m).getBoundingBox().inflate(30),
				e -> e.entityTags().contains("shots_prey")).forEach(net.minecraft.world.entity.Entity::discard));
			c.waitTicks(k == 1 && i == 0 ? 170 : 60);
		}
		c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 0);
		s.runOnServer(m -> player(m).setAttached(Outfit.TYPE, 0));
	}

	/** 打出・十尺・一筆・幕引き: 連撃とためを、硬い人形へ実際に当てて横から撮る。 */
	private static void strikes(ClientGameTestContext c, TestServerContext s) {
		for (int w = 20; w < 24; w++) {
			int melee = w;
			String name = "strike_" + amaguri.karakuri.Weapon.values()[w].name().toLowerCase() + "_";
			s.runOnServer(m -> {
				ServerPlayer p = player(m);
				p.setAttached(amaguri.karakuri.Weapon.TYPE, java.util.List.of(0, 4, melee));
				amaguri.karakuri.weapon.WeaponInit.equip(p);
				p.teleportTo(p.level(), 0.5, p.getY(), 33.0, java.util.Set.of(), 0f, 6f, true);
				GuardEntity foe = Guards.spawn(p.level(), new Vec3(0.5, p.getY(), melee == 21 ? 38.5 : 35.4), false, List.of());
				foe.setNoAi(true);
				foe.setYBodyRot(180f);
				foe.setYRot(180f);
				foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
				foe.setHealth(1000);
				foe.addTag("shots_foe");
			});
			c.runOnClient(mc -> {
				mc.player.getInventory().setSelectedSlot(2);
				amaguri.karakuri.view.ViewCam.peek = 60;
			});
			c.waitTicks(20);
			// 幕引きは拍（16tick）に合わせる
			int gap = melee == 23 ? 16 : melee == 21 ? 17 : melee == 22 ? 14 : 9;
			for (int k = 0; k < 3; k++) {
				c.getInput().holdKeyFor(o -> o.keyAttack, 2);
				c.waitTicks(4);
				c.takeScreenshot(name + (char) ('a' + k));
				c.waitTicks(gap - 6);
			}
			c.waitTicks(8);
			c.takeScreenshot(name + "after");
			c.waitTicks(30);
			c.getInput().holdKeyFor(o -> o.keyAttack, 16);
			c.waitTicks(5);
			c.takeScreenshot(name + "heavy");
			c.waitTicks(14);
			c.takeScreenshot(name + "heavy_after");
			c.waitTicks(20);
			c.runOnClient(mc -> amaguri.karakuri.view.ViewCam.peek = 0);
			float hurt = s.computeOnServer(m -> {
				var foes = player(m).level().getEntitiesOfClass(GuardEntity.class, player(m).getBoundingBox().inflate(20), e -> e.entityTags().contains("shots_foe"));
				float lost = foes.isEmpty() ? 1000 : 1000 - foes.get(0).getHealth();
				foes.forEach(net.minecraft.world.entity.Entity::discard);
				return lost;
			});
			amaguri.karakuri.Karakuri.LOGGER.info("SHOTS strike {} dealt={}", name, hurt);
			if (hurt <= 0) throw new IllegalStateException("近接が当たらない " + name);
		}
	}

	/** 親方: 登場のムービー、立ち姿とゲージ、大技、段階変化、崩れる所。 */
	private static void boss(ClientGameTestContext c, TestServerContext s, int stage) {
		String name = "boss_" + amaguri.karakuri.Stage.values()[stage].name().toLowerCase();
		s.runCommand("execute as @p run karakuri start 3 " + stage);
		c.waitFor(mc -> ClientState.mission.active() && mc.level != null && mc.level.dimension().identifier().getPath().equals("mansion"), 2400);
		c.waitTicks(20);
		s.runCommand("effect give @a minecraft:resistance 900 4 true");
		s.runOnServer(m -> {
			amaguri.karakuri.mission.Probe.openBoss();
			hop(player(m), amaguri.karakuri.mission.Probe.bossGate(false));
		});
		// 親方が出るのを待ってから踏み込む
		c.waitFor(mc -> lord(mc) != null, 600);
		c.waitTicks(40);
		s.runOnServer(m -> hop(player(m), amaguri.karakuri.mission.Probe.bossGate(true)));
		c.waitFor(mc -> amaguri.karakuri.bossclient.Cinema.active(), 200);
		int at = 0;
		for (int t : new int[] {10, 40, 62, 86}) {
			c.waitTicks(t - at);
			at = t;
			c.takeScreenshot(name + "_intro_" + t);
		}
		c.waitFor(mc -> !amaguri.karakuri.bossclient.Cinema.active(), 200);
		c.waitTicks(14);
		c.takeScreenshot(name + "_stand");
		var kind = amaguri.karakuri.boss.BossKind.values()[stage];
		for (var move : amaguri.karakuri.boss.BossMove.of(kind)) {
			s.runOnServer(m -> {
				// 広場の端から見る。近い技だけは寄る
				Vec3 mid = amaguri.karakuri.mission.Probe.bossCenter(), gate = amaguri.karakuri.mission.Probe.bossGate(true);
				hop(player(m), mid.add(gate.subtract(mid).normalize().scale(move.max < 20 ? 8 : 17)));
				lord(m).perform(move);
			});
			c.waitFor(mc -> lord(mc) == null || lord(mc).move() == move && lord(mc).state() == amaguri.karakuri.boss.BossEntity.MOVE, 400);
			c.waitTicks(14);
			c.takeScreenshot(name + "_" + move.name().toLowerCase() + "_a");
			c.waitTicks(move == amaguri.karakuri.boss.BossMove.WHISTLE || move == amaguri.karakuri.boss.BossMove.TEATIME ? 48 : move.big ? 42 : 8);
			c.takeScreenshot(name + "_" + move.name().toLowerCase() + "_b");
			c.waitFor(mc -> lord(mc) == null || lord(mc).move() != move, 400);
		}
		for (int k = 0; k < 3; k++) {
			s.runOnServer(m -> lord(m).hurtServer(player(m).level(), player(m).level().damageSources().explosion(null, player(m)), 1.0e6f));
			if (k < 2) {
				c.waitTicks(34);
				c.takeScreenshot(name + "_shift_" + k);
				c.waitTicks(40);
			}
		}
		c.waitTicks(28);
		c.takeScreenshot(name + "_fall");
		c.waitTicks(44);
		c.takeScreenshot(name + "_pieces");
		c.waitTicks(10);
		if (s.computeOnServer(m -> lord(m) != null)) throw new IllegalStateException("親方が残った");
		amaguri.karakuri.Karakuri.LOGGER.info("SHOTS boss {} objective={}", name, c.computeOnClient(mc -> ClientState.mission.objective()));
		s.runCommand("execute as @p run karakuri stop");
		c.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("hideout"), 400);
		c.waitTicks(30);
		c.setScreen(() -> null);
	}

	private static void hop(ServerPlayer p, Vec3 at) {
		Vec3 mid = amaguri.karakuri.mission.Probe.bossCenter();
		p.teleportTo(p.level(), at.x, at.y, at.z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(at.x - mid.x, mid.z - at.z)), 0f, true);
	}

	private static amaguri.karakuri.boss.BossEntity lord(net.minecraft.client.Minecraft mc) {
		if (mc.level != null) for (var e : mc.level.entitiesForRendering()) if (e instanceof amaguri.karakuri.boss.BossEntity b) return b;
		return null;
	}

	private static amaguri.karakuri.boss.BossEntity lord(net.minecraft.server.MinecraftServer m) {
		var all = player(m).level().getEntitiesOfClass(amaguri.karakuri.boss.BossEntity.class, player(m).getBoundingBox().inflate(200));
		return all.isEmpty() ? null : all.get(0);
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer m) {
		return m.getPlayerList().getPlayers().get(0);
	}
}
