package amaguri.karakuri.hideout;

import amaguri.karakuri.Realms;
import amaguri.karakuri.move.MoveInit;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 操り座敷の3脚に座る「本人」と、人形へ伸びる光る糸。サーバースレッド専用。
 * 本人はバニラの Mannequin（本人のプロフィール）。座る姿勢はクライアント側で、様子は首の角度で伝える。
 */
final class Operators {
	/** 首の角度で様子を伝える（クライアントの OperatorPoseMixin が読む）。 */
	private static final float CALM = 10f, BUSY = -20f, DOWN = 45f;
	private static final int BUSY_TICKS = 30;

	private static final List<UUID> QUEUE = new ArrayList<>();
	private static final UUID[] SEATS = new UUID[HideoutPlan.SEATS.size()];
	private static final Chair[] CHAIRS = new Chair[HideoutPlan.SEATS.size()];
	private static final Map<UUID, Integer> BUSY_UNTIL = new HashMap<>();
	/** 人形の台と肘掛けの糸車など、いつもある飾り。 */
	private static final List<Entity> DECOR = new ArrayList<>();
	private static int ticks;
	private static boolean hooked;

	/** 1脚ぶんの実体。 */
	private static final class Chair {
		UUID owner;
		float mood;
		Mannequin body;
		final List<Entity> threads = new ArrayList<>();

		void discard() {
			if (body != null) body.discard();
			threads.forEach(Entity::discard);
		}
	}

	private Operators() {}

	static void reset() {
		QUEUE.clear();
		BUSY_UNTIL.clear();
		DECOR.clear();
		java.util.Arrays.fill(SEATS, null);
		java.util.Arrays.fill(CHAIRS, null);
	}

	/** 道具を使ったことを知る。他の担当の登録を残すため、全部の init の後で1回だけ重ねる。 */
	static void hook() {
		if (hooked) return;
		hooked = true;
		Consumer<ServerPlayer> before = MoveInit.onAbility;
		MoveInit.onAbility = p -> {
			before.accept(p);
			BUSY_UNTIL.put(p.getUUID(), ticks + BUSY_TICKS);
		};
	}

	/**
	 * 椅子を割り当てる。queue は入った順。居なくなった人の席は空け、空席は待っている順に埋める。
	 * 座っている人は席を移らない。
	 */
	static void assign(List<UUID> queue, UUID[] seats, Collection<UUID> present) {
		queue.removeIf(id -> !present.contains(id));
		for (UUID id : present) if (!queue.contains(id)) queue.add(id);
		for (int i = 0; i < seats.length; i++) if (seats[i] != null && !present.contains(seats[i])) seats[i] = null;
		List<UUID> taken = java.util.Arrays.asList(seats);
		for (UUID id : queue) {
			int free = taken.indexOf(null);
			if (free < 0) break;
			if (!taken.contains(id)) seats[free] = id;
		}
	}

