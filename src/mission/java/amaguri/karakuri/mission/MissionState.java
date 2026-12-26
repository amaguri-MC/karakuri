package amaguri.karakuri.mission;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** 保存する情報：戻り先と、屋敷を建てた場所の番号。 */
public class MissionState extends SavedData {
	public record ReturnPoint(String dim, double x, double y, double z, float yaw, float pitch, String mode) {
		static final Codec<ReturnPoint> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("dim").forGetter(ReturnPoint::dim),
			Codec.DOUBLE.fieldOf("x").forGetter(ReturnPoint::x),
			Codec.DOUBLE.fieldOf("y").forGetter(ReturnPoint::y),
			Codec.DOUBLE.fieldOf("z").forGetter(ReturnPoint::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(ReturnPoint::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(ReturnPoint::pitch),
			Codec.STRING.fieldOf("mode").forGetter(ReturnPoint::mode)
		).apply(i, ReturnPoint::new));
	}

	public static final Codec<MissionState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.unboundedMap(Codec.STRING, ReturnPoint.CODEC).optionalFieldOf("returns", Map.of()).forGetter(s -> s.returns),
		Codec.INT.optionalFieldOf("slot", 0).forGetter(s -> s.slot),
		Codec.INT.optionalFieldOf("forced", -1).forGetter(s -> s.forced)
	).apply(i, MissionState::new));

	public static final SavedDataType<MissionState> TYPE = new SavedDataType<>(
		Karakuri.id("mission"), MissionState::new, CODEC, DataFixTypes.LEVEL);

	private final Map<String, ReturnPoint> returns = new HashMap<>();
	private int slot = 0;
	private int forced = -1;

	public MissionState() {}

	private MissionState(Map<String, ReturnPoint> returns, int slot, int forced) {
		this.returns.putAll(returns);
		this.slot = slot;
		this.forced = forced;
	}

	public static MissionState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public ReturnPoint returnOf(UUID id) {
		return returns.get(id.toString());
	}

	/** 既に戻り先があれば上書きしない。 */
	public void remember(UUID id, ReturnPoint p) {
		if (returns.putIfAbsent(id.toString(), p) == null) setDirty();
	}

	public void forget(UUID id) {
		if (returns.remove(id.toString()) != null) setDirty();
	}

	public int nextSlot() {
		slot++;
		setDirty();
		return slot;
	}

	public int forced() {
		return forced;
	}

	public void setForced(int slot) {
		forced = slot;
		setDirty();
	}
}
