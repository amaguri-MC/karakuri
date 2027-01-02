package amaguri.karakuri.weapon;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Weapon;
import amaguri.karakuri.guard.Act;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Tactics;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 背後からの不意打ち。人形を押さえ、触れて、止める。体を寄せるのは本人の画面側（view.Finisher）で、
 * ここは相手と間合いと時刻だけを決める。サーバースレッド専用（pack などの計算はどこからでも）。
 */
public final class Takedown {
	/** 寄る時に動いてよい長さ。 */
	static final double MAX_STEP = 2.6;
	/** 終わった後の無敵（tick）。 */
	private static final int GRACE = 4;
	/** 周りの人形に届く音の割合。 */
	private static final double QUIET = 0.3;

	/** touch と fell は始まりからの tick。gap は人形の表面から密偵の中心まで。 */
	public record Style(Act act, int touch, int fell, double gap) {}

	private static final class Run {
		final ServerPlayer player;
		final GuardEntity guard;
		final Weapon weapon;
		final ServerLevel level;
		final Style style;
		final long start;
		boolean done;

		Run(ServerPlayer player, GuardEntity guard, Weapon weapon, Style style, long start) {
			this.player = player;
			this.guard = guard;
			this.weapon = weapon;
			this.level = player.level();
			this.style = style;
			this.start = start;
		}
	}

	private static final Map<UUID, Run> RUNS = new HashMap<>();

	private Takedown() {}

	/** 近接でなければ null。動作の表（TAKEDOWN_8〜11、20〜23）の時刻とそろえる。 */
	public static Style style(Weapon w) {
		return switch (w) {
			case KURONEKO -> new Style(Act.UNWIND, 5, 12, 1.65);
			case TACHIKIRI -> new Style(Act.CUT, 7, 14, 1.0);
			case FURIKO -> new Style(Act.WHIRL, 5, 15, 1.35);
			case KAZEKIRI -> new Style(Act.LOFT, 4, 13, 0.95);
			case UCHIDE -> new Style(Act.POUND, 5, 14, 0.9);
			case JUSSHAKU -> new Style(Act.TOPPLE, 6, 14, 2.1);
			case HITOFUDE -> new Style(Act.INKED, 4, 15, 1.3);
			case MAKUHIKI -> new Style(Act.CURTAIN, 5, 15, 0.8);
			default -> null;
		};
	}

	/** 動作の合図に載せる値。stay は寄らずにその場でかける。 */
	public static int pack(Weapon w, boolean stay, int guard) {
		return w.ordinal() | (stay ? 32 : 0) | guard << 6;
	}

	public static int weapon(int param) {
		return param & 31;
	}

	public static boolean stay(int param) {
		return (param & 32) != 0;
	}

	public static int guard(int param) {
		return param >>> 6;
	}

	static void init() {
		// 動作の間は本人は傷つかない
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!(entity instanceof ServerPlayer p && RUNS.containsKey(p.getUUID())) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
	}

	static boolean busy(ServerPlayer p) {
		return RUNS.containsKey(p.getUUID());
	}

	/** 前の人形へ不意打ちを始める。できる相手がいなければ false（ふつうに振る）。 */
	static boolean begin(ServerPlayer p, Weapon w, long now) {
		Style style = style(w);
		if (style == null || !p.isAlive() || !p.onGround() || p.isPassenger() || RUNS.containsKey(p.getUUID())) return false;
		GuardEntity g = target(p, w);
		if (g == null) return false;
		double dx = g.getX() - p.getX(), dz = g.getZ() - p.getZ();
		double flat = Math.sqrt(dx * dx + dz * dz);
		// 重なっている時は人形の向いている方を前とする
		float yaw = flat < 0.2 ? g.yBodyRot : Tactics.yawTo(dx, dz);
		double gap = style.gap + g.getBbWidth() / 2;
		boolean stay = false;
		if (Math.abs(flat - gap) > MAX_STEP || !free(p, g.position().subtract(Vec3.directionFromRotation(0, yaw).scale(gap)))) {
			// 壁や段差で下がれない時は今の位置から。近すぎ・遠すぎなら出さない
			if (flat < 0.8 || flat > gap + 0.8) return false;
			stay = true;
		}
		if (!g.seize(p.getUUID(), style.act, yaw)) return false;
		RUNS.put(p.getUUID(), new Run(p, g, w, style, now));
		Anim.play(p, Anim.TAKEDOWN, style.act.ticks, pack(w, stay, g.getId()));
		return true;
	}

