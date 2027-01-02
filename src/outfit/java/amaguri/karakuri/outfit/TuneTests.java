package amaguri.karakuri.outfit;

import static amaguri.karakuri.outfit.SkillMath.*;

import amaguri.karakuri.Outfit;
import amaguri.karakuri.Tune;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** 道具40個に、時間・範囲・威力の歯車が本当に効くこと。限りを超えた壊れ方をしないこと。 */
public class TuneTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	/** 道具1つの {時間で変わる値, 範囲で変わる値, 威力で変わる値}。傀儡の番号順・道具の順。 */
	private static final List<List<ToDoubleFunction<Tune>>> SKILLS = List.of(
		// 見習い密偵
		List.of(t -> smokeTicks(t, 1), t -> smokeRadius(t), t -> veiled(t)), List.of(t -> decoyTicks(t), t -> decoyLure(t), t -> decoyBurst(t)),
		List.of(t -> wireDodge(t), t -> wireRange(t), t -> wireHook(t)), List.of(t -> slowTicks(t), t -> slowRadius(t), t -> slowFrail(t, false)),
		// 花火師
		List.of(t -> embers(t), t -> crackerBlast(t), t -> t.hit(CRACKER)), List.of(t -> mouseTicks(t), t -> mouseSeek(t), t -> t.hit(MOUSE)),
		List.of(t -> embers(t), t -> trailSteps(t), t -> t.hit(TRAIL)), List.of(t -> embers(t), t -> shellRadius(t), t -> t.hit(SHELL)),
		// 棟梁
		List.of(t -> screenTicks(t), t -> screenSide(t), t -> screenHard(t)), List.of(t -> caltropTicks(t), t -> caltropRadius(t), t -> caltropSpeed(t)),
		List.of(t -> drumTicks(t), t -> drumRadius(t), t -> drumPush(t)), List.of(t -> pillarTicks(t), t -> pillarRadius(t), t -> pillarWard(t)),
		// 影絵師
		List.of(t -> stepHush(t), t -> stepRange(t), t -> stepEcho(t)), List.of(t -> seeTicks(t), t -> seeRange(t), t -> seeFrail(t, false)),
		List.of(t -> bindTicks(t, false), t -> bindRange(t), t -> bindFrail(t, false)), List.of(t -> veilTicks(t), t -> veilRadius(t), t -> veiled(t)),
		// 時計職人
		List.of(t -> rustTicks(t), t -> rustRange(t), t -> rustRate(t, 1, false)), List.of(t -> rewindTicks(t), t -> rewindWave(t), t -> rewindHeal(t)),
		List.of(t -> hasteTicks(t), t -> hasteShare(t), t -> hasteAttack(t)), List.of(t -> chimeDaze(t), t -> chimeReach(t), t -> t.hit(CHIME_HIT)),
		// 飴細工師
		List.of(t -> poolTicks(t), t -> poolRadius(t), t -> stickySpeed(t)), List.of(t -> coatTicks(t), t -> birdRange(t), t -> coatRate(t, false)),
		List.of(t -> bridgeTicks(t), t -> bridgeLength(t), t -> stickySpeed(t)), List.of(t -> seaTicks(t), t -> seaRadius(t), t -> t.hit(CraftMath.SEA_BURST)),
		// 凧師
		List.of(t -> rideTicks(t), t -> rideCeiling(t), t -> rideSpeed(t)), List.of(t -> eyeTicks(t), t -> eyeRadius(t), t -> eyeRate(t, false)),
		List.of(t -> fightSpin(t), t -> fightRange(t), t -> t.hit(CraftMath.FIGHT_SLAM)), List.of(t -> stormKites(t), t -> stormRadius(t), t -> t.hit(CraftMath.STORM_DAMAGE)),
		// 獅子舞
		List.of(t -> biteDaze(t), t -> biteReach(t), t -> biteHeal(t, false)), List.of(t -> shakeTicks(t), t -> shakeAngle(t), t -> t.hit(CraftMath.SHAKE_DAMAGE)),
		List.of(t -> roarTicks(t), t -> roarRadius(t), t -> frail(t, 0.25, false)), List.of(t -> twinTicks(t), t -> twinRange(t), t -> twinWard(t)),
		// 墨師
		List.of(t -> diveTicks(t), t -> diveSplash(t), t -> diveSpeed(t)), List.of(t -> houndTicks(t), t -> houndRange(t), t -> houndSlow(t)),
		List.of(t -> blindTicks(t), t -> splashRadius(t), t -> frail(t, 0.25, false)), List.of(t -> dragonBlind(t), t -> dragonRange(t), t -> t.hit(InkMath.DRAGON_DAMAGE)),
		// 奈落番
		List.of(t -> riserTicks(t), t -> riserHeight(t), t -> t.hit(InkMath.RISER_DAMAGE)), List.of(t -> pitTicks(t), t -> pitRadius(t), t -> t.hit(InkMath.PIT_DAMAGE)),
		List.of(t -> swapDaze(t), t -> swapRange(t), t -> swapHurt(t)), List.of(t -> finaleDaze(t), t -> finaleRadius(t), t -> t.hit(InkMath.FINALE_DAMAGE)));

	private static Tune with(int which, double v) {
		return new Tune(which == 0 ? v : 1, which == 1 ? v : 1, which == 2 ? v : 1);
	}

	/** 歯車を1つ足しただけの差でも変わり、最大でも元の3倍ほどで止まる。 */
	@GameTest
	public void everySkill(GameTestHelper h) {
		check(h, SKILLS.size() == Outfit.values().length * 4, "道具の数 " + SKILLS.size());
		for (int i = 0; i < SKILLS.size(); i++) {
			String name = Outfit.byIndex(i / 4).skills[i % 4].jaName();
			for (int k = 0; k < 3; k++) {
				ToDoubleFunction<Tune> f = SKILLS.get(i).get(k);
				double plain = f.applyAsDouble(Tune.PLAIN), some = f.applyAsDouble(with(k, 1.5)), most = f.applyAsDouble(with(k, 3)), least = f.applyAsDouble(with(k, 0.4));
				check(h, some != plain, name + " に効かない " + k);
				check(h, (most - plain) * (some - plain) > 0, name + " の向きが逆 " + k);
				check(h, plain == 0 || most <= plain * 3.01, name + " が伸びすぎ " + k + " " + most);
				for (double v : new double[] {plain, some, most, least}) check(h, v >= 0 && v < 1200.5, name + " の値 " + v);
			}
		}
		h.succeed();
	}

	/** 常時の型: 素では途切れ、歯車を積めば途切れなくなる。 */
	@GameTest
	public void keepsGoing(GameTestHelper h) {
		int n = 0;
		for (Outfit o : Outfit.values()) for (int i = 0; i < 4; i++) {
			double plain = upkeep(o, i, s -> 1);
			if (plain < 0) continue;
			n++;
			check(h, plain <= 0.7, o.skills[i].jaName() + " が素で続きすぎ " + plain);
			double small = upkeep(o, i, s -> s == amaguri.karakuri.Stat.SKILL_TIME ? 1.1 : 1);
			check(h, small < 1, o.skills[i].jaName() + " が小さな歯車1つで常時 " + small);
			double built = upkeep(o, i, s -> s == amaguri.karakuri.Stat.SKILL_TIME ? 1.9 : s == amaguri.karakuri.Stat.SKILL_COST ? 0.6 : s == amaguri.karakuri.Stat.ENERGY_REGEN ? 1.3 : 1);
			check(h, built >= 1, o.skills[i].jaName() + " が歯車を積んでも途切れる " + built);
		}
		check(h, n == 13, "数 " + n);
		h.succeed();
	}

	/** 守り・鈍らせ・弱点は、最大でも残る分がある。大きな範囲も決めた広さまで。 */
	@GameTest
	public void caps(GameTestHelper h) {
		Tune top = new Tune(2.75, 2.25, 3);
		for (double v : new double[] {pillarWard(top), twinWard(top), veiled(top), caltropSpeed(top), stickySpeed(top), seaSpeed(top), houndSlow(top)}) check(h, v >= 0.1 && v < 1, "残る割合 " + v);
		check(h, OutfitInit.WARD_FLOOR > 0.1, "無敵にならない");
		check(h, shakeAngle(Tune.PLAIN) < 90 && shakeAngle(new Tune(1, 2, 1)) == 180 && CraftMath.facing(0, 0.01, -3, 180), "範囲を広げきった頭振りは背中も守る");
		check(h, bindTicks(top, true) == OutfitMath.bindTicks(true) && CraftMath.holdTicks(coatTicks(top), false, true) <= 60, "親方は長く止まらない");
		check(h, top.hit(100, true) == 200 && top.hit(100, false) == 300, "親方には増えた分の半分");
		check(h, seaRadius(top) <= 22 && finaleRadius(top) <= 24 && shellRadius(top) <= 25, "大技の広さ");
		check(h, poolRadius(top) <= 6 && seaRadius(new Tune(1, 0.4, 1)) > 6, "練り飴と飴の海の絵が入れ替わらない");
		h.succeed();
	}
}
