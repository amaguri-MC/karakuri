package amaguri.karakuri.view;

/** 骨組み。胴は腰、腕は肩、足は股を軸に回し、最後にモデルの6部品の位置と角度へ直す（MC非依存）。 */
final class Rig {
	static final int ROOT = 0, TORSO = 1, HEAD = 2, RARM = 3, LARM = 4, WRIST = 5, RLEG = 6, LLEG = 7, JOINTS = 8;
	static final String[] NAMES = {"ROOT", "TORSO", "HEAD", "RARM", "LARM", "WRIST", "RLEG", "LLEG"};
	/** 腰と股の高さ。全身もここを軸に回る。 */
	static final double HIP = 12;
	/** 腕の付け根から見た、手に持つ物の位置（バニラの持ち方と同じ点）。 */
	static final double[] GRIP_R = {-1, 10, -2};
	static final double[] GRIP_L = {1, 10, -2};

	/** 親から見た回転。HEAD〜WRIST は胴から、WRIST は右腕から。 */
	final double[][] q = new double[JOINTS][];
	/** ずれ（ピクセル）。 */
	final double[][] p = new double[JOINTS][3];

	Rig() {
		for (int i = 0; i < JOINTS; i++) q[i] = Q.ID;
	}

	Rig copy() {
		Rig r = new Rig();
		for (int i = 0; i < JOINTS; i++) {
			r.q[i] = q[i];
			r.p[i] = p[i].clone();
		}
		return r;
	}

	void set(int j, double rx, double ry, double rz) {
		q[j] = j <= TORSO ? Q.xyz(rx, ry, rz) : Q.zyx(rx, ry, rz);
	}

	void mix(Rig o, int j, double t) {
		if (t <= 0) return;
		q[j] = Q.mix(q[j], o.q[j], t);
		for (int k = 0; k < 3; k++) p[j][k] += (o.p[j][k] - p[j][k]) * Math.min(1, t);
	}

	void mixAll(Rig o, double t) {
		for (int j = 0; j < JOINTS; j++) mix(o, j, t);
	}

	/** 胴に付いた点を、全身を回す前の座標へ。v は首の付け根から。 */
	double[] onTorso(double x, double y, double z) {
		double[] v = Q.rot(q[TORSO], new double[] {x, y - HIP, z});
		return new double[] {v[0] + p[TORSO][0], v[1] + HIP + p[TORSO][1], v[2] + p[TORSO][2]};
	}

	double[] shoulder(boolean right) {
		int j = right ? RARM : LARM;
		return onTorso((right ? -5 : 5) + p[j][0], 2 + p[j][1], p[j][2]);
	}

	double[] armWorld(boolean right) {
		return Q.mul(q[TORSO], q[right ? RARM : LARM]);
	}

	/** 手の位置（全身を回す前）。 */
	double[] hand(boolean right) {
		double[] s = shoulder(right);
		double[] g = Q.rot(armWorld(right), right ? GRIP_R : GRIP_L);
		return new double[] {s[0] + g[0], s[1] + g[1], s[2] + g[2]};
	}

	/** 武器の先が向く方向（全身を回す前）。 */
	double[] weaponDir() {
		return Q.rot(Q.mul(armWorld(true), q[WRIST]), new double[] {0, 0, -1});
	}

	/** 手が t（全身を回す前の座標）を向くように腕を伸ばす。 */
	void reach(boolean right, double[] t) {
		double[] s = shoulder(right);
		double[] grip = right ? GRIP_R : GRIP_L;
		// 胴から見た向きで解く。胴がどう回っていても腕のひねりが飛ばない
		double[] to = Q.rot(Q.inv(q[TORSO]), new double[] {t[0] - s[0], t[1] - s[1], t[2] - s[2]});
		double[] arm = Q.arm(to[0], to[1], to[2]);
		// 握る点は腕の真下から少しずれている。ずれた分だけ狙いを直す
		for (int i = 0; i < 3; i++) {
			double[] g = Q.rot(arm, new double[] {grip[0], 0, grip[2]});
			arm = Q.arm(to[0] - g[0], to[1] - g[1], to[2] - g[2]);
		}
		q[right ? RARM : LARM] = arm;
	}

