package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 龍吐水・喧嘩独楽・蜘蛛手・走馬灯・折り鶴・一番星・火の粉・福は内の数と、純粋な計算。手帳の説明(Guide)と合わせる。 */
public final class GunRules {
	/** 続けて当てて濡れるまでの回数と、濡れている時間。 */
	static final int SOAK_PULSES = 5, WET_TICKS = 40;
	static final double WATER_PUSH = 0.24, WATER_MAX = 0.42;

	/** 走馬灯が強まりきるまでの回数（3秒）と、はじめ・終わりの倍率。 */
	static final int HEAT_PULSES = 30, HEAT_KEEP = 7;
	static final double HEAT_MIN = 0.4, HEAT_MAX = 1.3;

	static final int BURN_TICKS = 80, BURN_BOSS_TICKS = 40, BURN_EVERY = 10, BURN_STEPS = 2;
	static final float BURN_DAMAGE = 1;
	static final double BURN_SPREAD = 2;

	static final int TOP_LIFE = 100, TOP_TOUCHES = 4, TOP_SAME = 2, TOP_MAX = 4;
	static final double TOP_SPEED = 0.5, TOP_SEEK = 7;

	static final double CRANE_SPEED = 0.9, CRANE_LOOK = 35, CRANE_TURN = 9;

	static final double BALL_SPEED = 1.6, BALL_BACK_SPEED = 0.9;
	static final int BALL_BACK_MIN = 10, BALL_EARLY = 3, BALL_LATE = 5, BALL_FUMBLE = 8, BALL_LEVELS = 3;

	static final int WEB_TICKS = 160, WEB_MAX = 5;
	static final double WEB_NEAR = 6, WEB_FAR = 12, WEB_BREAK = 15, WEB_SHARE = 0.4, WEB_BOSS_SHARE = 0.2;

	static final int BEAN_TICKS = 300, BEAN_PER_GUARD = 12, BEAN_MAX = 24;
	static final float BEAN_STICK = 1;
	static final double BEAN_RADIUS = 2;

	private GunRules() {}

	/** 歯車込みの弾の数。1発は必ず残る。 */
	public static int mag(Weapon w, double mult) {
		return w.mag == 0 ? 0 : (int) Math.max(1, Math.round(w.mag * mult));
	}

	/** 歯車込みの装填の時間（tick）。 */
	public static int reload(Weapon w, double mult) {
		return w.reload == 0 ? 0 : (int) Math.max(5, Math.round(w.reload * mult));
	}

	/** 歯車込みの、次に撃てるまでの時間（tick。端数あり）。 */
	public static double interval(Weapon w, double rate) {
		return Math.max(1, w.interval / rate);
	}

	/** 武器がつける状態（濡れ・燃え・鈍り・糸・豆）の長さ。親方の分は延ばしても元の1.5倍まで。 */
	public static int status(int base, double mult, boolean boss) {
		return (int) Math.max(5, Math.round(base * (boss ? Math.min(1.5, mult) : mult)));
	}

	/** 一番星の糸の長さ。弾の数の歯車の半分が効く。 */
	public static double ballRange(double mag) {
		return Weapon.ICHIBAN.range * Math.min(1.6, 1 + (mag - 1) * 0.5);
	}

	/** 会心の出る割合。 */
	public static double critChance(double mult) {
		return Math.min(0.7, MeleeRules.CRIT_CHANCE * mult);
	}

	/** 引き金を引いている間、撃ち続ける武器。 */
	static boolean auto(Weapon w) {
		return w == Weapon.SAMIDARE || w == Weapon.FUKUWA || stream(w);
	}

	/** 1本の帯を出し続ける武器。 */
	public static boolean stream(Weapon w) {
		return w == Weapon.RYUTO || w == Weapon.SOMATO || w == Weapon.HINOKO;
	}

	/** 手で投げる武器。 */
	static boolean thrown(Weapon w) {
		return w == Weapon.MAWARI || w == Weapon.YOBISUZU || w == Weapon.ORIZURU || w == Weapon.ICHIBAN;
	}

	/** 走馬灯の倍率。pulses は同じ人形に当て続けた回数。 */
	static double lantern(int pulses) {
		return HEAT_MIN + (HEAT_MAX - HEAT_MIN) * heat(pulses);
	}

	static double heat(int pulses) {
		return Math.max(0, Math.min(HEAT_PULSES, pulses)) / (double) HEAT_PULSES;
	}

	/** 炎の届く筒の太さ。先へ行くほど広がる。 */
	static double flameWidth(double dist) {
		return 0.3 + 0.24 * Math.max(0, dist);
	}

	/** 炎の筒の中か。from から look（長さ1）へ range まで。 */
	static boolean inFlame(Vec3 from, Vec3 look, double range, AABB box) {
		if (box.contains(from)) return true;
		double dist = Math.sqrt(box.distanceToSqr(from));
		return dist <= range && box.inflate(flameWidth(dist)).clip(from, from.add(look.scale(range))).isPresent();
	}

	static Vec3 reflect(Vec3 v, Vec3 normal) {
		return v.subtract(normal.scale(2 * v.dot(normal)));
	}

	/** 速さを変えずに、向きだけ want へ最大 max 度まげる。 */
	static Vec3 steer(Vec3 vel, Vec3 want, double max) {
		double speed = vel.length();
		if (speed < 1.0e-6 || want.lengthSqr() < 1.0e-9) return vel;
		Vec3 a = vel.scale(1 / speed), b = want.normalize();
		double angle = Math.acos(Math.max(-1, Math.min(1, a.dot(b)))), step = Math.toRadians(max);
		if (angle <= step) return b.scale(speed);
		// b のうち a に直角な分へまげる。真後ろなら横へ
		Vec3 side = b.subtract(a.scale(a.dot(b)));
		if (side.lengthSqr() < 1.0e-8) side = Math.abs(a.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(-a.z, 0, a.x);
		return a.scale(Math.cos(step)).add(side.normalize().scale(Math.sin(step))).normalize().scale(speed);
	}

	/** 一番星を受ける拍子。arrive は手に着く時刻。 */
	enum Beat { EARLY, GOOD, LATE }

	static Beat beat(long now, long arrive) {
		return now < arrive - BALL_EARLY ? Beat.EARLY : now <= arrive + BALL_LATE ? Beat.GOOD : Beat.LATE;
	}

	/** 戻るまでの tick。近くても拍子を取れる長さを残す。 */
	static int ballBack(double dist) {
		return ballBack(dist, 1);
	}

	/** speed は歯車で玉が速くなる倍率。拍子を取れる長さは必ず残す。 */
	static int ballBack(double dist, double speed) {
		return (int) Math.max(Math.max(BALL_EARLY + 4, BALL_BACK_MIN / Math.max(1, speed)), Math.ceil(dist / (BALL_BACK_SPEED * speed)));
	}

	/** 受けた回数ごとの倍率。3回目からは貫く。 */
	static double ballPower(int level) {
		return 1 + 0.25 * Math.max(0, Math.min(2, level));
	}

	static double webShare(boolean boss) {
		return boss ? WEB_BOSS_SHARE : WEB_SHARE;
	}
}
