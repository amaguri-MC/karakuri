package amaguri.karakuri.hideout;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** 担当: hideout のゲームテスト。 */
public class HideoutTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	/** 床がつながっていて、全設備と練習人形の前まで歩いて行ける。 */
	@GameTest
	public void shipIsWalkable(GameTestHelper h) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> q = new ArrayDeque<>();
		q.add(new int[] {HideoutPlan.SPAWN.x(), HideoutPlan.SPAWN.z()});
		seen.add(key(HideoutPlan.SPAWN.x(), HideoutPlan.SPAWN.z()));
		check(h, stand(HideoutPlan.SPAWN.x(), HideoutPlan.SPAWN.z()), "出現位置に立てない");
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		while (!q.isEmpty()) {
			int[] c = q.poll();
			check(h, c[0] > HideoutPlan.MIN_X && c[0] < HideoutPlan.MAX_X && c[1] > HideoutPlan.MIN_Z && c[1] < HideoutPlan.MAX_Z, "外へ出られる");
			for (int[] d : dirs) {
				int x = c[0] + d[0], z = c[1] + d[1];
				if (stand(x, z) && seen.add(key(x, z))) q.add(new int[] {x, z});
			}
		}
		for (HideoutPlan.Facility f : HideoutPlan.Facility.values()) {
			boolean reach = false;
			for (int x = -8; x <= 8; x++) for (int z = 0; z <= 44; z++) {
				if (HideoutPlan.facilityAt(x, 1, z) != f) continue;
				check(h, HideoutPlan.get(x, 1, z) != HideoutPlan.Mat.AIR, "設備の場所が空 " + f);
				for (int[] d : dirs) reach |= seen.contains(key(x + d[0], z + d[1]));
			}
			check(h, reach, "歩いて行けない " + f);
		}
		for (HideoutPlan.Seat s : HideoutPlan.SEATS) check(h, seen.contains(key(s.x(), s.z() + 2)), "操り座敷に行けない");
		for (HideoutPlan.Spot s : HideoutPlan.DUMMIES) check(h, seen.contains(key(s.x(), s.z())), "人形の場所に行けない");
		h.succeed();
	}

	private static boolean stand(int x, int z) {
		return !HideoutPlan.get(x, 0, z).passable() && HideoutPlan.get(x, 1, z).passable() && HideoutPlan.get(x, 2, z).passable();
	}

	private static long key(int x, int z) {
		return (long) x << 32 | (z & 0xffffffffL);
	}

	/** 預かる→保存形式→読み戻す→返す で完全に一致し、拾った物は増えも減りもせず、武器は残らない。 */
	@GameTest
	public void stashRoundTrip(GameTestHelper h) {
		Player p = h.makeMockPlayer(GameType.SURVIVAL);
		Inventory inv = p.getInventory();
		ItemStack named = new ItemStack(Items.DIAMOND, 37);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("大事な石"));
		inv.setItem(0, named.copy());
		inv.setItem(17, new ItemStack(Items.EMERALD, 64));
		// 39=頭の防具、40=オフハンド
		inv.setItem(39, new ItemStack(Items.IRON_HELMET));
		inv.setItem(Inventory.SLOT_OFFHAND, new ItemStack(Items.SHIELD));
		p.inventoryMenu.setCarried(new ItemStack(Items.APPLE, 3));
		Belongings.setExperience(p, new Belongings.Experience(12, 0.5f, 345));
		p.setHealth(7f);
		p.getFoodData().setFoodLevel(9);
		p.getFoodData().setSaturation(2f);
		p.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 1));

		List<ItemStack> loose = Belongings.takeLoose(p);
		Belongings saved = Belongings.read(p, loose);
		var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		var tag = Belongings.CODEC.encodeStart(ops, saved).result().orElseThrow();
		Belongings loaded = Belongings.CODEC.parse(ops, tag).result().orElseThrow();

		Belongings.clearItems(p);
		for (int i = 0; i < inv.getContainerSize(); i++) check(h, inv.getItem(i).isEmpty(), "消し残し " + i);
		p.removeAllEffects();
		p.setHealth(20f);
		Belongings.setExperience(p, new Belongings.Experience(0, 0f, 0));
		inv.setItem(1, new ItemStack(WeaponInit.item(Weapon.SAMIDARE)));

		List<ItemStack> left = loaded.restoreItems(p, List.of(new ItemStack(Items.STICK, 5)));
		loaded.restoreBody(p);
		check(h, left.isEmpty(), "あふれた");
		check(h, ItemStack.matches(inv.getItem(0), named), "名前つきの品");
		check(h, inv.getItem(17).is(Items.EMERALD) && inv.getItem(17).getCount() == 64, "中の品");
		check(h, inv.getItem(39).is(Items.IRON_HELMET) && inv.getItem(Inventory.SLOT_OFFHAND).is(Items.SHIELD), "防具・オフハンド");
		int total = 0, apples = 0, sticks = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			total += s.getCount();
			if (s.is(Items.APPLE)) apples += s.getCount();
			if (s.is(Items.STICK)) sticks += s.getCount();
			check(h, WeaponInit.of(s) == null, "武器が残った");
		}
		check(h, apples == 3 && sticks == 5 && total == 37 + 64 + 1 + 1 + 3 + 5, "個数 " + total);
		check(h, p.experienceLevel == 12 && p.experienceProgress == 0.5f && p.totalExperience == 345, "経験値");
		check(h, p.getHealth() == 7f && p.getFoodData().getFoodLevel() == 9 && p.getFoodData().getSaturationLevel() == 2f, "体力・満腹");
		MobEffectInstance e = p.getEffect(MobEffects.SPEED);
		check(h, e != null && e.getAmplifier() == 1 && e.getDuration() == 600, "効果");
		h.succeed();
	}

	/** 椅子は3脚まで・先着順・抜けたら空き、4人目は空くのを待つ。 */
	@GameTest
	public void seatsAreAssignedInOrder(GameTestHelper h) {
		UUID a = new UUID(0, 1), b = new UUID(0, 2), c = new UUID(0, 3), d = new UUID(0, 4);
		List<UUID> queue = new ArrayList<>();
		UUID[] seats = new UUID[HideoutPlan.SEATS.size()];
		Operators.assign(queue, seats, List.of(a, b, c, d));
		check(h, a.equals(seats[0]) && b.equals(seats[1]) && c.equals(seats[2]), "先着3人でない");
		Operators.assign(queue, seats, List.of(d, c, a));
		check(h, a.equals(seats[0]) && d.equals(seats[1]) && c.equals(seats[2]), "空席に4人目が座らない");
		Operators.assign(queue, seats, List.of(a, b, c, d));
		check(h, d.equals(seats[1]) && queue.size() == 4, "入り直した人が割り込んだ");
		Operators.assign(queue, seats, List.of());
		check(h, seats[0] == null && seats[1] == null && seats[2] == null && queue.isEmpty(), "空席にならない");
		h.succeed();
	}

	/** 椅子の前まで歩いて行け、どの椅子のマスも番号が引ける。 */
	@GameTest
	public void seatsAreFound(GameTestHelper h) {
		for (int i = 0; i < HideoutPlan.SEATS.size(); i++) {
			HideoutPlan.Seat s = HideoutPlan.SEATS.get(i);
			check(h, HideoutPlan.seatAt(s.x(), s.z()) == i && HideoutPlan.seatAt(s.x(), s.z() + 1) == i, "椅子の番号 " + i);
			check(h, HideoutPlan.get(s.x(), 1, s.z()) == HideoutPlan.Mat.CHAIR_NORTH, "椅子がない " + i);
			check(h, stand(s.x(), s.z() + 1) && stand(s.x(), s.z() + 2), "椅子の前に立てない " + i);
		}
		h.succeed();
	}

	/** 扉は閉じれば隙間なく、開けば板が全部壁の中へ引っ込み、通れるようになった時点で人の通り道に板がない。 */
	@GameTest
	public void gateLeavesFit(GameTestHelper h) {
		for (double x = -1.95; x < 3; x += 0.1)
			for (double y = 1.05; y < 6; y += 0.1) {
				boolean covered = false;
				for (GatePlan.Part p : GatePlan.PARTS) covered |= p.leaf() && p.skin() != GatePlan.Skin.GEAR
					&& Math.abs(x - p.x()) <= p.w() / 2 + 0.011 && Math.abs(y - p.y()) <= p.h() / 2 + 0.011;
				check(h, covered, "閉じた扉に隙間 " + x + "," + y);
			}
		for (GatePlan.Part p : GatePlan.PARTS) {
			if (!p.leaf()) continue;
			check(h, !hits(p, GatePlan.LENGTH, -2, 1, 3, 6), "開いた扉に板が残る " + p);
			check(h, !hits(p, GatePlan.PASS, -0.6, 1, 1.6, 3), "通り道に板が残る " + p);
			double x = p.x() + p.dx(GatePlan.LENGTH), y = p.y() + p.dy(GatePlan.LENGTH);
			double hh = p.skin() == GatePlan.Skin.GEAR ? p.w() : p.h() / 2;
			for (double px : new double[] {x - p.w() / 2, x + p.w() / 2})
				for (double py : new double[] {y - hh, y + hh})
					check(h, !HideoutPlan.get((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(p.z())).passable(), "壁からはみ出す " + p);
		}
		h.succeed();
	}

	private static boolean hits(GatePlan.Part p, int at, double x1, double y1, double x2, double y2) {
		double x = p.x() + p.dx(at), y = p.y() + p.dy(at), w = p.skin() == GatePlan.Skin.GEAR ? p.w() : p.w() / 2, t = p.skin() == GatePlan.Skin.GEAR ? p.w() : p.h() / 2;
		return x + w > x1 && x - w < x2 && y + t > y1 && y - t < y2;
	}

	/** 近づくと1〜1.5秒で開き、中に立ち止まる間は閉じず、離れると閉じ、内からも開く。 */
	@GameTest
	public void gateOpensAndCloses(GameTestHelper h) {
		check(h, GatePlan.LENGTH >= 20 && GatePlan.LENGTH <= 30, "開く長さ");
		int[] s = {0, 0};
		run(s, 8.5, 60);
		check(h, s[0] == 0 && GatePlan.solid(s[0]), "遠くの人で開いた");
		// 表・裏のどちらに立っても開く。扉に体をつけていても開く
		for (double z : new double[] {2.5, -1.7, -4.3, -7.5}) {
			s[0] = s[1] = 0;
			run(s, z, GatePlan.LENGTH);
			check(h, s[0] == GatePlan.LENGTH && !GatePlan.solid(s[0]), "開かない z=" + z);
		}
		run(s, -3, 400);
		check(h, !GatePlan.solid(s[0]), "人がいるのに閉じた");
		run(s, 8.5, GatePlan.HOLD + GatePlan.LENGTH);
		check(h, s[0] == 0, "閉じない");
		// 閉じかけに飛び込んでも、体が入っている間は一度もふさがらない
		for (int late = 1; late <= GatePlan.HOLD + GatePlan.LENGTH; late++) {
			s[0] = GatePlan.LENGTH;
			s[1] = GatePlan.HOLD;
			run(s, 8.5, late);
			for (int i = 0; i < 60; i++) {
				run(s, -3, 1);
				check(h, !GatePlan.solid(s[0]), "はさまれた " + late);
			}
		}
		h.succeed();
	}

	/** s = {開き具合, 残り}。(0.5, 1, z) に立つ人がいるまま ticks 進める。 */
	private static void run(int[] s, double z, int ticks) {
		for (int i = 0; i < ticks; i++) {
			boolean in = GatePlan.inside(0.2, 1, z - 0.3, 0.8, 2.8, z + 0.3);
			s[1] = GatePlan.hold(s[1], in || GatePlan.near(0.5, 1, z, false), GatePlan.near(0.5, 1, z, true));
			s[0] = GatePlan.step(s[0], s[1], in);
		}
	}

	/** 当たりのブロックは開口部だけに置かれ、開けると残らない。 */
	@GameTest
	public void gateWallLeavesNothing(GameTestHelper h) {
		BlockPos base = h.absolutePos(new BlockPos(3, 1, 5));
		for (boolean solid : new boolean[] {true, true, false}) {
			Gate.wall(h.getLevel(), base, solid);
			int found = 0;
			for (BlockPos p : BlockPos.betweenClosed(base.offset(-3, 0, -5), base.offset(3, 6, -2)))
				if (h.getLevel().getBlockState(p).is(Blocks.BARRIER)) found++;
			check(h, found == (solid ? 50 : 0), "見えない壁の数 " + found);
		}
		h.succeed();
	}

	/** 部屋の真ん中には何も置かず、歩ける。 */
	@GameTest
	public void vaultCenterIsOpen(GameTestHelper h) {
		for (int x = -3; x <= 3; x++) for (int z = -8; z <= -5; z++) check(h, stand(x, z), "中央がふさがっている " + x + "," + z);
		h.succeed();
	}

	/** 持ち物が満杯でも、あふれた分は消えずに返ってくる。 */
	@GameTest
	public void overflowIsReturned(GameTestHelper h) {
		Player p = h.makeMockPlayer(GameType.SURVIVAL);
		Inventory inv = p.getInventory();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) inv.setItem(i, new ItemStack(Items.DIRT, 64));
		Belongings saved = Belongings.read(p, List.of());
		List<ItemStack> left = saved.restoreItems(p, List.of(new ItemStack(Items.STICK, 2)));
		check(h, left.size() == 1 && left.get(0).is(Items.STICK) && left.get(0).getCount() == 2, "あふれた品が消えた");
		h.succeed();
	}
}
