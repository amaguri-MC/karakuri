package amaguri.karakuri.weapon;

import amaguri.karakuri.Stat;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.Act;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.outfit.Mark;
import amaguri.karakuri.outfit.Marks;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 引いている間ずっと出る帯: 龍吐水（押して濡らす）・走馬灯（当て続けて強まる）・火の粉（燃え移る）。 */
final class Beams {
	/** 帯の音と手の動きは3回に1回。 */
	private static final int LOUD = 3;

	/** 続く傷をまとめて知らせる。数字と当たり印が毎回出て画面を埋めないように。 */
	private static final class Tally {
		float sum;
		int hits, flags;
		Vec3 at;
		long last;
	}

	private static final class Beam {
		Weapon weapon;
		int pulses;
		long last = -100;
		/** 当て続けている相手と回数。 */
		GuardEntity target;
		int kept;
		long hitAt;
		final Map<GuardEntity, Tally> tallies = new LinkedHashMap<>();
	}

	private static final class Burn {
		UUID owner;
		ResourceKey<Level> level;
		int left, step;
	}

	private static final Map<UUID, Beam> BEAMS = new HashMap<>();
	private static final Map<GuardEntity, Burn> BURNS = new LinkedHashMap<>();
	/** 濡れている人形と、乾く時刻。濡れている間は火がつかない。 */
	private static final Map<GuardEntity, Long> WET = new HashMap<>();

	private Beams() {}

	/** 帯を1回分進める。音と手の動きを出す回なら true。 */
	static boolean loud(ServerPlayer p, Weapon w, long now) {
		Beam b = BEAMS.computeIfAbsent(p.getUUID(), k -> new Beam());
		if (b.weapon != w || now - b.last > w.interval + 4) b.pulses = 0;
		if (b.weapon != w) {
			b.target = null;
			b.kept = 0;
		}
		b.weapon = w;
		b.last = now;
		return b.pulses++ % LOUD == 0;
	}

	/** 走馬灯の強まり 0〜1（音の高さに使う）。 */
	static float heat(ServerPlayer p, Weapon w) {
		Beam b = w == Weapon.SOMATO ? BEAMS.get(p.getUUID()) : null;
		return b == null ? 0 : (float) GunRules.heat(b.kept);
	}

	static void fire(ServerPlayer p, Weapon w, Vec3 from, Vec3 look, long now) {
		Beam b = BEAMS.computeIfAbsent(p.getUUID(), k -> new Beam());
		switch (w) {
			case RYUTO -> water(p, b, w, from, look, now);
			case SOMATO -> lantern(p, b, w, from, look, now);
			default -> flame(p, b, w, from, look, now);
		}
	}

	private static void band(ServerPlayer p, Weapon w, Combat.Hit hit, Vec3 from, int heat) {
		Arts.send(p.level(), from, w, ArtPayload.STREAM, p.getId(), hit.guard() != null ? 2 : hit.block() != null ? 1 : 0, heat, from, hit.end());
	}

	private static void water(ServerPlayer p, Beam b, Weapon w, Vec3 from, Vec3 look, long now) {
		Combat.Hit hit = Combat.ray(p, from, look, w.range);
		band(p, w, hit, from, 0);
		float damage = Combat.gun(p, w.damage);
		Combat.vent(p, hit, damage);
		GuardEntity g = hit.guard();
		if (g == null) return;
		if (g != b.target || now - b.hitAt > 10) b.kept = 0;
		b.target = g;
		b.hitAt = now;
		b.kept++;
		graze(p, b, g, damage, hit.end(), now);
		if (!g.isAlive()) return;
		wash(g, look);
		douse(g);
		if (b.kept >= GunRules.SOAK_PULSES) {
			boolean fresh = !wet(g, now);
			int wet = Combat.status(p, g, GunRules.WET_TICKS);
			WET.put(g, now + wet);
			g.drowse(wet);
			Marks.put(g, Mark.WET, 1, wet, fresh ? p : null);
			if (fresh || b.kept % 8 == 0) Arts.send(p.level(), g.position(), w, ArtPayload.WET, g.getId(), wet, 0, Vec3.ZERO, Vec3.ZERO);
			if (fresh) Combat.sound(p.level(), g.position(), SoundEvents.GENERIC_SPLASH, 0.7f, 1.3f);
		}
	}

	private static boolean wet(GuardEntity g, long now) {
		return WET.getOrDefault(g, 0L) > now;
	}

