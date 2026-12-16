package com.example.saomod.client;

import com.example.saomod.SaoMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;

/**
 * Empty-hand air right-click HpHud toggle removed so empty-hand right-click
 * is dedicated to ALO magic chanting ring activation (AloMagicClient).
 * Stacia window still opens via V key (ClientSetup.STACIA_KEY) and inventory S button.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class StaciaGestureClient {
    private StaciaGestureClient() {}
}
