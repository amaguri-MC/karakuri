package amaguri.karakuri.view;

import java.util.Map;

/** 新しい武器の動作（MC非依存）。打出・十尺・一筆・幕引きの振りと不意打ち、飛び道具8種の投げ・装填。表の書き方は Clips と同じ。 */
final class HandClips {
	private HandClips() {}

	/** 左右を裏返した表。 */
	private static String mirror(String table) {
		StringBuilder out = new StringBuilder();
		for (String line : table.strip().split("\n")) {
			String[] w = line.strip().split("\\s+");
			w[1] = switch (w[1]) {
				case "RARM" -> "LARM";
				case "LARM" -> "RARM";
				case "WRIST" -> "LWRIST";
				case "LWRIST" -> "WRIST";
				case "RELBOW" -> "LELBOW";
				case "LELBOW" -> "RELBOW";
				case "RLEG" -> "LLEG";
				case "LLEG" -> "RLEG";
				case "RKNEE" -> "LKNEE";
				case "LKNEE" -> "RKNEE";
				default -> w[1];
			};
			// 横のひねりと傾き、横のずれだけ逆にする
			for (int i : new int[] {3, 4, 5}) {
				if (i < w.length && !Character.isLetter(w[i].charAt(0))) w[i] = String.valueOf(-Double.parseDouble(w[i]));
			}
			out.append(String.join(" ", w)).append('\n');
		}
		return out.toString();
	}

	/** 右腕の行を左腕にも写す（両手を同時に使う動き）。 */
	private static String both(String arm) {
		return arm.strip() + "\n" + mirror(arm);
	}

	static void add(Map<String, Clip> all) {
		mallets(all);
		ruler(all);
		brush(all);
		clappers(all);
		guns(all);
	}

	// ===== 双小槌 打出: 右、左、両方。打つたびに体ごと前へ沈む =====

