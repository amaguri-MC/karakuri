package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Outfit;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

/** 担当: 外装の見た目。本人のスキンの上に小物を重ねる。 */
public final class OutfitClientInit {
	private OutfitClientInit() {}

	public static void init() {
		for (Outfit outfit : Outfit.values()) {
			ModelLayerRegistry.registerModelLayer(layer(outfit), switch (outfit) {
				case NOVICE -> OutfitMeshes::novice;
				case FIREWORK -> OutfitMeshes::firework;
				case CARPENTER -> OutfitMeshes::carpenter;
				case SHADOW -> OutfitMeshes::shadow;
				case CLOCKMAKER -> OutfitMeshes::clockmaker;
			});
		}
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new OutfitLayer(avatar, context));
		});
	}

	static ModelLayerLocation layer(Outfit outfit) {
		return new ModelLayerLocation(Karakuri.id(name(outfit)), "main");
	}

	/** テクスチャとモデル層に使う名前。 */
	static String name(Outfit outfit) {
		return "outfit_" + outfit.name().toLowerCase(java.util.Locale.ROOT);
	}
}
