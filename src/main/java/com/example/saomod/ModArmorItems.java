package com.example.saomod;

import com.example.saomod.item.DebugImmortalArmorItem;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix333: SAO armor pieces from the supplied texture pack
 * (SAO-Armor11-Textures.zip, textures used byte-identical).
 *
 * <p>Each piece is its own armor material named {@code saomod:<id>},
 * so vanilla resolves the worn texture to
 * {@code assets/saomod/textures/models/armor/<id>_layer_1.png}
 * (layer_2 for the belt / leggings slot). The four long coats also
 * ship a layer_2 texture for the coat skirt over the legs; vanilla
 * only draws layer_2 for leggings, so {@code CoatSkirtLayer} draws
 * that part when a coat is worn on the chest.
 *
 * <p>Slots follow the supplied textures: coats / jacket / chestguard
 * / silverthread armor are chestplates, the florite belt is the
 * leggings slot (layer_2 only), and the fairy boots plus Huginn's
 * Claw / Muninn's Talon (feet region only in layer_1) are boots.
 * Defense / durability numbers are placeholders.
 *
 * <p>fix357 adds five 3-piece sets from SAO-Armor-15.zip (academy,
 * black knight, blood oath female / male, blue knight; chestplate /
 * leggings / boots, no helmet), textures byte-identical. Each set
 * shares one layer_1 / layer_2 pair named after the set, so the
 * material name is the set id rather than the piece id. Item icons
 * are 64x64, worn layers 128x64.
 *
 * <p>fix409 adds eight full 4-piece sets (helmet / chestplate /
 * leggings / boots = 32 pieces): Fuurinkazan, Holy Dragon Alliance,
 * Laughing Coffin, Sylph, Salamander, Undine, Spriggan, Cait Sith.
 * Original programmatic textures (tools/gen_fix409_armor32.py),
 * icons 64x64, worn layers 128x64, one layer pair per set.
 *
 * <p>fix411 redesigns those 32 pieces as detailed plate armor
 * (tools/gen_fix411_armor_cool.py): layered pauldrons, ridged
 * breastplate with emblem medallion, faulds, poleyns, sabatons,
 * rivets and trim, in each set's colours. Ids / stats unchanged.
 *
 * <p>fix418 adds the Moon Scout set (helmet / chestplate /
 * leggings / boots) from the supplied Moon-Scout.zip, textures
 * byte-identical (icons 64x64, worn layers 128x64, one layer pair
 * named {@code moon_scout}). Stats are placeholders.
 *
 * <p>fix482 adds the debug immortal set (helmet / chestplate /
 * leggings / boots, material {@code debug_immortal}): unbreakable,
 * creative-tab only, makeshift magenta/cyan checker textures. The
 * set effect (damage zeroed, Regeneration V, hunger pinned) lives
 * in {@code equipment.DebugImmortalArmor}; the defense numbers
 * here are ordinary armor values, not the source of the effect.
 *
 * <p>fix417 integrates the user-supplied SAO-Guild-32.zip (8 sets x
 * 4 pieces, textures byte-identical, only file names mapped):
 * furinkazan -&gt; fuurinkazan, divine_dragon_alliance -&gt;
 * holy_dragon and laughing_coffin replace the fix409/411 textures
 * of those existing sets, while dawn_guard, ember_forge,
 * frost_crystal, moon_weaver and verdant_ranger are new sets
 * (20 pieces). Moon Weaver (Tsukikage no Jutsushi) is registered
 * as existence only: placeholder stats, no special effect and no
 * acquisition route yet.
 */
