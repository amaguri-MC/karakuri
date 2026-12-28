package amaguri.karakuri.outfit;

/** 人形に付く「印」の種類。頭の上の紋（MarkArt）と、照準のそばの短い文（MarkFx）に使う。並びは通信の番号。 */
public enum Mark {
	RUST("ゆるみ", 0xE8B84A, 3),
	STITCH("影ぬい", 0xA9B4D6, 1),
	CANDY("固まり", 0xFF9A5C, 1),
	INK("目つぶし", 0x7C88A8, 1),
	COWER("すくみ", 0xE0604A, 1),
	STAGGER("ふらつき", 0xD8D060, 1),
	STUN("崩れ", 0xFFD060, 1),
	TOW("引き回し", 0x6FC4C8, 1),
	EYE("的", 0xFF5A48, 1),
	SEEN("透かし", 0xB0A0FF, 1),
	WEB("糸", 0xE8E4F4, 1),
	BEAN("豆", 0xB8D060, 12),
	BURN("燃え", 0xFF7A28, 1),
	WET("濡れ", 0x60B8FF, 1),
	SLEEP("ねむり", 0x98A0F0, 1),
	SLOW("鈍り", 0xC07A48, 1),
	TIME("時の淀み", 0x7FD8C0, 1);

	public final String jaName;
	public final int color;
	/** 重なる数の上限。 */
	public final int max;

	Mark(String jaName, int color, int max) {
		this.jaName = jaName;
		this.color = color;
		this.max = max;
	}

	public static Mark byIndex(int i) {
		return i >= 0 && i < values().length ? values()[i] : null;
	}
}
