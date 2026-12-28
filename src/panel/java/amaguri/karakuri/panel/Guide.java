package amaguri.karakuri.panel;

import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/**
 * 手帳の説明文。数値は outfit・move/Tools・weapon の実装と合わせる（対応表は tasks/panel/values.md）。
 * stat は歯車の倍率。
 */
final class Guide {
	private Guide() {}

	static String num(double v) {
		String s = String.format(Locale.ROOT, "%.2f", v);
		return s.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	static String statName(Stat s) {
		return switch (s) {
			case SLIDE_DISTANCE -> "滑る距離";
			case JUMP_HEIGHT -> "大ジャンプの高さ";
			case GLIDE_TIME -> "滑空の時間";
			case NOISE -> "音の届く距離";
			case DETECT_TIME -> "見つかるまでの時間";
			case ESCAPE_TIME -> "逃走戦の時間";
			case MELEE_DAMAGE -> "近接の威力";
			case MELEE_SPEED -> "近接の速さ";
			case SMOKE_TIME -> "煙幕の時間";
			case ENERGY_REGEN -> "からくり力の回復";
			case MOVE_SPEED -> "移動の速さ";
			case TREASURE_VALUE -> "お宝の額";
		};
	}

	/** 道具の {何が起きるか, 使いどころ, 数値}。 */
	static String[] skill(Outfit o, int i, ToDoubleFunction<Stat> stat) {
		return switch (o) {
			case NOVICE -> switch (i) {
				case 0 -> new String[] {"足元に煙を張る。煙の中にいる怪盗は人形の目に映らない。足音は聞かれる。",
					"見つかりかけた時や、追われて姿を消したい時に。",
					"半径4m／" + num(Math.round(120 * stat.applyAsDouble(Stat.SMOKE_TIME)) / 20.0) + "秒"};
				case 1 -> new String[] {"足元におとりを立てる。近くの人形はおとりへ歩いて行く。立てられるのは1体で、置き直すと前の物は消える。",
					"見張りの背中をこちらに向けさせる。背後からの近接につなぐ。",
					"引き寄せ12m／8秒"};
				case 2 -> new String[] {"照準の先の壁や床へ糸を掛けて飛ぶ。当たる物が無ければ不発。",
					"高い足場へ上がる、間合いを一気に離す。",
					"届く距離24m／使った後2.5秒は落下の傷なし"};
				default -> new String[] {"使った場所に時の淀みを作る。中の人形は足が遅くなり、跳びかかりや撃つ動きも約3分の1の速さになる。飛び道具も遅くなる。",
					"囲まれた時や、親方の大技をかわす時に。",
					"半径8m／5秒／移動の速さ30%"};
			};
			case FIREWORK -> switch (i) {
				case 0 -> new String[] {"火の玉を放り投げる。壁か人形に当たると爆ぜ、まわりの人形と箱を巻き込む。盾も崩せる。",
					"固まった人形や盾持ちに。", "威力12／爆風3m／音16m"};
				case 1 -> new String[] {"5匹のねずみ花火が近くの人形を追い回して弾ける。24m以内に人形がいないと不発。",
					"物陰に隠れたまま数を減らす。", "1匹8／8秒で消える／探す範囲24m／音12m"};
				case 2 -> new String[] {"向いている方へ駆け抜ける。少し後、通った跡が順に爆ぜる。同じ人形には1回の道で1度だけ当たる。",
					"囲みを抜けながら追手を焼く。", "進む距離 最大8m／威力12／爆風2m／音16m"};
				default -> new String[] {"力をためて大玉を打ち上げる。花が開くと、まわりの人形すべてに壁越しでも当たる。大きな音が鳴る。",
					"群れに囲まれた大掃除の切り札。", "ため1.2秒／半径12m／威力40／音32m"};
			};
			case CARPENTER -> switch (i) {
				case 0 -> new String[] {"2m先に屏風の壁を組む。人形の足と目と飛び道具を止める。怪盗は通り抜けられる。ぶつかられると削れて壊れる。置けるのは1枚。",
					"追手を足止めする、守る物の前をふさぐ。", "幅5m×高さ3m／10秒／耐久60"};
				case 1 -> new String[] {"足元にまきびしを撒く。踏んだ人形は遅くなり、じわじわ傷む。撒いた人は気づかれない。",
					"通り道や大時計のまわりに仕掛ける。", "半径4m／12秒／移動の速さ40%／毎秒2"};
				case 2 -> new String[] {"足元に太鼓を置く。一定の間隔で鳴り、近くの人形を押し返す。傷は与えない。重い人形は動きにくい。",
					"時計まわしの防衛、狭い戸口の番。", "半径5m／2秒ごと／約3m押す／15秒"};
				default -> new String[] {"大黒柱を立てる。柱のまわりの怪盗は人形からの傷が半分になり、少しずつ治る。",
					"仲間と踏みとどまる時に。", "半径6m／10秒／被害50%／毎秒ハート半分回復"};
			};
			case SHADOW -> switch (i) {
				case 0 -> new String[] {"照準の先に見えている床の上へ、音もなく移る。壁や天井は選べない。",
					"見張りの背後を取る、段差の上へ上がる。", "届く距離16m"};
				case 1 -> new String[] {"近くの人形の輪郭が光り、壁の向こうでも見える。仲間にも見える。人形がいないと不発。",
					"部屋へ入る前の下見に。", "半径24m／6秒"};
				case 2 -> new String[] {"照準の先の人形1体の影を床に縫う。動けず、攻撃もできない。",
					"厄介な1体を止めて、背後から仕留める。", "届く距離24m／6秒（親方は1.5秒、動きが3割の速さになる）"};
				default -> new String[] {"まわりの仲間全員が人形の目から消え、体も透ける。攻撃した人だけ解ける。",
					"発見されかけた仲間をまとめて逃がす。", "半径12m／6秒"};
			};
			case CANDY, KITE, LION -> GuideA.skill(o, i, stat);
			case INK, STAGE -> GuideB.skill(o, i, stat);
			case CLOCKMAKER -> switch (i) {
				case 0 -> new String[] {"照準の先の人形のネジを緩める。受ける傷が増え、重ねがけでさらに脆くなる。掛け直すと時間も戻る。",
					"親方や班長など、固い相手に。", "届く距離24m／8秒／1回で+15%、最大3回で+45%"};
				case 1 -> new String[] {"3秒前にいた場所と体力へ戻る。体力は3秒前の値になるので、回復の直後は減ることもある。戻り先がふさがっていれば不発。",
					"大きな傷を受けた直後に。", "3秒前へ"};
				case 2 -> new String[] {"自分のぜんまいを早く回し、攻撃と足が速くなる。",
					"一気に畳みかける時、急いで運ぶ時に。", "6秒／攻撃の速さ+40%／移動+20%"};
				default -> new String[] {"力をためて、正面の人形1体に渾身の一撃。使う時に正面の近くに人形が必要。ためた後に誰もいなければ力は戻る。",
					"ゆるみネジを3回掛けた親方へ。", "ため1.5秒／届く距離5m／威力120"};
			};
		};
	}

	static int pellets(Weapon w) {
		return w == Weapon.TOORIAME ? 8 : 1;
	}

	/** 歯車込みの1発（1振り）の威力。 */
	static double damage(Weapon w, ToDoubleFunction<Stat> stat) {
		return w.slot == Weapon.Slot.MELEE ? w.damage * stat.applyAsDouble(Stat.MELEE_DAMAGE) : w.damage;
	}

	/** 次に撃てる・振れるまでの tick（weapon の meleeInterval と同じ丸め）。 */
	static int interval(Weapon w, ToDoubleFunction<Stat> stat) {
		if (w.slot != Weapon.Slot.MELEE) return w.interval;
		return Math.max(2, (int) Math.round(w.interval / stat.applyAsDouble(Stat.MELEE_SPEED)));
	}

	static String ammo(Weapon w) {
		return w == Weapon.ICHIBAN ? "玉1つ。投げると手に戻る" : w.mag == 0 ? "弾を使わない" : w.mag + "発／装填" + num(w.reload / 20.0) + "秒";
	}

	/** 特別な攻撃。{見出し, 中身} の並び。 */
	static String[][] specials(Weapon w, ToDoubleFunction<Stat> stat) {
		if (w.slot == Weapon.Slot.MELEE) {
			double base = damage(w, stat);
			String[][] own = StrikeGuide.specials(w, base);
			if (own != null) return own;
			double arc = switch (w) {
				case TACHIKIRI -> 120;
				case FURIKO -> 360;
				case KAZEKIRI -> 100;
				default -> 90;
			};
			return new String[][] {
				{"連撃", "続けて振ると3段。威力 " + num(base) + "→" + num(base * 1.1) + "→" + num(base * 1.5)
					+ "。振る幅" + num(arc) + "度、間合い" + num(w.range) + "m。届かない相手には2mまで吸い付く。"},
				{"ため", "攻撃を0.6秒押して離す。威力" + num(base * 2) + "、幅" + num(Math.min(360, arc + 60))
					+ "度、間合い" + num(w.range + 0.8) + "m。盾を崩せる。振った後の隙は長い。"},
				{"滑り", "滑りながら振る。威力" + num(base * 1.25) + "、幅" + num(Math.max(arc, 140))
					+ "度、間合い" + num(w.range + 0.5) + "m。さらに2mほど踏み込む。"},
				{"空中", "落ちながら振る。威力" + num(base * 1.3) + "、ぐるり360度、間合い" + num(w.range + 0.6) + "m。"}};
		}
		if (w == Weapon.ENRAI) {
			return new String[][] {
				{"ため", "押してためて離すと撃つ。1秒で最大の威力45。短いほど弱い。最大ためは盾を崩せる。"},
				{"覗き", "構える操作で遠くを大きく覗く。"},
				{"滑り・空中", "滑りや空中からも撃てる。威力は変わらない。"}};
		}
		String own = switch (w) {
			case SAMIDARE -> "押し続ける間、撃ち続ける。";
			case TAIRIN -> "着弾点の爆風3.5m。端ほど弱く40%まで。盾を崩せる。";
			case TOORIAME -> "しゃがんで持つと傘が開き、正面120度からの被害が半分。";
			case MAWARI -> "当てた後、8m以内の次の人形へ跳ね、合わせて3体まで。";
			case NEMURI -> "当てた人形は3秒、速さ30%。まだ見つかっていなければ、撃っても居場所がばれない。";
			case YOBISUZU -> "着いた床で6秒鳴り、12m以内の人形を呼ぶ。最後に半径3mで弾けて威力16、盾も崩せる。鈴は1つ。";
			case RYUTO -> "押し続ける間、水の帯が出る。人形を押し流し、5回続けて当てると2秒ずぶ濡れ（速さ30%）。濡れた人形には火がつかない。重い人形は動きにくく、親方は押せない（濡れると動きが75%の速さ）。";
			case KENKA -> "落ちた床を5秒走り、壁と人形で跳ね返る。7m以内の人形へ寄り、合わせて4回まで当たる。同じ人形には2回までで、2回目の威力は半分。回せるのは4つまで。";
			case KUMODE -> "当てた人形と、6m以内のもう1体を糸でつなぐ。続けて当てると12m以内で5体までつながる。つながった人形は、だれが与えた傷でも40%（親方は20%）を分け合う。8秒、当てるたびに延びる。";
			case SOMATO -> "押し続ける間、光の帯が出る。同じ人形に当て続けると、威力が1.2から3秒で3.9まで上がる。外すか、別の人形に移ると最初から。";
			case ORIZURU -> "照準から35度以内の人形を追って曲がる。相手が先に倒れたら、近くの次へ向かう。";
			case ICHIBAN -> "玉は14mまで飛び、糸で戻る。照準の右の輪が重なり金色になった時に攻撃を押すと受け止め、すぐ投げ直す。威力は1回で1.25倍、2回で1.5倍、3回からは人形を貫く。早すぎると外して最初から。";
			case HINOKO -> "押し続ける間、7m先まで炎をまき、前の人形すべてに当たる。火のついた人形は4秒（親方は2秒）、毎秒2の傷。2m以内の人形へ2回まで燃え移る。";
			case FUKUWA -> "押し続ける間、豆を撃つ。貼る時は威力1で、まだ見つかっていなければ居場所がばれない。装填を押すと、貼った豆が全部弾けて1粒4、2m以内の隣の人形には半分。壁や床の豆は2m以内にそのまま4。1体に12粒、全部で24粒、15秒まで。9粒以上を1体で弾くと盾を崩せる。";
			default -> "軽く、押すたびに1発。";
		};
		return new String[][] {{"持ち味", own}, {"滑り・空中", "滑りや空中からも撃てる。威力は変わらない。"}};
	}
}
