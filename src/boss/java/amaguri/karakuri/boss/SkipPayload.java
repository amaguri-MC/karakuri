package amaguri.karakuri.boss;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S ムービーを飛ばす（本人だけ）。 */
public record SkipPayload(int boss) implements CustomPacketPayload {
	public static final Type<SkipPayload> TYPE = new Type<>(Karakuri.id("boss_skip"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SkipPayload> CODEC = StreamCodec.of((b, p) -> b.writeVarInt(p.boss), b -> new SkipPayload(b.readVarInt()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
