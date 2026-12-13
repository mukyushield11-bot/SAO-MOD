package com.example.saomod.client;

/**
 * fix269: client copy of the GGOカスタマイズ unlock flag, synced
 * by GgoCustomize.sync (login / respawn / talking to シノン).
 * Display only -- the server re-checks on every open request.
 */
public final class GgoClientState {

    private static boolean unlocked;

    private GgoClientState() {}

    public static void apply(boolean value) {
        unlocked = value;
    }

    public static boolean unlocked() {
        return unlocked;
    }
}
