package com.example.saomod.entity.golem;

import java.util.*;

/** One instance per golem on the logical server. Distances in blocks. Local +Z faces the target.
 * Tick order: select an action, resolve incoming hits, then tick once per server tick.
 * Damage and navigation are applied by the entity adapter, not by this class.
 */
public final class GoldenSwordGolemFight {
    public enum Part { RIGHT, LEFT, CENTRE, FRAME, LEG }
    public enum Move {
        IDLE(64), WALK(36), RIGHT(42), LEFT(42), CROSSCUT(56), SPIN(66), DROP(68), GUARD(54), STAGGER(44);
        public final int ticks;
        Move(int length) { ticks=length; }
        public String clip() { return "animation.golden_sword_golem."+name().toLowerCase(Locale.ROOT); }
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
    public record Hit(UUID victim,Move attack,Part source,double damage){}
    public record Frame(Move move,int age,boolean guarding,double waveRadius,List<Hit> hits){}
    public record Incoming(double damage,boolean broken){}
    public static final double GUARD_LIMIT=180.0, WAVE_RANGE=7.0;
    private final Set<UUID> first=new HashSet<>(),second=new HashSet<>();
    private Move move=Move.IDLE;
    private int age,round;
    private double pressure;
    public Move current(){return move;}
    public int time(){return age;}
    public double pressure(){return pressure;}
    public boolean guarding(){return move==Move.GUARD&&age>=11&&age<=39;}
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
        if(r>7.05){start(Move.WALK);return;}
        int i=round++%6;
        if(i==3)start(Move.GUARD);
        else if(r<2.8||i==5)start(Move.DROP);
        else if(r>=5.95)start(Move.SPIN);
        else if(r>4.8||i==2||i==4)start(Move.CROSSCUT);
        else start(i==0?Move.RIGHT:Move.LEFT);
    }
    public Incoming receive(double raw,Vec source){
        if(raw<0||!Double.isFinite(raw))throw new IllegalArgumentException();
        if(guarding()&&source.z>0&&source.z>=source.range()*.5){
            pressure+=raw;
            boolean broken=pressure>=GUARD_LIMIT;
            if(broken)enter(Move.STAGGER);
            return new Incoming(raw*.2,broken);
        }
        return new Incoming(raw*(move==Move.STAGGER?1.5:1),false);
    }
    /** Optional samples for client effects or multipart collision. Use before tick(). */
    public List<Ball> pose(){
        List<Ball> samples=new ArrayList<>(GolemPose.count);
        for(int i=0;i<GolemPose.count;i++)samples.add(new Ball(GolemPose.parts[i],GolemPose.joints[i],
                GolemPose.at(move,age,i),GolemPose.radii[i]));
        return List.copyOf(samples);
    }
    private boolean active(boolean left){
        return switch(move){
            case RIGHT -> !left&&age>=15&&age<=23;
            case LEFT -> left&&age>=15&&age<=23;
            case CROSSCUT -> left?age>=23&&age<=31:age>=17&&age<=25;
            case SPIN -> age>=18&&age<=48;
            default -> false;
        };
    }
    // Sweep each edge between consecutive samples, using 8 intervals per tick.
    // Targets are vertical capsules. Segment distances include the end caps.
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
        int from=left?9:0;
        double cap=Math.min(target.radius,target.height*.5);
        Vec feet=target.feet,p=feet.plus(new Vec(0,cap,0)),q=feet.plus(new Vec(0,target.height-cap,0));
        for(int i=from;i<from+8;i++){
            Vec a=GolemPose.at(move,age-1,i),b=GolemPose.at(move,age-1,i+1);
            Vec c=GolemPose.at(move,age,i),d=GolemPose.at(move,age,i+1);
            double r=target.radius+Math.max(GolemPose.radii[i],GolemPose.radii[i+1]);
            if(Math.min(Math.min(a.y,b.y),Math.min(c.y,d.y))>q.y+r)continue;
            for(int j=0;j<=8;j++){
                double t=j/8.0;
                if(distance2(a.mix(c,t),b.mix(d,t),p,q)<=r*r)return true;
            }
        }
        return false;
    }
    public Frame tick(Collection<Target> targets){
        List<Hit> hits=new ArrayList<>();
        boolean right=active(false),left=active(true);
        double wave=move==Move.DROP&&age>=32&&age<=41?(age-32)*WAVE_RANGE/9:-1;
        for(Target target:targets){
            if(wave>=0){
                double d=target.feet.range();
                if(target.feet.y<=.75&&target.feet.y+target.height>=0&&
                     d>=wave-WAVE_RANGE/9-target.radius&&d<=wave+target.radius&&first.add(target.id))
                    hits.add(new Hit(target.id,move,Part.CENTRE,20));
                continue;
            }
            double damage=switch(move){case CROSSCUT -> 10; case SPIN -> 16;default -> 14;};
            if(right&&!first.contains(target.id)&&intersects(target,false)){
                first.add(target.id);hits.add(new Hit(target.id,move,Part.RIGHT,damage));
            }
            Set<UUID> group=move==Move.CROSSCUT?second:first;
            if(left&&!group.contains(target.id)&&intersects(target,true)){
                group.add(target.id);hits.add(new Hit(target.id,move,Part.LEFT,damage));
            }
        }
        Frame result=new Frame(move,age,guarding(),wave,List.copyOf(hits));
        if(++age>=move.ticks){
            if(free())age=0;
            else enter(Move.IDLE);
        }
        return result;
    }
}
