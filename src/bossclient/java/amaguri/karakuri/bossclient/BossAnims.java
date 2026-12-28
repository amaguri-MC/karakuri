package amaguri.karakuri.bossclient;

import static amaguri.karakuri.bossclient.Rig.*;

import amaguri.karakuri.boss.BossMove;
import amaguri.karakuri.boss.BossRules;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 親方の動き（MC非依存）。1つの動作は「時刻 部品 rx ry rz [dx dy dz]; 部品 … | 次の時刻 …」の表で書く。
 * 時刻に ! を付けると溜めてから一気に（振り下ろしなど）。書いていない部品は構えのまま。
 */
final class BossAnims {
	/** 状態。BossEntity と同じ並び。 */
	static final int SLEEP = 0, WAKE = 1, WALK = 2, MOVE = 3, KNEEL = 4, SHIFT = 5, DYING = 6;

	private static final String[] NAMES = {"root", "hips", "body", "head", "armR", "foreR", "handR", "armL", "foreL", "handL", "legR", "legL", "back", "a", "b", "c", "d"};

	private record Key(float time, boolean snap, float[] v) {}

	private static final class Clip {
		final List<List<Key>> tracks = new ArrayList<>();

		Clip(float[][] rest, float length, boolean stay, String text) {
			for (int i = 0; i < PARTS; i++) tracks.add(new ArrayList<>());
			for (String frame : text.split("\\|")) {
				frame = frame.trim();
				int cut = frame.indexOf(' ');
				String head = frame.substring(0, cut);
				boolean snap = head.endsWith("!");
				float time = Float.parseFloat(snap ? head.substring(0, head.length() - 1) : head);
				for (String s : frame.substring(cut).split(";")) {
					String[] w = s.trim().split("\\s+");
					float[] v = new float[6];
					for (int k = 1; k < w.length; k++) v[k - 1] = Float.parseFloat(w[k]);
					int part = part(w[0]);
					List<Key> track = tracks.get(part);
					if (track.isEmpty() && time > 0) track.add(new Key(0, false, rest[part]));
					track.add(new Key(time, snap, v));
				}
			}
			if (stay) return;
			for (int i = 0; i < PARTS; i++) {
				List<Key> track = tracks.get(i);
				if (!track.isEmpty() && track.get(track.size() - 1).time < length) track.add(new Key(length, false, rest[i]));
			}
		}

		void sample(float t, float[][] out) {
			for (int i = 0; i < PARTS; i++) {
				List<Key> track = tracks.get(i);
				if (track.isEmpty()) continue;
				int n = 0;
				while (n < track.size() && track.get(n).time <= t) n++;
				if (n == 0 || n == track.size()) {
					out[i] = track.get(n == 0 ? 0 : n - 1).v.clone();
					continue;
				}
				Key a = track.get(n - 1), b = track.get(n);
				float k = (t - a.time) / (b.time - a.time);
				k = b.snap ? k * k * k : k * k * (3 - 2 * k);
				for (int j = 0; j < 6; j++) out[i][j] = a.v[j] + (b.v[j] - a.v[j]) * k;
			}
		}
	}

	private static int part(String name) {
		for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
		throw new IllegalArgumentException(name);
	}

	private static float[][] rest(String text) {
		float[][] out = new float[PARTS][6];
		new Clip(out, 0, true, "0 " + text).sample(0, out);
		return out;
	}

	private static final float[][][] REST = {
		rest("body 4 0 0; armR -20 0 -14; foreR -50 0 10; handR 5 0 0; armL -30 0 12; foreL -55 0 0; handL 81 0 -12"),
		rest("body 6 0 0; armR -18 0 -10; foreR -98 0 14; handR -20 0 0; armL -12 0 12; foreL -28 0 0; head -4 0 0"),
		rest("armR -8 0 -42; foreR 0 0 -6; armL -14 0 14; foreL -30 0 0; handL 44 0 -14")};

