package amaguri.karakuri.gear;

import amaguri.karakuri.GearType;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.net.ChoicePayload;
import amaguri.karakuri.net.GearActionPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/** 担当: gear。歯車の入手・付け替え・強化・3択。入口（シグネチャは変えない）。 */
public final class GearInit {
	private static final int BENCH_RADIUS = 6;
	/** 受け取り待ちの3択。サーバーのメモリだけに持ち、切断で消す。 */
	private static final Map<UUID, List<GearType>> CHOICES = new HashMap<>();

	private GearInit() {}

	public static void init() {
		KEvents.drops = new KEvents.GearDrops() {
			@Override
			public GearType giveRandom(ServerPlayer player) {
				GearType kind = GearLogic.roll(player.getRandom().nextDouble(), java.util.Set.of(), odds(player));
				Loadout.set(player, GearLogic.add(Loadout.get(player), kind, 1));
				return kind;
			}

			@Override
			public GearType giveWild(ServerPlayer player) {
				GearType kind = GearLogic.wild(player.getRandom().nextDouble(), GearLogic.kinds(Loadout.get(player)));
				Loadout.set(player, GearLogic.add(Loadout.get(player), kind, 1));
				return kind;
			}

			@Override
			public void addOil(ServerPlayer player, int amount) {
				Loadout.set(player, GearLogic.addOil(Loadout.get(player), amount));
			}

			@Override
			public void addPower(ServerPlayer player, int amount) {
				Loadout.set(player, GearLogic.addPower(Loadout.get(player), amount));
			}

			@Override
			public void offerChoice(ServerPlayer player) {
				// 前の3択が残っていたら、先頭の歯車を渡してから新しい3択にする
				if (CHOICES.containsKey(player.getUUID())) choose(player, 0);
				List<GearType> three = GearLogic.pickThree(player.getRandom()::nextDouble, odds(player));
				CHOICES.put(player.getUUID(), three);
				ServerPlayNetworking.send(player, new ChoicePayload(three.get(0).ordinal(), three.get(1).ordinal(), three.get(2).ordinal()));
			}
		};

		ServerPlayNetworking.registerGlobalReceiver(GearActionPayload.TYPE, (payload, context) -> onAction(context.player(), payload));

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.getPlayer();
			Loadout l = Loadout.get(p);
			if (l.nextUid() == Loadout.EMPTY.nextUid() && l.gears().isEmpty()) {
				// 油や動力だけ先に増えていても消さない
				for (var g : GearLogic.starter().gears()) l = GearLogic.add(l, g.kind(), 1);
				Loadout.set(p, l);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			server.execute(() -> CHOICES.remove(id));
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(buildCommand()));
	}

	/** 今の持ち物と舞台での出やすさ。 */
	private static double[] odds(ServerPlayer player) {
		return GearLogic.weights(GearLogic.kinds(Loadout.get(player)), KEvents.stage.get());
	}

	/** 付け替えできる場所か。仕事中（屋敷の次元）は作業台のそばだけ。 */
	public static boolean canEdit(ServerPlayer player) {
		if (!Realms.mission(player.level())) return true;
		BlockPos c = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-BENCH_RADIUS, -BENCH_RADIUS, -BENCH_RADIUS), c.offset(BENCH_RADIUS, BENCH_RADIUS, BENCH_RADIUS))) {
			if (player.level().getBlockState(pos).is(Blocks.SMITHING_TABLE)) return true;
		}
		return false;
	}

	private static void onAction(ServerPlayer player, GearActionPayload a) {
		if (a.action() == 3) {
			choose(player, a.x());
			return;
		}
		if (!player.isAlive() || player.isSpectator()) return;
		Loadout l = Loadout.get(player);
		if ((a.action() == 0 || a.action() == 1) && !canEdit(player)) {
			player.sendOverlayMessage(Component.literal("仕事中は作業台のそばでだけ付け替えできる"));
			return;
		}
		Loadout next = switch (a.action()) {
			case 0 -> GearLogic.place(l, a.uid(), a.x(), a.y(), a.rot());
			case 1 -> GearLogic.remove(l, a.uid());
			case 2 -> GearLogic.upgrade(l, a.uid());
			default -> null;
		};
		if (next != null) Loadout.set(player, next);
	}

	private static void choose(ServerPlayer player, int index) {
		List<GearType> three = CHOICES.get(player.getUUID());
		if (three == null || index < 0 || index >= three.size()) return;
		// 先に消すので二重には受け取れない
		CHOICES.remove(player.getUUID());
		Loadout.set(player, GearLogic.add(Loadout.get(player), three.get(index), 1));
	}

	// ===== コマンド =====

	private interface Change {
		void apply(ServerPlayer player, CommandContext<CommandSourceStack> ctx);
	}

	private static int run(CommandContext<CommandSourceStack> ctx, String message, Change change) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		change.apply(player, ctx);
		ctx.getSource().sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("karakuri_gear")
			.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));

		LiteralArgumentBuilder<CommandSourceStack> give = Commands.literal("give");
		for (GearType kind : GearType.values()) {
			String done = kind.jaName + " を渡した（持ちきれない時は油になる）";
			give.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT))
				.executes(ctx -> run(ctx, done, (p, c) -> Loadout.set(p, GearLogic.add(Loadout.get(p), kind, 1))))
				.then(Commands.argument("level", IntegerArgumentType.integer(1, amaguri.karakuri.GearMath.MAX_LEVEL))
					.executes(ctx -> run(ctx, done, (p, c) -> Loadout.set(p, GearLogic.add(Loadout.get(p), kind, IntegerArgumentType.getInteger(c, "level")))))));
		}
		root.then(give);
		root.then(Commands.literal("all").executes(ctx -> run(ctx, "歯車を全種類1つずつ渡した", (p, c) -> {
			// 確認・撮影用
			Loadout l = Loadout.get(p);
			for (GearType kind : GearType.values()) l = GearLogic.add(l, kind, 1);
			Loadout.set(p, l);
		})));
		root.then(Commands.literal("oil").then(Commands.argument("amount", IntegerArgumentType.integer(0))
			.executes(ctx -> run(ctx, "油を足した", (p, c) -> KEvents.drops.addOil(p, IntegerArgumentType.getInteger(c, "amount"))))));
		root.then(Commands.literal("power").then(Commands.argument("amount", IntegerArgumentType.integer(0))
			.executes(ctx -> run(ctx, "動力を足した（上限" + Loadout.MAX_POWER + "）", (p, c) -> KEvents.drops.addPower(p, IntegerArgumentType.getInteger(c, "amount"))))));
		root.then(Commands.literal("reset")
			.executes(ctx -> run(ctx, "歯車を最初の状態に戻した", (p, c) -> {
				CHOICES.remove(p.getUUID());
				Loadout.set(p, GearLogic.starter());
			})));
		return root;
	}
}
