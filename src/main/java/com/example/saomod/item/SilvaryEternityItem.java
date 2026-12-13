package com.example.saomod.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeMod;

/**
 * シルヴァリー・エタニティ (神器シリーズ, fix40): one item, four forms
 * -- 剣 (default) / 刀 / レイピア / 杖 -- cycled with C (client ->
 * FormSwitchPacket -> {@link #cycleForm}; X also cycles except in
 * staff form). Form lives in stack NBT ({@link #TAG_FORM}), so it
 * syncs in multiplayer like any item tag and drives the
 * {@code saomod:form} model predicate (held model only; inventory
 * icon unchanged). No 武装完全支配術: right-click hold fires the
 * form's sword skill (バーチカルスクエア / 絶空 /
 * スター・スプラッシュ). 杖形態だけ X = 記憶解放術
 * 「ソードゴーレム召喚」 (fix244, 友好MOBとして召喚)。
 *
 * <p>Placeholder per-form stats (damage/speed deltas on the sword base,
 * entity-reach bonus, scythe sweep): tune after test play.
 */
public class SilvaryEternityItem extends AbilitySwordItem {

    public static final String TAG_FORM = "silvary_form";

    public enum Form {
        SWORD("剣", 0.0F, -2.4F, 0.0F),
        KATANA("刀", 2.0F, -2.0F, 0.5F),
        // fix41: 槍->レイピア, 鎌->杖 (held models temporarily reused).
        RAPIER("レイピア", -2.0F, -1.2F, 1.0F),
        STAFF("杖", -4.0F, -2.6F, 0.5F);

        public final String label;
        /** Attack-damage modifier delta vs the sword form. */
        public final float damageDelta;
        /** Attack-speed modifier (base 4.0 + this = hits/sec). */
        public final float speedModifier;
        /** Forge entity-reach bonus in blocks. */
        public final float reachBonus;

        Form(String label, float damageDelta, float speedModifier,
             float reachBonus) {
            this.label = label;
            this.damageDelta = damageDelta;
            this.speedModifier = speedModifier;
            this.reachBonus = reachBonus;
        }
    }

    private static final UUID REACH_UUID =
            UUID.fromString("8f3a1c2e-6b4d-4a7f-9e1b-2c5d8a0f4e61");
    public SilvaryEternityItem(Tier tier, int damage, float speed,
                               Properties properties) {
        super(tier, damage, speed, properties);
    }

    public static Form formOf(ItemStack stack) {
        int idx = stack.hasTag() ? stack.getTag().getInt(TAG_FORM) : 0;
        Form[] forms = Form.values();
        return forms[Math.floorMod(idx, forms.length)];
    }

    /** Reach bonus of a stack (0 unless it is this item); dual-wield
     *  server validation adds the better hand's bonus. */
    public static float reachBonusOf(ItemStack stack) {
        return stack.getItem() instanceof SilvaryEternityItem
                ? formOf(stack).reachBonus : 0.0F;
    }

    /** Server-side form cycle for the main-hand stack (form key). */
    public static void cycleForm(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SilvaryEternityItem)
                || player.isUsingItem()) {
            return;
        }
        Form next = Form.values()[(formOf(stack).ordinal() + 1)
                % Form.values().length];
        stack.getOrCreateTag().putInt(TAG_FORM, next.ordinal());
        // Force equipment/attribute re-sync so damage/speed/reach and
        // the held model update immediately in multiplayer.
        player.inventoryMenu.broadcastChanges();
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.8F, 1.2F + 0.15F * next.ordinal());
        player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2, player.getZ(),
                16, 0.35, 0.5, 0.35, 0.03);
        player.displayClientMessage(Component.literal(
                "シルヴァリー・エタニティ: " + next.label + "形態"), true);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(
            EquipmentSlot slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> base =
                super.getAttributeModifiers(slot, stack);
        if (slot != EquipmentSlot.MAINHAND) {
            return base;
        }
        Form form = formOf(stack);
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder =
                ImmutableMultimap.builder();
        base.forEach((attribute, modifier) -> {
            if (attribute != Attributes.ATTACK_DAMAGE
                    && attribute != Attributes.ATTACK_SPEED) {
                builder.put(attribute, modifier);
            }
        });
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Weapon modifier",
                getDamage() + form.damageDelta,
                AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                BASE_ATTACK_SPEED_UUID, "Weapon modifier",
                form.speedModifier, AttributeModifier.Operation.ADDITION));
        if (form.reachBonus > 0.0F) {
            builder.put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(
                    REACH_UUID, "Silvary form reach", form.reachBonus,
                    AttributeModifier.Operation.ADDITION));
        }
        return builder.build();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        Form form = formOf(stack);
        tooltip.add(Component.literal("形態: " + form.label
                        + "（Cキーで剣→刀→レイピア→杖）")
                .withStyle(ChatFormatting.AQUA));
        if (form == Form.STAFF) {
            tooltip.add(Component.literal(
                    "Xキー: 記憶解放術「ソードゴーレム召喚」（友好MOB）")
                    .withStyle(ChatFormatting.AQUA));
        }
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
