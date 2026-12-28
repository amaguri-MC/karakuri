package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 移動技の通知。move: 0=スライディング開始 1=大ジャンプ 2=二段ジャンプ 3=壁蹴り 4=滑空開始 5=滑空終了 6=受け身 7=糸吊り開始 8=糸吊り終了。 */
public record MovePayload(int move) implements CustomPacketPayload {
	public static final Type<MovePayload> TYPE = new Type<>(Karakuri.id("move"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MovePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, MovePayload::move,
		MovePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
