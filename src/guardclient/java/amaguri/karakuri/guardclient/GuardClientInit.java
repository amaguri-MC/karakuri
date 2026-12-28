package amaguri.karakuri.guardclient;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.guard.Guards;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

/** 担当: guard のクライアント入口。 */
public final class GuardClientInit {
	private GuardClientInit() {}

	public static void init() {
		for (GuardKind kind : GuardKind.values()) {
			ModelLayerRegistry.registerModelLayer(KindModel.layer(kind), () -> KindMeshes.create(kind));
		}
		EntityRendererRegistry.register(Guards.TYPE, GuardRenderer::new);
		EntityRendererRegistry.register(Guards.BOLT, BoltRenderer::new);
		LevelRenderEvents.COLLECT_SUBMITS.register(GuardSigns::render);
	}
}
