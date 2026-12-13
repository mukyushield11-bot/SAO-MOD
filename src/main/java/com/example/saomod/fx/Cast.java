package com.example.saomod.fx;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.example.saomod.ability.AbilityManager;
public final class Cast {
 record Job(ServerPlayer p,Object level,ItemStack item,ItemStack off,String key,Object state,int due,Method call,Object[] args){}
 static final Map<UUID,Job> queue=new HashMap<>();
 static final Map<String,Method> skills=new HashMap<>();
 static Map<?,?> states;
 static Field weapon;
 static {
  try{
   Class<?> c=AbilityManager.class;
   for(Method m:c.getDeclaredMethods())if(Set.of("startFullControl","startMemoryRelease","tryStartFrostMemory").contains(m.getName())){
    m.setAccessible(true);skills.put(m.getName(),m);
   }
   var f=c.getDeclaredField("STATES");f.setAccessible(true);states=(Map<?,?>)f.get(null);
   weapon=skills.get("startMemoryRelease").getParameterTypes()[1].getDeclaredField("weapon");weapon.setAccessible(true);
  }catch(ReflectiveOperationException e){throw new ExceptionInInitializerError(e);}
 }
 public static void full(ServerPlayer p,Object w,int t){begin(p,w,null,t,"startFullControl");}
 public static void memory(ServerPlayer p,Object s,int t){
  try{begin(p,weapon.get(s),s,t,"startMemoryRelease");}catch(IllegalAccessException e){throw new IllegalStateException(e);}
 }
 public static void frost(ServerPlayer p,int t){begin(p,"FROST_WHIP",null,t,"tryStartFrostMemory");}
 static void begin(ServerPlayer p,Object w,Object state,int t,String name){
  UUID id=p.getUUID();if(queue.containsKey(id))return;
  String k=w.toString();boolean frost=name.equals("tryStartFrostMemory");
  int c=switch(k){
   case "NIGHT_SKY"->0x9853ff;case "BLUE_ROSE"->0x32baff;case "RED_ROSE"->0xff2858;
   case "FRAGRANT_OLIVE"->0xffb723;case "TIME_PIERCING"->0x94acff;case "HEAVEN_PIERCING"->0xffed85;
   case "SCORCHING_FLAME"->0xff5013;case "BLACK_LILY"->0xbd40ed;case "TWIN_WING"->0x81e6ff;default->0x65ffd8;
  };
  queue.put(id,new Job(p,p.level(),p.getMainHandItem(),p.getOffhandItem(),k,state,t+40,skills.get(name),frost?new Object[]{p,t}:new Object[]{p,state==null?w:state,t}));
  Arts.send(p,state!=null||frost?"release":"enhance",c,40);
  // fix137: blade glows in the sword's colour through the cast and
  // the activation flash (bow / whip excluded, 雙翼刃 = both blades).
  if(!frost&&!k.equals("SCORCHING_FLAME"))
   AbilityManager.skillGlow(p,state!=null?55:70,k.equals("TWIN_WING")?3:1);
 }
 public static void clear(){queue.clear();}
 public static void tick(int t){
  for(Job j:new ArrayList<>(queue.values())){
   var p=j.p;var id=p.getUUID();
   if(!p.isAlive()||p.isRemoved()||p.isSpectator()||p.level()!=j.level||p.getMainHandItem()!=j.item||
      (j.key.equals("TWIN_WING")&&p.getOffhandItem()!=j.off)||states.get(id)!=j.state){
    queue.remove(id);if(!p.isRemoved())Arts.send(p,"cancel",0,0);continue;
   }
   if(t<j.due)continue;
   queue.remove(id);j.args[j.args.length-1]=t;
   try{j.call.invoke(null,j.args);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
  }
 }
}
