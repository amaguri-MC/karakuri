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
		TrickFx.init();
		MarkFx.init();
		CraftFx.init();
		for (Outfit outfit : Outfit.values()) {
			for (int k = 0; k < PuppetMeshes.KINDS.length; k++) {
				int kind = k;
				if (PuppetMeshes.has(outfit.ordinal(), kind))
					ModelLayerRegistry.registerModelLayer(layer(outfit, kind), () -> PuppetMeshes.create(outfit.ordinal(), kind));
			}
		}
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new PuppetLayer(avatar, context));
		});
	}

	static ModelLayerLocation layer(Outfit outfit, int kind) {
		return new ModelLayerLocation(Karakuri.id(name(outfit)), kind == PuppetMeshes.BOX ? "main" : PuppetMeshes.KINDS[kind]);
	}

	/** テクスチャとモデル層に使う名前。 */
	static String name(Outfit outfit) {
		return "outfit_" + outfit.name().toLowerCase(java.util.Locale.ROOT);
	}
}
