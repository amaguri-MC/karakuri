package amaguri.karakuri.panel;

import amaguri.karakuri.GearText;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Tune;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.outfit.SkillMath;
import amaguri.karakuri.weapon.GunRules;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/**
 * 手帳の説明文。数値は outfit・move/Tools・weapon の実装と合わせる（対応表は tasks/panel/values.md）。
 * stat は歯車の倍率。
 */
public final class Guide {
	private Guide() {}

	static String num(double v) {
		String s = String.format(Locale.ROOT, "%.2f", v);
		return s.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	static String sec(double ticks) {
		return num(ticks / 20.0) + "秒";
	}

	static String m(double v) {
		return num(v) + "m";
	}

	static String pct(double v) {
		return Math.round(v * 100) + "%";
	}

	/** 歯車がある時だけのおまけ。無ければ何も書かない。 */
	static String extra(boolean on, String text) {
		return on ? "／" + text : "";
	}

	/** 親方への値が違う時だけ添える。 */
	static String boss(double all, double boss) {
		return Math.abs(all - boss) < 0.005 ? "" : "（親方" + num(boss) + "）";
	}

	static String hit(Tune t, float base) {
		return num(t.hit(base)) + boss(t.hit(base), t.hit(base, true));
	}

	private static String embers(Tune t) {
		return extra(SkillMath.embers(t) >= 10, "跡に" + sec(SkillMath.embers(t)) + "火が残り毎秒" + num(t.hit(2)));
	}

	/** 道具の {何が起きるか, 使いどころ, 数値}。続けて使う類いには、途切れないかも添える。 */
	public static String[] skill(Outfit o, int i, ToDoubleFunction<Stat> stat) {
		String[] d = facts(o, i, stat);
		double keep = SkillMath.upkeep(o, i, stat);
		if (keep >= 1) d[2] += "／途切れず続く！";
		else if (keep > 0) d[2] += "／続けられる割合" + (int) (keep * 100) + "%";
		return d;
	}

	private static String[] facts(Outfit o, int i, ToDoubleFunction<Stat> stat) {
		Tune t = Tune.of(stat);
		return switch (o) {
			case NOVICE -> switch (i) {
				case 0 -> new String[] {"煙玉を割って足元に煙を張る。煙の中の密偵は人形の目に映らない。開いた瞬間、まわりの人形は目がふさがり、相手を見失う。足音は聞かれる。",
					"見つかりかけた時や、追われて姿を消したい時に。",
					"半径" + m(SkillMath.smokeRadius(t)) + "／" + sec(SkillMath.smokeTicks(t, stat.applyAsDouble(Stat.SMOKE_TIME))) + "／目つぶし" + sec(SkillMath.SMOKE_BLIND)
						+ extra(Math.abs(SkillMath.veiled(t) - 1) >= 0.005, "煙の中で受ける傷" + pct(SkillMath.veiled(t)))};
				case 1 -> new String[] {"びっくり箱のおとりを置く。提灯を振って踊り、近くの人形を呼び寄せ、最後に弾けて傷を与える。置けるのは1体で、置き直すと前の物は消える。",
					"見張りの背中をこちらに向けさせる。集めてまとめて弾く。",
					"引き寄せ" + m(SkillMath.decoyLure(t)) + "／" + sec(SkillMath.decoyTicks(t)) + "／弾ける威力" + num(SkillMath.decoyBurst(t)) + "、" + m(SkillMath.DECOY_BLAST)};
				case 2 -> new String[] {"照準の先の壁や床へかぎ縄を掛けて飛ぶ。かぎの刺さった所のそばの人形は傷を負う。飛び出しは攻撃が当たらない。当たる物が無ければ不発。",
					"高い足場へ上がる、間合いを一気に離す、飛び込んで盾を崩す。",
					"届く距離" + m(SkillMath.wireRange(t)) + "／威力" + num(SkillMath.wireHook(t)) + "、" + m(SkillMath.WIRE_BLAST) + "／無敵" + sec(SkillMath.wireDodge(t)) + "／使った後2.5秒は落下の傷なし"};
				default -> new String[] {"床に大時計が開き、中の人形の時が止まる。はじめは完全に止まり、その後も足や攻撃が約3分の1の速さになって、受ける傷が増える。飛び道具も遅くなる。親方は止まらず、遅くなるだけ。",
					"囲まれた時や、親方の大技をかわす時に。",
					"半径" + m(SkillMath.slowRadius(t)) + "／" + sec(SkillMath.slowTicks(t)) + "／全停止" + sec(SkillMath.SLOW_HALT) + "／受ける傷+" + pct(SkillMath.slowFrail(t, false) - 1) + "（親方+" + pct(SkillMath.slowFrail(t, true) - 1) + "）"};
			};
			case FIREWORK -> switch (i) {
				case 0 -> new String[] {"火の玉を放り投げる。壁か人形に当たると爆ぜ、まわりの人形と箱を巻き込む。盾も崩せる。",
					"固まった人形や盾持ちに。", "威力" + hit(t, SkillMath.CRACKER) + "／爆風" + m(SkillMath.crackerBlast(t)) + "／音16m" + embers(t)};
				case 1 -> new String[] {"5匹のねずみ花火が近くの人形を追い回して弾ける。そばに人形がいないと不発。",
					"物陰に隠れたまま数を減らす。", "1匹" + hit(t, SkillMath.MOUSE) + "／" + sec(SkillMath.mouseTicks(t)) + "で消える／探す範囲" + m(SkillMath.mouseSeek(t)) + "／音12m"};
				case 2 -> new String[] {"向いている方へ駆け抜ける。少し後、通った跡が順に爆ぜる。同じ人形には1回の道で1度だけ当たる。",
					"囲みを抜けながら追手を焼く。", "進む距離 最大" + m(SkillMath.trailSteps(t) / 2.0) + "／威力" + hit(t, SkillMath.TRAIL) + "／爆風" + m(SkillMath.trailBlast(t)) + "／音16m" + embers(t)};
				default -> new String[] {"力をためて大玉を打ち上げる。広間いっぱいに花が開き、まわりの人形すべてに壁越しでも当たる。その後も火の雨が降って焼く。大きな音が鳴る。",
					"群れに囲まれた大掃除の切り札。", "ため1.2秒／半径" + m(SkillMath.shellRadius(t)) + "／威力" + hit(t, SkillMath.SHELL) + "、火の雨は" + hit(t, SkillMath.SHELL_RAIN) + "を5回／音32m" + embers(t)};
			};
			case CARPENTER -> switch (i) {
				case 0 -> new String[] {"2m先に屏風の壁を組む。人形の足と目と飛び道具を止める。密偵は通り抜けられる。ぶつかられると削れて壊れる。置けるのは1枚。",
					"追手を足止めする、守る物の前をふさぐ。", "幅" + m(SkillMath.screenSide(t) * 2 + 1) + "×高さ3m／" + sec(SkillMath.screenTicks(t)) + "／耐久" + SkillMath.screenHard(t)};
				case 1 -> new String[] {"足元にまきびしを撒く。踏んだ人形は遅くなり、じわじわ傷む。撒いた人は気づかれない。",
					"通り道や大時計のまわりに仕掛ける。", "半径" + m(SkillMath.caltropRadius(t)) + "／" + sec(SkillMath.caltropTicks(t)) + "／移動の速さ" + pct(SkillMath.caltropSpeed(t)) + "／毎秒" + hit(t, SkillMath.CALTROP)};
				case 2 -> new String[] {"前に大太鼓を据える。からくりのばちが打つたびに音の波が広がり、近くの人形を傷めて押し返す。重い人形は動きにくい。",
					"時計まわしの防衛、狭い戸口の番。", "半径" + m(SkillMath.drumRadius(t)) + "／" + sec(SkillMath.DRUM_GAP) + "ごとに威力" + hit(t, SkillMath.DRUM) + "／約" + m(Math.round(30 * SkillMath.drumPush(t) / 0.55) / 10.0) + "押す／" + sec(SkillMath.drumTicks(t))};
				default -> new String[] {"天井から大黒柱が落ちて据わり、まわりの人形を傷めて崩す。その後、柱のそばの密偵は人形からの傷が減り、少しずつ治る。",
					"仲間と踏みとどまる時に。", "半径" + m(SkillMath.pillarRadius(t)) + "／" + sec(SkillMath.pillarTicks(t)) + "／被害" + pct(SkillMath.pillarWard(t)) + "／落ちた時の威力" + hit(t, SkillMath.PILLAR) + "／毎秒" + num(SkillMath.pillarHeal(t)) + "回復（ハート1つは2）"};
			};
			case SHADOW -> switch (i) {
				case 0 -> new String[] {"照準の先に見えている床へ、影になって移る。着いた直後は人形の目に映らず、足音もしない。元の場所には影が残り、少しして弾ける。壁や天井は選べない。",
					"見張りの背後を取る、囲みに影を残して抜ける。", "届く距離" + m(SkillMath.stepRange(t)) + "／姿が消える" + sec(SkillMath.STEP_SLIP) + "／足音なし" + sec(SkillMath.stepHush(t))
						+ "／影の威力" + hit(t, 26) + "、" + m(SkillMath.stepBlast(t))};
				case 1 -> new String[] {"幻灯の光が走り、近くの人形が壁の向こうでも光って見える。見えている間、その人形の受ける傷が増える。仲間にも見える。人形がいないと不発。",
					"部屋へ入る前の下見と、戦いの始まりに。", "半径" + m(SkillMath.seeRange(t)) + "／" + sec(SkillMath.seeTicks(t)) + "／受ける傷+" + pct(SkillMath.seeFrail(t, false) - 1) + "（親方+" + pct(SkillMath.seeFrail(t, true) - 1) + "）"};
				case 2 -> new String[] {"大針が降り、照準の先の人形とそばの2体までの影を床に縫う。動けず、攻撃もできず、受ける傷が増える。",
					"厄介な相手をまとめて止めて、背後から仕留める。", "届く距離" + m(SkillMath.bindRange(t)) + "／最大" + SkillMath.BIND_COUNT + "体（" + m(SkillMath.bindReach(t)) + "以内）／" + sec(SkillMath.bindTicks(t, false))
						+ "（班長は6割。親方は" + sec(SkillMath.bindTicks(t, true)) + "、3割の速さになる）／受ける傷+" + pct(SkillMath.bindFrail(t, false) - 1)};
				default -> new String[] {"闇を下ろす。まわりの人形は全員が相手を見失い、仲間全員の姿が消える。闇からの最初の一撃は重い（親方を除く）。攻撃した人だけ解ける。切れる前に掛け直せば、隠れ続けられる。",
					"発見されかけた仲間をまとめて逃がす。そのまま一斉に闇討ちする。", "半径" + m(SkillMath.veilRadius(t)) + "／" + sec(SkillMath.veilTicks(t)) + "／目つぶし" + sec(SkillMath.VEIL_BLIND) + "／闇討ち" + num(SkillMath.AMBUSH) + "倍"
						+ extra(Math.abs(SkillMath.veiled(t) - 1) >= 0.005, "その間に受ける傷" + pct(SkillMath.veiled(t)))};
			};
			case CANDY, KITE, LION -> GuideA.skill(o, i, stat);
			case INK, STAGE -> GuideB.skill(o, i, stat);
			case CLOCKMAKER -> switch (i) {
				case 0 -> new String[] {"ねじ回しを飛ばして人形のネジを緩める。浮いたネジの数だけ受ける傷が増える。3本目で部品が弾け、傷を負って崩れる。掛け直すと時間も戻る。",
					"親方や班長など、固い相手に。まず3本。", "届く距離" + m(SkillMath.rustRange(t)) + "／" + sec(SkillMath.rustTicks(t)) + "／1本で+" + pct(SkillMath.rustRate(t, 1, false)) + "、3本で+" + pct(SkillMath.rustRate(t, 3, false))
						+ "（親方+" + pct(SkillMath.rustRate(t, 3, true)) + "）" + "／3本目の威力" + num(SkillMath.rustBurst(t, false))};
				case 1 -> new String[] {"少し前にいた場所へ戻る。体力は、今と前の多い方からさらに回復する。消えた所と戻った所から時の波が広がり、人形を傷つけて鈍らせる。戻り先がふさがっていれば不発。",
					"大きな傷を受けた直後に。飛び込んで戻る使い方も。", sec(SkillMath.rewindTicks(t)) + "前へ／回復" + num(SkillMath.rewindHeal(t)) + "／波" + m(SkillMath.rewindWave(t)) + "、威力" + num(SkillMath.rewindHurt(t, false)) + "、鈍り" + sec(SkillMath.REWIND_DAZE)};
				case 2 -> new String[] {"背中のぜんまいを回し、攻撃と足が速くなる。そばの仲間にも掛かる。",
					"一気に畳みかける時、急いで運ぶ時に。", sec(SkillMath.hasteTicks(t)) + "／近接の速さ+" + pct(SkillMath.hasteAttack(t)) + "／移動+" + pct(SkillMath.hasteMove(t)) + "／仲間は" + m(SkillMath.hasteShare(t)) + "以内"};
				default -> new String[] {"力をためて大鐘を打ち下ろす。正面の人形1体に渾身の一撃、まわりにも音が響いて全員が崩れる。親方は崩れず、少し鈍る。誰にも当たらなければ力は戻る。大きな音が鳴る。",
					"ゆるみネジを3本掛けた親方へ。囲まれた時の逆転にも。", "ため" + sec(SkillMath.CHIME_CHARGE) + "／届く距離" + m(SkillMath.chimeReach(t)) + "／威力" + hit(t, SkillMath.CHIME_HIT) + "／まわり" + m(SkillMath.chimeWave(t)) + "へ" + hit(t, SkillMath.CHIME_WAVE)
						+ "／余韻の鈍り" + sec(SkillMath.chimeDaze(t))};
			};
		};
	}

	static int pellets(Weapon w) {
		return w == Weapon.TOORIAME ? 8 : 1;
	}

	/** 歯車込みの1発（1振り）の威力。 */
	static double damage(Weapon w, ToDoubleFunction<Stat> stat) {
		return w.slot == Weapon.Slot.MELEE ? w.damage * stat.applyAsDouble(Stat.MELEE_DAMAGE) : w.damage * stat.applyAsDouble(Stat.GUN_DAMAGE);
	}

	/** 次に撃てる・振れるまでの tick（weapon の meleeInterval と同じ丸め）。 */
	static double interval(Weapon w, ToDoubleFunction<Stat> stat) {
		if (w.slot != Weapon.Slot.MELEE) return GunRules.interval(w, stat.applyAsDouble(Stat.FIRE_RATE));
		return Math.max(2, (int) Math.round(w.interval / stat.applyAsDouble(Stat.MELEE_SPEED)));
	}

	static String ammo(Weapon w, ToDoubleFunction<Stat> stat) {
		return w == Weapon.ICHIBAN ? "玉1つ。投げると手に戻る" : w.mag == 0 ? "弾を使わない"
			: GunRules.mag(w, stat.applyAsDouble(Stat.MAG)) + "発／装填" + sec(GunRules.reload(w, stat.applyAsDouble(Stat.RELOAD)));
	}

	/** 歯車込みの届く距離。 */
	static double range(Weapon w, ToDoubleFunction<Stat> stat) {
		return w.slot == Weapon.Slot.MELEE ? w.range * stat.applyAsDouble(Stat.MELEE_REACH) : w == Weapon.ICHIBAN ? GunRules.ballRange(stat.applyAsDouble(Stat.MAG)) : w.range;
	}

	/** 会心の {出る割合, 倍率}。 */
	static double[] crit(ToDoubleFunction<Stat> stat) {
		return new double[] {GunRules.critChance(stat.applyAsDouble(Stat.CRIT_CHANCE)), 2 * stat.applyAsDouble(Stat.CRIT_DAMAGE)};
	}

	/** 特別な攻撃。{見出し, 中身} の並び。 */
	static String[][] specials(Weapon w, ToDoubleFunction<Stat> stat) {
		if (w.slot == Weapon.Slot.MELEE) {
			double base = damage(w, stat);
			double far = stat.applyAsDouble(Stat.MELEE_REACH);
			String[][] own = StrikeGuide.specials(w, base, far);
			if (own != null) return own;
			double arc = switch (w) {
				case TACHIKIRI -> 120;
				case FURIKO -> 360;
				case KAZEKIRI -> 100;
				default -> 90;
			};
			return new String[][] {
				{"連撃", "続けて振ると3段。威力 " + num(base) + "→" + num(base * 1.1) + "→" + num(base * 1.5)
					+ "。振る幅" + num(arc) + "度、間合い" + num(w.range * far) + "m。届かない相手には2mまで吸い付く。"},
				{"ため", "攻撃を0.6秒押して離す。威力" + num(base * 2) + "、幅" + num(Math.min(360, arc + 60))
					+ "度、間合い" + num((w.range + 0.8) * far) + "m。盾を崩せる。振った後の隙は長い。"},
				{"滑り", "滑りながら振る。威力" + num(base * 1.25) + "、幅" + num(Math.max(arc, 140))
					+ "度、間合い" + num((w.range + 0.5) * far) + "m。さらに2mほど踏み込む。"},
				{"空中", "落ちながら振る。威力" + num(base * 1.3) + "、ぐるり360度、間合い" + num((w.range + 0.6) * far) + "m。"}};
		}
		double d = damage(w, stat), longer = stat.applyAsDouble(Stat.STATUS_TIME);
		if (w == Weapon.ENRAI) {
			return new String[][] {
				{"ため", "押してためて離すと撃つ。" + sec(20 / stat.applyAsDouble(Stat.FIRE_RATE)) + "で最大の威力" + num(d) + "。短いほど弱い。最大ためは盾を崩せる。"},
				{"覗き", "構える操作で遠くを大きく覗く。"},
				{"滑り・空中", "滑りや空中からも撃てる。威力は変わらない。"}};
		}
		String own = switch (w) {
			case SAMIDARE -> "押し続ける間、撃ち続ける。";
			case TAIRIN -> "着弾点の爆風3.5m。端ほど弱く40%まで。盾を崩せる。";
			case TOORIAME -> "しゃがんで持つと傘が開き、正面120度からの被害が半分。";
			case MAWARI -> "当てた後、8m以内の次の人形へ跳ね、合わせて3体まで。";
			case NEMURI -> "当てた人形は" + sec(GunRules.status(60, longer, false)) + "、速さ30%。まだ見つかっていなければ、撃っても居場所がばれない。";
			case YOBISUZU -> "着いた床で6秒鳴り、12m以内の人形を呼ぶ。最後に半径3mで弾けて威力" + num(d) + "、盾も崩せる。鈴は1つ。";
			case RYUTO -> "押し続ける間、水の帯が出る。人形を押し流し、5回続けて当てると" + sec(GunRules.status(40, longer, false)) + "ずぶ濡れ（速さ30%）。濡れた人形には火がつかない。重い人形は動きにくく、親方は押せない（濡れると動きが75%の速さ）。";
			case KENKA -> "落ちた床を5秒走り、壁と人形で跳ね返る。7m以内の人形へ寄り、合わせて4回まで当たる。同じ人形には2回までで、2回目の威力は半分。回せるのは4つまで。";
			case KUMODE -> "当てた人形と、6m以内のもう1体を糸でつなぐ。続けて当てると12m以内で5体までつながる。つながった人形は、だれが与えた傷でも40%（親方は20%）を分け合う。" + sec(GunRules.status(160, longer, false)) + "、当てるたびに延びる。";
			case SOMATO -> "押し続ける間、光の帯が出る。同じ人形に当て続けると、威力が" + num(d * 0.4) + "から30回で" + num(d * 1.3) + "まで上がる。外すか、別の人形に移ると最初から。";
			case ORIZURU -> "照準から35度以内の人形を追って曲がる。相手が先に倒れたら、近くの次へ向かう。";
			case ICHIBAN -> "玉は" + m(range(w, stat)) + "まで飛び、糸で戻る。照準の右の輪が重なり金色になった時に攻撃を押すと受け止め、すぐ投げ直す。威力は1回で1.25倍、2回で1.5倍、3回からは人形を貫く。早すぎると外して最初から。";
			case HINOKO -> "押し続ける間、7m先まで炎をまき、前の人形すべてに当たる。火のついた人形は" + sec(GunRules.status(80, longer, false)) + "（親方は" + sec(GunRules.status(40, longer, true)) + "）、毎秒" + num(2 * stat.applyAsDouble(Stat.GUN_DAMAGE)) + "の傷。2m以内の人形へ2回まで燃え移る。";
			case FUKUWA -> "押し続ける間、豆を撃つ。貼る時は威力" + num(stat.applyAsDouble(Stat.GUN_DAMAGE)) + "で、まだ見つかっていなければ居場所がばれない。装填を押すと、貼った豆が全部弾けて1粒" + num(d) + "、2m以内の隣の人形には半分。壁や床の豆は2m以内にそのまま。1体に12粒、全部で24粒、" + sec(GunRules.status(300, longer, false)) + "まで。" + (int) Math.ceil(36 / d) + "粒以上を1体で弾くと盾を崩せる。";
			default -> "軽く、押すたびに1発。";
		};
		return new String[][] {{"持ち味", own}, {"滑り・空中", "滑りや空中からも撃てる。威力は変わらない。"}};
	}
}
