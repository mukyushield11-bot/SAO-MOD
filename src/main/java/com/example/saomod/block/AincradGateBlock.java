package com.example.saomod.block;

import com.example.saomod.aincrad.Aincrad;
import com.example.saomod.network.ModNetwork;
import net.minecraftforge.network.PacketDistributor;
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
 * Transfer gate: right-click opens the floor-select screen
 * (activated floors only, fix221); sneak -> return to overworld.
 * The ascension gate above a boss room instead activates the
 * next floor (requires that floor's boss defeated).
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
        // fix221: ascension gate above the boss room.
        if (Aincrad.isAincrad(level) && Aincrad.isAscensionGate(pos)) {
            Aincrad.activateAscensionGate(serverPlayer, pos);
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
        // fix221: open the SAO-style floor-select screen. Selectable
        // floors are activated gates only (server re-validates in
        // teleportViaGate); creative sees all 100.
        int unlocked = Aincrad.unlocked(serverPlayer);
        int maxFloor = serverPlayer.isCreative() ? 100 : unlocked;
        int current = Aincrad.isAincrad(level) ? Aincrad.floorAt(pos) : 0;
        String[] names = new String[maxFloor];
        for (int f = 1; f <= maxFloor; f++) {
            names[f - 1] = Aincrad.floorName(f);
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> serverPlayer),
                new ModNetwork.OpenGateSelectPacket(unlocked, current, names));
        return InteractionResult.CONSUME;
    }
}
