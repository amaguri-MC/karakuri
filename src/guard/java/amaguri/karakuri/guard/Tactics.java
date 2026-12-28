package amaguri.karakuri.guard;

import amaguri.karakuri.GuardKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** 種類ごとの戦い方の計算（純粋関数）。角度は Minecraft と同じ（0 が +Z、度）。 */
public final class Tactics {
	/** 怪盗1人を同時に襲う近接の数。 */
	public static final int MELEE_SLOTS = 4;
	/** 怪盗1人を同時に狙う弓の数。 */
	public static final int RANGED_SLOTS = 3;
	public static final float SHIELD_HEALTH = 60;
	/** 盾が受ける向き（正面から左右それぞれ）。 */
	public static final double SHIELD_HALF = 75;
	/** 盾の向きが1tickに変わる角度。横へ回り込めば追いつかない。 */
	public static final float SHIELD_TURN = 4.5f;
	/** 大技の終わりの何tickは向きを変えないか（ここで避ける）。 */
	public static final int LOCK_TICKS = 5;
	public static final double BOLT_SPEED = 0.95;
	public static final float BOLT_DAMAGE = 4;
	public static final double RAM_SPEED = 0.78;
	public static final float RAM_DAMAGE = 6;
	public static final double DRUM_RADIUS = 10;
	public static final double DRUM_POWER = 1.25;
	public static final double STUN_DAMAGE = 1.5;

	private Tactics() {}

	/** 襲う順番の候補。busy は動作の途中、held は前から番を持っている。 */
	public record Seat(int id, double dist, boolean held, boolean busy) {}

	/** 番を渡す相手。動作の途中を先に、前からの持ち主を少し優先して近い順。 */
	public static Set<Integer> seats(List<Seat> all, int max) {
		List<Seat> list = new ArrayList<>(all);
		list.sort(Comparator.<Seat>comparingDouble(s -> s.dist - (s.held ? 3 : 0) - (s.busy ? 1000 : 0)).thenComparingInt(Seat::id));
		Set<Integer> out = new HashSet<>();
		for (int i = 0; i < list.size() && i < max; i++) out.add(list.get(i).id);
		return out;
	}

	/** 囲む位置。相手を中心に等間隔、ゆっくり回る。 */
	public static Vec3 ring(Vec3 center, int slot, int slots, double radius, double turn) {
		double a = turn + Math.PI * 2 * slot / Math.max(1, slots);
		return center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
	}

	public static float yawTo(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** -180〜180 に直した差。 */
	public static float wrap(float deg) {
		float d = deg % 360;
		return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
	}

	/** from から to へ、最大 max 度だけ回す。 */
	public static float turn(float from, float to, float max) {
		return wrap(from + Math.max(-max, Math.min(max, wrap(to - from))));
	}

	/** 盾が受けるか。dx,dz は人形から攻撃の来た方。 */
	public static boolean shieldFaces(double yaw, double dx, double dz) {
		return GuardLogic.angleFromForward(yaw, dx, dz) <= SHIELD_HALF + 1.0e-6;
	}

	/** 盾を崩す重い一撃か。base は持っている近接武器のふつうの威力（射撃なら 0 以下）。 */
	public static boolean heavyHit(float amount, double base) {
		return base > 0 ? amount >= base * 1.9 : amount >= 36;
	}

	/** ワイヤーなどで空中を速く飛び込んで来たか。to は怪盗から人形へ。 */
	public static boolean slams(Vec3 motion, boolean onGround, Vec3 to) {
		double speed = motion.length();
		return !onGround && speed >= 0.75 && to.length() <= 2.6 && (to.lengthSqr() < 0.25 || motion.dot(to) / (speed * to.length()) > 0.4);
	}

	/** 矢の初速。まっすぐ飛ぶ。 */
	public static Vec3 bolt(Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		return d.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, BOLT_SPEED) : d.normalize().scale(BOLT_SPEED);
	}

	/** 点 p が線分 a→b から radius 以内か。 */
	public static boolean sweeps(Vec3 a, Vec3 b, Vec3 p, double radius) {
		Vec3 d = b.subtract(a);
		double t = d.lengthSqr() < 1.0e-9 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(d) / d.lengthSqr()));
		return a.add(d.scale(t)).distanceToSqr(p) <= radius * radius;
	}

	/** 突進の長さ。相手を4ブロック追い越す。 */
	public static double ramLength(double dist) {
		return Math.max(7, Math.min(14, dist + 4));
	}

	/** 突進が何かに止められたか。wanted は進むはずの距離。 */
	public static boolean ramBlocked(double moved, double wanted) {
		return moved < wanted * 0.45;
	}

	/** 天井からの飛び降りは一直線、床からは跳躍（約12tick で届く水平の速さを保つ）。 */
	public static Vec3 pounce(Vec3 from, Vec3 to, boolean ceiling) {
		Vec3 d = to.subtract(from);
		if (ceiling) return d.lengthSqr() < 1.0e-6 ? new Vec3(0, -0.9, 0) : d.normalize().scale(0.9);
		double flat = d.horizontalDistance();
		double speed = Math.min(0.9, flat / 12);
		return flat < 1.0e-4 ? new Vec3(0, 0.45, 0) : new Vec3(d.x / flat * speed, 0.45, d.z / flat * speed);
	}

	/** 近接の予告の長さ。 */
	public static int strikeTicks(GuardKind kind) {
		return switch (kind) {
			case SWEEPER -> 8;
			case SHIELD -> 14;
			default -> 10;
		};
	}

	/** 動作の長さ。 */
	public static int ticks(GuardKind kind, Act act) {
		return act == Act.STRIKE ? strikeTicks(kind) : act == Act.STUN && kind != GuardKind.RAMMER ? 30 : act.ticks;
	}

	/** 近接ダメージ。 */
	public static double damage(GuardKind kind) {
		return switch (kind) {
			case SWEEPER -> 2;
			case SHIELD -> 5;
			case CRAWLER, SENTRY -> 4;
			case RAMMER -> RAM_DAMAGE;
			case ARCHER -> BOLT_DAMAGE;
			case DRUMMER -> 0;
		};
	}

	/** 速さの属性（実速度は2乗に比例）。 */
	public static double speed(GuardKind kind) {
		return switch (kind) {
			case SENTRY -> 0.32;
			case SWEEPER -> 0.38;
			case SHIELD -> 0.28;
			case ARCHER -> 0.32;
			case RAMMER -> 0.29;
			case CRAWLER -> 0.35;
			case DRUMMER -> 0.29;
		};
	}

	/** 大きさ {幅, 高さ, 目の高さ}。 */
	public static float[] size(GuardKind kind) {
		return switch (kind) {
			case SENTRY -> new float[] {0.6f, 1.55f, 1.3f};
			case SWEEPER -> new float[] {0.55f, 1.1f, 0.85f};
			case SHIELD -> new float[] {0.85f, 1.5f, 1.1f};
			case ARCHER -> new float[] {0.6f, 1.9f, 1.55f};
			case RAMMER -> new float[] {0.9f, 1.4f, 1.2f};
			case CRAWLER -> new float[] {0.9f, 0.75f, 0.5f};
			case DRUMMER -> new float[] {0.9f, 1.85f, 1.55f};
		};
	}

	/** 襲う番が要る種類か。 */
	public static boolean melee(GuardKind kind) {
		return kind != GuardKind.ARCHER && kind != GuardKind.DRUMMER;
	}

	/** 2乗に比例する属性に掛けて、実速度を factor 倍にする倍率。 */
	public static double speedFactor(double factor) {
		return Math.sqrt(factor);
	}
}
