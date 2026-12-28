package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.Mark;
import amaguri.karakuri.outfit.Marks;
import amaguri.karakuri.loot.Crates;
import amaguri.karakuri.mission.Vents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 福は内の豆。人形にも壁にも貼り付き、装填キーで一斉に弾ける。 */
final class Beans {
	/** guard が null なら壁の豆。at は人形の体の向きから見た位置か、世界の場所。 */
	private record Bean(int id, GuardEntity guard, Vec3 at, BlockPos block, long until) {
		Vec3 where() {
			return guard == null ? at : guard.position().add(at.yRot((float) -Math.toRadians(guard.yBodyRot)));
		}
	}

	private static final class Bag {
		ResourceKey<Level> level;
		final List<Bean> beans = new ArrayList<>();
		int told = -1;
	}

	private static final Map<UUID, Bag> BAGS = new HashMap<>();

	/** 弾けた音の届く距離。 */
	private static final double POP_NOISE = 16;

	private Beans() {}

	static void fire(ServerPlayer p, Weapon w, Vec3 from, Vec3 look, long now) {
		Combat.Hit hit = Combat.ray(p, from, look, w.range + 1);
		Combat.tracer(p, w, from, hit);
		GuardEntity g = hit.guard();
		if (g == null && hit.block() == null) return;
		ServerLevel level = p.level();
		Bag bag = BAGS.computeIfAbsent(p.getUUID(), k -> new Bag());
		if (!level.dimension().equals(bag.level)) {
			bag.beans.clear();
			bag.level = level.dimension();
		}
		if (g != null) {
			// 貼る時は静か。弾けるまで居場所はばれない
			Combat.shot(p, g, Combat.gun(p, GunRules.BEAN_STICK), true, hit.end(), Combat.crit(p), false);
			Combat.ping(p, 1.9f);
			if (!g.isAlive()) return;
			trim(level, bag, g);
		}
		while (bag.beans.size() >= GunRules.BEAN_MAX) drop(level, bag.beans.remove(0));
		Vec3 at = hit.end().subtract(look.scale(g == null ? 0.04 : 0));
		if (g != null) at = Beams.nearest(g.getBoundingBox(), at).subtract(g.position()).yRot((float) Math.toRadians(g.yBodyRot));
		int ticks = Combat.status(p, null, GunRules.BEAN_TICKS);
		Bean bean = new Bean(Arts.id(), g, at, hit.block(), now + ticks);
		bag.beans.add(bean);
		if (g != null) stuck(bag, g, ticks);
		Arts.send(level, hit.end(), w, ArtPayload.BEAN, bean.id, g == null ? -1 : g.getId(), ticks, at, look);
		Combat.sound(level, hit.end(), SoundEvents.SLIME_BLOCK_HIT, 0.35f, 1.9f);
		tell(p, bag);
	}

	/** 頭の上の印。貼ってある数を見せる。 */
	private static void stuck(Bag bag, GuardEntity g, int ticks) {
		int n = 0;
		for (Bean b : bag.beans) if (b.guard == g) n++;
		if (n == 0) Marks.clear(g, Mark.BEAN);
		else Marks.put(g, Mark.BEAN, n, ticks, null);
	}

	/** 1体に貼れる数を超えた分は、古い豆から落ちる。 */
	private static void trim(ServerLevel level, Bag bag, GuardEntity g) {
		int n = 0;
		Bean first = null;
		for (Bean b : bag.beans) if (b.guard == g && n++ == 0) first = b;
		if (n >= GunRules.BEAN_PER_GUARD) {
			bag.beans.remove(first);
			drop(level, first);
		}
	}

	private static void drop(ServerLevel level, Bean b) {
		Vec3 at = b.where();
		Arts.send(level, at, Weapon.FUKUWA, ArtPayload.POP, b.id, -1, -1, at, Vec3.ZERO);
	}

	private static void tell(ServerPlayer p, Bag bag) {
		if (bag.told == bag.beans.size()) return;
		bag.told = bag.beans.size();
		Arts.send(p, new ArtPayload(Weapon.FUKUWA.ordinal(), ArtPayload.BEANS, p.getId(), bag.told, 0, Vec3.ZERO, Vec3.ZERO));
	}

