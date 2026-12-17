package com.example.saomod.entity.cube;

import java.util.*;

/** One server-thread instance per raid. X right, Y up, Z toward the entrance. */
public final class CubeFight {
    public static final int NPC_TICKS=72000;
    public static final String TARGET="834159672";
    public enum Phase { DOOR, INVULNERABLE, UNLOCK, VULNERABLE, DEFEAT, REMOVED }
    public enum Direction { LEFT, RIGHT, UP, DOWN }
    public enum Result { DOOR_LOCKED, BUSY, TURNING, HIT, LAST_ATTACK, FINISHED, INVALID }
    public record Move(int axis,int layer,int sign) {
        public Move {
            if(axis<0||axis>2||layer< -1||layer>1||(sign!=1&&sign!= -1))throw new IllegalArgumentException("move");
        }
        public Move inverse(){return new Move(axis,layer,-sign);}
    }
    public record Hit(int face,int row,int column) {}
    public record Pose(int piece,double x,double y,double z,double rx,double ry,double rz) {}
    public record Frame(Phase phase,int tick,int turnLength,Move active,int solvedFace,double hp,
                        double maxHp,UUID lastAttack,List<String> faces,List<Pose> poses) {}
    public record Page(String givens,String entries,int keyCell,boolean complete) {}
    private static final int[][] U={{1,0,0},{0,0,-1},{-1,0,0},{0,0,1},{1,0,0},{1,0,0}};
    private static final int[][] V={{0,1,0},{0,1,0},{0,1,0},{0,1,0},{0,0,-1},{0,0,1}};
    private static final int[][] N={{0,0,1},{1,0,0},{0,0,-1},{-1,0,0},{0,1,0},{0,-1,0}};
    private static final int[][] UNIT={{1,0,0},{0,1,0},{0,0,1}};
    private final int[][][] basis=new int[27][3][];
    private final int[][] pos=new int[27][];
    private final char[][] cells=new char[9][];
    private final boolean[] sealed=new boolean[9];
    private final int speed;
    private final double max;
    private int tick,npcTime,solvedFace=-1;
    private boolean npc;
    private Phase phase=Phase.DOOR;
    private Move move;
    private double hp;
    private UUID lastAttack;
    private static int[] start(int i){return new int[]{i%3-1,1-i/3%3,1-i/9};}
    private static int dot(int[] p,int[] q){return p[0]*q[0]+p[1]*q[1]+p[2]*q[2];}
    private static int index(int f,int[] p){return 4+dot(p,U[f])-3*dot(p,V[f]);}
    private static double smooth(double t){t=Math.min(1,Math.max(0,t));return t*t*(3-2*t);}
    public CubeFight(){this(2400,2);}
    public CubeFight(double maxHp,int speed){
        if(!(maxHp>0)||!Double.isFinite(maxHp)||(speed!=1&&speed!=2))throw new IllegalArgumentException();
        this.speed=speed;hp=max=maxHp;
        for(int i=0;i<27;i++){pos[i]=start(i);basis[i]=UNIT.clone();}
        for(int j=0;j<9;j++)cells[j]=Tablet.CLUES[j].toCharArray();
    }
    public Phase phase(){return phase;}
    public double hp(){return hp;}
    public int solvedFace(){return solvedFace;}
    public UUID lastAttack(){return lastAttack;}
    public int duration(){return 28/speed;}
    public Page page(int p){return new Page(Tablet.CLUES[p],new String(cells[p]),Tablet.INDEX[p],sealed[p]);}
    /** 0 erases. Inputs on the server thread share a board. */
    public boolean write(int p,int cell,int number){
        if(phase!=Phase.DOOR||p<0||p>8||cell<0||cell>=81||sealed[p]||
           number<0||number>9||Tablet.CLUES[p].charAt(cell)!='0')return false;
        cells[p][cell]=(char)('0'+number);return true;
    }
    public boolean submit(int p){
        if(phase!=Phase.DOOR||p<0||p>8||sealed[p]||!Tablet.ANSWERS[p].equals(new String(cells[p])))return false;
        sealed[p]=true;
        if(TARGET.equals(code())){phase=Phase.INVULNERABLE;npc=false;tick=0;}
        return true;
    }
    public String code(){
        StringBuilder b=new StringBuilder();
        for(int j=0;j<9;j++)b.append(sealed[j]?cells[j][Tablet.INDEX[j]]:'?');
        return b.toString();
    }
    public void requestNpc(boolean run){if(phase==Phase.DOOR)npc=run;}
    public int npcRemaining(){
        int q=0;for(boolean done:sealed)if(!done)q++;
        return Math.max(0,q*(NPC_TICKS/9)-npcTime);
    }
    public static Move map(Hit hit,Direction d){
        if(!valid(hit)||d==null)throw new IllegalArgumentException();
        int f=hit.face;
        boolean row=d==Direction.LEFT||d==Direction.RIGHT;
        int[] axis=row?V[f]:U[f];int i=axis[0]!=0?0:axis[1]!=0?1:2;
        int dir=(d==Direction.LEFT||d==Direction.UP)?-1:1;
        return new Move(i,(row?1-hit.row:hit.column-1)*axis[i],dir*axis[i]);
    }
    private static boolean valid(Hit h){
        return h!=null&&h.face>=0&&h.face<6&&h.row>=0&&h.row<3&&h.column>=0&&h.column<3;
    }
    /** Pass a server-validated surface impact relative to the current visual center in blocks. */
    public static Hit locate(double x,double y,double z){
        double[] p={x,y,z};
        if(!Double.isFinite(x+y+z))return null;
        int f=0;double max=-Double.MAX_VALUE;
        for(int i=0;i<6;i++){double t=0;for(int j=0;j<3;j++)t+=N[i][j]*p[j];if(t>max){f=i;max=t;}}
        if(max<5.75||max>6.15)return null;
        double a=0,b=0;for(int j=0;j<3;j++){a+=p[j]*U[f][j];b+=p[j]*V[f][j];}
        int col=a< -2?0:a<2?1:2,row=b>2?0:b> -2?1:2;
        return new Hit(f,row,col);
    }
    public Result strike(UUID player,Hit hit,Direction dir,double amount){
        if(player==null||!valid(hit)||dir==null||!(amount>0)||!Double.isFinite(amount))return Result.INVALID;
        if(phase==Phase.DOOR)return Result.DOOR_LOCKED;
        if(phase==Phase.DEFEAT||phase==Phase.REMOVED)return Result.FINISHED;
        if(move!=null||phase==Phase.UNLOCK)return Result.BUSY;
        if(phase==Phase.INVULNERABLE){
            move=map(hit,dir);tick=0;return Result.TURNING;
        }
        hp=Math.max(0,hp-amount);
        if(hp>0)return Result.HIT;
        phase=Phase.DEFEAT;lastAttack=player;tick=0;return Result.LAST_ATTACK;
    }
    private static int[] quarter(int[] a,Move m){
        int[] p=a.clone();int j=(m.axis+1)%3,k=(m.axis+2)%3;
        p[j]=-a[k]*m.sign;p[k]=a[j]*m.sign;return p;
    }
    public void tick(){
        if(phase==Phase.DOOR){
            if(npc&&++npcTime>=NPC_TICKS/9){
                npcTime=0;
                for(int j=0;j<9;j++)if(!sealed[j]){cells[j]=Tablet.ANSWERS[j].toCharArray();submit(j);break;}
            }
        } else if(phase==Phase.INVULNERABLE&&move!=null){
            if(++tick<duration())return;
            for(int i=0;i<27;i++)if(pos[i][move.axis]==move.layer){
                pos[i]=quarter(pos[i],move);
                for(int j=0;j<3;j++)basis[i][j]=quarter(basis[i][j],move);
            }
            tick=0;move=null;solvedFace=faces().indexOf(TARGET);
            if(solvedFace>=0)phase=Phase.UNLOCK;
        } else if(phase==Phase.UNLOCK&&++tick>=duration()){
            phase=Phase.VULNERABLE;tick=0;
        } else if(phase==Phase.DEFEAT&&++tick>=34/speed){
            phase=Phase.REMOVED;
        }
    }
    public List<String> faces(){
        char[][] out=new char[6][9];
        for(int i=0;i<27;i++){
            int[] a=start(i);
            for(int f=0;f<6;f++)if(dot(a,N[f])==1){
                int k=N[f][0]!=0?0:N[f][1]!=0?1:2;
                for(int h=0;h<6;h++)if(dot(basis[i][k],N[h])==N[f][k]){
                    out[h][index(h,pos[i])]=Tablet.FACE[f].charAt(index(f,a));break;
                }
            }
        }
        return Arrays.stream(out).map(String::new).toList();
    }
    private double[] rotate(int[] a,double t,boolean active){
        double[] p={a[0],a[1],a[2]};
        if(active){
            int j=(move.axis+1)%3,k=(move.axis+2)%3;
            double r=t*move.sign*Math.PI/2,c=Math.cos(r),s=Math.sin(r);
            p[j]=a[j]*c-a[k]*s;p[k]=a[j]*s+a[k]*c;
        }
        return p;
    }
    /** Absolute transform channels as used in the supplied animation JSON, degrees and model units.
        Recompute from fractional progress. Do not linearly mix Euler angles across wrapping points. */
    public Frame frame(double partial){
        double t=smooth(((tick+Math.min(1,Math.max(partial,0)))*speed-4)/20);
        double spread=move==null?0:7.68*Math.sin(t*Math.PI);
        if(phase==Phase.UNLOCK)spread=11*Math.sin(Math.PI*t);
        if(phase==Phase.DEFEAT)spread=23*smooth((tick+partial)*speed/27);
        List<Pose> poses=new ArrayList<>(27);
        for(int i=0;i<27;i++){
            boolean active=move!=null&&pos[i][move.axis]==move.layer;
            double[] a=rotate(basis[i][0],t,active),b=rotate(basis[i][1],t,active),c=rotate(basis[i][2],t,active);
            double[] p=rotate(pos[i],t,active);
            double ry=Math.asin(Math.max(-1,Math.min(1,-a[2]))),rx,rz;
            if(Math.abs(a[2])>.999999999){rx=0;rz=Math.atan2(-b[0],b[1]);}
            else {rx=Math.atan2(b[2],c[2]);rz=Math.atan2(a[1],a[0]);}
            poses.add(new Pose(i,-p[0]*spread,p[1]*spread,-p[2]*spread,Math.toDegrees(rx),Math.toDegrees(ry),Math.toDegrees(rz)));
        }
        return new Frame(phase,tick,duration(),move,solvedFace,hp,max,lastAttack,faces(),List.copyOf(poses));
    }
}
