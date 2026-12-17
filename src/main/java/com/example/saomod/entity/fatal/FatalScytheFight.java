package com.example.saomod.entity.fatal;

// fix534: FatalScythe-01 supplied server logic, unmodified
// except the package (see FatalScytheEntity for wiring).

import java.util.*;

/** One controller per boss. Run it once per server tick (20 Hz). Units are blocks and HP. */
public final class FatalScytheFight {
    public static final double DEFAULT_HP=1800, RADIUS=14, HALF_HEIGHT=8, INTERRUPT_FRACTION=.10;
    public static final int CHARGE_START=12, EXECUTE=72, RECAST=400;
    public enum Move {
        IDLE(64,0,0), WALK(40,0,0), SWEEP(50,19,1.55), REAP(58,13,.72),
        SPIN(56,23,2.1), CHOP(48,28,1.85), DOOM(100,0,0), STAGGER(36,0,0);
        public final int length,damage;
        public final double knockback;
        Move(int length,int damage,double knockback){
            this.length=length; this.damage=damage; this.knockback=knockback;
        }
        public String clip(){return "animation.fatal_scythe."+name().toLowerCase(Locale.ROOT);}
        public boolean neutral(){return this==IDLE||this==WALK;}
        /** 0 = no hit, 1 and 2 are separate swings of one cast. */
        public int strike(int t){
            return switch(this){
                case SWEEP -> t>=15&&t<=26?1:0;
                case REAP -> t>=13&&t<=21?1:t>=26&&t<=34?2:0;
                case SPIN -> t>=15&&t<=39?1:0;
                case CHOP -> t>=23&&t<=25?1:0;
                case DOOM -> t==EXECUTE?1:0;
                default -> 0;
            };
        }
    }
    public enum Cue {NONE, THREE, TWO, ONE, EXECUTION, INTERRUPTED}
    public record Pos(double x,double y,double z){
        public static final Pos ZERO=new Pos(0,0,0);
        public Pos{
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))
                throw new IllegalArgumentException("Coordinates must be finite.");
        }
        public double range(){return Math.hypot(x,z);}
        public Pos minus(Pos p){return new Pos(x-p.x,y-p.y,z-p.z);}
        public Pos heading(Pos fallback){
            double d=range();
            return d<1e-6?fallback:new Pos(x/d,0,z/d);
        }
    }
    public record Target(UUID id,Pos feet){
        public Target {Objects.requireNonNull(id);Objects.requireNonNull(feet);}
    }
    /** damageTaken = actual damage received since the preceding tick, after mitigation. */
    public record Input(Pos feet,double damageTaken,List<Target> targets){
        public Input{
            Objects.requireNonNull(feet);targets=List.copyOf(targets);
            if(!Double.isFinite(damageTaken)||damageTaken<0)throw new IllegalArgumentException("damageTaken");
        }
    }
    /** execute=true is a scripted defeat request. No additional normal damage applies. */
    public record Hit(UUID id,int damage,double knockback,int strike,boolean execute){}
    public record Step(Move move,int tick,Pos facing,Pos requestedDelta,Pos origin,Cue cue,
                       int countdown,double breakDamage,double requiredDamage,List<Hit> hits){
        public String clip(){return move.clip();}
        public boolean charging(){return move==Move.DOOM && tick>=CHARGE_START && tick<EXECUTE;}
    }

    private final Random rng;
    private final double needed;
    private final Set<UUID> hitIds=new HashSet<>();
    private Move active=Move.IDLE,previous=Move.IDLE;
    private int time,recovery,doomWait,combatTime,lastStrike;
    private double meter;
    private Pos facing=new Pos(0,0,1),anchor=Pos.ZERO;
    public FatalScytheFight(long seed){this(seed,DEFAULT_HP);}
    public FatalScytheFight(long seed,double maxHp){
        if(!Double.isFinite(maxHp)||maxHp<=0)throw new IllegalArgumentException("maxHp");
        rng=new Random(seed);needed=maxHp*INTERRUPT_FRACTION;
    }
    public static boolean inZone(Pos origin,Pos feet){
        Pos p=feet.minus(origin);
        return p.range()<=RADIUS && Math.abs(p.y)<=HALF_HEIGHT;
    }
    private static boolean near(double x,double z,double[] a,int i,double width){
        double u=x-a[i],v=z-a[i+1],dx=a[i+2]-a[i],dz=a[i+3]-a[i+1];
        double k=Math.max(0,Math.min(1,(dx*u+dz*v)/Math.max(1e-10,dx*dx+dz*dz)));
        return Math.hypot(u-k*dx,v-k*dz)<=width;
    }
    private static boolean inSwing(Move move,int time,Pos v,Pos heading,double[] path){
        if(v.y< -2.5||v.y>4)return false;
        double x=v.x*heading.z-v.z*heading.x,z=v.x*heading.x+v.z*heading.z;
        if(move==Move.CHOP && time>=24 && Math.hypot(x-1.25,z-8.125)<=4.2)return true;
        // The shaft covers the inside of the sweep. The curved edge is sampled in five sections.
        for(int j=0;j<path.length;j+=14){
            for(int i=0;i<12;i+=2)if(near(x,z,path,j+i,i==0?1.45:1.22))return true;
        }
        // Short-range shock at the pivot prevents a blind spot under the robe.
        if(v.range()<=2.5)return move==Move.SPIN || (z>=0 && (move!=Move.CHOP || time==24));
        return false;
    }
    private Move choose(double distance,int crowd){
        if(combatTime>=180 && distance<=RADIUS && doomWait==0)return Move.DOOM;
        if(distance>10.1)return Move.WALK;
        var choices=new ArrayList<Move>(List.of(Move.SWEEP,Move.SWEEP,Move.REAP,Move.SPIN));
        if(distance<9.7)choices.add(Move.CHOP);
        if(crowd>1)Collections.addAll(choices,Move.SPIN,Move.SPIN,Move.SPIN);
        choices.removeIf(m->m==previous);
        return choices.get(rng.nextInt(choices.size()));
    }
    /** Start a scripted cast between attacks. DOOM is anchored to the supplied feet position. */
    public boolean start(Move move,Pos feet,Pos direction){
        Objects.requireNonNull(feet);Objects.requireNonNull(direction);Objects.requireNonNull(move);
        if(!active.neutral()||recovery>0||move.neutral()||move==Move.STAGGER||
            (move==Move.DOOM && doomWait>0))return false;
        active=move;time=0;meter=0;lastStrike=0;hitIds.clear();
        facing=direction.heading(facing);anchor=feet;
        if(move==Move.DOOM)doomWait=RECAST;
        return true;
    }
    /**
     * Supply only living attackable enemies. Host owns movement, actual health, line of sight,
     * death and synchronization. Do not call after boss death.
     */
    public Step tick(Input in){
        if(doomWait>0)doomWait--;
        if(!in.targets.isEmpty())combatTime++;
        else if(active.neutral())combatTime=0;
        if(active.neutral()){
            double closest=Double.POSITIVE_INFINITY;int count=0;
            for(Target p:in.targets){
                Pos v=p.feet.minus(in.feet);
                if(Math.abs(v.y)>HALF_HEIGHT)continue;
                if(v.range()<10.2)count++;
                if(v.range()<closest){closest=v.range();facing=v.heading(facing);}
            }
            Move next=Move.IDLE;
            if(recovery>0)recovery--;
            else if(Double.isFinite(closest))next=choose(closest,count);
            if(next.neutral()){
                if(next!=active)time=0;
                active=next;
            } else start(next,in.feet,facing);
        }

        Cue cue=Cue.NONE;
        int countdown=-1;
        if(active==Move.DOOM){
            // Input reports the interval AFTER the previously returned frame. The 60th
            // interval is accepted just before the execution test at tick 72.
            if(time>CHARGE_START && time<=EXECUTE){
                meter+=in.damageTaken;
                if(meter+1e-8>=needed){
                    cue=Cue.INTERRUPTED;active=Move.STAGGER;time=0;hitIds.clear();
                }
            }
            if(active==Move.DOOM){
                if(time>=CHARGE_START && time<80)countdown=Math.max(0,3-(time-CHARGE_START)/20);
                cue=switch(time){
                    case CHARGE_START -> Cue.THREE;
                    case 32 -> Cue.TWO;
                    case 52 -> Cue.ONE;
                    case EXECUTE -> Cue.EXECUTION;
                    default -> Cue.NONE;
                };
            }
        }
        List<Hit> hits=new ArrayList<>();
        int strike=active.strike(time);
        if(strike!=0){
            if(strike!=lastStrike){hitIds.clear();lastStrike=strike;}
            boolean kill=active==Move.DOOM;
            double[] path=ScythePaths.samples(active,time);
            for(Target target:in.targets){
                boolean inside=kill ? inZone(anchor,target.feet)
                    :inSwing(active,time,target.feet.minus(in.feet),facing,path);
                if(inside && hitIds.add(target.id))
                    hits.add(new Hit(target.id,active.damage,active.knockback,strike,kill));
            }
        }
        Pos move=active==Move.WALK?new Pos(facing.x*.2,0,facing.z*.2):Pos.ZERO;
        Step out=new Step(active,time,facing,move,active==Move.DOOM?anchor:in.feet,
            cue,countdown,meter,needed,List.copyOf(hits));
        if(++time>=active.length){
            time=0;
            if(!active.neutral()){
                previous=active;
                recovery=active==Move.STAGGER?0:8+rng.nextInt(10);
                active=Move.IDLE;meter=0;hitIds.clear();lastStrike=0;
            }
        }
        return out;
    }
}
