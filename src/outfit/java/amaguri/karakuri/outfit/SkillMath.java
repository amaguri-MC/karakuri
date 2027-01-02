package amaguri.karakuri.outfit;

import amaguri.karakuri.Tune;

/**
 * 道具40個の、歯車を入れた実際の値。サーバーの当たり・画面の絵・手帳の3つが同じ物を使う。
 * Tune.PLAIN なら CraftMath などの元の値になる。第2の数は、歯車でも超えられない限り。
 */
public final class SkillMath {
	private SkillMath() {}

	// ===== 見習い密偵 =====
	public static final int SMOKE = 180, DECOY = 240, SLOW = 160;
	/** 煙が開いた時の目つぶしと、時の淀みが始まる時の全停止。 */
	public static final int SMOKE_BLIND = 40, SLOW_HALT = 30;

	/** smoke は煙幕だけの時間の倍率。 */
	public static int smokeTicks(Tune t, double smoke) {
		return (int) Math.max(30, Math.min(560, Math.round(SMOKE * smoke * t.time())));
	}

	public static double smokeRadius(Tune t) { return t.far(5, 9); }

	/** 煙・とばりの中の密偵が受ける傷の割合。 */
	public static double veiled(Tune t) { return Math.max(0.5, Math.min(1.25, 1 / t.power())); }

	/**
	 * 姿を隠す・防ぐ・止める・引きつける類いの道具を、どれだけ途切れずに続けられるか（1以上で常時）。それ以外の道具は -1。
	 * 素では6割前後までにしておき、時間・消費・回復の歯車を積むと1を超える。
	 * 置いた場所でしか効かない罠（練り飴・まきびし・太鼓）と、索敵・足場・攻撃は除く。
	 */
	public static double upkeep(amaguri.karakuri.Outfit o, int skill, java.util.function.ToDoubleFunction<amaguri.karakuri.Stat> stat) {
		Tune t = Tune.of(stat);
		int ticks = switch (o) {
			case NOVICE -> skill == 0 ? smokeTicks(t, stat.applyAsDouble(amaguri.karakuri.Stat.SMOKE_TIME)) : skill == 1 ? decoyTicks(t) : skill == 3 ? slowTicks(t) : -1;
			case CARPENTER -> skill == 0 ? screenTicks(t) : skill == 3 ? pillarTicks(t) : -1;
			case SHADOW -> skill == 2 ? bindTicks(t, false) : skill == 3 ? veilTicks(t) : -1;
			case CLOCKMAKER -> skill == 2 ? hasteTicks(t) : -1;
			case KITE -> skill == 0 ? rideTicks(t) : -1;
			case LION -> skill == 1 ? shakeTicks(t) : skill == 2 ? roarTicks(t) : -1;
			case INK -> skill == 0 ? diveTicks(t) : skill == 2 ? blindTicks(t) : -1;
			default -> -1;
		};
		if (ticks < 0) return -1;
		double max = amaguri.karakuri.Loadout.ENERGY * stat.applyAsDouble(amaguri.karakuri.Stat.ENERGY_MAX);
		int cost = amaguri.karakuri.GearMath.cost(o.skills[skill].cost(), stat.applyAsDouble(amaguri.karakuri.Stat.SKILL_COST), max);
		return ticks / (cost * 20 / (3 * stat.applyAsDouble(amaguri.karakuri.Stat.ENERGY_REGEN)));
	}

	public static int decoyTicks(Tune t) { return t.ticks(DECOY, 560); }

	public static double decoyLure(Tune t) { return t.far(15, 28); }

	/** おとりが消える時に弾ける威力。 */
	public static float decoyBurst(Tune t) { return t.hit(30); }

	public static final double DECOY_BLAST = 3.5, WIRE_BLAST = 2.5;

	public static double wireRange(Tune t) { return t.far(32, 52); }

