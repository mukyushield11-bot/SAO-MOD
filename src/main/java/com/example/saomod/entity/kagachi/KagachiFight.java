package com.example.saomod.entity.kagachi;

// fix533: Kagachi-01 supplied server logic, unmodified
// except the package (see the entity class for wiring).

import java.util.*;

/** Drive one instance from the logical server, once per tick at 20 Hz. */
public final class KagachiFight {
    public enum Move {
        IDLE(60,0,0), WALK(24,0,0), SWEEP(34,9,1.1), CROSS(30,16,1.65),
        SPIN(40,8,.85), FLURRY(46,6,.36), RUSH(34,14,1.65), LEAP(44,19,2.2);
        public final int ticks,damage;
        public final double knockback;
        Move(int ticks,int damage,double knockback){
            this.ticks=ticks; this.damage=damage; this.knockback=knockback;
        }
        public String clip(){return "animation.kagachi."+name().toLowerCase(Locale.ROOT);}
        public boolean attack(){return this!=IDLE && this!=WALK;}
        public boolean pulse(int t){
            return switch(this){
                case SWEEP -> (t>=9 && t<=13) || (t>=17 && t<=21);
                case CROSS -> t>=12 && t<=14;
                case SPIN -> t>=10 && t<=25;
                case FLURRY -> t>=8 && t<=29 && (t-8)%7==0;
                case RUSH -> t>=10 && t<=19;
                case LEAP -> t==28;
                default -> false;
            };
        }
        /** Horizontal displacement at the start of a given frame. */
        public double forward(int t){
            return switch(this){
                case RUSH -> {double f=unit((t-8)/12.0);yield 9*f*f*(3-2*f);}
                case LEAP -> 6*unit((t-8)/20.0);
                case WALK -> .14*t;
                default -> 0;
            };
        }
        public double height(int t){
            double u=unit((t-8)/20.0);
            return this==LEAP ? 17*u*(1-u) : 0;
        }
    }
    private static double unit(double v){return Math.min(1,Math.max(0,v));}
    public record Pos(double x,double y,double z){
        public static final Pos ZERO=new Pos(0,0,0);
        public Pos{
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))
                throw new IllegalArgumentException("coordinates");
        }
        public Pos minus(Pos p){return new Pos(x-p.x,y-p.y,z-p.z);}
        public Pos plus(Pos p){return new Pos(x+p.x,y+p.y,z+p.z);}
        public double range(){return Math.hypot(x,z);}
        public Pos heading(Pos fallback){
            double d=range();
            return d<1e-6 ? fallback : new Pos(x/d,0,z/d);
        }
    }
    public record Target(UUID id,Pos feet){
        public Target {Objects.requireNonNull(id);Objects.requireNonNull(feet);}
    }
    public record Hit(UUID id,int damage,double knockback,int strike){}
    public record Step(Move move,int tick,Pos facing,Pos requestedDelta,List<Hit> hits){
        public String clip(){return move.clip();}
        public boolean pulse(){return move.pulse(tick);}
    }
    public record Input(Pos feet,boolean grounded,boolean blocked,List<Target> targets){
        public Input {Objects.requireNonNull(feet);targets=List.copyOf(targets);}
    }
    private final Random random;
    private final Map<UUID,Integer> struck=new HashMap<>();
    private Move active=Move.IDLE,previous=Move.IDLE;
    private Pos heading=new Pos(0,0,1);
    private int time,recovery,dashWait,leapWait;
    public KagachiFight(long seed){random=new Random(seed);}

    private static boolean segment(double x,double z,double[] v,int i,double radius){
        double a=x-v[i],b=z-v[i+1],dx=v[i+2]-v[i],dz=v[i+3]-v[i+1];
        double along=unit((a*dx+b*dz)/Math.max(1e-12,dx*dx+dz*dz));
        return Math.hypot(a-along*dx,b-along*dz)<=radius;
    }
    // Evaluate projected blade segments at seven substeps. Each strike uses a separate bit.
    private static int contacts(Move m,int t,double x,double z,double dy){
        if(!m.pulse(t) || dy< -1.6 || dy> (m==Move.LEAP ? 2.1 : 3.1))return 0;
        // The inner edge of the crossing attack includes the space swept by the two pommels.
        if(m==Move.CROSS && t==14 && Math.abs(x)<=1.7 && z>=0 && z<=3.6)return 1;
        if(m==Move.LEAP)return Math.hypot(x,z-5.5)<=6.2?1:0;
        if(m==Move.RUSH && Math.abs(x)<=2.35 && z>=-1.35 && z<=3.8)return 1;
        int mask=0;
        for(int hand=0;hand<2;hand++){
            double[] segments=BladePaths.segments(m,t,hand);
            for(int i=0;i<segments.length;i+=4){
                if(segment(x,z,segments,i,m==Move.FLURRY?1.5:1.16)){
                    int group=switch(m){
                        case SWEEP,SPIN -> hand;
                        case FLURRY -> (t-8)/7;
                        default -> 0;
                    };
                    mask |= 1<<group;
                    break;
                }
            }
        }
        return mask;
    }
    private Move choose(double d,int nearby,double height){
        var bag=new ArrayList<Move>();
        if(d<=7.95)Collections.addAll(bag,Move.CROSS,Move.CROSS);
        if(d>=3 && d<=8.9)Collections.addAll(bag,Move.SWEEP,Move.SWEEP);
        if(d>=5 && d<=8.95)Collections.addAll(bag,Move.FLURRY,Move.FLURRY);
        if(d>=5 && d<=10.5){
            bag.add(Move.SPIN);
            if(nearby>=2)Collections.addAll(bag,Move.SPIN,Move.SPIN,Move.SPIN);
        }
        if(dashWait==0 && d>=4 && d<16.4)Collections.addAll(bag,Move.RUSH,Move.RUSH);
        if(leapWait==0 && height<=2.1 && d>=5.55 && d<=17.45)Collections.addAll(bag,Move.LEAP,Move.LEAP);
        if(bag.isEmpty())return d>3.6?Move.WALK:Move.CROSS;
        if(bag.stream().anyMatch(n->n!=previous))bag.removeIf(n->n==previous);
        return bag.get(random.nextInt(bag.size()));
    }
    /** Optional explicit start for a scripted attack or a test. */
    public boolean start(Move move,Pos direction,boolean grounded){
        if(!grounded || !move.attack() || active.attack() || direction.range()<1e-6 || recovery>0 ||
           (move==Move.RUSH && dashWait>0) || (move==Move.LEAP && leapWait>0))return false;
        active=move;heading=direction.heading(heading);time=0;struck.clear();
        if(active==Move.RUSH)dashWait=84;
        if(active==Move.LEAP)leapWait=104;
        return true;
    }
    private void finish(){
        previous=active;recovery=(active==Move.LEAP?11:5)+random.nextInt(8);
        active=Move.IDLE;time=0;struck.clear();
    }
    /** Provide only live, visible, attackable targets. Apply movement after hits, with collision checks. */
    public Step tick(Input in){
        leapWait=Math.max(0,leapWait-1);dashWait=Math.max(0,dashWait-1);
        boolean inFlight=active==Move.LEAP && time>8 && time<28;
        if(in.blocked || (!in.grounded && !inFlight)){
            if(active.attack())finish();
            else {active=Move.IDLE;time=0;}
            return new Step(Move.IDLE,0,heading,Pos.ZERO,List.of());
        }
        if(!active.attack()){
            double d=Double.POSITIVE_INFINITY, elevation=0;
            int nearby=0;
            for(Target p:in.targets){
                Pos v=p.feet.minus(in.feet);
                if(v.y < -1.6 || v.y>3.1)continue;
                if(v.range()<=10)nearby++;
                if(v.range()<d){d=v.range();elevation=v.y;heading=v.heading(heading);}
            }
            Move m=Move.IDLE;
            if(recovery>0)recovery--;
            else if(Double.isFinite(d))m=choose(d,nearby,elevation);
            if(m.attack())start(m,heading,true);
            else{
                if(m!=active)time=0;
                active=m;
            }
        }
        var hits=new ArrayList<Hit>();
        if(active.pulse(time))for(Target target:in.targets){
            Pos v=target.feet.minus(in.feet);
            double side=v.x*heading.z-v.z*heading.x,front=v.x*heading.x+v.z*heading.z;
            int bits=contacts(active,time,side,front,v.y);
            int prior=struck.getOrDefault(target.id,0);
            int fresh=bits&~prior;
            if(fresh!=0){
                struck.put(target.id,prior|bits);
                for(int i=0;i<4;i++)if((fresh&(1<<i))!=0)
                    hits.add(new Hit(target.id,active.damage,active.knockback,i+1));
            }
        }
        double advance=active.forward(time+1)-active.forward(time);
        Pos delta=new Pos(heading.x*advance,active.height(time+1)-active.height(time),heading.z*advance);
        var out=new Step(active,time,heading,delta,List.copyOf(hits));
        if(++time>=active.ticks){
            if(active.attack())finish();
            else time=0;
        }
        return out;
    }
}
