package com.example.saomod.entity;

/** Shared server-side combat timings (20 game ticks per second). No client dependency. */
public final class KodraCombat {
    private KodraCombat() {}
    public enum Action {
        NONE(0, 0, 0, 0, 0),
        BITE(18, 22, 1.85, 1.05, 0.45, 8),
        TAIL_SWIPE(24, 36, 2.05, 1.05, -1.0, 11),
        BREATH(36, 65, 4.50, 1.30, 0.8660254038, 14, 18, 22),
        HURT(8, 0, 0, 0, 0),
        ROAR(28, 0, 0, 0, 0);
        public final int duration, recovery;
        public final double reach, vertical, cosine;
        private final int[] hits;
        Action(int duration, int recovery, double reach, double vertical, double cosine, int... hits) {
            this.duration = duration; this.recovery = recovery; this.reach = reach;
            this.vertical = vertical; this.cosine = cosine; this.hits = hits;
        }
        public boolean isHitTick(int tick) {
            for (int t : hits) if (t == tick) return true;
            return false;
        }
        public boolean isAttack() { return this == BITE || this == TAIL_SWIPE || this == BREATH; }
        public static Action byId(int id) { return id >= 0 && id < values().length ? values()[id] : NONE; }
    }
    /** yaw is Minecraft yaw in degrees; dx,dy,dz are target center relative to attack center. */
    public static boolean within(Action a, double yaw, double dx, double dy, double dz) {
        if (!a.isAttack() || !Double.isFinite(yaw) || !Double.isFinite(dx) || !Double.isFinite(dy) || !Double.isFinite(dz)) return false;
        double r2 = dx*dx + dz*dz;
        if (Math.abs(dy)>a.vertical || r2>a.reach*a.reach) return false;
        if (r2<1e-8 || a.cosine<=-1) return true;
        double r = Math.toRadians(yaw);
        return (-Math.sin(r)*dx+Math.cos(r)*dz) >= a.cosine*Math.sqrt(r2);
    }
}
