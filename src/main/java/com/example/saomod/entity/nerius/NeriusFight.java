package com.example.saomod.entity.nerius;

import java.util.*;

/** One instance per encounter. Call on the server thread at 20 Hz. */
public final class NeriusFight {
    public static final int MAX_HP = 2000;
    public static final int NORMAL_GAP = 200, ENRAGED_GAP = 150;
    public static final double RADIUS = 12, POOL_RADIUS = 43.0/16;
    public enum Move {
        IDLE(76), WALK(52), BLOOM(96,30,85), SLAM(62,29,34), SWEEP(58,20,31),
        RAIN(90,43,80), MIST(74,25,54), STAGGER(34), DEFEAT(76);
        public final int duration, first, last;
        Move(int n){this(n,-1,-1);}
        Move(int n,int a,int b){duration=n;first=a;last=b;}
        public String clip(){return "animation.nerius."+name().toLowerCase(Locale.ROOT);}
        public boolean active(int frame){return first>=0 && frame>=first && frame<=last;}
    }
    // Keep the first 16 anchor names and indices compatible with the previous rig.
    public enum Point {
        HEAD, CHEST, MOUTH, WAIST, RIGHT_HAND, RIGHT_TALON, RIGHT_SHOULDER,
        LEFT_HAND, LEFT_TALON, LEFT_SHOULDER, FLOWER_1, FLOWER_2, FLOWER_3, FLOWER_4, FLOWER_5, FLOWER_6, UPPER_VENT, LOWER_VENT
    }
    public record Vec(double x,double y,double z){
        public Vec {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("position");
        }
        public double horizontal(Vec q){return Math.hypot(x-q.x,z-q.z);}
    }
    /** Minecraft yaw in degrees, zero towards +Z. The boss's left is local +X. */
    public record Pose(Vec base,double yaw){
        public Vec world(Vec p){
            double s=Math.sin(Math.toRadians(yaw)),c=Math.cos(Math.toRadians(yaw));
            return new Vec(base.x+c*p.x-s*p.z,base.y+p.y,base.z+s*p.x+c*p.z);
        }
    }
    public record Target(UUID id,Vec feet){
        public Target {Objects.requireNonNull(id);Objects.requireNonNull(feet);}
    }
    public record Impact(UUID target,Move move,int frame,int damage,int poisonTicks){}
    public record State(int hp,int clock,Move move,int frame,Pose pose){
        public boolean enraged(){return hp>0&&hp<=MAX_HP/2;}
        public boolean dead(){return hp==0;}
        public Vec point(Point p){return pose.world(NeriusPose.point(move,frame,p));}
        public List<Vec> vents(){return List.of(point(Point.UPPER_VENT),point(Point.MOUTH),point(Point.LOWER_VENT));}
        public double radius(){return move==Move.BLOOM?bloomRadius(frame):0;}
        public List<Vec> pools(){return SITES.stream().map(pose::world).toList();}
    }
    public record Update(State state,List<Impact> impacts){}
    private static final List<Vec> SITES=List.of(
        new Vec(-7,0,4),new Vec(-3,0,8),new Vec(3,0,8),
        new Vec(7,0,4),new Vec(6,0,-4),new Vec(-6,0,-4));
    private static final Move[] ROTATION={Move.SLAM,Move.RAIN,Move.SWEEP,Move.MIST};
    private int hp=MAX_HP,clock=-1,frame=-1,lastBloom=-NORMAL_GAP,choice,enragedChoice;
    private Move move=Move.IDLE;
    private final Map<UUID,Integer> nextHit=new HashMap<>();
    private Pose fixed;
    private boolean walking;
    public int hp(){return hp;}
    public void walking(boolean flag){walking=flag;}
    private int due(){return lastBloom+(hp<=MAX_HP/2?ENRAGED_GAP:NORMAL_GAP);}
    private void start(Move action){
        move=action;frame=0;nextHit.clear();fixed=null;
        if(action==Move.BLOOM)lastBloom=clock;
    }
    public void hurt(int damage){
        if(hp<=0||damage<=0)return;
        hp=Math.max(0,hp-damage);
        if(hp==0){start(Move.DEFEAT);frame=-1;}
        else if(damage>=MAX_HP/8&&move!=Move.BLOOM&&move!=Move.STAGGER){
            start(Move.STAGGER);frame=-1;
        }
    }
    public static double bloomRadius(int t){
        if(!Move.BLOOM.active(t))return 0;
        return RADIUS*Math.min(1,(t-29)/16.0);
    }
    private void advance(){
        clock++;frame++;
        if(hp==0){frame=Math.min(frame,Move.DEFEAT.duration);return;}
        // The opening cast and subsequent deadlines take priority over other actions.
        if(clock>=due()){start(Move.BLOOM);return;}
        if(hp<=MAX_HP/2 && (move==Move.SLAM||move==Move.SWEEP) && frame>move.last)frame++;
        if(frame>=move.duration){
            if(move==Move.WALK||move==Move.IDLE){frame=0;}
            else start(walking?Move.WALK:Move.IDLE);
        }
        if(move==Move.IDLE||move==Move.WALK){
            if(hp<=MAX_HP/2){
                Move quick=(enragedChoice%2==0)?Move.SLAM:Move.SWEEP;
                if(due()-clock>=quick.last+(quick.duration-quick.last+1)/2){
                    start(quick);enragedChoice++;return;
                }
            }
            Move next=ROTATION[choice%ROTATION.length];
            if(due()-clock>=next.duration){
                start(next);choice=(choice+1)%ROTATION.length;
            }else if(walking!=(move==Move.WALK))start(walking?Move.WALK:Move.IDLE);
        }
    }
    private static double segment(Vec a,Vec b,Vec p){
        double x=b.x-a.x,z=b.z-a.z;
        double t=Math.max(0,Math.min(1,((p.x-a.x)*x+(p.z-a.z)*z)/Math.max(1e-9,x*x+z*z)));
        return Math.hypot(a.x+t*x-p.x,a.z+t*z-p.z);
    }
    private static boolean inside(State s, Vec p){
        Vec origin=s.pose.base;
        if(p.y<origin.y-2||p.y>origin.y+4.5)return false;
        return switch(s.move){
            case BLOOM -> p.horizontal(origin)<=s.radius();
            case RAIN -> SITES.stream().anyMatch(q->p.horizontal(s.pose.world(q))<=POOL_RADIUS);
            case MIST -> {
                Vec f=s.pose.world(new Vec(0,0,1));
                double d=p.horizontal(origin);
                yield d<=13 && ((p.x-origin.x)*(f.x-origin.x)+(p.z-origin.z)*(f.z-origin.z))>=Math.cos(.58)*d;
            }
            case SLAM -> {
                Vec a=s.pose.world(NeriusPose.point(Move.SLAM,29,Point.RIGHT_HAND));
                Vec b=s.pose.world(NeriusPose.point(Move.SLAM,29,Point.LEFT_HAND));
                Vec mid=s.pose.world(new Vec(0,0,1.125));
                double dx=mid.x-origin.x,dz=mid.z-origin.z;
                yield p.horizontal(new Vec(a.x+dx,0,a.z+dz))<=4.25||p.horizontal(new Vec(b.x+dx,0,b.z+dz))<=4.25;
            }
            case SWEEP -> {
                Vec prev=s.pose.world(NeriusPose.point(s.move,s.frame-1,Point.RIGHT_TALON)),tip=s.point(Point.RIGHT_TALON);
                yield segment(prev,tip,p)<=1.85||segment(s.point(Point.RIGHT_SHOULDER),tip,p)<=1.55;
            }
            default -> false;
        };
    }
    /** Pass eligible players. The host is responsible for terrain/line-of-sight filtering. */
    public Update tick(Pose pose,Collection<Target> players){
        Objects.requireNonNull(pose);Objects.requireNonNull(players);
        advance();
        if(fixed==null||move==Move.IDLE||move==Move.WALK)fixed=pose;
        State s=new State(hp,clock,move,frame,fixed);
        if(!move.active(frame))return new Update(s,List.of());
        boolean toxic=move==Move.BLOOM||move==Move.RAIN||move==Move.MIST;
        ArrayList<Impact> hits=new ArrayList<>();
        for(Target t:players){
            if(clock<nextHit.getOrDefault(t.id,0)||!inside(s,t.feet))continue;
            hits.add(new Impact(t.id,move,frame,toxic?0:move==Move.SLAM?18:14,toxic?60:0));
            nextHit.put(t.id,clock+(toxic?10:move.duration));
        }
        return new Update(s,List.copyOf(hits));
    }
}
