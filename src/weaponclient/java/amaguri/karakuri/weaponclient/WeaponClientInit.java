package amaguri.karakuri.weaponclient;

import amaguri.karakuri.Karakuri;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.net.AmmoPayload;
import amaguri.karakuri.net.TriggerPayload;
import amaguri.karakuri.weapon.WeaponInit;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;

/** 担当: weaponclient の入口。引き金・装填・反動・拡大。 */
public final class WeaponClientInit {
	/** TriggerPayload の action。CANCEL は「撃たずに指を離す」。 */
	private static final int PRESS = 0, RELEASE = 1, RELOAD = 2, CANCEL = 3;

	private static KeyMapping reloadKey;
	/** 短く押すと主武器⇔副武器、長く押すと近接。 */
	public static KeyMapping SWAP_KEY;
	/** 持ち替えずに近接を振る。押している間だけ近接を抜き、振り終わると元の武器へ戻る。 */
	public static KeyMapping MELEE_KEY;
	/** 近接を振った後に戻る枠。-1 なら使っていない。 */
	private static int quickBack = -1;
	private static int quickIdle;
	private static boolean quickClick;
	private static final int SWAP_HOLD = 6;
	private static int swapHeld = -1;
	/** 最後に持っていた飛び道具の枠。 */
	private static int gun;

	/** 持ち替えキーを短く押した時に出る枠。 */
	public static int nextGun(Weapon now) {
		return now == null || now.slot == Weapon.Slot.MELEE ? gun : now.slot == Weapon.Slot.PRIMARY ? 1 : 0;
	}
	private static LocalPlayer last;
	/** 引き金を引いたままの武器。null なら離している。 */
	private static Weapon pulled;
	private static long pulledAt;
	/** 持ち替えや画面の後は、一度指を離すまで引かない。 */
	private static boolean blocked;
	private static boolean clicked;
	private static long nextSwing;
	private static AmmoPayload seen;

	private WeaponClientInit() {}

	public static void init() {
		// カテゴリは move 側で登録済みのものを使う（二重登録しない）
		reloadKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.karakuri.reload", InputConstants.Type.KEYSYM, InputConstants.KEY_R, MoveClientInit.BOARD_KEY.getCategory()));
		SWAP_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.karakuri.swap", InputConstants.Type.KEYSYM, InputConstants.KEY_F, MoveClientInit.BOARD_KEY.getCategory()));
		MELEE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.karakuri.melee", InputConstants.Type.KEYSYM, InputConstants.KEY_E, MoveClientInit.BOARD_KEY.getCategory()));
		ClientTickEvents.START_CLIENT_TICK.register(WeaponClientInit::swap);
		// 武器を持つ間はバニラの攻撃と採掘を止める
		ClientPreAttackCallback.EVENT.register((mc, player, clicks) -> {
			if (held(player) == null) return false;
			if (clicks > 0) clicked = true;
			return true;
		});
		ClientTickEvents.END_CLIENT_TICK.register(WeaponClientInit::tick);
	}

