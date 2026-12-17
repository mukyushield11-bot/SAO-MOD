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

    /** fix492: shop-flag range-setting screen. */
    public static void openShopFlag(
            net.minecraft.core.BlockPos pos, String shopName,
            int color, int[] extents, boolean open,
            boolean confirmed, int footfallPercent, int stock) {
        Minecraft.getInstance().setScreen(new ShopFlagScreen(
                pos, shopName, color, extents, open, confirmed,
                footfallPercent, stock));
    }

    /** fix492: price-setting / purchase-confirmation screen. */
    public static void openShopPrice(
            net.minecraft.core.BlockPos pos, int slot, int mode,
            String itemName, long price, long market, long balance,
            String shopName) {
        Minecraft.getInstance().setScreen(new ShopPriceScreen(
                pos, slot, mode, itemName, price, market, balance,
                shopName));
    }

    /** fix490: 総督府・両替機 exchange screen. */
    public static void openColExchange(
            net.minecraft.core.BlockPos pos) {
        Minecraft.getInstance().setScreen(ColScreen.exchange(pos));
    }

    /** fix511: アミュスフィア / メディキュボイド dive select. */
    public static void openDiveSelect(int mode,
                                      net.minecraft.core.BlockPos pos) {
        Minecraft.getInstance().setScreen(
                new DiveSelectScreen(mode, pos));
    }

    /** fix496: 総督府レンタルターミナル screen. */
    public static void openVehicleRental(
            net.minecraft.core.BlockPos pos, int credits) {
        Minecraft.getInstance().setScreen(
                new VehicleRentalScreen(pos, credits));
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

    /** fix521: dimension-change dive transition overlay. */
    public static void startDiveTransition() {
        DiveTransitionFx.start();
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

    /** fix543: Irrational Cube Sudoku door open/update. */
    public static void cubeDoor(int entityId, boolean open,
            int phase, String code, boolean npc,
            int npcRemaining,
            java.util.List<com.example.saomod.entity.cube
                    .CubeFight.Page> pages) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CubeDoorScreen screen
                && screen.entityId() == entityId && !open) {
            screen.update(phase, code, npc, npcRemaining, pages);
        } else if (open) {
            mc.setScreen(new CubeDoorScreen(entityId, phase, code,
                    npc, npcRemaining, pages));
        }
    }

    /** fix543: Irrational Cube piece poses. */
    public static void cubeFrame(int entityId, float[][] poses) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null
                && mc.level.getEntity(entityId)
                        instanceof com.example.saomod.entity
                                .IrrationalCubeEntity cube) {
            cube.clientSetPoses(poses);
        }
    }
}
