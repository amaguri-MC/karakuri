package amaguri.karakuri.view;

/** カメラの位置と補間の計算（MC非依存）。箱は {minX,minY,minZ,maxX,maxY,maxZ}。 */
final class CameraMath {
	/** カメラの周りに空けておく幅。ごく手前の描画面（0.05先、視野100度でも隅まで約0.13）が壁に入らない大きさ。 */
	static final double RADIUS = 0.16;
	private static final double SKIN = 0.01;

	private CameraMath() {}

	/** 半径 r の箱を from から delta だけ動かす時、ぶつからずに進める割合 0〜1。 */
	static double sweep(double[] from, double[] delta, double r, Iterable<double[]> boxes) {
		double len = Math.sqrt(delta[0] * delta[0] + delta[1] * delta[1] + delta[2] * delta[2]);
		if (len < 1.0e-9) return 1;
		double best = 1;
		for (double[] b : boxes) {
			double near = Double.NEGATIVE_INFINITY, far = Double.POSITIVE_INFINITY;
			int shallow = -1;
			double depth = Double.POSITIVE_INFINITY, inward = 0;
			boolean miss = false, inside = true;
			for (int a = 0; a < 3 && !miss; a++) {
				double lo = b[a] - r, hi = b[a + 3] + r;
				if (from[a] <= lo || from[a] >= hi) inside = false;
				if (Math.abs(delta[a]) < 1.0e-12) {
					miss = from[a] <= lo || from[a] >= hi;
				} else {
					double t0 = (lo - from[a]) / delta[a], t1 = (hi - from[a]) / delta[a];
					near = Math.max(near, Math.min(t0, t1));
					far = Math.min(far, Math.max(t0, t1));
				}
				double d = Math.min(from[a] - lo, hi - from[a]);
				if (d < depth) {
					depth = d;
					shallow = a;
					inward = from[a] - lo < hi - from[a] ? delta[a] : -delta[a];
				}
			}
			if (miss) continue;
			if (inside) {
				// 初めから触れている壁からは、離れる向きか沿う向きにだけ動ける
				if (shallow >= 0 && inward > 1.0e-9) return 0;
				continue;
			}
			if (near >= far || far <= 0 || near >= best) continue;
			best = Math.max(0, Math.max(0, near) - SKIN / len);
		}
		return best;
	}

	/** 一定時間で差が縮む補間。コマ数が違っても同じ速さになる。 */
	static double ease(double now, double to, double rate, double dt) {
		return to + (now - to) * Math.exp(-rate * dt);
	}

	/** 壁で詰まる時は即座に、離れる時はゆっくり。 */
	static double pull(double now, double free, double rate, double dt) {
		return free <= now ? free : Math.min(free, ease(now, free, rate, dt));
	}

	static double[] forward(double yaw, double pitch) {
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
		return new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
	}

	/** 向いている方の右。 */
	static double[] right(double yaw) {
		double y = Math.toRadians(yaw);
		return new double[] {-Math.cos(y), 0, -Math.sin(y)};
	}

	/** 見上げた時にカメラが下がる角度の限度。床すれすれから見上げ、床に押されて寄り過ぎない。 */
	static final double LOW = 23;

	/** 見ている上下の角度から、本人のまわりを回る角度。見上げる側だけ、LOW へなめらかに近づく。 */
	static double orbit(double pitch) {
		return pitch >= 0 ? pitch : -LOW * (1 - Math.exp(pitch / LOW));
	}

	/**
	 * 目 eye から out だけずらし、向きの後ろへ back 下がった位置を決める。{x, y, z, ずらせた割合, 後ろへ下がれた割合}。
	 * まず横へ、次に後ろへ動かすので、途中に壁があっても向こう側へは出ない。
	 */
	static double[] place(double[] eye, double yaw, double pitch, double[] out, double back, Iterable<double[]> boxes) {
		double[] f = forward(yaw, pitch);
		double s = sweep(eye, out, RADIUS, boxes);
		double[] at = {eye[0] + out[0] * s, eye[1] + out[1] * s, eye[2] + out[2] * s};
		double[] behind = {-f[0] * back, -f[1] * back, -f[2] * back};
		double b = sweep(at, behind, RADIUS, boxes);
		return new double[] {at[0] + behind[0] * b, at[1] + behind[1] * b, at[2] + behind[2] * b, s, b};
	}

	/** カメラからの線のうち、本人の横を過ぎた所までの長さ。本人の後ろにある物を狙わないため。 */
	static double skip(double[] camera, double[] eye, double[] f) {
		double d = (eye[0] - camera[0]) * f[0] + (eye[1] - camera[1]) * f[1] + (eye[2] - camera[2]) * f[2];
		return Math.max(0, d) + 0.3;
	}

	/** 天井までの高さから、狭い所の割合。2.2以下で1、2.8以上で0。 */
	static double tight(double headroom) {
		return Math.max(0, Math.min(1, (2.8 - headroom) / 0.6));
	}
}
