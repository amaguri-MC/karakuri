package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.Mark;
import amaguri.karakuri.outfit.Marks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 蜘蛛手の糸。つながった人形は、だれが与えた傷でも一部を分け合う。 */
final class Webs {
	private record Tie(GuardEntity a, GuardEntity b) {
		boolean has(GuardEntity g) {
			return a == g || b == g;
		}
	}

	private static final class Web {
		ResourceKey<Level> level;
		/** 糸の鳴った時刻。1tickに1回だけ鳴らす。 */
		long sung;
		long until;
		/** つながっている人形と、直前の体力（倒れた時の傷の大きさに使う）。 */
		final Map<GuardEntity, Float> members = new LinkedHashMap<>();
		final List<Tie> ties = new ArrayList<>();
	}

	private static final Map<UUID, Web> WEBS = new HashMap<>();
	/** 分けている最中。分けた傷は、もう一度は分けない。 */
	private static boolean sharing;

	private Webs() {}

	static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof GuardEntity g && !blocked) felt(g, taken);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof GuardEntity g) felt(g, -1);
		});
	}

	static void fire(ServerPlayer p, Weapon w, Vec3 from, Vec3 look, long now) {
		Combat.Hit hit = Combat.ray(p, from, look, w.range + 1);
		Combat.tracer(p, w, from, hit);
		Combat.vent(p, hit, Combat.gun(p, w.damage));
		GuardEntity g = hit.guard();
		if (g == null) return;
		Combat.strike(p, g, Combat.gun(p, w.damage), false, hit.end());
		Combat.ping(p, 1.2f);
		if (g.isAlive()) tie(p, g, now);
	}

	private static void tie(ServerPlayer p, GuardEntity g, long now) {
		ServerLevel level = p.level();
		Web web = WEBS.computeIfAbsent(p.getUUID(), k -> new Web());
		if (!level.dimension().equals(web.level)) {
			web.members.clear();
			web.ties.clear();
			web.level = level.dimension();
		}
		int ticks = Combat.status(p, null, GunRules.WEB_TICKS);
		web.until = now + ticks;
		boolean known = web.members.containsKey(g);
		boolean knot = false;
		if (!known) {
			// まず、先に糸の付いた一番近い相手とつなぐ
			GuardEntity mate = nearest(p, g, web.members.keySet(), GunRules.WEB_FAR);
			// 離れた相手へ撃ったら、前の糸はほどいて張り直す
			if (mate == null) for (GuardEntity old : List.copyOf(web.members.keySet())) remove(web, old);
			while (web.members.size() >= GunRules.WEB_MAX) {
				GuardEntity old = web.members.keySet().iterator().next();
				if (old == mate && web.members.size() > 1) {
					// つなぐ相手は残す
					Float health = web.members.remove(old);
					web.members.put(old, health);
					continue;
				}
				remove(web, old);
			}
			web.members.put(g, g.getHealth());
			Marks.put(g, Mark.WEB, 1, ticks, p);
			if (mate != null) knot = knot(level, web, mate, g);
		}
		// 近くにいる、まだ糸の付いていない相手を1体引き込む
		if (web.members.size() < GunRules.WEB_MAX) {
			List<GuardEntity> loose = new ArrayList<>(Combat.guards(level, g.getBoundingBox().inflate(GunRules.WEB_NEAR)));
			loose.removeIf(web.members::containsKey);
			GuardEntity mate = nearest(p, g, loose, GunRules.WEB_NEAR);
			if (mate != null) {
				web.members.put(mate, mate.getHealth());
				knot |= knot(level, web, g, mate);
			}
		}
		if (knot) {
			Combat.sound(level, Combat.center(g), SoundEvents.TRIPWIRE_ATTACH, 1f, 1.3f);
			Combat.sound(level, Combat.center(g), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 0.6f, 1.6f);
		}
		show(level, web, ticks);
	}

	private static GuardEntity nearest(ServerPlayer p, GuardEntity g, Iterable<GuardEntity> all, double max) {
		GuardEntity best = null;
		double bestSq = max * max;
		for (GuardEntity o : all) {
			double sq = o.getBoundingBox().distanceToSqr(g.getBoundingBox());
			if (o != g && o.isAlive() && sq <= bestSq && Combat.clear(p, Combat.center(g), Combat.center(o))) {
				best = o;
				bestSq = sq;
			}
		}
		return best;
	}

	/** つないで、軽く引き寄せる（親方は動かない）。 */
	private static boolean knot(ServerLevel level, Web web, GuardEntity a, GuardEntity b) {
		web.ties.add(new Tie(a, b));
		Vec3 d = b.position().subtract(a.position()).multiply(1, 0, 1);
		if (d.lengthSqr() > 2.5) {
			d = d.normalize().scale(0.35);
			pull(a, d);
			pull(b, d.scale(-1));
		}
		return true;
	}

	private static void pull(GuardEntity g, Vec3 d) {
		if (!g.isBoss() && !g.isLeader() && !g.seized() && !g.isNoGravity()) g.push(d.x, 0.12, d.z);
	}

	private static void show(ServerLevel level, Web web, int ticks) {
		for (GuardEntity g : web.members.keySet()) {
			boolean tied = false;
			for (Tie t : web.ties) tied |= t.has(g);
			if (!tied) send(level, g, null, ticks);
			Marks.put(g, Mark.WEB, 1, ticks, null);
		}
		for (Tie t : web.ties) send(level, t.a, t.b, ticks);
	}

	private static void send(ServerLevel level, GuardEntity a, GuardEntity b, int ticks) {
		Arts.send(level, a.position(), Weapon.KUMODE, ArtPayload.TIE, a.getId(), b == null ? -1 : b.getId(), ticks, Vec3.ZERO, Vec3.ZERO);
	}

	private static void remove(Web web, GuardEntity g) {
		web.members.remove(g);
		Marks.clear(g, Mark.WEB);
		for (Tie t : List.copyOf(web.ties)) {
			if (!t.has(g)) continue;
			web.ties.remove(t);
			if (t.a.level() instanceof ServerLevel level) send(level, t.a, t.b, 0);
		}
		if (g.level() instanceof ServerLevel level) send(level, g, null, 0);
	}

	/** 糸の付いた人形が傷ついた。taken が負なら倒れたので、直前の体力の分。 */
	private static void felt(GuardEntity g, float taken) {
		if (sharing || WEBS.isEmpty() || !(g.level() instanceof ServerLevel level) || level.getServer() == null) return;
		for (Map.Entry<UUID, Web> e : List.copyOf(WEBS.entrySet())) {
			Web web = e.getValue();
			Float last = web.members.get(g);
			if (last == null) continue;
			float dealt = taken < 0 ? last : Math.min(taken, last);
			web.members.put(g, Math.max(0, g.getHealth()));
			ServerPlayer p = Arts.owner(level.getServer(), e.getKey(), web.level);
			if (p == null || dealt <= 0) continue;
			// 爆ぜる一撃の最中でも、糸の傷では盾を崩さない
			boolean burst = Combat.burst;
			Combat.burst = false;
			sharing = true;
			try {
				for (GuardEntity o : List.copyOf(web.members.keySet())) {
					if (o == g || !o.isAlive()) continue;
					float part = (float) (dealt * GunRules.webShare(o.isBoss()));
					float got = Combat.wound(p, o, part, true);
					if (got <= 0) continue;
					web.members.put(o, Math.max(0, o.getHealth()));
					Combat.tell(p, o, got, Combat.center(o), Combat.LIGHT);
					Arts.send(level, o.position(), Weapon.KUMODE, ArtPayload.THRUM, g.getId(), o.getId(), Math.round(got), Vec3.ZERO, Vec3.ZERO);
				}
			} finally {
				sharing = false;
				Combat.burst = burst;
			}
			if (level.getGameTime() != web.sung) {
				web.sung = level.getGameTime();
				Combat.sound(level, Combat.center(g), SoundEvents.NOTE_BLOCK_HARP.value(), 0.5f, 1.7f);
			}
		}
	}

	static void tick(MinecraftServer s, long now) {
		if (WEBS.isEmpty()) return;
		for (UUID id : List.copyOf(WEBS.keySet())) {
			Web web = WEBS.get(id);
			if (now >= web.until || Arts.owner(s, id, web.level) == null) {
				clear(id);
				continue;
			}
			for (GuardEntity g : List.copyOf(web.members.keySet())) {
				if (!g.isAlive() || g.isRemoved()) remove(web, g);
				else web.members.put(g, g.getHealth());
			}
			for (Tie t : List.copyOf(web.ties)) {
				if (t.a.getBoundingBox().distanceToSqr(t.b.getBoundingBox()) <= GunRules.WEB_BREAK * GunRules.WEB_BREAK) continue;
				// 伸びきって切れた。どこにもつながっていない方は外れる
				web.ties.remove(t);
				if (t.a.level() instanceof ServerLevel level) send(level, t.a, t.b, 0);
				for (GuardEntity g : new GuardEntity[] {t.a, t.b}) {
					boolean tied = false;
					for (Tie o : web.ties) tied |= o.has(g);
					if (!tied) remove(web, g);
				}
			}
			if (web.members.isEmpty()) WEBS.remove(id);
		}
	}

	static void clear(UUID id) {
		Web web = WEBS.remove(id);
		if (web != null) for (GuardEntity g : List.copyOf(web.members.keySet())) remove(web, g);
	}

	static void clearAll() {
		WEBS.clear();
	}
}
