package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 傀儡の道具の番号 0〜3。 */
public record AbilityPayload(int ability) implements CustomPacketPayload {
	public static final Type<AbilityPayload> TYPE = new Type<>(Karakuri.id("ability"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AbilityPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, AbilityPayload::ability,
		AbilityPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
