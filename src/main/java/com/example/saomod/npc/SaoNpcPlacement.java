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
 *       リズベット: floor 48, エギル: floor 50 (by the arrival
 *       transfer gate -- centre main town on floor 1, the one
 *       peripheral gate on floors 2+, fix307 -- each at a fixed
 *       offset).</li>
 *   <li>シノン(ALO) / リーファ(ALO): inside the fairy village
 *       structure.</li>
 *   <li>デスガン (neutral): beside the 総督府 merchants.</li>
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
        } else {
            placeFairyVillageNpcs(level, player);
            placeGlockenDeathGun(level, player);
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
            BlockPos home = gate.offset(-6 + slot * 4, 0, 9);
            slot++;
            ensureNpc(level, kind, home, true);
        }
    }

    /** シノン(ALO) / リーファ(ALO) inside the fairy village. */
    private static void placeFairyVillageNpcs(ServerLevel level,
                                              ServerPlayer player) {
        if (!insideStructure(level, player.blockPosition(),
                "fairy_village")) {
            return;
        }
        BlockPos base = player.blockPosition();
        ensureNpc(level, SaoNpcEntity.Kind.SINON_ALO,
                ground(level, base.offset(3, 0, 2)));
        ensureNpc(level, SaoNpcEntity.Kind.LEAFA_ALO,
                ground(level, base.offset(-3, 0, 2)));
    }

    /** Neutral デスガン beside the 総督府 merchants (opposite side
     *  from シノン, who stands at merchant +2/+1). */
    private static void placeGlockenDeathGun(ServerLevel level,
                                             ServerPlayer player) {
        AABB near = player.getBoundingBox().inflate(32.0);
        var merchants = level.getEntitiesOfClass(
                GgoMerchantEntity.class, near, e -> e.isAlive());
        if (merchants.isEmpty()) {
            return;
        }
        GgoMerchantEntity merchant = merchants.get(0);
        BlockPos home = merchant.blockPosition().offset(-2, 0, 1);
        ensureNpc(level, SaoNpcEntity.Kind.DEATH_GUN_GLOCKEN, home);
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
        ensureNpc(level, kind, home, false);
    }

    /** Spawn the NPC at home unless one of the same kind is alive
     *  within 96 blocks of home. With migrate (fix307 Aincrad
     *  NPCs), an existing NPC left at the old centre town is
     *  moved to the new gate-side home instead of duplicated. */
    private static void ensureNpc(ServerLevel level,
                                  SaoNpcEntity.Kind kind,
                                  BlockPos home, boolean migrate) {
        var existing = level.getEntitiesOfClass(
                SaoNpcEntity.class,
                new AABB(home).inflate(migrate ? 192.0 : 96.0),
                e -> e.isAlive() && e.kind() == kind);
        if (!existing.isEmpty()) {
            if (migrate) {
                SaoNpcEntity npc = existing.get(0);
                if (npc.blockPosition().distSqr(home) > 32 * 32) {
                    npc.moveTo(home.getX() + 0.5, home.getY(),
                            home.getZ() + 0.5, 180.0F, 0.0F);
                    npc.setHomePos(home);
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
        npc.setCustomName(Component.literal(kind.displayName()));
        npc.setCustomNameVisible(true);
        npc.setPersistenceRequired();
        level.addFreshEntity(npc);
    }
}
