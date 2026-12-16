package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * fix291: 獣・哺乳類 252種 (user-supplied
 * SAO_MOD_Mammals_252.zip, 63 families x 4 tiers). The first
 * 12 kinds (floor-1 wolves, floor-2 boars / rabbits) are the
 * fix277/fix279 FieldMobEntity kinds with their supplied
 * sheets, so this class carries the remaining 240 kinds.
 * Supplied 64x64 fur textures are used byte-identical, never
 * altered (no added eyes); MammalMobRenderer draws a
 * quadruped model sampling the opaque fur area. Stats are
 * placeholders derived from the manifest floor/tier/template;
 * Aincrad floor scaling applies on top when spawned there.
 * No natural-spawn placement: Aincrad floor pools + eggs.
 */
public class MammalMobEntity extends Monster {

    public enum Template { WOLF, BOAR, RABBIT }

    public enum Kind {
        WILD_FOX("wild_fox", 3, 0, Template.WOLF, 0x907050, 0xC09070),
        EVENING_MIST_WILD_FOX("evening_mist_wild_fox", 3, 1, Template.WOLF, 0x303040, 0x504060),
        STOUT_HORN_WILD_FOX("stout_horn_wild_fox", 3, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        GIANT_FOREST_LORD_WILD_FOX("giant_forest_lord_wild_fox", 3, 3, Template.WOLF, 0xF0E080, 0xA08070),
        RIVER_OTTER("river_otter", 4, 0, Template.WOLF, 0x907050, 0xC09070),
        CLEAR_STREAM_RIVER_OTTER("clear_stream_river_otter", 4, 1, Template.WOLF, 0x806040, 0xB08060),
        FANG_ARMOR_RIVER_OTTER("fang_armor_river_otter", 4, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        WATERWAY_LORD_RIVER_OTTER("waterway_lord_river_otter", 4, 3, Template.WOLF, 0xF0E080, 0xA08070),
        GIANT_RAT("giant_rat", 5, 0, Template.WOLF, 0x907050, 0xC09070),
        MOSS_STONE_GIANT_RAT("moss_stone_giant_rat", 5, 1, Template.WOLF, 0x60A040, 0x80D060),
        STEEL_CLAW_GIANT_RAT("steel_claw_giant_rat", 5, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        RUINS_LORD_GIANT_RAT("ruins_lord_giant_rat", 5, 3, Template.WOLF, 0xF0E080, 0xA08070),
        WILDCAT("wildcat", 7, 0, Template.WOLF, 0x907050, 0xC09070),
        BAMBOO_SHADOW_WILDCAT("bamboo_shadow_wildcat", 7, 1, Template.WOLF, 0x303040, 0x504060),
        FANG_ARMOR_WILDCAT("fang_armor_wildcat", 7, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        BAMBOO_FOREST_LORD_WILDCAT("bamboo_forest_lord_wildcat", 7, 3, Template.WOLF, 0xF0E080, 0xA08070),
        BAMBOO_SPEAR_MONKEY("bamboo_spear_monkey", 7, 0, Template.WOLF, 0x907050, 0xC09070),
        BAMBOO_SHADOW_BAMBOO_SPEAR_MONKEY("bamboo_shadow_bamboo_spear_monkey", 7, 1, Template.WOLF, 0x303040, 0x504060),
        STEEL_CLAW_BAMBOO_SPEAR_MONKEY("steel_claw_bamboo_spear_monkey", 7, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        BAMBOO_FOREST_CALAMITY_BAMBOO_SPEAR_MONKEY("bamboo_forest_calamity_bamboo_spear_monkey", 7, 3, Template.WOLF, 0xF0E080, 0xA08070),
        GRIZZLY("grizzly", 9, 0, Template.WOLF, 0x907050, 0xC09070),
        RED_SOIL_GRIZZLY("red_soil_grizzly", 9, 1, Template.WOLF, 0xD04030, 0xF06040),
        STOUT_HORN_GRIZZLY("stout_horn_grizzly", 9, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        CANYON_LORD_GRIZZLY("canyon_lord_grizzly", 9, 3, Template.WOLF, 0xF0E080, 0xA08070),
        MARSH_WOLF("marsh_wolf", 11, 0, Template.WOLF, 0x60B050, 0x90E070),
        MARSH_MIST_MARSH_WOLF("marsh_mist_marsh_wolf", 11, 1, Template.WOLF, 0x60A040, 0x80D060),
        STEEL_CLAW_MARSH_WOLF("steel_claw_marsh_wolf", 11, 2, Template.WOLF, 0x70C060, 0xE0F0F0),
        REED_FIELD_LORD_MARSH_WOLF("reed_field_lord_marsh_wolf", 11, 3, Template.WOLF, 0xF0E080, 0x80C060),
        BLACK_PANTHER("black_panther", 12, 0, Template.WOLF, 0x404050, 0x605070),
        HEAVY_RAIN_BLACK_PANTHER("heavy_rain_black_panther", 12, 1, Template.WOLF, 0x303040, 0x504060),
        STOUT_HORN_BLACK_PANTHER("stout_horn_black_panther", 12, 2, Template.WOLF, 0x504060, 0xE0F0F0),
        RAINFOREST_LORD_BLACK_PANTHER("rainforest_lord_black_panther", 12, 3, Template.WOLF, 0xF0E080, 0x605070),
        CAVE_BEAR("cave_bear", 13, 0, Template.WOLF, 0x907050, 0xC09070),
        POISON_SPORE_CAVE_BEAR("poison_spore_cave_bear", 13, 1, Template.WOLF, 0x60A040, 0x80D060),
        FANG_ARMOR_CAVE_BEAR("fang_armor_cave_bear", 13, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        MYCELIUM_CAVE_LORD_CAVE_BEAR("mycelium_cave_lord_cave_bear", 13, 3, Template.WOLF, 0xF0E080, 0xA08070),
        MUD_PIG("mud_pig", 14, 0, Template.BOAR, 0x907050, 0xC09070),
        MIRE_MUD_PIG("mire_mud_pig", 14, 1, Template.BOAR, 0x806040, 0xB08060),
        STEEL_CLAW_MUD_PIG("steel_claw_mud_pig", 14, 2, Template.BOAR, 0xB0B0C0, 0xE0F0F0),
        PEATLAND_LORD_MUD_PIG("peatland_lord_mud_pig", 14, 3, Template.BOAR, 0xF0E080, 0xA08070),
        HORNED_STAG("horned_stag", 16, 0, Template.WOLF, 0x907050, 0xC09070),
        DEEP_GREEN_HORNED_STAG("deep_green_horned_stag", 16, 1, Template.WOLF, 0x60A040, 0x80D060),
        FANG_ARMOR_HORNED_STAG("fang_armor_horned_stag", 16, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        SEA_OF_TREES_LORD_HORNED_STAG("sea_of_trees_lord_horned_stag", 16, 3, Template.WOLF, 0xF0E080, 0xA08070),
        HONEY_BEAR("honey_bear", 18, 0, Template.WOLF, 0x907050, 0xC09070),
        POLLEN_HONEY_BEAR("pollen_honey_bear", 18, 1, Template.WOLF, 0x806040, 0xB08060),
        STOUT_HORN_HONEY_BEAR("stout_horn_honey_bear", 18, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        FLOWER_GARDEN_LORD_HONEY_BEAR("flower_garden_lord_honey_bear", 18, 3, Template.WOLF, 0xF0E080, 0xA08070),
        SAND_FOX("sand_fox", 21, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        HOT_SAND_SAND_FOX("hot_sand_sand_fox", 21, 1, Template.WOLF, 0x90A0B0, 0xC0D0E0),
        STOUT_HORN_SAND_FOX("stout_horn_sand_fox", 21, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        DUNE_LORD_SAND_FOX("dune_lord_sand_fox", 21, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        HYENA("hyena", 22, 0, Template.WOLF, 0x907050, 0xC09070),
        SANDSTORM_HYENA("sandstorm_hyena", 22, 1, Template.WOLF, 0x90A0B0, 0xC0D0E0),
        FANG_ARMOR_HYENA("fang_armor_hyena", 22, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        CARAVAN_ROUTE_LORD_HYENA("caravan_route_lord_hyena", 22, 3, Template.WOLF, 0xF0E080, 0xA08070),
        SALT_HORN_OX("salt_horn_ox", 23, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        SALT_CRYSTAL_SALT_HORN_OX("salt_crystal_salt_horn_ox", 23, 1, Template.WOLF, 0x90A0B0, 0xC0D0E0),
        STEEL_CLAW_SALT_HORN_OX("steel_claw_salt_horn_ox", 23, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        SALT_LAKE_LORD_SALT_HORN_OX("salt_lake_lord_salt_horn_ox", 23, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        BURROW_RAT("burrow_rat", 24, 0, Template.WOLF, 0x907050, 0xC09070),
        RUMBLE_BURROW_RAT("rumble_burrow_rat", 24, 1, Template.WOLF, 0x806040, 0xB08060),
        STOUT_HORN_BURROW_RAT("stout_horn_burrow_rat", 24, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        GROTTO_LORD_BURROW_RAT("grotto_lord_burrow_rat", 24, 3, Template.WOLF, 0xF0E080, 0xA08070),
        WAR_BOAR("war_boar", 25, 0, Template.BOAR, 0x907050, 0xC09070),
        WAR_DUST_WAR_BOAR("war_dust_war_boar", 25, 1, Template.BOAR, 0x806040, 0xB08060),
        FANG_ARMOR_WAR_BOAR("fang_armor_war_boar", 25, 2, Template.BOAR, 0xA07060, 0xE0F0F0),
        RUINED_CASTLE_LORD_WAR_BOAR("ruined_castle_lord_war_boar", 25, 3, Template.BOAR, 0xF0E080, 0xA08070),
        SAND_CAMEL("sand_camel", 27, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        HEAT_HAZE_SAND_CAMEL("heat_haze_sand_camel", 27, 1, Template.WOLF, 0xD04030, 0xF06040),
        STOUT_HORN_SAND_CAMEL("stout_horn_sand_camel", 27, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        HOT_SAND_LORD_SAND_CAMEL("hot_sand_lord_sand_camel", 27, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        ROCK_SHEEP("rock_sheep", 28, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        SANDSTONE_ROCK_SHEEP("sandstone_rock_sheep", 28, 1, Template.WOLF, 0x90A0B0, 0xC0D0E0),
        FANG_ARMOR_ROCK_SHEEP("fang_armor_rock_sheep", 28, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        STONE_PILLARS_LORD_ROCK_SHEEP("stone_pillars_lord_rock_sheep", 28, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        GOLDEN_LION("golden_lion", 30, 0, Template.WOLF, 0xF0C040, 0xF0F060),
        SCORCHING_SUN_GOLDEN_LION("scorching_sun_golden_lion", 30, 1, Template.WOLF, 0xD04030, 0xF06040),
        STOUT_HORN_GOLDEN_LION("stout_horn_golden_lion", 30, 2, Template.WOLF, 0xF0D050, 0xE0F0F0),
        SUN_TEMPLE_LORD_GOLDEN_LION("sun_temple_lord_golden_lion", 30, 3, Template.WOLF, 0xF0E080, 0xF0D060),
        ORE_MOLE("ore_mole", 31, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        BLACK_ORE_ORE_MOLE("black_ore_ore_mole", 31, 1, Template.WOLF, 0x303040, 0x504060),
        FANG_ARMOR_ORE_MOLE("fang_armor_ore_mole", 31, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        ABANDONED_MINE_LORD_ORE_MOLE("abandoned_mine_lord_ore_mole", 31, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        COPPER_HORN_RABBIT("copper_horn_rabbit", 32, 0, Template.RABBIT, 0xA0A0B0, 0xD0E0F0),
        COPPER_COPPER_HORN_RABBIT("copper_copper_horn_rabbit", 32, 1, Template.RABBIT, 0xD04030, 0xF06040),
        STEEL_CLAW_COPPER_HORN_RABBIT("steel_claw_copper_horn_rabbit", 32, 2, Template.RABBIT, 0xB0B0C0, 0xE0F0F0),
        COPPER_VEIN_LORD_COPPER_HORN_RABBIT("copper_vein_lord_copper_horn_rabbit", 32, 3, Template.RABBIT, 0xF0E080, 0xB0C0D0),
        COAL_EATER_HOUND("coal_eater_hound", 35, 0, Template.WOLF, 0x907050, 0xC09070),
        FURNACE_FIRE_COAL_EATER_HOUND("furnace_fire_coal_eater_hound", 35, 1, Template.WOLF, 0xD04030, 0xF06040),
        STEEL_CLAW_COAL_EATER_HOUND("steel_claw_coal_eater_hound", 35, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        FORGE_TOWN_LORD_COAL_EATER_HOUND("forge_town_lord_coal_eater_hound", 35, 3, Template.WOLF, 0xF0E080, 0xA08070),
        FANG_TIGER("fang_tiger", 36, 0, Template.WOLF, 0x907050, 0xC09070),
        ANCIENT_FANG_TIGER("ancient_fang_tiger", 36, 1, Template.WOLF, 0x806040, 0xB08060),
        STOUT_HORN_FANG_TIGER("stout_horn_fang_tiger", 36, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        FOSSIL_LAYER_LORD_FANG_TIGER("fossil_layer_lord_fang_tiger", 36, 3, Template.WOLF, 0xF0E080, 0xA08070),
        CHAIN_WOLF("chain_wolf", 37, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        IRON_CHAIN_CHAIN_WOLF("iron_chain_chain_wolf", 37, 1, Template.WOLF, 0x90A0B0, 0xC0D0E0),
        FANG_ARMOR_CHAIN_WOLF("fang_armor_chain_wolf", 37, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        PRISON_LORD_CHAIN_WOLF("prison_lord_chain_wolf", 37, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        IRON_RAT("iron_rat", 38, 0, Template.WOLF, 0xA0A0B0, 0xD0E0F0),
        SOOT_SMOKE_IRON_RAT("soot_smoke_iron_rat", 38, 1, Template.WOLF, 0x90A0B0, 0xC0D0E0),
        STEEL_CLAW_IRON_RAT("steel_claw_iron_rat", 38, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        ABANDONED_LINE_LORD_IRON_RAT("abandoned_line_lord_iron_rat", 38, 3, Template.WOLF, 0xF0E080, 0xB0C0D0),
        OBSIDIAN_BEAR("obsidian_bear", 39, 0, Template.WOLF, 0x404050, 0x605070),
        OBSIDIAN_OBSIDIAN_BEAR("obsidian_obsidian_bear", 39, 1, Template.WOLF, 0x303040, 0x504060),
        STOUT_HORN_OBSIDIAN_BEAR("stout_horn_obsidian_bear", 39, 2, Template.WOLF, 0x504060, 0xE0F0F0),
        OBSIDIAN_CAVE_LORD_OBSIDIAN_BEAR("obsidian_cave_lord_obsidian_bear", 39, 3, Template.WOLF, 0xF0E080, 0x605070),
        SUBTERRANEAN_OX("subterranean_ox", 40, 0, Template.WOLF, 0x907050, 0xC09070),
        VEIN_SUBTERRANEAN_OX("vein_subterranean_ox", 40, 1, Template.WOLF, 0x806040, 0xB08060),
        FANG_ARMOR_SUBTERRANEAN_OX("fang_armor_subterranean_ox", 40, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        UNDERWORLD_KINGDOM_LORD_SUBTERRANEAN_OX("underworld_kingdom_lord_subterranean_ox", 40, 3, Template.WOLF, 0xF0E080, 0xA08070),
        SNOW_WOLF("snow_wolf", 41, 0, Template.WOLF, 0x907050, 0xC09070),
        POWDER_SNOW_SNOW_WOLF("powder_snow_snow_wolf", 41, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        STEEL_CLAW_SNOW_WOLF("steel_claw_snow_wolf", 41, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        SNOWFIELD_LORD_SNOW_WOLF("snowfield_lord_snow_wolf", 41, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        SNOW_RABBIT_BEAST("snow_rabbit_beast", 41, 0, Template.RABBIT, 0x90D0F0, 0xC0F0F0),
        POWDER_SNOW_SNOW_RABBIT_BEAST("powder_snow_snow_rabbit_beast", 41, 1, Template.RABBIT, 0x80C0E0, 0xB0F0F0),
        STOUT_HORN_SNOW_RABBIT_BEAST("stout_horn_snow_rabbit_beast", 41, 2, Template.RABBIT, 0xA0E0F0, 0xE0F0F0),
        SNOWFIELD_CALAMITY_SNOW_RABBIT_BEAST("snowfield_calamity_snow_rabbit_beast", 41, 3, Template.RABBIT, 0xF0E080, 0xA0F0F0),
        SNOW_LEOPARD("snow_leopard", 42, 0, Template.WOLF, 0x90D0F0, 0xC0F0F0),
        RIME_SNOW_LEOPARD("rime_snow_leopard", 42, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        STOUT_HORN_SNOW_LEOPARD("stout_horn_snow_leopard", 42, 2, Template.WOLF, 0xA0E0F0, 0xE0F0F0),
        CONIFER_FOREST_LORD_SNOW_LEOPARD("conifer_forest_lord_snow_leopard", 42, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        GLACIER_SEAL("glacier_seal", 43, 0, Template.WOLF, 0x90D0F0, 0xC0F0F0),
        THIN_ICE_GLACIER_SEAL("thin_ice_glacier_seal", 43, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        FANG_ARMOR_GLACIER_SEAL("fang_armor_glacier_seal", 43, 2, Template.WOLF, 0xA0E0F0, 0xE0F0F0),
        ICE_LAKE_LORD_GLACIER_SEAL("ice_lake_lord_glacier_seal", 43, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        SNOWFIELD_YAK("snowfield_yak", 44, 0, Template.WOLF, 0x90D0F0, 0xC0F0F0),
        FROST_WALL_SNOWFIELD_YAK("frost_wall_snowfield_yak", 44, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        STEEL_CLAW_SNOWFIELD_YAK("steel_claw_snowfield_yak", 44, 2, Template.WOLF, 0xA0E0F0, 0xE0F0F0),
        SNOW_FORT_LORD_SNOWFIELD_YAK("snow_fort_lord_snowfield_yak", 44, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        SNOW_GOAT("snow_goat", 45, 0, Template.WOLF, 0x90D0F0, 0xC0F0F0),
        AVALANCHE_SNOW_GOAT("avalanche_snow_goat", 45, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        STOUT_HORN_SNOW_GOAT("stout_horn_snow_goat", 45, 2, Template.WOLF, 0xA0E0F0, 0xE0F0F0),
        WHITE_PEAK_LORD_SNOW_GOAT("white_peak_lord_snow_goat", 45, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        ICE_CLAW_BEAR("ice_claw_bear", 46, 0, Template.WOLF, 0x90D0F0, 0xC0F0F0),
        ICICLE_ICE_CLAW_BEAR("icicle_ice_claw_bear", 46, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        FANG_ARMOR_ICE_CLAW_BEAR("fang_armor_ice_claw_bear", 46, 2, Template.WOLF, 0xA0E0F0, 0xE0F0F0),
        ICE_CAVE_LORD_ICE_CLAW_BEAR("ice_cave_lord_ice_claw_bear", 46, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        FOREST_WOLF("forest_wolf", 47, 0, Template.WOLF, 0x907050, 0xC09070),
        POLAR_NIGHT_FOREST_WOLF("polar_night_forest_wolf", 47, 1, Template.WOLF, 0x303040, 0x504060),
        STEEL_CLAW_FOREST_WOLF("steel_claw_forest_wolf", 47, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        POLAR_NIGHT_LORD_FOREST_WOLF("polar_night_lord_forest_wolf", 47, 3, Template.WOLF, 0xF0E080, 0x605070),
        HELLHOUND("hellhound", 51, 0, Template.WOLF, 0x907050, 0xC09070),
        SEARING_HELLHOUND("searing_hellhound", 51, 1, Template.WOLF, 0xD04030, 0xF06040),
        STOUT_HORN_HELLHOUND("stout_horn_hellhound", 51, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        VOLCANO_FOOT_LORD_HELLHOUND("volcano_foot_lord_hellhound", 51, 3, Template.WOLF, 0xF0E080, 0xF07050),
        ASH_WOLF("ash_wolf", 53, 0, Template.WOLF, 0x907050, 0xC09070),
        EMBER_ASH_WOLF("ember_ash_wolf", 53, 1, Template.WOLF, 0x806040, 0xB08060),
        STEEL_CLAW_ASH_WOLF("steel_claw_ash_wolf", 53, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        ASH_FOREST_LORD_ASH_WOLF("ash_forest_lord_ash_wolf", 53, 3, Template.WOLF, 0xF0E080, 0xA08070),
        RED_FUR_MONKEY("red_fur_monkey", 54, 0, Template.WOLF, 0xE05040, 0xF07050),
        STEAM_RED_FUR_MONKEY("steam_red_fur_monkey", 54, 1, Template.WOLF, 0xD04030, 0xF06040),
        STOUT_HORN_RED_FUR_MONKEY("stout_horn_red_fur_monkey", 54, 2, Template.WOLF, 0xF06040, 0xE0F0F0),
        FUMAROLE_VALLEY_LORD_RED_FUR_MONKEY("fumarole_valley_lord_red_fur_monkey", 54, 3, Template.WOLF, 0xF0E080, 0xF07050),
        ARMORED_BEAR("armored_bear", 55, 0, Template.WOLF, 0x907050, 0xC09070),
        RED_HOT_ARMORED_BEAR("red_hot_armored_bear", 55, 1, Template.WOLF, 0xD04030, 0xF06040),
        FANG_ARMOR_ARMORED_BEAR("fang_armor_armored_bear", 55, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        BRONZE_CASTLE_LORD_ARMORED_BEAR("bronze_castle_lord_armored_bear", 55, 3, Template.WOLF, 0xF0E080, 0xF07050),
        IRONCLAD_RHINO("ironclad_rhino", 58, 0, Template.BOAR, 0xA0A0B0, 0xD0E0F0),
        BLACK_IRON_IRONCLAD_RHINO("black_iron_ironclad_rhino", 58, 1, Template.BOAR, 0x303040, 0x504060),
        FANG_ARMOR_IRONCLAD_RHINO("fang_armor_ironclad_rhino", 58, 2, Template.BOAR, 0xB0B0C0, 0xE0F0F0),
        BLACK_IRON_FOUNDRY_LORD_IRONCLAD_RHINO("black_iron_foundry_lord_ironclad_rhino", 58, 3, Template.BOAR, 0xF0E080, 0x605070),
        VOLCANO_OX("volcano_ox", 60, 0, Template.WOLF, 0xE05040, 0xF07050),
        ERUPTING_VOLCANO_OX("erupting_volcano_ox", 60, 1, Template.WOLF, 0xD04030, 0xF06040),
        STOUT_HORN_VOLCANO_OX("stout_horn_volcano_ox", 60, 2, Template.WOLF, 0xF06040, 0xE0F0F0),
        GREAT_CRATER_LORD_VOLCANO_OX("great_crater_lord_volcano_ox", 60, 3, Template.WOLF, 0xF0E080, 0xF07050),
        CLOUD_SHEEP("cloud_sheep", 66, 0, Template.WOLF, 0x907050, 0xC09070),
        FLOATING_CLOUD_CLOUD_SHEEP("floating_cloud_cloud_sheep", 66, 1, Template.WOLF, 0x806040, 0xB08060),
        STOUT_HORN_CLOUD_SHEEP("stout_horn_cloud_sheep", 66, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        FLOATING_ISLAND_LORD_CLOUD_SHEEP("floating_island_lord_cloud_sheep", 66, 3, Template.WOLF, 0xF0E080, 0xA08070),
        GALE_RABBIT("gale_rabbit", 67, 0, Template.RABBIT, 0x8070D0, 0xB090F0),
        GALE_GALE_RABBIT("gale_gale_rabbit", 67, 1, Template.RABBIT, 0x7060C0, 0xA080F0),
        FANG_ARMOR_GALE_RABBIT("fang_armor_gale_rabbit", 67, 2, Template.RABBIT, 0x9070E0, 0xE0F0F0),
        WINDMILL_HILL_LORD_GALE_RABBIT("windmill_hill_lord_gale_rabbit", 67, 3, Template.RABBIT, 0xF0E080, 0x9080E0),
        THUNDER_LEOPARD("thunder_leopard", 68, 0, Template.WOLF, 0x8070D0, 0xB090F0),
        LIGHTNING_THUNDER_LEOPARD("lightning_thunder_leopard", 68, 1, Template.WOLF, 0x7060C0, 0xA080F0),
        STEEL_CLAW_THUNDER_LEOPARD("steel_claw_thunder_leopard", 68, 2, Template.WOLF, 0x9070E0, 0xE0F0F0),
        THUNDERCLOUD_LORD_THUNDER_LEOPARD("thundercloud_lord_thunder_leopard", 68, 3, Template.WOLF, 0xF0E080, 0x9080E0),
        WHITE_DEER("white_deer", 70, 0, Template.WOLF, 0x90D0F0, 0xC0F0F0),
        STORM_WHITE_DEER("storm_white_deer", 70, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        FANG_ARMOR_WHITE_DEER("fang_armor_white_deer", 70, 2, Template.WOLF, 0xA0E0F0, 0xE0F0F0),
        SKY_GARDEN_LORD_WHITE_DEER("sky_garden_lord_white_deer", 70, 3, Template.WOLF, 0xF0E080, 0xA0F0F0),
        GRAVE_RAIDER_HOUND("grave_raider_hound", 71, 0, Template.WOLF, 0x907050, 0xC09070),
        GRAVE_SOIL_GRAVE_RAIDER_HOUND("grave_soil_grave_raider_hound", 71, 1, Template.WOLF, 0x806040, 0xB08060),
        STEEL_CLAW_GRAVE_RAIDER_HOUND("steel_claw_grave_raider_hound", 71, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        GRAVEYARD_LORD_GRAVE_RAIDER_HOUND("graveyard_lord_grave_raider_hound", 71, 3, Template.WOLF, 0xF0E080, 0xA08070),
        MIST_CAT("mist_cat", 72, 0, Template.WOLF, 0x404050, 0x605070),
        DENSE_FOG_MIST_CAT("dense_fog_mist_cat", 72, 1, Template.WOLF, 0x303040, 0x504060),
        STOUT_HORN_MIST_CAT("stout_horn_mist_cat", 72, 2, Template.WOLF, 0x504060, 0xE0F0F0),
        MIST_TOWN_LORD_MIST_CAT("mist_town_lord_mist_cat", 72, 3, Template.WOLF, 0xF0E080, 0x605070),
        BLACK_GOAT("black_goat", 76, 0, Template.WOLF, 0x404050, 0x605070),
        CURSE_BOUND_BLACK_GOAT("curse_bound_black_goat", 76, 1, Template.WOLF, 0x303040, 0x504060),
        FANG_ARMOR_BLACK_GOAT("fang_armor_black_goat", 76, 2, Template.WOLF, 0x504060, 0xE0F0F0),
        CURSED_FOREST_LORD_BLACK_GOAT("cursed_forest_lord_black_goat", 76, 3, Template.WOLF, 0xF0E080, 0x605070),
        BAKE_TANUKI("bake_tanuki", 78, 0, Template.WOLF, 0x907050, 0xC09070),
        DARK_SHADOW_BAKE_TANUKI("dark_shadow_bake_tanuki", 78, 1, Template.WOLF, 0x303040, 0x504060),
        STOUT_HORN_BAKE_TANUKI("stout_horn_bake_tanuki", 78, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        BLACK_MARKET_LORD_BAKE_TANUKI("black_market_lord_bake_tanuki", 78, 3, Template.WOLF, 0xF0E080, 0x605070),
        GOLD_HORN_STAG("gold_horn_stag", 82, 0, Template.WOLF, 0xF0C040, 0xF0F060),
        SUNLIGHT_GOLD_HORN_STAG("sunlight_gold_horn_stag", 82, 1, Template.WOLF, 0xE0B040, 0xF0F050),
        FANG_ARMOR_GOLD_HORN_STAG("fang_armor_gold_horn_stag", 82, 2, Template.WOLF, 0xF0D050, 0xE0F0F0),
        LIGHT_GARDEN_LORD_GOLD_HORN_STAG("light_garden_lord_gold_horn_stag", 82, 3, Template.WOLF, 0xF0E080, 0xF0D060),
        STAR_FOX("star_fox", 84, 0, Template.WOLF, 0x8070D0, 0xB090F0),
        STARLIGHT_STAR_FOX("starlight_star_fox", 84, 1, Template.WOLF, 0xE0B040, 0xF0F050),
        STOUT_HORN_STAR_FOX("stout_horn_star_fox", 84, 2, Template.WOLF, 0x9070E0, 0xE0F0F0),
        STAR_CORRIDOR_LORD_STAR_FOX("star_corridor_lord_star_fox", 84, 3, Template.WOLF, 0xF0E080, 0x9080E0),
        TWILIGHT_WOLF("twilight_wolf", 86, 0, Template.WOLF, 0x907050, 0xC09070),
        TWILIGHT_TWILIGHT_WOLF("twilight_twilight_wolf", 86, 1, Template.WOLF, 0x806040, 0xB08060),
        STEEL_CLAW_TWILIGHT_WOLF("steel_claw_twilight_wolf", 86, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        TWILIGHT_PALACE_LORD_TWILIGHT_WOLF("twilight_palace_lord_twilight_wolf", 86, 3, Template.WOLF, 0xF0E080, 0xA08070),
        MIRROR_LEOPARD("mirror_leopard", 87, 0, Template.WOLF, 0x907050, 0xC09070),
        MIRROR_MIRROR_LEOPARD("mirror_mirror_leopard", 87, 1, Template.WOLF, 0x806040, 0xB08060),
        STOUT_HORN_MIRROR_LEOPARD("stout_horn_mirror_leopard", 87, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        MIRROR_HALL_LORD_MIRROR_LEOPARD("mirror_hall_lord_mirror_leopard", 87, 3, Template.WOLF, 0xF0E080, 0xA08070),
        VOID_WOLF("void_wolf", 91, 0, Template.WOLF, 0x404050, 0x605070),
        VOID_VOID_WOLF("void_void_wolf", 91, 1, Template.WOLF, 0x303040, 0x504060),
        FANG_ARMOR_VOID_WOLF("fang_armor_void_wolf", 91, 2, Template.WOLF, 0x504060, 0xE0F0F0),
        RIFT_LORD_VOID_WOLF("rift_lord_void_wolf", 91, 3, Template.WOLF, 0xF0E080, 0x605070),
        INVERSE_HORN_STAG("inverse_horn_stag", 92, 0, Template.WOLF, 0x907050, 0xC09070),
        INVERTED_INVERSE_HORN_STAG("inverted_inverse_horn_stag", 92, 1, Template.WOLF, 0x806040, 0xB08060),
        STEEL_CLAW_INVERSE_HORN_STAG("steel_claw_inverse_horn_stag", 92, 2, Template.WOLF, 0xB0B0C0, 0xE0F0F0),
        INVERTED_FOREST_LORD_INVERSE_HORN_STAG("inverted_forest_lord_inverse_horn_stag", 92, 3, Template.WOLF, 0xF0E080, 0xA08070),
        SILENT_CAT("silent_cat", 93, 0, Template.WOLF, 0x907050, 0xC09070),
        SILENT_SILENT_CAT("silent_silent_cat", 93, 1, Template.WOLF, 0x303040, 0x504060),
        STOUT_HORN_SILENT_CAT("stout_horn_silent_cat", 93, 2, Template.WOLF, 0xA07060, 0xE0F0F0),
        SILENT_CITY_LORD_SILENT_CAT("silent_city_lord_silent_cat", 93, 3, Template.WOLF, 0xF0E080, 0x605070),
        BLOOD_FANG_TIGER("blood_fang_tiger", 94, 0, Template.WOLF, 0xE05040, 0xF07050),
        BLOOD_CRYSTAL_BLOOD_FANG_TIGER("blood_crystal_blood_fang_tiger", 94, 1, Template.WOLF, 0xD04030, 0xF06040),
        FANG_ARMOR_BLOOD_FANG_TIGER("fang_armor_blood_fang_tiger", 94, 2, Template.WOLF, 0xF06040, 0xE0F0F0),
        BLOOD_CRYSTAL_FIELD_LORD_BLOOD_FANG_TIGER("blood_crystal_field_lord_blood_fang_tiger", 94, 3, Template.WOLF, 0xF0E080, 0xF07050),
        CLOCK_RABBIT("clock_rabbit", 95, 0, Template.RABBIT, 0x8070D0, 0xB090F0),
        TIME_TRAVELER_CLOCK_RABBIT("time_traveler_clock_rabbit", 95, 1, Template.RABBIT, 0x7060C0, 0xA080F0),
        STEEL_CLAW_CLOCK_RABBIT("steel_claw_clock_rabbit", 95, 2, Template.RABBIT, 0x9070E0, 0xE0F0F0),
        TIME_CORRIDOR_LORD_CLOCK_RABBIT("time_corridor_lord_clock_rabbit", 95, 3, Template.RABBIT, 0xF0E080, 0x9080E0),
        TWIN_SHADOW_WOLF("twin_shadow_wolf", 99, 0, Template.WOLF, 0x404050, 0x605070),
        WHITE_NIGHT_TWIN_SHADOW_WOLF("white_night_twin_shadow_wolf", 99, 1, Template.WOLF, 0x80C0E0, 0xB0F0F0),
        STOUT_HORN_TWIN_SHADOW_WOLF("stout_horn_twin_shadow_wolf", 99, 2, Template.WOLF, 0x504060, 0xE0F0F0),
        BLACK_WHITE_GATE_LORD_TWIN_SHADOW_WOLF("black_white_gate_lord_twin_shadow_wolf", 99, 3, Template.WOLF, 0xF0E080, 0xA0F0F0);

        private final String id;
        private final int floor;
        private final int tier;
        private final Template template;
        private final int eggBg;
        private final int eggSpot;

        Kind(String id, int floor, int tier, Template template,
             int eggBg, int eggSpot) {
            this.id = id;
            this.floor = floor;
            this.tier = tier;
            this.template = template;
            this.eggBg = eggBg;
            this.eggSpot = eggSpot;
        }

        public String id() { return id; }
        public int floor() { return floor; }
        public int tier() { return tier; }
        public Template template() { return template; }
        public int eggBg() { return eggBg; }
        public int eggSpot() { return eggSpot; }
        public boolean isLord() { return tier >= 3; }

        public float scale() {
            return isLord() ? 1.30F : tier == 2 ? 1.08F : 1.0F;
        }

        public float width() {
            return (switch (template) {
                case BOAR -> 1.1F;
                case RABBIT -> 0.6F;
                default -> 0.9F;
            }) * scale();
        }

        public float height() {
            return (switch (template) {
                case BOAR -> 1.2F;
                case RABBIT -> 0.9F;
                default -> 1.35F;
            }) * scale();
        }

        public double hp() {
            double base = 24.0 + floor * 1.0;
            double tierMult = switch (tier) {
                case 1 -> 1.35;
                case 2 -> 1.8;
                case 3 -> 4.0;
                default -> 1.0;
            };
            double tmplMult = switch (template) {
                case BOAR -> 1.25;
                case RABBIT -> 0.65;
                default -> 1.0;
            };
            return base * tierMult * tmplMult;
        }

        public double attack() {
            double base = 4.5 + floor * 0.08 + tier * 1.2
                    + (isLord() ? 2.5 : 0.0);
            return base * switch (template) {
                case BOAR -> 1.1;
                case RABBIT -> 0.8;
                default -> 1.0;
            };
        }

        public double armor() {
            return tier * 1.5 + floor / 30.0
                    + (template == Template.BOAR ? 2.0 : 0.0);
        }

        public double speed() {
            double base = switch (template) {
                case BOAR -> 0.33;
                case RABBIT -> 0.44;
                default -> 0.38;
            };
            return isLord() ? base - 0.02 : base;
        }

        public int xp() {
            return 5 + floor / 4 + tier * 5 + (isLord() ? 35 : 0);
        }
    }

    /** Ticks the client attack pose plays for (synced). */
    public static final int ATTACK_TICKS = 12;

    private static final EntityDataAccessor<Integer> DATA_ATTACK_TICKS =
            SynchedEntityData.defineId(MammalMobEntity.class,
                    EntityDataSerializers.INT);

    private final Kind kind;

    public MammalMobEntity(EntityType<? extends Monster> type,
                           Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        registerGoals(); // fix293: see SaoNpcEntity
        this.xpReward = kind.xp();
    }

    public Kind kind() {
        return kind;
    }

    public int getAttackTicks() {
        return entityData.get(DATA_ATTACK_TICKS);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ATTACK_TICKS, 0);
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.hp())
                .add(Attributes.ATTACK_DAMAGE, kind.attack())
                .add(Attributes.MOVEMENT_SPEED, kind.speed())
                .add(Attributes.ARMOR, kind.armor())
                .add(Attributes.FOLLOW_RANGE,
                        kind.isLord() ? 48.0 : 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        kind.tier() * 0.12
                                + (kind.template() == Template.BOAR
                                        ? 0.2 : 0.0));
    }

    @Override
    protected void registerGoals() {
        if (kind == null) {
            return; // super-constructor call; see constructor
        }
        this.goalSelector.addGoal(0, new FloatGoal(this));
        if (kind.template() != Template.BOAR) {
            this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.4F));
        }
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this,
                kind.template() == Template.RABBIT ? 1.05 : 1.15, true));
        this.goalSelector.addGoal(5,
                new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this,
                Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && getAttackTicks() > 0) {
            entityData.set(DATA_ATTACK_TICKS, getAttackTicks() - 1);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) {
            entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
            if (target instanceof LivingEntity living) {
                String id = kind.id();
                // Placeholder bite effects by name theme.
                if (id.contains("flame") || id.contains("fire")
                        || id.contains("hell") || id.contains("volcano")
                        || id.contains("lava") || id.contains("ember")
                        || id.contains("coal_eater")) {
                    living.setSecondsOnFire(3);
                } else if (id.contains("frost") || id.contains("ice")
                        || id.contains("snow") || id.contains("glacier")) {
                    living.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                } else if (id.contains("poison")) {
                    living.addEffect(new MobEffectInstance(
                            MobEffects.POISON, 80, 0));
                } else if (id.contains("thunder") || id.contains("blood")) {
                    living.addEffect(new MobEffectInstance(
                            MobEffects.WEAKNESS, 80, 0));
                }
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // Pack alert: same family (4 tiers, manifest order)
        // nearby turns on the attacker.
        if (hurt && !level().isClientSide
                && source.getEntity() instanceof LivingEntity attacker
                && attacker.isAlive()) {
            int family = kind.ordinal() / 4;
            for (MammalMobEntity other : level().getEntitiesOfClass(
                    MammalMobEntity.class, getBoundingBox().inflate(16.0),
                    e -> e != this && e.isAlive()
                            && e.kind().ordinal() / 4 == family
                            && e.getTarget() == null)) {
                other.setTarget(attacker);
            }
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        spawnAtLocation(new ItemStack(Items.LEATHER,
                1 + random.nextInt(2 + looting)));
        switch (kind.template()) {
            case BOAR -> spawnAtLocation(new ItemStack(Items.PORKCHOP,
                    1 + random.nextInt(2 + looting)));
            case RABBIT -> {
                spawnAtLocation(new ItemStack(Items.RABBIT,
                        1 + random.nextInt(1 + looting)));
                if (random.nextFloat() < 0.4F) {
                    spawnAtLocation(new ItemStack(Items.RABBIT_HIDE,
                            1 + random.nextInt(1 + looting)));
                }
            }
            default -> {
                if (random.nextFloat() < 0.6F) {
                    spawnAtLocation(new ItemStack(Items.BONE,
                            1 + random.nextInt(1 + looting)));
                }
            }
        }
        if (kind.id().contains("golden") || kind.id().contains("gold_")) {
            spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                    1 + random.nextInt(3 + looting)));
        }
        if (kind.isLord()) {
            com.example.saomod.currency.ColManager
                    .rewardFromCredits(this, source,
                            8 + random.nextInt(9 + looting * 2),
                            false);
            spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                    2 + random.nextInt(3 + looting)));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return switch (kind.template()) {
            case BOAR -> SoundEvents.HOGLIN_AMBIENT;
            case RABBIT -> SoundEvents.RABBIT_AMBIENT;
            default -> SoundEvents.WOLF_GROWL;
        };
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (kind.template()) {
            case BOAR -> SoundEvents.HOGLIN_HURT;
            case RABBIT -> SoundEvents.RABBIT_HURT;
            default -> SoundEvents.WOLF_HURT;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return switch (kind.template()) {
            case BOAR -> SoundEvents.HOGLIN_DEATH;
            case RABBIT -> SoundEvents.RABBIT_DEATH;
            default -> SoundEvents.WOLF_DEATH;
        };
    }
}
