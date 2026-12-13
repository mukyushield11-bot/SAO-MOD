package com.example.saomod.item;

import com.example.saomod.aincrad.Aincrad;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * fix177: ナーヴギア.
 *
 * Right-click (air or a block) outside Aincrad to dive into the
 * highest unlocked Aincrad floor, mirroring the transfer gate.
 * While connected, sneak + right-click logs out back to the
 * overworld respawn point. The item is not consumed; a short
 * cooldown prevents the off hand from triggering a second dive /
 * logout in the same click when both hands hold one.
 */
public class NerveGearItem extends Item {

    public NerveGearItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                    InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            activate(serverPlayer, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            activate(serverPlayer, context.getItemInHand());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    private void activate(ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        if (player.isShiftKeyDown()) {
            if (Aincrad.isAincrad(player.level())) {
                Aincrad.returnToOverworld(player);
                finish(player);
            } else {
                player.sendSystemMessage(Component.literal(
                        "§bナーヴギア: 右クリックでアインクラッドへダイブ"));
                player.getCooldowns().addCooldown(this, 10);
            }
            return;
        }
        if (Aincrad.isAincrad(player.level())) {
            player.sendSystemMessage(Component.literal(
                    "§bナーヴギア接続中。スニーク+右クリックでログアウト"));
            player.getCooldowns().addCooldown(this, 10);
            return;
        }
        player.sendSystemMessage(Component.literal(
                "§b《リンク・スタート》"));
        if (Aincrad.teleportToFloor(player, Aincrad.unlocked(player))) {
            finish(player);
        }
    }

    private void finish(ServerPlayer player) {
        player.getCooldowns().addCooldown(this, 20);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.25F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                  List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.saomod.nerve_gear.dive")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.saomod.nerve_gear.logout")
                .withStyle(ChatFormatting.GRAY));
    }
}
