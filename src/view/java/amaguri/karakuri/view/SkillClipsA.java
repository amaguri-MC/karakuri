package amaguri.karakuri.view;

import java.util.Map;

/** 飴細工師(5)・凧師(6)・獅子舞(7)の道具の動き。番号は MoveMath.skillClip（傀儡×10＋道具）。右手は武器を持ったまま、左手と体で演じる。 */
final class SkillClipsA {
	private SkillClipsA() {}

	static void add(Map<String, Clip> all) {
		// ===== 飴細工師 =====
		// 練り飴: 胸の前で飴を引き伸ばし、下手から放る
		all.put("SKILL_50", Clip.upper("""
			0 LELBOW 70 0 0
			0.22 LELBOW 86 0 0 O
			0.4 LELBOW 30 0 0
			0.62 LELBOW -40 0 0 I
			1 LELBOW -20 0 0
			0 TORSO 6 10 0
			0.22 TORSO 10 26 0 O
			0.4 TORSO 16 -36 0 I
			0.62 TORSO -8 30 0 I
			0.8 TORSO -6 26 0
			1 TORSO 0 0 0
			0 LARM -50 40 0
			0.22 LARM -78 44 0 O
			0.4 LARM 44 0 -14 I
			0.62 LARM -112 -8 0 I
			0.8 LARM -124 -8 0
			1 LARM 0 0 -5
			"""));
		// 飴の小鳥: 手のひらの飴に息を吹き込み、空へ放す
		all.put("SKILL_51", Clip.upper("""
			0 LELBOW 70 0 0
			0.42 LELBOW 96 0 0 O
			0.6 LELBOW -30 0 0 I
			1 LELBOW -20 0 0
			0 TORSO 0 0 0
			0.28 TORSO -10 -8 0 O
			0.44 TORSO 12 10 0 I
			0.62 TORSO -10 16 0 I
			0.84 TORSO -8 14 0
			1 TORSO 0 0 0
			0 LARM -60 30 0
			0.3 LARM -104 30 0 O
			0.44 LARM -108 24 0
			0.62 LARM -162 -10 -10 I
			0.84 LARM -166 -10 -14
			1 LARM 0 0 -5
			"""));
		// 飴の橋: 低く構え、足元から前へ一気に引き伸ばす
		all.put("SKILL_52", Clip.upper("""
			0 LELBOW 10 0 0
			0.3 LELBOW 50 0 0 O
			0.55 LELBOW -44 0 0 I
			1 LELBOW -20 0 0
			0.3 RKNEE 52 0 0 O
			0.6 RKNEE 30 0 0
			1 RKNEE 7 0 0
			0.3 LKNEE 60 0 0 O
			0.6 LKNEE 40 0 0
			1 LKNEE 7 0 0
			0 TORSO 10 -10 0
			0.3 TORSO 38 -38 0 O
			0.55 TORSO 16 42 0 I
			0.82 TORSO 14 42 0
			1 TORSO 0 0 0
			0 LARM 10 0 -10
			0.3 LARM 48 0 -20 O
			0.55 LARM -84 -30 0 I
			0.82 LARM -86 -30 0
			1 LARM 0 0 -5
			0.3 ROOT 0 0 0 0 2 0 O
			0.6 ROOT 0 0 0 0 1 0
			1 ROOT 0 0 0 0 0 0
			0.3 RLEG 24 0 5 O
			0.6 RLEG 34 0 5
			1 RLEG 0 0 3
			0.3 LLEG -34 0 -5 O
			0.6 LLEG -40 0 -5
			1 LLEG 0 0 -3
			"""));
		// 大鍋返し: 両手で鎖をつかみ、体ごと引き下ろす
		all.put("SKILL_53", Clip.upper("""
			0 LELBOW -20 0 0
			0.24 LELBOW -36 0 0 O
			0.6 LELBOW 74 0 0 I
			0.86 LELBOW 70 0 0
			1 LELBOW -20 0 0
			0 RELBOW -10 0 0
			0.24 RELBOW -34 0 0 O
			0.6 RELBOW 70 0 0 I
			0.86 RELBOW 66 0 0
			1 RELBOW 0 0 0
			0 TORSO 0 0 0
			0.24 TORSO -18 0 0 O
			0.42 TORSO -20 0 4
			0.6 TORSO 34 0 0 I
			0.86 TORSO 30 0 0
			1 TORSO 0 0 0
			0 RARM -60 0 10
			0.24 RARM -172 0 14 O
			0.42 RARM -174 0 14
			0.6 RARM -58 -14 0 I
			0.86 RARM -54 -14 0
			1 RARM -20 0 6
			0 WRIST 40 0 0
			0.24 WRIST 76 0 0
			0.6 WRIST 60 0 0
			1 WRIST 40 0 0
			0 LARM -60 0 -10
			0.24 LARM -172 0 -14 O
			0.42 LARM -174 0 -14
			0.6 LARM -58 14 0 I
			0.86 LARM -54 14 0
			1 LARM 0 0 -5
			0.42 RKNEE 4 0 0
			0.6 RKNEE 66 0 0 I
			0.86 RKNEE 60 0 0
			1 RKNEE 7 0 0
			0.42 LKNEE 4 0 0
			0.6 LKNEE 66 0 0 I
			0.86 LKNEE 60 0 0
			1 LKNEE 7 0 0
			0.42 RLEG 0 0 5
			0.6 RLEG -32 0 9 I
			0.86 RLEG -30 0 9
			1 RLEG 0 0 3
			0.42 LLEG 0 0 -5
			0.6 LLEG -32 0 -9 I
			0.86 LLEG -30 0 -9
			1 LLEG 0 0 -3
			"""));

		// ===== 凧師 =====
		// 凧乗り: 背から凧をほどき、頭の上へ大きく開く
		all.put("SKILL_60", Clip.upper("""
			0 LELBOW 40 0 0
			0.3 LELBOW 60 0 0 O
			0.65 LELBOW -36 0 0 I
			1 LELBOW -30 0 0
			0 RELBOW 30 0 0
			0.3 RELBOW 50 0 0 O
			0.65 RELBOW -30 0 0 I
			1 RELBOW -20 0 0
			0 TORSO 0 0 0
			0.3 TORSO 22 -24 0 O
			0.65 TORSO -16 8 0 I
			1 TORSO -8 0 0
			0 LARM 20 0 -20
			0.3 LARM 58 10 -20 O
			0.65 LARM -168 0 -26 I
			1 LARM -166 0 -16
			0 RARM 0 0 8
			0.3 RARM 40 -10 16 O
			0.65 RARM -164 0 24 I
			1 RARM -160 0 14
			0 WRIST 40 0 0
			0.65 WRIST 76 0 0
			1 WRIST 76 0 0
			"""));
		// 目付け凧: 片手で糸を繰り出しながら、空を仰いで揚げる
		all.put("SKILL_61", Clip.upper("""
			0 LELBOW 40 0 0
			0.3 LELBOW -20 0 0 O
			0.45 LELBOW 46 0 0
			0.62 LELBOW -24 0 0 O
			0.76 LELBOW 40 0 0
			1 LELBOW -20 0 0
			0 TORSO 8 0 0
			0.3 TORSO -14 20 0 O
			0.45 TORSO -8 8 0
			0.62 TORSO -16 22 0 O
			0.76 TORSO -10 8 0
			1 TORSO 0 0 0
			0 LARM -60 10 0
			0.3 LARM -170 0 -10 O
			0.45 LARM -120 10 0
			0.62 LARM -174 0 -10 O
			0.76 LARM -124 10 0
			1 LARM 0 0 -5
			"""));
		// けんか凧: 腕を鋭く振り出し、糸を張って腰を落とす
		all.put("SKILL_62", Clip.upper("""
			0 LELBOW 60 0 0
			0.16 LELBOW 74 0 0
			0.36 LELBOW -40 0 0 I
			0.6 LELBOW 58 0 0 O
			0.84 LELBOW 50 0 0
			1 LELBOW -20 0 0
			0 TORSO 0 -30 0
			0.16 TORSO -10 -42 0
			0.36 TORSO 14 36 0 I
			0.6 TORSO -16 -20 -6 O
			0.84 TORSO -14 -10 -6
			1 TORSO 0 0 0
			0 LARM -100 20 -20
			0.16 LARM -150 20 -20
			0.36 LARM -86 -26 0 I
			0.6 LARM -96 26 0 O
			0.84 LARM -100 30 0
			1 LARM 0 0 -5
			0.36 RKNEE 20 0 0
			0.6 RKNEE 52 0 0 O
			0.84 RKNEE 46 0 0
			1 RKNEE 7 0 0
			0.36 LKNEE 30 0 0
			0.6 LKNEE 22 0 0 O
			0.84 LKNEE 22 0 0
			1 LKNEE 7 0 0
			0.36 RLEG 10 0 5
			0.6 RLEG 6 0 12 O
			0.84 RLEG 6 0 12
			1 RLEG 0 0 3
			0.36 LLEG -16 0 -5
			0.6 LLEG -38 0 -10 O
			0.84 LLEG -36 0 -10
			1 LLEG 0 0 -3
			"""));
		// 大凧の陣: 片手を上げてひと回りさせ、地を指して落とす
		all.put("SKILL_63", Clip.upper("""
			0 LELBOW 10 0 0
			0.2 LELBOW -30 0 0 O
			0.62 LELBOW -30 0 0
			0.76 LELBOW -40 0 0 I
			1 LELBOW -20 0 0
			0 TORSO 10 0 0
			0.2 TORSO -14 -20 -6 O
			0.34 TORSO -14 0 6
			0.48 TORSO -14 20 -4
			0.62 TORSO -18 -16 0
			0.76 TORSO 26 30 0 I
			0.9 TORSO 24 28 0
			1 TORSO 0 0 0
			0 LARM -60 0 -10
			0.2 LARM -164 0 -40 O
			0.34 LARM -190 0 0
			0.48 LARM -164 0 24
			0.62 LARM -176 0 -20
			0.76 LARM -48 -6 0 I
			0.9 LARM -44 -6 0
			1 LARM 0 0 -5
			"""));
		// 凧に吊られている間。左手で糸を握り、足をゆったり流す（右手は自由に撃てる）
		all.put("SKILL_64", Clip.body(false, 44, 0, 0.6, """
			0 LELBOW -10 0 0
			0.5 LELBOW 8 0 0
			1 LELBOW -10 0 0
			0 RKNEE 40 0 0
			0.5 RKNEE 56 0 0
			1 RKNEE 40 0 0
			0 LKNEE 18 0 0
			0.5 LKNEE 10 0 0
			1 LKNEE 18 0 0
			0 ROOT 14 0 -3 0 0 0
			0.5 ROOT 18 0 3 0 0 0
			1 ROOT 14 0 -3 0 0 0
			0 TORSO -12 0 0
			0.5 TORSO -10 0 0
			1 TORSO -12 0 0
			0 LARM -178 0 -12
			0.5 LARM -174 0 -16
			1 LARM -178 0 -12
			0 RARM -46 -10 8
			0.5 RARM -42 -10 10
			1 RARM -46 -10 8
			0 RLEG -14 0 6
			0.5 RLEG -6 0 6
			1 RLEG -14 0 6
			0 LLEG 18 0 -5
			0.5 LLEG 26 0 -5
			1 LLEG 18 0 -5
			"""));

		// ===== 獅子舞 =====
		// 噛みつき: 獅子頭を両手で突き出し、顎を打ち合わせる
		all.put("SKILL_70", Clip.upper("""
			0 LELBOW 60 0 0
			0.3 LELBOW -36 0 0 I
			0.6 LELBOW -10 0 0
			1 LELBOW -20 0 0
			0 RELBOW 60 0 0
			0.3 RELBOW -30 0 0 I
			0.6 RELBOW -10 0 0
			1 RELBOW 0 0 0
			0 TORSO -14 0 0
			0.3 TORSO 34 0 0 I
			0.6 TORSO 28 0 6
			0.8 TORSO 20 0 -4
			1 TORSO 0 0 0
			0 LARM -120 10 -10
			0.3 LARM -128 16 0 I
			0.42 LARM -112 16 0
			0.7 LARM -100 14 0
			1 LARM 0 0 -5
			0 RARM -40 0 10
			0.3 RARM -74 -20 0 I
			0.42 RARM -92 -20 0
			0.7 RARM -80 -16 0
			1 RARM -20 0 6
			0 RLEG 0 0 4
			0.3 RLEG 36 0 6 I
			0.7 RLEG 30 0 6
			1 RLEG 0 0 3
			0 LLEG 0 0 -4
			0.3 LLEG -44 0 -6 I
			0.7 LLEG -38 0 -6
			1 LLEG 0 0 -3
			0.3 LKNEE 40 0 0 I
			0.7 LKNEE 34 0 0
			1 LKNEE 7 0 0
			"""));
		// 頭振り: 足を開いて踏ん張り、頭を右へ左へ大きく振る
		all.put("SKILL_71", Clip.upper("""
			0 LELBOW 30 0 0
			0.1 LELBOW 44 0 0 O
			0.9 LELBOW 44 0 0
			1 LELBOW -20 0 0
			0 TORSO 0 0 0
			0.1 TORSO 24 -34 -10 O
			0.26 TORSO 18 34 10
			0.42 TORSO 24 -34 -10
			0.58 TORSO 18 34 10
			0.74 TORSO 24 -34 -10
			0.9 TORSO 16 16 4
			1 TORSO 0 0 0
			0 LARM -60 10 0
			0.1 LARM -112 22 0 O
			0.9 LARM -110 22 0
			1 LARM 0 0 -5
			0.1 RKNEE 46 0 0 O
			0.9 RKNEE 44 0 0
			1 RKNEE 7 0 0
			0.1 LKNEE 46 0 0 O
			0.9 LKNEE 44 0 0
			1 LKNEE 7 0 0
			0.1 RLEG -22 0 20 O
			0.9 RLEG -22 0 20
			1 RLEG 0 0 3
			0.1 LLEG -22 0 -20 O
			0.9 LLEG -22 0 -20
			1 LLEG 0 0 -3
			"""));
		// 咆え: 身を縮めてから胸を張り、天へ吠える
		all.put("SKILL_72", Clip.upper("""
			0 LELBOW 60 0 0
			0.2 LELBOW 80 0 0 O
			0.36 LELBOW -20 0 0 I
			0.8 LELBOW -20 0 0
			1 LELBOW -20 0 0
			0 RELBOW 40 0 0
			0.2 RELBOW 60 0 0 O
			0.36 RELBOW -10 0 0 I
			1 RELBOW 0 0 0
			0 TORSO 20 0 0
			0.2 TORSO 40 0 0 O
			0.36 TORSO -26 0 0 I
			0.5 TORSO -22 0 3
			0.64 TORSO -26 0 -3
			0.8 TORSO -22 0 2
			1 TORSO 0 0 0
			0 LARM -40 30 0
			0.2 LARM -70 46 0 O
			0.36 LARM 24 0 -62 I
			0.8 LARM 20 0 -58
			1 LARM 0 0 -5
			0 RARM -40 -20 0
			0.2 RARM -60 -40 0 O
			0.36 RARM 24 0 62 I
			0.8 RARM 20 0 58
			1 RARM -20 0 6
			0.2 RKNEE 60 0 0 O
			0.36 RKNEE 10 0 0 I
			1 RKNEE 7 0 0
			0.2 LKNEE 60 0 0 O
			0.36 LKNEE 10 0 0 I
			1 LKNEE 7 0 0
			0.2 RLEG -30 0 8 O
			0.36 RLEG -4 0 14 I
			0.8 RLEG -4 0 14
			1 RLEG 0 0 3
			0.2 LLEG -30 0 -8 O
			0.36 LLEG -4 0 -14 I
			0.8 LLEG -4 0 -14
			1 LLEG 0 0 -3
			"""));
		// 連獅子: 片足を踏み鳴らし、上体を大きく一回し
		all.put("SKILL_73", Clip.upper("""
			0 LELBOW 10 0 0
			0.3 LELBOW -30 0 0 O
			0.8 LELBOW -30 0 0
			1 LELBOW -20 0 0
			0 TORSO 0 0 0
			0.18 TORSO -14 0 0 O
			0.34 TORSO 34 -20 0 I
			0.48 TORSO 20 -10 -28
			0.62 TORSO -22 0 0
			0.76 TORSO 14 10 28
			0.88 TORSO 26 10 0
			1 TORSO 0 0 0
			0 LARM -20 0 -20
			0.18 LARM -90 0 -70 O
			0.34 LARM -60 0 -84 I
			0.62 LARM -150 0 -60
			0.88 LARM -60 0 -70
			1 LARM 0 0 -5
			0.18 LLEG -78 0 -6 O
			0.34 LLEG -12 0 -14 I
			0.88 LLEG -12 0 -14
			1 LLEG 0 0 -3
			0.18 LKNEE 92 0 0 O
			0.34 LKNEE 30 0 0 I
			0.88 LKNEE 26 0 0
			1 LKNEE 7 0 0
			0.34 RKNEE 34 0 0 I
			0.88 RKNEE 30 0 0
			1 RKNEE 7 0 0
			0.34 RLEG -16 0 14 I
			0.88 RLEG -16 0 14
			1 RLEG 0 0 3
			"""));
	}
}
