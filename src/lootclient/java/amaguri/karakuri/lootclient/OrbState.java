package amaguri.karakuri.lootclient;

import amaguri.karakuri.loot.LootKind;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** 玉の描画に使う値。 */
public class OrbState extends EntityRenderState {
	LootKind kind = LootKind.HEAL_S;
	boolean hidden;
	int id;
}
