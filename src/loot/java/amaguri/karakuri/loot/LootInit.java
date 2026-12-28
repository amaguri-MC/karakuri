package amaguri.karakuri.loot;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.GearType;
import amaguri.karakuri.Realms;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;

/** 担当: loot の入口。壊せる箱と体力・からくり力の玉。 */
public final class LootInit {
	public static final Block CRATE = register("crate", p -> new CrateBlock(p, Block.box(1, 0, 2, 15, 13, 14)));
	public static final Block BARREL = register("barrel", p -> new CrateBlock(p, Block.box(2, 0, 2, 14, 15, 14)));
	public static final Block LOCKER = register("locker", LockerBlock::new);

	private static final ResourceKey<EntityType<?>> ORB_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Karakuri.id("loot_orb"));
	public static final EntityType<LootOrb> ORB = Registry.register(BuiltInRegistries.ENTITY_TYPE, ORB_KEY,
		EntityType.Builder.<LootOrb>of(LootOrb::new, MobCategory.MISC)
			.sized(0.3f, 0.3f)
			.noSave()
			.noSummon()
			.noLootTable()
			.fireImmune()
			.clientTrackingRange(4)
			.updateInterval(2)
			.build(ORB_KEY));

	/** クライアントが差し替える（箱を揺らす）。 */
	public static BiConsumer<Level, BlockPos> clientAnimate = (level, pos) -> {};

	/** 拾った油と歯車。仕事の成功まで預かる {油, 歯車}。 */
	private static final Map<UUID, int[]> HELD = new HashMap<>();
	private static int ticks;

	private LootInit() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(LootPickupPayload.TYPE, LootPickupPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CrateBreakPayload.TYPE, CrateBreakPayload.CODEC);

		// 成功した時は全員に3択が出るので、その時に預かった分も渡す（gear の後に init すること）
		KEvents.GearDrops base = KEvents.drops;
		KEvents.drops = new KEvents.GearDrops() {
			@Override public GearType giveRandom(ServerPlayer player) { return base.giveRandom(player); }
			@Override public GearType giveWild(ServerPlayer player) { return base.giveWild(player); }
			@Override public void addOil(ServerPlayer player, int amount) { base.addOil(player, amount); }
			@Override public void addPower(ServerPlayer player, int amount) { base.addPower(player, amount); }
			@Override public void offerChoice(ServerPlayer player) {
				payout(player);
				base.offerChoice(player);
			}
		};

		ServerTickEvents.END_SERVER_TICK.register(LootInit::onTick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LootOrb.clearAll();
			Crates.clear();
			HELD.clear();
		});
	}

	/** 倒れた人形から玉を落とす。 */
	public static void dropFromGuard(ServerLevel level, Vec3 pos, GuardKind kind) {
		Crates.guardDrop(level, pos, kind);
	}

	static void hold(ServerPlayer player, LootKind kind, int amount) {
		int[] h = HELD.computeIfAbsent(player.getUUID(), k -> new int[2]);
		h[kind == LootKind.GEAR ? 1 : 0] += amount;
	}

	/** 預かった油と歯車を渡す。2回呼んでも1回分。 */
	public static void payout(ServerPlayer player) {
		int[] h = HELD.remove(player.getUUID());
		if (h == null) return;
		if (h[0] > 0) KEvents.drops.addOil(player, h[0]);
		for (int i = 0; i < h[1]; i++) KEvents.drops.giveRandom(player);
		player.sendSystemMessage(Component.literal("箱で見つけた 油" + h[0] + "・歯車" + h[1] + "個を持ち帰った"));
	}

	private static void onTick(MinecraftServer server) {
		if (++ticks % 10 != 0) return;
		LootOrb.cleanup();
		// 失敗・中止で舞台を離れた人の分は消える
		HELD.keySet().removeIf(id -> {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			return p == null || !Realms.mission(p.level());
		});
	}

	private static Block register(String path, Function<BlockBehaviour.Properties, Block> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Karakuri.id(path));
		BlockBehaviour.Properties props = BlockBehaviour.Properties.of().strength(-1f, 3_600_000f).sound(SoundType.WOOD)
			.noOcclusion().noLootTable().lightLevel(s -> 5).setId(key);
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props));
	}
}
