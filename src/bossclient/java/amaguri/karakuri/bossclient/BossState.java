package amaguri.karakuri.bossclient;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** 親方の描画に使う値。 */
public class BossState extends EntityRenderState {
	int kind;
	float yaw;
	float[][] matrices;
	/** 弱点の残り 0〜1（壊れていれば 0）。 */
	final float[] weak = new float[3];
	/** 当たった白い光。 */
	float flash;
	/** 目と炉の明るさ（眠っている間は暗い）。 */
	float power = 1;
	int phase;
	boolean gone;
}
