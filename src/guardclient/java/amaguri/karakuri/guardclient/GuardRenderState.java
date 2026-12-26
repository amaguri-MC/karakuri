package amaguri.karakuri.guardclient;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** 描画に使う人形の状態。 */
public class GuardRenderState extends LivingEntityRenderState {
	public int mood;
	public float gauge;
	public float attack;
	public boolean stomp;
	/** 被弾ののけぞり 1→0。 */
	public float hurt;
	/** 予備動作の進み 0→1。 */
	public float windup;
	/** 倒れた（部品は fx が飛ばすので本体は描かない）。 */
	public boolean dead;
}
