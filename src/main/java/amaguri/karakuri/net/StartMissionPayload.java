package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 仕事を始める（MissionType の番号、Stage の番号。-1=おまかせ）。 */
public record StartMissionPayload(int mission, int stage) implements CustomPacketPayload {
	public static final Type<StartMissionPayload> TYPE = new Type<>(Karakuri.id("start_mission"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StartMissionPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, StartMissionPayload::mission,
		ByteBufCodecs.VAR_INT, StartMissionPayload::stage,
		StartMissionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