	/** 毎 tick、誰がどの椅子かを決める（船が無人でも順番を保つ）。 */
	static void tick(MinecraftServer server) {
		ticks++;
		List<UUID> present = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.hasDisconnected() && Realms.ours(p.level()) && HideoutInit.isStashed(p)) present.add(p.getUUID());
		}
		assign(QUEUE, SEATS, present);
		BUSY_UNTIL.values().removeIf(until -> until <= ticks);
	}

	/** 飛行船に人がいる間、椅子の実体を割り当てに合わせる。 */
	static void upkeep(ServerLevel level) {
		if (DECOR.isEmpty() || DECOR.stream().anyMatch(Entity::isRemoved)) {
			DECOR.forEach(Entity::discard);
			DECOR.clear();
			decorate(level);
		}
		MinecraftServer server = level.getServer();
		for (int i = 0; i < SEATS.length; i++) {
			ServerPlayer p = SEATS[i] == null ? null : server.getPlayerList().getPlayer(SEATS[i]);
			Chair c = CHAIRS[i];
			// 人が替わった・実体が消えた時は丸ごと出し直す
			if (c != null && (p == null || !c.owner.equals(p.getUUID()) || c.body.isRemoved() || c.threads.stream().anyMatch(Entity::isRemoved))) {
				c.discard();
				CHAIRS[i] = c = null;
			}
			if (p == null) continue;
			float mood = mood(p);
			if (c == null) {
				Mannequin body = body(level, i, p);
				if (body == null) continue;
				c = CHAIRS[i] = new Chair();
				c.owner = p.getUUID();
				c.body = body;
				c.mood = Float.NaN;
			}
			if (c.mood != mood) {
				c.mood = mood;
				c.body.setXRot(mood);
				c.threads.forEach(Entity::discard);
				c.threads.clear();
				threads(level, i, mood, c.threads);
			}
		}
	}

	private static float mood(ServerPlayer p) {
		// 倒れた（死亡画面か、屋敷で観戦になった）
		if (!p.isAlive() || p.isSpectator() && Realms.mission(p.level())) return DOWN;
		return BUSY_UNTIL.containsKey(p.getUUID()) ? BUSY : CALM;
	}

	/** 保存から戻った実体と区別する。 */
	static boolean owns(Entity e) {
		if (DECOR.contains(e)) return true;
		for (Chair c : CHAIRS) if (c != null && (c.body == e || c.threads.contains(e))) return true;
		return false;
	}

	static void speak(ServerPlayer p, int seat) {
		UUID owner = SEATS[seat];
		ServerPlayer o = owner == null ? null : p.level().getServer().getPlayerList().getPlayer(owner);
		String line = o == null ? "空いた操り椅子。糸は静かに垂れている"
			: o == p ? "今、糸を握っているのは君だ"
			: "この糸の先では、" + o.getName().getString() + "の人形が動いている";
		p.sendOverlayMessage(Component.literal(line));
	}

	private static Mannequin body(ServerLevel level, int i, ServerPlayer p) {
		Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.EVENT);
		if (m == null) return null;
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("immovable", true);
		tag.putBoolean("hide_description", true);
		// 本人が隠している外側の層とマントは、椅子でも隠す
		ListTag hidden = new ListTag();
		for (PlayerModelPart part : PlayerModelPart.values()) {
			if (!p.isModelPartShown(part)) hidden.add(StringTag.valueOf(part.getSerializedName()));
		}
		tag.put("hidden_layers", hidden);
		m.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
		m.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
		HideoutPlan.Seat s = HideoutPlan.SEATS.get(i);
		// 腰が座面に乗る高さ。背もたれに埋まらないよう少し前へ
		m.snapTo(s.x() + 0.5, HideoutShip.BASE_Y + 0.92, s.z() + 0.68, s.yaw(), CALM);
		m.setYHeadRot(s.yaw());
		m.setYBodyRot(s.yaw());
		m.setNoGravity(true);
		m.setInvulnerable(true);
		m.setSilent(true);
		m.setCustomName(Component.literal(p.getName().getString()));
		m.setCustomNameVisible(true);
		m.addTag(HideoutShip.TAG);
		spawn(level, m);
		return m;
	}

	private static void spawn(ServerLevel level, Entity e) {
		HideoutShip.SPAWNING = true;
		level.addFreshEntity(e);
		HideoutShip.SPAWNING = false;
	}

	/** 手元→頭上の滑車→人形の台、の糸を両手ぶん。 */
	private static void threads(ServerLevel level, int i, float mood, List<Entity> out) {
		HideoutPlan.Seat s = HideoutPlan.SEATS.get(i);
		double yaw = Math.toRadians(s.yaw());
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		BlockState state = (mood == DOWN ? Blocks.WOOL.gray() : mood == BUSY ? Blocks.SEA_LANTERN : Blocks.OCHRE_FROGLIGHT).defaultBlockState();
		float width = mood == BUSY ? 0.05f : 0.018f;
		int light = mood == DOWN ? 4 : 15;
		// 人形の側の結び目（中の席は頭、左右の席は同じ側の手と肩）
		double[][] ends = i == 0 ? new double[][] {{-0.12, 3.3}, {0.12, 3.3}}
			: i == 1 ? new double[][] {{-0.48, 2.05}, {-0.25, 2.6}} : new double[][] {{0.25, 2.6}, {0.48, 2.05}};
		for (int hand = 0; hand < 2; hand++) {
			double side = hand == 0 ? -0.3 : 0.3;
			Vector3f from = new Vector3f((float) (s.x() + 0.5 + fz * side + fx * 0.5), 1.8f, (float) (s.z() + 0.68 - fx * side + fz * 0.5));
			Vector3f top = new Vector3f((float) (s.x() + 0.5 + side * 0.6), 8.4f, s.z() + 1.5f);
			Vector3f to = new Vector3f((float) (HideoutPlan.PUPPET_X + ends[hand][0]), (float) ends[hand][1], (float) HideoutPlan.PUPPET_Z);
			out.add(line(level, state, from, top, width, light));
			out.add(line(level, state, top, to, width, light));
		}
	}

	/** 中央の台の木の人形と、肘掛けの糸車、椅子の上の糸巻き。 */
	private static void decorate(ServerLevel level) {
		float px = (float) HideoutPlan.PUPPET_X, pz = (float) HideoutPlan.PUPPET_Z;
		BlockState wood = Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
		BlockState pale = Blocks.STRIPPED_BIRCH_WOOD.defaultBlockState();
		BlockState cloth = Blocks.WOOL.purple().defaultBlockState();
		BlockState brass = Blocks.GOLD_BLOCK.defaultBlockState();
		// 足・帯・胴・頭・腕（台の上面は y=1.5）
		for (int side : new int[] {-1, 1}) {
			part(level, wood, px + side * 0.12f, 1.5f, pz, 0.16f, 0.7f, 0.16f);
			part(level, wood, px + side * 0.36f, 2.3f, pz, 0.12f, 0.55f, 0.12f);
			part(level, brass, px + side * 0.36f, 2.82f, pz, 0.17f, 0.17f, 0.17f);
			part(level, pale, px + side * 0.46f, 2.02f, pz, 0.1f, 0.34f, 0.1f);
		}
		part(level, brass, px, 2.18f, pz, 0.46f, 0.1f, 0.3f);
		part(level, cloth, px, 2.28f, pz, 0.52f, 0.62f, 0.3f);
		part(level, pale, px, 2.94f, pz, 0.36f, 0.36f, 0.36f);
		part(level, Blocks.WOOL.black().defaultBlockState(), px, 3.26f, pz, 0.56f, 0.07f, 0.56f);
		lattice(level, Blocks.DARK_OAK_PLANKS.defaultBlockState());
		BlockState wheel = Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
			.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
		for (HideoutPlan.Seat s : HideoutPlan.SEATS) {
			for (int side : new int[] {-1, 1}) part(level, wheel, s.x() + 0.5f + side * 0.68f, 1.5f, s.z() + 0.6f, 0.34f, 0.42f, 0.42f);
			// 頭上の糸の束
			for (int k = -1; k <= 1; k++) {
				float x = s.x() + 0.5f + k * 0.14f, low = 6.0f + Math.floorMod(k, 3) * 0.45f;
				DECOR.add(line(level, Blocks.WOOL.white().defaultBlockState(), new Vector3f(x, 8.4f, s.z() + 1.3f), new Vector3f(x, low, s.z() + 1.3f), 0.012f, 12));
				part(level, k == 0 ? brass : Blocks.WOOL.red().defaultBlockState(), x, low - 0.18f, s.z() + 1.3f, 0.1f, 0.18f, 0.1f);
			}
		}
	}

	/** 奥の円い障子の桟。窓の丸みに合わせて長さを変える。 */
	private static void lattice(ServerLevel level, BlockState wood) {
		for (int x = -2; x <= 2; x += 1) {
			float half = (float) Math.sqrt(11 - x * x * 1.6);
			part(level, wood, 0.5f + x * 1.15f, 6.5f - half, -13.98f, 0.07f, half * 2, 0.04f);
		}
		for (int y = -2; y <= 2; y++) {
			float half = (float) Math.sqrt(11 - y * y * 1.6);
			part(level, wood, 0.5f, 6.47f + y * 1.15f, -13.98f, half * 2, 0.07f, 0.04f);
		}
	}

	/** 底の中心が (x,y,z) の小さな直方体。 */
	private static void part(ServerLevel level, BlockState state, float x, float y, float z, float w, float h, float d) {
		DECOR.add(display(level, state, x, y, z, new Vector3f(-w / 2, 0, -d / 2), new Quaternionf(), new Vector3f(w, h, d), 12));
	}

	/** a から b への細い角棒。 */
	private static Entity line(ServerLevel level, BlockState state, Vector3f a, Vector3f b, float width, int light) {
		Vector3f d = new Vector3f(b).sub(a);
		float length = d.length();
		Quaternionf turn = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), d.div(length));
		Vector3f shift = turn.transform(new Vector3f(-width / 2, 0, -width / 2));
		return display(level, state, a.x, a.y, a.z, shift, turn, new Vector3f(width, length, width), light);
	}

	private static Entity display(ServerLevel level, BlockState state, float x, float y, float z, Vector3f shift, Quaternionf turn,
			Vector3f scale, int light) {
		Entity e = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.EVENT);
		CompoundTag tag = new CompoundTag();
		var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		BlockState.CODEC.encodeStart(ops, state).result().ifPresent(t -> tag.put("block_state", t));
		Transformation.EXTENDED_CODEC.encodeStart(ops, new Transformation(shift, turn, scale, new Quaternionf())).result()
			.ifPresent(t -> tag.put("transformation", t));
		CompoundTag brightness = new CompoundTag();
		brightness.putInt("sky", light);
		brightness.putInt("block", light);
		tag.put("brightness", brightness);
		e.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
		e.snapTo(x, HideoutShip.BASE_Y + y, z, 0f, 0f);
		e.addTag(HideoutShip.TAG);
		spawn(level, e);
		return e;
	}
}
