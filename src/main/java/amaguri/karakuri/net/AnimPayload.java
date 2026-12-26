package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 周囲の全員へ。entity が動作 Anim の番号を始めた。ticks=長さ、param=補助の値。 */
public record AnimPayload(int entity, int anim, int ticks, int param) implements CustomPacketPayload {
	public static final Type<AnimPayload> TYPE = new Type<>(Karakuri.id("anim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AnimPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, AnimPayload::entity,
		ByteBufCodecs.VAR_INT, AnimPayload::anim,
		ByteBufCodecs.VAR_INT, AnimPayload::ticks,
		ByteBufCodecs.VAR_INT, AnimPayload::param,
		AnimPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
