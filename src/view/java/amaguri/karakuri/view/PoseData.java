package amaguri.karakuri.view;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import org.joml.Quaternionf;

/** 1人の1コマ分の姿勢。描画は後回しで何度も呼ばれるので、作った後は変えない。 */
public final class PoseData {
	/** モデル1ピクセルの大きさ（プレイヤーは0.9375倍で描かれる）。 */
	private static final float PIXEL = 0.9375f / 16;
	private static final float HIP = (24.016f - (float) Rig.HIP) * PIXEL;

	private final double weight;
	private final double[][] parts;
	private final Quaternionf root;
	private final float[] shift;
	private final Quaternionf wrist;
	private final float gripX;
	private final float wind;
	private final float hang;

	PoseData(Motion.Frame f, double weight, boolean leftHanded, boolean crouching) {
		Rig r = f.rig();
		this.weight = Math.min(1, weight);
		double[][] p = r.parts();
		double[] q = Q.mix(Q.ID, r.q[Rig.ROOT], this.weight);
		double[] w = Q.mix(Q.ID, r.q[Rig.WRIST], this.weight);
		double[] off = r.p[Rig.ROOT].clone();
		// 体から見た重力の向き。布が垂れる角度に使う
		double[] g = Q.rot(Q.inv(Q.mul(r.q[Rig.ROOT], r.q[Rig.TORSO])), new double[] {0, 1, 0});
		hang = (float) Math.atan2(g[2], g[1]);
		wind = (float) f.wind();
		if (leftHanded) {
			// 左利きは左右を裏返す
			p = new double[][] {p[0], p[1], p[3], p[2], p[5], p[4]};
			for (double[] a : p) {
				a[0] = -a[0];
				a[4] = -a[4];
				a[5] = -a[5];
			}
			q = new double[] {q[0], -q[1], -q[2], q[3]};
			w = new double[] {w[0], -w[1], -w[2], w[3]};
			off[0] = -off[0];
		}
		parts = p;
		gripX = (float) (leftHanded ? -Rig.GRIP_R[0] : Rig.GRIP_R[0]);
		// モデルは上下と左右を裏返して描かれるので、その前の座標に直す
		root = new Quaternionf((float) -q[0], (float) -q[1], (float) q[2], (float) q[3]);
		wrist = new Quaternionf((float) w[0], (float) w[1], (float) w[2], (float) w[3]);
		// しゃがみはバニラが全体を2ピクセル下げるので戻す
		shift = new float[] {(float) (-off[0] * this.weight) * PIXEL,
			(float) (-off[1] * this.weight) * PIXEL + (crouching ? 0.125f * (float) this.weight : 0), (float) (off[2] * this.weight) * PIXEL};
	}

	public float wind() {
		return wind * (float) weight;
	}

	/** 布がまっすぐ下へ垂れる時の、体から見た角度（後ろが+、ラジアン）。 */
	public float hang() {
		return hang * (float) weight;
	}

	/** 全身の回転。小物・手の物・鎧も一緒に回る。 */
	public void turn(PoseStack stack) {
		stack.translate(shift[0], shift[1] + HIP, shift[2]);
		stack.mulPose(root);
		stack.translate(0f, -HIP, 0f);
	}

	public void apply(PlayerModel m) {
		ModelPart[] to = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
		for (int i = 0; i < to.length; i++) {
			double[] p = parts[i];
			ModelPart t = to[i];
			t.x += (float) ((p[0] - t.x) * weight);
			t.y += (float) ((p[1] - t.y) * weight);
			t.z += (float) ((p[2] - t.z) * weight);
			t.xRot = turn(t.xRot, p[3]);
			t.yRot = turn(t.yRot, p[4]);
			t.zRot = turn(t.zRot, p[5]);
		}
	}

	private float turn(float from, double to) {
		return weight >= 1 ? (float) to : (float) (from + Math.IEEEremainder(to - from, Math.PI * 2) * weight);
	}

	/** 手首。腕の座標に入った後に呼ぶ。 */
	public void wrist(PoseStack stack) {
		float x = gripX / 16, y = (float) Rig.GRIP_R[1] / 16, z = (float) Rig.GRIP_R[2] / 16;
		stack.translate(x, y, z);
		stack.mulPose(wrist);
		stack.translate(-x, -y, -z);
	}
}
