package amaguri.karakuri.outfit;

import amaguri.karakuri.guard.GuardEntity;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 人形の探し方とダメージ。 */
final class Targets {
	private Targets() {}

	static Vec3 center(GuardEntity g) {
		return g.position().add(0, g.getBbHeight() / 2, 0);
	}

	static List<GuardEntity> around(ServerLevel level, Vec3 pos, double radius) {
		return level.getEntitiesOfClass(GuardEntity.class, new AABB(pos, pos).inflate(radius + 1),
			g -> g.isAlive() && OutfitMath.within(pos, center(g), radius));
	}

	/** 照準の先にいる、壁に隠れていない一番手前の人形。 */
	static GuardEntity aimed(ServerPlayer p, double range) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition();
		Vec3 look = amaguri.karakuri.Aim.dir(p);
		GuardEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (GuardEntity g : around(level, eye, range + 1)) {
			double d = OutfitMath.aimDistance(eye, look, center(g), range, 0.5 + g.getBbWidth());
			if (d >= 0 && d < bestDist && p.hasLineOfSight(g)) {
				best = g;
				bestDist = d;
			}
		}
		if (best == null) Marks.no(why(p, eye, look, range));
		return best;
	}

	/** 照準で選べなかった理由。 */
	private static String why(ServerPlayer p, Vec3 eye, Vec3 look, double range) {
		for (GuardEntity g : around(p.level(), eye, range + 24)) {
			double d = OutfitMath.aimDistance(eye, look, center(g), range + 24, 0.7 + g.getBbWidth());
			if (d >= 0) return d <= range ? "壁の向こう" : "遠くて届かない";
		}
		return "照準の先に人形がいない";
	}

	/**
	 * 技のダメージ。近接扱いにしない（背後の一撃にならない）。
	 * attacker が null なら罠（人形は使った人に気づかない）。
	 */
	static void hurt(ServerLevel level, ServerPlayer attacker, GuardEntity g, float amount) {
		if (!g.isAlive()) return;
		// 同時に当たる技が無敵時間で消えないようにする
		g.invulnerableTime = 0;
		g.hurtServer(level, level.damageSources().explosion(null, attacker), amount);
	}

	/** 大きな音。周りの人形が怪しんで見に来る。 */
	static void noise(ServerLevel level, Vec3 at, double radius) {
		for (GuardEntity g : around(level, at, radius)) g.hear(at);
	}
}
