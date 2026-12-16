package com.example.saomod.npc;

import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.aincrad.Aincrad;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.entity.SaoNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix280: keeps the SAO NPCs where they belong, the same way
 * GgoCustomize keeps シノン by the 総督府 merchants -- checked
 * every 5 seconds per player, spawning only when the player is in
 * the right place and that NPC is not already around, so they
 * appear in already-generated towns/villages too and never
 * multiply. If one is killed, a replacement appears next time a
 * player visits.
 *
 * <ul>
 *   <li>キリト / アスナ / ユイ(SAO): Aincrad floor 22,
 *       クライン / アルゴ: floor 1, シリカ: floor 35,
 *       リズベット: floor 48 inside リズベット武具店 in
 *       リンダース (fix437), エギル: floor 50 (by the arrival
 *       transfer gate -- centre main town on floor 1, the one
 *       peripheral gate on floors 2+, fix307 -- each at a fixed
 *       offset).</li>
 *   <li>fix511: ユウキ / シノン(ALO) / リーファ(ALO): fixed
 *       at the Alfheim arrival plaza (saomod:alo), home-
 *       restricted so they do not wander off. The old fairy-
 *       village placement and ユウキ's natural spawn are
 *       abolished; copies left in old worlds stay where they
 *       are. Duel behaviour is a later stage -- placement
 *       only here.</li>
 *   <li>デスガン (neutral): beside the 総督府 merchants.</li>
 *   <li>fix347: お手伝いロボット x3 wandering around each 総督府
 *       merchant cluster; talking to one sells weapons.</li>
 * </ul>
 * The hostile desert デスガン is a normal natural spawn instead
 * (biome modifier + SaoNpcEntity.checkDeathGunSpawn).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class SaoNpcPlacement {

    private SaoNpcPlacement() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 100 != 0
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (Aincrad.isAincrad(level)) {
            placeAincradNpcs(level, player);
        } else if (com.example.saomod.alo.AloDimension.isAlo(level)) {
            placeAloNpcs(level, player);
        } else {
            placeFairyVillageNpcs(level, player);
            placeGlockenDeathGun(level, player);
            placeGlockenHelperRobots(level, player);
            // fix350: Untouchable! mini-game lane by the merchants.
            com.example.saomod.ggo.UntouchableArena.ensure(level, player);
        }
    }

    /** Aincrad NPCs stand by their floor's arrival gate. */
    private static void placeAincradNpcs(ServerLevel level,
                                         ServerPlayer player) {
        int floor = Aincrad.floorAt(player.blockPosition());
        // fix307: centre main-town gate on floor 1, the one
        // peripheral gate on floors 2+.
        BlockPos gate = Aincrad.arrivalGatePos(floor);
        // Only bother when the player is near the gate.
        if (player.blockPosition().distSqr(gate) > 96 * 96) {
            return;
        }
        int slot = 0;
        for (SaoNpcEntity.Kind kind : SaoNpcEntity.Kind.values()) {
            if (kind.home() != SaoNpcEntity.Home.AINCRAD
                    || kind.floor() != floor) {
                continue;
            }
            // Fixed offsets around the gate plaza (south side).
            // fix437: リズベット stands inside her shop in
            // リンダース instead of by the gate.
            // fix438: エギル stands behind his shop counter
            // in アルゲード instead of by the gate.
            BlockPos home = kind == SaoNpcEntity.Kind.LISBETH
                    ? Aincrad.lisbethShopPos()
                    : kind == SaoNpcEntity.Kind.AGIL
                            ? Aincrad.egilShopPos()
                            : gate.offset(-6 + slot * 4, 0, 9);
            slot++;
            ensureNpc(level, kind, home, true,
                    kind == SaoNpcEntity.Kind.LISBETH
                            || kind == SaoNpcEntity.Kind.AGIL
                            ? 10 : 32);
        }
    }

    /** fix511: the fairy village no longer hosts シノン(ALO) /
     *  リーファ(ALO) -- they moved to Alfheim (placeAloNpcs).
     *  Kept as a no-op hook so old-world copies are simply
     *  left alone instead of duplicated. */
    private static void placeFairyVillageNpcs(ServerLevel level,
                                              ServerPlayer player) {
    }

    /** fix511: ユウキ / シノン(ALO) / リーファ(ALO) fixed at
     *  the Alfheim arrival plaza. Only checked near the plaza,
     *  spawned once, migrated back if they stray, and home-
     *  restricted so they stay put (ユウキ does not wander). */
    private static void placeAloNpcs(ServerLevel level,
                                     ServerPlayer player) {
        BlockPos center = com.example.saomod.alo.AloDimension
                .plazaCenter(level);
        if (center == null
                || player.blockPosition().distSqr(center) > 96 * 96) {
            return;
        }
        // Plaza floor top is center.getY() + 1.
        BlockPos yuukiHome = center.offset(0, 1, -6);
        ensureYuuki(level, yuukiHome);
        ensureNpc(level, SaoNpcEntity.Kind.SINON_ALO,
                center.offset(5, 1, 4), true, 10);
        ensureNpc(level, SaoNpcEntity.Kind.LEAFA_ALO,
                center.offset(-5, 1, 4), true, 10);
        restrictAloNpc(level, SaoNpcEntity.Kind.SINON_ALO,
                center.offset(5, 1, 4));
        restrictAloNpc(level, SaoNpcEntity.Kind.LEAFA_ALO,
                center.offset(-5, 1, 4));
    }

    private static void restrictAloNpc(ServerLevel level,
                                       SaoNpcEntity.Kind kind,
                                       BlockPos home) {
        for (SaoNpcEntity npc : level.getEntitiesOfClass(
                SaoNpcEntity.class, new AABB(home).inflate(32.0),
                e -> e.isAlive() && e.kind() == kind)) {
            npc.restrictTo(home, 12);
        }
    }

    /** ユウキ: one fixed, named, persistent copy at the plaza. */
    private static void ensureYuuki(ServerLevel level, BlockPos home) {
        var existing = level.getEntitiesOfClass(
                com.example.saomod.entity.SaoCharacterEntity.class,
                new AABB(home).inflate(192.0),
                e -> e.isAlive() && e.kind()
                        == com.example.saomod.entity
                                .SaoCharacterEntity.Kind.YUUKI);
        if (!existing.isEmpty()) {
            var yuuki = existing.get(0);
            if (yuuki.blockPosition().distSqr(home) > 24 * 24) {
                yuuki.moveTo(home.getX() + 0.5, home.getY(),
                        home.getZ() + 0.5, 0.0F, 0.0F);
            }
            yuuki.restrictTo(home, 12);
            yuuki.setCustomName(Component.literal("ユウキ"));
            yuuki.setCustomNameVisible(true);
            yuuki.setPersistenceRequired();
            return;
        }
        var yuuki = ModEntities.YUUKI.get().create(level);
        if (yuuki == null) {
            return;
        }
        yuuki.moveTo(home.getX() + 0.5, home.getY(),
                home.getZ() + 0.5, 0.0F, 0.0F);
        yuuki.restrictTo(home, 12);
        yuuki.setCustomName(Component.literal("ユウキ"));
        yuuki.setCustomNameVisible(true);
        yuuki.setPersistenceRequired();
        level.addFreshEntity(yuuki);
    }

    /** Neutral デスガン beside the 総督府 merchants (opposite side
     *  from シノン, who stands at merchant +2/+1). */
    private static void placeGlockenDeathGun(ServerLevel level,
                                             ServerPlayer player) {
        AABB near = player.getBoundingBox().inflate(32.0);
        var merchants = level.getEntitiesOfClass(
                GgoMerchantEntity.class, near,
                // fix347: anchor on a counter merchant, not a
                // wandering helper robot.
                e -> e.isAlive()
                        && e.kind() != GgoMerchantEntity.Kind.ROBOT);
        if (merchants.isEmpty()) {
            return;
        }
        GgoMerchantEntity merchant = merchants.get(0);
        BlockPos home = merchant.blockPosition().offset(-2, 0, 1);
        ensureNpc(level, SaoNpcEntity.Kind.DEATH_GUN_GLOCKEN, home);
    }

    /** fix347: keep three helper robots wandering around each
     *  総督府 merchant cluster. They are home-restricted to the
     *  merchant they spawned by, so they patrol the shop area
     *  instead of drifting off across the desert; a fresh one
     *  appears on a later visit if the count ever drops. */
    private static void placeGlockenHelperRobots(ServerLevel level,
                                                 ServerPlayer player) {
        AABB near = player.getBoundingBox().inflate(32.0);
        var merchants = level.getEntitiesOfClass(
                GgoMerchantEntity.class, near,
                e -> e.isAlive()
                        && e.kind() != GgoMerchantEntity.Kind.ROBOT);
        if (merchants.isEmpty()) {
            return;
        }
        GgoMerchantEntity merchant = merchants.get(0);
        BlockPos center = merchant.blockPosition();
        var robots = level.getEntitiesOfClass(
                GgoMerchantEntity.class,
                new AABB(center).inflate(48.0),
                e -> e.isAlive()
                        && e.kind() == GgoMerchantEntity.Kind.ROBOT);
        // Re-anchor wanderers to this cluster (e.g. after reload).
        for (GgoMerchantEntity robot : robots) {
            robot.restrictTo(center, 28);
        }
        for (int i = robots.size(); i < 3; i++) {
            BlockPos spot = openSpotNear(level, center, i);
            if (spot == null) {
                return;
            }
            GgoMerchantEntity robot =
                    ModEntities.GGO_MERCHANT.get().create(level);
            if (robot == null) {
                return;
            }
            robot.setKind(GgoMerchantEntity.Kind.ROBOT);
            robot.moveTo(spot.getX() + 0.5, spot.getY(),
                    spot.getZ() + 0.5, level.random.nextFloat() * 360.0F,
                    0.0F);
            robot.restrictTo(center, 28);
            robot.setCustomNameVisible(true);
            robot.setPersistenceRequired();
            level.addFreshEntity(robot);
        }
    }

    /** A standable spot a few blocks from the merchant counter:
     *  solid floor, two blocks of air, same floor level. */
    private static BlockPos openSpotNear(ServerLevel level,
                                         BlockPos center, int seed) {
        int[][] offsets = {
                {3, 2}, {-3, 2}, {2, -3}, {-2, -3},
                {5, 0}, {-5, 0}, {0, 5}, {4, 4},
                {-4, 4}, {4, -4}, {-4, -4}, {6, 3},
        };
        for (int i = 0; i < offsets.length; i++) {
            int[] o = offsets[(seed * 3 + i) % offsets.length];
            BlockPos pos = center.offset(o[0], 0, o[1]);
            if (level.getBlockState(pos.below()).isSolidRender(level, pos.below())
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private static boolean insideStructure(ServerLevel level,
                                           BlockPos pos, String id) {
        Structure structure = level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .get(new ResourceLocation(SaoMod.MOD_ID, id));
        return structure != null && level.structureManager()
                .getStructureAt(pos, structure).isValid();
    }

    private static BlockPos ground(ServerLevel level, BlockPos pos) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                pos.getX(), pos.getZ());
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    private static void ensureNpc(ServerLevel level,
                                  SaoNpcEntity.Kind kind,
                                  BlockPos home) {
        ensureNpc(level, kind, home, false, 32);
    }

    /** Spawn the NPC at home unless one of the same kind is alive
     *  within 96 blocks of home. With migrate (fix307 Aincrad
     *  NPCs), an existing NPC left at the old centre town is
     *  moved to the new gate-side home instead of duplicated. */
    private static void ensureNpc(ServerLevel level,
                                  SaoNpcEntity.Kind kind,
                                  BlockPos home, boolean migrate,
                                  int migrateDist) {
        var existing = level.getEntitiesOfClass(
                SaoNpcEntity.class,
                new AABB(home).inflate(migrate ? 192.0 : 96.0),
                e -> e.isAlive() && e.kind() == kind);
        if (!existing.isEmpty()) {
            if (migrate) {
                SaoNpcEntity npc = existing.get(0);
                if (npc.blockPosition().distSqr(home)
                        > migrateDist * migrateDist) {
                    npc.moveTo(home.getX() + 0.5, home.getY(),
                            home.getZ() + 0.5, 180.0F, 0.0F);
                    npc.setHomePos(home);
                }
                if (kind == SaoNpcEntity.Kind.LISBETH
                        || kind == SaoNpcEntity.Kind.AGIL) {
                    // fix437/fix438: keep them inside the shop.
                    npc.restrictTo(home, 6);
                }
            }
            return;
        }
        EntityType<SaoNpcEntity> type = ModEntities.npc(kind).get();
        SaoNpcEntity npc = type.create(level);
        if (npc == null) {
            return;
        }
        npc.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5,
                180.0F, 0.0F);
        npc.setHomePos(home);
        if (kind == SaoNpcEntity.Kind.LISBETH
                || kind == SaoNpcEntity.Kind.AGIL) {
            npc.restrictTo(home, 6);
        }
        npc.setCustomName(Component.literal(kind.displayName()));
        npc.setCustomNameVisible(true);
        npc.setPersistenceRequired();
        level.addFreshEntity(npc);
    }
}
