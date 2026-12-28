package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.Mark;
import amaguri.karakuri.outfit.MarkPayload;
import amaguri.karakuri.outfit.NoticePayload;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 頭の上の印と、照準のそばの「命中」「届かない」。クライアントスレッド専用。 */
public final class MarkFx {
	private static final double SIGHT = 56;
	private static final int SHOWN = 4, POP = 7, FADE = 7, NOTICE = 26;

	private static final class Shown {
		int stacks, age, left, total;
		int pop = POP;
		int fade = -1;
	}

	private static final Map<Integer, EnumMap<Mark, Shown>> ALL = new HashMap<>();
	private static ClientLevel last;

	/** 今出している短い文。 */
	private static String text;
	private static boolean good;
	private static int color, age = NOTICE;
	/** 同じ時に何体へ当てたか。 */
	private static Mark counting;
	private static final Set<Integer> COUNTED = new HashSet<>();
	private static int countAge;

	private MarkFx() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(MarkPayload.TYPE, (p, c) -> receive(p));
		ClientPlayNetworking.registerGlobalReceiver(NoticePayload.TYPE, (p, c) -> say(p.good(), p.text(), p.good() ? 0xFFE2A0 : 0xC8B8A8, 1));
		ClientTickEvents.END_CLIENT_TICK.register(MarkFx::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(MarkFx::clear));
		LevelRenderEvents.COLLECT_SUBMITS.register(MarkFx::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Karakuri.id("skill_notice"), MarkFx::hud);
	}

	private static void clear() {
		ALL.clear();
		COUNTED.clear();
		counting = null;
		age = NOTICE;
	}

	private static void receive(MarkPayload p) {
		Minecraft mc = Minecraft.getInstance();
		Mark mark = Mark.byIndex(p.mark());
		if (mc.level == null || mark == null) return;
		if (mc.level != last) {
			last = mc.level;
			clear();
		}
		EnumMap<Mark, Shown> of = ALL.computeIfAbsent(p.entity(), k -> new EnumMap<>(Mark.class));
		Shown s = of.get(mark);
		if (p.ticks() <= 0) {
			if (s != null && s.fade < 0) s.fade = 0;
			return;
		}
		boolean fresh = s == null || s.fade >= 0;
		if (fresh) of.put(mark, s = new Shown());
		else if (p.by() >= 0 || p.stacks() > s.stacks) s.pop = POP;
		s.stacks = p.stacks();
		s.left = p.ticks();
		s.total = fresh || p.by() >= 0 ? p.ticks() : Math.max(s.total, p.ticks());
		if (mc.player != null && p.by() == mc.player.getId()) mine(mark, p);
	}

	/** 自分が当てた。同じ技で何体に当てたかは、少しの間まとめて数える。 */
	private static void mine(Mark mark, MarkPayload p) {
		if (counting != mark || countAge > 3) COUNTED.clear();
		counting = mark;
		countAge = 0;
		boolean first = COUNTED.isEmpty();
		COUNTED.add(p.entity());
		boolean full = mark.max > 1 && p.stacks() >= mark.max;
		String s = "命中 " + mark.jaName + (p.stacks() > 1 ? "×" + p.stacks() : "") + (full ? " 最大！" : "") + (COUNTED.size() > 1 ? " " + COUNTED.size() + "体" : "");
		if (!first) {
			// 音は1回だけ。文だけ書き換える
			text = s;
			age = Math.min(age, 3);
			return;
		}
		say(true, s, mark.color, 0.85f + 0.95f * (p.stacks() - 1) / Math.max(1, mark.max - 1) * (mark.max > 1 ? 1 : 0));
		if (full) play(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6f, 0.9f);
	}

	private static void say(boolean ok, String s, int rgb, float pitch) {
		text = s;
		good = ok;
		color = rgb;
		age = 0;
		if (ok) {
			play(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), pitch, 0.55f);
			play(SoundEvents.AMETHYST_BLOCK_HIT, pitch * 1.1f, 0.6f);
		} else {
			play(SoundEvents.DISPENSER_FAIL, 0.7f, 0.5f);
			play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f);
		}
	}

	private static void play(SoundEvent s, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
	}

	private static void tick(Minecraft mc) {
		if (mc.level != last) {
			last = mc.level;
			clear();
		}
		if (mc.level == null || mc.isPaused()) return;
		if (age < NOTICE) age++;
		countAge++;
		ALL.entrySet().removeIf(e -> {
			Entity on = mc.level.getEntity(e.getKey());
			boolean gone = on == null || !on.isAlive();
			e.getValue().values().removeIf(s -> {
				s.age++;
				if (s.pop > 0) s.pop--;
				if (s.fade < 0 && (--s.left <= 0 || gone)) s.fade = 0;
				return s.fade >= 0 && ++s.fade > FADE;
			});
			return e.getValue().isEmpty();
		});
	}

	// ===== 頭の上 =====

	private record Spot(double[] at, double size, List<Map.Entry<Mark, Shown>> marks) {}

	/** 並べる印。足の止まる印がある時は、ただの鈍りは出さない。 */
	private static List<Map.Entry<Mark, Shown>> pick(EnumMap<Mark, Shown> of) {
		boolean stopped = of.containsKey(Mark.STITCH) || of.containsKey(Mark.CANDY) || of.containsKey(Mark.COWER) || of.containsKey(Mark.STUN) || of.containsKey(Mark.SLEEP)
			|| of.containsKey(Mark.WET) || of.containsKey(Mark.TIME);
		List<Map.Entry<Mark, Shown>> out = new ArrayList<>();
		for (Map.Entry<Mark, Shown> e : of.entrySet()) {
			if (e.getKey() == Mark.SLOW && stopped || out.size() >= SHOWN) continue;
			out.add(e);
		}
		return out;
	}

	private static void render(LevelRenderContext context) {
		if (ALL.isEmpty() || amaguri.karakuri.bossclient.Cinema.active()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<Spot> spots = new ArrayList<>();
		for (Map.Entry<Integer, EnumMap<Mark, Shown>> e : ALL.entrySet()) {
			Entity on = mc.level.getEntity(e.getKey());
			if (on == null || on.isInvisible()) continue;
			Vec3 at = on.getPosition(partial).subtract(cam);
			double far = at.length();
			if (far > SIGHT || far < 0.4) continue;
			boolean boss = on instanceof GuardEntity g && g.isBoss();
			// 遠くでも読めるよう、離れるほど少し大きく
			double size = Math.max(0.15, Math.min(0.62, 0.13 + 0.017 * far)) * (boss ? 1.5 : 1);
			// 大きな親方のそばでは、見上げなくても読める高さまで下げる
			double y = Math.min(at.y + on.getBbHeight() + 0.4 + size * 1.7, Math.max(0.35, far * 0.32));
			spots.add(new Spot(new double[] {at.x, boss ? y : at.y + on.getBbHeight() + 0.4 + size * 1.7, at.z}, size, pick(e.getValue())));
		}
		if (spots.isEmpty()) return;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(TrickFx.WHITE), (pose, vc) -> {
			TrickFx.Paint paint = new TrickFx.Paint(pose, vc, TrickFx.SOLID);
			for (Spot s : spots) row(new MarkArt(paint), s, partial);
		});
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
			TrickFx.Paint paint = new TrickFx.Paint(pose, vc, TrickFx.GLOW);
			for (Spot s : spots) row(new MarkArt(paint), s, partial);
		});
	}

	private static void row(MarkArt art, Spot s, float partial) {
		double flat = Math.max(1.0e-4, Math.hypot(s.at[0], s.at[2])), rx = -s.at[2] / flat, rz = s.at[0] / flat;
		int n = s.marks.size();
		for (int i = 0; i < n; i++) {
			Shown m = s.marks.get(i).getValue();
			double shift = (i - (n - 1) / 2.0) * 2.75 * s.size;
			art.at(new double[] {s.at[0] + rx * shift, s.at[1], s.at[2] + rz * shift}, s.size).draw(s.marks.get(i).getKey(), m.stacks, m.age + partial,
				Math.max(0, m.left - partial) / Math.max(1, m.total), Math.max(0, m.pop - partial) / POP, m.fade < 0 ? 0 : Math.min(1, (m.fade + partial) / FADE));
		}
	}

	// ===== 照準のそば =====

	private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (age >= NOTICE || text == null || mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null || amaguri.karakuri.bossclient.Cinema.active()) return;
		float t = age + delta.getGameTimeDeltaPartialTick(false), a = Math.min(1, (NOTICE - t) / 7);
		if (a <= 0.05f) return;
		Font font = mc.font;
		int w = font.width(text);
		float pop = good ? 1 + 0.35f * Math.max(0, 1 - t / 5) : 1, shake = good ? 0 : (float) (Math.sin(t * 2.6) * Math.max(0, 1 - t / 8) * 3);
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() / 2f + shake, g.guiHeight() / 2f + 24);
		g.pose().scale(pop, pop);
		int half = w / 2 + 9, alpha = (int) (255 * a) << 24;
		g.fill(-half, -2, half, 11, (int) (150 * a) << 24 | 0x1B1512);
		g.fill(-half, 10, half, 11, alpha | color);
		// 左端の印: 効いたら菱形、外したら×
		for (int i = 0; i < 5; i++) {
			int d = good ? 2 - Math.abs(i - 2) : 0;
			if (good) g.fill(-half + 4 - d, 2 + i, -half + 5 + d, 3 + i, alpha | color);
			else {
				g.fill(-half + 2 + i, 2 + i, -half + 3 + i, 3 + i, alpha | color);
				g.fill(-half + 6 - i, 2 + i, -half + 7 - i, 3 + i, alpha | color);
			}
		}
		g.text(font, text, -w / 2 + 3, 1, alpha | (good ? 0xFFF6DC : 0xD8C8B8), true);
		g.pose().popMatrix();
	}
}
