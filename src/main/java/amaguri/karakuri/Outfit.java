package amaguri.karakuri;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 怪盗の傀儡5種。道具4つは傀儡ごとに違う（AbilityPayload の番号 0〜3）。 */
public enum Outfit {
	NOVICE("見習い怪盗", "なんでもこなす", 0xFF4A4038, 0xFFC79A3B, null,
		new Skill("煙幕", 25, "姿を隠す煙"), new Skill("おとり人形", 25, "人形を引きつける"),
		new Skill("ワイヤー", 10, "狙った所へ飛ぶ"), new Skill("時間ゆっくり", 50, "周りの人形が鈍る")),
	FIREWORK("花火師", "まとめて吹き飛ばす", 0xFF8E3B34, 0xFFE8B04A, MissionType.SWEEP,
		new Skill("かんしゃく玉", 15, "投げて小さく爆発"), new Skill("ねずみ花火", 25, "5つが人形を追い回す"),
		new Skill("火薬の道", 25, "駆け抜けた跡が爆発"), new Skill("大玉打ち上げ", 60, "部屋じゅうに花が咲く")),
	CARPENTER("棟梁", "守って固める", 0xFF3F5E73, 0xFFD9C39A, MissionType.WIND,
		new Skill("組み屏風", 25, "人形を通さない壁"), new Skill("まきびし床", 20, "踏んだ人形が鈍る"),
		new Skill("からくり太鼓", 35, "音で押し返す太鼓を置く"), new Skill("大黒柱", 60, "仲間を守り少しずつ治す")),
	SHADOW("影絵師", "誰にも気づかれない", 0xFF2E2A3F, 0xFFA9B4D6, MissionType.HEIST,
		new Skill("影渡り", 20, "見える床へ音もなく移る"), new Skill("透かし絵", 20, "壁の向こうの人形が見える"),
		new Skill("影ぬい", 25, "人形1体の動きを縫い止める"), new Skill("夜のとばり", 60, "仲間全員の姿を隠す")),
	CLOCKMAKER("時計職人", "一体を仕留める", 0xFF5B4A2C, 0xFF7FB8A8, MissionType.BOSS,
		new Skill("ゆるみネジ", 15, "3回重ねるほど脆くなる"), new Skill("巻き戻し", 35, "3秒前の位置と体力に戻る"),
		new Skill("早回し", 30, "攻撃と足が速くなる"), new Skill("十二時の鐘", 70, "力をためて渾身の一撃"));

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
