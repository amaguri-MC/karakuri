package amaguri.karakuri.view;

/** ふだんの立ち・歩き・走り・しゃがみ・空中・はしごと、武器の持ち方・構え方（MC非依存）。 */
final class Stance {
	/** 1コマ分の材料。割合は 0〜1、角度は度。 */
	static final class In {
		double phase, speed, fwd = 1, side, sprint, crouch, air, vy, climb, climbPhase, age;
		/** 体から見た顔の向き。右と下が+。 */
		double yaw, pitch;
		/** 構え。 */
		double aim;
		/** ためている割合。 */
		double charge;
		/** 肘と膝が曲がる人形か。本人の姿（バニラの手足）なら false。 */
		boolean puppet;
		/** Weapon の番号。無ければ -1。 */
		int weapon = -1;
	}

	static final int SAMIDARE = 0, ENRAI = 1, TAIRIN = 2, TOORIAME = 3, HAYAUCHI = 4, MAWARI = 5, NEMURI = 6, YOBISUZU = 7,
		KURONEKO = 8, TACHIKIRI = 9, FURIKO = 10, KAZEKIRI = 11,
		RYUTO = 12, KENKA = 13, KUMODE = 14, SOMATO = 15, ORIZURU = 16, ICHIBAN = 17, HINOKO = 18, FUKUWA = 19,
		UCHIDE = 20, JUSSHAKU = 21, HITOFUDE = 22, MAKUHIKI = 23;

	/**
	 * 銃の持ち方。ready=下げて持つ手（胴から）と銃口の {右,下}、aim=構えた手（照準の向きから見た位置）、turn=構えた時の胴のひねり、
	 * left=左手が握る所までの長さ（0 なら片手）。
	 */
	private record Gun(double[] ready, double[] readyDir, double[] aim, double turn, double left) {}

	private static final Gun[] GUNS = {
		new Gun(new double[] {-3.4, 9.5, -6}, new double[] {-38, 26}, new double[] {-1.8, 3.4, -7}, 34, 4.2),
		new Gun(new double[] {-4, 9.5, -5.5}, new double[] {-44, 34}, new double[] {-1.4, 2.2, -6.6}, 38, 5),
		new Gun(new double[] {-4.6, 10, -4.5}, new double[] {-28, 16}, new double[] {-3.6, 7.5, -5.5}, 26, 4.5),
		new Gun(new double[] {-4.4, 10, -5}, new double[] {-34, 40}, new double[] {-2.4, 4.6, -7}, 30, 4.5),
		new Gun(new double[] {-5.4, 11, -4}, new double[] {-6, 48}, new double[] {-0.6, 1.4, -9}, 6, 1.2),
		null,
		new Gun(new double[] {-3.6, 9.5, -6}, new double[] {-46, -18}, new double[] {-0.8, -0.6, -6.5}, 16, 3.5),
		null, null, null, null, null,
		// 龍吐水: 水箱を腰だめに抱え、左手は筒先
		new Gun(new double[] {-5, 11, -4}, new double[] {-22, 20}, new double[] {-4.6, 8.6, -5}, 24, 7.5),
		// 喧嘩独楽: 独楽の縁を目で追えるよう、あごの下で水平に
		new Gun(new double[] {-4.2, 9.5, -5.5}, new double[] {-40, 12}, new double[] {-2.2, 5, -6.8}, 34, 6.6),
		// 蜘蛛手: 糸玉を脇に抱えて張り出しを突き出す
		new Gun(new double[] {-4.8, 9, -5}, new double[] {-30, 44}, new double[] {-3, 4.4, -7.6}, 22, 5.8),
		// 走馬灯: 灯を高く掲げ、のぞき筒を左手で支える
		new Gun(new double[] {-3.6, 8.5, -6.5}, new double[] {-30, 6}, new double[] {-1.6, 1.8, -8}, 18, 7),
		null, null,
		// 火の粉: ふいごの柄を両手で開いて閉じる
		new Gun(new double[] {-4, 9.5, -5}, new double[] {-34, 30}, new double[] {-2.6, 5, -7}, 16, 1.6),
		// 福は内: 片手で突き出し、左手は後ろの引き輪
		new Gun(new double[] {-4.8, 10.5, -4.5}, new double[] {-12, 40}, new double[] {-1.4, 2.6, -8.6}, 14, -4)};

