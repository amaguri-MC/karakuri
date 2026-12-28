package amaguri.karakuri.outfit;

import amaguri.karakuri.Karakuri;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * S2C 同じ次元の全員へ。飴細工師・凧師・獅子舞の道具の見た目を1つ始める（kind が STOP なら番号 id の物を片付ける）。
 * 形は画面側だけで描くので、世界には何も残らない。owner は使った人、target は相手（無ければ -1）、points の意味は種類ごと。
 */
public record CraftPayload(int id, int kind, int owner, int target, int ticks, float size, List<Vec3> points) implements CustomPacketPayload {
	/** 番号の並びは画面側の CraftArt と同じ。 */
	public static final int STOP = 0, POOL = 1, BIRD = 2, COAT = 3, BRIDGE = 4, POT = 5, RIDE = 6, EYE = 7, FIGHT = 8, STORM = 9, DIVE = 10,
		BITE = 11, SHAKE = 12, COUNTER = 13, ROAR = 14, COWER = 15, TWIN = 16, TWIN_BITE = 17, WHIRL = 18, STAGGER = 19, SHATTER = 20;
	/** 花火師と棟梁（絵は FireArt・WoodArt）。MOVE は動いている物の新しい位置、KNOCK は屏風が受けた印。 */
	public static final int CRACKER = 21, BURST = 22, MOUSE = 23, FUSE = 24, MORTAR = 25, BLOOM = 26, SCREEN = 27, SPIKES = 28, DRUM = 29, PILLAR = 30,
		EMBER = 31, RUIN = 32, MOVE = 40, KNOCK = 41;
	public static final Type<CraftPayload> TYPE = new Type<>(Karakuri.id("craft"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CraftPayload> CODEC = StreamCodec.of(CraftPayload::write, CraftPayload::read);

	private static void write(RegistryFriendlyByteBuf b, CraftPayload s) {
		b.writeVarInt(s.id);
		b.writeVarInt(s.kind);
		b.writeVarInt(s.owner);
		b.writeVarInt(s.target);
		b.writeVarInt(s.ticks);
		b.writeFloat(s.size);
		b.writeVarInt(s.points.size());
		for (Vec3 v : s.points) {
			b.writeDouble(v.x);
			b.writeDouble(v.y);
			b.writeDouble(v.z);
		}
	}

	private static CraftPayload read(RegistryFriendlyByteBuf b) {
		int id = b.readVarInt(), kind = b.readVarInt(), owner = b.readVarInt(), target = b.readVarInt(), ticks = b.readVarInt();
		float size = b.readFloat();
		int n = Math.max(0, Math.min(256, b.readVarInt()));
		List<Vec3> points = new ArrayList<>(n);
		for (int i = 0; i < n; i++) points.add(new Vec3(b.readDouble(), b.readDouble(), b.readDouble()));
		return new CraftPayload(id, kind, owner, target, ticks, size, points);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
