package amaguri.karakuri.mission;

import amaguri.karakuri.Stage;
import java.util.ArrayList;
import java.util.List;

/** 部屋の型。w・d・h は 8 ブロック単位。layers は置ける階（1つを選ぶ）。doors は「辺+番号:階」（省略時は1階）。 */
public enum RoomKind {
	// ===== からくり屋敷 =====
	ENTRANCE("大玄関", Wing.GUEST, Use.GATE, 4, 4, 2, "1", "E0 E2 W0 W2 S0 S3 E3:1 W3:1 S2:1"),
	BALLROOM("舞踏の大広間", Wing.GUEST, Use.BIG, 7, 6, 3, "1 2", "N3 S3 E2 W2 E3 W3 N2:1 S4:1 E2:1 W3:1"),
	THEATER("月影の劇場", Wing.GUEST, Use.BIG, 6, 7, 3, "1 2", "N2 N3 E2 W2 N0:1 N5:1"),
	DINING("長卓の食堂", Wing.GUEST, Use.SMALL, 4, 3, 2, "1 2 3", "N0 N3 S0 S3 E0 E2 W0 W2"),
	LOUNGE("暖炉の談話室", Wing.GUEST, Use.SMALL, 3, 3, 2, "1 2 3 4", "N0 N2 E0 E2 W0 W2"),
	PORTRAIT("肖像の大廊下", Wing.GUEST, Use.SMALL, 5, 3, 2, "1 2 3 4", "E0 E2 W0 W2 N0 N4 S0 S4"),
	KITCHEN("大かまどの厨房", Wing.GUEST, Use.SMALL, 4, 3, 2, "1 2", "N0 N3 S2 E0 E2 W0 W2"),
	BATHHOUSE("湯けむりの大浴場", Wing.GREEN, Use.SMALL, 4, 4, 2, "1 2", "N0 N3 S0 S3 E2 W2"),
	LIBRARY("吹き抜けの書庫", Wing.TOWER, Use.BIG, 5, 5, 3, "1 2 3", "N2 S2 E2 W2 N0:1 S4:1 E0:1 W4:1"),
	BOOK_MAZE("図書の迷い路", Wing.TOWER, Use.SMALL, 4, 4, 2, "1 2 3 4", "N0 N3 S0 S3 E2 W2"),
	MUSIC_BOX("大オルゴールの間", Wing.TOWER, Use.SMALL, 4, 4, 2, "1 2 3", "N2 S0 S3 E2 W2"),
	SPECIMEN("からくり標本室", Wing.TOWER, Use.SMALL, 4, 3, 2, "1 2 3 4", "N0 N3 S0 S3 E0 W2"),
	WORKSHOP("歯車の作業場", Wing.ENGINE, Use.BENCH, 3, 3, 2, "1 2 3", "N0 N2 E0 S0 S2 W2"),
	GLASSHOUSE("大温室", Wing.GREEN, Use.BIG, 6, 6, 3, "1", "N2 N3 S2 S3 E2 E3 W2 W3 E0:1 W5:1"),
	WATER_GARDEN("睡蓮の水庭", Wing.GREEN, Use.SMALL, 4, 3, 2, "1 2", "N0 N3 S0 S3 E0 W2"),
	NURSERY("苗床の部屋", Wing.GREEN, Use.SMALL, 3, 3, 2, "1 2 3", "N0 S2 E0 W2 E2 W0"),
	GREAT_GEAR("大歯車の間", Wing.ENGINE, Use.BIG, 6, 6, 3, "1 2", "N0 N5 S0 S5 E0 E5 W0 W5 N2:1 S3:1 E3:1 W2:1"),
	BOILER("蒸気がまの部屋", Wing.ENGINE, Use.SMALL, 4, 3, 2, "0 1", "N0 N3 S2 E2 W0 N2:1 S0:1"),
	BELT("送り帯の部屋", Wing.ENGINE, Use.SMALL, 4, 3, 2, "1 2", "N0 S3 E0 E2 W0 W2"),
	CLOCK_TOWER("時計塔", Wing.TOWER, Use.BIG, 5, 5, 5, "1 2", "N2 S2 E2 W2 S2:2 N2:2 E2:4 W2:4"),
	DIAL("文字盤の間", Wing.TOWER, Use.SMALL, 3, 3, 2, "3 4 5", "N0 N2 E0 W0 E2 W2"),
	CISTERN("地下の貯水槽", Wing.WATER, Use.BIG, 6, 5, 3, "0", "N0 N5 S0 S5 E0 E4 W0 W4"),
	SLUICE("水門の部屋", Wing.WATER, Use.SMALL, 4, 3, 2, "0", "N0 N3 S0 S3 E0 W0"),
	CELLAR("樽の酒蔵", Wing.WATER, Use.SMALL, 3, 3, 2, "0", "N0 N2 S0 S2 E0 E2 W0 W2"),
	WINE_VAULT("地下の大酒蔵", Wing.WATER, Use.SMALL, 5, 4, 2, "0", "N0 N4 S0 S4 E2 W2"),
	CHASM("崩れた橋の間", Wing.TOWER, Use.BIG, 5, 6, 3, "0 1", "N0:1 N4:1 S0:1 S4:1 N2 S2 E2 W3"),
	DOLL_STORE("人形の控え蔵", Wing.ENGINE, Use.SMALL, 3, 4, 2, "1 2 3", "N0 N2 S0 S2 E2 W2"),
	COURTYARD("月見の中庭", Wing.GREEN, Use.SKY, 5, 5, 3, "1", "N2 S2 E2 W2"),
	ROOFTOP("空中庭園", Wing.GREEN, Use.SKY, 6, 5, 3, "3 4", "N2 N3 S2 S3 E2 W2"),
	BOSS_HALL("親方の間", Wing.ENGINE, Use.LAIR, 8, 8, 4, "1 3", "N3 N4"),

