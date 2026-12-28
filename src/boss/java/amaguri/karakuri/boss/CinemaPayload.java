package amaguri.karakuri.boss;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 親方のムービー。scene は 0=登場 1=撃破 -1=取りやめ。x,y,z は親方の足元、yaw は親方の向き。 */
public record CinemaPayload(int boss, int kind, int scene, int ticks, double x, double y, double z, float yaw) implements CustomPacketPayload {
	public static final int ENTER = 0, FALL = 1, STOP = -1;
	public static final Type<CinemaPayload> TYPE = new Type<>(Karakuri.id("boss_cinema"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CinemaPayload> CODEC = StreamCodec.of(CinemaPayload::write, CinemaPayload::read);

	private static void write(RegistryFriendlyByteBuf b, CinemaPayload p) {
		b.writeVarInt(p.boss);
		b.writeVarInt(p.kind);
		b.writeByte(p.scene);
		b.writeVarInt(p.ticks);
		b.writeDouble(p.x);
		b.writeDouble(p.y);
		b.writeDouble(p.z);
		b.writeFloat(p.yaw);
	}

	private static CinemaPayload read(RegistryFriendlyByteBuf b) {
		return new CinemaPayload(b.readVarInt(), b.readVarInt(), b.readByte(), b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
