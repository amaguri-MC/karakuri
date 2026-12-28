package amaguri.karakuri.bossclient;

import amaguri.karakuri.boss.BossEntity;
import amaguri.karakuri.boss.BossKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** 親方の描画。動きは BossAnims、形は BossMeshes。 */
public class BossRenderer extends EntityRenderer<BossEntity, BossState> {
	/** 動作の切り替わりをつなぐ長さ（tick）。 */
	private static final float BLEND = 5;

	private static final class Track {
		int serial = -1;
		float since;
		float[][] shown, from;
		float[][] matrices;
	}

	private static final Map<BossEntity, Track> TRACKS = new WeakHashMap<>();
	/** 面ごとの、どの弱点の明かりか（無ければ -1）。 */
	private static final byte[][][] TAGS = new byte[3][][];

	public BossRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 2;
	}

	@Override
	public BossState createRenderState() {
		return new BossState();
	}

	/** 最後に描いた姿の行列（破片と煙に使う）。無ければ null。 */
	static float[][] matrices(BossEntity e) {
		Track t = TRACKS.get(e);
		return t == null ? null : t.matrices;
	}

	@Override
	protected AABB getBoundingBoxForCulling(BossEntity e) {
		return super.getBoundingBoxForCulling(e).inflate(5);
	}

	@Override
	protected float getShadowRadius(BossState s) {
		return s.gone ? 0 : shadowRadius;
	}

	@Override
	public void extractRenderState(BossEntity e, BossState s, float partial) {
		super.extractRenderState(e, s, partial);
		s.kind = e.bossKind().ordinal();
		s.yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
		s.phase = e.phase();
		s.flash = e.hurtTime > 8 && !e.isDeadOrDying() ? 0.28f : 0;
		s.gone = BossFx.burst(e);
		for (int i = 0; i < 3; i++) s.weak[i] = e.weak(i);
		float age = Mth.lerp(partial, e.actionAgeOld, e.actionAge), time = e.tickCount + partial;
		int state = e.isDeadOrDying() ? BossAnims.DYING : e.state();
		if (state == BossAnims.DYING) age = e.deathTime + partial;
		s.power = state == BossAnims.SLEEP ? 0.12f : state == BossAnims.WAKE ? lamp(age) : state == BossAnims.KNEEL ? 0.55f + 0.25f * (float) Math.sin(time * 0.9) : state == BossAnims.DYING ? Math.max(0, 1 - age / 50) * (0.6f + 0.4f * (float) Math.sin(time * 2.1)) : 1;
		float[][] pose = BossAnims.pose(s.kind, state, e.move(), age, Mth.lerp(partial, e.walkedOld, e.walked), Mth.lerp(partial, e.strideOld, e.stride), time, s.phase);
		Track t = TRACKS.computeIfAbsent(e, k -> new Track());
		if (t.serial != e.serial()) {
			t.serial = e.serial();
			t.from = t.shown;
			t.since = time;
		}
		float k = t.from == null ? 1 : Mth.clamp((time - t.since) / BLEND, 0, 1);
		if (k < 1) {
			k = k * k * (3 - 2 * k);
			for (int i = 0; i < Rig.PARTS; i++) for (int j = 0; j < 6; j++) {
				float d = pose[i][j] - t.from[i][j];
				// 回り続ける部品は近い方へ
				if (j < 3) d = Mth.wrapDegrees(d);
				pose[i][j] = t.from[i][j] + d * k;
			}
		}
		t.shown = pose;
		s.matrices = t.matrices = BossMeshes.of(s.kind).solve(pose);
		// 暗い間でも形が読めるように
		s.lightCoords = LightCoordsUtil.pack(Math.max(9, LightCoordsUtil.block(s.lightCoords)), LightCoordsUtil.sky(s.lightCoords));
	}

	/** 灯りが入る時のまたたき。 */
	private static float lamp(float age) {
		if (age < 24) return 0.12f;
		if (age < 34) return ((int) (age * 0.7f) & 1) == 0 ? 0.8f : 0.15f;
		return Math.min(1, 0.5f + (age - 34) / 40);
	}

	private static byte[][] tags(int kind) {
		if (TAGS[kind] != null) return TAGS[kind];
		Rig rig = BossMeshes.of(kind);
		float[][] m = rig.solve(new float[Rig.PARTS][6]);
		BossKind.Weak[] weak = BossKind.values()[kind].weak;
		byte[][] out = new byte[Rig.PARTS][];
		for (int p = 0; p < Rig.PARTS; p++) {
			List<Rig.Quad> quads = rig.quads.get(p);
			out[p] = new byte[quads.size()];
			for (int n = 0; n < out[p].length; n++) {
				out[p][n] = -1;
				if (!quads.get(n).glow()) continue;
				float[] v = quads.get(n).v();
				float[] c = Rig.apply(m[p], (v[0] + v[6]) / 2, (v[1] + v[7]) / 2, (v[2] + v[8]) / 2);
				for (byte i = 0; i < weak.length; i++) {
					double dx = c[0] - weak[i].x(), dy = c[1] - weak[i].y(), dz = c[2] - weak[i].z();
					if (dx * dx + dy * dy + dz * dz < 1.0) out[p][n] = i;
				}
			}
		}
		return TAGS[kind] = out;
	}

	@Override
	public void submit(BossState s, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
		if (s.gone || s.matrices == null) return;
		Rig rig = BossMeshes.of(s.kind);
		byte[][] tags = tags(s.kind);
		float beat = 0.82f + 0.18f * (float) Math.sin(s.ageInTicks * (0.25 + s.phase * 0.12));
		stack.pushPose();
		stack.mulPose(Axis.YP.rotationDegrees(-s.yaw));
		out.submitCustomGeometry(stack, Solid.type(), (pose, vc) -> {
			for (int p = 0; p < Rig.PARTS; p++) {
				Solid.part(pose, vc, rig.quads.get(p), p, s.matrices[p], s.lightCoords, s.flash, (part, n, color) -> {
					int tag = tags[part][n];
					// 壊れた弱点は焦げて消える
					if (tag >= 0 && s.weak[tag] <= 0) return 0x2A2422;
					float k = s.power * (tag >= 0 ? beat : 1);
					return k < 0.4f ? dim(color, 0.25f + k) & 0xFFFFFF : dim(hot(color, s.phase), k);
				});
			}
		});
		stack.popPose();
		super.submit(s, stack, out, camera);
	}

	private static int dim(int c, float k) {
		return 0xFF000000 | (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
	}

	/** 段階が進むと、明かりが赤く焼ける。 */
	private static int hot(int c, int phase) {
		float k = phase * 0.22f;
		int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
		return 0xFF000000 | (int) (r + (255 - r) * k) << 16 | (int) (g + (70 - g) * k) << 8 | (int) (b + (30 - b) * k);
	}
}
