package com.example.saomod;

import com.example.saomod.block.AincradGateBlock;
import com.example.saomod.block.ColExchangeBlock;
import com.example.saomod.block.FlagOfValorBlock;
import com.example.saomod.block.GgoWorkbenchBlock;
import com.example.saomod.block.LisbethAnvilBlock;
import com.example.saomod.block.LisbethFurnaceBlock;
import com.example.saomod.block.MedicuboidBlock;
import com.example.saomod.block.ShopFlagBlock;
import com.example.saomod.block.VehicleRentalTerminalBlock;
import com.example.saomod.block.WeaponDisplayBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, SaoMod.MOD_ID);

    // fix489: the existing ids are now the アインクラッド variants
    // (display rename only, save compatible); the リズベット
    // variants are separate blocks below with pink-line UI.
    // Function is identical for now.
    public static final RegistryObject<Block> LISBETH_ANVIL = BLOCKS.register("lisbeth_anvil",
            () -> new LisbethAnvilBlock(BlockBehaviour.Properties.copy(Blocks.ANVIL)
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL)
                    .requiresCorrectToolForDrops(), false));

    public static final RegistryObject<Block> LISBETH_FORGE_TABLE =
            BLOCKS.register("lisbeth_forge_table",
                    () -> new LisbethAnvilBlock(
                            BlockBehaviour.Properties.copy(Blocks.ANVIL)
                                    .strength(5.0F, 1200.0F)
                                    .sound(SoundType.ANVIL)
                                    .requiresCorrectToolForDrops(), true));

    // fix133: melt items back into materials. fix489: existing
    // id = アインクラッドの炉, new id = リズベットの炉.
    public static final RegistryObject<Block> LISBETH_FURNACE = BLOCKS.register("lisbeth_furnace",
            () -> new LisbethFurnaceBlock(BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> 7)
                    .requiresCorrectToolForDrops(), false));

    public static final RegistryObject<Block> LISBETH_FORGE_FURNACE =
            BLOCKS.register("lisbeth_forge_furnace",
                    () -> new LisbethFurnaceBlock(
                            BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE)
                                    .strength(3.5F, 6.0F)
                                    .sound(SoundType.STONE)
                                    .lightLevel(state -> 7)
                                    .requiresCorrectToolForDrops(), true));

    // fix171: 総督府 equipment workbench （装備強化施設）.
    public static final RegistryObject<Block> GGO_WORKBENCH = BLOCKS.register("ggo_workbench",
            () -> new GgoWorkbenchBlock(BlockBehaviour.Properties.copy(Blocks.SMITHING_TABLE)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 5)
                    .requiresCorrectToolForDrops()));

    // fix490: 総督府・両替機 (100コル = 1クレジット, both ways).
    // Fixed installation beside the Glocken merchants
    // (ColManager retrofit); unbreakable in survival, no recipe.
    public static final RegistryObject<Block> COL_EXCHANGE_MACHINE =
            BLOCKS.register("col_exchange_machine",
                    () -> new ColExchangeBlock(
                            BlockBehaviour.Properties
                                    .copy(Blocks.IRON_BLOCK)
                                    .strength(-1.0F, 3600000.0F)
                                    .sound(SoundType.METAL)
                                    .lightLevel(state -> 7)));

    // fix174: アインクラッド転移門 / 迷宮区の門 (boss gate).
    public static final RegistryObject<Block> AINCRAD_GATE = BLOCKS.register("aincrad_gate",
            () -> new AincradGateBlock(BlockBehaviour.Properties.copy(Blocks.QUARTZ_BLOCK)
                    .strength(3.0F, 6.0F).sound(SoundType.STONE)
                    .lightLevel(state -> 12), false));
    public static final RegistryObject<Block> BOSS_GATE = BLOCKS.register("boss_gate",
            () -> new AincradGateBlock(BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE_BRICKS)
                    // fix203: the boss gate is an Immortal Object too
                    // (breaking it would soft-lock the floor).
                    .strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                    .lightLevel(state -> 8), true));

    // fix203: ダンジョンの壁 -- dedicated Immortal Object blocks
    // for the Aincrad labyrinth / boss-room walls. Bedrock-grade
    // properties (destroy speed -1, blast-proof, piston-proof via
    // PushReaction.BLOCK from the bedrock copy), so they cannot be
    // mined, exploded or pushed in survival; creative can still
    // remove them. Each variant reuses the vanilla texture of the
    // material it replaces (no new PNGs), so every floor keeps its
    // dungeon look. Trying to break one shows the purple
    // "Immortal Object" popup (client/ImmortalObjectHud).
    private static Block dungeonWallBlock() {
        return new Block(BlockBehaviour.Properties.copy(Blocks.BEDROCK)
                .sound(SoundType.STONE));
    }

    public static final RegistryObject<Block> DUNGEON_WALL =
            BLOCKS.register("dungeon_wall", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_MOSSY =
            BLOCKS.register("dungeon_wall_mossy", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_CRACKED =
            BLOCKS.register("dungeon_wall_cracked", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_TERRACOTTA =
            BLOCKS.register("dungeon_wall_terracotta", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_MOSSY_COBBLESTONE =
            BLOCKS.register("dungeon_wall_mossy_cobblestone", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_PRISMARINE_BRICKS =
            BLOCKS.register("dungeon_wall_prismarine_bricks", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_DARK_PRISMARINE =
            BLOCKS.register("dungeon_wall_dark_prismarine", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_SMOOTH_QUARTZ =
            BLOCKS.register("dungeon_wall_smooth_quartz", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_QUARTZ_BRICKS =
            BLOCKS.register("dungeon_wall_quartz_bricks", ModBlocks::dungeonWallBlock);
    public static final RegistryObject<Block> DUNGEON_WALL_DEEPSLATE_TILES =
            BLOCKS.register("dungeon_wall_deepslate_tiles", ModBlocks::dungeonWallBlock);

    /**
     * fix203: the dungeon-wall variant that looks like the given
     * vanilla material (unknown materials fall back to the stone
     * brick variant, so a dungeon wall is never left breakable).
     */
    public static Block dungeonWallFor(Block vanilla) {
        if (vanilla == Blocks.MOSSY_STONE_BRICKS) {
            return DUNGEON_WALL_MOSSY.get();
        }
        if (vanilla == Blocks.CRACKED_STONE_BRICKS) {
            return DUNGEON_WALL_CRACKED.get();
        }
        if (vanilla == Blocks.TERRACOTTA) {
            return DUNGEON_WALL_TERRACOTTA.get();
        }
        if (vanilla == Blocks.MOSSY_COBBLESTONE) {
            return DUNGEON_WALL_MOSSY_COBBLESTONE.get();
        }
        if (vanilla == Blocks.PRISMARINE_BRICKS) {
            return DUNGEON_WALL_PRISMARINE_BRICKS.get();
        }
        if (vanilla == Blocks.DARK_PRISMARINE) {
            return DUNGEON_WALL_DARK_PRISMARINE.get();
        }
        if (vanilla == Blocks.SMOOTH_QUARTZ || vanilla == Blocks.QUARTZ_BLOCK) {
            return DUNGEON_WALL_SMOOTH_QUARTZ.get();
        }
        if (vanilla == Blocks.QUARTZ_BRICKS) {
            return DUNGEON_WALL_QUARTZ_BRICKS.get();
        }
        if (vanilla == Blocks.DEEPSLATE_TILES) {
            return DUNGEON_WALL_DEEPSLATE_TILES.get();
        }
        return DUNGEON_WALL.get();
    }

    // fix332: 白竜の排泄物ブロック -- found inside the ice
    // dragon's nest on floor 55 (Aincrad.buildWhiteWyrmNest).
    // Breaking it drops 白竜のうんこ (loot table), not itself;
    // the block item exists for creative / pick-block. Vanilla
    // calcite texture, so no PNG upload is needed.
    public static final RegistryObject<Block> WHITE_WYRM_DUNG_BLOCK =
            BLOCKS.register("white_wyrm_dung_block",
                    () -> new Block(BlockBehaviour.Properties
                            .copy(Blocks.SNOW_BLOCK)
                            .strength(0.6F, 0.6F)
                            .sound(SoundType.SNOW)));

    // fix491: weapon displays (all adopted previews + tabletop).
    // One block class, twelve fixtures + the multi-block
    // extension. Vanilla textures only, so no PNG upload.
    private static Block displayBlock(WeaponDisplayBlock.Kind kind,
                                      SoundType sound, int light) {
        return new WeaponDisplayBlock(BlockBehaviour.Properties.copy(
                        Blocks.OAK_PLANKS)
                .strength(1.5F, 6.0F)
                .sound(sound)
                .noOcclusion()
                .lightLevel(state -> light)
                .pushReaction(PushReaction.BLOCK), kind);
    }

    public static final RegistryObject<Block> WEAPON_PEDESTAL =
            BLOCKS.register("weapon_pedestal", () -> displayBlock(
                    WeaponDisplayBlock.Kind.PEDESTAL,
                    SoundType.STONE, 3));
    public static final RegistryObject<Block> ROTATING_WEAPON_PEDESTAL =
            BLOCKS.register("rotating_weapon_pedestal",
                    () -> displayBlock(
                            WeaponDisplayBlock.Kind.ROTATING_PEDESTAL,
                            SoundType.STONE, 3));
    public static final RegistryObject<Block> WEAPON_RACK =
            BLOCKS.register("weapon_rack", () -> displayBlock(
                    WeaponDisplayBlock.Kind.RACK, SoundType.METAL, 0));
    public static final RegistryObject<Block> TWO_TIER_WEAPON_RACK =
            BLOCKS.register("two_tier_weapon_rack", () -> displayBlock(
                    WeaponDisplayBlock.Kind.TWO_TIER_RACK,
                    SoundType.METAL, 0));
    public static final RegistryObject<Block> VERTICAL_WEAPON_STAND =
            BLOCKS.register("vertical_weapon_stand", () -> displayBlock(
                    WeaponDisplayBlock.Kind.VERTICAL_STAND,
                    SoundType.METAL, 0));
    public static final RegistryObject<Block> TABLETOP_WEAPON_STAND =
            BLOCKS.register("tabletop_weapon_stand", () -> displayBlock(
                    WeaponDisplayBlock.Kind.TABLETOP_STAND,
                    SoundType.WOOD, 0));
    public static final RegistryObject<Block> WALL_WEAPON_MOUNT =
            BLOCKS.register("wall_weapon_mount", () -> displayBlock(
                    WeaponDisplayBlock.Kind.WALL_MOUNT,
                    SoundType.WOOD, 0));
    public static final RegistryObject<Block> WALL_WEAPON_RAIL =
            BLOCKS.register("wall_weapon_rail", () -> displayBlock(
                    WeaponDisplayBlock.Kind.WALL_RAIL,
                    SoundType.WOOD, 0));
    public static final RegistryObject<Block> WALL_WEAPON_HOOK =
            BLOCKS.register("wall_weapon_hook", () -> displayBlock(
                    WeaponDisplayBlock.Kind.WALL_HOOK,
                    SoundType.METAL, 0));
    public static final RegistryObject<Block> GLASS_SHOWCASE_COUNTER =
            BLOCKS.register("glass_showcase_counter", () -> displayBlock(
                    WeaponDisplayBlock.Kind.SHOWCASE_COUNTER,
                    SoundType.WOOD, 2));
    public static final RegistryObject<Block> GLASS_SHOWCASE_VERTICAL =
            BLOCKS.register("glass_showcase_vertical", () -> displayBlock(
                    WeaponDisplayBlock.Kind.SHOWCASE_VERTICAL,
                    SoundType.GLASS, 2));
    public static final RegistryObject<Block> GLASS_SHOWCASE_CUBE =
            BLOCKS.register("glass_showcase_cube", () -> displayBlock(
                    WeaponDisplayBlock.Kind.SHOWCASE_CUBE,
                    SoundType.GLASS, 2));
    // fix491: invisible filler for wide / tall fixtures.
    public static final RegistryObject<Block> WEAPON_DISPLAY_EXTENSION =
            BLOCKS.register("weapon_display_extension",
                    () -> displayBlock(
                            WeaponDisplayBlock.Kind.EXTENSION,
                            SoundType.WOOD, 0));

    // fix492: 吊り型・店旗 -- player shop flag (wall bracket /
    // ceiling hang, custom range up to 100x100, NPC customers).
    // Vanilla textures only (cloth drawn by ShopFlagRenderer).
    public static final RegistryObject<Block> SHOP_FLAG =
            BLOCKS.register("shop_flag",
                    () -> new ShopFlagBlock(
                            BlockBehaviour.Properties
                                    .copy(Blocks.OAK_PLANKS)
                                    .strength(1.0F, 3.0F)
                                    .sound(SoundType.WOOD)
                                    .noOcclusion()
                                    .pushReaction(PushReaction.BLOCK)));

    // fix496: 総督府レンタルターミナル (GGO vehicles for
    // クレジット). Placed once beside the Glocken merchants;
    // craftable for player bases. Vanilla textures only.
    public static final RegistryObject<Block>
            VEHICLE_RENTAL_TERMINAL = BLOCKS.register(
                    "vehicle_rental_terminal",
                    () -> new VehicleRentalTerminalBlock(
                            BlockBehaviour.Properties
                                    .copy(Blocks.IRON_BLOCK)
                                    .strength(3.5F, 6.0F)
                                    .sound(SoundType.METAL)
                                    .lightLevel(state -> 7)
                                    .noOcclusion()
                                    .requiresCorrectToolForDrops()));

    // fix511: メディキュボイド -- placed full-dive device
    // (all dimensions + Underworld; UW itself is stage 2).
    // Vanilla textures only.
    public static final RegistryObject<Block> MEDICUBOID =
            BLOCKS.register("medicuboid",
                    () -> new MedicuboidBlock(
                            BlockBehaviour.Properties
                                    .copy(Blocks.IRON_BLOCK)
                                    .strength(3.5F, 6.0F)
                                    .sound(SoundType.METAL)
                                    .lightLevel(state -> 7)
                                    .noOcclusion()
                                    .requiresCorrectToolForDrops()));

    // fix512: システム・コンソール (Central Cathedral top,
    // UW item export only). Indestructible per spec.
    public static final RegistryObject<Block> SYSTEM_CONSOLE =
            BLOCKS.register("system_console",
                    () -> new com.example.saomod.block.SystemConsoleBlock(
                            BlockBehaviour.Properties
                                    .copy(Blocks.OBSIDIAN)
                                    .strength(-1.0F, 3600000.0F)
                                    .sound(SoundType.METAL)
                                    .lightLevel(state -> 10)
                                    .noOcclusion()));

    // fix132: フラグ・オブ・バラー -- placeable guild banner.
    public static final RegistryObject<Block> FLAG_OF_VALOR = BLOCKS.register("flag_of_valor",
            () -> new FlagOfValorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)
                    .strength(1.0F, 3.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
}
