package amaguri.karakuri.panel;

import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Tune;
import amaguri.karakuri.outfit.CraftMath;
import amaguri.karakuri.outfit.SkillMath;
import java.util.function.ToDoubleFunction;

/** 飴細工師・凧師・獅子舞の道具の説明文。数値は実際に使う値（outfit の SkillMath）から作る。 */
final class GuideA {
	private GuideA() {}

	private static String sec(double ticks) {
		return Guide.sec(ticks);
	}

	private static String m(double v) {
		return Guide.m(v);
	}

	private static String pct(double v) {
		return Guide.pct(v);
	}

	private static String n(double v) {
		return Guide.num(v);
	}

	/** 道具の {何が起きるか, 使いどころ, 数値}。 */
	static String[] skill(Outfit o, int i, ToDoubleFunction<Stat> stat) {
		Tune t = Tune.of(stat);
		return switch (o) {
			case CANDY -> switch (i) {
				case 0 -> new String[] {"照準の先へ練った飴を放り、床に広げる。踏んだ人形は遅くなり、2秒踏み続けると足を取られて止まる。撒けるのは1つ。",
					"戸口や大時計の前に。固まった所へ花火筒や大技を。", "届く距離" + m(SkillMath.poolThrow(t)) + "／半径" + m(SkillMath.poolRadius(t)) + "／" + sec(SkillMath.poolTicks(t)) + "／移動の速さ" + pct(SkillMath.stickySpeed(t)) + "／止まる" + sec(SkillMath.poolRoot(t))};
				case 1 -> new String[] {"飴の小鳥が3羽、照準に近い人形から1羽ずつ追いかける。当たった人形は飴で固まり、固まっている間は受ける傷が増える。見つかっていなければ居場所はばれない。前の見える所に人形がいないと不発。",
					"見張りをまとめて止め、その間に抜けるか仕留める。", "探す範囲" + m(SkillMath.birdRange(t)) + "／1羽" + Guide.hit(t, CraftMath.BIRD_DAMAGE) + "／固まる" + sec(SkillMath.coatTicks(t)) + "（班長は" + sec(CraftMath.holdTicks(SkillMath.coatTicks(t), true, false))
						+ "、親方は" + sec(CraftMath.holdTicks(SkillMath.coatTicks(t), false, true)) + "鈍るだけ）／受ける傷+" + pct(SkillMath.coatRate(t, false)) + "（親方は+" + pct(SkillMath.coatRate(t, true)) + "）"};
				case 2 -> new String[] {"照準の先まで、飴の足場を引き伸ばす。床の上を狙えばその高さへ、ゆるい坂になって届く。平らな床の先を狙うと、照準の方へ上がる坂になる。渡った人形は足が鈍る。空いている所にだけ架かり、時間が来ると割れて消える。",
					"谷や溶けた真鍮を渡る、二階へ回り込む。空中で使えば落ちる途中の足場にも。", "長さ" + m(SkillMath.bridgeLength(t)) + "／幅 約2m／" + sec(SkillMath.bridgeTicks(t)) + "／人形の速さ" + pct(SkillMath.stickySpeed(t)) + "／坂は1mで0.5mまで"};
				default -> new String[] {"天井から大鍋が降りて傾き、広間を飴の海に沈める。触れた人形は一度固まり、その後も遅いまま傷む。最後に海が固まって割れ、残った人形と箱を巻き込む。",
					"大時計を囲まれた時や、部隊がそろって来た時に。", "ため1.1秒／半径" + m(SkillMath.seaRadius(t)) + "／" + sec(SkillMath.seaTicks(t)) + "／触れた時" + n(t.hit(CraftMath.SEA_FIRST)) + "、毎秒" + n(t.hit(CraftMath.SEA_TICK)) + "、割れる時" + n(t.hit(CraftMath.SEA_BURST))
						+ "（親方は" + pct(CraftMath.BOSS_RATE * t.might(true) / t.power()) + "）／移動の速さ" + pct(SkillMath.seaSpeed(t))};
			};
			case KITE -> switch (i) {
				case 0 -> new String[] {"大凧に吊られて宙を動く。ジャンプで昇り、しゃがみで降りる。乗ったまま撃てる。もう一度使うと、力を使わずに降りる。残り3秒を切ってから使うと揚げ直す。",
					"盾の頭の上や、親方の弱点の高さから撃つ。", sec(SkillMath.rideTicks(t)) + "／床から" + m(SkillMath.rideCeiling(t)) + "まで／毎秒 約" + m(Math.round(SkillMath.rideSpeed(t) * 200) / 10.0)};
				case 1 -> new String[] {"頭の上に目付け凧を揚げる。凧から見えている人形に印が付き、壁の向こうでも光って見え、受ける傷が増える。仲間にも効く。揚げられるのは1つ。",
					"広間に入ったら、まず一つ。", "半径" + m(SkillMath.eyeRadius(t)) + "／" + sec(SkillMath.eyeTicks(t)) + "／受ける傷+" + pct(SkillMath.eyeRate(t, false)) + "（親方は+" + pct(SkillMath.eyeRate(t, true)) + "）"};
				case 2 -> new String[] {"照準の先の人形を糸で引っかけ、自分のまわりを振り回してから、照準の先へ投げる。ぶつかった人形にも傷を与え、盾も崩す。班長と親方は重いので、凧が続けて切りつける。",
					"囲まれた時に、1体を武器にする。", "届く距離" + m(SkillMath.fightRange(t)) + "／振り回す" + sec(SkillMath.fightSpin(t)) + "、輪の半径" + m(SkillMath.fightRadius(t)) + "／ぶつけた相手" + n(t.hit(CraftMath.FIGHT_BUMP)) + "／投げて当てて" + n(t.hit(CraftMath.FIGHT_SLAM))
						+ "／班長と親方には" + Guide.hit(t, CraftMath.FIGHT_SLASH) + "を" + SkillMath.fightSlashes(t) + "回"};
				default -> new String[] {SkillMath.stormKites(t) + "枚の凧が輪になって揚がり、1枚ずつ人形へ突っ込んで爆ぜる。凧から見える人形を、近い順に分け合って狙う。箱も壊す。",
					"数の多い大掃除に。", "範囲" + m(SkillMath.stormRadius(t)) + "／1枚" + Guide.hit(t, CraftMath.STORM_DAMAGE) + "／爆風" + m(SkillMath.stormBlast(t)) + "／1体に3枚まで（親方は4枚）／音18m"};
			};
			default -> switch (i) {
				case 0 -> new String[] {"獅子頭で踏み込んで噛む。前の3体までに当たり、盾も崩す。噛めれば体力が戻る。箱も壊せる。",
					"減った体力を、前に出て取り返す。", "間合い" + m(SkillMath.biteReach(t)) + "／踏み込み 約2m／威力" + Guide.hit(t, CraftMath.BITE_DAMAGE) + "／体力" + n(SkillMath.biteHeal(t, false)) + "回復（親方からは" + n(SkillMath.biteHeal(t, true)) + "。ハート1つは2）"
						+ Guide.extra(SkillMath.biteDaze(t) >= 5, "噛まれた人形は" + sec(SkillMath.biteDaze(t)) + "ふらつく")};
				case 1 -> new String[] {"頭を振って構える。正面から来た人形の攻撃は、体当たりも矢も親方の技も通さず、出した相手へ傷を返してふらつかせる。構えている間は足が遅い。道具の範囲を広げるほど受けられる向きが広がり、広げきれば背中まで守る。",
					"大振りや矢に合わせて。仲間の盾にもなる。", sec(SkillMath.shakeTicks(t)) + "／正面" + n(SkillMath.shakeAngle(t) * 2) + "度／返す威力" + Guide.hit(t, CraftMath.SHAKE_DAMAGE) + "（同じ相手には1秒に1回）／ふらつく1.5秒（親方はふらつかない）／移動-30%"};
				case 2 -> new String[] {"咆えて、まわりの見える人形をすくませる。動けず、出しかけた攻撃もやめる。親方は動きが鈍る。大きな音が鳴る。近くに人形がいないと不発。",
					"いっせいに襲われる寸前に。", "半径" + m(SkillMath.roarRadius(t)) + "／" + sec(SkillMath.roarTicks(t)) + "（班長は" + sec(CraftMath.holdTicks(SkillMath.roarTicks(t), true, false)) + "、親方は" + sec(CraftMath.holdTicks(SkillMath.roarTicks(t), false, true)) + "）／音24m"
						+ Guide.extra(t.power() > 1.005, "すくんだ人形が受ける傷+" + pct(SkillMath.frail(t, 0.25, false) - 1))};
				default -> new String[] {"赤い毛の獅子がもう一頭現れ、近くの人形へ次々に噛みつく。その間は自分の受ける傷が減り、足が速くなる。最後は長い毛を振り回し、まわりをまとめて薙ぐ。",
					"親方のひざをついた時や、囲みを割る時に。", sec(SkillMath.twinTicks(t)) + "／0.8秒ごとに威力" + n(t.hit(CraftMath.TWIN_DAMAGE)) + "／探す範囲" + m(SkillMath.twinRange(t)) + "／最後は半径" + m(SkillMath.whirlRadius(t)) + "・威力" + n(t.hit(CraftMath.WHIRL_DAMAGE))
						+ "（どちらも親方は" + pct(CraftMath.BOSS_RATE * t.might(true) / t.power()) + "）／被害" + pct(SkillMath.twinWard(t)) + "／移動+15%"};
			};
		};
	}
}