	/** 立てて、足元に床がある所か。 */
	private static boolean free(ServerPlayer p, Vec3 at) {
		AABB box = p.getBoundingBox().move(at.x - p.getX(), 0, at.z - p.getZ()).deflate(0.01);
		return p.level().noCollision(p, box) && !p.level().noCollision(p, box.move(0, -0.6, 0));
	}

	/** 照準の左右45度で一番近い、気づいていない人形。 */
	private static GuardEntity target(ServerPlayer p, Weapon w) {
		float yaw = MeleeRules.yawOf(amaguri.karakuri.Aim.dir(p), p.getYRot());
		double reach = w.range + 1;
		GuardEntity best = null;
		double bestFlat = Double.MAX_VALUE;
		List<GuardEntity> near = Combat.guards(p.level(), p.getBoundingBox().inflate(reach + 1));
		for (GuardEntity g : near) {
			double dx = g.getX() - p.getX(), dz = g.getZ() - p.getZ();
			double flat = Math.sqrt(dx * dx + dz * dz) - g.getBbWidth() / 2;
			if (flat > Math.min(4, reach) || flat >= bestFlat || Math.abs(g.getY() - p.getY()) > 0.9) continue;
			if (flat > 0.3 && !WeaponMath.inArc(yaw, dx, dz, 90)) continue;
			if (!g.unaware(p) || !p.hasLineOfSight(g)) continue;
			best = g;
			bestFlat = flat;
		}
		return best;
	}

	static void tick(long now) {
		if (RUNS.isEmpty()) return;
		for (Run r : List.copyOf(RUNS.values())) {
			long age = now - r.start;
			ServerPlayer p = r.player;
			boolean gone = p.hasDisconnected() || p.isRemoved() || !p.isAlive() || p.isSpectator() || p.level() != r.level;
			if (gone || age >= r.style.act.ticks + GRACE) {
				end(r);
				continue;
			}
			if (r.done) continue;
			GuardEntity g = r.guard;
			if (!g.isAlive() || g.isRemoved() || !g.seized()) {
				// 相手が消えた（仕事の終わりなど）。残りの動作だけ見せる
				r.done = true;
				continue;
			}
			if (g.distanceToSqr(p) > 36) {
				end(r);
				Anim.play(p, Anim.NONE, 0, 1);
				continue;
			}
			Vec3 at = Combat.center(g);
			if (age == r.style.touch) {
				WeaponSounds.grab(r.level, at, r.weapon);
				Combat.show(p, r.weapon, ShotPayload.TAKEDOWN, 0, at, g.position().subtract(p.position()));
			}
			if (r.weapon == Weapon.UCHIDE && (age == 8 || age == 10)) {
				// 左・右と続けて打つ
				WeaponSounds.grab(r.level, at, r.weapon);
				Combat.show(p, r.weapon, ShotPayload.TAKEDOWN, 2, at, g.position().subtract(p.position()));
			} else if (r.weapon == Weapon.MAKUHIKI && age == 12) {
				// 頭の上の一打ち
				WeaponSounds.grab(r.level, at, r.weapon);
			}
			if (age < r.style.fell) continue;
			r.done = true;
			WeaponSounds.fell(r.level, at, r.weapon);
			Combat.show(p, r.weapon, ShotPayload.TAKEDOWN, 1, at, g.position().subtract(p.position()));
			float before = g.getHealth();
			Combat.finished(p, g, before, g.fell(r.level, p));
			Combat.ping(p, 0.8f);
			Combat.noise(p, p.position(), r.weapon.noise * QUIET);
		}
	}

	private static void end(Run r) {
		RUNS.remove(r.player.getUUID(), r);
		if (!r.done) r.guard.release();
	}

	/** 死亡・切断・次元移動。 */
	static void clear(UUID id) {
		Run r = RUNS.get(id);
		if (r != null) end(r);
	}

	static void clearAll() {
		RUNS.clear();
	}
}
