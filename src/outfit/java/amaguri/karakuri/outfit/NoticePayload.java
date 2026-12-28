package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 本人だけ。照準のそばの短い文。good=効いた、そうでなければ外した・不発の理由。 */
public record NoticePayload(boolean good, String text) implements CustomPacketPayload {
	public static final Type<NoticePayload> TYPE = new Type<>(Karakuri.id("notice"));
	public static final StreamCodec<RegistryFriendlyByteBuf, NoticePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, NoticePayload::good,
		ByteBufCodecs.STRING_UTF8, NoticePayload::text,
		NoticePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
