package amaguri.karakuri.boss;

import amaguri.karakuri.Karakuri;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C 親方の攻撃の場所と時刻。clear なら、置いてある物を先に全部消す。 */
public record ZonesPayload(int boss, boolean clear, List<Zone> zones) implements CustomPacketPayload {
	public static final Type<ZonesPayload> TYPE = new Type<>(Karakuri.id("boss_zones"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ZonesPayload> CODEC = StreamCodec.of(ZonesPayload::write, ZonesPayload::read);

	private static void write(RegistryFriendlyByteBuf b, ZonesPayload p) {
		b.writeVarInt(p.boss);
		b.writeBoolean(p.clear);
		b.writeVarInt(p.zones.size());
		for (Zone z : p.zones) {
			b.writeByte(z.shape().ordinal());
			b.writeByte(z.look().ordinal());
			b.writeDouble(z.x());
			b.writeDouble(z.y());
			b.writeDouble(z.z());
			for (float f : new float[] {z.yaw(), z.a(), z.b(), z.c(), z.lo(), z.hi(), z.speed()}) b.writeFloat(f);
			b.writeVarInt(z.start());
			b.writeVarInt(z.end());
			b.writeByte(z.flags());
		}
	}

	private static ZonesPayload read(RegistryFriendlyByteBuf b) {
		int boss = b.readVarInt();
		boolean clear = b.readBoolean();
		int n = Math.min(256, b.readVarInt());
		List<Zone> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			Zone.Shape shape = Zone.Shape.values()[Math.floorMod(b.readByte(), Zone.Shape.values().length)];
			Zone.Look look = Zone.Look.values()[Math.floorMod(b.readByte(), Zone.Look.values().length)];
			double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
			float yaw = b.readFloat(), a = b.readFloat(), w = b.readFloat(), c = b.readFloat(), lo = b.readFloat(), hi = b.readFloat(), speed = b.readFloat();
			int start = b.readVarInt(), end = b.readVarInt();
			out.add(new Zone(shape, look, x, y, z, yaw, a, w, c, lo, hi, start, end, speed, 0, b.readByte()));
		}
		return new ZonesPayload(boss, clear, out);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
