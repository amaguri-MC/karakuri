package amaguri.karakuri.panel;

import amaguri.karakuri.Gear;
import amaguri.karakuri.GearMath;
import amaguri.karakuri.GearText;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Realms;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.moveclient.MoveClientInit;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** 右ページの本文。上から積んだ段の並びで、毎フレーム作り直す（値の変化がそのまま出る）。 */
final class Pages {
	private interface Painter {
		void draw(GuiGraphicsExtractor g, int x, int y);
	}

	/** action は押せる段だけ。 */
	private record Row(int top, int height, Painter painter, Runnable action) {}

	private final List<Row> rows = new ArrayList<>();
	private final int w;
	private int height;

	private Pages(int w) {
		this.w = w;
	}

	static Pages build(int tab, LocalPlayer p, int w) {
		Pages out = new Pages(w);
		ToDoubleFunction<Stat> stat = s -> Loadout.stat(p, s);
		switch (tab) {
			case 0 -> out.tools(p, stat);
			case 1 -> out.weapons(p, stat);
			case 2 -> out.gears(p);
			default -> out.controls();
		}
		return out;
	}

	int height() {
		return height;
	}

	void draw(GuiGraphicsExtractor g, int x, int y, int from, int to) {
		for (Row r : rows) {
			int at = y + r.top;
			if (at + r.height > from && at < to) r.painter.draw(g, x, at);
		}
	}

	boolean click(double at) {
		for (Row r : rows) {
			if (r.action != null && at >= r.top && at < r.top + r.height) {
				r.action.run();
				return true;
			}
		}
		return false;
	}

	// ===== 段の部品 =====

	private void add(int h, Painter painter, Runnable action) {
		rows.add(new Row(height, h, painter, action));
		height += h;
	}

	private void gap(int h) {
		height += h;
	}

	private void line() {
		add(5, (g, x, y) -> g.fill(x, y + 2, x + w, y + 3, Pen.BRASS), null);
	}

	private void text(String s, int color, int indent) {
		List<FormattedCharSequence> lines = Pen.font().split(Component.literal(s), Math.max(16, w - indent));
		for (FormattedCharSequence l : lines) add(10, (g, x, y) -> g.text(Pen.font(), l, x + indent, y, color, false), null);
	}

	private void head(String s) {
		add(13, (g, x, y) -> {
			g.fill(x, y, x + w, y + 11, Pen.SHADE);
			g.fill(x, y, x + 2, y + 11, Pen.RED);
			Pen.fit(g, s, x + 5, y + 2, w - 7, 1f, Pen.INK);
		}, null);
	}

	/** 左に名前、右に値。収まらなければ値を次の行へ。 */
	private void pair(String name, String value) {
		if (Pen.font().width(name) + Pen.font().width(value) + 6 <= w) {
			add(10, (g, x, y) -> {
				g.text(Pen.font(), name, x, y, Pen.SOFT, false);
				g.text(Pen.font(), value, x + w - Pen.font().width(value), y, Pen.INK, false);
			}, null);
		} else {
			text(name, Pen.SOFT, 0);
			text(value, Pen.INK, 8);
		}
	}

	// ===== 道具 =====

	private void tools(LocalPlayer p, ToDoubleFunction<Stat> stat) {
		Outfit o = Outfit.get(p);
		double regen = 3 * stat.applyAsDouble(Stat.ENERGY_REGEN);
		text("からくり力は最大" + Math.round(Loadout.energyMax(p)) + "。毎秒" + Guide.num(regen) + "戻る。不発の時は減らない。", Pen.SOFT, 0);
		gap(4);
		for (int i = 0; i < o.skills.length; i++) {
			Outfit.Skill s = o.skills[i];
			String key = PanelInit.keyName(MoveClientInit.ABILITY_KEYS[i]);
			head("[" + key + "] " + s.jaName() + "　力" + Loadout.cost(p, s) + (Loadout.cost(p, s) == s.cost() ? "" : "（元は" + s.cost() + "）"));
			String[] d = Guide.skill(o, i, stat);
			text(d[0], Pen.INK, 0);
			text("使いどころ: " + d[1], Pen.SOFT, 0);
			text(d[2], Pen.RED, 0);
			gap(6);
		}
		line();
		text("傀儡の乗り換えは飛行船の中か、仕事の外で。屋敷の中では乗り換えられない。", Pen.SOFT, 0);
	}

