package com.example.saomod.magic;

import com.example.saomod.race.FairyRace;

/**
 * Eight ALO elemental magic schools, colour accents, and racial affinities.
 */
public enum AloElement {
    WIND("wind", "風", 0x7CFF6B, "ᚨᚾᛊᚢᛉ"),
    FIRE("fire", "火", 0xFF6B2A, "ᚲᛖᚾᚨᛉ"),
    WATER("water", "水", 0x4CE0FF, "ᛚᚨᚷᚢᛉ"),
    EARTH("earth", "土", 0xD4A04A, "ᛒᛖᚱᚲᚨ"),
    DARK("dark", "闇", 0x7A7CFF, "ᚺᚨᚷᚨᛚ"),
    LIGHT("light", "光", 0xFFF4B8, "ᛊᛟᚹᛁᛚ"),
    ILLUSION("illusion", "幻影", 0xB87CFF, "ᛈᛖᚱᚦᛟ"),
    MUSIC("music", "音楽", 0xFF8CE0, "ᚹᚢᚾᛃᛟ");

    public final String id;
    public final String displayName;
    public final int colorRgb;
    /** Stylized runic script displayed on the chanting ring. */
    public final String runeBand;

    AloElement(String id, String displayName, int colorRgb, String runeBand) {
        this.id = id;
        this.displayName = displayName;
        this.colorRgb = colorRgb;
        this.runeBand = runeBand;
    }

    /** Primary affinity race for MP reduction / mastery bonus. */
    public boolean isFavoredBy(FairyRace race) {
        if (race == null) {
            return false;
        }
        return switch (race) {
            case SYLPH -> this == WIND;
            case SALAMANDER -> this == FIRE;
            case UNDINE -> this == WATER || this == LIGHT;
            case GNOME -> this == EARTH;
            case IMP -> this == DARK;
            case SPRIGGAN -> this == ILLUSION || this == DARK;
            case PUCA -> this == MUSIC;
            case CAIT_SITH -> this == WIND || this == LIGHT;
            case LEPRECHAUN -> this == FIRE || this == EARTH;
            case ALF -> true;
        };
    }

    public static AloElement primaryOf(FairyRace race) {
        if (race == null) {
            return WIND;
        }
        return switch (race) {
            case SYLPH, CAIT_SITH -> WIND;
            case SALAMANDER, LEPRECHAUN -> FIRE;
            case UNDINE -> WATER;
            case GNOME -> EARTH;
            case IMP -> DARK;
            case SPRIGGAN -> ILLUSION;
            case PUCA -> MUSIC;
            case ALF -> LIGHT;
        };
    }

    public static AloElement byId(String id) {
        if (id == null) {
            return null;
        }
        for (AloElement e : values()) {
            if (e.id.equalsIgnoreCase(id) || e.displayName.equals(id)) {
                return e;
            }
        }
        return null;
    }
}
