package amaguri.karakuri.boss;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Stage;
import amaguri.karakuri.guard.GuardEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 担当: boss の入口。親方の出し方とムービー。public static はサーバースレッド専用。 */
public final class BossInit {
	private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Karakuri.id("boss"));

	/** 保存しない（再起動で残骸にならない）。 */
	public static final EntityType<BossEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
		EntityType.Builder.<BossEntity>of(BossEntity::new, MobCategory.MONSTER)
			.sized(3.4f, 6.4f)
			.eyeHeight(5)
			.clientTrackingRange(10)
			.updateInterval(2)
			.fireImmune()
			.noSave()
			.noLootTable()
			.build(KEY));

	/** ムービーの途中の人。 */
	private record Show(BossEntity boss, long until) {}

	private static final Map<UUID, Show> SHOWS = new HashMap<>();
	private static long now;

	private BossInit() {}

	public static void init() {
		FabricDefaultAttributeRegistry.register(TYPE, GuardEntity.createAttributes());
		PayloadTypeRegistry.clientboundPlay().register(ZonesPayload.TYPE, ZonesPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CinemaPayload.TYPE, CinemaPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SkipPayload.TYPE, SkipPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SkipPayload.TYPE, (p, c) -> {
			Show s = SHOWS.get(c.player().getUUID());
			if (s != null && s.boss.getId() == p.boss()) SHOWS.remove(c.player().getUUID());
		});
		// ムービーの間は傷つかない
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!(entity instanceof ServerPlayer p && busy(p)) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			now++;
			SHOWS.values().removeIf(s -> now >= s.until || s.boss.isRemoved());
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) SHOWS.remove(p.getUUID());
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> SHOWS.remove(player.getUUID()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> SHOWS.remove(id));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SHOWS.clear());
	}

	/** 親方を眠った姿で出す。at は間の中央の床、arena は間の広さ。intro を呼ぶまで動かない。 */
	public static Mob spawn(ServerLevel level, Stage stage, Vec3 at, AABB arena, int players) {
		BossEntity b = TYPE.create(level, EntitySpawnReason.EVENT);
		if (b == null) throw new IllegalStateException("親方を作れません");
		b.setup(BossKind.of(stage), at, arena, players);
		level.addFreshEntity(b);
		return b;
	}

	/** 眠っている間の向き（入口の方）。 */
	public static void faceTo(Mob boss, Vec3 at) {
		if (boss instanceof BossEntity b) b.turnTo(BossRules.yawTo(at.x - b.getX(), at.z - b.getZ()));
	}

	/** 登場のムービーを始める。終わると戦いが始まる。 */
	public static void intro(Mob boss, List<ServerPlayer> players) {
		if (!(boss instanceof BossEntity b) || !b.wake()) return;
		show(b, players, CinemaPayload.ENTER, BossRules.WAKE - 4);
	}

	/** もう起きているか（眠っている間は false）。 */
	public static boolean awake(Mob boss) {
		return boss instanceof BossEntity b && b.state() != BossEntity.SLEEP;
	}

	/** 消えてしまった親方を、同じ体力で出し直す（読み込みの外れなど）。 */
	public static Mob again(Mob old) {
		return old instanceof BossEntity b ? b.rebuild() : old;
	}

	static void finale(BossEntity b, List<ServerPlayer> players) {
		show(b, players, CinemaPayload.FALL, BossRules.DYING);
	}

	private static void show(BossEntity b, List<ServerPlayer> players, int scene, int ticks) {
		for (ServerPlayer p : players) {
			if (p.connection == null || !ServerPlayNetworking.canSend(p, CinemaPayload.TYPE)) continue;
			SHOWS.put(p.getUUID(), new Show(b, now + ticks));
			p.setDeltaMovement(Vec3.ZERO);
			ServerPlayNetworking.send(p, new CinemaPayload(b.getId(), b.bossKind().ordinal(), scene, ticks, b.getX(), b.floorY(), b.getZ(), b.face()));
		}
	}

	/** その親方のムービーを見ている人がいるか。 */
	static boolean watched(BossEntity b) {
		for (Show s : SHOWS.values()) if (s.boss == b) return true;
		return false;
	}

	/** ムービー中（動けず、傷つかず、狙われない）。 */
	public static boolean busy(ServerPlayer p) {
		return SHOWS.containsKey(p.getUUID());
	}
}
