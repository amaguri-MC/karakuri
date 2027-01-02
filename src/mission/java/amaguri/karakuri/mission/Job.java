package amaguri.karakuri.mission;

import amaguri.karakuri.Alert;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.MissionType;
import amaguri.karakuri.Stage;
import amaguri.karakuri.Stat;
import amaguri.karakuri.boss.BossInit;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.hack.HackInit;
import amaguri.karakuri.hideout.HideoutInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.net.MissionSyncPayload;
import amaguri.karakuri.net.ResultPayload;
import amaguri.karakuri.net.TelopPayload;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** 進行中の仕事（同時に1つ）。サーバースレッド専用。 */
final class Job {
	static final String PROP_TAG = "karakuri_prop";

	private record Blueprint(MansionPlan plan, MansionBuilder builder) {}

	private enum Phase { BUILD, RUN, ESCAPE, OVER }

	private static final class Member {
		String name;
		/** 復活する age。倒れていなければ -1。 */
		int reviveAt = -1;
		boolean out;
		int spotted;
		/** 人形から拾った歯車（成功した時に渡す）。 */
		int gears;
		int lastSpot = -1000;
		int lastTrap = -1000;
		Vec3 safe;

		boolean active() {
			return reviveAt < 0 && !out;
		}
	}

	private final MinecraftServer server;
	private final ServerLevel level;
	private final MissionType type;
	private final Stage stage;
	private final CompletableFuture<Blueprint> drawing;
	private MansionPlan plan;
	private MansionBuilder builder;
	private Machines machines;
	private final int slot;
	private final int originX;
	private final Random random = new Random();
	private final Map<UUID, Member> members = new LinkedHashMap<>();

	private Phase phase = Phase.BUILD;
	private int age;
	private int startAge;
	private int escapeAge;
	private int players;
	private int revives;
	/** 次の tick で終える（イベントの中からは直接終えない）。null なら続行。 */
	private Boolean pendingEnd;

	private final List<Mob> guards = new ArrayList<>();
	private int stopped;
	private int spottedTotal;
	private int downsTotal;
	private Alert alert = Alert.CALM;
	private int alertEnd;
	/** 半鐘: 鳴っている間は警報が解けず、増援が続く。 */
	private boolean ringing;
	private static final net.minecraft.core.particles.DustParticleOptions SEAL_LINE = new net.minecraft.core.particles.DustParticleOptions(0xE0362A, 1.1f);
	private static final net.minecraft.core.particles.DustParticleOptions SEAL_HOT = new net.minecraft.core.particles.DustParticleOptions(0xFFB020, 1.6f);
	/** いま封鎖区域にいる人。 */
	private final java.util.Set<UUID> inZone = new java.util.HashSet<>();
	/** 走者に選ぶのは、プレイヤーからこの距離までの、壁に隠れていない人形だけ。 */
	private static final double RUNNER_NEAR = 24;
	private GuardEntity runner;
	private Vec3 runnerTo;
	private int runnerSince;
	/** 時間内に着けなかった走者。同じ所で詰まるので、次は別の人形に任せる。 */
	private final java.util.Set<UUID> slowRunners = new java.util.HashSet<>();
	private int nextRunner;
	private int nextHelp;

	private int goals;
	private int goalTotal;
	// 大掃除
	private SweepDirector sweep;
	/** 見回りの何体目か（種類を順に回す）。 */
	private int recruits;
	// 時計まわし
	private Vec3 springPos;
	private UUID carrier;
	private boolean defending;
	private int defendEnd;
	private int clockHp;
	private int pickupAfter;
	private ItemEntity springItem;
	// 密書・鍵
	private final boolean[] taken = new boolean[3];
	/** 封じられた密書（その1つだけ失敗）。 */
	private final boolean[] sealed = new boolean[3];
	/** 続けてしくじった回数。1回目は物音だけ、2回目で警報。 */
	private final int[] fumbles = new int[3];
	private int sealing = -1;
	private int sealAt;
	private final ItemEntity[] prizes = new ItemEntity[3];
	// 仕掛け
	private final boolean[] gateOpen = new boolean[8];
	private final Set<BlockPos> usedChests = new java.util.HashSet<>();
	private final Set<Integer> usedConsoles = new java.util.HashSet<>();
	/** 部屋番号 → 仕掛けが動き出す age。 */
	private final Map<Integer, Integer> stopped90 = new java.util.HashMap<>();
	private double bellGauge;
	private int bonusOil;
	private int bonusGears;
	// 親方
	private Mob bossGuard;
	/** 親方の間の扉が開いた / 登場から倒すまで（扉は閉まり、警報も鳴らない）。 */
	private boolean bossOpen, duel;

	Job(MinecraftServer server, ServerLevel level, MissionType type, Stage stage, List<ServerPlayer> joiners) {
		this.server = server;
		this.level = level;
		this.type = type;
		this.stage = stage;
		MissionState state = MissionState.get(server);
		this.slot = state.nextSlot();
		this.originX = slot * MansionBuilder.SPACING;
		// 設計図はワールドに触らないので、別スレッドで組む。まれに時間のかかる組み方があるので、2通り組んで先にできた方を使う
		// （種は同じ＝密書庫の顔ぶれは同じ。速く組める顔ぶれに偏らないように）
		long seed = random.nextLong();
		this.drawing = draw(type, stage, seed, 0, slot).applyToEither(draw(type, stage, seed, 1, slot), b -> b);
		for (ServerPlayer p : joiners) {
			Member m = new Member();
			m.name = p.getName().getString();
			members.put(p.getUUID(), m);
			telop(p, type.jaName + "「" + stage.jaName + "」を準備中 0%", 0);
		}
	}

	Stage stage() {
		return stage;
	}

	private static CompletableFuture<Blueprint> draw(MissionType type, Stage stage, long seed, int variant, int slot) {
		return CompletableFuture.supplyAsync(() -> {
			MansionPlan p = new MansionPlan(seed, type, stage, variant);
			return new Blueprint(p, new MansionBuilder(p.grid, slot));
		});
	}

	boolean isMember(UUID id) {
		return members.containsKey(id);
	}

	boolean playing(UUID id) {
		return (phase == Phase.RUN || phase == Phase.ESCAPE) && members.containsKey(id);
	}

	boolean building() {
		return phase == Phase.BUILD;
	}

	int slot() {
		return slot;
	}

	ServerLevel level() {
		return level;
	}

	Alert alert() {
		return alert;
	}

	/** 屋敷の人形と飾りを消す。参加者が捨てた持ち物は消さずに本人へ返す。 */
	static void sweep(MinecraftServer server, ServerLevel level) {
		List<Entity> all = new ArrayList<>();
		level.getAllEntities().forEach(all::add);
		for (Entity e : all) {
			if (e instanceof GuardEntity || !(e instanceof ItemEntity) && e.entityTags().contains(PROP_TAG)) {
				e.discard();
			} else if (e instanceof ItemEntity item) {
				if (item.entityTags().contains(PROP_TAG) || WeaponInit.of(item.getItem()) != null) {
					item.discard();
				} else if (item.getOwner() instanceof ServerPlayer thrower) {
					ServerPlayer p = server.getPlayerList().getPlayer(thrower.getUUID());
					if (p == null || !p.isAlive() || p.level() == level) continue;
					ItemStack stack = item.getItem().copy();
					item.discard();
					amaguri.karakuri.hideout.HideoutInit.giveOrDrop(p, stack);
				}
			}
		}
	}

	// ===== 座標 =====

	private BlockPos pos(Spot s) {
		return new BlockPos(originX + s.x(), MansionBuilder.BASE_Y + s.y(), s.z());
	}

	/** ブロックの中央の足元。 */
	private Vec3 vec(Spot s) {
		return new Vec3(originX + s.x() + 0.5, MansionBuilder.BASE_Y + s.y(), s.z() + 0.5);
	}

