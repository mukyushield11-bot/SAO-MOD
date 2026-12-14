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
 * Boss gate: marker at the end of the maze. fix398: clicking
 * it no longer summons anything -- entering the boss room
 * starts the fight (Aincrad.checkBossRoomEntry).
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
            // fix398: no block-click summon. The boss appears
            // when a player enters the boss room past this gate.
            // fix434: wide-field floors have an open-air arena.
            serverPlayer.sendSystemMessage(Component.literal(
                    Aincrad.isAincrad(level)
                            && Aincrad.wideFieldFloor(
                                    Aincrad.floorAt(pos))
                            ? "§cこの先は屋外のボス場だ。入ればボス戦が始まる"
                            : "§c迷宮区の門の先がボス部屋だ。入ればボス戦が始まる"));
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
        // fix221/fix283: open the SAO-style floor-select screen.
        // All 100 floors are listed; floors the player has never
        // visited are masked as ？？？ (server-side, the real name
        // is not sent) and locked rows render grey with a padlock.
        // Travel is still activated gates only (server re-validates
        // in teleportViaGate); creative sees and can pick all 100.
        int unlocked = Aincrad.unlocked(serverPlayer);
        int current = Aincrad.isAincrad(level) ? Aincrad.floorAt(pos) : 0;
        String[] names = new String[100];
        for (int f = 1; f <= 100; f++) {
            names[f - 1] = Aincrad.displayFloorName(serverPlayer, f);
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> serverPlayer),
                new ModNetwork.OpenGateSelectPacket(unlocked, current, names,
                        serverPlayer.isCreative()));
        return InteractionResult.CONSUME;
    }
}
