package com.example.saomod.entity.illfang;

import java.util.*;

/**
 * Single-entity deterministic controller. Call on the logical server at 20 Hz.
 * Coordinates are in blocks, damage is in HP. The host owns entities, collisions and HP.
 */
public final class IllfangFight {
    public static final int GUARD_COUNT=3, BOSS_HP=800, SENTINEL_HP=32;
    public static final double DEFAULT_THRESHOLD=.25;
    public enum Rig {
        AXE("illfang_axe"), NODACHI("illfang_nodachi"), SENTINEL("ruin_sentinel");
        public final String id;
        Rig(String id) {this.id=id;}
    }
    public enum Move {
        IDLE, WALK, CHOP, BASH, DISCARD, DRAW, CLEAVE, SENSHA, STAB, BLOCK;
        public boolean neutral(){return this==IDLE||this==WALK;}
        public int length(Rig rig){
            return switch(this) {
                case IDLE -> rig==Rig.SENTINEL ? 52:60;
                case WALK -> rig==Rig.SENTINEL ? 26:32;
                case CHOP,CLEAVE -> 46;
                case BASH,STAB,BLOCK -> 36;
                case DISCARD -> 18;
                case DRAW -> 26;
                case SENSHA -> 68;
            };
        }
    }
    public record Pos(double x,double y,double z){
        public Pos {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("position");
        }
        public static final Pos ZERO=new Pos(0,0,0);
        public Pos add(Pos v){return new Pos(x+v.x,y+v.y,z+v.z);}
        public Pos sub(Pos v){return new Pos(x-v.x,y-v.y,z-v.z);}
        public Pos times(double a){return new Pos(x*a,y*a,z*a);}
        public double horizontal(){return Math.hypot(x,z);}
        public Pos heading(Pos fallback){double d=horizontal();return d>1e-6?new Pos(x/d,0,z/d):fallback;}
        public double dot(Pos p){return x*p.x+z*p.z;}
    }
    /** Only pass live, hostile, attackable players with clear line of sight. */
    public record Player(UUID id,Pos feet){
        public Player {Objects.requireNonNull(id);Objects.requireNonNull(feet);}
    }
    public record Input(Pos feet,double hp,double maxHp,boolean onGround,List<Player> players){
        public Input {
            Objects.requireNonNull(feet); players=List.copyOf(players);
            if(!(maxHp>0 && Double.isFinite(maxHp) && Double.isFinite(hp)))throw new IllegalArgumentException("HP");
        }
    }
    public record Hit(UUID player,int damage,double knockback,Move source) {}
    public record Step(Rig rig,Move move,int tick,Pos facing,Pos requestedMove,List<Hit> hits,boolean dead) {
        public String clip(){return "animation."+rig.id+"."+move.name().toLowerCase(Locale.ROOT);}
        /** Apply to incoming frontal damage on the indicated block frames only. */
        public double incomingMultiplier(Pos directionToSource) {
            if(!dead && move==Move.BLOCK && tick>=8 && tick<28 &&
                facing.dot(directionToSource.heading(Pos.ZERO))>=.5)return .35;
            return 1;
        }
    }
    /** Persist one Snapshot per actor. The guard mask records past spawn success, not live count. */
    public record Snapshot(int slot,double threshold,Rig rig,Move move,int age,Pos facing,
                           int spawnMask,int recovery,int spinCD,int pattern,Set<UUID> alreadyHit,boolean dead) {
        public Snapshot { alreadyHit=Set.copyOf(alreadyHit); }
    }
    @FunctionalInterface public interface Spawn {
        /** Use the encounter ID plus slot for deduplication. Return true if present or created. */
        boolean create(int slot,Pos proposedFeet,int maximumHp);
    }
    private final int slot;
    private final double threshold;
    private final Set<UUID> alreadyHit=new HashSet<>();
    private int spawnMask,age,recovery,spinCD,pattern;
    private Rig rig;
    private Move move=Move.IDLE;
    private Pos facing=new Pos(0,0,-1);
    private boolean dead;