	/** 飛び出しの、攻撃が当たらない間。 */
	public static int wireDodge(Tune t) { return Math.min(24, 10 + t.linger(16)); }

	public static float wireHook(Tune t) { return t.hit(16); }

	public static int slowTicks(Tune t) { return t.ticks(SLOW, 340); }

	public static double slowRadius(Tune t) { return t.far(11, 18); }

	/** 時の淀みの中の人形が受ける傷の倍率。親方は半分だけ増える。 */
	public static double slowFrail(Tune t, boolean boss) {
		double v = t.bonus(0.25, 0.6);
		return 1 + (boss ? v / 2 : v);
	}

	/** 威力の歯車で増える、受ける傷の割合。効果に脆さが付いていない技のおまけ。 */
	public static double frail(Tune t, double rate, boolean boss) {
		double v = Math.max(-0.2, Math.min(0.5, rate * (t.power() - 1)));
		return 1 + (boss ? v / 2 : v);
	}

	// ===== 花火師 =====
	/** 威力。かんしゃく玉・ねずみ1匹・火薬の道・大玉の花・大玉の火の雨。 */
	public static final float CRACKER = 20, MOUSE = 13, TRAIL = 20, SHELL = 68, SHELL_RAIN = 6;

	public static double crackerBlast(Tune t) { return t.far(3.8, 7); }

	/** 投げる速さ。範囲の平方根で伸ばす。 */
	public static double crackerThrow(Tune t) { return 1.1 * Math.sqrt(t.range()); }

	/** 時間の歯車がある時だけ残る火の長さ。 */
	public static int embers(Tune t) { return Math.min(120, t.linger(70)); }

	public static int mouseTicks(Tune t) { return t.ticks(240, 520); }

	public static double mouseSeek(Tune t) { return t.far(28, 44); }

	/** 火薬の道の歩数（1歩0.5m）。 */
	public static int trailSteps(Tune t) { return (int) Math.max(6, Math.round(t.far(10, 18) * 2)); }

	public static double trailBlast(Tune t) { return t.far(2.6, 4.5); }

	public static double shellRadius(Tune t) { return t.far(15, 24); }

	// ===== 棟梁 =====
	/** 威力。まきびし（毎秒）・太鼓の1打・大黒柱が落ちた時。 */
	public static final float CALTROP = 3.5f, DRUM = 5, PILLAR = 45;
	/** 太鼓の打つ間。 */
	public static final int DRUM_GAP = 30;

	public static int screenTicks(Tune t) { return t.ticks(200, 560); }

	/** 屏風の片側の枚数（幅は 2n+1）。 */
	public static int screenSide(Tune t) { return (int) Math.max(1, Math.min(5, Math.round(3 * t.range()))); }

	public static int screenHard(Tune t) { return Math.round(t.hit(120)); }

	public static int caltropTicks(Tune t) { return t.ticks(360, 800); }

	public static double caltropRadius(Tune t) { return t.far(5, 9); }

	public static double caltropSpeed(Tune t) { return t.keep(0.3, 0.15); }

	public static int drumTicks(Tune t) { return t.ticks(450, 1000); }

	public static double drumRadius(Tune t) { return t.far(6.5, 11); }

	public static double drumPush(Tune t) { return t.bonus(0.75, 1.3); }

	public static int pillarTicks(Tune t) { return t.ticks(270, 620); }

	public static double pillarRadius(Tune t) { return t.far(7.5, 13); }

	/** 柱のそばの、毎秒の回復。 */
	public static float pillarHeal(Tune t) { return t.hit(1.5f); }

	/** 柱のそばで受ける傷の割合。 */
	public static double pillarWard(Tune t) { return t.keep(0.4, 0.25); }

	// ===== 影絵師 =====
	public static double stepRange(Tune t) { return t.far(22, 38); }

	/** 移った後、足音の消えている間。 */
	public static int stepHush(Tune t) { return Math.min(140, t.ticks(60, 140)); }

