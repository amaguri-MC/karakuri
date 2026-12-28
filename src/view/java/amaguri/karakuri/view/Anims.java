package amaguri.karakuri.view;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.fx.HitStop;
import amaguri.karakuri.net.AnimPayload;
import amaguri.karakuri.outfitclient.Puppets;
import amaguri.karakuri.weapon.WeaponInit;
import amaguri.karakuri.weaponclient.WeaponClientInit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;

/** 怪盗1人ずつの動作の再生。サーバーの合図と、本人の先回りの両方をここで受ける。クライアントスレッド専用。 */
public final class Anims {
	private static final RenderStateDataKey<PoseData> KEY = RenderStateDataKey.create(() -> "karakuri pose");

	private static final int SPRINT = 0, CROUCH = 1, AIR = 2, CLIMB = 3, AIM = 4, CHARGE = 5, FWD = 6, SIDE = 7, STAGE = 8, VY = 9,
		CLIMBED = 10, VALUES = 11;

	private static final class Track {
		final AbstractClientPlayer player;
		final List<Motion.Layer> layers = new ArrayList<>();
		double[] now = new double[VALUES];
		double[] old = new double[VALUES];
		int airTicks;
		/** 撃った後も構えたままでいる残り tick。 */
		int aimHold;
		Weapon weapon;

		Track(AbstractClientPlayer player) {
			this.player = player;
			now[FWD] = 1;
			boolean stage = ViewCam.stage(player.level());
			now[STAGE] = stage ? 1 : 0;
			old = now.clone();
		}

		double at(int i, float partial) {
			return old[i] + (now[i] - old[i]) * partial;
		}

		boolean playing(String name, double time) {
			for (Motion.Layer l : layers) if (l.name.equals(name) && time < l.cut && l.elapsed(time) <= l.ticks) return true;
			return false;
		}

		void cut(String name, double time) {
			for (Motion.Layer l : layers) if (l.name.equals(name) && time < l.cut) l.cut = time;
		}
	}

	/** カメラが見る本人の状態。 */
	record Look(boolean sliding, boolean bigJump) {}

	/** 本人が先に再生した動作。サーバーから同じ物が返ってきたら1回だけ無視する。 */
	private record Ahead(Anim anim, long until) {}

	private static final Map<Integer, Track> TRACKS = new HashMap<>();
	private static final List<Ahead> AHEAD = new ArrayList<>();
	/** 動作の時計（tick）。本人の時計だけ、当たった瞬間の止めで止まる。一時停止中は両方止まる。 */
	private static double ownClock, otherClock;
	private static long ownMillis = -1, otherMillis = -1;
	private static long ticks;

	private Anims() {}

	private static void clocks() {
		long own = HitStop.now(), other = System.currentTimeMillis();
		if (ownMillis >= 0 && !Minecraft.getInstance().isPaused()) {
			ownClock += Math.max(0, Math.min(500, own - ownMillis)) / 50.0;
			otherClock += Math.max(0, Math.min(500, other - otherMillis)) / 50.0;
		}
		ownMillis = own;
		otherMillis = other;
	}

	private static double time(AbstractClientPlayer p) {
		clocks();
		return p instanceof LocalPlayer ? ownClock : otherClock;
	}

	private static Track track(AbstractClientPlayer p) {
		Track t = TRACKS.get(p.getId());
		if (t == null || t.player != p) {
			t = new Track(p);
			TRACKS.put(p.getId(), t);
		}
		return t;
	}

