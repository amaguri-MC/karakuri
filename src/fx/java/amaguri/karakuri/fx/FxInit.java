package amaguri.karakuri.fx;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.GuardLogic;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.HitPayload;
import amaguri.karakuri.weapon.ShotPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 担当: fx の入口。戦闘の手応え（数字・止め・揺れ・軌跡・破片）。 */
public final class FxInit {
	private static KeyMapping shakeKey;
	private static ClientLevel lastLevel;

	private FxInit() {}

	public static void init() {
		Shake.load();
		shakeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.karakuri.shake", InputConstants.Type.KEYSYM, InputConstants.KEY_O, MoveClientInit.BOARD_KEY.getCategory()));
		ClientPlayNetworking.registerGlobalReceiver(HitPayload.TYPE, (p, c) -> hit(p));
		ClientPlayNetworking.registerGlobalReceiver(ShotPayload.TYPE, (p, c) -> ShotFx.accept(p));
		ClientPlayNetworking.registerGlobalReceiver(amaguri.karakuri.weapon.ArtPayload.TYPE, (p, c) -> ArtFx.accept(p));
		ClientTickEvents.END_CLIENT_TICK.register(FxInit::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(FxInit::clear));
		LevelRenderEvents.COLLECT_SUBMITS.register(FxInit::render);
		HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR, Karakuri.id("damage_numbers"), FxInit::numbers);
	}

	private static void hit(HitPayload p) {
		HitFeed.add(p);
		int base = p.kind() & 3;
		Vec3 at = new Vec3(p.x(), p.y(), p.z());
		boolean crit = HitFeed.crit(p);
		if (base == 3) {
			Effects.sparks(at, 4, 0.2, 0xA0A0A0);
			return;
		}
		if ((p.kind() & 32) != 0 && base != 2) {
			// 続く傷: 画面を止めず、小さな火花だけ
			Effects.sparks(at, crit ? 6 : 3, 0.22, crit ? 0xFFC830 : 0xFFE8B0);
			return;
		}
		if ((p.kind() & 16) != 0) {
			// 不意打ちの止め: 長めに止めて、深く揺らす
			HitStop.stop(p.target(), 130, true);
			Effects.flash(at, 0.7f, 0xFFE0A0, 140);
			Effects.sparks(at, 22, 0.34, 0xFFD070);
			Effects.chips(at, 10, 0x9A6B3C);
			Shake.add(1.7f);
			return;
		}
		HitStop.stop(p.target(), base == 2 ? 80 : crit ? 60 : 40, base == 2 || crit);
		Effects.flash(at, crit || base == 2 ? 0.45f : 0.22f, crit ? 0xFFC830 : 0xFFF0C0, 90);
		Effects.sparks(at, crit || base == 2 ? 14 : 6, 0.3, crit ? 0xFFC830 : 0xFFE8B0);
		Effects.chips(at, base == 2 ? 6 : 2, 0x9A6B3C);
		if (base == 2 || crit) Shake.add(base == 2 ? 1.2f : 0.7f);
	}

	private static void tick(Minecraft mc) {
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			clear();
		}
		while (shakeKey.consumeClick()) {
			int level = Shake.cycle();
			if (mc.player != null) mc.player.sendOverlayMessage(Component.literal("画面の揺れ: " + level + "%"));
		}
		if (mc.level == null || mc.isPaused()) return;
		if (!HitStop.frozen()) Effects.tick();
		Debris.tick(mc);
		ArtFx.tick();
		StrikeFx.tick();
		HitFeed.NUMBERS.removeIf(n -> System.currentTimeMillis() - n.born() >= HitFeed.NUMBER_MILLIS);
	}

	private static void clear() {
		Effects.clear();
		Debris.clear();
		ArtFx.clear();
		StrikeFx.clear();
		HitFeed.clear();
		HitStop.reset();
		Shake.reset();
	}

	private static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		if (Effects.hasGlow()) {
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(),
				(pose, vc) -> Effects.drawGlow(pose, vc, cam, partial));
		}
		if (Effects.hasSolid()) {
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
				(pose, vc) -> Effects.drawSolid(pose, vc, cam, partial));
		}
		eyes(mc, context, cam, partial);
		ArtFx.render(context, cam, partial);
		StrikeFx.render(context, cam);
		Debris.submit(context.submitNodeCollector(), context.poseStack(), cam, partial);
	}

	/** 予備動作中の人形のレンズを光らせる。 */
	private static void eyes(Minecraft mc, LevelRenderContext context, Vec3 cam, float partial) {
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof GuardEntity g) || !g.isAlive() || g.windup() <= 0 || g.distanceToSqr(cam) > 48 * 48) continue;
			float w = Math.max(0, Math.min(1, (GuardLogic.WINDUP - g.windup() + partial) / GuardLogic.WINDUP));
			double yaw = Math.toRadians(g.getViewYRot(partial));
			Vec3 at = g.getPosition(partial)
				.add(-Math.sin(yaw) * 0.4 * g.getScale(), 1.31 * g.getScale(), Math.cos(yaw) * 0.4 * g.getScale())
				.subtract(cam);
			double size = (0.07 + 0.16 * w) * g.getScale();
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
				Effects.diamond(pose, vc, at, size * 1.8, 0x70FF3020);
				Effects.diamond(pose, vc, at, size * 0.6, 0xFFFFD0A0);
				// 横に走る光の筋
				Vec3 side = at.cross(new Vec3(0, 1, 0)).normalize().scale(size * 4);
				Vec3 up = new Vec3(0, size * 0.18, 0);
				Effects.quad(pose, vc, at.subtract(side), at.add(up), at.add(side), at.subtract(up),
					0x00FF4020, 0xE0FFA080, 0x00FF4020, 0xE0FFA080);
			});
		}
	}

	/** ダメージ数字。世界の点を画面へ写して描く。 */
	private static void numbers(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || HitFeed.NUMBERS.isEmpty()) return;
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 eye = camera.position();
		Vec3 forward = new Vec3(camera.forwardVector().x(), camera.forwardVector().y(), camera.forwardVector().z());
		Font font = mc.font;
		long now = System.currentTimeMillis();
		for (HitFeed.Number n : HitFeed.NUMBERS) {
			long age = now - n.born();
			if (age >= HitFeed.NUMBER_MILLIS || n.at().subtract(eye).dot(forward) < 0.1) continue;
			Vec3 screen = mc.gameRenderer.projectPointToScreen(n.at());
			float t = age / (float) HitFeed.NUMBER_MILLIS;
			float x = (float) ((screen.x + 1) / 2 * g.guiWidth()) + n.drift() * (10 + 16 * t);
			float y = (float) ((1 - screen.y) / 2 * g.guiHeight()) - 12 - 26 * (1 - (1 - t) * (1 - t));
			float scale = HitFeed.scale(age, n.crit());
			String text = n.crit() ? n.text() + "!" : n.text();
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(scale, scale);
			int left = -font.width(text) / 2;
			g.text(font, text, left - 1, -4, 0xFF2A1C12, false);
			g.text(font, text, left + 1, -4, 0xFF2A1C12, false);
			g.text(font, text, left, -5, 0xFF2A1C12, false);
			g.text(font, text, left, -3, 0xFF2A1C12, false);
			g.text(font, text, left, -4, n.color(), false);
			g.pose().popMatrix();
		}
	}
}
