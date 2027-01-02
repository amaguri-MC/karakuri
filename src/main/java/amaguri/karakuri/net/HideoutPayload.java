package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S アジトの出入り（true=入る、false=普通の世界へ戻る）。 */
public record HideoutPayload(boolean enter) implements CustomPacketPayload {
	public static final Type<HideoutPayload> TYPE = new Type<>(Karakuri.id("hideout"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HideoutPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, HideoutPayload::enter,
		HideoutPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