	/** 本人の動作を通信を待たずに始める。送った直後に呼ぶ。 */
	public static void local(Anim anim, int length, int param) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return;
		AHEAD.add(new Ahead(anim, ticks + 40));
		play(p, anim, length, param);
	}

	/** 本人の動作を打ち切る。 */
	public static void localStop(Anim anim) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null) track(p).cut(anim.name(), time(p));
	}

	static void receive(AnimPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || payload.anim() < 0 || payload.anim() >= Anim.values().length) return;
		if (!(mc.level.getEntity(payload.entity()) instanceof AbstractClientPlayer p)) return;
		Anim anim = Anim.values()[payload.anim()];
		if (p == mc.player) {
			for (int i = 0; i < AHEAD.size(); i++) {
				if (AHEAD.get(i).anim != anim) continue;
				AHEAD.remove(i);
				return;
			}
		}
		play(p, anim, Math.max(1, Math.min(6000, payload.ticks())), payload.param());
	}

	private static void play(AbstractClientPlayer p, Anim anim, int length, int param) {
		Track t = track(p);
		double time = time(p);
		if (anim == Anim.NONE) {
			// 本人の移動技は手元で終わりを決めているので、錠前いじりと倒れだけ止める
			for (Motion.Layer l : t.layers) {
				boolean held = l.name.equals("HACK") || l.name.equals("DOWN");
				if (time < l.cut && l.clip.body && (held || p != Minecraft.getInstance().player)) l.cut = time;
			}
			return;
		}
		Clip clip = Clips.of(anim.name(), param);
		if (clip == null) return;
		boolean all = anim == Anim.HACK || anim == Anim.DOWN;
		for (Motion.Layer l : t.layers) if (time < l.cut && (all || l.clip.body == clip.body)) l.cut = time;
		if (t.layers.size() >= 6) t.layers.remove(0);
		Motion.Layer layer = new Motion.Layer(clip, param, length, time);
		layer.name = anim.name();
		t.layers.add(layer);
		if (anim == Anim.FIRE) t.aimHold = 30;
		else if (!clip.body) t.aimHold = 0;
	}

	static Look look(LocalPlayer p) {
		Track t = track(p);
		double time = time(p);
		return new Look(t.playing("SLIDE", time), t.playing("BIG_JUMP", time));
	}

	static void tick(Minecraft mc) {
		if (mc.level == null) {
			TRACKS.clear();
			AHEAD.clear();
			return;
		}
		if (mc.isPaused()) return;
		ticks++;
		AHEAD.removeIf(a -> a.until < ticks);
		TRACKS.values().removeIf(t -> t.player.isRemoved() || t.player.level() != mc.level);
		for (AbstractClientPlayer p : mc.level.players()) step(track(p), p, p == mc.player);
	}

	private static void step(Track t, AbstractClientPlayer p, boolean own) {
		double time = time(p);
		t.layers.removeIf(l -> l.done(time));
		boolean ground = p.onGround();
		boolean climb = p.onClimbable() && !ground;
		t.airTicks = ground || climb || p.isInWater() ? 0 : t.airTicks + 1;
		double dx = p.getX() - p.xo, dy = p.getY() - p.yo, dz = p.getZ() - p.zo;
		double speed = Math.sqrt(dx * dx + dz * dz);

		// 本人も周りの人も、着地や失速で移動技を終える
		for (Motion.Layer l : t.layers) {
			if (time >= l.cut || l.elapsed(time) < 3) continue;
			boolean end = switch (l.name) {
				case "BIG_JUMP", "DOUBLE_JUMP", "WALL_KICK", "GLIDE", "HANG" -> ground || climb || p.isInWater();
				case "SLIDE" -> t.airTicks > 2 || speed < 0.05;
				default -> false;
			};
			if (end) l.cut = time;
		}

		Weapon w = WeaponInit.of(p.getMainHandItem());
		if (w != t.weapon) {
			// 持ち替えたら、前の武器の動きは続けない
			for (Motion.Layer l : t.layers) if (!l.clip.body && !l.name.equals("SKILL") && time < l.cut && l.elapsed(time) > 1) l.cut = time;
			t.weapon = w;
			t.aimHold = 0;
		}
		if (t.aimHold > 0) t.aimHold--;
		boolean reload = t.playing("RELOAD", time) || t.playing("HACK", time);
		boolean ranged = w != null && w.slot != Weapon.Slot.MELEE;
		boolean aim = ranged && !reload && (t.aimHold > 0 || own && ViewCam.aiming());
		double charge = 0;
		if (own && w != null && !ranged && t.layers.isEmpty()) charge = Math.max(0, Math.min(1, (WeaponClientInit.heldTicks(w) - 3) / 9.0));

		double[] v = t.now.clone();
		t.old = t.now;
		t.now = v;
		v[SPRINT] = toward(v[SPRINT], p.isSprinting() && speed > 0.1 ? 1 : 0, 0.2);
		v[CROUCH] = toward(v[CROUCH], p.isCrouching() ? 1 : 0, 0.34);
		v[AIR] = toward(v[AIR], t.airTicks > 2 ? 1 : 0, t.airTicks > 2 ? 0.25 : 0.5);
		v[CLIMB] = toward(v[CLIMB], climb ? 1 : 0, 0.25);
		v[AIM] = toward(v[AIM], aim ? 1 : 0, aim ? 0.5 : 0.2);
		v[CHARGE] = charge > 0 ? toward(v[CHARGE], charge, 0.2) : toward(v[CHARGE], 0, 0.34);
		v[STAGE] = toward(v[STAGE], ViewCam.stage(p.level()) && !vanilla(p) ? 1 : 0, 0.25);
		v[VY] += (dy - v[VY]) * 0.5;
		v[CLIMBED] += climb ? Math.abs(dy) : 0;
		double fwd = 1, side = 0;
		if (speed > 0.02) {
			double[] f = CameraMath.forward(p.yBodyRot, 0), r = CameraMath.right(p.yBodyRot);
			fwd = (dx * f[0] + dz * f[2]) / speed;
			side = (dx * r[0] + dz * r[2]) / speed;
		}
		v[FWD] += (fwd - v[FWD]) * 0.35;
		v[SIDE] += (side - v[SIDE]) * 0.35;
	}

	private static double toward(double now, double to, double step) {
		return now < to ? Math.min(to, now + step) : Math.max(to, now - step);
	}

	/** 泳ぎ・乗り物・就寝・死亡などはバニラの姿勢のまま。 */
	private static boolean vanilla(AbstractClientPlayer p) {
		return p.isPassenger() || p.isSleeping() || p.isFallFlying() || p.isAutoSpinAttack() || p.getPose() == Pose.SWIMMING
			|| p.isInWater() || p.isDeadOrDying() || p.isSpectator();
	}

	/** 描画の材料が集まった後に呼ぶ。姿勢を作って持たせる。 */
	public static void extract(AbstractClientPlayer p, AvatarRenderState s, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (ViewCam.stage(p.level())) s.showCape = false;
		// 着替えや手帳の見本は、カメラが壁際でも消さない
		if (p == mc.player && ViewCam.active() && mc.gui.screen() == null) hide(s, ViewCam.near());

		Track t = track(p);
		double time = time(p);
		if (vanilla(p) && t.at(STAGE, partial) <= 0) return;
		Stance.In in = new Stance.In();
		in.puppet = Puppets.shown(p);
		in.phase = s.walkAnimationPos;
		in.speed = s.walkAnimationSpeed;
		in.fwd = t.at(FWD, partial);
		in.side = t.at(SIDE, partial);
		in.sprint = t.at(SPRINT, partial);
		in.crouch = t.at(CROUCH, partial);
		in.air = t.at(AIR, partial);
		in.climb = t.at(CLIMB, partial);
		in.climbPhase = t.at(CLIMBED, partial);
		in.vy = t.at(VY, partial);
		in.age = s.ageInTicks;
		in.pitch = s.xRot;
		in.aim = Q.smooth(t.at(AIM, partial));
		in.charge = t.at(CHARGE, partial);
		boolean left = s.mainArm == HumanoidArm.LEFT;
		// 左利きは最後に裏返すので、向きも先に裏返しておく
		in.yaw = Math.IEEEremainder(s.yRot, 360) * (left ? -1 : 1);
		if (left) in.side = -in.side;
		in.weapon = t.weapon == null ? -1 : t.weapon.ordinal();
		Motion.Frame f = Motion.compose(in, t.layers, time);
		double weight = Math.max(t.at(STAGE, partial), vanilla(p) ? 0 : f.power());
		if (weight > 0.001) ((FabricRenderState) (Object) s).setData(KEY, new PoseData(f, weight, left, s.isCrouching));
	}

	/** カメラが近すぎる時は、半透明、さらに近ければ描かない。 */
	private static void hide(AvatarRenderState s, double near) {
		// 武器は体より先に画面を塞ぐので、早めに消す
		if (near < 1.4) {
			s.rightHandItemState.clear();
			s.leftHandItemState.clear();
		}
		if (near >= 1.05) return;
		s.isInvisible = true;
		s.isInvisibleToPlayer = near < 0.95;
		s.shadowPieces.clear();
	}

	/** 道具を使っている強さ（0〜1）。操り糸が光る。 */
	public static float skill(AbstractClientPlayer p) {
		Track t = TRACKS.get(p.getId());
		if (t == null || t.player != p) return 0;
		double time = time(p), w = 0;
		for (Motion.Layer l : t.layers) if (l.name.equals("SKILL")) w = Math.max(w, l.weight(time));
		return (float) w;
	}

	/** この描画の姿勢。無ければ null（バニラのまま）。 */
	public static PoseData pose(AvatarRenderState s) {
		return ((FabricRenderState) (Object) s).getData(KEY);
	}
}
