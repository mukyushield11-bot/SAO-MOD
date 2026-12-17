package com.example.saomod.entity.gleameyes;

// fix533: GleamEyes-01 supplied server logic, unmodified
// except the package (see the entity class for wiring).

import java.util.*;

/** One instance per boss. The host supplies collision-filtered targets and applies returned hits. */
public final class GleamEyesFight {
    public enum Move {
        IDLE(64,0,0), WALK(32,0,0), SWEEP(44,12,1.2), FEINT(42,9,1.5),
        CLEAVE(46,15,1.0), DELAYED(58,17,1.4), PUNCH(32,8,1.6),
        BREATH(74,11,.55), MIASMA(72,6,.35);
        public final int ticks, damage;
        public final double knockback;
        Move(int ticks,int damage,double knockback){
            this.ticks=ticks; this.damage=damage; this.knockback=knockback;
        }
        public String clip(){return "animation.gleam_eyes."+name().toLowerCase(Locale.ROOT);}
        public boolean attack(){return this!=IDLE && this!=WALK;}
        public boolean pulse(int t){
            return switch(this){
                case SWEEP -> t>=15 && t<=23 && (t-15)%2==0;
                case FEINT -> t==18;
                case PUNCH -> t==13;
                case CLEAVE -> t==23;
                case DELAYED -> t==35;
                case BREATH -> t>=24 && t<=52 && t%4==0;
                case MIASMA -> t>=24 && t<=60 && t%3==0;
                default -> false;
            };
        }
    }
    public record Pos(double x,double y,double z){
        public static final Pos ZERO=new Pos(0,0,0);
        public Pos{
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))
                throw new IllegalArgumentException("coordinates");
        }
        public Pos minus(Pos p){return new Pos(x-p.x,y-p.y,z-p.z);}
        public double range(){return Math.hypot(x,z);}
        public Pos heading(Pos fallback){
            double d=range();
            return d<1e-6 ? fallback : new Pos(x/d,0,z/d);
        }
    }
    public record Target(UUID id,Pos feet){
        public Target {Objects.requireNonNull(id); Objects.requireNonNull(feet);}
    }
    public record Hit(UUID id,int damage,double knockback,int miasmaTicks){}
    public record Step(Move move,int tick,Pos facing,Pos walkDirection,List<Hit> hits){
        public String clip(){return move.clip();}
        public boolean pulse(){return move.pulse(tick);}
    }
    private final Random random;
    private final Set<UUID> struck=new HashSet<>();
    private Move active=Move.IDLE, previous=Move.IDLE;
    private Pos heading=new Pos(0,0,1);
    private int time,recovery,breathWait,mistWait;
    private boolean follow;
    public GleamEyesFight(long seed){random=new Random(seed);}

    // Angles from the blade-tip arc at the five sampled keyframes, in front-view coordinates.
    private static final int[] ARC={53,22,-10,-45,-79};
    public static double breathAngle(int tick){
        double u=Math.max(0,Math.min(1,(tick-21)/34.0));
        return Math.toRadians(-32+64*u*u*(3-2*u));
    }
    public static double mistRadius(int tick){
        return (12+114*Math.max(0,Math.min(1,(tick-21)/39.0)))/16;
    }
    /** Floor projection, in blocks. Positive side is screen right when looking at the boss. */
    public static boolean reaches(Move move,int tick,double side,double front,double dy){
        if(!move.pulse(tick) || dy < -1.8 || dy > (move==Move.MIASMA ? 1.5 : 3.5))return false;
        double d=Math.hypot(side,front);
        return switch(move){
            case SWEEP -> {
                double a=Math.toRadians(ARC[(tick-15)/2]);
                yield d<=10.35 && side*Math.sin(a)+front*Math.cos(a)>=d*Math.cos(Math.toRadians(22));
            }
            case PUNCH,FEINT -> front>=0 && d<=4.1 && Math.abs(side)<=1.45;
            case CLEAVE,DELAYED -> front>=0 && front<=9.75 && Math.abs(side)<=1.45;
            case BREATH -> {
                double a=breathAngle(tick);
                double along=front*Math.cos(a)-side*Math.sin(a);
                yield along>=0 && d<=13.125 && Math.abs(side*Math.cos(a)+front*Math.sin(a))<=1.1+.075*along;
            }
            case MIASMA -> Math.abs(d-mistRadius(tick))<=.86;
            default -> false;
        };
    }
    private Move select(double d,int nearby,double height){
        if(follow && d<=4.1)return Move.PUNCH;
        var bag=new ArrayList<Move>();
        if(d<=10.35)Collections.addAll(bag,Move.SWEEP,Move.SWEEP,Move.SWEEP);
        if(d<=9.75)Collections.addAll(bag,Move.CLEAVE,Move.DELAYED);
        if(d<=4.1)Collections.addAll(bag,Move.FEINT,Move.FEINT,Move.PUNCH);
        if(breathWait==0 && d<=13.125)bag.add(Move.BREATH);
        if(mistWait==0 && d<=8.7 && d>=mistRadius(24)-.86 && height<=1.5){
            bag.add(Move.MIASMA);
            if(nearby>=2)Collections.addAll(bag,Move.MIASMA,Move.MIASMA);
        }
        if(bag.isEmpty())return Move.WALK;
        if(bag.stream().anyMatch(m->m!=previous))bag.removeIf(m->m==previous);
        return bag.get(random.nextInt(bag.size()));
    }
    /** Optional scripted cast. Call before tick. Normal AI respects the same lock and cooldowns. */
    public boolean start(Move move,Pos direction,boolean grounded){
        if(!move.attack() || !grounded || direction.range()<1e-6 || active.attack() || recovery>0 ||
            (move==Move.BREATH && breathWait>0) || (move==Move.MIASMA && mistWait>0))return false;
        heading=direction.heading(heading);
        active=move; time=0; struck.clear(); follow=false;
        if(move==Move.BREATH)breathWait=154;
        if(move==Move.MIASMA)mistWait=180;
        return true;
    }
    /** Call once per server tick with live, visible, attackable opponents only. */
    public Step tick(Pos feet,boolean grounded,List<Target> targets){
        breathWait=Math.max(0,breathWait-1);
        mistWait=Math.max(0,mistWait-1);
        if(!grounded){
            if(active.attack())recovery=10;
            active=Move.IDLE; follow=false; time=0; struck.clear();
            return new Step(active,0,heading,Pos.ZERO,List.of());
        }
        if(!active.attack()){
            int nearby=0;
            double closest=Double.POSITIVE_INFINITY,height=0;
            for(Target p:targets){
                Pos delta=p.feet.minus(feet);
                if(delta.y < -1.8 || delta.y > 3.5)continue;
                double d=delta.range();
                if(d<8)nearby++;
                if(d<closest){closest=d;height=delta.y;heading=delta.heading(heading);}
            }
            Move choice=Move.IDLE;
            if(recovery>0)recovery--;
            else if(Double.isFinite(closest))choice=select(closest,nearby,height);
            if(choice.attack())start(choice,heading,true);
            else{
                if(choice!=active)time=0;
                active=choice;
                if(recovery==0 && (!Double.isFinite(closest) || choice==Move.WALK))follow=false;
            }
        }
        List<Hit> hits=new ArrayList<>();
        if(active.pulse(time)){
            for(Target p:targets){
                Pos delta=p.feet.minus(feet);
                double side=delta.x*heading.z-delta.z*heading.x;
                double front=delta.x*heading.x+delta.z*heading.z;
                if(reaches(active,time,side,front,delta.y) && struck.add(p.id))
                    hits.add(new Hit(p.id,active.damage,active.knockback,active==Move.MIASMA ? 60 : 0));
            }
        }
        Step step=new Step(active,time,heading,active==Move.WALK ? heading : Pos.ZERO,List.copyOf(hits));
        if(++time>=active.ticks){
            time=0;
            if(active.attack()){
                previous=active;
                follow=(active==Move.SWEEP || active==Move.CLEAVE) && random.nextDouble()<.4;
                recovery=follow ? 3 : 8+random.nextInt(14);
                active=Move.IDLE;
            }
        }
        return step;
    }
}
