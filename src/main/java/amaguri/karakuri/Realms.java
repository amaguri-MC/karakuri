package amaguri.karakuri;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** このMODの次元の判定。 */
public final class Realms {
	private Realms() {}

	private static boolean is(ResourceKey<Level> k, String path) {
		return k.identifier().getNamespace().equals(Karakuri.MOD_ID) && k.identifier().getPath().equals(path);
	}

	/** 仕事の舞台。 */
	public static boolean mission(Level l) {
		return is(l.dimension(), "mansion");
	}

	public static boolean ship(Level l) {
		return is(l.dimension(), "hideout");
	}

	public static boolean training(Level l) {
		return is(l.dimension(), "training");
	}

	/** 武器・3人称・預かりが有効な場所。 */
	public static boolean ours(Level l) {
		return mission(l) || ship(l) || training(l);
	}
}
