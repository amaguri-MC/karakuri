package amaguri.karakuri.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 動作1つ分のキーフレーム表（MC非依存）。行は「時刻 部位 x y z [ずれx y z] [補間]」。時刻は長さに対する 0〜1。 */
final class Clip {
	/** 全身を使う動き（移動・倒れる）か、腕と胴だけの動きか。 */
	final boolean body;
	/** 回り切る動き。照準や顔の向きを追わない。 */
	final boolean spins;
	/** くり返す周期（tick）。0 なら1回きり。 */
	final int loop;
	/** これより長くは伸ばさず、最後の形で待つ（tick）。0 なら制限なし。 */
	final int cap;
	/** 今の構えに足す（反動）。胴は常に足す。 */
	final boolean add;
	/** 布のなびき。 */
	final double wind;
	/** 入りと戻りを混ぜる tick 数。 */
	double blend = Motion.BLEND;
	private final Map<Integer, List<double[]>> tracks = new HashMap<>();

	private Clip(boolean body, boolean spins, boolean add, int loop, int cap, double wind) {
		this.body = body;
		this.spins = spins;
		this.add = add;
		this.loop = loop;
		this.cap = cap;
		this.wind = wind;
	}

	private Clip(boolean body, boolean spins, boolean add, int loop, int cap, double wind, String table) {
		this(body, spins, add, loop, cap, wind);
		for (String line : table.strip().split("\n")) {
			String[] w = line.strip().split("\\s+");
			int joint = List.of(Rig.NAMES).indexOf(w[1]);
			String last = w[w.length - 1];
			boolean named = Character.isLetter(last.charAt(0));
			int n = w.length - (named ? 1 : 0);
			if (joint < 0 || n != 5 && n != 8) throw new IllegalArgumentException(line);
			double[] k = new double[8];
			k[0] = Double.parseDouble(w[0]);
			for (int i = 2; i < n; i++) k[i - 1] = Double.parseDouble(w[i]);
			k[7] = !named ? 0 : "SLIO".indexOf(last.charAt(0));
			tracks.computeIfAbsent(joint, j -> new ArrayList<>()).add(k);
		}
	}

	static Clip body(boolean spins, int loop, int cap, double wind, String table) {
		return new Clip(true, spins, false, loop, cap, wind, table);
	}

	static Clip upper(String table) {
		return new Clip(false, false, false, 0, 0, 0.35, table);
	}

	static Clip kick(String table) {
		return new Clip(false, false, true, 0, 0, 0, table);
	}

	/** 部位を1つ外した写し。 */
	Clip without(int joint) {
		Clip c = new Clip(body, spins, add, loop, cap, wind).soft(blend);
		c.tracks.putAll(tracks);
		c.tracks.remove(joint);
		return c;
	}

	/** 入りと戻りをゆっくりにする。 */
	Clip soft(double ticks) {
		blend = ticks;
		return this;
	}

	boolean has(int joint) {
		return tracks.containsKey(joint);
	}

	double time(double elapsed, double ticks) {
		if (loop > 0) return elapsed % loop / loop;
		return Math.max(0, Math.min(1, elapsed / Math.max(1, cap > 0 ? Math.min(cap, ticks) : ticks)));
	}

	/** 回し切った角度を -180〜180 へ戻す（途中で弱める時に巻き戻らないように）。 */
	static double wrap(double deg) {
		return deg - 360 * Math.round(deg / 360);
	}

	/** {x,y,z,ずれx,y,z}。補間は、その行へ向かう時の緩め方（S=両端 L=一定 I=加速 O=減速）。 */
	double[] at(int joint, double t) {
		List<double[]> keys = tracks.get(joint);
		double[] a = keys.get(0);
		for (double[] b : keys) {
			if (t <= b[0]) {
				double u = b[0] <= a[0] ? 1 : (t - a[0]) / (b[0] - a[0]);
				u = switch ((int) b[7]) {
					case 1 -> u;
					case 2 -> u * u;
					case 3 -> 1 - (1 - u) * (1 - u);
					default -> Q.smooth(u);
				};
				double[] out = new double[6];
				for (int i = 0; i < 6; i++) out[i] = a[i + 1] + (b[i + 1] - a[i + 1]) * u;
				return out;
			}
			a = b;
		}
		return java.util.Arrays.copyOfRange(a, 1, 7);
	}

	/**
	 * r に重ねる。w=混ぜる割合、legs=腕の動きが足まで使ってよい割合、arms=体の動きが腕を使ってよい割合、
	 * scale=反動の強さ、settle=消えていく途中、
	 * sides=部位ごとの回る側（0 なら今決めて書き込む）。
	 */
	void apply(Rig r, double t, double w, double legs, double arms, double scale, boolean settle, double[] sides) {
		for (int j = 0; j < Rig.JOINTS; j++) {
			if (!has(j)) continue;
			double[] k = at(j, t);
			boolean leg = j == Rig.RLEG || j == Rig.LLEG || j == Rig.ROOT || j == Rig.RKNEE || j == Rig.LKNEE;
			double part = w * (body || !leg ? 1 : legs);
			if (body && (j >= Rig.RARM && j <= Rig.WRIST || j == Rig.RELBOW || j == Rig.LELBOW || j == Rig.LWRIST)) part *= arms;
			if (part <= 0) continue;
			if (add || !body && j == Rig.TORSO) {
				double[] d = Q.xyz(k[0] * scale, k[1] * scale, k[2] * scale);
				d = Q.mix(Q.ID, d, part);
				r.q[j] = j == Rig.TORSO ? Q.mul(d, r.q[j]) : Q.mul(r.q[j], d);
				for (int i = 0; i < 3; i++) r.p[j][i] += k[3 + i] * scale * part;
				continue;
			}
			if (j == Rig.ROOT) {
				// 360度を超える回転が近道しないよう、角度のまま弱める
				if (settle) for (int i = 0; i < 3; i++) k[i] = wrap(k[i]);
				r.q[j] = Q.mul(Q.xyz(k[0] * part, k[1] * part, k[2] * part), Q.mix(r.q[j], Q.ID, part));
			} else {
				Rig o = new Rig();
				o.set(j, k[0], k[1], k[2]);
				if (sides[j] == 0) sides[j] = Q.side(r.q[j], o.q[j]);
				r.q[j] = Q.mix(r.q[j], o.q[j], part, sides[j]);
			}
			for (int i = 0; i < 3; i++) r.p[j][i] += (k[3 + i] - r.p[j][i]) * Math.min(1, part);
		}
	}
}