	private static final Clip[] SLEEPS = new Clip[3], WAKES = new Clip[3], KNEELS = new Clip[3], SHIFTS = new Clip[3], DEATHS = new Clip[3];
	private static final Map<BossMove, Clip> MOVES = new EnumMap<>(BossMove.class);

	static {
		String[] sleep = {
			"0 body 34 0 0 0 -0.35 0; head 42 8 6; armR 6 0 -6; foreR -12 0 0; handR 40 0 0; armL 4 0 6; foreL -38 0 0; handL 0 0 0; back 10 0 0; hips 0 0 0 0 -0.1 0",
			"0 body 40 0 0; head 34 -10 0; armR 10 0 -8; foreR -10 0 0; handR 32 0 0; armL 12 0 6; foreL -12 0 0; hips 0 0 0 0 -0.3 0",
			"0 body 16 0 0 0 -0.4 0; head 38 0 0 0 -0.2 0; armR 4 0 -10; foreR 0 0 0; handR 0 0 0 0 0.6 0; armL 4 0 8; foreL -6 0 0; handL -14 0 -8"};
		String[] wake = {
			"34 body 26 0 0; head 30 0 0 | 44 head -8 30 0; body 14 6 0 | 52 head -4 -30 0; back -6 0 0 | 62 body -10 0 0 0 0.1 0; armR -60 0 -40; armL -60 0 40; foreL -30 0 0; head -14 0 0; d 0 0 0 0 0.2 0"
				+ " | 70! body 12 0 0; armR -30 -20 -80; foreR -20 0 0; armL -30 20 80; foreL -20 0 0; handL 30 0 -60; head 10 0 0; back 0 0 0 0 0.9 0; d 0 0 0 0 -0.1 0 | 88 body 8 0 0; back 0 0 0 0 0.7 0; head 4 0 0",
			"34 body 32 0 0; head 26 0 0 | 46 head -10 0 0; body 10 0 0; hips 0 0 0; armR -10 0 -20; foreR -40 0 0; handR -40 0 0 | 60 body -16 0 0; armR -188 0 -14; foreR -20 0 0; handR -10 0 0; armL -40 0 50; head -16 0 0"
				+ " | 70! body 30 0 0; armR -58 0 0; foreR -6 0 0; handR 62 0 0; armL -20 0 70; foreL -60 0 0; head -22 0 0; hips 0 0 0 0 -0.25 0 | 88 body 26 0 0; head -20 0 0; hips 0 0 0 0 -0.2 0",
			"34 body 12 0 0; head 30 0 0 | 44 head -6 0 0 0 0.1 0; body 0 0 0 | 60 body -8 0 0 0 0.15 0; armR 0 0 -174; foreR 0 0 0; armL -170 0 10; foreL 0 0 0; handL 170 0 -10; head -20 0 0"
				+ " | 70! body 8 0 0; armR 0 0 -92; foreR 0 0 0; armL -88 0 6; foreL 0 0 0; handL 88 0 -6; head 6 0 0 | 88 armR 0 0 -96; head 0 0 0"};
		String[] kneel = {
			"5 body -14 10 6; head -20 0 0; armR -50 0 -60; armL -50 0 60 | 13! body 38 0 -8 0 -0.6 0; head 30 0 12; armR 14 0 -20; foreR -20 0 0; handR 40 0 0; armL 10 0 24; foreL -20 0 0; handL 12 0 40; hips 14 0 0 0 -0.35 0; back 16 0 8"
				+ " | 40 body 34 0 -4 0 -0.6 0; head 36 10 6 | 58 body 40 0 -10 0 -0.65 0; head 30 -8 12 | 82 body 34 0 -6 0 -0.55 0; hips 10 0 0 0 -0.3 0; head 20 0 0; armR 0 0 -20; armL 0 0 20; foreL -30 0 0; handL 20 0 30; back 10 0 4",
			"5 body -18 -8 0; head -20 0 0; armR -40 0 -40; armL -50 0 60 | 13! hips 0 0 0 0 -0.95 0; body 36 0 6; head 30 0 -10; armR -46 0 -8; foreR -10 0 0; handR 34 0 0; armL -20 0 18; foreL -20 0 0; legR -62 0 0; legL 48 0 0 0 0.2 -0.2"
				+ " | 40 body 32 0 3; head 36 10 0 | 58 body 40 0 8; head 28 -8 -8 | 84 hips 0 0 0 0 -0.8 0; body 30 0 4; head 16 0 0; legR -50 0 0; legL 40 0 0 0 0.2 -0.2; armR -46 0 -8; foreR -10 0 0; handR 34 0 0",
			"5 body -14 0 6; head -24 0 0; armR 0 0 -100; armL -40 0 70 | 13! body 30 0 -8 0 -0.55 0; head 36 0 14 0 -0.1 0; armR 20 0 -24; foreR 0 0 0; handR 0 0 0 0 0.9 0; armL 16 0 12; foreL -20 0 0; handL -26 0 -4; hips 0 0 7"
				+ " | 40 body 26 0 -4 0 -0.55 0; head 40 10 8 0 -0.1 0 | 58 body 32 0 -10 0 -0.6 0; head 34 -10 14 0 -0.1 0 | 82 body 24 0 -6 0 -0.5 0; head 20 0 0; hips 0 0 5; armR 10 0 -24; handR 0 0 0 0 0.6 0"};
		String[] shift = {
			"10 body 30 0 0 0 -0.4 0; head 30 0 0; armR -30 0 10; armL -30 0 -10; back 8 0 0 | 18 body 32 6 4 0 -0.4 0; back 8 0 8 | 24 body 32 -6 -4 0 -0.4 0; back 8 0 -8"
				+ " | 32! body -16 0 0 0 0.2 0; head -20 0 0; armR -60 -20 -90; foreR -20 0 0; armL -60 20 90; foreL -20 0 0; handL 60 0 -70; back -8 0 0 0 1.3 0; d 0 0 0 0 0.25 0 | 50 body -10 0 0 0 0.1 0; head -12 0 0; armR -60 -20 -84; armL -60 20 84; back -4 0 0 0 1.1 0; d 0 0 0 0 -0.1 0",
			"10 body 36 0 0; hips 0 0 0 0 -0.4 0; head 30 0 0; armR -40 0 10; foreR -60 0 0; handR 0 0 0; armL -40 0 -10; foreL -60 0 0 | 18 body 38 5 4 | 24 body 38 -5 -4"
				+ " | 32! body -22 0 0; hips 0 0 0; head -26 0 0; armR -120 0 -60; foreR -30 0 0; handR -30 0 0; armL -60 20 90; foreL -30 0 0 | 50 body -16 0 0; head -20 0 0; armR -116 0 -56; armL -60 20 84",
			"10 body 20 0 0 0 -0.4 0; head 30 0 0; armR 0 0 -10; armL -20 0 0 | 18 body 20 6 4 0 -0.4 0 | 24 body 20 -6 -4 0 -0.4 0"
				+ " | 32! body -14 0 0 0 0.25 0; head -20 0 0 0 0.2 0; armR 0 0 -150; foreR 0 0 0; armL -30 0 130; foreL 0 0 0; handL 0 0 -130 | 50 body -10 0 0 0 0.15 0; head -14 0 0 0 0.1 0; armR 0 0 -146; armL -30 0 126; handL 0 0 -126"};
		String[] death = {
			"6! body -20 0 8; head -26 0 0; armR -60 0 -70; armL -60 0 70 | 18 body 10 24 -6 0 -0.1 0; head 10 30 0; back 0 0 10 | 30 body 6 -26 6 0 -0.2 0; head 0 -30 10; back 0 0 -14 0 0.3 0; hips 0 0 6"
				+ " | 44! body 48 0 -10 0 -0.9 0; head 50 0 20 0 -0.1 0.2; armR 20 0 -10 0 -0.8 0; armL 20 0 14 0 -0.6 0; back 40 0 -20 0 0.2 -0.8; hips 14 0 0 0 -0.5 0 | 60 body 52 0 -12 0 -1.1 0; head 70 0 26 0 -0.3 0.3; back 60 0 -26 0 -0.6 -1.2",
			"6! body -26 0 0; head -26 0 0; armR -40 0 -70; armL -60 0 70 | 18 body 8 22 0; head 8 20 0; hips 0 0 0 0 -0.2 0 | 30 body 0 -24 0; head 0 -26 0; armR -30 0 -30; hips 0 0 0 0 -0.4 0"
				+ " | 44! hips 0 0 0 0 -1.1 0; body 52 0 8; head 40 0 -14; armR -30 0 -10 0 -0.4 0; foreR 0 0 0; handR 60 0 0; armL -20 0 20 0 -0.4 0; legR -70 0 0; legL -60 0 0 | 60 body 62 0 10; head 54 0 -16; back 14 0 0 0 0.2 -0.3",
			"6! body -16 0 6; head -30 0 0; armR 0 0 -160; armL -60 0 80 | 18 body 6 20 -4; head 0 40 0; armR 0 0 -60; hips 0 0 4 | 30 body 4 -22 6; head 0 -44 0; armR 0 0 -110; hips 0 0 -4"
				+ " | 44! body 36 0 -12 0 -0.9 0; head 60 0 20 0 -0.3 0.3; armR 0 0 -20 0 -0.4 0; handR 0 0 0 0 1.2 0; armL 10 0 14 0 -0.4 0; hips 0 0 -12 0 -0.25 0; back -20 0 0 0 -0.3 -0.5 | 60 body 40 0 -14 0 -1.1 0; head 80 0 24 0 -0.6 0.6"};
		for (int i = 0; i < 3; i++) {
			SLEEPS[i] = new Clip(REST[i], 0, true, sleep[i]);
			float[][] low = copy(REST[i]);
			SLEEPS[i].sample(0, low);
			WAKES[i] = new Clip(low, BossRules.WAKE, true, wake[i] + back(i, BossRules.WAKE));
			KNEELS[i] = new Clip(REST[i], BossRules.KNEEL, false, kneel[i]);
			SHIFTS[i] = new Clip(REST[i], BossRules.SHIFT, false, shift[i]);
			DEATHS[i] = new Clip(REST[i], BossRules.DYING, true, death[i]);
		}
		// ----- 番頭 -----
		put(BossMove.TRAY, "11 body 4 58 0; armL -60 50 40; foreL -20 0 0; handL 60 0 -20; armR -10 0 -40; head 0 -40 0 | 14 body 2 64 0 | 19! body 10 -66 0; armL -84 -40 10; foreL -6 0 0; handL 84 0 0; head 4 40 0; root 0 0 0 0 0 0.5 | 30 body 8 -60 0; armL -76 -34 10; foreL -10 0 0; handL 78 0 0; head 4 30 0; root 0 0 0 0 0 0.4");
		put(BossMove.BEADS, "10 body -16 0 0; back -22 0 0 0 0.3 -0.2; d 0 0 0 0 0.3 0; armR -50 0 -60; armL -50 0 50 | 15 body -18 0 0; back -26 0 0 0 0.35 -0.25 | 18! body 18 0 0; back 26 0 0 0 0.6 0.5; d 0 0 0 0 -0.2 0; armR -80 20 -20; foreR -10 0 0; armL -80 -20 20; foreL -10 0 0; handL 90 0 0"
			+ " | 27 body -14 0 0; back -22 0 0 0 0.35 -0.2; d 0 0 0 0 0.3 0; armR -50 0 -60; armL -50 0 50 | 34! body 20 0 0; back 28 0 0 0 0.6 0.5; d 0 0 0 0 -0.2 0; armR -80 20 -20; armL -80 -20 20 | 46 body 14 0 0; back 14 0 0 0 0.3 0.2");
		put(BossMove.SLIPS, "6 armR -120 30 -20; foreR -30 0 0; handR 20 0 0; body 0 -20 0; head -10 0 0 | 10! armR -70 -40 -30; handR 60 0 0; body 6 14 0 | 19 armR -140 30 -20; handR 10 0 0; body -4 -20 0 | 23! armR -70 -40 -30; handR 60 0 0; body 8 14 0"
			+ " | 32 armR -160 20 -20; handR 0 0 0; body -10 -20 0 | 37! armR -60 -40 -20; handR 70 0 0; body 14 18 0; head 6 0 0 | 54 armR -50 -30 -20; handR 60 0 0; body 10 12 0");
		put(BossMove.CARRY, "14 body -18 0 0; armR -60 -20 -10; foreR -50 0 0; armL -70 0 0; foreL -30 0 0; handL 118 0 0; back -14 0 0; root 0 0 0 0 0 -0.6 | 21 body -20 0 0; root 0 0 0 0 0 -0.7 | 26! body 26 0 0; armL -92 0 -10; foreL -8 0 0; handL 74 0 0; armR 40 0 -30; foreR -20 0 0; back 16 0 0; root 0 0 0; head -20 0 0"
			+ " | 52 body 24 0 0; armL -92 0 -10; handL 74 0 0; armR 40 0 -30; back 16 0 0; head -18 0 0 | 58 body -16 0 0; armR -30 0 -40; armL -60 0 10; handL 100 0 0; back -12 0 0; head 0 0 0");
		put(BossMove.LEDGER, "16 body -8 0 0; armR -170 0 -30; foreR -10 0 0; armL -170 0 30; foreL -10 0 0; handL 180 0 0; back -6 0 0 0 1.2 0; head -18 0 0 | 28 back -6 0 -10 0 1.5 0 | 34! body 12 0 0; armR -110 0 -40; armL -110 0 40; handL 110 0 0; back 6 0 10 0 1.1 0; d 0 0 0 0 -0.2 0; head 8 0 0"
			+ " | 47 back 4 0 -10 0 1.4 0; d 0 0 0 0 0.3 0 | 60! back 4 0 10 0 1.1 0; d 0 0 0 0 -0.2 0; body 10 0 4 | 73 back 4 0 -10 0 1.4 0; d 0 0 0 0 0.3 0 | 86! back 4 0 10 0 1.1 0; d 0 0 0 0 -0.2 0; body 10 0 -4; armR -110 0 -40; armL -110 0 40; handL 110 0 0; head 6 0 0");
		put(BossMove.TEATIME, "22 body -14 0 0; armL -172 0 8; foreL -4 0 0; handL 190 0 -8; armR -30 0 -50; head -26 14 0; root 0 0 0 0 0.1 0 | 48 body -18 0 0 0 0.2 0; armL -178 0 8; handL 196 0 -8; head -30 14 0 | 56! body 26 0 0; armL -80 0 0; foreL -10 0 0; handL 20 0 0; armR -20 0 -70; head 10 0 0; hips 0 0 0 0 -0.15 0 | 78 body 24 0 0; armL -74 0 0; handL 14 0 0; head 14 0 0; hips 0 0 0 0 -0.15 0");
		put(BossMove.TALLY, "14 body 6 -40 0; armR -20 0 -60; armL -20 0 60; handL 30 0 -50; back 0 0 0 0 0.6 0 | 24 body 6 -50 0; armR 0 0 -84; armL 0 0 84; foreR 0 0 0; foreL 0 0 0; handL 0 0 -84 | 26 root 0 0 0; body 8 0 0 | 114 root 0 1080 0; armR 0 0 -88; armL 0 0 88; foreR 0 0 0; foreL 0 0 0; handL 0 0 -88; back 0 0 0 0 0.6 0; body 8 0 0 | 116 body 16 0 0; head 20 0 10 | 131.9 root 0 1080 0 | 132 root 0 0 0");
		// ----- 鍛冶頭 -----
		String smash = " body 38 0 0; armR -62 0 4; foreR -6 0 0; handR 58 0 0; armL 10 0 50; foreL -30 0 0; hips 0 0 0 0 -0.35 0.2; legR -24 0 0 0 0.15 0; legL 20 0 0; head -26 0 0";
		String raise = " body -22 0 0; armR -186 0 -8; foreR -24 0 0; handR -16 0 0; armL -60 0 40; hips 0 0 0; legR 0 0 0; legL 0 0 0; head -8 0 0";
		put(BossMove.SLAM, "12" + raise + " | 16" + raise + " | 21!" + smash + " | 38" + smash);
		put(BossMove.SWEEP, "11 body 4 -76 0; armR -70 -50 -30; foreR -10 0 0; handR 70 0 0; armL -30 0 30; head 0 50 0 | 15 body 2 -84 0; armR -70 -56 -30; foreR -10 0 0; handR 70 0 0 | 20! body 10 86 0; armR -76 40 -10; foreR -4 0 0; handR 76 0 0; head 4 -50 0; root 0 0 0 0 0 0.5 | 31 body 10 78 0; armR -70 36 -10; foreR -10 0 0; handR 76 0 0; head 4 -40 0; root 0 0 0 0 0 0.4");
		put(BossMove.COALS, "7 body 4 44 0; armL 40 0 40; foreL -90 0 0; head 0 -20 0 | 11 body 0 50 0; armL -100 0 50; foreL -60 0 0 | 15! body 12 -30 0; armL -100 0 -10; foreL 0 0 0; head 0 20 0 | 23 body 4 44 0; armL 40 0 40; foreL -90 0 0 | 27 body 0 50 0; armL -110 0 50; foreL -60 0 0 | 31! body 16 -34 0; armL -96 0 -10; foreL 0 0 0; head 0 22 0 | 46 body 12 -26 0; armL -80 0 -6; foreL -4 0 0; head 0 16 0");
		put(BossMove.LEAP, "12 hips 0 0 0 0 -0.75 0; body 34 0 0; legR -50 0 0 0 0.3 0; legL -50 0 0 0 0.3 0; armR -20 0 -20; foreR -30 0 0; handR -60 0 0; armL 40 0 30; head -20 0 0 | 17 hips 0 0 0 0 -0.85 0; body 38 0 0 | 21! hips 0 0 0; body -10 0 0; legR 24 0 0; legL 30 0 0; armR -150 0 -10; armL -40 0 60"
			+ " | 32" + raise.replace("legR 0 0 0; legL 0 0 0", "legR -40 0 0 0 0.3 0.1; legL 30 0 0") + " | 39!" + smash + " | 58" + smash);
		put(BossMove.QUAKE, "16" + raise + " | 23" + raise + " | 28!" + smash + " | 33" + smash + " | 40" + raise + " | 46!" + smash + " | 51" + smash + " | 58" + raise + " | 64!" + smash + " | 69" + smash + " | 76" + raise + " | 82!" + smash + " | 90" + smash);
		put(BossMove.BREATH, "20 body -26 0 0; head -30 0 0; armR -30 0 -60; foreR -60 0 0; handR 40 0 0; armL -30 0 60; foreL -60 0 0 | 32 body -30 0 0; head -34 0 0 | 37! body 14 0 0; head -14 0 0; armR 24 0 -50; foreR -40 0 0; handR 30 0 0; armL 24 0 50; foreL -40 0 0; hips 0 0 0 0 -0.2 0"
			+ " | 146 body 16 0 0; head -14 0 0; armR 24 0 -52; foreR -40 0 0; handR 30 0 0; armL 24 0 52; foreL -40 0 0; hips 0 0 0 0 -0.2 0 | 154 body 30 0 0; head 26 0 0; armR 6 0 -20; armL 6 0 20");
		// ----- 駅長機 -----
		String cut = " body 18 10 0; armR -84 0 -4; foreR 0 0 0; handR 6 0 0; head 6 0 0; root 0 0 0 0 0 0.4", up = " body -12 -14 0; armR -184 0 -10; foreR 0 0 0; handR 0 0 0; head -14 0 0; root 0 0 0";
		put(BossMove.ARM, "10" + up + " | 13" + up + " | 16!" + cut + " | 20" + cut + " | 25" + up + " | 29!" + cut + " | 42" + cut);
		put(BossMove.STEAM, "12 body 14 0 0 0 -0.4 0; armR 0 0 -10; armL -30 0 0; head 20 0 0 0 -0.1 0; root 0 0 0 0 -0.1 0 | 17! body -8 0 0 0 0.3 0; armR 0 0 -120; armL -20 0 110; foreL 0 0 0; handL 20 0 -110; head -16 0 0 0 0.2 0; root 0 0 0 0 0.15 0 | 28 body -4 0 0 0 0.1 0; armR 0 0 -110; armL -20 0 100; handL 20 0 -100; head -8 0 0; root 0 0 0");
		put(BossMove.LAMPS, "10 armL -168 0 12; foreL -4 0 0; handL 172 0 -12; head -16 -10 0; body -6 0 0 | 16 armL -172 0 12; body -8 0 0 | 19! armL -120 0 20; foreL 0 0 0; handL 120 0 -20; body 8 0 0; head 4 0 0 | 28 armL -172 0 12; handL 172 0 -12; body -8 0 0 | 35! armL -116 0 20; handL 116 0 -20; body 10 0 0; head 6 0 0 | 48 armL -100 0 20; handL 100 0 -20; body 6 0 0");
		put(BossMove.DEPART, "10 body -12 0 0; armR 0 0 -172; foreR 0 0 0; armL -20 0 20; head -10 0 0; root 0 0 0 0 0 -0.5 | 18 armR 0 0 -176; body -14 0 0; root 0 0 0 0 0 -0.7 | 23! body 22 0 0; armR -90 0 -10; foreR 0 0 0; head -14 0 0; root 0 0 0 0 0 0.2; armL 40 0 20; foreL -20 0 0; handL -20 0 -20 | 54 body 20 0 0; armR -90 0 -10; head -12 0 0; armL 40 0 20; foreL -20 0 0; handL -20 0 -20 | 60 body -14 0 0; armR -20 0 -70; head 6 0 0; root 0 0 0");
		put(BossMove.EXPRESS, "20 armR 0 0 -176; foreR 0 0 0; armL -100 0 20; foreL 0 0 0; handL 100 0 -20; body -6 0 0; head -8 0 0 | 36 armR 0 0 -178; body -8 0 0 | 42! armR 0 0 -92; body 8 0 0; head 4 -30 0 | 60 armR 0 0 -96; head 4 -30 0 | 72 armR 0 0 -176; body -6 0 0; head -8 0 0 | 82! armR 0 0 -92; body 8 0 0; head 4 30 0 | 112 armR 0 0 -94; body 6 0 0; armL -90 0 20; handL 90 0 -20; head 2 20 0");
		put(BossMove.WHISTLE, "18 body -16 0 0; head -26 0 0; armL -174 0 -10; foreL -10 0 0; handL 184 0 10; armR 0 0 -60 | 34 body -18 0 3; head -28 0 4 | 42 body -20 0 -3; head -30 0 -4 | 50 body -22 0 3; head -32 0 4 0 0.1 0 | 60! body 10 0 0 0 -0.2 0; head 12 0 0 0 0.35 0; armL -130 0 0; foreL -40 0 0; handL 170 0 0; armR 0 0 -120 | 78 body 8 0 0 0 -0.1 0; head 8 0 0 0 0.2 0; armR 0 0 -110; armL -120 0 0; handL 160 0 0");
		put(BossMove.ARMS, "18 body -6 0 0; armR 0 0 -150; foreR 0 0 0; armL 0 0 150; foreL 0 0 0; handL 0 0 -150; head -10 0 0 | 30 armR 0 0 -152; armL 0 0 152; handL 0 0 -152 | 34! body 6 0 0 0 -0.45 0; armR 0 0 -62; armL 0 0 62; handL 0 0 -62; head 4 0 0 | 168 body 6 0 0 0 -0.45 0; armR 0 0 -62; foreR 0 0 0; armL 0 0 62; foreL 0 0 0; handL 0 0 -62; head 4 0 0 | 176 body 14 0 6; head 20 0 8; armR 0 0 -30");
	}

