package com.example.saomod.client;

import com.example.saomod.ability.SkillTree;
import com.example.saomod.ability.SwordSkill;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;

/**
 * fix182: client copy of the owner's skill-tree state (learned skills,
 * motion-slot sets, unique progress, category proficiency), synced by
 * SkillTree.sync for the SKILL page / SAO-menu proficiency panel. Display only --
 * the server validates every set/activation.
 */
public final class SkillClientState {

    private static final Set<String> LEARNED = new HashSet<>();
    // fix465: 武器種別キー -> スロットごとの技ID。
    // "*" は旧共通セット。
    private static final Map<String, String[]> SETS = new HashMap<>();
    private static int[] progress =
            new int[SkillTree.UniqueSkill.values().length];
    private static boolean[] uniques =
            new boolean[SkillTree.UniqueSkill.values().length];
    private static int[] proficiency =
            new int[SkillTree.ProficiencyCategory.values().length];
    private static int skillPoints;
    private static int[] ranks =
            new int[SkillTree.NormalSkill.values().length];
    // fix210: skill-buff state (B key). Remaining/cooldown are ticks
    // at sync time; the HUD counts down from the sync timestamp.
    private static int buffSelected;
    private static int buffActive = -1;
    private static int buffLevel;
    private static int buffRemaining;
    private static int buffCooldown;
    private static long buffSyncedMs;

    private SkillClientState() {}

    public static void apply(String learnedCsv, String[] sets,
                             int[] progress, boolean[] uniques,
                             int[] proficiency, int skillPoints,
                             int[] ranks, int buffSelected, int buffActive,
                             int buffLevel, int buffRemaining,
                             int buffCooldown) {
        LEARNED.clear();
        if (learnedCsv != null && !learnedCsv.isEmpty()) {
            for (String id : learnedCsv.split(",")) {
                LEARNED.add(id);
            }
        }
        SETS.clear();
        if (sets != null) {
            for (int i = 0; i < sets.length
                    && i < SkillTree.MotionSlot.values().length; i++) {
                if (sets[i] == null || sets[i].isEmpty()) {
                    continue;
                }
                // "KEY=id;KEY2=id2"（旧形式の素のIDは "*" 扱い）
                for (String part : sets[i].split(";")) {
                    int eq = part.indexOf('=');
                    String key = eq > 0 ? part.substring(0, eq) : "*";
                    String id = eq > 0 ? part.substring(eq + 1) : part;
                    SETS.computeIfAbsent(key, k -> new String[
                            SkillTree.MotionSlot.values().length])[i] = id;
                }
            }
        }
        SkillClientState.progress = progress;
        SkillClientState.uniques = uniques;
        SkillClientState.proficiency = proficiency;
        SkillClientState.skillPoints = skillPoints;
        SkillClientState.ranks = ranks;
        SkillClientState.buffSelected = buffSelected;
        SkillClientState.buffActive = buffActive;
        SkillClientState.buffLevel = buffLevel;
        SkillClientState.buffRemaining = buffRemaining;
        SkillClientState.buffCooldown = buffCooldown;
        SkillClientState.buffSyncedMs = System.currentTimeMillis();
    }

    public static boolean isLearned(SwordSkill skill) {
        return LEARNED.contains(skill.id);
    }

    /** fix465: 今持っている武器種別分のセット。旧共通
     *  セットは今の武器で使える技のときだけ表示する。 */
    public static SwordSkill setSkill(SkillTree.MotionSlot slot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return null;
        }
        String[] mine = SETS.get(SkillTree.weaponSetKey(mc.player));
        String id = mine != null ? mine[slot.ordinal()] : null;
        if (id != null && !id.isEmpty()) {
            return SwordSkill.byId(id);
        }
        String[] legacy = SETS.get("*");
        SwordSkill skill = legacy != null
                && legacy[slot.ordinal()] != null
                ? SwordSkill.byId(legacy[slot.ordinal()]) : null;
        return skill != null
                && SkillTree.canUseWithHeld(mc.player, skill)
                ? skill : null;
    }

    public static int uniqueProgress(SkillTree.UniqueSkill unique) {
        return progress[unique.ordinal()];
    }

    public static boolean hasUnique(SkillTree.UniqueSkill unique) {
        return uniques[unique.ordinal()];
    }

    public static int proficiency(
            SkillTree.ProficiencyCategory category) {
        return category.ordinal() < proficiency.length
                ? proficiency[category.ordinal()] : 0;
    }

    public static int skillPoints() {
        return skillPoints;
    }

    public static int rank(SkillTree.NormalSkill skill) {
        return skill.ordinal() < ranks.length
                ? ranks[skill.ordinal()] : 0;
    }

    public static SkillTree.NormalSkill buffSelected() {
        SkillTree.NormalSkill[] skills = SkillTree.NormalSkill.values();
        return buffSelected >= 0 && buffSelected < skills.length
                ? skills[buffSelected] : skills[0];
    }

    public static SkillTree.NormalSkill buffActive() {
        SkillTree.NormalSkill[] skills = SkillTree.NormalSkill.values();
        return buffActive >= 0 && buffActive < skills.length
                && buffRemainingTicks() > 0 ? skills[buffActive] : null;
    }

    public static int buffLevel() {
        return buffLevel;
    }

    public static int buffRemainingTicks() {
        long elapsed = (System.currentTimeMillis() - buffSyncedMs) / 50L;
        return (int) Math.max(0, buffRemaining - elapsed);
    }

    public static int buffCooldownTicks() {
        long elapsed = (System.currentTimeMillis() - buffSyncedMs) / 50L;
        return (int) Math.max(0, buffCooldown - elapsed);
    }
}
