package amaguri.karakuri.outfitclient;

import amaguri.karakuri.Outfit;
import amaguri.karakuri.Realms;
import amaguri.karakuri.view.Anims;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.item.ItemStack;

/** 誰を人形の姿で描くか。舞台で動くのは人形で、操る本人は飛行船の椅子にいる。 */
public final class Puppets {
	/** 操り糸を描くか（設定から書き換える）。 */
	public static boolean threads = true;

	/** 選ぶ画面の見本。描く直前に入れ、描いたら必ず null に戻す。 */
	public static Outfit sample;

	/** 描画の材料。outfit は外装の番号、skill は道具を使っている強さ。 */
	record Look(int outfit, float skill) {}

	private static final RenderStateDataKey<Look> KEY = RenderStateDataKey.create(() -> "karakuri puppet");

	private Puppets() {}

	/** 本人の姿（スキン）で描く時 true。今は常に人形。人形遣い自身が動く時のためのつなぎ口。 */
	public static boolean asSelf(AbstractClientPlayer p) {
		return false;
	}

	/** 人形の姿で描くか。舞台の外では普通のスキン。 */
	public static boolean shown(AbstractClientPlayer p) {
		return sample != null || Realms.ours(p.level()) && !asSelf(p);
	}

	/** 描画の材料が集まった後に呼ぶ。人形なら、鎧など体に重ねる物を全部外す。材料は使い回されるので毎回書く。 */
	public static void extract(AbstractClientPlayer p, AvatarRenderState s) {
		FabricRenderState data = (FabricRenderState) (Object) s;
		if (!shown(p)) {
			data.setData(KEY, null);
			return;
		}
		data.setData(KEY, new Look((sample != null ? sample : Outfit.get(p)).ordinal(), Anims.skill(p)));
		if (TrickFx.dived(p.getId())) {
			// 墨に潜っている間は、体も持ち物も影も描かない（床の墨は TrickFx）
			s.isInvisible = s.isInvisibleToPlayer = true;
			s.rightHandItemState.clear();
			s.leftHandItemState.clear();
			s.shadowPieces.clear();
		}
		s.headEquipment = ItemStack.EMPTY;
		s.chestEquipment = ItemStack.EMPTY;
		s.legsEquipment = ItemStack.EMPTY;
		s.feetEquipment = ItemStack.EMPTY;
		s.headItem.clear();
		s.wornHeadType = null;
		s.wornHeadProfile = null;
		s.heldOnHead.clear();
		s.parrotOnLeftShoulder = null;
		s.parrotOnRightShoulder = null;
		s.arrowCount = 0;
		s.stingerCount = 0;
		s.showCape = false;
		s.showExtraEars = false;
	}

	public static void clear(AvatarRenderState s) {
		((FabricRenderState) (Object) s).setData(KEY, null);
	}

	static Look look(AvatarRenderState s) {
		return ((FabricRenderState) (Object) s).getData(KEY);
	}

	/** バニラの体を描かせない印。 */
	public static boolean hidesBody(LivingEntityRenderState s) {
		return s instanceof AvatarRenderState a && look(a) != null;
	}
}
