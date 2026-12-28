package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** 打出・十尺・一筆・幕引きの計算。 */
public class StrikeTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void heat(GameTestHelper h) {
		int base = Weapon.UCHIDE.interval, max = StrikeRules.HEAT_MAX;
		check(h, StrikeRules.heatInterval(base, 0) == 8 && StrikeRules.heatInterval(base, max) == 6, "熱で速く");
		check(h, StrikeRules.heatPower(MeleeRules.Move.COMBO, 0) == 1 && StrikeRules.heatPower(MeleeRules.Move.COMBO, max) > 1.2f, "熱で重く");
		check(h, !StrikeRules.jackpot(MeleeRules.Move.COMBO, 3, max - 1) && StrikeRules.jackpot(MeleeRules.Move.COMBO, 3, max), "大当たり");
		h.succeed();
	}

	@GameTest
	public void beat(GameTestHelper h) {
		int period = StrikeRules.beatPeriod(Weapon.MAKUHIKI.interval);
		check(h, period == 16, "拍は16tick");
		check(h, StrikeRules.beat(0, 12, period) == 0 && StrikeRules.beat(2, 16, period) == 3 && StrikeRules.beat(2, 20, period) == 0, "連打と遅れは最初から");
		check(h, StrikeRules.beat(4, 14, period) == 4 && StrikeRules.beat(0, 19, period) == 1, "拍の幅と上限");
		check(h, StrikeRules.beatPeriod(4) - StrikeRules.BEAT_EARLY > 0, "速くしても成り立つ");
		check(h, StrikeRules.echo(false, 0) == 0 && StrikeRules.echo(false, 4) > StrikeRules.echo(false, 1), "響きが広がる");
		check(h, StrikeRules.beatPower(MeleeRules.Move.COMBO, 4) >= 1.9f, "4拍目は盾を崩す");
		int arg = StrikeRules.pack(3, 4, 16);
		check(h, StrikeRules.stage(arg) == 3 && StrikeRules.level(arg) == 4 && StrikeRules.period(arg) == 16, "演出の値");
		h.succeed();
	}

	@GameTest
	public void ink(GameTestHelper h) {
		Vec3 aim = new Vec3(0, 0, 1);
		for (int kind : new int[] {ShotPayload.COMBO, ShotPayload.HEAVY, ShotPayload.AIR, ShotPayload.SLIDE}) {
			for (int stage = 1; stage <= 3; stage++) {
				List<Vec3> line = StrikeRules.ink(kind, stage, Vec3.ZERO, aim);
				check(h, line.size() > 8 && line.stream().allMatch(v -> v.y > -0.1 && v.y < 3.3 && v.length() < 5.5), "線の範囲 " + kind);
			}
		}
		Vec3 first = StrikeRules.ink(ShotPayload.COMBO, 1, Vec3.ZERO, aim).get(0);
		check(h, first.x < 0 && first.y > 1.5, "払いは右上から");
		h.succeed();
	}

	@GameTest
	public void reach(GameTestHelper h) {
		check(h, StrikeRules.reach(ShotPayload.COMBO) == 7 && StrikeRules.reach(ShotPayload.HEAVY) == 10, "十尺");
		check(h, StrikeRules.haul(2) == 0 && StrikeRules.haul(9) > 1.5 && StrikeRules.haul(50) <= 1.9, "手繰り");
		h.succeed();
	}
}
