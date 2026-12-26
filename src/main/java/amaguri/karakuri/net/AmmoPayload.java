package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 手に持つ武器の残弾。weapon=-1 なら非表示、reloadLeft=装填の残りtick、charge=ため0〜100。 */
public record AmmoPayload(int weapon, int ammo, int reloadLeft, int charge) implements CustomPacketPayload {
	public static final Type<AmmoPayload> TYPE = new Type<>(Karakuri.id("ammo"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AmmoPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, AmmoPayload::weapon,
		ByteBufCodecs.VAR_INT, AmmoPayload::ammo,
		ByteBufCodecs.VAR_INT, AmmoPayload::reloadLeft,
		ByteBufCodecs.VAR_INT, AmmoPayload::charge,
		AmmoPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
