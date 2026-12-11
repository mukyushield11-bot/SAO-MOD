package com.example.saomod.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Stackable consumable throwing weapon （石ころ / 投擲用ピック /
 * スローイングダガー / 一番安い投げナイフ / スパイン・オブ・シュマルゴア /
 * 漆黒のスローイングダガー）: right-click throws instantly and consumes one
 * from the stack in survival; the thrown weapon can be recovered (sticks
 * into blocks for walk-over pickup, drops as an item after an entity hit).
 * No durability, so it can stack to 64; melee use is possible but weak and
 * does not consume the item. See {@link ThrowingWeaponItem}.
 */
public class ConsumableThrowingWeaponItem extends Item implements ThrowingWeaponItem {

    private final ThrowStats stats;
    private final Multimap<Attribute, AttributeModifier> meleeModifiers;

    /**
     * @param meleeDamageBonus added to the base 1.0 attack damage in melee
     * @param attackSpeed      attack speed modifier (e.g. -1.4 = 2.6/s)
     */
    public ConsumableThrowingWeaponItem(Properties properties, ThrowStats stats,
                                        float meleeDamageBonus, float attackSpeed) {
        super(properties.stacksTo(64));
        this.stats = stats;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Weapon modifier",
                meleeDamageBonus, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                BASE_ATTACK_SPEED_UUID, "Weapon modifier",
                attackSpeed, AttributeModifier.Operation.ADDITION));
        this.meleeModifiers = builder.build();
    }

    @Override
    public ThrowStats throwStats() {
        return stats;
    }

    @Override
    public Item asItem() {
        return this;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? meleeModifiers : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        return throwUse(level, player, hand);
    }
}
