package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.item.HammerItem;
import com.example.saomod.menu.LisbethAnvilMenu;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * Lisbeth's anvil. fix131: dedicated processing UI (left item +
 * right material = result) instead of the vanilla anvil
 * rename/repair UI.
 *
 * <p>fix342 forging presentation: the item + material live on
 * the anvil itself (LisbethAnvilBlockEntity) and are drawn on
 * top of it. Right-clicking with an item in hand places 1 of it
 * on the anvil; empty hand opens the UI (same two slots);
 * sneak + right-click takes the placed items back. Right-click
 * with a hammer in hand plays the forging motion -- 3 hammer
 * strikes on the anvil -- and then the craft succeeds and the
 * result pops out (see the block entity). Taking the result
 * straight out of the UI is gone; the UI result is a preview.
 */
public class LisbethAnvilBlock extends AnvilBlock implements EntityBlock {
    // fix489: false = アインクラッドの鍛冶台 (existing id),
    // true = リズベットの鍛冶台 (separate item, pink-line UI).
    private final boolean lisbethVariant;

    public LisbethAnvilBlock(Properties properties,
                             boolean lisbethVariant) {
        super(properties);
        this.lisbethVariant = lisbethVariant;
    }

    public boolean isLisbethVariant() {
        return lisbethVariant;
    }

