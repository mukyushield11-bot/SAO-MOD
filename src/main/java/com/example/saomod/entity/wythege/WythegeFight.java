package com.example.saomod.entity.wythege;

import java.util.*;

/** Per-boss, server authoritative simulation. Call tick once per game tick. */
public final class WythegeFight {
    public static final int BARS=6, BAR_HP=500, MAX_HP=BAR_HP*BARS;
    public static final double WEAKNESS=1.5;
    public enum Weapon {
        RAPIER, LANCE, OTHER;
        public static Weapon fromCategory(String category) {
            if ("RAPIER".equals(category)) return RAPIER;
            if ("LANCE".equals(category)) return LANCE;
            return OTHER;
        }
        public double multiplier() { return this==OTHER ? 1.0 : WEAKNESS; }
    }
    public enum Move {
        IDLE(84), WALK(40), INFLOW(84,26,57), WAVE(68,28,54),
        CHARGE(56,17,36), TAIL(60,21,35), SURGE(76,32,63), STAGGER(32), DEFEAT(74);
        public final int duration, first, last;
        Move(int n){this(n,-1,-1);}
        Move(int n,int a,int b){duration=n;first=a;last=b;}
        public String clip(){return "animation.wythege."+name().toLowerCase(Locale.ROOT);}
        public boolean active(int frame){return first>=0 && frame>=first && frame<=last;}
    }
    public enum Point {MOUTH,CHEST,TAIL_MID,FIN_BASE,FIN_END,FIN_TOP,FIN_BOTTOM,ROOT}
    public record Vec(double x,double y,double z){
        public Vec {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("position");
        }
        public double horizontal(Vec q){return Math.hypot(x-q.x,z-q.z);}
        public Vec to(Vec q,double f){return new Vec(x+(q.x-x)*f,y+(q.y-y)*f,z+(q.z-z)*f);}
        public Vec lift(double h){return new Vec(x,y+h,z);}
        double distance(Vec q){return Math.hypot(horizontal(q),y-q.y);}
    }
    /** Minecraft yaw in degrees, zero towards +Z. */
    public record Pose(Vec base,double yaw){
        public Vec world(Vec p){
            double s=Math.sin(Math.toRadians(yaw)),c=Math.cos(Math.toRadians(yaw));
            return new Vec(base.x+c*p.x-s*p.z,base.y+p.y,base.z+s*p.x+c*p.z);
        }
    }
    public record Target(UUID id,Vec feet){
        public Target {Objects.requireNonNull(id);Objects.requireNonNull(feet);}
    }
    public record Impact(UUID target,Move move,int frame,int damage){}
    public record State(double hp,int clock,Move move,int frame,Pose pose){
        public Vec point(Point p){return pose.world(WythegePose.point(move,frame,p));}
        public boolean dead(){return hp==0;}
        public double bar(int index){return progress(hp,index);}
        public Vec beamEnd(){
            return pose.world(new Vec(Math.sin((frame-26)*Math.PI/16)*57/16.,.125,298/16.));
        }
        public Vec beam(double fraction){
            if(!(fraction>=0&&fraction<=1))throw new IllegalArgumentException("fraction");
            return point(Point.MOUTH).to(beamEnd(),fraction).lift(69*fraction*(1-fraction)/16.);
        }
        public Vec waveCenter(){return pose.world(new Vec(0,0,42/16.));}
        public double waveRadius(){return move==Move.WAVE&&move.active(frame)?1+6*(frame-28)/16.:0;}
        public Vec jet(int index){return pose.world(JETS.get(index));}
    }
    public record Update(State state,List<Impact> impacts){}
    private static final List<Vec> JETS=List.of(new Vec(-6,0,6),new Vec(6,0,6),new Vec(-3,0,10),new Vec(3,0,10));
    private static final Move[] ROTATION={Move.INFLOW,Move.WAVE,Move.TAIL,Move.SURGE,Move.CHARGE};
    private final Map<UUID,Integer> nextHit=new HashMap<>();
    private int clock=-1,frame=-1,choice;
    private double hp=MAX_HP;
    private Move move=Move.IDLE;
    private Pose fixed;
    private boolean walking;
    public double hp(){return hp;}
    public int remaining(){return (int)Math.ceil(hp/BAR_HP);}
    public void walking(boolean flag){walking=flag;}
    /** Bottom bar = 0. Progress in [0,1], including partially filled bars. */
    public static double progress(double hp,int index){
        Objects.checkIndex(index,BARS);
        return Math.min(1,Math.max(0,hp/BAR_HP-index));
    }
    public double hurt(Weapon weapon,double raw){
        if(hp<=0||!(raw>0)||!Double.isFinite(raw))return 0;
        int before=remaining();
        double applied=Math.min(hp,raw*Objects.requireNonNull(weapon).multiplier());
        hp-=applied;
        if(hp==0)begin(Move.DEFEAT);
        else if(remaining()<before)begin(Move.STAGGER);
        return applied;
    }
    private void begin(Move next){
        move=next;frame=-1;fixed=null;nextHit.clear();
    }
    private static double segment(Vec p,Vec a,Vec b){
        double x=b.x-a.x,y=b.y-a.y,z=b.z-a.z;
        double f=((p.x-a.x)*x+(p.y-a.y)*y+(p.z-a.z)*z)/Math.max(.000001,x*x+y*y+z*z);
        return p.distance(a.to(b,Math.max(0,Math.min(1,f))));
    }
    private int damage(State s,Vec feet){
        Vec center=feet.lift(.9);
        switch(move){
            case INFLOW -> {
                Vec b=s.beamEnd();
                if(feet.horizontal(b)<=1.9&&Math.abs(feet.y-b.y)<=1.8)return 9;
                Vec a=s.point(Point.MOUTH);
                for(int j=1;j<=16;j++){
                    Vec q=s.beam(j/16.);
                    if(segment(center,a,q)<=1.15)return 9;
                    a=q;
                }
            }
            case WAVE -> {
                if(Math.abs(feet.y-s.waveCenter().y)<1.2&&Math.abs(feet.horizontal(s.waveCenter())-s.waveRadius())<=.85)return 13;
            }
            case TAIL -> {
                Vec mid=s.point(Point.TAIL_MID),a=s.point(Point.FIN_BASE),b=s.point(Point.FIN_END);
                if(segment(center,mid,a)<=1.45||segment(center,a,b)<=1.65||
                    segment(center,s.point(Point.FIN_TOP),s.point(Point.FIN_BOTTOM))<=1.35||
                    segment(center,a,s.point(Point.FIN_BOTTOM))<=1.25)return 16;
            }
            case CHARGE -> {
                Vec b=s.point(Point.CHEST);
                if(feet.horizontal(b)<2.7&&feet.y>=s.pose.base.y-1&&feet.y<=b.y+1)return 18;
            }
            case SURGE -> {
                Vec q=s.jet((frame-32)/8);
                if(feet.horizontal(q)<=1.5&&feet.y>=q.y-1&&feet.y<=q.y+9.875)return 12;
            }
            default -> { }
        }
        return 0;
    }
    /** Pose is the current entity origin. A charge includes root motion, so don't move the model twice. */
    public Update tick(Pose pose,List<Target> targets){
        Objects.requireNonNull(pose);Objects.requireNonNull(targets);clock++;
        if(frame+1>=move.duration&&move!=Move.DEFEAT){
            if(move==Move.IDLE||move==Move.WALK)begin(ROTATION[choice++%ROTATION.length]);
            else begin(walking?Move.WALK:Move.IDLE);
        }
        frame=Math.min(frame+1,move.duration);
        if(fixed==null||move==Move.IDLE||move==Move.WALK)fixed=pose;
        State state=new State(hp,clock,move,frame,fixed);
        var hits=new ArrayList<Impact>();
        if(move.active(frame))for(Target target:targets){
            if(nextHit.getOrDefault(target.id,0)>clock)continue;
            int amount=damage(state,target.feet);
            if(amount>0){
                hits.add(new Impact(target.id,move,frame,amount));
                nextHit.put(target.id,clock+(move==Move.INFLOW?8:move.duration));
            }
        }
        return new Update(state,List.copyOf(hits));
    }
}
