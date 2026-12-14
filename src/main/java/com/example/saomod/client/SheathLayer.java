package com.example.saomod.client;

/**
 * fix343: sheath rendering removed (「やっぱ鞘なし」).
 *
 * <p>fix341 drew a per-weapon sheath on the back / at the waist while
 * sprinting and hid the sheathed hand item in first person. Both are
 * gone: the layer is no longer registered in {@link ClientSetup} and
 * the first-person hand-hide event subscriber is deleted, so weapons
 * stay in hand exactly as before fix341. The sheath texture ZIP
 * (sao-mod-fix341-sheath-textures.zip) is no longer needed and does
 * not need to be uploaded.
 *
 * <p>This placeholder class remains only because the GitHub
 * integration cannot delete repository files; it registers nothing
 * and renders nothing.
 */
public final class SheathLayer {

    private SheathLayer() {}
}
