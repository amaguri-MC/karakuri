package amaguri.karakuri.hideout;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.weapon.WeaponInit;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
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
