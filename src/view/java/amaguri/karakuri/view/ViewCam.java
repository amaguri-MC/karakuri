package amaguri.karakuri.view;

import amaguri.karakuri.Realms;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.panel.PanelConfig;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 屋敷・飛行船・稽古場の肩越しカメラ。描画スレッド（＝クライアントスレッド）専用。 */
public final class ViewCam {
	private static LocalPlayer last;
	private static Level lastLevel;
	private static long lastNanos;
	private static double lastX, lastY, lastZ;
	/** カメラを置いた回数。0 の間は照準に使わない。 */
	private static boolean placed;

	/** 右肩なら1、左肩なら-1。 */
	private static int shoulder = 1;
	private static double side = 1, aim, wide, zoom, tight, tightTo, back = 1, out = 1, dist = 3.6, smoothY;
	private static double dip, dipSpeed;
	private static boolean wasGround = true;
	private static double fallSpeed;
	private static Vec3 position = Vec3.ZERO;
	private static double yaw, pitch;
	/** 不意打ちの見せ方。finish=効いている割合、finishBase=怪盗から人形への向き、finishSide=回り込む側（0 ならまだ決めていない）。 */
	private static double finish, finishBase, finishGap;
	private static int finishSide;
	/** 目とカメラの間。 */
	private static double near = 4;

	/** 不意打ちで横へ回り込む角度。 */
	private static final double FINISH_TURN = 56;

	private ViewCam() {}

	/** 3人称固定の次元か。 */
	public static boolean stage(Level level) {
		return level != null && Realms.ours(level);
	}

