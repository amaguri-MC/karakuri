package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 0.7.0 で足した撃つ武器8種の計算。 */
public class GunTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void lantern(GameTestHelper h) {
		check(h, Math.abs(Weapon.SOMATO.damage * GunRules.lantern(0) - 1.2) < 1.0e-4, "はじめ");
		check(h, Math.abs(Weapon.SOMATO.damage * GunRules.lantern(GunRules.HEAT_PULSES) - 3.9) < 1.0e-4, "強まりきり");
		check(h, GunRules.HEAT_PULSES * Weapon.SOMATO.interval == 60, "3秒");
		check(h, GunRules.lantern(999) == GunRules.lantern(30) && GunRules.lantern(-5) == GunRules.lantern(0), "上限と下限");
		h.succeed();
	}

	/** 炎は近くの人形にも親方の大きな体にも当たり、横と背後には当たらない。 */
	@GameTest
	public void flame(GameTestHelper h) {
		Vec3 from = new Vec3(0, 1.3, 0), look = new Vec3(0, 0, 1);
		check(h, GunRules.inFlame(from, look, 7, AABB.ofSize(new Vec3(0, 0.8, 5), 0.6, 1.55, 0.6)), "正面");
		check(h, GunRules.inFlame(from, look, 7, AABB.ofSize(new Vec3(1.3, 0.8, 5), 0.6, 1.55, 0.6)), "広がりの内");
		check(h, !GunRules.inFlame(from, look, 7, AABB.ofSize(new Vec3(3, 0.8, 5), 0.6, 1.55, 0.6)), "横");
		check(h, !GunRules.inFlame(from, look, 7, AABB.ofSize(new Vec3(0, 0.8, 9), 0.6, 1.55, 0.6)), "届かない");
		check(h, !GunRules.inFlame(from, look, 7, AABB.ofSize(new Vec3(0, 0.8, -3), 0.6, 1.55, 0.6)), "背後");
		check(h, GunRules.inFlame(from, look, 7, AABB.ofSize(new Vec3(1.5, 3.2, 7), 3.4, 6.4, 3.4)), "親方");
		h.succeed();
	}

	/** 真横へ放っても、追いかける玉は相手に届く。 */
	@GameTest
	public void steer(GameTestHelper h) {
		Vec3 pos = Vec3.ZERO, vel = new Vec3(GunRules.CRANE_SPEED, 0, 0), to = new Vec3(0, 1, 10);
		double near = 99;
		for (int i = 0; i < 38; i++) {
			Vec3 want = to.subtract(pos);
			vel = GunRules.steer(vel, want, GunRules.CRANE_TURN + i * 1.5 + (want.lengthSqr() < 9 ? 25 : 0));
			check(h, Math.abs(vel.length() - GunRules.CRANE_SPEED) < 1.0e-6, "速さは変わらない");
			pos = pos.add(vel);
			near = Math.min(near, pos.distanceTo(to));
		}
		check(h, near < 1, "届く " + near);
		Vec3 back = GunRules.steer(new Vec3(0, 0, 1), new Vec3(0, 0, -1), 10);
		check(h, back.z < 1 && Math.abs(back.length() - 1) < 1.0e-6, "真後ろでも曲がる");
		Vec3 r = GunRules.reflect(new Vec3(1, 0, 0.5), new Vec3(-1, 0, 0));
		check(h, r.x == -1 && r.z == 0.5, "跳ね返り");
		h.succeed();
	}

	@GameTest
	public void kendama(GameTestHelper h) {
		check(h, GunRules.beat(96, 100) == GunRules.Beat.EARLY && GunRules.beat(97, 100) == GunRules.Beat.GOOD
			&& GunRules.beat(105, 100) == GunRules.Beat.GOOD && GunRules.beat(106, 100) == GunRules.Beat.LATE, "拍子");
		check(h, GunRules.ballBack(0) == GunRules.BALL_BACK_MIN && GunRules.ballBack(14) == 16, "戻る長さ");
		check(h, GunRules.ballPower(0) == 1 && GunRules.ballPower(1) == 1.25 && GunRules.ballPower(3) == 1.5, "強まり");
		WeaponState s = new WeaponState();
		s.hold(Weapon.ICHIBAN, 0);
		check(h, s.pull(10, 1) && s.letGo(11, 1) == 0 && s.pull(12, 1), "玉の拍子は間隔でじゃましない");
		check(h, !s.reload(20) && s.reloadLeft(20) == 0, "装填は無い");
		h.succeed();
	}

	@GameTest
	public void autoFire(GameTestHelper h) {
		for (Weapon w : new Weapon[] {Weapon.RYUTO, Weapon.SOMATO, Weapon.HINOKO, Weapon.FUKUWA}) {
			WeaponState s = new WeaponState();
			s.hold(w, 0);
			int shots = s.pull(10, w.interval) ? 1 : 0;
			for (long t = 11; t < 10 + w.interval * 10; t++) if (s.tick(t, w.interval)) shots++;
			check(h, shots == 10 && s.ammo() == w.mag - 10, "押し続けて出る " + w + " " + shots);
		}
		check(h, !GunRules.auto(Weapon.KENKA) && !GunRules.auto(Weapon.KUMODE) && !GunRules.auto(Weapon.ORIZURU), "1発ずつ");
		check(h, GunRules.webShare(true) < GunRules.webShare(false), "親方は分け合いが弱い");
		// 盾を崩す重さ（36）は豆9粒から
		check(h, Weapon.FUKUWA.damage * 9 >= 36 && Weapon.FUKUWA.damage * 8 < 36, "9粒で盾");
		h.succeed();
	}
}
