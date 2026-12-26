package amaguri.karakuri.guardclient;

import amaguri.karakuri.guard.Guards;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** 担当: guard のクライアント入口。 */
public final class GuardClientInit {
	private GuardClientInit() {}

	public static void init() {
		ModelLayerRegistry.registerModelLayer(GuardModel.LAYER, GuardModel::createLayer);
		EntityRendererRegistry.register(Guards.TYPE, GuardRenderer::new);
	}
}
