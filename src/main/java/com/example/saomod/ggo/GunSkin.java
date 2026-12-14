package com.example.saomod.ggo;

import com.example.saomod.equipment.EquipmentData;
import net.minecraft.world.item.ItemStack;

/**
 * fix355: gun skins. The chosen skin lives in the gun stack's
 * NBT ({@link #TAG}); the held 3D model swaps through the
 * {@code saomod:skin} item-model predicate to a per-gun skin
 * model ({@code <item>_3d_<skin>}) that inherits the gun's
 * {@code _3d} elements and only replaces the palette texture
 * with a shared skin atlas ({@code textures/item/skin/<skin>.png},
 * same 4-quadrant UV layout every gun _3d model uses). The
 * flat inventory icon is tinted toward the skin colour by an
 * item colour handler (ClientSetup). Skins are cosmetic only:
 * no stat, ammo or attachment change. Chosen in the Customize
 * screen (GgoWorkbenchScreen skin swatches ->
 * GgoWorkbenchMenu.clickMenuButton, server-validated).
 */
public enum GunSkin {
    DEFAULT("default", "デフォルト", 0xFFFFFF,
            new int[]{0x3A4149, 0x23282E, 0x565E66}),
    CAMO("camo", "迷彩グリーン", 0x9DBE8A,
            new int[]{0x4A5D3A, 0x2E3B26, 0x7A8B5A}),
    DESERT("desert", "デザート", 0xE3C491,
            new int[]{0xC2A06B, 0x96754A, 0xE0C896}),
    ARCTIC("arctic", "アークティック", 0xE8EEF2,
            new int[]{0xDDE5EA, 0x9FB2BE, 0xFFFFFF}),
    PINK("pink", "ピンク", 0xFFB7D5,
            new int[]{0xF28BB4, 0xD95F92, 0xFFD3E6}),
    GOLD("gold", "ゴールド", 0xFFD970,
            new int[]{0xD9A62E, 0x9C7214, 0xFFE89A}),
    CYBER("cyber", "サイバー", 0x8FE8FF,
            new int[]{0x14181F, 0x35B6F2, 0x0A0D12}),
    // fix360: rare skins (fantasy / intimidating, reference
    // images only -- original patterns). Appended so existing
    // NBT ordinals keep their meaning.
    ABYSS("abyss", "深淵紫", 0xB78CFF,
            new int[]{0x4A1C7A, 0xC4C8D6, 0x40E0FF}, true),
    CRYSTAL("crystal", "蒼晶", 0x9FD8FF,
            new int[]{0x1C54BE, 0xEBF8FF, 0x5CAAFF}, true),
    ARGENT("argent", "白銀金", 0xFFE8AA,
            new int[]{0x808A9A, 0xD4A434, 0xCED6E2}, true),
    CHAMPION("champion", "覇王", 0xFFD66E,
            new int[]{0xE8E4DC, 0xD4A434, 0xC8281C}, true),
    ROGUE("rogue", "黒紅", 0xFF6A5E,
            new int[]{0x101014, 0xFF2424, 0x30323C}, true);

    public static final String TAG = "gun_skin";

    public final String id;
    public final String label;
    /** Inventory-icon tint (multiplied into the flat icon). */
    public final int iconTint;
    /** Swatch colours for the customize screen / preview. */
    public final int[] swatch;
    /** fix360: rare skin (gold frame in customize, gold
     *  tooltip). Cosmetic tier only for now. */
    public final boolean rare;

    GunSkin(String id, String label, int iconTint, int[] swatch) {
        this(id, label, iconTint, swatch, false);
    }

    GunSkin(String id, String label, int iconTint, int[] swatch,
            boolean rare) {
        this.id = id;
        this.label = label;
        this.iconTint = iconTint;
        this.swatch = swatch;
        this.rare = rare;
    }

    /** Display name with the rare mark. */
    public String displayLabel() {
        return rare ? "★" + label + "（レア）" : label;
    }

    public static GunSkin of(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return DEFAULT;
        }
        int i = stack.getTag().getInt(TAG);
        return i >= 0 && i < values().length ? values()[i] : DEFAULT;
    }

    /** Server-side apply: only attachable guns (light blades
     *  have no 3D gun model, so no skin) and a valid index. */
    public static boolean apply(ItemStack stack, int index) {
        if (!EquipmentData.isAttachableGun(stack)
                && !stack.is(com.example.saomod.ModItems.HECATE_II.get())) {
            return false;
        }
        if (index < 0 || index >= values().length) {
            return false;
        }
        if (index == 0) {
            if (stack.hasTag()) {
                stack.getTag().remove(TAG);
            }
        } else {
            stack.getOrCreateTag().putInt(TAG, index);
        }
        return true;
    }

    /** Model suffix for the held/customize 3D model, "" for
     *  the default skin. */
    public String modelSuffix() {
        return this == DEFAULT ? "" : "_" + id;
    }
}
