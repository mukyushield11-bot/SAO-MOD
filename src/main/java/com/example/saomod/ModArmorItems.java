package com.example.saomod;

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
 */
public class ModArmorItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);

    /** One supplied armor piece: id, slot, defense, durability. */
    private record Piece(String id, ArmorItem.Type type, int defense,
                         int durability, float toughness) {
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
            return SaoMod.MOD_ID + ":" + piece.id();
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

    /** All 11 pieces, for the creative tab. */
    public static final List<Supplier<Item>> ALL = List.of(
            BLACKWYRM_COAT, COAT_OF_MIDNIGHT, NOCTURNAL_COAT,
            PALE_RIDERS_JACKET, SILVER_CHESTGUARD, SILVERTHREAD_ARMOR,
            SNOW_WOLF_FUR_COAT, FLORITE_BELT, FAIRY_BOOTS,
            HUGINNS_CLAW, MUNINNS_TALON);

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
