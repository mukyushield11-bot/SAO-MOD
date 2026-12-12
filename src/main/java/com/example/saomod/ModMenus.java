package com.example.saomod;

import com.example.saomod.menu.StaciaMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** fix22: container menus （ステイシアの窓）. */
public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, SaoMod.MOD_ID);

    public static final RegistryObject<MenuType<StaciaMenu>> STACIA =
            MENUS.register("stacia",
                    () -> IForgeMenuType.create(
                            (windowId, inventory, data) ->
                                    new StaciaMenu(windowId, inventory)));
}
