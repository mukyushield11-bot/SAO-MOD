package com.example.saomod.client;

import net.minecraft.client.Minecraft;

/**
 * Client-only packet actions, kept out of ModNetwork so that loading
 * ModNetwork on a dedicated server never touches client classes
 * (RaceSelectScreen extends Screen; referencing it from a lambda in
 * ModNetwork crashed dedicated-server startup with
 * BootstrapMethodError / invalid dist DEDICATED_SERVER).
 * This class itself is only loaded on the client via DistExecutor.
 */
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    public static void openRaceSelect() {
        Minecraft.getInstance().setScreen(new RaceSelectScreen());
    }

    /** fix182: skill-tree state for the ステイシアの窓 SKILL page. */
    public static void applySkillSync(String learnedCsv, String[] sets,
                                      int[] progress, boolean[] uniques,
                                      int[] proficiency) {
        SkillClientState.apply(learnedCsv, sets, progress, uniques,
                proficiency);
    }
}
