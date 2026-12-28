package amaguri.karakuri.mission;

import amaguri.karakuri.GuardKind;
import amaguri.karakuri.guard.GuardEntity;
import amaguri.karakuri.guard.Guards;
import amaguri.karakuri.guard.SweepPlan;
import amaguri.karakuri.guard.Tactics;
import amaguri.karakuri.move.MoveInit;
import amaguri.karakuri.net.TelopPayload;
import amaguri.karakuri.outfit.OutfitInit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 大掃除の進行。5段階の部隊を、怪盗の少し先の見えない所へ送り続ける。サーバースレッド専用。 */
public final class SweepDirector {
	/** 部隊と部隊の間。 */
	private static final int SQUAD_GAP = 7 * 20;
	/** 段階の最後の部隊は、怪盗が目標へ近づくまでこの長さだけ待つ。 */
	private static final int AMBUSH_TICKS = 40 * 20;
	/** この間ほとんど動かず誰とも戦っていない人形は出し直す。 */
	private static final int STUCK_TICKS = 60 * 20;
	/** 怪盗に近づけないままこの間がたった人形も出し直す。 */
	private static final int LOST_TICKS = 30 * 20;

	private static final class Unit {
		final GuardEntity guard;
		final GuardKind kind;
		final boolean leader;
		Vec3 last;
		int movedAt;
		double nearest = Double.MAX_VALUE;
		int closerAt;
		int buried;

		Unit(GuardEntity guard, GuardKind kind, boolean leader, int age) {
			this.guard = guard;
			this.kind = kind;
			this.leader = leader;
			settle(guard.position(), age);
		}

		void settle(Vec3 at, int age) {
			last = at;
			movedAt = age;
			nearest = Double.MAX_VALUE;
			closerAt = age;
			buried = 0;
		}
	}

	/** 部隊。leader なら先頭に班長が付く。 */
	private record Squad(List<GuardKind> kinds, boolean leader) {
		int size() {
			return kinds.size() + (leader ? 1 : 0);
		}
	}

	/** 一番大きい人形でも立てる広さ。 */
	private static final EntityDimensions ROOM = EntityDimensions.scalable(0.9f, 1.95f);

	private final ServerLevel level;
	private final int players;
	private final List<Vec3> posts;
	private final Supplier<List<ServerPlayer>> active;
	private final Random random = new Random();
	private final List<Unit> units = new ArrayList<>();
	private final Deque<Squad> waiting = new ArrayDeque<>();
	private final double floor;

	private List<Vec3> goals;
	private boolean reached;
	private int age;
	private int stage = -1;
	private int nextStageAt;
	private int nextSquadAt;
	private int stageAt;
	/** 出す場所が見つからなかった回数。 */
	private int misses;
	private int done;
	private boolean closed;

	public SweepDirector(ServerLevel level, int players, List<Vec3> posts, Supplier<List<ServerPlayer>> active) {
		this.level = level;
		this.players = players;
		this.posts = List.copyOf(posts);
		this.active = active;
		double low = Double.MAX_VALUE;
		for (Vec3 p : posts) low = Math.min(low, p.y);
		this.floor = posts.isEmpty() ? level.getMinY() : low - 6;
	}

	/** 全部終わったら true。 */
	public boolean tick() {
		if (closed || done >= total()) return done >= total();
		age++;
		List<ServerPlayer> here = active.get();
		count();
		if (goals == null) {
			if (here.isEmpty()) return false;
			goals = SweepPlan.goals(posts, here.get(0).position(), random);
			nextStageAt = age + 40;
		}
		if (done >= total()) return true;
		stages(here);
		if (!waiting.isEmpty() && age >= nextSquadAt && !here.isEmpty() && units.size() + waiting.peek().size() <= SweepPlan.cap(players)
			&& !SweepPlan.holds(waiting.size(), toGoal(here), age - stageAt, AMBUSH_TICKS)) send(here);
		if (age % 20 == 0 && !here.isEmpty()) {
			lead(here);
			rescue(here);
		}
		return false;
	}

