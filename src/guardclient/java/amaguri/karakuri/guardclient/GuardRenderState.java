package amaguri.karakuri.guardclient;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.guard.Act;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** 描画に使う人形の状態。 */
public class GuardRenderState extends LivingEntityRenderState {
	public GuardKind kind = GuardKind.SENTRY;
	public Act act = Act.NONE;
	/** 動作の進み 0→1。 */
	public float actT;
	/** 動作の経過 tick。 */
	public float actAge;
	/** 盾の残り 0〜1。 */
	public float shield;
	public boolean leader;
	public boolean boosted;
	public boolean ceiling;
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
