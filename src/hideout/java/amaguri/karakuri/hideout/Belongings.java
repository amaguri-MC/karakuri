package amaguri.karakuri.hideout;

import amaguri.karakuri.weapon.WeaponInit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 預かる持ち物と体の状態。slot は持ち物欄の番号（防具・オフハンドも含む）、-1 はカーソルや作業欄の品。 */
public record Belongings(List<Slotted> items, int selected, Experience xp, Vitals vitals) {
	public record Slotted(int slot, ItemStack stack) {
		static final Codec<Slotted> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("slot").forGetter(Slotted::slot),
			ItemStack.CODEC.fieldOf("stack").forGetter(Slotted::stack)
		).apply(i, Slotted::new));
	}

	public record Experience(int level, float progress, int total) {
		static final Codec<Experience> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("level").forGetter(Experience::level),
			Codec.FLOAT.fieldOf("progress").forGetter(Experience::progress),
			Codec.INT.fieldOf("total").forGetter(Experience::total)
		).apply(i, Experience::new));
	}

	public record Vitals(float health, float absorption, int food, float saturation, List<MobEffectInstance> effects) {
		static final Codec<Vitals> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.FLOAT.fieldOf("health").forGetter(Vitals::health),
			Codec.FLOAT.fieldOf("absorption").forGetter(Vitals::absorption),
			Codec.INT.fieldOf("food").forGetter(Vitals::food),
			Codec.FLOAT.fieldOf("saturation").forGetter(Vitals::saturation),
			MobEffectInstance.CODEC.listOf().fieldOf("effects").forGetter(Vitals::effects)
		).apply(i, Vitals::new));
	}

	public static final Codec<Belongings> CODEC = RecordCodecBuilder.create(i -> i.group(
		Slotted.CODEC.listOf().fieldOf("items").forGetter(Belongings::items),
		Codec.INT.fieldOf("selected").forGetter(Belongings::selected),
		Experience.CODEC.fieldOf("xp").forGetter(Belongings::xp),
		Vitals.CODEC.fieldOf("vitals").forGetter(Belongings::vitals)
	).apply(i, Belongings::new));

	private static boolean keep(ItemStack s) {
		return !s.isEmpty() && WeaponInit.of(s) == null;
	}

	/** カーソルと作業欄の品を取り出す（元は空になる）。武器は捨てる。 */
	public static List<ItemStack> takeLoose(Player p) {
		List<ItemStack> out = new ArrayList<>();
		Set<Container> grids = new LinkedHashSet<>();
		grids.add(p.inventoryMenu.getCraftSlots());
		for (Slot s : p.containerMenu.slots) if (s.container instanceof CraftingContainer) grids.add(s.container);
		for (AbstractContainerMenu menu : List.of(p.containerMenu, p.inventoryMenu)) {
			ItemStack carried = menu.getCarried();
			menu.setCarried(ItemStack.EMPTY);
			if (keep(carried)) out.add(carried);
		}
		for (Container grid : grids) {
			for (int i = 0; i < grid.getContainerSize(); i++) {
				ItemStack s = grid.getItem(i);
				if (s.isEmpty()) continue;
				// removeItem は完成品の欄も更新する（材料なしで完成品が残らない）
				ItemStack taken = grid.removeItem(i, s.getCount());
				if (keep(taken)) out.add(taken);
			}
		}
		return out;
	}

	/** 今の状態を写し取る（何も消さない）。loose は takeLoose で取り出した品。 */
	public static Belongings read(Player p, List<ItemStack> loose) {
		Inventory inv = p.getInventory();
		List<Slotted> items = new ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (keep(s)) items.add(new Slotted(i, s.copy()));
		}
		for (ItemStack s : loose) items.add(new Slotted(-1, s.copy()));
		List<MobEffectInstance> effects = new ArrayList<>();
		for (MobEffectInstance e : p.getActiveEffects()) effects.add(new MobEffectInstance(e));
		return new Belongings(items, inv.getSelectedSlot(),
			new Experience(p.experienceLevel, p.experienceProgress, p.totalExperience),
			new Vitals(p.getHealth(), p.getAbsorptionAmount(), p.getFoodData().getFoodLevel(),
				p.getFoodData().getSaturationLevel(), effects));
	}

	public static void clearItems(Player p) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) inv.setItem(i, ItemStack.EMPTY);
		p.inventoryMenu.broadcastChanges();
	}

	/**
	 * 持ち物を預かった通りに戻し、found（中で手に入れた品）を空きへ足す。
	 * 今の持ち物欄は上書きするので、呼ぶ側は先に found へ取り出しておく。入りきらなかった品を返す。
	 */
	public List<ItemStack> restoreItems(Player p, List<ItemStack> found) {
		Inventory inv = p.getInventory();
		clearItems(p);
		ArrayDeque<ItemStack> waiting = new ArrayDeque<>();
		for (Slotted s : items) {
			if (s.slot() >= 0 && s.slot() < inv.getContainerSize() && inv.getItem(s.slot()).isEmpty()) inv.setItem(s.slot(), s.stack().copy());
			else waiting.add(s.stack().copy());
		}
		waiting.addAll(found);
		for (int i = 0; i < Inventory.INVENTORY_SIZE && !waiting.isEmpty(); i++) {
			if (inv.getItem(i).isEmpty()) inv.setItem(i, waiting.poll());
		}
		inv.setSelectedSlot(Inventory.isHotbarSlot(selected) ? selected : 0);
		if (p instanceof ServerPlayer sp && sp.connection != null) sp.connection.send(new ClientboundSetHeldSlotPacket(inv.getSelectedSlot()));
		p.inventoryMenu.broadcastChanges();
		return new ArrayList<>(waiting);
	}

	public void restoreBody(Player p) {
		p.removeAllEffects();
		for (MobEffectInstance e : vitals.effects()) p.addEffect(new MobEffectInstance(e));
		p.setHealth(vitals.health());
		p.setAbsorptionAmount(vitals.absorption());
		p.getFoodData().setFoodLevel(vitals.food());
		p.getFoodData().setSaturation(vitals.saturation());
		setExperience(p, xp);
	}

	public static void setExperience(Player p, Experience xp) {
		p.experienceProgress = xp.progress();
		p.totalExperience = xp.total();
		p.experienceLevel = xp.level();
		// クライアントへ送り直させる
		if (p instanceof ServerPlayer sp) sp.setExperienceLevels(xp.level());
	}
}
