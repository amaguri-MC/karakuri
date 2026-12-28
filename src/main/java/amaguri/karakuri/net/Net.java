package amaguri.karakuri.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** 通信の型登録。 */
public final class Net {
	private Net() {}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(MissionSyncPayload.TYPE, MissionSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TelopPayload.TYPE, TelopPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ResultPayload.TYPE, ResultPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EnergyPayload.TYPE, EnergyPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChoicePayload.TYPE, ChoicePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenBoardPayload.TYPE, OpenBoardPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MovePayload.TYPE, MovePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AbilityPayload.TYPE, AbilityPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GearActionPayload.TYPE, GearActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StartMissionPayload.TYPE, StartMissionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OutfitPayload.TYPE, OutfitPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(WeaponSelectPayload.TYPE, WeaponSelectPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TriggerPayload.TYPE, TriggerPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HideoutPayload.TYPE, HideoutPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AmmoPayload.TYPE, AmmoPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AimPayload.TYPE, AimPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HackMovePayload.TYPE, HackMovePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AnimPayload.TYPE, AnimPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HitPayload.TYPE, HitPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HackOpenPayload.TYPE, HackOpenPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HackStatePayload.TYPE, HackStatePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TrainingPayload.TYPE, TrainingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LessonPayload.TYPE, LessonPayload.CODEC);
	}
}
