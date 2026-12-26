package amaguri.karakuri.mission;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** 保存する情報：戻り先（本人）と、屋敷を建てた場所の番号。 */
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
		Codec.INT.optionalFieldOf("forced", -1).forGetter(s -> s.forced)
	).apply(i, MissionState::new));

	public static final SavedDataType<MissionState> TYPE = new SavedDataType<>(
		Karakuri.id("mission"), MissionState::new, CODEC, DataFixTypes.LEVEL);

	private int slot = 0;
	private int forced = -1;

	public MissionState() {}

	private MissionState(int slot, int forced) {
		this.slot = slot;
		this.forced = forced;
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

	/** 既に戻り先があれば上書きしない。 */
	static void remember(ServerPlayer p, ReturnPoint to) {
		if (p.getAttached(RETURN) == null) p.setAttached(RETURN, to);
	}

	static void forget(ServerPlayer p) {
		p.removeAttached(RETURN);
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