public class ModArmorItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);

    /**
     * One supplied armor piece: id, slot, defense, durability.
     * {@code material} names the worn-texture set
     * ({@code <material>_layer_1/2.png}); it defaults to the piece id
     * for single pieces, while the fix357 sets share one layer pair
     * per set across chestplate / leggings / boots.
     */
    private record Piece(String id, String material, ArmorItem.Type type,
                         int defense, int durability, float toughness) {
        Piece(String id, ArmorItem.Type type, int defense,
              int durability, float toughness) {
            this(id, id, type, defense, durability, toughness);
        }
    }

    private static final class Material implements ArmorMaterial {
        private final Piece piece;

        Material(Piece piece) {
            this.piece = piece;
        }

        @Override
        public int getDurabilityForType(ArmorItem.Type type) {
            return piece.durability();
        }

        @Override
        public int getDefenseForType(ArmorItem.Type type) {
            return piece.defense();
        }

        @Override
        public int getEnchantmentValue() {
            return 15;
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_LEATHER;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.EMPTY;
        }

        @Override
        public String getName() {
            return SaoMod.MOD_ID + ":" + piece.material();
        }

        @Override
        public float getToughness() {
            return piece.toughness();
        }

        @Override
        public float getKnockbackResistance() {
            return 0.0F;
        }
    }

    private static RegistryObject<Item> armor(Piece piece) {
        return ITEMS.register(piece.id(), () -> new ArmorItem(
                new Material(piece), piece.type(),
                new Item.Properties().durability(piece.durability())));
    }

    /** fix482: debug pieces have no durability at all (never break,
     *  not even in lava) and carry the set-effect tooltip. */
    private static RegistryObject<Item> debugArmor(Piece piece) {
        return ITEMS.register(piece.id(), () -> new DebugImmortalArmorItem(
                new Material(piece), piece.type(),
                new Item.Properties().fireResistant()));
    }

    // ---- Chestplates (coats / jacket / chestguard / armor) ----
    public static final RegistryObject<Item> BLACKWYRM_COAT = armor(
            new Piece("blackwyrm_coat", ArmorItem.Type.CHESTPLATE, 9, 640, 2.0F));
    public static final RegistryObject<Item> COAT_OF_MIDNIGHT = armor(
            new Piece("coat_of_midnight", ArmorItem.Type.CHESTPLATE, 7, 480, 0.0F));
    public static final RegistryObject<Item> NOCTURNAL_COAT = armor(
            new Piece("nocturnal_coat", ArmorItem.Type.CHESTPLATE, 8, 560, 1.0F));
    public static final RegistryObject<Item> PALE_RIDERS_JACKET = armor(
            new Piece("pale_riders_jacket", ArmorItem.Type.CHESTPLATE, 7, 480, 0.0F));
    public static final RegistryObject<Item> SILVER_CHESTGUARD = armor(
            new Piece("silver_chestguard", ArmorItem.Type.CHESTPLATE, 8, 560, 1.0F));
    public static final RegistryObject<Item> SILVERTHREAD_ARMOR = armor(
            new Piece("silverthread_armor", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));
    public static final RegistryObject<Item> SNOW_WOLF_FUR_COAT = armor(
            new Piece("snow_wolf_fur_coat", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));

    // ---- Leggings slot (belt, layer_2 texture only) ----
    public static final RegistryObject<Item> FLORITE_BELT = armor(
            new Piece("florite_belt", ArmorItem.Type.LEGGINGS, 4, 420, 0.0F));

    // ---- Boots ----
    public static final RegistryObject<Item> FAIRY_BOOTS = armor(
            new Piece("fairy_boots", ArmorItem.Type.BOOTS, 3, 380, 0.0F));
    public static final RegistryObject<Item> HUGINNS_CLAW = armor(
            new Piece("huginns_claw", ArmorItem.Type.BOOTS, 3, 420, 0.0F));
    public static final RegistryObject<Item> MUNINNS_TALON = armor(
            new Piece("muninns_talon", ArmorItem.Type.BOOTS, 3, 420, 0.0F));


    // ---- Academy set (fix357) ----
    public static final RegistryObject<Item> ACADEMY_CHESTPLATE = armor(
            new Piece("academy_chestplate", "academy", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));
    public static final RegistryObject<Item> ACADEMY_LEGGINGS = armor(
            new Piece("academy_leggings", "academy", ArmorItem.Type.LEGGINGS, 5, 460, 0.0F));
    public static final RegistryObject<Item> ACADEMY_BOOTS = armor(
            new Piece("academy_boots", "academy", ArmorItem.Type.BOOTS, 3, 400, 0.0F));

    // ---- Black Knight set (fix357) ----
    public static final RegistryObject<Item> BLACK_KNIGHT_CHESTPLATE = armor(
            new Piece("black_knight_chestplate", "black_knight", ArmorItem.Type.CHESTPLATE, 9, 720, 2.0F));
    public static final RegistryObject<Item> BLACK_KNIGHT_LEGGINGS = armor(
            new Piece("black_knight_leggings", "black_knight", ArmorItem.Type.LEGGINGS, 6, 640, 1.0F));
    public static final RegistryObject<Item> BLACK_KNIGHT_BOOTS = armor(
            new Piece("black_knight_boots", "black_knight", ArmorItem.Type.BOOTS, 4, 560, 1.0F));

    // ---- Blood Oath (Female) set (fix357) ----
    public static final RegistryObject<Item> BLOOD_OATH_FEMALE_CHESTPLATE = armor(
            new Piece("blood_oath_female_chestplate", "blood_oath_female", ArmorItem.Type.CHESTPLATE, 8, 640, 1.0F));
    public static final RegistryObject<Item> BLOOD_OATH_FEMALE_LEGGINGS = armor(
            new Piece("blood_oath_female_leggings", "blood_oath_female", ArmorItem.Type.LEGGINGS, 6, 560, 0.0F));
    public static final RegistryObject<Item> BLOOD_OATH_FEMALE_BOOTS = armor(
            new Piece("blood_oath_female_boots", "blood_oath_female", ArmorItem.Type.BOOTS, 3, 480, 0.0F));

    // ---- Blood Oath (Male) set (fix357) ----
    public static final RegistryObject<Item> BLOOD_OATH_MALE_CHESTPLATE = armor(
            new Piece("blood_oath_male_chestplate", "blood_oath_male", ArmorItem.Type.CHESTPLATE, 8, 640, 1.0F));
    public static final RegistryObject<Item> BLOOD_OATH_MALE_LEGGINGS = armor(
            new Piece("blood_oath_male_leggings", "blood_oath_male", ArmorItem.Type.LEGGINGS, 6, 560, 0.0F));
    public static final RegistryObject<Item> BLOOD_OATH_MALE_BOOTS = armor(
            new Piece("blood_oath_male_boots", "blood_oath_male", ArmorItem.Type.BOOTS, 3, 480, 0.0F));

    // ---- Blue Knight set (fix357) ----
    public static final RegistryObject<Item> BLUE_KNIGHT_CHESTPLATE = armor(
            new Piece("blue_knight_chestplate", "blue_knight", ArmorItem.Type.CHESTPLATE, 8, 640, 1.0F));
    public static final RegistryObject<Item> BLUE_KNIGHT_LEGGINGS = armor(
            new Piece("blue_knight_leggings", "blue_knight", ArmorItem.Type.LEGGINGS, 6, 560, 0.0F));
    public static final RegistryObject<Item> BLUE_KNIGHT_BOOTS = armor(
            new Piece("blue_knight_boots", "blue_knight", ArmorItem.Type.BOOTS, 4, 480, 0.0F));

    // ---- fix409: 8 sets x 4 parts (helmet/chestplate/leggings/boots) ----

    // ---- Fuurinkazan set (fix409) ----
    public static final RegistryObject<Item> FUURINKAZAN_HELMET = armor(
            new Piece("fuurinkazan_helmet", "fuurinkazan", ArmorItem.Type.HELMET, 3, 440, 0.0F));
    public static final RegistryObject<Item> FUURINKAZAN_CHESTPLATE = armor(
            new Piece("fuurinkazan_chestplate", "fuurinkazan", ArmorItem.Type.CHESTPLATE, 7, 560, 1.0F));
    public static final RegistryObject<Item> FUURINKAZAN_LEGGINGS = armor(
            new Piece("fuurinkazan_leggings", "fuurinkazan", ArmorItem.Type.LEGGINGS, 5, 500, 0.0F));
    public static final RegistryObject<Item> FUURINKAZAN_BOOTS = armor(
            new Piece("fuurinkazan_boots", "fuurinkazan", ArmorItem.Type.BOOTS, 3, 420, 0.0F));

    // ---- Holy Dragon Alliance set (fix409) ----
    public static final RegistryObject<Item> HOLY_DRAGON_HELMET = armor(
            new Piece("holy_dragon_helmet", "holy_dragon", ArmorItem.Type.HELMET, 3, 520, 1.0F));
    public static final RegistryObject<Item> HOLY_DRAGON_CHESTPLATE = armor(
            new Piece("holy_dragon_chestplate", "holy_dragon", ArmorItem.Type.CHESTPLATE, 8, 680, 1.0F));
    public static final RegistryObject<Item> HOLY_DRAGON_LEGGINGS = armor(
            new Piece("holy_dragon_leggings", "holy_dragon", ArmorItem.Type.LEGGINGS, 6, 600, 1.0F));
    public static final RegistryObject<Item> HOLY_DRAGON_BOOTS = armor(
            new Piece("holy_dragon_boots", "holy_dragon", ArmorItem.Type.BOOTS, 4, 500, 1.0F));

    // ---- Laughing Coffin set (fix409) ----
    public static final RegistryObject<Item> LAUGHING_COFFIN_HELMET = armor(
            new Piece("laughing_coffin_helmet", "laughing_coffin", ArmorItem.Type.HELMET, 3, 460, 0.0F));
    public static final RegistryObject<Item> LAUGHING_COFFIN_CHESTPLATE = armor(
            new Piece("laughing_coffin_chestplate", "laughing_coffin", ArmorItem.Type.CHESTPLATE, 8, 600, 1.0F));
    public static final RegistryObject<Item> LAUGHING_COFFIN_LEGGINGS = armor(
            new Piece("laughing_coffin_leggings", "laughing_coffin", ArmorItem.Type.LEGGINGS, 5, 520, 0.0F));
    public static final RegistryObject<Item> LAUGHING_COFFIN_BOOTS = armor(
            new Piece("laughing_coffin_boots", "laughing_coffin", ArmorItem.Type.BOOTS, 4, 460, 0.0F));

    // ---- Sylph set (fix409) ----
    public static final RegistryObject<Item> SYLPH_HELMET = armor(
            new Piece("sylph_helmet", "sylph", ArmorItem.Type.HELMET, 2, 400, 0.0F));
    public static final RegistryObject<Item> SYLPH_CHESTPLATE = armor(
            new Piece("sylph_chestplate", "sylph", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));
    public static final RegistryObject<Item> SYLPH_LEGGINGS = armor(
            new Piece("sylph_leggings", "sylph", ArmorItem.Type.LEGGINGS, 5, 460, 0.0F));
    public static final RegistryObject<Item> SYLPH_BOOTS = armor(
            new Piece("sylph_boots", "sylph", ArmorItem.Type.BOOTS, 4, 440, 0.0F));

    // ---- Salamander set (fix409) ----
    public static final RegistryObject<Item> SALAMANDER_HELMET = armor(
            new Piece("salamander_helmet", "salamander", ArmorItem.Type.HELMET, 3, 480, 0.0F));
    public static final RegistryObject<Item> SALAMANDER_CHESTPLATE = armor(
            new Piece("salamander_chestplate", "salamander", ArmorItem.Type.CHESTPLATE, 8, 620, 1.0F));
    public static final RegistryObject<Item> SALAMANDER_LEGGINGS = armor(
            new Piece("salamander_leggings", "salamander", ArmorItem.Type.LEGGINGS, 6, 540, 0.0F));
    public static final RegistryObject<Item> SALAMANDER_BOOTS = armor(
            new Piece("salamander_boots", "salamander", ArmorItem.Type.BOOTS, 3, 440, 0.0F));

    // ---- Undine set (fix409) ----
    public static final RegistryObject<Item> UNDINE_HELMET = armor(
            new Piece("undine_helmet", "undine", ArmorItem.Type.HELMET, 3, 440, 0.0F));
    public static final RegistryObject<Item> UNDINE_CHESTPLATE = armor(
            new Piece("undine_chestplate", "undine", ArmorItem.Type.CHESTPLATE, 7, 560, 1.0F));
    public static final RegistryObject<Item> UNDINE_LEGGINGS = armor(
            new Piece("undine_leggings", "undine", ArmorItem.Type.LEGGINGS, 6, 520, 0.0F));
    public static final RegistryObject<Item> UNDINE_BOOTS = armor(
            new Piece("undine_boots", "undine", ArmorItem.Type.BOOTS, 3, 420, 0.0F));

    // ---- Spriggan set (fix409) ----
    public static final RegistryObject<Item> SPRIGGAN_HELMET = armor(
            new Piece("spriggan_helmet", "spriggan", ArmorItem.Type.HELMET, 3, 440, 0.0F));
    public static final RegistryObject<Item> SPRIGGAN_CHESTPLATE = armor(
            new Piece("spriggan_chestplate", "spriggan", ArmorItem.Type.CHESTPLATE, 7, 560, 1.0F));
    public static final RegistryObject<Item> SPRIGGAN_LEGGINGS = armor(
            new Piece("spriggan_leggings", "spriggan", ArmorItem.Type.LEGGINGS, 5, 500, 0.0F));
    public static final RegistryObject<Item> SPRIGGAN_BOOTS = armor(
            new Piece("spriggan_boots", "spriggan", ArmorItem.Type.BOOTS, 4, 460, 0.0F));

    // ---- Cait Sith set (fix409) ----
    public static final RegistryObject<Item> CAIT_SITH_HELMET = armor(
            new Piece("cait_sith_helmet", "cait_sith", ArmorItem.Type.HELMET, 2, 400, 0.0F));
    public static final RegistryObject<Item> CAIT_SITH_CHESTPLATE = armor(
            new Piece("cait_sith_chestplate", "cait_sith", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));
    public static final RegistryObject<Item> CAIT_SITH_LEGGINGS = armor(
            new Piece("cait_sith_leggings", "cait_sith", ArmorItem.Type.LEGGINGS, 5, 460, 0.0F));
    public static final RegistryObject<Item> CAIT_SITH_BOOTS = armor(
            new Piece("cait_sith_boots", "cait_sith", ArmorItem.Type.BOOTS, 4, 440, 0.0F));

    // ---- Moon Scout set (fix418, supplied Moon-Scout.zip) ----
    public static final RegistryObject<Item> MOON_SCOUT_HELMET = armor(
            new Piece("moon_scout_helmet", "moon_scout", ArmorItem.Type.HELMET, 2, 400, 0.0F));
    public static final RegistryObject<Item> MOON_SCOUT_CHESTPLATE = armor(
            new Piece("moon_scout_chestplate", "moon_scout", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));
    public static final RegistryObject<Item> MOON_SCOUT_LEGGINGS = armor(
            new Piece("moon_scout_leggings", "moon_scout", ArmorItem.Type.LEGGINGS, 5, 460, 0.0F));
    public static final RegistryObject<Item> MOON_SCOUT_BOOTS = armor(
            new Piece("moon_scout_boots", "moon_scout", ArmorItem.Type.BOOTS, 4, 440, 0.0F));


    // ---- fix417: guild sets from SAO-Guild-32.zip (supplied textures) ----

    // ---- Dawn Guard set (fix417) ----
    public static final RegistryObject<Item> DAWN_GUARD_HELMET = armor(
            new Piece("dawn_guard_helmet", "dawn_guard", ArmorItem.Type.HELMET, 3, 480, 0.0F));
    public static final RegistryObject<Item> DAWN_GUARD_CHESTPLATE = armor(
            new Piece("dawn_guard_chestplate", "dawn_guard", ArmorItem.Type.CHESTPLATE, 8, 640, 1.0F));
    public static final RegistryObject<Item> DAWN_GUARD_LEGGINGS = armor(
            new Piece("dawn_guard_leggings", "dawn_guard", ArmorItem.Type.LEGGINGS, 6, 560, 0.0F));
    public static final RegistryObject<Item> DAWN_GUARD_BOOTS = armor(
            new Piece("dawn_guard_boots", "dawn_guard", ArmorItem.Type.BOOTS, 4, 460, 0.0F));

    // ---- Ember Forge set (fix417) ----
    public static final RegistryObject<Item> EMBER_FORGE_HELMET = armor(
            new Piece("ember_forge_helmet", "ember_forge", ArmorItem.Type.HELMET, 3, 500, 1.0F));
    public static final RegistryObject<Item> EMBER_FORGE_CHESTPLATE = armor(
            new Piece("ember_forge_chestplate", "ember_forge", ArmorItem.Type.CHESTPLATE, 8, 660, 1.0F));
    public static final RegistryObject<Item> EMBER_FORGE_LEGGINGS = armor(
            new Piece("ember_forge_leggings", "ember_forge", ArmorItem.Type.LEGGINGS, 6, 580, 0.0F));
    public static final RegistryObject<Item> EMBER_FORGE_BOOTS = armor(
            new Piece("ember_forge_boots", "ember_forge", ArmorItem.Type.BOOTS, 3, 440, 0.0F));

    // ---- Frost Crystal set (fix417) ----
    public static final RegistryObject<Item> FROST_CRYSTAL_HELMET = armor(
            new Piece("frost_crystal_helmet", "frost_crystal", ArmorItem.Type.HELMET, 3, 460, 0.0F));
    public static final RegistryObject<Item> FROST_CRYSTAL_CHESTPLATE = armor(
            new Piece("frost_crystal_chestplate", "frost_crystal", ArmorItem.Type.CHESTPLATE, 8, 620, 1.0F));
    public static final RegistryObject<Item> FROST_CRYSTAL_LEGGINGS = armor(
            new Piece("frost_crystal_leggings", "frost_crystal", ArmorItem.Type.LEGGINGS, 6, 540, 1.0F));
    public static final RegistryObject<Item> FROST_CRYSTAL_BOOTS = armor(
            new Piece("frost_crystal_boots", "frost_crystal", ArmorItem.Type.BOOTS, 4, 460, 0.0F));

    // ---- Moon Weaver (existence only, placeholder) set (fix417) ----
    public static final RegistryObject<Item> MOON_WEAVER_HELMET = armor(
            new Piece("moon_weaver_helmet", "moon_weaver", ArmorItem.Type.HELMET, 2, 400, 0.0F));
    public static final RegistryObject<Item> MOON_WEAVER_CHESTPLATE = armor(
            new Piece("moon_weaver_chestplate", "moon_weaver", ArmorItem.Type.CHESTPLATE, 7, 520, 0.0F));
    public static final RegistryObject<Item> MOON_WEAVER_LEGGINGS = armor(
            new Piece("moon_weaver_leggings", "moon_weaver", ArmorItem.Type.LEGGINGS, 5, 460, 0.0F));
    public static final RegistryObject<Item> MOON_WEAVER_BOOTS = armor(
            new Piece("moon_weaver_boots", "moon_weaver", ArmorItem.Type.BOOTS, 3, 400, 0.0F));

    // ---- Verdant Ranger set (fix417) ----
    public static final RegistryObject<Item> VERDANT_RANGER_HELMET = armor(
            new Piece("verdant_ranger_helmet", "verdant_ranger", ArmorItem.Type.HELMET, 2, 420, 0.0F));
    public static final RegistryObject<Item> VERDANT_RANGER_CHESTPLATE = armor(
            new Piece("verdant_ranger_chestplate", "verdant_ranger", ArmorItem.Type.CHESTPLATE, 7, 540, 0.0F));
    public static final RegistryObject<Item> VERDANT_RANGER_LEGGINGS = armor(
            new Piece("verdant_ranger_leggings", "verdant_ranger", ArmorItem.Type.LEGGINGS, 5, 480, 0.0F));
    public static final RegistryObject<Item> VERDANT_RANGER_BOOTS = armor(
            new Piece("verdant_ranger_boots", "verdant_ranger", ArmorItem.Type.BOOTS, 4, 460, 0.0F));

    // ---- Debug immortal set (fix482, boss-pattern observation) ----
    public static final RegistryObject<Item> DEBUG_IMMORTAL_HELMET = debugArmor(
            new Piece("debug_immortal_helmet", "debug_immortal", ArmorItem.Type.HELMET, 3, 0, 2.0F));
    public static final RegistryObject<Item> DEBUG_IMMORTAL_CHESTPLATE = debugArmor(
            new Piece("debug_immortal_chestplate", "debug_immortal", ArmorItem.Type.CHESTPLATE, 8, 0, 2.0F));
    public static final RegistryObject<Item> DEBUG_IMMORTAL_LEGGINGS = debugArmor(
            new Piece("debug_immortal_leggings", "debug_immortal", ArmorItem.Type.LEGGINGS, 6, 0, 2.0F));
    public static final RegistryObject<Item> DEBUG_IMMORTAL_BOOTS = debugArmor(
            new Piece("debug_immortal_boots", "debug_immortal", ArmorItem.Type.BOOTS, 3, 0, 2.0F));

    /** All 86 pieces, for the creative tab. */
    public static final List<Supplier<Item>> ALL = List.of(
            BLACKWYRM_COAT, COAT_OF_MIDNIGHT, NOCTURNAL_COAT,
            PALE_RIDERS_JACKET, SILVER_CHESTGUARD, SILVERTHREAD_ARMOR,
            SNOW_WOLF_FUR_COAT, FLORITE_BELT, FAIRY_BOOTS,
            HUGINNS_CLAW, MUNINNS_TALON,
            ACADEMY_CHESTPLATE, ACADEMY_LEGGINGS, ACADEMY_BOOTS, BLACK_KNIGHT_CHESTPLATE, BLACK_KNIGHT_LEGGINGS, BLACK_KNIGHT_BOOTS, BLOOD_OATH_FEMALE_CHESTPLATE, BLOOD_OATH_FEMALE_LEGGINGS, BLOOD_OATH_FEMALE_BOOTS, BLOOD_OATH_MALE_CHESTPLATE, BLOOD_OATH_MALE_LEGGINGS, BLOOD_OATH_MALE_BOOTS, BLUE_KNIGHT_CHESTPLATE, BLUE_KNIGHT_LEGGINGS, BLUE_KNIGHT_BOOTS,
            FUURINKAZAN_HELMET, FUURINKAZAN_CHESTPLATE, FUURINKAZAN_LEGGINGS, FUURINKAZAN_BOOTS, HOLY_DRAGON_HELMET, HOLY_DRAGON_CHESTPLATE, HOLY_DRAGON_LEGGINGS, HOLY_DRAGON_BOOTS, LAUGHING_COFFIN_HELMET, LAUGHING_COFFIN_CHESTPLATE, LAUGHING_COFFIN_LEGGINGS, LAUGHING_COFFIN_BOOTS, SYLPH_HELMET, SYLPH_CHESTPLATE, SYLPH_LEGGINGS, SYLPH_BOOTS, SALAMANDER_HELMET, SALAMANDER_CHESTPLATE, SALAMANDER_LEGGINGS, SALAMANDER_BOOTS, UNDINE_HELMET, UNDINE_CHESTPLATE, UNDINE_LEGGINGS, UNDINE_BOOTS, SPRIGGAN_HELMET, SPRIGGAN_CHESTPLATE, SPRIGGAN_LEGGINGS, SPRIGGAN_BOOTS, CAIT_SITH_HELMET, CAIT_SITH_CHESTPLATE, CAIT_SITH_LEGGINGS, CAIT_SITH_BOOTS,
            MOON_SCOUT_HELMET, MOON_SCOUT_CHESTPLATE, MOON_SCOUT_LEGGINGS, MOON_SCOUT_BOOTS,
            DAWN_GUARD_HELMET, DAWN_GUARD_CHESTPLATE, DAWN_GUARD_LEGGINGS, DAWN_GUARD_BOOTS, EMBER_FORGE_HELMET, EMBER_FORGE_CHESTPLATE, EMBER_FORGE_LEGGINGS, EMBER_FORGE_BOOTS, FROST_CRYSTAL_HELMET, FROST_CRYSTAL_CHESTPLATE, FROST_CRYSTAL_LEGGINGS, FROST_CRYSTAL_BOOTS, MOON_WEAVER_HELMET, MOON_WEAVER_CHESTPLATE, MOON_WEAVER_LEGGINGS, MOON_WEAVER_BOOTS, VERDANT_RANGER_HELMET, VERDANT_RANGER_CHESTPLATE, VERDANT_RANGER_LEGGINGS, VERDANT_RANGER_BOOTS,
            DEBUG_IMMORTAL_HELMET, DEBUG_IMMORTAL_CHESTPLATE, DEBUG_IMMORTAL_LEGGINGS, DEBUG_IMMORTAL_BOOTS);

    /**
     * Chest coats that ship a layer_2 (skirt over the legs) texture.
     * Used by the client coat-skirt layer; compared by item identity.
     */
    public static boolean hasCoatSkirt(Item item) {
        return item == BLACKWYRM_COAT.get()
                || item == COAT_OF_MIDNIGHT.get()
                || item == NOCTURNAL_COAT.get()
                || item == SNOW_WOLF_FUR_COAT.get();
    }
}
