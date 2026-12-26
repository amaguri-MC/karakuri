package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S 武器を選ぶ（Weapon の番号）。 */
public record WeaponSelectPayload(int weapon) implements CustomPacketPayload {
	public static final Type<WeaponSelectPayload> TYPE = new Type<>(Karakuri.id("weapon_select"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponSelectPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, WeaponSelectPayload::weapon,
		WeaponSelectPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