	private static void mallets(Map<String, Clip> all) {
		String knock = """
			0 TORSO -6 40 -4
			0.16 TORSO -8 46 -4 O
			0.46 TORSO 24 -34 6 I
			0.66 TORSO 20 -36 4
			1 TORSO 0 0 0
			0 RARM -140 36 14
			0.16 RARM -158 34 16 O
			0.46 RARM -58 -22 0 I
			0.6 RARM -74 -20 0 O
			1 RARM -60 -4 4
			0 RELBOW 40 0 0
			0.16 RELBOW 64 0 0 O
			0.46 RELBOW -34 0 0 I
			1 RELBOW 20 0 0
			0 WRIST -50 0 0
			0.16 WRIST -70 0 0
			0.46 WRIST 62 0 0 I
			0.6 WRIST 40 0 0 O
			1 WRIST -20 0 0
			0 LARM -50 -10 -14
			0.46 LARM 26 0 -34 O
			1 LARM -30 0 -16
			0 LELBOW 20 0 0
			0.46 LELBOW 50 0 0 O
			1 LELBOW 10 0 0
			0 LWRIST 10 0 0
			0.46 LWRIST -20 0 0
			1 LWRIST 20 0 0
			0 RLEG 16 0 5
			0.46 RLEG -34 0 5 I
			1 RLEG 0 0 3
			0 LLEG -16 0 -5
			0.46 LLEG 34 0 -6 I
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.46 RKNEE 48 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 30 0 0
			0.46 LKNEE 12 0 0 I
			1 LKNEE 7 0 0
			""";
		all.put("SWING_A_20", Clip.upper(knock));
		all.put("SWING_B_20", Clip.upper(mirror(knock)));
		all.put("SWING_C_20", Clip.upper("""
			0 TORSO -12 0 0
			0.24 TORSO -22 0 0 O
			0.48 TORSO 42 0 0 I
			0.72 TORSO 38 0 0
			1 TORSO 0 0 0
			0 RLEG 10 0 9
			0.48 RLEG -44 0 11 I
			0.72 RLEG -40 0 11
			1 RLEG 0 0 3
			0 LLEG 10 0 -9
			0.48 LLEG 30 0 -11 I
			0.72 LLEG 28 0 -11
			1 LLEG 0 0 -3
			0.24 RKNEE 10 0 0
			0.48 RKNEE 70 0 0 I
			0.72 RKNEE 66 0 0
			1 RKNEE 7 0 0
			0.24 LKNEE 10 0 0
			0.48 LKNEE 40 0 0 I
			1 LKNEE 7 0 0
			""" + both("""
			0 RARM -140 16 12
			0.24 RARM -186 10 14 O
			0.48 RARM -62 -10 0 I
			0.6 RARM -74 -6 0 O
			1 RARM -56 0 4
			0 RELBOW 30 0 0
			0.24 RELBOW 56 0 0 O
			0.48 RELBOW -34 0 0 I
			1 RELBOW 10 0 0
			0 WRIST -40 0 0
			0.24 WRIST -66 0 0 O
			0.48 WRIST 70 0 0 I
			0.6 WRIST 48 0 0
			1 WRIST -10 0 0
			""")));
		// ため: 二つの頭を打ち合わせてから、床が鳴るほど叩きつける
		all.put("HEAVY_20", Clip.upper("""
			0 TORSO -14 0 0
			0.16 TORSO -24 0 0 O
			0.4 TORSO 52 0 0 I
			0.74 TORSO 50 0 0
			1 TORSO 0 0 0
			0 ROOT 0 0 0 0 0 0
			0.16 ROOT 0 0 0 0 -3 0 O
			0.4 ROOT 0 0 0 0 5 0 I
			0.74 ROOT 0 0 0 0 4.6 0
			1 ROOT 0 0 0
			0.16 RLEG -20 0 10
			0.4 RLEG -70 0 14 I
			0.74 RLEG -66 0 14
			1 RLEG 0 0 3
			0.16 LLEG 16 0 -10
			0.4 LLEG 30 0 -14 I
			0.74 LLEG 28 0 -14
			1 LLEG 0 0 -3
			0.16 RKNEE 30 0 0
			0.4 RKNEE 88 0 0 I
			0.74 RKNEE 84 0 0
			1 RKNEE 7 0 0
			0.16 LKNEE 20 0 0
			0.4 LKNEE 78 0 0 I
			0.74 LKNEE 74 0 0
			1 LKNEE 7 0 0
			""" + both("""
			0 RARM -158 14 8
			0.16 RARM -192 -8 0 O
			0.4 RARM -50 -6 0 I
			0.74 RARM -46 -6 0
			1 RARM -30 0 6
			0 RELBOW 30 0 0
			0.16 RELBOW 40 0 0
			0.4 RELBOW -36 0 0 I
			0.74 RELBOW -34 0 0
			1 RELBOW 0 0 0
			0 WRIST -50 0 0
			0.16 WRIST -30 -24 0
			0.4 WRIST 18 0 0 I
			0.74 WRIST 16 0 0
			1 WRIST 20 0 0
			""")));
		// 空中: 前へ一回転しながら両方で打ち下ろす
		all.put("SPIN_20", Clip.body(true, 0, 0, 1, """
			0 ROOT -14 0 0 0 0 0
			0.16 ROOT 0 0 0 0 -2 0 O
			0.62 ROOT 330 0 0 0 -2 0 L
			0.76 ROOT 372 0 0 0 1 0 O
			1 ROOT 360 0 0 0 0 0
			0 TORSO -10 0 0
			0.3 TORSO 40 0 0 O
			0.7 TORSO 30 0 0
			1 TORSO 0 0 0
			0 RLEG -10 0 6
			0.3 RLEG -96 0 8 O
			0.62 RLEG -60 0 10
			1 RLEG 0 0 4
			0 LLEG 10 0 -6
			0.3 LLEG -80 0 -8 O
			0.62 LLEG 10 0 -10
			1 LLEG 0 0 -4
			0.3 RKNEE 100 0 0 O
			0.7 RKNEE 40 0 0
			1 RKNEE 8 0 0
			0.3 LKNEE 100 0 0 O
			0.7 LKNEE 30 0 0
			1 LKNEE 8 0 0
			""" + both("""
			0 RARM -150 14 12
			0.4 RARM -170 14 14
			0.66 RARM -66 -8 0 I
			1 RARM -40 0 6
			0 RELBOW 20 0 0
			0.66 RELBOW -34 0 0
			1 RELBOW 0 0 0
			0 WRIST -50 0 0
			0.4 WRIST -40 0 0
			0.66 WRIST 70 0 0 I
			1 WRIST 20 0 0
			""")));
		// 不意打ち: 右、左、右、最後に両方。だるま落としのように、打つたび人形が縮む
		all.put("TAKEDOWN_20", Clip.body(false, 0, 0, 0.6, """
			0 ROOT 0 0 0 0 1 0
			0.18 ROOT 0 0 0 0 -1 0 O
			0.3 ROOT 4 -10 0 0 1 0 I
			0.46 ROOT 4 12 0 0 1.6 0
			0.6 ROOT 4 -10 0 0 2 0
			0.7 ROOT -6 0 0 0 -5 0 O
			0.82 ROOT 8 0 0 0 6 0 I
			0.92 ROOT 6 0 0 0 5 0
			1 ROOT 0 0 0
			0 TORSO 6 20 0
			0.18 TORSO -4 36 0 O
			0.3 TORSO 22 -26 0 I
			0.38 TORSO 6 -34 0 O
			0.46 TORSO 22 26 0 I
			0.53 TORSO 6 34 0 O
			0.6 TORSO 24 -24 0 I
			0.7 TORSO -22 0 0 O
			0.82 TORSO 40 0 0 I
			0.92 TORSO 36 0 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.3 HEAD 10 14 0
			0.46 HEAD 12 -14 0
			0.6 HEAD 14 14 0
			0.7 HEAD 18 0 0
			0.82 HEAD 6 0 0
			1 HEAD 0 0 0
			0 RARM -80 20 10
			0.18 RARM -160 30 16 O
			0.3 RARM -78 -18 0 I
			0.46 RARM -120 34 14 O
			0.53 RARM -150 34 16
			0.6 RARM -72 -18 0 I
			0.7 RARM -186 8 12 O
			0.82 RARM -54 -10 0 I
			0.92 RARM -52 -8 0
			1 RARM -60 0 6
			0 LARM -30 -10 -12
			0.3 LARM -110 -34 -14 O
			0.38 LARM -152 -34 -16
			0.46 LARM -74 18 0 I
			0.6 LARM -120 -20 -14 O
			0.7 LARM -186 -8 -12 O
			0.82 LARM -54 10 0 I
			0.92 LARM -52 8 0
			1 LARM -20 0 -12
			0 RELBOW 20 0 0
			0.18 RELBOW 60 0 0
			0.3 RELBOW -30 0 0 I
			0.53 RELBOW 60 0 0
			0.6 RELBOW -30 0 0 I
			0.82 RELBOW -34 0 0
			1 RELBOW 20 0 0
			0 LELBOW 10 0 0
			0.38 LELBOW 60 0 0
			0.46 LELBOW -30 0 0 I
			0.7 LELBOW 30 0 0
			0.82 LELBOW -34 0 0
			1 LELBOW 0 0 0
			0 WRIST -20 0 0
			0.18 WRIST -60 0 0
			0.3 WRIST 58 0 0 I
			0.38 WRIST 20 0 0 O
			0.53 WRIST -60 0 0
			0.6 WRIST 56 0 0 I
			0.7 WRIST -50 0 0 O
			0.82 WRIST 64 0 0 I
			0.92 WRIST 60 0 0
			1 WRIST -60 0 0
			0 LWRIST 30 0 0
			0.38 LWRIST -60 0 0
			0.46 LWRIST 58 0 0 I
			0.7 LWRIST -50 0 0 O
			0.82 LWRIST 64 0 0 I
			0.92 LWRIST 60 0 0
			1 LWRIST 46 0 0
			0 RLEG 0 0 5
			0.3 RLEG -26 0 6 I
			0.6 RLEG -30 0 8
			0.7 RLEG -8 0 8 O
			0.82 RLEG -60 0 12 I
			0.92 RLEG -56 0 12
			1 RLEG 0 0 3
			0 LLEG 0 0 -5
			0.3 LLEG 24 0 -6 I
			0.6 LLEG 24 0 -8
			0.7 LLEG 18 0 -8 O
			0.82 LLEG 26 0 -12 I
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.6 RKNEE 38 0 0
			0.7 RKNEE 8 0 0
			0.82 RKNEE 82 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.6 LKNEE 14 0 0
			0.7 LKNEE 44 0 0
			0.82 LKNEE 62 0 0 I
			1 LKNEE 7 0 0
			"""));
	}

	// ===== 折れ尺 十尺: 突き伸ばす、払う、板ごと倒す =====

