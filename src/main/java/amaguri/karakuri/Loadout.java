package amaguri.karakuri;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 密偵の持ち物（永続・死亡しても残る・本人のクライアントへ自動同期）。変更できるのはサーバーだけ。 */
public record Loadout(List<Gear> gears, int oil, int power, int nextUid) {
	/** 歯車なしのからくり力の上限。 */
	public static final float ENERGY = 100f;
	public static final int START_POWER = 10;
	public static final int MAX_POWER = 30;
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

	/** 全部の値の計算結果。歯車の一覧が替わるまで使い回す（毎tick 何度も引かれるため）。 */
	private record Table(List<Gear> of, double[] values) {}

	private static final Map<Player, Table> SERVER = Collections.synchronizedMap(new WeakHashMap<>()), CLIENT = Collections.synchronizedMap(new WeakHashMap<>());

	public static double stat(Player p, Stat s) {
		List<Gear> gears = get(p).gears;
		if (gears.isEmpty()) return 1;
		Map<Player, Table> all = p.level().isClientSide() ? CLIENT : SERVER;
		Table t = all.get(p);
		if (t == null || t.of != gears) {
			double[] v = new double[Stat.values().length];
			for (Stat each : Stat.values()) v[each.ordinal()] = GearMath.stat(gears, each);
			all.put(p, t = new Table(gears, v));
		}
		return t.values[s.ordinal()];
	}

	/** からくり力の上限。 */
	public static float energyMax(Player p) {
		return (float) (ENERGY * stat(p, Stat.ENERGY_MAX));
	}

	/** 道具に要るからくり力（歯車込み）。 */
	public static int cost(Player p, Outfit.Skill skill) {
		return GearMath.cost(skill.cost(), stat(p, Stat.SKILL_COST), energyMax(p));
	}
}
