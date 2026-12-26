package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C からくり錠の画面を開く。seed と level(1〜3) から両側で同じ盤を作る。limit=制限tick。 */
public record HackOpenPayload(int session, long seed, int level, int limit, String title) implements CustomPacketPayload {
	public static final Type<HackOpenPayload> TYPE = new Type<>(Karakuri.id("hack_open"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HackOpenPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, HackOpenPayload::session,
		ByteBufCodecs.VAR_LONG, HackOpenPayload::seed,
		ByteBufCodecs.VAR_INT, HackOpenPayload::level,
		ByteBufCodecs.VAR_INT, HackOpenPayload::limit,
		ByteBufCodecs.STRING_UTF8, HackOpenPayload::title,
		HackOpenPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
