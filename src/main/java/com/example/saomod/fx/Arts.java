package com.example.saomod.fx;
import net.minecraft.world.entity.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.*;
import com.example.saomod.network.ModNetwork;
import java.util.*;
public record Arts(int id,UUID uuid,String kind,int rgb,int life) {
 public static void register(int index){
  ModNetwork.CHANNEL.registerMessage(index,Arts.class,(a,b)->{
   b.writeInt(a.id);b.writeLong(a.uuid.getMostSignificantBits());b.writeLong(a.uuid.getLeastSignificantBits());b.writeInt(a.rgb);b.writeInt(a.life);
   byte[] t=a.kind.getBytes(java.nio.charset.StandardCharsets.US_ASCII);b.writeByte(t.length);b.writeBytes(t);
  },Arts::decode,(a,s)->{var ctx=s.get();ctx.enqueueWork(()->Bloom.accept(a));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 }
 static Arts decode(FriendlyByteBuf b){
  int id=b.readInt();UUID u=new UUID(b.readLong(),b.readLong());int color=b.readInt(),life=b.readInt();
  byte[] t=new byte[b.readUnsignedByte()];b.readBytes(t);return new Arts(id,u,new String(t,java.nio.charset.StandardCharsets.US_ASCII),color,life);
 }
 static void send(Entity e,String k,int c,int duration){
  ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->e),new Arts(e.getId(),e.getUUID(),k,c,duration));
 }
 /** fix147/148: self-centred area art -- one big system window over
  *  the whole disc within radius of the user (Bloom.field). The radius
  *  rides in the top byte of rgb; the low 24 bits stay the colour. */
 public static void field(Entity e,int radius,int color,int duration){
  send(e,"field",(radius<<24)|(color&0xffffff),duration);
 }
 /** fix147: art ended early (unequip etc.) -- drop its field now
  *  instead of waiting for the refresh life to run out. */
 public static void cancel(Entity e){send(e,"cancel",0,0);}
 public static void vines(ServerLevel l,LivingEntity e,ParticleOptions p){
  if(!(p instanceof DustParticleOptions d))return;
  var c=d.getColor();
  send(e,c.x<.2?"root":"rose",((int)(255*c.x)<<16)|((int)(255*c.y)<<8)|(int)(255*c.z),7);
 }
 public static void pulse(Entity e,Enum<?> w,int now,int release){
  if(now%5==0&&Set.of("HEAVEN_PIERCING","FRAGRANT_OLIVE","BLACK_LILY","TWIN_WING","SCORCHING_FLAME").contains(w.name()))send(e,w.name(),release,7);
 }
 public static void mark(Entity e,String k){
  if((k.equals("shield")||k.equals("charge"))&&e.tickCount%4!=0)return;
  send(e,k,0,k.equals("future")?100:k.equals("combo")?7:k.equals("shield")||k.equals("charge")?6:24);
 }

 public static Entity check(Entity e,boolean solus,UUID owner,UUID victim,Map<UUID,Map<UUID,Float>> maps){
  if(!solus)return e;
  var remaining=maps.get(owner);
  return remaining!=null&&remaining.getOrDefault(victim,50f)<50?e:null;
 }
 public static void ninth(LivingEntity target,ServerLevel l,LivingEntity player,net.minecraft.world.phys.Vec3 center){
  if(target!=null)return;
  var a=new net.minecraft.world.entity.projectile.Arrow(l,player);
  a.setPos(center.x,center.y+14,center.z);
  a.setDeltaMovement(0,-1.2,0);a.setSecondsOnFire(100);a.setBaseDamage(6);
  a.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.CREATIVE_ONLY;
  l.addFreshEntity(a);
 }

}
