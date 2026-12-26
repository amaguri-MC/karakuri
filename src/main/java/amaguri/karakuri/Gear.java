package amaguri.karakuri;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** 持っている歯車1個。x,y は盤の左上マス（はめていなければ -1）。rot は縦横の入れ替え。 */
public record Gear(int uid, GearType kind, int level, int x, int y, boolean rot) {
	private static final Codec<GearType> KIND = Codec.STRING.xmap(GearType::valueOf, GearType::name);
	public static final Codec<Gear> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.fieldOf("uid").forGetter(Gear::uid),
		KIND.fieldOf("kind").forGetter(Gear::kind),
		Codec.INT.fieldOf("level").forGetter(Gear::level),
		Codec.INT.fieldOf("x").forGetter(Gear::x),
		Codec.INT.fieldOf("y").forGetter(Gear::y),
		Codec.BOOL.fieldOf("rot").forGetter(Gear::rot)
	).apply(i, Gear::new));

	public boolean placed() {
		return x >= 0 && y >= 0;
	}

	public int w() {
		return rot ? kind.h : kind.w;
	}

	public int h() {
		return rot ? kind.w : kind.h;
	}

	public Gear at(int nx, int ny, boolean r) {
		return new Gear(uid, kind, level, nx, ny, r);
	}

	public Gear withLevel(int l) {
		return new Gear(uid, kind, l, x, y, rot);
	}
}
