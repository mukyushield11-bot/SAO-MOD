package com.example.saomod;

import com.example.saomod.entity.BossEntity;
import com.example.saomod.entity.FieldMobEntity;
import com.example.saomod.entity.DemihumanWarriorEntity;
import com.example.saomod.entity.InsectMobEntity;
import com.example.saomod.entity.MammalMobEntity;
import com.example.saomod.entity.SlimeMobEntity;
import com.example.saomod.entity.SaoCharacterEntity;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.entity.SaoNpcEntity;
import com.example.saomod.entity.SinonEntity;
import com.example.saomod.entity.YuiEntity;
import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.entity.UntouchableGunmanEntity;
import com.example.saomod.entity.ArmedGroupEntity;
import com.example.saomod.entity.VehicleEntity;
import com.example.saomod.entity.RadiusBossEntity;
import com.example.saomod.entity.RadiusBranchEntity;
import com.example.saomod.entity.RadiusGreatTreeEntity;
import com.example.saomod.entity.RadiusPartEntity;
import com.example.saomod.entity.SkullReaperEntity;
import com.example.saomod.entity.SkullReaperPartEntity;
import com.example.saomod.entity.FrostWyrmEntity;
import com.example.saomod.entity.FrostWyrmPartEntity;
import com.example.saomod.entity.IllfangEntity;
import com.example.saomod.entity.GosilsaEntity;
import com.example.saomod.entity.HrimgarEntity;
import com.example.saomod.entity.KagachiEntity;
import com.example.saomod.entity.NeriusEntity;
import com.example.saomod.entity.WythegeEntity;
import com.example.saomod.entity.FuscusEntity;
import com.example.saomod.entity.FuscusLinesEntity;
import com.example.saomod.entity.FuscusTrapEntity;
import com.example.saomod.entity.IrrationalCubeEntity;
import com.example.saomod.entity.EmberWyrmEntity;
import com.example.saomod.entity.NicholasEntity;
import com.example.saomod.entity.SwordGolemEntity;
import com.example.saomod.entity.GleamEyesEntity;
import com.example.saomod.entity.FatalScytheEntity;
import com.example.saomod.entity.DorzelEntity;
import com.example.saomod.entity.DorzelPartEntity;
import com.example.saomod.entity.DrakePillarEntity;
import com.example.saomod.entity.KodraEntity;
import com.example.saomod.entity.KodraVariant;
import com.example.saomod.entity.LeopardEntity;
import com.example.saomod.entity.LeopardVariant;
import com.example.saomod.entity.RuinSentinelEntity;
import com.example.saomod.entity.TaurusBossEntity;
import com.example.saomod.entity.AbyssalHorrorEntity;
import com.example.saomod.entity.AbyssalShardEntity;
import com.example.saomod.entity.SbcTrommelZweiEntity;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** SAO boss entity types (10) + thrown weapon projectile.
 * fix49/52: hitboxes enlarged to match the rebuilt boss bodies
 * (Kagachi unchanged). Heights sit below the full model height
 * (weapons/wings excluded) so bosses still fit through terrain. */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SaoMod.MOD_ID);
    public static final List<RegistryObject<EntityType<BossEntity>>> ALL = new ArrayList<>();

    /** fix524: FrostWyrm-01 GeckoLib model, floor-55 boss and
     *  nest guardian. Dedicated entity (extends BossEntity, so
     *  stats/drops/progression are unchanged); main hitbox
     *  5.0x8.0 with chest/neck and tail part hitboxes. */
    public static final RegistryObject<EntityType<FrostWyrmEntity>>
            XRPHAN_WHITE_WYRM = ENTITIES.register(
                    "xrphan_white_wyrm", () ->
                            EntityType.Builder.<FrostWyrmEntity>of(
                                            FrostWyrmEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(5.0F, 8.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(1)
                                    .build("xrphan_white_wyrm"));
    /** Invisible Frost Wyrm chest/neck and tail hitbox part. */
    public static final RegistryObject<EntityType<FrostWyrmPartEntity>>
            XRPHAN_PART = ENTITIES.register(
                    "xrphan_part", () ->
                            EntityType.Builder.<FrostWyrmPartEntity>of(
                                            FrostWyrmPartEntity::new,
                                            MobCategory.MISC)
                                    .sized(4.0F, 6.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(1)
                                    .noSave()
                                    .build("xrphan_part"));
    /** fix526: Illfang-01 GeckoLib models (axe / nodachi rigs),
     *  floor-1 boss. Dedicated entity (extends BossEntity, so
     *  drops/progression are unchanged); hitbox kept at the old
     *  2.4x6.0 so the palace hall fit is unchanged (model ears
     *  reach ~5.44). */
    public static final RegistryObject<EntityType<IllfangEntity>>
            ILLFANG_KOBOLD_LORD = ENTITIES.register(
                    "illfang_kobold_lord", () ->
                            EntityType.Builder.<IllfangEntity>of(
                                            IllfangEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(2.4F, 6.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("illfang_kobold_lord"));
    /** fix526: ルイン・コボルト・センチネル, Illfang's guard
     *  (3 per fight, no natural spawn). Model ~3.1 tall. */
    public static final RegistryObject<EntityType<RuinSentinelEntity>>
            RUIN_KOBOLD_SENTINEL = ENTITIES.register(
                    "ruin_kobold_sentinel", () ->
                            EntityType.Builder.<RuinSentinelEntity>of(
                                            RuinSentinelEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(1.2F, 3.1F).fireImmune()
                                    .clientTrackingRange(10)
                                    .updateInterval(2)
                                    .build("ruin_kobold_sentinel"));
    /** fix528: Gosilsa the Bull-Headed Tormentor, floor-71 boss
     *  (original; former floor-2 voxel art converted to GeckoLib).
     *  Model is 5.9 tall incl. horns/banners; hitbox 2.6x5.6 so
     *  the head / horn zones are hittable. */
    public static final RegistryObject<EntityType<GosilsaEntity>>
            GOSILSA_BULL_HEADED_TORMENTOR = ENTITIES.register(
                    GosilsaEntity.ID, () ->
                            EntityType.Builder.<GosilsaEntity>of(
                                            GosilsaEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(2.6F, 5.6F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build(GosilsaEntity.ID));
    /** fix529: Hrimgar the Frostfang Warlord, floor-14 boss
     *  (user asset, unmodified). Hitbox 2.8x5.8 per spec. */
    public static final RegistryObject<EntityType<HrimgarEntity>>
            HRIMGAR_FROSTFANG_WARLORD = ENTITIES.register(
                    HrimgarEntity.ID, () ->
                            EntityType.Builder.<HrimgarEntity>of(
                                            HrimgarEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(2.8F, 5.8F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build(HrimgarEntity.ID));
    /** fix531: Kodra test field MOBs (business Codex asset,
     *  unmodified): base + 4 elemental variants, shared entity /
     *  animation, hostile ground AI (idle/walk/run/bite/tail/
     *  breath). Hitbox 0.88x1.10 per pack spec. Test placement
     *  via spawn eggs / summon; natural spawn not wired yet. */
    public static final RegistryObject<EntityType<KodraEntity>> KODRA =
            kodra(KodraVariant.NORMAL);
    public static final RegistryObject<EntityType<KodraEntity>> KODRA_EMBER =
            kodra(KodraVariant.EMBER);
    public static final RegistryObject<EntityType<KodraEntity>> KODRA_FROST =
            kodra(KodraVariant.FROST);
    public static final RegistryObject<EntityType<KodraEntity>> KODRA_MOSS =
            kodra(KodraVariant.MOSS);
    public static final RegistryObject<EntityType<KodraEntity>> KODRA_STORM =
            kodra(KodraVariant.STORM);
    private static RegistryObject<EntityType<KodraEntity>> kodra(KodraVariant v) {
        return ENTITIES.register(v.id, () ->
                EntityType.Builder.<KodraEntity>of(
                                (type, level) -> new KodraEntity(type, level, v),
                                MobCategory.MONSTER)
                        .sized(0.88F, 1.10F)
                        .clientTrackingRange(8)
                        .updateInterval(3)
                        .build(v.id));
    }
    /** fix536: leopard family x8 (fierce cat pack reclassified
     *  as leopards, user directive 2026-12-17). Shared entity,
     *  per-variant geo/animation/texture unmodified, hostile
     *  ground AI (idle/walk/attack/hurt/death). Hitbox
     *  1.00x1.10 under the ~1.5x1.2x3.0 model (tail incl.).
     *  Spawn eggs / summon only; natural spawn not wired yet. */
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_MOONFLECK =
            leopard(LeopardVariant.MOONFLECK);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_LEAFSHADE =
            leopard(LeopardVariant.LEAFSHADE);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_FROSTCLAW =
            leopard(LeopardVariant.FROSTCLAW);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_SCORCH_EAR =
            leopard(LeopardVariant.SCORCH_EAR);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_THUNDERMARK =
            leopard(LeopardVariant.THUNDERMARK);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_ROCKCLAW =
            leopard(LeopardVariant.ROCKCLAW);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_TIDEFIN =
            leopard(LeopardVariant.TIDEFIN);
    public static final RegistryObject<EntityType<LeopardEntity>> LEOPARD_SHADOWTAIL =
            leopard(LeopardVariant.SHADOWTAIL);
    private static RegistryObject<EntityType<LeopardEntity>> leopard(LeopardVariant v) {
        return ENTITIES.register(v.id, () ->
                EntityType.Builder.<LeopardEntity>of(
                                (type, level) -> new LeopardEntity(type, level, v),
                                MobCategory.MONSTER)
                        .sized(1.00F, 1.10F)
                        .clientTrackingRange(8)
                        .updateInterval(3)
                        .build(v.id));
    }
    /** fix534: FatalScythe-01 GeckoLib model, underground /
     *  floor-90 boss. Dedicated entity (extends BossEntity);
     *  hitbox kept 3.4x10.2 under the ~11.1-block model. */
    public static final RegistryObject<EntityType<FatalScytheEntity>>
            FATAL_SCYTHE = ENTITIES.register(
                    "fatal_scythe", () ->
                            EntityType.Builder.<FatalScytheEntity>of(
                                            FatalScytheEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(3.4F, 10.2F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("fatal_scythe"));
    /** fix535: Dorzel the Chaos Drake, floor-91 boss (ChaosDrake-03
     *  GeckoLib model, ~13.9 tall / 31.7 wingspan / 24.8 long).
     *  The entity stays on the floor (clips carry the ~7-block
     *  flight); this box is the grounded torso only (7x6.5 keeps
     *  it clear of the arena pillars at +-15 and the 14-high hall
     *  roof); wings / tail / neck / head and the airborne body
     *  are covered by the 20 DORZEL_PART boxes. Not fireImmune:
     *  fire damage is taken at x0.25 per spec. */
    public static final RegistryObject<EntityType<DorzelEntity>>
            DORZEL_CHAOS_DRAKE = ENTITIES.register(
                    DorzelEntity.ID, () ->
                            EntityType.Builder.<DorzelEntity>of(
                                            DorzelEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(7.0F, 6.5F)
                                    .clientTrackingRange(16)
                                    .updateInterval(2)
                                    .build(DorzelEntity.ID));
    /** fix535: Dorzel's invisible hitbox parts (moved by the boss
     *  every tick, so updateInterval 1; never saved). */
    public static final RegistryObject<EntityType<DorzelPartEntity>>
            DORZEL_PART = ENTITIES.register(
                    "dorzel_part", () ->
                            EntityType.Builder.<DorzelPartEntity>of(
                                            DorzelPartEntity::new,
                                            MobCategory.MISC)
                                    .sized(DorzelPartEntity.SIZE,
                                            DorzelPartEntity.SIZE)
                                    .fireImmune()
                                    .clientTrackingRange(16)
                                    .updateInterval(1)
                                    .noSave()
                                    .build("dorzel_part"));
    /** fix535: Dorzel's fire pillar (drake_pillar model, 5.5 tall,
     *  attackable; never saved). */
    public static final RegistryObject<EntityType<DrakePillarEntity>>
            DRAKE_PILLAR = ENTITIES.register(
                    "drake_pillar", () ->
                            EntityType.Builder.<DrakePillarEntity>of(
                                            DrakePillarEntity::new,
                                            MobCategory.MISC)
                                    .sized(1.6F, DrakePillarEntity.HEIGHT)
                                    .fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .noSave()
                                    .build("drake_pillar"));
    /** fix523: SkullReaper-01 GeckoLib model, floor-75 boss.
     *  Dedicated entity (extends BossEntity, so stats/drops/
     *  progression are unchanged); origin under the front legs,
     *  body/tail covered by SkullReaperPartEntity hitboxes. */
    public static final RegistryObject<EntityType<SkullReaperEntity>>
            SKULL_REAPER = ENTITIES.register(
                    "skull_reaper", () ->
                            EntityType.Builder.<SkullReaperEntity>of(
                                            SkullReaperEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(5.0F, 9.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("skull_reaper"));
    /** Invisible Skull Reaper body/tail hitbox part. */
    public static final RegistryObject<EntityType<SkullReaperPartEntity>>
            SKULL_REAPER_PART = ENTITIES.register(
                    "skull_reaper_part", () ->
                            EntityType.Builder.<SkullReaperPartEntity>of(
                                            SkullReaperPartEntity::new,
                                            MobCategory.MISC)
                                    .sized(5.0F, 7.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .noSave()
                                    .build("skull_reaper_part"));
    /** fix533: GleamEyes-01 GeckoLib model, floor-74 boss.
     *  Dedicated entity (extends BossEntity, so stats/drops/
     *  progression are unchanged); hitbox 3.4x7.5, the long
     *  tail is visual only. */
    public static final RegistryObject<EntityType<GleamEyesEntity>>
            GLEAM_EYES = ENTITIES.register(
                    "gleam_eyes", () ->
                            EntityType.Builder.<GleamEyesEntity>of(
                                            GleamEyesEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(3.4F, 7.5F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("gleam_eyes"));
    /** fix537: WinterNicholas-01 GeckoLib model, floor-35 boss /
     *  giant-fir event / snowfall spawn. Dedicated entity (extends
     *  BossEntity, so stats/drops/progression are unchanged).
     *  Model ~8.1 wide x 12.3 high; hitbox 2.8x10.5 (PROVISIONAL)
     *  covers the torso/legs only (arms and the hat tip stick out,
     *  as fix533/534). Width 2.8 keeps the fir-event spawn point
     *  (fir +0.5, +9.5) clear of the clearing's cobblestone ring
     *  at r~11 (mobFits); 10.5 high fits the 15-high boss-room
     *  wall / 30-high fir clearing. Was 2.3x5.5. */
    public static final RegistryObject<EntityType<NicholasEntity>>
            NICHOLAS_RENEGADE = ENTITIES.register(
                    "nicholas_renegade", () ->
                            EntityType.Builder.<NicholasEntity>of(
                                            NicholasEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(2.8F, 10.5F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("nicholas_renegade"));
    /** fix533: Kagachi-01 GeckoLib model, floor-10 boss.
     *  Dedicated entity (extends BossEntity, so stats/drops/
     *  progression are unchanged); hitbox 2.4x8.0 under the
     *  ~9.5-block horn tips. */
    public static final RegistryObject<EntityType<KagachiEntity>>
            KAGACHI_SAMURAI_LORD = ENTITIES.register(
                    "kagachi_samurai_lord", () ->
                            EntityType.Builder.<KagachiEntity>of(
                                            KagachiEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(2.4F, 8.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("kagachi_samurai_lord"));
    /** fix538: AbyssalHorror-01 GeckoLib model (UW lair only,
     *  fix528). Dedicated entity (extends BossEntity, so the id,
     *  egg and lair are unchanged); split/escape/rebirth via
     *  AbyssalHorrorFight. Model ~19.0 wide x 13.4 high; hitbox
     *  6.5x9.5 PROVISIONAL (tentacles stick out). Was 7.0x7.5. */
    public static final RegistryObject<EntityType<AbyssalHorrorEntity>>
            ABYSSAL_HORROR = ENTITIES.register(
                    "abyssal_horror", () ->
                            EntityType.Builder.<AbyssalHorrorEntity>of(
                                            AbyssalHorrorEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(6.5F, 9.5F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("abyssal_horror"));
    /** fix538: Abyssal Horror escape fragment (x12, controller
     *  driven, not saved, no egg). Model ~0.86 wide. */
    public static final RegistryObject<EntityType<AbyssalShardEntity>>
            ABYSSAL_SHARD = ENTITIES.register(
                    "abyssal_shard", () ->
                            EntityType.Builder.<AbyssalShardEntity>of(
                                            AbyssalShardEntity::new,
                                            MobCategory.MISC)
                                    .sized(0.9F, 0.9F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(1)
                                    .noSave()
                                    .build("abyssal_shard"));
    /** fix537: GoldenSwordGolem-01 GeckoLib model (UW lair
     *  guardian / Silvary ally / crystal). Dedicated entity
     *  (extends BossEntity: stats, revive, drops, ally rules
     *  unchanged). Model ~13.3 wide x 12.4 high; hitbox 4.0x10.5
     *  (PROVISIONAL) is the central sword torso and leg stance --
     *  the curved blade arms reach well beyond it (fix533/534
     *  style). Kept under ~10.5 so it still passes low UW terrain
     *  and summons near the player. Was 3.8x9.0. */
    public static final RegistryObject<EntityType<SwordGolemEntity>>
            SWORD_GOLEM = ENTITIES.register(
                    "sword_golem", () ->
                            EntityType.Builder.<SwordGolemEntity>of(
                                            SwordGolemEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(4.0F, 10.5F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("sword_golem"));

    /** fix538: floor-2 Taurus kings (TaurusKings-01 GeckoLib
     *  models, one shared TaurusFight, Formation.VANGUARD).
     *  Hitboxes PROVISIONAL, torso only (weapons/horns stick
     *  out, fix533/534 style): Asterios model ~11.1 high ->
     *  3.2x9.5, Baran ~9.5 -> 3.0x8.0, Nato ~7.8 -> 2.6x6.5.
     *  All fit the 15-high boss-room wall. */
    public static final RegistryObject<EntityType<TaurusBossEntity>>
            ASTERIOS = ENTITIES.register(
                    "asterios", () ->
                            EntityType.Builder.<TaurusBossEntity>of(
                                            (type, level) ->
                                                    new TaurusBossEntity(
                                                            type, level,
                                                            com.example.saomod.entity.taurus.TaurusFight.Unit.ASTERIOS,
                                                            BossEntity.Kind.ASTERIOS),
                                            MobCategory.MONSTER)
                                    .sized(3.2F, 9.5F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("asterios"));
    public static final RegistryObject<EntityType<TaurusBossEntity>>
            NATO = ENTITIES.register(
                    "nato", () ->
                            EntityType.Builder.<TaurusBossEntity>of(
                                            (type, level) ->
                                                    new TaurusBossEntity(
                                                            type, level,
                                                            com.example.saomod.entity.taurus.TaurusFight.Unit.NATO,
                                                            BossEntity.Kind.NATO),
                                            MobCategory.MONSTER)
                                    .sized(2.6F, 6.5F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("nato"));
    public static final RegistryObject<EntityType<TaurusBossEntity>>
            BARAN = ENTITIES.register(
                    "baran", () ->
                            EntityType.Builder.<TaurusBossEntity>of(
                                            (type, level) ->
                                                    new TaurusBossEntity(
                                                            type, level,
                                                            com.example.saomod.entity.taurus.TaurusFight.Unit.BARAN,
                                                            BossEntity.Kind.BARAN),
                                            MobCategory.MONSTER)
                                    .sized(3.0F, 8.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("baran"));

    /** fix538: SBC Trommel Zwei (SBCTrommelZwei-04 (fix541, was -01) GeckoLib
     *  model), GGO desert raid boss. Model ~25.6 wide x 14.1
     *  high; hitbox 18.0x12.0 PROVISIONAL so the gun hitscan
     *  AABB covers hull, lenses and the inner funnels (part
     *  judgement then resolves inside TrommelFight.fire). */
    public static final RegistryObject<EntityType<SbcTrommelZweiEntity>>
            SBC_TROMMEL_ZWEI = ENTITIES.register(
                    "sbc_trommel_zwei", () ->
                            EntityType.Builder.<SbcTrommelZweiEntity>of(
                                            SbcTrommelZweiEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(18.0F, 12.0F).fireImmune()
                                    .clientTrackingRange(16)
                                    .updateInterval(2)
                                    .build("sbc_trommel_zwei"));

    /** fix539: Nerius-02 GeckoLib model, floor-3 boss.
     *  Dedicated entity (extends BossEntity). Model ~14.2 high
     *  x ~17.5 wide (roots/branches); hitbox 4.0x10.0
     *  PROVISIONAL, trunk only (fix533/534 style). */
    public static final RegistryObject<EntityType<NeriusEntity>>
            NERIUS = ENTITIES.register(
                    "nerius", () ->
                            EntityType.Builder.<NeriusEntity>of(
                                            NeriusEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(4.0F, 10.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("nerius"));

    /** fix540: Wythege-01 GeckoLib model, floor-4 boss.
     *  Dedicated entity (extends BossEntity). Model ~11.1 high
     *  x ~20 long incl. tail; hitbox 4.5x9.0 PROVISIONAL,
     *  body only (fix533/534 style). Not fireImmune (water
     *  boss; no fire rule in the specification). */
    public static final RegistryObject<EntityType<WythegeEntity>>
            WYTHEGE = ENTITIES.register(
                    "wythege", () ->
                            EntityType.Builder.<WythegeEntity>of(
                                            WythegeEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(4.5F, 9.0F)
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("wythege"));

    /** fix542: Fuscus-01 GeckoLib model, floor-5 boss.
     *  Dedicated entity (extends BossEntity). Model ~20 wide
     *  x ~18 high, weak sites out to x +/-8.5 in front;
     *  hitbox 16.0x17.0 PROVISIONAL so melee/projectile
     *  picking covers the body and both hands. Stationary. */
    public static final RegistryObject<EntityType<FuscusEntity>>
            FUSCUS = ENTITIES.register(
                    "fuscus", () ->
                            EntityType.Builder.<FuscusEntity>of(
                                            FuscusEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(16.0F, 17.0F)
                                    .clientTrackingRange(16)
                                    .updateInterval(2)
                                    .build("fuscus"));

    /** fix542: Fuscus rock hand/foot trap (child entity).
     *  Hitbox 10.0x12.0 PROVISIONAL, covering the weak sites
     *  (up to ~4.8 in front of the trap base, ~10 high);
     *  pickable only while the trap is visible. */
    public static final RegistryObject<EntityType<FuscusTrapEntity>>
            FUSCUS_TRAP = ENTITIES.register(
                    "fuscus_trap", () ->
                            EntityType.Builder.<FuscusTrapEntity>of(
                                            FuscusTrapEntity::new,
                                            MobCategory.MISC)
                                    .sized(10.0F, 12.0F)
                                    .clientTrackingRange(16)
                                    .updateInterval(2)
                                    .build("fuscus_trap"));

    /** fix542: Fuscus blue floor lines (static child entity,
     *  not pickable). */
    public static final RegistryObject<EntityType<FuscusLinesEntity>>
            FUSCUS_LINES = ENTITIES.register(
                    "fuscus_lines", () ->
                            EntityType.Builder.<FuscusLinesEntity>of(
                                            FuscusLinesEntity::new,
                                            MobCategory.MISC)
                                    .sized(20.0F, 1.0F)
                                    .clientTrackingRange(16)
                                    .updateInterval(20)
                                    .build("fuscus_lines"));

    /** fix543: IrrationalCube-01 GeckoLib model, floor-6
     *  boss. Dedicated entity (extends BossEntity). Cube
     *  ~12 a side, centre 8 above the origin; hitbox
     *  12.0x14.0 PROVISIONAL (top at centre+6). Stationary. */
    public static final RegistryObject<
            EntityType<IrrationalCubeEntity>>
            IRRATIONAL_CUBE = ENTITIES.register(
                    "irrational_cube", () ->
                            EntityType.Builder
                                    .<IrrationalCubeEntity>of(
                                            IrrationalCubeEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(12.0F, 14.0F)
                                    .clientTrackingRange(16)
                                    .updateInterval(2)
                                    .build("irrational_cube"));

    /** fix544: EmberWyrm-02 GeckoLib model, floor-7 boss
     *  (Agiela the Igneous Wyrm). Dedicated entity (extends
     *  BossEntity). Model 12.5 long, head top 5.0, wingspan
     *  ~16.64; hitbox 6.0x5.5 PROVISIONAL body only (the ZIP
     *  suggests split part hitboxes later; a single 16.64-wide
     *  box would register hits on empty air). Fire-immune
     *  (fire wyrm; breath/blast are its own attacks). */
    public static final RegistryObject<EntityType<EmberWyrmEntity>>
            EMBER_WYRM = ENTITIES.register(
                    "ember_wyrm", () ->
                            EntityType.Builder.<EmberWyrmEntity>of(
                                            EmberWyrmEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(6.0F, 5.5F).fireImmune()
                                    .clientTrackingRange(16)
                                    .updateInterval(2)
                                    .build("ember_wyrm"));

    /** fix163: 中立MOB ヒースクリフ (リベレイター剣+盾, no natural
     *  spawn) / ユウキ (マクアフィテル, rare natural spawn in the
     *  妖精の森 via biome modifier). Player-sized. */
    public static final RegistryObject<EntityType<SaoCharacterEntity>> HEATHCLIFF =
            registerCharacter("heathcliff", SaoCharacterEntity.Kind.HEATHCLIFF);
    public static final RegistryObject<EntityType<SaoCharacterEntity>> YUUKI =
            registerCharacter("yuuki", SaoCharacterEntity.Kind.YUUKI);
    /** fix396: 妖精王オベイロン — 世界樹ダンジョン最上階ボス
     *  (敵対、自然スポーンなし、1.4倍サイズ)。 */
    public static final RegistryObject<EntityType<SaoCharacterEntity>> OBERON =
            registerCharacter("oberon", SaoCharacterEntity.Kind.OBERON,
                    0.84F, 2.52F);

    /** fix520: An Incarnate of the Radius (Radius-08 GeckoLib
     *  model), the floor-100 boss. The old baked-mesh,
     *  multipart and BossEntity models are deleted; both ids
     *  below are the same boss (an_incarnate_of_the_radius is
     *  kept for existing spawn eggs / saves). Body hitbox
     *  6.0x9.9 per the specification; hair/arm parts are
     *  RadiusPartEntity hitboxes. */
    public static final RegistryObject<EntityType<RadiusBossEntity>>
            AN_INCARNATE_OF_THE_RADIUS = ENTITIES.register(
                    "an_incarnate_of_the_radius", () ->
                            EntityType.Builder.<RadiusBossEntity>of(
                                            RadiusBossEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(6.0F, 9.9F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("an_incarnate_of_the_radius"));
    public static final RegistryObject<EntityType<RadiusBossEntity>>
            RADIUS = ENTITIES.register(
                    "radius", () ->
                            EntityType.Builder.<RadiusBossEntity>of(
                                            RadiusBossEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(6.0F, 9.9F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .build("radius"));
    /** Invisible Radius hair/arm hitbox part. */
    public static final RegistryObject<EntityType<RadiusPartEntity>>
            RADIUS_PART = ENTITIES.register(
                    "radius_part", () ->
                            EntityType.Builder.<RadiusPartEntity>of(
                                            RadiusPartEntity::new,
                                            MobCategory.MISC)
                                    .sized(6.0F, 9.9F).fireImmune()
                                    .clientTrackingRange(12)
                                    .updateInterval(2)
                                    .noSave()
                                    .build("radius_part"));
    public static final RegistryObject<EntityType<RadiusGreatTreeEntity>>
            RADIUS_GREAT_TREE = ENTITIES.register(
                    "radius_great_tree", () ->
                            EntityType.Builder.<RadiusGreatTreeEntity>of(
                                            RadiusGreatTreeEntity::new,
                                            MobCategory.MONSTER)
                                    .sized(5.0F, 26.0F).fireImmune()
                                    .clientTrackingRange(12)
                                    .noSave()
                                    .build("radius_great_tree"));
    public static final RegistryObject<EntityType<RadiusBranchEntity>>
            RADIUS_BRANCH = ENTITIES.register(
                    "radius_branch", () ->
                            EntityType.Builder.<RadiusBranchEntity>of(
                                            RadiusBranchEntity::new,
                                            MobCategory.MISC)
                                    .sized(1.4F, 5.5F).fireImmune()
                                    .clientTrackingRange(8)
                                    .noSave()
                                    .build("radius_branch"));

    /** fix228: floor-1 field mobs (FieldMobs.zip). No natural spawn
     *  placement / biome modifier: ダイアウルフ is spawned by
     *  Aincrad floor-1 code, コボルト・ウォーリア only beside
     *  Illfang in the boss room. (アクアスライム: see SLIMES,
     *  fix286.) */
    public static final RegistryObject<EntityType<FieldMobEntity>>
            KOBOLD_WARRIOR = registerFieldMob("kobold_warrior",
                    FieldMobEntity.Kind.KOBOLD_WARRIOR, 0.9F, 2.0F);
    /** fix288: Kobold_Pack kinds (pack stats / sizes from the
     *  supplied .mob.json; warrior above keeps its boss-room
     *  sentinel stats). No natural spawn placement yet. */
    public static final RegistryObject<EntityType<FieldMobEntity>>
            KOBOLD_ARCHER = registerFieldMob("kobold_archer",
                    FieldMobEntity.Kind.KOBOLD_ARCHER, 0.75F, 1.95F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            KOBOLD_GUARD = registerFieldMob("kobold_guard",
                    FieldMobEntity.Kind.KOBOLD_GUARD, 0.85F, 2.0F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            KOBOLD_CHIEF = registerFieldMob("kobold_chief",
                    FieldMobEntity.Kind.KOBOLD_CHIEF, 0.85F, 2.05F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            DIRE_WOLF = registerFieldMob("dire_wolf",
                    FieldMobEntity.Kind.DIRE_WOLF, 0.9F, 1.45F);

    /** fix277: wolf family test (ナイトウルフ / フロストウルフ /
     *  《赤牙》ルグル). Spawn eggs only for now; no natural spawn
     *  placement, so they appear only where placed / summoned. */
    public static final RegistryObject<EntityType<FieldMobEntity>>
            NIGHT_WOLF = registerFieldMob("night_wolf",
                    FieldMobEntity.Kind.NIGHT_WOLF, 0.95F, 1.52F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            FROST_WOLF = registerFieldMob("frost_wolf",
                    FieldMobEntity.Kind.FROST_WOLF, 1.0F, 1.60F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            RED_FANG_RUGUL = registerFieldMob("red_fang_rugul",
                    FieldMobEntity.Kind.RED_FANG_RUGUL, 1.25F, 1.95F);

    /** fix279: boar (hoglin sheet) / rabbit families, renamed by
     *  look. Spawn eggs only for now; no natural spawn placement. */
    public static final RegistryObject<EntityType<FieldMobEntity>>
            FRENZY_BOAR = registerFieldMob("frenzy_boar",
                    FieldMobEntity.Kind.FRENZY_BOAR, 1.1F, 1.2F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            FLAME_BOAR = registerFieldMob("flame_boar",
                    FieldMobEntity.Kind.FLAME_BOAR, 1.1F, 1.2F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            ARMORED_BOAR = registerFieldMob("armored_boar",
                    FieldMobEntity.Kind.ARMORED_BOAR, 1.15F, 1.25F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            GRADO_FOREST_TYRANT = registerFieldMob("grado_forest_tyrant",
                    FieldMobEntity.Kind.GRADO_FOREST_TYRANT, 1.4F, 1.5F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            HORN_RABBIT = registerFieldMob("horn_rabbit",
                    FieldMobEntity.Kind.HORN_RABBIT, 0.6F, 0.9F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            SNOW_RABBIT = registerFieldMob("snow_rabbit",
                    FieldMobEntity.Kind.SNOW_RABBIT, 0.6F, 0.9F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            BLADE_RABBIT = registerFieldMob("blade_rabbit",
                    FieldMobEntity.Kind.BLADE_RABBIT, 0.65F, 0.95F);
    public static final RegistryObject<EntityType<FieldMobEntity>>
            GOLDEN_RABBIT = registerFieldMob("golden_rabbit",
                    FieldMobEntity.Kind.GOLDEN_RABBIT, 0.6F, 0.9F);

    /** fix276: slime family (28 kinds since fix286, incl.
     *  アクアスライム). No natural spawn placement: Aincrad pools
     *  + spawn eggs only. Magma family is fire-immune. */
    public static final Map<SlimeMobEntity.Kind,
            RegistryObject<EntityType<SlimeMobEntity>>> SLIMES =
            registerSlimes();

    private static Map<SlimeMobEntity.Kind,
            RegistryObject<EntityType<SlimeMobEntity>>> registerSlimes() {
        Map<SlimeMobEntity.Kind,
                RegistryObject<EntityType<SlimeMobEntity>>> map =
                new EnumMap<>(SlimeMobEntity.Kind.class);
        for (SlimeMobEntity.Kind kind : SlimeMobEntity.Kind.values()) {
            map.put(kind, ENTITIES.register(kind.id(), () -> {
                EntityType.Builder<SlimeMobEntity> builder =
                        EntityType.Builder.<SlimeMobEntity>of(
                                        (type, level) -> new SlimeMobEntity(
                                                type, level, kind),
                                        MobCategory.MONSTER)
                                .sized(kind.scale(), 0.92F * kind.scale())
                                .clientTrackingRange(10);
                if (kind.family() == SlimeMobEntity.Family.MAGMA) {
                    builder.fireImmune();
                }
                return builder.build(kind.id());
            }));
        }
        return map;
    }

    public static RegistryObject<EntityType<SlimeMobEntity>> slime(
            SlimeMobEntity.Kind kind) {
        return SLIMES.get(kind);
    }

    /** fix289: 亜人・戦士系 (144種 total; the floor-1 コボルト4種
     *  are the fix288 field mobs above, the other 140 live here).
     *  No natural spawn placement: Aincrad floor pools + eggs. */
    public static final Map<DemihumanWarriorEntity.Kind,
            RegistryObject<EntityType<DemihumanWarriorEntity>>>
            DEMIHUMANS = registerDemihumans();

    private static Map<DemihumanWarriorEntity.Kind,
            RegistryObject<EntityType<DemihumanWarriorEntity>>>
            registerDemihumans() {
        Map<DemihumanWarriorEntity.Kind,
                RegistryObject<EntityType<DemihumanWarriorEntity>>> map =
                new EnumMap<>(DemihumanWarriorEntity.Kind.class);
        for (DemihumanWarriorEntity.Kind kind
                : DemihumanWarriorEntity.Kind.values()) {
            map.put(kind, ENTITIES.register(kind.id(), () ->
                    EntityType.Builder.<DemihumanWarriorEntity>of(
                                    (type, level) ->
                                            new DemihumanWarriorEntity(
                                                    type, level, kind),
                                    MobCategory.MONSTER)
                            .sized(0.6F * kind.scale(),
                                    1.8F * kind.scale())
                            .clientTrackingRange(10)
                            .build(kind.id())));
        }
        return map;
    }

    public static RegistryObject<EntityType<DemihumanWarriorEntity>>
            demihuman(DemihumanWarriorEntity.Kind kind) {
        return DEMIHUMANS.get(kind);
    }

    /** fix290: 昆虫・節足動物 104種 (26 families x 4 tiers,
     *  supplied MobKit geo models). No natural spawn placement:
     *  Aincrad floor pools + eggs. */
    public static final Map<InsectMobEntity.Kind,
            RegistryObject<EntityType<InsectMobEntity>>>
            INSECTS = registerInsects();

    private static Map<InsectMobEntity.Kind,
            RegistryObject<EntityType<InsectMobEntity>>>
            registerInsects() {
        Map<InsectMobEntity.Kind,
                RegistryObject<EntityType<InsectMobEntity>>> map =
                new EnumMap<>(InsectMobEntity.Kind.class);
        for (InsectMobEntity.Kind kind
                : InsectMobEntity.Kind.values()) {
            map.put(kind, ENTITIES.register(kind.id(), () ->
                    EntityType.Builder.<InsectMobEntity>of(
                                    (type, level) ->
                                            new InsectMobEntity(
                                                    type, level, kind),
                                    MobCategory.MONSTER)
                            .sized(kind.width(), kind.height())
                            .clientTrackingRange(10)
                            .build(kind.id())));
        }
        return map;
    }

    public static RegistryObject<EntityType<InsectMobEntity>>
            insect(InsectMobEntity.Kind kind) {
        return INSECTS.get(kind);
    }

    /** fix291: 獣・哺乳類 252種 total; the first 12 kinds
     *  (wolves / boars / rabbits) are the fix277/fix279 field
     *  mobs above, the other 240 live here. No natural spawn
     *  placement: Aincrad floor pools + eggs. */
    public static final Map<MammalMobEntity.Kind,
            RegistryObject<EntityType<MammalMobEntity>>>
            MAMMALS = registerMammals();

    private static Map<MammalMobEntity.Kind,
            RegistryObject<EntityType<MammalMobEntity>>>
            registerMammals() {
        Map<MammalMobEntity.Kind,
                RegistryObject<EntityType<MammalMobEntity>>> map =
                new EnumMap<>(MammalMobEntity.Kind.class);
        for (MammalMobEntity.Kind kind
                : MammalMobEntity.Kind.values()) {
            map.put(kind, ENTITIES.register(kind.id(), () ->
                    EntityType.Builder.<MammalMobEntity>of(
                                    (type, level) ->
                                            new MammalMobEntity(
                                                    type, level, kind),
                                    MobCategory.MONSTER)
                            .sized(kind.width(), kind.height())
                            .clientTrackingRange(10)
                            .build(kind.id())));
        }
        return map;
    }

    public static RegistryObject<EntityType<MammalMobEntity>>
            mammal(MammalMobEntity.Kind kind) {
        return MAMMALS.get(kind);
    }

    private static RegistryObject<EntityType<FieldMobEntity>>
            registerFieldMob(String id, FieldMobEntity.Kind kind,
                             float width, float height) {
        return ENTITIES.register(id, () ->
                EntityType.Builder.<FieldMobEntity>of(
                                (type, level) ->
                                        new FieldMobEntity(type, level, kind),
                                MobCategory.MONSTER)
                        .sized(width, height).clientTrackingRange(10)
                        .build(id));
    }

    /** fix165: 特殊NPC ユイ (race + wings grantor, 妖精の森/村). */
    public static final RegistryObject<EntityType<YuiEntity>> YUI =
            ENTITIES.register("yui", () ->
                    EntityType.Builder.<YuiEntity>of(YuiEntity::new,
                                    MobCategory.CREATURE)
                            .sized(0.5F, 1.5F).clientTrackingRange(10)
                            .build("yui"));

    /** fix269: 特殊NPC シノン (総督府; talking unlocks
     *  GGOカスタマイズ). Placed beside the merchants by
     *  GgoCustomize.onPlayerTick; no natural spawn. */
    public static final RegistryObject<EntityType<SinonEntity>> SINON =
            ENTITIES.register("sinon", () ->
                    EntityType.Builder.<SinonEntity>of(SinonEntity::new,
                                    MobCategory.CREATURE)
                            .sized(0.6F, 1.8F).clientTrackingRange(10)
                            .build("sinon"));

    /** fix280: SAO NPC 11人 (キリト/アスナ/クライン/エギル/
     *  リズベット/シリカ/ユイ(SAO)/アルゴ = Aincrad only,
     *  シノン(ALO)/リーファ(ALO) = fairy village, all friendly;
     *  デスガン = hostile in the desert, neutral in the 総督府).
     *  Placement ensured by SaoNpcPlacement; only the hostile
     *  desert デスガン has a natural spawn (biome modifier). */
    public static final Map<SaoNpcEntity.Kind,
            RegistryObject<EntityType<SaoNpcEntity>>> NPCS =
            registerNpcs();

    private static Map<SaoNpcEntity.Kind,
            RegistryObject<EntityType<SaoNpcEntity>>> registerNpcs() {
        Map<SaoNpcEntity.Kind,
                RegistryObject<EntityType<SaoNpcEntity>>> map =
                new EnumMap<>(SaoNpcEntity.Kind.class);
        for (SaoNpcEntity.Kind kind : SaoNpcEntity.Kind.values()) {
            map.put(kind, ENTITIES.register(kind.id(), () ->
                    EntityType.Builder.<SaoNpcEntity>of(
                                    (type, level) -> new SaoNpcEntity(
                                            type, level, kind),
                                    kind.behavior()
                                            == SaoNpcEntity.Behavior.HOSTILE
                                            ? MobCategory.MONSTER
                                            : MobCategory.CREATURE)
                            .sized(0.6F, 1.8F).clientTrackingRange(10)
                            .build(kind.id())));
        }
        return map;
    }

    public static RegistryObject<EntityType<SaoNpcEntity>> npc(
            SaoNpcEntity.Kind kind) {
        return NPCS.get(kind);
    }

    /** fix166: 総督府 GGO shop NPC (weapon / ammo / item kinds). */
    public static final RegistryObject<EntityType<GgoMerchantEntity>> GGO_MERCHANT =
            ENTITIES.register("ggo_merchant", () ->
                    EntityType.Builder.<GgoMerchantEntity>of(GgoMerchantEntity::new,
                                    MobCategory.CREATURE)
                            .sized(0.6F, 1.8F).clientTrackingRange(10)
                            .build("ggo_merchant"));

    /** fix350: 総督府ミニゲーム「Untouchable!」のガンマン.
     *  Placed with its lane by UntouchableArena near the merchants;
     *  no natural spawn. */
    public static final RegistryObject<EntityType<UntouchableGunmanEntity>>
            UNTOUCHABLE_GUNMAN =
            ENTITIES.register("untouchable_gunman", () ->
                    EntityType.Builder.<UntouchableGunmanEntity>of(
                                    UntouchableGunmanEntity::new,
                                    MobCategory.CREATURE)
                            .sized(0.6F, 1.8F).clientTrackingRange(10)
                            .build("untouchable_gunman"));

    /** fix359: 武装集団 -- hostile gunmen guarding a field camp
     *  (ggo.ArmedGroupCamp builds the camp and spawns the group;
     *  no natural spawn placement). */
    public static final RegistryObject<EntityType<ArmedGroupEntity>>
            ARMED_GROUP_MEMBER =
            ENTITIES.register("armed_group_member", () ->
                    EntityType.Builder.<ArmedGroupEntity>of(
                                    ArmedGroupEntity::new,
                                    MobCategory.MONSTER)
                            .sized(0.6F, 1.8F).clientTrackingRange(10)
                            .build("armed_group_member"));

    /** fix496: GGO rental vehicles (buggy / bike / mech
     *  horse). No natural spawn; rented at the Glocken
     *  terminal, spawn eggs for testing. */
    public static final RegistryObject<EntityType<VehicleEntity>>
            GGO_BUGGY = ENTITIES.register("ggo_buggy", () ->
                    EntityType.Builder.<VehicleEntity>of(
                                    (type, level) -> new VehicleEntity(
                                            type, level,
                                            VehicleEntity.Kind.BUGGY),
                                    MobCategory.MISC)
                            .sized(1.9F, 1.7F)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .build("ggo_buggy"));
    public static final RegistryObject<EntityType<VehicleEntity>>
            GGO_BIKE = ENTITIES.register("ggo_bike", () ->
                    EntityType.Builder.<VehicleEntity>of(
                                    (type, level) -> new VehicleEntity(
                                            type, level,
                                            VehicleEntity.Kind.BIKE),
                                    MobCategory.MISC)
                            .sized(1.1F, 1.5F)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .build("ggo_bike"));
    public static final RegistryObject<EntityType<VehicleEntity>>
            GGO_MECH_HORSE = ENTITIES.register("ggo_mech_horse",
                    () -> EntityType.Builder.<VehicleEntity>of(
                                    (type, level) -> new VehicleEntity(
                                            type, level,
                                            VehicleEntity.Kind
                                                    .MECH_HORSE),
                                    MobCategory.MISC)
                            .sized(1.3F, 2.3F)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .build("ggo_mech_horse"));

    private static RegistryObject<EntityType<SaoCharacterEntity>> registerCharacter(
            String id, SaoCharacterEntity.Kind kind) {
        return registerCharacter(id, kind, 0.6F, 1.8F);
    }

    private static RegistryObject<EntityType<SaoCharacterEntity>> registerCharacter(
            String id, SaoCharacterEntity.Kind kind, float width, float height) {
        return ENTITIES.register(id, () ->
                EntityType.Builder.<SaoCharacterEntity>of(
                                (type, level) -> new SaoCharacterEntity(type, level, kind),
                                MobCategory.CREATURE)
                        .sized(width, height).clientTrackingRange(10).build(id));
    }

    /** Thrown weapon projectile (all throwing weapons share one type). */
    public static final RegistryObject<EntityType<ThrownWeaponEntity>> THROWN_WEAPON =
            ENTITIES.register("thrown_weapon", () ->
                    EntityType.Builder.<ThrownWeaponEntity>of(ThrownWeaponEntity::new,
                                    MobCategory.MISC)
                            .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(2)
                            .fireImmune().build("thrown_weapon"));

    private static RegistryObject<EntityType<BossEntity>> register(String id,
            BossEntity.Kind kind, float width, float height) {
        RegistryObject<EntityType<BossEntity>> obj = ENTITIES.register(id, () ->
                EntityType.Builder.<BossEntity>of(
                                (type, level) -> new BossEntity(type, level, kind),
                                MobCategory.MONSTER)
                        .sized(width, height).fireImmune().build(id));
        ALL.add(obj);
        return obj;
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(XRPHAN_WHITE_WYRM.get(), BossEntity.attributes(400.0, 18.0, 0.32).build());
        // fix526: Illfang-01 initial values (placeholder):
        // HP 800; clip damage is in IllfangFight (10/5/13/16).
        event.put(ILLFANG_KOBOLD_LORD.get(), BossEntity.attributes(800.0, 16.0, 0.3).build());
        event.put(RUIN_KOBOLD_SENTINEL.get(),
                RuinSentinelEntity.attributes().build());
        // fix528: Gosilsa floor 71 (provisional): HP 3000 / attack
        // 30 / armour 12; Aincrad's summon minimum (180+14*floor HP,
        // 8+0.28*floor attack = 1174 / 27.9 at floor 71) is lower,
        // so these values stand.
        event.put(GOSILSA_BULL_HEADED_TORMENTOR.get(),
                GosilsaEntity.gosilsaAttributes().build());
        // fix529: Hrimgar floor 14 (provisional, spec): HP 800 /
        // attack 14 / armour 6 / speed 0.25. Aincrad summon
        // minimum HP 376 / attack 11.9 is lower, values stand.
        event.put(HRIMGAR_FROSTFANG_WARLORD.get(),
                HrimgarEntity.hrimgarAttributes().build());
        // fix531: Kodra x5 (provisional pack values HP26/atk4).
        event.put(KODRA.get(), KodraEntity.attributes().build());
        event.put(KODRA_EMBER.get(), KodraEntity.attributes().build());
        event.put(KODRA_FROST.get(), KodraEntity.attributes().build());
        event.put(KODRA_MOSS.get(), KodraEntity.attributes().build());
        event.put(KODRA_STORM.get(), KodraEntity.attributes().build());
        // fix536: leopards x8 (provisional HP30/atk6/speed0.30).
        event.put(LEOPARD_MOONFLECK.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_LEAFSHADE.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_FROSTCLAW.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_SCORCH_EAR.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_THUNDERMARK.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_ROCKCLAW.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_TIDEFIN.get(), LeopardEntity.attributes().build());
        event.put(LEOPARD_SHADOWTAIL.get(), LeopardEntity.attributes().build());
        // fix534: HP 1800 per FatalScythe-01 spec (was 600).
        event.put(FATAL_SCYTHE.get(), BossEntity.attributes(1800.0, 28.0, 0.28).build());
        // fix535: Dorzel HP 7200 = ChaosDrakeFight.MAX_HP (README
        // provisional); attack / speed unused (clips judge, the
        // entity is steered directly). Aincrad summon minimum at
        // floor 91 (1454 HP) is lower, so 7200 stands.
        event.put(DORZEL_CHAOS_DRAKE.get(), BossEntity.attributes(
                com.example.saomod.entity.drake.ChaosDrakeFight.MAX_HP,
                30.0, 0.3).build());
        event.put(SKULL_REAPER.get(), BossEntity.attributes(500.0, 26.0, 0.38).build());
        event.put(GLEAM_EYES.get(), BossEntity.attributes(450.0, 22.0, 0.32).build());
        event.put(NICHOLAS_RENEGADE.get(), BossEntity.attributes(350.0, 20.0, 0.3).build());
        event.put(KAGACHI_SAMURAI_LORD.get(), BossEntity.attributes(420.0, 22.0, 0.34).build());
        // fix538: HP 2400 = AbyssalHorrorFight.MAX_HP (ZIP
        // PROVISIONAL; was 700). Attack attribute unused (clips
        // judge), speed PROVISIONAL (host steering).
        event.put(ABYSSAL_HORROR.get(), BossEntity.attributes(
                com.example.saomod.entity.abyss.AbyssalHorrorFight.MAX_HP,
                24.0, 0.24).build());
        event.put(ABYSSAL_SHARD.get(),
                net.minecraft.world.entity.Mob
                        .createMobAttributes()
                        .add(net.minecraft.world.entity.ai.attributes
                                .Attributes.MAX_HEALTH, 1.0)
                        .build());
        event.put(SWORD_GOLEM.get(), BossEntity.attributes(550.0, 24.0, 0.28).build());
        // fix538: Taurus kings HP from TaurusKings-01 (PROVISIONAL
        // ZIP values 1800/540/870); attack attribute unused (clips
        // judge), speed PROVISIONAL. Aincrad summon minimum at
        // floor 2 (208 HP) is lower, so these stand.
        event.put(ASTERIOS.get(), BossEntity.attributes(1800.0, 24.0, 0.28).build());
        event.put(NATO.get(), BossEntity.attributes(540.0, 16.0, 0.34).build());
        event.put(BARAN.get(), BossEntity.attributes(870.0, 20.0, 0.30).build());
        // fix538: HP 3200 = TrommelFight.HP (ZIP PROVISIONAL);
        // attack attribute unused (clips judge), speed
        // PROVISIONAL (host steering).
        event.put(SBC_TROMMEL_ZWEI.get(), BossEntity.attributes(
                com.example.saomod.entity.trommel.TrommelFight.HP,
                24.0, 0.20).build());
        // fix539: HP 2000 = NeriusFight.MAX_HP (ZIP PROVISIONAL);
        // attack attribute unused (clips judge), speed
        // PROVISIONAL (root-walk steering). Aincrad summon
        // minimum at floor 3 (222 HP) is lower, so 2000 stands.
        event.put(NERIUS.get(), BossEntity.attributes(
                com.example.saomod.entity.nerius.NeriusFight.MAX_HP,
                18.0, 0.18).build());
        // fix540: HP 3000 = WythegeFight.MAX_HP (6 bars x 500,
        // ZIP PROVISIONAL); attack attribute unused (clips
        // judge), speed PROVISIONAL (walk steering). Aincrad
        // summon minimum at floor 4 (236 HP) is lower, so
        // 3000 stands.
        event.put(WYTHEGE.get(), BossEntity.attributes(
                com.example.saomod.entity.wythege.WythegeFight.MAX_HP,
                18.0, 0.22).build());
        // fix542: HP 2200 = FuscusFight.HP (ZIP PROVISIONAL);
        // attack attribute unused (traps judge), speed unused
        // (stationary). Aincrad summon minimum at floor 5
        // (250 HP) is lower, so 2200 stands.
        event.put(FUSCUS.get(), BossEntity.attributes(
                com.example.saomod.entity.fuscus.FuscusFight.HP,
                20.0, 0.0).build());
        // fix543: HP 2400 = CubeFight default (ZIP
        // PROVISIONAL); attack/speed unused (stationary,
        // damage gated by the door/rotation puzzle).
        event.put(IRRATIONAL_CUBE.get(), BossEntity.attributes(
                2400.0, 20.0, 0.0).build());
        // fix544: HP 2400 = EmberSettings.DEFAULT.maxHp()
        // (3 bars x 800, ZIP PROVISIONAL); attack/speed unused
        // (stationary rotation, clips judge).
        event.put(EMBER_WYRM.get(), BossEntity.attributes(
                com.example.saomod.entity.ember.EmberSettings
                        .DEFAULT.maxHp(), 20.0, 0.0).build());
        // fix381: ユウキは足が速く攻撃・HPが高い / ヒースクリフは
        // HP・防御・攻撃が高い (数値は仮)。心意でしか倒せないのは
        // SaoCharacterEntity.hurt 側。
        event.put(HEATHCLIFF.get(),
                SaoCharacterEntity.attributes(600.0, 22.0, 0.32, 16.0, 8.0, 0.8).build());
        event.put(YUUKI.get(),
                SaoCharacterEntity.attributes(400.0, 18.0, 0.46, 6.0, 2.0, 0.4).build());
        // fix402: オベイロン HP1600・攻撃28・防御18・速度0.24 (仮)。
        event.put(OBERON.get(),
                SaoCharacterEntity.attributes(1600.0, 28.0, 0.24, 18.0, 8.0, 1.0).build());
        // fix520: Radius floor-100 boss + great tree.
        event.put(AN_INCARNATE_OF_THE_RADIUS.get(),
                RadiusBossEntity.attributes().build());
        event.put(RADIUS.get(), RadiusBossEntity.attributes().build());
        event.put(RADIUS_GREAT_TREE.get(),
                RadiusGreatTreeEntity.attributes().build());
        // fix228: floor-1 stats (placeholders); Aincrad scaling adds
        // +6% HP / +3% attack per floor on top when spawned there.
        event.put(KOBOLD_WARRIOR.get(),
                FieldMobEntity.attributes(45.0, 7.0, 0.30, 4.0, 0.3).build());
        // fix288: pack stats (HP/attack/speed from .mob.json;
        // guard armour + knockback resistance for the shield).
        event.put(KOBOLD_ARCHER.get(),
                FieldMobEntity.attributes(18.0, 4.0, 0.29, 2.0, 0.1).build());
        event.put(KOBOLD_GUARD.get(),
                FieldMobEntity.attributes(30.0, 5.0, 0.24, 8.0, 0.6).build());
        event.put(KOBOLD_CHIEF.get(),
                FieldMobEntity.attributes(38.0, 7.0, 0.30, 5.0, 0.4).build());
        event.put(DIRE_WOLF.get(),
                FieldMobEntity.attributes(30.0, 6.0, 0.38, 2.0, 0.1).build());
        // fix277: wolf family stats (placeholders).
        event.put(NIGHT_WOLF.get(),
                FieldMobEntity.attributes(42.0, 8.0, 0.40, 2.0, 0.1).build());
        event.put(FROST_WOLF.get(),
                FieldMobEntity.attributes(48.0, 8.0, 0.36, 4.0, 0.2).build());
        event.put(RED_FANG_RUGUL.get(),
                FieldMobEntity.attributes(180.0, 14.0, 0.38, 6.0, 0.5).build());
        // fix279: boar / rabbit stats (placeholders).
        event.put(FRENZY_BOAR.get(),
                FieldMobEntity.attributes(40.0, 7.0, 0.34, 2.0, 0.3).build());
        event.put(FLAME_BOAR.get(),
                FieldMobEntity.attributes(52.0, 9.0, 0.34, 3.0, 0.3).build());
        event.put(ARMORED_BOAR.get(),
                FieldMobEntity.attributes(64.0, 9.0, 0.30, 8.0, 0.6).build());
        event.put(GRADO_FOREST_TYRANT.get(),
                FieldMobEntity.attributes(220.0, 15.0, 0.34, 8.0, 0.7).build());
        event.put(HORN_RABBIT.get(),
                FieldMobEntity.attributes(24.0, 5.0, 0.42, 0.0, 0.0).build());
        event.put(SNOW_RABBIT.get(),
                FieldMobEntity.attributes(32.0, 6.0, 0.42, 1.0, 0.0).build());
        event.put(BLADE_RABBIT.get(),
                FieldMobEntity.attributes(44.0, 9.0, 0.44, 4.0, 0.1).build());
        event.put(GOLDEN_RABBIT.get(),
                FieldMobEntity.attributes(60.0, 8.0, 0.48, 2.0, 0.0).build());
        // fix276: slime family stats from the Kind table.
        for (SlimeMobEntity.Kind kind : SlimeMobEntity.Kind.values()) {
            event.put(SLIMES.get(kind).get(),
                    SlimeMobEntity.attributes(kind).build());
        }
        // fix289: 亜人・戦士系 stats from the Kind table.
        for (DemihumanWarriorEntity.Kind kind
                : DemihumanWarriorEntity.Kind.values()) {
            event.put(DEMIHUMANS.get(kind).get(),
                    DemihumanWarriorEntity.attributes(kind).build());
        }
        // fix290: 昆虫・節足動物 stats from the Kind table
        // (supplied .mob.json HP / attack / speed).
        for (InsectMobEntity.Kind kind
                : InsectMobEntity.Kind.values()) {
            event.put(INSECTS.get(kind).get(),
                    InsectMobEntity.attributes(kind).build());
        }
        // fix291: 獣・哺乳類 stats from the Kind table.
        for (MammalMobEntity.Kind kind
                : MammalMobEntity.Kind.values()) {
            event.put(MAMMALS.get(kind).get(),
                    MammalMobEntity.attributes(kind).build());
        }
        event.put(YUI.get(), YuiEntity.attributes().build());
        event.put(GGO_MERCHANT.get(), GgoMerchantEntity.attributes().build());
        event.put(UNTOUCHABLE_GUNMAN.get(),
                UntouchableGunmanEntity.attributes().build());
        event.put(ARMED_GROUP_MEMBER.get(),
                ArmedGroupEntity.attributes().build());
        event.put(SINON.get(), SinonEntity.attributes().build());
        // fix280: SAO NPC stats from the Kind table (placeholders).
        for (SaoNpcEntity.Kind kind : SaoNpcEntity.Kind.values()) {
            event.put(NPCS.get(kind).get(),
                    SaoNpcEntity.attributes(kind).build());
        }
    }

    /**
     * Natural-spawn placements. Which biomes each boss can appear in is
     * data-driven (data/saomod/forge/biome_modifier/*_spawn.json, very low
     * weights); the predicate adds the per-boss conditions (snowfall for
     * ニコラス, altitude, cave/ocean, no duplicates, summon-only refusal).
     * Spawn eggs / summon crystals / commands bypass the natural gate.
     */
    @SubscribeEvent
    public static void onSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(XRPHAN_WHITE_WYRM.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.XRPHAN,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(ILLFANG_KOBOLD_LORD.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.ILLFANG,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix528: floor boss only (gate refuses natural spawns).
        event.register(GOSILSA_BULL_HEADED_TORMENTOR.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.GOSILSA,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix529: floor boss only (gate refuses natural spawns).
        event.register(HRIMGAR_FROSTFANG_WARLORD.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.HRIMGAR,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix535: floor boss only (gate refuses natural spawns).
        event.register(DORZEL_CHAOS_DRAKE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.DORZEL,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(FATAL_SCYTHE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.FATAL_SCYTHE,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(SKULL_REAPER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.SKULL_REAPER,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GLEAM_EYES.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.GLEAM_EYES,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix537: dedicated NicholasEntity type (same gate).
        event.register(NICHOLAS_RENEGADE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.NICHOLAS,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(KAGACHI_SAMURAI_LORD.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.KAGACHI,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix12: OCEAN_FLOOR heightmap, not MOTION_BLOCKING_NO_LEAVES.
        // The latter tops out at the water surface, so the candidate
        // was above water (y>=63, not in fluid) and the natural-spawn
        // gate could never pass. Ocean floor puts it underwater.
        placement(event, ABYSSAL_HORROR, BossEntity.Kind.ABYSSAL_HORROR,
                SpawnPlacements.Type.IN_WATER, Heightmap.Types.OCEAN_FLOOR);
        // fix537: dedicated SwordGolemEntity type (same gate).
        event.register(SWORD_GOLEM.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.SWORD_GOLEM,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix538: Taurus kings, summoned only (same gate).
        for (var taurus : new RegistryObject<?>[]{ASTERIOS, NATO, BARAN}) {
            @SuppressWarnings("unchecked")
            RegistryObject<EntityType<TaurusBossEntity>> type =
                    (RegistryObject<EntityType<TaurusBossEntity>>) taurus;
            BossEntity.Kind kind = type == ASTERIOS
                    ? BossEntity.Kind.ASTERIOS
                    : type == NATO ? BossEntity.Kind.NATO
                    : BossEntity.Kind.BARAN;
            event.register(type.get(),
                    SpawnPlacements.Type.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (entityType, level, spawnType, pos, random) ->
                            BossEntity.checkNaturalSpawn(kind,
                                    entityType, level, spawnType, pos,
                                    random),
                    SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
        // fix538: SBC Trommel Zwei -- GGO desert natural spawn
        // is driven by GgoDimension, never biome modifiers.
        event.register(SBC_TROMMEL_ZWEI.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.SBC_TROMMEL_ZWEI,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix539: floor-3 Nerius, summoned only (same gate).
        event.register(NERIUS.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.NERIUS,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix540: floor-4 Wythege, summoned only (same gate).
        event.register(WYTHEGE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.WYTHEGE,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix542: floor-5 Fuscus, summoned only (same gate).
        event.register(FUSCUS.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.FUSCUS,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix543: floor-6 Irrational Cube, summoned only.
        event.register(IRRATIONAL_CUBE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.IRRATIONAL_CUBE,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix544: floor-7 Agiela (Ember Wyrm), summoned only.
        event.register(EMBER_WYRM.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(
                                BossEntity.Kind.AGIELA,
                                entityType, level, spawnType, pos,
                                random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix163: ユウキ only (ヒースクリフ has no natural spawn).
        event.register(YUUKI.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SaoCharacterEntity::checkYuukiSpawn,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // fix165: ユイ natural spawn (biome modifier + village override;
        // predicate caps her to one per wide area).
        // fix280: hostile desert デスガン natural spawn (desert
        // biome modifier; predicate keeps him out of the 総督府).
        event.register(NPCS.get(SaoNpcEntity.Kind.DEATH_GUN).get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SaoNpcEntity::checkDeathGunSpawn,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(YUI.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                YuiEntity::checkSpawn,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static void placement(SpawnPlacementRegisterEvent event,
            RegistryObject<? extends EntityType<? extends BossEntity>> type,
            BossEntity.Kind kind,
            SpawnPlacements.Type placementType) {
        placement(event, type, kind, placementType,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);
    }

    private static void placement(SpawnPlacementRegisterEvent event,
            RegistryObject<? extends EntityType<? extends BossEntity>> type,
            BossEntity.Kind kind,
            SpawnPlacements.Type placementType, Heightmap.Types heightmap) {
        event.register(type.get(), placementType, heightmap,
                (entityType, level, spawnType, pos, random) ->
                        BossEntity.checkNaturalSpawn(kind, entityType, level,
                                spawnType, pos, random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
