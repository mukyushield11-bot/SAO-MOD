package com.example.saomod.block;

import com.example.saomod.menu.GgoWorkbenchMenu;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * fix171: 総督府 equipment workbench （装備強化施設）. Placed in the
 * governor's-office hall and in city shop buildings; right-click
 * opens the enhancement / attachment UI (GgoWorkbenchMenu).
 * Enhancement costs credits, attachments swap freely.
 */
public class GgoWorkbenchBlock extends Block {

    private static final Component TITLE =
            Component.translatable("container.saomod.ggo_workbench");

    public GgoWorkbenchBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        // fix269: locked until シノン unlocks GGOカスタマイズ.
        if (!com.example.saomod.ggo.GgoCustomize.isUnlocked(player)) {
            player.displayClientMessage(Component.literal(
                    com.example.saomod.ggo.GgoCustomize
                            .LOCKED_MESSAGE), true);
            return InteractionResult.CONSUME;
        }
        MenuProvider provider = new SimpleMenuProvider(
                (containerId, inventory, p) -> new GgoWorkbenchMenu(
                        containerId, inventory,
                        ContainerLevelAccess.create(level, pos)),
                TITLE);
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, provider, buf -> {
                buf.writeBlockPos(pos);
                buf.writeBoolean(false); // fix188: placed facility
                buf.writeBoolean(false); // fix317: attachments unlocked
                buf.writeBoolean(false); // fix317: gun tab
            });
        } else {
            player.openMenu(provider);
        }
        return InteractionResult.CONSUME;
    }
}
