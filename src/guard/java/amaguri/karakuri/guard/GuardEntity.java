package amaguri.karakuri.guard;

import amaguri.karakuri.Alert;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.outfit.OutfitInit;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** からくり人形（親方も同じ型）。AI は goal を使わず customServerAiStep にまとめる。 */
public class GuardEntity extends PathfinderMob {
	public static final int CALM = 0;
	public static final int SUSPICIOUS = 1;
	public static final int SPOTTED = 2;
	public static final int STOMP_WINDUP = 20;
	private static final int STOMP_INTERVAL = 200;
	private static final double PATROL_SPEED = 0.65;
	private static final double SEARCH_SPEED = 0.8;
	private static final double CHASE_SPEED = 1.0;

	private static final EntityDataAccessor<Integer> DATA_MOOD = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
	/** 発見ゲージ 0〜20。 */
	private static final EntityDataAccessor<Integer> DATA_GAUGE = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_BOSS = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_STOMP = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
	/** 攻撃の予備動作の残り tick。 */
	private static final EntityDataAccessor<Integer> DATA_WINDUP = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);

	private static final ResourceKey<DamageType> PUPPET = ResourceKey.create(Registries.DAMAGE_TYPE, Karakuri.id("puppet"));

	/** 直近に怪しまれた場所（捜索中の人形が向かう）。サーバースレッド専用。 */
	private static final Map<ServerLevel, Vec3> LAST_SUSPICIOUS = new WeakHashMap<>();

	private final List<Vec3> patrol = new ArrayList<>();
	private Vec3 home;
	private int patrolIndex;
	private int waitTicks;

	private final Map<UUID, Double> gauges = new HashMap<>();
	/** 完全発見した相手（ゲージが0に戻ると忘れる）。 */
	private final Set<UUID> known = new HashSet<>();
	private UUID chasing;
	private Vec3 lastSeen;
	private int unseenTicks;
	private Vec3 investigate;
	private int investigateTicks;

	private int age;
	private int suspiciousCooldown;
	private int attackCooldown;
	/** 振りかぶっている相手。 */
	private ServerPlayer windupTarget;
	private int stompTimer;
	private int stompWindup;
	private boolean downReported;
	/** ねむり針で鈍っている残り tick。 */
	private int drowsyTicks;
	/** 静かな一撃を受けている最中。 */
	private boolean quietHit;

	public GuardEntity(EntityType<? extends GuardEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 40)
			.add(Attributes.ATTACK_DAMAGE, 4)
			.add(Attributes.MOVEMENT_SPEED, 0.32)
			.add(Attributes.FOLLOW_RANGE, 48)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0)
			.add(Attributes.SCALE, 1);
	}

	static void clearShared() {
		LAST_SUSPICIOUS.clear();
	}

	void setup(ServerLevel level, Vec3 pos, boolean boss, List<Vec3> route) {
		home = pos;
		patrol.clear();
		patrol.addAll(route);
		setPersistenceRequired();
		if (boss) {
			entityData.set(DATA_BOSS, true);
			int players = 0;
			for (ServerPlayer p : level.players()) {
				if (!p.isSpectator() && p.position().distanceToSqr(pos) <= 64 * 64) players++;
			}
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(GuardLogic.bossHealth(players));
			getAttribute(Attributes.SCALE).setBaseValue(1.8);
			getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
			refreshDimensions();
			setHealth(getMaxHealth());
		}
	}

	public boolean isBoss() {
		return entityData.get(DATA_BOSS);
	}

	/** CALM / SUSPICIOUS / SPOTTED。 */
	public int mood() {
		return entityData.get(DATA_MOOD);
	}

	/** 発見ゲージ 0〜1。 */
	public float gauge() {
		return entityData.get(DATA_GAUGE) / 20f;
	}

	public boolean stomping() {
		return entityData.get(DATA_STOMP);
	}

	/** 予備動作の残り tick。0 なら構えていない。 */
	public int windup() {
		return entityData.get(DATA_WINDUP);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MOOD, CALM);
		builder.define(DATA_GAUGE, 0);
		builder.define(DATA_BOSS, false);
		builder.define(DATA_STOMP, false);
		builder.define(DATA_WINDUP, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
	}

	@Override
	public boolean removeWhenFarAway(double distanceSqr) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("karakuri_boss", isBoss());
		out.store("karakuri_patrol", Vec3.CODEC.listOf(), patrol);
		if (home != null) out.store("karakuri_home", Vec3.CODEC, home);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(DATA_BOSS, in.getBooleanOr("karakuri_boss", false));
		patrol.clear();
		patrol.addAll(in.read("karakuri_patrol", Vec3.CODEC.listOf()).orElse(List.of()));
		home = in.read("karakuri_home", Vec3.CODEC).orElse(null);
	}

	/** 大きな音を聞いた。 */
	public void hear(Vec3 pos) {
		if (!(level() instanceof ServerLevel level)) return;
		look(pos, 120);
		suspect(level, pos);
	}

	@Override
	public void move(MoverType type, Vec3 delta) {
		super.move(type, level().isClientSide() ? delta : OutfitInit.restrict(this, delta));
	}

	/** ねむり針。しばらく速さが30%になる。 */
	public void drowse(int ticks) {
		drowsyTicks = Math.max(drowsyTicks, ticks);
	}

	/** 撃った相手を見つけない攻撃（ねむり針・よび鈴）。すでに発見中なら通常どおり。 */
	public void hurtQuietly(ServerLevel level, DamageSource source, float amount) {
		quietHit = true;
		try {
			hurtServer(level, source, amount);
		} finally {
			quietHit = false;
		}
	}

	// ---- AI ----

	private static boolean eligible(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.hasDisconnected();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		age++;
		if (home == null) home = position();
		if (suspiciousCooldown > 0) suspiciousCooldown--;
		if (attackCooldown > 0) attackCooldown--;
		if (drowsyTicks > 0) drowsyTicks--;
		if (OutfitInit.bound(this)) {
			getNavigation().stop();
			entityData.set(DATA_WINDUP, 0);
			return;
		}
		if (windup() > 0) {
			windUp(level);
			return;
		}

		List<ServerPlayer> players = level.getPlayers(GuardEntity::eligible);
		Alert alert = KEvents.alerts.alertAt(level, position());
		ServerPlayer seen = perceive(level, players);
		if (age % 5 == 0) listen(level, players);
		ServerPlayer target = chooseTarget(players, alert, seen);
		Vec3 decoy = MoveInit.decoyNear(level, position(), 12);
		if (decoy == null) decoy = WeaponInit.bellNear(level, position(), 12);
		boolean slowed = drowsyTicks > 0 || MoveInit.inSlow(level, position());

		updateMood(alert, target, decoy);
		if (isBoss() && stomp(level, players, target != null)) return;

		if (decoy != null) {
			walk(decoy, CHASE_SPEED, slowed, 1.5);
			getLookControl().setLookAt(decoy.x, decoy.y + 1, decoy.z);
		} else if (target != null) {
			chase(level, target, slowed);
		} else if (chasing != null || (alert == Alert.ALARM && lastSeen != null)) {
			// 見失った（煙幕など）。最後に見た場所へ
			chasing = null;
			if (investigate == null && lastSeen != null) look(lastSeen, 100);
			lastSeen = null;
		} else if (strongestGauge() >= 0.2) {
			// 影が気になる間は立ち止まって見つめる
			getNavigation().stop();
			if (investigate != null) getLookControl().setLookAt(investigate.x, investigate.y + 1.2, investigate.z);
		} else if (investigate != null) {
			walk(investigate, SEARCH_SPEED, slowed, 1.5);
			getLookControl().setLookAt(investigate.x, investigate.y + 1.2, investigate.z);
			if (--investigateTicks <= 0) investigate = null;
		} else if (alert == Alert.SEARCH) {
			search(level, slowed);
		} else {
			patrol(slowed);
		}
	}

	/** 視界の判定とゲージ更新。いま見えている中で一番近い発見済みの相手を返す。 */
	private ServerPlayer perceive(ServerLevel level, List<ServerPlayer> players) {
		Set<UUID> present = new HashSet<>();
		ServerPlayer best = null;
		double bestDist = Double.MAX_VALUE;
		double strongest = 0;
		ServerPlayer strongestPlayer = null;
		for (ServerPlayer p : players) {
			UUID id = p.getUUID();
			present.add(id);
			Vec3 d = p.getEyePosition().subtract(getEyePosition());
			double dist = d.length();
			// 追っている相手は至近距離なら向きに関係なく見える
			boolean visible = (GuardLogic.inView(getYHeadRot(), d.x, d.y, d.z, p.isCrouching())
					|| (id.equals(chasing) && dist <= 3))
				&& !concealed(level, p)
				&& !OutfitInit.sightBlocked(level, getEyePosition(), p.getEyePosition())
				&& hasLineOfSight(p);
			double g = gauges.getOrDefault(id, 0.0);
			if (visible) {
				g = Math.min(1, g + 1 / GuardLogic.detectTicks(dist, Loadout.stat(p, Stat.DETECT_TIME)));
				if (g >= 1 && known.add(id)) spot(level, p);
				else if (known.contains(id) && (age + getId()) % 40 == 0) KEvents.guards.onStillSeen(level, p);
				if (known.contains(id) && dist < bestDist) {
					best = p;
					bestDist = dist;
				}
				if (g > strongest) {
					strongest = g;
					strongestPlayer = p;
				}
			} else {
				g = Math.max(0, g - 1.0 / 60);
			}
			if (g <= 0) {
				gauges.remove(id);
				known.remove(id);
			} else {
				gauges.put(id, g);
			}
		}
		// 切断・死亡・次元移動した相手は忘れる
		gauges.keySet().retainAll(present);
		known.retainAll(present);
		if (best == null && strongestPlayer != null && strongest >= 0.2) {
			look(strongestPlayer.position(), 100);
			suspect(level, strongestPlayer.position());
		}
		return best;
	}

	/** 煙幕か夜のとばりの中。 */
	private static boolean concealed(ServerLevel level, ServerPlayer p) {
		return MoveInit.inSmoke(level, p.position()) || OutfitInit.hidden(p);
	}

	private void listen(ServerLevel level, List<ServerPlayer> players) {
		if (chasing != null) return;
		for (ServerPlayer p : players) {
			double r = MoveInit.noiseRadius(p);
			if (r > 0 && p.position().distanceToSqr(position()) <= r * r) {
				look(p.position(), 120);
				suspect(level, p.position());
				return;
			}
		}
	}

	private void look(Vec3 pos, int ticks) {
		investigate = pos;
		investigateTicks = ticks;
	}

	private void suspect(ServerLevel level, Vec3 pos) {
		LAST_SUSPICIOUS.put(level, pos);
		if (suspiciousCooldown > 0) return;
		suspiciousCooldown = 100;
		playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0f, 0.8f);
		KEvents.guards.onSuspicious(level, pos);
	}

	private void spot(ServerLevel level, ServerPlayer p) {
		LAST_SUSPICIOUS.put(level, p.position());
		playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f, 1.6f);
		KEvents.guards.onSpotted(level, p);
	}

	private ServerPlayer chooseTarget(List<ServerPlayer> players, Alert alert, ServerPlayer seen) {
		ServerPlayer target = null;
		if (alert == Alert.ALARM) {
			double best = Double.MAX_VALUE;
			for (ServerPlayer p : players) {
				double d = p.distanceToSqr(this);
				if (d < best && !concealed((ServerLevel) level(), p)) {
					target = p;
					best = d;
				}
			}
		} else if (seen != null) {
			target = seen;
		} else if (chasing != null && unseenTicks < 100) {
			// 少しの間は見えなくても追う
			for (ServerPlayer p : players) {
				if (p.getUUID().equals(chasing) && !concealed((ServerLevel) level(), p)) target = p;
			}
		}
		if (target != null) {
			unseenTicks = seen == null ? unseenTicks + 1 : 0;
			chasing = target.getUUID();
			lastSeen = target.position();
			investigate = null;
		}
		return target;
	}

	private void updateMood(Alert alert, ServerPlayer target, Vec3 decoy) {
		int mood = target != null ? SPOTTED
			: decoy != null || investigate != null || alert != Alert.CALM || strongestGauge() >= 0.2 ? SUSPICIOUS : CALM;
		entityData.set(DATA_MOOD, mood);
		entityData.set(DATA_GAUGE, (int) Math.ceil(strongestGauge() * 20));
	}

	private double strongestGauge() {
		double max = 0;
		for (double g : gauges.values()) max = Math.max(max, g);
		return max;
	}

	private void walk(Vec3 to, double speed, boolean slowed, double stopWithin) {
		double s = GuardLogic.speed(speed, slowed);
		if (position().distanceToSqr(to) <= stopWithin * stopWithin) {
			getNavigation().stop();
		} else if ((age + getId()) % 10 == 0) {
			getNavigation().moveTo(to.x, to.y, to.z, s);
		}
		getNavigation().setSpeedModifier(s);
	}

	private void chase(ServerLevel level, ServerPlayer target, boolean slowed) {
		getLookControl().setLookAt(target, 30, 30);
		walk(target.position(), CHASE_SPEED, slowed, 1.0);
		if (attackCooldown == 0 && canStrike(level, target)) {
			attackCooldown = slowed ? 60 : 20;
			windupTarget = target;
			entityData.set(DATA_WINDUP, GuardLogic.WINDUP);
			playSound(SoundEvents.TRIPWIRE_CLICK_ON, 1.0f, 0.6f);
			playSound(SoundEvents.GRINDSTONE_USE, 0.4f, 1.8f);
		}
	}

	private boolean canStrike(ServerLevel level, ServerPlayer target) {
		return isWithinMeleeAttackRange(target) && hasLineOfSight(target)
			&& !OutfitInit.sightBlocked(level, getEyePosition(), target.getEyePosition());
	}

	/** 足を止めて振りかぶり、終わりに間合いに残っていれば当てる（避けられる）。 */
	private void windUp(ServerLevel level) {
		getNavigation().stop();
		ServerPlayer target = windupTarget;
		if (target != null) getLookControl().setLookAt(target, 30, 30);
		int left = windup() - 1;
		entityData.set(DATA_WINDUP, left);
		if (left > 0) return;
		windupTarget = null;
		swing(InteractionHand.MAIN_HAND);
		playSound(SoundEvents.WOOD_HIT, 1.0f, 0.7f);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.7f);
		if (target == null || !eligible(target) || target.level() != level || !canStrike(level, target)) return;
		target.hurtServer(level, puppetDamage(level),
			WeaponInit.shielded(target, position(),
				OutfitInit.thiefDamage(target, (float) getAttributeValue(Attributes.ATTACK_DAMAGE))));
	}

	/** 難易度で減らない専用ダメージ（ピースフルでも当たる）。 */
	private DamageSource puppetDamage(ServerLevel level) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(PUPPET), this);
	}

	/** 親方の足踏み。予告中は true（移動しない）。 */
	private boolean stomp(ServerLevel level, List<ServerPlayer> players, boolean engaged) {
		if (stompWindup == 0) {
			if (stompTimer < STOMP_INTERVAL) stompTimer++;
			if (stompTimer < STOMP_INTERVAL || !engaged) return false;
			stompTimer = 0;
			stompWindup = STOMP_WINDUP;
			entityData.set(DATA_STOMP, true);
			playSound(SoundEvents.GRINDSTONE_USE, 2.0f, 0.5f);
		}
		getNavigation().stop();
		stompWindup--;
		if (stompWindup % 4 == 0) {
			for (int i = 0; i < 32; i++) {
				double a = Math.PI * 2 * i / 32;
				level.sendParticles(ParticleTypes.CRIT, getX() + Math.cos(a) * GuardLogic.STOMP_RADIUS, getY() + 0.2,
					getZ() + Math.sin(a) * GuardLogic.STOMP_RADIUS, 1, 0, 0, 0, 0);
			}
		}
		if (stompWindup == 0) {
			entityData.set(DATA_STOMP, false);
			playSound(SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 80, 2.5, 0.1, 2.5, 0.05);
			for (ServerPlayer p : players) {
				double dx = p.getX() - getX();
				double dz = p.getZ() - getZ();
				if (GuardLogic.stompHits(Math.sqrt(dx * dx + dz * dz), p.getY() - getY(), p.onGround())) {
					p.hurtServer(level, puppetDamage(level), WeaponInit.shielded(p, position(), OutfitInit.thiefDamage(p, 6)));
				}
			}
		}
		return true;
	}

	private void search(ServerLevel level, boolean slowed) {
		if (getNavigation().isDone() && ++waitTicks > 20) {
			waitTicks = 0;
			Vec3 c = LAST_SUSPICIOUS.getOrDefault(level, home);
			// 遠すぎる手がかりは無視して持ち場の近くを探す
			if (c.distanceToSqr(position()) > 40 * 40) c = home;
			getNavigation().moveTo(c.x + random.nextDouble() * 12 - 6, c.y, c.z + random.nextDouble() * 12 - 6,
				GuardLogic.speed(SEARCH_SPEED, slowed));
		}
		getNavigation().setSpeedModifier(GuardLogic.speed(SEARCH_SPEED, slowed));
	}

	private void patrol(boolean slowed) {
		Vec3 to = patrol.isEmpty() ? home : patrol.get(Math.floorMod(patrolIndex, patrol.size()));
		double dx = to.x - getX();
		double dz = to.z - getZ();
		if (dx * dx + dz * dz <= 1.44 && Math.abs(to.y - getY()) < 2) {
			getNavigation().stop();
			if (!patrol.isEmpty() && ++waitTicks > 30) {
				waitTicks = 0;
				patrolIndex = (patrolIndex + 1) % patrol.size();
			}
		} else {
			walk(to, PATROL_SPEED, slowed, 0.5);
		}
	}

	// ---- 被弾と停止 ----

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		ServerPlayer attacker = source.getEntity() instanceof ServerPlayer p ? p : null;
		boolean melee = attacker != null && source.getDirectEntity() == attacker && amount > 0;
		boolean behind = melee && GuardLogic.isBehind(yBodyRot, attacker.getX() - getX(), attacker.getZ() - getZ());
		boolean alerted = mood() == SPOTTED || KEvents.alerts.alertAt(level, position()) == Alert.ALARM;
		if (GuardLogic.backstab(melee, behind, alerted)) {
			amount = isBoss() ? amount * 2 : 10000f;
		}
		if (attacker != null) OutfitInit.reveal(attacker);
		boolean hurt = super.hurtServer(level, source, OutfitInit.guardDamage(this, amount));
		if (hurt && isAlive() && quietHit && mood() != SPOTTED) {
			look(position(), 60);
		} else if (hurt && isAlive() && attacker != null && eligible(attacker)) {
			// 気づかれずに止められなければ、攻撃した相手を見つける
			gauges.put(attacker.getUUID(), 1.0);
			if (known.add(attacker.getUUID())) spot(level, attacker);
			chasing = attacker.getUUID();
			unseenTicks = 0;
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!downReported && isDeadOrDying() && level() instanceof ServerLevel level) {
			downReported = true;
			KEvents.guards.onGuardDown(level, position(), isBoss(), source.getEntity() instanceof ServerPlayer p ? p : null);
		}
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.WOOD_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WOOD_BREAK;
	}
}
