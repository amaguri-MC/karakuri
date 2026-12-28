package amaguri.karakuri.outfitclient;

/** 布・下げ物・歯車・炎など、骨にぶら下がる部品の動き（MC非依存）。部品は名前で見分ける。 */
final class PuppetSway {
	/** 1コマ分の材料。age=tick、walk=歩く速さ(0〜1)、phase=歩きの位相、wind=技のなびき、hang=体から見た真下の角度、hour と minute は実時間。 */
	record In(double age, double walk, double phase, double wind, double hang, double hour, double minute) {}

	/** 部品の回転（ラジアン）とずれ（ピクセル）を、作った時の形に足す。 */
	interface Sink {
		void add(String part, double x, double y, double z, double rx, double ry, double rz);
	}

	/** 動く部品と、その途中にある部品の名前。 */
	static final String[] PARTS = {"cape1", "cape2", "cape3", "veil_r", "veil_l", "tail_r", "tail_l", "tail_r2", "tail_l2", "apron", "apron2",
		"flap_r", "flap_l", "watch", "tassel", "pendulum", "flame", "flame2", "shade", "gear1", "gear2", "gear3", "gear_r", "gear_l",
		"hand_hour", "hand_min", "key", "curl"};

	private PuppetSway() {}

	static void apply(double[][] bones, In in, Sink to) {
		double age = in.age;
		double run = in.walk * (0.6 + 0.06 * Math.sin(in.phase * 1.2));
		double blow = in.wind * (0.55 + 0.1 * Math.sin(age * 1.1));
		// 仰向けに倒れたら布は背の下に敷く。滑っている間は床に刺さらないよう後ろへ流す
		double hung = in.hang <= 0 ? 0 : in.hang * Math.max(0, Math.min(1, (1.5 - in.hang) / 0.4)) * (1 + 1.3 * in.wind);
		double sway = Math.max(0.05, Math.min(2, 0.07 + 0.02 * Math.sin(age * 0.07) + Math.max(run, blow) + hung));
		turn(to, "cape1", sway * 0.7, 0, 0);
		turn(to, "cape2", sway * 0.2 + 0.02 * Math.sin(age * 0.09 - 1), 0, 0);
		turn(to, "cape3", sway * 0.12 + 0.03 * Math.sin(age * 0.09 - 2), 0, 0);
		turn(to, "veil_r", sway * 0.3, 0, 0.03 * Math.sin(age * 0.06));
		turn(to, "veil_l", sway * 0.3, 0, -0.03 * Math.sin(age * 0.06 + 1));

		// 裾は、腿が当たる分だけ押し出される
		double waist = bones[PuppetRig.PELVIS][3];
		double right = thigh(bones, PuppetRig.LEG_R) - waist, left = thigh(bones, PuppetRig.LEG_L) - waist;
		double flap = 0.05 + Math.max(run * 0.55, blow * 0.9) + Math.min(1.2, hung * 0.7);
		turn(to, "tail_r", Math.max(flap, right * 0.9 + 0.08), 0, 0.05);
		turn(to, "tail_l", Math.max(flap + 0.03 * Math.sin(age * 0.1), left * 0.9 + 0.08), 0, -0.05);
		turn(to, "tail_r2", flap * 0.35, 0, 0);
		turn(to, "tail_l2", flap * 0.35, 0, 0);
		turn(to, "apron", Math.max(-1.9, Math.min(-0.04, Math.min(right, left) - 0.06)), 0, 0);
		// 折れ目から下は、膝の手前で垂れる
		turn(to, "apron2", Math.max(0, Math.min(1.2, -Math.min(right, left) * 0.7)), 0, 0);
		turn(to, "flap_r", Math.min(0, right) * 0.95, 0, 0);
		turn(to, "flap_l", Math.min(0, left) * 0.95, 0, 0);

		double hang = Math.max(-1.4, Math.min(1.4, in.hang));
		turn(to, "watch", Math.min(hang, 0.2) - 0.05 + in.walk * 0.2 * Math.sin(in.phase * 0.9), 0, 0.07 * Math.sin(age * 0.08));
		turn(to, "tassel", hang + in.walk * 0.2 * Math.sin(in.phase * 0.9), 0, 0.06 * Math.sin(age * 0.09));
		turn(to, "pendulum", 0, 0, 0.42 * Math.sin(age * Math.PI / 20));

		// 火屋の炎
		to.add("flame", 0.15 * Math.sin(age * 0.31), 0, 0.15 * Math.sin(age * 0.23), 0.1 * Math.sin(age * 0.37), age * 0.03, 0.14 * Math.sin(age * 0.29) + 0.05 * Math.sin(age * 0.83));
		to.add("flame2", 0, 0.35 * Math.sin(age * 0.53), 0, 0.16 * Math.sin(age * 0.47 + 1), 0, 0.2 * Math.sin(age * 0.41 + 2));
		// 行灯の紙に映る影は、ゆっくり上下に泳ぐ
		to.add("shade", 0, 0.45 * Math.sin(age * 0.045), 0, 0, 0, 0);

		turn(to, "gear1", 0, 0, age * 0.05);
		turn(to, "gear2", 0, 0, -age * 0.0667);
		turn(to, "gear3", 0, 0, age * 0.1);
		turn(to, "gear_r", 0, 0, age * 0.04);
		turn(to, "gear_l", 0, 0, -age * 0.05);
		// 前から見て時計回り
		turn(to, "hand_hour", 0, 0, Math.PI * 2 * (in.hour % 12) / 12);
		turn(to, "hand_min", 0, 0, Math.PI * 2 * in.minute / 60);
		turn(to, "key", 0, 0, Math.floor(age / 20) * Math.PI / 6);
		turn(to, "curl", 0.04 * Math.sin(age * 0.1) + 0.12 * in.walk * Math.sin(in.phase * 1.3), 0, 0.03 * Math.sin(age * 0.07));
	}

	/** 腿の前後の傾き（後ろが+）。 */
	private static double thigh(double[][] bones, int k) {
		double[] top = bones[k], knee = bones[k + 1];
		return Math.atan2(knee[2] - top[2], Math.max(0.2, knee[1] - top[1]));
	}

	private static void turn(Sink to, String part, double rx, double ry, double rz) {
		to.add(part, 0, 0, 0, rx, ry, rz);
	}
}
