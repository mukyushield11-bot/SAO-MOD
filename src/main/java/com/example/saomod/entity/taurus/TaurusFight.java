package com.example.saomod.entity.taurus;

import java.util.*;

/** A single encounter, owned by a server. All distances in blocks, all times in ticks. */
public final class TaurusFight {
    public enum Formation { VANGUARD, TOGETHER }
    public enum Unit {
        ASTERIOS(1800, "smash", "sweep", "bolt"),
        NATO(540, "charge", "bash", "thrust"),
        BARAN(870, "cleave", "whirl", "roar");
        public final int maxHp;
        public final List<String> skills;
        Unit(int hp, String... attacks) { maxHp=hp; skills=List.of(attacks); }
        public String id() { return name().toLowerCase(Locale.ROOT); }
    }
    public enum Point { ROOT, HEAD, CHEST, HIPS, FIST, GRIP, WEAPON, EDGE_A, EDGE_B, TIP }
    public record Vec(double x, double y, double z) {
        public Vec {
            if (!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)) throw new IllegalArgumentException("coordinates");
        }
        public Vec plus(Vec p){return new Vec(x+p.x,y+p.y,z+p.z);}
        public Vec minus(Vec p){return new Vec(x-p.x,y-p.y,z-p.z);}
        public Vec times(double k){return new Vec(x*k,y*k,z*k);}
        public double dot(Vec p){return x*p.x+y*p.y+z*p.z;}
        public double distance(Vec p){Vec q=minus(p);return Math.sqrt(q.dot(q));}
        public double ground(Vec p){return Math.hypot(x-p.x,z-p.z);}
    }
    /** x-axis is the boss's left. Yaw zero faces world +Z, positive turns toward -X. */
    public record Transform(Vec base, double yaw) {
        public Vec world(Vec point) {
            double s=Math.sin(Math.toRadians(yaw)), c=Math.cos(Math.toRadians(yaw));
            return base.plus(new Vec(point.x*c-point.z*s,point.y,point.x*s+point.z*c));
        }
    }
    public record Target(UUID id, Vec feet, double width, double height) {
        public Target {
            Objects.requireNonNull(id); Objects.requireNonNull(feet);
            if(!(width>0&&height>0&&Double.isFinite(width+height))) throw new IllegalArgumentException("dimensions");
        }
    }
    public record Impact(Unit source, String attack, int frame, UUID target, int damage, int staggerTicks) {}
    public record State(Unit unit, int hp, boolean spawned, String clip, int frame) {
        public String animation(){return "animation."+unit.id()+"."+clip;}
        public boolean active(){return spawned&&hp>0;}
        public Vec at(Point p, Transform tr){return tr.world(TaurusPose.point(unit,clip,frame,p.ordinal()));}
    }
    private record Attack(int duration,int damage,int stun,int... windows){
        int segment(int frame){
            for(int i=0;i<windows.length;i+=2) if(frame>=windows[i]&&frame<=windows[i+1]) return i/2;
            return -1;
        }
    }
    private static final Map<String, Attack> MOVES=Map.of(
        "smash",new Attack(60,24,12,31,34),
        "sweep",new Attack(54,16,6,19,29),
        "bolt",new Attack(52,18,15,23,26),
        "charge",new Attack(48,12,6,17,26),
        "bash",new Attack(40,8,12,16,21),
        "thrust",new Attack(50,7,0,13,16,27,30),
        "cleave",new Attack(54,18,9,25,29),
        "whirl",new Attack(62,11,4,15,23,32,40),
        "roar",new Attack(48,5,18,18,29));
    private static final class Actor {
        final Unit unit;
        int health, frame, lastSegment=-1;
        String clip="idle";
        boolean spawned;
        final Set<UUID> contacted=new HashSet<>();
        Actor(Unit u,boolean live){unit=u;health=u.maxHp;spawned=live;}
        State view(){return new State(unit,health,spawned,clip,frame);}
        void start(String action){clip=action;frame=0;lastSegment=-1;contacted.clear();}
    }
    private final EnumMap<Unit,Actor> actors=new EnumMap<>(Unit.class);
    public TaurusFight(Formation formation){
        Objects.requireNonNull(formation);
        for(Unit u:Unit.values())actors.put(u,new Actor(u,formation==Formation.TOGETHER||u!=Unit.ASTERIOS));
    }
    public State state(Unit u){return actors.get(u).view();}
    public boolean cleared(){return actors.values().stream().allMatch(a->a.health==0);}
    /** Host selects an action when in idle or walk. Attacks are uninterruptible except on stagger or death. */
    public boolean start(Unit u,String clip){
        Actor a=actors.get(u);
        if(!a.view().active()||!(a.clip.equals("idle")||a.clip.equals("walk")))return false;
        if(!"walk".equals(clip)&&!"idle".equals(clip)&&!u.skills.contains(clip))return false;
        if(!a.clip.equals(clip))a.start(clip);
        return true;
    }
    public boolean hurt(Unit u,int amount){
        Actor a=actors.get(u);
        if(amount<=0||!a.view().active())return false;
        a.health=Math.max(0,a.health-amount);
        if(a.health==0) {
            a.start("defeat");
            if(actors.get(Unit.NATO).health==0&&actors.get(Unit.BARAN).health==0)
                actors.get(Unit.ASTERIOS).spawned=true;
        }else if(amount>=u.maxHp/8)a.start("stagger");
        return true;
    }
    private static double flatDistance(Vec a,Vec b,Vec p){
        double x=b.x-a.x,z=b.z-a.z;
        double t=Math.max(0,Math.min(1,((p.x-a.x)*x+(p.z-a.z)*z)/Math.max(1e-12,x*x+z*z)));
        return Math.hypot(p.x-a.x-t*x,p.z-a.z-t*z);
    }
    // Oversized enemies use a swept ground footprint and a vertical room check.
    private static boolean inRange(Actor a,Transform tr,Target t){
        final State s=a.view();
        Vec p=t.feet;
        if(p.y>tr.base.y+7||p.y+t.height<tr.base.y-.5)return false;
        double pad=t.width/2;
        String k=a.clip;
        if(k.equals("roar"))return p.ground(s.at(Point.ROOT,tr))<=9+pad;
        if(k.equals("smash")||k.equals("cleave")){
            return p.ground(s.at(Point.EDGE_A,tr))<=pad+(k.equals("smash")?4.9:3.2);
        }
        boolean fist=k.equals("bolt")||k.equals("bash");
        boolean spear=k.equals("charge")||k.equals("thrust");
        double radius=pad+(fist?2.7:spear?1.05:k.equals("whirl")?1.8:2.2);
        Point tip=fist?Point.FIST:spear?Point.TIP:Point.WEAPON;
        Vec end=s.at(tip,tr);
        Vec prev=tr.world(TaurusPose.point(s.unit,k,s.frame-1,tip.ordinal()));
        if(flatDistance(prev,end,p)<=radius)return true;
        if(fist)return false;
        if(flatDistance(s.at(Point.GRIP,tr),end,p)<=radius*.74)return true;
        if(!spear&&flatDistance(s.at(Point.EDGE_A,tr),s.at(Point.EDGE_B,tr),p)<=radius)return true;
        return k.equals("sweep")&&flatDistance(end,s.at(Point.TIP,tr),p)<=radius*.75;
    }
    /** Call once per server tick. Supply fixed transforms during each special move.
     * Sample state after ticking. Apply each emitted impact once on the server. */
    public List<Impact> tick(Map<Unit,Transform> positions, List<Target> targets){
        List<Impact> events=new ArrayList<>();
        for(Actor a:actors.values()){
            if(!a.spawned)continue;
            if(a.health==0){a.frame=Math.min(56,a.frame+1);continue;}
            Attack move=MOVES.get(a.clip);
            if(move==null){
                if(a.clip.equals("stagger")){if(++a.frame>=32)a.start("idle");}
                else a.frame=(a.frame+1)%(a.clip.equals("walk")?36:60);
                continue;
            }
            Transform tr=Objects.requireNonNull(positions.get(a.unit),"missing attack transform for "+a.unit);
            if(++a.frame>=move.duration){a.start("idle");continue;}
            int segment=move.segment(a.frame);
            if(segment<0)continue;
            if(a.lastSegment!=segment){a.contacted.clear();a.lastSegment=segment;}
            for(Target t:targets)if(!a.contacted.contains(t.id)&&inRange(a,tr,t)){
                a.contacted.add(t.id);
                events.add(new Impact(a.unit,a.clip,a.frame,t.id,move.damage,move.stun));
            }
        }
        return List.copyOf(events);
    }
}
