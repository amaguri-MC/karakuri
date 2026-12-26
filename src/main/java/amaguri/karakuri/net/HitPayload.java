package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 攻撃した本人へ。kind: 0=通常 1=背後 2=止め 3=効かない。 */
public record HitPayload(int target, float damage, int kind, double x, double y, double z) implements CustomPacketPayload {
	public static final Type<HitPayload> TYPE = new Type<>(Karakuri.id("hit"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HitPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, HitPayload::target,
		ByteBufCodecs.FLOAT, HitPayload::damage,
		ByteBufCodecs.VAR_INT, HitPayload::kind,
		ByteBufCodecs.DOUBLE, HitPayload::x,
		ByteBufCodecs.DOUBLE, HitPayload::y,
		ByteBufCodecs.DOUBLE, HitPayload::z,
		HitPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
