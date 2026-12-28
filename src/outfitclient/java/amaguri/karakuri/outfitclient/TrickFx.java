package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.fx.Shake;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.InkMath;
import amaguri.karakuri.outfit.TrickPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 墨師と奈落番の技を画面に出す。形は TrickArt、時刻と場所はここ。クライアントスレッド専用。 */
public final class TrickFx {
	static final Identifier WHITE = Karakuri.id("textures/entity/loot_white.png");
	private static final int MAX = 200;
	private static final double SIGHT = 110;
	/** 花びらが体を包み終える tick。 */
	private static final int COVERED = 4;
	private static final int BLOT_LIFE = 34;

	private record Blot(Vec3 at, int seed, int[] age) {}

	private static final class Mark {
		final int id, kind, actor, ticks, data;
		final float size;
		Vec3 old, pos, next;
		float yawOld, yaw, yawNext;
		int age;
		/** 終わってからの tick。まだなら -1。 */
		int gone = -1;
		int state;
		/** 段階が変わった tick。まだなら -1。 */
		int turned = -1;
		double run, runOld, go, goOld;
		int bite = -1;
		final Deque<Blot> blots = new ArrayDeque<>();
		double[] reach;
		double high;

		Mark(TrickPayload p) {
			id = p.id();
			kind = p.kind();
			actor = p.actor();
			ticks = p.ticks();
			data = p.data();
			size = p.size();
			old = pos = next = new Vec3(p.x(), p.y(), p.z());
			yawOld = yaw = yawNext = p.yaw();
		}

		Vec3 at(float partial) {
			return old.lerp(pos, partial);
		}

		double time(float partial) {
			return age + partial;
		}
	}

	private static final List<Mark> MARKS = new ArrayList<>();
	private static ClientLevel last;

