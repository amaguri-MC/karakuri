package amaguri.karakuri.guardclient;

import amaguri.karakuri.guard.Act;
import net.minecraft.client.model.geom.ModelPart;

/** 不意打ちを受けた人形の崩れ方。どの種類にも同じ計算を重ねる。時刻は密偵の動き（TAKEDOWN_8〜11、20〜23）と同じ割合。 */
final class Taken {
	private static final float GROUND = 24;

	private Taken() {}

	static boolean is(Act act) {
		return act == Act.UNWIND || act == Act.CUT || act == Act.WHIRL || act == Act.LOFT
			|| act == Act.POUND || act == Act.TOPPLE || act == Act.INKED || act == Act.CURTAIN;
	}

	/** a から b までの進み 0〜1。両端はなめらか。 */
	private static float in(float t, float a, float b) {
		float k = Math.max(0, Math.min(1, (t - a) / (b - a)));
		return k * k * (3 - 2 * k);
	}

	/** 加速しながら落ちる。 */
	private static float drop(float t, float a, float b) {
		float k = Math.max(0, Math.min(1, (t - a) / (b - a)));
		return k * k;
	}

	private static float sin(double a) {
		return (float) Math.sin(a);
	}

	/** 打たれた直後だけ大きく、すぐに収まる 0〜1。 */
	private static float jolt(float t, float at) {
		return t < at ? 0 : (float) Math.exp(-(t - at) * 26);
	}

