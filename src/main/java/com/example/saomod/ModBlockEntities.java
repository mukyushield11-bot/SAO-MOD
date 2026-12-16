package com.example.saomod;

import com.example.saomod.block.FlagOfValorBlockEntity;
import com.example.saomod.block.LisbethAnvilBlockEntity;
import com.example.saomod.block.ShopFlagBlockEntity;
import com.example.saomod.block.WeaponDisplayBlockEntity;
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

    // fix491: weapon displays (anchor + extension blocks).
    public static final RegistryObject<BlockEntityType<WeaponDisplayBlockEntity>> WEAPON_DISPLAY =
            BLOCK_ENTITIES.register("weapon_display",
                    () -> BlockEntityType.Builder.of(
                            WeaponDisplayBlockEntity::new,
                            ModBlocks.WEAPON_PEDESTAL.get(),
                            ModBlocks.ROTATING_WEAPON_PEDESTAL.get(),
                            ModBlocks.WEAPON_RACK.get(),
                            ModBlocks.TWO_TIER_WEAPON_RACK.get(),
                            ModBlocks.VERTICAL_WEAPON_STAND.get(),
                            ModBlocks.TABLETOP_WEAPON_STAND.get(),
                            ModBlocks.WALL_WEAPON_MOUNT.get(),
                            ModBlocks.WALL_WEAPON_RAIL.get(),
                            ModBlocks.WALL_WEAPON_HOOK.get(),
                            ModBlocks.GLASS_SHOWCASE_COUNTER.get(),
                            ModBlocks.GLASS_SHOWCASE_VERTICAL.get(),
                            ModBlocks.GLASS_SHOWCASE_CUBE.get(),
                            ModBlocks.WEAPON_DISPLAY_EXTENSION.get())
                            .build(null));

    // fix492: player shop flag.
    public static final RegistryObject<BlockEntityType<ShopFlagBlockEntity>> SHOP_FLAG =
            BLOCK_ENTITIES.register("shop_flag",
                    () -> BlockEntityType.Builder.of(
                            ShopFlagBlockEntity::new,
                            ModBlocks.SHOP_FLAG.get())
                            .build(null));
}
