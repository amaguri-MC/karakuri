package amaguri.karakuri.mission;

import amaguri.karakuri.Alert;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.MissionType;
import amaguri.karakuri.Stat;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.hideout.HideoutInit;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 進行中の仕事（同時に1つ）。サーバースレッド専用。 */
final class Job {
	private static final String PROP_TAG = "karakuri_prop";

	private enum Phase { BUILD, RUN, ESCAPE, OVER }

	private static final class Member {
		String name;
		/** 復活する age。倒れていなければ -1。 */
		int reviveAt = -1;
		boolean out;
		int spotted;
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
	private final MansionPlan plan;
	private final MansionPlan.Mat[] blueprint;
	private final MansionBuilder builder;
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

	private int goals;
	private int goalTotal;
	// 大掃除
	private int sweepWave;
	// 時計まわし
	private Vec3 springPos;
	private UUID carrier;
	private boolean defending;
	private int defendEnd;
	private int clockHp;
	private int pickupAfter;
	private ItemEntity springItem;
	// お宝・鍵
	private final boolean[] taken = new boolean[3];
	private final boolean[] opened = new boolean[3];
	private final boolean[][] levers = new boolean[3][2];
	private final ItemEntity[] prizes = new ItemEntity[3];
	// 親方
	private Mob bossGuard;

	Job(MinecraftServer server, ServerLevel level, MissionType type, List<ServerPlayer> joiners) {
		this.server = server;
		this.level = level;
		this.type = type;
		this.plan = new MansionPlan(random.nextLong(), type);
		this.blueprint = plan.blueprint();
		MissionState state = MissionState.get(server);
		if (state.forced() >= 0) MansionBuilder.force(level, state.forced(), false);
		this.slot = state.nextSlot();
		this.originX = slot * MansionBuilder.SPACING;
		state.setForced(slot);
		MansionBuilder.force(level, slot, true);
		this.builder = new MansionBuilder(blueprint, originX);
		for (ServerPlayer p : joiners) {
			Member m = new Member();
			m.name = p.getName().getString();
			members.put(p.getUUID(), m);
			telop(p, type.jaName + "：屋敷を準備中…", 0);
		}
	}

	boolean isMember(UUID id) {
		return members.containsKey(id);
	}

