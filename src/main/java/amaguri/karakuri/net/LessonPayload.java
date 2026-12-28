package amaguri.karakuri.net;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 練習の課題。index=-1 なら非表示。keys は表示するキーの翻訳キーをカンマ区切り、done/need は達成数。 */
public record LessonPayload(int index, int total, String title, String text, String keys, int done, int need) implements CustomPacketPayload {
	public static final Type<LessonPayload> TYPE = new Type<>(Karakuri.id("lesson"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LessonPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, LessonPayload::index,
		ByteBufCodecs.VAR_INT, LessonPayload::total,
		ByteBufCodecs.STRING_UTF8, LessonPayload::title,
		ByteBufCodecs.STRING_UTF8, LessonPayload::text,
		ByteBufCodecs.STRING_UTF8, LessonPayload::keys,
		ByteBufCodecs.VAR_INT, LessonPayload::done,
		ByteBufCodecs.VAR_INT, LessonPayload::need,
		LessonPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
