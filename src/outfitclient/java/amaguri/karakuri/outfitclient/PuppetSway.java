package amaguri.karakuri.outfitclient;

/** 布・下げ物・歯車・炎など、骨にぶら下がる部品の動き（MC非依存）。部品は名前で見分ける。 */
final class PuppetSway {
	/** 1コマ分の材料。age=tick、walk=歩く速さ(0〜1)、phase=歩きの位相、wind=技のなびき、hang=体から見た真下の角度、hour と minute は実時間、skill=道具を使っている強さ(0〜1)。 */
	record In(double age, double walk, double phase, double wind, double hang, double hour, double minute, double skill) {}

	/** 部品の回転（ラジアン）とずれ（ピクセル）を、作った時の形に足す。 */
	interface Sink {
		void add(String part, double x, double y, double z, double rx, double ry, double rz);
	}

	/** 動く部品と、その途中にある部品の名前。 */
	static final String[] PARTS = {"cape1", "cape2", "cape3", "veil_r", "veil_l", "tail_r", "tail_l", "tail_r2", "tail_l2", "apron", "apron2",
		"flap_r", "flap_l", "watch", "tassel", "pendulum", "flame", "flame2", "shade", "gear1", "gear2", "gear3", "gear_r", "gear_l",
		"hand_hour", "hand_min", "key", "curl",
		"globe", "fish", "stick1", "stick2", "stick3", "stick4",
		"kite", "kitetail_r", "kitetail_l", "kitetail_r2", "kitetail_l2", "pinwheel", "reel_r", "reel_l",
		"jaw", "ear_r", "ear_l", "mane", "mane2", "mane_r", "mane_l", "tuft", "tuft2",
		"hair1", "hair2", "hair3", "hair4", "lock_r", "lock_l", "sleeve_r", "sleeve_l",
		"hoodveil", "pulley", "sack_r", "sack_l", "trap_r", "trap_l"};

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

