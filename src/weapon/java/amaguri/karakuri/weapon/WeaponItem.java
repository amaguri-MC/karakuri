package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** からくり武器のアイテム。攻撃は引き金の通信で行い、ブロックは壊さない。 */
final class WeaponItem extends Item {
	final Weapon weapon;

	WeaponItem(Item.Properties props, Weapon weapon) {
		super(props);
		this.weapon = weapon;
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.literal(weapon.jaName);
	}

	@Override
	public boolean canDestroyBlock(ItemStack stack, BlockState state, Level level, BlockPos pos, LivingEntity user) {
		return false;
	}
}