	// ===== 武器 =====

	private void weapons(LocalPlayer p, ToDoubleFunction<Stat> stat) {
		double noise = stat.applyAsDouble(Stat.NOISE);
		for (Weapon.Slot slot : Weapon.Slot.values()) {
			Weapon wp = Weapon.get(p, slot);
			ItemStack icon = new ItemStack(WeaponInit.item(wp));
			String key = PanelInit.keyName(Minecraft.getInstance().options.keyHotbarSlots[slot.ordinal()]);
			add(36, (g, x, y) -> {
				g.fill(x, y, x + 34, y + 34, Pen.SHADE);
				g.outline(x, y, 34, 34, Pen.BRASS_DARK);
				g.pose().pushMatrix();
				g.pose().translate(x + 1, y + 1);
				g.pose().scale(2, 2);
				g.fakeItem(icon, 0, 0);
				g.pose().popMatrix();
				Pen.fit(g, slot.jaName + " [" + key + "]", x + 39, y + 6, w - 39, 1f, Pen.SOFT);
				Pen.fit(g, wp.jaName, x + 39, y + 19, w - 39, 1.2f, Pen.RED);
			}, null);
			text(wp.text, Pen.INK, 0);
			double interval = Guide.interval(wp, stat);
			double damage = Guide.damage(wp, stat);
			pair("威力", Guide.pellets(wp) > 1 ? Guide.num(damage) + "×" + Guide.pellets(wp) + "粒" : Guide.num(damage));
			pair("間隔", Guide.num(interval / 20.0) + "秒");
			pair("弾", Guide.ammo(wp, stat));
			pair("音の大きさ", wp.noise == 0 ? "無音" : Guide.num(wp.noise * noise) + "m");
			pair("届く距離", Guide.m(Guide.range(wp, stat)));
			for (String[] s : Guide.specials(wp, stat)) text(s[0] + ": " + s[1], Pen.INK, 0);
			gap(4);
			line();
			gap(3);
		}
		double[] crit = Guide.crit(stat);
		text("どの攻撃も頭に当てると1.5倍、" + Guide.pct(crit[0]) + "で会心（" + Guide.num(crit[1]) + "倍）。歯車で増えた威力は、親方には半分だけ効く。背後からの射撃は2倍。気づいていない人形は背後からの近接で一撃（班長は2倍、親方は1.25倍）。盾の正面は弾かれる。",
			Pen.SOFT, 0);
		gap(4);
		boolean ship = Realms.ship(p.level());
		text(ship ? "武器の変更は飛行船の武器棚で。" : "武器は飛行船の武器棚でだけ変えられる。", Pen.RED, 0);
	}

	// ===== 歯車 =====

