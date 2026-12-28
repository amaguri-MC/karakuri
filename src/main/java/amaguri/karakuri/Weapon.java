package amaguri.karakuri;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** からくり武器24種（番号は保存されるので、足す時は末尾へ）。damage=1発(1振り)、interval=次までのtick、mag=装填数(近接0)、reload=装填tick、range=ブロック、noise=音の届く距離。 */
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
	KAZEKIRI(Slot.MELEE, "鉄扇 風切り", "風で押し返し、飛び道具のない間合いを作る", 10, 10, 0, 0, 3.4, 6),
	RYUTO(Slot.PRIMARY, "水からくり 龍吐水", "水の帯で押し流し、濡れた人形を鈍らせる", 3, 2, 60, 45, 18, 12),
	KENKA(Slot.PRIMARY, "独楽弓 喧嘩独楽", "床で回り続け、触れた人形へ跳ね返る", 14, 18, 6, 45, 32, 16),
	KUMODE(Slot.PRIMARY, "糸巻き筒 蜘蛛手", "人形どうしを糸でつなぎ、傷を分け合わせる", 16, 14, 8, 45, 32, 12),
	SOMATO(Slot.PRIMARY, "幻灯筒 走馬灯", "同じ人形に当て続けるほど光が強まる", 3, 2, 80, 50, 28, 8),
	ORIZURU(Slot.SECONDARY, "紙手裏剣 折り鶴", "投げた鶴が人形を追いかける", 8, 8, 10, 30, 28, 6),
	ICHIBAN(Slot.SECONDARY, "けん玉 一番星", "戻る玉を拍子よく受けると次が強まる", 9, 16, 0, 0, 14, 6),
	HINOKO(Slot.SECONDARY, "火打ち 火の粉", "近くへ炎をまき、燃え移らせる", 2.5f, 3, 40, 40, 7, 12),
	FUKUWA(Slot.SECONDARY, "豆筒 福は内", "豆を貼りつけ、装填キーで一斉に弾く", 4, 5, 16, 30, 26, 10),
	UCHIDE(Slot.MELEE, "双小槌 打出", "叩き続けるほど速く重くなる", 8, 8, 0, 0, 3.0, 8),
	JUSSHAKU(Slot.MELEE, "折れ尺 十尺", "しなって伸び、遠くまで一列に届く", 14, 16, 0, 0, 7, 7),
	HITOFUDE(Slot.MELEE, "大筆 一筆", "描いた線が宙に残り、遅れて斬る", 11, 13, 0, 0, 3.8, 5),
	MAKUHIKI(Slot.MELEE, "拍子木 幕引き", "拍に合わせて打つほど響きが広がる", 12, 12, 0, 0, 3.2, 14);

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
