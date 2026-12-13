package com.example.saomod;

import com.example.saomod.menu.GgoWorkbenchMenu;
import com.example.saomod.menu.LisbethAnvilMenu;
import com.example.saomod.menu.LisbethFurnaceMenu;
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

    /** fix131: リズベットの金床専用UI (素材+素材=結果 / ハンマースロット). */
    public static final RegistryObject<MenuType<LisbethAnvilMenu>> LISBETH_ANVIL =
            MENUS.register("lisbeth_anvil",
                    () -> IForgeMenuType.create(LisbethAnvilMenu::new));

    /** fix133: リズベットの炉専用UI (アイテム+燃料 -> 素材). */
    public static final RegistryObject<MenuType<LisbethFurnaceMenu>> LISBETH_FURNACE =
            MENUS.register("lisbeth_furnace",
                    () -> IForgeMenuType.create(LisbethFurnaceMenu::new));

    /** fix171: 総督府装備強化施設UI (強化/修理/アタッチメント). */
    public static final RegistryObject<MenuType<GgoWorkbenchMenu>> GGO_WORKBENCH =
            MENUS.register("ggo_workbench",
                    () -> IForgeMenuType.create(GgoWorkbenchMenu::new));

    public static final RegistryObject<MenuType<StaciaMenu>> STACIA =
            MENUS.register("stacia",
                    () -> IForgeMenuType.create(
                            (windowId, inventory, data) ->
                                    new StaciaMenu(windowId, inventory)));
}
