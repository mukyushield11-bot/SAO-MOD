package com.example.saomod.block;

import com.example.saomod.progression.DiveManager;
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
 * fix511: メディキュボイド -- placed full-dive device
 * (one per person in the spec; that limit is not enforced
 * yet). Right-click opens the full dive select: Aincrad /
 * ALO / GGO / Underworld (stage 2, shown disabled) / logout.
 * Crafting material beyond the アミュスフィア is undecided,
 * so the recipe is a placeholder. Vanilla textures only.
 */
public class MedicuboidBlock extends Block {

    public MedicuboidBlock(Properties properties) {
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
            DiveManager.openMedicuboid(serverPlayer, pos);
        }
        return InteractionResult.CONSUME;
    }
}
