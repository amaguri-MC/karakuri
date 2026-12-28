package amaguri.karakuri.panel;

import amaguri.karakuri.Realms;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;

/**
 * しゃがみとダッシュの割り当てキーを、この MOD の次元にいる間だけメモリ上で入れ替える。
 * 切り替えキー方式の設定は「動作」に付いたままなので、そのまま効く。
 */
public final class KeySwap {
	private static boolean applied;
	/** 入れ替える前の割り当て。 */
	private static InputConstants.Key sneakKey;
	private static InputConstants.Key sprintKey;

	private KeySwap() {}

	static boolean optionsScreen(Screen s) {
		return s instanceof OptionsScreen || s instanceof OptionsSubScreen;
	}

	static void update(Minecraft mc) {
		boolean want = PanelConfig.swapSneakSprint && mc.level != null && Realms.ours(mc.level) && !optionsScreen(mc.gui.screen());
		if (want != applied) flip(mc);
	}

	static void suspend(Minecraft mc) {
		if (applied) flip(mc);
	}

	private static void flip(Minecraft mc) {
		KeyMapping sneak = mc.options.keyShift;
		KeyMapping sprint = mc.options.keySprint;
		// 押しっぱなし方式の押下は離す（切り替え方式では何もしないので状態が残る）
		sneak.setDown(false);
		sprint.setDown(false);
		if (!applied) {
			sneakKey = KeyMappingHelper.getBoundKeyOf(sneak);
			sprintKey = KeyMappingHelper.getBoundKeyOf(sprint);
		}
		assign(mc, !applied);
		applied = !applied;
		KeyMapping.resetMapping();
		// 押したままのキーは、新しい割り当てで拾い直す。画面を開いている時は閉じる時にバニラが拾う
		if (mc.level != null && mc.gui.screen() == null) KeyMapping.setAll();
	}

	/** 覚えておいた割り当てから決め直す（何度呼んでもずれない）。 */
	private static void assign(Minecraft mc, boolean swapped) {
		mc.options.keyShift.setKey(swapped ? sprintKey : sneakKey);
		mc.options.keySprint.setKey(swapped ? sneakKey : sprintKey);
	}

	/** options.txt へ書く直前に元へ戻す。戻したら true。 */
	public static boolean beforeSave() {
		if (!applied) return false;
		assign(Minecraft.getInstance(), false);
		return true;
	}

	public static void afterSave() {
		assign(Minecraft.getInstance(), true);
	}
}