	private Stance() {}

	static boolean gun(int weapon) {
		return weapon >= 0 && weapon < GUNS.length && GUNS[weapon] != null;
	}

	static boolean thrown(int weapon) {
		return weapon == MAWARI || weapon == YOBISUZU || weapon == ORIZURU || weapon == ICHIBAN;
	}

	static boolean melee(int weapon) {
		return weapon >= KURONEKO && weapon <= KAZEKIRI || weapon >= UCHIDE;
	}

	/** 右手の動きに左手がいつも付いて行く武器。 */
	static boolean twoHands(int weapon) {
		return weapon == TACHIKIRI || weapon == HITOFUDE;
	}

	/** 左右の手に一つずつ持つ武器。 */
	static boolean dual(int weapon) {
		return weapon == UCHIDE || weapon == MAKUHIKI;
	}

	/** 右手と右の手首を、左右を裏返して左へ写す。 */
	private static void mirror(Rig r) {
		int[][] pairs = {{Rig.RARM, Rig.LARM}, {Rig.WRIST, Rig.LWRIST}, {Rig.RELBOW, Rig.LELBOW}};
		for (int[] p : pairs) {
			double[] q = r.q[p[0]];
			r.q[p[1]] = new double[] {q[0], -q[1], -q[2], q[3]};
		}
	}

	/** 左手を添える所。0 なら片手の武器。 */
	static double leftGrip(int weapon) {
		return gun(weapon) ? GUNS[weapon].left : weapon == TACHIKIRI ? -3 : weapon == HITOFUDE ? -7 : 0;
	}

	/** 顔と銃口を向けたい向き（全身を回す前の座標）。 */
	static double[] look(Rig r, In in) {
		return Q.mul(Q.inv(r.q[Rig.ROOT]), Q.mul(Q.y(in.yaw), Q.x(in.pitch)));
	}

	/**
	 * 腕と武器。体の動きの上に、下げた持ち方・構え・ためを重ねる。
	 * keepR と keepL は、体の動きが腕を使っていて残す割合。moving は移動技の割合（胴の傾きを残す）。
	 */
	static void arms(Rig r, In in, double keepR, double keepL, double moving) {
		if (in.weapon < 0) return;
		Rig armed = r.copy();
		ready(armed, in);
		if (in.aim > 0) {
			Rig aimed = r.copy();
			aimed(aimed, in, moving);
			armed.mixAll(aimed, Q.smooth(in.aim));
		}
		if (in.charge > 0 && melee(in.weapon)) {
			Rig wind = r.copy();
			windUp(wind, in);
			armed.mixAll(wind, Q.smooth(in.charge));
		}
		double hands = 1 - in.climb;
		r.mix(armed, Rig.RARM, hands * (1 - keepR));
		r.mix(armed, Rig.WRIST, hands * (1 - keepR));
		r.mix(armed, Rig.LARM, hands * (1 - keepL));
		r.mix(armed, Rig.RELBOW, hands * (1 - keepR));
		r.mix(armed, Rig.LELBOW, hands * (1 - keepL));
		r.mix(armed, Rig.LWRIST, hands * (1 - keepL));
		for (int j : new int[] {Rig.ROOT, Rig.TORSO, Rig.RLEG, Rig.LLEG, Rig.RKNEE, Rig.LKNEE}) r.mix(armed, j, hands * (1 - Math.max(keepR, moving * (1 - in.aim))));
	}

