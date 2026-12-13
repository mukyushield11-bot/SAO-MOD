package com.example.saomod.client;

import com.example.saomod.ability.SkillTree;
import com.example.saomod.ability.SwordSkill;
import java.util.HashSet;
import java.util.Set;

/**
 * fix182: client copy of the owner's skill-tree state (learned skills,
 * motion-slot sets, unique progress, category proficiency), synced by
 * SkillTree.sync for the SKILL page / SAO-menu proficiency panel. Display only --
 * the server validates every set/activation.
 */
public final class SkillClientState {

    private static final Set<String> LEARNED = new HashSet<>();
    private static final String[] SETS =
            new String[SkillTree.MotionSlot.values().length];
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

    static {
        java.util.Arrays.fill(SETS, "");
    }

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
        for (int i = 0; i < SETS.length; i++) {
            SETS[i] = sets != null && i < sets.length && sets[i] != null
                    ? sets[i] : "";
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

    public static SwordSkill setSkill(SkillTree.MotionSlot slot) {
        String id = SETS[slot.ordinal()];
        return id.isEmpty() ? null : SwordSkill.byId(id);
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
