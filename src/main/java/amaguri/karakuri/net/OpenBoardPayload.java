package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 画面を開く。screen: 0=歯車盤 1=仕事選び 2=着替え 3=武器棚。 */
public record OpenBoardPayload(int screen) implements CustomPacketPayload {
	public static final Type<OpenBoardPayload> TYPE = new Type<>(Karakuri.id("open_board"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenBoardPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, OpenBoardPayload::screen,
		OpenBoardPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