	/** 元いた所に残した影が弾ける威力。 */
	public static float stepEcho(Tune t) { return t.hit(26); }

	public static double stepBlast(Tune t) { return t.far(3, 5); }

	/** 移った直後、人形の目に映らない間。 */
	public static final int STEP_SLIP = 30;

	public static double seeRange(Tune t) { return t.far(32, 54); }

	public static int seeTicks(Tune t) { return t.ticks(240, 520); }

	/** 透かされた人形が受ける傷の倍率。親方は半分だけ増える。 */
	public static double seeFrail(Tune t, boolean boss) {
		double v = t.bonus(0.2, 0.45);
		return 1 + (boss ? v / 2 : v);
	}

	public static double bindRange(Tune t) { return t.far(30, 50); }

	/** 影ぬいが一度に縫う数と、2体目からを探す広さ。 */
	public static final int BIND_COUNT = 3;

	public static double bindReach(Tune t) { return t.far(6, 10); }

	/** 縫われた人形が受ける傷の倍率。 */
	public static double bindFrail(Tune t, boolean boss) {
		double v = t.bonus(0.25, 0.55);
		return 1 + (boss ? v / 2 : v);
	}

	public static int bindTicks(Tune t, boolean boss) { return boss ? OutfitMath.bindTicks(true) : t.ticks(OutfitMath.bindTicks(false), 340); }

	public static double veilRadius(Tune t) { return t.far(16, 28); }

	/** とばりの闇から出た最初の一撃の倍率（親方には効かない）と、下りた時の目つぶし。 */
	public static final float AMBUSH = 2.5f;
	public static final int VEIL_BLIND = 60;

	public static int veilTicks(Tune t) { return t.ticks(240, 660); }

	// ===== 時計職人 =====
	public static double rustRange(Tune t) { return t.far(32, 52); }

	public static int rustTicks(Tune t) { return t.ticks(280, 600); }

	/** 3回目で部品が弾け飛ぶ威力。 */
	public static float rustBurst(Tune t, boolean boss) { return t.hit(36, boss); }

	/** ネジ stacks 回で増える、受ける傷の割合。 */
	public static double rustRate(Tune t, int stacks, boolean boss) {
		return Math.min(boss ? 0.8 : 1.1, (boss ? 0.15 : 0.2) * t.might(boss) * Math.max(0, Math.min(OutfitMath.RUST_MAX, stacks)));
	}

	/** 何tick 前へ戻るか。 */
	public static int rewindTicks(Tune t) { return Math.max(30, t.ticks(60, 120)); }

	/** 戻った時の、おまけの回復。 */
	public static float rewindHeal(Tune t) { return t.hit(4); }

	public static float rewindHurt(Tune t, boolean boss) { return t.hit(24, boss); }

	public static final int REWIND_DAZE = 60;

	/** 消えた所のまわりへ、時の波が広がる広さ。 */
	public static double rewindWave(Tune t) { return t.far(5, 9); }

	public static int hasteTicks(Tune t) { return t.ticks(200, 440); }

	public static double hasteAttack(Tune t) { return t.bonus(0.6, 1.0); }

	public static double hasteMove(Tune t) { return t.bonus(0.3, 0.45); }

	/** 仲間にも掛かる広さ。 */
	public static double hasteShare(Tune t) { return t.far(10, 20); }

	public static double chimeReach(Tune t) { return t.far(8, 13); }

	public static final int CHIME_CHARGE = 24;
	public static final float CHIME_HIT = 200, CHIME_WAVE = 80;

	/** 打たれた相手のまわりへ響く広さ。 */
	public static double chimeWave(Tune t) { return t.far(6, 10); }

	/** 鐘の余韻で鈍る長さ。 */
	public static int chimeDaze(Tune t) { return t.ticks(60, 140); }

	// ===== 飴細工師 =====
	public static double poolThrow(Tune t) { return t.far(CraftMath.POOL_RANGE, 24); }

