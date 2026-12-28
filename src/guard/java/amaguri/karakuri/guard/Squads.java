package amaguri.karakuri.guard;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.outfit.OutfitInit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

/** 次元ごとの人形の取りまとめ。襲う番・囲む位置・太鼓の応援・経路探索の割り当て。サーバースレッド専用。 */
final class Squads {
	private static final int INTERVAL = 10;
	/** 1tickに経路を探せる人形の数。 */
	private static final int PATHS_PER_TICK = 3;
	private static final Map<ServerLevel, Squads> ALL = new WeakHashMap<>();

	private final Set<GuardEntity> guards = new LinkedHashSet<>();
	private long next = Long.MIN_VALUE;
	private long pathTick;
	private int paths;

	private Squads() {}

	static Squads of(ServerLevel level) {
		return ALL.computeIfAbsent(level, k -> new Squads());
	}

	static void clear() {
		ALL.clear();
	}

	void join(GuardEntity g) {
		guards.add(g);
	}

	/** 太鼓が止まった時など、次の tick で組み直す。 */
	void dirty() {
		next = Long.MIN_VALUE;
	}

	boolean mayPath(long now) {
		if (now != pathTick) {
			pathTick = now;
			paths = 0;
		}
		return paths++ < PATHS_PER_TICK;
	}

	void update(ServerLevel level, long now) {
		if (now < next) return;
		next = now + INTERVAL;
		guards.removeIf(g -> g.isRemoved() || !g.isAlive() || g.level() != level);
		Map<UUID, List<GuardEntity>> melee = new HashMap<>(), ranged = new HashMap<>();
		List<GuardEntity> drums = new ArrayList<>();
		for (GuardEntity g : guards) {
			if (g.kind() == GuardKind.DRUMMER) {
				if (g.mood() == GuardEntity.SPOTTED && !OutfitInit.bound(g)) drums.add(g);
			} else if (g.chasing() != null) {
				(Tactics.melee(g.kind()) ? melee : ranged).computeIfAbsent(g.chasing(), k -> new ArrayList<>()).add(g);
			} else {
				g.seat(false, 0, 1);
			}
		}
		melee.values().forEach(l -> assign(l, Tactics.MELEE_SLOTS));
		ranged.values().forEach(l -> assign(l, Tactics.RANGED_SLOTS));
		for (GuardEntity g : guards) {
			boolean on = false;
			for (GuardEntity d : drums) {
				if (g != d && d.position().distanceToSqr(g.position()) <= Tactics.DRUM_RADIUS * Tactics.DRUM_RADIUS) {
					on = true;
					break;
				}
			}
			g.boost(on && g.kind() != GuardKind.DRUMMER);
		}
	}

	private static void assign(List<GuardEntity> list, int max) {
		List<Tactics.Seat> seats = new ArrayList<>();
		for (GuardEntity g : list) seats.add(new Tactics.Seat(g.getId(), g.targetDistance(), g.seated(), g.busy()));
		Set<Integer> picked = Tactics.seats(seats, max);
		int in = 0, out = 0, waiting = Math.max(1, list.size() - picked.size());
		for (GuardEntity g : list) {
			if (picked.contains(g.getId())) g.seat(true, in++, picked.size());
			else g.seat(false, out++, waiting);
		}
	}
}
