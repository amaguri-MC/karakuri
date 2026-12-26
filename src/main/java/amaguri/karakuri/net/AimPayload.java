package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 毎tick。画面中央の照準が指す世界の座標。 */
public record AimPayload(double x, double y, double z) implements CustomPacketPayload {
	public static final Type<AimPayload> TYPE = new Type<>(Karakuri.id("aim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AimPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.DOUBLE, AimPayload::x,
		ByteBufCodecs.DOUBLE, AimPayload::y,
		ByteBufCodecs.DOUBLE, AimPayload::z,
		AimPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
