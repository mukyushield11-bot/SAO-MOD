package com.example.saomod;

import com.example.saomod.block.FlagOfValorBlockEntity;
import com.example.saomod.block.LisbethAnvilBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, SaoMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<FlagOfValorBlockEntity>> FLAG_OF_VALOR =
            BLOCK_ENTITIES.register("flag_of_valor", () -> BlockEntityType.Builder
                    .of(FlagOfValorBlockEntity::new, ModBlocks.FLAG_OF_VALOR.get())
                    .build(null));

    // fix342: リズベットの金床 (placed item + material shown on
    // top, hammer right-click = 3-strike forging motion).
    public static final RegistryObject<BlockEntityType<LisbethAnvilBlockEntity>> LISBETH_ANVIL =
            BLOCK_ENTITIES.register("lisbeth_anvil", () -> BlockEntityType.Builder
                    .of(LisbethAnvilBlockEntity::new, ModBlocks.LISBETH_ANVIL.get(),
                            ModBlocks.LISBETH_FORGE_TABLE.get())
                    .build(null));
}