	/** 6 を超えると、画面は飴の海として描く。 */
	public static double poolRadius(Tune t) { return Math.max(1.5, t.far(CraftMath.POOL_RADIUS, 6)); }

	public static int poolTicks(Tune t) { return t.ticks(CraftMath.POOL_TICKS, 660); }

	public static double stickySpeed(Tune t) { return t.keep(CraftMath.POOL_SPEED, 0.15); }

	public static int poolRoot(Tune t) { return (int) Math.round(t.bonus(CraftMath.POOL_ROOT, 75)); }

	public static double birdRange(Tune t) { return t.far(CraftMath.BIRD_RANGE, 44); }

	public static int coatTicks(Tune t) { return t.ticks(CraftMath.COAT_TICKS, 200); }

	/** 飴に固められた相手の、増える傷。 */
	public static double coatRate(Tune t, boolean boss) {
		return t.bonus((boss ? CraftMath.COAT_FRAILTY_BOSS : CraftMath.COAT_FRAILTY) - 1, boss ? 0.25 : 0.8);
	}

	public static double bridgeLength(Tune t) { return t.far(CraftMath.BRIDGE_LENGTH, 30); }

	public static int bridgeTicks(Tune t) { return t.ticks(CraftMath.BRIDGE_TICKS, 800); }

	/** 6 以下にすると、画面が練り飴として描いてしまう。 */
	public static double seaRadius(Tune t) { return Math.max(6.5, t.far(CraftMath.SEA_RADIUS, 21)); }

	public static int seaTicks(Tune t) { return t.ticks(CraftMath.SEA_TICKS, 460); }

	public static double seaSpeed(Tune t) { return t.keep(CraftMath.SEA_SPEED, 0.12); }

	// ===== 凧師 =====
	public static int rideTicks(Tune t) { return t.ticks(CraftMath.RIDE_TICKS, 400); }

	public static double rideCeiling(Tune t) { return t.far(CraftMath.RIDE_CEILING, 12); }

	public static double rideSpeed(Tune t) { return t.bonus(CraftMath.RIDE_SPEED, 0.62); }

	public static int eyeTicks(Tune t) { return t.ticks(CraftMath.EYE_TICKS, 1200); }

	public static double eyeRadius(Tune t) { return t.far(CraftMath.EYE_RADIUS, 34); }

	public static double eyeRate(Tune t, boolean boss) {
		return t.bonus((boss ? CraftMath.EYE_FRAILTY_BOSS : CraftMath.EYE_FRAILTY) - 1, boss ? 0.2 : 0.55);
	}

	public static double fightRange(Tune t) { return t.far(CraftMath.FIGHT_RANGE, 38); }

	public static double fightRadius(Tune t) { return t.far(CraftMath.FIGHT_RADIUS, 5.8); }

	public static int fightSpin(Tune t) { return t.ticks(CraftMath.FIGHT_SPIN, 81); }

	/** 重い相手を切りつける回数。 */
	public static int fightSlashes(Tune t) { return t.ticks(3, 5); }

	/** 時間は、続けて飛ばす凧の枚数に効く。 */
	public static int stormKites(Tune t) { return Math.max(4, t.ticks(CraftMath.STORM_KITES, 20)); }

	public static double stormRadius(Tune t) { return t.far(CraftMath.STORM_RADIUS, 32); }

	public static double stormBlast(Tune t) { return t.far(CraftMath.STORM_BLAST, 6); }

	// ===== 獅子舞 =====
	public static double biteReach(Tune t) { return t.far(CraftMath.BITE_REACH, 7.5); }

	/** 噛んだ相手がふらつく長さ。 */
	public static int biteDaze(Tune t) { return Math.min(30, t.linger(24)); }

	public static float biteHeal(Tune t, boolean boss) {
		return (float) t.bonus(boss ? CraftMath.BITE_HEAL_BOSS : CraftMath.BITE_HEAL, boss ? 5 : 9);
	}