    private IllfangFight(int slot,double threshold) {
        if(slot < -1 || slot>=GUARD_COUNT || !(threshold>0&&threshold<1))throw new IllegalArgumentException();
        this.slot=slot;this.threshold=threshold;
        rig=slot<0?Rig.AXE:Rig.SENTINEL;
        recovery=slot<0?0:slot*7;
    }
    public static IllfangFight boss(){return boss(DEFAULT_THRESHOLD);}
    public static IllfangFight boss(double hpFraction){return new IllfangFight(-1,hpFraction);}
    public static IllfangFight sentinel(int slot){if(slot<0)throw new IllegalArgumentException();return new IllfangFight(slot,DEFAULT_THRESHOLD);}
    public Snapshot snapshot(){
        return new Snapshot(slot,threshold,rig,move,age,facing,spawnMask,recovery,spinCD,pattern,alreadyHit,dead);
    }
    public static IllfangFight restore(Snapshot s){
        IllfangFight c=new IllfangFight(s.slot,s.threshold);
        if((s.slot>=0)!=(s.rig==Rig.SENTINEL)||s.age<0||s.age>s.move.length(s.rig))throw new IllegalArgumentException();
        c.rig=s.rig; c.move=s.move; c.age=s.age; c.facing=s.facing;
        c.spawnMask=s.spawnMask; c.recovery=s.recovery; c.spinCD=s.spinCD;
        c.pattern=s.pattern; c.alreadyHit.addAll(s.alreadyHit); c.dead=s.dead;return c;
    }
    /** Call on encounter start, then retry only until all three placements succeeded. */
    public boolean placeGuards(Pos origin,Spawn spawner) {
        if(slot>=0 || dead)return false;
        Pos[] offsets={new Pos(-5.2,0,-2.3),new Pos(4.2,0,-3.4),new Pos(6.3,0,-.3)};
        for(int i=0;i<GUARD_COUNT;i++){
            int bit=1<<i;
            if((spawnMask&bit)==0 && spawner.create(i,origin.add(offsets[i]),SENTINEL_HP))spawnMask|=bit;
        }
        return spawnMask==7;
    }
    private void begin(Move next){move=next;age=0;alreadyHit.clear();}
    private void finish(){
        if(age<move.length(rig))return;
        if(move.neutral()){age=0;return;}
        if(move==Move.DISCARD){rig=Rig.NODACHI;begin(Move.DRAW);return;}
        recovery=move==Move.DRAW?5:move==Move.SENSHA?24:slot>=0?16:12;
        begin(Move.IDLE);
    }
    /** Two distinct attackers at least 90 degrees apart inside the sweep. */
    private static boolean surrounded(List<Player> players,Pos center){
        for(int i=0;i<players.size();i++){
            Player a=players.get(i);Pos p=a.feet.sub(center);
            if(p.horizontal()>6||p.horizontal()<.01||Math.abs(p.y)>1.8)continue;
            for(int j=i+1;j<players.size();j++){
                Player b=players.get(j);Pos q=b.feet.sub(center);
                if(!a.id.equals(b.id) && q.horizontal()<=6 && q.horizontal()>=.01 &&
                    Math.abs(q.y)<=1.8 && p.dot(q)<=0)return true;
            }
        }
        return false;
    }
    private Pos choose(Input in){
        Player target=null;double range=32.0;
        for(Player p:in.players){
            Pos delta=p.feet.sub(in.feet);
            if(Math.abs(delta.y)<=1.8 && delta.horizontal()<range){target=p;range=delta.horizontal();}
        }
        Move next=Move.IDLE;
        if(target!=null){
            facing=target.feet.sub(in.feet).heading(facing);
            if(rig==Rig.NODACHI && recovery==0 && spinCD==0 && surrounded(in.players,in.feet)){
                next=Move.SENSHA;spinCD=180;
            } else if(range>(rig==Rig.AXE?3.85:rig==Rig.NODACHI?5.65:3.15)) {
                next=Move.WALK;
            } else if(recovery==0){
                next=switch(rig){
                    case AXE -> range<=3.25 && pattern%2==1?Move.BASH:Move.CHOP;
                    case NODACHI -> Move.CLEAVE;
                    case SENTINEL -> (pattern+slot)%3==2?Move.BLOCK:Move.STAB;
                };
                pattern++;
            }
        }
        if(move!=next)begin(next);
        return move==Move.WALK?facing.times(slot<0?.084:.122):Pos.ZERO;
    }
    // Centers of the seven sectors follow the animated blade tip in local space.
    private static final double[] ANGLES={28,-34,-97,-158,-218,-277,-337};
    private boolean contact(Pos delta,int t) {
        double range=delta.horizontal(),front=facing.dot(delta);
        double side=facing.z*delta.x-facing.x*delta.z;
        if(Math.abs(delta.y)>1.8)return false;
        return switch(move){
            case CHOP -> t==24 && range<=4.25 && front>=0 && Math.abs(side)<=1.62;
            case BASH -> t==16 && range<=3.45 && front>=0 && Math.abs(side)<=1.85;
            case CLEAVE -> t==24 && range<=6.15 && front>=.45*range;
            case STAB -> t==18 && range<=3.5 && front>=0 && Math.abs(side)<=.87;
            case SENSHA -> {
                if(range>6 || t<22 || t>46 || (t-22)%4!=0)yield false;
                double angle=Math.toDegrees(Math.atan2(side,front));
                yield Math.abs(Math.IEEEremainder(angle-ANGLES[(t-22)/4],360))<=33;
            }
            default -> false;
        };
    }
    private List<Hit> impacts(Input in){
        int damage=switch(move){
            case CHOP -> 10; case BASH -> 5; case CLEAVE -> 13; case SENSHA -> 16;case STAB -> 4; default -> 0;
        };
        if(damage==0)return List.of();
        List<Hit> hits=new ArrayList<>();
        for(Player p:in.players){
            if(contact(p.feet.sub(in.feet),age)&&alreadyHit.add(p.id))
                hits.add(new Hit(p.id,damage,move==Move.BASH?1.65:move==Move.SENSHA?1.25:.5,move));
        }
        return List.copyOf(hits);
    }
    public Step tick(Input in){
        if(dead || in.hp<=0){
            dead=true;return new Step(rig,Move.IDLE,0,facing,Pos.ZERO,List.of(),true);
        }
        if(recovery>0)recovery--;
        if(spinCD>0)spinCD--;
        finish();
        // Latch on the very first low-HP tick. Check before any axe strike event.
        if(rig==Rig.AXE && move!=Move.DISCARD && in.hp<=in.maxHp*threshold)begin(Move.DISCARD);
        Pos delta=Pos.ZERO;
        if(!in.onGround){
            if(move!=Move.DISCARD && move!=Move.DRAW)begin(Move.IDLE);
        }else if(move.neutral())delta=choose(in);
        Step result=new Step(rig,move,age,facing,delta,in.onGround?impacts(in):List.of(),false);
        age++;
        return result;
    }
}
