package com.example.saomod.block;

import com.example.saomod.aincrad.Aincrad;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * fix174: 転移門 / 迷宮区の門.
 * Transfer gate: outside Aincrad -> highest unlocked floor;
 * inside -> next floor (if unlocked); sneak -> return to overworld.
 * Boss gate: summons the current floor's boss in its arena.
 */
public class AincradGateBlock extends Block {

    private final boolean bossGate;

    public AincradGateBlock(Properties properties, boolean bossGate) {
        super(properties);
        this.bossGate = bossGate;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (bossGate) {
            if (!Aincrad.isAincrad(level)) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "§c迷宮区の門はアインクラッドでのみ開く"));
                return InteractionResult.CONSUME;
            }
            Aincrad.summonFloorBoss(serverPlayer, Aincrad.floorAt(pos));
            return InteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown()) {
            if (Aincrad.isAincrad(level)) {
                Aincrad.returnToOverworld(serverPlayer);
            } else {
                serverPlayer.sendSystemMessage(Component.literal(
                        "§b転移門: 右クリックでアインクラッドへ"));
            }
            return InteractionResult.CONSUME;
        }
        if (Aincrad.isAincrad(level)) {
            int floor = Aincrad.floorAt(pos);
            if (floor >= 100) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "§6最上層。スニーク+右クリックで帰還"));
            } else {
                Aincrad.teleportToFloor(serverPlayer, floor + 1);
            }
        } else {
            Aincrad.teleportToFloor(serverPlayer, Aincrad.unlocked(serverPlayer));
        }
        return InteractionResult.CONSUME;
    }
}