	// ===== 火床の鋳造所 =====
	F_GATE("荷さばき場", Wing.FORGE, Use.GATE, 4, 4, 2, "1", "E0 E2 W0 W2 S0 S3 E3:1 W3:1 S2:1"),
	F_RIVER("真鍮の大河", Wing.FORGE, Use.BIG, 7, 6, 3, "0 1", "N2 N4 S2 S4 E0 E5 W0 W5 N3:1 S3:1"),
	F_HAMMER("大槌の鍛造場", Wing.FORGE, Use.BIG, 7, 5, 3, "0 1", "E0 E4 W0 W4 N2 N4 S2 S4 E0:1 W0:1"),
	F_CUPOLA("溶解炉の塔", Wing.FORGE, Use.BIG, 6, 6, 4, "0 1", "N0 N5 S0 S5 E0 E5 W0 W5 N2:1 S3:1 E2:2 W3:2"),
	F_CHIMNEY("大煙突の縦穴", Wing.FORGE, Use.BIG, 5, 5, 6, "0 1", "N2 S2 E2 W2 N2:2 S2:2 E2:4 W2:4"),
	F_CATWALK("高い作業橋", Wing.FORGE, Use.BIG, 7, 5, 3, "0 1 2", "E0 E4 W0 W4 E2:1 W2:1 N0:1 N6:1 S0:1 S6:1"),
	F_CRANE("吊り荷の広場", Wing.FORGE, Use.BIG, 6, 6, 3, "1 2", "N0 N5 S0 S5 E2 W3 N2:1 S3:1"),
	F_SLAG("鉱滓の谷", Wing.FORGE, Use.BIG, 5, 7, 3, "0 1", "N2:1 S2:1 E0:1 W0:1 E6:1 W6:1 E2 W4"),
	F_BELL("釣り鐘の鋳込み場", Wing.FORGE, Use.BIG, 5, 5, 3, "0 1 2 3", "N0 N4 S0 S4 E2 W2"),
	F_MOLD("鋳型の倉", Wing.FORGE, Use.SMALL, 5, 3, 2, "0 1 2 3", "E0 E2 W0 W2 N1:1 S3:1"),
	F_BELT("仕分けの送り帯", Wing.FORGE, Use.SMALL, 5, 4, 2, "1 2 3", "N0 N4 S0 S4 E2 W2"),
	F_COAL("石炭の落とし口", Wing.FORGE, Use.SMALL, 4, 3, 2, "0 1 2 3", "E0 E2 W0 W2 N0 N3"),
	F_QUENCH("焼き入れの水槽", Wing.FORGE, Use.SMALL, 4, 3, 2, "0 1 2 3", "N0 N3 S0 S3 E0 E2 W0 W2"),
	F_FORGE("小鍛冶の長屋", Wing.FORGE, Use.SMALL, 5, 3, 2, "0 1 2 3 4", "E0 E2 W0 W2 N1 N3"),
	F_SAND("砂型ならし場", Wing.FORGE, Use.SMALL, 4, 3, 2, "0 1 2 3", "N0 N3 S0 S3 E0 W2"),
	F_PIPE("配管の迷い路", Wing.FORGE, Use.SMALL, 4, 4, 2, "0 1 2 3 4", "N0 N3 S0 S3 E2 W2"),
	F_OFFICE("帳場の見張り台", Wing.FORGE, Use.SMALL, 3, 3, 2, "1 2 3 4", "N0 N2 E0 E2 W0 W2"),
	F_LOCKER("職人の詰所", Wing.FORGE, Use.SMALL, 3, 3, 2, "0 1 2 3 4", "N0 N2 S0 S2 E0 W2"),
	F_BELLOWS("大ふいごの部屋", Wing.FORGE, Use.SMALL, 4, 3, 2, "0 1 2 3", "N0 N3 S2 E0 W0"),
	F_WORK("型彫りの作業場", Wing.FORGE, Use.BENCH, 3, 3, 2, "0 1 2 3", "N0 N2 E0 S0 S2 W2"),
	F_BOSS("大火床の間", Wing.FORGE, Use.LAIR, 8, 8, 4, "0 1 2", "N3 N4"),

