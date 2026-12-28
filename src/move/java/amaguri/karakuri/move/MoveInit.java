package amaguri.karakuri.move;

import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 担当: move の入口。他の担当はここの public static を使う（サーバースレッド専用）。 */
public final class MoveInit {
	/** 道具が実際に使えた時に呼ぶ（training が差し替える）。 */
	public static java.util.function.Consumer<ServerPlayer> onAbility = p -> {};

	private MoveInit() {}

	public static void init() {
		MoveServer.register();
		Tools.register();
	}

	/** 着替えの時に見習いの道具を片付ける（からくり力はそのまま）。 */
	public static void clearTools(java.util.UUID owner) {
		Tools.clear(owner);
	}

	/** からくり力を足す。 */
	public static void addEnergy(ServerPlayer player, float amount) {
		Tools.addEnergy(player, amount);
	}

	/** 今のからくり力（loot が満タンかどうかを見る）。 */
	public static float energy(ServerPlayer player) {
		return MoveServer.state(player).energy;
	}

	/** スライディング中か（weapon が滑り斬りに使う）。 */
	public static boolean isSliding(ServerPlayer player) {
		return MoveServer.isSliding(player);
	}

	/** 足音の届く距離。 */
	public static double noiseRadius(ServerPlayer player) {
		if (player.isSpectator() || amaguri.karakuri.outfit.OutfitInit.submerged(player) || amaguri.karakuri.outfit.OutfitInit.hushed(player)) return 0;
		boolean moving = player.getKnownMovement().horizontalDistanceSqr() > 0.0004;
		double base = MoveMath.noiseBase(MoveServer.isSliding(player), moving, player.isShiftKeyDown(), player.isSprinting());
		return base * Loadout.stat(player, Stat.NOISE);
	}

	public static boolean inSmoke(ServerLevel level, Vec3 pos) {
		return Tools.inSmoke(level, pos);
	}

	/** r 以内でいちばん近いおとりの位置。無ければ null。 */
	public static Vec3 decoyNear(ServerLevel level, Vec3 pos, double r) {
		return Tools.decoyNear(level, pos, r);
	}

	/** 煙の中の怪盗が受ける傷の割合。 */
	public static double smokeWard(ServerPlayer player) {
		return Tools.smokeWard(player);
	}

	/** 時の淀みの中の人形が受ける傷の倍率。 */
	public static double slowFrailty(net.minecraft.world.entity.Entity guard, boolean boss) {
		return Tools.slowFrailty(guard, boss);
	}

	public static boolean inSlow(ServerLevel level, Vec3 pos) {
		return Tools.inSlow(level, pos);
	}
}
