package com.example.saomod;

import com.example.saomod.item.GunItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix285: the single "SAO MOD" creative tab is split into three tabs
 * -- weapons / items / spawn eggs -- so each list stays browsable as
 * the monster roster grows toward 1300 kinds.
 * fix327: a fourth GGO tab holds every gun (incl. ヘカートⅡ and the
 * light blades), moved out of the weapons tab.
 */
public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SaoMod.MOD_ID);

    /** 武器: 神器シリーズ / ユニークアイテム / SAOシリーズ武器
     *  (GGO銃は fix327 で GGOタブへ移動). */
    public static final RegistryObject<CreativeModeTab> WEAPONS_TAB = TABS.register("sao_weapons",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.saomod.weapons"))
                    .icon(() -> new ItemStack(ModItems.NIGHT_SKY_SWORD.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.NIGHT_SKY_SWORD.get());
                        output.accept(ModItems.BLUE_ROSE_SWORD.get());
                        output.accept(ModItems.RED_ROSE_SWORD.get());
                        output.accept(ModItems.FRAGRANT_OLIVE_SWORD.get());
                        output.accept(ModItems.TIME_PIERCING_SWORD.get());
                        output.accept(ModItems.HEAVEN_PIERCING_SWORD.get());
                        output.accept(ModItems.SCORCHING_FLAME_BOW.get());
                        output.accept(ModItems.BLACK_LILY_SWORD.get());
                        output.accept(ModItems.TWIN_WING_BLADE.get());
                        output.accept(ModItems.FROST_SCALE_WHIP.get());
                        output.accept(ModItems.RADIANT_LIGHT.get());
                        output.accept(ModItems.ANNIHILATE_RAY.get());
                        output.accept(ModItems.VERDURAS_ANIMA.get());
                        output.accept(ModItems.SILVARY_ETERNITY.get());
                        // fix95/134: ユニークアイテム grouped
                        // right after the 神器シリーズ; the リベレイター
                        // shield sits next to its sword as the pair item.
                        output.accept(ModSaopItems.ELUCIDATOR.get());
                        output.accept(ModSaopItems.DARK_REPULSER.get());
                        output.accept(ModItems.LAMBENT_LIGHT.get());
                        output.accept(ModItems.SWEEP_SABER.get());
                        output.accept(ModSaopItems.LIBERATOR_SWORD.get());
                        output.accept(ModSaopItems.LIBERATOR_SHIELD.get());
                        output.accept(ModSaopItems.MACUAHUITL.get());
                        output.accept(ModSaopItems.VARIABLE_SICKLE.get());
                        // fix407: エクスキャリバー / ギルティソーンも
                        // ユニーク枠に明示 (下のSAOシリーズ走査では
                        // ユニークが除外されるため、ここに無いと消える).
                        output.accept(ModSaopItems.EXCALIBUR.get());
                        output.accept(ModSaopItems.GUILTY_THORN.get());
                        // fix414: An Incarnate of the Radius もユニーク枠.
                        output.accept(ModSaopItems.AN_INCARNATE_OF_THE_RADIUS.get());
                        // fix486: 新規ユニーク5種もユニーク枠に明示。
                        output.accept(ModSaopItems.GAE_BOLG.get());
                        output.accept(ModSaopItems.SPEAR_THE_GUNGNIR.get());
                        output.accept(ModSaopItems.GAE_JARG.get());
                        output.accept(ModSaopItems.GAE_BOW.get());
                        output.accept(ModSaopItems.DEATH_GUN_RAPIER.get());
                        // fix327: ヘカートⅡ and every other GGO gun
                        // moved to the GGO tab below.
                        // Remaining SAO-series weapons (ユニークアイテム
                        // and the liberator shield already listed above).
                        ModSaopItems.ALL.forEach(obj -> {
                            if (!WeaponCategories.isUniqueItem(obj.get())
                                    && obj.get() != ModSaopItems.LIBERATOR_SHIELD.get()) {
                                output.accept(obj.get());
                            }
                        });
                    })
                    .build());

    /** GGO: 銃全部 (fix327). ModGunItems の68種 (光剣2種含む) に
     *  ModItems 側のヘカートⅡを加えた69種を、fix258 のカテゴリ順
     *  (ハンドガン/SMG/AR/バトルライフル/ショットガン/スナイパー/
     *  対物/LMG/グレネード/光剣) で並べる。ヘカートⅡは対物
     *  ライフルの並びの最後に入れる。弾薬・アタッチメントは
     *  アイテムタブのまま。 */
    public static final RegistryObject<CreativeModeTab> GGO_TAB = TABS.register("sao_ggo",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.saomod.ggo"))
                    .icon(() -> new ItemStack(ModItems.HECATE_II.get()))
                    .displayItems((params, output) -> {
                        boolean hecatePlaced = false;
                        for (RegistryObject<net.minecraft.world.item.Item> obj
                                : ModGunItems.gunsByCategory()) {
                            // ヘカートⅡ (対物) goes right after the
                            // other anti-materiel rifles, before LMG.
                            if (!hecatePlaced
                                    && obj.get() instanceof GunItem gun
                                    && gun.gunClass().ordinal()
                                            > GunItem.GunClass.ANTIMATERIEL.ordinal()) {
                                output.accept(ModItems.HECATE_II.get());
                                hecatePlaced = true;
                            }
                            output.accept(obj.get());
                        }
                        if (!hecatePlaced) {
                            output.accept(ModItems.HECATE_II.get());
                        }
                    })
                    .build());

    /** アイテム: 素材 / 施設・ブロック / アタッチメント / 弾薬 / 結晶 / 料理. */
    public static final RegistryObject<CreativeModeTab> ITEMS_TAB = TABS.register("sao_items",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.saomod.items"))
                    .icon(() -> new ItemStack(ModItems.CREDIT.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.LISBETH_ANVIL.get());
                        output.accept(ModItems.LISBETH_FORGE_TABLE.get());
                        output.accept(ModItems.LISBETH_FURNACE.get());
                        output.accept(ModItems.LISBETH_FORGE_FURNACE.get());
                        output.accept(ModItems.GIGAS_CEDAR_LOG.get());
                        output.accept(ModItems.GIGAS_CEDAR_INGOT.get());
                        output.accept(ModItems.FRAGRANT_OLIVE_LOG.get());
                        output.accept(ModItems.SYSTEM_CLOCK_NEEDLE.get());
                        output.accept(ModItems.LARGE_MIRROR.get());
                        output.accept(ModItems.LARGE_MIRROR_INGOT.get());
                        output.accept(ModItems.BLACK_LILY.get());
                        output.accept(ModItems.BLACK_IRON_INGOT.get());
                        output.accept(ModItems.SA_CORE.get());
                        output.accept(ModItems.CRYSTALLITE_INGOT.get());
                        output.accept(ModItems.CREDIT.get());
                        // fix490: コル袋 (10,000コル入り) + 両替機.
                        output.accept(com.example.saomod.item
                                .ColBagItem.create(10_000L));
                        output.accept(ModItems.COL_EXCHANGE_MACHINE
                                .get());
                        // fix496: vehicle rental terminal.
                        output.accept(ModItems
                                .VEHICLE_RENTAL_TERMINAL.get());
                        // fix491: weapon displays x12.
                        output.accept(ModItems.WEAPON_PEDESTAL.get());
                        output.accept(ModItems.ROTATING_WEAPON_PEDESTAL.get());
                        output.accept(ModItems.WEAPON_RACK.get());
                        output.accept(ModItems.TWO_TIER_WEAPON_RACK.get());
                        output.accept(ModItems.VERTICAL_WEAPON_STAND.get());
                        output.accept(ModItems.TABLETOP_WEAPON_STAND.get());
                        output.accept(ModItems.WALL_WEAPON_MOUNT.get());
                        output.accept(ModItems.WALL_WEAPON_RAIL.get());
                        output.accept(ModItems.WALL_WEAPON_HOOK.get());
                        output.accept(ModItems.GLASS_SHOWCASE_COUNTER.get());
                        output.accept(ModItems.GLASS_SHOWCASE_VERTICAL.get());
                        output.accept(ModItems.GLASS_SHOWCASE_CUBE.get());
                        // fix492: player shop flag.
                        output.accept(ModItems.SHOP_FLAG.get());
                        // fix359: 銃スキン ticket (武装集団 drop).
                        output.accept(com.example.saomod.item
                                .GunSkinTicketItem.create(
                                        com.example.saomod.ggo
                                                .GunSkin.CAMO));
                        // fix332: 白竜のうんこ + 排泄物ブロック (55層の巣).
                        output.accept(ModItems.WHITE_WYRM_DUNG.get());
                        output.accept(ModItems.WHITE_WYRM_DUNG_BLOCK.get());
                        output.accept(ModItems.GGO_WORKBENCH.get());
                        output.accept(ModItems.AINCRAD_GATE.get());
                        output.accept(ModItems.BOSS_GATE.get());
                        output.accept(ModItems.DUNGEON_WALL.get());
                        output.accept(ModItems.NERVE_GEAR.get());
                        // fix511: progression devices.
                        output.accept(ModItems.THE_SEED.get());
                        output.accept(ModItems.AMU_SPHERE.get());
                        output.accept(ModItems.MEDICUBOID.get());
                        // fix333: SAO防具11種 (コート/ベルト/ブーツ).
                        ModArmorItems.ALL.forEach(obj -> output.accept(obj.get()));
                        ModAttachmentItems.ALL.forEach(obj -> output.accept(obj.get()));
                        ModGunItems.ALL_AMMO.forEach(obj -> output.accept(obj.get()));
                        // Summon / revival crystals live with the items,
                        // not with the spawn eggs.
                        // fix367: 転移／回復／解毒結晶.
                        output.accept(ModItems.TRANSFER_CRYSTAL.get());
                        output.accept(ModItems.HEALING_CRYSTAL.get());
                        output.accept(ModItems.ANTIDOTE_CRYSTAL.get());
                        // fix487: 強化結晶 (プラス値強化の素材).
                        output.accept(ModItems.ENHANCE_CRYSTAL.get());
                        output.accept(ModItems.PNEUMA_FLOWER.get());
                        output.accept(ModItems.FAMILIAR_HEART.get());
                        output.accept(ModBossItems.TRANSFER_CRYSTAL_100.get());
                        output.accept(ModBossItems.SWORD_GOLEM_CRYSTAL.get());
                        output.accept(ModBossItems.REVIVAL_CRYSTAL.get());
                        // fix226: 料理22品（基本2＋料理スキル各2）
                        ModFoodItems.ALL.forEach(obj -> output.accept(obj.get()));
                    })
                    .build());

    /** スポーンエッグ: ボス / フィールドMOB / スライム / NPC. */
    public static final RegistryObject<CreativeModeTab> SPAWN_EGGS_TAB = TABS.register("sao_spawn_eggs",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.saomod.spawn_eggs"))
                    .icon(() -> new ItemStack(ModBossItems.DIRE_WOLF_SPAWN_EGG.get()))
                    .displayItems((params, output) ->
                            // Every spawn egg registers into ModBossItems.ALL;
                            // filtering by type keeps future eggs in this tab
                            // automatically and leaves the crystals out.
                            ModBossItems.ALL.forEach(obj -> {
                                if (obj.get() instanceof SpawnEggItem
                                        || obj.get() instanceof
                                                com.example.saomod.item
                                                        .VehicleEggItem) {
                                    output.accept(obj.get());
                                }
                            }))
                    .build());
}
