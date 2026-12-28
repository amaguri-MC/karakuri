package amaguri.karakuri.bossclient;

import amaguri.karakuri.boss.BossKind;
import amaguri.karakuri.boss.CinemaPayload;
import amaguri.karakuri.boss.SkipPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 親方のムービー（登場と撃破）。本人の画面だけの物。クライアントスレッド専用。 */
public final class Cinema {
	/** ジャンプキーをこれだけ押すと飛ばす（tick）。 */
	private static final int SKIP = 16;
	/** 終わりに本人のカメラへ戻る長さ。 */
	private static final int RETURN = 10;

	private static CinemaPayload show;
	private static ClientLevel level;
	private static int age, held;
	private static boolean armed;
	private static float yaw;

	private Cinema() {}

	/** ムービーの途中か。移動・攻撃・道具の入力は、この間は受け取らない。 */
	public static boolean active() {
		return show != null;
	}

	static void start(CinemaPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (p.scene() == CinemaPayload.STOP || mc.level == null || mc.player == null) {
			show = null;
			return;
		}
		show = p;
		level = mc.level;
		age = held = 0;
		// 入る前から押していたジャンプでは飛ばさない
		armed = false;
		Vec3 d = new Vec3(p.x(), p.y(), p.z()).subtract(mc.player.position());
		yaw = p.scene() == CinemaPayload.ENTER && d.horizontalDistance() > 1 ? (float) Math.toDegrees(Math.atan2(-d.x, d.z)) : mc.player.getYRot();
		aim(mc.player);
	}

	/** 終わった時に親方を向いているように、視点を保つ。 */
	private static void aim(LocalPlayer p) {
		p.setYRot(yaw);
		p.yRotO = yaw;
		if (show != null && show.scene() == CinemaPayload.ENTER) {
			p.setXRot(-4);
			p.xRotO = -4;
		}
	}

	/** 入力を見る処理より先に呼ぶ。 */
	static void tick(Minecraft mc) {
		if (show == null) return;
		if (mc.player == null || mc.level != level) {
			show = null;
			return;
		}
		if (mc.isPaused()) return;
		if (++age >= show.ticks()) {
			show = null;
			return;
		}
		aim(mc.player);
		boolean jump = mc.options.keyJump.isDown() && mc.gui.screen() == null;
		if (!jump) armed = true;
		held = jump && armed ? held + 1 : Math.max(0, held - 2);
		if (held < SKIP) return;
		if (ClientPlayNetworking.canSend(SkipPayload.TYPE)) ClientPlayNetworking.send(new SkipPayload(show.boss()));
		show = null;
	}

	static void clear() {
		show = null;
	}

