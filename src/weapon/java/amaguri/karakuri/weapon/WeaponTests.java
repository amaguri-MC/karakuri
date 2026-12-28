package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.Act;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Guards;
import java.util.List;
import java.util.UUID;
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
		check(h, s.reloadLeft(t + 29) == 23 && s.ammo() == 11, "近接を挟んでも装填は続く");
		s.tick(t + 52, 6);
		check(h, s.ammo() == 12 && s.reloadLeft(t + 52) == 0, "続きの装填完了");
		s.pull(t + 60, 6);
		s.letGo(t + 60, 6);
		check(h, s.reload(t + 61), "もう一度装填");
		s.hold(Weapon.SAMIDARE, t + 62);
		s.hold(Weapon.HAYAUCHI, t + 63);
		check(h, s.reloadLeft(t + 63) == 0 && s.ammo() == 11, "別の銃へ替えると中断");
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
		check(h, s.combo(10, 7) == 1 && s.combo(17, 7) == 2 && s.combo(24, 7) == 3, "3段");
		check(h, s.combo(31, 7) == 1 && s.combo(100, 7) == 1 && s.combo(107, 7) == 2 && s.combo(114, 7) == 3, "間が空くと最初から");
		check(h, WeaponMath.meleeInterval(22, 2) == 11 && WeaponMath.meleeInterval(7, 1) == 7, "近接の速さ");
		h.succeed();
	}

	@GameTest
	public void meleeMoves(GameTestHelper h) {
		check(h, MeleeRules.pick(false, false, false) == MeleeRules.Move.COMBO, "連撃");
		check(h, MeleeRules.pick(false, false, true) == MeleeRules.Move.AIR, "空中");
		check(h, MeleeRules.pick(false, true, true) == MeleeRules.Move.SLIDE, "滑り優先");
		check(h, MeleeRules.pick(true, true, true) == MeleeRules.Move.HEAVY, "ためが最優先");
		check(h, MeleeRules.falling(false, -0.3, false) && !MeleeRules.falling(false, 0.3, false)
			&& !MeleeRules.falling(true, -0.3, false) && !MeleeRules.falling(false, -0.3, true), "落下中だけ");
		check(h, !MeleeRules.heavy(11) && MeleeRules.heavy(12), "0.6秒");
		check(h, MeleeRules.power(MeleeRules.Move.COMBO, 3) > MeleeRules.power(MeleeRules.Move.COMBO, 2)
			&& MeleeRules.power(MeleeRules.Move.COMBO, 2) > MeleeRules.power(MeleeRules.Move.COMBO, 1), "段で強く");
		check(h, MeleeRules.arc(90, MeleeRules.Move.AIR) == 360 && MeleeRules.arc(360, MeleeRules.Move.HEAVY) == 360, "扇");
		check(h, MeleeRules.lunge(9, 3) == 2 && MeleeRules.lunge(1, 3) == 0 && Math.abs(MeleeRules.lunge(3, 3) - 1.2) < 1.0e-6, "吸い付き");
		check(h, MeleeRules.damage(10, true, true) == 30 && MeleeRules.damage(10, false, false) == 10, "会心と頭");
		check(h, MeleeRules.headshot(1.2, 0, 1.55) && !MeleeRules.headshot(0.8, 0, 1.55), "頭の高さ");
		Vec3 m = MeleeRules.muzzle(Vec3.ZERO, 1.62, 0);
		check(h, m.x < 0 && m.z > 0 && m.y > 1, "銃口は右前");
		h.succeed();
	}

	@GameTest
	public void takedown(GameTestHelper h) {
		for (Weapon w : Weapon.values()) {
			Takedown.Style s = Takedown.style(w);
			check(h, (s != null) == (w.slot == Weapon.Slot.MELEE), "近接だけ " + w);
			if (s == null) continue;
			check(h, s.act().ticks >= 14 && s.act().ticks <= 18, "0.7〜0.9秒 " + w);
			check(h, s.touch() > 0 && s.touch() < s.fell() && s.fell() < s.act().ticks, "触れてから止める " + w);
			check(h, s.gap() < w.range, "間合いの内 " + w);
			int p = Takedown.pack(w, true, 1234567);
			check(h, Takedown.weapon(p) == w.ordinal() && Takedown.stay(p) && Takedown.guard(p) == 1234567, "合図の値 " + w);
			check(h, !Takedown.stay(Takedown.pack(w, false, 1)), "寄る合図 " + w);
		}
		h.succeed();
	}

	/** 押さえられた人形は一人だけのもので、ほかから傷つかず、放っておいても戻る。 */
	@GameTest(maxTicks = 80)
	public void seized(GameTestHelper h) {
		GuardEntity g = Guards.spawn(h.getLevel(), h.absoluteVec(new Vec3(1.5, 2, 1.5)), false, List.of());
		g.setNoAi(true);
		float before = g.getHealth();
		check(h, g.seize(UUID.randomUUID(), Act.CUT, 90), "押さえる");
		check(h, !g.seize(UUID.randomUUID(), Act.LOFT, 0), "二人目は押さえられない");
		check(h, !g.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 5) && g.getHealth() == before, "ほかの攻撃は通らない");
		check(h, g.act() == Act.CUT, "動作");
		h.runAfterDelay(Act.CUT.ticks + 16, () -> {
			check(h, !g.seized() && g.act() == Act.NONE && g.isAlive(), "自分で放れる");
			check(h, g.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 5), "また傷つく");
			g.discard();
			h.succeed();
		});
	}

	@GameTest
	public void heavyHold(GameTestHelper h) {
		WeaponState s = holding(Weapon.TACHIKIRI);
		check(h, s.pull(10, 22), "押した時は普通の一振り");
		check(h, s.chargePercent(16) == 50, "ため表示");
		check(h, s.letGo(22, 22) == 0, "離す");
		check(h, !s.consumeHeavy(22, 31), "間隔中は待つ");
		check(h, s.consumeHeavy(32, 31) && !s.consumeHeavy(33, 31), "明けたら1回だけ");
		s.pull(70, 22);
		s.letGo(75, 22);
		check(h, !s.consumeHeavy(100, 31), "短い押しはためにならない");
		s.pull(100, 22);
		s.letGo(115, 22);
		s.cancel();
		check(h, !s.consumeHeavy(130, 31), "中止で消える");
		h.succeed();
	}
}
