package com.example.saomod.entity.ember;

import java.util.*;

/**
 * One instance per encounter. Call tick once per server tick on the game thread.
 * Coordinates are in blocks, relative to the ground pivot with local +Z forward.
 * Supply only living participants in this arena. SAO levels come from the host.
 */
public final class EmberFight {
    // Legacy constants describe the unmodified preset only. For live encounters use settings().
    public static final double BAR = EmberSettings.DEFAULT.hpPerBar(), MAX_HP = 3 * BAR;
    public static final double FLAME_DAMAGE = EmberSettings.DEFAULT.flameDamage(), BLAST_DAMAGE = EmberSettings.DEFAULT.blastDamage();
    public static final int GAZE_MAX_LEVEL = 20;
    public enum Move {
        IDLE(88), ROAR(64), GAZE(84), BREATH(108), CATACLYSM(184), HIT(24), DEFEAT(88);
        public final int duration;
        Move(int ticks) { duration = ticks; }
        public String clip() { return "animation.ember_wyrm." + name().toLowerCase(Locale.ROOT); }
    }
    public record Vec(double x, double y, double z) {
        Vec minus(Vec b) { return new Vec(x-b.x,y-b.y,z-b.z); }
        double dot(Vec b) { return x*b.x + y*b.y + z*b.z; }
        Vec scale(double v) { return new Vec(x*v,y*v,z*v); }
    }
    public record Player(UUID id, int saoLevel, Vec chest, boolean visible) {
        public Player {
            Objects.requireNonNull(id);
            Objects.requireNonNull(chest);
            if (saoLevel < 0) throw new IllegalArgumentException("SAO level");
        }
    }
    public sealed interface Event permits Eyes, Stun, Flame, Fireball, Blast, Damage, Shatter {}
    public record Eyes(Vec first, Vec second) implements Event {}
    public record Stun(UUID target, int serverTicks) implements Event {}
    public record Flame(Vec mouth, Vec end) implements Event {}
    public record Fireball(Vec position, boolean launch) implements Event {}
    public record Blast(Vec impact) implements Event {}
    public record Damage(UUID target, double amount, Move attack) implements Event {}
    public record Shatter() implements Event {}
    public record Frame(Move move, int time, List<Event> events, boolean finished) {}

    private final int speed;
    private final Map<UUID, Integer> stunUntil = new HashMap<>();
    private final EmberSettings settings;
    private double hp;
    private Move move = Move.IDLE;
    private boolean usedFinal, finished;
    private UUID lastAttack;
    private int time, clock, nextAttack;
    private static final Move[] PATTERN = { Move.ROAR, Move.GAZE, Move.BREATH, Move.BREATH };
    public EmberFight() { this(EmberSettings.DEFAULT); }
    public EmberFight(int speed) {
        this(new EmberSettings(1.0, speed, BAR, FLAME_DAMAGE, BLAST_DAMAGE));
    }
    public EmberFight(EmberSettings values) {
        settings = Objects.requireNonNull(values);
        speed = values.motionSpeed();
        hp = values.maxHp();
    }
    public EmberSettings settings() { return settings; }
    private Vec modelPoint(Vec point) { return point.scale(settings.modelScale()); }
    public double hp() { return hp; }
    public int bars() { return (int)Math.ceil(hp/settings.hpPerBar()); }
    public int speed() { return speed; }
    public Move move() { return move; }
    public boolean finished() { return finished; }
    public boolean usedFinal() { return usedFinal; }
    public Optional<UUID> lastAttack() { return Optional.ofNullable(lastAttack); }
    public boolean stunned(UUID id) { return stunUntil.getOrDefault(id,0) > clock; }

