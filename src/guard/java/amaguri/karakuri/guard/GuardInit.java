package amaguri.karakuri.guard;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

/** 担当: guard の入口。 */
public final class GuardInit {
	private GuardInit() {}

	public static void init() {
		Guards.init();
		FabricDefaultAttributeRegistry.register(Guards.TYPE, GuardEntity.createAttributes());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			GuardEntity.clearShared();
			Squads.clear();
		});
	}
}
