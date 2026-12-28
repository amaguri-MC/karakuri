package amaguri.karakuri.loot;

import amaguri.karakuri.Karakuri;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 箱が壊れた（破片の演出）。tall は薬棚。 */
public record CrateBreakPayload(BlockPos pos, boolean tall) implements CustomPacketPayload {
	public static final Type<CrateBreakPayload> TYPE = new Type<>(Karakuri.id("crate_break"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CrateBreakPayload> CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC, CrateBreakPayload::pos,
		ByteBufCodecs.BOOL, CrateBreakPayload::tall,
		CrateBreakPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
