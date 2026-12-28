package amaguri.karakuri.outfit;

import amaguri.karakuri.guard.GuardEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** 時が止まった人形。足も攻撃も止まる（止めていられる長さは Craft.grip が限る）。親方には使わない。 */
final class Halt extends Effect {
	final GuardEntity guard;

	private Halt(ServerPlayer p, GuardEntity guard, int ticks) {
		super(p, ticks);
		this.guard = guard;
	}

	static void on(ServerPlayer p, GuardEntity g, int ticks) {
		int n = Craft.grip(g, CraftMath.holdTicks(ticks, g.isLeader(), g.isBoss()));
		if (n < 5) return;
		g.getNavigation().stop();
		Effects.add(new Halt(p, g, n));
		Marks.put(g, Mark.TIME, 1, n, p);
	}

	@Override
	boolean tick(ServerLevel level, ServerPlayer player) {
		return guard.isAlive() && !guard.isRemoved();
	}
}
