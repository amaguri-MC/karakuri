package amaguri.karakuri.fx;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.weapon.ShotPayload;
import amaguri.karakuri.weapon.StrikeRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** 打出・十尺・一筆・幕引きの見え方。墨の線、床から立つ木っ端、宙に浮く寸法、広がる幕。時刻は HitStop の時計（ミリ秒）。 */
public final class StrikeFx {
	private static final int MAX = 24;
	private static final int INK = 0x16131E, INK_EDGE = 0x3A3350;
	/** 幕の三色。 */
	private static final int[] CURTAIN = {0x2A2238, 0xD8743C, 0x3E7E74};

	/** 墨の線。cut は斬る時刻。 */
	private record Stroke(List<Vec3> points, long born, long cut, double width) {}

	/** 床の木っ端の輪。 */
	private record Shards(Vec3 at, double radius, long born, int color, int n) {}

	/** 宙に出る目盛り。 */
	private record Scale(Vec3 from, Vec3 to, Vec3 right, long born, int life) {}

	/** 広がる幕。 */
	private record Curtain(Vec3 at, double radius, double height, long born, int life) {}

	private static final Deque<Stroke> STROKES = new ArrayDeque<>();
	private static final Deque<Shards> SHARDS = new ArrayDeque<>();
	private static final Deque<Scale> SCALES = new ArrayDeque<>();
	private static final Deque<Curtain> CURTAINS = new ArrayDeque<>();

	/** 本人の熱と拍。時刻は gameTime。 */
	private static int heat, beat, period;
	private static long heatAt, beatAt;
	private static boolean ticked = true;

	private StrikeFx() {}