	private static void ruler(Map<String, Clip> all) {
		all.put("SWING_A_21", Clip.upper("""
			0 TORSO 2 46 0
			0.2 TORSO 0 56 0 O
			0.42 TORSO 16 -52 0 I
			0.68 TORSO 16 -54 0
			1 TORSO 0 0 0
			0 RARM 30 20 10
			0.2 RARM 44 24 12 O
			0.42 RARM -90 50 0 I
			0.68 RARM -90 52 0
			1 RARM -20 10 12
			0 RELBOW 50 0 0
			0.2 RELBOW 66 0 0
			0.42 RELBOW -36 0 0 I
			0.68 RELBOW -36 0 0
			1 RELBOW 0 0 0
			0 WRIST -44 -50 0
			0.2 WRIST -58 -56 0
			0.42 WRIST 82 0 0 I
			0.68 WRIST 82 0 0
			1 WRIST 6 14 0
			0 LARM -90 20 0
			0.2 LARM -96 24 0
			0.42 LARM 50 0 -34 I
			0.68 LARM 48 0 -34
			1 LARM 0 0 -5
			0 RLEG 26 0 5
			0.42 RLEG -48 0 4 I
			0.68 RLEG -46 0 4
			1 RLEG 0 0 3
			0 LLEG -20 0 -5
			0.42 LLEG 46 0 -7 I
			0.68 LLEG 44 0 -7
			1 LLEG 0 0 -3
			0 RKNEE 20 0 0
			0.42 RKNEE 62 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 40 0 0
			0.42 LKNEE 10 0 0 I
			1 LKNEE 7 0 0
			"""));
		all.put("SWING_B_21", Clip.upper("""
			0 TORSO 8 -58 0
			0.2 TORSO 8 -66 0 O
			0.52 TORSO 4 56 0 I
			0.74 TORSO 2 62 0
			1 TORSO 0 0 0
			0 RARM -70 -56 0
			0.2 RARM -68 -62 0 O
			0.52 RARM -86 38 0 I
			0.74 RARM -88 50 0
			1 RARM -20 10 12
			0 RELBOW 0 0 0
			0.52 RELBOW -36 0 0 I
			1 RELBOW 0 0 0
			0 WRIST 84 0 0
			0.52 WRIST 84 0 0
			0.74 WRIST 70 0 0
			1 WRIST 6 14 0
			0 LARM -30 0 -30
			0.52 LARM -20 0 -80 I
			0.74 LARM -16 0 -84
			1 LARM 0 0 -5
			0 RLEG -40 0 6
			0.52 RLEG 10 0 12 I
			1 RLEG 0 0 3
			0 LLEG 34 0 -6
			0.52 LLEG -20 0 -12 I
			1 LLEG 0 0 -3
			0 RKNEE 50 0 0
			0.52 RKNEE 30 0 0
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.52 LKNEE 44 0 0
			1 LKNEE 7 0 0
			"""));
		all.put("SWING_C_21", Clip.upper("""
			0 TORSO -8 10 0
			0.3 TORSO -20 6 0 O
			0.52 TORSO 34 -10 0 I
			0.8 TORSO 32 -10 0
			1 TORSO 0 0 0
			0 RARM -120 0 6
			0.3 RARM -176 0 6 O
			0.52 RARM -92 0 0 I
			0.8 RARM -88 0 0
			1 RARM -20 10 12
			0 RELBOW 30 0 0
			0.3 RELBOW -30 0 0
			0.52 RELBOW -36 0 0
			1 RELBOW 0 0 0
			0 WRIST 60 0 0
			0.3 WRIST 78 0 0
			0.52 WRIST 66 0 0 I
			0.8 WRIST 66 0 0
			1 WRIST 6 14 0
			0 LARM -120 10 0
			0.3 LARM -170 14 0 O
			0.52 LARM -70 24 0 I
			0.8 LARM -64 24 0
			1 LARM 0 0 -5
			0.3 RLEG 10 0 6
			0.52 RLEG -50 0 7 I
			0.8 RLEG -46 0 7
			1 RLEG 0 0 3
			0.3 LLEG -10 0 -6
			0.52 LLEG 44 0 -8 I
			1 LLEG 0 0 -3
			0.52 RKNEE 70 0 0 I
			0.8 RKNEE 66 0 0
			1 RKNEE 7 0 0
			0.52 LKNEE 16 0 0 I
			1 LKNEE 7 0 0
			"""));
		// ため: 一気に十尺まで突き出し、先のかぎで手繰り寄せる
		all.put("HEAVY_21", Clip.upper("""
			0 TORSO 4 54 0
			0.12 TORSO 2 62 0 O
			0.34 TORSO 24 -58 0 I
			0.56 TORSO 24 -60 0
			0.8 TORSO -20 40 0 I
			1 TORSO 0 0 0
			0 RARM 48 20 10
			0.12 RARM 56 24 12
			0.34 RARM -92 56 0 I
			0.56 RARM -92 58 0
			0.8 RARM 10 30 14 I
			1 RARM -20 10 12
			0 RELBOW 50 0 0
			0.34 RELBOW -36 0 0 I
			0.56 RELBOW -36 0 0
			0.8 RELBOW 70 0 0 I
			1 RELBOW 0 0 0
			0 WRIST -62 -54 0
			0.34 WRIST 78 0 0 I
			0.56 WRIST 78 0 0
			0.8 WRIST -10 -40 0 I
			1 WRIST 6 14 0
			0 LARM -84 40 0
			0.34 LARM 60 0 -36 I
			0.56 LARM 56 0 -36
			0.8 LARM -80 10 0 I
			1 LARM 0 0 -5
			0 RLEG 30 0 6
			0.34 RLEG -62 0 4 I
			0.56 RLEG -60 0 4
			0.8 RLEG -30 0 6 I
			1 RLEG 0 0 3
			0 LLEG -30 0 -6
			0.34 LLEG 56 0 -7 I
			0.56 LLEG 54 0 -7
			0.8 LLEG 24 0 -8 I
			1 LLEG 0 0 -3
			0 RKNEE 20 0 0
			0.34 RKNEE 74 0 0 I
			0.56 RKNEE 72 0 0
			0.8 RKNEE 6 0 0
			1 RKNEE 7 0 0
			0 LKNEE 50 0 0
			0.34 LKNEE 14 0 0 I
			0.8 LKNEE 66 0 0
			1 LKNEE 7 0 0
			"""));
		// 空中: 頭の上で尺を水車のように回す
		all.put("SPIN_21", Clip.body(true, 0, 0, 1, """
			0 ROOT 6 40 0 0 0 0
			0.12 ROOT 4 30 0 0 -1 0 O
			0.76 ROOT 4 -650 0 0 -1 0 L
			1 ROOT 0 -720 0 0 0 0 O
			0 TORSO 6 20 0
			0.76 TORSO 2 0 0
			1 TORSO 0 0 0
			0 RARM -120 0 14
			0.14 RARM -174 0 -4 O
			0.76 RARM -174 0 -4
			1 RARM -20 10 12
			0 RELBOW 0 0 0
			0.14 RELBOW -34 0 0
			0.76 RELBOW -34 0 0
			1 RELBOW 0 0 0
			0 WRIST 60 0 0
			0.14 WRIST 170 0 0
			0.76 WRIST 170 0 0
			1 WRIST 6 14 0
			0 LARM -40 0 -50
			0.14 LARM -20 0 -76 O
			0.76 LARM -14 0 -80
			1 LARM 0 0 -5
			0 RLEG 0 0 4
			0.2 RLEG -60 0 6 O
			0.76 RLEG -50 0 6
			1 RLEG 0 0 3
			0 LLEG 0 0 -4
			0.2 LLEG 16 0 -4 O
			0.76 LLEG 14 0 -4
			1 LLEG 0 0 -3
			0.2 RKNEE 96 0 0 O
			0.76 RKNEE 84 0 0
			1 RKNEE 8 0 0
			0.2 LKNEE 14 0 0
			1 LKNEE 8 0 0
			"""));
		// 不意打ち: 肩越しに尺を伸ばしてあごへ掛け、背負うように引き倒す
		all.put("TAKEDOWN_21", Clip.body(false, 0, 0, 0.6, """
			0 ROOT 0 0 0 0 1 0
			0.16 ROOT 0 0 0 0 3 0 O
			0.33 ROOT 4 0 0 0 1 0 I
			0.5 ROOT 0 0 0 0 1.4 0
			0.62 ROOT -12 30 0 0 3 0 I
			0.78 ROOT 12 160 0 0 4.4 0 O
			0.88 ROOT 10 170 0 0 4 0
			1 ROOT 0 360 0
			0 TORSO 8 30 0
			0.16 TORSO 14 48 0 O
			0.33 TORSO 4 -40 0 I
			0.5 TORSO 0 -36 0
			0.62 TORSO -18 24 0 I
			0.78 TORSO 44 -14 0 O
			0.88 TORSO 40 -12 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.33 HEAD -12 26 0
			0.5 HEAD -10 24 0
			0.78 HEAD 16 30 0
			1 HEAD 0 0 0
			0 RARM -10 20 10
			0.16 RARM 30 24 12 O
			0.33 RARM -112 32 0 I
			0.5 RARM -110 28 0
			0.62 RARM -136 10 0 I
			0.78 RARM -96 -12 0 O
			0.88 RARM -92 -12 0
			1 RARM -20 10 12
			0 RELBOW 30 0 0
			0.16 RELBOW 60 0 0
			0.33 RELBOW -36 0 0 I
			0.62 RELBOW 30 0 0
			0.78 RELBOW 10 0 0
			1 RELBOW 0 0 0
			0 WRIST 0 0 0
			0.16 WRIST -44 -40 0
			0.33 WRIST 100 0 0 I
			0.42 WRIST 94 0 0
			0.5 WRIST 92 0 0
			0.62 WRIST 30 0 0
			0.78 WRIST 0 0 0
			0.88 WRIST 0 0 0
			1 WRIST 6 14 0
			0 LARM -30 0 -10
			0.33 LARM 40 0 -30 I
			0.5 LARM -90 20 0 O
			0.62 LARM -136 -10 0 I
			0.78 LARM -96 12 0 O
			0.88 LARM -90 12 0
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.62 LELBOW 30 0 0
			1 LELBOW -10 0 0
			0 RLEG 10 0 5
			0.16 RLEG 20 0 5
			0.33 RLEG -36 0 4 I
			0.5 RLEG -32 0 4
			0.62 RLEG 10 0 12
			0.78 RLEG -40 0 12
			1 RLEG 0 0 3
			0 LLEG -10 0 -5
			0.33 LLEG 34 0 -6 I
			0.5 LLEG 32 0 -6
			0.62 LLEG -20 0 -12
			0.78 LLEG 26 0 -12
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.16 RKNEE 40 0 0
			0.33 RKNEE 36 0 0
			0.78 RKNEE 56 0 0
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.16 LKNEE 44 0 0
			0.33 LKNEE 10 0 0
			0.62 LKNEE 40 0 0
			0.78 LKNEE 30 0 0
			1 LKNEE 7 0 0
			"""));
	}