	boolean playing(UUID id) {
		return (phase == Phase.RUN || phase == Phase.ESCAPE) && members.containsKey(id);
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
			if (e instanceof GuardEntity) {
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

	private BlockPos pos(MansionPlan.Spot s) {
		return new BlockPos(originX + s.x(), MansionBuilder.BASE_Y + s.y(), s.z());
	}

	/** ブロックの中央の足元。 */
	private Vec3 vec(MansionPlan.Spot s) {
		return new Vec3(originX + s.x() + 0.5, MansionBuilder.BASE_Y + s.y(), s.z() + 0.5);
	}

	private Vec3 entranceSpawn() {
		return vec(MansionPlan.at(plan.entrance, 7, 1, 4));
	}

	private Vec3 exitPoint() {
		return vec(MansionPlan.at(plan.entrance, 7, 1, 7)).add(0.5, 0, 0.5);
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
		p.teleportTo(level, v.x, v.y, v.z, Set.of(), 0f, 0f, true);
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

	private Mob spawnGuard(Vec3 at, boolean boss, List<Vec3> patrol) {
		Mob g = Guards.spawn(level, at, boss, patrol);
		if (g != null) guards.add(g);
		return g;
	}

	/** 玄関と（必要なら）親方の間以外の部屋に配る。 */
	private void spawnPatrol(int count) {
		List<Integer> cells = new ArrayList<>(plan.rooms.keySet());
		cells.remove(Integer.valueOf(plan.entrance));
		if (type == MissionType.BOSS) cells.remove(Integer.valueOf(plan.boss));
		java.util.Collections.shuffle(cells, random);
		for (int i = 0; i < count; i++) {
			int cell = cells.get(i % cells.size());
			List<Vec3> route = new ArrayList<>();
			for (MansionPlan.Spot s : MansionPlan.patrolPoints(cell)) route.add(vec(s));
			java.util.Collections.rotate(route, i);
			spawnGuard(route.get(0), false, route);
		}
	}

	void guardDown(ServerPlayer killer) {
		if (killer != null && playing(killer.getUUID()) && random.nextInt(10) == 0) KEvents.drops.giveRandom(killer);
	}

	void spotted(ServerPlayer p) {
		if (!playing(p.getUUID())) return;
		Member m = members.get(p.getUUID());
		if (!m.active()) return;
		if (alert != Alert.ALARM || age - m.lastSpot > 200) {
			m.spotted++;
			spottedTotal++;
		}
		m.lastSpot = age;
		raiseAlarm();
	}

	/** 見られ続けている間は警報を延ばす（見つかった回数は増やさない）。 */
	void stillSeen(ServerPlayer p) {
		if (!playing(p.getUUID()) || !members.get(p.getUUID()).active()) return;
		if (alert == Alert.ALARM) alertEnd = Math.max(alertEnd, age + 100);
		else raiseAlarm();
	}

	private void raiseAlarm() {
		double min = 1;
		for (ServerPlayer p : activePlayers()) min = Math.min(min, Loadout.stat(p, Stat.ESCAPE_TIME));
		if (alert != Alert.ALARM) {
			telopAll("見つかった！", 2);
			sound(entranceSpawn(), SoundEvents.BELL_BLOCK, 1.2f);
			for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.BELL_BLOCK, 1.2f);
		}
		alert = Alert.ALARM;
		alertEnd = age + MissionRules.alarmTicks(min);
	}

	void suspicious() {
		if (phase == Phase.BUILD || alert == Alert.ALARM) return;
		alert = Alert.SEARCH;
		alertEnd = age + MissionRules.SEARCH_TICKS;
	}

	// ===== 右クリック =====

	/** スイッチを入れる。 */
	void pull(ServerPlayer p, BlockPos at) {
		if (!playing(p.getUUID()) || !members.get(p.getUUID()).active() || type != MissionType.HEIST) return;
		for (int t = 0; t < 3; t++) {
			if (!plan.switchTrap[t]) continue;
			for (int i = 0; i < 2; i++) {
				if (!pos(MansionPlan.lever(plan.targets.get(t), i)).equals(at) || levers[t][i]) continue;
				levers[t][i] = true;
				BlockState s = level.getBlockState(at);
				if (s.is(Blocks.LEVER)) level.setBlock(at, s.setValue(LeverBlock.POWERED, true), 3);
				sound(p.position(), SoundEvents.LEVER_CLICK, 1f);
				telop(p, "スイッチを入れた", 0);
			}
		}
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
			if (builder.step(level)) begin();
			return phase == Phase.OVER;
		}
		tickMembers();
		if (members.isEmpty()) {
			end(false);
			return true;
		}
		tickGuards();
		tickAlert();
		if (phase == Phase.RUN) {
			switch (type) {
				case SWEEP -> tickSweep();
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
		if (age - startAge >= MissionRules.LIMIT_TICKS) {
			if (phase != Phase.ESCAPE) telopAll("時間切れ", 2);
			end(phase == Phase.ESCAPE);
			return true;
		}
		if (age % 10 == 0) sync();
		return false;
	}

	private void begin() {
		// 準備中に帰った人は外す
		members.keySet().removeIf(id -> player(id) == null || !player(id).isAlive() || !HideoutInit.isStashed(player(id)));
		if (members.isEmpty()) {
			end(false);
			return;
		}
		phase = Phase.RUN;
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
			telop(p, type.goal, 0);
		}
		switch (type) {
			case SWEEP -> {
				goalTotal = 2;
				spawnPatrol(MissionRules.sweepTotal(players) / 2);
				sweepWave = 1;
			}
			case WIND -> {
				goalTotal = 3;
				spawnPatrol(2 + players);
				springPos = vec(MansionPlan.center(plan.spring));
				springItem = prop(springPos, Items.CLOCK);
			}
			case HEIST -> {
				goalTotal = 3;
				spawnPatrol(3 + players * 2);
				for (int t = 0; t < 3; t++) prizes[t] = prop(vec(MansionPlan.center(plan.targets.get(t))).add(0, 1.1, 0), Items.EMERALD);
			}
			case BOSS -> {
				goalTotal = 3;
				spawnPatrol(3 + players * 2);
				for (int k = 0; k < 2; k++) prizes[k] = prop(vec(MansionPlan.center(plan.targets.get(k))).add(0, 1.1, 0), Items.TRIPWIRE_HOOK);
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
				telop(p, "復活！", 0);
			}
			if (!m.active()) continue;
			if (p.getY() < MansionBuilder.BASE_Y - 8) toEntrance(p);
			else if (p.onGround() && p.getY() >= MansionBuilder.BASE_Y + 0.9) m.safe = p.position();
		}
	}

	private void tickGuards() {
		for (var it = guards.iterator(); it.hasNext();) {
			Mob g = it.next();
			if (g.isAlive() && g.getY() < MansionBuilder.BASE_Y - 8) g.discard();
			if (!g.isAlive()) {
				stopped++;
				it.remove();
			}
		}
	}

	private void tickAlert() {
		if (alert == Alert.CALM || age < alertEnd) return;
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

	private void tickSweep() {
		if (!guards.isEmpty()) return;
		goals = sweepWave;
		if (sweepWave == 1) {
			sweepWave = 2;
			int total = MissionRules.sweepTotal(players);
			spawnPatrol(total - total / 2);
			telopAll("第2波！", 2);
		} else {
			escape();
		}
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
		MansionPlan.Spot clockSpot = MansionPlan.center(plan.targets.get(goals));
		Vec3 clock = vec(clockSpot);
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
		int cell = plan.targets.get(goals);
		int elapsed = MissionRules.DEFEND_TICKS - (defendEnd - age);
		if (elapsed % 100 == 1) {
			List<Vec3> around = List.of(vec(MansionPlan.at(cell, 7, 1, 6)), vec(MansionPlan.at(cell, 8, 1, 7)),
				vec(MansionPlan.at(cell, 7, 1, 8)), vec(MansionPlan.at(cell, 6, 1, 7)));
			List<Integer> from = plan.linked(cell);
			from.remove(Integer.valueOf(plan.entrance));
			if (from.isEmpty()) from = List.of(cell);
			int wave = 2 + players / 2;
			for (int i = 0; i < wave && guards.size() < MissionRules.MAX_GUARDS; i++) {
				int room = from.get(random.nextInt(from.size()));
				List<MansionPlan.Spot> points = MansionPlan.patrolPoints(room);
				int k = random.nextInt(around.size());
				spawnGuard(vec(points.get(random.nextInt(points.size()))), false, List.of(around.get(k), around.get((k + 1) % around.size())));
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
				springPos = vec(MansionPlan.at(cell, 7, 1, 9));
				springItem = prop(springPos, Items.CLOCK);
				pickupAfter = age + 20;
				telopAll("巻き終わった！ 次の大時計へ（" + goals + "/3）", 1);
			}
		}
	}

	private void tickHeist() {
		List<ServerPlayer> here = activePlayers();
		for (int t = 0; t < 3; t++) {
			if (taken[t]) continue;
			int cell = plan.targets.get(t);
			Vec3 center = vec(MansionPlan.center(cell));
			if (plan.switchTrap[t] && !opened[t]) {
				int on = (levers[t][0] ? 1 : 0) + (levers[t][1] ? 1 : 0);
				int present = (int) members.values().stream().filter(m -> !m.out).count();
				if (on < MissionRules.switchesNeeded(present)) continue;
				opened[t] = true;
				for (int x = 6; x <= 8; x++) for (int z = 6; z <= 8; z++) {
					if (x == 7 && z == 7) continue;
					for (int y = 1; y <= 2; y++) level.setBlock(pos(MansionPlan.at(cell, x, y, z)), Blocks.AIR.defaultBlockState(), 3);
				}
				telopAll("檻が開いた！", 1);
				sound(center, SoundEvents.IRON_DOOR_OPEN, 1f);
			}
			if (!plan.switchTrap[t]) trap(here, cell);
			for (ServerPlayer p : here) {
				if (!near(p.position(), center, 1.8)) continue;
				taken[t] = true;
				goals++;
				if (prizes[t] != null) prizes[t].discard();
				telopAll("お宝を盗んだ！（" + goals + "/3）", 1);
				sound(p.position(), SoundEvents.EXPERIENCE_ORB_PICKUP, 1f);
				break;
			}
		}
		if (goals >= 3) escape();
	}

	/** 光る床を踏むと警報。 */
	private void trap(List<ServerPlayer> here, int cell) {
		for (ServerPlayer p : here) {
			Member m = members.get(p.getUUID());
			if (!p.onGround() || age - m.lastTrap < 60) continue;
			BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.05, p.getZ());
			if (under.getY() != MansionBuilder.BASE_Y) continue;
			int x = under.getX() - originX, z = under.getZ();
			MansionPlan.Spot o = MansionPlan.at(cell, 0, 0, 0);
			if (x < o.x() || x >= o.x() + MansionPlan.ROOM || z < o.z() || z >= o.z() + MansionPlan.ROOM) continue;
			if (MansionPlan.get(blueprint, x, 0, z) != MansionPlan.Mat.GLOW) continue;
			m.lastTrap = age;
			m.spotted++;
			spottedTotal++;
			raiseAlarm();
			telop(p, "光る床を踏んだ！", 2);
		}
	}

	private void tickBoss() {
		if (bossGuard != null) {
			if (!bossGuard.isAlive()) {
				goals = 3;
				escape();
			}
			return;
		}
		for (int k = 0; k < 2; k++) {
			if (taken[k]) continue;
			Vec3 center = vec(MansionPlan.center(plan.targets.get(k)));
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
		for (MansionPlan.Spot s : MansionPlan.doorway(plan.boss, plan.linked(plan.boss).get(0)))
			level.setBlock(pos(s), Blocks.AIR.defaultBlockState(), 3);
		List<Vec3> route = new ArrayList<>();
		for (MansionPlan.Spot s : MansionPlan.patrolPoints(plan.boss)) route.add(vec(s));
		bossGuard = spawnGuard(vec(MansionPlan.center(plan.boss)), true, route);
		telopAll("親方の間が開いた！", 2);
		for (ServerPlayer p : activePlayers()) sound(p.position(), SoundEvents.IRON_DOOR_OPEN, 0.5f);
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
					total = MissionRules.sweepTotal(players);
					int done = sweepWave == 1 ? total / 2 - guards.size() : total - guards.size();
					progress = Math.max(0, done);
					objective = "人形を止めろ（第" + sweepWave + "波）";
					if (!guards.isEmpty() && guards.size() <= 3) marker = guards.get(0).position();
				}
				case WIND -> {
					Vec3 clock = vec(MansionPlan.center(plan.targets.get(goals))).add(0, 2, 0);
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
					objective = "お宝を盗め";
					for (int t = 0; t < 3 && marker == null; t++) if (!taken[t]) marker = vec(MansionPlan.center(plan.targets.get(t))).add(0, 1, 0);
				}
				case BOSS -> {
					if (bossGuard != null) {
						objective = "親方を止めろ";
						progress = 0;
						total = 1;
						marker = bossGuard.position();
					} else {
						objective = "鍵を集めろ";
						total = 2;
						for (int k = 0; k < 2 && marker == null; k++) if (!taken[k]) marker = vec(MansionPlan.center(plan.targets.get(k))).add(0, 1, 0);
					}
				}
			}
		}
		if (seconds < 0 && alert == Alert.ALARM) seconds = Math.max(0, (alertEnd - age) / 20);
		MissionSyncPayload payload = new MissionSyncPayload(true, type.ordinal(), alert.ordinal(), progress, total, seconds, objective,
			marker != null, marker == null ? 0f : (float) marker.x, marker == null ? 0f : (float) marker.y, marker == null ? 0f : (float) marker.z);
		for (UUID id : members.keySet()) {
			ServerPlayer p = player(id);
			if (p != null) ServerPlayNetworking.send(p, payload);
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
				int oil = success ? MissionRules.oil(goalTotal, Loadout.stat(p, Stat.TREASURE_VALUE)) : 0;
				ServerPlayNetworking.send(p, new ResultPayload(success, type.ordinal(),
					List.of("止めた数", "見つかった回数", "倒れた回数", "稼いだ油"),
					List.of(stopped + "体", spottedTotal + "回", downsTotal + "回", Integer.toString(oil)), blunder));
				telop(p, success ? "仕事成功！" : "仕事失敗…", success ? 1 : 2);
				if (success) {
					KEvents.drops.addOil(p, oil);
					KEvents.drops.addPower(p, 1);
					// お宝の歯車は成功した時だけまとめて渡す（途中でやめて稼げないように）
					if (type == MissionType.HEIST) for (int i = 0; i < 3; i++) KEvents.drops.giveRandom(p);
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
		sweep(server, level);
		guards.clear();
		MansionBuilder.force(level, slot, false);
		MissionState.get(server).setForced(-1);
	}
}
