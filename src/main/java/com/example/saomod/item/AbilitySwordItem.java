package com.example.saomod.item;

import com.example.saomod.WeaponCategories;
import com.example.saomod.equipment.EquipmentData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Sword whose right-click hold charges its ソードスキル (SAOP / base
 * weapons) or 武装完全支配術 (concept weapons). See {@link ChargeAbilityItem}.
 */
public class AbilitySwordItem extends SwordItem implements ChargeAbilityItem {

    public AbilitySwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        return chargeUse(level, player, hand);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        chargeReleaseUsing(stack, level, entity, timeLeft);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        chargeOnUseTick(level, entity, stack, remainingTicks);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return CHARGE_USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return chargeUseAnimation();
    }

    /** fix487: "エリュシデータ +37" -- plus suffix in the name
     *  (神器 read plus 0, so their names never change). */
    @Override
    public Component getName(ItemStack stack) {
        return EquipmentData.withPlusName(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        Component plus = EquipmentData.plusTooltipLine(stack);
        if (plus != null) {
            tooltip.add(plus);
        }
        // fix95: ユニークアイテム category line (gold).
        if (WeaponCategories.isUniqueItem(stack)) {
            tooltip.add(WeaponCategories.uniqueItemLine());
        }
        // fix273: 大剣枠は両手剣 (オフハンド不可・装備中オフハンド無効).
        if (WeaponCategories.isGreatsword(stack)) {
            tooltip.add(WeaponCategories.greatswordLine());
        }
        // fix429: Radius は片手剣だがオフハンド・二刀流不可.
        if (WeaponCategories.isMainHandOnly(stack)) {
            tooltip.add(WeaponCategories.mainHandOnlyLine());
        }
        // fix378: ギルティソーンは剣。説明欄に製作者を表示.
        if ("item.saomod.guilty_thorn".equals(stack.getItem()
                .getDescriptionId())) {
            tooltip.add(Component.literal("製作者：グリセルダ"));
        }
    }
}