	private BossAnims() {}

	private static float[][] copy(float[][] a) {
		float[][] out = new float[a.length][];
		for (int i = 0; i < a.length; i++) out[i] = a[i].clone();
		return out;
	}

	/** 構えへ戻る最後のこま。 */
	private static String back(int kind, int time) {
		StringBuilder s = new StringBuilder(" | " + time);
		for (int i = 0; i < PARTS; i++) {
			float[] v = REST[kind][i];
			s.append(i == 0 ? " " : "; ").append(NAMES[i]);
			for (float f : v) s.append(' ').append(f);
		}
		return s.toString();
	}

	private static void put(BossMove m, String text) {
		MOVES.put(m, new Clip(REST[m.kind.ordinal()], m.ticks, false, text));
	}

	/**
	 * 姿勢。age は今の動作の経過 tick、walk は歩いた距離、stride は歩いている強さ 0〜1、time は絶え間なく進む tick。
	 */
	static float[][] pose(int kind, int state, BossMove move, float age, float walk, float stride, float time, int phase) {
		float[][] p = copy(REST[kind]);
		switch (state) {
			case SLEEP -> SLEEPS[kind].sample(0, p);
			case WAKE -> WAKES[kind].sample(age, p);
			case KNEEL -> KNEELS[kind].sample(age, p);
			case SHIFT -> SHIFTS[kind].sample(age, p);
			case DYING -> DEATHS[kind].sample(age, p);
			case MOVE -> {
				if (move != null && move.kind.ordinal() == kind) MOVES.get(move).sample(age, p);
			}
			default -> {}
		}
		if (state == SLEEP) return p;
		// 息づかい。傷むほど大きく揺れる
		float calm = state == DYING ? 0 : state == WAKE ? Math.min(1, age / 60) : 1;
		float b = (float) Math.sin(time * 0.09) * calm, b2 = (float) Math.sin(time * 0.09 + 0.9) * calm;
		p[BODY][0] += b * (1.2f + phase * 0.5f);
		p[BODY][4] += b * 0.03f;
		p[HEAD][0] -= b2 * 1.6f;
		p[ARM_R][2] -= b2 * 1.5f;
		p[ARM_L][2] += b2 * 1.5f;
		// 段階が進むと歯車がかんで、時々がくつく
		if (phase > 0 && calm == 1) {
			float tick = time % (phase == 1 ? 70 : 38);
			if (tick < 5) p[HEAD][2] += (float) Math.sin(tick * 2.4) * 7;
		}
		if (state == KNEEL || state == SHIFT) p[BODY][2] += (float) Math.sin(time * 1.9) * 1.1f;
		// 歩き
		float s = (float) Math.sin(walk * (kind == 1 ? 1.5f : 2.2f)), c = (float) Math.cos(walk * (kind == 1 ? 1.5f : 2.2f));
		if (kind == 1) {
			p[LEG_R][0] += s * 34 * stride;
			p[LEG_L][0] -= s * 34 * stride;
			p[HIPS][4] += (Math.abs(c) - 0.7f) * 0.16f * stride;
			p[HIPS][2] += c * 4 * stride;
			p[BODY][1] += s * 7 * stride;
			p[ARM_L][0] += s * 22 * stride;
		} else {
			float spin = (float) Math.toDegrees(walk / (kind == 0 ? 0.5 : 0.85));
			if (state == MOVE && move == BossMove.DEPART && age < 24) spin += age * 30;
			p[LEG_R][0] += spin;
			p[LEG_L][0] += spin;
			p[BODY][2] += s * 2.4f * stride;
			p[BODY][4] += Math.abs(s) * 0.05f * stride;
			p[BODY][0] += 5 * stride;
			p[BACK][2] -= s * 2 * stride;
		}
		// 背のぜんまいは回り続ける
		if (kind == 0) p[A][2] += time * (state == KNEEL ? 1 : 5 + phase * 3);
		return p;
	}
}