	static Rig body(In in) {
		Rig r = new Rig();
		double speed = Math.min(1, in.speed) * (1 - in.air) * (1 - in.climb);
		double swing = Math.cos(in.phase * 0.6662);
		double amp = speed * (36 + 24 * in.sprint);
		double crouch = in.crouch * (1 - in.air);
		double breath = Math.sin(in.age * 0.08);

		// 足。横歩きの分は左右に開く
		double spread = 34 * crouch * (1 - 0.8 * speed);
		double right = swing * amp * in.fwd - spread;
		double left = -swing * amp * in.fwd + spread;
		double open = swing * amp * 0.6 * in.side;
		double stand = 2.5 * (1 - speed);
		r.set(Rig.RLEG, right, 0, stand + open);
		r.set(Rig.LLEG, left, 0, -stand - open);
		if (in.puppet) {
			// 前へ運ぶ足ほど膝を曲げ、床に着いた足は伸ばす
			double lift = Math.sin(in.phase * 0.6662) * Math.signum(in.fwd == 0 ? 1 : in.fwd);
			double base = 7 * (1 - speed) + 66 * crouch;
			double swingKnee = speed * (38 + 52 * in.sprint);
			r.set(Rig.RKNEE, base + 10 * speed + swingKnee * Math.max(0, lift), 0, 0);
			r.set(Rig.LKNEE, base + 10 * speed + swingKnee * Math.max(0, -lift), 0, 0);
			// 手ぶらの腕は、立っている間は楽に下げ、走ると肘を畳む
			double fold = -22 + speed * (20 + 58 * in.sprint);
			r.set(Rig.RELBOW, fold, 0, 0);
			r.set(Rig.LELBOW, fold, 0, 0);
		}
		// 足を開いた分だけ腰を落として、足先を床に合わせる
		double reach = Math.max(foot(r, Rig.RLEG), foot(r, Rig.LLEG));
		double hop = in.sprint * speed * 1.3 * Math.abs(Math.sin(in.phase * 0.6662));
		r.p[Rig.ROOT][1] = 12 - reach - hop;

		double lean = 1 + 0.6 * breath + speed * (4 * Math.max(0, in.fwd) + 17 * in.sprint) + 26 * crouch;
		r.set(Rig.TORSO, lean, -swing * 8 * speed + in.yaw * 0.3, -in.side * 5 * speed);
		// 走ると肘を引いて大きく振る
		double arm = -swing * amp * 0.85;
		r.set(Rig.RARM, arm - lean * 0.5 - 12 * in.sprint * speed, 0, 5 + breath + 5 * in.sprint * speed);
		r.set(Rig.LARM, -arm - lean * 0.5 - 12 * in.sprint * speed, 0, -5 - breath - 5 * in.sprint * speed);

		if (in.air > 0) {
			Rig a = new Rig();
			double fall = Math.max(0, Math.min(1, (-in.vy - 0.25) * 2));
			double sway = Math.sin(in.age * 0.7) * 6 * fall;
			a.set(Rig.TORSO, 9 - 6 * fall, in.yaw * 0.3, 0);
			a.set(Rig.RLEG, -46 + 22 * fall, 0, 5);
			a.p[Rig.RLEG] = new double[] {0, -2 * (1 - fall), -1};
			a.set(Rig.LLEG, 20 - 6 * fall, 0, -5);
			a.set(Rig.RARM, -18, 0, 30 + 62 * fall + sway);
			a.set(Rig.LARM, -18, 0, -30 - 62 * fall + sway);
			if (in.puppet) {
				a.set(Rig.RKNEE, 84 - 44 * fall, 0, 0);
				a.set(Rig.LKNEE, 46 - 14 * fall, 0, 0);
				a.set(Rig.RELBOW, -14, 0, 0);
				a.set(Rig.LELBOW, -14, 0, 0);
			}
			r.mixAll(a, in.air);
		}
		if (in.climb > 0) {
			Rig c = new Rig();
			double s = Math.sin(in.climbPhase * 3.2) * 26;
			c.set(Rig.RARM, -140 + s, 0, -4);
			c.set(Rig.LARM, -140 - s, 0, 4);
			c.set(Rig.RLEG, -34 - s, 0, 3);
			c.p[Rig.RLEG][1] = -1.5;
			c.set(Rig.LLEG, -34 + s, 0, -3);
			c.p[Rig.LLEG][1] = -1.5;
			c.set(Rig.TORSO, 4, 0, s * 0.12);
			c.set(Rig.WRIST, 80, 0, 0);
			if (in.puppet) {
				c.set(Rig.RELBOW, 26 + s, 0, 0);
				c.set(Rig.LELBOW, 26 - s, 0, 0);
				c.set(Rig.RKNEE, 62 + s, 0, 0);
				c.set(Rig.LKNEE, 62 - s, 0, 0);
			}
			r.mixAll(c, in.climb);
		}
		return r;
	}

	/** 足先の深さ（股から）。 */
	private static double foot(Rig r, int leg) {
		return Q.rot(r.q[leg], new double[] {0, r.legLength(leg == Rig.RLEG), 0})[1];
	}