    private Component title() {
        return Component.translatable(lisbethVariant
                ? "container.saomod.lisbeth_forge_table"
                : "container.saomod.lisbeth_anvil");
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LisbethAnvilBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide
                || type != ModBlockEntities.LISBETH_ANVIL.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> LisbethAnvilBlockEntity.tick(
                lvl, pos, st, (LisbethAnvilBlockEntity) be);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos,
                         BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos)
                        instanceof LisbethAnvilBlockEntity anvil) {
            Containers.dropContents(level, pos, anvil);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos)
                instanceof LisbethAnvilBlockEntity anvil)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // Hammer in hand: the forging motion. Also honour an
        // offhand hammer when both slots are already filled, so
        // a material in the main hand does not block the strike.
        InteractionHand hammerHand = null;
        if (held.getItem() instanceof HammerItem) {
            hammerHand = hand;
        } else if (hand == InteractionHand.MAIN_HAND
                && anvil.emptySlot() < 0
                && player.getOffhandItem().getItem() instanceof HammerItem) {
            hammerHand = InteractionHand.OFF_HAND;
        }
        if (hammerHand != null) {
            if (anvil.isForging()) {
                player.displayClientMessage(
                        Component.literal("作成中…"), true);
            } else if (anvil.hasRecipe()
                    && !LisbethAnvilMenu.canForge(serverPlayer,
                            anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                            anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT))) {
                // fix372: 鍛冶（制作）スキルが足りない加工は
                // 叩けず、必要な段階を案内する（消費なし）。
                level.playSound(null, pos, SoundEvents.ANVIL_USE,
                        SoundSource.BLOCKS, 0.4F, 0.6F);
                int required = LisbethAnvilMenu.requiredStage(
                        anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                        anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT))
                        .orElse(0);
                player.displayClientMessage(Component.literal(
                        "鍛冶スキル不足："
                                + SkillTree.craftStageName(required)
                                + "が必要（現在："
                                + SkillTree.craftStageName(
                                        SkillTree.craftStage(player))
                                + "）"), true);
            } else if (anvil.hasRecipe()) {
                anvil.startForging(serverPlayer, hammerHand);
            } else if (anvil.hasEnhancePair()) {
                // fix487: weapon + 強化結晶 -- 3 strikes, then
                // the success roll (crystal consumed either way).
                anvil.startForging(serverPlayer, hammerHand,
                        LisbethAnvilBlockEntity.ForgeMode.ENHANCE);
            } else if (anvil.enhanceState()
                    != LisbethAnvilMenu.EnhanceState.NONE) {
                level.playSound(null, pos, SoundEvents.ANVIL_USE,
                        SoundSource.BLOCKS, 0.4F, 0.6F);
                player.displayClientMessage(Component.literal(
                        switch (anvil.enhanceState()) {
                            case FORBIDDEN ->
                                    "神器／銃は強化できない";
                            case MAXED -> "すでに+100（上限）";
                            default ->
                                    "このアイテムは強化できない";
                        }), true);
            } else {
                level.playSound(null, pos, SoundEvents.ANVIL_USE,
                        SoundSource.BLOCKS, 0.4F, 0.6F);
                player.displayClientMessage(Component.literal(
                        anvil.isEmpty()
                                ? "アイテムと素材を鍛冶台に置いて"
                                : "この組み合わせでは作れない"), true);
            }
            return InteractionResult.CONSUME;
        }

        if (anvil.isForging()) {
            player.displayClientMessage(
                    Component.literal("作成中…"), true);
            return InteractionResult.CONSUME;
        }

        // Sneak + right-click: take the placed items back.
        if (player.isShiftKeyDown() && !anvil.isEmpty()) {
            for (int slot = 0; slot < anvil.getContainerSize(); slot++) {
                ItemStack stack = anvil.removeItemNoUpdate(slot);
                if (!stack.isEmpty()
                        && !player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
            }
            anvil.setChanged();
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP,
                    SoundSource.BLOCKS, 0.6F, 1.0F);
            return InteractionResult.CONSUME;
        }

        // Item in hand: place 1 of it on top of the anvil.
        int empty = anvil.emptySlot();
        if (!held.isEmpty() && empty >= 0 && !player.isShiftKeyDown()) {
            ItemStack placed = held.copyWithCount(1);
            anvil.setItem(empty, placed);
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.ANVIL_PLACE,
                    SoundSource.BLOCKS, 0.35F, 1.5F);
            String placedMessage;
            if (anvil.hasEnhancePair()) {
                placedMessage = "ハンマーで右クリックして強化（成功率"
                        + LisbethAnvilMenu.enhanceChancePercent(
                                serverPlayer,
                                anvil.getItem(
                                        LisbethAnvilBlockEntity
                                                .SLOT_LEFT),
                                anvil.getItem(
                                        LisbethAnvilBlockEntity
                                                .SLOT_RIGHT))
                        + "%、失敗でも結晶は消える）";
            } else if (anvil.enhanceState()
                    != LisbethAnvilMenu.EnhanceState.NONE) {
                placedMessage = switch (anvil.enhanceState()) {
                    case FORBIDDEN -> "神器／銃は強化できない";
                    case MAXED -> "すでに+100（上限）";
                    default -> "このアイテムは強化できない";
                };
            } else if (anvil.hasRecipe()) {
                // fix372: 置いた時点で必要段階と可否を知らせる。
                int required = LisbethAnvilMenu.requiredStage(
                        anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                        anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT))
                        .orElse(0);
                placedMessage = LisbethAnvilMenu.canForge(serverPlayer,
                        anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                        anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT))
                        ? "ハンマーで右クリックして叩く（3回で作成）"
                        : "この加工には"
                                + SkillTree.craftStageName(required)
                                + "が必要";
            } else {
                placedMessage = empty == LisbethAnvilBlockEntity.SLOT_LEFT
                        ? "素材も置いて" : "アイテムと素材を置いた";
            }
            player.displayClientMessage(
                    Component.literal(placedMessage), true);
            return InteractionResult.CONSUME;
        }

        // Empty hand (or both slots filled): the dedicated UI.
        MenuProvider provider = new SimpleMenuProvider(
                (containerId, inventory, p) -> new LisbethAnvilMenu(
                        containerId, inventory, anvil),
                title());
        NetworkHooks.openScreen(serverPlayer, provider, pos);
        return InteractionResult.CONSUME;
    }
}
