package com.example.saomod.entity.trommel;

import java.util.*;

/**
 * One authoritative instance per raid. Right/up/forward in local blocks,
 * evaluated at 20 Hz. Convert world positions to rig space before calling.
 * One fire() call per server-validated projectile segment or hitscan.
 */
public final class TrommelFight {
    public static final double HP=3200, LENS_HP=120, DRONE_HP=60, STANDARD_SHOT=20;
    public static final int DELAY=4;
    private static final int[] ORDER={2,1,0,3,4,5};

    public enum Move {
        IDLE(64), ORBIT(68), FUNNEL(86), OUTER(78), FALL(54), BURST(74),
        SWEEP(84), FRACTURE(54), DOWN(100), DEFEAT(64), SHOTDOWN(86);
        public final int length;
        Move(int n){length=n;}
        public String clip(){return "animation.sbc_trommel_zwei."+name().toLowerCase(Locale.ROOT);}
    }
    public enum Part { HULL, CORE, CANNON, END, LENS, FUNNEL, GROUND, ARM, DRIVE }
    public enum Source { GUN, MELEE, OTHER }
    public enum Element { FIRE, WIND, NORMAL }
    public record Vec(double x,double y,double z){
        public Vec {if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException();}
        public Vec add(Vec p){return new Vec(x+p.x,y+p.y,z+p.z);}
        public Vec sub(Vec p){return new Vec(x-p.x,y-p.y,z-p.z);}
        public Vec mul(double v){return new Vec(x*v,y*v,z*v);}
        public double dot(Vec v){return x*v.x+y*v.y+z*v.z;}
        public double length(){return Math.sqrt(dot(this));}
        public double distance(Vec v){return sub(v).length();}
    }
    public record Sphere(Part part,int id,String bone,Vec centre,double radius){}
    public record Contact(Part part,int id,double damage,boolean broken){}
    public record Laser(Vec from,Vec to,boolean warning,boolean live,int index,int pulse,double radius,double power){}
    public record Hit(Element element,double damage,boolean unblockable,int staggerTicks,int blindTicks){}
    public record Drop(int id,Move pose,int poseTick,int age,Vec start){}
    public record Debris(int id,Vec centre,Vec rotationDelta,double scale){}
    public record State(Move move,int tick,double hp,List<Double> lenses,List<Double> drones,
                        List<Drop> falling,Map<UUID,Integer> victims){
        public State {
            lenses=List.copyOf(lenses);drones=List.copyOf(drones);
            falling=List.copyOf(falling);victims=Map.copyOf(victims);
        }
    }
    private Move move=Move.IDLE;
    private int tick;
    private double hp=HP;
    private final double[] lens={LENS_HP,LENS_HP,LENS_HP,LENS_HP,LENS_HP,LENS_HP};
    private final double[] drone={DRONE_HP,DRONE_HP,DRONE_HP,DRONE_HP};
    private final List<Drop> falling=new ArrayList<>();
    private final Map<UUID,Integer> victims=new HashMap<>();

