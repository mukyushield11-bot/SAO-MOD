package com.example.saomod.magic;

/**
 * Ten floating golden runes orbiting the player when empty-hand right-clicked.
 * Selecting runes fixes them in vermilion (朱色) up to 10 characters;
 * more characters = longer chant = exponentially stronger spell.
 */
public enum AloRune {
    HEAL("heal", "癒", "ᛊᚢ", AloElement.WATER, "スー・フィッラ", 0x4CE0FF, false, false),
    WIND("wind", "風", "ᚨᚾ", AloElement.WIND, "ヴィンドゥル", 0x7CFF6B, false, false),
    FIRE("fire", "火", "ᚲᛖ", AloElement.FIRE, "エルドゥル", 0xFF6B2A, false, false),
    EARTH("earth", "土", "ᛒᛖ", AloElement.EARTH, "ヨルズ", 0xD4A04A, false, false),
    DARK("dark", "闇", "ᚺᚨ", AloElement.DARK, "ミョルクール", 0x7A7CFF, false, false),
    LIGHT("light", "光", "ᛊᛟ", AloElement.LIGHT, "リョース", 0xFFF4B8, false, false),
    ILLUSION("illusion", "幻", "ᛈᛖ", AloElement.ILLUSION, "スキョン", 0xB87CFF, false, false),
    MUSIC("music", "音", "ᚹᚢ", AloElement.MUSIC, "ソングール", 0xFF8CE0, false, false),
    SPREAD("spread", "拡", "ᛟᚦ", null, "アウストル", 0xFFD85A, true, false),
    POWER("power", "極", "ᛏᛁ", null, "バルニ", 0xFF8C5A, false, true);

    public final String id;
    public final String kanji;
    public final String glyph;
    /** Null for modifier runes (拡=range, 極=power). */
    public final AloElement element;
    public final String syllable;
    public final int colorRgb;
    public final boolean widensArea;
    public final boolean boostsPower;

    AloRune(String id, String kanji, String glyph, AloElement element,
            String syllable, int colorRgb, boolean widensArea, boolean boostsPower) {
        this.id = id;
        this.kanji = kanji;
        this.glyph = glyph;
        this.element = element;
        this.syllable = syllable;
        this.colorRgb = colorRgb;
        this.widensArea = widensArea;
        this.boostsPower = boostsPower;
    }

    public static boolean isValidOrdinal(int idx) {
        return idx >= 0 && idx < values().length;
    }

    /** Display fallback only; server validation drops invalid
     *  ordinals instead of treating them as 癒 (fix504). */
    public static AloRune byOrdinal(int idx) {
        AloRune[] vals = values();
        return isValidOrdinal(idx) ? vals[idx] : HEAL;
    }
}
