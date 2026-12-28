package amaguri.karakuri.weapon;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** S2C 近くの全員へ。続く帯・飛ぶ玉・糸・豆・火など、形の残る演出（fx の Arts が受ける）。中身は kind ごと。 */
public record ArtPayload(int weapon, int kind, int id, int a, int b, Vec3 from, Vec3 to) implements CustomPacketPayload {
	/** 続けて出る帯。id=撃つ人 a=先（0空 1壁 2人形） b=強まり0〜100 from=筒先 to=届いた所。 */
	public static final int STREAM = 0;
	/** 飛ぶ独楽と鶴。id=玉の番号 a=床にいるなら1 from=場所 to=1tickの動き。 */
	public static final int FLY = 1;
	/** 玉が消えた。id=玉の番号 a=0:止まった 1:壁 2:人形 from=場所。 */
	public static final int FLY_END = 2;
	/** 一番星を投げた。id=投げた人 b=強まり from=手 to=1tickの動き。 */
	public static final int BALL_OUT = 3;
	/** 玉が戻り始めた。a=手に着くまでのtick b=強まり from=場所。 */
	public static final int BALL_BACK = 4;
	/** a=0:手に戻った 1:拍子よく受けた 2:取り損ねた 3:しまった b=次の強まり。 */
	public static final int BALL_CATCH = 5;
	/** 糸。id と a は人形（a=-1 なら片端が垂れる） b=残りtick。 */
	public static final int TIE = 6;
	/** 糸を傷が伝わった。id から a へ b=威力。 */
	public static final int THRUM = 7;
	/** 貼り付いた豆。id=豆の番号 a=人形（-1 なら壁） b=残りtick from=壁なら場所、人形なら体の向きから見た位置。 */
	public static final int BEAN = 8;
	/** 豆が弾けた。id=豆の番号 a=何番目 b=残っている人形の番号（-1 なら壁） from=場所。 */
	public static final int POP = 9;
	/** 本人だけ。a=貼ってある豆の数。 */
	public static final int BEANS = 10;
	/** 燃えている。id=人形 a=残りtick（0 で消えた）。 */
	public static final int BURN = 11;
	/** 濡れている。id=人形 a=残りtick。 */
	public static final int WET = 12;

	public static final Type<ArtPayload> TYPE = new Type<>(Karakuri.id("art"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ArtPayload> CODEC = StreamCodec.of(ArtPayload::write, ArtPayload::read);

	private static void write(RegistryFriendlyByteBuf b, ArtPayload s) {
		b.writeVarInt(s.weapon);
		b.writeVarInt(s.kind);
		b.writeVarInt(s.id);
		// -1 を短く送る
		b.writeVarInt(s.a + 1);
		b.writeVarInt(s.b + 1);
		vec(b, s.from);
		vec(b, s.to);
	}

	private static void vec(RegistryFriendlyByteBuf b, Vec3 v) {
		b.writeFloat((float) v.x);
		b.writeFloat((float) v.y);
		b.writeFloat((float) v.z);
	}

	private static ArtPayload read(RegistryFriendlyByteBuf b) {
		return new ArtPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt() - 1, vec(b), vec(b));
	}

	private static Vec3 vec(RegistryFriendlyByteBuf b) {
		return new Vec3(b.readFloat(), b.readFloat(), b.readFloat());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
