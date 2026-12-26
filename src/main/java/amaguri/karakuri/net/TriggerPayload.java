package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 引き金。action: 0=引いた 1=離した 2=装填 3=撃たずに中止。 */
public record TriggerPayload(int action) implements CustomPacketPayload {
	public static final Type<TriggerPayload> TYPE = new Type<>(Karakuri.id("trigger"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TriggerPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, TriggerPayload::action,
		TriggerPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
