package com.example.saomod.entity.fuscus;

import java.util.*;

/** Server-side encounter. Pass all eligible players once per logical tick.
 * Local blocks: X toward the viewer's right, Y up, Z toward the entrance. */
public final class FuscusFight {
    public static final double HP=2200, HALF_LINE=.125, Z_MIN=6, Z_MAX=17, HEIGHT=18;
    public static final int SHIFT_TICKS=64;
    private static final int[] ORDER={0,6,5,2,4,3,1,7};
    private static final double[] RADIUS={.61,.36,.47,.38,.61,.36,.47,.38,.58,.56,.58,.51};
    public enum Move {
        IDLE(80),AWAKEN(84),SHIFT(144),SNARE(100),SEIZE(100),STOMP(86),LAUNCH(86),RECOIL(41),DEFEAT(92);
        public final int length;
        Move(int n){length=n;}
        public String clip(){return name().toLowerCase(Locale.ROOT);}
        public boolean hand(){return this==SNARE||this==SEIZE;}
        public int impact(){return hand()?54:this==STOMP?43:38;}
    }
    public record Vec(double x,double y,double z){
        public Vec{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException();}
        Vec add(Vec b){return new Vec(x+b.x,y+b.y,z+b.z);}
        public double distance(Vec b){return Math.hypot(Math.hypot(x-b.x,z-b.z),y-b.y);}
    }
    public record Player(UUID id,Vec feet,boolean grounded){
        public Player{Objects.requireNonNull(id);Objects.requireNonNull(feet);}
        boolean floor(){return grounded&&Math.abs(feet.y)<.15;}
    }
    public record Line(double x,Move move){}
    public static final List<Line> LINES=List.of(new Line(-9,Move.SNARE),new Line(-3,Move.STOMP),
        new Line(3,Move.SEIZE),new Line(9,Move.LAUNCH));
    public record Trap(long id,int lane,Move move,int phase,Vec base){
        public String model(){return move.hand()?"fuscus_hand":"fuscus_foot";}
        public boolean visible(){return phase>26&&phase<(move.hand()?92:78);}
        public boolean exposed(){return phase>=36&&phase<(move.hand()?74:60);}
        public double radius(){return move.hand()?39./16:55./16;}
    }
    public record Weak(long entity,int site,Vec point,double radius){
        public String layer(long instance){return entity==instance?"weak_"+site:"unlit";}
    }
    public enum Effect { GRAB, HOLD, CRUSH, RELEASE, STAMP, KICK }
    /** HOLD and GRAB supply a temporary anchor. RESPECT surrounding terrain in the host. */
    public record Event(UUID player,long trap,Effect type,Vec target,double damage,double verticalImpulse){}
    public record Frame(Move move,int phase,List<Trap> traps,List<Event> events,Optional<Weak> weak,double hp){}
    public record Hit(boolean weak,double damage,double remaining){}
    private static final class Cast {
        final int lane,start; final Vec pos; final long id;
        Cast(int i,int tick,Vec p,long n){lane=i;start=tick;pos=p;id=n;}
        Trap at(int t){return new Trap(id,lane,LINES.get(lane).move,t-start+10,pos);}
    }
    private final Map<UUID,Player> previous=new HashMap<>();
    private final Map<UUID,Long> held=new HashMap<>();
    private final List<Cast> active=new ArrayList<>();
    private final List<Event> events=new ArrayList<>();
    private final int[] ready={0,0,0,0};
    private int time=-1,index,bodyStart,nextShift=SHIFT_TICKS,forcedUntil=-1;
    private long nextId=1;
    private Move body=Move.IDLE;
    private double hp=HP;
    public double hp(){return hp;}
    public boolean dead(){return hp<=0;}
    public void forget(UUID id){previous.remove(id);held.remove(id);}
    private int phase(){return Math.max(0,time-bodyStart);}
    private void play(Move m,int p){body=m;bodyStart=time-p;}
    public Vec forehead(){return FuscusPose.position(body,phase(),12);}
    private void change(){
        index=(index+1)%ORDER.length;nextShift=time+SHIFT_TICKS;
    }
    public Optional<Weak> weak(){
        if(dead())return Optional.empty();
        if(time>=forcedUntil)for(Cast c:active){
            Trap a=c.at(time);if(!a.exposed())continue;
            int j=(a.move.hand()?8:10)+(a.phase>=(a.move.hand()?55:47)?1:0);
            return Optional.of(new Weak(a.id,j,a.base.add(FuscusPose.position(a.move,a.phase,j)),RADIUS[j]));
        }
        int j=ORDER[index];
        return Optional.of(new Weak(0,j,FuscusPose.position(body,phase(),j),RADIUS[j]));
    }
    /** Use only the first solid impact resolved by the host. Instance 0 is the body. */
    public Hit strike(long instance,Vec p,double raw){
        Objects.requireNonNull(p);
        if(dead()||!Double.isFinite(raw)||raw<=0)return new Hit(false,0,hp);
        if(instance!=0&&active.stream().noneMatch(c->c.id==instance&&c.at(time).visible()))return new Hit(false,0,hp);
        Weak w=weak().orElseThrow();
        boolean exposed=w.entity==instance&&p.distance(w.point)<=w.radius;
        double dmg=Math.min(hp,raw*(exposed?2.5:.35));
        hp-=dmg;
        if(dead()){
            play(Move.DEFEAT,0);active.clear();
            for(var e:held.entrySet())events.add(new Event(e.getKey(),e.getValue(),Effect.RELEASE,null,0,0));
            held.clear();
        }else if(exposed){
            change();forcedUntil=time+24;play(Move.RECOIL,0);
        }
        return new Hit(exposed,dmg,hp);
    }
    private static boolean inside(Vec p,double x){
        return Math.abs(p.x-x)<=HALF_LINE&&p.z>=Z_MIN&&p.z<=Z_MAX;
    }
    private void sense(Player now){
        if(!now.floor()||held.containsKey(now.id))return;
        Player old=previous.get(now.id);
        Vec b=now.feet,a=(old!=null&&old.floor())?old.feet:b;
        for(int i=0;i<LINES.size();i++){
            double x=LINES.get(i).x;
            if(ready[i]>time||old!=null&&old.floor()&&inside(old.feet,x))continue;
            double lo=0,hi=1;
            for(int axis=0;axis<2;axis++){
                double q=axis==0?a.x:a.z,d=(axis==0?b.x:b.z)-q;
                double min=axis==0?x-HALF_LINE:Z_MIN,max=axis==0?x+HALF_LINE:Z_MAX;
                if(Math.abs(d)<1e-9){if(q<min||q>max)hi=-1;continue;}
                double t1=(min-q)/d,t2=(max-q)/d;
                lo=Math.max(lo,Math.min(t1,t2));hi=Math.min(hi,Math.max(t1,t2));
            }
            if(lo>hi)continue;
            Move move=LINES.get(i).move;
            active.add(new Cast(i,time,new Vec(x,0,a.z+(b.z-a.z)*lo),nextId++));
            ready[i]=time+move.length-10+12;
            if(body==Move.IDLE)play(move,10);
        }
    }
    private static double smooth(double t,double a,double b){
        double u=Math.max(0,Math.min(1,(t-a)/(b-a)));return u*u*(3-2*u);
    }
    private void resolve(Trap a,Player p){
        int t=a.phase;
        boolean inside=Math.hypot(p.feet.x-a.base.x,p.feet.z-a.base.z)<=a.radius()
            &&p.feet.y>=-.3&&p.feet.y<=(a.move==Move.STOMP?HEIGHT:3.8);
        if(a.move.hand()){
            if(t==43&&inside&&!held.containsKey(p.id))held.put(p.id,a.id);
            if(!Objects.equals(held.get(p.id),a.id))return;
            double y=a.move==Move.SNARE?(24+25*smooth(t,43,56))/16:51*smooth(t,52,62)*smooth(t,76,65)/16;
            Vec goal=a.base.add(new Vec(0,y,0));
            if(t==68){held.remove(p.id);events.add(new Event(p.id,a.id,Effect.RELEASE,null,0,0));}
            else{
                events.add(new Event(p.id,a.id,t==43?Effect.GRAB:Effect.HOLD,goal,0,0));
                if(t==54)events.add(new Event(p.id,a.id,Effect.CRUSH,goal,36,0));
            }
        }else if(t==a.move.impact()&&inside){
            boolean stamp=a.move==Move.STOMP;
            events.add(new Event(p.id,a.id,stamp?Effect.STAMP:Effect.KICK,a.base,40,stamp?-.65:1.55));
        }
    }
    public Frame tick(Collection<Player> players){
        Map<UUID,Player> unique=new LinkedHashMap<>();
        for(Player p:players)unique.put(p.id,p);
        time++;
        if(phase()>=body.length){
            if(dead())play(Move.DEFEAT,body.length);
            else play(Move.IDLE,0);
        }
        List<Trap> traps=new ArrayList<>();
        if(!dead()){
            active.removeIf(c->c.at(time).phase>=c.at(time).move.length);
            held.keySet().retainAll(unique.keySet());
            if(time>=nextShift)change();
            for(Player p:unique.values())sense(p);
            for(Cast c:active){
                Trap a=c.at(time);traps.add(a);
                for(Player p:unique.values())resolve(a,p);
            }
        }
        previous.clear();previous.putAll(unique);
        Frame out=new Frame(body,phase(),List.copyOf(traps),List.copyOf(events),weak(),hp);
        events.clear();return out;
    }
}
