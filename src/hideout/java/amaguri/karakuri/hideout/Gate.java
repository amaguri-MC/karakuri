package amaguri.karakuri.hideout;

import amaguri.karakuri.mission.MansionBlocks;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 操り座敷のからくり扉・席の灯り・見張り灯。サーバースレッド専用。
 * 当たりは見えない壁のブロック、見た目は保存しない表示用の実体。どちらも毎 tick 開き具合に合わせ直すので、再起動してもずれない。
 */
final class Gate {
	/** 保存されない表示用の実体（画面側にはバニラの block_display として届く）。 */
	private static final class Prop extends Display.BlockDisplay {
		Prop(Level level, double x, double y, double z) {
			super(EntityTypes.BLOCK_DISPLAY, level);
			snapTo(x, HideoutShip.BASE_Y + y, z, 0f, 0f);
		}

		@Override
		public boolean shouldBeSaved() {
			return false;
		}

		void pose(BlockState block, Vector3f shift, Quaternionf turn, Vector3f scale, int ticks, int light) {
			CompoundTag tag = new CompoundTag();
			BlockState.CODEC.encodeStart(NbtOps.INSTANCE, block).result().ifPresent(t -> tag.put("block_state", t));
			Transformation.CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(shift, turn, scale, new Quaternionf())).result()
				.ifPresent(t -> tag.put("transformation", t));
			tag.putInt("interpolation_duration", ticks);
			tag.putInt("start_interpolation", 0);
			CompoundTag bright = new CompoundTag();
			bright.putInt("sky", 0);
			bright.putInt("block", light);
			tag.put("brightness", bright);
			readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level().registryAccess(), tag));
		}
	}

	private static final int SEATS = HideoutPlan.SEATS.size();
	private static final int LOOK = 10;

	/** 見張り灯の位置と、灯りを組む部品（首からのずれと大きさ）。最後がレンズ。 */
	private static final double[][] EYES = {{-2.35, 6.2, -1.3}, {3.35, 6.2, -1.3}};
	private static final float[][] HEAD = {{0, 0, 0, 0.42f, 0.38f, 0.46f}, {0, 0.22f, 0.06f, 0.54f, 0.07f, 0.62f}, {0, 0, 0.26f, 0.3f, 0.28f, 0.08f}};

	/** 出している実体の全部。1つでも消えたら全部を出し直す。 */
	private static final List<Prop> ALL = new ArrayList<>();
	/** GatePlan.PARTS と同じ順。 */
	private static final List<Prop> LEAVES = new ArrayList<>();
	/** 席ごとに表と裏の2つ。 */
	private static final List<Prop> LAMPS = new ArrayList<>();
	private static final List<Prop> WATCH = new ArrayList<>();
	private static final boolean[] LIT = new boolean[SEATS];

	private static int open, hold, age, shown;
	private static boolean opening;

	private Gate() {}

	static void reset() {
		ALL.clear();
		LEAVES.clear();
		LAMPS.clear();
		WATCH.clear();
		open = hold = age = shown = 0;
		opening = false;
	}

	/** 飛行船に人がいる間、毎 tick。 */
	static void tick(ServerLevel level) {
		if (!level.isLoaded(new BlockPos(GatePlan.X1, HideoutShip.BASE_Y, GatePlan.Z1))
			|| !level.isLoaded(new BlockPos(GatePlan.X2, HideoutShip.BASE_Y, GatePlan.Z1))) return;
		age++;
		boolean near = false, wide = false, occupied = false;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.hasDisconnected()) continue;
			double y = p.getY() - HideoutShip.BASE_Y;
			near |= GatePlan.near(p.getX(), y, p.getZ(), false);
			wide |= GatePlan.near(p.getX(), y, p.getZ(), true);
			AABB b = p.getBoundingBox();
			occupied |= GatePlan.inside(b.minX, b.minY - HideoutShip.BASE_Y, b.minZ, b.maxX, b.maxY - HideoutShip.BASE_Y, b.maxZ);
		}
		hold = GatePlan.hold(hold, near || occupied, wide);
		int before = open;
		open = GatePlan.step(open, hold, occupied);
		wall(level, new BlockPos(0, HideoutShip.BASE_Y, 0), GatePlan.solid(open));
		if (open != before) sound(level, open, open > before);

		if (ALL.isEmpty() || ALL.stream().anyMatch(Entity::isRemoved)) {
			build(level);
			return;
		}
		if (open != before) {
			boolean way = open > before;
			// 2 tick 先の形へ動かし続ける
			if (open % 2 == 0 || way != opening || open - before > 1) leaves(Math.max(0, Math.min(GatePlan.LENGTH, open + (way ? 2 : -2))), 2);
			opening = way;
		}
		for (int i = 0; i < SEATS; i++) if (LIT[i] != Operators.taken(i)) lamp(i, 5);
		if (age % LOOK == 0) watch(level, LOOK);
	}

	/** 開口部を見えない壁でふさぐ・開ける。違うマスだけ置く。 */
	static void wall(ServerLevel level, BlockPos base, boolean solid) {
		BlockState want = (solid ? Blocks.BARRIER : Blocks.AIR).defaultBlockState();
		for (int y = GatePlan.Y1; y <= GatePlan.Y2; y++)
			for (int z = GatePlan.Z1; z <= GatePlan.Z2; z++)
				for (int x = GatePlan.X1; x <= GatePlan.X2; x++) {
					BlockPos pos = base.offset(x, y, z);
					if (level.getBlockState(pos) != want) level.setBlock(pos, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
	}

	private static void sound(ServerLevel level, int p, boolean up) {
		if (up) {
			switch (p) {
				case 1 -> play(level, SoundEvents.VAULT_INSERT_ITEM, 0.9f, 0.7f);
				case 4 -> play(level, SoundEvents.CHAIN_PLACE, 0.8f, 0.6f);
				case 7 -> play(level, SoundEvents.PISTON_CONTRACT, 0.5f, 0.7f);
				case 12 -> play(level, SoundEvents.IRON_DOOR_OPEN, 0.7f, 0.6f);
				case GatePlan.LENGTH - 2 -> play(level, SoundEvents.HEAVY_CORE_PLACE, 0.9f, 0.6f);
				default -> {
				}
			}
		} else {
			switch (p) {
				case GatePlan.LENGTH - 1 -> play(level, SoundEvents.CHAIN_PLACE, 0.8f, 0.5f);
				case 18 -> play(level, SoundEvents.PISTON_EXTEND, 0.5f, 0.6f);
				case 9 -> play(level, SoundEvents.IRON_DOOR_CLOSE, 0.8f, 0.6f);
				case 1 -> play(level, SoundEvents.VAULT_CLOSE_SHUTTER, 1f, 0.7f);
				default -> {
				}
			}
		}
	}

	private static void play(ServerLevel level, SoundEvent s, float volume, float pitch) {
		level.playSound(null, 0.5, HideoutShip.BASE_Y + 3.5, -3.0, s, SoundSource.BLOCKS, volume, pitch);
	}

	// ===== 見た目 =====

	private static void build(ServerLevel level) {
		ALL.forEach(Entity::discard);
		ALL.clear();
		LEAVES.clear();
		LAMPS.clear();
		WATCH.clear();
		for (GatePlan.Part p : GatePlan.PARTS) LEAVES.add(add(level, p.x(), p.y(), p.z()));
		shown = -1;
		leaves(open, 0);
		BlockState brass = Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
		// 席の灯り（扉の上、表と裏）。並びは椅子の並びと同じ
		for (int i = 0; i < SEATS; i++) {
			double x = lampX(i);
			for (int face : new int[] {1, -1}) {
				double z = -3 + face * 1.04;
				box(add(level, x, 6.5, z), brass, 0.5f, 0.56f, 0.14f, 11);
				LAMPS.add(add(level, x, 6.5, z + face * 0.08));
			}
			lamp(i, 0);
		}
		// 見張り灯（天井から下がる首と、人を追う灯り）
		for (double[] e : EYES) {
			box(add(level, e[0], e[1] + 0.5, e[2]), Blocks.IRON_BLOCK.defaultBlockState(), 0.1f, 0.7f, 0.1f, 9);
			for (int i = 0; i < HEAD.length; i++) WATCH.add(add(level, e[0], e[1], e[2]));
		}
		watch(level, 0);
		// 位置と形が決まってから出す（一瞬だけ元の大きさで見えるのを防ぐ）
		for (Prop p : ALL) level.addFreshEntity(p);
	}

	static double lampX(int seat) {
		return 0.5 + HideoutPlan.SEATS.get(seat).x() * 0.36;
	}

	private static Prop add(ServerLevel level, double x, double y, double z) {
		Prop p = new Prop(level, x, y, z);
		ALL.add(p);
		return p;
	}

	private static void box(Prop p, BlockState block, float w, float h, float d, int light) {
		p.pose(block, new Vector3f(-w / 2, -h / 2, -d / 2), new Quaternionf(), new Vector3f(w, h, d), 0, light);
	}

	private static BlockState skin(GatePlan.Skin s) {
		return switch (s) {
			case WOOD -> Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
			case METAL -> Blocks.IRON_BLOCK.defaultBlockState();
			case TRIM -> Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
			case GOLD -> Blocks.GOLD_BLOCK.defaultBlockState();
			case GEAR -> MansionBlocks.GEAR.defaultBlockState();
		};
	}

	/** 部品を開き具合 p の形へ。今と同じ部品には何も送らない。 */
	private static void leaves(int p, int ticks) {
		for (int i = 0; i < LEAVES.size(); i++) {
			GatePlan.Part part = GatePlan.PARTS.get(i);
			if (shown >= 0 && part.dx(p) == part.dx(shown) && part.dy(p) == part.dy(shown) && part.turn(p) == part.turn(shown)) continue;
			Vector3f shift = new Vector3f((float) part.dx(p), (float) part.dy(p), 0);
			Quaternionf turn = new Quaternionf();
			Vector3f scale;
			if (part.skin() == GatePlan.Skin.GEAR) {
				// 歯車の模型は原点が中心、半径1、厚み 3/16
				if (part.sideways()) turn.rotateY((float) (Math.PI / 2));
				turn.rotateZ((float) Math.toRadians(part.turn(p)));
				scale = new Vector3f((float) part.w(), (float) part.w(), (float) (part.d() * 16 / 3));
			} else {
				scale = new Vector3f((float) part.w(), (float) part.h(), (float) part.d());
				shift.sub(scale.x / 2, scale.y / 2, scale.z / 2);
			}
			LEAVES.get(i).pose(skin(part.skin()), shift, turn, scale, ticks, 12);
		}
		shown = p;
	}

	private static void lamp(int seat, int ticks) {
		LIT[seat] = Operators.taken(seat);
		BlockState state = (LIT[seat] ? Blocks.OCHRE_FROGLIGHT : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
		for (int i = 0; i < 2; i++) {
			LAMPS.get(seat * 2 + i).pose(state, new Vector3f(-0.16f, -0.2f, -0.04f), new Quaternionf(), new Vector3f(0.32f, 0.4f, 0.08f), ticks, LIT[seat] ? 15 : 5);
		}
	}

	/** 一番近い人へ灯りを向ける。誰もいなければ左右を見回す。扉が閉じている間は橙、開いている間は緑。 */
	private static void watch(ServerLevel level, int ticks) {
		for (int e = 0; e < EYES.length; e++) {
			double[] at = EYES[e];
			double best = 12 * 12;
			Vector3f way = new Vector3f((float) Math.sin(age * 0.02 + e * Math.PI) * 0.8f, -0.6f, 1);
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator() || p.getZ() < -2.2) continue;
				double dx = p.getX() - at[0], dy = p.getEyeY() - HideoutShip.BASE_Y - at[1], dz = p.getZ() - at[2];
				double far = dx * dx + dy * dy + dz * dz;
				if (far >= best || far < 0.01) continue;
				best = far;
				way.set(dx, dy, dz);
			}
			way.normalize();
			Quaternionf turn = new Quaternionf().rotateY((float) Math.atan2(way.x, way.z)).rotateX((float) -Math.asin(way.y));
			for (int i = 0; i < HEAD.length; i++) {
				float[] h = HEAD[i];
				boolean lens = i == HEAD.length - 1;
				BlockState block = lens ? (open > 0 ? Blocks.VERDANT_FROGLIGHT : Blocks.OCHRE_FROGLIGHT).defaultBlockState()
					: i == 0 ? Blocks.CUT_COPPER.waxed().exposed().defaultBlockState() : Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
				Vector3f shift = turn.transform(new Vector3f(h[0] - h[3] / 2, h[1] - h[4] / 2, h[2] - h[5] / 2));
				WATCH.get(e * HEAD.length + i).pose(block, shift, new Quaternionf(turn), new Vector3f(h[3], h[4], h[5]), ticks, lens ? 15 : 11);
			}
		}
	}
}
