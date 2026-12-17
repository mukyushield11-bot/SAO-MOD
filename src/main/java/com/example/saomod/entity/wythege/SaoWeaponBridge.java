package com.example.saomod.entity.wythege;

import com.example.saomod.ModSaopItems;
import com.example.saomod.item.SilvaryEternityItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import static com.example.saomod.entity.wythege.WythegeFight.Weapon;

/** Forge 1.20.1, Mojmap. Resolve the actual hit/skill stack on the logical server. */
public final class SaoWeaponBridge {
    private SaoWeaponBridge() {}

    public static Weapon classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Weapon.OTHER;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key == null || !"saomod".equals(key.getNamespace())) return Weapon.OTHER;
        if (stack.getItem() instanceof SilvaryEternityItem) {
            return SilvaryEternityItem.formOf(stack) == SilvaryEternityItem.Form.RAPIER
                    ? Weapon.RAPIER : Weapon.OTHER;
        }
        String path = key.getPath();
        String category = ModSaopItems.CATEGORY.get(path);
        // Unique weapon registered in ModItems outside the generic SAOP weapon table.
        if (category == null && "lambent_light".equals(path)) return Weapon.RAPIER;
        return Weapon.fromCategory(category);
    }

    public static double hit(WythegeFight boss, ItemStack weaponUsed, double baseDamage) {
        return boss.hurt(classify(weaponUsed), baseDamage);
    }
}