	/** 手ぶらの腕振りの上に、武器を下げて持つ。 */
	private static void ready(Rig r, In in) {
		double run = Math.min(1, in.speed) * (1 - in.air);
		double beat = Math.sin(in.phase * 0.6662 * 2) * run;
		r.q[Rig.RELBOW] = Q.ID;
		if (gun(in.weapon)) {
			Gun g = GUNS[in.weapon];
			double[] at = r.onTorso(g.ready[0], g.ready[1] - 0.8 * in.sprint * run + 0.4 * beat, g.ready[2]);
			r.reach(true, at);
			r.pointWeapon(Q.mul(r.q[Rig.TORSO], Q.mul(Q.y(g.readyDir[0]), Q.x(g.readyDir[1] - 22 * in.sprint * run + 3 * beat))));
			if (g.left > 2 || g.left < 0 || in.weapon == HINOKO) r.holdWithLeft(g.left, 1, in.puppet);
			return;
		}
		double swing = -Math.cos(in.phase * 0.6662) * run * (26 + 10 * in.sprint);
		switch (in.weapon) {
			case MAWARI, YOBISUZU -> {
				r.set(Rig.RARM, swing - 24, 0, 7);
				r.set(Rig.WRIST, 14, 0, 0);
			}
			case KURONEKO -> {
				r.set(Rig.RARM, swing - 16, 0, 9);
				r.set(Rig.WRIST, 44 - swing * 0.4, -8, 0);
			}
			case TACHIKIRI -> {
				// 肩にかつぐ
				r.reach(true, r.onTorso(-4.2, 5.5, -8));
				r.pointWeapon(Q.mul(r.q[Rig.TORSO], Q.mul(Q.y(14), Q.x(-138 + 4 * beat))));
			}
			case FURIKO -> {
				r.set(Rig.RARM, swing * 0.6 - 34, 0, 10);
				r.set(Rig.WRIST, 112 + 8 * Math.sin(in.age * 0.13), 0, 0);
			}
			case ORIZURU -> {
				// 折り鶴は指の先に留まらせて、胸の高さに
				r.set(Rig.RARM, swing * 0.4 - 58, -10, 4);
				r.set(Rig.WRIST, 40 + 4 * Math.sin(in.age * 0.16), 0, 0);
			}
			case ICHIBAN -> {
				// 剣先を上に向け、玉をのせたまま歩く
				r.set(Rig.RARM, swing * 0.3 - 46, -8, 6);
				r.set(Rig.WRIST, -40 - swing * 0.3 + 3 * Math.sin(in.age * 0.11), 0, 0);
			}
			case UCHIDE -> {
				// 右は肩に載せ、左は脇に下げる
				r.reach(true, r.onTorso(-5.6, 5.6, -6));
				r.pointWeapon(Q.mul(r.q[Rig.TORSO], Q.mul(Q.y(-10), Q.x(-128 + 4 * beat))));
				r.set(Rig.LARM, -swing * 0.7 - 6, 0, -14);
				r.set(Rig.LWRIST, 46 + swing * 0.3, 10, 0);
			}
			case JUSSHAKU -> {
				// 腰だめ。たたんだ尺を寝かせて、いつでも突ける
				r.set(Rig.RARM, swing * 0.5 - 20, 10, 12);
				r.set(Rig.WRIST, 6 - swing * 0.3, 14, 0);
			}
			case HITOFUDE -> {
				// 杖のように立てて持ち、穂先は肩の上
				r.set(Rig.RARM, swing * 0.4 - 40, 0, 16);
				r.set(Rig.WRIST, -52 - swing * 0.4, 0, -10 + 2 * beat);
			}
			case MAKUHIKI -> {
				// 胸の前で二本をそろえて立てる
				r.set(Rig.RARM, swing * 0.25 - 58, -20, 0);
				r.set(Rig.WRIST, -24 - swing * 0.2, 14, 0);
				mirror(r);
			}
			default -> {
				// 扇は胸の前に立てる
				r.set(Rig.RARM, swing * 0.4 - 52, -14, 4);
				r.set(Rig.WRIST, -6 + 3 * beat, 0, 0);
			}
		}
	}

