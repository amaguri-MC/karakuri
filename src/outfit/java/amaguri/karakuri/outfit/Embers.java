package amaguri.karakuri.outfit;

import amaguri.karakuri.guard.GuardEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** 花火の後に残る火。時間の歯車を付けた花火師だけ。中の人形は毎秒2（×威力）の傷を負う。 */
final class Embers extends Craft {
	private final List<Vec3> points;
	private final double radius;

	private Embers(ServerPlayer p, List<Vec3> points, double radius, int ticks) {
		super(p, ticks);
		this.points = points;
		this.radius = radius;
		List<Vec3> floors = new ArrayList<>();
		for (Vec3 at : points) {
			Vec3 floor = Trick.floor(p.level(), at, 4, p);
			if (floor != null) floors.add(floor);
		}
		if (!floors.isEmpty()) show(CraftPayload.EMBER, p, null, ticks, radius, floors.toArray(new Vec3[0]));
	}

	/** 時間の歯車がなければ何も残さない。 */
	static void leave(ServerPlayer p, List<Vec3> points, double radius, amaguri.karakuri.Tune tune) {
		int ticks = SkillMath.embers(tune);
		if (ticks < 10) return;
		Embers e = new Embers(p, points, radius, ticks);
		e.tune = tune;
		Effects.add(e);
	}

	@Override
	boolean tick(ServerLevel level, ServerPlayer p) {
		if (age % 20 == 10) Effects.sound(level, points.get(0), SoundEvents.CAMPFIRE_CRACKLE, 1.2f, 1.1f);
		if (age % 10 != 0) return true;
		List<GuardEntity> burnt = new ArrayList<>();
		for (Vec3 at : points) for (GuardEntity g : Targets.around(level, at, radius)) {
			if (!burnt.contains(g) && Effects.visible(level, at.add(0, 0.5, 0), Targets.center(g), p)) burnt.add(g);
		}
		for (GuardEntity g : burnt) Targets.hurt(level, null, g, tune.hit(1, g.isBoss()));
		return true;
	}
}