	public static int shakeTicks(Tune t) { return t.ticks(CraftMath.SHAKE_TICKS, 330); }

	/** 受けられる向き（正面から片側の度）。範囲の歯車で広がり、およそ2倍で背中まで守る。 */
	public static double shakeAngle(Tune t) {
		double half = t.far(CraftMath.SHAKE_ANGLE, 180);
		return half >= 125 ? 180 : half;
	}

	public static int roarTicks(Tune t) { return t.ticks(CraftMath.ROAR_TICKS, 165); }

	public static double roarRadius(Tune t) { return t.far(CraftMath.ROAR_RADIUS, 20); }

	public static int twinTicks(Tune t) { return t.ticks(CraftMath.TWIN_TICKS, 500); }

	public static double twinRange(Tune t) { return t.far(CraftMath.TWIN_RANGE, 23); }

	public static double whirlRadius(Tune t) { return t.far(CraftMath.WHIRL_RADIUS, 13); }

	public static double twinWard(Tune t) { return t.keep(CraftMath.TWIN_WARD, 0.35); }

	// ===== 墨師 =====
	public static int diveTicks(Tune t) { return t.ticks(InkMath.DIVE_TICKS, 480); }

	public static double diveSplash(Tune t) { return t.far(InkMath.SURFACE_RADIUS, 7); }

	/** 潜っている間に増える速さ。 */
	public static double diveSpeed(Tune t) { return t.bonus(InkMath.DIVE_SPEED - 1, 0.9); }

	public static int houndTicks(Tune t) { return t.ticks(InkMath.HOUND_TICKS, 560); }

	public static double houndRange(Tune t) { return t.far(InkMath.HOUND_RANGE, 42); }

	public static double houndSlow(Tune t) { return t.keep(InkMath.HOUND_SLOW, 0.2); }

	public static double splashRadius(Tune t) { return t.far(InkMath.SPLASH_RADIUS, 7); }

	public static int blindTicks(Tune t) { return t.ticks(InkMath.BLIND_TICKS, 380); }

	public static double dragonRange(Tune t) { return t.far(InkMath.DRAGON_RANGE, 52); }

	public static double dragonWidth(Tune t) { return t.far(InkMath.DRAGON_WIDTH, 3.6); }

	public static int dragonBlind(Tune t) { return t.ticks(InkMath.DRAGON_BLIND, 200); }

	// ===== 奈落番 =====
	public static int riserTicks(Tune t) { return t.ticks(InkMath.RISER_TICKS, 540); }

	public static double riserRange(Tune t) { return t.far(InkMath.RISER_RANGE, 26); }

	public static int riserHeight(Tune t) { return (int) Math.max(2, Math.min(5, Math.round(InkMath.RISER_HEIGHT * t.range()))); }

	public static int pitTicks(Tune t) { return t.ticks(InkMath.PIT_TICKS, 600); }

	public static double pitRange(Tune t) { return t.far(InkMath.PIT_RANGE, 38); }

	public static double pitRadius(Tune t) { return t.far(InkMath.PIT_RADIUS, 3.8); }

	public static double swapRange(Tune t) { return t.far(InkMath.SWAP_RANGE, 42); }

	/** 入れ替わった人形が鈍る長さ。 */
	public static int swapDaze(Tune t) { return t.ticks(30, 80); }

	public static float swapHurt(Tune t) { return t.spark(20); }

	public static double finaleRadius(Tune t) { return t.far(InkMath.FINALE_RADIUS, 22); }

	/** 幕が開いた後、親方が鈍る長さ。 */
	public static int finaleDaze(Tune t) { return t.ticks(60, 120); }

	/** 崩れた人形が起きた後まで鈍る長さ。0 なら無し。 */
	public static int finaleLinger(Tune t) { return t.time() > 1 ? 40 + Math.min(80, t.linger(80)) : 0; }
}
