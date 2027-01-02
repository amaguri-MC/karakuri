package amaguri.karakuri.view;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.AnimPayload;
import amaguri.karakuri.weapon.Takedown;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** 本人が不意打ちをかけている間の、体の寄せと操作止め。位置は速度で動かすので壁には入らない。クライアントスレッド専用。 */
public final class Finisher {
	/** 寄り切るまでの tick。 */
	private static final int STEP = 4;

	private static LocalPlayer player;
	private static int guard, age, length;
	private static double gap;
	private static boolean stay;
	/** 密偵から人形への向き（度）。 */
	private static double yaw;
	/** 人形の最後の位置。倒れて消えた後も使う。 */
	private static Vec3 at = Vec3.ZERO;

	private Finisher() {}

	/** 動作の途中か。移動と道具の入力は、この間は受け取らない。 */
	public static boolean busy() {
		LocalPlayer p = Minecraft.getInstance().player;
		return player != null && p == player && p.isAlive() && age < length;
	}

	static void start(LocalPlayer p, AnimPayload a) {
		int w = Takedown.weapon(a.param());
		Takedown.Style style = w < Weapon.values().length ? Takedown.style(Weapon.values()[w]) : null;
		if (style == null) return;
		player = p;
		guard = Takedown.guard(a.param());
		stay = Takedown.stay(a.param());
		age = 0;
		length = Math.max(1, Math.min(40, a.ticks()));
		gap = style.gap();
		yaw = p.getYRot();
		at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5));
		if (p.level().getEntity(guard) instanceof GuardEntity g) {
			at = g.position();
			gap += g.getBbWidth() / 2;
			Vec3 d = at.subtract(p.position());
			yaw = d.horizontalDistance() < 0.2 ? g.yBodyRot : Facing.yaw(d.x, d.z);
		}
		ViewCam.beginFinish(yaw, at, stay ? at.subtract(p.position()).horizontalDistance() : gap);
	}

	static void stop() {
		player = null;
	}

	/** 移動技や道具の判定より先に呼ぶ。 */
	static void tick(Minecraft mc) {
		if (player == null) return;
		if (!busy() || mc.level == null) {
			stop();
			return;
		}
		if (mc.isPaused()) return;
		age++;
		// 押された分は捨てる（終わってからまとめて出ないように）
		for (KeyMapping k : MoveClientInit.ABILITY_KEYS) eat(k);
		eat(MoveClientInit.ROLL_KEY);
		for (KeyMapping k : mc.options.keyHotbarSlots) eat(k);
		eat(mc.options.keySwapOffhand);
		LocalPlayer p = player;
		p.setSprinting(false);
		if (p.level().getEntity(guard) instanceof GuardEntity g && g.isAlive()) at = g.position();
		Vec3 go = Vec3.ZERO;
		if (!stay && age <= STEP) {
			Vec3 front = Vec3.directionFromRotation(0, (float) yaw);
			go = at.subtract(front.scale(gap)).subtract(p.position()).multiply(1, 0, 1).scale(1.0 / (STEP - age + 1));
			if (go.lengthSqr() > 1) go = go.normalize();
		}
		p.setDeltaMovement(go.x, Math.min(0, p.getDeltaMovement().y), go.z);
	}

	private static void eat(KeyMapping key) {
		while (key.consumeClick()) {}
	}
}
