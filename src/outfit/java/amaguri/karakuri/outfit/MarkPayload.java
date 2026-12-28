package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 同じ次元の全員へ。entity に印が付いた（ticks=0 なら消えた）。by は付けた人の番号。場や持続の効果で付いたなら -1。 */
public record MarkPayload(int entity, int mark, int stacks, int ticks, int by) implements CustomPacketPayload {
	public static final Type<MarkPayload> TYPE = new Type<>(Karakuri.id("mark"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MarkPayload> CODEC = StreamCodec.of(MarkPayload::write, MarkPayload::read);

	private static void write(RegistryFriendlyByteBuf b, MarkPayload p) {
		b.writeVarInt(p.entity);
		b.writeByte(p.mark);
		b.writeVarInt(p.stacks);
		b.writeVarInt(p.ticks);
		b.writeVarInt(p.by);
	}

	private static MarkPayload read(RegistryFriendlyByteBuf b) {
		return new MarkPayload(b.readVarInt(), b.readByte(), b.readVarInt(), b.readVarInt(), b.readVarInt());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
