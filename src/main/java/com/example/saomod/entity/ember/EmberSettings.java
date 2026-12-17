package com.example.saomod.entity.ember;

import java.util.Properties;

/** Immutable, encounter-scoped tuning. Read by the host, never via a static config path. */
public record EmberSettings(double modelScale, int motionSpeed, double hpPerBar,
                            double flameDamage, double blastDamage) {
    public static final String ENTITY_ID = "saomod:ember_wyrm";
    public static final EmberSettings DEFAULT = new EmberSettings(1.0, 2, 800, 8, 80);
    public EmberSettings {
        if (!Double.isFinite(modelScale) || modelScale <= 0) throw new IllegalArgumentException("modelScale");
        if (motionSpeed != 1 && motionSpeed != 2) throw new IllegalArgumentException("motionSpeed");
        if (!Double.isFinite(hpPerBar * 3) || hpPerBar < 1) throw new IllegalArgumentException("hpPerBar");
        if (!Double.isFinite(flameDamage) || flameDamage < 0) throw new IllegalArgumentException("flameDamage");
        if (!Double.isFinite(blastDamage) || blastDamage < 0) throw new IllegalArgumentException("blastDamage");
    }
    public double maxHp() { return hpPerBar * 3; }
    public double length() { return 12.5 * modelScale; }
    public double headHeight() { return 5.0 * modelScale; }
    public double wingSpan() { return 16.6382 * modelScale; }
    public static EmberSettings read(Properties values) {
        return new EmberSettings(
            Double.parseDouble(values.getProperty("modelScale", Double.toString(DEFAULT.modelScale))),
            Integer.parseInt(values.getProperty("motionSpeed", Integer.toString(DEFAULT.motionSpeed))),
            Double.parseDouble(values.getProperty("hpPerBar", Double.toString(DEFAULT.hpPerBar))),
            Double.parseDouble(values.getProperty("flameDamage", Double.toString(DEFAULT.flameDamage))),
            Double.parseDouble(values.getProperty("blastDamage", Double.toString(DEFAULT.blastDamage))));
    }
}
