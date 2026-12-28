package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C 墨師と奈落番の技の見た目。id ごとに始まり（種類）・MOVE（動いた、段階が変わった）・END（終わった）を送る。
 * 形は全部画面側で描くので、世界には何も残らない。actor は付いて行く相手の番号。
 */
public record TrickPayload(int id, int kind, int actor, int ticks, double x, double y, double z, float yaw, float size, int data) implements CustomPacketPayload {
	/** 墨溜まり・墨の犬・墨つぶて・目の墨・龍の支度・龍。 */
	public static final int DIVE = 0, HOUND = 1, GLOB = 2, BLIND = 3, WELL = 4, DRAGON = 5;
	/** せり・落とし戸・回り戸・幕。 */
	public static final int RISER = 6, PIT = 7, PANEL = 8, CURTAIN = 9;
	public static final int MOVE = 10, END = 11;
	/** 見習い怪盗: 煙・おとり・かぎ縄・時の淀み。絵は NightArt。 */
	public static final int SMOKE = 20, DECOY = 21, WIRE = 22, SLOW = 23;
	/** 影絵師: 影渡り・透かし絵・影ぬい・夜のとばり・残した影。 */
	public static final int STEP = 24, SEE = 25, SEW = 26, VEIL = 27, ECHO = 28;
	/** 時計職人: ネジ・巻き戻し・残像・早回し・鐘の支度・鐘。 */
	public static final int SCREW = 29, REWIND = 30, GHOST = 31, HASTE = 32, CHIME = 33, TOLL = 34;

	public static final Type<TrickPayload> TYPE = new Type<>(Karakuri.id("trick"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TrickPayload> CODEC = StreamCodec.of(TrickPayload::write, TrickPayload::read);

	private static void write(RegistryFriendlyByteBuf b, TrickPayload p) {
		b.writeVarInt(p.id);
		b.writeByte(p.kind);
		b.writeVarInt(p.actor);
		b.writeVarInt(p.ticks);
		b.writeDouble(p.x);
		b.writeDouble(p.y);
		b.writeDouble(p.z);
		b.writeFloat(p.yaw);
		b.writeFloat(p.size);
		b.writeVarInt(p.data);
	}

	private static TrickPayload read(RegistryFriendlyByteBuf b) {
		return new TrickPayload(b.readVarInt(), b.readByte(), b.readVarInt(), b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(),
			b.readFloat(), b.readFloat(), b.readVarInt());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