    private void begin(Move value) { move = value; time = 0; }
    /** Optional external AI hook. Normal rotation runs without this call. */
    public boolean cast(Move value) {
        if (move != Move.IDLE || (value != Move.ROAR && value != Move.GAZE && value != Move.BREATH))
            return false;
        begin(value);
        return true;
    }
    /** Returns damage actually accepted, after applying phase rules. */
    public double hit(UUID attacker, double amount) {
        Objects.requireNonNull(attacker);
        if (!Double.isFinite(amount) || amount <= 0 || hp <= 0 || stunned(attacker)
                || move == Move.CATACLYSM) return 0;
        double before = hp;
        hp = Math.max(0,hp-amount);
        if (!usedFinal && hp <= settings.hpPerBar()) {
            usedFinal = true;
            hp = Math.max(1,hp);
            begin(Move.CATACLYSM);
        } else if (hp == 0) {
            lastAttack = attacker;
            begin(Move.DEFEAT);
        } else if (move == Move.IDLE && time < 24) {
            // A brief flinch cannot interrupt an attack or postpone it indefinitely.
            begin(Move.HIT);
        }
        return before-hp;
    }

    private boolean inBreath(Vec pos, Vec start, Vec end) {
        Vec ray = end.minus(start), delta = pos.minus(start);
        double u = delta.dot(ray) / ray.dot(ray);
        if (u < 0 || u > 1) return false;
        Vec offset = delta.minus(ray.scale(u));
        double radius = (0.40 + 1.25*u)*settings.modelScale();
        return offset.dot(offset) <= radius*radius;
    }

    private void sample(Collection<Player> party, List<Event> out) {
        if (move == Move.GAZE && time == 34) {
            out.add(new Eyes(modelPoint(CastPoints.EYES[0]),modelPoint(CastPoints.EYES[1])));
            int duration = 40/speed;
            for (Player p : party) {
                Vec v = p.chest();
                if (p.visible() && p.saoLevel() <= GAZE_MAX_LEVEL && v.z() > 0
                        && Math.hypot(v.x(),v.z()) <= 14*settings.modelScale()
                        && Math.abs(v.x()) <= v.z()*Math.tan(Math.toRadians(40))) {
                    stunUntil.put(p.id(),clock + duration);
                    out.add(new Stun(p.id(),duration));
                }
            }
        } else if (move == Move.BREATH && time >= 30 && time <= 78 && (time-30)%8 == 0) {
            int i = (time-30)/8;
            Vec start = modelPoint(CastPoints.START[i]), end = modelPoint(CastPoints.END[i]);
            out.add(new Flame(start,end));
            for (Player p : party)
                if (p.visible() && inBreath(p.chest(),start,end))
                    out.add(new Damage(p.id(),settings.flameDamage(),Move.BREATH));
        } else if (move == Move.CATACLYSM && time >= 86 && time <= 118) {
            Vec position = modelPoint(CastPoints.BALL[time-86]);
            if (time < 118) out.add(new Fireball(position,time == 86));
            else {
                out.add(new Blast(position));
                // The arena roster, including players behind cover, is the target set.
                for (Player p : party) out.add(new Damage(p.id(),settings.blastDamage(),Move.CATACLYSM));
            }
        } else if (move == Move.DEFEAT && time == 60) out.add(new Shatter());
    }
    public Frame tick(Collection<Player> participants) {
        if (finished) return new Frame(move,time,List.of(),true);
        clock++;
        stunUntil.values().removeIf(expiry -> expiry <= clock);
        Map<UUID, Player> party = new LinkedHashMap<>();
        for (Player p : participants) party.putIfAbsent(p.id(),p);
        List<Event> out = new ArrayList<>();
        Move sampled = move;
        int sampledTime = time;
        for (int i = 0; i < speed; ++i) {
            sampled = move;
            sampledTime = ++time;
            sample(party.values(),out);
            if (time == move.duration) {
                if (move == Move.DEFEAT) {
                    finished = true;
                    break;
                }
                if (move == Move.IDLE || move == Move.HIT) {
                    begin(PATTERN[nextAttack]);
                    nextAttack = (nextAttack+1)%PATTERN.length;
                } else begin(Move.IDLE);
            }
        }
        return new Frame(sampled,sampledTime,List.copyOf(out),finished);
    }
}
