package amaguri.karakuri.guard;

/** 人形の動作（同期データ）。見張りと親方の振りかぶりだけは従来どおり windup を使う。 */
public enum Act {
	NONE(0),
	/** 近接の振りかぶり。長さは種類ごと（Tactics.strikeTicks）。 */
	STRIKE(10),
	/** 弓の狙い（1秒）。 */
	AIM(20),
	/** 独楽の予告（0.8秒）。 */
	SPIN(16),
	CHARGE(20),
	/** 壁に当たった・盾を崩された・天井から落とされた。好機。 */
	STUN(40),
	/** 鎖を巻き上げて天井へ。 */
	CLIMB(30),
	/** 天井を這う。 */
	CLING(60),
	/** 飛びかかる前の身構え。 */
	READY(14),
	POUNCE(24),
	/** 大技の後のすき。 */
	RECOVER(16),
	/** 不意打ちを受けた（近接の武器ごと。長さは密偵の動きと同じ）。ぜんまいを抜かれる・糸を断たれる・独楽にされる・浮かされる。 */
	UNWIND(16),
	CUT(18),
	WHIRL(18),
	LOFT(16),
	/** 打ち縮められる・あごを掛けて引き倒される・墨の線を引かれて固まる・見得を切って幕が下りる。 */
	POUND(17),
	TOPPLE(18),
	INKED(18),
	CURTAIN(18);

	public final int ticks;

	Act(int ticks) {
		this.ticks = ticks;
	}

	public static Act byIndex(int i) {
		return i >= 0 && i < values().length ? values()[i] : NONE;
	}
}
