package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 画面中央の大きな文字。style: 0=お知らせ 1=成功 2=危険。 */
public record TelopPayload(String text, int style) implements CustomPacketPayload {
	public static final Type<TelopPayload> TYPE = new Type<>(Karakuri.id("telop"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TelopPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, TelopPayload::text,
		ByteBufCodecs.VAR_INT, TelopPayload::style,
		TelopPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
