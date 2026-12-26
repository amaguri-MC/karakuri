package amaguri.karakuri;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 怪盗の持ち物（永続・死亡しても残る・本人のクライアントへ自動同期）。変更できるのはサーバーだけ。 */
public record Loadout(List<Gear> gears, int oil, int power, int nextUid) {
	public static final int START_POWER = 10;
	public static final int MAX_POWER = 20;
	public static final Loadout EMPTY = new Loadout(List.of(), 0, START_POWER, 1);
	public static final Codec<Loadout> CODEC = RecordCodecBuilder.create(i -> i.group(
		Gear.CODEC.listOf().fieldOf("gears").forGetter(Loadout::gears),
		Codec.INT.fieldOf("oil").forGetter(Loadout::oil),
		Codec.INT.fieldOf("power").forGetter(Loadout::power),
		Codec.INT.fieldOf("next_uid").forGetter(Loadout::nextUid)
	).apply(i, Loadout::new));

	public static final AttachmentType<Loadout> TYPE = AttachmentRegistry.<Loadout>builder()
		.persistent(CODEC)
		.copyOnDeath()
		.initializer(() -> EMPTY)
		.syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.targetOnly())
		.buildAndRegister(Karakuri.id("loadout"));

	public static void init() {}

	/** 両側で使える（クライアントは自分だけ）。 */
	public static Loadout get(Player p) {
		Loadout l = p.getAttached(TYPE);
		return l == null ? EMPTY : l;
	}

	public static void set(Player p, Loadout l) {
		p.setAttached(TYPE, l);
	}

	public static double stat(Player p, Stat s) {
		return GearMath.stat(get(p).gears, s);
	}
}