	private Vec3 entranceSpawn() {
		return vec(plan.spawn());
	}

	private Vec3 exitPoint() {
		double[] e = plan.exit();
		return new Vec3(originX + e[0], MansionBuilder.BASE_Y + e[1], e[2]);
	}

	/** その人がいる部屋の番号（通路なら -1）。 */
	private int roomOf(Vec3 v) {
		MansionPlan.Room m = plan.roomAt(v.x - originX, v.y - MansionBuilder.BASE_Y, v.z);
		return m == null ? -1 : m.index;
	}

	/** 扉口のすぐ近くか（道具の足場で通り道をふさがないように）。 */
	boolean doorway(Vec3 at) {
		int room = roomOf(at);
		if (room < 0) return false;
		for (MansionPlan.Room m : plan.rooms) {
			if (m.index != room) continue;
			for (Spot s : plan.curtain(m)) if (vec(s).distanceToSqr(at) < 2.6 * 2.6) return true;
		}
		return false;
	}

	private boolean stoppedNow(int room) {
		return stopped90.getOrDefault(room, 0) > age;
	}

	private void set(Spot s, Mat m) {
		level.setBlock(pos(s), MansionBuilder.plain(m), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	private static boolean near(Vec3 a, Vec3 b, double r) {
		double dx = a.x - b.x, dz = a.z - b.z, dy = a.y - b.y;
		return dx * dx + dz * dz <= r * r && dy > -2.5 && dy < 2.5;
	}

	// ===== 参加者 =====

	private ServerPlayer player(UUID id) {
		return server.getPlayerList().getPlayer(id);
	}

	/** 立って動ける参加者。 */
	private List<ServerPlayer> activePlayers() {
		List<ServerPlayer> out = new ArrayList<>();
		for (var e : members.entrySet()) {
			ServerPlayer p = player(e.getKey());
			if (p != null && e.getValue().active() && p.isAlive() && p.level() == level) out.add(p);
		}
		return out;
	}

	private void telop(ServerPlayer p, String text, int style) {
		ServerPlayNetworking.send(p, new TelopPayload(text, style));
	}

	private void telopAll(String text, int style) {
		for (UUID id : members.keySet()) {
			ServerPlayer p = player(id);
			if (p != null) telop(p, text, style);
		}
	}

	private void sound(Vec3 at, SoundEvent s, float pitch) {
		level.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, 1f, pitch);
	}

	private static void heal(ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.getFoodData().setFoodLevel(20);
		p.getFoodData().setSaturation(5f);
		p.clearFire();
		p.resetFallDistance();
	}

	private void toEntrance(ServerPlayer p) {
		Vec3 v = entranceSpawn();
		p.stopRiding();
		// 玄関の奥（大階段）を向く
		p.teleportTo(level, v.x, v.y, v.z, Set.of(), new float[] {180f, -90f, 0f, 90f}[plan.entrance.brush.dir(2)], 0f, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	/** 切断。戻り先は保存したまま、再参加で戻る。 */
	void leave(UUID id) {
		Member m = members.get(id);
		if (m == null) return;
		dropSpring(id, m);
		members.remove(id);
		if (members.isEmpty()) pendingEnd = false;
	}

	/** 死ぬ代わりに倒れる。true なら死亡を止める。 */
	boolean down(ServerPlayer p) {
		if (!playing(p.getUUID())) return false;
		Member m = members.get(p.getUUID());
		if (p.level() != level) return false;
		heal(p);
		if (!m.active()) return true;
		dropSpring(p.getUUID(), m);
		downsTotal++;
		p.setGameMode(GameType.SPECTATOR);
		if (revives > 0) {
			revives--;
			m.reviveAt = age + MissionRules.REVIVE_TICKS;
			telopAll(m.name + " が倒れた！ 15秒で復活（残り" + revives + "回）", 2);
		} else {
			m.out = true;
			telopAll(m.name + " が倒れた！ もう復活できない", 2);
		}
		return true;
	}

	/** 本当に死んで復活してしまった場合の保険。 */
	void respawned(ServerPlayer p) {
		if (!playing(p.getUUID())) return;
		Member m = members.get(p.getUUID());
		if (!m.active()) return;
		dropSpring(p.getUUID(), m);
		downsTotal++;
		p.setGameMode(GameType.SPECTATOR);
		if (revives > 0) {
			revives--;
			m.reviveAt = age + MissionRules.REVIVE_TICKS;
		} else {
			m.out = true;
		}
		toEntrance(p);
		WeaponInit.equip(p);
	}

	// ===== 人形と警戒 =====

	private Mob spawnGuard(Vec3 at, List<Vec3> patrol) {
		return enlist(Guards.spawn(level, at, MissionRules.kind(stage, recruits++), patrol));
	}

	private Mob enlist(Mob g) {
		if (g != null) guards.add(g);
		return g;
	}

	/** 部屋の持ち場を順に回る道。 */
	private List<Vec3> route(MansionPlan.Room m, int turn) {
		List<Vec3> route = new ArrayList<>();
		for (Spot s : m.posts) route.add(vec(s));
		java.util.Collections.rotate(route, turn);
		return route;
	}

	/** 目標と、その近くの部屋から順に配る。玄関・密書庫・閉まった親方の間には置かない。 */
	private void spawnPatrol(int count, List<MansionPlan.Room> around) {
		java.util.LinkedHashSet<MansionPlan.Room> rooms = new java.util.LinkedHashSet<>();
		for (MansionPlan.Room m : around) if (!m.kind.vault()) rooms.add(m);
		for (int i = 0; i < 3; i++) for (MansionPlan.Room m : around) rooms.add(plan.nearRooms(m).get(i));
		List<MansionPlan.Room> list = new ArrayList<>(rooms);
		for (int i = 0; i < count; i++) {
			MansionPlan.Room m = list.get(i % list.size());
			List<Vec3> route = route(m, i / list.size() * 2);
			spawnGuard(route.get(0), route);
		}
	}

	void guardDown(ServerPlayer killer, Vec3 at) {
		if (sweep != null) sweep.onDown(at);
		// 大掃除は数が多いので、歯車の出やすさを下げて釣り合わせる
		if (killer != null && playing(killer.getUUID()) && random.nextInt(sweep != null || ringing ? 50 : 10) == 0) {
			// 途中でやめて稼げないように、成功した時にまとめて渡す
			Member m = members.get(killer.getUUID());
			if (m != null) m.gears++;
		}
	}

	void spotted(ServerPlayer p) {
		if (duel || !playing(p.getUUID())) return;
		Member m = members.get(p.getUUID());
		if (!m.active()) return;
		if (alert != Alert.ALARM || age - m.lastSpot > 200) {
			m.spotted++;
			spottedTotal++;
		}
		m.lastSpot = age;
		raiseAlarm(p.position());
	}

	/** 見られ続けている間は警報を延ばす（見つかった回数は増やさない）。 */
	void stillSeen(ServerPlayer p) {
		if (duel || !playing(p.getUUID()) || !members.get(p.getUUID()).active()) return;
		if (alert == Alert.ALARM) alertEnd = Math.max(alertEnd, age + 100);
		else raiseAlarm(p.position());
	}

	/** at は見つかった場所。密書奪取では、いちばん近い宝が封じられ始める。 */
	private void raiseAlarm(Vec3 at) {
		double min = 1;
		for (ServerPlayer p : activePlayers()) min = Math.min(min, Loadout.stat(p, Stat.ESCAPE_TIME));
		if (alert != Alert.ALARM) {
			telopAll("見つかった！", 2);
			for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.BELL_BLOCK, 1.2f);
			int zone = zoneOf(at);
			if (zone >= 0 && sealing < 0) beginSeal(zone);
		}
		alert = Alert.ALARM;
		alertEnd = age + MissionRules.alarmTicks(min);
	}

	/** 封鎖区域（まだ密書のある密書庫の中）なら宝の番号、ほかは -1。ここで警報が鳴ると封鎖が始まる。 */
	private int zoneOf(Vec3 at) {
		if (at == null || type != MissionType.HEIST || phase != Phase.RUN) return -1;
		int room = roomOf(at);
		for (int t = 0; t < 3; t++) if (!taken[t] && !sealed[t] && plan.targets.get(t).index == room) return t;
		return -1;
	}

	private boolean anyInZone() {
		for (ServerPlayer p : activePlayers()) if (zoneOf(p.position()) >= 0) return true;
		return false;
	}

	private void beginSeal(int t) {
		sealing = t;
		sealAt = age + MissionRules.sealTicks(40);
		telopAll("封鎖が始まった！ あと" + (sealAt - age) / 20 + "秒で 密書が封じられる", 2);
		for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.PISTON_EXTEND, 0.5f);
	}

	/** 区域に入った人へ知らせ、入口に赤い光の幕を下ろす。警報のまま踏み込めば、その場で封鎖が始まる。 */
	private void tickZone() {
		for (ServerPlayer p : activePlayers()) {
			int t = zoneOf(p.position());
			if (t >= 0 && inZone.add(p.getUUID())) {
				// 説明は画面の札（MissionHud）が出し続ける
				sound(p.position(), SoundEvents.TRIPWIRE_CLICK_ON, 0.6f);
			} else if (t < 0) {
				inZone.remove(p.getUUID());
			}
			if (t >= 0 && sealing < 0 && alert == Alert.ALARM) beginSeal(t);
		}
		if (age % 8 != 0) return;
		for (int t = 0; t < 3; t++) {
			if (taken[t] || sealed[t]) continue;
			for (Spot s : plan.curtain(plan.targets.get(t))) {
				Vec3 at = vec(s);
				boolean seen = false;
				for (ServerPlayer p : activePlayers()) seen |= p.position().distanceToSqr(at) < 32 * 32;
				if (seen) level.sendParticles(sealing == t ? SEAL_HOT : SEAL_LINE, at.x, at.y + 0.5, at.z, 1, 0.3, 0.35, 0.3, 0);
			}
		}
	}

	void suspicious() {
		if (phase == Phase.BUILD || alert == Alert.ALARM || duel) return;
		alert = Alert.SEARCH;
		alertEnd = age + MissionRules.SEARCH_TICKS;
	}

	// ===== 右クリック =====

	/** からくり錠の台・宝箱。設備なら true。 */
	boolean use(ServerPlayer p, BlockPos at) {
		if (!playing(p.getUUID()) || !members.get(p.getUUID()).active() || p.level() != level) return false;
		if (p.distanceToSqr(Vec3.atCenterOf(at)) > 36) return false;
		for (Spot s : plan.chests) if (pos(s).equals(at)) {
			if (usedChests.add(at.immutable())) openChest(p, at);
			return true;
		}
		if (type == MissionType.HEIST) for (int t = 0; t < 3; t++) if (pos(plan.targets.get(t).focus).equals(at)) {
			steal(p, t);
			return true;
		}
		for (int i = 0; i < plan.consoles.size(); i++) {
			MansionPlan.Console c = plan.consoles.get(i);
			if (!pos(c.pos()).equals(at)) continue;
			console(p, i, c);
			return true;
		}
		return false;
	}

	private void openChest(ServerPlayer p, BlockPos at) {
		level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		sound(p.position(), SoundEvents.CHEST_OPEN, 1.1f);
		level.sendParticles(ParticleTypes.WAX_OFF, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.1);
		// 受け取りは成功した時（途中でやめて稼げないように）
		if (random.nextInt(3) == 0) {
			bonusGears++;
			telopAll("隠し箱から歯車！（成功すれば全員がもらえる）", 1);
		} else {
			bonusOil += 10;
			telopAll("隠し箱から油 10！（成功すれば全員がもらえる）", 1);
		}
	}

	/** 錠を開け始める。結果が来た時に、まだ続けてよいかをもう一度見る。 */
	private void hack(ServerPlayer p, int level, String title, HackInit.Result then) {
		if (HackInit.busy(p)) return;
		HackInit.start(p, level, title, (who, ok) -> {
			// 切断で終わった錠は、しくじりに数えない
			if (who.hasDisconnected()) return;
			if (phase != Phase.RUN && phase != Phase.ESCAPE || !playing(who.getUUID())) return;
			then.done(who, ok);
		});
	}

	private void console(ServerPlayer p, int index, MansionPlan.Console c) {
		switch (c.kind()) {
			case GATE -> {
				if (gateOpen[c.target()]) {
					telop(p, "この格子はもう開いている", 0);
					return;
				}
				hack(p, 1, "錠前格子", (who, ok) -> {
					if (!ok || gateOpen[c.target()]) return;
					gateOpen[c.target()] = true;
					for (Spot s : plan.gates.get(c.target()).blocks()) set(s, Mat.AIR);
					sound(vec(c.pos()), SoundEvents.IRON_DOOR_OPEN, 0.8f);
					telopAll("錠前格子が開いた", 1);
				});
			}
			case ALARM -> {
				if (alert != Alert.ALARM && !ringing) {
					telop(p, "警報盤：いまは静かだ", 0);
					return;
				}
				hack(p, ringing ? 1 : 2, ringing ? "半鐘の錠" : "警報盤", (who, ok) -> {
					if (!ok || alert != Alert.ALARM && !ringing) return;
					ringing = false;
					stopRunner();
					nextRunner = age + 20 * 20;
					alert = Alert.SEARCH;
					alertEnd = age + MissionRules.SEARCH_TICKS;
					if (sealing >= 0) telopAll("警報を止めた！ 封鎖も止まった", 1);
					else telopAll("警報を止めた！", 1);
					sealing = -1;
					sound(vec(c.pos()), SoundEvents.BEACON_DEACTIVATE, 1.4f);
				});
			}
			case HAZARD -> {
				if (stoppedNow(c.target())) {
					telop(p, "仕掛けは止まっている（あと" + (stopped90.get(c.target()) - age) / 20 + "秒）", 0);
					return;
				}
				hack(p, 2, "仕掛けの元栓", (who, ok) -> {
					if (!ok) return;
					stopped90.put(c.target(), age + MissionRules.HAZARD_TICKS);
					bellGauge = 0;
					sound(vec(c.pos()), SoundEvents.BEACON_DEACTIVATE, 1f);
					telopAll("仕掛けが90秒止まる！", 1);
				});
			}
			case POSTS -> {
				if (usedConsoles.contains(index)) {
					telop(p, "持ち場盤はもう書き換えた", 0);
					return;
				}
				hack(p, 2, "人形の持ち場盤", (who, ok) -> {
					if (!ok || !usedConsoles.add(index)) return;
					telopAll(moveGuards(vec(c.pos())) + "体の持ち場を遠くへ変えた", 1);
				});
			}
			case BONUS -> {
				if (usedConsoles.contains(index)) return;
				hack(p, 3, "忘れられた宝箱", (who, ok) -> {
					if (usedConsoles.contains(index)) return;
					if (!ok) {
						fumble(who, 0, vec(c.pos()));
						return;
					}
					usedConsoles.add(index);
					bonusGears++;
					bonusOil += 15;
					set(c.pos(), Mat.GILT);
					sound(who.position(), SoundEvents.CHEST_OPEN, 0.8f);
					telopAll("おまけの宝を手に入れた！（成功すれば全員がもらえる）", 1);
				});
			}
		}
	}

	/** 近くの、まだ気づいていない人形を遠い部屋へ配置換えする。止めた数には入れない。 */
	private int moveGuards(Vec3 at) {
		List<MansionPlan.Room> far = new ArrayList<>(plan.nearRooms(plan.rooms.get(Math.max(0, roomOf(at)))));
		java.util.Collections.reverse(far);
		int moved = 0;
		for (Mob g : List.copyOf(guards)) {
			if (moved >= 4) break;
			if (g == bossGuard || !g.isAlive() || g.position().distanceTo(at) > 40 || !(g instanceof GuardEntity e) || e.mood() == GuardEntity.SPOTTED) continue;
			List<Vec3> route = route(far.get(moved % Math.min(4, far.size())), moved);
			float health = g.getHealth();
			level.sendParticles(ParticleTypes.POOF, g.getX(), g.getY() + 0.8, g.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
			guards.remove(g);
			g.discard();
			Mob n = enlist(Guards.spawn(level, route.get(0), e.kind(), route));
			if (n != null) n.setHealth(health);
			moved++;
		}
		return moved;
	}

	/** 錠のしくじり。中断・時間切れも同じ知らせで来るので、1回目は物音だけにする。 */
	private void fumble(ServerPlayer p, int t, Vec3 at) {
		if (++fumbles[t] < 2) {
			telop(p, "錠がきしんだ…次にしくじると警報だ", 2);
			sound(at, SoundEvents.ANVIL_LAND, 1.8f);
			for (Mob g : guards) if (g instanceof GuardEntity e && g.position().distanceTo(at) < Vents.NOISE) e.hear(at);
			return;
		}
		fumbles[t] = 0;
		trip(p, "からくり錠が警報を鳴らした！");
	}

	private void steal(ServerPlayer p, int t) {
		if (phase != Phase.RUN || taken[t]) return;
		if (sealed[t]) {
			telop(p, "この密書はもう封じられた", 2);
			return;
		}
		Vec3 at = vec(plan.targets.get(t).focus);
		hack(p, 3, "密書の錠", (who, ok) -> {
			if (phase != Phase.RUN || taken[t] || sealed[t]) return;
			if (!ok) {
				fumble(who, t, at);
				return;
			}
			taken[t] = true;
			goals++;
			if (sealing == t) sealing = -1;
			if (prizes[t] != null) prizes[t].discard();
			set(plan.targets.get(t).focus, Mat.BRASS);
			telopAll(who.getName().getString() + " が密書を奪った！（" + goals + "/3）", 1);
			sound(who.position(), SoundEvents.EXPERIENCE_ORB_PICKUP, 1f);
			heistDone();
		});
	}

	// ===== 毎tick =====

	/** 終わったら true。 */
	boolean tick() {
		age++;
		if (phase == Phase.OVER) return true;
		if (pendingEnd != null) {
			end(pendingEnd);
			return true;
		}
		if (phase == Phase.BUILD) {
			build();
			return phase == Phase.OVER;
		}
		tickMembers();
		if (members.isEmpty()) {
			end(false);
			return true;
		}
		tickGuards();
		tickAlert();
		machines.tick(activePlayers(), this::stoppedNow);
		tickTraps();
		tickAir();
		if (phase == Phase.RUN) {
			switch (type) {
				case SWEEP -> {
					if (sweep.tick()) {
						goals = goalTotal;
						escape();
					}
				}
				case WIND -> tickWind();
				case HEIST -> tickHeist();
				case BOSS -> tickBoss();
			}
		}
		if (phase == Phase.OVER) return true;
		if (members.values().stream().allMatch(m -> m.out)) {
			end(false);
			return true;
		}
		if (phase == Phase.ESCAPE) {
			List<ServerPlayer> here = activePlayers();
			boolean all = !here.isEmpty() && here.stream().allMatch(p -> near(p.position(), exitPoint(), 3));
			if (all || age - escapeAge >= MissionRules.ESCAPE_TICKS) {
				end(true);
				return true;
			}
		}
		// 達成した後は脱出の持ち時間だけを使う
		if (phase != Phase.ESCAPE && age - startAge >= MissionRules.LIMIT_TICKS && !(bossGuard != null && bossGuard.isDeadOrDying())) {
			telopAll("時間切れ", 2);
			end(false);
			return true;
		}
		if (age % 10 == 0) sync();
		return false;
	}

	private void build() {
		if (builder == null) {
			if (!drawing.isDone()) {
				// 組み立てを考えている間（はじめの2割）
				if (age % 20 == 0) telopAll(preparing(Math.min(19, age / 6)), 0);
				return;
			}
			try {
				Blueprint b = drawing.join();
				plan = b.plan;
				builder = b.builder;
			} catch (RuntimeException e) {
				amaguri.karakuri.Karakuri.LOGGER.error("舞台を組めなかった {} {}", stage, type, e);
				telopAll("舞台の準備に失敗した。もう一度受けてほしい", 2);
				end(false);
				return;
			}
		}
		if (builder.step(level)) begin();
		else if (age % 40 == 0 && builder.percent() < 90) telopAll(preparing(20 + builder.percent() * 80 / 100), 0);
	}

	private String preparing(int percent) {
		return type.jaName + "「" + stage.jaName + "」を準備中 " + percent + "%";
	}

	private void begin() {
		// 準備中に帰った人は外す
		members.keySet().removeIf(id -> player(id) == null || !player(id).isAlive() || !HideoutInit.isStashed(player(id)));
		if (members.isEmpty()) {
			end(false);
			return;
		}
		phase = Phase.RUN;
		machines = new Machines(level, plan, originX);
		Vents.begin(level, plan, originX, machines);
		startAge = age;
		players = members.size();
		revives = MissionRules.revives(players);
		for (UUID id : members.keySet()) {
			ServerPlayer p = player(id);
			toEntrance(p);
			p.setGameMode(GameType.ADVENTURE);
			heal(p);
			WeaponInit.equip(p);
			members.get(id).safe = entranceSpawn();
			telop(p, stage.jaName + " ― " + type.goal.replace("屋敷の", ""), 0);
		}
		switch (type) {
			case SWEEP -> {
				goalTotal = 4;
				sweep = new SweepDirector(level, players, plan.sweepPosts.stream().map(this::vec).toList(), this::activePlayers);
			}
			case WIND -> {
				goalTotal = 3;
				spawnPatrol(MissionRules.patrol(type, players), plan.targets);
				springPos = vec(plan.spring.focus);
				springItem = prop(springPos, Items.CLOCK);
			}
			case HEIST -> {
				goalTotal = 3;
				spawnPatrol(MissionRules.patrol(type, players), plan.targets);
				for (int t = 0; t < 3; t++) prizes[t] = prop(vec(plan.targets.get(t).focus).add(0, 1.1, 0), new Item[] {Items.EMERALD, Items.HEART_OF_THE_SEA, Items.NAUTILUS_SHELL}[t]);
			}
			case BOSS -> {
				goalTotal = 3;
				spawnPatrol(MissionRules.patrol(type, players), plan.targets);
				for (int k = 0; k < 2; k++) prizes[k] = prop(vec(plan.targets.get(k).focus).add(0, 1.1, 0), Items.TRIPWIRE_HOOK);
			}
		}
		sync();
	}

	/** 拾えない飾りのアイテム。 */
	private ItemEntity prop(Vec3 at, Item item) {
		ItemEntity e = new ItemEntity(level, at.x, at.y + 0.2, at.z, new ItemStack(item), 0, 0, 0);
		e.setNoGravity(true);
		e.setNeverPickUp();
		e.setUnlimitedLifetime();
		e.setGlowingTag(true);
		e.addTag(PROP_TAG);
		level.addFreshEntity(e);
		return e;
	}

	private void tickMembers() {
		for (var it = members.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Member m = e.getValue();
			ServerPlayer p = player(e.getKey());
			if (p == null) {
				dropSpring(e.getKey(), m);
				it.remove();
				continue;
			}
			if (!p.isAlive()) continue;
			if (p.level() != level) {
				// 別の次元へ出た人は仕事から外す（持ち物の返却は hideout が見る）
				dropSpring(e.getKey(), m);
				ServerPlayNetworking.send(p, MissionInit.idle());
				it.remove();
				continue;
			}
			if (m.reviveAt >= 0 && age >= m.reviveAt) {
				m.reviveAt = -1;
				toEntrance(p);
				p.setGameMode(GameType.ADVENTURE);
				heal(p);
				m.safe = entranceSpawn();
				// 親方との戦いの間は、閉まった扉の内側へ戻る
				if (duel) toBoss(p, 0);
				telop(p, "復活！", 0);
			}
			if (!m.active()) continue;
			if (tickPit(p, m)) continue;
			if (p.getY() < MansionBuilder.BASE_Y - 4) toEntrance(p);
			else if (p.onGround()) {
				if (plan.indoors(p.getX() - originX, p.getY() - MansionBuilder.BASE_Y, p.getZ())) {
					// 動く足場や送り帯の上は覚えない（戻した時に床がないことがある）
					Mat floor = floorOf(p);
					if (floor.standable() && floor != Mat.BELT) m.safe = p.position();
				} else {
					// 庭や屋根に出てしまった。最後にいた舞台の中へ戻す
					back(p, m);
				}
			}
		}
	}

	boolean has(UUID id) {
		return members.containsKey(id);
	}

	private void back(ServerPlayer p, Member m) {
		Vec3 back = m.safe != null ? m.safe : entranceSpawn();
		p.stopRiding();
		p.teleportTo(level, back.x, back.y, back.z, Set.of(), p.getYRot(), p.getXRot(), true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	/** 足の下の、設計図での素材。 */
	private Mat floorOf(ServerPlayer p) {
		return plan.grid.get((int) Math.floor(p.getX()) - originX, (int) Math.floor(p.getY() - 0.2) - MansionBuilder.BASE_Y, (int) Math.floor(p.getZ()));
	}

	/** 落ちたら戻される高さ（停車場は雲の面、ほかは奈落）。 */
	private double abyss() {
		return MansionBuilder.BASE_Y + (stage == Stage.STATION ? MansionPlan.CLOUD_Y - 1 : -4);
	}

	/** 溶けた真鍮や雲に落ちた人を、最後の足場へ戻す。戻したら true。 */
	private boolean tickPit(ServerPlayer p, Member m) {
		if (stage == Stage.STATION && p.getY() < abyss()) {
			back(p, m);
			sound(p.position(), SoundEvents.ENDER_PEARL_THROW, 0.7f);
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.5, p.getZ(), 16, 0.4, 0.4, 0.4, 0.05);
			telop(p, "雲に落ちた… 足場まで戻った", 0);
			return true;
		}
		// 縁に立って体の中心だけ真鍮の上、という時は触れたことにしない（真鍮の面は 0.875）
		if (stage != Stage.FOUNDRY || floorOf(p) != Mat.MOLTEN || p.getY() - Math.floor(p.getY() - 0.2) > 0.93) return false;
		level.sendParticles(ParticleTypes.LAVA, p.getX(), p.getY(), p.getZ(), 10, 0.3, 0.1, 0.3, 0);
		back(p, m);
		sound(p.position(), SoundEvents.FIRE_EXTINGUISH, 1.2f);
		p.hurtServer(level, level.damageSources().generic(), 4f * (float) amaguri.karakuri.Loadout.stat(p, amaguri.karakuri.Stat.DAMAGE_TAKEN));
		telop(p, "あつい！ 溶けた真鍮に触れた", 2);
		return true;
	}

	/** 舞台の空気：鋳造所は灰と火の粉と遠い槌音、停車場は流れる雲の切れ端と遠い鐘。 */
	private void tickAir() {
		if (stage == Stage.MANSION || age % 6 != 0) return;
		for (ServerPlayer p : activePlayers()) {
			if (stage == Stage.FOUNDRY) {
				level.sendParticles(p, ParticleTypes.ASH, false, false, p.getX(), p.getY() + 3, p.getZ(), 6, 7, 3, 7, 0);
				if (age % 18 == 0) level.sendParticles(p, ParticleTypes.SMALL_FLAME, false, false, p.getX(), p.getY() + 2, p.getZ(), 1, 6, 2, 6, 0.01);
				if (age % 240 == 0) level.playSound(null, p.getX() + 20, p.getY() + 6, p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.AMBIENT, 1.4f, 0.5f);
			} else {
				if (level.canSeeSky(p.blockPosition())) level.sendParticles(p, ParticleTypes.CLOUD, false, false, p.getX(), p.getY() + 2, p.getZ(), 1, 9, 3, 9, 0.02);
				if (age % 600 == 0) level.playSound(null, p.getX() - 20, p.getY() + 8, p.getZ(), SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 1.2f, 0.7f);
			}
		}
	}

	private void tickGuards() {
		for (var it = guards.iterator(); it.hasNext();) {
			Mob g = it.next();
			if (g.isAlive() && g.getY() < abyss()) g.discard();
			if (!g.isAlive()) {
				stopped++;
				it.remove();
			}
		}
	}

	private boolean canRing() {
		return type != MissionType.SWEEP && phase == Phase.RUN && !defending && !bossOpen;
	}

	/** 警報の間、人形が1体ずつ半鐘へ走る。着けば鳴り、からくり錠で止めるまで増援が続く。 */
	private void tickBell() {
		if (!canRing()) {
			stopRunner();
			ringing = false;
			return;
		}
		if (type == MissionType.HEIST && anyInZone()) {
			// 封鎖区域では時間との勝負だけにする。走者も増援も止め、外へ出たら少し置いて再開
			stopRunner();
			nextRunner = Math.max(nextRunner, age + 8 * 20);
			nextHelp = Math.max(nextHelp, age + 8 * 20);
			return;
		}
		if (ringing) {
			if (age % 40 == 0) {
				Vec3 at = nearestBell(null);
				if (at != null) sound(at, SoundEvents.BELL_BLOCK, 0.8f);
			}
			if (age >= nextHelp) help();
			return;
		}
		if (runner != null) {
			if (!runner.isAlive() || runner.isRemoved()) {
				runner = null;
				nextRunner = age + 10 * 20;
				telopAll("半鐘を鳴らされる前に止めた！", 1);
			} else if (runner.position().distanceTo(runnerTo) < 2.2) {
				stopRunner();
				ringing = true;
				alert = Alert.ALARM;
				nextHelp = age + 5 * 20;
				telopAll("半鐘が鳴った！ 錠で止めるまで増援が来る", 2);
				for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.BELL_BLOCK, 0.6f);
			} else if (alert != Alert.ALARM || age - runnerSince > 35 * 20) {
				if (alert == Alert.ALARM) slowRunners.add(runner.getUUID());
				boolean late = alert == Alert.ALARM;
				stopRunner();
				nextRunner = age + (late ? 2 : 10) * 20;
			}
			return;
		}
		if (alert != Alert.ALARM || age < nextRunner) return;
		// 追って止められるように、誰かの目の前にいる人形だけが走る。いなければ、見える所に来るまで待つ
		nextRunner = age + 10;
		List<ServerPlayer> here = activePlayers();
		double best = RUNNER_NEAR;
		for (Mob g : guards) {
			if (!(g instanceof GuardEntity e) || !g.isAlive() || slowRunners.contains(g.getUUID())) continue;
			double d = RUNNER_NEAR;
			for (ServerPlayer p : here) {
				double far = p.position().distanceTo(g.position());
				if (far < d && g.hasLineOfSight(p)) d = far;
			}
			if (d >= best) continue;
			Vec3 to = runnerBell(g.position());
			if (to == null) continue;
			best = d;
			runner = e;
			runnerTo = to;
		}
		if (runner == null) return;
		runnerSince = age;
		runner.errand(runnerTo);
		telopAll("光る人形が半鐘へ走った！ 止めろ", 2);
	}

	/** 走者の行き先。近すぎると止める間がないので、少し離れた中で、歩く道のりが一番短い半鐘。 */
	private Vec3 runnerBell(Vec3 from) {
		Vec3 best = null;
		int room = roomOf(from);
		double[] roads = room < 0 ? null : plan.roads(room);
		double least = Double.POSITIVE_INFINITY;
		for (MansionPlan.Console c : plan.consoles) {
			if (c.kind() != MansionPlan.ConsoleKind.ALARM) continue;
			Vec3 at = vec(c.pos());
			double d = at.distanceTo(from);
			if (d < 14) continue;
			// 部屋の道のりが同じなら直線の近い方。廊下など部屋の外にいる時は直線だけで比べる
			double far = roads == null ? d : roads[c.room()] * 1000 + d;
			if (far < least || best == null) {
				least = far;
				best = at;
			}
		}
		return best;
	}

	private void stopRunner() {
		if (runner != null) runner.errand(null);
		runner = null;
	}

	/** 一番近い警報盤の前。from が null なら最初の1つ。無ければ null。 */
	private Vec3 nearestBell(Vec3 from) {
		Vec3 best = null;
		for (MansionPlan.Console c : plan.consoles) {
			if (c.kind() != MansionPlan.ConsoleKind.ALARM) continue;
			Vec3 at = vec(c.pos());
			if (best == null || from != null && at.distanceTo(from) < best.distanceTo(from)) best = at;
		}
		return best;
	}

	/** 増援を1組。誰かが錠を開けている間は待つ。 */
	private void help() {
		List<ServerPlayer> here = activePlayers();
		if (here.isEmpty()) return;
		for (ServerPlayer p : here) {
			if (HackInit.busy(p)) {
				nextHelp = age + 4 * 20;
				return;
			}
		}
		nextHelp = age + 14 * 20;
		int cap = 10 + 4 * players;
		ServerPlayer aim = here.get(random.nextInt(here.size()));
		int room = roomOf(aim.position());
		List<MansionPlan.Room> near = plan.nearRooms(plan.rooms.get(Math.max(0, room)));
		for (int i = 0; i < Math.min(6, near.size()); i++) {
			MansionPlan.Room m = near.get(i);
			if (m.kind.vault() || m.posts.isEmpty()) continue;
			List<Vec3> route = route(m, random.nextInt(m.posts.size()));
			Vec3 at = route.get(0);
			boolean close = false;
			for (ServerPlayer p : here) close |= p.position().distanceTo(at) < 22;
			if (close) continue;
			for (int k = 0; k < 2 + players / 2 && guards.size() < cap; k++) spawnGuard(route.get(k % route.size()), List.of(aim.position(), at));
			return;
		}
	}

	private void tickAlert() {
		tickBell();
		if (ringing) return;
		if (alert == Alert.CALM || age < alertEnd) return;
		sealing = -1;
		if (alert == Alert.ALARM) {
			alert = Alert.SEARCH;
			alertEnd = age + MissionRules.SEARCH_TICKS;
		} else {
			alert = Alert.CALM;
		}
	}

	private void escape() {
		phase = Phase.ESCAPE;
		escapeAge = age;
		telopAll("目標達成！ 玄関から脱出しろ", 1);
		sound(exitPoint(), SoundEvents.IRON_DOOR_OPEN, 0.8f);
		for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.IRON_DOOR_OPEN, 0.8f);
	}

	private void dropSpring(UUID id, Member m) {
		if (!id.equals(carrier)) return;
		carrier = null;
		springPos = m.safe != null ? m.safe : entranceSpawn();
		springItem = prop(springPos, Items.CLOCK);
		pickupAfter = age + 20;
		telopAll("ぜんまいが落ちた！", 2);
	}

	private void tickWind() {
		Vec3 clock = vec(plan.targets.get(goals).focus);
		if (defending) {
			defend(clock);
			return;
		}
		if (carrier == null) {
			if (age < pickupAfter) return;
			for (ServerPlayer p : activePlayers()) {
				if (!near(p.position(), springPos, 1.8)) continue;
				carrier = p.getUUID();
				if (springItem != null) springItem.discard();
				telopAll(members.get(carrier).name + " がぜんまいを担いだ", 0);
				sound(p.position(), SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f);
				break;
			}
			return;
		}
		ServerPlayer p = player(carrier);
		if (p == null) return;
		if (age % 10 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1));
			level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 2.3, p.getZ(), 4, 0.2, 0.2, 0.2, 0.0);
		}
		if (near(p.position(), clock, 2.8)) {
			carrier = null;
			p.removeEffect(MobEffects.SLOWNESS);
			defending = true;
			defendEnd = age + MissionRules.DEFEND_TICKS;
			clockHp = MissionRules.CLOCK_HP;
			telopAll("巻き上げ開始！ 大時計を守れ", 2);
			sound(clock, SoundEvents.ANVIL_LAND, 1.4f);
		}
	}

	private void defend(Vec3 clock) {
		MansionPlan.Room room = plan.targets.get(goals);
		int elapsed = MissionRules.DEFEND_TICKS - (defendEnd - age);
		if (elapsed % 100 == 1) {
			List<Vec3> around = new ArrayList<>();
			for (int d = 0; d < 4; d++) around.add(vec(room.focus.add(Grid.DX[d], 0, Grid.DZ[d])));
			// 扉と、時計から離れた持ち場から湧く
			List<Vec3> from = new ArrayList<>();
			for (Spot s : plan.entries(room)) from.add(vec(s));
			for (Spot s : room.posts) if (s.distance(room.focus) > 8) from.add(vec(s));
			int wave = MissionRules.wave(players);
			for (int i = 0; i < wave && guards.size() < MissionRules.MAX_GUARDS; i++) {
				int k = random.nextInt(around.size());
				spawnGuard(from.get(random.nextInt(from.size())), List.of(around.get(k), around.get((k + 1) % around.size())));
			}
		}
		if (age % 20 == 0) {
			int attackers = 0;
			for (Mob g : guards) {
				if (!near(g.position(), clock, 2.6)) continue;
				attackers++;
				g.swing(InteractionHand.MAIN_HAND);
			}
			if (attackers > 0) {
				clockHp = MissionRules.clockDamage(clockHp, attackers);
				sound(clock, SoundEvents.ANVIL_LAND, 1.8f);
				if (clockHp <= 0) {
					telopAll("大時計が壊された…", 2);
					end(false);
					return;
				}
			}
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, clock.x, clock.y + 2.5, clock.z, 6, 0.7, 0.4, 0.7, 0.0);
		}
		if (age >= defendEnd) {
			defending = false;
			goals++;
			if (goals >= 3) {
				escape();
			} else {
				springPos = vec(room.focus.add(1, 0, 1));
				springItem = prop(springPos, Items.CLOCK);
				pickupAfter = age + 20;
				telopAll("巻き終わった！ 次の大時計へ（" + goals + "/3）", 1);
			}
		}
	}

	private void tickHeist() {
		tickZone();
		if (sealing < 0) return;
		int left = sealAt - age;
		if (left > 0) {
			if (left % 200 == 0 || left == 100) telopAll("封鎖まで あと" + left / 20 + "秒", 2);
			if (left % 20 == 0) sound(vec(plan.targets.get(sealing).focus), SoundEvents.PISTON_EXTEND, 0.7f);
			return;
		}
		int t = sealing;
		sealing = -1;
		sealed[t] = true;
		if (prizes[t] != null) prizes[t].discard();
		set(plan.targets.get(t).focus, Mat.IRON);
		sound(vec(plan.targets.get(t).focus), SoundEvents.ANVIL_LAND, 0.6f);
		telopAll("密書が1つ封じられた…", 2);
		heistDone();
	}

	/** 盗むか封じられるかで全部片づいたら、1つでも盗めていれば脱出へ。 */
	private void heistDone() {
		int done = 0;
		for (int t = 0; t < 3; t++) if (taken[t] || sealed[t]) done++;
		if (done < 3) return;
		if (goals > 0) {
			escape();
		} else {
			telopAll("密書は全部封じられた…", 2);
			pendingEnd = false;
		}
	}

	// ===== 密書庫の仕掛け =====

	/** 仕掛けに引っかかった。続けて鳴らないよう3秒あける。 */
	private void trip(ServerPlayer p, String text) {
		Member m = members.get(p.getUUID());
		if (m == null || age - m.lastTrap < 60) return;
		m.lastTrap = age;
		m.spotted++;
		spottedTotal++;
		raiseAlarm(p.position());
		telop(p, text, 2);
	}

	private void tickTraps() {
		for (MansionPlan.Room m : plan.rooms) if (m.kind == RoomKind.VAULT_GLOW) glowFloor(m);
		boolean ringing = false;
		for (ServerPlayer p : activePlayers()) {
			int room = roomOf(p.position());
			if (room < 0 || stoppedNow(room)) continue;
			switch (plan.rooms.get(room).kind) {
				case VAULT_BEAM -> {
					if (machines.touchesBeam(p, room)) trip(p, "光の糸に触れた！");
				}
				case VAULT_BLADE -> {
					Vec3 push = machines.touchesBlade(p, room);
					if (push != null && age - members.get(p.getUUID()).lastTrap >= 15) {
						members.get(p.getUUID()).lastTrap = age;
						p.hurtServer(level, level.damageSources().generic(), 4f * (float) amaguri.karakuri.Loadout.stat(p, amaguri.karakuri.Stat.DAMAGE_TAKEN));
						p.setDeltaMovement(push);
						p.hurtMarked = true;
						sound(p.position(), SoundEvents.GRINDSTONE_USE, 1.6f);
						suspicious();
					}
				}
				case VAULT_GLOW -> {
					if (p.onGround() && under(p) == Mat.GLOW) trip(p, "光る床を踏んだ！");
				}
				case VAULT_BELL -> {
					// 絨毯の上は静か。板の上は足音ぶんだけ鈴が揺れる
					Mat floor = under(p);
					if (!p.onGround() || floor != Mat.SPRUCE && floor != Mat.BEAM_LIGHT || onCarpet(p)) continue;
					double noise = MoveInit.noiseRadius(p);
					if (noise < 3) continue;
					ringing = true;
					double before = bellGauge;
					bellGauge += noise / 6;
					if (age % 6 == 0) level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 0.8f + (float) (bellGauge / MissionRules.BELL_LIMIT));
					if (before < MissionRules.BELL_LIMIT / 2.0 && bellGauge >= MissionRules.BELL_LIMIT / 2.0) telop(p, "鈴が揺れている…静かに！", 2);
					if (bellGauge < MissionRules.BELL_LIMIT) continue;
					bellGauge = 0;
					trip(p, "眠っていた人形が起きた！");
					MansionPlan.Room m = plan.rooms.get(room);
					for (int i = 0; i < 2 && guards.size() < MissionRules.MAX_GUARDS; i++) {
						List<Vec3> route = route(m, i + 1);
						spawnGuard(route.get(0), route);
					}
				}
				default -> {
				}
			}
		}
		if (!ringing) bellGauge = Math.max(0, bellGauge - 0.5);
	}

	/** 足の下の床（絨毯は無視）。 */
	private Mat under(ServerPlayer p) {
		BlockPos b = BlockPos.containing(p.getX(), p.getY() - 0.1, p.getZ());
		int x = b.getX() - originX, y = b.getY() - MansionBuilder.BASE_Y;
		Mat m = plan.grid.get(x, y, b.getZ());
		if (m == Mat.GLOW || m == Mat.GLOW_OFF) return level.getBlockState(b).is(Blocks.SEA_LANTERN) ? Mat.GLOW : Mat.GLOW_OFF;
		return m;
	}

	private boolean onCarpet(ServerPlayer p) {
		return plan.grid.get((int) Math.floor(p.getX()) - originX, (int) Math.floor(p.getY() + 0.05) - MansionBuilder.BASE_Y, (int) Math.floor(p.getZ())) == Mat.RED_CARPET;
	}

	private int glowPhase = -1;

	/** 影踏みの床。2組が交互に光り、変わる1秒前に橙色で知らせる。 */
	private void glowFloor(MansionPlan.Room m) {
		int next = stoppedNow(m.index) ? 9 : MissionRules.glowPhase(age);
		if (next == glowPhase) return;
		glowPhase = next;
		int y = m.layer * MansionPlan.CELL;
		for (int z = m.cz * 8; z < (m.cz + m.d()) * 8; z++) for (int x = m.cx * 8; x < (m.cx + m.w()) * 8; x++) {
			Mat first = plan.grid.get(x, y, z);
			if (first != Mat.GLOW && first != Mat.GLOW_OFF) continue;
			set(new Spot(x, y, z), MissionRules.glow(next, first == Mat.GLOW));
		}
	}

	private void tickBoss() {
		if (bossOpen) {
			tickDuel();
			return;
		}
		for (int k = 0; k < 2; k++) {
			if (taken[k]) continue;
			Vec3 center = vec(plan.targets.get(k).focus);
			for (ServerPlayer p : activePlayers()) {
				if (!near(p.position(), center, 1.8)) continue;
				taken[k] = true;
				goals++;
				if (prizes[k] != null) prizes[k].discard();
				telopAll("鍵を手に入れた（" + goals + "/2）", 1);
				sound(p.position(), SoundEvents.EXPERIENCE_ORB_PICKUP, 1f);
				break;
			}
		}
		if (goals < 2) return;
		bossOpen = true;
		bossDoor(false);
		telopAll("親方の間が開いた！", 2);
		for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.IRON_DOOR_OPEN, 0.5f);
	}

	private void bossDoor(boolean shut) {
		for (Spot s : plan.bossDoor) {
			level.setBlock(pos(s), shut ? MansionBuilder.state(plan.grid, s.x(), s.y(), s.z()) : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** 親方の間の扉から depth 奥、横に side ずれた床。 */
	private Vec3 insideBoss(double depth, double side) {
		double x = 0, z = 0, y = Double.MAX_VALUE;
		for (Spot s : plan.bossDoor) {
			Vec3 v = vec(s);
			x += v.x / plan.bossDoor.size();
			z += v.z / plan.bossDoor.size();
			y = Math.min(y, v.y);
		}
		Vec3 f = vec(plan.boss.focus);
		boolean alongX = Math.abs(f.x - x) > Math.abs(f.z - z);
		double d = Math.signum(alongX ? f.x - x : f.z - z) * depth;
		return alongX ? new Vec3(x + d, y, z + side) : new Vec3(x + side, y, z + d);
	}

	private net.minecraft.world.phys.AABB bossArea() {
		MansionPlan.Room m = plan.boss;
		double c = MansionPlan.CELL, x = originX + m.cx * c, y = MansionBuilder.BASE_Y + m.layer * c, z = m.cz * c;
		return new net.minecraft.world.phys.AABB(x, y, z, x + m.w() * c, y + m.kind.h * c, z + m.d() * c);
	}

	/** 扉が開いてから倒すまで。踏み込むと扉が閉まって登場のムービー、崩れ終わると扉が開く。 */
	private void tickDuel() {
		List<ServerPlayer> here = activePlayers();
		Vec3 center = vec(plan.boss.focus);
		if (bossGuard == null) {
			// 近くまで来てから出す（遠いと読み込まれていない）
			if (here.stream().noneMatch(p -> p.position().distanceTo(center) < 60)) return;
			bossGuard = enlist(BossInit.spawn(level, stage, center, bossArea(), Math.max(1, members.size())));
			BossInit.faceTo(bossGuard, insideBoss(0, 0));
			return;
		}
		if (bossGuard.isRemoved()) {
			if (bossGuard.getHealth() <= 0) {
				duel = false;
				goals = 3;
				bossDoor(false);
				escape();
			} else if (here.stream().anyMatch(p -> p.position().distanceTo(center) < 60)) {
				bossGuard = enlist(BossInit.again(bossGuard));
			}
			return;
		}
		if (duel || bossGuard.isDeadOrDying()) {
			// 何かの拍子に間の外へ出た人を戻す
			if (duel && age % 20 == 0) for (ServerPlayer p : here) if (roomOf(p.position()) != plan.boss.index) toBoss(p, 0);
			return;
		}
		Vec3 gate = insideBoss(0, 0);
		if (here.stream().noneMatch(p -> roomOf(p.position()) == plan.boss.index && p.position().subtract(gate).horizontalDistance() > 3.5)) return;
		duel = true;
		ringing = false;
		stopRunner();
		alert = Alert.CALM;
		// 間に入り込んだ人形は片付ける
		net.minecraft.world.phys.AABB area = bossArea();
		for (Mob g : List.copyOf(guards)) if (g != bossGuard && area.contains(g.position())) {
			guards.remove(g);
			g.discard();
		}
		int i = 0;
		for (ServerPlayer p : here) {
			if (roomOf(p.position()) != plan.boss.index || p.position().subtract(gate).horizontalDistance() < 3) toBoss(p, i);
			i++;
		}
		bossDoor(true);
		sound(gate, SoundEvents.IRON_DOOR_CLOSE, 0.5f);
		List<ServerPlayer> all = new ArrayList<>();
		for (UUID id : members.keySet()) {
			ServerPlayer p = player(id);
			if (p != null && p.isAlive() && p.level() == level) all.add(p);
		}
		BossInit.intro(bossGuard, all);
	}

	/** 親方の間の入口の内側へ。i は並び順。 */
	private void toBoss(ServerPlayer p, int i) {
		Vec3 v = insideBoss(4.5, (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 1.3), f = vec(plan.boss.focus);
		p.stopRiding();
		p.teleportTo(level, v.x, v.y, v.z, Set.of(), (float) Math.toDegrees(Math.atan2(v.x - f.x, f.z - v.z)), 0f, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		Member m = members.get(p.getUUID());
		if (m != null) m.safe = v;
	}

	// ===== 表示 =====

	private void sync() {
		int progress = goals, total = goalTotal, seconds = -1;
		String objective = type.goal;
		Vec3 marker = null;
		if (phase == Phase.ESCAPE) {
			objective = "玄関へ脱出しろ";
			marker = exitPoint();
			seconds = (MissionRules.ESCAPE_TICKS - (age - escapeAge)) / 20;
		} else {
			switch (type) {
				case SWEEP -> {
					total = sweep.total();
					progress = sweep.done();
					objective = sweep.objective();
					marker = sweep.marker();
				}
				case WIND -> {
					Vec3 clock = vec(plan.targets.get(goals).focus).add(0, 2, 0);
					if (defending) {
						objective = "大時計を守れ（耐久 " + clockHp + "）";
						marker = clock;
						seconds = Math.max(0, (defendEnd - age) / 20);
					} else if (carrier != null) {
						objective = "ぜんまいを大時計へ運べ";
						marker = clock;
					} else {
						objective = "ぜんまいを拾え";
						marker = springPos;
					}
				}
				case HEIST -> {
					objective = sealing >= 0 ? "封鎖が進んでいる！ 急いで奪え" : "密書を奪え";
					if (sealing >= 0) {
						marker = vec(plan.targets.get(sealing).focus).add(0, 1, 0);
						seconds = Math.max(0, (sealAt - age) / 20);
					}
					for (int t = 0; t < 3 && marker == null; t++) if (!taken[t] && !sealed[t]) marker = vec(plan.targets.get(t).focus).add(0, 1, 0);
				}
				case BOSS -> {
					if (bossOpen && !duel) {
						objective = "親方の間へ踏み込め";
						progress = 0;
						total = 1;
						marker = insideBoss(5, 0);
					} else if (duel) {
						objective = "親方を止めろ";
						progress = 0;
						total = 1;
						marker = bossGuard.position();
					} else {
						objective = "鍵を集めろ";
						total = 2;
						for (int k = 0; k < 2 && marker == null; k++) if (!taken[k]) marker = vec(plan.targets.get(k).focus).add(0, 1, 0);
					}
				}
			}
		}
		if (ringing && sealing < 0) {
			objective = "半鐘を錠で止めろ！ 増援が続く";
			seconds = -1;
		} else if (seconds < 0 && alert == Alert.ALARM) seconds = Math.max(0, (alertEnd - age) / 20);
		for (UUID id : members.keySet()) {
			ServerPlayer p = player(id);
			if (p == null) continue;
			Vec3 to = marker;
			if (ringing && sealing < 0) {
				Vec3 bell = nearestBell(p.position());
				if (bell != null) to = bell.add(0, 1, 0);
			}
			ServerPlayNetworking.send(p, new MissionSyncPayload(true, type.ordinal(), alert.ordinal(), progress, total, seconds, objective,
				to != null, to == null ? 0f : (float) to.x, to == null ? 0f : (float) to.y, to == null ? 0f : (float) to.z,
				sealing >= 0 ? 2 : zoneOf(p.position()) >= 0 ? 1 : 0));
		}
	}

	// ===== 終了 =====

	/** 仕事を途中でやめる（結果なし）。 */
	void abort() {
		if (phase == Phase.OVER) return;
		close();
	}

	private void end(boolean success) {
		if (phase == Phase.OVER) return;
		if (phase != Phase.BUILD) {
			Member worst = null;
			for (Member m : members.values()) if (m.spotted > 0 && (worst == null || m.spotted > worst.spotted)) worst = m;
			String blunder = worst == null ? "一番やらかした人: なし" : "一番やらかした人: " + worst.name + "（見つかった" + worst.spotted + "回）";
			for (UUID id : members.keySet()) {
				ServerPlayer p = player(id);
				if (p == null) continue;
				// 密書奪取は盗めた個数ぶん。隠し箱などの分は後から足す
				int oil = success ? MissionRules.oil(type == MissionType.HEIST ? goals : goalTotal, Loadout.stat(p, Stat.TREASURE_VALUE)) + bonusOil : 0;
				ServerPlayNetworking.send(p, new ResultPayload(success, type.ordinal(),
					List.of("止めた数", "見つかった回数", "倒れた回数", "稼いだ油"),
					List.of(stopped + (sweep == null ? 0 : sweep.done()) + "体", spottedTotal + "回", downsTotal + "回", Integer.toString(oil)), blunder));
				telop(p, success ? "仕事成功！" : "仕事失敗…", success ? 1 : 2);
				if (success) {
					Stage opened = amaguri.karakuri.Progress.clear(p, stage, type);
					if (opened != null) telop(p, "新しい舞台が開いた ― " + opened.jaName, 1);
					KEvents.drops.addOil(p, oil);
					KEvents.drops.addPower(p, 1);
					Member own = members.get(p.getUUID());
					int found = own == null ? 0 : own.gears;
					// 密書の歯車は成功した時だけまとめて渡す（途中でやめて稼げないように）
					for (int i = 0; i < (type == MissionType.HEIST ? goals : 0) + bonusGears + found; i++) KEvents.drops.giveRandom(p);
					if (type == MissionType.BOSS) {
						// 親方を倒したほうび。暴れ歯車を必ず1個
						var wild = KEvents.drops.giveWild(p);
						p.sendSystemMessage(net.minecraft.network.chat.Component.literal("親方の体から、暴れ歯車「" + wild.jaName + "」が転がり出た"));
					}
					KEvents.drops.offerChoice(p);
				}
			}
		}
		close();
	}

	private void close() {
		boolean built = phase != Phase.BUILD;
		phase = Phase.OVER;
		for (UUID id : members.keySet()) {
			ServerPlayer p = player(id);
			if (p == null) continue;
			ServerPlayNetworking.send(p, MissionInit.idle());
			if (built && p.isAlive() && p.level() == level) HideoutInit.toShip(p);
		}
		members.clear();
		if (sweep != null) sweep.close();
		sweep(server, level);
		guards.clear();
		Vents.clear();
	}
}
