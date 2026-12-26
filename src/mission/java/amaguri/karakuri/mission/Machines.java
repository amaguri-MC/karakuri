package amaguri.karakuri.mission;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 回る歯車・振り子・蒸気・動く足場・光の糸・刃。見た目は表示用の実体、当たりは計算で見る。 */
final class Machines {
	/** 中身を書き換えられる表示用の実体（画面側にはバニラの block_display として届く）。 */
	private static final class Prop extends Display.BlockDisplay {
		private final BlockState block;

		Prop(Level level, BlockState block, Vec3 at) {
			super(EntityTypes.BLOCK_DISPLAY, level);
			this.block = block;
			snapTo(at.x, at.y, at.z, 0f, 0f);
			addTag(Job.PROP_TAG);
		}

		/** 保存しない（異常終了しても残らない）。 */
		@Override
		public boolean shouldBeSaved() {
			return false;
		}

		/** ticks かけて次の姿勢へなめらかに動く。模型はどれも原点が回転の中心。 */
		void pose(Vector3f shift, Quaternionf turn, Vector3f scale, int ticks, int light) {
			CompoundTag tag = new CompoundTag();
			BlockState.CODEC.encodeStart(NbtOps.INSTANCE, block).result().ifPresent(t -> tag.put("block_state", t));
			Transformation.CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(shift, turn, scale, new Quaternionf())).result().ifPresent(t -> tag.put("transformation", t));
			tag.putInt("interpolation_duration", ticks);
			tag.putInt("start_interpolation", 0);
			tag.putFloat("view_range", 1.5f);
			CompoundTag bright = new CompoundTag();
			bright.putInt("sky", 0);
			bright.putInt("block", light);
			tag.put("brightness", bright);
			readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level().registryAccess(), tag));
		}
	}

	private static final class Flying {
		Prop prop;
		Vec3 velocity;
		double turn;
		Quaternionf base;
		float scale;
		int left = 40;
	}

	private static final class Foothold {
		Gadget gadget;
		int step, way = 1;
		final List<BlockPos> placed = new ArrayList<>();
	}

	private static final int SPIN = 20;

	private final ServerLevel level;
	private final int originX;
	private final List<Gadget> gadgets;
	private final Map<Gadget, List<Prop>> props = new HashMap<>();
	private final Map<MansionPlan.Fan, Prop> fans = new HashMap<>();
	private final List<Flying> flying = new ArrayList<>();
	private final List<Foothold> footholds = new ArrayList<>();
	private int age;

	Machines(ServerLevel level, MansionPlan plan, int originX) {
		this.level = level;
		this.originX = originX;
		this.gadgets = plan.gadgets;
		for (Gadget g : gadgets) {
			Vec3 at = at(g);
			switch (g.kind()) {
				case GEAR -> props.put(g, List.of(add(MansionBlocks.GEAR, at)));
				case PENDULUM -> props.put(g, List.of(add(MansionBlocks.ROD, at), add(MansionBlocks.GEAR, at)));
				case BEAM -> props.put(g, List.of(add(MansionBlocks.RAY, at)));
				case BLADE -> props.put(g, List.of(add(MansionBlocks.SAW, at)));
				case FOOTHOLD -> {
					Foothold f = new Foothold();
					f.gadget = g;
					f.step = (int) (Math.abs(g.reach()) * g.phase() / 180);
					footholds.add(f);
				}
				case STEAM -> {
				}
			}
		}
		for (MansionPlan.Duct d : plan.ducts) for (MansionPlan.Fan f : List.of(d.a(), d.b()))
			fans.put(f, add(MansionBlocks.FAN, new Vec3(originX + f.x(), MansionBuilder.BASE_Y + f.y(), f.z())));
		for (Gadget g : gadgets) turn(g, 0);
		spinFans(0);
	}

	private Vec3 at(Gadget g) {
		return new Vec3(originX + g.x(), MansionBuilder.BASE_Y + g.y(), g.z());
	}

	private Prop add(Block block, Vec3 at) {
		Prop p = new Prop(level, block.defaultBlockState(), at);
		level.addFreshEntity(p);
		return p;
	}

	/** 模型の軸(z)を axis へ向ける。 */
	private static Quaternionf facing(int axis) {
		return switch (axis) {
			case 0 -> new Quaternionf().rotateY((float) (Math.PI / 2));
			case 1 -> new Quaternionf().rotateX((float) (Math.PI / 2));
			default -> new Quaternionf();
		};
	}

	// ===== 仕掛けの位置（当たりと見た目で同じ式を使う） =====

	/** 光の糸の振れ。 */
	static double beamShift(Gadget g, double time) {
		return g.reach() * Math.sin(Math.PI * 2 * (time + g.phase()) / 100);
	}

	/** 刃の腕の角度（度）。 */
	static double bladeAngle(Gadget g, double time) {
		return g.phase() + g.speed() * time / 20;
	}

	/** 振り子の傾き（ラジアン）。 */
	static double swing(double time) {
		return 0.32 * Math.sin(Math.PI * 2 * time / 80);
	}

	/** 吹き上げている間か（5秒のうち2.5秒）。 */
	static boolean blowing(Gadget g, int time) {
		return Math.floorMod(time + g.phase(), 100) < 50;
	}

	private void turn(Gadget g, int ticks) {
		List<Prop> p = props.get(g);
		if (p == null) return;
		double t = age + ticks;
		switch (g.kind()) {
			case GEAR -> {
				float s = (float) (g.size() / 2);
				p.get(0).pose(new Vector3f(), facing(g.axis()).rotateZ((float) Math.toRadians(g.speed() * t / 20 % 360)), new Vector3f(s, s, Math.max(1f, s * 0.35f)), ticks, 11);
			}
			case PENDULUM -> {
				double a = swing(t);
				Quaternionf tilt = g.axis() == 0 ? new Quaternionf().rotateZ((float) a) : new Quaternionf().rotateX((float) -a);
				float len = (float) g.size();
				p.get(0).pose(new Vector3f(), tilt, new Vector3f(3, len, 3), ticks, 12);
				Vector3f end = tilt.transform(new Vector3f(0, -len, 0));
				p.get(1).pose(end, new Quaternionf(tilt).mul(facing(2 - g.axis())), new Vector3f(2.4f, 2.4f, 2.4f), ticks, 14);
			}
			case BEAM -> {
				float d = (float) beamShift(g, t);
				Vector3f shift = g.moveAxis() == 0 ? new Vector3f(d, 0, 0) : g.moveAxis() == 1 ? new Vector3f(0, d, 0) : new Vector3f(0, 0, d);
				p.get(0).pose(shift, facing(g.axis()), new Vector3f(1, 1, (float) g.size()), ticks, 15);
			}
			case BLADE -> p.get(0).pose(new Vector3f(), new Quaternionf().rotateY((float) -Math.toRadians(bladeAngle(g, t) % 360)), new Vector3f((float) g.size(), 1.2f, 1.6f), ticks, 13);
			default -> {
			}
		}
	}

	private void spinFans(int ticks) {
		for (var e : fans.entrySet()) {
			float s = e.getKey().size() / 2f * 0.96f;
			e.getValue().pose(new Vector3f(), facing(e.getKey().axis()).rotateZ((float) Math.toRadians((age + ticks) * 9.0 % 360)), new Vector3f(s, s, 1), ticks, 11);
		}
	}

	// ===== 毎tick =====

	/** stopped は、いま止めてある部屋か。 */
	void tick(List<ServerPlayer> players, java.util.function.IntPredicate stopped) {
		age++;
		for (Gadget g : gadgets) {
			boolean still = stopped.test(g.room());
			switch (g.kind()) {
				case GEAR -> {
					if (age % SPIN == 0) turn(g, SPIN);
				}
				case PENDULUM -> {
					if (age % 4 == 0) turn(g, 4);
				}
				case BEAM -> {
					if (still) hide(g);
					else if (age % 4 == 0) turn(g, 4);
				}
				case BLADE -> {
					if (!still && age % 5 == 0) turn(g, 5);
				}
				case STEAM -> steam(g, players);
				default -> {
				}
			}
		}
		if (age % 10 == 0) {
			spinFans(10);
			for (Foothold f : footholds) advance(f, players);
		}
		for (var it = flying.iterator(); it.hasNext();) {
			Flying f = it.next();
			if (f.left-- <= 0) {
				f.prop.discard();
				it.remove();
				continue;
			}
			Vec3 to = f.prop.position().add(f.velocity);
			// 床や壁に当たったら跳ね返って弱まる
			if (!level.getBlockState(BlockPos.containing(to)).isAir()) {
				f.velocity = new Vec3(-f.velocity.x * 0.35, Math.abs(f.velocity.y) * 0.4, -f.velocity.z * 0.35);
			} else {
				f.prop.setPos(to.x, to.y, to.z);
				f.velocity = f.velocity.add(0, -0.045, 0);
			}
			if (f.left % 2 == 0) {
				f.turn += 0.9;
				f.prop.pose(new Vector3f(), new Quaternionf(f.base).rotateZ((float) f.turn).rotateX((float) f.turn * 0.4f), new Vector3f(f.scale, f.scale, 1), 2, 11);
			}
		}
	}

	private void hide(Gadget g) {
		if (age % 20 == 0) props.get(g).get(0).pose(new Vector3f(), facing(g.axis()), new Vector3f(0.01f, 0.01f, 0.01f), 4, 15);
	}

	/** 換気扇の羽根が外れて、部屋の中へ飛ぶ。 */
	void blowOff(MansionPlan.Fan fan) {
		Prop p = fans.remove(fan);
		if (p == null) return;
		Flying f = new Flying();
		f.prop = p;
		f.base = facing(fan.axis());
		f.scale = fan.size() / 2f * 0.96f;
		double out = fan.outward() * 0.34;
		f.velocity = new Vec3(fan.axis() == 0 ? out : 0, 0.24, fan.axis() == 2 ? out : 0);
		flying.add(f);
	}

	private void steam(Gadget g, List<ServerPlayer> players) {
		Vec3 at = at(g);
		if (!blowing(g, age)) {
			// 吹く1秒前から、足元に湯気で合図
			if (Math.floorMod(age + g.phase(), 100) > 80 && age % 5 == 0) level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 2, 0.3, 0.05, 0.3, 0.01);
			return;
		}
		if (age % 3 == 0) level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + g.size() * 0.45, at.z, 5, 0.3, g.size() * 0.3, 0.3, 0.02);
		if (Math.floorMod(age + g.phase(), 100) == 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 0.5f);
		for (ServerPlayer p : players) {
			double dx = p.getX() - at.x, dz = p.getZ() - at.z, dy = p.getY() - at.y;
			if (dx * dx + dz * dz > 1.2 || dy < -0.5 || dy > g.size()) continue;
			Vec3 v = p.getKnownMovement();
			p.setDeltaMovement(v.x, 0.62, v.z);
			p.hurtMarked = true;
			p.resetFallDistance();
		}
	}

	/** 3×3 の足場を1マス進め、乗っている人を押す。 */
	private void advance(Foothold f, List<ServerPlayer> players) {
		Gadget g = f.gadget;
		int far = (int) Math.abs(g.reach()), sign = g.reach() < 0 ? -1 : 1;
		int next = f.step + f.way;
		if (next < 0 || next > far) {
			f.way = -f.way;
			return;
		}
		boolean alongX = g.moveAxis() == 0;
		List<BlockPos> now = new ArrayList<>();
		int cx = (int) Math.floor(g.x()) + (alongX ? next * sign : 0), cz = (int) Math.floor(g.z()) + (alongX ? 0 : next * sign), y = MansionBuilder.BASE_Y + (int) g.y();
		for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) now.add(new BlockPos(originX + cx + i, y, cz + k));
		List<ServerPlayer> riders = new ArrayList<>();
		for (ServerPlayer p : players) if (p.onGround() && f.placed.contains(BlockPos.containing(p.getX(), p.getY() - 0.1, p.getZ()))) riders.add(p);
		for (BlockPos p : now) if (!f.placed.contains(p) && level.getBlockState(p).isAir()) {
			level.setBlock(p, MansionBuilder.plain(Mat.FOOTHOLD), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			f.placed.add(p);
		}
		for (var it = f.placed.iterator(); it.hasNext();) {
			BlockPos p = it.next();
			if (now.contains(p)) continue;
			level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			it.remove();
		}
		double push = 0.45 * f.way * sign;
		for (ServerPlayer p : riders) {
			Vec3 v = p.getKnownMovement();
			p.setDeltaMovement(v.x * 0.5 + (alongX ? push : 0), 0, v.z * 0.5 + (alongX ? 0 : push));
			p.hurtMarked = true;
		}
		f.step = next;
	}

	// ===== 当たり =====

	/** 光の糸に触れた。 */
	boolean touchesBeam(ServerPlayer p, int room) {
		AABB body = p.getBoundingBox().deflate(0.06);
		for (Gadget g : gadgets) {
			if (g.kind() != Gadget.Kind.BEAM || g.room() != room) continue;
			Vec3 c = at(g);
			double d = beamShift(g, age), half = g.size() / 2;
			c = c.add(g.moveAxis() == 0 ? d : 0, g.moveAxis() == 1 ? d : 0, g.moveAxis() == 2 ? d : 0);
			double x = g.axis() == 0 ? half : 0.05, z = g.axis() == 2 ? half : 0.05;
			if (body.intersects(new AABB(c.x - x, c.y - 0.05, c.z - z, c.x + x, c.y + 0.05, c.z + z))) return true;
		}
		return false;
	}

	/** 刃に当たったら、弾く向き。当たっていなければ null。 */
	Vec3 touchesBlade(ServerPlayer p, int room) {
		for (Gadget g : gadgets) {
			if (g.kind() != Gadget.Kind.BLADE || g.room() != room) continue;
			Vec3 c = at(g);
			if (p.getY() > c.y + 0.2 || p.getY() + p.getBbHeight() < c.y - 0.2) continue;
			double dx = p.getX() - c.x, dz = p.getZ() - c.z;
			if (bladeDistance(dx, dz, bladeAngle(g, age), g.size()) > 0.55) continue;
			double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
			// 回る向きへ弾く
			double s = Math.signum(g.speed());
			return new Vec3(-dz / len * s, 0.25, dx / len * s);
		}
		return null;
	}

	/** 中心から両側へ伸びる腕までの水平距離。 */
	static double bladeDistance(double dx, double dz, double angle, double radius) {
		double a = Math.toRadians(angle), ax = Math.cos(a), az = Math.sin(a);
		double along = Math.max(-radius, Math.min(radius, dx * ax + dz * az));
		double ex = dx - ax * along, ez = dz - az * along;
		return Math.sqrt(ex * ex + ez * ez);
	}
}
