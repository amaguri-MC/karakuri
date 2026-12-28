package amaguri.karakuri.guard;

import amaguri.karakuri.Alert;
import amaguri.karakuri.KEvents;
import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.loot.LootInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.outfit.Mark;
import amaguri.karakuri.outfit.Marks;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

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
	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
	/** 体の向き。盾を構える間と、動作の間だけ使う。 */
	private static final EntityDataAccessor<Float> DATA_FACE = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.FLOAT);
	/** 盾の残り。 */
	private static final EntityDataAccessor<Float> DATA_SHIELD = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> DATA_BOOST = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_LEADER = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_CEILING = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
	/** 狙っている点（矢・突進・飛びかかり）。 */
	private static final EntityDataAccessor<Vector3fc> DATA_AIM = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.VECTOR3);

	private static final net.minecraft.resources.Identifier BOOST = Karakuri.id("drum_boost");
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

	/** 襲う番と、囲む位置。Squads が配る。 */
	private boolean seated;
	private int slot;
	private int slots = 1;
	/** いまの動作が終わるまでの tick。 */
	private int actLeft;
	private ServerPlayer actTarget;
	/** 決めた後の狙い。null なら相手を追う。 */
	private Vec3 lockPoint;
	/** 突進・飛びかかりの1tickの移動。 */
	private Vec3 rush = Vec3.ZERO;
	private double rushLeft;
	private final Set<UUID> struck = new HashSet<>();
	private int retreatTicks;
	private boolean sees;
	private int nextLook;
	private int nextPath;
	private Vec3 pathGoal;
	/** 遠くの怪盗のもとへ向かう（大掃除の部隊）。見つけるまでの行き先。 */
	private Vec3 march;
	private Vec3 errand;
	/** クライアント: いまの動作が始まった tickCount。 */
	private int actStart;

	/** 不意打ちをかけている怪盗。この間は動かず、ほかの攻撃も受けない。サーバーだけ。 */
	private UUID holder;
	private int holdLeft;
	private float holdYaw;

	public GuardEntity(EntityType<? extends GuardEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 40)
			.add(Attributes.ATTACK_DAMAGE, 4)
			.add(Attributes.MOVEMENT_SPEED, 0.32)
			.add(Attributes.FOLLOW_RANGE, 72)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0)
			.add(Attributes.SCALE, 1);
	}

	static void clearShared() {
		LAST_SUSPICIOUS.clear();
	}

	void setup(Vec3 pos, GuardKind kind, boolean boss, boolean leader, List<Vec3> route, int players) {
		home = pos;
		entityData.set(DATA_FACE, getYRot());
		entityData.set(DATA_KIND, kind.ordinal());
		entityData.set(DATA_LEADER, leader);
		if (kind == GuardKind.SHIELD) entityData.set(DATA_SHIELD, Tactics.SHIELD_HEALTH);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health * (leader ? 4 : 1));
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Tactics.speed(kind));
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(leader ? 6 : Tactics.damage(kind));
		getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(leader ? 0.7 : kind == GuardKind.SHIELD || kind == GuardKind.RAMMER ? 0.5 : 0);
		if (leader) getAttribute(Attributes.SCALE).setBaseValue(1.4);
		refreshDimensions();
		setHealth(getMaxHealth());
		patrol.clear();
		patrol.addAll(route);
		setPersistenceRequired();
		if (boss) {
			entityData.set(DATA_BOSS, true);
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

	public GuardKind kind() {
		int i = entityData.get(DATA_KIND);
		return i >= 0 && i < GuardKind.values().length ? GuardKind.values()[i] : GuardKind.SENTRY;
	}

	/** 大掃除の最後に出る班長。 */
	public boolean isLeader() {
		return entityData.get(DATA_LEADER);
	}

	public Act act() {
		return Act.byIndex(entityData.get(DATA_ACT));
	}

	/** 動作の経過 tick（クライアントの描画用）。 */
	public float actAge(float partialTick) {
		return tickCount - actStart + partialTick;
	}

	/** 盾の残り 0〜1。盾が無ければ 0。 */
	public float shield() {
		return entityData.get(DATA_SHIELD) / Tactics.SHIELD_HEALTH;
	}

	public boolean boosted() {
		return entityData.get(DATA_BOOST);
	}

	public boolean onCeiling() {
		return entityData.get(DATA_CEILING);
	}

	public Vec3 aim() {
		Vector3fc v = entityData.get(DATA_AIM);
		return new Vec3(v.x(), v.y(), v.z());
	}

	/** 盾や狙いの向き（置いた時に決める）。 */
	public void setFace(float yaw) {
		entityData.set(DATA_FACE, yaw);
	}

	public float face() {
		return entityData.get(DATA_FACE);
	}

	@Override
	protected Component getTypeName() {
		return Component.literal(isBoss() ? "親方" : isLeader() ? "班長" : kind().jaName);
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
		builder.define(DATA_KIND, 0);
		builder.define(DATA_ACT, 0);
		builder.define(DATA_FACE, 0f);
		builder.define(DATA_SHIELD, 0f);
		builder.define(DATA_BOOST, false);
		builder.define(DATA_LEADER, false);
		builder.define(DATA_CEILING, false);
		builder.define(DATA_AIM, new Vector3f());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_KIND.equals(accessor)) refreshDimensions();
		else if (DATA_ACT.equals(accessor)) actStart = tickCount;
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		float[] size = Tactics.size(kind());
		return EntityDimensions.scalable(size[0], size[1]).withEyeHeight(size[2]);
	}

	/** 盾を構える間と動作の間は、体を決めた向きに保つ（サーバーと画面で同じ向きになる）。 */
	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				if (kind() == GuardKind.SHIELD || act() != Act.NONE) yBodyRot = face();
				else super.clientTick();
			}
		};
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
		out.putInt("karakuri_kind", kind().ordinal());
		out.putBoolean("karakuri_leader", isLeader());
		out.putFloat("karakuri_shield", entityData.get(DATA_SHIELD));
		out.store("karakuri_patrol", Vec3.CODEC.listOf(), patrol);
		if (home != null) out.store("karakuri_home", Vec3.CODEC, home);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(DATA_BOSS, in.getBooleanOr("karakuri_boss", false));
		entityData.set(DATA_KIND, in.getIntOr("karakuri_kind", 0));
		entityData.set(DATA_LEADER, in.getBooleanOr("karakuri_leader", false));
		entityData.set(DATA_SHIELD, in.getFloatOr("karakuri_shield", 0));
		// 天井に張り付いたまま保存された時のため
		setNoGravity(false);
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
		Marks.put(this, Mark.SLOW, 1, drowsyTicks, null);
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

	// ---- 不意打ち ----

	/** 背後から p に不意打ちされる状態か。親方と班長は倒し切れないので対象外。 */
	public boolean unaware(ServerPlayer p) {
		return isAlive() && holder == null && !isBoss() && !isLeader() && !isNoGravity() && (onGround() || isNoAi()) && mood() != SPOTTED
			&& KEvents.alerts.alertAt((ServerLevel) level(), position()) != Alert.ALARM
			&& GuardLogic.isBehind(yBodyRot, p.getX() - getX(), p.getZ() - getZ());
	}

	/** by に押さえられた。yaw へ向き直りながら act の動きをする。すでに誰かが押さえていれば false。 */
	public boolean seize(UUID by, Act act, float yaw) {
		if (holder != null || !isAlive()) return false;
		getNavigation().stop();
		entityData.set(DATA_WINDUP, 0);
		windupTarget = null;
		stopAct();
		holder = by;
		holdLeft = act.ticks + 10;
		holdYaw = yaw;
		entityData.set(DATA_FACE, yBodyRot);
		entityData.set(DATA_ACT, act.ordinal());
		setDeltaMovement(Vec3.ZERO);
		return true;
	}

	public boolean seized() {
		return holder != null;
	}

	/** 途中でやめた。気配だけは残る。 */
	public void release() {
		if (holder == null) return;
		holder = null;
		stopAct();
		if (isAlive()) hear(position());
	}

	/** 不意打ちの止め。警報が鳴り出していても必ず通る。倒れたら true（練習人形は残ることがある）。 */
	public boolean fell(ServerLevel level, ServerPlayer p) {
		if (!isAlive()) return false;
		holder = null;
		OutfitInit.reveal(p);
		invulnerableTime = 0;
		super.hurtServer(level, level.damageSources().playerAttack(p), OutfitInit.guardDamage(this, 10000f));
		if (isAlive()) stopAct();
		return !isAlive();
	}

	/** 押さえられている間の1tick。AI の無い練習人形でも進む。怪盗側が消えても自分で放れる。 */
	private void held() {
		setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
		face(holdYaw, 24);
		if (--holdLeft <= 0) release();
	}

	@Override
	public void tick() {
		if (holder != null && !level().isClientSide()) held();
		super.tick();
	}

	// ---- AI ----

	static boolean eligible(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.hasDisconnected() && !amaguri.karakuri.boss.BossInit.busy(p);
	}

	/** 自前の考えで動く型（親方）が置き換える。true なら人形の考えは動かさない。 */
	protected boolean ownMind(ServerLevel level) {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (ownMind(level)) return;
		age++;
		if (home == null) home = position();
		Squads squads = Squads.of(level);
		squads.join(this);
		squads.update(level, level.getGameTime());
		if (suspiciousCooldown > 0) suspiciousCooldown--;
		if (attackCooldown > 0) attackCooldown--;
		if (drowsyTicks > 0) drowsyTicks--;
		if (retreatTicks > 0) retreatTicks--;
		if (holder != null) {
			getNavigation().stop();
			return;
		}
		if (OutfitInit.bound(this)) {
			getNavigation().stop();
			entityData.set(DATA_WINDUP, 0);
			stopAct();
			return;
		}
		if (windup() > 0) {
			windUp(level);
			return;
		}

		boolean slowed = drowsyTicks > 0 || MoveInit.inSlow(level, position());
		if (act() != Act.NONE) {
			act(level, slowed);
			return;
		}
		if (errand != null) {
			// 目をふさがれた走者は、その場で立ち往生する
			if (OutfitInit.blinded(this)) {
				getNavigation().stop();
				return;
			}
			// おとりとよび鈴は、鳴らしに行く足も止める
			Vec3 lure = MoveInit.decoyNear(level, position(), 12);
			if (lure == null) lure = WeaponInit.bellNear(level, position(), 12);
			walk(lure != null ? lure : errand, CHASE_SPEED, slowed, lure != null ? 1.5 : 1.2);
			return;
		}
		List<ServerPlayer> players = level.getPlayers(GuardEntity::eligible);
		// 遠い人形は4回に1回だけ考える（歩きは続く）
		if ((age + getId()) % 4 != 0 && far(players)) return;
		Alert alert = KEvents.alerts.alertAt(level, position());
		ServerPlayer seen = perceive(level, players);
		if (age % 5 == 0) listen(level, players);
		ServerPlayer target = chooseTarget(players, alert, seen);
		Vec3 decoy = MoveInit.decoyNear(level, position(), 12);
		if (decoy == null) decoy = WeaponInit.bellNear(level, position(), 12);

		updateMood(alert, target, decoy);
		if ((isBoss() || isLeader()) && stomp(level, players, target != null)) return;

		if (decoy != null) {
			walk(decoy, CHASE_SPEED, slowed, 1.5);
			getLookControl().setLookAt(decoy.x, decoy.y + 1, decoy.z);
		} else if (target != null) {
			fight(level, target, slowed);
		} else if (chasing != null || (alert == Alert.ALARM && lastSeen != null)) {
			// 見失った（煙幕など）。最後に見た場所へ
			chasing = null;
			sees = false;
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
		} else if (march != null) {
			walk(march, CHASE_SPEED, slowed, 3);
		} else if (alert == Alert.SEARCH) {
			search(level, slowed);
		} else {
			patrol(slowed);
		}
		if (kind() == GuardKind.SHIELD) {
			float want = target == null ? getYRot() : Tactics.yawTo(target.getX() - getX(), target.getZ() - getZ());
			face(want, target == null ? 12 : slowed ? Tactics.SHIELD_TURN * 0.3f : Tactics.SHIELD_TURN);
			if (target != null) slammed(level, players);
		}
	}

	private boolean far(List<ServerPlayer> players) {
		for (ServerPlayer p : players) if (p.distanceToSqr(this) < 40 * 40) return false;
		return true;
	}

	/** 視界の判定とゲージ更新。いま見えている中で一番近い発見済みの相手を返す。 */
	private ServerPlayer perceive(ServerLevel level, List<ServerPlayer> players) {
		Set<UUID> present = new HashSet<>();
		ServerPlayer best = null;
		double bestDist = Double.MAX_VALUE;
		double strongest = 0;
		ServerPlayer strongestPlayer = null;
		boolean blind = OutfitInit.blinded(this);
		for (ServerPlayer p : players) {
			UUID id = p.getUUID();
			present.add(id);
			Vec3 d = p.getEyePosition().subtract(getEyePosition());
			double dist = d.length();
			// 追っている相手は至近距離なら向きに関係なく見える
			boolean visible = !blind && (GuardLogic.inView(getYHeadRot(), d.x, d.y, d.z, p.isCrouching())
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
		if (OutfitInit.blinded(this)) return null;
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
		double d = position().distanceToSqr(to);
		if (d <= stopWithin * stopWithin) {
			getNavigation().stop();
			pathGoal = null;
		} else if (age >= nextPath) {
			// 着く先がほとんど変わらなければ、今の道をそのまま進む
			boolean same = pathGoal != null && !getNavigation().isDone() && pathGoal.distanceToSqr(to) < 1;
			if (same && age < nextPath + 40) {
				getNavigation().setSpeedModifier(s);
				return;
			}
			if (Squads.of((ServerLevel) level()).mayPath(level().getGameTime())) {
				boolean found = getNavigation().moveTo(to.x, to.y, to.z, s);
				int wait = d < 12 * 12 ? 8 : d < 28 * 28 ? 16 : 40;
				nextPath = age + (found ? wait : wait * 3) + random.nextInt(4);
				pathGoal = to;
			}
		}
		getNavigation().setSpeedModifier(s);
	}

	private void chase(ServerLevel level, ServerPlayer target, boolean slowed) {
		getLookControl().setLookAt(target, 30, 30);
		walk(target.position(), CHASE_SPEED, slowed, 1.0);
		if (attackCooldown == 0 && (seated || isBoss() || isLeader()) && canStrike(level, target)) {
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
		if (target == null || OutfitInit.blinded(this) || !eligible(target) || target.level() != level || !canStrike(level, target)) return;
		target.hurtServer(level, puppetDamage(level),
			WeaponInit.shielded(target, position(),
				OutfitInit.thiefDamage(target, (float) getAttributeValue(Attributes.ATTACK_DAMAGE))));
	}

	// ---- 種類ごとの戦い ----

	UUID chasing() {
		return chasing;
	}

	boolean seated() {
		return seated;
	}

	/** 動作の途中（襲う番を手放さない）。 */
	boolean busy() {
		Act a = act();
		return windup() > 0 || a != Act.NONE && a != Act.STUN && a != Act.RECOVER;
	}

	double targetDistance() {
		return lastSeen == null ? 1.0e6 : lastSeen.distanceTo(position());
	}

	void seat(boolean on, int slot, int slots) {
		seated = on;
		this.slot = slot;
		this.slots = slots;
	}

	/** 太鼓の応援。速さと攻撃が1.25倍。 */
	void boost(boolean on) {
		if (boosted() == on) return;
		entityData.set(DATA_BOOST, on);
		set(Attributes.MOVEMENT_SPEED, on, Tactics.speedFactor(Tactics.DRUM_POWER) - 1);
		set(Attributes.ATTACK_DAMAGE, on, Tactics.DRUM_POWER - 1);
	}

	private void set(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, boolean on, double add) {
		AttributeInstance a = getAttribute(attribute);
		if (a == null) return;
		if (on) a.addOrUpdateTransientModifier(new AttributeModifier(BOOST, add, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		else a.removeModifier(BOOST);
	}

	/** 用事（半鐘を鳴らしに走るなど）。着くまで戦わない。null で取り消し。 */
	public void errand(Vec3 to) {
		errand = to;
		setGlowingTag(to != null);
		// 走者は遠くの半鐘まで道を探せるようにする（同時に1体だけ）
		getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(to != null ? 112 : 72);
		getNavigation().updatePathfinderMaxVisitedNodes();
		if (to != null) {
			stopAct();
			entityData.set(DATA_WINDUP, 0);
			pathGoal = null;
			nextPath = 0;
		}
	}

	/** 大掃除の部隊の行き先。null でやめる。 */
	public void march(Vec3 to) {
		march = to;
	}

	/** 出し直す。体力と盾はそのまま、気づきは忘れる。 */
	public void relocate(Vec3 to) {
		stopAct();
		entityData.set(DATA_WINDUP, 0);
		getNavigation().stop();
		pathGoal = null;
		nextPath = 0;
		gauges.clear();
		known.clear();
		chasing = null;
		sees = false;
		lastSeen = null;
		investigate = null;
		setDeltaMovement(Vec3.ZERO);
		resetFallDistance();
		home = to;
		patrol.clear();
		teleportTo(to.x, to.y, to.z);
	}

	/** 相手を見て戦っている最中か（出し直さない）。 */
	public boolean fighting() {
		return mood() == SPOTTED && sees && isAlive();
	}

	/** 蜘蛛足は天井から落ちても平気。 */
	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return kind() != GuardKind.CRAWLER && super.causeFallDamage(distance, multiplier, source);
	}

	private void fight(ServerLevel level, ServerPlayer target, boolean slowed) {
		if (age >= nextLook) {
			nextLook = age + 4;
			sees = distanceToSqr(target) < 32 * 32 && hasLineOfSight(target)
				&& !OutfitInit.sightBlocked(level, getEyePosition(), target.getEyePosition());
		}
		double flat = target.position().subtract(position()).horizontalDistance();
		boolean waiting = Tactics.melee(kind()) && !seated && !isBoss() && !isLeader();
		if (waiting && flat < 9 && sees) {
			circle(target, 4.5 + getId() % 3 * 0.8, slowed);
			return;
		}
		switch (kind()) {
			case SENTRY -> chase(level, target, slowed);
			case SWEEPER -> {
				if (retreatTicks > 0) circle(target, 4, slowed);
				else brawl(level, target, slowed, flat > 3 ? 1 : 0.2);
			}
			case SHIELD -> brawl(level, target, slowed, 0);
			case ARCHER -> shootOut(level, target, flat, slowed);
			case RAMMER -> {
				getLookControl().setLookAt(target, 30, 30);
				if (attackCooldown == 0 && seated && sees && flat < 11 && Math.abs(target.getY() - getY()) < 1.5) {
					begin(Act.SPIN, target);
					playSound(SoundEvents.GRINDSTONE_USE, 1.2f, 0.7f);
					playSound(SoundEvents.BREEZE_WHIRL, 1.0f, 1.2f);
				} else if (sees && flat < 7) {
					circle(target, 6.5, slowed);
				} else {
					walk(target.position(), CHASE_SPEED, slowed, 1);
				}
			}
			case CRAWLER -> {
				getLookControl().setLookAt(target, 30, 30);
				if (attackCooldown == 0 && seated && sees && flat < 11 && flat > 2.5) {
					boolean climb = ceilingAbove(9) > getBbHeight() + 2;
					begin(climb ? Act.CLIMB : Act.READY, target);
					setNoGravity(climb);
					playSound(climb ? SoundEvents.CHAIN_PLACE : SoundEvents.SPIDER_STEP, 1.2f, climb ? 1.4f : 0.5f);
				} else {
					brawl(level, target, slowed, 0);
				}
			}
			case DRUMMER -> drum(level, target, flat, slowed);
		}
	}

	/** 囲んで隙を待つ。 */
	private void circle(ServerPlayer target, double radius, boolean slowed) {
		getLookControl().setLookAt(target, 30, 30);
		walk(Tactics.ring(target.position(), slot, slots, radius, level().getGameTime() * 0.012), SEARCH_SPEED, slowed, 0.8);
	}

	/** 詰めて振る。spread は自分の番の方向へ回り込む幅。 */
	private void brawl(ServerLevel level, ServerPlayer target, boolean slowed, double spread) {
		getLookControl().setLookAt(target, 30, 30);
		walk(spread > 0 ? Tactics.ring(target.position(), slot, slots, spread, 0) : target.position(),
			kind() == GuardKind.SHIELD && entityData.get(DATA_SHIELD) <= 0 ? 1.15 : CHASE_SPEED, slowed, 0.6);
		if (attackCooldown == 0 && seated && canStrike(level, target)
			&& (kind() != GuardKind.SHIELD || Tactics.shieldFaces(yBodyRot, target.getX() - getX(), target.getZ() - getZ()))) {
			begin(Act.STRIKE, target);
			playSound(SoundEvents.TRIPWIRE_CLICK_ON, 0.9f, kind() == GuardKind.SWEEPER ? 1.5f : 0.7f);
		}
	}

	private void shootOut(ServerLevel level, ServerPlayer target, double flat, boolean slowed) {
		getLookControl().setLookAt(target, 30, 30);
		if (flat < 6 && attackCooldown > 0 || flat < 3.5) {
			flee(target, slowed);
		} else if (attackCooldown == 0 && seated && sees && flat < 22) {
			begin(Act.AIM, target);
			playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.0f, 0.8f);
		} else if (!sees || flat > 15) {
			walk(target.position(), CHASE_SPEED, slowed, 1);
		} else {
			// 次の矢まで横へ動く
			walk(Tactics.ring(target.position(), slot, slots, 11, level.getGameTime() * 0.008), PATROL_SPEED, slowed, 1.5);
		}
	}

	private void flee(ServerPlayer from, boolean slowed) {
		Vec3 away = position().subtract(from.position()).multiply(1, 0, 1);
		if (away.lengthSqr() < 1.0e-4) away = new Vec3(1, 0, 0);
		away = away.normalize();
		// 壁を背負ったら横へ逃げる
		double side = getId() % 2 == 0 ? 1 : -1;
		Vec3 to = position().add(away.scale(7));
		if (level().clip(new ClipContext(getEyePosition(), getEyePosition().add(away.scale(3)), ClipContext.Block.COLLIDER,
			ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			to = position().add(-away.z * side * 7, 0, away.x * side * 7);
		}
		walk(to, 1.1, slowed, 1);
	}

	private void drum(ServerLevel level, ServerPlayer target, double flat, boolean slowed) {
		getLookControl().setLookAt(target, 30, 30);
		if ((age + getId()) % 20 == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), getSoundSource(), 2.0f, 0.5f);
			level.sendParticles(ParticleTypes.NOTE, getX(), getY() + 2.3, getZ(), 2, 0.6, 0.2, 0.6, 1);
		}
		if (flat < 6) flee(target, slowed);
		else if (flat > 13 || !sees) walk(target.position(), CHASE_SPEED, slowed, 1);
		else getNavigation().stop();
	}

	private void begin(Act act, ServerPlayer target) {
		getNavigation().stop();
		pathGoal = null;
		nextPath = age;
		actTarget = target;
		lockPoint = null;
		struck.clear();
		entityData.set(DATA_FACE, target == null ? yBodyRot : Tactics.yawTo(target.getX() - getX(), target.getZ() - getZ()));
		if (target != null) aimAt(target.position());
		go(act);
	}

	private void go(Act act) {
		entityData.set(DATA_ACT, act.ordinal());
		actLeft = Tactics.ticks(kind(), act);
	}

	private void stopAct() {
		if (holder != null) return;
		if (isNoGravity()) setNoGravity(false);
		entityData.set(DATA_CEILING, false);
		if (act() != Act.NONE) entityData.set(DATA_ACT, 0);
		actTarget = null;
		lockPoint = null;
	}

	/** 崩れて動けない。 */
	private void stun() {
		stopAct();
		entityData.set(DATA_WINDUP, 0);
		begin(Act.STUN, null);
		Marks.put(this, Mark.STUN, 1, actLeft, null);
		attackCooldown = Math.max(attackCooldown, actLeft + 20);
		playSound(SoundEvents.CHAIN_BREAK, 1.0f, 0.6f);
	}

	/** 道具で崩す（奈落番の大詰め）。親方と、押さえられている間は効かない。 */
	public void topple() {
		if (isAlive() && !isBoss() && holder == null) stun();
	}

	private void face(float yaw, float max) {
		float next = Tactics.turn(face(), yaw, max);
		if (Math.abs(Tactics.wrap(next - face())) > 0.5f) entityData.set(DATA_FACE, next);
	}

	private void aimAt(Vec3 at) {
		entityData.set(DATA_AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z));
	}

	private static Vec3 chest(ServerPlayer p) {
		return p.position().add(0, p.getBbHeight() * 0.6, 0);
	}

	/** 動作の1tick。 */
	private void act(ServerLevel level, boolean slowed) {
		getNavigation().stop();
		// 時間がゆっくりなら、予告も動きも約3割の速さで進む
		if (slowed && age % 3 != 0) {
			if (act() == Act.POUNCE) setDeltaMovement(Vec3.ZERO);
			return;
		}
		ServerPlayer t = actTarget;
		if (t != null && (!eligible(t) || t.level() != level || OutfitInit.blinded(this))) t = actTarget = null;
		Act now = act();
		actLeft--;
		boolean prepare = now == Act.STRIKE || now == Act.AIM || now == Act.SPIN || now == Act.READY;
		if (prepare) {
			// 途中で煙幕やとばりに隠れられたら、最後に見た所を狙う
			if (t != null && lockPoint == null && !concealed(level, t)) {
				aimAt(now == Act.AIM ? chest(t) : t.position());
				getLookControl().setLookAt(t, 30, 30);
				if (kind() != GuardKind.SHIELD) face(Tactics.yawTo(t.getX() - getX(), t.getZ() - getZ()), 20);
			}
			if (lockPoint == null && actLeft <= Tactics.LOCK_TICKS) {
				lockPoint = aim();
				if (now == Act.AIM || now == Act.SPIN) playSound(SoundEvents.TRIPWIRE_CLICK_ON, 1.2f, 1.8f);
			}
		}
		switch (now) {
			case STRIKE -> {
				if (actLeft <= 0) land(level, t);
			}
			case AIM -> {
				if (t != null && lockPoint == null && distanceToSqr(t) < 3 * 3) {
					attackCooldown = 20;
					stopAct();
				} else if (actLeft <= 0) {
					Vec3 from = getEyePosition().add(Vec3.directionFromRotation(0, face()).scale(0.5)).add(0, -0.25, 0);
					GuardBolt.shoot(level, this, from, Tactics.bolt(from, aim()), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
					playSound(SoundEvents.CROSSBOW_SHOOT, 1.2f, 0.9f);
					swing(InteractionHand.MAIN_HAND);
					attackCooldown = 45 + random.nextInt(25);
					stopAct();
				}
			}
			case SPIN -> {
				if (actLeft % 4 == 0) playSound(SoundEvents.GRINDSTONE_USE, 0.6f, 1.9f - actLeft * 0.06f);
				if (actLeft <= 0) {
					Vec3 d = lockPoint.subtract(position()).multiply(1, 0, 1);
					Vec3 dir = d.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, face()) : d.normalize();
					rush = dir.scale(Tactics.RAM_SPEED);
					rushLeft = Tactics.ramLength(d.length());
					entityData.set(DATA_FACE, Tactics.yawTo(dir.x, dir.z));
					go(Act.CHARGE);
					playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.3f);
				}
			}
			case CHARGE -> ram(level);
			case CLIMB, CLING -> creep(level, t, now);
			case READY -> {
				if (actLeft == 10) playSound(SoundEvents.SPIDER_STEP, 1.5f, 0.4f);
				if (actLeft <= 0) {
					rush = Tactics.pounce(position(), lockPoint, onCeiling());
					rushLeft = onCeiling() ? 1 : 0;
					entityData.set(DATA_FACE, Tactics.yawTo(lockPoint.x - getX(), lockPoint.z - getZ()));
					setNoGravity(false);
					entityData.set(DATA_CEILING, false);
					setDeltaMovement(rush);
					go(Act.POUNCE);
					playSound(SoundEvents.CHAIN_FALL, 1.3f, 1.5f);
				}
			}
			case POUNCE -> leap(level);
			case STUN, RECOVER -> {
				if (now == Act.STUN && actLeft % 8 == 0) {
					level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.2, getZ(), 5, 0.3, 0.05, 0.3, 0.02);
				}
				if (actLeft <= 0) stopAct();
			}
			default -> stopAct();
		}
	}

	/** 振り下ろし。間合いに残っていれば当たる。 */
	private void land(ServerLevel level, ServerPlayer target) {
		swing(InteractionHand.MAIN_HAND);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, kind() == GuardKind.SWEEPER ? 1.5f : 0.7f);
		attackCooldown = kind() == GuardKind.SWEEPER ? 24 : kind() == GuardKind.SHIELD ? 36 : 28;
		retreatTicks = kind() == GuardKind.SWEEPER ? 18 : 0;
		stopAct();
		if (target == null || !canStrike(level, target)) return;
		// 盾持ちは横へ回った相手に届かない
		if (kind() == GuardKind.SHIELD && !Tactics.shieldFaces(face(), target.getX() - getX(), target.getZ() - getZ())) return;
		strike(level, target, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), position());
		if (kind() == GuardKind.SHIELD) shove(target, target.position().subtract(position()), 0.6, 0.25);
	}

	/** 専用ダメージを当てる。from は攻撃の来た場所。 */
	void strike(ServerLevel level, ServerPlayer target, float amount, Vec3 from) {
		target.hurtServer(level, puppetDamage(level), WeaponInit.shielded(target, from, OutfitInit.thiefDamage(target, amount)));
	}

	private static void shove(ServerPlayer target, Vec3 dir, double flat, double up) {
		Vec3 d = dir.multiply(1, 0, 1);
		if (d.lengthSqr() < 1.0e-4) return;
		d = d.normalize().scale(flat);
		target.setDeltaMovement(d.x, up, d.z);
		target.hurtMarked = true;
	}

	/** 突進の1tick。壁・屏風に当たれば目を回し、床の無い所と水の手前で止まる。 */
	private void ram(ServerLevel level) {
		Vec3 from = position();
		AABB ahead = getBoundingBox().move(rush.normalize().scale(0.9));
		boolean floor = !level.noCollision(this, ahead.move(0, -1.2, 0));
		if (onGround() && (!floor || !level.getFluidState(net.minecraft.core.BlockPos.containing(ahead.getCenter().x, getY() - 0.3, ahead.getCenter().z)).isEmpty())) {
			endRam(Act.RECOVER);
			return;
		}
		move(MoverType.SELF, new Vec3(rush.x, onGround() ? -0.1 : 0, rush.z));
		double moved = position().subtract(from).horizontalDistance();
		rushLeft -= moved;
		if (age % 2 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.1, getZ(), 4, 0.3, 0.05, 0.3, 0.1);
		for (ServerPlayer p : level.players()) {
			if (!eligible(p) || Math.abs(p.getY() - getY()) > 1.4 || struck.contains(p.getUUID())) continue;
			Vec3 at = new Vec3(p.getX(), from.y, p.getZ());
			if (!Tactics.sweeps(from, new Vec3(getX(), from.y, getZ()), at, 0.5 + getBbWidth() / 2)) continue;
			struck.add(p.getUUID());
			strike(level, p, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), from);
			shove(p, rush, 0.9, 0.35);
			playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
		}
		if (Tactics.ramBlocked(moved, rush.length())) {
			playSound(SoundEvents.ANVIL_LAND, 1.0f, 0.8f);
			playSound(SoundEvents.WOOD_BREAK, 1.0f, 0.6f);
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.6, getZ(), 14, 0.4, 0.3, 0.4, 0.03);
			endRam(Act.STUN);
		} else if (rushLeft <= 0 || actLeft <= 0) {
			endRam(Act.RECOVER);
		}
	}

	private void endRam(Act next) {
		setDeltaMovement(Vec3.ZERO);
		attackCooldown = Tactics.ticks(kind(), next) + 40;
		go(next);
	}

	/** 真上の天井までの高さ。limit まで無ければ -1。 */
	private double ceilingAbove(double limit) {
		Vec3 from = position().add(0, 0.2, 0);
		BlockHitResult hit = level().clip(new ClipContext(from, from.add(0, limit, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return hit.getType() == HitResult.Type.MISS ? -1 : hit.getLocation().y - getY();
	}

	/** 天井へ巻き上がり、相手の真上近くまで這う。 */
	private void creep(ServerLevel level, ServerPlayer target, Act now) {
		setDeltaMovement(Vec3.ZERO);
		if (target == null || concealed(level, target)) {
			stopAct();
			attackCooldown = 30;
			return;
		}
		aimAt(target.position());
		Vec3 d = target.position().subtract(position()).multiply(1, 0, 1);
		if (d.lengthSqr() > 0.25) face(Tactics.yawTo(d.x, d.z), 20);
		if (now == Act.CLIMB) {
			double before = getY();
			move(MoverType.SELF, new Vec3(0, 0.34, 0));
			if (getY() - before > 0.05 && actLeft > 0) return;
			// 天井に着いた（途中で引っかかった時は、そこから飛ぶ）
			boolean top = !level.noCollision(this, getBoundingBox().move(0, 0.3, 0));
			entityData.set(DATA_CEILING, top);
			go(top ? Act.CLING : Act.READY);
			playSound(SoundEvents.CHAIN_HIT, 1.2f, 1.2f);
			return;
		}
		double flat = d.length();
		boolean over = false;
		if (flat > 1.8) {
			Vec3 step = d.scale(Math.min(0.24, flat) / flat);
			// 天井が続いている所だけ進む
			if (!level.noCollision(this, getBoundingBox().move(step.x, 0.3, step.z))) {
				Vec3 from = position();
				move(MoverType.SELF, step);
				over = position().subtract(from).horizontalDistance() < 0.05;
			} else {
				over = true;
			}
			if (age % 5 == 0) playSound(SoundEvents.SPIDER_STEP, 0.7f, 1.2f);
		}
		if (flat <= 1.8 || over || actLeft <= 0) {
			go(Act.READY);
			lockPoint = null;
		}
	}

	private void leap(ServerLevel level) {
		if (rushLeft > 0) setDeltaMovement(rush);
		else setDeltaMovement(rush.x, getDeltaMovement().y, rush.z);
		for (ServerPlayer p : level.players()) {
			if (!eligible(p) || struck.contains(p.getUUID()) || !getBoundingBox().inflate(0.35).intersects(p.getBoundingBox())) continue;
			struck.add(p.getUUID());
			strike(level, p, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), position());
			playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.3f);
		}
		boolean landed = onGround() && actLeft < Act.POUNCE.ticks - 3;
		if (!landed && actLeft > 0) return;
		setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
		if (landed) {
			playSound(SoundEvents.WOOD_FALL, 1.0f, 0.7f);
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 8, 0.4, 0.05, 0.4, 0.02);
		}
		attackCooldown = 70 + random.nextInt(30);
		go(Act.RECOVER);
	}

	/** ワイヤーなどで勢いよく飛び込まれると、盾が崩れる。 */
	private void slammed(ServerLevel level, List<ServerPlayer> players) {
		if (entityData.get(DATA_SHIELD) <= 0) return;
		for (ServerPlayer p : players) {
			if (p.distanceToSqr(this) > 9 || !Tactics.slams(p.getKnownMovement(), p.onGround(), position().subtract(p.position()))) continue;
			playSound(SoundEvents.SHIELD_BLOCK.value(), 1.5f, 0.5f);
			level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.9, getZ(), 16, 0.3, 0.3, 0.3, 0.3);
			stun();
			return;
		}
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
		if (holder != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		ServerPlayer attacker = source.getEntity() instanceof ServerPlayer p ? p : null;
		boolean melee = attacker != null && source.getDirectEntity() == attacker && amount > 0;
		boolean behind = melee && GuardLogic.isBehind(yBodyRot, attacker.getX() - getX(), attacker.getZ() - getZ());
		boolean alerted = mood() == SPOTTED || KEvents.alerts.alertAt(level, position()) == Alert.ALARM;
		if (attacker != null) {
			OutfitInit.reveal(attacker);
			// 親方は段階の境目の計算が狂うので、闇討ちは人形だけ
			if (!isBoss()) amount *= OutfitInit.ambush(attacker);
		}
		if (entityData.get(DATA_SHIELD) > 0 && act() != Act.STUN && amount > 0 && blocked(source, attacker, melee, amount)) {
			noticed(level, attacker);
			return false;
		}
		if (GuardLogic.backstab(melee, behind, alerted)) {
			amount = isBoss() || isLeader() ? amount * 2 : 10000f;
		}
		if (act() == Act.STUN) amount *= (float) Tactics.STUN_DAMAGE;
		boolean hurt = super.hurtServer(level, source, OutfitInit.guardDamage(this, amount));
		if (hurt && isAlive()) {
			// 天井にいる所を撃たれたら落ちる
			if (kind() == GuardKind.CRAWLER && isNoGravity()) stun();
			noticed(level, attacker);
		}
		return hurt;
	}

	/** 気づかれずに止められなければ、攻撃した相手を見つける。 */
	protected void noticed(ServerLevel level, ServerPlayer attacker) {
		if (quietHit && mood() != SPOTTED || OutfitInit.blinded(this)) {
			look(position(), 60);
		} else if (attacker != null && eligible(attacker)) {
			gauges.put(attacker.getUUID(), 1.0);
			if (known.add(attacker.getUUID())) spot(level, attacker);
			chasing = attacker.getUUID();
			unseenTicks = 0;
		}
	}

	/** 盾で受けたら true。崩されたら false でダメージが通る。 */
	private boolean blocked(DamageSource source, ServerPlayer attacker, boolean melee, float amount) {
		if (source.getEntity() == null) return false;
		Weapon held = attacker == null ? null : WeaponInit.of(attacker.getMainHandItem());
		boolean blast = source.is(DamageTypeTags.IS_EXPLOSION) || !melee && WeaponInit.bursting();
		if (blast) {
			stun();
			return false;
		}
		Vec3 from = source.getEntity().position();
		if (!Tactics.shieldFaces(yBodyRot, from.x - getX(), from.z - getZ())) return false;
		double base = melee && held != null ? held.damage * Loadout.stat(attacker, Stat.MELEE_DAMAGE) : 0;
		boolean heavy = Tactics.heavyHit(amount, base);
		float left = entityData.get(DATA_SHIELD) - OutfitInit.guardDamage(this, amount);
		entityData.set(DATA_SHIELD, Math.max(0, left));
		if (left <= 0) {
			playSound(SoundEvents.SHIELD_BREAK.value(), 1.4f, 0.7f);
			playSound(SoundEvents.ANVIL_LAND, 0.5f, 1.7f);
			stun();
		} else if (heavy) {
			stun();
			return false;
		} else {
			playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 0.8f + random.nextFloat() * 0.2f);
			playSound(SoundEvents.ANVIL_LAND, 0.25f, 2.0f);
		}
		return true;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!downReported && isDeadOrDying() && level() instanceof ServerLevel level) {
			downReported = true;
			holder = null;
			stopAct();
			if (kind() == GuardKind.DRUMMER) Squads.of(level).dirty();
			if (Realms.mission(level) || Realms.training(level)) LootInit.dropFromGuard(level, position(), kind());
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
