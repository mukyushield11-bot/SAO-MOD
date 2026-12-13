package com.example.saomod;

import com.example.saomod.ability.SkillTree.NormalSkill;
import com.example.saomod.item.DishItem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix226: 料理22品。基本2品は誰でも作れ、料理カテゴリの通常
 * スキル10種（満腹／回復／保存／栄養／甘味／調味／携帯／毒味／
 * 肉食／魚食）はそれぞれランク1とランク3で1品ずつ作れる料理が
 * 増える。ランク5では1回のクラフトで2個できる（DishItem）。
 * レシピは data/saomod/recipes/ の同名JSON、解放判定は
 * SlotMixin（結果スロット）でサーバーが行う。数値は仮置き。
 */
public final class ModFoodItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    private ModFoodItems() {}

    private static FoodProperties food(int nutrition, float saturation) {
        return new FoodProperties.Builder()
                .nutrition(nutrition).saturationMod(saturation).build();
    }

    private static FoodProperties food(int nutrition, float saturation,
                                       boolean fast,
                                       Supplier<MobEffectInstance> effect) {
        FoodProperties.Builder builder = new FoodProperties.Builder()
                .nutrition(nutrition).saturationMod(saturation);
        if (fast) {
            builder.fast();
        }
        if (effect != null) {
            builder.effect(effect, 1.0F);
        }
        return builder.build();
    }

    private static RegistryObject<Item> dish(
            String id, NormalSkill skill, int rank, int clearMode,
            FoodProperties food) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new DishItem(
                new Item.Properties().food(food), skill, rank, clearMode));
        ALL.add(obj);
        return obj;
    }

    // ---- 基本（誰でも作れる） ----
    public static final RegistryObject<Item> RICE_BALL = dish(
            "rice_ball", null, 0, 0, food(6, 0.6F));
    public static final RegistryObject<Item> VEGETABLE_SOUP = dish(
            "vegetable_soup", null, 0, 0, food(7, 0.7F));

    // ---- 満腹 ----
    public static final RegistryObject<Item> STEAK_BOWL = dish(
            "steak_bowl", NormalSkill.COOKING, 1, 0, food(12, 0.9F));
    public static final RegistryObject<Item> HEARTY_PLATE = dish(
            "hearty_plate", NormalSkill.COOKING, 3, 0,
            food(16, 1.0F, false, () -> new MobEffectInstance(
                    MobEffects.SATURATION, 100, 0)));

    // ---- 回復 ----
    public static final RegistryObject<Item> MEDICINAL_SOUP = dish(
            "medicinal_soup", NormalSkill.INGREDIENT, 1, 0,
            food(6, 0.6F, false, () -> new MobEffectInstance(
                    MobEffects.REGENERATION, 200, 0)));
    public static final RegistryObject<Item> RECOVERY_POTAUFEU = dish(
            "recovery_potaufeu", NormalSkill.INGREDIENT, 3, 0,
            food(9, 0.8F, false, () -> new MobEffectInstance(
                    MobEffects.REGENERATION, 160, 1)));

    // ---- 保存 ----
    public static final RegistryObject<Item> DRIED_MEAT = dish(
            "dried_meat", NormalSkill.PRESERVATION, 1, 0,
            food(8, 0.8F, true, null));
    public static final RegistryObject<Item> PRESERVED_RATIONS = dish(
            "preserved_rations", NormalSkill.PRESERVATION, 3, 0,
            food(14, 1.0F, true, null));

    // ---- 栄養 ----
    public static final RegistryObject<Item> NUTRITION_SALAD = dish(
            "nutrition_salad", NormalSkill.NUTRITION, 1, 0,
            food(7, 0.7F, false, () -> new MobEffectInstance(
                    MobEffects.ABSORPTION, 600, 0)));
    public static final RegistryObject<Item> NUTRITION_SET_MEAL = dish(
            "nutrition_set_meal", NormalSkill.NUTRITION, 3, 0,
            food(13, 0.9F, false, () -> new MobEffectInstance(
                    MobEffects.ABSORPTION, 1200, 1)));

    // ---- 甘味 ----
    public static final RegistryObject<Item> BERRY_TART = dish(
            "berry_tart", NormalSkill.SWEETS, 1, 0,
            food(7, 0.6F, true, () -> new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED, 600, 0)));
    public static final RegistryObject<Item> HONEY_CAKE = dish(
            "honey_cake", NormalSkill.SWEETS, 3, 0,
            food(10, 0.8F, true, () -> new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED, 1200, 0)));

    // ---- 調味 ----
    public static final RegistryObject<Item> SPICED_MEAT = dish(
            "spiced_meat", NormalSkill.SEASONING, 1, 0,
            food(10, 0.8F, false, () -> new MobEffectInstance(
                    MobEffects.DAMAGE_BOOST, 600, 0)));
    public static final RegistryObject<Item> SPICY_STEW = dish(
            "spicy_stew", NormalSkill.SEASONING, 3, 0,
            food(12, 0.9F, false, () -> new MobEffectInstance(
                    MobEffects.DAMAGE_BOOST, 1200, 0)));

    // ---- 携帯 ----
    public static final RegistryObject<Item> PORTABLE_SANDWICH = dish(
            "portable_sandwich", NormalSkill.PORTABLE_FOOD, 1, 0,
            food(9, 0.7F, true, null));
    public static final RegistryObject<Item> PORTABLE_BENTO = dish(
            "portable_bento", NormalSkill.PORTABLE_FOOD, 3, 0,
            food(14, 1.0F, true, null));

    // ---- 毒味 ----
    public static final RegistryObject<Item> ANTIDOTE_SOUP = dish(
            "antidote_soup", NormalSkill.POISON_TASTING, 1, 1,
            food(6, 0.6F));
    public static final RegistryObject<Item> UNIVERSAL_MEDICINE_SOUP =
            dish("universal_medicine_soup",
                    NormalSkill.POISON_TASTING, 3, 2,
                    food(8, 0.8F, false, () -> new MobEffectInstance(
                            MobEffects.REGENERATION, 200, 0)));

    // ---- 肉食 ----
    public static final RegistryObject<Item> MEAT_PLATE = dish(
            "meat_plate", NormalSkill.MEAT_COOKING, 1, 0,
            food(14, 0.9F, false, () -> new MobEffectInstance(
                    MobEffects.DAMAGE_BOOST, 900, 0)));
    public static final RegistryObject<Item> PRIME_STEAK = dish(
            "prime_steak", NormalSkill.MEAT_COOKING, 3, 0,
            food(16, 1.0F, false, () -> new MobEffectInstance(
                    MobEffects.DAMAGE_BOOST, 1800, 0)));

    // ---- 魚食 ----
    public static final RegistryObject<Item> GRILLED_FISH_SET = dish(
            "grilled_fish_set", NormalSkill.FISH_COOKING, 1, 0,
            food(11, 0.8F, false, () -> new MobEffectInstance(
                    MobEffects.WATER_BREATHING, 1200, 0)));
    public static final RegistryObject<Item> SEAFOOD_BOWL = dish(
            "seafood_bowl", NormalSkill.FISH_COOKING, 3, 0,
            food(13, 0.9F, false, () -> new MobEffectInstance(
                    MobEffects.WATER_BREATHING, 3600, 0)));
}
