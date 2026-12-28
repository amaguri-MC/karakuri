package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 傀儡を着替える（Outfit の番号）。 */
public record OutfitPayload(int outfit) implements CustomPacketPayload {
	public static final Type<OutfitPayload> TYPE = new Type<>(Karakuri.id("outfit"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OutfitPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, OutfitPayload::outfit, OutfitPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
