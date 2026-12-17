package com.example.saomod.entity.frostwyrm;

// fix524: FrostWyrm-01 supplied server logic, unmodified
// except the package (see FrostWyrmEntity for the wiring).

import java.util.*;

/** One instance per entity. Run exclusively on the logical server, at 20 updates/s. */
public final class FrostWyrmFight {
    public enum Action {
        IDLE(80), TAKEOFF(40), FLY(32), LAND(40), BREATH(80), CLAW(56), TAIL(60), ROAR(54);
        public final int duration;
        Action(int ticks) { this.duration = ticks; }
        public String clip() { return "animation.frost_wyrm." + name().toLowerCase(Locale.ROOT); }
        public boolean attack() { return this == BREATH || this == CLAW || this == TAIL; }
        public boolean grounded() { return attack() || this == IDLE || this == ROAR; }
    }
    public record Vec(double x, double y, double z) {
        public Vec {
            if (!(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)))
                throw new IllegalArgumentException("Expected finite coordinates");
        }
        public static final Vec ZERO = new Vec(0,0,0);
        public Vec add(Vec v) { return new Vec(x+v.x, y+v.y, z+v.z); }
        public Vec sub(Vec v) { return new Vec(x-v.x, y-v.y, z-v.z); }
        public Vec times(double s) { return new Vec(x*s, y*s, z*s); }
        public Vec flat() { return new Vec(x,0,z); }
        public Vec atY(double y) { return new Vec(x,y,z); }
        public double dot(Vec v) { return x*v.x + y*v.y + z*v.z; }
        public double norm() { return Math.sqrt(dot(this)); }
        Vec cap(double n) { return norm() > n ? times(n/norm()) : this; }
        Vec heading(Vec fallback) {
            double l = flat().norm();
            return l < 1e-7 ? fallback : flat().times(1/l);
        }
    }
    /** World coordinates at feet, collision flags from the previous movement.
     * support = solid floor below both feet. padSafe = the requested destination is
     * still usable. clear = clearance for the current flight route. */
    public record Body(Vec pos, boolean onGround, boolean support, boolean padSafe, boolean clear) {
        public Body { Objects.requireNonNull(pos); }
        public boolean planted() { return onGround && support; }
    }
    public record Target(UUID id, Vec feet, double height) {
        public Target {
            Objects.requireNonNull(id); Objects.requireNonNull(feet);
            if (!(height > 0 && Double.isFinite(height))) throw new IllegalArgumentException();
        }
    }
    public record Order(Action action, Vec vector) {
        public static final Order WAIT = new Order(Action.IDLE, Vec.ZERO);
        public Order {
            Objects.requireNonNull(action); Objects.requireNonNull(vector);
            if (action == Action.TAKEOFF || action == Action.LAND) throw new IllegalArgumentException("Use flyTo");
        }
        public static Order flyTo(Vec floor) { return new Order(Action.FLY, floor); }
        public static Order strike(Action attack, Vec heading) {
            if (!attack.attack()) throw new IllegalArgumentException("Unknown strike");
            return new Order(attack,heading);
        }
    }
    public record Hit(UUID target, Action action, int tick, int swing) {}
    /** Apply move with world collisions. Phase and tick are authoritative for animation sync. */
    public record Step(Action action, int tick, Vec move, Vec facing, List<Hit> hits, boolean needsPad) {
        public boolean airbornePhase() { return !action.grounded(); }
    }
    private Action phase = Action.IDLE;
    private int age, cooldown;
    private Vec facing = new Vec(0,0,-1), pad, from, takeoffEnd, approach, startOfAttack;
    private final Set<UUID> victims = new HashSet<>();
    private int swing;
    private boolean hasLifted;
    private static final double CRUISE = 0.25, ALTITUDE = 4;
    private static final int TOUCHDOWN = 28;
    private static double ease(double u) {
        u = Math.max(0,Math.min(1,u));
        return u*u*(3-2*u);
    }
    private static Vec lerp(Vec p, Vec q, double t) { return p.add(q.sub(p).times(ease(t))); }
    private void enter(Action next) {
        phase=next; age=0; victims.clear(); swing=0;
    }
    private void route(Vec feet, Vec destination) {
        from = feet; pad = destination;
        facing = pad.sub(feet).heading(facing);
        double height = Math.max(feet.y, pad.y) + ALTITUDE;
        double step = Math.min(4, pad.sub(feet).flat().norm() * .20);
        takeoffEnd = feet.atY(height).add(facing.times(step));
        approach = pad.atY(height).sub(facing.times(step));
    }
    public Optional<Vec> destination() { return Optional.ofNullable(pad); }
    public Action current() { return phase; }
    /** Optional simple target selection. The caller supplies a validated landing spot.
     * Use a point facing the target, not the target's feet, as the destination. */
    public Order choose(Body b, Target target, Vec landing) {
        if (target == null) return Order.WAIT;
        Vec d = target.feet.sub(b.pos);
        double h = d.flat().norm();
        boolean behind = d.heading(facing).dot(facing) < -.46;
        if (phase.grounded() && b.planted() && Math.abs(d.y)<2.3) {
            if (behind && h>=2 && h<=10.9) return Order.strike(Action.TAIL,facing);
            if (h<=6.2 && h>=.3) return Order.strike(Action.CLAW,d);
            if (h>6.2 && h<=14.8) return Order.strike(Action.BREATH,d);
        }
        return landing == null ? Order.WAIT : Order.flyTo(landing);
    }
    private void recover(Body b) {
        enter(Action.FLY);
        pad=null; hasLifted=true;
        if (b.planted()) { enter(Action.LAND); age=TOUCHDOWN; }
    }
    private boolean reached(Body b) {
        return b.planted() && (pad==null ||
            (b.pos.sub(pad).flat().norm()<.36 && Math.abs(b.pos.y-pad.y)<.35));
    }
    private void finish(Body b) {
        if (age<phase.duration) return;
        switch (phase) {
            case TAKEOFF -> {
                if (!hasLifted && b.planted()) { pad=null; enter(Action.IDLE); cooldown=12; }
                else enter(Action.FLY);
            }
            case FLY, IDLE -> age=0;
            case LAND -> {
                if (reached(b)) { pad=null; enter(Action.IDLE); }
                else recover(b);
            }
            default -> { enter(Action.IDLE); cooldown=12; }
        }
    }
    /** Call once per server tick. Supplying an attack during flight never queues a hit.
     * Pass only living, eligible targets with line of sight. */
    public Step tick(Body b, Order order, Collection<Target> candidates) {
        Objects.requireNonNull(b); Objects.requireNonNull(order); Objects.requireNonNull(candidates);
        if (cooldown>0) cooldown--;
        if (!b.onGround) hasLifted=true;
        finish(b);
        if (phase.grounded() && !b.planted()) recover(b);
        if (phase.attack() && b.pos.sub(startOfAttack).norm()>.30) {
            enter(Action.IDLE); cooldown=12;
        }
        if (phase==Action.IDLE && b.planted() && cooldown==0) {
            if (order.action==Action.FLY && b.clear && b.padSafe && b.pos.sub(order.vector).norm()>.35) {
                route(b.pos,order.vector); enter(Action.TAKEOFF); hasLifted=false;
            } else if (order.action.attack() || order.action==Action.ROAR) {
                facing=order.vector.heading(facing);
                startOfAttack=b.pos;
                enter(order.action);
            }
        }
        if (phase==Action.TAKEOFF && (!b.clear || !b.padSafe || (age<10 && !b.planted()))) recover(b);
        if (phase==Action.LAND && (age<TOUCHDOWN && (!b.padSafe || !b.clear)
                   || age>TOUCHDOWN && !reached(b))) recover(b);
        if (phase==Action.FLY) {
            if (pad!=null && (!b.clear || !b.padSafe)) pad=null;
            if (pad==null && b.planted()) { enter(Action.LAND); age=TOUCHDOWN; }
            else if (pad==null && b.clear && b.padSafe && order.action==Action.FLY) {
                route(b.pos,order.vector);
                double h=Math.max(b.pos.y, pad.y+ALTITUDE);
                approach=approach.atY(h);
            }
            if (phase==Action.FLY && pad!=null && b.pos.sub(approach).norm()<.08) {
                from=b.pos; enter(Action.LAND);
            }
        }
        List<Hit> hits=List.of();
        Vec movement=Vec.ZERO;
        boolean hold=false;
        switch(phase) {
            case TAKEOFF -> {
                if (age>=10) movement=lerp(from,takeoffEnd,(age+1-10)/30.0).sub(b.pos).cap(.36);
            }
            case FLY -> {
                if (pad!=null) movement=approach.sub(b.pos).cap(CRUISE);
            }
            case LAND -> {
                if (age<TOUCHDOWN) {
                    Vec target=lerp(from,pad,(age+1.0)/TOUCHDOWN);
                    movement=target.sub(b.pos).cap(.38);
                } else if (age==TOUCHDOWN && !reached(b)) {
                    // Hold before the landing recovery until collision confirms support.
                    hold=true;
                    if (pad!=null && b.pos.y >= pad.y-.30 && b.padSafe && b.clear && !b.onGround) {
                        Vec d=pad.sub(b.pos);
                        movement=d.atY(Math.min(d.y,-.035)).cap(.33);
                    } else {
                        recover(b);
                    }
                }
            }
            case BREATH, CLAW, TAIL -> {
                if (b.planted()) hits=strike(candidates);
            }
            default -> {}
        }
        Step result=new Step(phase,age,movement,facing,hits,phase==Action.FLY && pad==null);
        if (!hold) age++;
        return result;
    }
    private List<Hit> strike(Collection<Target> candidates) {
        int index = GroundStrikes.marker(phase,age);
        if (index==0) return List.of();
        if (swing!=index) { swing=index; victims.clear(); }
        Vec side=new Vec(facing.z,0,-facing.x);
        List<Hit> hits=new ArrayList<>();
        for(Target p:candidates) {
            if(victims.contains(p.id)) continue;
            Vec d=p.feet.sub(startOfAttack);
            if(GroundStrikes.touches(phase,age,d.dot(side),d.y,d.dot(facing),p.height)) {
                victims.add(p.id); hits.add(new Hit(p.id,phase,age,index));
            }
        }
        return List.copyOf(hits);
    }
}
