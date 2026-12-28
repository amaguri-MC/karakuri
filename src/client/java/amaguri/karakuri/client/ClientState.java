package amaguri.karakuri.client;

import amaguri.karakuri.net.*;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** サーバーから届いた状態の置き場。クライアントスレッド専用。 */
public final class ClientState {
	private static final MissionSyncPayload IDLE = new MissionSyncPayload(false, 0, 0, 0, 0, -1, "", false, 0f, 0f, 0f, 0);
	public static MissionSyncPayload mission = IDLE;
	public static float energy = 100f;
	/** 歯車込みのからくり力の上限。 */
	public static float energyMax = 100f;
	private static final LessonPayload NO_LESSON = new LessonPayload(-1, 0, "", "", "", 0, 0);
	public static LessonPayload lesson = NO_LESSON;
	public static AmmoPayload ammo = new AmmoPayload(-1, 0, 0, 0);
	public static final Deque<TelopPayload> TELOPS = new ArrayDeque<>();
	/** ui が表示したら null に戻す。 */
	public static ResultPayload result;
	public static ChoicePayload choice;
	public static OpenBoardPayload open;

	private static Object telopLevel;

	private ClientState() {}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(MissionSyncPayload.TYPE, (p, c) -> mission = p);
		ClientPlayNetworking.registerGlobalReceiver(EnergyPayload.TYPE, (p, c) -> {
			energy = p.energy();
			energyMax = Math.max(1, p.max());
		});
		ClientPlayNetworking.registerGlobalReceiver(AmmoPayload.TYPE, (p, c) -> ammo = p);
		ClientPlayNetworking.registerGlobalReceiver(LessonPayload.TYPE, (p, c) -> lesson = p);
		ClientPlayNetworking.registerGlobalReceiver(TelopPayload.TYPE, (p, c) -> {
			// 前の場所の知らせは、新しい場所の最初の知らせが来た時に捨てる
			if (telopLevel != c.client().level) TELOPS.clear();
			telopLevel = c.client().level;
			TELOPS.addLast(p);
		});
		ClientPlayNetworking.registerGlobalReceiver(ResultPayload.TYPE, (p, c) -> result = p);
		ClientPlayNetworking.registerGlobalReceiver(ChoicePayload.TYPE, (p, c) -> choice = p);
		ClientPlayNetworking.registerGlobalReceiver(OpenBoardPayload.TYPE, (p, c) -> open = p);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
			mission = IDLE;
			energy = energyMax = 100f;
			lesson = NO_LESSON;
			ammo = new AmmoPayload(-1, 0, 0, 0);
			TELOPS.clear();
			result = null;
			choice = null;
			open = null;
		}));
	}
}