	private static long time() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? 0 : mc.level.getGameTime();
	}

	/** 打出の熱（0〜6）。冷めていれば 0。 */
	public static int heat() {
		return time() - heatAt > StrikeRules.HEAT_KEEP ? 0 : heat;
	}

	/** 幕引きの拍の数（0〜4）。 */
	public static int beats() {
		return time() - beatAt > period + StrikeRules.BEAT_LATE ? 0 : beat;
	}

	/** 次の拍までの残り tick（過ぎたら負）。拍が続いていなければ NaN。 */
	public static double untilBeat(float partial) {
		double since = time() - beatAt + partial;
		return period <= 0 || since < 0 || since > period + StrikeRules.BEAT_LATE ? Double.NaN : period - since;
	}

	static void clear() {
		STROKES.clear();
		SHARDS.clear();
		SCALES.clear();
		CURTAINS.clear();
		heat = beat = period = 0;
	}

	/** 新しい4種の知らせなら描いて true。 */
	static boolean accept(ShotPayload s, Weapon w, boolean own, int color) {
		if (w.ordinal() < Weapon.UCHIDE.ordinal() || s.kind() == ShotPayload.TRACER || s.kind() == ShotPayload.BLAST) return false;
		Vec3 front = s.to().multiply(1, 0, 1);
		front = front.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : front.normalize();
		Vec3 right = new Vec3(-front.z, 0, front.x);
		if (s.kind() == ShotPayload.TAKEDOWN) {
			takedown(s, w, front, right, color);
			return true;
		}
		boolean heavy = s.kind() == ShotPayload.HEAVY, air = s.kind() == ShotPayload.AIR;
		int stage = StrikeRules.stage(s.arg()), level = StrikeRules.level(s.arg());
		switch (w) {
			case UCHIDE -> mallets(s, own, heavy, air, stage, level, front, right, color);
			case JUSSHAKU -> ruler(s, heavy, air, stage, level, front, right, color);
			case HITOFUDE -> {
				List<Vec3> line = StrikeRules.ink(s.kind(), stage, s.from(), s.to(), s.reach());
				long now = HitStop.now();
				Effects.push(STROKES, new Stroke(line, now, now + StrikeRules.inkDelay(s.kind()) * 50L, heavy ? 0.36 : 0.29), MAX);
				Effects.chips(line.get(line.size() - 1), 6, INK);
			}
			default -> clappers(s, own, heavy, level, front, color);
		}
		if (own) Shake.add(heavy || air ? 1.5f : stage >= 3 ? 0.6f : 0.2f);
		return true;
	}

	private static void mallets(ShotPayload s, boolean own, boolean heavy, boolean air, int stage, int level, Vec3 front, Vec3 right, int color) {
		int hot = blend(color, 0xFF5A28, level / (double) StrikeRules.HEAT_MAX);
		Vec3 up = new Vec3(0, 1, 0);
		double far = s.reach();
		boolean jackpot = s.kind() == ShotPayload.COMBO && stage >= 3 && level >= StrikeRules.HEAT_MAX;
		if (heavy || air || stage >= 3) {
			// 二本を並べて縦に落とす
			for (int side = -1; side <= 1; side += 2) {
				Vec3 f = front.add(right.scale(0.2 * side)).normalize();
				Effects.arc(s.entity(), 1.1, f, up, 0.9 * far, 2.5 * far, Math.toRadians(120), Math.toRadians(-60), hot, 80, 240);
			}
		} else {
			double side = stage == 2 ? -1 : 1;
			Vec3 v = right.scale(0.55 * side).add(up.scale(0.83)).normalize();
			Effects.arc(s.entity(), 1.1, front, v, 0.9 * far, 2.3 * far, Math.toRadians(95), Math.toRadians(-55), hot, 60, 190);
		}
		Vec3 at = s.from().add(front.scale(1.8));
		if (heavy || jackpot || air) {
			double r = (heavy ? StrikeRules.SLAM_HEAVY_RADIUS : StrikeRules.SLAM_RADIUS) * far;
			Effects.push(SHARDS, new Shards(at.add(0, 0.02, 0), r, HitStop.now(), 0x9A6B3C, heavy ? 16 : 11), MAX);
			Effects.push(SHARDS, new Shards(at.add(0, 0.02, 0), r * 0.55, HitStop.now() + 35, 0xE8B84C, heavy ? 9 : 6), MAX);
			Effects.flash(at.add(0, 0.3, 0), heavy ? 1.1f : 0.8f, 0xFFD070, 130);
			Effects.sparks(at.add(0, 0.2, 0), 16, 0.4, 0xFFD070);
		} else {
			Effects.flash(at.add(0, 1.1, 0).add(right.scale(stage == 2 ? -0.3 : 0.3)), 0.2f + 0.05f * level, hot, 80);
		}
		if (own) {
			heat = heavy ? 0 : Math.min(StrikeRules.HEAT_MAX, level + 1);
			heatAt = time();
		}
	}

	private static void ruler(ShotPayload s, boolean heavy, boolean air, int stage, int level, Vec3 front, Vec3 right, int color) {
		if (air || s.kind() == ShotPayload.COMBO && stage == 2) {
			double reach = (air ? 4.5 : 5) * s.reach(), half = air ? Math.PI : Math.toRadians(60);
			Effects.arc(s.entity(), air ? 1.6 : 1.1, front, right.scale(air ? 1 : -1), reach * 0.8, reach, -half, half, color, 120, 260);
			Effects.arc(s.entity(), air ? 1.6 : 1.1, front, right.scale(air ? 1 : -1), reach * 0.45, reach * 0.5, -half, half, 0xFFFFFF, 120, 220);
			return;
		}
		Vec3 aim = s.to().normalize(), from = s.from().add(0, 1.35, 0).add(front.scale(0.9)).add(right.scale(0.3));
		Vec3 to = s.from().add(0, 1.5, 0).add(aim.scale(Math.max(1.5, level * s.reach())));
		Effects.push(SCALES, new Scale(from, to, right, HitStop.now(), heavy ? 520 : 300), MAX);
		Effects.flash(to, heavy ? 0.4f : 0.26f, 0xFFF0C0, 90);
		// ためは、かぎが戻る筋
		if (heavy) Effects.streak(to, from, 0.05f, color, 420);
	}

	private static void clappers(ShotPayload s, boolean own, boolean heavy, int level, Vec3 front, int color) {
		Vec3 at = s.from().add(front.scale(0.8)).add(0, 1.3, 0);
		Effects.flash(at, 0.3f + 0.1f * level, 0xFFF0D0, 90);
		// 打った面から上下へ走る二筋
		for (int i = -1; i <= 1; i += 2) Effects.streak(at.add(0, 0.1 * i, 0), at.add(0, (0.7 + 0.15 * level) * i, 0), 0.03f, color, 140);
		double echo = StrikeRules.echo(heavy, level) * s.reach();
		if (echo > 0) {
			Effects.push(CURTAINS, new Curtain(s.from(), echo, heavy ? 2.4 : 0.7 + 0.25 * level, HitStop.now(), heavy ? 620 : 420), MAX);
		} else {
			Effects.arc(s.entity(), 1.2, front, new Vec3(-front.z, 0, front.x), 1.4 * s.reach(), 2.6 * s.reach(), -0.7, 0.7, color, 70, 180);
		}
		if (own) {
			beat = heavy ? 0 : level;
			period = StrikeRules.period(s.arg());
			beatAt = time();
			ticked = false;
		}
	}

	/** 不意打ち。from は人形の胸、arg は 0=触れた 1=止め 2=途中の一打ち。 */
	private static void takedown(ShotPayload s, Weapon w, Vec3 front, Vec3 right, int color) {
		Vec3 at = s.from();
		boolean end = s.arg() == 1;
		long now = HitStop.now();
		switch (w) {
			case UCHIDE -> {
				Vec3 top = at.add(0, end ? -0.2 : 0.7, 0);
				Effects.flash(top, end ? 0.6f : 0.3f, color, 100);
				Effects.sparks(top, end ? 14 : 6, 0.25, color);
				if (end) Effects.push(SHARDS, new Shards(at.add(0, -0.75, 0), 1.1, now, 0x9A6B3C, 8), MAX);
			}
			case JUSSHAKU -> {
				if (end) {
					Effects.chips(at.add(0, -0.7, 0).subtract(front.scale(0.8)), 10, 0xC8A878);
					Effects.push(SHARDS, new Shards(at.add(0, -0.75, 0).subtract(front.scale(0.8)), 0.8, now, 0xC8A878, 7), MAX);
				} else {
					// あごの下へ掛かる寸法
					Vec3 chin = at.add(0, 0.42, 0);
					Effects.push(SCALES, new Scale(chin.subtract(right.scale(0.8)), chin.add(right.scale(0.8)), front, now, 380), MAX);
					Effects.sparks(chin, 5, 0.15, color);
				}
			}
			case HITOFUDE -> {
				Vec3 back = at.subtract(front.scale(0.42));
				if (end) {
					Effects.chips(back, 12, INK);
				} else {
					List<Vec3> line = new java.util.ArrayList<>();
					for (int i = 0; i <= 10; i++) {
						double k = i / 10.0;
						line.add(back.add(right.scale(0.07 * Math.sin(k * 5))).add(0, 0.85 - 1.55 * k, 0));
					}
					Effects.push(STROKES, new Stroke(line, now, now + 500, 0.12), MAX);
				}
			}
			default -> Effects.push(CURTAINS, new Curtain(at.add(0, -0.75, 0), end ? 1.5 : 0.9, end ? 1.6 : 0.5, now, end ? 520 : 300), MAX);
		}
	}

	static void tick() {
		long now = HitStop.now();
		STROKES.removeIf(s -> now > s.cut + 260);
		SHARDS.removeIf(s -> now - s.born > 640);
		SCALES.removeIf(s -> now - s.born > s.life);
		CURTAINS.removeIf(s -> now - s.born > s.life);
		// 拍の来た瞬間に、本人だけに小さく鳴らす
		if (!ticked && period > 0 && time() - beatAt >= period) {
			ticked = true;
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && amaguri.karakuri.weapon.WeaponInit.of(mc.player.getMainHandItem()) == Weapon.MAKUHIKI) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.7f, 0.25f));
			}
		}
	}

	// ===== 描画 =====

	private static int alpha(int color, double a) {
		return color & 0xFFFFFF | (int) (255 * Math.max(0, Math.min(1, a))) << 24;
	}

	private static int blend(int a, int b, double k) {
		int out = 0;
		for (int i = 0; i <= 16; i += 8) out |= (int) ((a >> i & 255) + ((b >> i & 255) - (a >> i & 255)) * k) << i;
		return out;
	}

	private static double noise(int n) {
		double v = Math.sin(n * 127.1 + 11.7) * 43758.5453;
		return v - Math.floor(v);
	}

	static void render(LevelRenderContext context, Vec3 cam) {
		long now = HitStop.now();
		if (!STROKES.isEmpty() || !SHARDS.isEmpty() || !SCALES.isEmpty() || !CURTAINS.isEmpty()) {
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(), (pose, vc) -> {
				for (Stroke s : STROKES) ink(pose, vc, s, cam, now);
				for (Shards s : SHARDS) shards(pose, vc, s, cam, now);
				for (Scale s : SCALES) scale(pose, vc, s, cam, now);
				for (Curtain c : CURTAINS) curtain(pose, vc, c, cam, now);
			});
		}
		if (!STROKES.isEmpty()) {
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, vc) -> {
				for (Stroke s : STROKES) gleam(pose, vc, s, cam, now);
			});
		}
	}

	/** 筆の太り。入りは丸く、まん中で痩せ、終わりは払って消える。 */
	private static double brush(double k) {
		double in = Math.min(1, k * 7), out = Math.min(1, (1 - k) * 3.2);
		return Math.sqrt(in) * out * (0.82 + 0.3 * Math.cos(k * 6.5));
	}

	/** 線の i 番目の点での、線に直角でカメラを向いた幅の向き。 */
	private static Vec3 across(List<Vec3> p, int i, Vec3 cam) {
		Vec3 along = p.get(Math.min(p.size() - 1, i + 1)).subtract(p.get(Math.max(0, i - 1)));
		Vec3 side = along.cross(p.get(i).subtract(cam));
		return side.lengthSqr() < 1.0e-8 ? new Vec3(0, 1, 0) : side.normalize();
	}

	private static void ink(PoseStack.Pose pose, VertexConsumer vc, Stroke s, Vec3 cam, long now) {
		int n = s.points.size() - 1;
		double drawn = Math.min(1, (now - s.born) / 130.0), gone = Math.max(0, (now - s.cut) / 260.0), wait = Math.min(1, (now - s.born) / (double) (s.cut - s.born));
		// 斬れた後は上下二枚に割れて離れる
		for (int half = gone > 0 ? -1 : 0; half <= (gone > 0 ? 1 : 0); half += 2) {
			Vec3 pa = null, pb = null;
			int pc = 0;
			for (int i = 0; i <= n; i++) {
				double k = i / (double) n;
				if (k > drawn) break;
				Vec3 at = s.points.get(i), side = across(s.points, i, cam);
				// 墨のにじみで縁をでこぼこに、待つ間は少しずつ張りつめて細る
				double w = s.width * brush(k) * (1 - 0.25 * wait) * (1 + 0.35 * (noise(i * 3 + n) - 0.5));
				double drip = 0.05 * wait * noise(i * 7);
				Vec3 mid = at.subtract(cam).add(0, -drip, 0);
				Vec3 a = mid.add(side.scale(half < 0 ? -0.02 : w)), b = mid.subtract(side.scale(half > 0 ? -0.02 : w));
				if (half != 0) {
					Vec3 off = side.scale(half * 0.28 * gone);
					a = a.add(off);
					b = b.add(off);
				}
				int c = alpha(i % 3 == 0 ? INK_EDGE : INK, 0.96 * (1 - gone));
				if (pa != null) Effects.quad(pose, vc, pa, a, b, pb, pc, c, c, pc);
				pa = a;
				pb = b;
				pc = c;
			}
		}
		// 線から落ちる墨のしずく
		if (gone <= 0) for (int i = 1; i < n; i += 3) {
			if (i / (double) n > drawn) break;
			double t = (now - s.born) / 700.0 * (0.6 + noise(i)), fall = t * t * 0.5;
			Effects.diamond(pose, vc, s.points.get(i).add(0, -s.width * 0.6 - fall, 0).subtract(cam), 0.035 * (1 - Math.min(1, t)) + 0.012, alpha(INK, 1 - t * 0.7));
		}
	}

	/** 斬れる瞬間、線の芯を朱い光が走り抜ける。待つ間も先触れの光が集まる。 */
	private static void gleam(PoseStack.Pose pose, VertexConsumer vc, Stroke s, Vec3 cam, long now) {
		int n = s.points.size() - 1;
		double until = (s.cut - now) / 160.0, after = (now - s.cut) / 200.0;
		if (until > 1 || after > 1) return;
		boolean cut = after >= 0;
		Vec3 pa = null, pb = null;
		int pc = 0;
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n, run = cut ? Math.max(0, 1 - Math.abs(k - after * 1.5) * 2.2) : 0;
			double w = s.width * (cut ? 0.55 * (1 - after) + 0.5 * run : 0.12) * Math.max(0.25, brush(k));
			Vec3 at = s.points.get(i).subtract(cam), side = across(s.points, i, cam);
			Vec3 a = at.add(side.scale(w)), b = at.subtract(side.scale(w));
			int c = cut ? alpha(blend(0xFF4030, 0xFFFFFF, run), (1 - after) * (0.6 + 0.4 * run)) : alpha(0xFF6040, 0.5 * (1 - until));
			if (pa != null) Effects.quad(pose, vc, pa, a, b, pb, pc, c, c, pc);
			pa = a;
			pb = b;
			pc = c;
		}
	}

	/** 床板がはね上がって沈む、とがった木っ端の輪。 */
	private static void shards(PoseStack.Pose pose, VertexConsumer vc, Shards s, Vec3 cam, long now) {
		double t = (now - s.born) / 600.0;
		if (t < 0 || t >= 1) return;
		double rise = t < 0.18 ? Math.sin(t / 0.18 * Math.PI / 2) : 1 - Math.pow((t - 0.18) / 0.82, 1.6);
		for (int i = 0; i < s.n; i++) {
			double a = Math.PI * 2 * (i + 0.4 * noise(i + s.n)) / s.n, r = s.radius * (0.7 + 0.3 * noise(i * 5 + 1)), h = s.radius * (0.18 + 0.14 * noise(i * 9 + 2)) * rise, w = s.radius * 0.11;
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-out.z, 0, out.x);
			Vec3 foot = s.at.add(out.scale(r)).subtract(cam), tip = foot.add(out.scale(h * 0.55)).add(0, h, 0);
			Vec3 l = foot.add(side.scale(w)), m = foot.subtract(side.scale(w)), in = foot.subtract(out.scale(w * 0.8));
			double fade = t > 0.75 ? (1 - t) * 4 : 1;
			int lit = alpha(blend(s.color, 0xFFFFFF, 0.22), fade), mid = alpha(s.color, fade), dark = alpha(blend(s.color, 0, 0.4), fade);
			Effects.quad(pose, vc, l, tip, tip, in, mid, lit, lit, mid);
			Effects.quad(pose, vc, in, tip, tip, m, lit, lit, lit, lit);
			Effects.quad(pose, vc, l, m, tip, tip, dark, dark, mid, mid);
		}
	}

	/** 突いた長さぶんの目盛りが宙に残る。1ブロックごとに長い線。 */
	private static void scale(PoseStack.Pose pose, VertexConsumer vc, Scale s, Vec3 cam, long now) {
		double t = (now - s.born) / (double) s.life, len = s.to.distanceTo(s.from);
		if (t >= 1 || len < 0.1) return;
		Vec3 dir = s.to.subtract(s.from).scale(1 / len), up = s.right.cross(dir).normalize();
		if (up.y < 0) up = up.scale(-1);
		double out = Math.min(1, t * 6) * len, fade = 1 - t * t;
		Vec3 a = s.from.subtract(cam), b = a.add(dir.scale(out)), h = up.scale(0.03);
		int line = alpha(0xE8D098, 0.9 * fade), tick = alpha(0x4A3224, 0.9 * fade), red = alpha(0xD04A34, fade);
		Effects.quad(pose, vc, a.add(h), b.add(h), b.subtract(h), a.subtract(h), line, line, line, line);
		for (int i = 0; i * 0.25 <= out; i++) {
			boolean big = i % 4 == 0;
			Vec3 at = a.add(dir.scale(i * 0.25)), top = up.scale((big ? 0.42 : 0.18) * Math.min(1, t * 8)), w = dir.scale(big ? 0.03 : 0.016);
			int c = big ? red : tick;
			Effects.quad(pose, vc, at.subtract(w), at.add(w), at.add(w).add(top), at.subtract(w).add(top), c, c, c, c);
		}
		// 両端の止め
		for (Vec3 e : new Vec3[] {a, b}) {
			Vec3 w = dir.scale(0.02), top = up.scale(0.2);
			Effects.quad(pose, vc, e.subtract(w).subtract(top), e.add(w).subtract(top), e.add(w).add(top), e.subtract(w).add(top), red, red, red, red);
		}
	}

	/** 三色の幕が輪になって広がり、裾をひるがえしながら落ちる。 */
	private static void curtain(PoseStack.Pose pose, VertexConsumer vc, Curtain c, Vec3 cam, long now) {
		double t = (now - c.born) / (double) c.life;
		if (t < 0 || t >= 1) return;
		double r = 0.5 + (c.radius - 0.5) * (1 - (1 - t) * (1 - t) * (1 - t)), h = c.height * Math.sin(Math.min(1, t * 3) * Math.PI / 2) * (1 - t * t), fade = 0.85 * (1 - t * t);
		int n = 48;
		Vec3 pt = null, pf = null;
		for (int i = 0; i <= n; i++) {
			double a = Math.PI * 2 * i / n, wave = 0.09 * c.radius / 4 * Math.sin(a * 12 + t * 9);
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			Vec3 foot = c.at.add(out.scale(r + wave)).add(0, 0.04, 0).subtract(cam);
			Vec3 top = c.at.add(out.scale(r * 0.94)).add(0, 0.04 + h, 0).subtract(cam);
			if (pt != null) {
				int color = CURTAIN[(i - 1) / 2 % 3], hi = alpha(blend(color, 0xFFFFFF, 0.12 + 0.1 * Math.sin(a * 12)), fade * 0.55), lo = alpha(color, fade);
				Effects.quad(pose, vc, pt, top, foot, pf, hi, hi, lo, lo);
				// 裾の金の縁
				Vec3 lift = new Vec3(0, Math.min(0.06, h * 0.1), 0);
				int gold = alpha(0xF2C860, fade);
				Effects.quad(pose, vc, pf.add(lift), foot.add(lift), foot, pf, gold, gold, gold, gold);
			}
			pt = top;
			pf = foot;
		}
	}
}