	private void gears(LocalPlayer p) {
		Loadout l = Loadout.get(p);
		List<Gear> placed = l.gears().stream().filter(Gear::placed).toList();
		pair("動力", GearMath.usedPower(l.gears()) + "/" + l.power());
		pair("油", Integer.toString(l.oil()));
		gap(4);
		int cell = 14;
		add(cell * GearMath.BOARD_H + 4, (g, x, y) -> {
			int left = x + (w - cell * GearMath.BOARD_W) / 2;
			for (int i = 0; i < GearMath.BOARD_W; i++) {
				for (int j = 0; j < GearMath.BOARD_H; j++) {
					g.fill(left + i * cell, y + j * cell, left + i * cell + cell - 1, y + j * cell + cell - 1, Pen.SHADE);
				}
			}
			for (Gear gear : placed) {
				int gx = left + gear.x() * cell, gy = y + gear.y() * cell;
				int gw = gear.w() * cell - 1, gh = gear.h() * cell - 1;
				g.fill(gx, gy, gx + gw, gy + gh, gear.kind().color.argb);
				g.outline(gx, gy, gw, gh, Pen.LEATHER_DARK);
				Pen.cog(g, gx + gw / 2, gy + gh / 2, 4, 0.3, Pen.PAPER);
			}
		}, null);
		if (placed.isEmpty()) text("歯車はまだはめていない。", Pen.SOFT, 0);
		for (Gear gear : placed) {
			head(gear.kind().jaName + " Lv" + gear.level());
			double mesh = GearMath.mesh(l.gears(), gear);
			for (Map.Entry<Stat, Double> e : gear.kind().effects.entrySet()) {
				pair(GearText.name(e.getKey()), GearText.percent(GearMath.value(gear.kind(), e.getValue(), gear.level(), mesh)));
			}
			if (mesh > 0) text("噛み合い " + GearText.percent(mesh) + " 込み", Pen.SOFT, 8);
		}
		gap(4);
		line();
		head("合わせた効果");
		boolean any = false;
		for (Stat s : Stat.values()) {
			double v = GearMath.stat(l.gears(), s) - 1;
			if (Math.abs(v) < 1.0e-6) continue;
			pair(GearText.name(s), GearText.percent(v) + (Math.abs(v + 1 - s.max) < 1.0e-6 || Math.abs(v + 1 - s.min) < 1.0e-6 ? "（限り）" : ""));
			any = true;
		}
		if (!any) text("変化なし", Pen.SOFT, 0);
		gap(4);
		text("同じ色が辺で接すると、1つにつき+10%（3つまで）。2色の合わせ歯車は、どちらの色とも噛み合う。暴れ歯車は噛み合わず、強化もできない。", Pen.SOFT, 0);
		text("出やすい色: 屋敷は忍び・近接・稼ぎ、鋳造所は銃・守り、停車場は道具・動き。まだ持っていない物ほど出やすい。親方を倒すと暴れ歯車が必ず1つ出る。", Pen.SOFT, 0);
		gap(4);
		text("歯車盤は [" + PanelInit.keyName(MoveClientInit.BOARD_KEY) + "] で開く。", Pen.RED, 0);
	}

	// ===== 操作 =====

