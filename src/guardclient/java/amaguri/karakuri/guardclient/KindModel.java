package amaguri.karakuri.guardclient;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.guard.Act;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;

/** 見張り以外の6種の動き。形は KindMeshes。正面は -Z、y は下向きで足元が 24。 */
public class KindModel extends EntityModel<GuardRenderState> {
	private static final float GROUND = 24;

	private final GuardKind kind;

	public KindModel(GuardKind kind, ModelPart root) {
		super(root);
		this.kind = kind;
	}

	/** 種類ごとの層。見張りは従来の層を使う。 */
	public static ModelLayerLocation layer(GuardKind kind) {
		return kind == GuardKind.SENTRY ? GuardModel.LAYER
			: new ModelLayerLocation(Karakuri.id("guard_" + kind.name().toLowerCase(java.util.Locale.ROOT)), "main");
	}

	private ModelPart part(String name) {
		return root.getChild(name);
	}

	private static float sin(double a) {
		return (float) Math.sin(a);
	}

	private static float cos(double a) {
		return (float) Math.cos(a);
	}

	/** 出だしが速く、終わりがゆっくり。 */
	private static float out(float t) {
		return 1 - (1 - t) * (1 - t);
	}

	/** 全体を足元を軸に傾けて持ち上げる。前が正。 */
	private void tilt(float pitch, float roll, float lift) {
		root.xRot = pitch;
		root.zRot = roll;
		root.x = GROUND * sin(roll);
		root.y = 2 * GROUND - GROUND * cos(pitch) - GROUND * cos(roll) - lift;
		root.z = -GROUND * sin(pitch);
	}

	@Override
	public void setupAnim(GuardRenderState s) {
		super.setupAnim(s);
		root.resetPose();
		tilt(0, 0, 0);
		ModelPart head = part("head");
		head.yRot = (float) Math.toRadians(s.yRot);
		head.xRot = (float) Math.toRadians(s.xRot) * 0.7f;
		float move = Math.min(1, s.walkAnimationSpeed * 1.5f);
		if (s.act == Act.NONE && move < 0.1f && s.mood != 2) {
			// 立ち止まると見回す。首はカクッと止まる
			head.yRot += Math.max(-1, Math.min(1, sin(s.ageInTicks * 0.045f) * 1.8f)) * (s.mood == 1 ? 0.5f : 0.3f);
		}
		switch (kind) {
			case SWEEPER -> sweeper(s, head, move);
			case SHIELD -> shield(s, head, move);
			case ARCHER -> archer(s, head, move);
			case RAMMER -> rammer(s, head, move);
			case CRAWLER -> crawler(s, head, move);
			case DRUMMER -> drummer(s, head, move);
			case SENTRY -> {}
		}
		if (s.hurt > 0) {
			float h = s.hurt * s.hurt;
			root.xRot -= 0.35f * h;
			root.z += GROUND * 0.35f * h;
			head.xRot -= 0.4f * h;
		}
		Taken.apply(root, s);
	}

	/** 目を回す: 首がぐらぐらして体が前後に揺れる。 */
	private void dizzy(GuardRenderState s, ModelPart head) {
		float fade = Math.min(1, (1 - s.actT) * 4);
		tilt(0.18f * sin(s.ageInTicks * 0.35f) * fade, 0.16f * cos(s.ageInTicks * 0.35f) * fade, 0);
		head.zRot = 0.45f * sin(s.ageInTicks * 0.5f) * fade;
		head.xRot = 0.3f;
		head.yRot = 0.5f * cos(s.ageInTicks * 0.5f) * fade;
	}

