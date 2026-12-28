package amaguri.karakuri.mission;

import amaguri.karakuri.Alert;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.MissionType;
import amaguri.karakuri.Progress;
import amaguri.karakuri.Stage;
import amaguri.karakuri.hideout.HideoutInit;
import amaguri.karakuri.loot.LootInit;
import amaguri.karakuri.training.TrainingInit;
import amaguri.karakuri.net.MissionSyncPayload;
import amaguri.karakuri.net.OpenBoardPayload;
import amaguri.karakuri.net.StartMissionPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** 担当: mission。3つの舞台の生成と4つの仕事。 */
public final class MissionInit {
	public static final ResourceKey<Level> MANSION = ResourceKey.create(Registries.DIMENSION, Karakuri.id("mansion"));

	private static Job job;
	private static MansionBuilder.Demolition demolition;
	private static int ticks;
	/** 直前の舞台（おまかせで続けて同じ所にしない）。 */
	private static int lastStage = -1;

	private MissionInit() {}

	/** 仕事の舞台の扉口のすぐ近くか。 */
	public static boolean doorway(ServerLevel level, Vec3 at) {
		return job != null && level == job.level() && job.doorway(at);
	}

	public static void init() {
		MissionState.init();
		MansionBlocks.init();
		KEvents.guards = new KEvents.GuardListener() {
			@Override public void onGuardDown(ServerLevel level, Vec3 pos, boolean boss, ServerPlayer killer) {
				if (job != null && level == job.level()) job.guardDown(killer, pos);
			}

			@Override public void onSpotted(ServerLevel level, ServerPlayer player) {
				if (job != null && level == job.level()) job.spotted(player);
			}

			@Override public void onStillSeen(ServerLevel level, ServerPlayer player) {
				if (job != null && level == job.level()) job.stillSeen(player);
			}

			@Override public void onSuspicious(ServerLevel level, Vec3 pos) {
				if (job != null && level == job.level()) job.suspicious();
			}
		};
		KEvents.stage = () -> job == null ? null : job.stage();
		KEvents.alerts = (level, pos) -> job != null && level == job.level() ? job.alert() : Alert.CALM;

		ServerPlayNetworking.registerGlobalReceiver(StartMissionPayload.TYPE, (payload, context) -> {
			int i = payload.mission();
			if (i >= 0 && i < MissionType.values().length) chosen(context.player(), MissionType.byIndex(i), Stage.byIndex(payload.stage()));
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(Commands.literal("karakuri")
			.then(Commands.literal("start").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("mission", IntegerArgumentType.integer(0, 3)).executes(ctx -> {
				start(ctx.getSource().getPlayerOrException(), MissionType.byIndex(IntegerArgumentType.getInteger(ctx, "mission")), null);
				return 1;
			}).then(Commands.argument("stage", IntegerArgumentType.integer(0, 2)).executes(ctx -> {
				start(ctx.getSource().getPlayerOrException(), MissionType.byIndex(IntegerArgumentType.getInteger(ctx, "mission")), Stage.byIndex(IntegerArgumentType.getInteger(ctx, "stage")));
				return 1;
			}))))
			.then(Commands.literal("unlock").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
				// 撮影・確認用: 全部の舞台を開ける
				ctx.getSource().getPlayerOrException().setAttached(Progress.TYPE, Progress.ALL);
				ctx.getSource().sendSuccess(() -> Component.literal("すべての舞台を開けた"), false);
				return 1;
			}))
			.then(Commands.literal("stop").executes(ctx -> {
				if (job == null) {
					ctx.getSource().sendFailure(Component.literal("仕事中ではない"));
					return 0;
				}
				stop();
				ctx.getSource().sendSuccess(() -> Component.literal("仕事を中止した"), true);
				return 1;
			}))));

		ServerTickEvents.END_SERVER_TICK.register(MissionInit::onTick);

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			java.util.UUID id = handler.player.getUUID();
			server.execute(() -> {
				if (job != null) job.leave(id);
			});
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
			!(job != null && entity instanceof ServerPlayer p && job.down(p)));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (job != null && !alive) job.respawned(newPlayer);
		});

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			// 前回の残りは、番号を覚えているので順に片付く
			job = null;
			demolition = null;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop());

		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !level.dimension().equals(MANSION));
		UseBlockCallback.EVENT.register(MissionInit::onUseBlock);
	}

	private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (!level.dimension().equals(MANSION) || player.isSpectator()) return InteractionResult.PASS;
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		// 壊せる箱は loot が自分で受け取る
		if (state.is(LootInit.CRATE) || state.is(LootInit.BARREL) || state.is(LootInit.LOCKER)) return InteractionResult.PASS;
		boolean table = state.is(Blocks.SMITHING_TABLE);
		boolean device = state.is(MansionBlocks.CONSOLE) || state.is(Blocks.CHEST);
		// 炉・樽などの画面は開かせない
		boolean container = state.hasBlockEntity();
		if (!table && !device && !container) return InteractionResult.PASS;
		if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
			if (table) ServerPlayNetworking.send(p, new OpenBoardPayload(0));
			else if (device && job != null) job.use(p, pos);
		}
		return InteractionResult.SUCCESS;
	}

	/** 画面から選んだ時。閉じている舞台は断り、おまかせは開いている舞台から選ぶ（仲間は始めた人の舞台へ一緒に行ける）。 */
	private static void chosen(ServerPlayer starter, MissionType type, Stage want) {
		int mask = Progress.mask(starter);
		if (want != null && !Progress.open(mask, want)) {
			starter.sendSystemMessage(Component.literal(want.jaName + "はまだ開いていない。前の舞台の仕事をすべて成功させよう"));
			return;
		}
		if (want == null) {
			List<Stage> open = new ArrayList<>();
			for (Stage s : Stage.values()) if (Progress.open(mask, s)) open.add(s);
			if (open.size() > 1) open.removeIf(s -> s.ordinal() == lastStage);
			want = open.get(new java.util.Random().nextInt(open.size()));
		}
		start(starter, type, want);
	}

	/** want が null ならおまかせ。 */
	private static void start(ServerPlayer starter, MissionType type, Stage want) {
		if (job != null) {
			starter.sendSystemMessage(Component.literal("今は別の仕事が進行中"));
			return;
		}
		if (!starter.isAlive()) return;
		if (TrainingInit.busy(starter)) {
			starter.sendSystemMessage(Component.literal("稽古が終わってから出よう（手帳か課題の札でやめられる）"));
			return;
		}
		MinecraftServer server = starter.level().getServer();
		ServerLevel level = server.getLevel(MANSION);
		if (level == null) {
			starter.sendSystemMessage(Component.literal("舞台の次元が見つからない"));
			return;
		}
		// 飛行船の外から始めた人は、先に持ち物を預けて入る
		if (!(HideoutInit.isStashed(starter) && starter.level().dimension().equals(HideoutInit.HIDEOUT))
			&& !HideoutInit.enter(starter)) return;
		List<ServerPlayer> joiners = new ArrayList<>();
		joiners.add(starter);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (joiners.size() >= 4) break;
			if (p != starter && p.isAlive() && !TrainingInit.busy(p) && HideoutInit.isStashed(p) && p.level().dimension().equals(HideoutInit.HIDEOUT)) joiners.add(p);
		}
		Stage stage = want != null ? want : MissionRules.pickStage(lastStage, new java.util.Random());
		lastStage = stage.ordinal();
		job = new Job(server, level, type, stage, joiners);
	}

	/** 準備中か進行中の仕事に入っている。 */
	public static boolean joined(ServerPlayer p) {
		return job != null && job.has(p.getUUID());
	}

	private static void stop() {
		if (job == null) return;
		job.abort();
		job = null;
	}

	private static void onTick(MinecraftServer server) {
		ticks++;
		long t0 = System.nanoTime();
		boolean building = job != null && job.building();
		if (job != null && job.tick()) job = null;
		long t1 = System.nanoTime();
		if (ticks % 20 == 0) sweepStrays(server);
		long t2 = System.nanoTime();
		demolish(server);
		long t3 = System.nanoTime();
		if (t3 - t0 > 100_000_000L) Karakuri.LOGGER.info("処理に時間がかかった: 仕事{}ms(建築中={}) 見回り{}ms 片付け{}ms",
			(t1 - t0) / 1_000_000, building, (t2 - t1) / 1_000_000, (t3 - t2) / 1_000_000);
	}

	/** 終わった屋敷を少しずつ消す。建てている間は休む。 */
	private static void demolish(MinecraftServer server) {
		if (job != null && job.building()) return;
		ServerLevel level = server.getLevel(MANSION);
		if (level == null) return;
		MissionState state = MissionState.get(server);
		if (demolition == null) {
			if (ticks % 20 != 0) return;
			int slot = state.nextDirty(job == null ? -1 : job.slot());
			if (slot < 0) return;
			demolition = new MansionBuilder.Demolition(slot);
		}
		if (demolition.step(level)) {
			state.cleaned(demolition.slot);
			demolition = null;
		}
	}

	/** 戻し忘れ（切断・再起動など）を戻し、使っていない屋敷の実体を片付ける。 */
	private static void sweepStrays(MinecraftServer server) {
		ServerLevel mansion = server.getLevel(MANSION);
		if (job == null && mansion != null) Job.sweep(server, mansion);
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (!p.isAlive() || job != null && job.isMember(p.getUUID())) continue;
			if (MissionState.returnOf(p) != null) {
				restoreLegacy(p);
			} else if (p.level().dimension().equals(MANSION)) {
				if (HideoutInit.isStashed(p)) {
					HideoutInit.toShip(p);
				} else if (job == null && p.gameMode() != GameType.CREATIVE) {
					// 記録のない人の保険。モードもサーバーの既定に戻す
					p.setGameMode(server.getDefaultGameType());
					teleport(p, overworldPoint(server, p.gameMode()), server);
				}
			}
		}
	}

	public static MissionSyncPayload idle() {
		return new MissionSyncPayload(false, 0, 0, 0, 0, -1, "", false, 0f, 0f, 0f, 0);
	}

	private static MissionState.ReturnPoint overworldPoint(MinecraftServer server, GameType mode) {
		BlockPos s = server.overworld().getRespawnData().pos();
		return new MissionState.ReturnPoint(Level.OVERWORLD.identifier().toString(), s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0f, 0f, mode.name());
	}

	/** 旧版が残した戻り先があれば、一度だけ従来どおり戻して消す。 */
	public static void restoreLegacy(ServerPlayer p) {
		MissionState.ReturnPoint back = MissionState.returnOf(p);
		if (back == null) return;
		p.setGameMode(GameType.valueOf(back.mode()));
		if (teleport(p, back, p.level().getServer())) MissionState.forget(p);
	}
	private static boolean teleport(ServerPlayer p, MissionState.ReturnPoint to, MinecraftServer server) {
		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(to.dim())));
		if (level == null) level = server.overworld();
		p.stopRiding();
		boolean ok = p.teleportTo(level, to.x(), to.y(), to.z(), Set.of(), to.yaw(), to.pitch(), true);
		p.resetFallDistance();
		return ok;
	}
}