	// ===== 雲上の停車場 =====
	S_GATE("切符の広間", Wing.RAIL, Use.GATE, 4, 4, 2, "2 3", "E0 E2 W0 W2 S0 S3 E3:1 W3:1 S2:1"),
	S_DOME("丸屋根の待合広間", Wing.RAIL, Use.BIG, 7, 7, 4, "2 3", "N2 N4 S2 S4 E2 E4 W2 W4 N3:1 S3:1 E3:1 W3:1"),
	S_PLATFORM("雲見のホーム", Wing.RAIL, Use.SKY, 7, 5, 3, "1", "N0:1 N3:1 N6:1 S2:1 S4:1 E0:1 W0:1 E4:1 W4:1"),
	S_YARD("貨車の操車場", Wing.RAIL, Use.SKY, 6, 7, 3, "1", "N0:1 N5:1 S0:1 S5:1 E2:1 E4:1 W2:1 W4:1"),
	S_BRIDGE("鉄骨の大橋", Wing.RAIL, Use.SKY, 8, 4, 4, "1", "E0:1 E3:1 W0:1 W3:1 N0:1 S7:1"),
	S_TERRACE("風待ちの見晴らし台", Wing.RAIL, Use.SKY, 5, 5, 3, "1", "N2:1 S2:1 E2:1 W2:1"),
	S_TURNTABLE("転車台", Wing.RAIL, Use.SKY, 6, 6, 3, "1", "N2:1 S3:1 E3:1 W2:1"),
	S_SIGNAL("信号塔", Wing.RAIL, Use.BIG, 5, 5, 5, "2 3", "N2 S2 E2 W2 N2:2 S2:2 E2:4 W2:4"),
	S_LIFT("荷物の昇降場", Wing.RAIL, Use.BIG, 5, 6, 4, "2 3", "N0 N4 S0 S4 E2 W3 N2:1 S2:1 E3:2 W2:2"),
	S_MILL("風車の縦穴", Wing.RAIL, Use.BIG, 5, 5, 4, "2 3 4", "N0 S4 E0 W4 N2:2 S2:2"),
	S_SHED("機関車の車庫", Wing.RAIL, Use.BIG, 7, 5, 3, "2 3 4", "E0 E4 W0 W4 N2 N4 S2 S4"),
	S_OVERPASS("跨線の渡り廊下", Wing.RAIL, Use.SMALL, 5, 3, 2, "2 3 4", "E0 W2 N0 S4 E2:1 W0:1"),
	S_SLEEPER("寝台車", Wing.RAIL, Use.SMALL, 5, 2, 2, "2 3 4 5", "E1 W1 N1 S3"),
	S_DINER("食堂車", Wing.RAIL, Use.SMALL, 5, 2, 2, "2 3 4 5", "E1 W1 N3 S1"),
	S_BAGGAGE("荷物預かり所", Wing.RAIL, Use.SMALL, 4, 3, 2, "2 3 4 5", "N0 N3 S0 S3 E0 E2 W0 W2"),
	S_CAFE("駅の喫茶室", Wing.RAIL, Use.SMALL, 4, 3, 2, "2 3 4 5", "N0 N2 E0 E2 W0 W2"),
	S_CONTROL("運行の指令室", Wing.RAIL, Use.SMALL, 4, 4, 2, "3 4 5", "N0 N3 S0 S3 E0 W0"),
	S_MAIL("郵便の仕分け室", Wing.RAIL, Use.SMALL, 4, 3, 2, "2 3 4 5", "N0 N3 S0 S3 E0 W2"),
	S_LAMP("合図灯の倉", Wing.RAIL, Use.SMALL, 3, 3, 2, "2 3 4 5", "N0 N2 S0 S2 E0 W2"),
	S_MASTER("駅長室", Wing.RAIL, Use.SMALL, 3, 3, 2, "2 3 4 5", "N0 N2 E0 E2 W0 W2"),
	S_CLOCK("時刻合わせの間", Wing.RAIL, Use.SMALL, 3, 4, 2, "3 4 5", "N0 N2 S0 S2 E2 W2"),
	S_WORK("車両整備の小部屋", Wing.RAIL, Use.BENCH, 3, 3, 2, "2 3 4", "N0 N2 E0 S0 S2 W2"),
	S_BOSS("扇形の機関庫", Wing.RAIL, Use.LAIR, 8, 8, 4, "2 3 4", "N3 N4"),

