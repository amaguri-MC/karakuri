package amaguri.karakuri.guardclient;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.fx.HitStop;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.GuardLogic;
import amaguri.karakuri.guard.Tactics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** 人形の描画。レンズの色はテクスチャの差し替え、発見ゲージは頭上の文字。 */
public class GuardRenderer extends MobRenderer<GuardEntity, GuardRenderState, EntityModel<GuardRenderState>> {
	private static final String[] MOODS = {"", "_suspicious", "_spotted"};
	private static final Identifier[][] TEXTURES = new Identifier[GuardKind.values().length][MOODS.length];

	static {
		for (GuardKind kind : GuardKind.values()) {
			String name = kind == GuardKind.SENTRY ? "guard" : "guard_" + kind.name().toLowerCase(Locale.ROOT);
			for (int i = 0; i < MOODS.length; i++) TEXTURES[kind.ordinal()][i] = Karakuri.id("textures/entity/" + name + MOODS[i] + ".png");
		}
	}

	private final java.util.Map<GuardKind, EntityModel<GuardRenderState>> models = new java.util.EnumMap<>(GuardKind.class);

	public GuardRenderer(EntityRendererProvider.Context context) {
		super(context, new GuardModel(context.bakeLayer(GuardModel.LAYER)), 0.4f);
		for (GuardKind kind : GuardKind.values()) {
			models.put(kind, kind == GuardKind.SENTRY ? model : new KindModel(kind, context.bakeLayer(KindModel.layer(kind))));
		}
	}

	/** 種類の絵。部品が飛び散る時にも使う。 */
	public static Identifier texture(GuardKind kind, int mood) {
		return TEXTURES[kind.ordinal()][Math.max(0, Math.min(2, mood))];
	}

	@Override
	public void submit(GuardRenderState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		model = models.get(state.kind);
		super.submit(state, pose, out, camera);
	}

	@Override
	protected void setupRotations(GuardRenderState state, PoseStack pose, float bodyRot, float scale) {
		super.setupRotations(state, pose, bodyRot, scale);
		if (state.ceiling) {
			pose.translate(0, state.boundingBoxHeight, 0);
			pose.mulPose(Axis.ZP.rotationDegrees(180));
		}
	}

	@Override
	public GuardRenderState createRenderState() {
		return new GuardRenderState();
	}

	@Override
	public void extractRenderState(GuardEntity entity, GuardRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.kind = entity.kind();
		state.act = entity.act();
		state.actAge = entity.actAge(partialTick);
		state.actT = Math.max(0, Math.min(1, state.actAge / Math.max(1, Tactics.ticks(state.kind, state.act))));
		state.shield = entity.shield();
		state.leader = entity.isLeader();
		state.boosted = entity.boosted();
		state.ceiling = entity.onCeiling();
		state.mood = entity.mood();
		state.gauge = entity.gauge();
		state.attack = entity.getAttackAnim(partialTick);
		state.stomp = entity.stomping();
		int windup = entity.windup();
		state.windup = windup <= 0 ? 0 : Math.max(0, Math.min(1, (GuardLogic.WINDUP - windup + partialTick) / GuardLogic.WINDUP));
		state.hurt = entity.hurtTime <= 0 ? 0 : Math.max(0, (entity.hurtTime - partialTick) / Math.max(1, entity.hurtDuration));
		// 赤い色替えはやめて白く光らせる
		state.hasRedOverlay = false;
		state.dead = entity.isDeadOrDying();
		if (state.dead) {
			state.isInvisible = true;
			state.isInvisibleToPlayer = true;
			state.deathTime = 0;
			state.nameTag = null;
			return;
		}
		// 当たった瞬間は姿勢を止める
		HitStop.freeze(entity.getId(), state);
		Component mark = mark(state.mood, state.gauge);
		if (Taken.is(state.act)) {
			state.nameTag = null;
			return;
		}
		if (entity.isBoss() && state.distanceToCameraSq < 48 * 48) {
			Component name = Component.literal("親方");
			mark = mark == null ? name : Component.literal("親方 ").append(mark);
		}
		if (entity.isLeader() && state.distanceToCameraSq < 48 * 48) {
			Component name = Component.literal("班長").withColor(0xF2B134);
			mark = mark == null ? name : Component.literal("班長 ").withColor(0xF2B134).append(mark);
		}
		if (mark != null && !state.isInvisible && state.distanceToCameraSq < 32 * 32) {
			state.nameTag = mark;
			state.nameTagAttachment = new Vec3(0, state.boundingBoxHeight, 0);
		}
	}

	@Override
	protected float getWhiteOverlayProgress(GuardRenderState state) {
		return state.hurt > 0.6f ? 0.85f : 0;
	}

	@Override
	protected float getShadowRadius(GuardRenderState state) {
		return state.dead || state.ceiling ? 0 : super.getShadowRadius(state) * Math.max(0.8f, state.boundingBoxWidth / 0.6f);
	}

	/** 平穏なら null、怪しむ間は「？」とゲージ、発見で「！」。 */
	private static Component mark(int mood, float gauge) {
		if (mood == GuardEntity.SPOTTED) return Component.literal("！").withColor(0xE4342C);
		if (gauge > 0) {
			int filled = Math.min(5, (int) Math.ceil(gauge * 5));
			return Component.literal("？ " + "■".repeat(filled) + "□".repeat(5 - filled)).withColor(0xF0CC30);
		}
		return mood == GuardEntity.SUSPICIOUS ? Component.literal("？").withColor(0xF0CC30) : null;
	}

	@Override
	public Identifier getTextureLocation(GuardRenderState state) {
		return texture(state.kind, state.mood);
	}
}
