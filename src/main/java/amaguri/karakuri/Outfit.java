package amaguri.karakuri;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 密偵の傀儡10種（番号は保存されるので、足す時は末尾へ）。道具4つは傀儡ごとに違う（AbilityPayload の番号 0〜3）。 */
public enum Outfit {
	NOVICE("見習い密偵", "なんでもこなす", 0xFF4A4038, 0xFFC79A3B, null,
		new Skill("煙幕", 45, "姿を隠す煙"), new Skill("おとり人形", 60, "人形を引きつける"),
		new Skill("ワイヤー", 10, "狙った所へ飛ぶ"), new Skill("時間ゆっくり", 50, "周りの人形が鈍る")),
	FIREWORK("花火師", "まとめて吹き飛ばす", 0xFF8E3B34, 0xFFE8B04A, MissionType.SWEEP,
		new Skill("かんしゃく玉", 15, "投げて小さく爆発"), new Skill("ねずみ花火", 25, "5つが人形を追い回す"),
		new Skill("火薬の道", 25, "駆け抜けた跡が爆発"), new Skill("大玉打ち上げ", 60, "部屋じゅうに花が咲く")),
	CARPENTER("棟梁", "守って固める", 0xFF3F5E73, 0xFFD9C39A, MissionType.WIND,
		new Skill("組み屏風", 45, "人形を通さない壁"), new Skill("まきびし床", 20, "踏んだ人形が鈍る"),
		new Skill("からくり太鼓", 35, "音で押し返す太鼓を置く"), new Skill("大黒柱", 60, "仲間を守り少しずつ治す")),
	SHADOW("影絵師", "誰にも気づかれない", 0xFF2E2A3F, 0xFFA9B4D6, MissionType.HEIST,
		new Skill("影渡り", 20, "見える床へ音もなく移る"), new Skill("透かし絵", 20, "壁の向こうの人形が見える"),
		new Skill("影ぬい", 45, "人形1体の動きを縫い止める"), new Skill("夜のとばり", 60, "仲間全員の姿を隠す")),
	CLOCKMAKER("時計職人", "一体を仕留める", 0xFF5B4A2C, 0xFF7FB8A8, MissionType.BOSS,
		new Skill("ゆるみネジ", 15, "3回重ねるほど脆くなる"), new Skill("巻き戻し", 35, "3秒前の位置と体力に戻る"),
		new Skill("早回し", 50, "攻撃と足が速くなる"), new Skill("十二時の鐘", 70, "力をためて渾身の一撃")),
	CANDY("飴細工師", "絡めて固める", 0xFFB85C5C, 0xFFFFD9A0, MissionType.WIND,
		new Skill("練り飴", 20, "人形の足に絡む床"), new Skill("飴の小鳥", 25, "追いかけて当てた人形を固める"),
		new Skill("飴の橋", 15, "照準の先まで足場を引く"), new Skill("大鍋返し", 65, "広間を飴の海に沈める")),
	KITE("凧師", "空から攻める", 0xFF3E7C8C, 0xFFF2F0E0, MissionType.SWEEP,
		new Skill("凧乗り", 45, "宙に浮いたまま自在に動く"), new Skill("目付け凧", 20, "上から見張って印をつける"),
		new Skill("けんか凧", 25, "糸で引っかけて振り回す"), new Skill("大凧の陣", 65, "爆ぜる凧が降り注ぐ")),
	LION("獅子舞", "前に出て受ける", 0xFF2F6B45, 0xFFD8392B, MissionType.BOSS,
		new Skill("噛みつき", 15, "噛んで体力を奪う"), new Skill("頭振り", 25, "正面の攻撃を受けて返す"),
		new Skill("咆え", 30, "周りの人形がすくむ"), new Skill("連獅子", 70, "もう一頭と暴れ回る")),
	INK("墨師", "描いて操る", 0xFF23252B, 0xFFE9E4D6, MissionType.HEIST,
		new Skill("墨潜り", 40, "墨に潜って音もなく進む"), new Skill("筆の獣", 30, "描いた犬が人形に食らいつく"),
		new Skill("塗りつぶし", 45, "人形の目を墨でふさぐ"), new Skill("昇り龍", 65, "一直線を龍が貫く")),
	STAGE("奈落番", "舞台を動かす", 0xFF6A4A7A, 0xFFE8B84A, null,
		new Skill("せり上がり", 15, "床がせり上がり足場になる"), new Skill("奈落落とし", 35, "落とし戸が人形を飲む"),
		new Skill("どんでん返し", 20, "狙った人形と入れ替わる"), new Skill("大詰め", 70, "幕が閉じ、開くと総崩れ"));

	public record Skill(String jaName, int cost, String text) {}

	public static final AttachmentType<Integer> TYPE = AttachmentRegistry.<Integer>builder()
		.persistent(Codec.INT)
		.copyOnDeath()
		.initializer(() -> 0)
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
		.buildAndRegister(Karakuri.id("outfit"));

	public final String jaName;
	public final String text;
	public final int main;
	public final int accent;
	/** 特に映える仕事（標準は null）。 */
	public final MissionType best;
	public final Skill[] skills;

	Outfit(String jaName, String text, int main, int accent, MissionType best, Skill... skills) {
		this.jaName = jaName;
		this.text = text;
		this.main = main;
		this.accent = accent;
		this.best = best;
		this.skills = skills;
	}

	public static void init() {}

	public static Outfit byIndex(int i) {
		Outfit[] v = values();
		return i >= 0 && i < v.length ? v[i] : NOVICE;
	}

	public static Outfit get(Player p) {
		Integer i = p.getAttached(TYPE);
		return i == null ? NOVICE : byIndex(i);
	}
}
