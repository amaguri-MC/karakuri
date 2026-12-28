package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 練習コース。action: 0=始める 1=やめて船へ戻る 2=今の課題を飛ばす。 */
public record TrainingPayload(int action) implements CustomPacketPayload {
	public static final Type<TrainingPayload> TYPE = new Type<>(Karakuri.id("training"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TrainingPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, TrainingPayload::action,
		TrainingPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
