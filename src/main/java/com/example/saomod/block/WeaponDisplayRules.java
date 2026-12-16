package com.example.saomod.block;

import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.GunItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix491: what may go on a weapon display, and which way it
 * faces there. Every SAO/GGO weapon is accepted (神器 / ユニーク /
 * SAO / 素材 / 弓 / 盾 / 銃 / 光剣 / 投擲 / 鎌 / 鞭 / ハンマー);
 * armour and materials are not. The glass cube is the one
 * exception and takes any item (see WeaponDisplayBlock).
 */
public final class WeaponDisplayRules {

    /** Silhouette family, used by the renderer to orient the
     *  held model on each fixture. */
    public enum Shape {
        BLADE, KATANA, SPEAR, AXE, BOW, GUN, SHIELD, WHIP, OTHER
    }

    private WeaponDisplayRules() {
    }

    public static boolean isDisplayableWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof GunItem
                || stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem
                || stack.getItem() instanceof ShieldItem
                || stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof TridentItem) {
            return true;
        }
        if (WeaponCategories.isShinki(stack)
                || WeaponCategories.isUniqueItem(stack)) {
            return true;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(
                stack.getItem());
        if (id == null || !SaoMod.MOD_ID.equals(id.getNamespace())) {
            return false;
        }
        // Every categorised SAOP weapon (incl. SHIELD / HAMMER /
        // THROWING / SCYTHE). The flag banner is furniture, not
        // a weapon, and stays off the racks.
        String category = ModSaopItems.CATEGORY.get(id.getPath());
        return category != null && !"FLAG".equals(category);
    }

    public static Shape shapeOf(ItemStack stack) {
        if (stack.getItem() instanceof GunItem) {
            return Shape.GUN;
        }
        if (stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem) {
            return Shape.BOW;
        }
        if (stack.getItem() instanceof ShieldItem) {
            return Shape.SHIELD;
        }
        if (stack.getItem() instanceof TridentItem) {
            return Shape.SPEAR;
        }
        if (stack.getItem() instanceof AxeItem) {
            return Shape.AXE;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(
                stack.getItem());
        if (id != null && SaoMod.MOD_ID.equals(id.getNamespace())) {
            String path = id.getPath();
            if (path.contains("whip")) {
                return Shape.WHIP;
            }
            if (path.contains("bow")) {
                return Shape.BOW;
            }
            String category = ModSaopItems.CATEGORY.get(path);
            if (category != null) {
                return switch (category) {
                    case "KATANA" -> Shape.KATANA;
                    case "LANCE" -> Shape.SPEAR;
                    case "AXE", "SCYTHE", "HAMMER" -> Shape.AXE;
                    case "SHIELD" -> Shape.SHIELD;
                    default -> Shape.BLADE;
                };
            }
            if (WeaponCategories.isShinki(stack)
                    || WeaponCategories.isUniqueItem(stack)) {
                return Shape.BLADE;
            }
        }
        return Shape.OTHER;
    }
}
