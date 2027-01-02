package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 10tickごと。active=false なら拠点/通常世界。mission=MissionType の番号、alert=Alert の番号、seconds=逃走戦や防衛の残り秒（無ければ-1）、marker=目標の座標（hasMarker のときだけ有効）、seal=密書奪取の封鎖（0=なし 1=封鎖区域の中 2=封鎖が進行中）。 */
public record MissionSyncPayload(boolean active, int mission, int alert, int progress, int total, int seconds, String objective, boolean hasMarker, float mx, float my, float mz, int seal) implements CustomPacketPayload {
	public static final Type<MissionSyncPayload> TYPE = new Type<>(Karakuri.id("mission_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MissionSyncPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, MissionSyncPayload::active,
		ByteBufCodecs.VAR_INT, MissionSyncPayload::mission,
		ByteBufCodecs.VAR_INT, MissionSyncPayload::alert,
		ByteBufCodecs.VAR_INT, MissionSyncPayload::progress,
		ByteBufCodecs.VAR_INT, MissionSyncPayload::total,
		ByteBufCodecs.VAR_INT, MissionSyncPayload::seconds,
		ByteBufCodecs.STRING_UTF8, MissionSyncPayload::objective,
		ByteBufCodecs.BOOL, MissionSyncPayload::hasMarker,
		ByteBufCodecs.FLOAT, MissionSyncPayload::mx,
		ByteBufCodecs.FLOAT, MissionSyncPayload::my,
		ByteBufCodecs.FLOAT, MissionSyncPayload::mz,
		ByteBufCodecs.VAR_INT, MissionSyncPayload::seal,
		MissionSyncPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
