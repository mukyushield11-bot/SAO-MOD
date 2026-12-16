package com.example.saomod.block;

import com.example.saomod.currency.ColManager;
import com.example.saomod.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix490: 総督府・両替機. Fixed installation beside the Glocken
 * merchants (retrofitted by ColManager.onPlayerTick into
 * already-generated cities; unbreakable in survival, no recipe).
 * Right-click opens the exchange screen; the conversion itself
 * is re-validated server-side in ColManager.exchange.
 */
public class ColExchangeBlock extends Block {

    public ColExchangeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            ColManager.sync(serverPlayer, 0);
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> serverPlayer),
                    new ModNetwork.OpenColExchangePacket(pos));
        }
        return InteractionResult.CONSUME;
    }
}
