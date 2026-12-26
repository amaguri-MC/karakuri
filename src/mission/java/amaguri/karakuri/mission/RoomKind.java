package amaguri.karakuri.mission;

import java.util.ArrayList;
import java.util.List;

/** 部屋の型。w・d・h は 8 ブロック単位。doors は「辺+番号:階」（省略時は1階）。 */
public enum RoomKind {
	ENTRANCE("大玄関", Wing.GUEST, 3, 3, 2, "E0 E1 W0 W1 S0 S2 E2:1 W2:1 S1:1"),
	BALLROOM("舞踏の大広間", Wing.GUEST, 5, 4, 3, "N2 S2 E1 W1 E2 W2 N1:1 S3:1 E1:1 W2:1"),
	DINING("長卓の食堂", Wing.GUEST, 3, 2, 1, "N0 N2 S0 S2 E0 E1 W0 W1"),
	LOUNGE("暖炉の談話室", Wing.GUEST, 2, 2, 1, "N0 N1 E0 E1 W0 W1"),
	PORTRAIT("肖像の大廊下", Wing.GUEST, 4, 2, 1, "E0 E1 W0 W1 N0 N3 S0 S3"),
	LIBRARY("吹き抜けの書庫", Wing.TOWER, 3, 3, 2, "N1 S1 E1 W1 N0:1 S2:1 E0:1 W2:1"),
	WORKSHOP("歯車の作業場", Wing.ENGINE, 2, 2, 1, "N0 N1 E0 S0 S1 W1"),
	GLASSHOUSE("大温室", Wing.GREEN, 4, 4, 2, "N1 N2 S1 S2 E1 E2 W1 W2 E0:1 W3:1"),
	WATER_GARDEN("睡蓮の水庭", Wing.GREEN, 3, 2, 1, "N0 N2 S0 S2 E0 W1"),
	NURSERY("苗床の部屋", Wing.GREEN, 2, 2, 1, "N0 S1 E0 W1 E1 W0"),
	GREAT_GEAR("大歯車の間", Wing.ENGINE, 4, 4, 3, "N0 N3 S0 S3 E0 E3 W0 W3 N1:1 S2:1 E2:1 W1:1"),
	BOILER("蒸気がまの部屋", Wing.ENGINE, 3, 2, 2, "N0 N2 S1 E1 W0 N1:1 S0:1"),
	BELT("送り帯の部屋", Wing.ENGINE, 3, 2, 1, "N0 S2 E0 E1 W0 W1"),
	CLOCK_TOWER("時計塔", Wing.TOWER, 3, 3, 5, "N1 S1 E1 W1 S1:2 N1:2 E1:4 W1:4"),
	DIAL("文字盤の間", Wing.TOWER, 2, 2, 2, "N0 N1 E0 W0 E1 W1"),
	CISTERN("地下の貯水槽", Wing.WATER, 4, 3, 1, "N0 N3 S0 S3 E0 E2 W0 W2"),
	SLUICE("水門の部屋", Wing.WATER, 3, 2, 1, "N0 N2 S0 S2 E0 W0"),
	CELLAR("樽の酒蔵", Wing.WATER, 2, 2, 1, "N0 N1 S0 S1 E0 E1 W0 W1"),
	CHASM("崩れた橋の間", Wing.TOWER, 3, 4, 2, "N0:1 N2:1 S0:1 S2:1 N1 S1 E1 W2"),
	DOLL_STORE("人形の控え蔵", Wing.ENGINE, 2, 3, 1, "N0 N1 S0 S1 E1 W1"),
	COURTYARD("月見の中庭", Wing.GREEN, 3, 3, 1, "N1 S1 E1 W1"),
	VAULT_BEAM("光糸の宝物庫", Wing.VAULT, 2, 3, 1, "N0 N1"),
	VAULT_BELL("眠り鈴の宝物庫", Wing.VAULT, 3, 2, 1, "N0 N1"),
	VAULT_BLADE("刃車の宝物庫", Wing.VAULT, 2, 2, 3, "N0 N1"),
	VAULT_GLOW("影踏みの宝物庫", Wing.VAULT, 3, 2, 1, "N1"),
	BOSS_HALL("親方の間", Wing.ENGINE, 4, 4, 2, "N1 N2");

	enum Wing { GUEST, GREEN, ENGINE, TOWER, WATER, VAULT }

	/** 扉を付けられる場所（部屋の座標）。side は 0=北 1=東 2=南 3=西。 */
	record Socket(int side, int cell, int level) {}

	public final String jaName;
	final Wing wing;
	final int w, d, h;
	final List<Socket> sockets = new ArrayList<>();

	RoomKind(String jaName, Wing wing, int w, int d, int h, String doors) {
		this.jaName = jaName;
		this.wing = wing;
		this.w = w;
		this.d = d;
		this.h = h;
		for (String s : doors.split(" ")) {
			int colon = s.indexOf(':');
			sockets.add(new Socket("NESW".indexOf(s.charAt(0)), s.charAt(1) - '0', colon < 0 ? 0 : s.charAt(colon + 1) - '0'));
		}
	}

	boolean vault() {
		return wing == Wing.VAULT;
	}
}