	/** 一斉に弾く。貼った豆が無ければ false（ふつうの装填になる）。 */
	static boolean pop(ServerPlayer p, long now) {
		Bag bag = BAGS.get(p.getUUID());
		if (bag == null || bag.beans.isEmpty() || !p.level().dimension().equals(bag.level)) return false;
		ServerLevel level = p.level();
		float each = Combat.gun(p, Weapon.FUKUWA.damage);
		List<Bean> beans = List.copyOf(bag.beans);
		bag.beans.clear();
		Map<GuardEntity, Float> total = new LinkedHashMap<>();
		Map<GuardEntity, Vec3> where = new HashMap<>();
		Set<BlockPos> spots = new HashSet<>();
		int n = 0;
		for (Bean b : beans) {
			Vec3 at = b.where();
			if (b.guard != null) Marks.clear(b.guard, Mark.BEAN);
			Arts.send(level, at, Weapon.FUKUWA, ArtPayload.POP, b.id, n, b.guard == null ? -1 : b.guard.getId(), at, Vec3.ZERO);
			for (GuardEntity g : Combat.guards(level, new AABB(at, at).inflate(GunRules.BEAN_RADIUS + 0.5))) {
				if (g != b.guard && (g.getBoundingBox().distanceToSqr(at) > GunRules.BEAN_RADIUS * GunRules.BEAN_RADIUS
					|| !Combat.clear(p, at, Combat.center(g)))) continue;
				// 貼った相手と壁の豆のそばはそのまま、巻き込まれた隣は半分
				total.merge(g, b.guard == null || b.guard == g ? each : each / 2, Float::sum);
				where.putIfAbsent(g, b.guard == g ? at : Combat.center(g));
			}
			if (b.block != null) {
				Vents.hit(level, b.block, p, each);
				Crates.hit(level, b.block, p, each);
			}
			if (spots.add(BlockPos.containing(at))) Crates.blast(level, at, 1.2, p, each);
			// 豆のはぜる音を少しずつずらして重ねる
			if (n < 10) Arts.later(now + n / 2, level, at, n % 2 == 0 ? SoundEvents.BAMBOO_WOOD_BREAK : SoundEvents.CHERRY_WOOD_HIT, 0.8f, 1.3f + 0.07f * n);
			n++;
		}
		total.forEach((g, amount) -> Combat.shot(p, g, amount, false, where.get(g), Combat.crit(p), false));
		Vec3 mid = beans.get(0).where();
		Combat.sound(level, mid, SoundEvents.FIREWORK_ROCKET_BLAST, Math.min(1.3f, 0.5f + 0.06f * n), 1.7f);
		Combat.sound(level, mid, SoundEvents.NOTE_BLOCK_SNARE.value(), 0.8f, 1.4f);
		if (!total.isEmpty()) Combat.ping(p, 1.3f);
		Combat.noise(p, mid, POP_NOISE);
		tell(p, bag);
		return true;
	}

	static void tick(MinecraftServer server, long now) {
		for (UUID id : List.copyOf(BAGS.keySet())) {
			Bag bag = BAGS.get(id);
			ServerPlayer p = Arts.owner(server, id, bag.level);
			ServerLevel level = server.getLevel(bag.level);
			if (p == null || level == null) {
				clear(id);
				continue;
			}
			bag.beans.removeIf(b -> {
				if (now < b.until && (b.guard == null || b.guard.isAlive() && !b.guard.isRemoved())) return false;
				drop(level, b);
				return true;
			});
			tell(p, bag);
			if (bag.beans.isEmpty()) BAGS.remove(id);
		}
	}

	static void clear(UUID id) {
		Bag bag = BAGS.remove(id);
		if (bag == null) return;
		ServerLevel level = Arts.level(bag.level);
		if (level != null) for (Bean b : bag.beans) drop(level, b);
		bag.beans.clear();
		ServerPlayer p = Arts.player(id);
		if (p != null) tell(p, bag);
	}

	static void clearAll() {
		BAGS.clear();
	}
}
