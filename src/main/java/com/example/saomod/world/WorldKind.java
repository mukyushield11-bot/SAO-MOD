package com.example.saomod.world;

import com.example.saomod.aincrad.Aincrad;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * fix504: one shared world classification for progression UI and
 * ALO-magic availability. GGO exists since fix508 and ALO
 * (saomod:alo) since fix511; the Underworld dimension does not
 * exist yet, but its future id is recognised here so the
 * UI and magic gates connect without another rewrite. Everything
 * else (overworld, nether, end, other mods) is OTHER and keeps the
 * current SAO-main behaviour.
 */
public enum WorldKind {
    AINCRAD,
    ALO,
    GGO,
    UNDERWORLD,
    OTHER;

    /** Persistent-data hook: UW magic unlocks only at the final stage. */
    public static final String TAG_UW_MAGIC_UNLOCKED =
            "saomod_uw_magic_unlocked";

    public static WorldKind of(Level level) {
        return level == null ? OTHER
                : of(level.dimension().location());
    }

    public static WorldKind of(Player player) {
        return player == null ? OTHER : of(player.level());
    }

    public static WorldKind of(ResourceLocation dimension) {
        if (dimension == null || !"saomod".equals(dimension.getNamespace())) {
            return OTHER;
        }
        return switch (dimension.getPath()) {
            case "aincrad" -> AINCRAD;
            case "alfheim", "alo" -> ALO;
            case "ggo", "glocken" -> GGO;
            case "underworld", "uw" -> UNDERWORLD;
            default -> OTHER;
        };
    }

    /**
     * ALO magic availability (fix504, user-confirmed): usable
     * anywhere except GGO (never), Aincrad floors 1-75 (76+ only),
     * and the Underworld until its final stage. Creative does not
     * bypass the world gate, so test play sees the real rule; use
     * an allowed floor/world for creative checks.
     */
    public static boolean magicAllowed(Player player) {
        if (player == null) {
            return false;
        }
        return switch (of(player)) {
            case GGO -> false;
            case AINCRAD -> Aincrad.floorAt(player.blockPosition()) >= 76;
            case UNDERWORLD -> player.getPersistentData()
                    .getBoolean(TAG_UW_MAGIC_UNLOCKED);
            case ALO, OTHER -> true;
        };
    }

    /** Short Japanese reason for a refused cast, or null if allowed. */
    public static String magicRefusal(Player player) {
        if (player == null || magicAllowed(player)) {
            return null;
        }
        return switch (of(player)) {
            case GGO -> "GGOではALO魔法は使えない";
            case AINCRAD -> "アインクラッドでは76層以降でALO魔法が使える";
            case UNDERWORLD -> "アンダーワールドではまだALO魔法は使えない";
            case ALO, OTHER -> null;
        };
    }

    /** ステイシア indicator / S gesture: Underworld only. */
    public static boolean staciaVisible(Player player) {
        return of(player) == UNDERWORLD;
    }
}
