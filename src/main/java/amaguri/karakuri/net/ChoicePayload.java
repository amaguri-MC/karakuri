package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 報酬の3択（GearType の番号）。 */
public record ChoicePayload(int a, int b, int c) implements CustomPacketPayload {
	public static final Type<ChoicePayload> TYPE = new Type<>(Karakuri.id("choice"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChoicePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ChoicePayload::a,
		ByteBufCodecs.VAR_INT, ChoicePayload::b,
		ByteBufCodecs.VAR_INT, ChoicePayload::c,
		ChoicePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