	/** ふだんの姿勢を作った後に呼ぶ。 */
	static void apply(ModelPart root, GuardRenderState s) {
		float t = s.actT, age = s.actAge;
		float pitch = 0, roll = 0, yaw = 0, lift = 0, fold = 0, nod = 0, turn = 0, tip = 0;
		// 腕の {前へ上げる, 横へ開く} 右・左
		float rx = 0, rz = 0, lx = 0, lz = 0, key = 0;
		// 背丈の縮みと、足の {右, 左} の振り
		float squash = 0, rl = 0, ll = 0;
		switch (s.act) {
			case UNWIND -> {
				// ぜんまいが戻り切る: 震え、首が回り、最後に力が抜けて沈む
				float hold = in(t, 0.24f, 0.33f), run = in(t, 0.33f, 0.62f), fall = drop(t, 0.56f, 0.78f);
				float shake = run * (1 - fall);
				pitch = 0.16f * hold + 0.03f * sin(age * 5) * shake + 0.42f * fall;
				roll = 0.05f * sin(age * 6.3) * shake;
				key = -run * run * 26;
				turn = 0.35f * sin(age * 3.1) * shake + 1.1f * drop(t, 0.4f, 0.62f) * (1 - fall);
				nod = -0.35f * hold * (1 - fall) + 1.0f * fall;
				tip = 0.3f * fall;
				rx = lx = -0.5f * hold * (1 - fall) + 0.35f * sin(age * 5.2) * shake;
				rz = 0.7f * hold * (1 - fall) + 0.1f * fall;
				lz = -rz;
				fold = fall;
			}
			case CUT -> {
				// 糸を断たれる: 右腕、左腕、首の順に落ち、膝から前へ崩れる
				float taut = in(t, 0.16f, 0.36f), a = drop(t, 0.39f, 0.48f), b = drop(t, 0.44f, 0.54f), c = drop(t, 0.48f, 0.58f), fall = drop(t, 0.54f, 0.78f);
				lift = 2.2f * taut * (1 - a);
				rx = -0.5f * taut * (1 - a) + 0.25f * sin((t - 0.39f) * 40) * a * (1 - fall);
				lx = -0.5f * taut * (1 - b) + 0.25f * sin((t - 0.44f) * 40) * b * (1 - fall);
				rz = 1.1f * taut * (1 - a);
				lz = -1.1f * taut * (1 - b);
				nod = -0.25f * taut * (1 - c) + 1.0f * c;
				tip = 0.5f * c * (1 - 0.4f * fall);
				roll = 0.16f * a * (1 - b) - 0.1f * b * (1 - fall);
				pitch = 0.12f * c + 0.95f * fall;
				fold = fall;
			}
			case WHIRL -> {
				// 鎖で巻かれ、引かれて独楽になる
				float wrap = in(t, 0.2f, 0.32f), spin = drop(t, 0.55f, 0.85f), out = in(t, 0.58f, 0.68f);
				pitch = -0.16f * wrap * (1 - out);
				yaw = 0.25f * sin(age * 4) * wrap * (1 - out) * 0.4f - spin * (float) Math.PI * 7;
				roll = 0.32f * out * sin(age * 1.4);
				lift = 1.5f * out;
				rx = lx = 0.25f * wrap * (1 - out);
				rz = -0.15f * wrap * (1 - out) + 1.5f * out;
				lz = -rz;
				nod = 0.3f * wrap * (1 - out) - 0.3f * out;
				tip = 0.35f * out * sin(age * 2.2);
			}
			case LOFT -> {
				// 風で床から浮き、手足を泳がせ、うつ伏せに落ちる
				float jab = in(t, 0.2f, 0.27f), up = in(t, 0.3f, 0.56f), fall = drop(t, 0.66f, 0.81f);
				pitch = -0.22f * jab * (1 - up) + 0.5f * up + 0.95f * fall;
				roll = 0.14f * sin(age * 0.9) * up * (1 - fall);
				lift = 11 * up * (1 - fall) + 1.5f * fall;
				rx = -1.5f * up * (1 - fall) + 0.3f * sin(age * 1.2) * up - 2.4f * fall;
				lx = -1.2f * up * (1 - fall) + 0.3f * sin(age * 1.2 + 1.6) * up - 2.4f * fall;
				rz = 0.7f * up;
				lz = -0.7f * up;
				nod = 0.5f * jab * (1 - up) - 0.5f * up;
				key = age * 0.4f * up;
			}
			case POUND -> {
				// だるま落とし: 右・左・右と打たれて一段ずつ縮み、最後の一打ちでつぶれる
				float a = jolt(t, 0.3f), b = jolt(t, 0.46f), c = jolt(t, 0.6f), d = jolt(t, 0.82f);
				squash = 0.11f * (in(t, 0.29f, 0.33f) + in(t, 0.45f, 0.49f) + in(t, 0.59f, 0.63f)) + 0.3f * in(t, 0.8f, 0.85f)
					+ 0.1f * (a + b + c) - 0.06f * in(t, 0.66f, 0.78f) * (1 - in(t, 0.8f, 0.82f));
				roll = 0.24f * a - 0.24f * b + 0.24f * c;
				pitch = 0.08f * in(t, 0.28f, 0.4f) + 0.1f * d;
				nod = 0.5f * (a + b + c) - 0.35f * in(t, 0.66f, 0.76f) + 0.75f * in(t, 0.8f, 0.86f);
				tip = -0.5f * a + 0.5f * b - 0.5f * c;
				rz = 0.15f + 0.9f * (a + b + c) + 1.35f * in(t, 0.8f, 0.86f);
				lz = -rz;
				rx = lx = -0.5f * in(t, 0.8f, 0.86f);
			}
			case TOPPLE -> {
				// あごへ尺が掛かり、反り返って後ろへ棒のように倒れる
				float hook = in(t, 0.31f, 0.36f), lean = in(t, 0.5f, 0.62f), fall = drop(t, 0.6f, 0.79f), end = jolt(t, 0.79f);
				pitch = -0.1f * hook - 0.2f * lean * (1 - fall) - 1.45f * fall + 0.14f * end;
				nod = -0.55f * hook * (1 - fall) - 0.2f * fall;
				lift = 0.8f * hook * (1 - lean) + 3.2f * fall;
				roll = 0.04f * sin(age * 4) * hook * (1 - fall);
				rx = -0.9f * hook + 0.4f * sin(age * 3.4) * hook * (1 - fall) - 1.7f * fall;
				lx = -0.9f * hook - 0.4f * sin(age * 3.4) * hook * (1 - fall) - 1.5f * fall;
				rz = 0.35f * hook + 0.5f * fall;
				lz = -rz;
				rl = -0.55f * lean * (1 - fall) - 0.7f * jolt(t, 0.74f) - 0.12f * fall;
				ll = -0.2f * lean * (1 - fall) - 0.4f * jolt(t, 0.76f);
			}
			case INKED -> {
				// 背に一本の線。気をつけのまま固まり、ゆらいで横へ倒れる
				float shock = in(t, 0.18f, 0.26f), wave = in(t, 0.5f, 0.66f), fall = drop(t, 0.64f, 0.82f), end = jolt(t, 0.82f);
				roll = 0.09f * sin((t - 0.5f) * 38) * wave * (1 - fall) + 1.5f * fall - 0.16f * end;
				lift = 1.2f * shock * (1 - wave) + 4 * fall;
				nod = -0.22f * shock;
				rz = 0.05f * shock;
				lz = -rz;
				rx = lx = 0.08f * shock;
			}
			case CURTAIN -> {
				// 耳元の一打ちで芯まで震え、つられて見得を切り、次の一打ちで深々と沈む
				float ring = jolt(t * 0.35f, 0.28f * 0.35f) * (1 - in(t, 0.42f, 0.5f)), pose = in(t, 0.4f, 0.52f) * (1 - in(t, 0.66f, 0.74f)), fall = in(t, 0.67f, 0.83f);
				roll = 0.1f * sin(age * 9) * ring + 0.16f * pose;
				yaw = 0.35f * pose;
				nod = 0.35f * sin(age * 7) * ring - 0.2f * pose + 1.15f * fall;
				turn = 0.7f * in(t, 0.4f, 0.48f) * pose;
				tip = 0.3f * pose;
				rx = -0.6f * ring - 1.5f * pose + 0.9f * fall;
				lx = -0.6f * ring - 0.3f * pose + 0.9f * fall;
				rz = 0.9f * ring + 0.5f * pose + 0.15f * fall;
				lz = -0.9f * ring - 1.35f * pose - 0.15f * fall;
				rl = -0.5f * pose;
				ll = 0.25f * pose;
				pitch = -0.08f * pose + 0.55f * fall;
				fold = fall;
			}
			default -> {
				return;
			}
		}
		boolean legs = root.hasChild("right_leg");
		// 脚のある人形は膝をつき、無い人形は胴がつぶれる
		root.yScale = (legs ? 1 : 1 - 0.18f * fold) * (1 - squash);
		root.xScale = root.zScale = 1 + 0.35f * squash;
		if (legs) lift -= 5.5f * fold;
		root.xRot = pitch;
		root.yRot = yaw;
		root.zRot = roll;
		root.x = GROUND * sin(roll);
		root.y = GROUND * (1 - (float) Math.cos(pitch)) + GROUND * (1 - (float) Math.cos(roll)) + GROUND * (1 - root.yScale) - lift;
		root.z = -GROUND * sin(pitch);
		if (legs) {
			float swing = s.act == Act.LOFT ? 0.5f * sin(age * 1.1) : 0;
			root.getChild("right_leg").xRot = 1.35f * fold - pitch * fold * 0.4f + swing + rl;
			root.getChild("left_leg").xRot = 1.15f * fold - pitch * fold * 0.4f - swing + ll;
		}
		if (root.hasChild("head")) {
			ModelPart head = root.getChild("head");
			head.xRot = nod;
			head.yRot = turn;
			head.zRot = tip;
		}
		if (root.hasChild("right_arm")) {
			ModelPart arm = root.getChild("right_arm");
			arm.xRot = rx;
			arm.yRot = 0;
			arm.zRot = rz;
		}
		if (root.hasChild("left_arm")) {
			ModelPart arm = root.getChild("left_arm");
			arm.xRot = lx;
			arm.yRot = 0;
			arm.zRot = lz;
		}
		ModelPart back = root.hasChild("key") ? root : root.hasChild("body") ? root.getChild("body") : null;
		if (back != null && back.hasChild("key")) back.getChild("key").zRot += key;
	}
}