	// ===== 大筆 一筆: 払い、はね、横一文字。左手は柄を追う =====

	private static void brush(Map<String, Clip> all) {
		all.put("SWING_A_22", Clip.upper("""
			0 TORSO -8 34 -6
			0.2 TORSO -12 44 -8 O
			0.52 TORSO 28 -42 8 I
			0.78 TORSO 30 -48 8
			1 TORSO 0 0 0
			0 RARM -150 40 0
			0.2 RARM -172 44 0 O
			0.52 RARM -56 -36 0 I
			0.78 RARM -44 -46 0 O
			1 RARM -40 0 16
			0 WRIST -20 0 0
			0.2 WRIST -34 0 0
			0.52 WRIST 58 0 0 I
			0.78 WRIST 82 0 0 O
			1 WRIST -52 0 -10
			0 RLEG 20 0 6
			0.52 RLEG -36 0 6 I
			0.78 RLEG -36 0 6
			1 RLEG 0 0 3
			0 LLEG -24 0 -6
			0.52 LLEG 36 0 -7 I
			0.78 LLEG 36 0 -7
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.52 RKNEE 56 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 36 0 0
			0.52 LKNEE 12 0 0 I
			1 LKNEE 7 0 0
			"""));
		all.put("SWING_B_22", Clip.upper("""
			0 TORSO 30 -46 8
			0.2 TORSO 34 -52 10 O
			0.5 TORSO -10 42 -8 I
			0.76 TORSO -16 50 -10 O
			1 TORSO 0 0 0
			0 RARM -36 -44 0
			0.2 RARM -30 -48 0 O
			0.5 RARM -124 28 0 I
			0.76 RARM -166 44 0 O
			1 RARM -40 0 16
			0 WRIST 88 0 0
			0.5 WRIST 40 0 0 I
			0.76 WRIST -20 0 0 O
			1 WRIST -52 0 -10
			0 RLEG -38 0 6
			0.5 RLEG 14 0 7 I
			0.76 RLEG 18 0 7
			1 RLEG 0 0 3
			0 LLEG 34 0 -7
			0.5 LLEG -20 0 -6 I
			1 LLEG 0 0 -3
			0 RKNEE 66 0 0
			0.5 RKNEE 8 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 30 0 0
			0.5 LKNEE 26 0 0
			1 LKNEE 7 0 0
			"""));
		all.put("SWING_C_22", Clip.upper("""
			0 TORSO 18 60 0
			0.26 TORSO 24 74 0 O
			0.56 TORSO 24 -66 0 I
			0.78 TORSO 8 -74 -8 O
			1 TORSO 0 0 0
			0 RARM -76 50 0
			0.26 RARM -74 62 0 O
			0.56 RARM -70 -44 0 I
			0.78 RARM -110 -60 0 O
			1 RARM -40 0 16
			0 WRIST 70 0 0
			0.26 WRIST 76 0 0
			0.56 WRIST 78 0 0
			0.78 WRIST 20 0 0 O
			1 WRIST -52 0 -10
			0.26 RLEG 10 0 16 O
			0.56 RLEG -40 0 18 I
			0.78 RLEG -36 0 16
			1 RLEG 0 0 3
			0.26 LLEG -20 0 -18 O
			0.56 LLEG 34 0 -18 I
			1 LLEG 0 0 -3
			0.26 RKNEE 60 0 0 O
			0.56 RKNEE 84 0 0
			0.78 RKNEE 50 0 0
			1 RKNEE 7 0 0
			0.26 LKNEE 84 0 0 O
			0.56 LKNEE 44 0 0
			1 LKNEE 7 0 0
			"""));
		// ため: 体の前へ大きな円を一筆で描き、最後に穂先を払う
		all.put("HEAVY_22", Clip.upper("""
			0 TORSO 20 20 0
			0.14 TORSO 28 30 0 O
			0.3 TORSO 4 38 0 L
			0.42 TORSO -14 0 0 L
			0.54 TORSO 4 -40 0 L
			0.68 TORSO 28 0 0 L
			0.84 TORSO 14 46 0 O
			1 TORSO 0 0 0
			0 RARM -50 10 0
			0.14 RARM -40 6 0
			0.3 RARM -92 56 0 L
			0.42 RARM -152 4 0 L
			0.54 RARM -96 -48 0 L
			0.68 RARM -42 0 0 L
			0.84 RARM -80 60 0 O
			1 RARM -40 0 16
			0 WRIST 60 0 0
			0.3 WRIST 74 0 0
			0.42 WRIST 60 0 0
			0.54 WRIST 74 0 0
			0.68 WRIST 64 0 0
			0.84 WRIST 40 0 0
			1 WRIST -52 0 -10
			0.14 RLEG -30 0 12
			0.68 RLEG -34 0 12
			1 RLEG 0 0 3
			0.14 LLEG 26 0 -12
			0.68 LLEG 30 0 -12
			1 LLEG 0 0 -3
			0.14 RKNEE 62 0 0
			0.42 RKNEE 14 0 0
			0.68 RKNEE 66 0 0
			1 RKNEE 7 0 0
			0.14 LKNEE 56 0 0
			0.42 LKNEE 12 0 0
			0.68 LKNEE 50 0 0
			1 LKNEE 7 0 0
			"""));
		// 空中: 体を斜めに傾け、身の回りへ墨の輪を引く
		all.put("SPIN_22", Clip.body(true, 0, 0, 1.1, """
			0 ROOT 0 50 0 0 0 0
			0.14 ROOT 10 40 18 0 0 0 O
			0.72 ROOT 14 -320 -14 0 0 0 L
			1 ROOT 0 -360 0 0 0 0 O
			0 TORSO 16 30 0
			0.72 TORSO 20 -20 0
			1 TORSO 0 0 0
			0 RARM -80 40 0
			0.16 RARM -64 20 20 O
			0.72 RARM -60 10 20
			1 RARM -40 0 16
			0 WRIST 70 0 0
			0.72 WRIST 84 0 0
			1 WRIST -52 0 -10
			0 RLEG -30 0 12
			0.72 RLEG 20 0 20
			1 RLEG 0 0 3
			0 LLEG 20 0 -12
			0.72 LLEG -50 0 -8
			1 LLEG 0 0 -3
			0.2 RKNEE 40 0 0
			0.72 RKNEE 30 0 0
			1 RKNEE 8 0 0
			0.2 LKNEE 70 0 0
			0.72 LKNEE 80 0 0
			1 LKNEE 8 0 0
			"""));
		// 不意打ち: 頭のてっぺんからかかとまで一本引き、背を向けて筆を納める。人形は固まってから横へ倒れる
		all.put("TAKEDOWN_22", Clip.body(false, 0, 0, 0.7, """
			0 ROOT 0 0 0 0 1 0
			0.2 ROOT -4 0 0 0 -4 0 O
			0.42 ROOT 6 0 0 0 7 0 I
			0.5 ROOT 4 0 0 0 6 0
			0.66 ROOT 0 150 0 0 0.6 0 O
			0.88 ROOT 0 165 0 0 0.4 0
			1 ROOT 0 360 0
			0 TORSO 4 10 0
			0.2 TORSO -14 6 0 O
			0.42 TORSO 44 -4 0 I
			0.5 TORSO 40 -4 0
			0.66 TORSO -6 12 0
			0.88 TORSO -4 10 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.2 HEAD -10 0 0
			0.42 HEAD -16 0 0
			0.66 HEAD 14 -20 0
			0.88 HEAD 18 -30 0
			1 HEAD 0 0 0
			0 RARM -90 0 6
			0.2 RARM -150 -8 0 O
			0.42 RARM -58 -8 0 I
			0.5 RARM -52 -8 0
			0.66 RARM -70 -16 0 O
			0.88 RARM -56 -10 0
			1 RARM -40 0 16
			0 WRIST 20 0 0
			0.2 WRIST 70 0 0
			0.42 WRIST 60 0 0 I
			0.5 WRIST 40 0 0
			0.58 WRIST -10 0 -180 L
			0.66 WRIST -30 0 -360 O
			0.88 WRIST -40 0 -360
			1 WRIST -52 0 -370
			0 LARM -80 20 0
			0.2 LARM -130 10 0 O
			0.42 LARM 30 0 -46 I
			0.5 LARM 26 0 -46
			0.66 LARM -86 30 0 O
			0.88 LARM -96 34 0
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.66 LELBOW 70 0 0
			0.88 LELBOW 76 0 0
			1 LELBOW -10 0 0
			0 RLEG 0 0 4
			0.2 RLEG 6 0 4
			0.42 RLEG -72 0 6 I
			0.5 RLEG -68 0 6
			0.66 RLEG -4 0 4
			1 RLEG 0 0 3
			0 LLEG 0 0 -4
			0.2 LLEG 12 0 -4
			0.42 LLEG 40 0 -8 I
			0.5 LLEG 38 0 -8
			0.66 LLEG 4 0 -4
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.2 RKNEE 4 0 0
			0.42 RKNEE 100 0 0 I
			0.5 RKNEE 96 0 0
			0.66 RKNEE 8 0 0
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.2 LKNEE 30 0 0
			0.42 LKNEE 72 0 0 I
			0.5 LKNEE 70 0 0
			0.66 LKNEE 8 0 0
			1 LKNEE 7 0 0
			"""));
	}

