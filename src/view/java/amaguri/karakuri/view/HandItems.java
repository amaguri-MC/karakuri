package amaguri.karakuri.view;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.fx.ArtFx;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** 動作で形の変わる武器（伸びる十尺、玉の出ている一番星）と、左手にも持つ武器（打出・幕引き）。クライアントスレッド専用。 */
final class HandItems {
	private static final Map<String, ItemStack> STACKS = new HashMap<>();

	private HandItems() {}

	/** 十尺の開き具合。0=たたんだまま、1〜3=だんだん長い。t は動作の進み 0〜1。 */
	static int stretch(String anim, double t) {
		return switch (anim) {
			case "SWING_A" -> step(t, 0.2, 0.3, 0.38, 0.68, 0.78, 0.88);
			// 払いは半ばまで
			case "SWING_B" -> Math.min(2, step(t, 0.12, 0.24, 2, 2, 0.82, 0.9));
			case "SWING_C" -> step(t, 0.16, 0.26, 0.36, 0.8, 0.88, 0.95);
			case "HEAVY" -> step(t, 0.14, 0.2, 0.27, 0.58, 0.7, 0.8);
			case "SPIN" -> t > 0.1 && t < 0.86 ? 2 : 0;
			case "TAKEDOWN" -> t > 0.22 && t < 0.86 ? 1 : 0;
			default -> 0;
		};
	}

	private static int step(double t, double a, double b, double c, double d, double e, double f) {
		return t < a || t > f ? 0 : t < b || t > e ? 1 : t < c || t > d ? 2 : 3;
	}

	private static ItemStack stack(Weapon w, String model) {
		return STACKS.computeIfAbsent(w.name() + model, k -> {
			ItemStack s = new ItemStack(WeaponInit.item(w));
			if (!model.isEmpty()) s.set(DataComponents.ITEM_MODEL, Karakuri.id(model));
			return s;
		});
	}

	private static void put(AbstractClientPlayer p, AvatarRenderState s, HumanoidArm arm, ItemStack stack) {
		boolean right = arm == HumanoidArm.RIGHT;
		ItemStackRenderState to = right ? s.rightHandItemState : s.leftHandItemState;
		Minecraft.getInstance().getItemModelResolver().updateForLiving(to, stack,
			right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, p);
	}

	/** 持ち物の材料が決まった後に呼ぶ。stretch は十尺の開き具合。 */
	static void apply(AbstractClientPlayer p, AvatarRenderState s, Weapon w, int stretch) {
		if (w == null) return;
		switch (w) {
			case UCHIDE, MAKUHIKI -> put(p, s, s.mainArm.getOpposite(), stack(w, ""));
			case JUSSHAKU -> {
				if (stretch > 0) put(p, s, s.mainArm, stack(w, "jusshaku_" + stretch));
			}
			case ICHIBAN -> {
				if (ArtFx.ballAway(p.getId())) put(p, s, s.mainArm, stack(w, "ichiban_out"));
			}
			default -> {}
		}
	}
}
