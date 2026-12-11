package com.example.saomod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Lisbeth's anvil: behaves like a vanilla anvil (rename / repair UI).
 * Dedicated processing recipes are handled in ModEvents via AnvilUpdateEvent,
 * gated on the player standing near this block.
 * The block is added to the minecraft:anvil block tag so AnvilMenu.stillValid passes.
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
                (containerId, inventory, p) -> new AnvilMenu(containerId, inventory,
                        ContainerLevelAccess.create(level, pos)),
                TITLE);
        player.openMenu(provider);
        return InteractionResult.CONSUME;
    }
}
