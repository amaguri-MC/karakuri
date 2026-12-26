package amaguri.karakuri.hideout;

import amaguri.karakuri.Karakuri;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** 建て終わった飛行船の版番号。 */
public class HideoutState extends SavedData {
	public static final Codec<HideoutState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.optionalFieldOf("version", 0).forGetter(s -> s.version)
	).apply(i, HideoutState::new));

	public static final SavedDataType<HideoutState> TYPE = new SavedDataType<>(
		Karakuri.id("hideout"), HideoutState::new, CODEC, DataFixTypes.LEVEL);

	private int version;

	public HideoutState() {}

	private HideoutState(int version) {
		this.version = version;
	}

	public static HideoutState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public int version() {
		return version;
	}

	public void setVersion(int v) {
		version = v;
		setDirty();
	}
}