	private void sweeper(GuardRenderState s, ModelPart head, float move) {
		ModelPart skirt = part("skirt"), left = part("left_arm"), right = part("right_arm");
		// 穂先で跳ねて進む。着地でつぶれ、跳ねる時に伸びる
		float phase = s.walkAnimationPos * 1.3f;
		float hop = Math.abs(sin(phase)) * move;
		float idle = 0.03f * sin(s.ageInTicks * 0.15f);
		tilt(0.22f * move, 0.2f * sin(phase) * move, 3.5f * hop);
		skirt.yScale = 0.88f + 0.2f * hop + idle;
		skirt.xScale = skirt.zScale = 1.1f - 0.16f * hop - idle;
		skirt.yRot = 0.35f * sin(phase) * move;
		left.zRot = -0.5f - 0.5f * hop;
		right.zRot = 0.5f + 0.5f * hop;
		left.xRot = 0.8f * sin(phase);
		right.xRot = -0.8f * sin(phase);
		if (s.act == Act.STRIKE) {
			float e = out(s.actT);
			tilt(-0.4f * e, 0, 2 * e);
			left.xRot = right.xRot = -2.7f * e;
			left.zRot = -0.3f;
			right.zRot = 0.3f;
		} else if (s.attack > 0) {
			float t = Math.min(1, s.attack * 2);
			tilt(0.65f * sin(s.attack * Math.PI), 0, 0);
			left.xRot = right.xRot = -2.7f + 3.1f * t;
		} else if (s.act == Act.STUN) {
			dizzy(s, head);
		}
	}

	private void shield(GuardRenderState s, ModelPart head, float move) {
		ModelPart lid = part("shield"), left = part("left_arm"), right = part("right_arm");
		lid.visible = s.shield > 0;
		// どっしりした左右の踏み替え
		float phase = s.walkAnimationPos * 0.8f;
		float step = sin(phase) * move;
		part("left_leg").xRot = 0.6f * cos(phase) * move;
		part("right_leg").xRot = -0.6f * cos(phase) * move;
		tilt(0.06f * move, 0.09f * step, 0.8f * Math.abs(step));
		left.xRot = -0.15f;
		right.xRot = 0.25f * step - 0.1f;
		float breathe = 0.3f * sin(s.ageInTicks * 0.08f);
		lid.y += breathe;
		if (s.mood == 2) {
			// 構える: 盾を上げて目だけ出す
			lid.y -= 1.5f;
			lid.z -= 0.5f;
			left.xRot = -0.35f;
			right.xRot -= 0.6f;
			head.xRot += 0.1f;
		}
		// 欠けるほど傾く
		if (s.shield > 0 && s.shield < 0.5f) lid.zRot = 0.16f;
		if (s.shield <= 0) {
			left.xRot = -0.9f + 0.4f * step;
			left.zRot = -0.3f;
		}
		if (s.act == Act.STRIKE) {
			float e = out(s.actT);
			right.xRot = -2.6f * e;
			right.zRot = 0.35f * e;
			lid.z += 1.5f * e;
			lid.xRot = -0.12f * e;
			tilt(-0.2f * e, 0, 0);
		} else if (s.attack > 0) {
			float t = Math.min(1, s.attack * 2.2f), b = sin(s.attack * Math.PI);
			right.xRot = -2.6f + 2.4f * t;
			lid.z -= 5 * b;
			left.xRot -= 0.5f * b;
			tilt(0.32f * b, 0, 0);
		} else if (s.act == Act.STUN) {
			dizzy(s, head);
			lid.xRot = 0.9f;
			lid.y += 5;
			left.xRot = 0.2f;
			left.zRot = -0.8f;
			right.zRot = 0.8f;
		}
	}

