package amaguri.karakuri;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 成功させた仕事の記録（人ごと）。前の舞台の仕事を全部成功させると、次の舞台が開く。 */
public final class Progress {
	private static final int N = MissionType.values().length;
	public static final int ALL = (1 << N * Stage.values().length) - 1;

	/** 舞台の番号×仕事の数＋仕事の番号 のビット。 */
	public static final AttachmentType<Integer> TYPE = AttachmentRegistry.<Integer>builder()
		.persistent(Codec.INT)
		.copyOnDeath()
		.initializer(() -> 0)
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly())
		.buildAndRegister(Karakuri.id("progress"));

	private Progress() {}

	public static void init() {}

	public static int mask(Player p) {
		Integer i = p.getAttached(TYPE);
		return i == null ? 0 : i;
	}

	public static int bit(Stage s, MissionType m) {
		return 1 << s.ordinal() * N + m.ordinal();
	}

	public static boolean cleared(int mask, Stage s, MissionType m) {
		return (mask & bit(s, m)) != 0;
	}

	/** その舞台で成功させた仕事の数。 */
	public static int count(int mask, Stage s) {
		int n = 0;
		for (MissionType m : MissionType.values()) if (cleared(mask, s, m)) n++;
		return n;
	}

	public static boolean open(int mask, Stage s) {
		for (Stage before : Stage.values()) {
			if (before == s) return true;
			if (count(mask, before) < N) return false;
		}
		return false;
	}

	/** 成功を記録する。それで新しく開いた舞台があれば返す（無ければ null）。 */
	public static Stage clear(Player p, Stage s, MissionType m) {
		int old = mask(p), now = old | bit(s, m);
		if (now == old) return null;
		p.setAttached(TYPE, now);
		for (Stage t : Stage.values()) if (!open(old, t) && open(now, t)) return t;
		return null;
	}
}
