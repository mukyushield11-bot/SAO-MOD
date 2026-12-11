package com.example.saomod;

import com.example.saomod.item.BlueRoseSwordItem;
import com.example.saomod.item.RedRoseSwordItem;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);

    // Placeholder tiers. uses=0 means the item is not damageable (infinite durability).
    private static Tier tier(int uses, float speed, float damageBonus, int enchantability) {
        return new ForgeTier(4, uses, speed, damageBonus, enchantability,
                BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.EMPTY);
    }

    private static RegistryObject<Item> sword(String id, float damageBonus, float attackSpeed) {
        return ITEMS.register(id, () -> new SwordItem(
                tier(2031, 9.0F, damageBonus, 15), 3, attackSpeed,
                new Item.Properties().fireResistant()));
    }

    private static RegistryObject<Item> simple(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    // ---- Concept weapons (14) ----
    public static final RegistryObject<Item> NIGHT_SKY_SWORD = sword("night_sky_sword", 6.0F, -2.4F);
    public static final RegistryObject<Item> BLUE_ROSE_SWORD = ITEMS.register("blue_rose_sword",
            () -> new BlueRoseSwordItem(tier(2031, 9.0F, 5.0F, 15), 3, -2.2F,
                    new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> RED_ROSE_SWORD = ITEMS.register("red_rose_sword",
            () -> new RedRoseSwordItem(tier(2031, 9.0F, 7.0F, 15), 3, -2.2F,
                    new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> FRAGRANT_OLIVE_SWORD = sword("fragrant_olive_sword", 5.0F, -2.2F);
    public static final RegistryObject<Item> TIME_PIERCING_SWORD = sword("time_piercing_sword", 4.0F, -1.9F);
    public static final RegistryObject<Item> HEAVEN_PIERCING_SWORD = sword("heaven_piercing_sword", 4.0F, -1.9F);
    public static final RegistryObject<Item> SCORCHING_FLAME_BOW = ITEMS.register("scorching_flame_bow",
            () -> new BowItem(new Item.Properties().durability(2031).fireResistant()));
    public static final RegistryObject<Item> BLACK_LILY_SWORD = sword("black_lily_sword", 4.0F, -1.6F);
    public static final RegistryObject<Item> TWIN_WING_BLADE = sword("twin_wing_blade", 3.0F, -1.4F);
    public static final RegistryObject<Item> FROST_SCALE_WHIP = sword("frost_scale_whip", 3.0F, -1.8F);
    // Radiant Light: infinite durability (tier uses = 0), thin rapier.
    public static final RegistryObject<Item> RADIANT_LIGHT = ITEMS.register("radiant_light",
            () -> new SwordItem(tier(0, 10.0F, 6.0F, 20), 3, -1.8F,
                    new Item.Properties().fireResistant()));
    // Annihilate Ray: phase 1 placeholder uses bow mechanics.
    public static final RegistryObject<Item> ANNIHILATE_RAY = ITEMS.register("annihilate_ray",
            () -> new BowItem(new Item.Properties().durability(2031).fireResistant()));
    public static final RegistryObject<Item> VERDURAS_ANIMA = sword("verduras_anima", 6.0F, -2.0F);
    public static final RegistryObject<Item> SILVARY_ETERNITY = sword("silvary_eternity", 8.0F, -2.4F);

    // ---- Base weapons (acquisition TBD; creative only in phase 1) ----
    public static final RegistryObject<Item> LAMBENT_LIGHT = sword("lambent_light", 4.0F, -1.8F);
    public static final RegistryObject<Item> HECATE_II = ITEMS.register("hecate_ii",
            () -> new BowItem(new Item.Properties().durability(1024)));
    public static final RegistryObject<Item> SWEEP_SABER = sword("sweep_saber", 4.0F, -2.0F);

    // ---- Materials ----
    public static final RegistryObject<Item> GIGAS_CEDAR_LOG = simple("gigas_cedar_log");
    public static final RegistryObject<Item> GIGAS_CEDAR_INGOT = simple("gigas_cedar_ingot");
    public static final RegistryObject<Item> FRAGRANT_OLIVE_LOG = simple("fragrant_olive_log");
    public static final RegistryObject<Item> SYSTEM_CLOCK_NEEDLE = simple("system_clock_needle");
    public static final RegistryObject<Item> LARGE_MIRROR = simple("large_mirror");
    public static final RegistryObject<Item> LARGE_MIRROR_INGOT = simple("large_mirror_ingot");
    public static final RegistryObject<Item> BLACK_LILY = simple("black_lily");
    public static final RegistryObject<Item> BLACK_IRON_INGOT = simple("black_iron_ingot");
    public static final RegistryObject<Item> SA_CORE = simple("sa_core");
    public static final RegistryObject<Item> CRYSTALLITE_INGOT = simple("crystallite_ingot");

    // ---- Block items ----
    public static final RegistryObject<Item> LISBETH_ANVIL = ITEMS.register("lisbeth_anvil",
            () -> new BlockItem(ModBlocks.LISBETH_ANVIL.get(), new Item.Properties()));
}
