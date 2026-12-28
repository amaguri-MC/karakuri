package amaguri.karakuri.moveclient;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.move.MoveMath;
import amaguri.karakuri.net.AbilityPayload;
import amaguri.karakuri.view.Anims;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** 担当: move のクライアント入口。 */
public final class MoveClientInit {
	/** 歯車盤のキー（画面を開くのは ui 担当）。 */
	public static KeyMapping BOARD_KEY;
	/** 受け身のキー（ダッシュキーを短く押しても出る）。 */
	public static KeyMapping ROLL_KEY;
	/** 道具のキー（外装の道具1〜4）。 */
	public static KeyMapping[] ABILITY_KEYS;

	/** 次に道具の動作を先に再生してよいまでの tick（サーバーの間隔と同じ）。 */
	private static int skillWait;

	private MoveClientInit() {}

	public static void init() {
		KeyMapping.Category category = KeyMapping.Category.register(Karakuri.id("keys"));
		int[] codes = {InputConstants.KEY_Z, InputConstants.KEY_X, InputConstants.KEY_C, InputConstants.KEY_V};
		ABILITY_KEYS = new KeyMapping[codes.length];
		for (int i = 0; i < codes.length; i++) {
			ABILITY_KEYS[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.karakuri.skill" + (i + 1), InputConstants.Type.KEYSYM, codes[i], category));
		}
		ROLL_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.karakuri.roll", InputConstants.Type.KEYSYM, InputConstants.KEY_LALT, category));
		BOARD_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.karakuri.board", InputConstants.Type.KEYSYM, InputConstants.KEY_G, category));
		ClientTickEvents.START_CLIENT_TICK.register(MoveClientInit::tick);
	}

	private static void tick(Minecraft mc) {
		MoveController.tick(mc);
		if (skillWait > 0) skillWait--;
		for (int i = 0; i < ABILITY_KEYS.length; i++) {
			boolean pressed = false;
			while (ABILITY_KEYS[i].consumeClick()) pressed = true;
			if (!pressed || mc.player == null || mc.gui.screen() != null || !ClientPlayNetworking.canSend(AbilityPayload.TYPE)) continue;
			// ワイヤーの勢いを移動技が打ち消さないようにする
			Outfit outfit = Outfit.get(mc.player);
			if (outfit == Outfit.NOVICE && i == 2 || outfit == Outfit.FIREWORK && i == 2) MoveController.cancel();
			ClientPlayNetworking.send(new AbilityPayload(i));
			if (skillWait <= 0 && ClientState.energy >= outfit.skills[i].cost()) {
				skillWait = 10;
				Anims.local(Anim.SKILL, MoveMath.SKILL_ANIM, i);
			}
		}
	}
}
