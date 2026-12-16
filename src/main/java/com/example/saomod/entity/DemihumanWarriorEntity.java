package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * fix289: 亜人・戦士系 144種 (user-supplied
 * SAO_MOD_Demihuman_Warrior_144_Textures.zip, 64x64 skins used
 * byte-identical, never altered). The floor-1 コボルト4種 are
 * the fix288 FieldMobEntity pack kinds, so this class carries
 * the remaining 140 kinds (36 families x 4 tiers in total).
 * Stats are placeholders derived from the manifest floor/tier;
 * Aincrad floor scaling applies on top when spawned there.
 * No natural-spawn placement: Aincrad floor pools + spawn eggs.
 */
public class DemihumanWarriorEntity extends Monster
        implements RangedAttackMob {

    public enum Kind {
        TAUROS("tauros", 2, 0, 0x503010, 0x909070),
        MORNING_DEW_TAUROS("morning_dew_tauros", 2, 1, 0x505030, 0x909070),
        IRON_ARMORED_TAUROS("iron_armored_tauros", 2, 2, 0x505050, 0xD0B0B0),
        MEADOW_CHAMPION_TAUROS("meadow_champion_tauros", 2, 3, 0x503010, 0xB09050),
        BAMBOO_SHINOBI_ONI("bamboo_shinobi_oni", 7, 0, 0x303030, 0xD03030),
        BAMBOO_SHADOW_SHINOBI_ONI("bamboo_shadow_shinobi_oni", 7, 1, 0x505030, 0x709050),
        VANGUARD_SHINOBI_ONI("vanguard_shinobi_oni", 7, 2, 0x303030, 0xF0D050),
        BAMBOO_GROVE_CHAMPION_SHINOBI_ONI("bamboo_grove_champion_shinobi_oni", 7, 3, 0x303030, 0x707030),
        DRAGON_TOOTH_SOLDIER("dragon_tooth_soldier", 10, 0, 0x303030, 0xB03030),
        SMOLDERING_DRAGON_TOOTH_SOLDIER("smoldering_dragon_tooth_soldier", 10, 1, 0x503030, 0xD05030),
        VANGUARD_DRAGON_TOOTH_SOLDIER("vanguard_dragon_tooth_soldier", 10, 2, 0x303030, 0xB03030),
        DRAGON_NEST_CHAMPION_SOLDIER("dragon_nest_champion_soldier", 10, 3, 0x701010, 0x907030),
        LIZARDMAN("lizardman", 11, 0, 0x707050, 0x305030),
        MARSH_MIST_LIZARDMAN("marsh_mist_lizardman", 11, 1, 0x307050, 0x70B070),
        VANGUARD_LIZARDMAN("vanguard_lizardman", 11, 2, 0x707050, 0x303030),
        REED_PLAIN_CALAMITY_LIZARDMAN("reed_plain_calamity_lizardman", 11, 3, 0x305030, 0x909030),
        FOREST_GOBLIN("forest_goblin", 16, 0, 0x305030, 0x509050),
        DEEP_GREEN_FOREST_GOBLIN("deep_green_forest_goblin", 16, 1, 0x307050, 0x50B070),
        VANGUARD_FOREST_GOBLIN("vanguard_forest_goblin", 16, 2, 0x505030, 0x909050),
        SEA_OF_TREES_CHAMPION_GOBLIN("sea_of_trees_champion_goblin", 16, 3, 0x505030, 0xB07030),
        ROSE_KNIGHT("rose_knight", 18, 0, 0x909090, 0x901030),
        POLLEN_ROSE_KNIGHT("pollen_rose_knight", 18, 1, 0x909070, 0x903030),
        BLACK_CLAD_ROSE_KNIGHT("black_clad_rose_knight", 18, 2, 0x505050, 0xF09050),
        FLOWER_GARDEN_CHAMPION_ROSE_KNIGHT("flower_garden_champion_rose_knight", 18, 3, 0x907070, 0xD07030),
        SWAMP_SHAMAN("swamp_shaman", 19, 0, 0x303030, 0x509050),
        MIASMA_SWAMP_SHAMAN("miasma_swamp_shaman", 19, 1, 0x503050, 0x707070),
        VANGUARD_SWAMP_SHAMAN("vanguard_swamp_shaman", 19, 2, 0x503030, 0x509050),
        BLACK_MARSH_CHAMPION_SHAMAN("black_marsh_champion_shaman", 19, 3, 0x303030, 0x909030),
        SAND_BANDIT("sand_bandit", 22, 0, 0x907050, 0xD0B070),
        SANDSTORM_BANDIT("sandstorm_bandit", 22, 1, 0x705030, 0x909050),
        BLACK_CLAD_SAND_BANDIT("black_clad_sand_bandit", 22, 2, 0x505030, 0xD03030),
        CARAVAN_ROUTE_CALAMITY_BANDIT("caravan_route_calamity_bandit", 22, 3, 0x907030, 0xB09070),
        HEAVY_ORC("heavy_orc", 25, 0, 0x505050, 0xB03030),
        WAR_DUST_HEAVY_ORC("war_dust_heavy_orc", 25, 1, 0x505050, 0x909050),
        BLACK_CLAD_HEAVY_ORC("black_clad_heavy_orc", 25, 2, 0x303030, 0xD03030),
        RUINED_CASTLE_CALAMITY_ORC("ruined_castle_calamity_orc", 25, 3, 0x505030, 0x909050),
        STARGAZER_PRIEST("stargazer_priest", 29, 0, 0x303050, 0xD0D090),
        STARDUST_PRIEST("stardust_priest", 29, 1, 0x505050, 0xD0D090),
        VANGUARD_STARGAZER_PRIEST("vanguard_stargazer_priest", 29, 2, 0x503050, 0xB09070),
        OBSERVATORY_CALAMITY_PRIEST("observatory_calamity_priest", 29, 3, 0x303050, 0xB09050),
        TEMPLE_GUARD("temple_guard", 30, 0, 0xB09030, 0xB0B0B0),
        SCORCHING_SUN_TEMPLE_GUARD("scorching_sun_temple_guard", 30, 1, 0xB07030, 0xF0D0B0),
        IRON_ARMORED_TEMPLE_GUARD("iron_armored_temple_guard", 30, 2, 0x907050, 0xD0D0D0),
        SUN_TEMPLE_CALAMITY_GUARD("sun_temple_calamity_guard", 30, 3, 0x907030, 0xB09070),
        SUBTERRANEAN_FISHMAN("subterranean_fishman", 34, 0, 0x507070, 0x50B0B0),
        DARK_CURRENT_FISHMAN("dark_current_fishman", 34, 1, 0x307070, 0x50B0B0),
        VANGUARD_SUBTERRANEAN_FISHMAN("vanguard_subterranean_fishman", 34, 2, 0x505050, 0x509090),
        UNDERGROUND_RIVER_CHAMPION_FISHMAN("underground_river_champion_fishman", 34, 3, 0x305050, 0x90B070),
        SMITH_GOBLIN("smith_goblin", 35, 0, 0x303030, 0x507050),
        FURNACE_FIRE_SMITH_GOBLIN("furnace_fire_smith_goblin", 35, 1, 0x705030, 0xB09050),
        VANGUARD_SMITH_GOBLIN("vanguard_smith_goblin", 35, 2, 0x303030, 0x707030),
        FORGE_TOWN_CALAMITY_GOBLIN("forge_town_calamity_goblin", 35, 3, 0x505030, 0xF0F050),
        JAILER_OGRE("jailer_ogre", 37, 0, 0x303030, 0x905050),
        IRON_CHAIN_JAILER_OGRE("iron_chain_jailer_ogre", 37, 1, 0x505030, 0xB07050),
        BLACK_CLAD_JAILER_OGRE("black_clad_jailer_ogre", 37, 2, 0x303030, 0xD03030),
        PRISON_CALAMITY_OGRE("prison_calamity_ogre", 37, 3, 0x703030, 0x907050),
        OBSIDIAN_MAGIC_SWORDSMAN("obsidian_magic_swordsman", 39, 0, 0x101030, 0x503090),
        OBSIDIAN_GLOW_MAGIC_SWORDSMAN("obsidian_glow_magic_swordsman", 39, 1, 0x503070, 0x7050B0),
        BLACK_CLAD_OBSIDIAN_SWORDSMAN("black_clad_obsidian_swordsman", 39, 2, 0x101030, 0x503050),
        OBSIDIAN_CAVE_CHAMPION_SWORDSMAN("obsidian_cave_champion_swordsman", 39, 3, 0x301030, 0x705050),
        MINOTAUR("minotaur", 40, 0, 0x503030, 0xD07030),
        LEYLINE_MINOTAUR("leyline_minotaur", 40, 1, 0x705030, 0xB07050),
        BLACK_CLAD_MINOTAUR("black_clad_minotaur", 40, 2, 0x303030, 0xD05030),
        UNDERWORLD_CALAMITY_MINOTAUR("underworld_calamity_minotaur", 40, 3, 0x503030, 0x909050),
        ICE_SHIELD_SOLDIER("ice_shield_soldier", 44, 0, 0x7090B0, 0xD0F0F0),
        FROST_WALL_SHIELD_SOLDIER("frost_wall_shield_soldier", 44, 1, 0x90B0B0, 0xD0F0F0),
        VANGUARD_ICE_SHIELD_SOLDIER("vanguard_ice_shield_soldier", 44, 2, 0xB0B0B0, 0x707090),
        SNOW_FORT_CALAMITY_SOLDIER("snow_fort_calamity_soldier", 44, 3, 0x707090, 0xF0D090),
        YETI("yeti", 45, 0, 0xB0B0B0, 0xF0F0F0),
        AVALANCHE_YETI("avalanche_yeti", 45, 1, 0x90B0B0, 0xD0F0F0),
        IRON_ARMORED_YETI("iron_armored_yeti", 45, 2, 0x909090, 0xB0B0D0),
        WHITE_PEAK_CALAMITY_YETI("white_peak_calamity_yeti", 45, 3, 0x909090, 0xD0B0D0),
        FROST_ROYAL_GUARD("frost_royal_guard", 49, 0, 0x90B0B0, 0xB0F0F0),
        ICE_BLOSSOM_ROYAL_GUARD("ice_blossom_royal_guard", 49, 1, 0x5090B0, 0x70B0F0),
        BLACK_CLAD_FROST_GUARD("black_clad_frost_guard", 49, 2, 0x305070, 0x707090),
        ICE_PALACE_CALAMITY_GUARD("ice_palace_calamity_guard", 49, 3, 0x709070, 0xB0B090),
        FLAME_HORN_ONI("flame_horn_oni", 55, 0, 0x303030, 0xB03030),
        RED_HOT_FLAME_HORN_ONI("red_hot_flame_horn_oni", 55, 1, 0x503030, 0xD05030),
        BLACK_CLAD_FLAME_HORN_ONI("black_clad_flame_horn_oni", 55, 2, 0x303030, 0xF07030),
        BRONZE_CASTLE_CALAMITY_ONI("bronze_castle_calamity_oni", 55, 3, 0x703030, 0xF0F050),
        BRONZE_CAVALRY("bronze_cavalry", 55, 0, 0x905030, 0xF09030),
        RED_HOT_BRONZE_CAVALRY("red_hot_bronze_cavalry", 55, 1, 0x905030, 0xF07050),
        VANGUARD_BRONZE_CAVALRY("vanguard_bronze_cavalry", 55, 2, 0x503030, 0xD07030),
        BRONZE_CASTLE_CHAMPION_CAVALRY("bronze_castle_champion_cavalry", 55, 3, 0x905030, 0xD09030),
        FURNACE_IMP("furnace_imp", 58, 0, 0x303030, 0x705050),
        BLACK_IRON_FURNACE_IMP("black_iron_furnace_imp", 58, 1, 0x503050, 0x905090),
        BLACK_CLAD_FURNACE_IMP("black_clad_furnace_imp", 58, 2, 0x303030, 0xF05030),
        IRONWORKS_CALAMITY_IMP("ironworks_calamity_imp", 58, 3, 0x503030, 0x907030),
        PIRATE_GOBLIN("pirate_goblin", 62, 0, 0x903030, 0x305030),
        WHIRLPOOL_PIRATE_GOBLIN("whirlpool_pirate_goblin", 62, 1, 0x709050, 0x703030),
        IRON_ARMORED_PIRATE_GOBLIN("iron_armored_pirate_goblin", 62, 2, 0x507050, 0xB07070),
        REEF_CHAMPION_PIRATE_GOBLIN("reef_champion_pirate_goblin", 62, 3, 0x505030, 0xB07030),
        ABYSSAL_FISHMAN("abyssal_fishman", 63, 0, 0x103030, 0x307070),
        DEEP_SEA_ABYSSAL_FISHMAN("deep_sea_abyssal_fishman", 63, 1, 0x505050, 0x90D090),
        BLACK_CLAD_ABYSSAL_FISHMAN("black_clad_abyssal_fishman", 63, 2, 0x303050, 0x101010),
        ABYSS_CHAMPION_FISHMAN("abyss_champion_fishman", 63, 3, 0x303030, 0x707050),
        SEAHORSE_KNIGHT("seahorse_knight", 64, 0, 0x307090, 0x90B0B0),
        AZURE_WAVE_SEAHORSE_KNIGHT("azure_wave_seahorse_knight", 64, 1, 0x307090, 0xB0D0D0),
        BLACK_CLAD_SEAHORSE_KNIGHT("black_clad_seahorse_knight", 64, 2, 0x303050, 0x709090),
        BLUE_SEA_CASTLE_CALAMITY_KNIGHT("blue_sea_castle_calamity_knight", 64, 3, 0x305070, 0x909070),
        WAVE_SHRINE_MAIDEN("wave_shrine_maiden", 65, 0, 0xB0B0B0, 0xF0F0F0),
        THUNDER_TIDE_SHRINE_MAIDEN("thunder_tide_shrine_maiden", 65, 1, 0x307090, 0xB0D0D0),
        IRON_ARMORED_WAVE_MAIDEN("iron_armored_wave_maiden", 65, 2, 0x909090, 0xB0D0D0),
        UNDERSEA_TEMPLE_CHAMPION_MAIDEN("undersea_temple_champion_maiden", 65, 3, 0x909090, 0x707050),
        PEGASUS_KNIGHT("pegasus_knight", 69, 0, 0xB0B0B0, 0xF0F0F0),
        WHIRLWIND_PEGASUS_KNIGHT("whirlwind_pegasus_knight", 69, 1, 0x70B0D0, 0x507070),
        BLACK_CLAD_PEGASUS_KNIGHT("black_clad_pegasus_knight", 69, 2, 0x507090, 0x909090),
        SKY_BRIDGE_CHAMPION_KNIGHT("sky_bridge_champion_knight", 69, 3, 0x909090, 0xD0B0B0),
        AXE_ONI("axe_oni", 77, 0, 0x303030, 0xB03030),
        CONDEMNATION_AXE_ONI("condemnation_axe_oni", 77, 1, 0x503030, 0xD05030),
        BLACK_CLAD_AXE_ONI("black_clad_axe_oni", 77, 2, 0x301030, 0xD03030),
        EXECUTION_GROUND_LORD_AXE_ONI("execution_ground_lord_axe_oni", 77, 3, 0x703030, 0xF0F050),
        PALADIN("paladin", 83, 0, 0xB0B0B0, 0xF0F0F0),
        HOLY_BELL_PALADIN("holy_bell_paladin", 83, 1, 0xD0B050, 0xF0D0B0),
        VANGUARD_PALADIN("vanguard_paladin", 83, 2, 0x707030, 0xB09050),
        CATHEDRAL_CALAMITY_PALADIN("cathedral_calamity_paladin", 83, 3, 0x909090, 0xB09030),
        INQUISITOR("inquisitor", 85, 0, 0x303050, 0xD0B050),
        JUDGMENT_INQUISITOR("judgment_inquisitor", 85, 1, 0x705090, 0x907050),
        BLACK_CLAD_INQUISITOR("black_clad_inquisitor", 85, 2, 0x303030, 0x907050),
        TRIBUNAL_CALAMITY_INQUISITOR("tribunal_calamity_inquisitor", 85, 3, 0x503050, 0xB09030),
        MIRROR_KNIGHT("mirror_knight", 87, 0, 0xF0F0F0, 0xB0B0B0),
        SPECULAR_MIRROR_KNIGHT("specular_mirror_knight", 87, 1, 0xD0F0F0, 0x90B0B0),
        IRON_ARMORED_MIRROR_KNIGHT("iron_armored_mirror_knight", 87, 2, 0xD0D0F0, 0x90B0B0),
        MIRROR_HALL_CALAMITY_KNIGHT("mirror_hall_calamity_knight", 87, 3, 0xF0D0B0, 0xB0B070),
        MOON_PRIEST("moon_priest", 88, 0, 0x303050, 0xD0D0F0),
        MOONLIGHT_MOON_PRIEST("moonlight_moon_priest", 88, 1, 0x505070, 0xD0D0F0),
        BLACK_CLAD_MOON_PRIEST("black_clad_moon_priest", 88, 2, 0x303050, 0x707090),
        ASTRONOMY_TOWER_CALAMITY_PRIEST("astronomy_tower_calamity_priest", 88, 3, 0x303050, 0xD0D090),
        BLOOD_KNIGHT("blood_knight", 94, 0, 0x301010, 0x901030),
        BLOOD_CRYSTAL_KNIGHT("blood_crystal_knight", 94, 1, 0x703030, 0xF05050),
        VANGUARD_BLOOD_KNIGHT("vanguard_blood_knight", 94, 2, 0x303030, 0xB03030),
        BLOOD_CRYSTAL_FIELD_CHAMPION_KNIGHT("blood_crystal_field_champion_knight", 94, 3, 0x701010, 0x907030),
        OBLIVION_MAGE("oblivion_mage", 97, 0, 0x303030, 0x909090),
        DEEP_OBLIVION_MAGE("deep_oblivion_mage", 97, 1, 0x705070, 0x9070B0),
        VANGUARD_OBLIVION_MAGE("vanguard_oblivion_mage", 97, 2, 0x503030, 0x707090),
        OBLIVION_CASTLE_CHAMPION_MAGE("oblivion_castle_champion_mage", 97, 3, 0x303030, 0xB09070),
        RUBY_ROYAL_GUARD("ruby_royal_guard", 100, 0, 0x901030, 0xB09030),
        CRIMSON_RUBY_GUARD("crimson_ruby_guard", 100, 1, 0x903030, 0xF0B050),
        BLACK_CLAD_RUBY_GUARD("black_clad_ruby_guard", 100, 2, 0x501030, 0x907050),
        RUBY_PALACE_CALAMITY_GUARD("ruby_palace_calamity_guard", 100, 3, 0x901030, 0xB09030);

        private final String id;
        private final int floor;
        private final int tier;
        private final int eggBg;
        private final int eggSpot;

        Kind(String id, int floor, int tier, int eggBg, int eggSpot) {
            this.id = id;
            this.floor = floor;
            this.tier = tier;
            this.eggBg = eggBg;
            this.eggSpot = eggSpot;
        }

        public String id() { return id; }
        public int floor() { return floor; }
        public int tier() { return tier; }
        public int eggBg() { return eggBg; }
        public int eggSpot() { return eggSpot; }
        public boolean isLord() { return tier >= 3; }
        public float scale() { return isLord() ? 1.25F : 1.0F; }

        /** Bow / caster kinds fight at range. */
        public boolean ranged() {
            return id.contains("archer") || id.contains("shaman")
                    || id.contains("priest") || id.contains("mage")
                    || id.contains("maiden");
        }

        public double hp() {
            double base = 26.0 + floor * 1.1;
            return base * switch (tier) {
                case 1 -> 1.35;
                case 2 -> 1.8;
                case 3 -> 4.2;
                default -> 1.0;
            };
        }

        public double attack() {
            return 5.0 + floor * 0.09 + tier * 1.5
                    + (isLord() ? 3.0 : 0.0);
        }

        public double armor() {
            return tier * 2.0 + floor / 25.0;
        }

        public int xp() {
            return 6 + floor / 4 + tier * 6 + (isLord() ? 40 : 0);
        }
    }

    private final Kind kind;

    public DemihumanWarriorEntity(EntityType<? extends Monster> type,
                                  Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        registerGoals(); // fix293: see SaoNpcEntity
        this.xpReward = kind.xp();
        // Fixed weapon by role (never drops: drop chances stay 0).
        if (kind.ranged()) {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(Items.BOW));
        } else if (kind.id().contains("guard")
                || kind.id().contains("shield")) {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(Items.IRON_SWORD));
            setItemSlot(EquipmentSlot.OFFHAND,
                    new ItemStack(Items.SHIELD));
        } else if (kind.id().contains("oni")
                || kind.id().contains("orc")
                || kind.id().contains("ogre")
                || kind.id().contains("minotaur")
                || kind.id().contains("yeti")) {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(Items.IRON_AXE));
        } else {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(kind.isLord()
                            ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
        }
    }

    public Kind kind() {
        return kind;
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.hp())
                .add(Attributes.ATTACK_DAMAGE, kind.attack())
                .add(Attributes.MOVEMENT_SPEED,
                        kind.isLord() ? 0.27 : 0.30)
                .add(Attributes.ARMOR, kind.armor())
                .add(Attributes.FOLLOW_RANGE,
                        kind.isLord() ? 48.0 : 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        kind.tier() * 0.15);
    }

    @Override
    protected void registerGoals() {
        if (kind == null) {
            return; // super-constructor call; see constructor
        }
        this.goalSelector.addGoal(0, new FloatGoal(this));
        if (kind.ranged()) {
            this.goalSelector.addGoal(2,
                    new RangedBowAttackGoal(this, 1.0, 28, 16.0F));
        } else {
            this.goalSelector.addGoal(2,
                    new MeleeAttackGoal(this, 1.05, true));
        }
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
    public void performRangedAttack(LivingEntity target, float power) {
        Arrow arrow = new Arrow(level(), this);
        double dx = target.getX() - getX();
        double dy = target.getY(0.3333333333333333) - arrow.getY();
        double dz = target.getZ() - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + dist * 0.2, dz, 1.6F,
                (float) (14 - level().getDifficulty().getId() * 4));
        arrow.setBaseDamage(2.0 + kind.attack() * 0.35 + power);
        if (!level().isClientSide) {
            playSound(SoundEvents.SKELETON_SHOOT, 1.0F,
                    1.0F / (random.nextFloat() * 0.4F + 0.8F));
            level().addFreshEntity(arrow);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        if (random.nextFloat() < 0.6F || kind.isLord()) {
            com.example.saomod.currency.ColManager
                    .rewardFromCredits(this, source,
                            (kind.isLord() ? 10 : 1 + kind.tier())
                                    + random.nextInt(3 + looting),
                            false);
        }
        if (random.nextFloat() < 0.25F + kind.tier() * 0.1F) {
            spawnAtLocation(new ItemStack(Items.IRON_NUGGET,
                    1 + random.nextInt(2 + looting + kind.tier())));
        }
        if (kind.isLord()) {
            spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                    2 + random.nextInt(3 + looting)));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }
}