	/** 武器の先を world の向きへ。 */
	void pointWeapon(double[] world) {
		q[WRIST] = Q.mul(Q.inv(armWorld(true)), world);
	}

	/** 右手で握った所から武器に沿って along 進んだ所を左手で持つ。 */
	void holdWithLeft(double along, double weight) {
		if (weight <= 0) return;
		double[] h = hand(true), d = weaponDir();
		Rig r = copy();
		r.reach(false, new double[] {h[0] + d[0] * along, h[1] + d[1] * along + 0.5, h[2] + d[2] * along});
		q[LARM] = Q.mix(q[LARM], r.q[LARM], weight);
		for (int k = 0; k < 3; k++) p[LARM][k] *= 1 - weight;
	}

	/** 頭・胴・右腕・左腕・右足・左足の {x,y,z,xRot,yRot,zRot}（角度はラジアン）。 */
	double[][] parts() {
		double[] t = q[TORSO];
		return new double[][] {
			part(onTorso(p[HEAD][0], p[HEAD][1], p[HEAD][2]), Q.mul(t, q[HEAD])),
			part(onTorso(0, 0, 0), t),
			part(shoulder(true), armWorld(true)),
			part(shoulder(false), armWorld(false)),
			part(new double[] {-1.9 + p[RLEG][0], HIP + p[RLEG][1], p[RLEG][2]}, q[RLEG]),
			part(new double[] {1.9 + p[LLEG][0], HIP + p[LLEG][1], p[LLEG][2]}, q[LLEG])};
	}

	private static final double[][] BOX = {{-4, -8, -4, 4, 0, 4}, {-4, 0, -2, 4, 12, 2}, {-3, -2, -2, 1, 10, 2}, {-1, -2, -2, 3, 10, 2},
		{-2, 0, -2, 2, 12, 2}, {-2, 0, -2, 2, 12, 2}};

	/** 体のいちばん低い点（モデル座標。床は24）。 */
	double lowest() {
		double[][] at = {onTorso(p[HEAD][0], p[HEAD][1], p[HEAD][2]), onTorso(0, 0, 0), shoulder(true), shoulder(false),
			{-1.9 + p[RLEG][0], HIP + p[RLEG][1], p[RLEG][2]}, {1.9 + p[LLEG][0], HIP + p[LLEG][1], p[LLEG][2]}};
		double[][] rot = {Q.mul(q[TORSO], q[HEAD]), q[TORSO], armWorld(true), armWorld(false), q[RLEG], q[LLEG]};
		double low = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < BOX.length; i++) {
			for (int c = 0; c < 8; c++) {
				double[] v = Q.rot(rot[i], new double[] {BOX[i][(c & 1) * 3], BOX[i][1 + (c >> 1 & 1) * 3], BOX[i][2 + (c >> 2) * 3]});
				low = Math.max(low, toModel(new double[] {v[0] + at[i][0], v[1] + at[i][1], v[2] + at[i][2]})[1]);
			}
		}
		return low;
	}

	private static double[] part(double[] at, double[] rot) {
		double[] e = Q.euler(rot);
		return new double[] {at[0], at[1], at[2], e[0], e[1], e[2]};
	}

	/** 部品の中の点を、全身の回転まで済ませたモデル座標へ（確認用の絵と、武器の先の位置に使う）。 */
	double[] toModel(double[] v) {
		double[] r = Q.rot(q[ROOT], new double[] {v[0], v[1] - HIP, v[2]});
		return new double[] {r[0] + p[ROOT][0], r[1] + HIP + p[ROOT][1], r[2] + p[ROOT][2]};
	}
}
