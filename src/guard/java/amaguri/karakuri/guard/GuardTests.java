package amaguri.karakuri.guard;

import amaguri.karakuri.GuardKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/** 担当: guard のゲームテスト。 */
public class GuardTests {
	private static void check(boolean cond, String msg) {
		if (!cond) throw new IllegalStateException("GuardTests: " + msg);
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 1.0e-6;
	}

	@GameTest
	public void detectTime(GameTestHelper h) {
		check(near(GuardLogic.detectTicks(0, 1), 8), "0m");
		check(near(GuardLogic.detectTicks(5, 1), 8), "5m");
		check(near(GuardLogic.detectTicks(13.5, 1), 16), "middle");
		check(near(GuardLogic.detectTicks(22, 1), 24), "22m");
		check(near(GuardLogic.detectTicks(22, 1.15), 27.6), "gear");
		h.succeed();
	}

	@GameTest
	public void view(GameTestHelper h) {
		// yaw 0 は +Z が正面
		check(GuardLogic.inView(0, 0, 0, 21, false), "front");
		check(!GuardLogic.inView(0, 0, 0, 23, false), "too far");
		check(!GuardLogic.inView(0, 0, 0, 15, true), "crouch far");
		check(GuardLogic.inView(0, 0, 0, 13, true), "crouch near");
		check(GuardLogic.inView(0, Math.sin(Math.toRadians(49)) * 5, 0, Math.cos(Math.toRadians(49)) * 5, false), "49deg");
		check(!GuardLogic.inView(0, Math.sin(Math.toRadians(51)) * 5, 0, Math.cos(Math.toRadians(51)) * 5, false), "51deg");
		check(!GuardLogic.inView(0, 0, 0, -3, false), "behind");
		check(!GuardLogic.inView(0, 0, 8, 1, false), "above");
		check(GuardLogic.inView(90, -5, 0, 0, false), "yaw 90 is -X");
		h.succeed();
	}

	@GameTest
	public void backstab(GameTestHelper h) {
		check(GuardLogic.isBehind(0, 0, -2), "back");
		check(GuardLogic.isBehind(180, 0, 2), "back rotated");
		check(!GuardLogic.isBehind(0, 2, 0), "side");
		check(GuardLogic.isBehind(0, Math.sin(Math.toRadians(121)), Math.cos(Math.toRadians(121))), "121deg");
		check(!GuardLogic.isBehind(0, Math.sin(Math.toRadians(119)), Math.cos(Math.toRadians(119))), "119deg");
		check(GuardLogic.backstab(true, true, false), "stop");
		check(!GuardLogic.backstab(true, true, true), "alerted");
		check(!GuardLogic.backstab(false, true, false), "arrow");
		h.succeed();
	}

	@GameTest
	public void numbers(GameTestHelper h) {
		check(near(GuardLogic.bossHealth(0), 200), "boss 0");
		check(near(GuardLogic.bossHealth(1), 200), "boss 1");
		check(near(GuardLogic.bossHealth(4), 500), "boss 4");
		double s = GuardLogic.speed(1, true);
		check(near(s * s, 0.3), "slow");
		check(GuardLogic.stompHits(4.9, 0, true), "stomp");
		check(!GuardLogic.stompHits(4.9, 0, false), "jump");
		check(!GuardLogic.stompHits(5.1, 0, true), "outside");
		h.succeed();
	}

	@GameTest
	public void spawns(GameTestHelper h) {
		GuardEntity g = Guards.spawn(h.getLevel(), h.absoluteVec(new Vec3(1.5, 2, 1.5)), false, List.of());
		check(g.isAlive() && g.getMaxHealth() == 40, "health");
		check(!g.removeWhenFarAway(1.0e9), "persistent");
		check(Guards.TYPE.isAllowedInPeaceful(), "peaceful");
		g.discard();
		h.succeed();
	}

	/** 同時に襲うのは4体まで。動作の途中と、前からの持ち主を優先する。 */
	@GameTest
	public void meleeSeats(GameTestHelper h) {
		List<Tactics.Seat> all = new ArrayList<>();
		for (int i = 0; i < 9; i++) all.add(new Tactics.Seat(i, 2 + i, false, false));
		check(Tactics.seats(all, Tactics.MELEE_SLOTS).equals(Set.of(0, 1, 2, 3)), "nearest four");
		all.set(8, new Tactics.Seat(8, 30, true, true));
		check(Tactics.seats(all, 4).equals(Set.of(8, 0, 1, 2)), "busy keeps seat");
		all.set(4, new Tactics.Seat(4, 6, true, false));
		check(Tactics.seats(all, 4).equals(Set.of(8, 0, 1, 4)), "holder preferred");
		check(Tactics.seats(List.of(), 4).isEmpty(), "none");
		h.succeed();
	}

