package amaguri.karakuri;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 担当どうしの橋渡し。既定は「何もしない」。担当の init で差し替える。サーバースレッド専用。
 */
public final class KEvents {
	public interface GuardListener {
		/** 人形が止まった。killer は null のことがある。 */
		void onGuardDown(ServerLevel level, Vec3 pos, boolean boss, ServerPlayer killer);

		/** 人形が密偵を完全に見つけた。 */
		void onSpotted(ServerLevel level, ServerPlayer player);

		/** 発見済みの密偵をまだ見ている（2秒に1回まで）。 */
		default void onStillSeen(ServerLevel level, ServerPlayer player) {}

		/** 音や影で怪しんだ。 */
		void onSuspicious(ServerLevel level, Vec3 pos);
	}

	public interface AlertSource {
		Alert alertAt(ServerLevel level, Vec3 pos);
	}

	public interface GearDrops {
		/** 抽選で1個渡す（渡した歯車の種類を返す）。 */
		GearType giveRandom(ServerPlayer player);

		/** 親方を倒したほうび: 暴れ歯車を必ず1個（まだ持っていない物から）。 */
		default GearType giveWild(ServerPlayer player) { return giveRandom(player); }

		void addOil(ServerPlayer player, int amount);

		void addPower(ServerPlayer player, int amount);

		/** 成功報酬：3つから1つ選ぶ画面を出す。 */
		void offerChoice(ServerPlayer player);
	}

	/** mission が差し替える。 */
	public static GuardListener guards = new GuardListener() {
		@Override public void onGuardDown(ServerLevel level, Vec3 pos, boolean boss, ServerPlayer killer) {}
		@Override public void onSpotted(ServerLevel level, ServerPlayer player) {}
		@Override public void onSuspicious(ServerLevel level, Vec3 pos) {}
	};
	/** 今の仕事の舞台（仕事中でなければ null）。mission が差し替える。 */
	public static java.util.function.Supplier<Stage> stage = () -> null;
	/** mission が差し替える。 */
	public static AlertSource alerts = (level, pos) -> Alert.CALM;
	/** gear が差し替える。 */
	public static GearDrops drops = new GearDrops() {
		@Override public GearType giveRandom(ServerPlayer player) { return GearType.SLIDE; }
		@Override public void addOil(ServerPlayer player, int amount) {}
		@Override public void addPower(ServerPlayer player, int amount) {}
		@Override public void offerChoice(ServerPlayer player) {}
	};

	private KEvents() {}
}
