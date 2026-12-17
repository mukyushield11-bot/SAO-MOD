package com.example.saomod.entity.drake;

import java.util.*;

/** Standalone 20 Hz server logic. One instance per boss, on the server thread. */
public final class ChaosDrakeFight {
    public enum Part { BODY, HEAD, LEFT_WING, RIGHT_WING, TAIL }
    public enum Element {
        WATER(1.5), FIRE(.25), OTHER(1);
        public final double multiplier;
        Element(double f) { multiplier=f; }
    }
    public enum Move {
        FLIGHT(120), AIR_BREATH(120), LAND(40), TAKEOFF(40), IDLE(64), WALK(40), BITE(46), WING(60), TAIL(64), BREATH(158), PILLARS(110), DOWN(90);
        public final int ticks;
        Move(int t) {ticks=t;}
        public String clip(){return "animation.chaos_drake."+name().toLowerCase(Locale.ROOT);}
    }
    public enum Attack { BITE, WING, TAIL, BREATH, GROUND_FIRE, ERUPTION }
    public record Vec(double x,double y,double z){
        public Vec{
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException();
        }
        public double distance(Vec q){return Math.hypot(Math.hypot(x-q.x,z-q.z),y-q.y);}
        double flat(Vec q){return Math.hypot(x-q.x,z-q.z);}
        double lineDistance(Vec a,Vec b){
            double dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z;
            double u=Math.min(1, Math.max(0,((x-a.x)*dx+(y-a.y)*dy+(z-a.z)*dz)/
                Math.max(1e-8,dx*dx+dy*dy+dz*dz)));
            return distance(new Vec(a.x+dx*u,a.y+dy*u,a.z+dz*u));
        }
    }
    public record Zone(Part part, String bone, Vec center, double radius){}
    public record Player(UUID id,Vec feet){
        public Player {Objects.requireNonNull(id);Objects.requireNonNull(feet);}
    }
    public record Fire(Vec center,long expiresAt){}
    public record Pillar(int id,Vec center,double hp){}
    public record Damage(UUID player,Attack type,double amount){}
    public record Hit(double amount,boolean broken,boolean knockedDown){}
    public record Step(long time,Move move,int frame,double hp,boolean exposed,Set<String> hidden,
            List<Zone> zones,List<Pillar> pillars,List<Fire> fire,List<Damage> damage){}
    public static final double MAX_HP=7200;
    private static final Hit MISS=new Hit(0,false,false);
    private final EnumMap<Part,Double> armor=new EnumMap<>(Part.class);
    private final ArrayList<Fire> fire=new ArrayList<>();
    private final double[] pillars=new double[3];
    private static final double[] PX={-122./16,0,122./16},PZ={118./16,195./16,118./16};
    private final Set<UUID> once=new HashSet<>();
    private final Map<UUID,Long> lastBurn=new HashMap<>();
    private Vec base=new Vec(0,0,0);
    private double sin=0, cos=1;
    private double hp=MAX_HP;
    private long time=0,nextCast=0;
    private int frame=0;
    private Move move;
    private final boolean auto;
    private boolean forcedLanding;
    private int attackCount;
    private boolean first=true;
    public ChaosDrakeFight(){ this(true); }
    /** Manual ground-only fixture for testing individual attack clips. */
    public static ChaosDrakeFight groundPreview(){return new ChaosDrakeFight(false);}
    private ChaosDrakeFight(boolean auto){
        this.auto=auto;move=auto?Move.FLIGHT:Move.IDLE;
        armor.put(Part.HEAD,360.);
        for(var p:List.of(Part.LEFT_WING,Part.RIGHT_WING,Part.TAIL))armor.put(p,270.);
    }
    public double hp(){return hp;}
    public Move move(){return move;}
    public int frame(){return frame;}
    public boolean exposed(){return move==Move.DOWN && frame>=14 && frame<74 && hp>0;}
    public double durability(Part p){return armor.getOrDefault(Objects.requireNonNull(p),hp);}
    private boolean lost(Part p){return p!=Part.BODY && durability(p)<=0;}
    /** Use Minecraft yaw in degrees. Keep position and facing locked during attacks. */
    public void place(Vec feet,double yaw){
        if(!Double.isFinite(yaw))throw new IllegalArgumentException("yaw");
        base=Objects.requireNonNull(feet);cos=Math.cos(Math.toRadians(yaw));sin=Math.sin(Math.toRadians(yaw));
    }
    private Vec world(Vec v){
        return new Vec(base.x+v.x*cos-v.z*sin,base.y+v.y,base.z+v.x*sin+v.z*cos);
    }
    public Set<String> hidden(){
        Set<String> out=new HashSet<>();
        if(lost(Part.HEAD))out.add("crown");
        if(lost(Part.LEFT_WING))out.add("wing_left_3");
        if(lost(Part.RIGHT_WING))out.add("wing_right_3");
        if(lost(Part.TAIL))out.add("tail_13");
        return Set.copyOf(out);
    }
    public List<Zone> zones(){
        if(hp<=0)return List.of();
        List<Zone> out=new ArrayList<>();
        for(int i=0;i<DrakePose.count;i++){
            Part p=DrakePose.parts[i];String name=DrakePose.joints[i];
            if(lost(p)){
                if(p==Part.HEAD){if(name.equals("crown"))continue;}
                else{
                    if(p==Part.TAIL ? Integer.parseInt(name.substring(5))>=13 :
                            name.endsWith("_3")||name.endsWith("_4"))continue;
                    p=Part.BODY;
                }
            }
            out.add(new Zone(p,name,world(DrakePose.at(move,frame,i)),DrakePose.radii[i]));
        }
        return List.copyOf(out);
    }
    /** Resolve one contact only, even where multiple collision spheres overlap. */
    public Hit hitAt(Vec impact,Element element,double baseDamage){
        Part target=null;double best=Double.POSITIVE_INFINITY;
        for(Zone z:zones()){
            double score=z.center.distance(impact)/z.radius;
            if(score<=1 && score<best){best=score;target=z.part;}
        }
        return target==null?MISS:hit(target,element,baseDamage);
    }
    public Hit hit(Part p,Element e,double amount){
        Objects.requireNonNull(p);Objects.requireNonNull(e);
        if(hp<=0||amount<=0||!Double.isFinite(amount)||p!=Part.HEAD&&lost(p))return MISS;
        double d=Math.min(hp,amount*e.multiplier*(p==Part.HEAD?(exposed()?4:2):1));
        hp-=d;
        boolean broken=false;
        if(p!=Part.BODY&&!lost(p)){
            armor.put(p,Math.max(0,durability(p)-d));broken=lost(p);
        }
        boolean down=broken&&hp>0&&move!=Move.DOWN&&!forcedLanding;
        if(hp==0){fire.clear();Arrays.fill(pillars,0);}
        else if(down)interrupt();
        return new Hit(d,broken,down);
    }
    public List<Pillar> pillars(){
        if(move!=Move.PILLARS||frame<5||frame>=80||hp<=0)return List.of();
        List<Pillar> out=new ArrayList<>();
        for(int i=0;i<3;i++)if(pillars[i]>0)out.add(new Pillar(i,world(new Vec(PX[i],0,PZ[i])),pillars[i]));
        return List.copyOf(out);
    }
    public Hit hitPillar(int id,Element e,double amount){
        if(hp<=0||move!=Move.PILLARS||frame<5||frame>=80||id<0||id>=3||pillars[id]<=0||
                amount<=0||!Double.isFinite(amount))return MISS;
        double d=Math.min(pillars[id],amount*e.multiplier);
        pillars[id]-=d;
        boolean broken=pillars[id]==0,down=broken&&pillars[0]+pillars[1]+pillars[2]==0;
        if(down)enter(Move.DOWN);
        return new Hit(d,broken,down);
    }
    private void enter(Move m){
        move=m;frame=0;first=true;once.clear();
        Arrays.fill(pillars,m==Move.PILLARS?90:0);
        if(m==Move.PILLARS)nextCast=time+320;
    }
    public boolean groundedPermanently(){return lost(Part.LEFT_WING)&&lost(Part.RIGHT_WING);}
    public boolean landingForced(){return forcedLanding;}
    public double lift(){
        if(move!=Move.FLIGHT && move!=Move.AIR_BREATH && move!=Move.LAND && move!=Move.TAKEOFF)return 0;
        return height(move,frame);
    }
    private static double height(Move m,int tick){
        double x=m==Move.LAND?1-tick/32.:m==Move.TAKEOFF?(tick-7)/33.:1.;
        x=Math.min(1,Math.max(0,x));
        double a=2*Math.PI*tick/40;
        return x*x*(3-2*x)*(112-8*Math.sin(a)+1.8*Math.sin(2*a))/16;
    }
    private void interrupt(){
        if(move==Move.FLIGHT||move==Move.AIR_BREATH||move==Move.LAND||move==Move.TAKEOFF){
            forcedLanding=true;
            if(move==Move.LAND)return;
            double h=lift();
            int nearest=0;
            for(int f=1;f<=32;f++)
                if(Math.abs(height(Move.LAND,f)-h)<Math.abs(height(Move.LAND,nearest)-h))nearest=f;
            enter(Move.LAND);
            frame=nearest;
        }else enter(Move.DOWN);
    }
    /** In auto mode the entire sequence, including landing, is advanced by tick(). */
    public boolean ready(){return !auto&&hp>0&&(move==Move.IDLE||move==Move.WALK);}
    /** Select a move when ready. No target acquisition or pathfinding is performed here. */
    public boolean begin(Move m){
        Objects.requireNonNull(m);
        if(!ready()||m==Move.DOWN||m==Move.LAND||m==Move.TAKEOFF||m==Move.FLIGHT||m==Move.AIR_BREATH||m==Move.WING&&lost(Part.LEFT_WING)&&lost(Part.RIGHT_WING)
              ||m==Move.PILLARS&&time<nextCast)return false;
        enter(m);return true;
    }
    private Move attack(Vec target){
        double dx=target.x-base.x,dz=target.z-base.z;
        double fwd=dz*cos-dx*sin,side=dx*cos+dz*sin,r=Math.hypot(dx,dz);
        int n=attackCount++;
        if(time>=nextCast && (n%4==3 || r<7))return Move.PILLARS;
        if(fwd<0 && Math.abs(side)<12 && r<(lost(Part.TAIL)?11:18))return Move.TAIL;
        if(Math.abs(side)>10 && Math.abs(fwd+3)<6 && !lost(side>0?Part.LEFT_WING:Part.RIGHT_WING))
            return Move.WING;
        if(fwd>9 && fwd<15 && Math.abs(side)<3 && n%2==0)return Move.BITE;
        return Move.BREATH;
    }
    private void next(Collection<Player> players){
        if(!auto){enter(move==Move.WALK?Move.WALK:Move.IDLE);return;}
        Vec target=null;
        double dist=24;
        for(Player p:players){
            double r=p.feet.flat(base);
            if(r<=dist){dist=r;target=p.feet;}
        }
        switch(move){
            case FLIGHT -> enter(Move.FLIGHT);
            case AIR_BREATH -> enter(target==null?Move.FLIGHT:Move.LAND);
            case LAND -> {
                if(forcedLanding){forcedLanding=false;enter(Move.DOWN);}
                else if(target!=null)enter(attack(target));
                else enter(groundedPermanently()?Move.IDLE:Move.TAKEOFF);
            }
            case TAKEOFF -> enter(Move.FLIGHT);
            case IDLE,WALK -> {
                if(!groundedPermanently())enter(Move.TAKEOFF);
                else if(target!=null)enter(attack(target));
                else enter(Move.IDLE);
            }
            default -> enter(groundedPermanently()?Move.IDLE:Move.TAKEOFF);
        }
    }
    private Vec impact(){
        double u=(frame-24)/32.;
        double a=Math.toRadians(-32+64*u*u*(3-2*u));
        return world(new Vec(17*Math.sin(a),0,17*Math.cos(a)));
    }
    private static boolean area(Vec p,Vec q,double r,double h){
        return p.flat(q)<=r&&p.y>=q.y-1&&p.y<=q.y+h;
    }
    private boolean tailContact(Vec center,List<Zone> zones){
        for(Zone z:zones)if(z.bone.startsWith("tail_")&&z.center.distance(center)<=z.radius+1)return true;
        return false;
    }
    private boolean wingContact(Vec p,List<Zone> zones){
        for(Zone z:zones)if((z.part==Part.LEFT_WING||z.part==Part.RIGHT_WING)&&z.bone.endsWith("_4")
                &&area(p,new Vec(z.center.x,base.y,z.center.z),4.25,3))return true;
        return false;
    }
    /** First step after begin is frame zero. Return an immutable event snapshot. */
    public Step tick(Collection<Player> players){
        if(hp<=0)return new Step(time,move,frame,0,false,hidden(),List.of(),List.of(),List.of(),List.of());
        if(!first&&++frame>=move.ticks)next(players);
        if(auto&&move==Move.FLIGHT){
            for(Player pl:players)if(pl.feet.flat(base)<=24){enter(Move.AIR_BREATH);break;}
        }
        first=false;
        final long now=time++;
        fire.removeIf(f->now>=f.expiresAt);
        lastBurn.values().removeIf(t->now-t>=10);
        List<Zone> zones=zones();
        List<Damage> damage=new ArrayList<>();
        boolean breath=(move==Move.BREATH||move==Move.AIR_BREATH)&&frame>=24&&frame<=56&&frame%4==0;
        Vec q=breath?impact():null;
        if(breath)fire.add(new Fire(q,now+100));
        Set<UUID> processed=new HashSet<>();
        for(Player pl:players){
            UUID id=pl.id;if(!processed.add(id))continue;
            Vec p=pl.feet,c=new Vec(p.x,p.y+.95,p.z);
            if(move==Move.BITE&&frame==22&&zones.get(0).center.distance(c)<=2.6)
                damage.add(new Damage(id,Attack.BITE,18));
            if(move==Move.WING&&frame==28&&wingContact(p,zones))damage.add(new Damage(id,Attack.WING,14));
            if(move==Move.TAIL&&frame>=24&&frame<=36&&tailContact(c,zones)&&once.add(id))
                damage.add(new Damage(id,Attack.TAIL,lost(Part.TAIL)?8:16));
            if(breath&&c.lineDistance(zones.get(0).center,q)<=1.48)
                damage.add(new Damage(id,Attack.BREATH,9));
            if(move==Move.PILLARS&&frame==80){
                for(int i=0;i<3;i++)if(pillars[i]>0&&area(p,world(new Vec(PX[i],0,PZ[i])),3,10)){
                    damage.add(new Damage(id,Attack.ERUPTION,30));break;
                }
            }
            if(!lastBurn.containsKey(id))for(Fire f:fire)if(area(p,f.center,1.5,1.3)){
                lastBurn.put(id,now);damage.add(new Damage(id,Attack.GROUND_FIRE,3));break;
            }
        }
        return new Step(now,move,frame,hp,exposed(),hidden(),zones,pillars(),List.copyOf(fire),List.copyOf(damage));
    }
}
