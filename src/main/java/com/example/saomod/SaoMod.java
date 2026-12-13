package com.example.saomod;

import com.example.saomod.network.ModNetwork;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SaoMod.MOD_ID)
public class SaoMod {
    public static final String MOD_ID = "saomod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SaoMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModGunItems.ITEMS.register(modEventBus);
        ModAttachmentItems.ITEMS.register(modEventBus);
        ModSaopItems.ITEMS.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModBossItems.ITEMS.register(modEventBus);
        ModFoodItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModNetwork.register();
        LOGGER.info("SAO MOD phase 1 loaded");
    }
}
