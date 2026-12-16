package com.example.saomod.progression;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.aincrad.Aincrad;
import com.example.saomod.alo.AloDimension;
import com.example.saomod.ggo.GgoDimension;
import com.example.saomod.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix511: dimension progression (user-confirmed 2026-12-16).
 *
 * <ul>
 *   <li>ナーヴギア: Aincrad only (existing item, unchanged).</li>
 *   <li>ザ・シード: dropped by ヒースクリフ on defeat
 *       (SaoCharacterEntity; the final duel itself is a later
 *       stage, so for now any ヒースクリフ kill drops it, and
 *       it is also in the creative tab -- placeholder access,
 *       marked as such).</li>
 *   <li>アミュスフィア: ナーヴギア + ザ・シード crafted
 *       (materials consumed, the device itself never loses
 *       durability). Right-click opens the dive select:
 *       ALO / GGO / logout.</li>
 *   <li>メディキュボイド: placed block, アミュスフィア +
 *       materials (material undecided -- placeholder recipe).
 *       Right-click opens the full select: Aincrad / ALO /
 *       GGO / Underworld / logout. The Underworld itself is
 *       stage 2, so its entry is shown disabled
 *       (未実装) rather than hidden.</li>
 * </ul>
 * Every choice is re-validated server-side: the player must
 * actually hold an アミュスフィア, or stand next to the
 * メディキュボイド block the screen was opened from.
 */
public final class DiveManager {

    /** Screen opened from a held アミュスフィア. */
    public static final int MODE_AMUSPHERE = 0;
    /** Screen opened from a placed メディキュボイド. */
    public static final int MODE_MEDICUBOID = 1;

    public static final int CHOICE_AINCRAD = 0;
    public static final int CHOICE_ALO = 1;
    public static final int CHOICE_GGO = 2;
    public static final int CHOICE_UNDERWORLD = 3;
    public static final int CHOICE_LOGOUT = 4;

    private DiveManager() {
    }

    public static void openAmusphere(ServerPlayer player) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenDiveSelectPacket(MODE_AMUSPHERE,
                        player.blockPosition()));
    }

    public static void openMedicuboid(ServerPlayer player, BlockPos pos) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenDiveSelectPacket(MODE_MEDICUBOID, pos));
    }

    public static void handleChoice(ServerPlayer player, int mode,
                                    BlockPos pos, int choice) {
        // fix512: logout from inside UW (sheet screen button);
        // the device is outside UW, so no device validation.
        boolean uwLogout = choice == CHOICE_LOGOUT
                && com.example.saomod.underworld.UwDimension
                        .isUw(player.level());
        if (!uwLogout && !validate(player, mode, pos)) {
            return;
        }
        boolean ok = switch (choice) {
            case CHOICE_AINCRAD -> mode == MODE_MEDICUBOID
                    && dive(player, () -> Aincrad.teleportToFloor(
                            player, Aincrad.unlocked(player)));
            case CHOICE_ALO -> dive(player,
                    () -> AloDimension.teleport(player));
            case CHOICE_GGO -> dive(player,
                    () -> GgoDimension.teleport(player));
            case CHOICE_UNDERWORLD -> mode == MODE_MEDICUBOID
                    && dive(player, () -> com.example.saomod.underworld
                            .UwManager.enter(player, pos));
            case CHOICE_LOGOUT -> {
                if (com.example.saomod.underworld.UwDimension
                        .isUw(player.level())) {
                    yield com.example.saomod.underworld.UwManager
                            .exit(player, false);
                }
                Aincrad.returnToOverworld(player);
                yield true;
            }
            default -> false;
        };
        if (ok) {
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS,
                    0.7F, 1.25F);
        }
    }

    private interface DiveAction {
        boolean run();
    }

    private static boolean dive(ServerPlayer player, DiveAction action) {
        player.sendSystemMessage(Component.literal("§b《リンク・スタート》"));
        return action.run();
    }

    private static boolean validate(ServerPlayer player, int mode,
                                    BlockPos pos) {
        if (mode == MODE_AMUSPHERE) {
            // Held in either hand or anywhere in the inventory:
            // the screen stays open while the item is carried.
            for (net.minecraft.world.item.ItemStack stack
                    : player.getInventory().items) {
                if (stack.is(ModItems.AMU_SPHERE.get())) {
                    return true;
                }
            }
            return player.getOffhandItem().is(ModItems.AMU_SPHERE.get());
        }
        if (mode == MODE_MEDICUBOID && pos != null) {
            return player.blockPosition().distSqr(pos) <= 8 * 8
                    && player.level().getBlockState(pos)
                            .is(ModBlocks.MEDICUBOID.get());
        }
        return false;
    }
}
