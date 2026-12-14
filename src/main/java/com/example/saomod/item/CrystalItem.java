package com.example.saomod.item;

import com.example.saomod.aincrad.Aincrad;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * fix367: SAOの結晶アイテム3種（色違いの角柱＋銀の装飾）。
 * 転移結晶（青）／回復結晶（桃）／解毒結晶（緑）。
 * 右クリックで1個消費（クリエイティブは消費なし）。
 * 効果が無い状態（HP満タン・毒なし）では消費しない。
 */
public class CrystalItem extends Item {

    public enum Kind { TRANSFER, HEALING, ANTIDOTE }

    private final Kind kind;

    public CrystalItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            return activate(serverPlayer, stack)
                    ? InteractionResultHolder.consume(stack)
                    : InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            return activate(serverPlayer, context.getItemInHand())
                    ? InteractionResult.CONSUME
                    : InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    private boolean activate(ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) {
            return false;
        }
        boolean done = switch (kind) {
            case TRANSFER -> transfer(player);
            case HEALING -> heal(player);
            case ANTIDOTE -> antidote(player);
        };
        if (!done) {
            return false;
        }
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        player.getCooldowns().addCooldown(this, 20);
        return true;
    }

    /** 転移結晶: アインクラッドでは現在層の転移門へ、
     *  それ以外ではリスポーン地点へ転移する。 */
    private boolean transfer(ServerPlayer player) {
        sparkle(player, ParticleTypes.END_ROD);
        boolean moved;
        if (Aincrad.isAincrad(player.level())) {
            moved = Aincrad.returnToGate(player);
        } else {
            ServerLevel overworld = player.server.overworld();
            BlockPos spawn = player.getRespawnPosition();
            if (spawn == null
                    || !Level.OVERWORLD.equals(player.getRespawnDimension())) {
                spawn = overworld.getSharedSpawnPos();
            }
            player.teleportTo(overworld, spawn.getX() + 0.5,
                    spawn.getY() + 1.0, spawn.getZ() + 0.5,
                    player.getYRot(), 0.0F);
            player.displayClientMessage(Component.literal(
                    "§b転移結晶でリスポーン地点へ転移した"), true);
            moved = true;
        }
        if (moved) {
            sparkle(player, ParticleTypes.END_ROD);
            chime(player, 1.25F);
        }
        return moved;
    }

    /** 回復結晶: HP全回復（満タンでは消費しない）。 */
    private boolean heal(ServerPlayer player) {
        if (player.getHealth() >= player.getMaxHealth()) {
            player.displayClientMessage(Component.literal(
                    "§dHPは満タンだ"), true);
            return false;
        }
        player.heal(player.getMaxHealth());
        sparkle(player, ParticleTypes.HEART);
        chime(player, 1.5F);
        player.displayClientMessage(Component.literal(
                "§d回復結晶でHPが全回復した"), true);
        return true;
    }

    /** 解毒結晶: 毒と衰弱を解除（どちらも無ければ消費しない）。 */
    private boolean antidote(ServerPlayer player) {
        boolean poison = player.hasEffect(MobEffects.POISON);
        boolean wither = player.hasEffect(MobEffects.WITHER);
        if (!poison && !wither) {
            player.displayClientMessage(Component.literal(
                    "§a毒を受けていない"), true);
            return false;
        }
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WITHER);
        sparkle(player, ParticleTypes.HAPPY_VILLAGER);
        chime(player, 1.4F);
        player.displayClientMessage(Component.literal(
                "§a解毒結晶で毒が消えた"), true);
        return true;
    }

    private void sparkle(ServerPlayer player,
                         net.minecraft.core.particles.ParticleOptions type) {
        player.serverLevel().sendParticles(type,
                player.getX(), player.getY() + 1.0, player.getZ(),
                40, 0.4, 0.7, 0.4, 0.05);
    }

    private void chime(ServerPlayer player, float pitch) {
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.9F, pitch);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        String key = switch (kind) {
            case TRANSFER -> "tooltip.saomod.transfer_crystal";
            case HEALING -> "tooltip.saomod.healing_crystal";
            case ANTIDOTE -> "tooltip.saomod.antidote_crystal";
        };
        ChatFormatting color = switch (kind) {
            case TRANSFER -> ChatFormatting.AQUA;
            case HEALING -> ChatFormatting.LIGHT_PURPLE;
            case ANTIDOTE -> ChatFormatting.GREEN;
        };
        tooltip.add(Component.translatable(key).withStyle(color));
    }
}
