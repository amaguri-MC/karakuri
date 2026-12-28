package amaguri.karakuri.view;

import java.util.HashMap;
import java.util.Map;

/** 怪盗の動作のキーフレーム表（MC非依存）。名前は Anim と同じ。武器で変わる物は「名前_武器の番号」を先に探す。 */
final class Clips {
	private static final Map<String, Clip> ALL = new HashMap<>();
	/** 反動の強さ。武器の番号順。 */
	private static final double[] KICK = {0.55, 2, 1.9, 1.6, 1, 1, 0.45, 1, 1, 1, 1, 1, 0.5, 1.5, 1.2, 0.3, 1, 1, 0.55, 0.6};

	private Clips() {}

	static Clip of(String name, int param) {
		Clip c = ALL.get(name + "_" + param);
		return c != null ? c : ALL.get(name);
	}

	static double scale(Clip c, int param) {
		return c.add && param >= 0 && param < KICK.length ? KICK[param] : 1;
	}

	static Iterable<String> names() {
		return new java.util.TreeSet<>(ALL.keySet());
	}

	static {
		// ===== 移動 =====
		ALL.put("SLIDE", Clip.body(false, 0, 0, 0.9, """
			0 RKNEE 40 0 0
			0.18 RKNEE 4 0 0 O
			0.8 RKNEE 6 0 0
			1 RKNEE 60 0 0
			0 LKNEE 30 0 0
			0.18 LKNEE 88 0 0 O
			0.8 LKNEE 86 0 0
			1 LKNEE 40 0 0
			0 LELBOW 0 0 0
			0.18 LELBOW -26 0 0 O
			1 LELBOW -10 0 0
			0 ROOT 6 0 0 0 3 0
			0.18 ROOT 0 10 -9 0 8 0 O
			0.8 ROOT 0 10 -6 0 8 0
			1 ROOT 0 0 0 0 5 0
			0 TORSO 22 0 0
			0.18 TORSO -40 -12 0 O
			0.8 TORSO -36 -12 0
			1 TORSO 6 0 0
			0 RLEG -40 0 4
			0.18 RLEG -84 0 6 O
			0.8 RLEG -82 0 6
			1 RLEG -50 0 4
			0 LLEG 10 0 -4
			0.18 LLEG -58 0 -44 0 -1 1 O
			0.8 LLEG -58 0 -42 0 -1 1
			1 LLEG 20 0 -8
			0 LARM 20 0 -20
			0.18 LARM 62 0 -26 O
			0.8 LARM 58 0 -30
			1 LARM 10 0 -14
			"""));
		ALL.put("BIG_JUMP", Clip.body(true, 0, 0, 1, """
			0 RKNEE 80 0 0
			0.1 RKNEE 4 0 0 O
			0.6 RKNEE 8 0 0
			0.8 RKNEE 84 0 0 O
			1 RKNEE 40 0 0
			0 LKNEE 50 0 0
			0.1 LKNEE 4 0 0 O
			0.6 LKNEE 26 0 0
			0.8 LKNEE 58 0 0 O
			1 LKNEE 20 0 0
			0 RELBOW 40 0 0
			0.08 RELBOW -40 0 0 O
			0.18 RELBOW 62 0 0
			0.6 RELBOW 62 0 0
			0.8 RELBOW -30 0 0 O
			1 RELBOW -10 0 0
			0 LELBOW 40 0 0
			0.08 LELBOW -40 0 0 O
			0.18 LELBOW 62 0 0
			0.6 LELBOW 62 0 0
			0.8 LELBOW -30 0 0 O
			1 LELBOW -10 0 0
			0 ROOT 0 0 0 0 4 0
			0.06 ROOT 14 0 0 0 0 0 O
			0.16 ROOT 58 90 0 0 0 0 O
			0.62 ROOT 64 720 0 0 0 0 L
			0.8 ROOT 14 720 0 0 0 0
			1 ROOT 0 720 0 0 1 0
			0 TORSO 34 0 0
			0.08 TORSO -14 0 0 O
			0.62 TORSO -8 0 0
			0.82 TORSO 26 0 0
			1 TORSO 20 0 0
			0 RARM 40 0 12
			0.08 RARM -168 0 8 O
			0.18 RARM -22 34 0
			0.6 RARM -22 34 0
			0.8 RARM -40 0 78 O
			1 RARM -24 0 42
			0 LARM 40 0 -12
			0.08 LARM -168 0 -8 O
			0.18 LARM -22 -34 0
			0.6 LARM -22 -34 0
			0.8 LARM -40 0 -78 O
			1 LARM -24 0 -42
			0 RLEG -40 0 3 0 -2 0
			0.1 RLEG 14 0 1
			0.6 RLEG 6 0 -3
			0.8 RLEG -72 0 6 0 -2 -1 O
			1 RLEG -34 0 6
			0 LLEG 30 0 -3
			0.1 LLEG 2 0 -1
			0.6 LLEG 12 0 3
			0.8 LLEG -30 0 -6 0 -3 -1 O
			1 LLEG 14 0 -6
			0 HEAD -10 0 0
			0.2 HEAD -34 0 0
			0.6 HEAD -34 0 0
			0.85 HEAD 6 0 0
			"""));
		ALL.put("DOUBLE_JUMP", Clip.body(true, 0, 0, 0.8, """
			0 RKNEE 20 0 0
			0.25 RKNEE 112 0 0 O
			0.7 RKNEE 106 0 0
			1 RKNEE 24 0 0
			0 LKNEE 20 0 0
			0.25 LKNEE 112 0 0 O
			0.7 LKNEE 106 0 0
			1 LKNEE 18 0 0
			0 RELBOW 0 0 0
			0.25 RELBOW 34 0 0 O
			0.7 RELBOW 34 0 0
			1 RELBOW -24 0 0
			0 LELBOW 0 0 0
			0.25 LELBOW 34 0 0 O
			0.7 LELBOW 34 0 0
			1 LELBOW -24 0 0
			0 ROOT 0 0 0
			0.12 ROOT -8 0 0 0 1 0 O
			0.45 ROOT 160 0 0 0 -5 0 L
			0.82 ROOT 340 0 0 0 -1 0 L
			1 ROOT 360 0 0 0 0 0 O
			0 TORSO 6 0 0
			0.25 TORSO 52 0 0 O
			0.7 TORSO 48 0 0
			1 TORSO 6 0 0
			0 RLEG -20 0 3
			0.25 RLEG -122 0 5 0 -2 -3 O
			0.7 RLEG -112 0 5 0 -2 -3
			1 RLEG -30 0 5
			0 LLEG 16 0 -3
			0.25 LLEG -116 0 -5 0 -2 -3 O
			0.7 LLEG -106 0 -5 0 -2 -3
			1 LLEG 14 0 -5
			0 RARM -84 0 14
			0.25 RARM -58 -8 10 O
			0.7 RARM -54 -8 10
			1 RARM -30 0 66 O
			0 LARM -84 0 -14
			0.25 LARM -58 8 -10 O
			0.7 LARM -54 8 -10
			1 LARM -30 0 -66 O
			0 HEAD 0 0 0
			0.3 HEAD 34 0 0
			0.7 HEAD 30 0 0
			1 HEAD 0 0 0
			"""));
		ALL.put("ROLL", Clip.body(true, 0, 0, 0.8, """
			0 RKNEE 20 0 0
			0.25 RKNEE 112 0 0 O
			0.7 RKNEE 106 0 0
			1 RKNEE 24 0 0
			0 LKNEE 20 0 0
			0.25 LKNEE 112 0 0 O
			0.7 LKNEE 106 0 0
			1 LKNEE 18 0 0
			0 RELBOW 0 0 0
			0.25 RELBOW 34 0 0 O
			0.7 RELBOW 34 0 0
			1 RELBOW -24 0 0
			0 LELBOW 0 0 0
			0.25 LELBOW 34 0 0 O
			0.7 LELBOW 34 0 0
			1 LELBOW -24 0 0
			0 ROOT 0 0 0
			0.12 ROOT 30 0 0 0 7 0 O
			0.45 ROOT 170 0 0 0 8 0 L
			0.82 ROOT 330 0 0 0 6 0 L
			1 ROOT 360 0 0 0 0 0 O
			0 TORSO 6 0 0
			0.25 TORSO 52 0 0 O
			0.7 TORSO 48 0 0
			1 TORSO 6 0 0
			0 RLEG -20 0 3
			0.25 RLEG -122 0 5 0 -2 -3 O
			0.7 RLEG -112 0 5 0 -2 -3
			1 RLEG -30 0 5
			0 LLEG 16 0 -3
			0.25 LLEG -116 0 -5 0 -2 -3 O
			0.7 LLEG -106 0 -5 0 -2 -3
			1 LLEG 14 0 -5
			0 RARM -84 0 14
			0.25 RARM -58 -8 10 O
			0.7 RARM -54 -8 10
			1 RARM -30 0 66 O
			0 LARM -84 0 -14
			0.25 LARM -58 8 -10 O
			0.7 LARM -54 8 -10
			1 LARM -30 0 -66 O
			0 HEAD 0 0 0
			0.3 HEAD 34 0 0
			0.7 HEAD 30 0 0
			1 HEAD 0 0 0
			"""));
		// 糸吊り: 背の糸に吊られて前へ傾く。胴が先に揺れ、手足は一拍遅れて流れる。腕は撃つ武器なら構えに任せる
		ALL.put("HANG", Clip.body(false, 40, 0, 0.8, """
			0 ROOT 32 0 -4 0 -2.4 0
			0.5 ROOT 38 0 4 0 2.2 0
			1 ROOT 32 0 -4 0 -2.4 0
			0 TORSO -5 0 2
			0.12 TORSO -8 0 3 O
			0.62 TORSO -1 0 -3
			1 TORSO -5 0 2 I
			0 RLEG 10 0 6
			0.22 RLEG 20 0 8 O
			0.72 RLEG 0 0 4
			1 RLEG 10 0 6 I
			0 LLEG -26 0 -7
			0.26 LLEG -16 0 -5 O
			0.76 LLEG -36 0 -9
			1 LLEG -26 0 -7 I
			0 RKNEE 30 0 0
			0.34 RKNEE 18 0 0 O
			0.84 RKNEE 42 0 0
			1 RKNEE 30 0 0 I
			0 LKNEE 62 0 0
			0.38 LKNEE 48 0 0 O
			0.88 LKNEE 74 0 0
			1 LKNEE 62 0 0 I
			0 RARM -22 0 44
			0.2 RARM -12 0 54 O
			0.7 RARM -34 0 34
			1 RARM -22 0 44 I
			0 LARM -26 0 -52
			0.24 LARM -14 0 -62 O
			0.74 LARM -38 0 -42
			1 LARM -26 0 -52 I
			0 RELBOW 6 0 0
			0.32 RELBOW -8 0 0 O
			0.82 RELBOW 20 0 0
			1 RELBOW 6 0 0 I
			0 LELBOW 12 0 0
			0.36 LELBOW -4 0 0 O
			0.86 LELBOW 26 0 0
			1 LELBOW 12 0 0 I
			0 WRIST 52 0 0
			""").soft(7));
		ALL.put("WALL_KICK", Clip.body(false, 0, 0, 0.7, """
			0 RKNEE 104 0 0
			0.3 RKNEE 4 0 0 O
			1 RKNEE 18 0 0
			0 LKNEE 80 0 0
			0.3 LKNEE 96 0 0 O
			1 LKNEE 40 0 0
			0 RELBOW 30 0 0
			0.3 RELBOW -20 0 0 O
			1 RELBOW -10 0 0
			0 LELBOW 20 0 0
			0.3 LELBOW -40 0 0 O
			1 LELBOW -10 0 0
			0 ROOT 18 0 -22 0 2 0
			0.3 ROOT 30 0 20 0 0 0 O
			1 ROOT 6 0 0
			0 TORSO 34 -18 0
			0.3 TORSO -6 24 0 O
			1 TORSO 8 0 0
			0 RLEG -84 0 14 0 -4 -2
			0.3 RLEG 52 0 16 O
			0.7 RLEG 40 0 8
			1 RLEG 12 0 4
			0 LLEG -70 0 -6 0 -4 -2
			0.3 LLEG -78 0 -8 0 -3 -1 O
			1 LLEG -36 0 -4
			0 RARM 30 0 24
			0.3 RARM -52 0 64 O
			1 RARM -18 0 30
			0 LARM -20 0 -40
			0.3 LARM -158 0 -26 O
			1 LARM -30 0 -40
			"""));
		ALL.put("GLIDE", Clip.body(false, 30, 0, 1.2, """
			0 RELBOW -34 0 0
			0 LELBOW -34 0 0
			0 RKNEE 22 0 0
			0.5 RKNEE 32 0 0
			1 RKNEE 22 0 0
			0 LKNEE 40 0 0
			0.5 LKNEE 28 0 0
			1 LKNEE 40 0 0
			0 ROOT 56 0 -5 0 0 0
			0.5 ROOT 53 0 5 0 -1 0
			1 ROOT 56 0 -5 0 0 0
			0 TORSO -14 0 0
			0.5 TORSO -10 0 0
			1 TORSO -14 0 0
			0 RARM -14 0 98
			0.5 RARM -20 0 90
			1 RARM -14 0 98
			0 LARM -14 0 -90
			0.5 LARM -20 0 -98
			1 LARM -14 0 -90
			0 RLEG 6 0 9
			0.5 RLEG 16 0 9
			1 RLEG 6 0 9
			0 LLEG 16 0 -9
			0.5 LLEG 6 0 -9
			1 LLEG 16 0 -9
			0 WRIST 70 0 0
			"""));
		ALL.put("SPIN", Clip.body(true, 0, 0, 1, """
			0 RKNEE 30 0 0
			0.12 RKNEE 44 0 0 O
			0.72 RKNEE 40 0 0
			1 RKNEE 8 0 0
			0 LKNEE 30 0 0
			0.12 LKNEE 52 0 0 O
			0.72 LKNEE 46 0 0
			1 LKNEE 8 0 0
			0 RELBOW 40 0 0
			0.15 RELBOW -34 0 0 O
			0.72 RELBOW -34 0 0
			1 RELBOW 0 0 0
			0 LELBOW 30 0 0
			0.15 LELBOW -20 0 0 O
			1 LELBOW -10 0 0
			0 ROOT 0 60 0 0 1 0
			0.12 ROOT 6 40 0 0 2.5 0 O
			0.72 ROOT 8 -330 0 0 2.5 0 L
			1 ROOT 0 -360 0 0 0 0 O
			0 TORSO 14 24 0
			0.7 TORSO 18 -14 0
			1 TORSO 6 0 0
			0 RARM -60 10 40
			0.15 RARM -8 0 94 O
			0.72 RARM -8 0 90
			1 RARM -30 0 20
			0 WRIST 60 0 0
			0.15 WRIST 88 0 0
			0.72 WRIST 88 0 0
			1 WRIST 40 0 0
			0 LARM -30 0 -40
			0.15 LARM -18 0 -82 O
			0.72 LARM -14 0 -70
			1 LARM -10 0 -10
			0 RLEG -8 0 16
			0.72 RLEG 26 0 18
			1 RLEG 0 0 4
			0 LLEG 14 0 -14
			0.72 LLEG -30 0 -16
			1 LLEG 0 0 -4
			"""));
		ALL.put("HACK", Clip.body(false, 28, 0, 0, """
			0 RKNEE 84 0 0
			0 LKNEE 92 0 0
			0 RELBOW 34 0 0
			0.22 RELBOW 18 0 0
			0.5 RELBOW 38 0 0
			0.72 RELBOW 24 0 0
			1 RELBOW 34 0 0
			0 LELBOW 30 0 0
			0.3 LELBOW 40 0 0
			0.6 LELBOW 16 0 0
			1 LELBOW 30 0 0
			0 ROOT 0 0 0 0 5 0
			0 TORSO 24 5 0
			0.5 TORSO 26 -4 0
			1 TORSO 24 5 0
			0 RLEG -56 0 9
			0 LLEG 72 0 -5
			0 RARM -74 -22 0
			0.22 RARM -84 -10 0
			0.5 RARM -72 -20 0
			0.72 RARM -80 -30 0
			1 RARM -74 -22 0
			0 LARM -78 20 0
			0.3 LARM -70 28 0
			0.6 LARM -84 12 0
			1 LARM -78 20 0
			0 WRIST 96 0 0
			0 HEAD 14 0 0
			0.5 HEAD 18 -8 0
			1 HEAD 14 0 0
			"""));
		ALL.put("DOWN", Clip.body(true, 0, 16, 0.3, """
			0 RKNEE 10 0 0
			0.3 RKNEE 70 0 0
			0.75 RKNEE 60 0 0
			1 RKNEE 16 0 0
			0 LKNEE 10 0 0
			0.3 LKNEE 60 0 0
			0.75 LKNEE 70 0 0
			1 LKNEE 30 0 0
			0 RELBOW 0 0 0
			0.3 RELBOW 40 0 0
			1 RELBOW -30 0 0
			0 LELBOW 0 0 0
			0.3 LELBOW 40 0 0
			1 LELBOW 10 0 0
			0 ROOT 0 0 0
			0.3 ROOT -10 0 6 0 3 0
			0.75 ROOT -78 8 4 0 8 0 I
			0.86 ROOT -84 8 0 0 9 0 O
			1 ROOT -88 8 0 0 10 0
			0 TORSO 0 0 0
			0.3 TORSO 34 10 8
			0.75 TORSO -6 0 0
			1 TORSO -1 0 0
			0 RLEG 0 0 2
			0.3 RLEG -36 0 6
			0.75 RLEG -26 0 12
			1 RLEG -3 0 16
			0 LLEG 0 0 -2
			0.3 LLEG 34 0 -4
			0.75 LLEG -20 0 -8
			1 LLEG -2 0 -9
			0 RARM -10 0 8
			0.3 RARM -50 -30 0
			0.75 RARM -70 0 70
			1 RARM 0 0 66
			0 LARM -10 0 -8
			0.3 LARM -60 30 0
			0.75 LARM -80 0 -50
			1 LARM 0 0 -118
			0 HEAD 0 0 0
			0.3 HEAD 30 0 0
			0.75 HEAD 24 0 0
			0.9 HEAD -6 26 0
			1 HEAD 0 30 0
			0 WRIST 40 0 0
			1 WRIST 84 0 0
			"""));

		// ===== 撃つ・投げる・装填 =====
		ALL.put("FIRE", Clip.kick("""
			0 TORSO -4 4 0
			0.35 TORSO -3 3 0 O
			1 TORSO 0 0 0
			0 RARM -7 0 0
			0.35 RARM -6 0 0 O
			1 RARM 0 0 0
			0 LARM -6 0 0
			0.35 LARM -5 0 0 O
			1 LARM 0 0 0
			0 WRIST -5 0 0
			0.35 WRIST -3 0 0 O
			1 WRIST 0 0 0
			"""));
		// 吹き矢: ふくらんでから前へ
		ALL.put("FIRE_6", Clip.kick("""
			0 TORSO -10 0 0
			0.3 TORSO 16 0 0 O
			1 TORSO 0 0 0
			"""));
		ALL.put("THROW", Clip.upper("""
			0 RELBOW 44 0 0
			0.4 RELBOW -34 0 0 O
			1 RELBOW 0 0 0
			0 RKNEE 26 0 0
			0.4 RKNEE 14 0 0
			1 RKNEE 7 0 0
			0 LKNEE 14 0 0
			0.4 LKNEE 48 0 0 O
			1 LKNEE 7 0 0
			0 TORSO -6 34 0
			0.4 TORSO 16 -38 0 O
			0.7 TORSO 18 -44 0
			1 TORSO 0 0 0
			0 RARM -214 16 14
			0.4 RARM -78 -16 0 O
			0.7 RARM -34 -40 0 O
			1 RARM -24 0 7
			0 WRIST -30 0 0
			0.4 WRIST 70 0 0 O
			1 WRIST 14 0 0
			0 LARM -96 -10 0
			0.4 LARM 26 0 -24 O
			1 LARM 0 0 -5
			0 RLEG 26 0 6
			0.4 RLEG 36 0 5
			1 RLEG 0 0 3
			0 LLEG -26 0 -5
			0.4 LLEG -36 0 -5
			1 LLEG 0 0 -3
			"""));
		// よび鈴: 下から山なりに
		ALL.put("THROW_7", Clip.upper("""
			0 TORSO 12 26 0
			0.4 TORSO -4 -20 0 O
			1 TORSO 0 0 0
			0 RARM 58 0 10
			0.4 RARM -118 -6 0 O
			0.7 RARM -136 -8 0 O
			1 RARM -24 0 7
			0 WRIST 40 0 0
			0.4 WRIST 30 0 0
			1 WRIST 14 0 0
			0 LARM -30 0 -20
			0.4 LARM 20 0 -30
			1 LARM 0 0 -5
			"""));
		// 五月雨: 左手で腰の矢倉を取り、上から差して叩く
		ALL.put("RELOAD_0", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 8 14 0
			0.75 TORSO 8 10 0
			1 TORSO 0 0 0
			0 RARM -58 -16 0
			0.15 RARM -66 -26 0
			0.6 RARM -66 -26 0
			0.66 RARM -58 -26 0 O
			0.8 RARM -66 -26 0
			1 RARM -52 -20 0
			0 WRIST 60 -20 0
			0.15 WRIST 40 -30 34
			0.8 WRIST 40 -30 30
			1 WRIST 56 -20 0
			0 LARM -62 30 0
			0.18 LARM -86 30 0
			0.36 LARM 24 0 -22
			0.44 LARM 28 0 -20
			0.6 LARM -124 38 0
			0.66 LARM -88 36 0 I
			0.76 LARM -112 40 0
			0.82 LARM -86 36 0 I
			1 LARM -62 30 0
			"""));
		// 遠雷: 筒を立て、込め棒を二度突く
		ALL.put("RELOAD_1", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 14 0 0
			0.8 TORSO 14 0 0
			1 TORSO 0 0 0
			0 RARM -50 -16 0
			0.18 RARM -52 -30 0
			0.84 RARM -52 -30 0
			1 RARM -50 -16 0
			0 WRIST 50 -20 0
			0.18 WRIST -28 0 0
			0.84 WRIST -28 0 0
			1 WRIST 50 -20 0
			0 LARM -60 30 0
			0.2 LARM 30 0 -16
			0.34 LARM -150 30 0 O
			0.44 LARM -76 34 0 I
			0.56 LARM -146 30 0 O
			0.66 LARM -76 34 0 I
			0.8 LARM -128 30 0
			1 LARM -60 30 0
			"""));
		// 大輪: 筒を空へ向け、玉を口から落とす
		ALL.put("RELOAD_2", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 4 18 0
			0.62 TORSO -10 14 0
			0.7 TORSO 16 10 0 I
			1 TORSO 0 0 0
			0 RARM -34 -14 0
			0.18 RARM -30 -22 0
			0.62 RARM -34 -22 0
			0.7 RARM -20 -22 0 I
			1 RARM -34 -14 0
			0 WRIST 34 -10 0
			0.18 WRIST -46 0 0
			0.8 WRIST -46 0 0
			1 WRIST 34 -10 0
			0 LARM -50 24 0
			0.16 LARM 34 0 -20
			0.28 LARM 36 0 -18
			0.48 LARM -162 24 0
			0.62 LARM -164 20 0
			0.7 LARM -120 28 0 I
			1 LARM -50 24 0
			"""));
		// 通り雨: 傘を下へ振って殻を落とし、柄を引く
		ALL.put("RELOAD_3", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 12 -16 0
			0.34 TORSO 4 12 0
			1 TORSO 0 0 0
			0 RARM -48 -14 0
			0.12 RARM -92 -6 0
			0.24 RARM -20 6 10 I
			0.42 RARM -58 -24 0
			0.86 RARM -58 -24 0
			1 RARM -48 -14 0
			0 WRIST 60 -14 0
			0.12 WRIST 60 0 0
			0.24 WRIST 96 0 0
			0.42 WRIST 34 -26 0
			1 WRIST 60 -14 0
			0 LARM -56 28 0
			0.24 LARM -10 0 -40
			0.4 LARM 26 0 -20
			0.56 LARM -84 34 0
			0.64 LARM -60 30 0 I
			0.72 LARM -88 32 0 O
			0.82 LARM -58 30 0 I
			1 LARM -56 28 0
			"""));
		// 早打ち: 胸の前で横にし、鍵を巻く
		ALL.put("RELOAD_4", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 10 6 0
			0.85 TORSO 10 6 0
			1 TORSO 0 0 0
			0 RARM -36 0 6
			0.18 RARM -72 -34 0
			0.86 RARM -72 -34 0
			1 RARM -36 0 6
			0 WRIST 40 0 0
			0.18 WRIST 40 -40 0
			0.86 WRIST 40 -40 0
			1 WRIST 40 0 0
			0 LARM 0 0 -5
			0.2 LARM -84 36 0
			0.3 LARM -68 44 0 L
			0.4 LARM -58 34 0 L
			0.5 LARM -72 26 0 L
			0.6 LARM -84 36 0 L
			0.7 LARM -68 44 0 L
			0.8 LARM -58 34 0 L
			0.88 LARM -72 26 0 L
			1 LARM 0 0 -5
			"""));
		// まわり歯車: 背中から抜いて指で回す
		ALL.put("RELOAD_5", Clip.upper("""
			0 TORSO 0 0 0
			0.3 TORSO 2 24 0
			0.6 TORSO 4 -6 0
			1 TORSO 0 0 0
			0 RARM -24 0 7
			0.28 RARM -196 0 -16
			0.4 RARM -200 0 -18
			0.62 RARM -78 -8 0 O
			0.86 RARM -74 -8 0
			1 RARM -24 0 7
			0 WRIST 14 0 0
			0.4 WRIST 60 0 0
			0.62 WRIST 20 0 0
			0.86 WRIST 20 0 -360 L
			1 WRIST 14 0 -360
			0 LARM 0 0 -5
			0.6 LARM -40 24 0
			1 LARM 0 0 -5
			"""));
		// ねむり針: 口から離し、針を込めて軽く叩く
		ALL.put("RELOAD_6", Clip.upper("""
			0 TORSO 0 0 0
			0.3 TORSO 10 0 0
			0.8 TORSO 8 0 0
			1 TORSO 0 0 0
			0 RARM -56 -18 0
			0.2 RARM -62 -34 0
			0.85 RARM -62 -34 0
			1 RARM -56 -18 0
			0 WRIST 40 -30 0
			0.2 WRIST -10 -30 0
			0.85 WRIST -10 -30 0
			1 WRIST 40 -30 0
			0 LARM -60 30 0
			0.24 LARM 14 0 -12
			0.34 LARM 16 0 -12
			0.52 LARM -92 40 0
			0.64 LARM -80 40 0 I
			0.72 LARM -90 40 0
			0.8 LARM -80 40 0 I
			1 LARM -60 30 0
			"""));
		// よび鈴: 腰から取り、耳元で振って確かめる
		ALL.put("RELOAD_7", Clip.upper("""
			0 TORSO 0 0 0
			0.3 TORSO 6 -14 0
			0.6 TORSO -2 10 0
			1 TORSO 0 0 0
			0 RARM -24 0 7
			0.25 RARM 30 0 14
			0.36 RARM 32 0 14
			0.58 RARM -150 -6 14
			0.66 RARM -138 -6 24
			0.74 RARM -152 -6 6
			0.82 RARM -140 -6 22
			1 RARM -24 0 7
			0 WRIST 14 0 0
			0.58 WRIST -20 0 0
			1 WRIST 14 0 0
			0 LARM 0 0 -5
			"""));

		// ===== 近接。黒猫（杖）を基本にする =====
		ALL.put("SWING_A", Clip.upper("""
			0 RELBOW 34 0 0
			0.46 RELBOW -34 0 0 O
			1 RELBOW 0 0 0
			0 RKNEE 10 0 0
			0.46 RKNEE 46 0 0 O
			1 RKNEE 7 0 0
			0 LKNEE 40 0 0
			0.46 LKNEE 12 0 0 O
			1 LKNEE 7 0 0
			0 TORSO 2 34 0
			0.14 TORSO 2 42 0 O
			0.46 TORSO 12 -38 0 O
			0.7 TORSO 12 -42 0
			1 TORSO 0 0 0
			0 RARM -104 62 0
			0.14 RARM -112 74 0 O
			0.46 RARM -70 -46 0 O
			0.7 RARM -58 -58 0 O
			1 RARM -20 0 9
			0 WRIST 20 0 0
			0.46 WRIST 78 0 0 O
			0.7 WRIST 84 0 0
			1 WRIST 44 0 0
			0 LARM -60 -20 0
			0.46 LARM 40 0 -36 O
			1 LARM 0 0 -5
			0 RLEG 10 0 5
			0.46 RLEG -34 0 4 O
			1 RLEG 0 0 3
			0 LLEG -10 0 -5
			0.46 LLEG 32 0 -5 O
			1 LLEG 0 0 -3
			"""));
		ALL.put("SWING_B", Clip.upper("""
			0 RELBOW 30 0 0
			0.46 RELBOW -34 0 0 O
			1 RELBOW 0 0 0
			0 RKNEE 46 0 0
			0.46 RKNEE 14 0 0 O
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.46 LKNEE 44 0 0 O
			1 LKNEE 7 0 0
			0 TORSO 12 -40 0
			0.14 TORSO 14 -46 0 O
			0.46 TORSO -2 40 0 O
			0.7 TORSO -4 44 0
			1 TORSO 0 0 0
			0 RARM -48 -62 0
			0.14 RARM -42 -68 0 O
			0.46 RARM -108 58 0 O
			0.7 RARM -122 76 0 O
			1 RARM -20 0 9
			0 WRIST 80 0 0
			0.46 WRIST 74 0 0
			0.7 WRIST 48 0 0
			1 WRIST 44 0 0
			0 LARM 24 0 -20
			0.46 LARM -34 0 -52 O
			1 LARM 0 0 -5
			0 RLEG -34 0 4
			0.46 RLEG 22 0 6 O
			1 RLEG 0 0 3
			0 LLEG 32 0 -5
			0.46 LLEG -30 0 -6 O
			1 LLEG 0 0 -3
			"""));
		// 三段目: 体を畳んでから踏み込んで突き抜く
		ALL.put("SWING_C", Clip.upper("""
			0 RELBOW 20 0 0
			0.24 RELBOW 30 0 0
			0.48 RELBOW -34 0 0 I
			1 RELBOW 0 0 0
			0 RKNEE 20 0 0
			0.24 RKNEE 34 0 0
			0.48 RKNEE 76 0 0 I
			0.78 RKNEE 72 0 0
			1 RKNEE 7 0 0
			0 LKNEE 20 0 0
			0.48 LKNEE 30 0 0 I
			1 LKNEE 7 0 0
			0 TORSO 8 44 0
			0.24 TORSO 14 58 0 O
			0.48 TORSO 22 -42 0 I
			0.78 TORSO 20 -42 0
			1 TORSO 0 0 0
			0 RARM 20 40 0
			0.24 RARM 46 24 14 O
			0.48 RARM -122 22 0 I
			0.78 RARM -118 20 0
			1 RARM -20 0 9
			0 WRIST -30 0 0
			0.24 WRIST -36 0 0
			0.48 WRIST 88 0 0 I
			0.78 WRIST 90 0 0
			1 WRIST 44 0 0
			0 LARM -80 -10 0
			0.24 LARM -92 -14 0
			0.48 LARM 56 0 -30 I
			1 LARM 0 0 -5
			0 RLEG 20 0 4
			0.24 RLEG 14 0 4
			0.48 RLEG -56 0 3 I
			0.78 RLEG -52 0 3
			1 RLEG 0 0 3
			0 LLEG -16 0 -4
			0.48 LLEG 50 0 -6 I
			0.78 LLEG 46 0 -6
			1 LLEG 0 0 -3
			0.24 ROOT 0 0 0 0 0.6 0
			0.48 ROOT 0 0 0 0 5 0 I
			0.78 ROOT 0 0 0 0 4.4 0
			1 ROOT 0 0 0 0 0 0
			"""));

		// 裁ち切り: 両手で大きく。肩口から左下へ／左下から右上へ／真上から叩きつけ
		ALL.put("SWING_A_9", Clip.upper("""
			0 TORSO -6 40 0
			0.22 TORSO -8 48 0 O
			0.5 TORSO 26 -40 0 I
			0.76 TORSO 28 -44 0
			1 TORSO 0 0 0
			0 RARM -148 34 0
			0.22 RARM -160 40 0 O
			0.5 RARM -58 -34 0 I
			0.76 RARM -46 -40 0
			1 RARM -62 -10 0
			0 WRIST -30 0 0
			0.5 WRIST 66 0 0 I
			0.76 WRIST 78 0 0
			1 WRIST 0 0 0
			0 RLEG 26 0 7
			0.5 RLEG -30 0 6 I
			1 RLEG 0 0 3
			0 LLEG -26 0 -6
			0.5 LLEG 30 0 -7 I
			1 LLEG 0 0 -3
			"""));
		ALL.put("SWING_B_9", Clip.upper("""
			0 TORSO 26 -44 0
			0.22 TORSO 28 -48 0 O
			0.5 TORSO -8 40 0 I
			0.76 TORSO -10 46 0
			1 TORSO 0 0 0
			0 RARM -42 -44 0
			0.22 RARM -36 -48 0 O
			0.5 RARM -120 26 0 I
			0.76 RARM -142 38 0
			1 RARM -62 -10 0
			0 WRIST 82 0 0
			0.5 WRIST 50 0 0 I
			0.76 WRIST 8 0 0
			1 WRIST 0 0 0
			0 RLEG -30 0 6
			0.5 RLEG 24 0 7 I
			1 RLEG 0 0 3
			0 LLEG 30 0 -7
			0.5 LLEG -26 0 -6 I
			1 LLEG 0 0 -3
			"""));
		ALL.put("SWING_C_9", Clip.upper("""
			0 TORSO -16 0 0
			0.34 TORSO -22 0 0 O
			0.54 TORSO 44 0 0 I
			0.8 TORSO 46 0 0
			1 TORSO 0 0 0
			0 RARM -168 -4 0
			0.34 RARM -184 -4 0 O
			0.54 RARM -72 -8 0 I
			0.8 RARM -66 -8 0
			1 RARM -62 -10 0
			0 WRIST -20 0 0
			0.34 WRIST -46 0 0
			0.54 WRIST 74 0 0 I
			0.8 WRIST 76 0 0
			1 WRIST 0 0 0
			0 RLEG 4 0 8
			0.34 RLEG -30 0 8 0 -2 0
			0.54 RLEG -42 0 9 I
			0.8 RLEG -40 0 9
			1 RLEG 0 0 3
			0 LLEG 4 0 -8
			0.54 LLEG 40 0 -9 I
			0.8 LLEG 38 0 -9
			1 LLEG 0 0 -3
			0.34 ROOT 0 0 0 0 -0.6 0
			0.54 ROOT 0 0 0 0 3 0 I
			0.8 ROOT 0 0 0 0 2.8 0
			1 ROOT 0 0 0 0 0 0
			"""));

		// 振り子: 頭上で回して横から／逆回し／縦に一回転
		ALL.put("SWING_A_10", Clip.upper("""
			0 TORSO -4 36 0
			0.5 TORSO 10 -40 0 O
			1 TORSO 0 0 0
			0 RARM -168 20 20
			0.2 RARM -150 60 0
			0.55 RARM -84 -50 0 O
			1 RARM -34 0 10
			0 WRIST 40 0 0
			0.2 WRIST 60 0 0
			0.55 WRIST 92 0 0 O
			1 WRIST 112 0 0
			0 LARM -40 0 -46
			0.55 LARM 24 0 -34
			1 LARM 0 0 -5
			"""));
		ALL.put("SWING_B_10", Clip.upper("""
			0 TORSO 8 -42 0
			0.5 TORSO -4 42 0 O
			1 TORSO 0 0 0
			0 RARM -84 -60 0
			0.2 RARM -120 -56 0
			0.55 RARM -88 66 0 O
			1 RARM -34 0 10
			0 WRIST 92 0 0
			0.55 WRIST 92 0 0
			1 WRIST 112 0 0
			0 LARM 20 0 -26
			0.55 LARM -50 0 -40
			1 LARM 0 0 -5
			"""));
		ALL.put("SWING_C_10", Clip.upper("""
			0 TORSO -8 20 0
			0.35 TORSO -14 26 0
			0.62 TORSO 34 -20 0 I
			1 TORSO 0 0 0
			0 RARM -34 0 12
			0.35 RARM 120 0 12 L
			0.62 RARM 280 0 6 L
			0.8 RARM 296 0 6 O
			1 RARM 326 0 10
			0 WRIST 92 0 0
			0.8 WRIST 92 0 0
			1 WRIST 112 0 0
			0 LARM -50 -10 0
			0.62 LARM 40 0 -30
			1 LARM 0 0 -5
			0.35 RLEG 10 0 5
			0.62 RLEG -40 0 5 I
			1 RLEG 0 0 3
			0.35 LLEG -10 0 -5
			0.62 LLEG 36 0 -6 I
			1 LLEG 0 0 -3
			"""));

		// 風切り: 外からあおぐ／返してあおぐ／両手で前へ押し出す
		ALL.put("SWING_A_11", Clip.upper("""
			0 TORSO -2 38 0
			0.5 TORSO 10 -30 0 O
			1 TORSO 0 0 0
			0 RARM -96 82 0
			0.16 RARM -100 88 -8
			0.5 RARM -86 -34 0 O
			0.7 RARM -80 -44 0
			1 RARM -52 -14 4
			0 WRIST -20 0 0
			0.5 WRIST 34 0 0
			1 WRIST -6 0 0
			0 LARM -20 0 -50
			0.5 LARM 10 0 -70
			1 LARM 0 0 -5
			"""));
		ALL.put("SWING_B_11", Clip.upper("""
			0 TORSO 8 -36 0
			0.5 TORSO -6 40 0 O
			1 TORSO 0 0 0
			0 RARM -78 -58 0
			0.5 RARM -98 70 -10 O
			0.7 RARM -104 82 -14
			1 RARM -52 -14 4
			0 WRIST 40 0 0
			0.5 WRIST -14 0 0
			1 WRIST -6 0 0
			0 LARM -80 30 0
			0.5 LARM -30 0 -76 O
			1 LARM 0 0 -5
			"""));
		ALL.put("SWING_C_11", Clip.upper("""
			0 TORSO -12 20 0
			0.32 TORSO -20 30 0 O
			0.5 TORSO 30 -6 0 I
			0.8 TORSO 28 -6 0
			1 TORSO 0 0 0
			0 RARM -110 -30 0
			0.32 RARM -130 -44 0 O
			0.5 RARM -92 -8 0 I
			0.8 RARM -90 -8 0
			1 RARM -52 -14 4
			0 WRIST -40 0 0
			0.5 WRIST 20 0 0 I
			0.8 WRIST 22 0 0
			1 WRIST -6 0 0
			0 LARM -110 30 0
			0.32 LARM -130 44 0 O
			0.5 LARM -92 10 0 I
			0.8 LARM -90 10 0
			1 LARM 0 0 -5
			0.32 RLEG 14 0 4
			0.5 RLEG 40 0 6 I
			0.8 RLEG 38 0 6
			1 RLEG 0 0 3
			0.32 LLEG -14 0 -4
			0.5 LLEG -42 0 -5 I
			0.8 LLEG -40 0 -5
			1 LLEG 0 0 -3
			"""));

		// ため振り: 引き絞った形から、腰を落として振り抜く
		ALL.put("HEAVY", Clip.upper("""
			0 RKNEE 26 0 0
			0.38 RKNEE 66 0 0 I
			0.72 RKNEE 64 0 0
			1 RKNEE 7 0 0
			0 LKNEE 58 0 0
			0.38 LKNEE 20 0 0 I
			1 LKNEE 7 0 0
			0 RELBOW 20 0 0
			0.38 RELBOW -34 0 0 I
			1 RELBOW 0 0 0
			0 TORSO 6 54 0
			0.12 TORSO 4 64 0 O
			0.38 TORSO 34 -56 0 I
			0.72 TORSO 32 -60 0
			1 TORSO 0 0 0
			0 RARM -130 54 10
			0.12 RARM -140 66 10 O
			0.38 RARM -72 -50 0 I
			0.72 RARM -52 -64 0 O
			1 RARM -22 0 9
			0 WRIST -46 0 0
			0.38 WRIST 80 0 0 I
			0.72 WRIST 88 0 0
			1 WRIST 44 0 0
			0 LARM -70 -30 0
			0.38 LARM 60 0 -44 I
			0.72 LARM 56 0 -44
			1 LARM 0 0 -5
			0 RLEG 34 0 8
			0.38 RLEG -50 0 6 I
			0.72 RLEG -48 0 6
			1 RLEG 0 0 3
			0 LLEG -34 0 -6
			0.38 LLEG 46 0 -8 I
			0.72 LLEG 44 0 -8
			1 LLEG 0 0 -3
			0 ROOT 0 0 0 0 2 0
			0.38 ROOT 0 0 0 0 4.2 0 I
			0.72 ROOT 0 0 0 0 4 0
			1 ROOT 0 0 0 0 0 0
			"""));

		ALL.put("HEAVY_9", ALL.get("HEAVY").without(Rig.LARM));

		// ===== 道具。右手は武器を持ったまま、左手で =====
		ALL.put("SKILL", Clip.upper("""
			0 LELBOW 20 0 0
			0.25 LELBOW -34 0 0 O
			0.5 LELBOW -30 0 0
			1 LELBOW -20 0 0
			0 TORSO 0 -20 0
			0.25 TORSO -6 -34 0 O
			0.5 TORSO 14 30 0 I
			0.75 TORSO 12 26 0
			1 TORSO 0 0 0
			0 LARM 20 0 -20
			0.25 LARM -196 0 -18 O
			0.5 LARM -70 10 0 I
			0.75 LARM -58 14 0
			1 LARM 0 0 -5
			"""));
		// 二つ目: 床へ置く
		ALL.put("SKILL_1", Clip.upper("""
			0 LELBOW 0 0 0
			0.4 LELBOW -30 0 0 O
			1 LELBOW -20 0 0
			0.4 RKNEE 60 0 0 O
			0.65 RKNEE 60 0 0
			1 RKNEE 7 0 0
			0.4 LKNEE 84 0 0 O
			0.65 LKNEE 84 0 0
			1 LKNEE 7 0 0
			0 TORSO 0 0 0
			0.4 TORSO 46 24 0 O
			0.65 TORSO 44 24 0
			1 TORSO 0 0 0
			0 LARM -20 0 -8
			0.4 LARM -64 6 0 O
			0.65 LARM -60 6 0
			1 LARM 0 0 -5
			0.4 ROOT 0 0 0 0 3 0 O
			0.65 ROOT 0 0 0 0 3 0
			1 ROOT 0 0 0 0 0 0
			0.4 RLEG 40 0 5 O
			0.65 RLEG 40 0 5
			1 RLEG 0 0 3
			0.4 LLEG -42 0 -5 O
			0.65 LLEG -42 0 -5
			1 LLEG 0 0 -3
			"""));
		// 三つ目: 前を鋭く指す
		ALL.put("SKILL_2", Clip.upper("""
			0 LELBOW 50 0 0
			0.2 LELBOW 60 0 0
			0.42 LELBOW -40 0 0 I
			0.78 LELBOW -40 0 0
			1 LELBOW -20 0 0
			0 TORSO 0 -30 0
			0.2 TORSO -4 -36 0
			0.42 TORSO 8 40 0 I
			0.78 TORSO 6 40 0
			1 TORSO 0 0 0
			0 LARM -40 50 0
			0.2 LARM -60 64 0
			0.42 LARM -92 -36 0 I
			0.78 LARM -92 -36 0
			1 LARM 0 0 -5
			"""));
		// 四つ目（大技）: 沈んでから両腕を空へ開く
		ALL.put("SKILL_3", Clip.upper("""
			0 LELBOW 40 0 0
			0.28 LELBOW 60 0 0 O
			0.52 LELBOW -34 0 0 I
			1 LELBOW -20 0 0
			0 RELBOW 30 0 0
			0.28 RELBOW 50 0 0 O
			0.52 RELBOW -34 0 0 I
			1 RELBOW 0 0 0
			0.28 RKNEE 74 0 0 O
			0.52 RKNEE 4 0 0 I
			1 RKNEE 7 0 0
			0.28 LKNEE 74 0 0 O
			0.52 LKNEE 4 0 0 I
			1 LKNEE 7 0 0
			0 TORSO 20 0 0
			0.28 TORSO 34 0 0 O
			0.52 TORSO -20 0 0 I
			0.82 TORSO -18 0 0
			1 TORSO 0 0 0
			0 RARM -40 -20 0
			0.28 RARM -60 -40 0 O
			0.52 RARM -160 0 38 I
			0.82 RARM -158 0 42
			1 RARM -20 0 6
			0 WRIST 40 0 0
			0.52 WRIST 74 0 0
			1 WRIST 40 0 0
			0 LARM -40 20 0
			0.28 LARM -60 40 0 O
			0.52 LARM -160 0 -38 I
			0.82 LARM -158 0 -42
			1 LARM 0 0 -5
			0 ROOT 0 0 0 0 1 0
			0.28 ROOT 0 0 0 0 2 0 O
			0.52 ROOT 0 0 0 0 0 0 I
			1 ROOT 0 0 0 0 0 0
			0.28 RLEG -34 0 6 O
			0.52 RLEG 0 0 8 I
			1 RLEG 0 0 3
			0.28 LLEG 34 0 -6 O
			0.52 LLEG 0 0 -8 I
			1 LLEG 0 0 -3
			"""));

		// ===== 不意打ち。人形の背中を取った時だけ。時刻は Takedown の「触れる」「止める」に合わせる =====
		// 黒猫: 背のぜんまい穴へ杖を差し、鍵のように逆へ巻いて引き抜く
		ALL.put("TAKEDOWN_8", Clip.body(false, 0, 0, 0.5, """
			0 ROOT 0 0 0 0 1 0
			0.16 ROOT 0 0 0 0 1.5 0 O
			0.31 ROOT 4 0 0 0 4.4 0 I
			0.62 ROOT 4 0 0 0 4 0
			0.75 ROOT -4 0 0 0 1.5 0 I
			1 ROOT 0 0 0
			0 TORSO 8 20 0
			0.16 TORSO 6 46 0 O
			0.31 TORSO 16 -24 0 I
			0.46 TORSO 17 -14 6
			0.62 TORSO 18 -26 -8
			0.75 TORSO -8 48 0 I
			0.88 TORSO -4 40 0
			1 TORSO 0 0 0
			0 HEAD 6 0 0
			0.31 HEAD 8 14 0
			0.62 HEAD 14 16 8
			0.75 HEAD 4 -30 0
			1 HEAD 0 0 0
			0 RARM -10 20 8
			0.16 RARM 34 20 14 O
			0.31 RARM -96 14 0 I
			0.62 RARM -94 18 0
			0.75 RARM -8 0 58 I
			0.88 RARM -20 0 40
			1 RARM -18 0 9
			0 RELBOW 20 0 0
			0.31 RELBOW -34 0 0 I
			0.62 RELBOW -30 0 0
			0.75 RELBOW 10 0 0
			1 RELBOW 0 0 0
			0 WRIST 30 0 0
			0.16 WRIST 6 0 0
			0.31 WRIST 82 0 0 I
			0.44 WRIST 82 -120 0 O
			0.48 WRIST 82 -120 0
			0.62 WRIST 82 -300 0 O
			0.75 WRIST 34 -360 0
			1 WRIST 44 -360 0
			0 LARM -30 0 -16
			0.16 LARM -70 0 -14
			0.31 LARM 30 0 -46 I
			0.44 LARM -60 34 0
			0.62 LARM -72 30 0
			0.75 LARM -84 -20 -10 I
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.62 LELBOW 24 0 0
			1 LELBOW -10 0 0
			0 RLEG 0 0 4
			0.16 RLEG 18 0 4
			0.31 RLEG -52 0 4 I
			0.62 RLEG -50 0 4
			0.75 RLEG -20 0 8 I
			1 RLEG 0 0 3
			0 LLEG 0 0 -4
			0.31 LLEG 44 0 -7 I
			0.62 LLEG 42 0 -7
			0.75 LLEG 24 0 -9 I
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.31 RKNEE 58 0 0 I
			0.62 RKNEE 54 0 0
			0.75 RKNEE 14 0 0
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.31 LKNEE 20 0 0 I
			0.62 LKNEE 22 0 0
			0.75 LKNEE 40 0 0
			1 LKNEE 7 0 0
			"""));
		// 裁ち切り: 伸び上がって頭の上の操り糸を断ち、背を向けて鋏を担ぐ
		ALL.put("TAKEDOWN_9", Clip.body(false, 0, 0, 0.7, """
			0 ROOT 0 0 0 0 1 0
			0.2 ROOT 0 0 0 0 4 0 O
			0.36 ROOT 4 0 0 0 -5 0 I
			0.46 ROOT 2 0 0 0 -4 0
			0.6 ROOT 0 0 0 0 1 0 I
			0.78 ROOT 0 70 0 0 1 0
			0.86 ROOT 0 74 0 0 0.6 0
			1 ROOT 0 0 0
			0 TORSO 14 0 0
			0.2 TORSO 26 0 0 O
			0.36 TORSO -12 0 0 I
			0.46 TORSO -8 0 0
			0.6 TORSO 14 0 0
			0.78 TORSO -4 20 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.2 HEAD -34 0 0
			0.46 HEAD -26 0 0
			0.6 HEAD 10 0 0
			0.78 HEAD 6 -58 0
			0.9 HEAD 6 -58 0
			1 HEAD 0 0 0
			0 RARM -50 -10 0
			0.2 RARM -34 -14 0 O
			0.36 RARM -140 -8 0 I
			0.46 RARM -132 -8 0
			0.6 RARM -96 -10 0
			0.78 RARM -80 -20 0 I
			1 RARM -62 -10 0
			0 RELBOW 0 0 0
			0.2 RELBOW 40 0 0
			0.36 RELBOW -30 0 0 I
			0.6 RELBOW 10 0 0
			0.78 RELBOW 46 0 0
			1 RELBOW 20 0 0
			0 WRIST 40 0 0
			0.2 WRIST 20 0 0
			0.36 WRIST 98 0 0 I
			0.4 WRIST 98 70 0 I
			0.46 WRIST 96 80 0
			0.6 WRIST 90 40 0
			0.78 WRIST -52 0 0 I
			1 WRIST -30 0 0
			0 RLEG 0 0 5
			0.2 RLEG -40 0 6 O
			0.36 RLEG 6 0 4 I
			0.46 RLEG 10 0 4
			0.6 RLEG -30 0 6
			0.78 RLEG -6 0 9
			1 RLEG 0 0 3
			0 LLEG 0 0 -5
			0.2 LLEG 38 0 -6 O
			0.36 LLEG 26 0 -4 I
			0.46 LLEG 20 0 -4
			0.6 LLEG 28 0 -6
			0.78 LLEG 6 0 -9
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.2 RKNEE 74 0 0 O
			0.36 RKNEE 6 0 0 I
			0.6 RKNEE 46 0 0
			0.78 RKNEE 8 0 0
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.2 LKNEE 64 0 0 O
			0.36 LKNEE 50 0 0 I
			0.6 LKNEE 40 0 0
			0.78 LKNEE 8 0 0
			1 LKNEE 7 0 0
			"""));
		// 振り子: 鎖を胴へ回し、身を翻して引く。人形は独楽になる
		ALL.put("TAKEDOWN_10", Clip.body(false, 0, 0, 1, """
			0 ROOT 0 0 0 0 1 0
			0.28 ROOT 4 0 0 0 2.4 0 O
			0.5 ROOT -10 0 0 0 4 0 O
			0.61 ROOT 2 -120 0 0 2 0 I
			0.83 ROOT 4 -350 0 0 2 0 O
			1 ROOT 0 -360 0
			0 TORSO 0 44 0
			0.28 TORSO 14 -42 0 O
			0.4 TORSO 10 0 0
			0.5 TORSO -12 6 0 O
			0.61 TORSO 14 40 0 I
			0.83 TORSO 8 -10 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.5 HEAD 10 0 0
			0.61 HEAD 6 30 0
			0.83 HEAD 4 0 0
			1 HEAD 0 0 0
			0 RARM -140 60 0
			0.28 RARM -86 -44 0 O
			0.4 RARM -84 -6 0
			0.5 RARM -52 -16 0 O
			0.61 RARM -40 0 74 I
			0.83 RARM -22 0 88
			1 RARM -34 0 10
			0 RELBOW 0 0 0
			0.4 RELBOW -34 0 0
			0.5 RELBOW 50 0 0
			0.61 RELBOW -34 0 0 I
			1 RELBOW 0 0 0
			0 WRIST 40 0 0
			0.28 WRIST 90 0 0 O
			0.5 WRIST 66 0 0
			0.61 WRIST 92 0 0
			0.83 WRIST 92 0 0
			1 WRIST 112 0 0
			0 LARM -20 0 -50
			0.28 LARM -50 0 -40
			0.4 LARM -84 -14 0 O
			0.5 LARM -56 16 0 O
			0.61 LARM 20 0 -60 I
			0.83 LARM -10 0 -70
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.4 LELBOW -30 0 0
			0.5 LELBOW 50 0 0
			0.61 LELBOW -20 0 0
			1 LELBOW -10 0 0
			0 RLEG 6 0 6
			0.28 RLEG -34 0 6 O
			0.5 RLEG -48 0 7
			0.61 RLEG 10 0 14
			0.83 RLEG -20 0 12
			1 RLEG 0 0 3
			0 LLEG -6 0 -6
			0.28 LLEG 32 0 -6 O
			0.5 LLEG 34 0 -8
			0.61 LLEG -24 0 -12
			0.83 LLEG 24 0 -12
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.5 RKNEE 16 0 0
			0.61 RKNEE 30 0 0
			0.83 RKNEE 40 0 0
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.5 LKNEE 66 0 0
			0.61 LKNEE 40 0 0
			0.83 LKNEE 24 0 0
			1 LKNEE 7 0 0
			"""));
		// 風切り: 腰へ低く当て、下からあおいで浮かせ、振り下ろして風を止める
		ALL.put("TAKEDOWN_11", Clip.body(false, 0, 0, 1.2, """
			0 ROOT 0 0 0 0 1 0
			0.25 ROOT 6 0 0 0 4.6 0 I
			0.44 ROOT -4 0 0 0 -4 0 O
			0.66 ROOT -2 0 0 0 -2 0
			0.81 ROOT 4 0 0 0 4 0 I
			1 ROOT 0 0 0
			0 TORSO 10 24 0
			0.12 TORSO 12 36 0
			0.25 TORSO 30 -26 0 I
			0.44 TORSO -16 30 0 O
			0.66 TORSO -14 34 0
			0.81 TORSO 26 -30 0 I
			0.9 TORSO 24 -30 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.25 HEAD -14 14 0
			0.44 HEAD -30 -14 0
			0.66 HEAD -28 -18 0
			0.81 HEAD 0 16 0
			1 HEAD 0 0 0
			0 RARM -20 30 0
			0.12 RARM -14 46 14
			0.25 RARM -58 8 0 I
			0.44 RARM -168 0 12 O
			0.66 RARM -176 0 20
			0.81 RARM -66 -26 0 I
			0.9 RARM -62 -28 0
			1 RARM -52 -14 4
			0 RELBOW 30 0 0
			0.25 RELBOW -34 0 0 I
			0.44 RELBOW -34 0 0
			1 RELBOW 0 0 0
			0 WRIST 40 0 0
			0.12 WRIST -10 0 0
			0.25 WRIST 60 0 0 I
			0.44 WRIST 30 0 0 O
			0.66 WRIST 10 0 40
			0.81 WRIST 52 0 0 I
			0.9 WRIST 52 0 0
			1 WRIST -6 0 0
			0 LARM -40 0 -20
			0.25 LARM 40 0 -30 I
			0.44 LARM -30 0 -84 O
			0.66 LARM -40 0 -92
			0.81 LARM 46 0 -44 I
			0.9 LARM 44 0 -44
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.44 LELBOW -34 0 0
			1 LELBOW -10 0 0
			0 RLEG -10 0 5
			0.25 RLEG -58 0 5 I
			0.44 RLEG -8 0 3 O
			0.66 RLEG -4 0 3
			0.81 RLEG -48 0 6 I
			1 RLEG 0 0 3
			0 LLEG 10 0 -5
			0.25 LLEG 48 0 -7 I
			0.44 LLEG 24 0 -4 O
			0.66 LLEG 30 0 -4
			0.81 LLEG 44 0 -7 I
			1 LLEG 0 0 -3
			0 RKNEE 20 0 0
			0.25 RKNEE 78 0 0 I
			0.44 RKNEE 4 0 0 O
			0.66 RKNEE 4 0 0
			0.81 RKNEE 62 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 20 0 0
			0.25 LKNEE 34 0 0 I
			0.44 LKNEE 58 0 0 O
			0.66 LKNEE 66 0 0
			0.81 LKNEE 26 0 0 I
			1 LKNEE 7 0 0
			"""));
		HandClips.add(ALL);
		SkillClipsA.add(ALL);
		InkStageClips.add(ALL);
	}
}
