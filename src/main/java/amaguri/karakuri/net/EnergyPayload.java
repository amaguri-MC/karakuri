package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C からくり力と、歯車込みの上限。変化時と10tickごと。 */
public record EnergyPayload(float energy, float max) implements CustomPacketPayload {
	public static final Type<EnergyPayload> TYPE = new Type<>(Karakuri.id("energy"));
	public static final StreamCodec<RegistryFriendlyByteBuf, EnergyPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.FLOAT, EnergyPayload::energy,
		ByteBufCodecs.FLOAT, EnergyPayload::max,
		EnergyPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
