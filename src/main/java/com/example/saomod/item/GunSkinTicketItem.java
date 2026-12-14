package com.example.saomod.item;

import com.example.saomod.ggo.GunSkin;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix359: 銃スキン ticket, dropped by the 武装集団 camp gunmen
 * (medium rate). One item type; the skin it carries lives in NBT
 * ({@link #TAG_SKIN} = {@link GunSkin} ordinal, never DEFAULT).
 * Hold a gun in the offhand and right-click the ticket to apply
 * that skin to the gun (consumes the ticket). The same skins can
 * also be picked freely in the Customize screen (fix355); the
 * ticket is the field-drop way to get one on a gun right away.
 */
public class GunSkinTicketItem extends Item {

    public static final String TAG_SKIN = "skin";

    public GunSkinTicketItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(GunSkin skin) {
        ItemStack stack = new ItemStack(
                com.example.saomod.ModItems.GUN_SKIN_TICKET.get());
        stack.getOrCreateTag().putInt(TAG_SKIN,
                skin == GunSkin.DEFAULT ? GunSkin.CAMO.ordinal()
                        : skin.ordinal());
        return stack;
    }

    public static GunSkin skinOf(ItemStack stack) {
        if (!stack.hasTag()) {
            return GunSkin.CAMO;
        }
        int i = stack.getTag().getInt(TAG_SKIN);
        return i > 0 && i < GunSkin.values().length
                ? GunSkin.values()[i] : GunSkin.CAMO;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("銃スキン：" + skinOf(stack).label);
    }

    @Override
    public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.literal(
                        "オフハンドに銃を持って右クリックで適用")
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level,
                                                  Player player,
                                                  InteractionHand hand) {
        ItemStack ticket = player.getItemInHand(hand);
        ItemStack gun = player.getItemInHand(
                hand == InteractionHand.MAIN_HAND
                        ? InteractionHand.OFF_HAND
                        : InteractionHand.MAIN_HAND);
        GunSkin skin = skinOf(ticket);
        if (level.isClientSide) {
            return InteractionResultHolder.success(ticket);
        }
        if (!GunSkin.apply(gun, skin.ordinal())) {
            player.displayClientMessage(Component.literal(
                    "オフハンドに銃を持って使う（光剣は対象外）"),
                    true);
            return InteractionResultHolder.fail(ticket);
        }
        if (!player.getAbilities().instabuild) {
            ticket.shrink(1);
        }
        level.playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.6F, 1.4F);
        player.displayClientMessage(Component.literal(
                "銃にスキン「" + skin.label + "」を適用した"), true);
        return InteractionResultHolder.consume(ticket);
    }
}