		candy(in, to);
		kite(in, sway, to);
		lion(in, sway, to);
		ink(bones, in, run, blow, to);
		stage(in, blow, to);
	}

	/** 飴細工師: 玉の中を金魚が回る。背の飴は竹串ごとしなる。 */
	private static void candy(In in, Sink to) {
		double age = in.age, s = in.skill;
		double a = age * 0.045 + s * Math.PI * 2;
		to.add("fish", -0.8 * Math.cos(a), 0.35 * Math.sin(age * 0.06) - 0.4 * s, 0.8 * Math.sin(a), 0, a, 0.08 * Math.sin(age * 0.3));
		for (int i = 1; i <= 4; i++) {
			double bounce = in.walk * 0.09 * Math.sin(in.phase * 1.3 + i) + 0.14 * s * Math.sin(age * 0.8 + i * 1.7);
			turn(to, "stick" + i, 0.02 * Math.sin(age * 0.08 + i) + bounce - 0.12 * in.wind, 0, 0.03 * Math.sin(age * 0.06 + i * 2));
		}
	}

	/** 凧師: 大凧は風をはらみ、道具を使うと背から浮き上がる。糸巻きと風車が回る。 */
	private static void kite(In in, double sway, Sink to) {
		double age = in.age, s = in.skill;
		to.add("kite", 0.15 * Math.sin(age * 0.05), -2.5 * s, 0.8 * s, Math.min(0.4, sway * 0.22) + 0.03 * Math.sin(age * 0.11), 0,
			0.035 * Math.sin(age * 0.06) + 0.05 * in.walk * Math.sin(in.phase * 0.7) + 0.1 * s * Math.sin(age * 0.5));
		for (int i = 0; i < 2; i++) {
			String side = i == 0 ? "r" : "l";
			turn(to, "kitetail_" + side, Math.min(1.1, sway * 0.6) + 0.05 * Math.sin(age * 0.12 + i), 0, 0.07 * Math.sin(age * 0.09 + i * 2));
			turn(to, "kitetail_" + side + "2", sway * 0.2 + 0.1 * Math.sin(age * 0.12 - 1 + i), 0, 0.1 * Math.sin(age * 0.09 - 1 + i * 2));
			turn(to, "reel_" + side, 0, (i == 0 ? -1 : 1) * (in.phase * 0.35 + s * Math.PI * 4), 0);
		}
		turn(to, "pinwheel", 0, 0, age * 0.09 + in.phase * 0.5 + s * Math.PI * 4);
	}

	/** 獅子舞: 歩くと顎が鳴り、道具を使うと大口を開けて歯を打つ。 */
	private static void lion(In in, double sway, Sink to) {
		double age = in.age, s = in.skill;
		turn(to, "jaw", 0.05 + 0.025 * Math.sin(age * 0.08) + 0.1 * in.walk * Math.abs(Math.sin(in.phase * 0.7)) + s * (0.34 + 0.2 * Math.cos(age * 1.3)), 0, 0);
		double flick = Math.max(0, Math.sin(age * 0.05) - 0.93) * 4 * Math.sin(age * 1.4);
		turn(to, "ear_r", 0, 0, 0.1 * in.walk * Math.sin(in.phase * 1.4) + flick + 0.35 * s);
		turn(to, "ear_l", 0, 0, -0.1 * in.walk * Math.sin(in.phase * 1.4) - 0.35 * s);
		turn(to, "mane", Math.min(1.1, sway * 0.55), 0, 0.03 * Math.sin(age * 0.07));
		turn(to, "mane2", sway * 0.15 + 0.05 * Math.sin(age * 0.09 - 1), 0, 0.05 * Math.sin(age * 0.07 - 1));
		turn(to, "mane_r", Math.min(0.9, sway * 0.4), 0, 0.04 * Math.sin(age * 0.08) + 0.1 * s);
		turn(to, "mane_l", Math.min(0.9, sway * 0.4), 0, -0.04 * Math.sin(age * 0.08 + 1) - 0.1 * s);
		turn(to, "tuft", 0.06 * Math.sin(age * 0.07), 0, 0.12 * Math.sin(age * 0.09) + 0.25 * in.walk * Math.sin(in.phase * 0.7) + 0.4 * s * Math.sin(age * 0.7));
		turn(to, "tuft2", 0.08 * Math.sin(age * 0.07 - 1), 0, 0.14 * Math.sin(age * 0.09 - 0.8));
	}

	/** 墨師: 筆の穂先が風と逆へしなり、袂は腕の向きによらず真下へ垂れる。 */
	private static void ink(double[][] bones, In in, double run, double blow, Sink to) {
		double age = in.age, s = in.skill;
		double back = 0.16 * run + 0.25 * blow;
		turn(to, "hair1", -back * 0.4 + 0.015 * Math.sin(age * 0.07), 0, 0.02 * Math.sin(age * 0.06));
		turn(to, "hair2", -back * 0.7 + 0.03 * Math.sin(age * 0.07 - 0.7) + 0.2 * s, 0, 0.03 * Math.sin(age * 0.06 - 0.7));
		turn(to, "hair3", -back + 0.05 * Math.sin(age * 0.07 - 1.4) + 0.3 * s, 0, 0.05 * Math.sin(age * 0.06 - 1.4) + 0.2 * s * Math.sin(age * 0.6));
		turn(to, "hair4", -back + 0.08 * Math.sin(age * 0.07 - 2.1) + 0.35 * s, 0, 0.08 * Math.sin(age * 0.06 - 2.1) + 0.35 * s * Math.sin(age * 0.6 - 0.8));
		double lean = Math.max(-0.2, Math.min(1, in.hang)) * 0.7 + 0.25 * (run + blow);
		turn(to, "lock_r", lean + 0.04 * Math.sin(age * 0.08), 0, 0.04 * Math.sin(age * 0.07));
		turn(to, "lock_l", lean + 0.04 * Math.sin(age * 0.08 + 1), 0, -0.04 * Math.sin(age * 0.07 + 1));
		for (int i = 0; i < 2; i++) {
			double[] q = PuppetRig.quat(bones[(i == 0 ? PuppetRig.ARM_R : PuppetRig.ARM_L) + 1]);
			// 体から見た真下を、前腕の中の向きに直す
			double[] g = amaguri.karakuri.view.Q.rot(amaguri.karakuri.view.Q.inv(q), new double[] {0, Math.cos(in.hang), Math.sin(in.hang)});
			double fall = Math.atan2(g[2], g[1]);
			// 腕を上げた時は裏返らず、肘の側へ落ちる
			if (fall < -Math.PI / 2) fall += Math.PI * 2;
			turn(to, i == 0 ? "sleeve_r" : "sleeve_l", Math.max(0.12, Math.min(2.2, fall)) + 0.3 * blow + 0.05 * Math.sin(age * 0.09 + i), 0, 0.03 * Math.sin(age * 0.07 + i));
		}
	}

	/** 奈落番: 左右の重しが滑車を挟んで上下する。道具を使うと顔の布が跳ね、肩の落とし戸が開く。 */
	private static void stage(In in, double blow, Sink to) {
		double age = in.age, s = in.skill;
		double pull = 0.9 * Math.sin(age * 0.04) + 0.6 * s;
		turn(to, "pulley", 0, 0, pull / 2.5);
		double swing = Math.max(-0.9, Math.min(0.9, in.hang)) + 0.16 * in.walk * Math.sin(in.phase * 0.7);
		to.add("sack_r", 0, pull, 0, swing, 0, 0.05 * Math.sin(age * 0.07));
		to.add("sack_l", 0, -pull, 0, swing, 0, 0.05 * Math.sin(age * 0.07 + 1.5));
		turn(to, "hoodveil", Math.min(0, Math.max(-0.7, in.hang)) - 0.04 - 0.03 * Math.sin(age * 0.09) - 0.06 * in.walk * (1 + Math.sin(in.phase * 1.3)) - 0.15 * blow - 1.7 * s, 0, 0);
		double door = 0.02 * Math.sin(age * 0.1) + 0.05 * in.walk * Math.sin(in.phase * 1.4);
		turn(to, "trap_r", 0, 0, door - 0.85 * s);
		turn(to, "trap_l", 0, 0, door + 0.85 * s);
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
