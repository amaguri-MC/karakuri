package amaguri.karakuri.outfitclient;

import amaguri.karakuri.view.Q;

/**
 * 人形の骨（MC非依存）。プレイヤーの6部位の姿勢を受け取り、体格の違う15本の骨へ直す。
 * 手は武器を握る点、足は床を踏む点をそのまま守り、肘と膝の位置はそこから逆算する。
 */
public final class PuppetRig {
	static final String[] BONES = {"head", "chest", "pelvis", "r_upper", "r_fore", "l_upper", "l_fore",
		"r_thigh", "r_shin", "r_foot", "l_thigh", "l_shin", "l_foot"};
	static final int HEAD = 0, CHEST = 1, PELVIS = 2, ARM_R = 3, ARM_L = 5, LEG_R = 7, LEG_L = 10;

	/** 体格（ピクセル）。shin は足首まで、fore は握りの中心まで。 */
	record Spec(double neck, double shoulderX, double shoulderY, double upper, double fore,
		double hipX, double hipY, double thigh, double shin, double ankle) {
		static Spec parse(String line) {
			String[] w = line.strip().split("\\s+");
			double[] v = new double[10];
			for (int i = 0; i < v.length; i++) v[i] = Double.parseDouble(w[i + 1]);
			return new Spec(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9]);
		}
	}

	private static final double HIP = 12;
	/** 腕の付け根から見た、握る点。 */
	private static final double[] GRIP = {-1, 10, -2};

	private PuppetRig() {}

	/**
	 * parts=頭・胴・右腕・左腕・右足・左足の {x,y,z,xRot,yRot,zRot}（ラジアン）、
	 * bend=右肘・左肘・右膝・左膝（度）、grip=右手・左手の腕の長さの割合、slim=細い腕の分のずれ。
	 * 返り値は BONES の順の {x,y,z,xRot,yRot,zRot}。
	 */
	static double[][] solve(Spec s, double[][] parts, double[] bend, double[] grip, double slim) {
		double[][] out = new double[BONES.length][];
		double[] torso = quat(parts[1]);
		double[] body = parts[1];
		out[HEAD] = part(add(parts[0], Q.rot(torso, new double[] {0, s.neck, 0})), quat(parts[0]));
		out[CHEST] = part(body, torso);
		double[] waist = add(body, Q.rot(torso, new double[] {0, HIP, 0}));
		// 腰は胴の傾きの4割だけついていく
		double[] pelvis = Q.mix(Q.ID, torso, 0.4);
		out[PELVIS] = part(waist, pelvis);

		for (int i = 0; i < 2; i++) {
			double side = i == 0 ? 1 : -1;
			double[] arm = quat(parts[2 + i]);
			double[] at = parts[2 + i];
			double[] g = Q.rot(arm, new double[] {GRIP[0] * side * grip[i], GRIP[1] * grip[i], GRIP[2] * grip[i]});
			double[] hand = {at[0] + g[0] + slim * side, at[1] + g[1], at[2] + g[2]};
			double[] root = add(body, Q.rot(torso, new double[] {-s.shoulderX * side, s.shoulderY, 0}));
			// 肘は後ろ、少し外へ
			limb(out, i == 0 ? ARM_R : ARM_L, root, hand, s.upper, s.fore, Q.rot(arm, new double[] {-0.45 * side, 0, 1}), -1);

			double[] leg = quat(parts[4 + i]);
			double[] hip = parts[4 + i];
			double[] axis = Q.rot(leg, new double[] {0, 1, 0});
			double len = HIP * Math.cos(Math.toRadians(Math.max(0, Math.min(150, bend[2 + i]))) / 2);
			// 足の裏は、脚の傾きの半分だけ床へ向き直る
			double pitch = Math.toDegrees(Math.atan2(axis[2], axis[1]));
			double[] foot = Q.mul(leg, Q.x(-Math.max(-50, Math.min(50, -pitch * 0.55))));
			double[] lift = Q.rot(foot, new double[] {0, s.ankle, 0});
			double[] ankle = {hip[0] + axis[0] * len - lift[0], hip[1] + axis[1] * len - lift[1], hip[2] + axis[2] * len - lift[2]};
			double[] top = add(waist, Q.rot(pelvis, new double[] {-s.hipX * side, s.hipY - HIP, 0}));
			int k = i == 0 ? LEG_R : LEG_L;
			double[] end = limb(out, k, top, ankle, s.thigh, s.shin, Q.rot(leg, new double[] {-0.2 * side, 0, -1}), 1);
			out[k + 2] = part(end, foot);
		}
		return out;
	}

	/** 2本の骨を root から end へ渡す。中の関節は pole の側へ出る。back=骨の裏表（-1 なら pole が背中側）。返り値は届いた先。 */
	private static double[] limb(double[][] out, int k, double[] root, double[] end, double a, double b, double[] pole, double back) {
		double[] d = {end[0] - root[0], end[1] - root[1], end[2] - root[2]};
		double n = Math.max(1.0e-4, Math.sqrt(dot(d, d)));
		for (int i = 0; i < 3; i++) d[i] /= n;
		double len = Math.max(Math.abs(a - b) + 1, Math.min(a + b - 0.01, n));
		double along = (len * len + a * a - b * b) / (2 * len);
		double out1 = Math.sqrt(Math.max(0, a * a - along * along));
		double t = dot(pole, d);
		double[] e = {pole[0] - d[0] * t, pole[1] - d[1] * t, pole[2] - d[2] * t};
		double m = Math.sqrt(dot(e, e));
		if (m < 1.0e-4) {
			e = new double[] {0, 0, back < 0 ? 1 : -1};
			m = 1;
		}
		double[] mid = new double[3], tip = new double[3], lower = new double[3], upper = new double[3], face = new double[3];
		for (int i = 0; i < 3; i++) {
			e[i] /= m;
			upper[i] = d[i] * along + e[i] * out1;
			mid[i] = root[i] + upper[i];
			tip[i] = root[i] + d[i] * len;
			lower[i] = tip[i] - mid[i];
			// 骨の +z はいつも体の後ろ側
			face[i] = e[i] * -back;
		}
		out[k] = part(root, Q.aim(upper, face));
		out[k + 1] = part(mid, Q.aim(lower, face));
		return tip;
	}

	static double dot(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	static double[] quat(double[] p) {
		return Q.zyx(Math.toDegrees(p[3]), Math.toDegrees(p[4]), Math.toDegrees(p[5]));
	}

	private static double[] add(double[] a, double[] b) {
		return new double[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]};
	}

	private static double[] part(double[] at, double[] q) {
		double[] e = Q.euler(q);
		return new double[] {at[0], at[1], at[2], e[0], e[1], e[2]};
	}

	/** 骨の中の点をモデル座標へ。 */
	static double[] point(double[] bone, double x, double y, double z) {
		return add(bone, Q.rot(quat(bone), new double[] {x, y, z}));
	}
}
