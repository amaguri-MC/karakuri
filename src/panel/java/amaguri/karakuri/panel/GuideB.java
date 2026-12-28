package amaguri.karakuri.panel;

import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.outfit.InkMath;
import java.util.function.ToDoubleFunction;

/** 墨師と奈落番の道具の説明。数値は InkMath（実際に使う値）から作る。 */
final class GuideB {
	private GuideB() {}

	private static String sec(int ticks) {
		return Guide.num(ticks / 20.0) + "秒";
	}

	private static String m(double v) {
		return Guide.num(v) + "m";
	}

	/** 道具の {何が起きるか, 使いどころ, 数値}。 */
	static String[] skill(Outfit o, int i, ToDoubleFunction<Stat> stat) {
		return o == Outfit.INK ? switch (i) {
			case 0 -> new String[] {"足元の墨に潜り、人形の目から消えて足音もなく速く進む。段差も1段なら越える。跳ぶ・攻撃する・傷を受けるか、もう一度使うと浮き上がり、しぶきでそばの人形の目をふさぐ。",
				"見張りの足元を抜けて、背中で浮き上がる。そのまま不意打ちへ。",
				sec(InkMath.DIVE_TICKS) + "／速さ+" + Guide.num((InkMath.DIVE_SPEED - 1) * 100) + "%／しぶき" + m(InkMath.SURFACE_RADIUS) + "、" + sec(InkMath.SURFACE_BLIND)};
			case 1 -> new String[] {"墨の犬を描く。近くの人形を追って噛みつき、噛まれた人形は足が鈍る。描いた人は気づかれないが、噛まれた人形は怪しむ。近くに人形がいないと不発。",
				"戦いの手数を増やす、追手の足を止める。",
				"探す範囲" + m(InkMath.HOUND_RANGE) + "／" + sec(InkMath.HOUND_TICKS) + "／" + sec(InkMath.HOUND_BITE_EVERY) + "ごとに" + Guide.num(InkMath.HOUND_BITE) + "／移動の速さ"
					+ Guide.num(InkMath.HOUND_SLOW * 100) + "%（親方は65%）"};
			case 2 -> new String[] {"墨つぶてを投げ、当たった所のまわりの人形の目をふさぐ。見えない人形は追うのも撃つのもやめ、警報盤へ走る人形も立ち往生する。音は聞こえる。傷は与えない。",
				"見つかりかけた時に。目をふさいだ人形は、背後から仕留められる。",
				"広がり" + m(InkMath.SPLASH_RADIUS) + "／" + sec(InkMath.BLIND_TICKS) + "（班長は半分。親方は" + sec(InkMath.blindTicks(InkMath.BLIND_TICKS, true, false)) + "だけ鈍る）"};
			default -> new String[] {"筆をため、照準の先へ墨の龍を放つ。通り道の人形と箱をまとめて貫き、突き当たりから天井へ昇る。残った人形も少しの間、目がふさがる。壁は抜けない。大きな音が鳴る。",
				"廊下に並んだ追手や、親方の正面に。",
				"ため" + sec(InkMath.DRAGON_DRAW) + "／長さ" + m(InkMath.DRAGON_RANGE) + "、太さ" + m(InkMath.DRAGON_WIDTH * 2) + "／威力" + Guide.num(InkMath.DRAGON_DAMAGE) + "／音" + m(InkMath.DRAGON_NOISE)};
		} : switch (i) {
			case 0 -> new String[] {"照準の先の床か足元から、舞台の床がせり上がる。上にいる者は跳ね上げられ、人形は傷む。上がった床は足場にも、人形の足と目と矢を止める壁にもなる。扉口や設備のそばでは使えない。出せるのは1つ。",
				"高い所へ上がる、追手との間をふさぐ。",
				"届く距離" + m(InkMath.RISER_RANGE) + "／幅3m、高さ" + m(InkMath.RISER_HEIGHT) + "（天井が低いと低くなる）／" + sec(InkMath.RISER_TICKS) + "／威力" + Guide.num(InkMath.RISER_DAMAGE)};
			case 1 -> new String[] {"照準の先に落とし戸を仕掛ける。人形が乗ると開き、上にいる全部を飲み込む。耐えた人形は放り上げられて足が鈍る。親方は落ちないが傷は負う。仕掛けた人は気づかれない。",
				"真下を狙って1体を消す、通り道に置いて待つ。",
				"届く距離" + m(InkMath.PIT_RANGE) + "／広さ" + m(InkMath.PIT_RADIUS * 2) + "／待つ時間" + sec(InkMath.PIT_TICKS) + "／威力" + Guide.num(InkMath.PIT_DAMAGE) + "（親方は" + Guide.num(InkMath.PIT_BOSS) + "）"};
			case 2 -> new String[] {"照準の先の人形と場所を入れ替わる。人形はこちらを見失い、背を向けて、その場の見張りになる。親方とは入れ替われない。間に合わなければ力は戻る。",
				"見張りの後ろの通路へ抜ける、囲みから出る、背中を取る。",
				"届く距離" + m(InkMath.SWAP_RANGE) + "／" + sec(InkMath.SWAP_AT) + "後に入れ替わる"};
			default -> new String[] {"まわりを幕が閉ざす。閉じている間、中の人形は足が鈍る。幕が開くと、中の人形が全員傷を受けて崩れ落ちる。壁の向こうには効かない。大きな音が鳴る。",
				"集めてから幕を引き、開いた所を仲間と一斉に。",
				"ため" + sec(InkMath.FINALE_OPEN) + "／半径" + m(InkMath.FINALE_RADIUS) + "／威力" + Guide.num(InkMath.FINALE_DAMAGE) + "／崩れる1.5秒（独楽人形は2秒。親方は崩れず3秒鈍る）／音" + m(InkMath.FINALE_NOISE)};
		};
	}
}
