package com.example.saomod.aincrad;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** R6 package columns are ordered Z, X, Y. The public coordinate order is X, Y, Z. */
public final class R6Grid {
    public static final int X0=131072, GAP=2048, Y0=52;
    public static final class Floor {
        public int id,r,h,blocks,radius;
        public String name,theme;
        public String[] palette;
        public int[] entry,gate,boss,next,safe,door;
        public int[][] ring,chests;
        public int x(){ return X0 + ((id-1)%10)*GAP; }
        public int z(){ return ((id-1)/10)*GAP; }
        public boolean protectedArea(double x, double z){
            if (id==100) return false;
            if (Math.hypot(x-gate[0],z-gate[2])<=10) return true;
            if (ring.length==0) return safe.length==4 && Math.abs(x-safe[0])<=safe[2] && Math.abs(z-safe[1])<=safe[3];
            boolean hit=false;
            for(int i=0,j=ring.length-1;i<ring.length;j=i++){
                int[] a=ring[i],b=ring[j];
                if ((a[1]>z)!=(b[1]>z) && x < a[0]+(z-a[1])*(b[0]-a[0])/(b[1]-a[1])) hit=!hit;
            }
            return hit;
        }
    }
    private static InputStream resource(String key) {
        return Objects.requireNonNull(R6Grid.class.getResourceAsStream("/data/saomod/r6/"+key),key);
    }
    private static final Floor[] FLOORS;
    static {
        try (Reader in=new InputStreamReader(resource("floors.json"),StandardCharsets.UTF_8)){
            FLOORS=new Gson().fromJson(in,Floor[].class);
            if(FLOORS.length!=101)throw new IOException("incomplete R6 atlas");
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static Floor floor(int f){return FLOORS[f];}
    public static int locate(int x,int z){
        int a=Math.floorDiv(x-X0+GAP/2,GAP),b=Math.floorDiv(z+GAP/2,GAP);
        return a<0||a>=10||b<0||b>=10 ? -1 : 1+a+10*b;
    }
    private static final LinkedHashMap<Integer,R6Grid> CACHE = new LinkedHashMap<>(8,.75f,true);
    public static synchronized R6Grid open(int f){
        R6Grid g=CACHE.get(f);
        if(g==null){
            g=new R6Grid(f);
            CACHE.put(f,g);
            if(CACHE.size()>4)CACHE.remove(CACHE.keySet().iterator().next());
        }
        return g;
    }
    private final byte[][] columns;
    private final int[] offsets;
    public final Floor meta;
    public final long blocks;

    private static int number(String token,int from,int to){
        if(from>=to)throw new IllegalArgumentException("Empty R6 number");
        return Integer.parseInt(token,from,to,10);
    }

    // Terrain is declarative text. The only values in a column are heights and palette IDs.
    private R6Grid(int f){
        meta=floor(f);
        int n=2*meta.r+1;
        offsets=new int[n*n];
        List<byte[]> columnTypes=new ArrayList<>();
        List<Integer> counts=new ArrayList<>();
        long count=0;
        int row=0, pos=0;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(resource(f+".txt"),StandardCharsets.US_ASCII))){
            String line;
            while((line=reader.readLine())!=null){
                if(line.startsWith("#")) continue;
                if(line.startsWith("column ")){
                    int end=line.indexOf(' ',7);
                    if(row!=0||number(line,7,end)!=columnTypes.size())throw new IOException("Bad terrain column index");
                    int height=0,solid=0;
                    ByteArrayOutputStream column=new ByteArrayOutputStream();
                    if(!line.endsWith(" -")){
                        int begin=end+1;
                        while(begin<line.length()){
                            int split=line.indexOf('*',begin),stop=line.indexOf(',',split);
                            if(stop==-1)stop=line.length();
                            int span=number(line,begin,split),id=number(line,split+1,stop);
                            if(span<1||span>255||id<0||id>=meta.palette.length||id>255||(height+=span)>meta.h)
                                throw new IOException("Invalid R6 material or height");
                            if(id!=0)solid+=span;
                            column.write(span);column.write(id);begin=stop+1;
                        }
                    }
                    column.write(0);columnTypes.add(column.toByteArray());counts.add(solid);
                }else if(line.startsWith("z ")){
                    int end=line.indexOf(' ',2);
                    if(row>=n||number(line,2,end)!=row-meta.r)throw new IOException("Invalid terrain row");
                    int begin=end+1,limit=pos+n;
                    while(begin<line.length()){
                        int stop=line.indexOf(' ',begin);
                        if(stop==-1)stop=line.length();
                        int split=begin;
                        while(split<stop&&line.charAt(split)!='*')split++;
                        int span=split==stop?1:number(line,begin,split);
                        int type=number(line,split==stop?begin:split+1,stop);
                        if(type<0||type>=columnTypes.size()||span<1||span>limit-pos)throw new IOException("Invalid terrain run");
                        Arrays.fill(offsets,pos,pos+span,type);pos+=span;
                        count+=(long)span*counts.get(type);
                        begin=stop+1;
                    }
                    if(pos!=limit)throw new IOException("Invalid terrain width");
                    row++;
                }else throw new IOException("Unknown map record");
            }
            if(row!=n||count!=meta.blocks)throw new IOException("R6 size mismatch "+f);
        }catch(IOException e){throw new UncheckedIOException(e);}
        columns=columnTypes.toArray(byte[][]::new);
        blocks=count;
    }
    /** Clears and decodes one column into caller-owned scratch memory. */
    public int read(int x,int z,byte[] column){
        Arrays.fill(column,(byte)0);
        int r=meta.r;
        if(x < -r || x>r || z < -r || z>r)return 0;
        byte[] runs=columns[offsets[(z+r)*(2*r+1)+x+r]];
        int p=0,y=0;
        while(runs[p]!=0){
            int end=y+(runs[p++]&255);
            byte code=runs[p++];
            if(code!=0)Arrays.fill(column,y,end,code);
            y=end;
        }
        return y;
    }
}
