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

    /** fix490: 総督府・両替機 exchange screen. */
    public static void openColExchange(
            net.minecraft.core.BlockPos pos) {
        Minecraft.getInstance().setScreen(ColScreen.exchange(pos));
    }

    /** fix348: お手伝いロボット card-wall weapon shop. */
    public static void openRobotShop(int entityId) {
        Minecraft.getInstance().setScreen(new RobotShopScreen(entityId));
    }

    /** fix194: transfer-gate floor-select screen. */
    public static void openGateSelect(int unlocked, int current,
                                      String[] names, boolean creative) {
        Minecraft.getInstance().setScreen(
                new GateSelectScreen(unlocked, current, names, creative));
    }

    /** fix187: guild members' HP for the top-left HP gauge. */
    public static void applyGuildHp(String[] names, float[] health,
                                    float[] maxHealth, int[] levels) {
        java.util.List<HpHud.Member> members = new java.util.ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            members.add(new HpHud.Member(names[i], health[i],
                    maxHealth[i], levels[i]));
        }
        HpHud.setMembers(members);
    }

    /** fix182: skill-tree state for the ステイシアの窓 SKILL page. */
    public static void applySkillSync(String learnedCsv, String[] sets,
                                      int[] progress, boolean[] uniques,
                                      int[] proficiency, int skillPoints,
                                      int[] ranks, int buffSelected,
                                      int buffActive, int buffLevel,
                                      int buffRemaining,
                                      int buffCooldown) {
        SkillClientState.apply(learnedCsv, sets, progress, uniques,
                proficiency, skillPoints, ranks, buffSelected, buffActive,
                buffLevel, buffRemaining, buffCooldown);
    }
}
