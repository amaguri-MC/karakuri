package amaguri.karakuri.weapon;

import amaguri.karakuri.Karakuri;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * S2C 周囲の全員へ。弾の軌跡・斬撃・爆発の演出（fx 担当が受ける）。
 * arg は弾なら当たった先（0=空 1=壁 2=人形）、斬撃なら連撃の段（打出から後の4種は StrikeRules.pack）、不意打ちなら0=触れた 1=止め。to は弾なら終点、斬撃なら向き。
 */
public record ShotPayload(int entity, int weapon, int kind, int arg, Vec3 from, Vec3 to) implements CustomPacketPayload {
	public static final int TRACER = 0, COMBO = 1, HEAVY = 2, AIR = 3, SLIDE = 4, BLAST = 5, TAKEDOWN = 6;
	/** 近接の間合いを伸ばした倍率を arg の上の方へ詰める。 */
	static int longer(int arg, double reach) {
		return arg & 0xFFFF | (int) Math.round(reach * 100) << 16;
	}

	/** 近接の arg から、間合いの倍率を除いた分。 */
	public int stage() {
		return arg & 0xFFFF;
	}

	/** 近接の間合いの倍率。 */
	public double reach() {
		return arg >> 16 == 0 ? 1 : (arg >> 16) / 100.0;
	}

	public static final Type<ShotPayload> TYPE = new Type<>(Karakuri.id("shot"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShotPayload> CODEC = StreamCodec.of(ShotPayload::write, ShotPayload::read);

	private static void write(RegistryFriendlyByteBuf b, ShotPayload s) {
		b.writeVarInt(s.entity);
		b.writeVarInt(s.weapon);
		b.writeVarInt(s.kind);
		b.writeVarInt(s.arg);
		b.writeDouble(s.from.x);
		b.writeDouble(s.from.y);
		b.writeDouble(s.from.z);
		b.writeDouble(s.to.x);
		b.writeDouble(s.to.y);
		b.writeDouble(s.to.z);
	}

	private static ShotPayload read(RegistryFriendlyByteBuf b) {
		return new ShotPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
			new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
