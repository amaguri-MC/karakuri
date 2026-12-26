package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 結果。state: 1=成功 2=失敗 3=中断。 */
public record HackStatePayload(int session, int state) implements CustomPacketPayload {
	public static final Type<HackStatePayload> TYPE = new Type<>(Karakuri.id("hack_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HackStatePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, HackStatePayload::session,
		ByteBufCodecs.VAR_INT, HackStatePayload::state,
		HackStatePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