	/** 今このカメラを使っているか。観戦・就寝・他の実体の視点ではバニラに任せる。 */
	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null || mc.level == null || !stage(mc.level)) return false;
		return mc.getCameraEntity() == mc.player && !mc.player.isSpectator() && !mc.player.isSleeping();
	}

	/** 右クリックで構えているか。 */
	public static boolean aiming() {
		Minecraft mc = Minecraft.getInstance();
		if (!active() || mc.gui.screen() != null || !mc.player.isAlive() || !mc.options.keyUse.isDown()) return false;
		Weapon w = WeaponClientInit.held(mc.player);
		return w != null && w.slot != Weapon.Slot.MELEE;
	}

	static void swapShoulder() {
		shoulder = -shoulder;
	}

	static boolean placed() {
		return placed && active();
	}

	static Vec3 position() {
		return position;
	}

	/** 揺れを含まないカメラの向き。 */
	static double[] forward() {
		return CameraMath.forward(yaw, pitch);
	}

	/** 体の向きと切り離したカメラか（手帳の設定）。 */
	static boolean free() {
		return !PanelConfig.cameraFixed;
	}

	/** 撮影テスト用。視点と狙いを変えずに、カメラだけを横へ回す角度。遊ぶ時は常に0。 */
	public static double peek;

	static void beginFinish(double base, double gap) {
		finishBase = base;
		finishGap = gap;
		finishSide = 0;
	}

	/** 向きを視点から変えているか。 */
	public static boolean turned() {
		return finish > 0.001 || peek != 0;
	}

	public static float yaw() {
		return (float) yaw;
	}

	public static float pitch() {
		return (float) pitch;
	}

	static double near() {
		return active() ? near : 4;
	}

	/** tick ごとの判定（着地・天井の低さ）。 */
	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (!active()) {
			placed = false;
			return;
		}
		boolean ground = p.onGround();
		if (ground && !wasGround && fallSpeed < -0.45 && !p.isPassenger()) dipSpeed = Math.max(dipSpeed, Math.min(4.5, -fallSpeed * 3.4));
		wasGround = ground;
		fallSpeed = ground ? 0 : p.getDeltaMovement().y;
		// 出入り口の鴨居だけでは低くしない。本人の上と、すぐ後ろの両方が低い時だけ
		double[] f = CameraMath.forward(p.getYRot(), 0);
		Vec3 feet = p.position().add(0, 0.2, 0);
		double here = headroom(p, feet);
		BlockHitResult wall = p.level().clip(new ClipContext(feet, feet.add(-f[0] * 1.6, 0, -f[2] * 1.6), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		boolean blocked = wall.getType() != HitResult.Type.MISS;
		double behind = blocked ? here : headroom(p, feet.add(-f[0] * 1.6, 0, -f[2] * 1.6));
		tightTo = CameraMath.tight(Math.max(here, behind));
	}

	private static double headroom(LocalPlayer p, Vec3 from) {
		BlockHitResult hit = p.level().clip(new ClipContext(from, from.add(0, 3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? 4 : hit.getLocation().y - from.y + 0.2;
	}

	/** バニラが向きと目の位置を決めた後に呼ぶ。カメラの新しい位置を返す。 */
	public static Vec3 place(float partial, float eyeHeight, float yRot, float xRot) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		long nanos = System.nanoTime();
		double dt = (nanos - lastNanos) / 1.0e9;
		lastNanos = nanos;
		Vec3 feet = p.getPosition(partial);
		boolean jump = p != last || p.level() != lastLevel || !placed || dt > 1
			|| feet.distanceToSqr(lastX, lastY, lastZ) > 16;
		last = p;
		lastLevel = p.level();
		lastX = feet.x;
		lastY = feet.y;
		lastZ = feet.z;
		dt = Math.min(0.1, Math.max(0, dt));

		Anims.Look look = Anims.look(p);
		boolean aiming = aiming();
		double wideTo = look.sliding() || look.bigJump() ? 1 : 0;
		double zoomTo = WeaponClientInit.zooming() ? 1 : 0;
		if (jump) {
			side = shoulder;
			aim = wide = zoom = dip = dipSpeed = 0;
			tight = tightTo;
			smoothY = feet.y;
			out = back = 1;
			dist = 3.6;
			finish = 0;
		}
		side = CameraMath.ease(side, shoulder, 9, dt);
		aim = CameraMath.ease(aim, aiming ? 1 : 0, 13, dt);
		wide = CameraMath.ease(wide, wideTo, wideTo > wide ? 9 : 4, dt);
		zoom = CameraMath.ease(zoom, zoomTo, 14, dt);
		tight = CameraMath.ease(tight, tightTo, 7, dt);
		// 階段や段差の上下をならす。大きく離れはしない
		smoothY = CameraMath.ease(smoothY, feet.y, 18, dt);
		smoothY = Math.max(feet.y - 0.35, Math.min(feet.y + 0.35, smoothY));
		// 着地の沈み（ばね）
		for (double left = dt; left > 0; left -= 0.008) {
			double h = Math.min(0.008, left);
			dipSpeed += (-190 * dip - 24 * dipSpeed) * h;
			dip += dipSpeed * h;
		}
		dip = Math.max(-0.1, Math.min(0.5, dip));

		boolean free = free();
		finish = CameraMath.ease(finish, Finisher.busy() ? 1 : 0, Finisher.busy() ? 11 : 6, dt);
		if (finish < 0.001 && !Finisher.busy()) finish = 0;
		// 構えていない時は、傀儡を画面の中ほどに置いて少し引く
		double goal = mix(mix((free ? 4.1 : 3.6) + 1.0 * wide, 2.5, aim), 1.5 - 0.3 * aim, tight);
		if (p.isPassenger()) goal += 1;
		goal = mix(goal, Math.min(goal, 3.1), finish);
		double sideways = side * mix(mix(free ? 0.42 : 0.85, 1.0, aim), 0.34, tight) * (1 - finish);
		double up = mix(mix((free ? 0.46 : 0.4) - 0.3 * (look.sliding() ? wide : 0), 0.16, aim), -0.25, tight) * (1 - finish)
			- 0.35 * finish + smoothY - feet.y - dip;
		dist = CameraMath.ease(dist, goal, 12, dt);

		double[] eye = {feet.x, feet.y + eyeHeight, feet.z};
		if (Finisher.busy() && finishSide == 0) finishSide = roomier(p, eye, yRot);
		yaw = yRot + peek;
		pitch = xRot;
		if (finish > 0) {
			yaw = Facing.lerp(yRot, finishBase + finishSide * FINISH_TURN, finish);
			pitch = mix(xRot, 9, finish);
		}
		// 位置だけは低く回り込ませる。画面の向きは視点のまま
		double orbit = free ? mix(CameraMath.orbit(pitch), pitch, Math.max(aim, tight)) : pitch;
		List<double[]> walls = walls(p, eye, dist + 1.6, yaw, orbit);
		double[] r = CameraMath.right(yaw), front = CameraMath.forward(finishBase, 0);
		double ahead = finish * finishGap * 0.5;
		double[] shift = {r[0] * sideways + front[0] * ahead, up, r[2] * sideways + front[2] * ahead};
		// 詰まる時はすぐ、戻る時はゆっくり
		out = CameraMath.pull(out, CameraMath.place(eye, yaw, orbit, shift, dist, walls)[3], 8, dt);
		double[] at = {eye[0] + shift[0] * out, eye[1] + shift[1] * out, eye[2] + shift[2] * out};
		double[] f = CameraMath.forward(yaw, orbit);
		double[] behind = {-f[0] * dist, -f[1] * dist, -f[2] * dist};
		back = CameraMath.pull(back, CameraMath.sweep(at, behind, CameraMath.RADIUS, walls), 5, dt);
		position = new Vec3(at[0] + behind[0] * back, at[1] + behind[1] * back, at[2] + behind[2] * back);
		near = Math.sqrt(position.distanceToSqr(eye[0], eye[1], eye[2]));
		placed = true;
		return position;
	}

	/** 不意打ちを見る側。広い方、同じなら今のカメラに近い方。 */
	private static int roomier(LocalPlayer p, double[] eye, double yRot) {
		int near = Clip.wrap(yRot - finishBase) >= 0 ? 1 : -1, best = near;
		double most = -1;
		for (int s : new int[] {near, -near}) {
			double y = finishBase + s * FINISH_TURN;
			double b = CameraMath.place(eye, y, 9, new double[] {0, -0.35, 0}, 3.1, walls(p, eye, 4.7, y, 9))[4];
			if (b > most + 0.15) {
				most = b;
				best = s;
			}
		}
		return best;
	}

	private static List<double[]> walls(LocalPlayer p, double[] eye, double reach, double yaw, double pitch) {
		List<double[]> out = new ArrayList<>();
		// カメラが通る範囲（目の後ろ側）だけを調べる
		double[] f = CameraMath.forward(yaw, pitch);
		double[] end = {eye[0] - f[0] * reach, eye[1] - f[1] * reach, eye[2] - f[2] * reach};
		AABB area = new AABB(Math.min(eye[0], end[0]), Math.min(eye[1], end[1]), Math.min(eye[2], end[2]),
			Math.max(eye[0], end[0]), Math.max(eye[1], end[1]), Math.max(eye[2], end[2])).inflate(1.6);
		for (VoxelShape shape : p.level().getBlockCollisions(p, area)) {
			for (AABB b : shape.toAabbs()) out.add(new double[] {b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ});
		}
		return out;
	}

	private static double mix(double a, double b, double t) {
		return a + (b - a) * t;
	}

	/** 視野。滑り・大ジャンプで広く、構えで狭く、遠雷は遠眼鏡なみに。 */
	public static float fov(float base) {
		return (float) ((base + 8 * wide * (1 - aim)) * mix(1, 0.8, aim) * mix(1, 0.4, zoom) * mix(1, 0.88, finish));
	}
}