	/** カメラ {x, y, z, yaw, pitch}。使わない時は null。view の CameraMixin が呼ぶ。 */
	public static double[] camera(float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (show == null || mc.player == null || mc.level != level) return null;
		double t = Math.min(age + partial, show.ticks());
		boolean enter = show.scene() == CinemaPayload.ENTER;
		double[] p = Path.at(enter, t, show.x(), show.y(), show.z(), show.yaw());
		// 柱や壁に入らない所まで寄せる
		Vec3 look = new Vec3(p[3], p[4], p[5]), at = new Vec3(p[0], p[1], p[2]);
		BlockHitResult hit = mc.level.clip(new ClipContext(look, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		if (hit.getType() != HitResult.Type.MISS) {
			double d = Math.max(2.5, hit.getLocation().distanceTo(look) - 0.6);
			at = look.add(at.subtract(look).normalize().scale(d));
		}
		double[] a = Path.look(new double[] {at.x, at.y, at.z, look.x, look.y, look.z});
		// 終わりは本人の肩ごしへ、撃破のはじめは本人の肩ごしから
		double back = Math.max(0, (t - show.ticks() + RETURN) / RETURN);
		if (!enter) back = Math.max(back, 1 - t / 8);
		if (back > 0) {
			back = back * back * (3 - 2 * back);
			LocalPlayer me = mc.player;
			Vec3 own = me.getEyePosition(partial).add(0, 0.46, 0).subtract(me.getViewVector(partial).scale(4.1));
			at = at.lerp(own, back);
			a[0] += Mth.wrapDegrees(me.getYRot() - a[0]) * back;
			a[1] += (me.getXRot() - a[1]) * back;
		}
		return new double[] {at.x, at.y, at.z, a[0], a[1]};
	}

	// ===== 帯と名札 =====

	private static double ease(double k) {
		k = Math.max(0, Math.min(1, k));
		return 1 - (1 - k) * (1 - k) * (1 - k);
	}

	private static int alpha(int rgb, double a) {
		return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb & 0xFFFFFF;
	}

	static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (show == null || mc.player == null) return;
		double t = age + delta.getGameTimeDeltaPartialTick(false);
		int w = g.guiWidth(), h = g.guiHeight();
		boolean enter = show.scene() == CinemaPayload.ENTER;
		double open = Math.min(ease(t / 10), 1 - Math.max(0, (t - show.ticks() + 8) / 8));
		if (enter) {
			// 灯りが順に入るまでの暗がり
			double dark = t < 24 ? 0.72 : t < 27 ? 0.52 : t < 30 ? 0.36 : t < 34 ? 0.2 : 0.2 * Math.max(0, 1 - (t - 34) / 8);
			if (dark > 0.01) g.fill(0, 0, w, h, alpha(0x05040A, dark));
			if (t >= 69.5 && t < 74) g.fill(0, 0, w, h, alpha(0xFFF0D0, 0.35 * (1 - (t - 69.5) / 4.5)));
		}
		int band = (int) (h * 0.13 * open);
		g.fill(0, 0, w, band, 0xFF000000);
		g.fill(0, h - band, w, h, 0xFF000000);
		BossKind kind = BossKind.byIndex(show.kind());
		if (enter && t > 71) card(g, mc.font, kind, t - 71, w, h);
		if (!enter && t > 46) {
			double k = ease((t - 46) / 6);
			String s = kind.jaName + "、止まる";
			float scale = 2.2f;
			text(g, mc.font, s, w / 2f - mc.font.width(s) * scale / 2, h * 0.7f + (float) (1 - k) * 8, scale, alpha(0xF8F1DE, k * open));
		}
		String hint = "ジャンプ長押しで飛ばす";
		int hx = w - mc.font.width(hint) - 10, hy = h - Math.max(12, band / 2 + 4);
		g.text(mc.font, hint, hx, hy, alpha(0xB8AE98, open), false);
		if (held > 0) g.fill(hx, hy + 10, hx + mc.font.width(hint) * Math.min(held, SKIP) / SKIP, hy + 12, 0xFFE2C373);
	}

	/** 名札。左下から帯が走り、肩書き、大きな名前の順に出る。 */
	private static void card(GuiGraphicsExtractor g, Font font, BossKind kind, double t, int w, int h) {
		double in = ease(t / 6), name = ease((t - 3) / 6), out = 1 - Math.max(0, Math.min(1, (show.ticks() - 4 - age) < 6 ? (6 - (show.ticks() - 4 - age)) / 6.0 : 0));
		float big = Math.min(5.2f, w * 0.42f / Math.max(1, font.width(kind.jaName)));
		int x = (int) (w * 0.07), y = (int) (h * 0.62), tall = (int) (9 * big + 24), length = (int) (w * 0.62 * in);
		// 右へ薄れる帯
		for (int i = 0; i < 24; i++) {
			int x0 = length * i / 24, x1 = length * (i + 1) / 24;
			g.fill(x0, y, x1, y + tall, alpha(0x0C0A10, 0.82 * out * (1 - i / 24.0)));
		}
		g.fill(0, y, length, y + 1, alpha(0xE2C373, out));
		g.fill(0, y + tall - 1, (int) (length * 0.8), y + tall, alpha(0xE2C373, out));
		g.fill(x - 8, y + 6, x - 5, y + tall - 6, alpha(kind.color, out * in));
		text(g, font, kind.title, x, y + 6, 1.2f, alpha(kind.color, out * in));
		text(g, font, kind.jaName, x + (float) (1 - name) * 30, y + 20, big, alpha(0xF8F1DE, out * name));
	}

	private static void text(GuiGraphicsExtractor g, Font font, String s, float x, float y, float scale, int color) {
		if (color >>> 24 < 6) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, s, 0, 0, color, true);
		g.pose().popMatrix();
	}
}
