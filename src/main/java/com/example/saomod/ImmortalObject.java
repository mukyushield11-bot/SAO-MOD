package com.example.saomod;

import com.example.saomod.aincrad.Aincrad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix203: Immortal Objects (破壊不能オブジェクト).
 *
 * <p>Three kinds, one rule -- they cannot be broken in survival,
 * and trying shows the purple "Immortal Object" popup
 * (client/ImmortalObjectHud, from the supplied reference image):
 * <ul>
 *   <li>vanilla unbreakables: destroy speed &lt; 0 (bedrock, end
 *       portal / frame / gateway, command blocks, barrier, ...);</li>
 *   <li>the dedicated dungeon-wall blocks
 *       (ModBlocks.DUNGEON_WALL variants, bedrock-grade
 *       properties, so they are in the first group by speed) and
 *       the boss gate;</li>
 *   <li>the rest of an Aincrad dungeon's structure that keeps its
 *       vanilla look -- accent cap rows, iron-bar windows, maze
 *       parapet, boss-room floor / pillars, floor-1 hall glass,
 *       roof, colonnade and throne (Aincrad.isDungeonStructure).
 *       Decorations and loot props (banners, lanterns, chests,
 *       bookshelves, barrels, cobwebs, torches) stay breakable,
 *       as do blocks the player placed in corridors.</li>
 * </ul>
 *
 * <p>Enforcement is layered: break speed 0 (no crack progress),
 * BreakEvent cancelled (also stops the ステイシア terrain
 * operation, which posts BreakEvents), explosions skip them and
 * pistons cannot push / pull them. Creative mode bypasses the
 * mining rules so the user can still edit dungeons while
 * test-playing; explosion / piston protection applies regardless.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class ImmortalObject {

    private ImmortalObject() {
    }

    public static boolean isImmortal(Level level, BlockPos pos,
                                     BlockState state) {
        if (state.isAir()) {
            return false;
        }
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            return true; // bedrock, end portal, dungeon walls, ...
        }
        return Aincrad.isAincrad(level)
                && Aincrad.isDungeonStructure(pos)
                && !isDecoration(state);
    }

    /** Dungeon dressing that stays breakable / lootable. */
    private static boolean isDecoration(BlockState state) {
        return state.getBlock() instanceof BannerBlock
                || state.is(Blocks.LANTERN)
                || state.is(Blocks.SOUL_LANTERN)
                || state.is(Blocks.CHAIN)
                || state.is(Blocks.TORCH)
                || state.is(Blocks.WALL_TORCH)
                || state.is(Blocks.SOUL_TORCH)
                || state.is(Blocks.SOUL_WALL_TORCH)
                || state.is(Blocks.CHEST)
                || state.is(Blocks.BARREL)
                || state.is(Blocks.BOOKSHELF)
                || state.is(Blocks.COBWEB)
                || state.is(Blocks.SPAWNER); // fix225: breakable
    }

    /** No crack progress at all on an Immortal Object. */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        BlockPos pos = event.getPosition().orElse(null);
        if (event.getEntity().isCreative() || pos == null) {
            return;
        }
        Level level = event.getEntity().level();
        if (isImmortal(level, pos, event.getState())) {
            event.setNewSpeed(0.0F);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative()) {
            return;
        }
        if (isImmortal((Level) event.getLevel(), event.getPos(),
                event.getState())) {
            event.setCanceled(true);
        }
    }

    /** Explosions (creeper / TNT / wither) skip Immortal Objects. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos ->
                isImmortal(level, pos, level.getBlockState(pos)));
    }

    /** Pistons cannot push or pull Immortal Objects. */
    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }
        Direction face = event.getDirection();
        if (event.getPistonMoveType() == PistonEvent.PistonMoveType.EXTEND) {
            // Scan the push line: an Immortal Object anywhere in
            // the chain (before air / an unmovable gap) blocks it.
            for (int i = 1; i <= 13; i++) {
                BlockPos pos = event.getPos().relative(face, i);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    return;
                }
                if (isImmortal(level, pos, state)) {
                    event.setCanceled(true);
                    return;
                }
                if (state.getPistonPushReaction()
                        != net.minecraft.world.level.material.PushReaction.NORMAL) {
                    return; // vanilla already refuses this push
                }
            }
        } else {
            // Sticky retract pulls the block two out from the base.
            BlockPos pos = event.getPos().relative(face, 2);
            if (isImmortal(level, pos, level.getBlockState(pos))) {
                event.setCanceled(true);
            }
        }
    }
}
