package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S action: 0=はめる(uid,x,y,rot) 1=外す(uid) 2=強化(uid) 3=3択から選ぶ(x=0〜2)。 */
public record GearActionPayload(int action, int uid, int x, int y, boolean rot) implements CustomPacketPayload {
	public static final Type<GearActionPayload> TYPE = new Type<>(Karakuri.id("gear_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GearActionPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, GearActionPayload::action,
		ByteBufCodecs.VAR_INT, GearActionPayload::uid,
		ByteBufCodecs.VAR_INT, GearActionPayload::x,
		ByteBufCodecs.VAR_INT, GearActionPayload::y,
		ByteBufCodecs.BOOL, GearActionPayload::rot,
		GearActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
