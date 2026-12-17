package com.example.saomod.entity.skullreaper;

import java.util.*;
import java.util.random.RandomGenerator;
import com.example.saomod.entity.skullreaper.ReaperArcs.Arc;

/**
 * Create once per boss. Logical-server side only. The host supplies candidate player
 * positions and applies returned impacts. No Minecraft or renderer dependency.
 */
public final class SkullReaperFight {
 public enum Action {
  SLASH_L(36), SLASH_R(36), CROSS(46), SLAM(50), COMBO(81), ROAR(54), WALK(28), IDLE(80), HURT(20), DEATH(70);
  public final int length;
  Action(int length){this.length=length;}
  public String id(){return "animation.skull_reaper."+name().toLowerCase(Locale.ROOT);}
  public boolean attack(){return ordinal()<5;}
 }
 public record Point(double x,double y,double z){
  public Point add(Point v){return new Point(x+v.x,y+v.y,z+v.z);}
  public Point sub(Point v){return new Point(x-v.x,y-v.y,z-v.z);}
  public Point scale(double s){return new Point(x*s,y*s,z*s);}
  public double dot(Point v){return x*v.x+y*v.y+z*v.z;}
  public double length(){return Math.sqrt(dot(this));}
 }
 public record Player(UUID id,Point feet,double height){
  public Player {Objects.requireNonNull(id);Objects.requireNonNull(feet);if(!(height>0))throw new IllegalArgumentException();}
 }
 public record Impact(UUID id,Action action,int swing,int age,Point point){}
 public record Pose(Action action,int tick,Point origin,Point facing){}
 private Action active=Action.IDLE;
 private int tick,hitIndex=-1;
 private Point origin=new Point(0,0,0),forward=new Point(0,0,-1);
 private final Set<UUID> seen=new HashSet<>();
 public Pose pose(){return new Pose(active,tick,origin,forward);}
 /** Optional close-range selection helper. Call once within the intended strike band. */
 public static Action pick(RandomGenerator r){
  return switch(r.nextInt(10)){
   case 0,1 -> Action.SLASH_L;
   case 2,3 -> Action.SLASH_R;
   case 4,5 -> Action.CROSS;
   case 6 -> Action.SLAM;
   default -> Action.COMBO;
  };
 }
 /** Start or interrupt a clip. Base is floor level at the first pair of legs. */
 public void begin(Action action,Point base,Point towards){
  Point f=new Point(towards.x,0,towards.z);double length=f.length();
  if(!(length>1e-7)||!Double.isFinite(length))throw new IllegalArgumentException("Expected a horizontal heading");
  origin=Objects.requireNonNull(base);forward=f.scale(1/length);
  tick=0;active=Objects.requireNonNull(action);hitIndex=-1;seen.clear();
 }
 private Point at(Arc a,int index){
  double[] p=a.line();
  return origin.add(forward.scale(p[index+2])).add(new Point(forward.z*p[index],p[index+1],-forward.x*p[index]));
 }
 private Point near(Point a,Point b,Point target,double radius){
  Point d=b.sub(a);double t=target.sub(a).dot(d)/Math.max(1e-12,d.dot(d));
  Point v=a.add(d.scale(Math.max(0,Math.min(1,t))));
  return v.sub(target).length()<=radius?v:null;
 }
 private Point contact(Player p,Arc now,Arc previous){
  if(active==Action.SLAM){
   Point impact=at(now,now.line().length-3),v=p.feet.sub(impact);
   return Math.abs(v.y)<=1.5 && v.x*v.x+v.z*v.z<=2.25*2.25?impact:null;
  }
  // Test the current edge and the paths of its samples from the preceding tick.
  for(double h:new double[]{.1,.5,.9}){
   Point pos=p.feet.add(new Point(0,h*p.height,0));
   for(int i=0;i<now.line().length;i+=3){
    Point q=at(now,i);
    if(i>0){Point v=near(at(now,i-3),q,pos,1.05);if(v!=null)return v;}
    if(previous!=null){Point v=near(at(previous,i),q,pos,1.05);if(v!=null)return v;}
   }
  }
  return null;
 }
 /** Call once per tick, starting on the first tick after begin(). Keep the origin and yaw
  * fixed throughout a scythe clip. One impact at most per victim per combo swing. */
 public List<Impact> advance(Collection<Player> players){
  if(tick>=active.length){
   if(active==Action.WALK||active==Action.IDLE)tick=0;
   else return List.of();
  }
  tick++;if(!active.attack())return List.of();
  List<Impact> result=new ArrayList<>();
  Arc[] arcs=ReaperArcs.CLIPS[active.ordinal()];
  for(Arc a:arcs)if(a.age()==tick){
   if(a.swing()!=hitIndex){hitIndex=a.swing();seen.clear();}
   Arc prev=null;
   for(Arc b:arcs)if(b.age()==tick-1&&b.swing()==a.swing()&&b.side()==a.side()){prev=b;break;}
   for(Player p:players)if(!seen.contains(p.id)){
    Point point=contact(p,a,prev);
    if(point!=null){seen.add(p.id);result.add(new Impact(p.id,active,a.swing()+1,tick,point));}
   }
  }
  return List.copyOf(result);
 }
 public boolean complete(){return tick>=active.length&&active!=Action.WALK&&active!=Action.IDLE;}
}
