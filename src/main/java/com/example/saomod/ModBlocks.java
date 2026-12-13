package com.example.saomod;

import com.example.saomod.block.FlagOfValorBlock;
import com.example.saomod.block.GgoWorkbenchBlock;
import com.example.saomod.block.LisbethAnvilBlock;
import com.example.saomod.block.LisbethFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, SaoMod.MOD_ID);

    public static final RegistryObject<Block> LISBETH_ANVIL = BLOCKS.register("lisbeth_anvil",
            () -> new LisbethAnvilBlock(BlockBehaviour.Properties.copy(Blocks.ANVIL)
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL)
                    .requiresCorrectToolForDrops()));

    // fix133: リズベットの炉 -- melt items back into materials.
    public static final RegistryObject<Block> LISBETH_FURNACE = BLOCKS.register("lisbeth_furnace",
            () -> new LisbethFurnaceBlock(BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> 7)
                    .requiresCorrectToolForDrops()));

    // fix171: 総督府 equipment workbench （装備強化施設）.
    public static final RegistryObject<Block> GGO_WORKBENCH = BLOCKS.register("ggo_workbench",
            () -> new GgoWorkbenchBlock(BlockBehaviour.Properties.copy(Blocks.SMITHING_TABLE)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 5)
                    .requiresCorrectToolForDrops()));

    // fix132: フラグ・オブ・バラー -- placeable guild banner.
    public static final RegistryObject<Block> FLAG_OF_VALOR = BLOCKS.register("flag_of_valor",
            () -> new FlagOfValorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)
                    .strength(1.0F, 3.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
}