	private void archer(GuardRenderState s, ModelPart head, float move) {
		ModelPart left = part("left_arm"), right = part("right_arm"), body = part("body");
		ModelPart string = left.getChild("bow").getChild("string"), arrow = right.getChild("arrow");
		string.xScale = string.yScale = 0.35f;
		arrow.visible = s.act == Act.AIM;
		// 竹馬のような大股
		float phase = s.walkAnimationPos * 0.75f;
		float swing = cos(phase) * move;
		part("left_leg").xRot = 0.75f * swing;
		part("right_leg").xRot = -0.75f * swing;
		tilt(0.08f * move, 0.05f * sin(phase) * move, 1.2f * Math.abs(sin(phase)) * move);
		left.xRot = -0.5f - 0.2f * swing;
		left.zRot = -0.08f;
		right.xRot = 0.5f * swing;
		right.zRot = 0.08f;
		if (s.act == Act.AIM) {
			// 半身で弓を立て、引き絞る。引くほど後ろへ反る
			float raise = out(Math.min(1, s.actT * 4)), pull = out(Math.max(0, Math.min(1, (s.actT - 0.2f) / 0.55f)));
			float shake = s.actT > 0.75f ? 0.02f * sin(s.ageInTicks * 3) : 0;
			float pitch = head.xRot;
			body.yRot = 0.55f * raise;
			head.xRot = pitch;
			left.xRot = (-1.57f + pitch) * raise + shake;
			left.yRot = 0.12f * raise;
			right.xRot = (-1.57f + pitch) * raise + shake;
			right.yRot = 0.1f - 0.35f * pull;
			right.z += 4.5f * pull;
			right.zRot = 0;
			string.y += 2.6f * pull;
			tilt(-0.07f * pull, 0, 0);
		} else if (s.attack > 0) {
			float b = 1 - s.attack;
			left.xRot = -1.57f;
			right.xRot = -1.57f + 1.2f * s.attack;
			right.z += 6 * b;
			tilt(-0.14f * b, 0, 0);
		}
	}

	private void rammer(GuardRenderState s, ModelPart head, float move) {
		ModelPart[] discs = {part("cone"), part("belt"), part("cap")};
		// 普段はゆっくり回り、首だけ正面を向く。傾きながら歳差で揺れる
		float spin = s.ageInTicks * (s.mood == 2 ? 0.5f : 0.22f);
		float wobble = 0.1f + 0.05f * move;
		float turn = s.ageInTicks * 0.16f;
		tilt(wobble * cos(turn) + 0.12f * move, wobble * sin(turn), 0);
		if (s.act == Act.SPIN) {
			float e = s.actT * s.actT;
			spin = s.ageInTicks * 0.5f + s.actAge * s.actAge * 0.14f;
			tilt(-0.3f * out(s.actT), 0.05f * sin(s.ageInTicks * 2.5f) * e, 1.5f * e);
			head.xRot = 0.25f;
		} else if (s.act == Act.CHARGE) {
			spin = s.ageInTicks * 2.4f;
			tilt(0.42f, 0.04f * sin(s.ageInTicks * 2.5f), 0);
			head.xRot = -0.35f;
		} else if (s.act == Act.STUN) {
			// 止まりかけの独楽: 大きく傾いて転げる
			spin = s.ageInTicks * 0.12f;
			float a = s.ageInTicks * 0.28f, r = 0.5f * Math.min(1, s.actAge / 5) * Math.min(1, (1 - s.actT) * 5);
			tilt(r * cos(a), r * sin(a), 0);
			head.zRot = 0.5f * sin(s.ageInTicks * 0.45f);
		} else if (s.act == Act.RECOVER) {
			spin = s.ageInTicks * (1.4f - s.actT);
			tilt(-0.35f * (1 - s.actT), 0, 0);
		}
		for (int i = 0; i < discs.length; i++) discs[i].yRot = i == 1 ? -spin : spin;
	}

