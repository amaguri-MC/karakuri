package amaguri.karakuri.boss;

import amaguri.karakuri.Stage;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 親方のテスト。避けられるかの確かめは BossChecks。 */
public class BossTests {
	private static void check(boolean ok, String what) {
		if (!ok) throw new IllegalStateException(what);
	}

	@GameTest
	public void rules(GameTestHelper h) {
		BossChecks.all();
		h.succeed();
	}

	private static BossEntity spawn(GameTestHelper h, Stage s, int players) {
		Vec3 at = h.absoluteVec(new Vec3(2.5, 2, 2.5));
		return (BossEntity) BossInit.spawn(h.getLevel(), s, at, new AABB(at, at).inflate(6), players);
	}

	/** 3体とも体力どおりに出て、眠っている間は傷つかない。片付けた後に手下も残らない。 */
	@GameTest
	public void sleeps(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		for (Stage s : Stage.values()) {
			BossEntity b = spawn(h, s, 2);
			check(b.bossKind().stage == s && b.isBoss() && b.isAlive(), "種類 " + s);
			check(Math.abs(b.getHealth() - BossRules.health(2)) < 1 && Math.abs(b.getBbHeight() - b.bossKind().height) < 0.01, "体力と大きさ " + s);
			b.hurtServer(level, level.damageSources().explosion(null, null), 100);
			check(b.getHealth() == b.lifeMax() && b.state() == BossEntity.SLEEP, "眠っている間は無傷");
			b.discard();
		}
		check(BossInit.TYPE.isAllowedInPeaceful() && !BossInit.TYPE.canSerialize(), "ピースフル・保存しない");
		h.succeed();
	}

	/** 登場を見る人がいなければすぐ戦い始め、体力は段階の境で止まって変化が始まる。 */
	@GameTest(maxTicks = 60)
	public void phases(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BossEntity b = spawn(h, Stage.FOUNDRY, 1);
		BossInit.intro(b, List.of());
		check(BossInit.awake(b), "起きる");
		h.runAfterDelay(16, () -> {
			try {
				check(b.state() == BossEntity.WALK, "戦い始め " + b.state());
				b.hurtServer(level, level.damageSources().explosion(null, null), 100000);
				check(b.isAlive() && b.phase() == 1 && b.state() == BossEntity.SHIFT, "段階変化");
				check(Math.abs(b.getHealth() - b.lifeMax() * 0.66) < 2, "境で止まる " + b.getHealth());
				float before = b.getHealth();
				b.hurtServer(level, level.damageSources().explosion(null, null), 50);
				check(b.getHealth() == before, "変化の間は無傷");
				BossEntity again = (BossEntity) BossInit.again(b);
				check(again.getHealth() == before && again.phase() == 1, "出し直し");
				again.discard();
			} finally {
				b.discard();
			}
			h.succeed();
		});
	}
}
