package com.example.saomod.aincrad;

import com.example.saomod.ModBlocks;
import com.example.saomod.SaoMod;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * fix510: building-team structures on Aincrad -- the 68 kinds
 * (town 22 / dungeon 20 / field 26), Lisbeth's smith shop v3
 * on floor 48, the floor-70 dragon-spiral 嵐竜雲宮 and the
 * floor-100 紅玉宮, as .nbt templates under
 * data/saomod/structures/aincrad/ (front = -Z, ground slab
 * top at local y=3; the slab sinks into the island surface so
 * the island terrain shows around the building instead of the
 * template's own ground plane).
 *
 * Placement follows fix495: sites are only ever placed onto
 * untouched plots during / right after a floor's first
 * generation, each site is recorded in AincradStructureData
 * and never placed again, and a plot somebody already built
 * on is skipped and recorded. A missing template (NBT bundle
 * not uploaded yet) is retried on a later visit. Chests, NPCs,
 * displays and merchandise stay empty, as built.
 *
 * Per floor (deterministic rotation through the catalogs, so
 * every kind appears across the 100 floors): four town
 * buildings on the inner ring facing the centre, four field
 * structures on the outer ring, and one dungeon structure as
 * a surface ruin in a field quadrant with its wall palette
 * swapped to the indestructible dungeon-wall set. Whole-
 * dungeon and named-layout floors (22/35/50/55/75) keep their
 * dedicated builds and only get field structures where the
 * layout allows. Floor 70 and 100 get their dedicated
 * templates centred on the island instead.
 */
public class AincradStructures {

    private static final String[] TOWN = {
            "armor_shop", "bakery", "cabin_snow", "castle_tower",
            "chapel", "clock_tower", "egil_shop", "fountain_plaza",
            "general_store", "house_cube", "house_halftimber",
            "house_hollow_tree", "house_japanese",
            "house_terracotta", "hut_stilt", "inn", "library",
            "market_stalls", "tavern", "town_forge",
            "transfer_gate_plaza", "weapon_shop"};
    private static final String[] FIELD = {
            "ancient_ruins", "broken_statue", "campsite",
            "cave_shrine", "crystal_cluster", "dragon_nest",
            "farmhouse", "floating_shrine", "flower_arch",
            "fossil", "giant_tree", "grand_stone_bridge",
            "graveyard", "hot_spring", "lighthouse",
            "mushroom_house", "observatory_deck", "ranch",
            "ruined_village", "stone_bridge", "stone_circle",
            "torii_shrine", "watchtower", "watermill",
            "well_rest", "windmill"};
    private static final String[] DUNGEON = {
            "altar-room", "ancient-temple", "archive-room",
            "arena-room", "ascension-stair", "black-iron-palace",
            "boss-hall", "canal-room", "catacomb-hall",
            "corridor-corner", "corridor-straight",
            "corridor-tee", "dead-end-treasure",
            "dungeon-entrance", "hidden-room", "prison-cells",
            "ruined-forge", "suspension-bridge-room", "trap-room",
            "treasure-vault"};

    /** Ground slab top in template-local coordinates. */
    private static final int BASE_Y = 3;

    private record Site(String id, String template, int cx, int cz,
                        Rotation rotation, boolean dungeonPalette) {
    }

    /**
     * Place this floor's pending structure sites. Called from
     * Aincrad.ensureFloor after first generation and on later
     * visits (only unrecorded sites with untouched plots are
     * touched, so generated floors are never rewritten).
     */
    public static void placeFloorStructures(ServerLevel level,
                                            int floor, int cx,
                                            int cz) {
        if (floor == 70 || floor == 100) {
            placeSpecial(level, floor, cx, cz);
            if (floor == 100) {
                maybePlacePendingEntrance(level, cx, cz);
            }
            return;
        }
        AincradStructureData data = AincradStructureData.get(level);
        for (Site site : sitesFor(floor, cx, cz)) {
            String key = floor + ":" + site.id();
            if (!data.isPlaced(key)) {
                placeSite(level, data, key, site);
            }
        }
    }

    /** True when the dedicated template exists (floor 70/100). */
    public static boolean hasSpecialTemplate(ServerLevel level,
                                             int floor) {
        return template(level, specialTemplate(floor)).isPresent();
    }

    /** fix519: floor-100 entrance template (plaza/great gate). */
    public static boolean hasEntranceTemplate(ServerLevel level) {
        return template(level,
                "aincrad/ruby_palace_entrance").isPresent();
    }

    /** fix519: entrance actually placed on this world. */
    public static boolean isEntrancePlaced(ServerLevel level) {
        return AincradStructureData.get(level)
                .isPlaced("100:entrance");
    }

    private static String specialTemplate(int floor) {
        return floor == 70 ? "aincrad/floor70_dragon_spiral"
                : "aincrad/floor100_ruby_palace";
    }

    /**
     * Floor 70 嵐竜雲宮 (canvas 208x176x208, lake surface at
     * local y=4, summit arena centre local (104,144,104)) and
     * floor 100 紅玉宮 (canvas 232x196x248, floor at local
     * y=4, top local y=195 -- placed at surface 64 the spire
     * reaches y=255, inside the 256 dimension height), centred
     * on the island.
     */
    private static void placeSpecial(ServerLevel level, int floor,
                                     int cx, int cz) {
        AincradStructureData data = AincradStructureData.get(level);
        String key = floor + ":special";
        if (data.isPlaced(key)) {
            return;
        }
        Optional<StructureTemplate> found =
                template(level, specialTemplate(floor));
        if (found.isEmpty()) {
            SaoMod.LOGGER.warn(
                    "Aincrad floor {} template missing (NBT bundle "
                            + "not uploaded yet); will retry later",
                    floor);
            return;
        }
        StructureTemplate t = found.get();
        int sx = t.getSize().getX();
        int sz = t.getSize().getZ();
        loadChunks(level, cx, cz, Math.max(sx, sz) / 2 + 16);
        // fix519: the palace canvas origin is local (116,4,116)
        // in a 232x196x248 canvas, so centring by size put the
        // whole palace 8 blocks north of its catalog coords
        // (south wall at cz+116 instead of cz+124) and the
        // entrance part could not connect. Anchor floor 100 on
        // the canvas origin; floor 70's canvas is centred.
        BlockPos origin = floor == 100
                ? new BlockPos(cx - 116, Aincrad.SURFACE_Y - 4,
                        cz - 116)
                : new BlockPos(cx - sx / 2,
                        Aincrad.SURFACE_Y - 4, cz - sz / 2);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(true);
        t.placeInWorld(level, origin, origin, settings,
                RandomSource.create(floor * 7919L), 2);
        data.markPlaced(key);
        SaoMod.LOGGER.info(
                "Aincrad floor {} special structure placed", floor);
        if (floor == 100) {
            // fix519: entrance part south of the palace. If its
            // template is not uploaded yet, remember the pending
            // entrance so a later visit (after the upload) can
            // still connect it; worlds generated before fix519
            // have no pending record and are never retrofitted
            // (fix495).
            if (hasEntranceTemplate(level)) {
                placeEntrance(level, data, cx, cz);
            } else {
                data.markPlaced("100:entrance-pending");
                SaoMod.LOGGER.warn(
                        "Aincrad floor 100 entrance template "
                                + "missing (NBT bundle not "
                                + "uploaded yet); will retry later");
            }
        }
    }

    /**
     * fix519: place the pending floor-100 entrance once its
     * template arrives. Only floors whose palace was placed by
     * fix519 carry the pending record, so an already-generated
     * floor from an older version is left exactly as it stands.
     */
    private static void maybePlacePendingEntrance(
            ServerLevel level, int cx, int cz) {
        AincradStructureData data = AincradStructureData.get(level);
        if (!data.isPlaced("100:special")
                || !data.isPlaced("100:entrance-pending")
                || data.isPlaced("100:entrance")
                || !hasEntranceTemplate(level)) {
            return;
        }
        placeEntrance(level, data, cx, cz);
    }

    /**
     * fix519: 紅玉宮 entrance part (building team, canvas
     * 128x72x128, canvas origin = island-centre-relative
     * (-64,-4,+108)): transfer-gate plaza (centre cz+172,
     * gate frame cz+196) -> great gate (cz+140..142) ->
     * forecourt (cz+125..139) against the palace south wall
     * (cz+124). The wall's axis opening (x -4..+4, y 1..10
     * relative) is carved here, as the palace template itself
     * is unchanged. Arrival is in the gate frame at
     * (cx, SURFACE_Y+2, cz+196); see Aincrad.doTeleportToFloor.
     */
    private static void placeEntrance(ServerLevel level,
                                      AincradStructureData data,
                                      int cx, int cz) {
        Optional<StructureTemplate> found = template(level,
                "aincrad/ruby_palace_entrance");
        if (found.isEmpty()) {
            return;
        }
        loadChunks(level, cx, cz + 165, 80);
        // The procedural mini gate at cz+138 (built when the
        // entrance template was missing at generation) sits in
        // the forecourt axis; its plot was reserved for the
        // entrance, so clear exactly that plot and its crystal.
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int y = 1; y <= 9; y++) {
                    level.setBlock(new BlockPos(cx + dx,
                            Aincrad.SURFACE_Y + y, cz + 138 + dz),
                            Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        for (ItemEntity old : level.getEntitiesOfClass(
                ItemEntity.class,
                new AABB(cx - 8, Aincrad.SURFACE_Y - 2, cz + 130,
                        cx + 8, Aincrad.SURFACE_Y + 12, cz + 205),
                e -> e.getPersistentData()
                        .getBoolean("saomod_gate_crystal"))) {
            old.discard();
        }
        StructureTemplate t = found.get();
        BlockPos origin = new BlockPos(cx - 64,
                Aincrad.SURFACE_Y - 4, cz + 108);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(true);
        t.placeInWorld(level, origin, origin, settings,
                RandomSource.create(100 * 104729L), 2);
        // Carve the palace south-wall axis opening so the route
        // gate -> plaza -> great gate -> forecourt -> antechamber
        // -> approach is one straight path.
        for (int dx = -4; dx <= 4; dx++) {
            for (int y = 1; y <= 10; y++) {
                level.setBlock(new BlockPos(cx + dx,
                        Aincrad.SURFACE_Y + y, cz + 124),
                        Blocks.AIR.defaultBlockState(), 2);
            }
        }
        // Functional transfer gate inside the building team's
        // empty gate frame, with its floating crystal.
        level.setBlock(new BlockPos(cx, Aincrad.SURFACE_Y + 1,
                cz + 196),
                ModBlocks.AINCRAD_GATE.get().defaultBlockState(), 2);
        Aincrad.placeGateCrystal(level, 100, cx, cz + 196);
        data.markPlaced("100:entrance");
        SaoMod.LOGGER.info(
                "Aincrad floor 100 entrance placed, south wall "
                        + "opening carved at cz+124");
    }

    private static List<Site> sitesFor(int floor, int cx, int cz) {
        List<Site> sites = new ArrayList<>();
        int radius = Aincrad.radiusFor(floor);
        boolean whole = Aincrad.wholeDungeonFloor(floor);
        boolean named = floor == 22 || floor == 35 || floor == 50
                || floor == 55 || floor == 75;
        // Town ring: four buildings facing the centre. Floor 48
        // リンダース gets Lisbeth's shop v3 as the first site.
        if (!whole && !named) {
            int ring = Math.min(64, radius / 2 - 8);
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(
                        i * 90.0 + 45 + (floor % 4) * 12);
                int x = cx + (int) Math.round(Math.sin(angle) * ring);
                int z = cz + (int) Math.round(-Math.cos(angle) * ring);
                String name = TOWN[(floor * 4 + i) % TOWN.length];
                String template = "aincrad/town/" + name;
                if (floor == 48 && i == 0) {
                    name = "lisbeth_shop_v3";
                    template = "aincrad/lisbeth_shop_v3";
                }
                sites.add(new Site("town" + i, template, x, z,
                        facingCentre(x - cx, z - cz), false));
            }
        }
        // Field ring: four structures near the rim, clear of
        // the boss arena quadrant diagonal where possible.
        if (!whole) {
            int ring = radius - 44;
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(
                        i * 90.0 + (floor % 6) * 9);
                int x = cx + (int) Math.round(Math.sin(angle) * ring);
                int z = cz + (int) Math.round(-Math.cos(angle) * ring);
                String name = FIELD[(floor * 4 + i) % FIELD.length];
                sites.add(new Site("field" + i,
                        "aincrad/field/" + name, x, z,
                        Rotation.values()[(floor + i) % 4], false));
            }
        }
        // One dungeon structure per floor as a surface ruin on
        // the opposite diagonal from the boss arena, wall
        // palette swapped to dungeon-wall blocks.
        if (!whole && !named) {
            int[] arena = Aincrad.arenaCenterFor(floor, cx, cz);
            int x = cx - (arena[0] - cx) * 3 / 4;
            int z = cz - (arena[1] - cz) * 3 / 4;
            String name = DUNGEON[floor % DUNGEON.length];
            sites.add(new Site("dungeon0",
                    "aincrad/dungeon/" + name, x, z,
                    Rotation.values()[floor % 4], true));
        }
        return sites;
    }

    /** Rotation turning the template front (-Z) to the centre. */
    private static Rotation facingCentre(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? Rotation.COUNTERCLOCKWISE_90
                    : Rotation.CLOCKWISE_90;
        }
        return dz < 0 ? Rotation.CLOCKWISE_180 : Rotation.NONE;
    }

    private static void placeSite(ServerLevel level,
                                  AincradStructureData data,
                                  String key, Site site) {
        Optional<StructureTemplate> found =
                template(level, site.template());
        if (found.isEmpty()) {
            SaoMod.LOGGER.warn(
                    "Aincrad template {} missing (NBT bundle not "
                            + "uploaded yet); will retry later",
                    site.template());
            return;
        }
        StructureTemplate t = found.get();
        int sx = t.getSize().getX();
        int sz = t.getSize().getZ();
        loadChunks(level, site.cx(), site.cz(),
                Math.max(sx, sz) / 2 + 16);
        if (!plotUntouched(level, site, sx, sz)) {
            SaoMod.LOGGER.info(
                    "Aincrad site {} skipped: plot already built on",
                    key);
            data.markPlaced(key);
            return;
        }
        BlockPos origin = originFor(site, sx, sz);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(site.rotation())
                .setIgnoreEntities(true);
        if (site.dungeonPalette()) {
            settings.addProcessor(new DungeonPaletteProcessor());
        }
        t.placeInWorld(level, origin, origin, settings,
                RandomSource.create(key.hashCode()), 2);
        data.markPlaced(key);
        SaoMod.LOGGER.info("Aincrad site {} ({}) placed at {},{}",
                key, site.template(), site.cx(), site.cz());
    }

    private static Optional<StructureTemplate> template(
            ServerLevel level, String path) {
        return level.getStructureManager().get(
                new ResourceLocation(SaoMod.MOD_ID, path));
    }

    /** Template origin so the rotated footprint centres on cx,cz. */
    private static BlockPos originFor(Site site, int sx, int sz) {
        int y = Aincrad.SURFACE_Y - BASE_Y;
        return switch (site.rotation()) {
            case NONE -> new BlockPos(site.cx() - sx / 2, y,
                    site.cz() - sz / 2);
            case CLOCKWISE_90 -> new BlockPos(site.cx() + sz / 2, y,
                    site.cz() - sx / 2);
            case COUNTERCLOCKWISE_90 -> new BlockPos(
                    site.cx() - sz / 2, y, site.cz() + sx / 2);
            case CLOCKWISE_180 -> new BlockPos(site.cx() + sx / 2, y,
                    site.cz() + sz / 2);
        };
    }

    /**
     * A fresh plot has natural island surface and mostly air
     * above it. Procedural dressing (trees, lamps, small
     * props) is tolerated up to a quarter of samples; anything
     * denser means a procedural building or a player build is
     * already there and must not be overwritten.
     */
    private static boolean plotUntouched(ServerLevel level, Site site,
                                         int sx, int sz) {
        boolean turned = site.rotation() == Rotation.CLOCKWISE_90
                || site.rotation() == Rotation.COUNTERCLOCKWISE_90;
        int rx = (turned ? sz : sx) / 2 - 4;
        int rz = (turned ? sx : sz) / 2 - 4;
        int checked = 0;
        int blocked = 0;
        for (int x = site.cx() - rx; x <= site.cx() + rx; x += 4) {
            for (int z = site.cz() - rz; z <= site.cz() + rz; z += 4) {
                checked++;
                for (int y = Aincrad.SURFACE_Y + 2;
                        y <= Aincrad.SURFACE_Y + 6; y++) {
                    BlockState state = level.getBlockState(
                            new BlockPos(x, y, z));
                    if (!state.isAir()
                            && !state.is(Blocks.OAK_LEAVES)
                            && !state.is(Blocks.BIRCH_LEAVES)
                            && !state.is(Blocks.SPRUCE_LEAVES)
                            && !state.is(Blocks.JUNGLE_LEAVES)
                            && !state.is(Blocks.ACACIA_LEAVES)
                            && !state.is(Blocks.DARK_OAK_LEAVES)
                            && !state.is(Blocks.CHERRY_LEAVES)) {
                        blocked++;
                        break;
                    }
                }
            }
        }
        return checked == 0 || blocked * 4 <= checked;
    }

    private static void loadChunks(ServerLevel level, int cx, int cz,
                                   int radius) {
        for (int x = cx - radius; x <= cx + radius; x += 16) {
            for (int z = cz - radius; z <= cz + radius; z += 16) {
                level.getChunk(x >> 4, z >> 4);
            }
        }
    }

    /**
     * Dungeon wall palette: vanilla masonry in dungeon
     * templates becomes the indestructible dungeon-wall set,
     * matching the procedural maze walls.
     */
    private static class DungeonPaletteProcessor
            extends StructureProcessor {

        @Override
        public StructureBlockInfo processBlock(
                LevelReader level, BlockPos pos, BlockPos pivot,
                StructureBlockInfo raw, StructureBlockInfo processed,
                StructurePlaceSettings settings) {
            Block block = processed.state().getBlock();
            Block swapped = ModBlocks.dungeonWallFor(block);
            if (swapped == block) {
                if (block == Blocks.STONE_BRICKS) {
                    swapped = ModBlocks.DUNGEON_WALL.get();
                } else if (block == Blocks.COBBLESTONE) {
                    swapped = ModBlocks.DUNGEON_WALL_MOSSY_COBBLESTONE
                            .get();
                } else {
                    return processed;
                }
            }
            return new StructureBlockInfo(processed.pos(),
                    swapped.defaultBlockState(), processed.nbt());
        }

        @Override
        protected StructureProcessorType<?> getType() {
            return StructureProcessorType.BLOCK_IGNORE;
        }
    }
}
