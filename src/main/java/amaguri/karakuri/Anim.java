package amaguri.karakuri;

import amaguri.karakuri.net.AnimPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** 怪盗の動作。サーバーが play で始め、本人と周囲の画面で再生する。 */
public enum Anim {
	NONE, SLIDE, BIG_JUMP, DOUBLE_JUMP, WALL_KICK, GLIDE, FIRE, RELOAD, THROW, SWING_A, SWING_B, SWING_C, SPIN, HEAVY, SKILL, HACK, DOWN, ROLL, HANG,
	/** 背後からの不意打ち。param は weapon の Takedown.pack。 */
	TAKEDOWN;

	public static void play(ServerPlayer p, Anim a, int ticks, int param) {
		AnimPayload payload = new AnimPayload(p.getId(), a.ordinal(), ticks, param);
		ServerPlayNetworking.send(p, payload);
		for (ServerPlayer o : PlayerLookup.tracking(p)) if (o != p) ServerPlayNetworking.send(o, payload);
	}
}
