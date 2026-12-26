package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Outfit;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** 着ている外装（Outfit.get）に合わせて小物を描く。 */
final class OutfitLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private final OutfitModel[] models = new OutfitModel[Outfit.values().length];
	private final Identifier[] textures = new Identifier[Outfit.values().length];

	OutfitLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		for (Outfit outfit : Outfit.values()) {
			int i = outfit.ordinal();
			models[i] = new OutfitModel(context.bakeLayer(OutfitClientInit.layer(outfit)), parent.getModel());
			textures[i] = Karakuri.id("textures/entity/" + OutfitClientInit.name(outfit) + ".png");
		}
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
			float yRot, float xRot) {
		if (state.isInvisible || state.isSpectator) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !(mc.level.getEntity(state.id) instanceof Player player)) return;
		int i = Outfit.get(player).ordinal();
		collector.submitModel(models[i], state, poseStack, RenderTypes.entityCutout(textures[i]), light,
			LivingEntityRenderer.getOverlayCoords(state, 0f), state.outlineColor, null);
	}
}