	public int done() {
		return done;
	}

	public int total() {
		return SweepPlan.total(players);
	}

	public String objective() {
		if (stage < 0) return "人形が動き出す…";
		String head = "第" + (stage + 1) + "陣";
		if (last()) return head + "：残りの人形を止めろ";
		if (resting()) return head + "を退けた！ 奥へ進め（あと" + Math.max(1, (nextStageAt - age + 19) / 20) + "秒）";
		return head + (reached ? "：人形を止めろ" : "：奥へ進みながら人形を止めろ");
	}

	/** 次に向かう所。最後の数体は、その居場所。 */
	public Vec3 marker() {
		if (closed || stage < 0 || goals == null) return null;
		List<ServerPlayer> here = active.get();
		if (last() || reached) {
			Vec3 best = null;
			double min = Double.MAX_VALUE;
			for (Unit u : units) {
				double d = 0;
				if (!here.isEmpty()) {
					d = Double.MAX_VALUE;
					for (ServerPlayer p : here) d = Math.min(d, p.distanceToSqr(u.guard));
				}
				if (u.guard.isAlive() && d < min) {
					min = d;
					best = u.guard.position().add(0, 1, 0);
				}
			}
			return best;
		}
		return goals.get(resting() ? Math.min(SweepPlan.STAGES - 1, stage + 1) : stage).add(0, 1, 0);
	}

	/** 倒したという知らせ。続けて倒しているなら次の部隊を早める。 */
	public void onDown(Vec3 at) {
		nextSquadAt = Math.min(nextSquadAt, Math.max(age + 20, nextSquadAt - 40));
	}

	public List<Mob> guards() {
		List<Mob> out = new ArrayList<>();
		for (Unit u : units) if (u.guard.isAlive()) out.add(u.guard);
		return out;
	}

	public void close() {
		closed = true;
		for (Unit u : units) if (!u.guard.isRemoved()) u.guard.discard();
		units.clear();
		waiting.clear();
	}

	// ===== 数える =====

	private void count() {
		List<Squad> again = new ArrayList<>();
		units.removeIf(u -> {
			if (u.guard.isDeadOrDying()) {
				done++;
				return true;
			}
			if (!u.guard.isRemoved()) return false;
			// 倒していないのに消えた（奈落・外からの片付け）。もう一度出す
			again.add(u.leader ? new Squad(List.of(), true) : new Squad(List.of(u.kind), false));
			return true;
		});
		again.forEach(waiting::addFirst);
	}

	private boolean resting() {
		return stage >= 0 && nextStageAt > age;
	}

	private int left() {
		return total() - done;
	}

	/** 最後の数体。印と光で教える。 */
	private boolean last() {
		return stage == SweepPlan.STAGES - 1 && waiting.isEmpty() && left() <= SweepPlan.LAST;
	}

	// ===== 段階 =====

	private void stages(List<ServerPlayer> here) {
		if (nextStageAt > 0) {
			if (age < nextStageAt) return;
			nextStageAt = 0;
			stage++;
			reached = false;
			boolean finale = stage == SweepPlan.STAGES - 1;
			int size = SweepPlan.stageSize(stage, players);
			List<List<GuardKind>> squads = SweepPlan.squads(stage, finale ? size - 1 : size, random);
			for (int i = 0; i < squads.size(); i++) waiting.add(new Squad(squads.get(i), finale && i == squads.size() - 1));
			nextSquadAt = age;
			stageAt = age;
			tell(here, "第" + (stage + 1) + "陣 " + SweepPlan.title(stage), 2);
			for (ServerPlayer p : here) {
				sound(p, SoundEvents.BELL_BLOCK, 0.6f);
				sound(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.5f);
			}
			return;
		}
		if (!reached && stage >= 0) {
			for (ServerPlayer p : here) if (p.position().distanceToSqr(goals.get(stage)) < 18 * 18) reached = true;
		}
		if (stage < SweepPlan.STAGES - 1 && waiting.isEmpty() && units.size() <= SweepPlan.carry(players)) {
			nextStageAt = age + SweepPlan.BREATHER;
			reached = false;
			tell(here, "第" + (stage + 1) + "陣を退けた！ ひと息ついて奥へ", 1);
			for (ServerPlayer p : here) sound(p, SoundEvents.NOTE_BLOCK_PLING.value(), 1.2f);
		}
	}

