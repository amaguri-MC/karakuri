package amaguri.karakuri.boss;

/**
 * 攻撃の当たる場所と時刻（MC非依存）。サーバーは当たりに、画面は予兆と本体の絵に、同じ値を使う。
 * 時刻は置いた時からの tick。start までが予兆、start〜end が当たる間。yaw は Minecraft と同じ（0 が +Z、度）。
 * lo〜hi は (y からの) 当たる高さ。低い物は跳び、高い物は滑ってくぐる。
 */
public record Zone(Shape shape, Look look, double x, double y, double z, float yaw, float a, float b, float c, float lo, float hi,
		int start, int end, float speed, float damage, int flags) {
	/**
	 * DISC: a=半径 b=内側の安全な半径。LANE: 前へ a、半幅 b。speed があれば長さ c の物が走り抜ける。
	 * FAN: 半径 a、半角 b、内側 c。speed は1tickに回る角度。RING: 半径 c から speed で a まで広がる、厚み b の輪。
	 * WALL: 前へ speed で a まで進む、半幅 b・半厚 c の帯。BAR: 長さ a・半厚 b の棒が speed で回る（内側 c）。
	 * BALL: 半径 b の玉が yaw と上下角 c の向きへ speed で a まで飛ぶ。
	 */
	public enum Shape { DISC, LANE, FAN, RING, WALL, BAR, BALL }

	/** 本体の見た目。 */
	public enum Look { WIND, BEAD, TEA, PAPER, FIRE, COAL, SHOCK, STEAM, TRAIN, LANTERN, SOUND, HAMMER }

	/** 壁や柱の陰なら当たらない / 1秒おきに何度も当たる / 反対側にもある / 親方から放物線で飛んで来る。 */
	public static final int COVER = 1, BURN = 2, TWIN = 4, LOB = 8;
	/** 怪盗の体の半幅。 */
	private static final double BODY = 0.3;

	public boolean has(int flag) {
		return (flags & flag) != 0;
	}

	public boolean active(double t) {
		return t >= start && t <= end;
	}

	/** 動く物の、始まりからの進み。 */
	public double travel(double t) {
		return Math.max(0, t - start) * Math.abs(speed);
	}

	/** t での向き（回る物）。 */
	public double yawAt(double t) {
		return yaw + Math.max(0, Math.min(t, end) - start) * speed;
	}

	private static double wrap(double deg) {
		double d = deg % 360;
		return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
	}

	/** 前後（前が正）と左右へ分ける。 */
	private double[] local(double px, double pz, double yawDeg) {
		double r = Math.toRadians(yawDeg), dx = px - x, dz = pz - z, fx = -Math.sin(r), fz = Math.cos(r);
		return new double[] {dx * fx + dz * fz, dx * fz - dz * fx};
	}

	/** 玉の位置。 */
	public double[] ball(double t) {
		double d = Math.min(a, travel(t)), r = Math.toRadians(yaw), p = Math.toRadians(c);
		return new double[] {x - Math.sin(r) * Math.cos(p) * d, y + Math.sin(p) * d, z + Math.cos(r) * Math.cos(p) * d};
	}

	/** 足元 px,py,pz・背 height の人に当たるか。step は1回の判定で進む tick（速い物のすり抜けを防ぐ）。 */
	public boolean hits(double t, double step, double px, double py, double pz, double height) {
		if (!active(t)) return false;
		if (shape == Shape.BALL) {
			double[] q = ball(t), o = ball(Math.max(start, t - step));
			if (travel(t - step) >= a) return false;
			for (int i = 0; i <= 2; i++) {
				double k = i / 2.0, bx = o[0] + (q[0] - o[0]) * k, by = o[1] + (q[1] - o[1]) * k, bz = o[2] + (q[2] - o[2]) * k;
				double near = Math.max(py, Math.min(py + height, by)), r = b + BODY;
				if ((bx - px) * (bx - px) + (bz - pz) * (bz - pz) + (by - near) * (by - near) <= r * r) return true;
			}
			return false;
		}
		if (py > y + hi || py + height < y + lo) return false;
		double dist = Math.hypot(px - x, pz - z);
		switch (shape) {
			case DISC -> {
				return dist <= a + BODY * 0.5 && (b <= 0 || dist >= b);
			}
			case LANE -> {
				double[] l = local(px, pz, yaw);
				if (Math.abs(l[1]) > b + BODY || l[0] < -BODY || l[0] > a + BODY) return false;
				if (speed == 0) return true;
				double head = travel(t);
				return l[0] <= head + BODY && l[0] >= head - c - Math.abs(speed) * step - BODY;
			}
			case FAN -> {
				if (dist > a + BODY || dist < c) return false;
				double at = Math.toDegrees(Math.atan2(-(px - x), pz - z)), wide = b + Math.toDegrees(Math.atan2(BODY, Math.max(0.5, dist))) + Math.abs(speed) * step / 2;
				return Math.abs(wrap(at - yawAt(t))) <= wide || has(TWIN) && Math.abs(wrap(at - yawAt(t) - 180)) <= wide;
			}
			case RING -> {
				double r = c + travel(t);
				return r <= a && dist <= r + b + BODY && dist >= r - b - Math.abs(speed) * step - BODY;
			}
			case WALL -> {
				double[] l = local(px, pz, yaw);
				double d = travel(t);
				return d <= a && Math.abs(l[1]) <= b && l[0] <= d + c + BODY && l[0] >= d - c - Math.abs(speed) * step - BODY;
			}
			case BAR -> {
				if (dist > a + BODY || dist < c) return false;
				double from = yawAt(t - step), to = yawAt(t);
				for (int i = 0; i <= 3; i++) {
					double[] l = local(px, pz, from + (to - from) * i / 3);
					if (Math.abs(l[1]) <= b + BODY && (l[0] > 0 || has(TWIN))) return true;
				}
				return false;
			}
			default -> {
				return false;
			}
		}
	}

	/** 当たった人を押す向き。 */
	public double[] push(double px, double pz) {
		double dx = px - x, dz = pz - z;
		if (shape == Shape.LANE && speed != 0) {
			double[] l = local(px, pz, yaw);
			double r = Math.toRadians(yaw), s = l[1] >= 0 ? 1 : -1;
			dx = Math.cos(r) * s - Math.sin(r) * 0.6;
			dz = Math.sin(r) * s + Math.cos(r) * 0.6;
		} else if (shape == Shape.WALL || shape == Shape.BALL) {
			dx = -Math.sin(Math.toRadians(yaw));
			dz = Math.cos(Math.toRadians(yaw));
		}
		double len = Math.hypot(dx, dz);
		return len < 1.0e-4 ? new double[] {0, 1} : new double[] {dx / len, dz / len};
	}
}