	// ===== 密書庫（どの舞台にも出る。内装は舞台ごと） =====
	VAULT_BEAM("光糸の密書庫", Wing.VAULT, Use.VAULT, 3, 4, 2, "0 0 2 3", "N0 N2"),
	VAULT_BELL("眠り鈴の密書庫", Wing.VAULT, Use.VAULT, 4, 3, 2, "0 0 2 3", "N0 N2"),
	VAULT_BLADE("刃車の密書庫", Wing.VAULT, Use.VAULT, 3, 3, 3, "0 1", "N0 N2"),
	VAULT_GLOW("影踏みの密書庫", Wing.VAULT, Use.VAULT, 4, 3, 2, "0 0 2 3", "N2");

	enum Wing { GUEST, GREEN, ENGINE, TOWER, WATER, VAULT, FORGE, RAIL }

	/** GATE=玄関 BENCH=作業台 LAIR=親方の間（この3つは必ず1つ）。SKY=空の下（上の階を空ける）。SMALL は2つまで出る。 */
	enum Use { GATE, BENCH, LAIR, BIG, SKY, SMALL, VAULT }

	/** 扉を付けられる場所（部屋の座標）。side は 0=北 1=東 2=南 3=西。 */
	record Socket(int side, int cell, int level) {}

	public final String jaName;
	final Wing wing;
	final Use use;
	final int w, d, h;
	final int[] layers;
	final List<Socket> sockets = new ArrayList<>();

	RoomKind(String jaName, Wing wing, Use use, int w, int d, int h, String layers, String doors) {
		this.jaName = jaName;
		this.wing = wing;
		this.use = use;
		this.w = w;
		this.d = d;
		this.h = h;
		this.layers = java.util.Arrays.stream(layers.split(" ")).mapToInt(Integer::parseInt).toArray();
		for (String s : doors.split(" ")) {
			int colon = s.indexOf(':');
			sockets.add(new Socket("NESW".indexOf(s.charAt(0)), s.charAt(1) - '0', colon < 0 ? 0 : s.charAt(colon + 1) - '0'));
		}
	}

	boolean vault() {
		return use == Use.VAULT;
	}

	boolean sky() {
		return use == Use.SKY;
	}

	/** その舞台の専用の部屋か（密書庫はどこでも使える）。 */
	boolean in(Stage s) {
		return !vault() && s == switch (wing) {
			case FORGE -> Stage.FOUNDRY;
			case RAIL -> Stage.STATION;
			default -> Stage.MANSION;
		};
	}

	static RoomKind only(Stage s, Use u) {
		for (RoomKind k : values()) if (k.use == u && k.in(s)) return k;
		throw new IllegalStateException(s + " " + u);
	}
}
