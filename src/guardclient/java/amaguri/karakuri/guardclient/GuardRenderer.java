package amaguri.karakuri.guardclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.fx.HitStop;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.GuardLogic;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** 人形の描画。レンズの色はテクスチャの差し替え、発見ゲージは頭上の文字。 */
public class GuardRenderer extends MobRenderer<GuardEntity, GuardRenderState, GuardModel> {
	private static final Identifier[] TEXTURES = {
		Karakuri.id("textures/entity/guard.png"),
		Karakuri.id("textures/entity/guard_suspicious.png"),
		Karakuri.id("textures/entity/guard_spotted.png")
	};

	public GuardRenderer(EntityRendererProvider.Context context) {
		super(context, new GuardModel(context.bakeLayer(GuardModel.LAYER)), 0.4f);
	}

	@Override
	public GuardRenderState createRenderState() {
		return new GuardRenderState();
	}

	@Override
	public void extractRenderState(GuardEntity entity, GuardRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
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
		if (entity.isBoss() && state.distanceToCameraSq < 48 * 48) {
			Component name = Component.literal("親方");
			mark = mark == null ? name : Component.literal("親方 ").append(mark);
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
		return state.dead ? 0 : super.getShadowRadius(state);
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
		return TEXTURES[Math.max(0, Math.min(2, state.mood))];
	}
}
