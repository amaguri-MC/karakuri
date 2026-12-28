package amaguri.karakuri.view;

import java.util.Map;

/** 墨師と奈落番の道具の動作（MC非依存）。番号は MoveMath.skillClip、長さは skillTicks。右手は武器を持ったまま。 */
final class InkStageClips {
	private static final int INK = 8, STAGE = 9;

	private InkStageClips() {}

	static void add(Map<String, Clip> all) {
		// 墨潜り: 伸び上がって両手をそろえ、頭から折れて墨へ飛び込む
		all.put(key(INK, 0), Clip.upper("""
			0 TORSO 0 0 0
			0.28 TORSO -22 0 0 O
			0.62 TORSO 74 0 0 I
			0.86 TORSO 70 0 0
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.28 LARM -170 -8 -14 O
			0.62 LARM -150 10 2 I
			0.86 LARM -140 10 0
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.28 LELBOW -34 0 0
			0.86 LELBOW -34 0 0
			1 LELBOW -20 0 0
			0 RARM -20 0 6
			0.28 RARM -166 8 14 O
			0.62 RARM -148 -10 -2 I
			0.86 RARM -138 -10 0
			1 RARM -20 0 6
			0 WRIST 40 0 0
			0.28 WRIST -20 0 0
			0.62 WRIST 0 0 0
			1 WRIST 40 0 0
			0.28 RLEG 0 0 3
			0.62 RLEG -52 0 6 I
			0.86 RLEG -50 0 6
			1 RLEG 0 0 3
			0.28 LLEG 0 0 -3
			0.62 LLEG -40 0 -6 I
			0.86 LLEG -38 0 -6
			1 LLEG 0 0 -3
			0.28 RKNEE 0 0 0
			0.62 RKNEE 96 0 0 I
			0.86 RKNEE 92 0 0
			1 RKNEE 7 0 0
			0.28 LKNEE 0 0 0
			0.62 LKNEE 88 0 0 I
			0.86 LKNEE 84 0 0
			1 LKNEE 7 0 0
			"""));
		// 筆の獣: 腰を落とし、左手で大きく「背から尾へ」の一筆。最後に尾をはね上げる
		all.put(key(INK, 1), Clip.upper("""
			0 TORSO 0 0 0
			0.18 TORSO 20 -44 0 O
			0.42 TORSO 30 6 0
			0.62 TORSO 26 44 0
			0.8 TORSO -12 58 0 I
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.18 LARM -74 58 0 O
			0.42 LARM -38 0 -10
			0.62 LARM -50 -34 -34
			0.8 LARM -146 -20 -62 I
			0.9 LARM -150 -20 -66
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.18 LELBOW 60 0 0 O
			0.42 LELBOW -10 0 0
			0.62 LELBOW 14 0 0
			0.8 LELBOW -34 0 0 I
			1 LELBOW -20 0 0
			0.18 RLEG -38 0 12 O
			0.62 RLEG -40 0 14
			0.8 RLEG -8 0 8
			1 RLEG 0 0 3
			0.18 LLEG 30 0 -12 O
			0.62 LLEG 32 0 -12
			0.8 LLEG 12 0 -8
			1 LLEG 0 0 -3
			0.18 RKNEE 70 0 0 O
			0.62 RKNEE 72 0 0
			0.8 RKNEE 16 0 0
			1 RKNEE 7 0 0
			0.18 LKNEE 58 0 0 O
			0.62 LKNEE 60 0 0
			0.8 LKNEE 10 0 0
			1 LKNEE 7 0 0
			"""));
		// 塗りつぶし: 体を背まで絞り、裏手で横一文字に墨を払い飛ばす
		all.put(key(INK, 2), Clip.upper("""
			0 TORSO 0 0 0
			0.24 TORSO 12 66 0 O
			0.4 TORSO 10 62 0
			0.6 TORSO 6 -52 0 I
			0.8 TORSO 4 -58 0
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.24 LARM -84 74 0 O
			0.4 LARM -82 76 0
			0.6 LARM -92 -30 0 I
			0.8 LARM -96 -58 0
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.24 LELBOW 84 0 0 O
			0.4 LELBOW 88 0 0
			0.6 LELBOW -34 0 0 I
			0.8 LELBOW -34 0 0
			1 LELBOW -20 0 0
			0.24 RLEG 18 0 8 O
			0.6 RLEG -34 0 8 I
			0.8 RLEG -32 0 8
			1 RLEG 0 0 3
			0.24 LLEG -20 0 -8 O
			0.6 LLEG 28 0 -8 I
			0.8 LLEG 26 0 -8
			1 LLEG 0 0 -3
			0.6 RKNEE 44 0 0 I
			0.8 RKNEE 42 0 0
			1 RKNEE 7 0 0
			0.24 LKNEE 40 0 0 O
			0.6 LKNEE 8 0 0 I
			1 LKNEE 7 0 0
			"""));
		// 昇り龍: 床すれすれから筆を引きずり、体ごと振り抜いて天を突く
		all.put(key(INK, 3), Clip.upper("""
			0 TORSO 0 0 0
			0.3 TORSO 52 -38 0 O
			0.5 TORSO 46 -10 0
			0.72 TORSO -24 34 0 I
			0.9 TORSO -26 36 0
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.3 LARM 34 0 -40 O
			0.5 LARM -50 0 -20
			0.72 LARM -176 -8 -10 I
			0.9 LARM -180 -8 -8
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.3 LELBOW -34 0 0
			0.5 LELBOW 20 0 0
			0.72 LELBOW -34 0 0 I
			1 LELBOW -20 0 0
			0 RARM -20 0 6
			0.3 RARM 26 0 34 O
			0.5 RARM -10 0 30
			0.72 RARM 34 0 56 I
			0.9 RARM 36 0 58
			1 RARM -20 0 6
			0 WRIST 40 0 0
			0.72 WRIST 10 0 0
			1 WRIST 40 0 0
			0.3 RLEG -66 0 10 O
			0.5 RLEG -60 0 10
			0.72 RLEG -6 0 6 I
			1 RLEG 0 0 3
			0.3 LLEG 40 0 -10 O
			0.5 LLEG 38 0 -10
			0.72 LLEG 26 0 -6 I
			1 LLEG 0 0 -3
			0.3 RKNEE 104 0 0 O
			0.5 RKNEE 96 0 0
			0.72 RKNEE 4 0 0 I
			1 RKNEE 7 0 0
			0.3 LKNEE 66 0 0 O
			0.5 LKNEE 58 0 0
			0.72 LKNEE 30 0 0 I
			1 LKNEE 7 0 0
			"""));
		// せり上がり: 片足で床を踏み、両の手のひらで重い物を持ち上げる
		all.put(key(STAGE, 0), Clip.upper("""
			0 TORSO 0 0 0
			0.22 TORSO -8 0 0 O
			0.38 TORSO 36 0 0 I
			0.8 TORSO -14 0 0
			0.9 TORSO -14 0 0
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.22 LARM -30 0 -20
			0.38 LARM -24 0 -30 I
			0.8 LARM -112 0 -44
			0.9 LARM -114 0 -46
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.38 LELBOW 66 0 0
			0.8 LELBOW 74 0 0
			1 LELBOW -20 0 0
			0 RARM -20 0 6
			0.38 RARM -24 0 30 I
			0.8 RARM -112 0 44
			0.9 RARM -114 0 46
			1 RARM -20 0 6
			0 RELBOW 0 0 0
			0.38 RELBOW 60 0 0
			0.8 RELBOW 70 0 0
			1 RELBOW 0 0 0
			0 WRIST 40 0 0
			0.8 WRIST 84 0 0
			1 WRIST 40 0 0
			0.22 RLEG -86 0 6 O
			0.38 RLEG -34 0 14 I
			0.8 RLEG -6 0 10
			1 RLEG 0 0 3
			0.38 LLEG -14 0 -14
			0.8 LLEG 0 0 -10
			1 LLEG 0 0 -3
			0.22 RKNEE 100 0 0 O
			0.38 RKNEE 52 0 0 I
			0.8 RKNEE 8 0 0
			1 RKNEE 7 0 0
			0.22 LKNEE 6 0 0
			0.38 LKNEE 52 0 0 I
			0.8 LKNEE 8 0 0
			1 LKNEE 7 0 0
			"""));
		// 奈落落とし: 頭の上の引き綱をつかみ、体の重みで一気に引き下ろす
		all.put(key(STAGE, 1), Clip.upper("""
			0 TORSO 0 0 0
			0.26 TORSO -10 24 -10 O
			0.38 TORSO -12 26 -12
			0.58 TORSO 40 -26 8 I
			0.82 TORSO 38 -26 8
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.26 LARM -178 0 -4 O
			0.38 LARM -180 0 -4
			0.58 LARM -28 20 0 I
			0.82 LARM -24 20 0
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.26 LELBOW -34 0 0 O
			0.38 LELBOW -34 0 0
			0.58 LELBOW 86 0 0 I
			0.82 LELBOW 84 0 0
			1 LELBOW -20 0 0
			0.26 RLEG 0 0 4
			0.58 RLEG -30 0 16 I
			0.82 RLEG -30 0 16
			1 RLEG 0 0 3
			0.26 LLEG 0 0 -4
			0.58 LLEG -30 0 -16 I
			0.82 LLEG -30 0 -16
			1 LLEG 0 0 -3
			0.26 RKNEE 0 0 0
			0.58 RKNEE 84 0 0 I
			0.82 RKNEE 82 0 0
			1 RKNEE 7 0 0
			0.26 LKNEE 0 0 0
			0.58 LKNEE 84 0 0 I
			0.82 LKNEE 82 0 0
			1 LKNEE 7 0 0
			"""));
		// どんでん返し: 腕を胸で組んで沈み、背中で戸を押すように体ごと裏返る
		all.put(key(STAGE, 2), Clip.upper("""
			0 TORSO 0 0 0
			0.24 TORSO 16 40 0 O
			0.5 TORSO -10 -70 0 I
			0.76 TORSO -8 -66 0
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.24 LARM -66 60 0 O
			0.5 LARM -86 -10 -78 I
			0.76 LARM -84 -8 -80
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.24 LELBOW 100 0 0 O
			0.5 LELBOW -30 0 0 I
			1 LELBOW -20 0 0
			0 RARM -20 0 6
			0.24 RARM -60 -44 0 O
			0.5 RARM -40 0 40 I
			0.76 RARM -38 0 42
			1 RARM -20 0 6
			0 WRIST 40 0 0
			0.24 WRIST 100 0 0
			1 WRIST 40 0 0
			0.24 RLEG -24 0 4 O
			0.5 RLEG 10 0 16 I
			1 RLEG 0 0 3
			0.24 LLEG -20 0 -4 O
			0.5 LLEG -26 0 -10 I
			1 LLEG 0 0 -3
			0.24 RKNEE 60 0 0 O
			0.5 RKNEE 10 0 0 I
			1 RKNEE 7 0 0
			0.24 LKNEE 60 0 0 O
			0.5 LKNEE 34 0 0 I
			1 LKNEE 7 0 0
			"""));
		// 大詰め: 左右へ大きく腕を張り、幕をたぐって胸の前で打ち合わせる。最後に首を回して見得を切る
		all.put(key(STAGE, 3), Clip.upper("""
			0 TORSO 0 0 0
			0.3 TORSO -18 0 0 O
			0.56 TORSO 22 0 0 I
			0.76 TORSO 6 -28 0
			0.92 TORSO 6 -30 0
			1 TORSO 0 0 0
			0 LARM 0 0 -5
			0.3 LARM -92 0 -88 O
			0.56 LARM -88 34 0 I
			0.76 LARM -110 -10 -70
			0.92 LARM -112 -10 -72
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.3 LELBOW -34 0 0
			0.56 LELBOW 10 0 0 I
			0.76 LELBOW 50 0 0
			1 LELBOW -20 0 0
			0 RARM -20 0 6
			0.3 RARM -92 0 88 O
			0.56 RARM -86 -34 0 I
			0.76 RARM -30 0 40
			0.92 RARM -30 0 42
			1 RARM -20 0 6
			0 WRIST 40 0 0
			0.3 WRIST 60 0 0
			0.56 WRIST 90 0 0
			1 WRIST 40 0 0
			0.56 HEAD 10 0 0
			0.68 HEAD -10 34 14
			0.78 HEAD 0 -34 -8 I
			0.92 HEAD 0 -34 -8
			1 HEAD 0 0 0
			0.3 RLEG 0 0 10
			0.56 RLEG -44 0 20 I
			0.92 RLEG -42 0 20
			1 RLEG 0 0 3
			0.3 LLEG 0 0 -10
			0.56 LLEG 26 0 -18 I
			0.92 LLEG 24 0 -18
			1 LLEG 0 0 -3
			0.3 RKNEE 6 0 0
			0.56 RKNEE 72 0 0 I
			0.92 RKNEE 70 0 0
			1 RKNEE 7 0 0
			0.3 LKNEE 6 0 0
			0.56 LKNEE 22 0 0 I
			1 LKNEE 7 0 0
			"""));
	}

	private static String key(int outfit, int skill) {
		return "SKILL_" + (outfit * 10 + skill);
	}
}