	// ===== 拍子木 幕引き: 胸の前、頭の上、低く構えて。どれも二本を打ち合わせる =====

	private static void clappers(Map<String, Clip> all) {
		all.put("SWING_A_23", Clip.upper("""
			0 TORSO -4 0 0
			0.22 TORSO -12 0 0 O
			0.46 TORSO 12 0 0 I
			0.7 TORSO 10 0 0
			1 TORSO 0 0 0
			0.22 RLEG 12 0 6
			0.46 RLEG -30 0 6 I
			1 RLEG 0 0 3
			0.22 LLEG -10 0 -6
			0.46 LLEG 28 0 -6 I
			1 LLEG 0 0 -3
			0.46 RKNEE 40 0 0 I
			1 RKNEE 7 0 0
			0.46 LKNEE 12 0 0 I
			1 LKNEE 7 0 0
			""" + both("""
			0 RARM -76 30 0
			0.22 RARM -80 74 0 O
			0.46 RARM -84 -26 0 I
			0.56 RARM -84 -12 0 O
			1 RARM -58 -20 0
			0 RELBOW 20 0 0
			0.22 RELBOW -10 0 0
			0.46 RELBOW -10 0 0
			1 RELBOW 0 0 0
			0 WRIST 0 10 0
			0.22 WRIST 14 -20 0
			0.46 WRIST 4 10 0 I
			1 WRIST -24 14 0
			""")));
		all.put("SWING_B_23", Clip.upper("""
			0 TORSO 6 0 0
			0.22 TORSO 14 0 0 O
			0.46 TORSO -14 0 0 I
			0.7 TORSO -12 0 0
			1 TORSO 0 0 0
			0.22 RLEG -24 0 7
			0.46 RLEG 0 0 7 I
			1 RLEG 0 0 3
			0.22 LLEG 20 0 -7
			0.46 LLEG 0 0 -7 I
			1 LLEG 0 0 -3
			0.22 RKNEE 56 0 0 O
			0.46 RKNEE 4 0 0 I
			1 RKNEE 7 0 0
			0.22 LKNEE 46 0 0 O
			0.46 LKNEE 4 0 0 I
			1 LKNEE 7 0 0
			""" + both("""
			0 RARM -60 10 0
			0.22 RARM -50 60 14 O
			0.46 RARM -164 -16 0 I
			0.56 RARM -160 -6 0 O
			0.72 RARM -158 -10 0
			1 RARM -58 -20 0
			0 RELBOW 0 0 0
			0.46 RELBOW -24 0 0
			1 RELBOW 0 0 0
			0 WRIST -20 0 0
			0.22 WRIST 20 0 0
			0.46 WRIST 20 0 0
			1 WRIST -24 14 0
			""")));
		// 三段目: 片足を大きく踏み出し、腰を落として打つ
		all.put("SWING_C_23", Clip.upper("""
			0 TORSO -10 -20 0
			0.3 TORSO -20 -34 0 O
			0.5 TORSO 20 16 0 I
			0.82 TORSO 18 16 0
			1 TORSO 0 0 0
			0.3 RLEG -70 0 8 0 -2 -1
			0.5 RLEG -60 0 24 I
			0.82 RLEG -56 0 24
			1 RLEG 0 0 3
			0.3 LLEG 4 0 -6
			0.5 LLEG 30 0 -26 I
			0.82 LLEG 28 0 -26
			1 LLEG 0 0 -3
			0.3 RKNEE 96 0 0 O
			0.5 RKNEE 88 0 0 I
			0.82 RKNEE 84 0 0
			1 RKNEE 7 0 0
			0.3 LKNEE 6 0 0
			0.5 LKNEE 30 0 0 I
			1 LKNEE 7 0 0
			""" + both("""
			0 RARM -90 50 0
			0.3 RARM -96 96 0 O
			0.5 RARM -76 -28 0 I
			0.6 RARM -78 -10 0 O
			0.82 RARM -80 -8 0
			1 RARM -58 -20 0
			0 RELBOW 10 0 0
			0.3 RELBOW -34 0 0
			0.5 RELBOW -16 0 0
			1 RELBOW 0 0 0
			0 WRIST 10 0 0
			0.3 WRIST 40 -20 0
			0.5 WRIST 6 12 0 I
			1 WRIST -24 14 0
			""")));
		// ため: ひざをつき、床を右・左と細かく打って、最後に両方
		all.put("HEAVY_23", Clip.upper("""
			0 TORSO -14 0 0
			0.14 TORSO 40 -14 0 I
			0.24 TORSO 40 14 0
			0.3 TORSO 26 0 0 O
			0.42 TORSO 52 0 0 I
			0.76 TORSO 48 0 0
			1 TORSO 0 0 0
			0.14 RLEG -78 0 16 I
			0.76 RLEG -76 0 16
			1 RLEG 0 0 3
			0.14 LLEG 10 0 -8 I
			0.76 LLEG 10 0 -8
			1 LLEG 0 0 -3
			0.14 RKNEE 104 0 0 I
			0.76 RKNEE 102 0 0
			1 RKNEE 7 0 0
			0.14 LKNEE 104 0 0 I
			0.76 LKNEE 102 0 0
			1 LKNEE 7 0 0
			0 RARM -158 44 8
			0.14 RARM -58 6 0 I
			0.24 RARM -104 20 10 O
			0.3 RARM -150 24 14 O
			0.42 RARM -50 4 0 I
			0.76 RARM -48 4 0
			1 RARM -58 -20 0
			0 LARM -158 -44 -8
			0.14 LARM -118 -20 -10 O
			0.24 LARM -58 -6 0 I
			0.3 LARM -150 -24 -14 O
			0.42 LARM -50 -4 0 I
			0.76 LARM -48 -4 0
			1 LARM -58 20 0
			0 RELBOW 0 0 0
			0.3 RELBOW 30 0 0
			0.42 RELBOW -36 0 0 I
			1 RELBOW 0 0 0
			0 LELBOW 0 0 0
			0.3 LELBOW 30 0 0
			0.42 LELBOW -36 0 0 I
			1 LELBOW 0 0 0
			0 WRIST 10 0 0
			0.14 WRIST 20 0 0
			0.3 WRIST 10 0 0
			0.42 WRIST 14 0 0 I
			0.76 WRIST 12 0 0
			1 WRIST -24 14 0
			0 LWRIST 10 0 0
			0.24 LWRIST 20 0 0
			0.3 LWRIST 10 0 0
			0.42 LWRIST 14 0 0 I
			0.76 LWRIST 12 0 0
			1 LWRIST -24 -14 0
			"""));
		// 空中: 両腕を広げて回り、着く前に打ち合わせる
		all.put("SPIN_23", Clip.body(true, 0, 0, 1, """
			0 ROOT 0 0 0 0 0 0
			0.12 ROOT -8 -30 0 0 0 0 O
			0.66 ROOT -6 360 0 0 0 0 L
			0.8 ROOT 10 360 0 0 2 0 O
			1 ROOT 0 360 0
			0 TORSO 0 0 0
			0.3 TORSO -16 0 0
			0.72 TORSO 22 0 0 I
			1 TORSO 0 0 0
			0.3 RLEG 20 0 10
			0.72 RLEG -40 0 12 I
			1 RLEG 0 0 3
			0.3 LLEG 34 0 -10
			0.72 LLEG 16 0 -12 I
			1 LLEG 0 0 -3
			0.3 RKNEE 70 0 0
			0.72 RKNEE 50 0 0
			1 RKNEE 8 0 0
			0.3 LKNEE 40 0 0
			0.72 LKNEE 30 0 0
			1 LKNEE 8 0 0
			""" + both("""
			0 RARM -70 40 0
			0.2 RARM -60 90 0 O
			0.54 RARM -70 92 0
			0.7 RARM -80 -26 0 I
			1 RARM -58 -20 0
			0 RELBOW 0 0 0
			0.2 RELBOW -34 0 0
			0.7 RELBOW -10 0 0
			1 RELBOW 0 0 0
			0 WRIST 40 0 0
			0.54 WRIST 60 0 0
			0.7 WRIST 6 12 0 I
			1 WRIST -24 14 0
			""")));
		// 不意打ち: 両耳を挟むように一打ち。身を引いて見得を切り、頭の上の一打ちで幕
		all.put("TAKEDOWN_23", Clip.body(false, 0, 0, 0.7, """
			0 ROOT 0 0 0 0 1 0
			0.16 ROOT 0 0 0 0 -1 0 O
			0.28 ROOT 6 0 0 0 0 0 I
			0.38 ROOT 4 0 0 0 1 0
			0.52 ROOT -10 -14 0 0 4 0 O
			0.66 ROOT -4 0 0 0 0 0 I
			0.88 ROOT -4 0 0 0 0.6 0
			1 ROOT 0 0 0
			0 TORSO -6 0 0
			0.16 TORSO -14 0 0 O
			0.28 TORSO 18 0 0 I
			0.38 TORSO 10 0 0
			0.52 TORSO -12 -26 0 O
			0.66 TORSO -16 0 0 I
			0.88 TORSO -12 0 0
			1 TORSO 0 0 0
			0 HEAD 0 0 0
			0.28 HEAD 10 0 0
			0.4 HEAD -10 40 14
			0.46 HEAD 6 10 8
			0.52 HEAD -8 -30 -10 O
			0.6 HEAD -8 -32 -10
			0.66 HEAD 0 0 0
			1 HEAD 0 0 0
			0 RLEG 0 0 4
			0.28 RLEG -30 0 5 I
			0.38 RLEG -26 0 6
			0.52 RLEG -64 0 26 O
			0.6 RLEG -62 0 26
			0.66 RLEG 4 0 6 I
			1 RLEG 0 0 3
			0 LLEG 0 0 -4
			0.28 LLEG 26 0 -5 I
			0.38 LLEG 24 0 -6
			0.52 LLEG 16 0 -20 O
			0.6 LLEG 16 0 -20
			0.66 LLEG -4 0 -6 I
			1 LLEG 0 0 -3
			0 RKNEE 10 0 0
			0.28 RKNEE 30 0 0
			0.52 RKNEE 60 0 0 O
			0.66 RKNEE 4 0 0 I
			1 RKNEE 7 0 0
			0 LKNEE 10 0 0
			0.28 LKNEE 12 0 0
			0.52 LKNEE 70 0 0 O
			0.66 LKNEE 4 0 0 I
			1 LKNEE 7 0 0
			""" + both("""
			0 RARM -80 30 0
			0.16 RARM -92 66 0 O
			0.28 RARM -98 -6 0 I
			0.33 RARM -98 10 0 O
			0.38 RARM -96 14 0
			0.52 RARM -66 84 0 O
			0.6 RARM -70 88 0
			0.66 RARM -168 -16 0 I
			0.72 RARM -164 -4 0 O
			0.88 RARM -160 -6 0
			1 RARM -58 -20 0
			0 RELBOW 10 0 0
			0.28 RELBOW -30 0 0
			0.52 RELBOW 10 0 0
			0.66 RELBOW -20 0 0
			1 RELBOW 0 0 0
			0 WRIST 0 0 0
			0.16 WRIST 20 0 0
			0.28 WRIST 10 0 0
			0.52 WRIST -10 0 0
			0.66 WRIST 20 0 0
			1 WRIST -24 14 0
			""")));
	}

