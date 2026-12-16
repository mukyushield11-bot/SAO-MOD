package com.example.saomod.block;

import com.example.saomod.ggo.VehicleRental;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * fix496: 総督府レンタルターミナル -- rent the buggy / bike /
 * mech horse with クレジット (fee + deposit), return nearby
 * for the deposit back. Placed once beside the Glocken
 * merchants by VehicleRental; also craftable for player bases.
 */
public class VehicleRentalTerminalBlock extends Block {

    public VehicleRentalTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level,
                                 BlockPos pos, Player player,
                                 InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            VehicleRental.openScreen(serverPlayer, pos);
        }
        return InteractionResult.CONSUME;
    }
}
