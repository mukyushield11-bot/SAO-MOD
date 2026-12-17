package com.example.saomod.aincrad;

import com.example.saomod.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import java.util.concurrent.ConcurrentHashMap;
import static com.example.saomod.aincrad.R6Grid.*;

/** Called only for terrain generation. No neighbour chunk loads or rewriting player builds. */
public final class R6Map {
    private static final ConcurrentHashMap<Integer,BlockState[]> STATES=new ConcurrentHashMap<>();
    private static BlockState[] palette(int id){
        return STATES.computeIfAbsent(id,key->{
            String[] p=floor(key).palette;
            BlockState[] out=new BlockState[p.length];
            for(int i=0;i<p.length;i++){
                String name=p[i];
                ResourceLocation rid=new ResourceLocation("minecraft",name);
                Block block=BuiltInRegistries.BLOCK.getOptional(rid).orElseThrow(()->new IllegalArgumentException("Unknown R6 block "+rid));
                BlockState s=block.defaultBlockState();
                if(block instanceof LeavesBlock)s=s.setValue(LeavesBlock.PERSISTENT,true);
                if(block instanceof CropBlock crop)s=crop.getStateForAge(crop.getMaxAge());
                out[i]=s;
            }
            return out;
        });
    }
    static BlockPos pos(int f,int[] xyz){
        Floor m=floor(f);
        return new BlockPos(m.x()+xyz[0],Y0+xyz[1],m.z()+xyz[2]);
    }
    static boolean nearRoom(ServerPlayer p,int f,boolean wide){
        Floor m=floor(f);BlockPos c=pos(f,m.boss);
        double dist=Math.hypot(p.getX()-c.getX()-.5,p.getZ()-c.getZ()-.5);
        return dist <= (wide ? m.radius+2 : m.radius-3) && p.getY()>=c.getY()-3 && p.getY()<=c.getY()+28;
    }
    private static boolean at(int[] point,int x,int z){return point!=null&&point[0]==x&&point[2]==z;}
    public static void generate(ChunkAccess chunk){
        int minX=chunk.getPos().getMinBlockX(),minZ=chunk.getPos().getMinBlockZ();
        int f=locate(minX,minZ);
        if(f<1)return;
        Floor m=floor(f);int x0=minX-m.x(),z0=minZ-m.z();
        if(x0>m.r||x0+15< -m.r||z0>m.r||z0+15< -m.r)return;
        if(chunk.getMinBuildHeight()>-104 || chunk.getMaxBuildHeight()<260)
            throw new IllegalStateException("R6 dimension height does not match map");
        R6Grid grid=open(f);
        BlockState[] blocks=palette(f);
        R6Grid lower=(f==1&&x0<=165&&x0+15>=5&&z0<=-98&&z0+15>=-258)?open(0):null;
        BlockState[] black=lower==null?null:palette(0);
        byte[] c=new byte[m.h],b=new byte[184];
        BlockPos.MutableBlockPos at=new BlockPos.MutableBlockPos();
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            int X=m.x()+x,Z=m.z()+z;
            int top=grid.read(x,z,c);
            boolean basement=lower!=null&&Math.abs(x-85)<=80&&Math.abs(z+178)<=80;
            if(basement)lower.read(x-85,z+178,b);
            for(int y=basement?-156:0;y<Math.max(top,basement?28:0);y++){
                BlockState s=y>=0?blocks[c[y]&255]:Blocks.AIR.defaultBlockState();
                if(basement&&y<28){
                    int code=b[y+156]&255;
                    // Merge the underground, preserving the surface except for the actual entrance shaft.
                    if(code!=0 || y<0 || (y<=12&&((Math.abs(x-85)<=2&&z>=-198&&z<=-178)
                        || (x>=83&&x<=108&&Math.abs(z+197)<=2))))
                        s=black[code];
                }
                if(f==55&&x==-215&&y==23&&z==-195)s=ModBlocks.WHITE_WYRM_DUNG_BLOCK.get().defaultBlockState();
                if(s.isAir())continue;
                if(s.getBlock() instanceof DoorBlock && y>0 && blocks[c[y-1]&255].getBlock()==s.getBlock())
                    s=s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
                chunk.setBlockState(at.set(X,Y0+y,Z),s,false);
                if(s.hasBlockEntity()){
                    var tag=new net.minecraft.nbt.CompoundTag();
                    tag.putInt("x",X);tag.putInt("y",Y0+y);tag.putInt("z",Z);tag.putString("id","DUMMY");
                    chunk.setBlockEntityNbt(tag);
                }
            }
            if(at(m.gate,x,z))chunk.setBlockState(pos(f,m.gate),ModBlocks.AINCRAD_GATE.get().defaultBlockState(),false);
            if(at(m.next,x,z))chunk.setBlockState(pos(f,m.next),ModBlocks.AINCRAD_GATE.get().defaultBlockState(),false);
        }
    }
    static void seal(ServerLevel level,int f,boolean close){
        Floor m=floor(f);
        if(m.door==null)return;
        BlockPos door=pos(f,m.door);
        boolean alongX=Math.abs(m.boss[0]-m.door[0])>Math.abs(m.boss[2]-m.door[2]);
        Block marker=ModBlocks.dungeonWallFor(Blocks.POLISHED_BLACKSTONE_BRICKS);
        for(int i=-2;i<=2;i++)for(int h=1;h<=6;h++){
            BlockPos p=door.offset(alongX?0:i,h,alongX?i:0);
            if(close&&level.getBlockState(p).isAir())level.setBlock(p,marker.defaultBlockState(),2);
            if(!close&&level.getBlockState(p).is(marker))level.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
}
