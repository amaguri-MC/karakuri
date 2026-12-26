package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;

/** 怪盗1人分の引き金・連射間隔・残弾・装填。時刻は呼び出し側の tick（MC非依存）。 */
final class WeaponState {
	/** 持ち替えてから撃てるまで。 */
	static final int SWAP_TICKS = 5;

	private final int[] ammo = new int[Weapon.values().length];
	/** 武器ごとの次に撃てる時刻。持ち替えても消えない。 */
	private final long[] nextShot = new long[Weapon.values().length];
	private Weapon held;
	private boolean down;
	/** 装填が終わる時刻。0 は装填していない。 */
	private long reloadEnd;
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

	/** 弾を満タンにして、引き金と装填を戻す。連射間隔は残す。 */
	void refill() {
		for (Weapon w : Weapon.values()) ammo[w.ordinal()] = w.mag;
		release();
		reloadEnd = 0;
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
		return (int) Math.round(WeaponMath.charge(now - chargeStart) * 100);
	}

	/** 手の武器を伝える。変われば装填・ため・押しっぱなしを中断する。 */
	void hold(Weapon w, long now) {
		if (w == held) return;
		held = w;
		release();
		reloadEnd = 0;
		combo = 0;
		queuedUntil = -1;
		heavyUntil = -1;
		swapReady = now + SWAP_TICKS;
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

	private boolean shoot(long now, int interval) {
		if (!ready(now)) return false;
		nextShot[held.ordinal()] = now + interval;
		if (held.mag > 0) ammo[held.ordinal()]--;
		return true;
	}

	boolean reload(long now) {
		if (held == null || held.mag == 0 || reloadEnd != 0 || ammo[held.ordinal()] >= held.mag) return false;
		reloadEnd = now + held.reload;
		chargeStart = -1;
		return true;
	}

	/** 引き金を引いた。今すぐ撃つなら true。押したままの二度引きは無視。 */
	boolean pull(long now, int interval) {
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
	int letGo(long now, int interval) {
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
		int ticks = (int) Math.min(WeaponMath.FULL_CHARGE, now - start);
		return ticks > 0 && shoot(now, interval) ? ticks : 0;
	}

	/** 毎tick。装填を進め、連射するなら true。 */
	boolean tick(long now, int interval) {
		if (held == null) return false;
		if (reloadEnd != 0 && now >= reloadEnd) {
			ammo[held.ordinal()] = held.mag;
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
		return held == Weapon.SAMIDARE && shoot(now, interval);
	}

	/** 離したため攻撃を出せるなら true（1回だけ）。間隔中なら明けるまで待つ。 */
	boolean consumeHeavy(long now, int interval) {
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
	int combo(long now, int interval) {
		if (now > comboEnd) combo = 0;
		comboEnd = now + interval + 15;
		combo = combo % 3 + 1;
		return combo;
	}
}