	private TrickFx() {}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(TrickPayload.TYPE, (p, c) -> receive(p));
		ClientTickEvents.END_CLIENT_TICK.register(TrickFx::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(MARKS::clear));
		LevelRenderEvents.COLLECT_SUBMITS.register(TrickFx::render);
	}

	/** 墨に潜って、体が見えない人か。 */
	static boolean dived(int entity) {
		for (Mark m : MARKS) if (m.kind == TrickPayload.DIVE && m.actor == entity && m.age >= COVERED && m.gone < 0) return true;
		return false;
	}

	private static void receive(TrickPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (mc.level != last) {
			last = mc.level;
			MARKS.clear();
		}
		if (p.kind() != TrickPayload.MOVE && p.kind() != TrickPayload.END) {
			if (p.kind() < 0) return;
			if (MARKS.size() >= MAX) MARKS.remove(0);
			Mark m = new Mark(p);
			if (m.kind == TrickPayload.CURTAIN) measure(mc, m);
			MARKS.add(m);
			if (m.kind == TrickPayload.RISER) shake(mc, m.pos, 0.9f, 14);
			if (m.kind == TrickPayload.DRAGON) shake(mc, m.pos, 1.6f, 24);
			if (m.kind == TrickPayload.TOLL) shake(mc, m.pos, 2.4f, 30);
			if (m.kind == TrickPayload.SLOW || m.kind == TrickPayload.VEIL) shake(mc, m.pos, 1.1f, 20);
			if (m.kind == TrickPayload.SMOKE || m.kind == TrickPayload.REWIND) shake(mc, m.pos, 0.7f, 12);
			return;
		}
		for (Mark m : MARKS) {
			if (m.id != p.id() || m.gone >= 0) continue;
			if (p.kind() == TrickPayload.END) end(mc, m, p.data());
			else move(mc, m, p);
			return;
		}
	}

	private static void move(Minecraft mc, Mark m, TrickPayload p) {
		if (m.kind == TrickPayload.PIT) {
			if (m.turned < 0) {
				m.turned = 0;
				shake(mc, m.pos, 0.8f, 14);
			}
			return;
		}
		m.next = new Vec3(p.x(), p.y(), p.z());
		m.yawNext = p.yaw();
		m.state = p.data();
	}

	private static void end(Minecraft mc, Mark m, int data) {
		m.gone = 0;
		if (m.kind == TrickPayload.GLOB) m.old = m.pos = m.next;
		if (m.kind == TrickPayload.CURTAIN && data == 1) shake(mc, m.pos, 2.2f, 26);
		// 途中でやめた物は、余韻なしで消す
		if (data == 0 && m.kind != TrickPayload.WELL) m.gone = 1000;
		if (m.kind == TrickPayload.WELL) m.gone = 1000;
	}

	private static void shake(Minecraft mc, Vec3 at, float power, double far) {
		if (mc.player == null) return;
		double d = Math.sqrt(mc.player.distanceToSqr(at));
		if (d < far) Shake.add((float) (power * (1 - d / far)));
	}

	/** 幕を張る形。壁と天井までの長さを一度だけ測る。 */
	private static void measure(Minecraft mc, Mark m) {
		m.reach = new double[TrickArt.FOLDS];
		Arrays.fill(m.reach, m.size);
		m.high = 6;
		if (mc.player == null) return;
		Vec3 from = m.pos.add(0, 2.2, 0);
		double yaw = Math.toRadians(m.yaw);
		for (int i = 0; i < m.reach.length; i++) {
			// ray(a) と同じ向き: 前が +z、左が +x
			double a = Math.PI * 2 * i / m.reach.length, x = Math.sin(a), z = Math.cos(a);
			Vec3 dir = new Vec3(x * Math.cos(yaw) - z * Math.sin(yaw), 0, x * Math.sin(yaw) + z * Math.cos(yaw));
			m.reach[i] = Math.max(2, clip(mc, from, from.add(dir.scale(m.size + 0.3))) - 0.1);
		}
		// 細い柱に当たった所だけ、幕がへこまないようにならす
		double[] raw = m.reach.clone();
		for (int i = 0; i < raw.length; i++) {
			double[] five = new double[5];
			for (int k = 0; k < 5; k++) five[k] = raw[Math.floorMod(i + k - 2, raw.length)];
			Arrays.sort(five);
			m.reach[i] = five[2];
		}
		m.high = Math.max(2.6, 2.2 + clip(mc, from, from.add(0, 4.3, 0)) - 0.05);
	}

	private static double clip(Minecraft mc, Vec3 from, Vec3 to) {
		BlockHitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		return (hit.getType() == HitResult.Type.MISS ? to : hit.getLocation()).distanceTo(from);
	}

	private static void tick(Minecraft mc) {
		if (mc.level != last) {
			last = mc.level;
			MARKS.clear();
		}
		if (mc.level == null || mc.isPaused()) return;
		MARKS.removeIf(m -> {
			m.age++;
			if (m.gone >= 0) m.gone++;
			if (m.turned >= 0) m.turned++;
			m.old = m.pos;
			m.yawOld = m.yaw;
			m.pos = m.next;
			m.yaw = m.yawNext;
			if (m.kind == TrickPayload.DIVE) follow(mc, m);
			if (m.kind == TrickPayload.HOUND) trot(m);
			return over(m);
		});
	}

	/** 描き終えたか。終わりの知らせが届かなくても、いつかは消える。 */
	private static boolean over(Mark m) {
		if (m.gone < 0) {
			return switch (m.kind) {
				case TrickPayload.DRAGON -> front(m, 0) > m.size + InkMath.dragonRise(m.data) + 14;
				case TrickPayload.PANEL, TrickPayload.WIRE, TrickPayload.STEP, TrickPayload.ECHO, TrickPayload.SEE, TrickPayload.REWIND, TrickPayload.GHOST, TrickPayload.TOLL -> m.age >= m.ticks;
				default -> m.age > m.ticks + 60;
			};
		}
		return m.gone > switch (m.kind) {
			case TrickPayload.DIVE -> 36;
			case TrickPayload.HOUND, TrickPayload.RISER -> 9;
			case TrickPayload.GLOB -> m.state == 0 ? 8 : 60;
			case TrickPayload.CURTAIN -> 52;
			case TrickPayload.SMOKE, TrickPayload.SLOW, TrickPayload.SEW, TrickPayload.SCREW, TrickPayload.HASTE -> 12;
			case TrickPayload.VEIL -> 16;
			default -> 0;
		};
	}

	private static double front(Mark m, float partial) {
		return m.time(partial) * InkMath.DRAGON_SPEED;
	}

	/** 潜っている人に付いて行き、通った床に跡を残す。 */
	private static void follow(Minecraft mc, Mark m) {
		m.blots.removeIf(b -> ++b.age[0] > BLOT_LIFE);
		if (m.gone >= 0 || !(mc.level.getEntity(m.actor) instanceof Entity e)) return;
		Vec3 now = e.position();
		// 少し浮いた間は、床に張り付けたままにする
		if (!e.onGround() && now.y > m.pos.y && now.y < m.pos.y + 0.6) now = new Vec3(now.x, m.pos.y, now.z);
		Vec3 d = now.subtract(m.pos);
		double speed = d.horizontalDistance();
		m.goOld = m.go;
		m.go += (Math.min(1, speed / 0.3) - m.go) * 0.3;
		if (speed > 0.02) m.yaw = Mth.rotLerp(0.45f, m.yawOld, (float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		m.yawNext = m.yaw;
		m.pos = m.next = now;
		if (m.blots.isEmpty() || m.blots.peekLast().at.distanceToSqr(now) > 0.36) m.blots.addLast(new Blot(now, m.age, new int[1]));
	}

	private static void trot(Mark m) {
		double moved = m.pos.subtract(m.old).horizontalDistance();
		m.runOld = m.run;
		m.goOld = m.go;
		m.run += Math.min(0.6, moved) * 2.5;
		m.go += ((moved > 0.04 ? 1 : 0) - m.go) * 0.3;
		if (m.bite >= 0 && ++m.bite > 7) m.bite = -1;
		if (m.state == 2 && m.bite < 0 && m.turned < 0) {
			m.bite = 0;
			m.turned = 0;
		}
		// 噛んでいない間に、次の一噛みを待つ
		if (m.state != 2) m.turned = -1;
	}

	// ===== 描く =====

	private static void render(LevelRenderContext context) {
		if (MARKS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<Mark> near = new ArrayList<>();
		boolean glows = false, soft = false;
		for (Mark m : MARKS) {
			if (m.gone >= 1000 || m.pos.distanceToSqr(cam) > SIGHT * SIGHT) continue;
			near.add(m);
			glows |= glows(m);
			soft |= m.kind == TrickPayload.SMOKE;
		}
		if (near.isEmpty()) return;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(WHITE), (pose, vc) -> {
			Paint paint = new Paint(pose, vc, SOLID);
			NightArt art = new NightArt(paint, cam.x, cam.y, cam.z);
			for (Mark m : near) {
				paint.light = light(mc, m, partial);
				draw(mc, art, m, partial);
			}
		});
		if (soft) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityTranslucent(WHITE), (pose, vc) -> {
			Paint paint = new Paint(pose, vc, SOFT);
			NightArt art = new NightArt(paint, cam.x, cam.y, cam.z);
			for (Mark m : near) if (m.kind == TrickPayload.SMOKE) {
				paint.light = light(mc, m, partial);
				draw(mc, art, m, partial);
			}
		});
		if (glows) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
			NightArt art = new NightArt(new Paint(pose, vc, GLOW), cam.x, cam.y, cam.z);
			for (Mark m : near) if (glows(m)) draw(mc, art, m, partial);
		});
	}

	private static boolean glows(Mark m) {
		return m.kind >= TrickPayload.SMOKE || m.kind == TrickPayload.HOUND || m.kind == TrickPayload.DRAGON || m.kind == TrickPayload.PIT || m.kind == TrickPayload.CURTAIN;
	}

	/** 置いた所の明るさ。真っ暗な部屋でも形が分かる分だけ持ち上げる。 */
	private static int light(Minecraft mc, Mark m, float partial) {
		Vec3 at = m.at(partial);
		BlockPos block = BlockPos.containing(at.x, at.y + 0.6, at.z);
		return LightCoordsUtil.pack(Math.max(10, mc.level.getBrightness(LightLayer.BLOCK, block)), mc.level.getBrightness(LightLayer.SKY, block));
	}

	private static void draw(Minecraft mc, NightArt art, Mark m, float partial) {
		Vec3 at = m.at(partial);
		double t = m.time(partial), gone = m.gone < 0 ? -1 : m.gone + partial;
		float yaw = Mth.rotLerp(partial, m.yawOld, m.yaw);
		switch (m.kind) {
			case TrickPayload.DIVE -> {
				for (Blot b : m.blots) art.at(b.at.x, b.at.y, b.at.z, 0, 1).blot(b.seed, 1 - (b.age[0] + partial) / BLOT_LIFE);
				if (m.gone < 0 && mc.level.getEntity(m.actor) instanceof Entity e) {
					Vec3 p = e.getPosition(partial);
					at = new Vec3(p.x, at.y, p.z);
				}
				if (gone < 9) art.at(at.x, at.y, at.z, yaw, 1).dive(t, m.goOld + (m.go - m.goOld) * partial, gone);
			}
			case TrickPayload.HOUND -> art.at(at.x, at.y, at.z, yaw, 1).hound(t, Math.min(1, t / InkMath.HOUND_DRAW), m.runOld + (m.run - m.runOld) * partial,
				m.goOld + (m.go - m.goOld) * partial, m.bite < 0 ? 0 : Math.min(1, (m.bite + partial) / 8), gone < 0 ? 0 : Math.min(1, gone / 9));
			case TrickPayload.GLOB -> {
				Vec3 d = m.pos.subtract(m.old);
				art.at(at.x, at.y, at.z, yaw, 1);
				if (gone < 0) art.glob(t, Math.atan2(d.y, d.horizontalDistance()));
				else art.at(at.x, at.y, at.z, 0, m.size / InkMath.SPLASH_RADIUS).splat(gone, m.state, Math.min(1, (60 - gone) / 14), m.id);
			}
			case TrickPayload.BLIND -> {
				if (!(mc.level.getEntity(m.actor) instanceof GuardEntity g) || g.isInvisible()) return;
				Vec3 p = g.getPosition(partial);
				float head = Mth.rotLerp(partial, g.yHeadRotO, g.yHeadRot);
				art.at(p.x, p.y + g.getEyeHeight(), p.z, head, 1).blind(t, 0.5 * g.getScale(), m.ticks - t);
			}
			case TrickPayload.WELL -> {
				Vec3 p = mc.level.getEntity(m.actor) instanceof Entity e ? e.getPosition(partial) : at;
				art.at(p.x, p.y, p.z, yaw, 1).well(t, Math.min(1, t / m.ticks));
			}
			case TrickPayload.DRAGON -> art.at(at.x, at.y, at.z, yaw, 1).dragon(t, front(m, partial), m.size, InkMath.dragonRise(m.data), InkMath.dragonPitch(m.data), InkMath.dragonWide(m.data));
			case TrickPayload.RISER -> {
				double top = Math.min(m.size, t * InkMath.RISER_SPEED);
				if (gone >= 0) top = Math.min(top, m.size * (1 - TrickArt.smooth(gone / 9)));
				art.at(at.x, at.y, at.z, 0, 1).riser(t, top, m.data & 511);
			}
			case TrickPayload.PIT -> {
				double s = m.turned < 0 ? 0 : m.turned + partial;
				double open = m.turned < 0 ? 0 : TrickArt.smooth(s / 4) * (1 - TrickArt.smooth((s - (InkMath.PIT_CLOSE - 7)) / 6));
				art.at(at.x, at.y, at.z, yaw, 1).pit(t, open, m.size);
			}
			case TrickPayload.PANEL -> art.at(at.x, at.y, at.z, yaw, m.size).panel(t);
			case TrickPayload.CURTAIN -> {
				art.at(at.x, at.y, at.z, yaw, 1).curtain(t, TrickArt.smooth(t / InkMath.FINALE_SHUT), gone, m.reach, m.high);
				if (gone < 0 && t > 8) for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof GuardEntity g) || !g.isAlive() || g.isInvisible()) continue;
					Vec3 p = g.getPosition(partial), d = p.subtract(at);
					if (d.horizontalDistance() > m.size || Math.abs(d.y) > 6) continue;
					art.at(p.x, p.y, p.z, 0, 1).spot(Math.max(2, m.high - d.y), 0.5 + g.getBbWidth() * 0.8, Math.min(1, (t - 8) / 12) * 0.7);
				}
			}
			default -> night(mc, art, m, at, t, gone, yaw, partial);
		}
	}

	/** 見習い怪盗・影絵師・時計職人の技。 */
	private static void night(Minecraft mc, NightArt art, Mark m, Vec3 at, double t, double gone, float yaw, float partial) {
		Entity on = mc.level.getEntity(m.actor);
		Vec3 body = on == null ? at : on.getPosition(partial);
		art.at(at.x, at.y, at.z, yaw, 1);
		switch (m.kind) {
			case TrickPayload.SMOKE -> art.smoke(t, m.size, gone);
			case TrickPayload.DECOY -> art.decoy(t, m.ticks - t, m.size, gone);
			case TrickPayload.WIRE -> {
				if (on == null) return;
				// 手元は動く体に付いて行く
				double turn = Math.toRadians(on instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : on.getYRot());
				Vec3 hand = body.add(Math.cos(turn) * 0.35, 1.25, Math.sin(turn) * 0.35).subtract(at);
				art.at(at.x, at.y, at.z, 0, 1);
				art.wire(t, new double[] {hand.x, hand.y, hand.z}, m.data / 1000.0 - 2);
			}
			case TrickPayload.SLOW -> art.stagnate(t, m.size, m.ticks - t, gone);
			case TrickPayload.STEP -> art.step(t, m.size, m.data / 100.0 - 1000);
			case TrickPayload.ECHO -> art.echo(t, m.size, m.data == 1);
			case TrickPayload.SEE -> {
				art.at(body.x, body.y, body.z, yaw, 1);
				art.see(t, m.size);
			}
			case TrickPayload.SEW -> {
				if (on == null || on.isInvisible()) return;
				art.at(body.x, body.y, body.z, yaw, 1);
				art.sew(t, m.size, gone);
			}
			case TrickPayload.VEIL -> art.veil(t, m.size, gone);
			case TrickPayload.SCREW -> {
				if (on == null || on.isInvisible()) return;
				Vec3 from = at.subtract(body);
				art.at(body.x, body.y, body.z, 0, 1);
				art.loosen(t, m.data, m.size, on.getBbHeight(), new double[] {from.x, from.y, from.z}, gone);
			}
			case TrickPayload.REWIND -> art.rewind(t, m.size, m.data == 1);
			case TrickPayload.GHOST -> art.ghost(t, m.data);
			case TrickPayload.HASTE -> {
				if (!(on instanceof net.minecraft.world.entity.LivingEntity l)) return;
				// 本人の体の向きは画面側で決めているので、進む向きか視点から取る
				Vec3 d = l.position().subtract(l.xo, l.yo, l.zo);
				double speed = Math.min(1, d.horizontalDistance() / 0.3);
				art.at(body.x, body.y, body.z, amaguri.karakuri.view.Anims.bodyYaw(l, partial), 1);
				art.haste(t, m.ticks - t, speed, gone);
			}
			case TrickPayload.CHIME -> {
				art.at(body.x, body.y, body.z, on == null ? yaw : on.getYRot(partial), 1);
				art.chime(t, Math.min(1, t / m.ticks));
			}
			case TrickPayload.TOLL -> art.toll(t, m.size, m.data == 1);
			default -> {}
		}
	}

	/** 面を頂点にする。形のある面と光る面は別々の回に描くので、違う方は捨てる。 */
	static final int SOLID = 0, GLOW = 1, SOFT = 2;

	static final class Paint implements TrickArt.Out {
		private final PoseStack.Pose pose;
		private final VertexConsumer vc;
		private final int pass;
		int light;

		Paint(PoseStack.Pose pose, VertexConsumer vc, int pass) {
			this.pose = pose;
			this.vc = vc;
			this.pass = pass;
		}

		@Override
		public void solid(double[] a, double[] b, double[] c, double[] d, int color, boolean lit) {
			if (pass != SOLID) return;
			double ax = c[0] - a[0], ay = c[1] - a[1], az = c[2] - a[2], bx = d[0] - b[0], by = d[1] - b[1], bz = d[2] - b[2];
			double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, len = Math.sqrt(nx * nx + ny * ny + nz * nz);
			if (len < 1.0e-9) return;
			for (double[] p : new double[][] {a, b, c, d}) {
				vc.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(0xFF000000 | color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(lit ? LightCoordsUtil.FULL_BRIGHT : light).setNormal(pose, (float) (nx / len), (float) (ny / len), (float) (nz / len));
			}
		}

		@Override
		public void glow(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
			if (pass != GLOW) return;
			vertex(a, ca);
			vertex(b, cb);
			vertex(c, cc);
			vertex(d, cd);
			vertex(d, cd);
			vertex(c, cc);
			vertex(b, cb);
			vertex(a, ca);
		}

		@Override
		public void soft(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
			if (pass != SOFT) return;
			double[][] at = {a, b, c, d};
			int[] colors = {ca, cb, cc, cd};
			for (int i = 0; i < 4; i++) {
				vc.addVertex(pose, (float) at[i][0], (float) at[i][1], (float) at[i][2]).setColor(colors[i]).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(light).setNormal(pose, 0, 1, 0);
			}
		}

		private void vertex(double[] p, int color) {
			vc.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(color);
		}
	}
}