	@GameTest
	public void shield(GameTestHelper h) {
		check(Tactics.shieldFaces(0, 0, 3), "front");
		check(Tactics.shieldFaces(0, Math.sin(Math.toRadians(74)), Math.cos(Math.toRadians(74))), "74deg");
		check(!Tactics.shieldFaces(0, Math.sin(Math.toRadians(76)), Math.cos(Math.toRadians(76))), "76deg");
		check(!Tactics.shieldFaces(90, 3, 0), "back");
		// 回り込みに追いつけない: 1tick 4.5度
		check(Math.abs(Tactics.turn(170, -170, 4.5f) - 174.5f) < 1.0e-3, "turn wraps");
		check(Math.abs(Tactics.turn(10, 12, 4.5f) - 12) < 1.0e-3, "turn stops");
		// 普段の一振りは受け、ため（2倍）は崩れる。射撃は重い一発だけ
		check(!Tactics.heavyHit(13.5f, 9) && Tactics.heavyHit(18, 9), "heavy melee");
		check(!Tactics.heavyHit(8, 0) && Tactics.heavyHit(45, 0), "heavy shot");
		Vec3 to = new Vec3(0, -0.5, 1.5);
		check(Tactics.slams(new Vec3(0, 0, 1.2), false, to), "wire");
		check(!Tactics.slams(new Vec3(0, 0, 1.2), true, to), "running");
		check(!Tactics.slams(new Vec3(0, 0, 0.3), false, to), "jump");
		check(!Tactics.slams(new Vec3(0, 0, -1.2), false, to), "away");
		h.succeed();
	}

	@GameTest
	public void rushes(GameTestHelper h) {
		check(near(Tactics.ramLength(1), 7) && near(Tactics.ramLength(6), 10) && near(Tactics.ramLength(30), 14), "ram length");
		check(Tactics.ramBlocked(0.1, Tactics.RAM_SPEED) && !Tactics.ramBlocked(0.7, Tactics.RAM_SPEED), "wall");
		check(Act.CHARGE.ticks * Tactics.RAM_SPEED >= 14, "ram reaches its length");
		Vec3 a = Vec3.ZERO, b = new Vec3(0, 0, 1);
		check(Tactics.sweeps(a, b, new Vec3(0.9, 0, 0.5), 0.95) && !Tactics.sweeps(a, b, new Vec3(1.0, 0, 0.5), 0.95), "side step");
		check(!Tactics.sweeps(a, b, new Vec3(0, 0, 2.1), 0.95), "not yet");
		// 床からの飛びかかりは12tickで届き、天井からは一直線
		Vec3 v = Tactics.pounce(a, new Vec3(6, 0, 0), false);
		check(near(v.x * 12, 6) && v.y > 0, "leap");
		Vec3 down = Tactics.pounce(new Vec3(0, 6, 0), new Vec3(1, 0, 0), true);
		check(down.y < 0 && near(down.length(), 0.9), "drop");
		h.succeed();
	}

	@GameTest
	public void arrows(GameTestHelper h) {
		Vec3 v = Tactics.bolt(new Vec3(0, 1.5, 0), new Vec3(0, 1.1, 12));
		check(near(v.length(), Tactics.BOLT_SPEED) && v.z > 0 && v.y < 0, "aim");
		check(Double.isFinite(Tactics.bolt(Vec3.ZERO, Vec3.ZERO).length()), "zero distance");
		check(Act.AIM.ticks == 20 && Act.SPIN.ticks == 16, "telegraph");
		// 狙いが固まってから届くまでに、走れば（0.28/tick）体の幅より大きく動ける
		double ticks = Tactics.LOCK_TICKS + 8 / Tactics.BOLT_SPEED;
		check(ticks * 0.28 > 2, "dodgeable");
		h.succeed();
	}

