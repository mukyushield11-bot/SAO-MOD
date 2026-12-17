package com.example.saomod.entity.nicholas;

import java.util.*;

/** One instance per Nicholas on the logical server. Distances in blocks. Local +Z faces the target.
 * Tick order: select an action, resolve incoming hits, then tick once per server tick.
 * Damage and navigation are applied by the entity adapter, not by this class.
 */
public final class WinterNicholasFight {
    public enum Part { RIGHT, LEFT, ARM, LEG, BODY, HEAD, ICE, WIND }
    public enum Move {
        IDLE(68), WALK(40), RIGHT(44), LEFT(44), COMBO(62), SLAM(60), STOMP(52), BLIZZARD(90), STAGGER(48);
        public final int ticks;
        Move(int length) { ticks=length; }
        public String clip() { return "animation.winter_nicholas."+name().toLowerCase(Locale.ROOT); }
    }
    public record Vec(double x,double y,double z) {
        public Vec {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)) throw new IllegalArgumentException();
        }
        public double range() {return Math.hypot(x,z);}
        public Vec minus(Vec a) {return new Vec(x-a.x,y-a.y,z-a.z);}
        public Vec plus(Vec a) {return new Vec(x+a.x,y+a.y,z+a.z);}
        public Vec times(double u) {return new Vec(x*u,y*u,z*u);}
        public double dot(Vec p) {return x*p.x+y*p.y+z*p.z;}
        public Vec mix(Vec p,double u) {return plus(p.minus(this).times(u));}
        public static Vec local(Vec relative,double yawDegrees) {
            double r=Math.toRadians(yawDegrees),c=Math.cos(r),s=Math.sin(r);
            return new Vec(relative.x*c+relative.z*s,relative.y,-relative.x*s+relative.z*c);
        }
    }
    public record Target(UUID id,Vec feet,double radius,double height) {
        public Target {
            Objects.requireNonNull(id);Objects.requireNonNull(feet);
            if(!(radius>0&&height>0&&Double.isFinite(radius+height)))throw new IllegalArgumentException();
        }
    }
    public record Ball(Part part,String bone,Vec centre,double radius){}
    public record Hit(UUID victim,Move attack,Part source,double damage,int slowTicks){}
    public record Frame(Move move,int age,boolean interruptible,double waveRadius,List<Hit> hits){}
    public record Incoming(double damage,boolean interrupted){}
    public static final double BREAK_LIMIT=180.0, STORM_RANGE=8.0;
    private final Set<UUID> first=new HashSet<>(),second=new HashSet<>();
    private Move move=Move.IDLE;
    private int age,round;
    private double pressure;
    public Move current(){return move;}
    public int time(){return age;}
    public double pressure(){return pressure;}
    public boolean interruptible(){return move==Move.BLIZZARD&&age>=15&&age<=44;}
    /** For a new spawn only. Supply the local snow condition, not global rain alone. */
    public static boolean canSpawn(boolean precipitating,boolean snowAtLocation,boolean exposedToSky){
        return precipitating&&snowAtLocation&&exposedToSky;
    }
    public boolean free(){return move==Move.IDLE||move==Move.WALK;}
    private void enter(Move next){
        move=next;age=0;pressure=0;first.clear();second.clear();
    }
    public boolean start(Move next) {
        if(!free()||next==Move.STAGGER)return false;
        if(next!=move)enter(Objects.requireNonNull(next));
        return true;
    }
    /** Optional decision helper. Call each tick. Null means no visible target.
     * Face the primary target before attacking and keep the heading until free().
     */
    public void choose(Vec visibleTarget){
        if(!free())return;
        if(visibleTarget==null){start(Move.IDLE);return;}
        double r=visibleTarget.range();
        if(r>STORM_RANGE||(r>5.8&&round!=3)){start(Move.WALK);return;}
        int i=round;round=(round+1)%6;
        if(i==3)start(Move.BLIZZARD);
        
        else if(r<3.4||i==5)start(Move.STOMP);
        else if(i==4||r>5.25)start(Move.SLAM);
        else if(i==2)start(Move.COMBO);
        else start(i==0?Move.RIGHT:Move.LEFT);
    }
    /** Report damage after armor mitigation. A single hit is never multiplied by its own interrupt. */
    public Incoming receive(double raw){
        if(raw<0||!Double.isFinite(raw))throw new IllegalArgumentException();
        if(interruptible()){
            pressure+=raw;
            boolean interrupted=pressure>=BREAK_LIMIT;
            if(interrupted)enter(Move.STAGGER);
            return new Incoming(raw,interrupted);
        }
        return new Incoming(raw*(move==Move.STAGGER?1.5:1),false);
    }
    /** Optional samples for client effects or multipart collision. Use before tick(). */
    public List<Ball> pose(){
        List<Ball> samples=new ArrayList<>(NicholasPose.count);
        for(int i=0;i<NicholasPose.count;i++)samples.add(new Ball(NicholasPose.parts[i],NicholasPose.joints[i],
                NicholasPose.at(move,age,i),NicholasPose.radii[i]));
        return List.copyOf(samples);
    }
    private boolean active(boolean left){
        return switch(move){
            case RIGHT -> !left&&age>=17&&age<=23;
            case LEFT -> left&&age>=17&&age<=23;
            case COMBO -> left?age>=32&&age<=38:age>=15&&age<=21;
            default -> false;
        };
    }
    // Sweep three overlapping spheres along the animated mitten. Targets are vertical capsules.
    private static double distance2(Vec a,Vec b,Vec p,Vec q){
        Vec u=b.minus(a),v=q.minus(p),w=a.minus(p);
        double A=u.dot(u),B=u.dot(v),C=v.dot(v),D=u.dot(w),E=v.dot(w),det=A*C-B*B;
        double s=det<1e-10?0:clip((B*E-C*D)/det);
        double t=C<1e-10?0:clip((B*s+E)/C);
        s=A<1e-10?0:clip((B*t-D)/A);
        Vec d=w.plus(u.times(s)).minus(v.times(t));
        return d.dot(d);
    }
    private static double clip(double x){return Math.max(0,Math.min(1,x));}
    private boolean intersects(Target target,boolean left){
        int from=left?3:0;
        double cap=Math.min(target.radius,target.height*.5);
        Vec feet=target.feet,p=feet.plus(new Vec(0,cap,0)),q=feet.plus(new Vec(0,target.height-cap,0));
        for(int i=from;i<from+3;i++){
            Vec a=NicholasPose.at(move,age-1,i),b=NicholasPose.at(move,age,i);
            double r=target.radius+NicholasPose.radii[i];
            if(distance2(a,b,p,q)<=r*r)return true;
        }
        return false;
    }
    public Frame tick(Collection<Target> targets){
        List<Hit> hits=new ArrayList<>();
        boolean right=active(false),left=active(true),slam=move==Move.SLAM;
        int impact=slam?25:22;
        double range=(slam?79:92)/16.0;
        double wave=(slam||move==Move.STOMP)&&age>=impact&&age<=impact+9?(age-impact)*range/9:-1;
        Vec centre=slam?new Vec(0,0,65/16.0):new Vec(-1.5,0,-.375);
        boolean pulse=move==Move.BLIZZARD&&(age==45||age==57||age==69);
        if(pulse)first.clear();
        for(Target t:targets){
            if(pulse){
                if(t.feet.range()<=STORM_RANGE+t.radius&&t.feet.y<=9.5&&t.feet.y+t.height>=0&&first.add(t.id))
                    hits.add(new Hit(t.id,move,Part.WIND,6,50));
                continue;
            }
            if(wave>=0){
                double d=t.feet.minus(centre).range();
                if(t.feet.y<=.75&&t.feet.y+t.height>=0&&
                   d>=wave-range/9-t.radius&&d<=wave+t.radius&&first.add(t.id))
                    hits.add(new Hit(t.id,move,Part.ICE,slam?20:14,slam?0:35));
                continue;
            }
            double damage=move==Move.COMBO?11:16;
            if(right&&!first.contains(t.id)&&intersects(t,false)){
                first.add(t.id);hits.add(new Hit(t.id,move,Part.RIGHT,damage,0));
            }
            if(left&&!second.contains(t.id)&&intersects(t,true)){
                second.add(t.id);hits.add(new Hit(t.id,move,Part.LEFT,damage,0));
            }
        }
        Frame result=new Frame(move,age,interruptible(),wave,List.copyOf(hits));
        if(++age>=move.ticks){
            if(free())age=0;
            else enter(Move.IDLE);
        }
        return result;
    }
}
