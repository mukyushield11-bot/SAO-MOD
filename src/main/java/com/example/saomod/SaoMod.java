package com.example.saomod;

import com.example.saomod.loot.NoEnchantedBooksModifier;
import com.example.saomod.mobkit.KitMobs;
import com.example.saomod.network.ModNetwork;
import com.mojang.serialization.Codec;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SaoMod.MOD_ID)
public class SaoMod {
    public static final String MOD_ID = "saomod";

    /** fix227: エンチャント本を全ルートから除去するGLM。 */
    public static final DeferredRegister<Codec<? extends
            IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(
                    ForgeRegistries.Keys
                            .GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);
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
        // fix303: MobKit (GeckoLib) plant mobs; bind was never called,
        // so their entity types were unregistered.
        KitMobs.bind(modEventBus);
        ModBossItems.ITEMS.register(modEventBus);
        ModFoodItems.ITEMS.register(modEventBus);
        // fix333: SAO armor pieces (supplied texture pack).
        ModArmorItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        LOOT_MODIFIERS.register("no_enchanted_books",
                () -> NoEnchantedBooksModifier.CODEC);
        LOOT_MODIFIERS.register(modEventBus);
        ModNetwork.register();
        com.example.saomod.magic.AloMagicNetwork.register();
        LOGGER.info("SAO MOD phase 1 loaded");
    }
}