	// ===== 飛び道具: 撃つ反動と装填 =====

	private static void guns(Map<String, Clip> all) {
		// 龍吐水・走馬灯・火の粉は続けて出るので、押し返されながら細かく震える
		Clip push = Clip.kick("""
			0 TORSO -5 2 0
			0.5 TORSO -7 -2 0
			1 TORSO -5 0 0
			0 RARM -3 2 0
			0.5 RARM -5 -2 0
			1 RARM -3 0 0
			0 LARM -8 0 0
			0.5 LARM 4 0 0
			1 LARM -4 0 0
			0 WRIST -2 2 0
			0.5 WRIST 1 -2 0
			1 WRIST 0 0 0
			""");
		all.put("FIRE_12", push);
		all.put("FIRE_15", Clip.kick("""
			0 TORSO -2 0 1
			0.5 TORSO -3 0 -1
			1 TORSO -2 0 0
			0 WRIST 0 0 6
			0.5 WRIST 0 0 -6
			1 WRIST 0 0 0
			"""));
		// 火の粉: ふいごを閉じて開く
		all.put("FIRE_18", Clip.kick("""
			0 TORSO 3 0 0
			1 TORSO 0 0 0
			0 LARM 10 0 0 0 1.4 0
			0.5 LARM -10 0 0 0 -1.6 0
			1 LARM 0 0 0 0 0 0
			0 WRIST -5 0 0
			0.5 WRIST 3 0 0
			1 WRIST 0 0 0
			"""));
		// 喧嘩独楽: 紐を引き切るので、左手が大きく後ろへ抜ける
		all.put("FIRE_13", Clip.kick("""
			0 TORSO -5 8 0
			0.4 TORSO -4 14 0 O
			1 TORSO 0 0 0
			0 RARM -6 0 0
			1 RARM 0 0 0
			0 LARM 20 -20 0
			0.35 LARM 50 -40 -20 O
			1 LARM 0 0 0
			0 LELBOW 30 0 0
			0.35 LELBOW 50 0 0
			1 LELBOW 0 0 0
			0 WRIST -8 0 6
			0.4 WRIST -4 0 -4
			1 WRIST 0 0 0
			"""));
		// 折り鶴: 胸の前から外へ、手首だけで放つ
		Clip crane = Clip.upper("""
			0 TORSO 4 -30 0
			0.18 TORSO 6 -38 0 O
			0.45 TORSO 6 26 0 O
			0.75 TORSO 6 28 0
			1 TORSO 0 0 0
			0 RARM -92 -52 0
			0.18 RARM -94 -64 0 O
			0.45 RARM -92 44 0 O
			0.75 RARM -90 50 0
			1 RARM -58 -10 4
			0 RELBOW 50 0 0
			0.18 RELBOW 70 0 0
			0.45 RELBOW -34 0 0 O
			1 RELBOW 0 0 0
			0 WRIST 60 -30 0
			0.18 WRIST 50 -50 0
			0.45 WRIST 90 30 0 O
			1 WRIST 40 0 0
			0 LARM -60 30 0
			0.45 LARM 10 0 -40 O
			1 LARM 0 0 -5
			0 RLEG -20 0 5
			0.45 RLEG -30 0 6
			1 RLEG 0 0 3
			0 LLEG 20 0 -5
			0.45 LLEG 28 0 -6
			1 LLEG 0 0 -3
			0.45 RKNEE 36 0 0
			1 RKNEE 7 0 0
			0.45 LKNEE 10 0 0
			1 LKNEE 7 0 0
			""");
		all.put("THROW_16", crane);
		all.put("FIRE_16", crane);
		// 一番星: ひざを使って玉を振り出し、剣先を上げて待つ
		Clip star = Clip.upper("""
			0 TORSO 14 10 0
			0.16 TORSO 20 14 0 O
			0.42 TORSO -6 -20 0 O
			1 TORSO 0 0 0
			0 RARM -20 0 10
			0.16 RARM -8 4 12 O
			0.42 RARM -98 -10 0 O
			0.7 RARM -84 -8 0
			1 RARM -46 -8 6
			0 RELBOW 20 0 0
			0.42 RELBOW -34 0 0 O
			1 RELBOW 0 0 0
			0 WRIST -20 0 0
			0.16 WRIST 30 0 0
			0.42 WRIST 60 0 0 O
			0.7 WRIST -6 0 0
			1 WRIST -40 0 0
			0 LARM -30 0 -30
			0.42 LARM 20 0 -50 O
			1 LARM 0 0 -5
			0.16 RLEG -40 0 5 O
			0.42 RLEG -10 0 5
			1 RLEG 0 0 3
			0.16 LLEG 30 0 -5 O
			0.42 LLEG 16 0 -5
			1 LLEG 0 0 -3
			0.16 RKNEE 70 0 0 O
			0.42 RKNEE 12 0 0
			1 RKNEE 7 0 0
			0.16 LKNEE 52 0 0 O
			0.42 LKNEE 12 0 0
			1 LKNEE 7 0 0
			""");
		all.put("THROW_17", star);
		all.put("FIRE_17", star);

		// 龍吐水: 天秤の棒を左手で上下に押して水を上げる
		all.put("RELOAD_12", Clip.upper("""
			0 TORSO 0 0 0
			0.15 TORSO 10 -10 0
			0.27 TORSO 22 -12 0 I
			0.39 TORSO 6 -10 0
			0.51 TORSO 22 -12 0 I
			0.63 TORSO 6 -10 0
			0.75 TORSO 24 -12 0 I
			1 TORSO 0 0 0
			0 RARM -34 -10 0
			0.15 RARM -40 -24 0
			0.85 RARM -40 -24 0
			1 RARM -34 -10 0
			0 WRIST 40 -10 0
			0.15 WRIST 36 -30 0
			0.85 WRIST 36 -30 0
			1 WRIST 40 -10 0
			0 LARM -60 30 0
			0.15 LARM -118 34 0
			0.27 LARM -66 34 0 I
			0.39 LARM -114 34 0
			0.51 LARM -66 34 0 I
			0.63 LARM -114 34 0
			0.75 LARM -64 34 0 I
			1 LARM -60 30 0
			"""));
		// 喧嘩独楽: 帯から独楽を取ってはめ、糸巻きをぐるぐる回す
		all.put("RELOAD_13", Clip.upper("""
			0 TORSO 0 0 0
			0.16 TORSO 8 20 0
			0.4 TORSO 12 0 0
			0.9 TORSO 12 0 0
			1 TORSO 0 0 0
			0 RARM -50 -16 0
			0.2 RARM -58 -28 0
			0.9 RARM -58 -28 0
			1 RARM -50 -16 0
			0 WRIST 46 -20 0
			0.2 WRIST 46 -30 0
			0.9 WRIST 46 -30 0
			1 WRIST 46 -20 0
			0 LARM -60 30 0
			0.14 LARM 24 0 -24
			0.32 LARM -96 24 0 O
			0.4 LARM -80 26 0 I
			0.5 LARM -58 40 0
			0.58 LARM -46 30 0 L
			0.66 LARM -58 20 0 L
			0.74 LARM -70 30 0 L
			0.8 LARM -58 40 0 L
			0.86 LARM -46 30 0 L
			0.92 LARM -60 24 0 L
			1 LARM -60 30 0
			"""));
		// 蜘蛛手: 空の糸玉を抜いて肩越しに放り、新しい玉を脇から差す
		all.put("RELOAD_14", Clip.upper("""
			0 TORSO 0 0 0
			0.22 TORSO -8 -20 0
			0.4 TORSO -4 -34 0 O
			0.6 TORSO 14 10 0
			0.74 TORSO 10 -6 0 I
			1 TORSO 0 0 0
			0 RARM -46 -10 0
			0.2 RARM -60 -20 0
			0.86 RARM -60 -20 0
			1 RARM -46 -10 0
			0 WRIST 50 -20 0
			0.2 WRIST 10 -30 0
			0.86 WRIST 10 -30 0
			1 WRIST 50 -20 0
			0 LARM -60 30 0
			0.16 LARM -76 40 0
			0.34 LARM -190 -10 -30 O
			0.42 LARM -210 -20 -40
			0.58 LARM 30 0 -18
			0.74 LARM -72 42 0 I
			0.84 LARM -80 40 0
			1 LARM -60 30 0
			"""));
		// 走馬灯: 灯を目の前へ寄せ、上の口から火を移して、指ではじいて回す
		all.put("RELOAD_15", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 14 0 0
			0.86 TORSO 12 0 0
			1 TORSO 0 0 0
			0 RARM -56 -16 0
			0.2 RARM -74 -30 0
			0.86 RARM -74 -30 0
			1 RARM -56 -16 0
			0 WRIST 50 -20 0
			0.2 WRIST 64 -20 0
			0.86 WRIST 64 -20 0
			1 WRIST 50 -20 0
			0 LARM -70 30 0
			0.14 LARM 20 0 -14
			0.32 LARM -122 30 0
			0.42 LARM -112 34 0
			0.54 LARM -122 30 0
			0.64 LARM -86 44 0
			0.7 LARM -84 14 0 I
			0.78 LARM -86 44 0
			0.84 LARM -84 14 0 I
			1 LARM -70 30 0
			"""));
		// 折り鶴: 左の手のひらで紙を三度折る
		all.put("RELOAD_16", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 14 0 0
			0.86 TORSO 14 0 0
			1 TORSO 0 0 0
			0 RARM -58 -10 4
			0.2 RARM -74 -36 0
			0.34 RARM -64 -44 0 I
			0.46 RARM -80 -24 0
			0.58 RARM -64 -44 0 I
			0.7 RARM -80 -24 0
			0.8 RARM -64 -44 0 I
			0.9 RARM -96 -10 0 O
			1 RARM -58 -10 4
			0 RELBOW 0 0 0
			0.2 RELBOW 44 0 0
			0.86 RELBOW 44 0 0
			1 RELBOW 0 0 0
			0 WRIST 40 0 0
			0.34 WRIST 60 0 40
			0.46 WRIST 40 0 0
			0.58 WRIST 60 0 40
			0.7 WRIST 40 0 0
			1 WRIST 40 0 0
			0 LARM 0 0 -5
			0.2 LARM -64 34 0
			0.86 LARM -64 34 0
			1 LARM 0 0 -5
			0 LELBOW 0 0 0
			0.2 LELBOW 40 0 0
			0.86 LELBOW 40 0 0
			1 LELBOW -10 0 0
			"""));
		// 火の粉: 火打ち石を二度打って、口へ息を吹く
		all.put("RELOAD_18", Clip.upper("""
			0 TORSO 0 0 0
			0.2 TORSO 10 -8 0
			0.66 TORSO -4 0 0
			0.8 TORSO 22 0 0 O
			1 TORSO 0 0 0
			0 RARM -46 -14 0
			0.2 RARM -70 -34 0
			0.66 RARM -84 -30 0
			0.88 RARM -84 -30 0
			1 RARM -46 -14 0
			0 WRIST 40 -20 0
			0.2 WRIST 50 -30 0
			0.88 WRIST 60 -30 0
			1 WRIST 40 -20 0
			0 LARM -50 26 0
			0.2 LARM -110 30 0
			0.28 LARM -78 36 0 I
			0.4 LARM -110 30 0
			0.48 LARM -78 36 0 I
			0.62 LARM -70 20 0
			1 LARM -50 26 0
			"""));
		// 福は内: 袋から豆をつかみ、枡へざらりと移す
		all.put("RELOAD_19", Clip.upper("""
			0 TORSO 0 0 0
			0.24 TORSO 4 16 0
			0.55 TORSO 8 -4 0
			0.8 TORSO 8 -4 0
			1 TORSO 0 0 0
			0 RARM -40 0 6
			0.2 RARM -66 -26 0
			0.84 RARM -66 -26 0
			0.9 RARM -78 -20 0 O
			1 RARM -40 0 6
			0 WRIST 40 0 0
			0.2 WRIST 60 -20 0
			0.84 WRIST 60 -20 0
			1 WRIST 40 0 0
			0 LARM 0 0 -5
			0.22 LARM 30 0 -20
			0.32 LARM 34 0 -22
			0.52 LARM -112 30 0
			0.6 LARM -104 30 24
			0.68 LARM -112 30 12
			0.76 LARM -104 30 28
			1 LARM -30 10 0
			"""));
	}
}
