package com.example.saomod.client;

import java.util.List;

/**
 * fix490: client copy of the Col balance + history (synced by
 * ModNetwork.ColSyncPacket) and the bottom-right gain popup
 * state. Gains arriving within 2 seconds of each other are
 * aggregated into one "+N コル" popup (ColHud).
 */
public final class ColClientState {

    private static long balance;
    private static List<String> history = List.of();
    private static long popupAmount;
    private static long popupLastGainMs;
    private static long popupUntilMs;

    private ColClientState() {}

    public static void apply(long newBalance, long gainDelta,
                             String[] newHistory) {
        balance = newBalance;
        history = newHistory == null ? List.of()
                : List.of(newHistory);
        if (gainDelta > 0) {
            long now = System.currentTimeMillis();
            if (now - popupLastGainMs <= 2000L
                    && now <= popupUntilMs) {
                popupAmount += gainDelta;
            } else {
                popupAmount = gainDelta;
            }
            popupLastGainMs = now;
            popupUntilMs = now + 2500L;
        }
    }

    public static long balance() {
        return balance;
    }

    public static List<String> history() {
        return history;
    }

    public static String format(long value) {
        return String.format("%,d", value);
    }

    static long popupAmount() {
        return System.currentTimeMillis() <= popupUntilMs
                ? popupAmount : 0L;
    }

    static float popupAlpha() {
        long left = popupUntilMs - System.currentTimeMillis();
        if (left <= 0) {
            return 0.0F;
        }
        return left >= 500L ? 1.0F : left / 500.0F;
    }
}