	private void crawler(GuardRenderState s, ModelPart head, float move) {
		ModelPart body = part("body");
		body.getChild("key").zRot = s.ageInTicks * (s.mood == 2 ? 0.5f : 0.15f);
		float phase = s.act == Act.CLING ? s.ageInTicks * 0.9f : s.walkAnimationPos * 2.2f;
		float stride = s.act == Act.CLING ? 1 : move;
		float crouch = 0, spread = 0, lift = 0;
		if (s.act == Act.READY) {
			// 沈み込んで細かく震える
			crouch = out(Math.min(1, s.actT * 2));
			body.zRot = 0.06f * sin(s.ageInTicks * 3) * s.actT;
		} else if (s.act == Act.POUNCE) {
			spread = 1;
			tilt(-0.35f + 0.5f * s.actT, 0, 0);
		} else if (s.act == Act.CLIMB) {
			tilt(-1.1f * out(Math.min(1, s.actT * 3)), 0, 0);
			spread = -0.6f;
		} else if (s.act == Act.STUN || s.act == Act.RECOVER) {
			float e = Math.min(1, s.actAge / 3) * Math.min(1, (1 - s.actT) * 3);
			crouch = 0.9f * e;
			spread = 0.5f * e;
			head.zRot = 0.4f * sin(s.ageInTicks * 0.5f) * e;
		} else if (s.act == Act.STRIKE) {
			lift = out(s.actT);
		}
		float drop = 3.2f * crouch - 0.5f * sin(phase * 2) * stride * 0.6f;
		body.y += drop;
		head.y += drop + 0.4f;
		if (s.attack > 0) head.z -= 3 * sin(s.attack * Math.PI);
		for (int side = 0; side < 2; side++) {
			for (int i = 0; i < 3; i++) {
				String id = (side == 0 ? "r" : "l") + i;
				ModelPart leg = part("leg_" + id), thigh = leg.getChild("thigh_" + id), shin = thigh.getChild("shin_" + id);
				// 前後の脚と反対側の中脚が一緒に動く三脚歩行
				float p = phase + ((i + side) % 2 == 0 ? 0 : (float) Math.PI);
				float up = Math.max(0, sin(p)) * stride;
				leg.yRot += (side == 0 ? 1 : -1) * 0.38f * cos(p) * stride;
				thigh.zRot -= 0.35f * up;
				leg.y += drop;
				// 体が沈んだ分だけ脚を立てて、足先を床に残す
				thigh.zRot -= 0.3f * crouch;
				shin.zRot += 0.1f * crouch - 0.7f * spread;
				if (spread > 0) thigh.zRot += 0.35f * spread;
				if (i == 0 && lift > 0) {
					thigh.zRot -= 0.9f * lift;
					shin.zRot -= 0.8f * lift;
				}
			}
		}
	}

	private void drummer(GuardRenderState s, ModelPart head, float move) {
		ModelPart left = part("left_arm"), right = part("right_arm"), body = part("body"), halo = part("halo");
		float phase = s.walkAnimationPos * 0.8f;
		part("left_leg").xRot = 0.6f * cos(phase) * move;
		part("right_leg").xRot = -0.6f * cos(phase) * move;
		float roll = 0.08f * sin(phase) * move;
		tilt(0, roll, 0.7f * Math.abs(sin(phase)) * move);
		left.xRot = -0.3f;
		right.xRot = -0.3f;
		left.zRot = -0.2f;
		right.zRot = 0.2f;
		if (s.mood == 2 && s.act == Act.NONE) {
			// 左右交互の連打。10tick で1打ずつ、打つ瞬間に体が沈む
			float beat = s.ageInTicks * (float) Math.PI / 10;
			float l = Math.max(0, sin(beat)), r = Math.max(0, -sin(beat));
			left.xRot = -0.9f - 1.7f * out(l);
			right.xRot = -0.9f - 1.7f * out(r);
			left.yRot = 0.55f;
			right.yRot = -0.55f;
			float hit = (float) Math.pow(Math.abs(cos(beat)), 6);
			float puff = 1 + 0.05f * hit;
			body.xScale = body.zScale = puff;
			body.yScale = 1 - 0.04f * hit;
			head.y -= 0.8f * (1 - hit);
			head.zRot = 0.12f * sin(beat);
			halo.zRot = 0.06f * sin(beat);
			halo.xScale = halo.yScale = 1 + 0.05f * hit;
		} else if (s.act == Act.STUN) {
			dizzy(s, head);
		}
	}
}