	/** 武器の持ち替え。枠は 0=主武器 1=副武器 2=近接 だけを使う。 */
	private static void swap(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || !amaguri.karakuri.Realms.ours(mc.level) || p.isSpectator() || p.isCreative()) {
			swapHeld = quickBack = -1;
			quickClick = false;
			while (SWAP_KEY.consumeClick()) {}
			while (MELEE_KEY.consumeClick()) {}
			return;
		}
		// 左手への持ち替えと、数字での枠選びは使わない
		while (mc.options.keySwapOffhand.consumeClick()) {}
		for (KeyMapping slot : mc.options.keyHotbarSlots) while (slot.consumeClick()) {}
		int now = p.getInventory().getSelectedSlot();
		now = quick(mc, p, now);
		// ホイールは3つの武器の間だけを回る
		if (now > 2) p.getInventory().setSelectedSlot(now = now > 5 ? 2 : 0);
		if (now < 2) gun = now;
		boolean click = false;
		while (SWAP_KEY.consumeClick()) click = true;
		if (mc.gui.screen() != null) {
			swapHeld = -1;
			return;
		}
		if (click && swapHeld < 0) swapHeld = 0;
		if (swapHeld < 0) return;
		if (SWAP_KEY.isDown()) {
			if (swapHeld < SWAP_HOLD && ++swapHeld == SWAP_HOLD) p.getInventory().setSelectedSlot(2);
		} else {
			if (swapHeld < SWAP_HOLD) p.getInventory().setSelectedSlot(now == 2 ? gun : 1 - now);
			swapHeld = -1;
		}
	}

	/** クイック近接。戻り値は今の枠。 */
	private static int quick(Minecraft mc, LocalPlayer p, int now) {
		boolean press = false;
		while (MELEE_KEY.consumeClick()) press = true;
		if (mc.gui.screen() != null || !p.isAlive()) press = false;
		if (press) {
			if (now != 2 && now <= 2) {
				quickBack = now;
				p.getInventory().setSelectedSlot(now = 2);
			}
			quickClick = true;
			quickIdle = 0;
		}
		if (quickBack < 0) return now;
		if (now != 2) {
			// 自分で持ち替えた
			quickBack = -1;
			return now;
		}
		boolean busy = MELEE_KEY.isDown() || pulled != null || quickClick || amaguri.karakuri.view.Finisher.busy();
		quickIdle = busy ? 0 : quickIdle + 1;
		Weapon w = held(p);
		// 引き金を引いたらすぐ、何もしなければ振り終わってから、元の武器へ
		if (!busy && (mc.options.keyAttack.isDown() || quickIdle > (w == null ? 8 : w.interval))) {
			p.getInventory().setSelectedSlot(now = quickBack);
			quickBack = -1;
		}
		return now;
	}

	/** 手に持っている武器。無ければ null。 */
	public static Weapon held(LocalPlayer p) {
		return p == null ? null : WeaponInit.of(p.getMainHandItem());
	}

	/** 装填キーの名前（画面の案内に使う）。 */
	public static String reloadKeyName() {
		return reloadKey.getTranslatedKeyMessage().getString();
	}

	/** ためている時間(tick)。引いていなければ 0。 */
	public static int heldTicks(Weapon w) {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null || pulled != w ? 0 : (int) Math.max(0, p.level().getGameTime() - pulledAt);
	}

	/** 遠雷を右クリックで覗いているか（mixin が使う）。 */
	public static boolean zooming() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.gui.screen() == null && mc.options.keyUse.isDown() && held(mc.player) == Weapon.ENRAI;
	}

	private static void send(int action) {
		if (ClientPlayNetworking.canSend(TriggerPayload.TYPE)) ClientPlayNetworking.send(new TriggerPayload(action));
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		boolean click = clicked;
		clicked = false;
		if (p != last) {
			// 復活・次元移動・切断。引き金は必ず戻す
			if (pulled != null && p != null) {
				send(CANCEL);
				send(RELEASE);
			}
			last = p;
			pulled = null;
			blocked = true;
			seen = ClientState.ammo;
		}
		boolean reload = false;
		while (reloadKey.consumeClick()) reload = true;
		if (p == null) return;

		Weapon w = held(p);
		boolean melee = w != null && w.slot == Weapon.Slot.MELEE;
		boolean key = mc.options.keyAttack.isDown() && quickBack < 0 || melee && MELEE_KEY.isDown();
		if (quickClick && melee) {
			// 銃を撃ちながらでも、すぐ振れるように
			click = true;
			if (pulled != null && pulled != w) {
				send(CANCEL);
				send(RELEASE);
				pulled = null;
			}
			blocked = false;
		}
		quickClick = false;
		boolean usable = w != null && mc.gui.screen() == null && p.isAlive() && !p.isSpectator();

		if (pulled != null && (!usable || w != pulled)) {
			// 画面・死亡・持ち替え: 撃たずに戻す
			send(CANCEL);
			send(RELEASE);
			pulled = null;
			blocked = true;
		} else if (pulled != null && !key) {
			send(RELEASE);
			pulled = null;
		}
		if (!key && !click) blocked = false;
		if (!usable) {
			blocked = true;
		} else if (pulled == null && !blocked && (key || click)) {
			send(PRESS);
			pulled = w;
			pulledAt = p.level().getGameTime();
			if (w.slot == Weapon.Slot.MELEE && pulledAt >= nextSwing) {
				p.swing(InteractionHand.MAIN_HAND);
				nextSwing = pulledAt + w.interval;
			}
		}

		if (reload && usable && w.mag > 0) send(RELOAD);
		recoil(p, w);
	}

	/** 弾が減ったら視点を少しだけ跳ね上げる。 */
	private static void recoil(LocalPlayer p, Weapon w) {
		AmmoPayload now = ClientState.ammo;
		AmmoPayload before = seen;
		seen = now;
		if (w == null || before == null || now == before) return;
		if (now.weapon() != w.ordinal() || before.weapon() != now.weapon() || now.ammo() >= before.ammo()) return;
		float kick = switch (w) {
			case SAMIDARE -> 0.35f;
			case ENRAI -> 2.5f;
			case TAIRIN -> 2f;
			case TOORIAME -> 1.6f;
			case HAYAUCHI -> 0.8f;
			case MAWARI, YOBISUZU -> 0.5f;
			case KENKA -> 1.4f;
			case KUMODE -> 0.9f;
			case ORIZURU, FUKUWA -> 0.3f;
			// 帯は揺らさず、狙いを保たせる
			case RYUTO, SOMATO, HINOKO -> 0f;
			default -> 0.2f;
		};
		p.setXRot(Math.max(-90f, p.getXRot() - kick));
	}
}
