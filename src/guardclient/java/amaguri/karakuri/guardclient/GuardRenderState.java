package amaguri.karakuri.guardclient;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** 描画に使う人形の状態。 */
public class GuardRenderState extends LivingEntityRenderState {
	public int mood;
	public float gauge;
	public float attack;
	public boolean stomp;
}
