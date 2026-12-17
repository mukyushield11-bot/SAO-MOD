package com.example.saomod.entity.abyss;

import java.util.*;
import java.util.function.UnaryOperator;

/**
 * Server-side encounter. One persistent controller, one logical body and up to
 * twelve small escapees. Coordinates in blocks, +X screen right when facing the
 * creature, +Y up, +Z in front of it. Local coordinates are relative to the
 * base of the body rig; rotate around Y and translate in the host.
 */
public final class AbyssalHorrorFight {
    public static final double MAX_HP = 2400;
    public static final int COUNT = 12;
    private static final int FULL = (1 << COUNT) - 1;
    private static final Vec CENTRE = new Vec(0, 111./16, 0);

    public enum Move {
        IDLE(72), SWIM(54), BITE(46), LASH(56), BEAM(74),
        SPLIT(32), ESCAPE(80), REBIRTH(60);
        public final int ticks;
        Move(int ticks) { this.ticks = ticks; }
        public boolean recovery() { return this==SPLIT || this==ESCAPE || this==REBIRTH; }
        public String clip() { return "animation.abyssal_horror."+name().toLowerCase(Locale.ROOT); }
    }
    public enum Part { CORE, MAW, FANG, ARM, ORIGIN, END }
    public record Vec(double x, double y, double z) {
        public Vec {
            if (!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))
                throw new IllegalArgumentException("Non-finite coordinate");
        }
        public Vec add(Vec v) {return new Vec(x+v.x,y+v.y,z+v.z);}
        public Vec sub(Vec v) {return new Vec(x-v.x,y-v.y,z-v.z);}
        public Vec mul(double k) {return new Vec(x*k,y*k,z*k);}
        public double dot(Vec v) {return x*v.x+y*v.y+z*v.z;}
        public double distance(Vec v) {Vec d=sub(v);return Math.sqrt(d.dot(d));}
    }
    public record Sphere(Part part,String bone,Vec centre,double radius) {}
    public record Fragment(int id,Vec centre,double scale,boolean canHit) {
        public String clip() { return "animation.abyssal_shard.flee"; }
    }
    public record Attack(Vec a,Vec b,double radius,double damage,int pulse) {
        public boolean touches(Vec centre,double victimRadius) {
            if(!Double.isFinite(victimRadius)||victimRadius<0)throw new IllegalArgumentException();
            Vec d=b.sub(a);
            double u=clamp(centre.sub(a).dot(d)/Math.max(1e-10,d.dot(d)));
            return centre.distance(a.add(d.mul(u)))<=radius+victimRadius;
        }
    }
    public record Snapshot(Move move,int tick,double hp,int activeMask,int seed,long generation,
                           Vec base,Map<UUID,Integer> strikes) {
        public Snapshot { strikes=Map.copyOf(strikes); }
    }

    private Move move=Move.IDLE;
    private int tick, activeMask, seed=-1;
    private long generation;
    private Vec base=new Vec(0,0,0);
    private double hp=MAX_HP;
    private final Map<UUID,Integer> strikes=new HashMap<>();
    public double hp(){return hp;}
    public Move move(){return move;}
    public int tick(){return tick;}
    public long generation(){return generation;}
    public Vec base(){return base;}
    public boolean vulnerable(){return !move.recovery();}
    public boolean bodyVisible(){return switch(move){
        case SPLIT -> tick<23;
        case ESCAPE -> false;
        case REBIRTH -> tick>=10;
        default -> true;
    };}
    public Snapshot save(){return new Snapshot(move,tick,hp,activeMask,seed,generation,base,strikes);}
    public static AbyssalHorrorFight restore(Snapshot s) {
        var f=new AbyssalHorrorFight();
        if(s.tick<0 || s.tick>=s.move.ticks || !Double.isFinite(s.hp) || s.hp<0 || s.hp>MAX_HP
           || (s.hp==0)!=s.move.recovery() || s.generation<0 || (s.activeMask&~FULL)!=0
           || s.seed < -1 || s.seed>=COUNT || s.base==null) throw new IllegalArgumentException("Invalid encounter");
        boolean dispersed=(s.move==Move.SPLIT&&s.tick>=11)||s.move==Move.ESCAPE||s.move==Move.REBIRTH;
        if(dispersed!=(s.activeMask!=0)||dispersed!=(s.seed>=0)||
           (dispersed&&(s.activeMask&(1<<s.seed))==0) ||
           (s.move==Move.REBIRTH && Integer.bitCount(s.activeMask)!=1))
            throw new IllegalArgumentException("Invalid escape state");
        f.move=s.move;f.tick=s.tick;f.hp=s.hp;f.activeMask=s.activeMask;f.seed=s.seed;
        f.generation=s.generation;f.base=s.base;f.strikes.putAll(s.strikes);
        return f;
    }
    private void begin(Move next) {move=next;tick=0;strikes.clear();}
    public boolean start(Move action) {
        if(action==null||action.recovery()||(move!=Move.IDLE&&move!=Move.SWIM))return false;
        begin(action);return true;
    }
    /** Returns true only on the first lethal hit. Do not dispatch a vanilla death or drops. */
    public boolean hurt(double damage){
        if(!vulnerable()||!Double.isFinite(damage)||damage<=0)return false;
        hp=Math.max(0,hp-damage);
        if(hp>0)return false;
        begin(Move.SPLIT);
        return true;
    }
    public boolean strikeFragment(int id) {
        if(move!=Move.ESCAPE||tick>=41||id<0||id>=COUNT||
           (activeMask&(1<<id))==0||Integer.bitCount(activeMask)<=1)return false;
        activeMask &= ~(1<<id);
        if(id==seed)seed=Integer.numberOfTrailingZeros(activeMask);
        return true;
    }
    private static double clamp(double x) {return Math.min(1,Math.max(0,x));}
    private static double fade(double t,double from,double to) {
        double a=clamp((t-from)/(to-from));return a*a*(3-2*a);
    }
    private Vec flight(int i,double split,double e) {
        double a=i*Math.PI/6+.19,d=.53*split+.47*fade(e,0,80);
        if(i!=seed)d*=1+.55*fade(e,41,80);
        double q=Math.sin(e*Math.PI/80);
        return CENTRE.add(new Vec(144*d*Math.cos(a)+9*q*Math.sin(e*.09+i),
              86*d*Math.sin(a)+8*q*Math.cos(e*.13+i),
              -d*(64*Math.sin(a*3+.65)-29)+16*q).mul(1./16));
    }
    public List<Fragment> fragments() {
        List<Fragment> out=new ArrayList<>(COUNT);
        for(int i=0;i<COUNT;i++){
            if((activeMask&(1<<i))==0)continue;
            double size=switch(move) {
                case SPLIT -> fade(tick,11,17);
                case ESCAPE -> i==seed?1:fade(tick,80,61);
                case REBIRTH -> fade(tick,17,9);
                default -> 0;
            };
            if(size<=0)continue;
            Vec p=move==Move.REBIRTH?CENTRE:flight(i,move==Move.SPLIT?fade(tick,11,32):1,move==Move.ESCAPE?tick:0);
            out.add(new Fragment(i,p,size,move==Move.ESCAPE&&tick<41&&Integer.bitCount(activeMask)>1));
        }
        return List.copyOf(out);
    }
    public void advance(){advance(UnaryOperator.identity());}
    /** Run exactly once after processing this tick. safeBase receives the proposed base offset. */
    public void advance(UnaryOperator<Vec> safeBase){
        if(move==Move.ESCAPE&&tick==79){
            Vec proposed=base.add(flight(seed,1,80).sub(CENTRE));
            base=Objects.requireNonNull(safeBase.apply(proposed));
            activeMask=1<<seed;
            begin(Move.REBIRTH);return;
        }
        ++tick;
        if(move==Move.SPLIT&&tick==11){activeMask=FULL;seed=0;}
        if(tick<move.ticks)return;
        switch(move){
            case SPLIT -> begin(Move.ESCAPE);
            case REBIRTH -> {
                hp=MAX_HP;activeMask=0;seed=-1;generation++;begin(Move.IDLE);
            }
            case SWIM -> begin(Move.SWIM);
            case ESCAPE -> throw new IllegalStateException();
            default -> begin(Move.IDLE);
        }
    }
    private Vec anchor(int i){return AbyssPose.at(move,tick,i);}
    public List<Sphere> hurtboxes(){
        if(!vulnerable())return List.of();
        var out=new ArrayList<Sphere>();
        for(int i=0;i<AbyssPose.count;i++)if(AbyssPose.radii[i]>0)
            out.add(new Sphere(AbyssPose.parts[i],AbyssPose.joints[i],anchor(i),AbyssPose.radii[i]));
        return List.copyOf(out);
    }
    private Attack sweep(int i,double radius,double amount,int pulse) {
        return new Attack(AbyssPose.at(move,Math.max(0,tick-1),i),anchor(i),radius,amount,pulse);
    }
    public List<Attack> attacks() {
        if(move==Move.BITE&&tick>=18&&tick<=24)return List.of(sweep(1,2.48,38,0));
        if(move==Move.LASH){
            if(tick>=16&&tick<=22)return List.of(sweep(6,.97,20,0),sweep(13,.97,20,0));
            if(tick>=30&&tick<=36)return List.of(sweep(7,.97,24,1),sweep(14,.97,24,1));
        }
        if(move==Move.BEAM&&tick>=28&&tick<=51)
            return List.of(new Attack(anchor(2),anchor(3),.51,9,(tick-28)/6));
        return List.of();
    }
    /** Call after eligibility/occlusion checks, at most one damage event per victim per pulse. */
    public double hit(UUID victim,Vec centre,double radius) {
        Objects.requireNonNull(victim);
        for(Attack a:attacks()){
            if(strikes.getOrDefault(victim,-1)==a.pulse||!a.touches(centre,radius))continue;
            strikes.put(victim,a.pulse);return a.damage;
        }
        return 0;
    }
}
