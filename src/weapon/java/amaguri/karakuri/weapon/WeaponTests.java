package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** 担当: weapon のゲームテスト（純粋関数と引き金の状態のみ）。 */
public class WeaponTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	private static WeaponState holding(Weapon w) {
		WeaponState s = new WeaponState();
		s.hold(w, 0);
		return s;
	}

	@GameTest
	public void arcAndFalloff(GameTestHelper h) {
		check(h, WeaponMath.inArc(0, 0, 3, 120), "正面");
		check(h, WeaponMath.inArc(0, Math.sin(Math.toRadians(59)), Math.cos(Math.toRadians(59)), 120), "扇の内");
		check(h, !WeaponMath.inArc(0, Math.sin(Math.toRadians(61)), Math.cos(Math.toRadians(61)), 120), "扇の外");
		check(h, WeaponMath.inArc(0, 0, -3, WeaponMath.arc(Weapon.FURIKO)), "振り子は背後も");
		check(h, WeaponMath.falloff(0) == 1 && WeaponMath.falloff(1) > WeaponMath.falloff(3), "減衰");
		check(h, Math.abs(WeaponMath.falloff(3.5) - 0.4) < 1.0e-6 && WeaponMath.falloff(3.6) == 0, "爆発の端");
		check(h, WeaponMath.shielded(4, true, 0, 0, 2) == 2 && WeaponMath.shielded(4, true, 0, 0, -2) == 4
			&& WeaponMath.shielded(4, false, 0, 0, 2) == 4, "傘");
		Vec3 look = new Vec3(0, 0, 1);
		for (int i = 0; i < WeaponMath.PELLETS; i++) {
			check(h, WeaponMath.pellet(look, i).dot(look) > Math.cos(Math.toRadians(7.1)), "広がり");
		}
		h.succeed();
	}

	@GameTest
	public void charge(GameTestHelper h) {
		check(h, WeaponMath.charge(10) == 0.5 && WeaponMath.charge(99) == 1 && WeaponMath.charge(-1) == 0, "ための割合");
		WeaponState s = holding(Weapon.ENRAI);
		check(h, !s.pull(10, 30), "引いた時は撃たない");
		check(h, s.chargePercent(20) == 50, "ため表示");
		check(h, s.letGo(20, 30) == 10 && s.ammo() == 3, "半分のため");
		s.pull(21, 30);
		check(h, s.letGo(22, 30) == 0 && s.ammo() == 3, "間隔中は撃てない");
		s.pull(50, 30);
		check(h, s.letGo(200, 30) == 20, "ためは上限まで");
		check(h, s.letGo(201, 30) == 0, "引かずに離しても撃たない");
		h.succeed();
	}

	@GameTest
	public void reload(GameTestHelper h) {
		WeaponState s = holding(Weapon.HAYAUCHI);
		long t = 10;
		for (int i = 0; i < 12; i++, t += 6) {
			check(h, s.pull(t, 6), "撃てる");
			s.letGo(t, 6);
		}
		s.tick(t, 6);
		check(h, s.ammo() == 0 && s.reloadLeft(t) == 25, "空で自動装填");
		check(h, !s.pull(t + 1, 6), "装填中は撃てない");
		s.letGo(t + 1, 6);
		s.tick(t + 25, 6);
		check(h, s.ammo() == 12 && s.reloadLeft(t + 25) == 0, "装填完了");
		check(h, !s.reload(t + 26), "満タンは装填しない");
		s.pull(t + 26, 6);
		check(h, s.reload(t + 27), "手で装填");
		s.hold(Weapon.KURONEKO, t + 28);
		s.hold(Weapon.HAYAUCHI, t + 29);
		check(h, s.reloadLeft(t + 29) == 0 && s.ammo() == 11, "持ち替えで中断");
		h.succeed();
	}

	@GameTest
	public void rateLimit(GameTestHelper h) {
		WeaponState s = holding(Weapon.TAIRIN);
		check(h, !s.pull(1, 20), "持ち替え直後は撃てない");
		s.letGo(1, 20);
		check(h, s.pull(10, 20), "撃てる");
		check(h, !s.pull(10, 20), "二度引き");
		s.letGo(10, 20);
		check(h, !s.pull(11, 20), "連打");
		s.letGo(11, 20);
		s.hold(null, 12);
		s.hold(Weapon.TAIRIN, 13);
		check(h, !s.pull(20, 20), "持ち替えでは間隔を破れない");
		s.letGo(20, 20);
		s.refill();
		check(h, !s.pull(29, 20), "装備し直しでも破れない");
		s.letGo(29, 20);
		check(h, s.pull(30, 20), "間隔の後は撃てる");

		WeaponState auto = holding(Weapon.SAMIDARE);
		int shots = auto.pull(10, 3) ? 1 : 0;
		for (long t = 11; t < 40; t++) if (auto.tick(t, 3)) shots++;
		check(h, shots == 10, "押しっぱなしの連射");
		auto.letGo(40, 3);
		check(h, !auto.tick(50, 3), "離せば止まる");
		h.succeed();
	}

	@GameTest
	public void combo(GameTestHelper h) {
		WeaponState s = holding(Weapon.KURONEKO);
		check(h, !s.combo(10, 7) && !s.combo(17, 7) && s.combo(24, 7), "3発目");
		check(h, !s.combo(31, 7) && !s.combo(100, 7) && !s.combo(107, 7) && s.combo(114, 7), "間が空くと最初から");
		check(h, WeaponMath.meleeInterval(22, 2) == 11 && WeaponMath.meleeInterval(7, 1) == 7, "近接の速さ");
		h.succeed();
	}
}
