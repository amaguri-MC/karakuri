package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 結果発表。labels と values は同じ長さ。 */
public record ResultPayload(boolean success, int mission, List<String> labels, List<String> values, String blunder) implements CustomPacketPayload {
	public static final Type<ResultPayload> TYPE = new Type<>(Karakuri.id("result"));
	private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
	public static final StreamCodec<RegistryFriendlyByteBuf, ResultPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, ResultPayload::success,
		ByteBufCodecs.VAR_INT, ResultPayload::mission,
		STRINGS, ResultPayload::labels,
		STRINGS, ResultPayload::values,
		ByteBufCodecs.STRING_UTF8, ResultPayload::blunder,
		ResultPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