	/** 水の勢いで押す。親方・飛びかかりや突進の途中・天井の人形は動かない。重い人形ほど動きにくい。 */
	private static void wash(GuardEntity g, Vec3 look) {
		Act act = g.act();
		if (g.isBoss() || g.seized() || g.isNoGravity() || act == Act.CHARGE || act == Act.POUNCE) return;
		Vec3 dir = look.multiply(1, 0, 1);
		if (dir.lengthSqr() < 1.0e-4) return;
		dir = dir.normalize();
		Vec3 v = g.getDeltaMovement();
		double add = Math.min(GunRules.WATER_PUSH, GunRules.WATER_MAX - v.dot(dir)) * (1 - g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		if (add > 0) g.setDeltaMovement(v.add(dir.scale(add)));
	}

	private static void lantern(ServerPlayer p, Beam b, Weapon w, Vec3 from, Vec3 look, long now) {
		Combat.Hit hit = Combat.ray(p, from, look, w.range);
		GuardEntity g = hit.guard();
		if (now - b.hitAt > GunRules.HEAT_KEEP || g != null && g != b.target) b.kept = 0;
		band(p, w, hit, from, (int) Math.round(GunRules.heat(b.kept) * 100));
		float damage = (float) (Combat.gun(p, w.damage) * GunRules.lantern(b.kept));
		Combat.vent(p, hit, damage);
		if (g == null) return;
		b.target = g;
		b.hitAt = now;
		b.kept++;
		if (b.kept == GunRules.HEAT_PULSES) {
			// 強まりきった合図
			Combat.sound(p.level(), hit.end(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 1.5f);
			Combat.sound(p.level(), hit.end(), SoundEvents.NOTE_BLOCK_BELL.value(), 0.6f, 1.8f);
		}
		graze(p, b, g, damage, hit.end(), now);
	}

	private static void flame(ServerPlayer p, Beam b, Weapon w, Vec3 from, Vec3 look, long now) {
		ServerLevel level = p.level();
		// 炎は人形を抜けるので、帯は壁まで伸ばす
		Combat.Hit wall = Combat.ray(p, from, look, w.range);
		boolean any = false;
		for (GuardEntity g : Combat.guards(level, new AABB(from, from.add(look.scale(w.range))).inflate(2.5))) {
			AABB box = g.getBoundingBox();
			if (!GunRules.inFlame(from, look, w.range, box)) continue;
			Vec3 at = nearest(box, from.add(look.scale(Math.min(w.range, Math.sqrt(box.distanceToSqr(from)) + 0.5))));
			if (!Combat.clear(p, from, at) && !Combat.clear(p, from, Combat.center(g))) continue;
			any = true;
			if (graze(p, b, g, Combat.gun(p, w.damage), at, now) > 0) light(p, g, 0, now);
		}
		Vec3 end = wall.guard() == null ? wall.end() : from.add(look.scale(w.range));
		Arts.send(level, from, w, ArtPayload.STREAM, p.getId(), any ? 2 : wall.block() != null ? 1 : 0, 0, from, end);
		Combat.vent(p, wall, Combat.gun(p, w.damage));
	}

	static Vec3 nearest(AABB b, Vec3 v) {
		return new Vec3(Math.max(b.minX, Math.min(b.maxX, v.x)), Math.max(b.minY, Math.min(b.maxY, v.y)), Math.max(b.minZ, Math.min(b.maxZ, v.z)));
	}

	// ===== 続く傷 =====

	/** 会心・頭・背後は1発ずつ数え、知らせは3回分をまとめる。 */
	private static float graze(ServerPlayer p, Beam b, GuardEntity g, float amount, Vec3 at, long now) {
		boolean behind = Combat.behind(p, g), crit = Combat.crit(p), head = Combat.head(g, at);
		float dealt = Combat.wound(p, g, MeleeRules.damage((behind ? amount * 2 : amount) * Combat.trim(p, g, Stat.GUN_DAMAGE), crit, head, Combat.critPower(p, g)), false);
		tally(p, b, g, dealt, at, (behind ? Combat.BEHIND : 0) | (crit ? Combat.CRIT : 0) | (head ? Combat.HEAD : 0), now);
		return dealt;
	}

	private static void tally(ServerPlayer p, Beam b, GuardEntity g, float dealt, Vec3 at, int flags, long now) {
		Tally t = b.tallies.computeIfAbsent(g, k -> new Tally());
		t.sum += dealt;
		t.flags |= flags;
		t.at = at;
		t.last = now;
		if (++t.hits >= 3 || !g.isAlive()) {
			b.tallies.remove(g);
			tell(p, g, t);
		}
	}

	private static void tell(ServerPlayer p, GuardEntity g, Tally t) {
		Combat.tell(p, g, t.sum, t.at, t.flags | Combat.LIGHT);
		if (t.sum > 0) Combat.ping(p, !g.isAlive() ? 0.8f : 1.5f);
	}

	// ===== 火 =====

	/** 火をつける。step は燃え移った回数。濡れていればつかない。 */
	private static void light(ServerPlayer p, GuardEntity g, int step, long now) {
		if (!g.isAlive() || g.seized() || wet(g, now)) return;
		int ticks = Combat.status(p, g, g.isBoss() ? GunRules.BURN_BOSS_TICKS : GunRules.BURN_TICKS);
		Burn burn = BURNS.get(g);
		// つき直しは、残りが減ってから。演出も送り直さない
		if (burn != null && burn.left > ticks - 20) return;
		boolean fresh = burn == null;
		if (fresh) {
			burn = new Burn();
			burn.step = step;
			BURNS.put(g, burn);
		}
		// 刻みの途中で延ばしても、次の1回が早まらないように合わせる
		burn.left = fresh ? ticks : ticks - GunRules.BURN_EVERY + burn.left % GunRules.BURN_EVERY;
		burn.step = Math.min(burn.step, step);
		burn.owner = p.getUUID();
		burn.level = p.level().dimension();
		Arts.send(p.level(), g.position(), Weapon.HINOKO, ArtPayload.BURN, g.getId(), burn.left, step, Vec3.ZERO, Vec3.ZERO);
		Marks.put(g, Mark.BURN, 1, burn.left, fresh ? p : null);
		if (fresh) Combat.sound(p.level(), g.position(), SoundEvents.FIRECHARGE_USE, 0.45f, 1.5f);
	}

	private static void douse(GuardEntity g) {
		if (BURNS.remove(g) != null && g.level() instanceof ServerLevel level) out(level, g, true);
	}

	private static void out(ServerLevel level, GuardEntity g, boolean hiss) {
		Marks.clear(g, Mark.BURN);
		Arts.send(level, g.position(), Weapon.HINOKO, ArtPayload.BURN, g.getId(), 0, 0, Vec3.ZERO, Vec3.ZERO);
		if (hiss) Combat.sound(level, g.position(), SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.4f);
	}

	static void tick(MinecraftServer server, long now) {
		if (!WET.isEmpty()) WET.entrySet().removeIf(e -> e.getValue() <= now || e.getKey().isRemoved());
		for (Map.Entry<UUID, Beam> e : BEAMS.entrySet()) {
			Beam b = e.getValue();
			if (b.tallies.isEmpty()) continue;
			// 離した後の端数
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			for (Iterator<Map.Entry<GuardEntity, Tally>> i = b.tallies.entrySet().iterator(); i.hasNext();) {
				Map.Entry<GuardEntity, Tally> t = i.next();
				if (now - t.getValue().last < 5) continue;
				if (p != null && !t.getKey().isRemoved()) tell(p, t.getKey(), t.getValue());
				i.remove();
			}
		}
		if (BURNS.isEmpty()) return;
		for (GuardEntity g : List.copyOf(BURNS.keySet())) {
			Burn burn = BURNS.get(g);
			if (burn == null) continue;
			ServerPlayer p = Arts.owner(server, burn.owner, burn.level);
			if (p == null || !g.isAlive() || g.isRemoved() || g.level() != p.level()) {
				BURNS.remove(g);
				if (g.level() instanceof ServerLevel level) out(level, g, false);
				continue;
			}
			if (--burn.left % GunRules.BURN_EVERY == 0) {
				float dealt = Combat.wound(p, g, Combat.gun(p, GunRules.BURN_DAMAGE) * Combat.trim(p, g, Stat.GUN_DAMAGE), false);
				if (dealt > 0) Combat.tell(p, g, dealt, Combat.center(g), Combat.LIGHT);
				// 盾で払われた・効かない間は消える。押さえられている間は待つ
				if (dealt <= 0 && !g.seized() || burn.left <= 0) {
					BURNS.remove(g);
					out(p.level(), g, false);
				} else if (g.isAlive() && burn.step < GunRules.BURN_STEPS) {
					spread(p, g, burn.step + 1, now);
				}
			}
		}
	}

	private static void spread(ServerPlayer p, GuardEntity g, int step, long now) {
		AABB near = g.getBoundingBox().inflate(GunRules.BURN_SPREAD);
		for (GuardEntity o : Combat.guards(p.level(), near)) {
			if (o != g && !BURNS.containsKey(o) && o.getBoundingBox().distanceToSqr(g.getBoundingBox()) <= GunRules.BURN_SPREAD * GunRules.BURN_SPREAD
				&& Combat.clear(p, Combat.center(g), Combat.center(o))) light(p, o, step, now);
		}
	}

	static void clear(UUID id) {
		BEAMS.remove(id);
		for (GuardEntity g : List.copyOf(BURNS.keySet())) {
			if (!BURNS.get(g).owner.equals(id)) continue;
			BURNS.remove(g);
			if (g.level() instanceof ServerLevel level) out(level, g, false);
		}
	}

	static void clearAll() {
		BEAMS.clear();
		BURNS.clear();
		WET.clear();
	}
}
