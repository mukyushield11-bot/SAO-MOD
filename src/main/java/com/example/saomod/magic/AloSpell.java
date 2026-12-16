package com.example.saomod.magic;

import com.example.saomod.race.FairyRace;

/**
 * fix504: canon ALO spells resolved from the fixed golden-rune
 * combination. Pure/common (client HUD + server execution share
 * this), no server-only types. Combinations are provisional and
 * shown in the chant HUD so players can learn them:
 * 癒+光+風=蝶の盾, 癒+風=氷結, 幻+光=サーチャー,
 * 癒+拡=流水縛鎖, 風+幻=隠蔽, 闇+幻=盗み見,
 * 風+極=追尾巨槍, 光+拡/風+拡=追尾魔術矢, 癒+光=氷の矢,
 * 癒=回復. Anything else falls back to the elemental spell.
 */
public enum AloSpell {
    ELEMENTAL("属性魔法", "", "", 1.0F, 1.0F, 0),
    BUTTERFLY_SHIELD("蝶の盾",
            "þeír sér lind ásynja, burt eimi og sverð",
            "セアー・シャル・リンド・アシーニャ、バート・エイミ・オーグ・スヴェルド",
            1.15F, 1.25F, 20 * 20),
    ICE_FREEZE("氷結魔法", "Ek frysta óvinr í ís", "エック・フリスタ・オービナ・イ・イース",
            0.9F, 1.0F, 12 * 20),
    SEARCHER("サーチャー",
            "Ek kalla fimm fiskr, brjóta ljúga galdr",
            "エック・カッラ・フィム・フィスクル、ブリョータ・リューガ・ガルド",
            1.0F, 1.0F, 15 * 20),
    AQUA_BIND("流水縛鎖（アクアバインド）", "vatn binda fætr", "ヴァトン・ビンダ・フェートル",
            0.55F, 0.8F, 8 * 20),
    CONCEALMENT("隠蔽魔法",
            "Oss sér óvíss grœnn lopt",
            "オース・シャール・オービス・グロン・ロプト",
            1.0F, 1.1F, 20 * 20),
    PEEPING("盗み見（ピーピング）", "sjá með annars augum", "シャウ・メズ・アンナルス・アウグム",
            1.1F, 1.2F, 45 * 20),
    HOMING_SPEAR("追尾巨槍",
            "Ek verpa einn spjót, smjúga sterkur óvinr",
            "エック・バルパ・エイン・スプリュート、スミューガ・ステルクル・オービナ",
            1.05F, 1.2F, 10 * 20),
    HOMING_ARROWS("追尾魔術矢・光弾", "örvar elta óvinr", "エルヴァル・エルタ・オービナ",
            0.95F, 1.1F, 10 * 20),
    ICE_ARROWS("氷の矢",
            "Ek skýt fjórir ískaldur ör",
            "エック・スキート・フリョーリル・イスカドル・エール",
            0.8F, 0.9F, 6 * 20),
    HEAL("回復魔法", "læknir sár ok þreyta", "ライクニル・サウル・オーク・スレイタ",
            0.75F, 1.0F, 6 * 20);

    public final String displayName;
    public final String chant;
    public final String kana;
    public final float chantMultiplier;
    public final float mpMultiplier;
    public final int cooldownTicks;

    AloSpell(String displayName, String chant, String kana,
             float chantMultiplier, float mpMultiplier, int cooldownTicks) {
        this.displayName = displayName;
        this.chant = chant;
        this.kana = kana;
        this.chantMultiplier = chantMultiplier;
        this.mpMultiplier = mpMultiplier;
        this.cooldownTicks = cooldownTicks;
    }

    public static AloSpell resolve(int[] runes, FairyRace race) {
        boolean heal = has(runes, AloRune.HEAL);
        boolean wind = has(runes, AloRune.WIND);
        boolean earth = has(runes, AloRune.EARTH);
        boolean dark = has(runes, AloRune.DARK);
        boolean light = has(runes, AloRune.LIGHT);
        boolean illusion = has(runes, AloRune.ILLUSION);
        boolean spread = has(runes, AloRune.SPREAD);
        boolean power = has(runes, AloRune.POWER);
        if (heal && light && wind) return BUTTERFLY_SHIELD;
        if (illusion && light) return SEARCHER;
        if (dark && illusion) return PEEPING;
        if (wind && illusion) return CONCEALMENT;
        if (heal && spread) return AQUA_BIND;
        if (heal && wind) return ICE_FREEZE;
        if (wind && power) return HOMING_SPEAR;
        if ((light || wind) && spread) return HOMING_ARROWS;
        if (heal && light) return ICE_ARROWS;
        if (heal && !earth) return HEAL;
        return ELEMENTAL;
    }

    private static boolean has(int[] runes, AloRune rune) {
        if (runes == null) return false;
        for (int ord : runes) {
            if (ord == rune.ordinal()) return true;
        }
        return false;
    }
}