	/** どの人数・段階でも数が合い、部隊の大きさと種類が決まりどおり。 */
	@GameTest
	public void sweepSquads(GameTestHelper h) {
		int[] totals = {60, 80, 100, 120};
		for (int players = 1; players <= 4; players++) {
			int sum = 0;
			for (int stage = 0; stage < SweepPlan.STAGES; stage++) {
				int size = SweepPlan.stageSize(stage, players);
				sum += size;
				check(SweepPlan.carry(players) + size <= SweepPlan.cap(players) + 6, "field");
				for (int seed = 0; seed < 50; seed++) {
					int all = 0;
					for (List<GuardKind> squad : SweepPlan.squads(stage, size, new Random(seed))) {
						all += squad.size();
						check(!squad.isEmpty() && squad.size() <= 6, "squad size " + squad);
						check(squad.stream().filter(k -> k == GuardKind.DRUMMER).count() <= 1, "one drum per squad");
						check(squad.size() <= SweepPlan.cap(players), "fits");
					}
					check(all == size, "stage " + stage + " players " + players);
				}
			}
			check(sum == totals[players - 1] && sum == SweepPlan.total(players), "total " + players);
		}
		check(SweepPlan.kinds(0, 12)[GuardKind.SWEEPER.ordinal()] >= 6, "stage 1 is brooms");
		check(SweepPlan.kinds(1, 12)[GuardKind.ARCHER.ordinal()] > 0, "stage 2 has archers");
		check(SweepPlan.kinds(2, 12)[GuardKind.SHIELD.ordinal()] > 0 && SweepPlan.kinds(2, 12)[GuardKind.CRAWLER.ordinal()] > 0, "stage 3");
		check(SweepPlan.kinds(3, 12)[GuardKind.RAMMER.ordinal()] > 0 && SweepPlan.kinds(3, 12)[GuardKind.DRUMMER.ordinal()] > 0, "stage 4");
		for (int n : SweepPlan.kinds(4, 11)) check(n > 0, "stage 5 has all kinds");
		h.succeed();
	}

	@GameTest
	public void sweepPlaces(GameTestHelper h) {
		check(SweepPlan.score(10, 0, 0, false, false) < 0, "too near");
		check(SweepPlan.score(50, 0, 0, false, false) < 0 && SweepPlan.score(50, 0, 0, false, true) > 0, "too far");
		check(SweepPlan.score(28, 0, 0, true, true) < 0, "never in sight");
		check(SweepPlan.score(28, 0, 10, false, false) > SweepPlan.score(28, 0, 80, false, false), "toward goal");
		check(SweepPlan.score(45, 40, 500, false, false) > 0, "always usable");
		check(SweepPlan.inFront(0, 0, 5) && !SweepPlan.inFront(0, 0, -5), "screen");
		check(SweepPlan.holds(1, 80, 10, 800) && !SweepPlan.holds(1, 80, 800, 800) && !SweepPlan.holds(2, 80, 10, 800), "ambush ends");
		List<Vec3> posts = new ArrayList<>();
		for (int i = 0; i < 80; i++) posts.add(new Vec3(i * 2.5, 0, i * 37 % 60));
		for (int seed = 0; seed < 30; seed++) {
			List<Vec3> goals = SweepPlan.goals(posts, Vec3.ZERO, new Random(seed));
			check(goals.size() == SweepPlan.STAGES, "five goals");
			check(goals.get(4).length() > goals.get(0).length() + 60, "deeper");
			for (int i = 1; i < 5; i++) check(goals.get(i).distanceTo(goals.get(i - 1)) > 15, "moves on " + goals);
		}
		check(SweepPlan.goals(List.of(), Vec3.ZERO, new Random(1)).size() == 5, "no posts");
		h.succeed();
	}

	/** 7種とも体力どおりに出て、ピースフルでも消えない。 */
	@GameTest
	public void spawnsKinds(GameTestHelper h) {
		for (GuardKind kind : GuardKind.values()) {
			GuardEntity g = Guards.spawn(h.getLevel(), h.absoluteVec(new Vec3(1.5, 2, 1.5)), kind, List.of());
			check(g.kind() == kind && g.isAlive() && Math.abs(g.getMaxHealth() - kind.health) < 1.0e-3 && g.getHealth() == g.getMaxHealth(), "health " + kind);
			check(Math.abs(g.getBbHeight() - Tactics.size(kind)[1]) < 1.0e-3, "size " + kind);
			check((g.shield() > 0) == (kind == GuardKind.SHIELD), "shield " + kind);
			g.discard();
		}
		GuardEntity leader = Guards.spawnLeader(h.getLevel(), h.absoluteVec(new Vec3(1.5, 2, 1.5)), List.of());
		check(leader.isLeader() && leader.getMaxHealth() == 160, "leader");
		leader.discard();
		h.succeed();
	}
}