	private static void tell(List<ServerPlayer> here, String text, int style) {
		for (ServerPlayer p : here) if (ServerPlayNetworking.canSend(p, TelopPayload.TYPE)) ServerPlayNetworking.send(p, new TelopPayload(text, style));
	}

	private void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent s, float pitch) {
		level.playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.HOSTILE, 1f, pitch);
	}

	private double toGoal(List<ServerPlayer> here) {
		double best = Double.MAX_VALUE;
		for (ServerPlayer p : here) best = Math.min(best, p.position().distanceTo(goals.get(Math.max(0, stage))));
		return best;
	}

	// ===== 出す =====

	private void send(List<ServerPlayer> here) {
		Vec3 at = place(here);
		if (at == null) {
			misses++;
			nextSquadAt = age + 20;
			return;
		}
		misses = 0;
		Squad squad = waiting.poll();
		List<Vec3> spots = around(at, squad.size());
		int i = 0;
		if (squad.leader) units.add(new Unit(Guards.spawnLeader(level, spots.get(i++), List.of()), GuardKind.SENTRY, true, age));
		for (GuardKind kind : squad.kinds) {
			units.add(new Unit(Guards.spawn(level, spots.get(i++ % spots.size()), kind, List.of()), kind, false, age));
		}
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.6, at.z, 16, 1, 0.4, 1, 0.02);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.HOSTILE, 2f, 0.7f);
		if (squad.leader) {
			tell(here, "班長人形が現れた！", 2);
			for (ServerPlayer p : here) sound(p, SoundEvents.RAVAGER_ROAR, 0.6f);
		}
		nextSquadAt = age + SQUAD_GAP;
		lead(here);
	}

	/** 怪盗から 18〜45 ブロックの、誰からも見えない持ち場。目標の側を選ぶ。無ければ null。 */
	private Vec3 place(List<ServerPlayer> here) {
		boolean relaxed = misses >= 5;
		Vec3 goal = goals.get(Math.max(0, stage));
		Vec3 best = null;
		double bestScore = 0;
		for (Vec3 post : posts) {
			double dist = Double.MAX_VALUE, dy = 0;
			for (ServerPlayer p : here) {
				double d = p.position().distanceTo(post);
				if (d < dist) {
					dist = d;
					dy = post.y - p.getY();
				}
			}
			double score = SweepPlan.score(dist, dy, reached ? 0 : post.distanceTo(goal), false, relaxed);
			if (score < 0) continue;
			score += random.nextDouble() * 18;
			// 重い見通しの検査は、良い候補だけ
			if (score > bestScore && usable(post) && !seen(here, post)) {
				best = post;
				bestScore = score;
			}
		}
		if (best != null || misses < 12) return best;
		// どうしても無い（見通しのよい大広間だけの時など）。一番遠い持ち場から来る
		double far = SweepPlan.NEAR;
		for (Vec3 post : posts) {
			double d = Double.MAX_VALUE;
			for (ServerPlayer p : here) d = Math.min(d, p.position().distanceTo(post));
			if (d > far && d < 110 && usable(post)) {
				far = d;
				best = post;
			}
		}
		return best;
	}

	private boolean usable(Vec3 at) {
		return level.isLoaded(BlockPos.containing(at)) && level.noCollision(ROOM.makeBoundingBox(at).move(0, 0.05, 0))
			&& level.getFluidState(BlockPos.containing(at)).isEmpty();
	}

	/** 誰かの画面に入る向きで、壁に隠れていないか。 */
	private boolean seen(List<ServerPlayer> here, Vec3 at) {
		for (ServerPlayer p : here) {
			// 3人称なので、体の向きに関係なく近くは見えるものとして扱う
			Vec3 d = at.subtract(p.getEyePosition());
			if (d.length() > 26 && !SweepPlan.inFront(p.getYRot(), d.x, d.z)) continue;
			for (double h : new double[] {0.4, 1.8}) {
				if (level.clip(new ClipContext(p.getEyePosition(), at.add(0, h, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p))
					.getType() == HitResult.Type.MISS) return true;
			}
		}
		return false;
	}

	/** 持ち場の周りの、立てる場所。足りなければ同じ所に重ねる（押し合って散る）。 */
	private List<Vec3> around(Vec3 at, int count) {
		List<Vec3> out = new ArrayList<>();
		out.add(at);
		for (int r = 1; r <= 2 && out.size() < count; r++) {
			for (int i = 0; i < 8 && out.size() < count; i++) {
				double a = Math.PI * 2 * i / 8;
				Vec3 p = at.add(Math.cos(a) * r * 1.2, 0, Math.sin(a) * r * 1.2);
				// 床があり、持ち場から壁を挟まない所
				if (usable(p) && !level.noCollision(ROOM.makeBoundingBox(p).move(0, -0.6, 0))
					&& level.clip(new ClipContext(at.add(0, 0.8, 0), p.add(0, 0.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
						net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS) out.add(p);
			}
		}
		for (int i = 0; out.size() < Math.max(1, count); i++) out.add(out.get(i));
		return out;
	}

	// ===== 導く・助ける =====

	/** まだ見つけていない人形を、一番近い（隠れていない）怪盗のもとへ歩かせる。 */
	private void lead(List<ServerPlayer> here) {
		for (Unit u : units) {
			ServerPlayer near = null;
			double best = Double.MAX_VALUE;
			for (ServerPlayer p : here) {
				if (OutfitInit.hidden(p) || MoveInit.inSmoke(level, p.position())) continue;
				double d = p.distanceToSqr(u.guard);
				if (d < best) {
					best = d;
					near = p;
				}
			}
			if (near != null) u.guard.march(near.position());
			if (last()) u.guard.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
		}
	}

	/** 落ちた・埋まった・動けない・近づけない人形を、怪盗の近くの見えない所へ移す。 */
	private void rescue(List<ServerPlayer> here) {
		int moved = 0;
		for (Unit u : units) {
			GuardEntity g = u.guard;
			if (!g.isAlive()) continue;
			double dist = Double.MAX_VALUE;
			for (ServerPlayer p : here) dist = Math.min(dist, p.position().distanceTo(g.position()));
			if (g.position().distanceToSqr(u.last) > 2.25) {
				u.last = g.position();
				u.movedAt = age;
			}
			boolean fighting = g.fighting();
			if (fighting) u.movedAt = age;
			if (fighting || dist < u.nearest - 1 || dist < 14) {
				u.nearest = dist;
				u.closerAt = age;
			}
			u.buried = g.isInWall() ? u.buried + 1 : 0;
			boolean fallen = g.getY() < floor;
			boolean lost = lost(dist, age - u.closerAt, last());
			if (!fallen && u.buried < 3 && age - u.movedAt < STUCK_TICKS && !lost) continue;
			// 影ぬいなどで止められている間は動かさない
			if (OutfitInit.bound(g) || moved >= 2) continue;
			Vec3 to = place(here);
			if (to == null) {
				if (!fallen && u.buried < 3) continue;
				to = here.get(0).position();
				for (Vec3 post : posts) if (post.distanceTo(here.get(0).position()) > 10 && usable(post)) {
					to = post;
					break;
				}
			}
			g.relocate(to);
			u.settle(to, age);
			moved++;
		}
	}

	/** 近づけないまま時間がたったか。最後の数体は早めに。遠くへ置き去りにされた人形はすぐ。 */
	static boolean lost(double dist, int ticks, boolean last) {
		return dist > 14 && ticks >= (dist > 85 ? 5 * 20 : last ? 12 * 20 : LOST_TICKS);
	}
}
