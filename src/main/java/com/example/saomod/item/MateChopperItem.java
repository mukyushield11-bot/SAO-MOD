package com.example.saomod.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix115: メイトチョッパー. Starts at attack 3 wreathed in a black aura
 * (see AbilityManager.tickMateChopperAura). Cutting people -- players
 * and human mobs (villagers, illagers, witches) -- feeds it: each hit
 * +1 growth point, each kill +15. Every 30 points raises attack by 1,
 * up to 10, and the held blade visibly grows (saomod:growth predicate,
 * 0-7). Dedicated sword skill ラピッドバイト (SaopSkills) instead of
 * the dagger ケイナイン.
 */
public class MateChopperItem extends AbilitySwordItem {

    public static final String POINTS_TAG = "saomod_mate_points";
    public static final String KILLS_TAG = "saomod_mate_kills";
    public static final int BASE_ATTACK = 3;
    public static final int MAX_ATTACK = 10;
    public static final int POINTS_PER_ATTACK = 30;
    public static final int HIT_POINTS = 1;
    public static final int KILL_POINTS = 15;
    public static final int MAX_POINTS =
            (MAX_ATTACK - BASE_ATTACK) * POINTS_PER_ATTACK;

    public MateChopperItem(Tier tier, Properties properties) {
        // damage 2 + tier 0 + base 1 = attack 3 before growth.
        super(tier, BASE_ATTACK - 1, -1.2F, properties);
    }

    public static int pointsOf(ItemStack stack) {
        return stack.hasTag() ? Math.min(MAX_POINTS,
                Math.max(0, stack.getTag().getInt(POINTS_TAG))) : 0;
    }

    public static int killsOf(ItemStack stack) {
        return stack.hasTag() ? Math.max(0, stack.getTag().getInt(KILLS_TAG)) : 0;
    }

    /** Current attack power, 3 (fresh) to 10 (fully grown). */
    public static int attackOf(ItemStack stack) {
        return Math.min(MAX_ATTACK,
                BASE_ATTACK + pointsOf(stack) / POINTS_PER_ATTACK);
    }

    /** Growth stage 0-7 for the held-model predicate (blade size). */
    public static int growthOf(ItemStack stack) {
        return attackOf(stack) - BASE_ATTACK;
    }

    /** 人: players and human mobs. */
    public static boolean isHuman(LivingEntity e) {
        return e instanceof Player || e instanceof AbstractVillager
                || e instanceof AbstractIllager || e instanceof Witch;
    }

    /**
     * Add growth points; returns true if attack power went up.
     * Caller is responsible for the level-up feedback.
     */
    public static boolean addPoints(ItemStack stack, int points, boolean kill) {
        int before = attackOf(stack);
        int total = Math.min(MAX_POINTS, pointsOf(stack) + points);
        stack.getOrCreateTag().putInt(POINTS_TAG, total);
        if (kill) {
            stack.getOrCreateTag().putInt(KILLS_TAG, killsOf(stack) + 1);
        }
        return attackOf(stack) > before;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(
            EquipmentSlot slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> base =
                super.getAttributeModifiers(slot, stack);
        if (slot != EquipmentSlot.MAINHAND) {
            return base;
        }
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder =
                ImmutableMultimap.builder();
        base.forEach((attribute, modifier) -> {
            if (attribute != Attributes.ATTACK_DAMAGE) {
                builder.put(attribute, modifier);
            }
        });
        // Modifier is added on top of the player's base 1 attack.
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Weapon modifier",
                attackOf(stack) - 1, AttributeModifier.Operation.ADDITION));
        return builder.build();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        int attack = attackOf(stack);
        tooltip.add(Component.literal("ソードスキル「ラピッドバイト」")
                .withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal("黒いオーラを纏う。人を斬るほど強くなる")
                .withStyle(ChatFormatting.DARK_GRAY));
        if (attack >= MAX_ATTACK) {
            tooltip.add(Component.literal("攻撃力 " + attack + "（上限）／殺害 "
                    + killsOf(stack)).withStyle(ChatFormatting.RED));
        } else {
            int into = pointsOf(stack) % POINTS_PER_ATTACK;
            tooltip.add(Component.literal("攻撃力 " + attack + " / " + MAX_ATTACK
                    + "（次の強化まで " + into + "/" + POINTS_PER_ATTACK
                    + "、殺害 " + killsOf(stack) + "）")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
