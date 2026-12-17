package com.example.saomod;

import com.example.saomod.entity.BossEntity;
import com.example.saomod.entity.FieldMobEntity;
import com.example.saomod.entity.SaoCharacterEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Boss spawn eggs + summon crystals. */
public class ModBossItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    public static final RegistryObject<Item> XRPHAN_WHITE_WYRM_SPAWN_EGG = frostWyrmEgg("xrphan_white_wyrm_spawn_egg");
    public static final RegistryObject<Item> ILLFANG_KOBOLD_LORD_SPAWN_EGG = illfangEgg("illfang_kobold_lord_spawn_egg");
    // fix526: ルイン・コボルト・センチネル egg (test placement).
    public static final RegistryObject<Item> RUIN_KOBOLD_SENTINEL_SPAWN_EGG =
            sentinelEgg("ruin_kobold_sentinel_spawn_egg");
    public static final RegistryObject<Item> FATAL_SCYTHE_SPAWN_EGG = fatalScytheEgg("fatal_scythe_spawn_egg");
    // fix535: floor-91 Dorzel egg (test placement).
    public static final RegistryObject<Item> DORZEL_CHAOS_DRAKE_SPAWN_EGG =
            dorzelEgg("dorzel_chaos_drake_spawn_egg");
    public static final RegistryObject<Item> INCARNATE_OF_RADIUS_SPAWN_EGG = radiusEgg("incarnate_of_radius_spawn_egg");
    public static final RegistryObject<Item> SKULL_REAPER_SPAWN_EGG = skullReaperEgg("skull_reaper_spawn_egg");
    public static final RegistryObject<Item> GLEAM_EYES_SPAWN_EGG = gleamEyesEgg("gleam_eyes_spawn_egg");
    public static final RegistryObject<Item> NICHOLAS_RENEGADE_SPAWN_EGG = egg("nicholas_renegade_spawn_egg", ModEntities.NICHOLAS_RENEGADE);
    public static final RegistryObject<Item> KAGACHI_SAMURAI_LORD_SPAWN_EGG = kagachiEgg("kagachi_samurai_lord_spawn_egg");
    public static final RegistryObject<Item> ABYSSAL_HORROR_SPAWN_EGG = egg("abyssal_horror_spawn_egg", ModEntities.ABYSSAL_HORROR);
    public static final RegistryObject<Item> SWORD_GOLEM_SPAWN_EGG = egg("sword_golem_spawn_egg", ModEntities.SWORD_GOLEM);
    // fix538: floor-2 Taurus kings eggs (test placement).
    public static final RegistryObject<Item> ASTERIOS_SPAWN_EGG = egg("asterios_spawn_egg", ModEntities.ASTERIOS);
    public static final RegistryObject<Item> NATO_SPAWN_EGG = egg("nato_spawn_egg", ModEntities.NATO);
    public static final RegistryObject<Item> BARAN_SPAWN_EGG = egg("baran_spawn_egg", ModEntities.BARAN);
    // fix538: SBC Trommel Zwei egg (test placement; GGO desert
    // natural spawn is the real route).
    public static final RegistryObject<Item> SBC_TROMMEL_ZWEI_SPAWN_EGG = egg("sbc_trommel_zwei_spawn_egg", ModEntities.SBC_TROMMEL_ZWEI);
    // fix539: floor-3 Nerius egg (test placement).
    public static final RegistryObject<Item> NERIUS_SPAWN_EGG = egg("nerius_spawn_egg", ModEntities.NERIUS);
    // fix540: floor-4 Wythege egg (test placement).
    public static final RegistryObject<Item> WYTHEGE_SPAWN_EGG = egg("wythege_spawn_egg", ModEntities.WYTHEGE);
    // fix542: floor-5 Fuscus egg (test placement).
    public static final RegistryObject<Item> FUSCUS_SPAWN_EGG = egg("fuscus_spawn_egg", ModEntities.FUSCUS);
    // fix543: floor-6 Irrational Cube egg (test placement).
    public static final RegistryObject<Item> IRRATIONAL_CUBE_SPAWN_EGG = egg("irrational_cube_spawn_egg", ModEntities.IRRATIONAL_CUBE);
    // fix544: floor-7 Agiela (Ember Wyrm) egg (test placement).
    public static final RegistryObject<Item> EMBER_WYRM_SPAWN_EGG = egg("ember_wyrm_spawn_egg", ModEntities.EMBER_WYRM);
    // fix528: floor-71 Gosilsa egg (test placement).
    public static final RegistryObject<Item> GOSILSA_BULL_HEADED_TORMENTOR_SPAWN_EGG =
            gosilsaEgg("gosilsa_bull_headed_tormentor_spawn_egg");
    // fix529: floor-14 Hrimgar egg (test placement).
    public static final RegistryObject<Item> HRIMGAR_FROSTFANG_WARLORD_SPAWN_EGG =
            hrimgarEgg("hrimgar_frostfang_warlord_spawn_egg");
    // fix531: Kodra test field MOB eggs (base + 4 elemental).
    public static final RegistryObject<Item> KODRA_SPAWN_EGG =
            kodraEgg("kodra_spawn_egg", ModEntities.KODRA, 0x6A6E72, 0x2E3138);
    public static final RegistryObject<Item> KODRA_EMBER_SPAWN_EGG =
            kodraEgg("kodra_ember_spawn_egg", ModEntities.KODRA_EMBER, 0x8A3A1A, 0xE86A20);
    public static final RegistryObject<Item> KODRA_FROST_SPAWN_EGG =
            kodraEgg("kodra_frost_spawn_egg", ModEntities.KODRA_FROST, 0xB8D8E8, 0x4A90C8);
    public static final RegistryObject<Item> KODRA_MOSS_SPAWN_EGG =
            kodraEgg("kodra_moss_spawn_egg", ModEntities.KODRA_MOSS, 0x4A6A34, 0x8AB85A);
    public static final RegistryObject<Item> KODRA_STORM_SPAWN_EGG =
            kodraEgg("kodra_storm_spawn_egg", ModEntities.KODRA_STORM, 0x3A3A5A, 0xE8D84A);
    // fix536: leopard family eggs x8.
    public static final RegistryObject<Item> LEOPARD_MOONFLECK_SPAWN_EGG =
            leopardEgg("moonfleck_wildcat_spawn_egg", ModEntities.LEOPARD_MOONFLECK, 0x8A7A5A, 0x3A3226);
    public static final RegistryObject<Item> LEOPARD_LEAFSHADE_SPAWN_EGG =
            leopardEgg("leafshade_forestcat_spawn_egg", ModEntities.LEOPARD_LEAFSHADE, 0x4A6A34, 0x2A3A1E);
    public static final RegistryObject<Item> LEOPARD_FROSTCLAW_SPAWN_EGG =
            leopardEgg("frostclaw_snowcat_spawn_egg", ModEntities.LEOPARD_FROSTCLAW, 0xD8E8F0, 0x6AA8C8);
    public static final RegistryObject<Item> LEOPARD_SCORCH_EAR_SPAWN_EGG =
            leopardEgg("scorch_ear_sandcat_spawn_egg", ModEntities.LEOPARD_SCORCH_EAR, 0xC8A86A, 0x8A4A1E);
    public static final RegistryObject<Item> LEOPARD_THUNDERMARK_SPAWN_EGG =
            leopardEgg("thundermark_leopard_cat_spawn_egg", ModEntities.LEOPARD_THUNDERMARK, 0x5A5A7A, 0xE8D84A);
    public static final RegistryObject<Item> LEOPARD_ROCKCLAW_SPAWN_EGG =
            leopardEgg("rockclaw_wildcat_spawn_egg", ModEntities.LEOPARD_ROCKCLAW, 0x7A7268, 0x4A4238);
    public static final RegistryObject<Item> LEOPARD_TIDEFIN_SPAWN_EGG =
            leopardEgg("tidefin_watercat_spawn_egg", ModEntities.LEOPARD_TIDEFIN, 0x4A7A8A, 0x2A4A5A);
    public static final RegistryObject<Item> LEOPARD_SHADOWTAIL_SPAWN_EGG =
            leopardEgg("shadowtail_blackcat_spawn_egg", ModEntities.LEOPARD_SHADOWTAIL, 0x2A2A30, 0x6A2A3A);
    // fix520: Radius floor-100 boss eggs (both summon the
    // Radius-08 model boss).
    public static final RegistryObject<Item> AN_INCARNATE_OF_THE_RADIUS_SPAWN_EGG =
            radiusEgg("an_incarnate_of_the_radius_spawn_egg");

    // fix496: GGO rental vehicle eggs (test placement; in
    // game they are rented at the Glocken terminal).
    public static final RegistryObject<Item> GGO_BUGGY_SPAWN_EGG =
            vehicleEgg("ggo_buggy_spawn_egg",
                    ModEntities.GGO_BUGGY, 0xD4A03E, 0x2A2A2E);
    public static final RegistryObject<Item> GGO_BIKE_SPAWN_EGG =
            vehicleEgg("ggo_bike_spawn_egg",
                    ModEntities.GGO_BIKE, 0x5C6642, 0x40E0D0);
    public static final RegistryObject<Item>
            GGO_MECH_HORSE_SPAWN_EGG = vehicleEgg(
                    "ggo_mech_horse_spawn_egg",
                    ModEntities.GGO_MECH_HORSE, 0x3A4230, 0x40E0D0);

    // fix228: floor-1 field mob spawn eggs (debug / placement).
    public static final RegistryObject<Item> KOBOLD_WARRIOR_SPAWN_EGG =
            fieldMobEgg("kobold_warrior_spawn_egg",
                    ModEntities.KOBOLD_WARRIOR, 0x743B29, 0xC55526);
    // fix288: Kobold_Pack spawn eggs.
    public static final RegistryObject<Item> KOBOLD_ARCHER_SPAWN_EGG =
            fieldMobEgg("kobold_archer_spawn_egg",
                    ModEntities.KOBOLD_ARCHER, 0x5A6B4A, 0x8FA876);
    public static final RegistryObject<Item> KOBOLD_GUARD_SPAWN_EGG =
            fieldMobEgg("kobold_guard_spawn_egg",
                    ModEntities.KOBOLD_GUARD, 0x6A6E7A, 0xB8C0CC);
    public static final RegistryObject<Item> KOBOLD_CHIEF_SPAWN_EGG =
            fieldMobEgg("kobold_chief_spawn_egg",
                    ModEntities.KOBOLD_CHIEF, 0x7A3A28, 0xD8A820);
    public static final RegistryObject<Item> DIRE_WOLF_SPAWN_EGG =
            fieldMobEgg("dire_wolf_spawn_egg",
                    ModEntities.DIRE_WOLF, 0x343047, 0xC3C7DC);
    // fix286: aqua_slime_spawn_egg is registered by the slime-egg
    // loop below (same item id / colours as the old field-mob egg).
    // fix277: wolf family spawn eggs (test placement).
    public static final RegistryObject<Item> NIGHT_WOLF_SPAWN_EGG =
            fieldMobEgg("night_wolf_spawn_egg",
                    ModEntities.NIGHT_WOLF, 0x14151F, 0x8A90B8);
    public static final RegistryObject<Item> FROST_WOLF_SPAWN_EGG =
            fieldMobEgg("frost_wolf_spawn_egg",
                    ModEntities.FROST_WOLF, 0xDFF4FA, 0x6FC7E8);
    public static final RegistryObject<Item> RED_FANG_RUGUL_SPAWN_EGG =
            fieldMobEgg("red_fang_rugul_spawn_egg",
                    ModEntities.RED_FANG_RUGUL, 0x4A2320, 0xC22A2A);
    // fix279: boar / rabbit spawn eggs (test placement).
    public static final RegistryObject<Item> FRENZY_BOAR_SPAWN_EGG =
            fieldMobEgg("frenzy_boar_spawn_egg", ModEntities.FRENZY_BOAR, 0x6B4A35, 0xC8A878);
    public static final RegistryObject<Item> FLAME_BOAR_SPAWN_EGG =
            fieldMobEgg("flame_boar_spawn_egg", ModEntities.FLAME_BOAR, 0x4A2418, 0xE86A20);
    public static final RegistryObject<Item> ARMORED_BOAR_SPAWN_EGG =
            fieldMobEgg("armored_boar_spawn_egg", ModEntities.ARMORED_BOAR, 0x5A5A62, 0xB8C0C8);
    public static final RegistryObject<Item> GRADO_FOREST_TYRANT_SPAWN_EGG =
            fieldMobEgg("grado_forest_tyrant_spawn_egg", ModEntities.GRADO_FOREST_TYRANT, 0x4A5A35, 0x8AB85A);
    public static final RegistryObject<Item> HORN_RABBIT_SPAWN_EGG =
            fieldMobEgg("horn_rabbit_spawn_egg", ModEntities.HORN_RABBIT, 0x9A7A5A, 0xE8D8C0);
    public static final RegistryObject<Item> SNOW_RABBIT_SPAWN_EGG =
            fieldMobEgg("snow_rabbit_spawn_egg", ModEntities.SNOW_RABBIT, 0xE8F0F4, 0x8AC8E8);
    public static final RegistryObject<Item> BLADE_RABBIT_SPAWN_EGG =
            fieldMobEgg("blade_rabbit_spawn_egg", ModEntities.BLADE_RABBIT, 0x6A7480, 0xC22A2A);
    public static final RegistryObject<Item> GOLDEN_RABBIT_SPAWN_EGG =
            fieldMobEgg("golden_rabbit_spawn_egg", ModEntities.GOLDEN_RABBIT, 0xD8A820, 0xFFF0A0);

    // fix276: slime family spawn eggs (debug / placement).
    public static final java.util.Map<
            com.example.saomod.entity.SlimeMobEntity.Kind,
            RegistryObject<Item>> SLIME_EGGS = registerSlimeEggs();

    private static java.util.Map<
            com.example.saomod.entity.SlimeMobEntity.Kind,
            RegistryObject<Item>> registerSlimeEggs() {
        java.util.Map<com.example.saomod.entity.SlimeMobEntity.Kind,
                RegistryObject<Item>> map = new java.util.EnumMap<>(
                com.example.saomod.entity.SlimeMobEntity.Kind.class);
        for (com.example.saomod.entity.SlimeMobEntity.Kind kind
                : com.example.saomod.entity.SlimeMobEntity.Kind.values()) {
            RegistryObject<Item> obj = ITEMS.register(
                    kind.id() + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(ModEntities.slime(kind),
                            kind.eggBg(), kind.eggSpot(),
                            new Item.Properties()));
            ALL.add(obj);
            map.put(kind, obj);
        }
        return map;
    }

    // fix289: 亜人・戦士系 spawn eggs (140 kinds; コボルト4種は
    // fix288 field-mob eggs above, 144 total).
    public static final java.util.Map<
            com.example.saomod.entity.DemihumanWarriorEntity.Kind,
            RegistryObject<Item>> DEMIHUMAN_EGGS =
            registerDemihumanEggs();

    private static java.util.Map<
            com.example.saomod.entity.DemihumanWarriorEntity.Kind,
            RegistryObject<Item>> registerDemihumanEggs() {
        java.util.Map<
                com.example.saomod.entity.DemihumanWarriorEntity.Kind,
                RegistryObject<Item>> map = new java.util.EnumMap<>(
                com.example.saomod.entity.DemihumanWarriorEntity.Kind
                        .class);
        for (com.example.saomod.entity.DemihumanWarriorEntity.Kind kind
                : com.example.saomod.entity.DemihumanWarriorEntity.Kind
                        .values()) {
            RegistryObject<Item> obj = ITEMS.register(
                    kind.id() + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(
                            ModEntities.demihuman(kind),
                            kind.eggBg(), kind.eggSpot(),
                            new Item.Properties()));
            ALL.add(obj);
            map.put(kind, obj);
        }
        return map;
    }

    // fix290: 昆虫・節足動物 spawn eggs (104 kinds).
    public static final java.util.Map<
            com.example.saomod.entity.InsectMobEntity.Kind,
            RegistryObject<Item>> INSECT_EGGS =
            registerInsectEggs();

    private static java.util.Map<
            com.example.saomod.entity.InsectMobEntity.Kind,
            RegistryObject<Item>> registerInsectEggs() {
        java.util.Map<
                com.example.saomod.entity.InsectMobEntity.Kind,
                RegistryObject<Item>> map = new java.util.EnumMap<>(
                com.example.saomod.entity.InsectMobEntity.Kind
                        .class);
        for (com.example.saomod.entity.InsectMobEntity.Kind kind
                : com.example.saomod.entity.InsectMobEntity.Kind
                        .values()) {
            RegistryObject<Item> obj = ITEMS.register(
                    kind.id() + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(
                            ModEntities.insect(kind),
                            kind.eggBg(), kind.eggSpot(),
                            new Item.Properties()));
            ALL.add(obj);
            map.put(kind, obj);
        }
        return map;
    }

    // fix291: 獣・哺乳類 spawn eggs (240 kinds; the first 12
    // wolf/boar/rabbit kinds are the field-mob eggs above,
    // 252 total).
    public static final java.util.Map<
            com.example.saomod.entity.MammalMobEntity.Kind,
            RegistryObject<Item>> MAMMAL_EGGS =
            registerMammalEggs();

    private static java.util.Map<
            com.example.saomod.entity.MammalMobEntity.Kind,
            RegistryObject<Item>> registerMammalEggs() {
        java.util.Map<
                com.example.saomod.entity.MammalMobEntity.Kind,
                RegistryObject<Item>> map = new java.util.EnumMap<>(
                com.example.saomod.entity.MammalMobEntity.Kind
                        .class);
        for (com.example.saomod.entity.MammalMobEntity.Kind kind
                : com.example.saomod.entity.MammalMobEntity.Kind
                        .values()) {
            RegistryObject<Item> obj = ITEMS.register(
                    kind.id() + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(
                            ModEntities.mammal(kind),
                            kind.eggBg(), kind.eggSpot(),
                            new Item.Properties()));
            ALL.add(obj);
            map.put(kind, obj);
        }
        return map;
    }

    private static RegistryObject<Item> vehicleEgg(String id,
            RegistryObject<EntityType<
                    com.example.saomod.entity.VehicleEntity>> type,
            int bg, int spot) {
        RegistryObject<Item> obj = ITEMS.register(id,
                () -> new com.example.saomod.item.VehicleEggItem(
                        type, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> fieldMobEgg(String id,
            RegistryObject<EntityType<FieldMobEntity>> type,
            int bg, int spot) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new ForgeSpawnEggItem(
                type, bg, spot, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix163: neutral character spawn eggs.
    public static final RegistryObject<Item> HEATHCLIFF_SPAWN_EGG =
            characterEgg("heathcliff_spawn_egg", ModEntities.HEATHCLIFF, 0xB02020, 0xE8E0D0);
    public static final RegistryObject<Item> YUUKI_SPAWN_EGG =
            characterEgg("yuuki_spawn_egg", ModEntities.YUUKI, 0x5A2A7A, 0xC8A0E0);
    // fix396: 妖精王オベイロン spawn egg (debug / placement)。
    public static final RegistryObject<Item> OBERON_SPAWN_EGG =
            characterEgg("oberon_spawn_egg", ModEntities.OBERON, 0x1E4D2B, 0xD8C86A);
    // fix165: ユイ spawn egg (debug / placement).
    public static final RegistryObject<Item> YUI_SPAWN_EGG = npcEgg();

    // fix269: シノン spawn egg (debug / placement).
    public static final RegistryObject<Item> SINON_SPAWN_EGG =
            sinonEgg();

    private static RegistryObject<Item> sinonEgg() {
        RegistryObject<Item> obj = ITEMS.register("sinon_spawn_egg",
                () -> new ForgeSpawnEggItem(ModEntities.SINON,
                        0x2E8C8C, 0xE8F4F4, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix280: SAO NPC spawn eggs (debug / placement).
    public static final java.util.Map<
            com.example.saomod.entity.SaoNpcEntity.Kind,
            RegistryObject<Item>> NPC_EGGS = registerNpcEggs();

    private static java.util.Map<
            com.example.saomod.entity.SaoNpcEntity.Kind,
            RegistryObject<Item>> registerNpcEggs() {
        java.util.Map<com.example.saomod.entity.SaoNpcEntity.Kind,
                RegistryObject<Item>> map = new java.util.EnumMap<>(
                com.example.saomod.entity.SaoNpcEntity.Kind.class);
        for (com.example.saomod.entity.SaoNpcEntity.Kind kind
                : com.example.saomod.entity.SaoNpcEntity.Kind.values()) {
            RegistryObject<Item> obj = ITEMS.register(
                    kind.id() + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(ModEntities.npc(kind),
                            0x2A2E33, 0xC8A040, new Item.Properties()));
            ALL.add(obj);
            map.put(kind, obj);
        }
        return map;
    }

    // fix166: 総督府 GGO merchant spawn egg (debug / placement).
    public static final RegistryObject<Item> GGO_MERCHANT_SPAWN_EGG =
            merchantEgg();

    private static RegistryObject<Item> merchantEgg() {
        RegistryObject<Item> obj = ITEMS.register("ggo_merchant_spawn_egg",
                () -> new ForgeSpawnEggItem(ModEntities.GGO_MERCHANT,
                        0x2A2E33, 0x2EE6C8, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix350: Untouchable! gunman spawn egg (debug / placement).
    public static final RegistryObject<Item> UNTOUCHABLE_GUNMAN_SPAWN_EGG =
            gunmanEgg();

    private static RegistryObject<Item> gunmanEgg() {
        RegistryObject<Item> obj = ITEMS.register(
                "untouchable_gunman_spawn_egg",
                () -> new ForgeSpawnEggItem(
                        ModEntities.UNTOUCHABLE_GUNMAN,
                        0x6B4A2A, 0xE8E0D0, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix359: 武装集団 spawn egg (debug / placement).
    public static final RegistryObject<Item> ARMED_GROUP_SPAWN_EGG =
            armedGroupEgg();

    private static RegistryObject<Item> armedGroupEgg() {
        RegistryObject<Item> obj = ITEMS.register(
                "armed_group_member_spawn_egg",
                () -> new ForgeSpawnEggItem(
                        ModEntities.ARMED_GROUP_MEMBER,
                        0x3A4A2E, 0xC22A2A, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> npcEgg() {
        RegistryObject<Item> obj = ITEMS.register("yui_spawn_egg",
                () -> new ForgeSpawnEggItem(ModEntities.YUI,
                        0xF2E8FF, 0x8A6CFF, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> characterEgg(String id,
            RegistryObject<EntityType<SaoCharacterEntity>> type, int bg, int spot) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new ForgeSpawnEggItem(
                type, bg, spot, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    public static final RegistryObject<Item> TRANSFER_CRYSTAL_100 =
            radiusCrystal("transfer_crystal_100");
    public static final RegistryObject<Item> SWORD_GOLEM_CRYSTAL = summonCrystal(
            "sword_golem_crystal", ModEntities.SWORD_GOLEM);
    public static final RegistryObject<Item> REVIVAL_CRYSTAL = simple("revival_crystal");

    // fix523: dedicated SkullReaperEntity type.
    private static RegistryObject<Item> frostWyrmEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.XRPHAN_WHITE_WYRM,
                        0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix526: dedicated IllfangEntity / RuinSentinelEntity types.
    private static RegistryObject<Item> illfangEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.ILLFANG_KOBOLD_LORD,
                        0x8A2A1A, 0x2E7A4A, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> gosilsaEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.GOSILSA_BULL_HEADED_TORMENTOR,
                        0x4A2B16, 0x931B19, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> hrimgarEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.HRIMGAR_FROSTFANG_WARLORD,
                        0xE8F4F8, 0x78C4E8, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> kodraEgg(String id,
            RegistryObject<EntityType<com.example.saomod.entity.KodraEntity>> type,
            int bg, int spot) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(type, bg, spot, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> leopardEgg(String id,
            RegistryObject<EntityType<com.example.saomod.entity.LeopardEntity>> type,
            int bg, int spot) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(type, bg, spot, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> sentinelEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.RUIN_KOBOLD_SENTINEL,
                        0x6A4A2A, 0x2A8A7A, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> skullReaperEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.SKULL_REAPER,
                        0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> radiusEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.RADIUS,
                        0x7A061D, 0xF8E2E8, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> radiusCrystal(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new Item(new Item.Properties()) {
                    @Override
                    public InteractionResultHolder<ItemStack> use(
                            Level level, Player player,
                            InteractionHand hand) {
                        ItemStack stack = player.getItemInHand(hand);
                        if (level instanceof ServerLevel serverLevel) {
                            var boss = ModEntities.RADIUS.get()
                                    .create(serverLevel);
                            if (boss != null) {
                                boss.moveTo(player.getX(),
                                        player.getY() + 1,
                                        player.getZ() + 3, 0, 0);
                                serverLevel.addFreshEntity(boss);
                                if (!player.isCreative()) {
                                    stack.shrink(1);
                                }
                            }
                        }
                        return InteractionResultHolder.sidedSuccess(
                                stack, level.isClientSide);
                    }
                });
        ALL.add(obj);
        return obj;
    }

    // fix534: dedicated FatalScytheEntity type.
    private static RegistryObject<Item> fatalScytheEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.FATAL_SCYTHE,
                        0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix535: dedicated DorzelEntity type.
    private static RegistryObject<Item> dorzelEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.DORZEL_CHAOS_DRAKE,
                        0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix533: dedicated KagachiEntity / GleamEyesEntity types.
    private static RegistryObject<Item> kagachiEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.KAGACHI_SAMURAI_LORD,
                        0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> gleamEyesEgg(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () ->
                new ForgeSpawnEggItem(ModEntities.GLEAM_EYES,
                        0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    // fix537: widened so dedicated BossEntity subtypes
    // (NicholasEntity / SwordGolemEntity) use the same helpers.
    private static RegistryObject<Item> egg(String id,
            RegistryObject<? extends EntityType<? extends BossEntity>> type) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new ForgeSpawnEggItem(
                type, 0x333333, 0xCC2222, new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> simple(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new Item(new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> summonCrystal(String id,
            RegistryObject<? extends EntityType<? extends BossEntity>> type) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new Item(new Item.Properties()) {
            @Override
            public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                          InteractionHand hand) {
                ItemStack stack = player.getItemInHand(hand);
                if (level instanceof ServerLevel serverLevel) {
                    BossEntity boss = type.get().create(serverLevel);
                    if (boss != null) {
                        boss.moveTo(player.getX(), player.getY() + 1, player.getZ() + 3, 0, 0);
                        serverLevel.addFreshEntity(boss);
                        if (!player.isCreative()) {
                            stack.shrink(1);
                        }
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
        });
        ALL.add(obj);
        return obj;
    }
}
