package com.example.saomod.ggo;

import com.example.saomod.SaoMod;
import com.example.saomod.mobkit.KitMobs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix508: GGO dimension (saomod:ggo) -- a wide flat desert plane
 * with the Soutokufu (Glocken) at the centre, ten city buildings
 * flanking the north avenue, and desert ruins / terrain pieces
 * scattered on a ring, joined by axis highways and spur roads
 * wide enough for bikes and buggies.
 *
 * Structures are the building team's .nbt templates
 * (data/saomod/structures/ggo/<name>.nbt, front = -Z, ground
 * slab top at local y=2 unless a terrain base height is given).
 * Placement is lazy and one-time: the Soutokufu is placed on
 * first entry, everything else when a player comes near, and
 * GgoWorldData records each placed site so generated areas are
 * never overwritten (fix495). A missing template (NBT bundle
 * not uploaded yet) is skipped and retried on a later visit
 * instead of being marked placed. NPCs, chest contents and
 * merchandise stay empty, as built.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class GgoDimension {

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation(SaoMod.MOD_ID, "ggo"));

    /** Top sand block of the flat desert plane. */
    static final int SURFACE_Y = 64;
    /** Desert sites / highways reach about this far from origin. */
    static final int WORLD_RADIUS = 1750;

    private record Site(String id, int cx, int cz, Rotation rotation,
                        int baseY) {
    }

    private static final List<Site> SITES = buildSites();

    private static List<Site> buildSites() {
        List<Site> sites = new ArrayList<>();
        // Centre: Soutokufu 160x160 (template 168 with margin),
        // north gate and the 23-wide avenue face -Z.
        sites.add(new Site("soutokufu", 0, 0, Rotation.NONE, 2));
        // City buildings flanking the north avenue (x = +-64),
        // fronts turned toward the avenue.
        String[] west = {"spire_tower", "dome_building", "housing_tower",
                "market_mall", "comm_tower"};
        String[] east = {"cylinder_tower", "hotel_tower",
                "hospital_block", "hangar_block", "arena"};
        for (int i = 0; i < 5; i++) {
            int cz = -170 - i * 96;
            sites.add(new Site(west[i], -68, cz,
                    Rotation.CLOCKWISE_90, 2));
            sites.add(new Site(east[i], 68, cz,
                    Rotation.COUNTERCLOCKWISE_90, 2));
        }
        // Desert ring: 16 ruins + 6 terrain pieces, fronts turned
        // toward the centre. Terrain base heights follow the
        // catalog (mesa/dunes/canyon/salt lake y5, crater y14,
        // dry river bridge y13); ruins sit on their y2 slab.
        String[][] desert = {
                {"collapsed_skyscraper", "2"}, {"mesa_rock_pillars", "5"},
                {"abandoned_town", "2"}, {"cave_entrance", "2"},
                {"sand_dunes", "5"}, {"ruined_church", "2"},
                {"crashed_ship", "2"}, {"crater", "14"},
                {"water_tower_gas_station", "2"}, {"rock_fortress", "2"},
                {"canyon", "5"}, {"military_base", "2"},
                {"highway_ruins", "2"}, {"salt_lake", "5"},
                {"train_wreck", "2"}, {"oasis_ruins", "2"},
                {"dry_river_bridge", "13"}, {"power_plant_ruins", "2"},
                {"dam_ruins", "2"}, {"shelter_entrance", "2"},
                {"giant_skeleton", "2"}, {"ruined_lowrise", "2"},
        };
        int[] radii = {780, 1120, 1480};
        for (int i = 0; i < desert.length; i++) {
            double angle = Math.toRadians(i * 360.0 / desert.length + 8);
            int r = radii[i % radii.length];
            int cx = (int) Math.round(Math.sin(angle) * r);
            int cz = (int) Math.round(-Math.cos(angle) * r);
            // Keep the north city avenue corridor clear.
            if (Math.abs(cx) < 180 && cz < -80 && cz > -700) {
                cx = cx < 0 ? -260 : 260;
            }
            Rotation rot;
            if (Math.abs(cx) >= Math.abs(cz)) {
                rot = cx > 0 ? Rotation.COUNTERCLOCKWISE_90
                        : Rotation.CLOCKWISE_90;
            } else {
                rot = cz < 0 ? Rotation.CLOCKWISE_180 : Rotation.NONE;
            }
            sites.add(new Site(desert[i][0], cx, cz, rot,
                    Integer.parseInt(desert[i][1])));
        }
        return sites;
    }

    public static boolean isGgo(Level level) {
        return level != null && DIMENSION.equals(level.dimension());
    }

    /** Arrival: on the north avenue in front of the Soutokufu. */
    public static boolean teleport(ServerPlayer player) {
        ServerLevel level = player.server.getLevel(DIMENSION);
        if (level == null) {
            player.sendSystemMessage(Component.literal(
                    "§cGGOディメンションが見つからない"));
            return false;
        }
        ensureSite(level, SITES.get(0));
        player.teleportTo(level, 0.5, SURFACE_Y + 1.0, -104.5,
                0.0F, 0.0F);
        return true;
    }

    private static int tickCounter;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (++tickCounter % 40 != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer()
                .getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)
                    || !isGgo(level)) {
                continue;
            }
            placeNear(level, player);
            if (tickCounter % 200 == 0) {
                spawnDesertDragon(level, player);
            }
        }
    }

    /**
     * Place at most one pending structure (plus its spur road)
     * and one highway segment per check, so first exploration
     * does not freeze the server with a million blocks at once.
     */
    private static void placeNear(ServerLevel level, ServerPlayer player) {
        GgoWorldData data = GgoWorldData.get(level);
        int px = player.blockPosition().getX();
        int pz = player.blockPosition().getZ();
        for (Site site : SITES) {
            if (data.isPlaced(site.id())) {
                continue;
            }
            int dx = site.cx() - px;
            int dz = site.cz() - pz;
            if (dx * dx + dz * dz <= 320 * 320) {
                ensureSite(level, site);
                break;
            }
        }
        placeHighwayNear(level, data, px, pz);
    }

    private static void ensureSite(ServerLevel level, Site site) {
        GgoWorldData data = GgoWorldData.get(level);
        if (data.isPlaced(site.id())) {
            return;
        }
        ResourceLocation id = new ResourceLocation(SaoMod.MOD_ID,
                "ggo/" + site.id());
        Optional<StructureTemplate> template =
                level.getStructureManager().get(id);
        if (template.isEmpty()) {
            SaoMod.LOGGER.warn(
                    "GGO template {} missing (NBT bundle not "
                            + "uploaded yet); will retry later", id);
            return;
        }
        StructureTemplate t = template.get();
        int sx = t.getSize().getX();
        int sz = t.getSize().getZ();
        if (!areaUntouched(level, site, sx, sz)) {
            // Player-built ground: protect it, never overwrite.
            SaoMod.LOGGER.info(
                    "GGO site {} skipped: area already built on",
                    site.id());
            data.markPlaced(site.id());
            return;
        }
        loadChunks(level, site.cx(), site.cz(),
                Math.max(sx, sz) / 2 + 16);
        BlockPos origin = originFor(site, sx, sz);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(site.rotation())
                .setIgnoreEntities(true);
        t.placeInWorld(level, origin, origin, settings,
                RandomSource.create(site.id().hashCode()), 2);
        data.markPlaced(site.id());
        SaoMod.LOGGER.info("GGO site {} placed at {},{}",
                site.id(), site.cx(), site.cz());
        if (!site.id().equals("soutokufu")
                && Math.hypot(site.cx(), site.cz()) > 600) {
            placeSpurRoad(level, site);
        }
    }

    /** Template origin so the rotated footprint centres on cx,cz. */
    private static BlockPos originFor(Site site, int sx, int sz) {
        int y = SURFACE_Y - site.baseY();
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
     * Sample the surface: a fresh desert plane is sand/sandstone.
     * Anything else means somebody built here first.
     */
    private static boolean areaUntouched(ServerLevel level, Site site,
                                         int sx, int sz) {
        int rx = (site.rotation() == Rotation.CLOCKWISE_90
                || site.rotation() == Rotation.COUNTERCLOCKWISE_90)
                ? sz / 2 : sx / 2;
        int rz = rx == sx / 2 ? sz / 2 : sx / 2;
        int checked = 0;
        int foreign = 0;
        for (int x = site.cx() - rx; x <= site.cx() + rx; x += 8) {
            for (int z = site.cz() - rz; z <= site.cz() + rz; z += 8) {
                Block block = level.getBlockState(
                        new BlockPos(x, SURFACE_Y, z)).getBlock();
                checked++;
                if (block != Blocks.SAND && block != Blocks.SANDSTONE
                        && block != Blocks.RED_SAND
                        && block != Blocks.GRAVEL
                        && block != Blocks.AIR) {
                    foreign++;
                }
            }
        }
        return checked == 0 || foreign * 10 <= checked;
    }

    private static void loadChunks(ServerLevel level, int cx, int cz,
                                   int radius) {
        for (int x = cx - radius; x <= cx + radius; x += 16) {
            for (int z = cz - radius; z <= cz + radius; z += 16) {
                level.getChunk(x >> 4, z >> 4);
            }
        }
    }

    // ---- roads -------------------------------------------------

    /**
     * Axis highways (north avenue is widest) in 128-block
     * segments, placed lazily near players. Only natural desert
     * surface blocks are replaced, so roads never eat builds.
     */
    private static void placeHighwayNear(ServerLevel level,
                                         GgoWorldData data,
                                         int px, int pz) {
        // dir: 0 north, 1 south, 2 east, 3 west
        for (int dir = 0; dir < 4; dir++) {
            for (int seg = 0; seg * 128 < WORLD_RADIUS; seg++) {
                String id = "road_" + dir + "_" + seg;
                if (data.isPlaced(id)) {
                    continue;
                }
                int from = 96 + seg * 128;
                int to = Math.min(from + 128, WORLD_RADIUS);
                int mid = (from + to) / 2;
                int mx = dir == 2 ? mid : dir == 3 ? -mid : 0;
                int mz = dir == 0 ? -mid : dir == 1 ? mid : 0;
                if (Math.hypot(mx - px, mz - pz) > 256) {
                    continue;
                }
                int half = dir == 0 ? 11 : 4;
                if (dir < 2) {
                    roadStrip(level, -half, half,
                            dir == 0 ? -to : from,
                            dir == 0 ? -from : to);
                } else {
                    roadStrip(level, dir == 2 ? from : -to,
                            dir == 2 ? to : -from, -half, half);
                }
                data.markPlaced(id);
                return;
            }
        }
    }

    /** L-shaped spur from a desert site to the nearest axis road. */
    private static void placeSpurRoad(ServerLevel level, Site site) {
        int cx = site.cx();
        int cz = site.cz();
        if (Math.abs(cx) <= Math.abs(cz)) {
            // Join the north/south highway: run along x at cz.
            roadStrip(level, Math.min(0, cx), Math.max(0, cx),
                    cz - 3, cz + 3);
        } else {
            roadStrip(level, cx - 3, cx + 3,
                    Math.min(0, cz), Math.max(0, cz));
        }
    }

    private static void roadStrip(ServerLevel level, int x0, int x1,
                                  int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                BlockPos pos = new BlockPos(x, SURFACE_Y, z);
                Block block = level.getBlockState(pos).getBlock();
                if (block == Blocks.SAND || block == Blocks.RED_SAND
                        || block == Blocks.GRAVEL) {
                    boolean edge = x == x0 || x == x1
                            || z == z0 || z == z1;
                    level.setBlock(pos, (edge
                            ? Blocks.SMOOTH_SANDSTONE
                            : Blocks.SANDSTONE).defaultBlockState(), 2);
                }
            }
        }
    }

    // ---- desert spawns ------------------------------------------

    /**
     * Ender-dragon-class desert monsters: large KitMobs dragon
     * variants roam the desert away from the city. Capped near
     * each player; the city itself stays safe.
     */
    private static void spawnDesertDragon(ServerLevel level,
                                          ServerPlayer player) {
        double px = player.getX();
        double pz = player.getZ();
        if (Math.hypot(px, pz) < 600 || player.isCreative()) {
            return;
        }
        long near = level.getEntitiesOfClass(KitMobs.Creature.class,
                player.getBoundingBox().inflate(160),
                e -> "ドラゴン".equals(
                        e.spec() == null ? "" : e.spec().category()))
                .size();
        if (near >= 2 || level.random.nextInt(3) != 0) {
            return;
        }
        List<KitMobs.Spec> dragons = new ArrayList<>();
        for (KitMobs.Spec spec : KitMobs.ALL) {
            if ("ドラゴン".equals(spec.category())
                    && spec.variant() <= 2) {
                dragons.add(spec);
            }
        }
        if (dragons.isEmpty()) {
            return;
        }
        KitMobs.Spec spec = dragons.get(
                level.random.nextInt(dragons.size()));
        double angle = level.random.nextDouble() * Math.PI * 2;
        double dist = 56 + level.random.nextInt(32);
        int x = (int) (px + Math.cos(angle) * dist);
        int z = (int) (pz + Math.sin(angle) * dist);
        KitMobs.Creature mob = spec.type().get().create(level);
        if (mob == null) {
            return;
        }
        mob.moveTo(x + 0.5, SURFACE_Y + 1.0, z + 0.5,
                level.random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(mob);
    }
}
