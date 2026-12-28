package amaguri.karakuri.loot;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 拾った知らせ。kind は LootKind の番号。 */
public record LootPickupPayload(int kind, int amount) implements CustomPacketPayload {
	public static final Type<LootPickupPayload> TYPE = new Type<>(Karakuri.id("loot_pickup"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LootPickupPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, LootPickupPayload::kind,
		ByteBufCodecs.VAR_INT, LootPickupPayload::amount,
		LootPickupPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