    public Move move(){return move;}
    public int tick(){return tick;}
    public boolean secondPhase(){return hp<=HP*.5;}
    public double hp(){return hp;}
    public double gauge(){return hp/HP;}
    public boolean finished(){return hp==0;}
    public boolean exposed(){return move==Move.DOWN && tick<86;}
    public double lens(int id){return lens[id];}
    public double funnel(int id){return drone[id];}
    public boolean renderFunnel(int id){return drone[id]>0;}
    public boolean renderLens(int id){return lens[id]>0 || (move==Move.DOWN && tick>=87+id);}
    public int operational(){int n=0;for(double v:drone)if(v>0)++n;return n;}
    private Vec pos(int n){return TrommelPose.at(move,tick,n);}
    public State save(){
        return new State(move,tick,hp,Arrays.stream(lens).boxed().toList(),
            Arrays.stream(drone).boxed().toList(),falling,victims);
    }
    private static double valid(double v,double max){
        if(!Double.isFinite(v)||v<0||v>max)throw new IllegalArgumentException("Out of range");
        return v;
    }
    public static TrommelFight restore(State s){
        TrommelFight f=new TrommelFight();
        if(s.tick<0||s.tick>=s.move.length||s.lenses.size()!=6||s.drones.size()!=4||
            s.move==Move.SHOTDOWN||s.move==Move.FRACTURE||((s.move==Move.DEFEAT)!=(s.hp==0)))
            throw new IllegalArgumentException("Invalid state");
        f.move=s.move;f.tick=s.tick;f.hp=valid(s.hp,HP);
        for(int i=0;i<6;i++)f.lens[i]=valid(s.lenses.get(i),LENS_HP);
        for(int i=0;i<4;i++)f.drone[i]=valid(s.drones.get(i),DRONE_HP);
        for(Drop d:s.falling){
            if(d.id<0||d.id>=4||d.age<0||d.age>=20||f.drone[d.id]>0||d.poseTick<0||d.poseTick>=d.pose.length)
                throw new IllegalArgumentException("Invalid drone");
            f.falling.add(d);
        }
        f.victims.putAll(s.victims);return f;
    }
    private void begin(Move m){move=m;tick=0;victims.clear();}
    public boolean start(Move next){
        if(finished()||(move!=Move.IDLE && move!=Move.ORBIT))return false;
        boolean allowed=switch(next){
            case IDLE,ORBIT,OUTER -> true;
            case FUNNEL -> operational()>0;
            case FALL,BURST,SWEEP -> secondPhase();
            default -> false;
        };
        if(allowed)begin(next);return allowed;
    }
    /** The caller can schedule its own moves instead. Face the target group before starting. */
    public Move choose(Vec target,int nearbyPlayers,int round){
        double dist=Math.hypot(target.x,target.z);
        if(secondPhase()){
            if(dist<9&&target.x>0&&Math.abs(target.x-5.5)<4&&Math.abs(target.z-6)<4)return Move.FALL;
            if(nearbyPlayers>=3||Math.abs(target.x)>5.5)return Move.SWEEP;
            if(round%3!=2)return Move.BURST;
        }
        return operational()!=0&&round%2==0?Move.FUNNEL:Move.OUTER;
    }
    public void advance(){
        for(int i=falling.size()-1;i>=0;i--){
            Drop d=falling.get(i);
            if(d.age>=19)falling.remove(i);
            else falling.set(i,new Drop(d.id,d.pose,d.poseTick,d.age+1,d.start));
        }
        if(tick+1<move.length){tick++;return;}
        if(move==Move.DEFEAT)return;
        if(move==Move.DOWN)Arrays.fill(lens,LENS_HP);
        begin(Move.IDLE);
    }
    public List<Debris> debris(){
        List<Debris> out=new ArrayList<>();
        for(Drop d:falling){
            double u=d.age/20.,side=d.id<2?-1:1;
            Vec p=d.start.add(new Vec(side*2*u,9*u/16-(d.start.y-.25)*u*u,27*u/16));
            double k=Math.max(0,(u-.78)/.22);
            out.add(new Debris(d.id,p,new Vec(155*u,52*u,side*248*u),1-.999*k*k*(3-2*k)));
        }
        return List.copyOf(out);
    }
    public List<Sphere> hurtboxes(){
        if(finished())return List.of();
        var out=new ArrayList<Sphere>();
        for(int i=0;i<TrommelPose.count;i++){
            if(TrommelPose.radii[i]<=0)continue;
            Part part=TrommelPose.parts[i];
            int id=part==Part.LENS?i-4:part==Part.FUNNEL?(i<14?i-10:(i-32)/6):-1;
            if(part==Part.FUNNEL&&drone[id]<=0||part==Part.LENS&&lens[id]<=0)continue;
            out.add(new Sphere(part,id,TrommelPose.joints[i],pos(i),TrommelPose.radii[i]));
        }
        return List.copyOf(out);
    }
    /** First intersection only. Caller clips the segment to solid terrain and consumes the projectile on contact. */
    public Optional<Contact> fire(Vec from,Vec to,double radius,double raw,Element element){
        if(finished()||!Double.isFinite(raw)||raw<=0||!Double.isFinite(radius)||radius<0)return Optional.empty();
        Vec d=to.sub(from);double sq=d.dot(d),nearest=Double.POSITIVE_INFINITY;
        Sphere struck=null;
        for(Sphere box:hurtboxes()){
            Vec rel=from.sub(box.centre);double r=box.radius+radius;
            double c=rel.dot(rel)-r*r,b=rel.dot(d),disc=b*b-sq*c;
            if(c>0&&(disc<0||sq<1e-15||b>=0))continue;
            double u=c<=0?0:(-b-Math.sqrt(disc))/sq;
            if(u>=0&&u<=1&&u<nearest){nearest=u;struck=box;}
        }
        if(struck==null)return Optional.empty();
        return Optional.of(hurt(struck.part,struck.id,raw,Source.GUN,element));
    }
    /** Direct hook for an already resolved server-side part collision. */
    public Contact hurt(Part p,int id,double raw,Source source,Element element){
        Contact miss=new Contact(p,id,0,false);
        if(finished()||!Double.isFinite(raw)||raw<=0||p==null||source==null||element==null)return miss;
        if(p==Part.FUNNEL){
            if(source!=Source.GUN||id<0||id>=4||drone[id]<=0)return miss;
            double taken=Math.min(drone[id],raw);drone[id]-=taken;
            if(drone[id]==0)falling.add(new Drop(id,move,tick,0,pos(32+id*6)));
            return new Contact(p,id,taken,drone[id]==0);
        }
        double damage=raw*(element==Element.FIRE?1.25:1);
        if(p==Part.LENS){
            if(id<0||id>=6||lens[id]<=0||move==Move.DOWN)return miss;
            double taken=Math.min(lens[id],damage);lens[id]-=taken;
            if(Arrays.stream(lens).allMatch(v->v==0))begin(Move.DOWN);
            return new Contact(p,id,taken,lens[id]==0);
        }
        if(p==Part.END||p==Part.GROUND)return miss;
        double taken=Math.min(hp,damage*(exposed()?2:1));hp-=taken;
        if(hp==0)begin(Move.DEFEAT);
        return new Contact(p,id,taken,hp==0);
    }
    public List<Laser> lasers(){
        var out=new ArrayList<Laser>();
        if(move==Move.FUNNEL)for(int i=0;i<4;i++){
            int dt=tick-(20+i*4);
            if(drone[i]<=0||dt< -10||dt>=36)continue;
            out.add(new Laser(pos(10+i),pos(14+i),dt<0,dt>=0,i,Math.max(dt,0)/9+4*i,.20,3));
        }
        if(move==Move.BURST)for(int j=0;j<6;j++){
            int id=ORDER[j],dt=tick-(16+8*j);
            if(lens[id]<=0||dt< -12||dt>=5)continue;
            Vec target=new Vec((j-2.5)*42/16.,5./16,(175+39*Math.cos(j*1.6))/16.);
            out.add(new Laser(pos(4+id),target,dt<0,dt>=0,id,j,.38,19));
        }
        if(move==Move.SWEEP){
            if(tick>=10&&tick<58)out.add(new Laser(pos(2),pos(3),tick<22,false,-1,0,.5,0));
            if(tick>=26&&tick<62)out.add(new Laser(TrommelPose.at(move,tick-DELAY,2),
                TrommelPose.at(move,tick-DELAY,3),false,true,-1,0,.51,32));
        }
        return List.copyOf(out);
    }
    public boolean outerWarning(){return move==Move.OUTER&&tick>=4&&tick<26;}
    public boolean outerLive(){return move==Move.OUTER&&tick>=26&&tick<54;}
    public static boolean inOuter(Vec feet){
        double r=Math.hypot(feet.x,feet.z);
        double a=(Math.toDegrees(Math.atan2(feet.x,feet.z))+360)%180;
        return r>=118./16&&r<=14&&feet.y>=-1&&feet.y<=2.75&&(a<=10||a>=50);
    }
    private Hit apply(UUID player,int pulse,boolean guarding,double amount,boolean forced){
        int previous=victims.getOrDefault(player,0),bit=1<<pulse;
        if((previous&bit)!=0)return null;
        victims.put(player,previous|bit);
        return new Hit(Element.WIND,guarding&&!forced?0:amount,forced,forced?8:0,forced?16:0);
    }
    /** Inputs are target centre and feet. Apply returned damage and status durations on server. */
    public List<Hit> hit(UUID player,Vec centre,Vec feet,double radius,boolean guarding){
        Objects.requireNonNull(player);
        if(!Double.isFinite(radius)||radius<0)throw new IllegalArgumentException();
        var hits=new ArrayList<Hit>();
        if(outerLive()&&inOuter(feet))hits.add(apply(player,0,guarding,24,false));
        if(move==Move.FALL&&tick>=23&&tick<=29&&feet.distance(pos(18))<=3.55+radius)
            hits.add(apply(player,0,guarding,42,false));
        for(Laser ray:lasers()){
            if(!ray.live)continue;
            Vec d=ray.to.sub(ray.from);
            double u=Math.max(0,Math.min(1,centre.sub(ray.from).dot(d)/Math.max(1e-12,d.dot(d))));
            if(centre.distance(ray.from.add(d.mul(u)))<=radius+ray.radius)
                hits.add(apply(player,ray.pulse,guarding,ray.power,move==Move.FUNNEL));
        }
        hits.removeIf(Objects::isNull);
        return List.copyOf(hits);
    }
}
