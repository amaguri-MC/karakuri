package amaguri.karakuri.boss;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.boss.Zone.Shape;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.GuardLogic;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.loot.LootInit;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.outfit.OutfitInit;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 親方。武器・道具・撃破の記録がそのまま効くように人形の型を継ぐが、考え・動き・体力はすべて自前。
 * 位置は自分で決めて置く（道探しも重力も使わない）ので、柱に掛からず、落ちず、間から出ない。
 */
public final class BossEntity extends GuardEntity {
	/** 状態。画面側の BossAnims と同じ並び。 */
	public static final int SLEEP = 0, WAKE = 1, WALK = 2, MOVE = 3, KNEEL = 4, SHIFT = 5, DYING = 6;

	private static final EntityDataAccessor<Integer> DATA_LORD = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);
	/** 状態・技・通し番号を1つに詰める（ずれて届かないように）。 */
	private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_PACE = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.FLOAT);
	/** 体力。属性の上限(1024)を超えるので自前で持つ。 */
	private static final EntityDataAccessor<Float> DATA_LIFE = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_LIFE_MAX = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);
	/** 弱点の残り。8bit ずつ、0〜100(%)。 */
	private static final EntityDataAccessor<Integer> DATA_WEAK = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);

	private static final ResourceKey<DamageType> PUPPET = ResourceKey.create(Registries.DAMAGE_TYPE, Karakuri.id("puppet"));

	/** 置いてある攻撃。 */
	private static final class Live {
		final Zone zone;
		double t;
		final Map<UUID, Double> struck = new HashMap<>();

		Live(Zone zone) {
			this.zone = zone;
		}
	}

	// サーバーだけの物
	private Vec3 home = Vec3.ZERO;
	private AABB arena;
	private Ground ground;
	private int players = 1;
	private final float[] weak = new float[3];
	private double guarded;
	private double clock;
	private int stepIndex;
	private BossMove last, lastBig, waiting, forced;
	private int waitingTicks;
	private int normals;
	private double rest = 20;
	private int drowsy;
	private ServerPlayer target;
	private int retarget;
	private Vec3 lastSeen;
	private int blind;
	private Vec3 fooled;
	private Vec3 leapFrom, leapTo;
	private double rushLeft;
	private float rushYaw;
	/** 回る技の始まりの向きと、その技の Zone。 */
	private Zone spin;
	private final List<Live> live = new ArrayList<>();
	private final Map<UUID, Integer> grace = new HashMap<>();
	private final Set<Mob> helpers = new HashSet<>();
	private int age;

	// 画面だけの物
	/** 今の動作の経過と、歩いた距離・歩きの強さ。 */
	public float actionAge, actionAgeOld, walked, walkedOld, stride, strideOld;
	private Vec3 lastAt;

	public BossEntity(EntityType<? extends BossEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_LORD, 0);
		builder.define(DATA_ACTION, 0);
		builder.define(DATA_PACE, 1f);
		builder.define(DATA_LIFE, 100f);
		builder.define(DATA_LIFE_MAX, 100f);
		builder.define(DATA_PHASE, 0);
		builder.define(DATA_WEAK, 100 | 100 << 8 | 100 << 16);
	}

	void setup(BossKind kind, Vec3 at, AABB arena, int players) {
		home = at;
		this.arena = arena;
		this.players = Math.max(1, players);
		entityData.set(DATA_LORD, kind.ordinal());
		refreshDimensions();
		float max = (float) BossRules.health(players);
		entityData.set(DATA_LIFE_MAX, max);
		entityData.set(DATA_LIFE, max);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
		getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
		repair();
		snapTo(at.x, at.y, at.z, 0, 0);
		turnTo(0);
		setPersistenceRequired();
	}

	/** 消えた後の出し直し。体力と段階はそのまま、眠りは飛ばす。 */
	BossEntity rebuild() {
		BossEntity b = (BossEntity) BossInit.spawn((ServerLevel) level(), bossKind().stage, home, arena, players);
		b.entityData.set(DATA_LIFE, getHealth());
		b.entityData.set(DATA_PHASE, phase());
		b.turnTo(face());
		if (state() != SLEEP) {
			b.survey();
			b.go(WALK, null);
		}
		return b;
	}

	// ===== 見える値 =====

	public BossKind bossKind() {
		return BossKind.byIndex(entityData.get(DATA_LORD));
	}

	public int state() {
		return entityData.get(DATA_ACTION) & 15;
	}

	public BossMove move() {
		return BossMove.byIndex((entityData.get(DATA_ACTION) >> 4 & 63) - 1);
	}

	/** 動作が変わるたびに増える番号。 */
	public int serial() {
		return entityData.get(DATA_ACTION) >>> 10;
	}

	public float pace() {
		return entityData.get(DATA_PACE);
	}

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	public float lifeMax() {
		return Math.max(1, entityData.get(DATA_LIFE_MAX));
	}

	/** 弱点の残り 0〜1。0 なら壊れている。 */
	public float weak(int i) {
		return (entityData.get(DATA_WEAK) >> i * 8 & 255) / 100f;
	}

	double floorY() {
		return home.y;
	}

	@Override
	public boolean isBoss() {
		return true;
	}

	/** 眠りを過ぎたら、いつも相手に気づいている（背後の一撃で倒れない）。 */
	@Override
	public int mood() {
		return SPOTTED;
	}

	@Override
	protected Component getTypeName() {
		return Component.literal(bossKind().jaName);
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		BossKind k = bossKind();
		return EntityDimensions.scalable(k.width, k.height).withEyeHeight(k.height * 0.8f);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_LORD.equals(accessor)) refreshDimensions();
		else if (DATA_ACTION.equals(accessor)) actionAge = actionAgeOld = 0;
	}

	@Override
	public float getHealth() {
		return entityData.get(DATA_LIFE);
	}

	@Override
	public void setHealth(float health) {
		// 画面側では属性の都合で書き換えられないようにする
		if (!level().isClientSide()) entityData.set(DATA_LIFE, Math.max(0, Math.min(health, lifeMax())));
	}

	// ===== 体の扱い =====

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				yBodyRot = face();
			}
		};
	}

	void turnTo(float yaw) {
		setFace(yaw);
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	private void swivel(double yaw, double max) {
		float d = (float) wrap(yaw - face());
		turnTo((float) wrap(face() + Math.max(-max, Math.min(max, d))));
	}

	private static double wrap(double deg) {
		double d = deg % 360;
		return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
	}

	@Override
	public void travel(Vec3 input) {}

	@Override
	public void knockback(double power, double x, double z, DamageSource source, float amount) {}

	@Override
	public void knockback(double power, double x, double z, DamageSource source, float amount, boolean effective) {}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public void hear(Vec3 pos) {}

	@Override
	public void drowse(int ticks) {
		drowsy = Math.max(drowsy, ticks);
		amaguri.karakuri.outfit.Marks.put(this, amaguri.karakuri.outfit.Mark.SLOW, 1, drowsy, null);
	}

	@Override
	public boolean unaware(ServerPlayer p) {
		return false;
	}

	@Override
	protected void noticed(ServerLevel level, ServerPlayer attacker) {}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide()) return;
		actionAgeOld = actionAge;
		actionAge += state() == MOVE ? pace() : 1;
		walkedOld = walked;
		strideOld = stride;
		Vec3 at = position();
		double moved = lastAt == null ? 0 : at.subtract(lastAt).horizontalDistance();
		lastAt = at;
		boolean slide = state() == MOVE && move() == BossMove.LEAP;
		if (moved < 4 && !slide) walked += (float) moved;
		stride += ((moved > 0.02 && state() == WALK ? 1 : 0) - stride) * 0.25f;
	}

	// ===== 考え =====

	private void go(int state, BossMove move) {
		int serial = serial() + 1 & 0x1FFFFF;
		entityData.set(DATA_ACTION, state | (move == null ? 0 : move.ordinal() + 1) << 4 | serial << 10);
		clock = 0;
		stepIndex = 0;
		spin = null;
		leapFrom = leapTo = null;
		rushLeft = 0;
	}

	boolean wake() {
		if (state() != SLEEP || !isAlive()) return false;
		survey();
		go(WAKE, null);
		return true;
	}

	/** 撮影テスト用: 次にこの技を出させる。 */
	public void perform(BossMove m) {
		forced = m;
	}

	/** 動ける床を調べる。 */
	private void survey() {
		ground = Ground.scan((ServerLevel) level(), home, getBbWidth() / 2);
	}

	private boolean here(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.hasDisconnected() && (arena == null ? p.distanceToSqr(home) < 60 * 60 : arena.inflate(1).contains(p.position()));
	}

	private static boolean concealed(ServerLevel level, ServerPlayer p) {
		return MoveInit.inSmoke(level, p.position()) || OutfitInit.hidden(p);
	}

	@Override
	protected boolean ownMind(ServerLevel level) {
		age++;
		getNavigation().stop();
		Vec3 pushed = getDeltaMovement();
		setDeltaMovement(Vec3.ZERO);
		if (state() == SLEEP) return true;
		if (ground == null) survey();
		if (drowsy > 0) drowsy--;
		float pace = BossRules.pace(OutfitInit.bound(this), MoveInit.inSlow(level, position()), drowsy > 0);
		if (pace != pace()) entityData.set(DATA_PACE, pace);
		if (guarded > 0) guarded--;
		// からくり太鼓に押された分
		if (pushed.horizontalDistance() > 0.03 && state() != MOVE) shift(pushed.x * 4, pushed.z * 4);
		grace.values().removeIf(t -> t <= age);
		List<ServerPlayer> all = level.getPlayers(this::here);
		zones(level, all, pace);
		crowd(all);
		switch (state()) {
			case WAKE -> waking(level);
			case WALK -> walking(level, all, pace);
			case MOVE -> moving(level, all, pace);
			case KNEEL -> {
				clock++;
				if (clock % 10 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 3.4, getZ(), 12, 1.2, 0.8, 1.2, 0.2);
				if (clock == BossRules.KNEEL - 14) sound(SoundEvents.CHAIN_PLACE, 2.5f, 0.5f);
				if (clock >= BossRules.KNEEL) calm(12);
			}
			case SHIFT -> shifting(level, all);
			default -> {}
		}
		return true;
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY() + 2, getZ(), s, SoundSource.HOSTILE, volume, pitch);
	}

	private SoundEvent roar() {
		return switch (bossKind()) {
			case CLERK -> SoundEvents.BELL_BLOCK;
			case SMITH -> SoundEvents.RAVAGER_ROAR;
			case STATION -> SoundEvents.GEYSER_ERUPTION_START;
		};
	}

	private void waking(ServerLevel level) {
		clock++;
		int t = (int) clock;
		if (t == 4) sound(SoundEvents.VAULT_CLOSE_SHUTTER, 3, 0.5f);
		if (t == 24 || t == 27 || t == 30 || t == 33) sound(SoundEvents.COPPER_BULB_TURN_ON, 3, 0.6f + (t - 24) * 0.05f);
		if (t == 38 || t == 48) sound(SoundEvents.CHAIN_PLACE, 3, 0.5f);
		if (t == 44 || t == 56) sound(SoundEvents.GRINDSTONE_USE, 2, 0.5f);
		if (t == 70) {
			sound(roar(), 4, 0.55f);
			sound(SoundEvents.ANVIL_LAND, 2, 0.5f);
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.3, getZ(), 60, 3, 0.2, 3, 0.05);
		}
		if (t == 72) sound(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 3, 0.5f);
		// 全員が飛ばしたら、すぐ始める
		if (t >= BossRules.WAKE || t > 8 && !BossInit.watched(this)) calm(24);
	}

	private void calm(double rest) {
		this.rest = rest;
		waiting = null;
		go(WALK, null);
	}

	private void shift(double dx, double dz) {
		Vec3 d = OutfitInit.restrict(this, new Vec3(dx, 0, dz));
		double[] to = ground.step(getX(), getZ(), d.x, d.z);
		setPos(to[0], home.y, to[1]);
	}

	/** 体に重なった人を外へ押し出す。 */
	private void crowd(List<ServerPlayer> all) {
		if (age % 4 != 0 || state() == WAKE) return;
		double r = getBbWidth() / 2 + 0.1;
		for (ServerPlayer p : all) {
			double dx = p.getX() - getX(), dz = p.getZ() - getZ(), d = Math.hypot(dx, dz);
			if (d > r || p.getY() > getY() + getBbHeight() || p.getY() + 1.8 < getY()) continue;
			if (d < 0.05) {
				dx = 1;
				d = 1;
			}
			p.setDeltaMovement(dx / d * 0.4, Math.max(p.getDeltaMovement().y, 0.05), dz / d * 0.4);
			p.hurtMarked = true;
		}
	}

	private void choose(ServerLevel level, List<ServerPlayer> all) {
		List<ServerPlayer> seen = new ArrayList<>();
		for (ServerPlayer p : all) if (!BossInit.busy(p) && !concealed(level, p)) seen.add(p);
		if (seen.isEmpty()) {
			target = null;
			return;
		}
		if (target != null && seen.contains(target) && retarget > 0) return;
		seen.sort(Comparator.comparingDouble(p -> p.distanceToSqr(this)));
		// 近い相手をよく狙うが、遠くの人も休ませない
		target = random.nextInt(100) < 55 ? seen.get(0) : seen.get(random.nextInt(seen.size()));
		retarget = 60;
	}

	private void walking(ServerLevel level, List<ServerPlayer> all, float pace) {
		if (retarget > 0) retarget--;
		choose(level, all);
		if (target != null) {
			lastSeen = target.position();
			blind = 0;
		} else if (!all.isEmpty() && lastSeen != null) {
			blind++;
		}
		if (all.isEmpty()) {
			// 全員倒れている間は中央へ戻って待つ
			waiting = null;
			rest = 30;
			walkTo(home.x, home.z, 0.14 * pace, 1);
			return;
		}
		Vec3 lure = lure(level);
		Vec3 at = lure != null ? lure : target != null ? target.position() : lastSeen;
		if (at == null) return;
		double dx = at.x - getX(), dz = at.z - getZ(), dist = Math.hypot(dx, dz);
		float want = BossRules.yawTo(dx, dz);
		// 煙幕などで全員を見失うと、しばらく手を出せない
		if (target == null && lure == null && blind < 60) {
			swivel(want + Math.sin(age * 0.12) * 50, 2 * pace);
			return;
		}
		if (waiting == null) {
			rest -= pace;
			if (rest <= 0 || forced != null) {
				waiting = forced != null ? forced : BossRules.pick(bossKind(), phase(), dist, last, lastBig, normals, RandomGenerator.getDefault());
				forced = null;
				waitingTicks = 0;
			}
		}
		if (waiting != null && waiting.center && Math.hypot(home.x - getX(), home.z - getZ()) > 3 && waitingTicks++ < 60) {
			walkTo(home.x, home.z, 0.5 * pace, 2.5);
			return;
		}
		swivel(want, (4.5 + phase()) * pace);
		if (waiting != null) {
			waitingTicks++;
			if (Math.abs(wrap(want - face())) < 12 || waitingTicks > 90) begin(level, waiting, all, at, lure != null);
			return;
		}
		double speed = (0.15 + 0.03 * phase()) * pace * slowed();
		if (dist > 6.5) walkTo(at.x, at.z, speed, 6);
	}

	/** まきびし床。人形より効きは弱い。 */
	private double slowed() {
		double base = getAttributeBaseValue(Attributes.MOVEMENT_SPEED), now = getAttributeValue(Attributes.MOVEMENT_SPEED);
		return base <= 0 ? 1 : Math.max(0.65, Math.min(1, now * now / (base * base)));
	}

	private void walkTo(double x, double z, double speed, double stop) {
		double dx = x - getX(), dz = z - getZ(), d = Math.hypot(dx, dz);
		if (d <= stop) return;
		swivel(BossRules.yawTo(dx, dz), 7);
		double k = Math.min(speed, d) / d;
		shift(dx * k, dz * k);
		if (age % (speed > 0.3 ? 5 : 11) == 0) {
			switch (bossKind()) {
				case CLERK -> sound(SoundEvents.WOOD_STEP, 1.2f, 0.5f);
				case SMITH -> sound(SoundEvents.IRON_GOLEM_STEP, 1.8f, 0.6f);
				case STATION -> sound(SoundEvents.PISTON_CONTRACT, 0.7f, 0.6f);
			}
		}
	}

	/** おとり・よび鈴。同じ物には一度しかだまされない。 */
	private Vec3 lure(ServerLevel level) {
		Vec3 d = MoveInit.decoyNear(level, position(), 24);
		if (d == null) d = WeaponInit.bellNear(level, position(), 24);
		return d == null || fooled != null && fooled.distanceToSqr(d) < 0.25 ? null : d;
	}

	private void begin(ServerLevel level, BossMove m, List<ServerPlayer> all, Vec3 at, boolean lured) {
		if (lured) fooled = at;
		blind = 0;
		waiting = null;
		last = m;
		if (m.big) {
			lastBig = m;
			normals = 0;
		} else {
			normals++;
		}
		go(MOVE, m);
		lastSeen = at;
		step(level, all, lured);
		sound(windup(m), 2.2f, m.big ? 0.5f : 0.8f);
		if (m.big) sound(roar(), 3, 0.7f);
	}

	private static SoundEvent windup(BossMove m) {
		return switch (m) {
			case BEADS, LEDGER, TALLY -> SoundEvents.BAMBOO_WOOD_HIT;
			case SLIPS -> SoundEvents.BOOK_PAGE_TURN;
			case TEATIME -> SoundEvents.BUCKET_FILL;
			case COALS, BREATH -> SoundEvents.FIRECHARGE_USE;
			case STEAM, DEPART, WHISTLE -> SoundEvents.FIRE_EXTINGUISH;
			case LAMPS -> SoundEvents.BEACON_POWER_SELECT;
			case EXPRESS -> SoundEvents.BELL_BLOCK;
			default -> SoundEvents.GRINDSTONE_USE;
		};
	}

	/** 次の予兆を置く。 */
	private void step(ServerLevel level, List<ServerPlayer> all, boolean lured) {
		BossMove m = move();
		List<double[]> targets = new ArrayList<>();
		if (lastSeen != null) targets.add(new double[] {lastSeen.x, lastSeen.y, lastSeen.z});
		if (!lured) for (ServerPlayer p : all) {
			if (p != target && !concealed(level, p)) targets.add(new double[] {p.getX(), p.getY(), p.getZ()});
		}
		if (targets.isEmpty()) targets.add(new double[] {getX(), home.y, getZ()});
		// 空中の人には、その下の床へ
		if (m == BossMove.SLIPS || m == BossMove.COALS) for (double[] t : targets) t[1] = floor(level, t);
		if (m == BossMove.LEAP) {
			double[] to = ground.nearest(targets.get(0)[0], targets.get(0)[2]);
			targets.set(0, new double[] {to[0], home.y, to[1]});
			leapFrom = position();
			leapTo = new Vec3(to[0], home.y, to[1]);
		}
		double half = arena == null ? 30 : Math.min(arena.getXsize(), arena.getZsize()) / 2 - 2;
		double run = ground.run(getX(), getZ(), face(), 32);
		List<Zone> zones = new ArrayList<>();
		for (Zone z : BossRules.zones(m, stepIndex, new BossRules.Scene(getX(), home.y, getZ(), face(), home.x, home.z, half, phase(), run, targets, RandomGenerator.getDefault()))) {
			zones.add(z.shape() == Shape.BALL ? cut(level, z) : z);
		}
		stepIndex++;
		for (Zone z : zones) live.add(new Live(z));
		if (m == BossMove.BREATH || m == BossMove.ARMS) spin = zones.get(0);
		if (m == BossMove.CARRY || m == BossMove.DEPART) {
			rushLeft = zones.get(0).a() - 2;
			rushYaw = face();
		}
		send(level, false, zones);
	}

	private double floor(ServerLevel level, double[] t) {
		Vec3 from = new Vec3(t[0], t[1] + 0.3, t[2]);
		BlockHitResult hit = level.clip(new ClipContext(from, from.add(0, -34, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return hit.getType() == HitResult.Type.MISS ? home.y : hit.getLocation().y;
	}

	/** 玉の道を、壁に当たる所までにする。 */
	private Zone cut(ServerLevel level, Zone z) {
		double[] e = z.ball(z.start() + z.a() / Math.max(0.01, z.speed()) + 1);
		Vec3 from = new Vec3(z.x(), z.y(), z.z()), to = new Vec3(e[0], e[1], e[2]);
		BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (hit.getType() == HitResult.Type.MISS) return z;
		float a = (float) Math.max(1, hit.getLocation().distanceTo(from));
		return new Zone(z.shape(), z.look(), z.x(), z.y(), z.z(), z.yaw(), a, z.b(), z.c(), z.lo(), z.hi(), z.start(), z.start() + (int) Math.ceil(a / z.speed()), z.speed(), z.damage(), z.flags());
	}

	private void send(ServerLevel level, boolean clear, List<Zone> zones) {
		ZonesPayload payload = new ZonesPayload(getId(), clear, zones);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(home) < 160 * 160 && ServerPlayNetworking.canSend(p, ZonesPayload.TYPE)) ServerPlayNetworking.send(p, payload);
		}
	}

	private void wipe(ServerLevel level) {
		live.clear();
		send(level, true, List.of());
	}

	private void moving(ServerLevel level, List<ServerPlayer> all, float pace) {
		BossMove m = move();
		if (m == null) {
			calm(20);
			return;
		}
		double before = clock;
		clock += pace;
		choose(level, all);
		if (target != null) lastSeen = target.position();
		// 次の一手がまだ残っている間は、相手へ向き直る
		if (stepIndex < m.steps.length && lastSeen != null && !m.big) swivel(BossRules.yawTo(lastSeen.x - getX(), lastSeen.z - getZ()), 7 * pace);
		if (stepIndex < m.steps.length && clock >= m.steps[stepIndex]) step(level, all, false);
		if (spin != null) {
			double aim = m == BossMove.ARMS ? spin.yawAt(clock) - 90 : spin.yawAt(clock);
			if (clock <= spin.end()) swivel(aim, 9);
		}
		if (rushLeft > 0 && clock >= BossRules.RUSH_AT) {
			double go = Math.min(rushLeft, BossRules.RUSH * (clock - Math.max(before, BossRules.RUSH_AT)));
			rushLeft -= go;
			double r = Math.toRadians(rushYaw), x = getX(), z = getZ();
			Vec3 d = OutfitInit.restrict(this, new Vec3(-Math.sin(r) * go, 0, Math.cos(r) * go));
			if (ground.fits(x + d.x, z + d.z)) setPos(x + d.x, home.y, z + d.z);
			else rushLeft = 0;
			if (age % 3 == 0) sound(bossKind() == BossKind.STATION ? SoundEvents.MINECART_RIDING : SoundEvents.WOOD_STEP, 1.5f, 0.7f);
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 4, 1.2, 0.2, 1.2, 0.02);
		}
		if (leapTo != null) {
			double k = (clock - BossRules.LEAP_UP) / (BossRules.LEAP_DOWN - BossRules.LEAP_UP);
			if (k > 0 && k < 1) {
				setPos(leapFrom.x + (leapTo.x - leapFrom.x) * k, home.y + 4 * k * (1 - k) * BossRules.LEAP_HEIGHT, leapFrom.z + (leapTo.z - leapFrom.z) * k);
			} else if (k >= 1) {
				setPos(leapTo.x, home.y, leapTo.z);
				leapTo = null;
			}
		}
		if (clock >= m.ticks) {
			setPos(getX(), home.y, getZ());
			calm(BossRules.rest(m, phase()));
		}
	}

	private void shifting(ServerLevel level, List<ServerPlayer> all) {
		clock++;
		if (clock == 12 || clock == 20 || clock == 26) sound(SoundEvents.CHAIN_BREAK, 2, 0.5f);
		if (clock == 32) {
			sound(roar(), 4, 0.5f);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.7f);
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 3, getZ(), 4, 1.5, 1, 1.5, 0);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 3, getZ(), 50, 1.4, 1.4, 1.4, 0.05);
			// 傷はつけず、近くの人を押し離す
			for (ServerPlayer p : all) if (p.distanceToSqr(this) < 81 && !BossInit.busy(p)) shove(p, p.getX() - getX(), p.getZ() - getZ(), 1.1, 0.4);
			summon(level);
			repair();
		}
		if (clock >= BossRules.SHIFT) {
			normals = 9;
			calm(6);
		}
	}

	private void summon(ServerLevel level) {
		GuardKind[] kinds = switch (bossKind()) {
			case CLERK -> new GuardKind[] {GuardKind.SWEEPER, GuardKind.SHIELD, GuardKind.SWEEPER};
			case SMITH -> new GuardKind[] {GuardKind.RAMMER, GuardKind.SWEEPER, GuardKind.SENTRY};
			case STATION -> new GuardKind[] {GuardKind.ARCHER, GuardKind.SWEEPER, GuardKind.SWEEPER};
		};
		helpers.removeIf(g -> !g.isAlive() || g.isRemoved());
		int n = BossRules.helpers(players);
		for (int i = 0; i < n && helpers.size() < n; i++) {
			double a = Math.toRadians(face() + 120 + 120.0 * i / Math.max(1, n - 1));
			double[] at = ground.nearest(home.x - Math.sin(a) * 14, home.z + Math.cos(a) * 14);
			Vec3 pos = new Vec3(at[0], home.y, at[1]);
			GuardEntity g = Guards.spawn(level, pos, kinds[i], List.of(pos, home));
			g.march(home);
			helpers.add(g);
			level.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 1, pos.z, 16, 0.4, 0.7, 0.4, 0.02);
		}
	}

	// ===== 当てる =====

	private void zones(ServerLevel level, List<ServerPlayer> all, float pace) {
		if (live.isEmpty()) return;
		for (var it = live.iterator(); it.hasNext();) {
			Live l = it.next();
			double before = l.t;
			l.t += pace;
			Zone z = l.zone;
			if (before < z.start() && l.t >= z.start()) impact(level, z);
			if (before > z.end()) {
				it.remove();
				continue;
			}
			if (!z.active(l.t)) continue;
			for (ServerPlayer p : all) {
				if (BossInit.busy(p)) continue;
				Double next = l.struck.get(p.getUUID());
				if (next != null && (!z.has(Zone.BURN) || l.t < next)) continue;
				if (!z.hits(l.t, pace, p.getX(), p.getY(), p.getZ(), p.getBbHeight())) continue;
				if (z.shape() != Shape.BALL && z.has(Zone.COVER) && covered(level, z, p)) continue;
				l.struck.put(p.getUUID(), l.t + 20);
				strike(level, p, z);
			}
		}
	}

	/** 柱や床の陰にいるか。 */
	private boolean covered(ServerLevel level, Zone z, ServerPlayer p) {
		Vec3 from = new Vec3(z.x(), z.y() + 3, z.z()), to = p.position().add(0, p.getBbHeight() * 0.6, 0);
		return OutfitInit.sightBlocked(level, from, to)
			|| level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
	}

	private void strike(ServerLevel level, ServerPlayer p, Zone z) {
		boolean burn = z.has(Zone.BURN);
		if (!burn && grace.containsKey(p.getUUID())) return;
		float amount = z.damage() * (1 + 0.1f * phase());
		Vec3 from = new Vec3(z.x(), z.y(), z.z());
		DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(PUPPET), this);
		boolean hurt = p.hurtServer(level, source, WeaponInit.shielded(p, from, OutfitInit.thiefDamage(p, amount)));
		if (!hurt || burn) return;
		// 重なった攻撃で一度に倒れないように
		grace.put(p.getUUID(), age + 14);
		double[] d = z.push(p.getX(), p.getZ());
		shove(p, d[0], d[1], z.damage() >= 6 ? 0.9 : 0.45, z.damage() >= 6 ? 0.38 : 0.2);
	}

	private static void shove(ServerPlayer p, double dx, double dz, double flat, double up) {
		double len = Math.hypot(dx, dz);
		if (len < 1.0e-4) return;
		p.setDeltaMovement(dx / len * flat, up, dz / len * flat);
		p.hurtMarked = true;
	}

	/** 当たり始めの音と粒。 */
	private void impact(ServerLevel level, Zone z) {
		double r = z.shape() == Shape.DISC ? z.a() : 1;
		SoundEvent s = switch (z.look()) {
			case HAMMER -> z.shape() == Shape.BAR ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.ANVIL_LAND;
			case SHOCK -> SoundEvents.MACE_SMASH_GROUND_HEAVY;
			case WIND -> SoundEvents.PLAYER_ATTACK_SWEEP;
			case BEAD -> z.shape() == Shape.WALL ? SoundEvents.BAMBOO_WOOD_FALL : SoundEvents.BAMBOO_WOOD_BREAK;
			case TEA -> SoundEvents.BUCKET_EMPTY;
			case PAPER -> SoundEvents.BOOK_PAGE_TURN;
			case FIRE -> SoundEvents.BLAZE_SHOOT;
			case COAL -> SoundEvents.FIREWORK_ROCKET_BLAST;
			case STEAM -> SoundEvents.FIRE_EXTINGUISH;
			case TRAIN -> SoundEvents.MINECART_RIDING;
			case LANTERN -> SoundEvents.FIREWORK_ROCKET_LAUNCH;
			case SOUND -> SoundEvents.GEYSER_ERUPTION_START;
		};
		level.playSound(null, z.x(), z.y() + 1, z.z(), s, SoundSource.HOSTILE, z.damage() >= 6 ? 2.5f : 1.1f, z.damage() >= 7 ? 0.6f : 0.9f);
		if (z.shape() != Shape.DISC || z.look() == Zone.Look.SOUND) return;
		var particle = z.look() == Zone.Look.COAL || z.look() == Zone.Look.FIRE ? ParticleTypes.FLAME : z.look() == Zone.Look.STEAM || z.look() == Zone.Look.TEA ? ParticleTypes.CLOUD : ParticleTypes.POOF;
		level.sendParticles(particle, z.x(), z.y() + 0.2, z.z(), (int) Math.min(120, 14 + r * r), r * 0.45, 0.15, r * 0.45, 0.04);
	}

	// ===== 受ける =====

	private void repair() {
		float max = (float) (lifeMax() * BossRules.WEAK_SHARE);
		java.util.Arrays.fill(weak, max);
		syncWeak();
	}

	private void syncWeak() {
		float max = (float) (lifeMax() * BossRules.WEAK_SHARE);
		int bits = 0;
		for (int i = 0; i < weak.length; i++) bits |= Math.max(0, Math.min(100, (int) Math.ceil(weak[i] / max * 100))) << i * 8;
		entityData.set(DATA_WEAK, bits);
	}

	/** 弱点の今の位置。 */
	public Vec3 weakAt(int i) {
		BossKind.Weak w = bossKind().weak[i];
		double r = Math.toRadians(yBodyRot), drop = state() == KNEEL ? 0.8 : 0;
		// +x は本人の左（yaw 0 で東）
		return position().add(w.x() * Math.cos(r) - w.z() * Math.sin(r), w.y() - drop, w.x() * Math.sin(r) + w.z() * Math.cos(r));
	}

	/** 照準が通っている、まだ壊れていない弱点。無ければ -1。 */
	private int aimed(ServerPlayer p, boolean melee) {
		Vec3 eye = p.getEyePosition(), dir = amaguri.karakuri.Aim.dir(p);
		int best = -1;
		double near = Double.MAX_VALUE;
		for (int i = 0; i < weak.length; i++) {
			if (weak[i] <= 0) continue;
			Vec3 at = weakAt(i), d = at.subtract(eye);
			// 体の向こう側の弱点には届かない
			Vec3 out = at.subtract(position()).multiply(1, 0, 1);
			if (out.lengthSqr() > 0.01 && out.normalize().dot(eye.subtract(at).multiply(1, 0, 1).normalize()) < -0.1) continue;
			double along = d.dot(dir), off = d.subtract(dir.scale(Math.max(0, along))).length(), r = bossKind().weak[i].r();
			if (along < 0 || off > r + (melee ? 1.1 : 0.3) || melee && d.length() > 6.5) continue;
			if (off < near) {
				near = off;
				best = i;
			}
		}
		return best;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		int s = state();
		if (s == SLEEP || s == WAKE || s == SHIFT || !isAlive() || amount <= 0) return false;
		ServerPlayer p = source.getEntity() instanceof ServerPlayer q ? q : null;
		// 壁・落下・火などでは傷つかない。罠（まきびし）は持ち主なしの爆発として届く
		if (p == null && !source.is(DamageTypeTags.IS_EXPLOSION)) return false;
		boolean melee = p != null && source.getDirectEntity() == p;
		int hit = p == null ? -1 : aimed(p, melee);
		if (melee && GuardLogic.isBehind(yBodyRot, p.getX() - getX(), p.getZ() - getZ())) amount *= BossRules.BACK_POWER;
		if (s == KNEEL) amount *= BossRules.KNEEL_POWER;
		if (hit >= 0) amount *= BossRules.WEAK_POWER;
		// 段階の境目で止める
		double floor = BossRules.floor(phase(), lifeMax());
		float factor = Math.max(0.01f, OutfitInit.guardDamage(this, 1));
		if (floor > 0) amount = (float) Math.min(amount, Math.max(0.5, getHealth() - floor) / factor);
		float before = getHealth();
		if (!super.hurtServer(level, source, amount) || !isAlive()) return !isAlive();
		float dealt = before - getHealth();
		if (floor > 0 && getHealth() <= floor + 0.6) {
			advance(level);
			return true;
		}
		if (hit >= 0 && s != KNEEL && guarded <= 0) {
			weak[hit] -= dealt;
			if (weak[hit] <= 0) crack(level, hit);
			syncWeak();
		}
		return true;
	}

	private void advance(ServerLevel level) {
		entityData.set(DATA_PHASE, phase() + 1);
		wipe(level);
		setPos(getX(), home.y, getZ());
		go(SHIFT, null);
		sound(SoundEvents.CHAIN_BREAK, 3, 0.6f);
		sound(SoundEvents.ANVIL_DESTROY, 1.5f, 0.6f);
	}

	/** 弱点が壊れた。出しかけの技もやめて、ひざをつく。 */
	private void crack(ServerLevel level, int i) {
		weak[i] = 0;
		guarded = BossRules.KNEEL + BossRules.GUARDED;
		wipe(level);
		setPos(getX(), home.y, getZ());
		go(KNEEL, null);
		Vec3 at = weakAt(i);
		sound(SoundEvents.SHIELD_BREAK.value(), 3, 0.6f);
		sound(SoundEvents.DECORATED_POT_SHATTER, 3, 0.6f);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 50, 0.4, 0.4, 0.4, 0.6);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !dead;
		super.die(source);
		if (!first || !(level() instanceof ServerLevel level) || !isDeadOrDying()) return;
		wipe(level);
		setPos(getX(), home.y, getZ());
		go(DYING, null);
		for (Mob g : helpers) {
			if (g.isRemoved()) continue;
			level.sendParticles(ParticleTypes.POOF, g.getX(), g.getY() + 0.8, g.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
			g.discard();
		}
		helpers.clear();
		// 親方のぶんの落とし物
		for (int i = 0; i < 5; i++) {
			double a = Math.PI * 2 * i / 5;
			LootInit.dropFromGuard(level, position().add(Math.cos(a) * 2.5, 0.5, Math.sin(a) * 2.5), GuardKind.DRUMMER);
		}
		BossInit.finale(this, level.getPlayers(p -> !p.hasDisconnected() && p.isAlive() && (arena == null || arena.inflate(4).contains(p.position()))));
	}

	/** ゆっくり崩れてから消える。 */
	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel level)) return;
		if (deathTime == 6) sound(roar(), 3, 0.4f);
		if (deathTime % 9 == 0 && deathTime < 44) {
			sound(SoundEvents.CHAIN_BREAK, 2, 0.5f + random.nextFloat() * 0.3f);
			level.sendParticles(ParticleTypes.EXPLOSION, getX() + random.nextGaussian() * 1.2, getY() + 1.5 + random.nextDouble() * 3.5, getZ() + random.nextGaussian() * 1.2, 1, 0, 0, 0, 0);
		}
		if (deathTime == 44) {
			sound(SoundEvents.ANVIL_LAND, 3, 0.4f);
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6f);
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.3, getZ(), 120, 3, 0.2, 3, 0.08);
		}
		if (deathTime < BossRules.DYING) return;
		sound(SoundEvents.GENERIC_EXPLODE.value(), 2.5f, 0.6f);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.5, getZ(), 1, 0, 0, 0, 0);
		remove(Entity.RemovalReason.KILLED);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (level() instanceof ServerLevel) {
			for (Mob g : helpers) if (!g.isRemoved()) g.discard();
			helpers.clear();
			live.clear();
		}
		super.remove(reason);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return bossKind() == BossKind.CLERK ? SoundEvents.WOOD_HIT : bossKind() == BossKind.SMITH ? SoundEvents.NETHERITE_BLOCK_HIT : SoundEvents.IRON_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ANVIL_DESTROY;
	}
}