	private static void aimed(Rig r, In in, double moving) {
		double[] aim = look(r, in);
		double[] flat = Q.rot(aim, new double[] {0, 0, -1});
		double yaw = Math.toDegrees(Math.atan2(-flat[0], -flat[2]));
		double[] lean0 = r.q[Rig.TORSO];
		if (gun(in.weapon)) {
			Gun g = GUNS[in.weapon];
			double[] up = Q.mul(Q.y(yaw + g.turn), Q.x(3 + 6 * in.crouch + in.pitch * 0.25));
			// 滑りながらの構えは、寝かせた胴のまま照準へひねる
			r.q[Rig.TORSO] = Q.mix(up, Q.mul(lean0, Q.y(yaw + g.turn)), moving);
			// 照準の向きを正面とした手の位置。首の付け根を中心に上下させる
			double[] neck = r.onTorso(0, 0, 0);
			double[] at = Q.rot(aim, g.aim);
			r.reach(true, new double[] {neck[0] + at[0], neck[1] + at[1], neck[2] + at[2]});
			r.pointWeapon(aim);
			r.holdWithLeft(g.left, 1, in.puppet);
		} else if (thrown(in.weapon)) {
			r.q[Rig.TORSO] = Q.mul(Q.y(yaw + 40), Q.x(-6));
			r.set(Rig.RARM, -208, 10, 18);
			r.set(Rig.WRIST, 20, 0, 0);
			double[] neck = r.onTorso(0, 0, 0);
			double[] at = Q.rot(aim, new double[] {1, 2, -14});
			r.reach(false, new double[] {neck[0] + at[0], neck[1] + at[1], neck[2] + at[2]});
		} else {
			// 近接は切っ先を相手へ向ける
			r.q[Rig.TORSO] = Q.mul(Q.y(yaw + 24), Q.x(8));
			double[] neck = r.onTorso(0, 0, 0);
			double[] at = Q.rot(aim, new double[] {-4, 6, -7});
			r.reach(true, new double[] {neck[0] + at[0], neck[1] + at[1], neck[2] + at[2]});
			r.pointWeapon(Q.mul(aim, Q.x(in.weapon == KAZEKIRI ? -60 : -24)));
			if (leftGrip(in.weapon) != 0) r.holdWithLeft(leftGrip(in.weapon), 1, in.puppet);
			if (dual(in.weapon)) mirror(r);
		}
	}

	/** 近接のため。体をひねって武器を後ろへ引く。 */
	private static void windUp(Rig r, In in) {
		double shake = Math.sin(in.age * 2.4) * 1.2 * in.charge;
		r.q[Rig.TORSO] = Q.mul(Q.y(in.yaw + 48), Q.x(10 + shake));
		r.set(Rig.RARM, -128 + shake, 52, 12);
		r.set(Rig.WRIST, -46, 0, 0);
		if (leftGrip(in.weapon) != 0) {
			r.holdWithLeft(leftGrip(in.weapon), 1, in.puppet);
		} else if (dual(in.weapon)) {
			// 両腕を頭の上へ開いて引き絞る
			r.q[Rig.TORSO] = Q.mul(Q.y(in.yaw), Q.x(-14 + shake));
			r.set(Rig.RARM, -158 + shake, in.weapon == MAKUHIKI ? 44 : 14, 8);
			r.set(Rig.WRIST, in.weapon == MAKUHIKI ? 10 : -50, 0, 0);
			mirror(r);
		} else if (in.weapon == JUSSHAKU) {
			// 突きの引き。左手を前へ添えて狙う
			r.set(Rig.RARM, 48 + shake, 20, 10);
			r.set(Rig.RELBOW, 40, 0, 0);
			r.set(Rig.WRIST, -58, -30, 0);
			r.set(Rig.LARM, -84, 40, 0);
		} else {
			r.set(Rig.LARM, -70, -30, 0);
		}
		double still = (1 - Math.min(1, in.speed)) * (1 - in.air);
		if (still > 0) {
			Rig low = r.copy();
			low.set(Rig.RLEG, 34, 0, 8);
			low.set(Rig.LLEG, -34, 0, -6);
			if (in.puppet) {
				low.set(Rig.RKNEE, 26, 0, 0);
				low.set(Rig.LKNEE, 58, 0, 0);
			}
			low.p[Rig.ROOT][1] = 12 - Math.max(foot(low, Rig.RLEG), foot(low, Rig.LLEG));
			for (int j : new int[] {Rig.ROOT, Rig.RLEG, Rig.LLEG, Rig.RKNEE, Rig.LKNEE}) r.mix(low, j, still);
		}
	}
}
