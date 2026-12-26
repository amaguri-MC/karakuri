package amaguri.karakuri;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** からくり武器12種。damage=1発(1振り)、interval=次までのtick、mag=装填数(近接0)、reload=装填tick、range=ブロック、noise=音の届く距離。 */
public enum Weapon {
	SAMIDARE(Slot.PRIMARY, "連弩 五月雨", "押し続けて矢を降らせる", 5, 3, 30, 40, 32, 14),
	ENRAI(Slot.PRIMARY, "長筒 遠雷", "ためて遠くを撃ち抜く", 45, 30, 4, 50, 64, 28),
	TAIRIN(Slot.PRIMARY, "花火筒 大輪", "着弾で花が咲き周りも巻き込む", 22, 20, 5, 55, 40, 30),
	TOORIAME(Slot.PRIMARY, "傘銃 通り雨", "近くへ8粒ばらまく。しゃがむと傘で守る", 5, 16, 6, 45, 14, 22),
	HAYAUCHI(Slot.SECONDARY, "短筒 早打ち", "軽くて素直", 8, 6, 12, 25, 28, 14),
	MAWARI(Slot.SECONDARY, "まわり歯車", "投げた歯車が3体まで跳ね返る", 12, 14, 6, 30, 24, 8),
	NEMURI(Slot.SECONDARY, "吹き矢 ねむり針", "音なし。当てた人形が3秒鈍る", 10, 14, 8, 30, 24, 0),
	YOBISUZU(Slot.SECONDARY, "よび鈴", "投げた所で鳴り人形を呼ぶ。最後に弾ける", 16, 30, 3, 60, 24, 0),
	KURONEKO(Slot.MELEE, "仕込み杖 黒猫", "素早い3連。背後からが得意", 9, 7, 0, 0, 3.2, 4),
	TACHIKIRI(Slot.MELEE, "大鋏 裁ち切り", "重い一撃で前をまとめて断つ", 26, 22, 0, 0, 3.6, 10),
	FURIKO(Slot.MELEE, "鎖時計 振り子", "周りをぐるりと薙ぐ", 12, 14, 0, 0, 5, 8),
	KAZEKIRI(Slot.MELEE, "鉄扇 風切り", "風で押し返し、飛び道具のない間合いを作る", 10, 10, 0, 0, 3.4, 6);

	public enum Slot {
		PRIMARY("主武器"), SECONDARY("副武器"), MELEE("近接");

		public final String jaName;

		Slot(String jaName) {
			this.jaName = jaName;
		}
	}

	/** 選んだ武器（Weapon の番号3つ・枠の順）。永続・全員へ同期。 */
	public static final AttachmentType<List<Integer>> TYPE = AttachmentRegistry.<List<Integer>>builder()
		.persistent(Codec.INT.listOf())
		.copyOnDeath()
		.initializer(() -> List.of(0, 4, 8))
		.syncWith(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.all())
		.buildAndRegister(Karakuri.id("weapons"));

	public final Slot slot;
	public final String jaName;
	public final String text;
	public final float damage;
	public final int interval;
	public final int mag;
	public final int reload;
	public final double range;
	public final double noise;

	Weapon(Slot slot, String jaName, String text, float damage, int interval, int mag, int reload, double range, double noise) {
		this.slot = slot;
		this.jaName = jaName;
		this.text = text;
		this.damage = damage;
		this.interval = interval;
		this.mag = mag;
		this.reload = reload;
		this.range = range;
		this.noise = noise;
	}

	public static void init() {}

	public static List<Weapon> of(Slot slot) {
		List<Weapon> out = new ArrayList<>();
		for (Weapon w : values()) if (w.slot == slot) out.add(w);
		return out;
	}

	public static Weapon get(Player p, Slot slot) {
		List<Integer> l = p.getAttached(TYPE);
		int i = l == null || l.size() != 3 ? -1 : l.get(slot.ordinal());
		return i >= 0 && i < values().length && values()[i].slot == slot ? values()[i] : of(slot).get(0);
	}
}
