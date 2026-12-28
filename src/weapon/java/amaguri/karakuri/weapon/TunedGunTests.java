package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** 武器24種に、歯車の倍率が効くこと。 */
public class TunedGunTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	/** 押し続けて、弾切れまでに撃てた数。 */
	private static int shots(Weapon w, double rate, double mag, int ticks) {
		WeaponState s = new WeaponState();
		s.tune(mag, 1, rate);
		s.hold(w, 0);
		s.refill();
		double interval = GunRules.interval(w, rate);
		int n = s.pull(10, interval) ? 1 : 0;
		for (long t = 11; t < 10 + ticks; t++) if (s.tick(t, interval)) n++;
		return n;
	}

	/** 間隔2〜3の速い武器でも、10%の差が弾数に出る。 */
	@GameTest
	public void fireRate(GameTestHelper h) {
		for (Weapon w : new Weapon[] {Weapon.SAMIDARE, Weapon.RYUTO, Weapon.SOMATO, Weapon.HINOKO, Weapon.FUKUWA}) {
			int plain = shots(w, 1, 1, w.interval * 14), fast = shots(w, 1.1, 1, w.interval * 14), slow = shots(w, 0.75, 1, w.interval * 14);
			check(h, plain == 14 && fast >= 15 && fast <= 16 && slow <= 11, "撃つ速さ " + w + " " + slow + " " + plain + " " + fast);
		}
		check(h, GunRules.interval(Weapon.RYUTO, 2) >= 1, "1tick に1発まで");
		h.succeed();
	}

	@GameTest
	public void magazine(GameTestHelper h) {
		for (Weapon w : Weapon.values()) {
			if (w.mag == 0) {
				check(h, GunRules.mag(w, 3) == 0, "弾を使わない " + w);
				continue;
			}
			check(h, GunRules.mag(w, 1) == w.mag && GunRules.reload(w, 1) == w.reload, "元の値 " + w);
			check(h, GunRules.mag(w, 0.5) >= 1 && GunRules.mag(w, 1.45) > w.mag, "弾の数 " + w);
			check(h, GunRules.reload(w, 0.35) >= 5 && GunRules.reload(w, 0.82) < w.reload, "装填 " + w);
		}
		WeaponState s = new WeaponState();
		s.tune(1.5, 0.8, 1);
		s.hold(Weapon.HAYAUCHI, 0);
		s.refill();
		check(h, s.ammo() == 18, "増えた弾 " + s.ammo());
		check(h, s.pull(10, 6) && s.reload(11) && s.reloadLeft(11) == 20, "早い装填");
		s.tune(0.5, 1, 1);
		check(h, s.ammo() == 6, "外すとあふれた弾は消える " + s.ammo());
		h.succeed();
	}

	/** 遠雷は、撃つ速さの分だけ早くたまる。 */
	@GameTest
	public void charge(GameTestHelper h) {
		WeaponState s = new WeaponState();
		s.tune(1, 1, 2);
		s.hold(Weapon.ENRAI, 0);
		s.pull(10, 15);
		check(h, s.chargePercent(15) == 50 && s.letGo(20, 15) == WeaponMath.FULL_CHARGE, "ため");
		h.succeed();
	}

	@GameTest
	public void others(GameTestHelper h) {
		check(h, Math.abs(GunRules.critChance(1) - 0.15) < 1.0e-9 && GunRules.critChance(4) <= 0.7, "会心の割合");
		check(h, MeleeRules.damage(10, true, false, 3) == 30 && MeleeRules.damage(10, false, false, 3) == 10, "会心の威力");
		check(h, GunRules.status(40, 2.5, true) == 60 && GunRules.status(40, 2.5, false) == 100, "親方は長く弱らない");
		check(h, GunRules.ballBack(14, 2) < GunRules.ballBack(14) && GunRules.ballBack(0, 3) > GunRules.BALL_EARLY, "一番星の拍子は残る");
		check(h, GunRules.ballRange(1) == Weapon.ICHIBAN.range && GunRules.ballRange(3) > 20, "一番星の糸");
		int arg = ShotPayload.longer(StrikeRules.pack(3, 4, 16), 1.4);
		ShotPayload shot = new ShotPayload(0, 0, ShotPayload.COMBO, arg, Vec3.ZERO, Vec3.ZERO);
		check(h, StrikeRules.stage(arg) == 3 && StrikeRules.level(arg) == 4 && StrikeRules.period(arg) == 16 && shot.reach() == 1.4, "間合いの詰め込み");
		check(h, new ShotPayload(0, 0, ShotPayload.COMBO, 2, Vec3.ZERO, Vec3.ZERO).reach() == 1, "間合いの無い知らせ");
		List<Vec3> near = StrikeRules.ink(ShotPayload.COMBO, 3, Vec3.ZERO, new Vec3(0, 0, 1), 1), far = StrikeRules.ink(ShotPayload.COMBO, 3, Vec3.ZERO, new Vec3(0, 0, 1), 1.8);
		check(h, far.get(0).horizontalDistance() > near.get(0).horizontalDistance() * 1.7, "一筆の線が伸びる");
		for (int i = 1; i < far.size(); i++) check(h, far.get(i).distanceTo(far.get(i - 1)) < 0.9, "線がとぎれる");
		h.succeed();
	}
}
