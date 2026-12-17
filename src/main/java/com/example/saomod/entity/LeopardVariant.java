package com.example.saomod.entity;

/** fix536: fierce "cat" family reclassified as leopards by user
 *  directive (2026-12-17: 「猫ってか豹やな、それ豹として実装
 *  して、猫は別で」). Asset ids keep the original file names;
 *  display names are leopard names in lang. */
public enum LeopardVariant {
    MOONFLECK("moonfleck_wildcat"),
    LEAFSHADE("leafshade_forestcat"),
    FROSTCLAW("frostclaw_snowcat"),
    SCORCH_EAR("scorch_ear_sandcat"),
    THUNDERMARK("thundermark_leopard_cat"),
    ROCKCLAW("rockclaw_wildcat"),
    TIDEFIN("tidefin_watercat"),
    SHADOWTAIL("shadowtail_blackcat");
    public final String id;
    LeopardVariant(String id) { this.id = id; }
}
