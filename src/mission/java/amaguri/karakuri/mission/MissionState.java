package amaguri.karakuri.mission;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** 保存する情報：屋敷を建てた場所の番号。ReturnPoint は旧版の残りを戻すためだけに読む。 */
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
		Codec.INT.optionalFieldOf("slot", 0).forGetter(s -> s.slot),
		Codec.INT.optionalFieldOf("forced", -1).forGetter(s -> -1),
		Codec.INT.listOf().optionalFieldOf("dirty", List.of()).forGetter(s -> List.copyOf(s.dirty))
	).apply(i, MissionState::new));

	public static final SavedDataType<MissionState> TYPE = new SavedDataType<>(
		Karakuri.id("mission"), MissionState::new, CODEC, DataFixTypes.LEVEL);

	private int slot = 0;
	/** 建てたまま片付いていない屋敷の番号。 */
	private final List<Integer> dirty = new ArrayList<>();

	public MissionState() {}

	/** forced は旧版が固定したままの番号。 */
	private MissionState(int slot, int forced, List<Integer> dirty) {
		this.slot = slot;
		this.dirty.addAll(dirty);
		if (forced >= 0 && !dirty.contains(forced)) this.dirty.add(forced);
	}

	public static MissionState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** 戻り先は本人のデータと同時に保存する（別々に保存すると異常終了でずれるため）。 */
	private static final AttachmentType<ReturnPoint> RETURN = AttachmentRegistry.<ReturnPoint>builder()
		.persistent(ReturnPoint.CODEC)
		.copyOnDeath()
		.buildAndRegister(Karakuri.id("return_point"));

	static void init() {}

	static ReturnPoint returnOf(ServerPlayer p) {
		return p.getAttached(RETURN);
	}

	static void forget(ServerPlayer p) {
		p.removeAttached(RETURN);
	}

	/** 新しい場所。片付けるまで覚えておく。 */
	int nextSlot() {
		slot++;
		dirty.add(slot);
		setDirty();
		return slot;
	}

	/** 次に片付ける番号。無ければ -1。building は使用中の番号。 */
	int nextDirty(int building) {
		for (int d : dirty) if (d != building) return d;
		return -1;
	}

	void cleaned(int slot) {
		dirty.remove(Integer.valueOf(slot));
		setDirty();
	}
}