	private void controls() {
		Options o = Minecraft.getInstance().options;
		LocalPlayer p = Minecraft.getInstance().player;
		ToDoubleFunction<Stat> stat = s -> Loadout.stat(p, s);
		String sneak = PanelInit.keyName(o.keyShift), sprint = PanelInit.keyName(o.keySprint), jump = PanelInit.keyName(o.keyJump);
		head("設定（押して切り替え）");
		toggle("しゃがみとダッシュを入れ替え", PanelConfig.swapSneakSprint ? "オン" : "オフ", () -> {
			PanelConfig.swapSneakSprint = !PanelConfig.swapSneakSprint;
			PanelConfig.save();
			KeySwap.update(Minecraft.getInstance());
		});
		text("今は しゃがみ=" + sneak + "／ダッシュ=" + sprint + "。屋敷・飛行船・稽古場だけに効く。", Pen.SOFT, 4);
		if (PanelConfig.swapSneakSprint) {
			text("Ctrlでしゃがみ中にBを押すと、バニラの読み上げ機能が切り替わることがある。", Pen.SOFT, 4);
		}
		toggle("カメラ", PanelConfig.cameraFixed ? "背中固定" : "自由", () -> {
			PanelConfig.cameraFixed = !PanelConfig.cameraFixed;
			PanelConfig.save();
		});
		text("自由: 傀儡のまわりをカメラが回り、立ち止まると顔が見える。", Pen.SOFT, 4);
		toggle("操り糸の表示", PanelConfig.strings ? "オン" : "オフ", () -> {
			PanelConfig.strings = !PanelConfig.strings;
			amaguri.karakuri.outfitclient.Puppets.threads = PanelConfig.strings;
			PanelConfig.save();
		});
		int shake = PanelConfig.shake();
		if (shake >= 0) toggle("画面の揺れ", shake + "%", PanelConfig::cycleShake);
		toggle("ダメージ数字", PanelConfig.damageNumbers ? "オン" : "オフ", () -> {
			PanelConfig.damageNumbers = !PanelConfig.damageNumbers;
			PanelConfig.save();
		});
		gap(5);

		head("移動技");
		move("滑り込み", "走りながら[" + sneak + "]。約" + Guide.num(7.2 * stat.applyAsDouble(Stat.SLIDE_DISTANCE)) + "m。");
		move("大ジャンプ", "滑りの途中で[" + jump + "]。高さ約" + Guide.num(5 * stat.applyAsDouble(Stat.JUMP_HEIGHT)) + "m、距離約12m。");
		move("二段ジャンプ", "空中で[" + jump + "]。着地まで1回。");
		move("壁蹴り", "壁に触れて空中で[" + jump + "]。着地まで3回。");
		move("滑空", "空中で[" + jump + "]を押し続ける。" + Guide.num(3 * stat.applyAsDouble(Stat.GLIDE_TIME)) + "秒。");
		move("受け身", "[" + sprint + "]を短く押すか[" + PanelInit.keyName(MoveClientInit.ROLL_KEY) + "]。約" + Guide.num(5 * stat.applyAsDouble(Stat.ROLL_DISTANCE)) + "m転がり、出だしの0.3秒ほどは敵の攻撃が当たらない。");
		move("糸吊り", "空中で[" + PanelInit.keyName(o.keyUse) + "]。操り糸に吊られ、約3秒ゆっくり落ちながら狙える。");
		text("落下の傷はない。足音は歩き6m・走り12m・しゃがみ1m・滑り8m（歯車で"
			+ Guide.num(stat.applyAsDouble(Stat.NOISE) * 100) + "%）。", Pen.SOFT, 0);
		gap(5);

		head("キー一覧");
		key("移動", PanelInit.keyName(o.keyUp) + " " + PanelInit.keyName(o.keyLeft) + " "
			+ PanelInit.keyName(o.keyDown) + " " + PanelInit.keyName(o.keyRight));
		key("ジャンプ", jump);
		key("しゃがみ", sneak);
		key("ダッシュ", sprint);
		key("攻撃・射撃", PanelInit.keyName(o.keyAttack));
		key("構える・仕掛けを使う", PanelInit.keyName(o.keyUse));
		named("装填", "key.karakuri.reload");
		String swap = PanelInit.keyName(amaguri.karakuri.weaponclient.WeaponClientInit.SWAP_KEY);
		key("主武器⇔副武器", swap);
		key("近接に持ち替え", swap + " 長押し");
		key("武器を順に選ぶ", "ホイール");
		for (int i = 0; i < MoveClientInit.ABILITY_KEYS.length; i++) {
			key("道具" + (i + 1), PanelInit.keyName(MoveClientInit.ABILITY_KEYS[i]));
		}
		key("受け身", PanelInit.keyName(MoveClientInit.ROLL_KEY));
		key("クイック近接（持ち替えずに振る）", PanelInit.keyName(amaguri.karakuri.weaponclient.WeaponClientInit.MELEE_KEY));
		key("手帳・ゲームメニュー", "Esc");
		key("歯車盤", PanelInit.keyName(MoveClientInit.BOARD_KEY));
		named("肩の切り替え", "key.karakuri.shoulder");
		named("画面の揺れ", "key.karakuri.shake");
		gap(3);
		text("キーの割り当てはゲームの設定画面で変えられる。", Pen.SOFT, 0);
	}

	private void move(String name, String how) {
		text(name, Pen.RED, 0);
		text(how, Pen.INK, 8);
	}

	private void key(String name, String value) {
		pair(name, value);
	}

	private void named(String name, String id) {
		KeyMapping m = KeyMapping.get(id);
		if (m != null) key(name, PanelInit.keyName(m));
	}

	private void toggle(String name, String value, Runnable action) {
		add(16, (g, x, y) -> {
			g.fill(x, y, x + w, y + 14, Pen.LEATHER);
			g.fill(x + 1, y + 1, x + w - 1, y + 2, Pen.BRASS_DARK);
			int vw = Math.max(26, Pen.font().width(value) + 8);
			g.fill(x + w - vw - 2, y + 2, x + w - 2, y + 12, Pen.BRASS);
			g.text(Pen.font(), value, x + w - 2 - (vw + Pen.font().width(value)) / 2, y + 3, Pen.LEATHER_DARK, false);
			Pen.fit(g, name, x + 4, y + 3, w - vw - 9, 1f, Pen.PAPER);
		}, action);
	}
}
