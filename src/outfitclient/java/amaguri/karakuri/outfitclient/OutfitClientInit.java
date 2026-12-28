package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Outfit;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

/** 担当: 外装の見た目。舞台の次元では、本人の代わりに外装ごとのからくり人形を描く。 */
public final class OutfitClientInit {
	private OutfitClientInit() {}

	public static void init() {
		for (Outfit outfit : Outfit.values()) {
			ModelLayerRegistry.registerModelLayer(layer(outfit, false), () -> PuppetMeshes.create(outfit.ordinal(), false));
			ModelLayerRegistry.registerModelLayer(layer(outfit, true), () -> PuppetMeshes.create(outfit.ordinal(), true));
		}
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new PuppetLayer(avatar, context));
		});
	}

	static ModelLayerLocation layer(Outfit outfit, boolean glow) {
		return new ModelLayerLocation(Karakuri.id(name(outfit)), glow ? "glow" : "main");
	}

	/** テクスチャとモデル層に使う名前。 */
	static String name(Outfit outfit) {
		return "outfit_" + outfit.name().toLowerCase(java.util.Locale.ROOT);
	}
}
