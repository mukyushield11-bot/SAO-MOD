package com.example.saomod.item;

import com.example.saomod.ModItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Red Rose Sword: temporary form of the Blue Rose Sword; reverts after
 * 30 minutes. fix309: no art / memory release / sword skill -- attack
 * 24, and holding it in the main hand keeps 心意 (Incarnation) at
 * gauge 100% / tier 3 for as long as it is held.
 */
public class RedRoseSwordItem extends AbilitySwordItem {
    public static final String TAG_REVERT_TIME = "sao_revert_time";
    public static final long DURATION_TICKS = 30L * 60L * 20L; // 30 minutes

    public RedRoseSwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal(
                "能力なし／メインハンドに持つと常時心意（段階3）"));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide || !(entity instanceof Player player)) {
            return;
        }
        long revertTime = stack.hasTag() ? stack.getTag().getLong(TAG_REVERT_TIME) : 0L;
        if (revertTime > 0 && level.getGameTime() >= revertTime) {
            ItemStack blue = new ItemStack(ModItems.BLUE_ROSE_SWORD.get());
            if (stack.hasTag()) {
                blue.setTag(stack.getTag().copy());
                blue.getTag().remove(TAG_REVERT_TIME);
            }
            BlueRoseSwordItem.setCounter(blue, 0.0F);
            blue.setDamageValue(stack.getDamageValue());
            // inventoryTick slot is the inventory index for player inventories.
            if (slot >= 0 && slot < player.getInventory().getContainerSize()
                    && player.getInventory().getItem(slot) == stack) {
                player.getInventory().setItem(slot, blue);
            }
        }
    }
}
