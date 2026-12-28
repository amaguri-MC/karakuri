package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;

/** 怪盗1人分の引き金・連射間隔・残弾・装填。時刻は呼び出し側の tick（MC非依存）。 */
final class WeaponState {
	/** 持ち替えてから撃てるまで。 */
	static final int SWAP_TICKS = 5;

	private final int[] ammo = new int[Weapon.values().length];
	/** 武器ごとの次に撃てる時刻。持ち替えても消えない。 */
	private final double[] nextShot = new double[Weapon.values().length];
	/** 歯車の倍率: 弾の数・装填の時間・ためる速さ。 */
	private double magMult = 1, reloadMult = 1, chargeMult = 1;
	private Weapon held;
	private boolean down;
	/** 装填が終わる時刻。0 は装填していない。 */
	private long reloadEnd;
	/** 装填中に近接へ替えた銃と、その装填が終わる時刻。同じ銃へ戻れば続きから。 */
	private Weapon asideGun;
	private long asideEnd;
	private long chargeStart = -1;
	private long swapReady;
	/** 間隔が明ける直前の入力を覚えておく期限。 */
	private long queuedUntil = -1;
	private int combo;
	private long comboEnd;
	/** 離したため攻撃が、間隔が明けるのを待つ期限。 */
	private long heavyUntil = -1;

	WeaponState() {
		refill();
	}

	/** 歯車を伝える。弾の上限が減ったら、あふれた分は消える。 */
	void tune(double mag, double reload, double charge) {
		if (mag != magMult) for (Weapon w : Weapon.values()) ammo[w.ordinal()] = Math.min(ammo[w.ordinal()], GunRules.mag(w, mag));
		magMult = mag;
		reloadMult = reload;
		chargeMult = charge;
	}

	private int cap(Weapon w) {
		return GunRules.mag(w, magMult);
	}

	/** 弾を満タンにして、引き金と装填を戻す。連射間隔は残す。 */
	void refill() {
		for (Weapon w : Weapon.values()) ammo[w.ordinal()] = cap(w);
		release();
		reloadEnd = 0;
		asideGun = null;
		combo = 0;
		heavyUntil = -1;
	}

	Weapon held() {
		return held;
	}

	int ammo() {
		return held == null ? 0 : ammo[held.ordinal()];
	}

	int reloadLeft(long now) {
		return reloadEnd == 0 ? 0 : (int) Math.max(0, reloadEnd - now);
	}

	/** ため 0〜100。 */
	int chargePercent(long now) {
		if (chargeStart < 0) return 0;
		if (held != null && held.slot == Weapon.Slot.MELEE) return (int) Math.min(100, (now - chargeStart) * 100 / MeleeRules.HEAVY_HOLD);
		return (int) Math.round(WeaponMath.charge((long) ((now - chargeStart) * chargeMult)) * 100);
	}

	/** 手の武器を伝える。変われば装填・ため・押しっぱなしを中断する。 */
	void hold(Weapon w, long now) {
		if (w == held) return;
		boolean melee = w != null && w.slot == Weapon.Slot.MELEE;
		if (melee && reloadEnd > 0 && held != null) {
			asideGun = held;
			asideEnd = reloadEnd;
		}
		held = w;
		release();
		reloadEnd = !melee && w != null && w == asideGun ? Math.max(asideEnd, now + 1) : 0;
		if (!melee) asideGun = null;
		combo = 0;
		queuedUntil = -1;
		heavyUntil = -1;
		// 近接はすぐ抜ける（クイック近接のため）
		swapReady = melee ? now : now + SWAP_TICKS;
	}

	/** 撃たずに指を離す（画面を開いた時など）。 */
	void cancel() {
		queuedUntil = -1;
		heavyUntil = -1;
		release();
	}

	private void release() {
		down = false;
		chargeStart = -1;
	}

	boolean ready(long now) {
		return held != null && now >= swapReady && now >= nextShot[held.ordinal()] && reloadEnd == 0
			&& (held.mag == 0 || ammo[held.ordinal()] > 0);
	}

	/** interval は端数を持てる。押し続けて撃つ間は端数を次へ繰り越すので、少しの速さの差も効く。 */
	private boolean shoot(long now, double interval) {
		if (!ready(now)) return false;
		double due = nextShot[held.ordinal()];
		nextShot[held.ordinal()] = (now - due < 1 ? due : now) + interval;
		if (held.mag > 0) ammo[held.ordinal()]--;
		return true;
	}

	boolean reload(long now) {
		if (held == null || held.mag == 0 || reloadEnd != 0 || ammo[held.ordinal()] >= cap(held)) return false;
		reloadEnd = now + GunRules.reload(held, reloadMult);
		chargeStart = -1;
		return true;
	}

	/** 引き金を引いた。今すぐ撃つなら true。押したままの二度引きは無視。 */
	boolean pull(long now, double interval) {
		if (held == null || down) return false;
		down = true;
		if (held == Weapon.ENRAI) {
			if (ready(now)) chargeStart = now;
			return false;
		}
		if (held.slot == Weapon.Slot.MELEE) chargeStart = now;
		if (shoot(now, interval)) return true;
		queuedUntil = now + 3;
		return false;
	}

	/** 引き金を離した。ためた弾を撃つならためた tick、撃たないなら0。 */
	int letGo(long now, double interval) {
		long start = chargeStart;
		release();
		if (start < 0) return 0;
		if (held != null && held.slot == Weapon.Slot.MELEE) {
			// ため攻撃は consumeHeavy で出す
			if (MeleeRules.heavy(now - start)) {
				queuedUntil = -1;
				heavyUntil = now + 40;
			}
			return 0;
		}
		int ticks = (int) Math.min(WeaponMath.FULL_CHARGE, (now - start) * chargeMult);
		return ticks > 0 && shoot(now, interval) ? ticks : 0;
	}

	/** 毎tick。装填を進め、連射するなら true。 */
	boolean tick(long now, double interval) {
		if (held == null) return false;
		if (reloadEnd != 0 && now >= reloadEnd) {
			ammo[held.ordinal()] = cap(held);
			reloadEnd = 0;
		}
		if (held.mag > 0 && ammo[held.ordinal()] == 0) reload(now);
		if (queuedUntil >= 0) {
			if (now > queuedUntil) queuedUntil = -1;
			else if (shoot(now, interval)) {
				queuedUntil = -1;
				return true;
			}
		}
		if (!down) return false;
		if (held == Weapon.ENRAI && chargeStart < 0 && ready(now)) chargeStart = now;
		return GunRules.auto(held) && shoot(now, interval);
	}

	/** 離したため攻撃を出せるなら true（1回だけ）。間隔中なら明けるまで待つ。 */
	boolean consumeHeavy(long now, double interval) {
		if (heavyUntil < 0) return false;
		if (now > heavyUntil) {
			heavyUntil = -1;
			return false;
		}
		if (!shoot(now, interval)) return false;
		heavyUntil = -1;
		combo = 0;
		return true;
	}

	/** 近接を1回振った。連撃の段 1〜3 を返す。 */
	int combo(long now, double interval) {
		if (now > comboEnd) combo = 0;
		comboEnd = now + (long) Math.ceil(interval) + 15;
		combo = combo % 3 + 1;
		return combo;
	}
}
