package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 盤の操作。サーバーでも同じ盤を動かして解けたか判定する。move=-1 は中断。 */
public record HackMovePayload(int session, int move) implements CustomPacketPayload {
	public static final Type<HackMovePayload> TYPE = new Type<>(Karakuri.id("hack_move"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HackMovePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, HackMovePayload::session,
		ByteBufCodecs.VAR_INT, HackMovePayload::move,
		HackMovePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
