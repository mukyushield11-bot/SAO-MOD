package com.example.saomod.item;

import java.util.EnumSet;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * fix476: the ten optic attachments (user list, 2026-12-15).
 * Every gun is iron sights by default; magnification only comes
 * from the fitted optic. Variable optics have exactly two
 * magnifications (minimum / maximum, nothing in between): the ADS
 * key cycles hip -&gt; min -&gt; max -&gt; hip in toggle mode, and
 * jumps straight to max while held in hold mode.
 *
 * <p>Compatibility (recommended set confirmed by the user):
 * marksman = BR (battle rifle), AMR takes the mid-range and
 * sniper optics, "all weapons" = every gun except the light
 * blade (GL included; dual pistols still cannot ADS at all).
 * Prices and FOV factors are placeholders from the approved
 * preview (preview_scope_list.png).
 */
public enum GunOptic {
    HCOG_CLASSIC("hcog_classic", "1倍 HCOGクラシック", 1, 1,
            Reticle.CHEVRON, false, 14, allGuns()),
    HOLO_SIGHT("holo_sight", "1倍 ホロサイト", 1, 1,
            Reticle.HOLO, false, 16, allGuns()),
    VARIABLE_HOLO_SIGHT("variable_holo_sight", "1〜2倍 可変式ホロサイト",
            1, 2, Reticle.HOLO, false, 26, allGuns()),
    HCOG_BRUISER("hcog_bruiser", "2倍 HCOGブルーザー", 2, 2,
            Reticle.CHEVRON, false, 28, allGuns()),
    DIGITAL_THREAT_SIGHT("digital_threat_sight", "1倍 デジタルスレット",
            1, 1, Reticle.DIGITAL, true, 32,
            EnumSet.of(GunItem.GunClass.HANDGUN, GunItem.GunClass.SMG,
                    GunItem.GunClass.SHOTGUN)),
    HCOG_RANGER("hcog_ranger", "3倍 HCOGレンジャー", 3, 3,
            Reticle.CHEVRON, false, 38, midRange()),
    VARIABLE_AOG("variable_aog", "2〜4倍 可変式AOG", 2, 4,
            Reticle.AOG, false, 48, midRange()),
    SNIPER_SCOPE_6X("sniper_scope_6x", "6倍 スナイパー", 6, 6,
            Reticle.MIL_DOT, false, 56, sniper()),
    VARIABLE_SNIPER_SCOPE("variable_sniper_scope",
            "4〜8倍 可変式スナイパー", 4, 8,
            Reticle.MIL_DOT, false, 72, sniper()),
    DIGITAL_THREAT_SNIPER_SCOPE("digital_threat_sniper_scope",
            "4〜10倍 デジタルスレット", 4, 10,
            Reticle.DIGITAL, true, 88, sniper());

    /** Reticle drawing kind (client overlay). */
    public enum Reticle {
        CHEVRON, HOLO, AOG, MIL_DOT, DIGITAL
    }

    private final String id;
    private final String label;
    private final int minMagnification;
    private final int maxMagnification;
    private final Reticle reticle;
    private final boolean digitalThreat;
    private final int price;
    private final Set<GunItem.GunClass> compatible;

    GunOptic(String id, String label, int minMagnification,
             int maxMagnification, Reticle reticle,
             boolean digitalThreat, int price,
             Set<GunItem.GunClass> compatible) {
        this.id = id;
        this.label = label;
        this.minMagnification = minMagnification;
        this.maxMagnification = maxMagnification;
        this.reticle = reticle;
        this.digitalThreat = digitalThreat;
        this.price = price;
        this.compatible = compatible;
    }

    private static Set<GunItem.GunClass> allGuns() {
        EnumSet<GunItem.GunClass> set =
                EnumSet.allOf(GunItem.GunClass.class);
        set.remove(GunItem.GunClass.LIGHTBLADE);
        return set;
    }

    /** AR / LMG / marksman (BR) / SR, plus AMR (confirmed). */
    private static Set<GunItem.GunClass> midRange() {
        return EnumSet.of(GunItem.GunClass.ASSAULT_RIFLE,
                GunItem.GunClass.LMG, GunItem.GunClass.BATTLE_RIFLE,
                GunItem.GunClass.SNIPER,
                GunItem.GunClass.ANTIMATERIEL);
    }

    /** SR, plus AMR (confirmed). */
    private static Set<GunItem.GunClass> sniper() {
        return EnumSet.of(GunItem.GunClass.SNIPER,
                GunItem.GunClass.ANTIMATERIEL);
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public int minMagnification() {
        return minMagnification;
    }

    public int maxMagnification() {
        return maxMagnification;
    }

    public boolean variable() {
        return maxMagnification > minMagnification;
    }

    public Reticle reticle() {
        return reticle;
    }

    /** Enemy-highlight optic (ADS only, never through walls). */
    public boolean digitalThreat() {
        return digitalThreat;
    }

    /** Placeholder credit price at the 総督府 item merchant. */
    public int price() {
        return price;
    }

    public boolean fits(GunItem.GunClass gunClass) {
        return compatible.contains(gunClass);
    }

    /** "HG/SMG/AR/..." compatibility text for tooltips. */
    public String compatibleLabel() {
        StringBuilder sb = new StringBuilder();
        for (GunItem.GunClass gunClass : GunItem.GunClass.values()) {
            if (compatible.contains(gunClass)) {
                if (sb.length() > 0) {
                    sb.append('/');
                }
                sb.append(gunClass.shortLabel());
            }
        }
        return sb.toString();
    }

    /** Magnification for an ADS stage: 1 = min, 2 = max. */
    public int magnification(int stage) {
        return stage >= 2 ? maxMagnification : minMagnification;
    }

    /** FOV multiplier at a magnification (preview placeholders:
     *  1x .75 / 2x .50 / 3x .38 / 4x .30 / 6x .20 / 8x .15 /
     *  10x .12). */
    public static float fovFactor(int magnification) {
        return switch (magnification) {
            case 1 -> 0.75F;
            case 2 -> 0.50F;
            case 3 -> 0.38F;
            case 4 -> 0.30F;
            case 6 -> 0.20F;
            case 8 -> 0.15F;
            case 10 -> 0.12F;
            default -> Math.max(0.10F,
                    Math.min(0.85F, 0.75F / magnification));
        };
    }

    @Nullable
    public static GunOptic byId(String id) {
        for (GunOptic optic : values()) {
            if (optic.id.equals(id)) {
                return optic;
            }
        }
        return null;
    }
}
