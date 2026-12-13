package com.example.saomod.block;

import com.example.saomod.menu.LisbethAnvilMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * Lisbeth's anvil. fix131: opens the dedicated processing UI
 * (left material + right material = result, hammer slot below)
 * instead of the vanilla anvil rename/repair UI. The block pos is
 * sent to the client so the menu can validate distance/block.
 */
public class LisbethAnvilBlock extends AnvilBlock {
    private static final Component TITLE = Component.translatable("container.saomod.lisbeth_anvil");

    public LisbethAnvilBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        MenuProvider provider = new SimpleMenuProvider(
                (containerId, inventory, p) -> new LisbethAnvilMenu(containerId, inventory,
                        ContainerLevelAccess.create(level, pos)),
                TITLE);
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, provider, pos);
        } else {
            player.openMenu(provider);
        }
        return InteractionResult.CONSUME;
    }
}
