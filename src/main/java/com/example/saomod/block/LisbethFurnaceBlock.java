package com.example.saomod.block;

import com.example.saomod.menu.LisbethFurnaceMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * fix133 リズベットの炉: melt an item down into its materials.
 * Right-click opens the dedicated UI (item + fuel -> materials);
 * the block pos is sent to the client so the menu can validate
 * distance/block, same as Lisbeth's anvil (fix131).
 */
public class LisbethFurnaceBlock extends HorizontalDirectionalBlock {
    // fix489: false = アインクラッドの炉 (existing id),
    // true = リズベットの炉 (separate item, pink-line UI).
    private final boolean lisbethVariant;

    public LisbethFurnaceBlock(Properties properties,
                               boolean lisbethVariant) {
        super(properties);
        this.lisbethVariant = lisbethVariant;
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH));
    }

    public boolean isLisbethVariant() {
        return lisbethVariant;
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        MenuProvider provider = new SimpleMenuProvider(
                (containerId, inventory, p) -> new LisbethFurnaceMenu(
                        containerId, inventory,
                        ContainerLevelAccess.create(level, pos),
                        lisbethVariant),
                Component.translatable(lisbethVariant
                        ? "container.saomod.lisbeth_forge_furnace"
                        : "container.saomod.lisbeth_furnace"));
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, provider, pos);
        } else {
            player.openMenu(provider);
        }
        return InteractionResult.CONSUME;
    }
}
