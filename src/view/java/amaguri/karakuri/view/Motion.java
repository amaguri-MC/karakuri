package amaguri.karakuri.view;

/** 立ち姿に動作を重ねて1コマ分の骨組みを作る（MC非依存）。体の動きと腕の動きは同時に1つずつ流せる。 */
final class Motion {
	/** 始まりと終わりを混ぜる tick 数。 */
	static final double BLEND = 4;

	/** 流れている動作1つ。時刻は呼び出し側の tick（止めの間は進まない時計）。 */
	static final class Layer {
		final Clip clip;
		final int param;
		final double ticks;
		final double start;
		/** Anim の名前。 */
		String name = "";
		/** 打ち切った時刻。続いていれば無限大。 */
		double cut = Double.POSITIVE_INFINITY;

		Layer(Clip clip, int param, double ticks, double start) {
			this.clip = clip;
			this.param = param;
			this.ticks = ticks;
			this.start = start;
		}

		double elapsed(double now) {
			return Math.max(0, Math.min(now, cut) - start);
		}

		double in() {
			return ticks >= 12 ? clip.blend : Math.max(1, ticks / 3);
		}

		double weight(double now) {
			double e = elapsed(now);
			double w = Q.smooth(e / in());
			if (e > ticks) w *= 1 - Q.smooth((e - ticks) / clip.blend);
			if (now > cut) w *= 1 - Q.smooth((now - cut) / clip.blend);
			return w;
		}

		boolean done(double now) {
			return elapsed(now) >= ticks + clip.blend || now >= cut + clip.blend;
		}

		private double time(double now) {
			return clip.time(elapsed(now), ticks);
		}

		private final double[] sidesIn = new double[Rig.JOINTS], sidesOut = new double[Rig.JOINTS];

		private double[] sides(double now) {
			return settling(now) ? sidesOut : sidesIn;
		}

		private boolean settling(double now) {
			return elapsed(now) > ticks || now > cut;
		}
	}

	/** 結果。power=立ち姿より動作が効いている割合、wind=布のなびき。 */
	record Frame(Rig rig, double power, double wind) {}

	private Motion() {}

	static Frame compose(Stance.In in, Iterable<Layer> layers, double now) {
		double power = 0, moving = 0, spin = 0, keepR = 0, keepL = 0, wind = 0, headW = 0;
		for (Layer l : layers) {
			double w = l.weight(now);
			power = Math.max(power, w);
			wind = Math.max(wind, w * l.clip.wind);
			if (!l.clip.body) continue;
			moving = Math.max(moving, w);
			if (l.clip.spins) spin = Math.max(spin, w);
		}
		// 宙返りの間は狙えない。腕は体の動きに任せる
		double aim = in.aim * (1 - spin);
		double arms = 1 - Q.smooth(aim);
		in.aim = aim;

		Rig r = Stance.body(in);
		double[] head = Q.ID;
		for (Layer l : layers) {
			if (!l.clip.body) continue;
			double w = l.weight(now);
			l.clip.apply(r, l.time(now), w, 1, arms, 1, l.settling(now), l.sides(now));
			if (l.clip.has(Rig.RARM)) keepR = Math.max(keepR, w * arms);
			if (l.clip.has(Rig.LARM)) keepL = Math.max(keepL, w * arms);
			if (l.clip.has(Rig.HEAD)) {
				headW = Math.max(headW, w);
				head = r.q[Rig.HEAD];
			}
		}
		Stance.arms(r, in, keepR, keepL, moving);
		// 両手の武器は、体の動きが左手を決めていなければ添える
		for (Layer l : layers) {
			if (l.clip.body && in.weapon == Stance.TACHIKIRI && l.clip.has(Rig.RARM) && !l.clip.has(Rig.LARM)) {
				r.holdWithLeft(Stance.leftGrip(in.weapon), l.weight(now) * arms, in.puppet);
			}
		}

		double legs = (1 - moving) * (1 - in.air) * (1 - in.climb) * (1 - Math.min(1, in.speed * 1.4));
		for (Layer l : layers) {
			if (l.clip.body) continue;
			double w = l.weight(now) * (1 - spin);
			l.clip.apply(r, l.time(now), w, legs, 1, Clips.scale(l.clip, l.param), l.settling(now), l.sides(now));
			if (in.weapon == Stance.TACHIKIRI && l.clip.has(Rig.RARM) && !l.clip.has(Rig.LARM)) r.holdWithLeft(Stance.leftGrip(in.weapon), w, in.puppet);
		}

		if (!in.puppet) r.straighten();
		// 顔は最後に決める。体がどう傾いても見ている先を向く
		// 回っている間は体と一緒に回す（首だけが逆を向かないように）
		Rig still = r.copy();
		still.q[Rig.ROOT] = Q.mix(r.q[Rig.ROOT], Q.ID, spin);
		double[] look = Q.limit(Q.mul(Q.inv(r.q[Rig.TORSO]), Stance.look(still, in)), 85);
		r.q[Rig.HEAD] = Q.mix(look, head, headW);

		// 立っている間は、どの形でも床にめり込まず浮きもしない
		double gap = r.lowest() - 24.1;
		if (gap < 0) gap = gap < -1.5 * in.sprint ? gap * (1 - moving) : 0;
		r.p[Rig.ROOT][1] -= gap * (1 - in.air) * (1 - in.climb);
		return new Frame(r, power, wind);
	}
}
