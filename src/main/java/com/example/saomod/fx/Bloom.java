package com.example.saomod.fx;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import static java.lang.Math.*;

public final class Bloom {
 record Trace(Arts art,long start,long end){}
 static final Map<String,Trace> active=new LinkedHashMap<>();
 static Object world;
 static void sync(Object level){if(world!=level){active.clear();world=level;}}
 static void accept(Arts a){
  var l=Minecraft.getInstance().level;sync(l);if(l==null)return;
  long t=l.getGameTime();String key=a.id()+":"+a.kind();
  if(a.kind().equals("cancel")){active.remove(a.id()+":enhance");active.remove(a.id()+":release");active.remove(a.id()+":field");return;}
  Trace old=active.get(key);
  if(active.size()>=512&&old==null)active.remove(active.keySet().iterator().next());
  active.put(key,new Trace(a,old==null||old.end<t||a.kind().equals("combo")||a.kind().equals("future")?t:old.start,t+a.life()));
 }
 static final RenderType TYPE=RenderType.entityTranslucent(new ResourceLocation("minecraft","textures/block/white_concrete.png"));
 static VertexConsumer buf; static Matrix4f mat;
 static void v(double[] p,int c){
  buf.vertex(mat,(float)p[0],(float)p[1],(float)p[2]).color((c>>16)&255,(c>>8)&255,c&255,245).uv(.5f,.5f).overlayCoords(655360).uv2(15728880).normal(0,1,0).endVertex();
 }
 static double[] pt(double r,double a,double y){return new double[]{r*cos(a),y,r*sin(a)};}
 static void rod(double[] p,double[] q,double w,int c){
  double x=q[0]-p[0],y=q[1]-p[1],z=q[2]-p[2],len=sqrt(x*x+y*y+z*z);
  if(len<1e-5)return;
  x/=len;y/=len;z/=len;
  double h=hypot(x,z),a=h<1e-6?1:z/h,b=h<1e-6?0:-x/h;
  double[] u={a*w,0,b*w},t={y*b*w,(z*a-x*b)*w,-y*a*w};
  double[][] l=new double[4][3],r=new double[4][3];
  for(int i=0;i<4;i++)for(int j=0;j<3;j++){
   double k=(i<2?1:-1)*u[j]+(i==0||i==3?1:-1)*t[j];
   l[i][j]=p[j]+k;r[i][j]=q[j]+k;
  }
  for(int i=0;i<4;i++){
   int j=(i+1)%4,d=i%2==0?c:((c&0xfcfcfc)>>>2)*3;
   v(l[i],d);v(l[j],d);v(r[j],d);v(r[i],d);
  }
 }
 static void draw(Entity e,Trace f,double time,Vec3 pos,Vec3 camera){
  Arts a=f.art;double age=time-f.start,t=time*.09,H=e.getBbHeight(),R=e.getBbWidth()*.64+.09;
  if(a.kind().equals("enhance")||a.kind().equals("release")){system(e,f,age);return;}
  if(a.kind().equals("field")){field(e,f,age,time,pos,camera);return;}
  switch(a.kind()){
   case "root","rose" -> {
    boolean black=a.kind().equals("root");int color=black?0x20162c:a.rgb();
    double w=min(.085,.025+.024*R);
    for(int j=0;j<3;j++){
     double[] p=pt(R*1.5,j*2.094,.02);
     for(int i=1;i<=min(22,3+age*2);i++){
      double k=i/22.,angle=j*2.094+(j==1?-1:1)*k*8.7;
      double[] q=pt(R*(1+.07*sin(i*4+j)),angle,H*k*.98);
      rod(p,q,w,color);
      if(i%4==2){
       double[] tip=pt(R+.17,angle+.15,q[1]+.15);
       rod(q,tip,w*.6,black?0x49335c:0x28766c);
       if(!black)for(int m=0;m<5;m++){
        double u=m*1.257;
        rod(tip,new double[]{tip[0]+.1*cos(u),tip[1]+.068+.045*sin(u),tip[2]+.1*sin(u)},.037,m==2?0xffe6ce:color);
       }
       else rod(tip,pt(R+.23,angle-.05,q[1]+.26),w*.32,0x9567ca);
      }
      p=q;
     }
    }
   }
   case "combo","future" -> {
    double z=f.start%2==0?1:-1;
    double b=a.kind().equals("combo")?.055:.022+.012*sin(t*4);
    for(int i=-7;i<=7;i++){
     double x=i*.165;
     rod(new double[]{x,H*.53+z*x*.55,R-.38*x*x},new double[]{x+.17,H*.53+z*(x+.17)*.55,R-.38*pow(x+.17,2)},b*(1-abs(i)/9.),a.kind().equals("combo")?0xff8bce:0xbdeaff);
    }
   }
   case "shield" -> {
    var look=e.getLookAngle();double x=look.x,z=look.z,y=look.y,yaw=atan2(-x,z);
    for(int j=0;j<64;j++){
     double angle=j*2.4+t,rad=sqrt(j/64.)*1.22,u=rad*cos(angle),h=rad*sin(angle);
     double[] p={x*1.24+u*cos(yaw)+y*h*sin(yaw),1.27+y*1.24+h*hypot(x,z),z*1.24+u*sin(yaw)-y*h*cos(yaw)};
     rod(p,new double[]{p[0]+.17*cos(yaw+angle),p[1]+.13*sin(angle),p[2]+.17*sin(yaw+angle)},.048,j%3==0?0xffed89:0xffad21);
    }
   }
   case "HEAVEN_PIERCING" -> {
    if(a.rgb()==1){
     rod(new double[]{0,H-.12,0},new double[]{0,H+.2,0},.048,0x62348c);
     rod(new double[]{0,H+.2,0},new double[]{0,3.02,0},.075,0xffffef);
     rod(new double[]{0,3.02,0},new double[]{0,3.17,0},.04,0xffed90);
     for(int j:new int[]{-1,1}){
      rod(new double[]{.08*j,H+.2,0},new double[]{.30*j,H+.32,0},.034,0xffcd42);
      rod(new double[]{.08*j,H+.2,0},new double[]{.30*j,H+.08,0},.034,0xffcd42);
     }
     rod(new double[]{-.32,H+.19,0},new double[]{.32,H+.19,0},.047,0xffb42b);
     for(int j=0;j<8;j++)rod(pt(.09,t+j*.785,3.12),pt(.46,t+j*.785,3.12),.018,0xffe25d);
    }
   }
   case "charge","FRAGRANT_OLIVE","BLACK_LILY","TWIN_WING","SCORCHING_FLAME","teraria","golem","past","solus" -> {
    boolean charge=a.kind().equals("charge");
    int c=switch(a.kind()){case "BLACK_LILY"->0xb259e7;case "SCORCHING_FLAME"->0xff6324;case "teraria"->0x74ffad;case "past","TWIN_WING","golem"->0x99eaff;default->0xffcf46;};
    for(int i=0;i<24;i++){
     double r=charge?1.9*(1-((time+i*4)%22)/22):a.kind().equals("past")?min(5,age*.45):1.12;
     double y=charge?1.36+.38*cos(i):.17+.24*abs(sin(i+t));
     rod(pt(r,i*2.4+t,y),pt(r*.95,i*2.4+t+.13,y+.085),.025,c);
    }
   }
  }
 }
 public static void render(RenderLevelStageEvent ev){
  if(ev.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)return;
  Minecraft mc=Minecraft.getInstance();var l=mc.level;sync(l);if(l==null||active.isEmpty())return;
  var camera=ev.getCamera().getPosition();var stack=ev.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
  double time=l.getGameTime()+ev.getPartialTick();buf=buffers.getBuffer(TYPE);
  for(var it=active.values().iterator();it.hasNext();){
   Trace f=it.next();Entity e=l.getEntity(f.art.id());
   if(time>=f.end||e==null||!e.isAlive()||!e.getUUID().equals(f.art.uuid())){it.remove();continue;}
   var pos=e.getPosition(ev.getPartialTick());
   double x=pos.x-camera.x,y=pos.y-camera.y,z=pos.z-camera.z;
   double limit=f.art.kind().equals("field")?pow((f.art.rgb()>>>24)+64,2):2304;
   if(x*x+y*y+z*z>limit)continue;
   stack.pushPose();stack.translate(x,y,z);mat=stack.last().pose();
   draw(e,f,time,pos,camera);stack.popPose();
  }
  buffers.endBatch(TYPE);buf=null;mat=null;
 }

 // fix149: 範囲系武装/記憶の地面システムウィンドウ。参考画像
 // (image-3a1e9666) のように、効果範囲いっぱいの大きい円1つに
 // 小さい円/ウィンドウを数個重ね、回転するリング・波形・
 // データ行・回路ブロックを散らす（fix147の1ブロック1枚、
 // fix148のタイトルバー付き1枚ウィンドウは廃止）。
 // 地形追従のため塗りだけはブロック単位のメッシュ。
 static void quad(double x0,double z0,double x1,double z1,double y,int c,int a){
  pixel(x0,z0,y,c,a);pixel(x0,z1,y,c,a);pixel(x1,z1,y,c,a);pixel(x1,z0,y,c,a);
 }
 static double groundY(Level l,int x,int z,double ey){
  int top=(int)floor(ey)+1,bottom=(int)floor(ey)-32;
  var pos=new BlockPos.MutableBlockPos();
  for(int y=top;y>=bottom;y--){
   pos.set(x,y,z);
   var st=l.getBlockState(pos);
   if(!st.getFluidState().isEmpty()&&l.getFluidState(pos.above()).isEmpty())return y+.88;
   var shape=st.getCollisionShape(l,pos);
   if(!shape.isEmpty()){
    double h=shape.max(Direction.Axis.Y);
    if(h<=1.01)return y+h;
   }
  }
  // Flying high above the ground: fall back to the surface heightmap.
  int hm=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
  if(hm<bottom){
   pos.set(x,hm,z);
   var st=l.getBlockState(pos);
   if(!st.getFluidState().isEmpty())return hm+.88;
   var shape=st.getCollisionShape(l,pos);
   if(!shape.isEmpty()&&shape.max(Direction.Axis.Y)<=1.01)return hm+shape.max(Direction.Axis.Y);
  }
  return Double.NaN;
 }
 // Per-field ground-height cache: the many ring/data ribbons of
 // fix149 would otherwise rescan the same columns hundreds of
 // times per frame. Cleared at the start of every field() call
 // (client render thread only).
 static final Map<Long,Double> GROUND_CACHE=new HashMap<>();
 static double cachedGroundY(Level l,int x,int z,double ey){
  long key=((long)x<<32)^(z&0xffffffffL);
  Double gy=GROUND_CACHE.get(key);
  if(gy==null){gy=groundY(l,x,z,ey);GROUND_CACHE.put(key,gy);}
  return gy;
 }
 // Local (relative to the user) ground height for window details.
 static double localY(Level l,double ex,double ey,double ez,double x,double z){
  int bx=(int)floor(ex+x),bz=(int)floor(ez+z);
  if(!l.getChunkSource().hasChunk(bx>>4,bz>>4))return Double.NaN;
  double gy=cachedGroundY(l,bx,bz,ey);
  return Double.isNaN(gy)?Double.NaN:gy-ey+.07;
 }
 // One ribbon segment of the big window, draped over the terrain.
 static void ribbon(Level l,double ex,double ey,double ez,
   double x0,double z0,double x1,double z1,double w,int c,int a){
  double dx=x1-x0,dz=z1-z0,len=hypot(dx,dz);if(len<1e-6)return;
  double px=-dz/len*w/2,pz=dx/len*w/2;
  int steps=max(1,(int)ceil(len));
  for(int i=0;i<steps;i++){
   double t0=(double)i/steps,t1=(double)(i+1)/steps;
   double ax=x0+dx*t0,az=z0+dz*t0,bx=x0+dx*t1,bz=z0+dz*t1;
   double y00=localY(l,ex,ey,ez,ax+px,az+pz),y01=localY(l,ex,ey,ez,ax-px,az-pz);
   double y10=localY(l,ex,ey,ez,bx+px,bz+pz),y11=localY(l,ex,ey,ez,bx-px,bz-pz);
   if(Double.isNaN(y00)||Double.isNaN(y01)||Double.isNaN(y10)||Double.isNaN(y11))continue;
   pixel(ax+px,az+pz,y00,c,a);pixel(ax-px,az-pz,y01,c,a);
   pixel(bx-px,bz-pz,y11,c,a);pixel(bx+px,bz+pz,y10,c,a);
  }
 }
 static void ring(Level l,double ex,double ey,double ez,double r,double w,int c,int a){
  ringAt(l,ex,ey,ez,0,0,r,w,c,a,0,2*PI);
 }
 // Arc of a circle centred at (cx,cz), angles a0..a1 (radians).
 static void ringAt(Level l,double ex,double ey,double ez,double cx,double cz,
   double r,double w,int c,int a,double a0,double a1){
  int seg=max(8,min(160,(int)ceil(abs(a1-a0)*max(r,1))));
  for(int i=0;i<seg;i++){
   double t0=a0+(a1-a0)*i/seg,t1=a0+(a1-a0)*(i+1)/seg;
   ribbon(l,ex,ey,ez,cx+r*cos(t0),cz+r*sin(t0),cx+r*cos(t1),cz+r*sin(t1),w,c,a);
  }
 }
 // Dashed rotating ring: dashCount arcs, phase rotates with time.
 static void dashRing(Level l,double ex,double ey,double ez,double r,double w,
   int c,int a,int dashCount,double duty,double phase){
  for(int i=0;i<dashCount;i++){
   double a0=phase+i*2*PI/dashCount;
   ringAt(l,ex,ey,ez,0,0,r,w,c,a,a0,a0+2*PI/dashCount*duty);
  }
 }
 // Small system window: a circle with an inner arc, tick marks and
 // a short data row, like the sub-circles overlapping the big one
 // in the reference image. Its ticks rotate slowly.
 static void subWindow(Level l,double ex,double ey,double ez,double cx,double cz,
   double r,double time,int c,int bright,int a){
  ringAt(l,ex,ey,ez,cx,cz,r,.11,bright,a,0,2*PI);
  ringAt(l,ex,ey,ez,cx,cz,r*.82,.05,c,(int)(a*.65),0,2*PI);
  double rot=time*.012;
  for(int i=0;i<12;i++){
   double t=rot+i*PI/6,r0=r*(i%3==0?.86:.91);
   ribbon(l,ex,ey,ez,cx+r0*cos(t),cz+r0*sin(t),
     cx+r*.98*cos(t),cz+r*.98*sin(t),.06,bright,(int)(a*.8));
  }
  // One bright arc sweeping around, plus a data row under centre.
  ringAt(l,ex,ey,ez,cx,cz,r*.62,.09,bright,a,rot*2.3,rot*2.3+PI*.7);
  dataRow(l,ex,ey,ez,cx-r*.45,cz+r*.28,r*.9,5,c,(int)(a*.85));
 }
 // A row of short data dashes (deterministic lengths).
 static void dataRow(Level l,double ex,double ey,double ez,double x,double z,
   double len,int count,int c,int a){
  double step=len/count;
  for(int i=0;i<count;i++){
   double dash=step*(.35+.55*abs(sin(i*2.399+x*1.7+z)));
   ribbon(l,ex,ey,ez,x+i*step,z,x+i*step+dash,z,.09,c,a);
  }
 }
 // Rectangular outline, rotated by ang (circuit blocks on the rim).
 static void rectAt(Level l,double ex,double ey,double ez,double cx,double cz,
   double hw,double hh,double ang,double w,int c,int a){
  double ca=cos(ang),sa=sin(ang);
  double[][] p=new double[4][2];
  int[][] s={{-1,-1},{1,-1},{1,1},{-1,1}};
  for(int i=0;i<4;i++){
   p[i][0]=cx+(s[i][0]*hw*ca-s[i][1]*hh*sa);
   p[i][1]=cz+(s[i][0]*hw*sa+s[i][1]*hh*ca);
  }
  for(int i=0;i<4;i++){
   int j=(i+1)%4;
   ribbon(l,ex,ey,ez,p[i][0],p[i][1],p[j][0],p[j][1],w,c,a);
  }
 }

 // fix305: extra engraving for the big central system window --
 // segmented gauge bands, dotted rings, radial tick bands, rotated
 // data rows, framed data panels and right-angle circuit traces,
 // like the dense UI etching in the reference image.
 static void segmentedBand(Level l,double ex,double ey,double ez,double r,
   double w,int c,int a,int count,double duty,double phase){
  for(int i=0;i<count;i++){
   if(i%7==3)continue; // occasional gap, like a data break
   double a0=phase+i*2*PI/count;
   ringAt(l,ex,ey,ez,0,0,r,w,c,a,a0,a0+2*PI/count*duty);
  }
 }
 static void dotRing(Level l,double ex,double ey,double ez,double r,
   int c,int a,int count,double phase){
  for(int i=0;i<count;i++){
   double t=phase+i*2*PI/count;
   ribbon(l,ex,ey,ez,r*cos(t),r*sin(t),r*cos(t+.012),r*sin(t+.012),
     .13,i%8==0?0xf4fbff:c,a);
  }
 }
 static void tickBand(Level l,double ex,double ey,double ez,double r0,
   double r1,int c,int a,int count,double phase,int longEvery){
  for(int i=0;i<count;i++){
   double t=phase+i*2*PI/count;
   double inner=i%longEvery==0?r0-(r1-r0)*.55:r0;
   ribbon(l,ex,ey,ez,inner*cos(t),inner*sin(t),r1*cos(t),r1*sin(t),
     i%longEvery==0?.075:.05,c,a);
  }
 }
 // Data dashes along an arbitrary direction (tangent rows etc.).
 static void dataRowAt(Level l,double ex,double ey,double ez,double cx,
   double cz,double len,int count,double ang,int c,int a){
  double ux=cos(ang),uz=sin(ang),step=len/count;
  for(int i=0;i<count;i++){
   double dash=step*(.3+.6*abs(sin(i*2.399+cx*1.3+cz*2.1)));
   double x=cx-ux*len/2+ux*i*step,z=cz-uz*len/2+uz*i*step;
   ribbon(l,ex,ey,ez,x,z,x+ux*dash,z+uz*dash,.085,c,a);
  }
 }
 // Framed rectangular data panel with rows and corner brackets.
 static void panelAt(Level l,double ex,double ey,double ez,double cx,
   double cz,double hw,double hh,double ang,int c,int bright,int a){
  rectAt(l,ex,ey,ez,cx,cz,hw,hh,ang,.07,bright,a);
  rectAt(l,ex,ey,ez,cx,cz,hw*.88,hh*.78,ang,.04,c,(int)(a*.65));
  double ux=cos(ang),uz=sin(ang),vx=-sin(ang),vz=cos(ang);
  for(int i=0;i<3;i++){
   double off=-hh*.42+i*hh*.42;
   dataRowAt(l,ex,ey,ez,cx+vx*off,cz+vz*off,hw*1.55,6,ang,
     i==1?bright:c,(int)(a*.85));
  }
  for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
   double x=cx+ux*hw*i+vx*hh*j,z=cz+uz*hw*i+vz*hh*j;
   ribbon(l,ex,ey,ez,x,z,x-ux*hw*.28*i,z-uz*hw*.28*i,.09,0xf4fbff,a);
   ribbon(l,ex,ey,ez,x,z,x-vx*hh*.4*j,z-vz*hh*.4*j,.09,0xf4fbff,a);
  }
 }
 // Right-angle circuit trace through the given points, node
 // squares at the joints and a bright pad at the end.
 static void circuitTrace(Level l,double ex,double ey,double ez,
   double[][] pts,int c,int bright,int a){
  for(int i=0;i+1<pts.length;i++)
   ribbon(l,ex,ey,ez,pts[i][0],pts[i][1],pts[i+1][0],pts[i+1][1],
     .065,c,a);
  for(int i=1;i+1<pts.length;i++)
   rectAt(l,ex,ey,ez,pts[i][0],pts[i][1],.16,.16,PI/4,.06,bright,a);
  double[] end=pts[pts.length-1];
  rectAt(l,ex,ey,ez,end[0],end[1],.30,.30,0,.08,bright,a);
  rectAt(l,ex,ey,ez,end[0],end[1],.13,.13,PI/4,.07,0xf4fbff,a);
 }
 static void field(Entity e,Trace f,double age,double time,Vec3 pos,Vec3 camera){
  int radius=f.art.rgb()>>>24;if(radius<=0)return;
  int c=f.art.rgb()&0xffffff;
  double fade=min(1,min(age/10.,(f.end-time)/8.));if(fade<=0)return;
  var l=Minecraft.getInstance().level;if(l==null)return;
  GROUND_CACHE.clear();
  int bright=0x808080+((c&0xfefefe)>>1);
  int white=0xf4fbff;
  double pulse=.88+.12*sin(time*.35);
  int frameA=min(255,(int)(235*fade));
  int detailA=min(255,(int)(175*fade));
  double ex=pos.x,ey=pos.y,ez=pos.z,R=radius;
  // Translucent fill of the one big circle, draped over the
  // terrain (mesh only). Brighter toward the rim, clearer in the
  // middle where the user stands, like the reference image.
  for(int x=(int)floor(ex-R);x<=floor(ex+R);x++)
  for(int z=(int)floor(ez-R);z<=floor(ez+R);z++){
   double cx=x+.5-ex,cz=z+.5-ez,d2=cx*cx+cz*cz;
   if(d2>R*R)continue;
   if(!l.getChunkSource().hasChunk(x>>4,z>>4))continue;
   double gy=cachedGroundY(l,x,z,ey);if(Double.isNaN(gy))continue;
   double t=sqrt(d2)/R;
   double a=(16+46*pow(t,3))*fade*pulse;
   if(t<.10)a*=.35;
   quad(x-ex,z-ez,x-ex+1,z-ez+1,gy-ey+.04,c,(int)a);
  }
  // The big circle: bright double rim (white core + weapon colour),
  // then concentric rings, some dashed and counter-rotating.
  ring(l,ex,ey,ez,R-.16,.30,white,frameA);
  ring(l,ex,ey,ez,R-.52,.13,bright,detailA);
  ring(l,ex,ey,ez,R*.955,.07,c,(int)(detailA*.8));
  ring(l,ex,ey,ez,R*.86,.06,bright,(int)(detailA*.75));
  dashRing(l,ex,ey,ez,R*.78,.10,bright,detailA,9,.62,time*.010);
  ring(l,ex,ey,ez,R*.68,.05,c,(int)(detailA*.6));
  dashRing(l,ex,ey,ez,R*.58,.08,bright,(int)(detailA*.85),7,.5,-time*.014);
  ring(l,ex,ey,ez,R*.44,.05,c,(int)(detailA*.5));
  dashRing(l,ex,ey,ez,R*.30,.07,bright,(int)(detailA*.7),5,.55,time*.018);
  // One long bright arc sweeping slowly around the rim.
  ringAt(l,ex,ey,ez,0,0,R-.34,.17,white,frameA,time*.008,time*.008+PI*.85);
  ringAt(l,ex,ey,ez,0,0,R*.73,.09,white,(int)(detailA*.9),-time*.011+2.2,-time*.011+2.2+PI*.6);
  // Radial ticks and data dashes just inside the rim.
  for(int i=0;i<72;i++){
   double a=i*PI/36+time*.004;
   if(i%2==0){
    double r0=R*(i%6==0?.885:.905);
    ribbon(l,ex,ey,ez,r0*cos(a),r0*sin(a),R*.94*cos(a),R*.94*sin(a),
      .07,bright,detailA);
   }else{
    double r=R*.915;
    ribbon(l,ex,ey,ez,r*cos(a),r*sin(a),r*cos(a+.028),r*sin(a+.028),
      .12,c,(int)(detailA*.85));
   }
  }
  // fix305: denser engraving inside the big window. Layered
  // translucent glass bands, segmented gauge bands and dotted
  // rings between the plain concentric rings.
  ring(l,ex,ey,ez,R*.905,R*.045,c,(int)(34*fade));
  ring(l,ex,ey,ez,R*.735,R*.055,c,(int)(26*fade));
  ring(l,ex,ey,ez,R*.525,R*.05,c,(int)(20*fade));
  segmentedBand(l,ex,ey,ez,R*.925,.11,bright,detailA,56,.68,time*.006);
  segmentedBand(l,ex,ey,ez,R*.825,.09,c,(int)(detailA*.9),44,.55,-time*.009);
  segmentedBand(l,ex,ey,ez,R*.635,.10,bright,(int)(detailA*.9),36,.62,time*.012);
  segmentedBand(l,ex,ey,ez,R*.475,.08,c,(int)(detailA*.8),28,.5,-time*.016);
  segmentedBand(l,ex,ey,ez,R*.355,.07,bright,(int)(detailA*.75),22,.58,time*.02);
  dotRing(l,ex,ey,ez,R*.885,bright,(int)(detailA*.85),96,-time*.005);
  dotRing(l,ex,ey,ez,R*.705,c,(int)(detailA*.8),72,time*.008);
  dotRing(l,ex,ey,ez,R*.415,bright,(int)(detailA*.7),48,-time*.013);
  tickBand(l,ex,ey,ez,R*.795,R*.845,bright,(int)(detailA*.8),72,time*.007,6);
  tickBand(l,ex,ey,ez,R*.545,R*.585,c,(int)(detailA*.75),56,-time*.01,7);
  tickBand(l,ex,ey,ez,R*.255,R*.29,bright,(int)(detailA*.7),40,time*.015,5);
  // Broken radial spokes with node squares, rim toward centre.
  for(int i=0;i<24;i++){
   double a=i*PI/12+time*.004;
   double[][] spans={{.86,.76},{.70,.615},{.555,.50}};
   for(int j=0;j<spans.length;j++){
    if((i+j)%4==2)continue;
    ribbon(l,ex,ey,ez,R*spans[j][0]*cos(a),R*spans[j][0]*sin(a),
      R*spans[j][1]*cos(a),R*spans[j][1]*sin(a),.055,
      j==1?bright:c,(int)(detailA*.65));
   }
   if(i%3==0)rectAt(l,ex,ey,ez,R*.73*cos(a),R*.73*sin(a),.17,.17,
     a+PI/4,.06,bright,(int)(detailA*.85));
  }
  // Framed data panels tangent to the circle, like the UI blocks
  // scattered over the reference window.
  panelAt(l,ex,ey,ez,R*.58,-R*.66,R*.115,R*.062,2.30,c,bright,detailA);
  panelAt(l,ex,ey,ez,-R*.68,-R*.52,R*.10,R*.055,-2.48,c,bright,(int)(detailA*.9));
  panelAt(l,ex,ey,ez,R*.80,R*.30,R*.105,R*.058,1.20,c,bright,(int)(detailA*.9));
  panelAt(l,ex,ey,ez,-R*.24,R*.80,R*.12,R*.06,.29,c,bright,detailA);
  panelAt(l,ex,ey,ez,R*.16,R*.60,R*.085,R*.048,-.26,c,bright,(int)(detailA*.8));
  // Right-angle circuit traces running in from the rim.
  circuitTrace(l,ex,ey,ez,new double[][]{
    {R*.94*cos(-.5),R*.94*sin(-.5)},{R*.80*cos(-.5),R*.80*sin(-.5)},
    {R*.80*cos(-.5),R*.80*sin(-.5)+R*.16},
    {R*.62*cos(-.5),R*.80*sin(-.5)+R*.16}},c,bright,detailA);
  circuitTrace(l,ex,ey,ez,new double[][]{
    {R*.94*cos(2.75),R*.94*sin(2.75)},{R*.78*cos(2.75),R*.78*sin(2.75)},
    {R*.78*cos(2.75)+R*.14,R*.78*sin(2.75)},
    {R*.78*cos(2.75)+R*.14,R*.58*sin(2.75)}},c,bright,(int)(detailA*.9));
  circuitTrace(l,ex,ey,ez,new double[][]{
    {R*.94*cos(1.85),R*.94*sin(1.85)},{R*.82*cos(1.85),R*.82*sin(1.85)},
    {R*.82*cos(1.85),R*.82*sin(1.85)-R*.15},
    {R*.64*cos(1.85),R*.82*sin(1.85)-R*.15}},c,bright,(int)(detailA*.9));
  // Equalizer bars and a second, smaller waveform (lower right).
  for(int i=0;i<18;i++){
   double x=R*.34+i*R*.022;
   double h=R*(.025+.075*abs(sin(i*1.71+time*.3)));
   ribbon(l,ex,ey,ez,x,R*.70,x,R*.70-h,.075,
     i%4==0?white:bright,(int)(detailA*.85));
  }
  dataRowAt(l,ex,ey,ez,R*.52,R*.745,R*.40,11,0,bright,(int)(detailA*.7));
  double qx=R*.30,qz=-R*.34;
  double px=qx,pz=qz;
  for(int i=1;i<=24;i++){
   double t=i/24.,x=qx+R*.38*t;
   double z=qz+sin(t*19-time*.3)*R*.028*(0.3+0.7*sin(t*PI));
   ribbon(l,ex,ey,ez,px,pz,x,z,.055,white,(int)(detailA*.8));
   px=x;pz=z;
  }
  // Tangent data rows following the rim at several angles.
  for(int i=0;i<8;i++){
   double a=i*PI/4+.39;
   dataRowAt(l,ex,ey,ez,R*.66*cos(a),R*.66*sin(a),R*.30,9,a+PI/2,
     i%2==0?bright:c,(int)(detailA*.65));
  }
  // Small circles / windows overlapping the big one (reference:
  // top-right, bottom-right, left edge, lower-left).
  subWindow(l,ex,ey,ez,R*.34,-R*.52,R*.235,time,c,bright,frameA);
  subWindow(l,ex,ey,ez,R*.66,R*.62,R*.27,-time,c,bright,frameA);
  subWindow(l,ex,ey,ez,-R*.88,-R*.05,R*.20,time*1.3,c,bright,(int)(frameA*.9));
  subWindow(l,ex,ey,ez,-R*.52,R*.55,R*.155,-time*1.2,c,bright,(int)(frameA*.85));
  // Circuit blocks along the right rim.
  for(int i=0;i<7;i++){
   double a=-.95+i*.32+time*.004;
   double rr=R*(.90+(i%2)*.055);
   rectAt(l,ex,ey,ez,rr*cos(a),rr*sin(a),R*.045,R*.028,a+PI/2,.07,
     i%2==0?bright:c,detailA);
   if(i%2==0)dataRow(l,ex,ey,ez,rr*cos(a)-R*.03,rr*sin(a)+R*.045,
     R*.06,3,bright,(int)(detailA*.8));
  }
  // Waveform on the left, like the reference's audio-style trace.
  double wx=-R*.82,wz=-R*.10,wlen=R*.42;
  px=wx;pz=wz;
  for(int i=1;i<=28;i++){
   double t=i/28.,x=wx+wlen*t;
   double z=wz+sin(t*22+time*.25)*R*.035*(0.35+0.65*sin(t*PI))
     *(i%5==0?1.7:1);
   ribbon(l,ex,ey,ez,px,pz,x,z,.06,white,(int)(detailA*.9));
   px=x;pz=z;
  }
  dataRow(l,ex,ey,ez,wx,wz-R*.075,wlen,9,bright,(int)(detailA*.75));
  // Geometric cube glyph, lower-left of centre.
  double gx=-R*.38,gz=R*.34,gr=min(2.6,R*.085);
  for(int i=0;i<6;i++){
   double a0=i*PI/3+PI/6,a1=(i+1)*PI/3+PI/6;
   ribbon(l,ex,ey,ez,gx+gr*cos(a0),gz+gr*sin(a0),
     gx+gr*cos(a1),gz+gr*sin(a1),.09,white,detailA);
   if(i%2==0)ribbon(l,ex,ey,ez,gx,gz,gx+gr*cos(a0),gz+gr*sin(a0),
     .07,bright,(int)(detailA*.8));
  }
  // Scattered data rows inside the circle.
  dataRow(l,ex,ey,ez,-R*.18,-R*.82,R*.36,8,bright,(int)(detailA*.7));
  dataRow(l,ex,ey,ez,R*.08,R*.84,R*.30,7,bright,(int)(detailA*.7));
  dataRow(l,ex,ey,ez,-R*.72,R*.78,R*.26,6,c,(int)(detailA*.75));
  dataRow(l,ex,ey,ez,R*.30,-R*.16,R*.22,5,c,(int)(detailA*.65));
  // Small centre marker under the user: double ring, rotating
  // arc brackets, cross ticks and a diamond core.
  ring(l,ex,ey,ez,max(.8,R*.045),.09,white,detailA);
  ring(l,ex,ey,ez,max(1.25,R*.075),.05,bright,(int)(detailA*.8));
  for(int i=0;i<4;i++){
   double a0=time*.03+i*PI/2;
   ringAt(l,ex,ey,ez,0,0,max(1.6,R*.105),.08,white,detailA,a0,a0+PI*.32);
   double a=i*PI/2+PI/4;
   ribbon(l,ex,ey,ez,R*.06*cos(a),R*.06*sin(a),
     R*.13*cos(a),R*.13*sin(a),.06,bright,(int)(detailA*.8));
  }
  rectAt(l,ex,ey,ez,0,0,max(.42,R*.026),max(.42,R*.026),PI/4,.07,
    white,(int)(detailA*.9));
  // Two extra tiny sub-windows for density.
  subWindow(l,ex,ey,ez,R*.05,-R*.86,R*.105,time*1.5,c,bright,(int)(frameA*.8));
  subWindow(l,ex,ey,ez,-R*.86,R*.42,R*.09,-time*1.4,c,bright,(int)(frameA*.75));
 }

 public static void hud(net.minecraftforge.client.event.RenderGuiEvent.Post ev){
  var mc=Minecraft.getInstance();var player=mc.player;
  if(player==null)return;
  var inv=player.getInventory();var g=ev.getGuiGraphics();
  int x=g.guiWidth()/2-80+20*inv.selected,y=g.guiHeight()-12;
  for(String key:new String[]{"enhance","release"}){
   var f=active.get(player.getId()+":"+key);
   if(f!=null)glyph(g,f,g.guiWidth(),g.guiHeight(),player.level().getGameTime()+ev.getPartialTick());
  }
  var stack=player.getMainHandItem();
  if(!stack.is(com.example.saomod.ModItems.ANNIHILATE_RAY.get()))return;
  int tick=stack.getTag()==null?0:stack.getTag().getInt("saomod_solus_charge");
  int width=Math.max(0,Math.min(16,tick*16/200));
  g.fill(x-8,y+7,x+8,y+9,0xff342543);
  g.fill(x-8,y+7,x-8+width,y+9,width==16?0xfffdfffc:0xffffc951);
  for(int i=0;i<7;i++){
   double t=player.tickCount+ev.getPartialTick(),r=tick>=200?10:4+(t+i*9)%27;
   double angle=i*2.4-t*.11;
   int u=x+(int)(r*cos(angle)),v=y-(int)abs(r*sin(angle));
   g.fill(u,v,u+2,v+2,i%2==0?0xffffdf80:0xfffffff2);
  }
 }

 static void pixel(double u,double v,double y,int color,int alpha){
  buf.vertex(mat,(float)u,(float)y,(float)v).color(color>>16&255,color>>8&255,color&255,alpha).uv(.5f,.5f).overlayCoords(655360).uv2(15728880).normal(0,1,0).endVertex();
 }
 static void arc(double a,double b,double r,double w,int color,int alpha){
  pixel(r*cos(a),r*sin(a),0,color,alpha);pixel(r*cos(b),r*sin(b),0,color,alpha);
  pixel((r+w)*cos(b),(r+w)*sin(b),0,color,alpha);pixel((r+w)*cos(a),(r+w)*sin(a),0,color,alpha);
 }
 static void panel(double x,double y,double w,double h,int c,int a){
  pixel(x,y,0,c,a);pixel(x+w,y,0,c,a);pixel(x+w,y+h,0,c,a);pixel(x,y+h,0,c,a);
 }
 static void dial(double age,int c,boolean release,boolean small){
  int bright=0x808080+((c&0xfefefe)>>1);double turn=age*.034;
  int n=small?48:96;
  for(int i=0;i<n;i++){
   double d=2*PI/n,a=i*d+turn,b=a+d;
   arc(a,b,0,.995,c,26);
   arc(a,b,.96,.065,c,65);
   arc(a,b,.998,.009,bright,242);
   if(i%12<9)arc(a,b,.89,.024,c,212);
   arc(a,a+d*.32,.77,i%4==0?.082:.035,bright,205);
   if(i<(age*n)/40)arc(i*d-PI/2,(i+1)*d-PI/2,.684,.026,bright,245);
   if(release){
    arc(a-2.6*turn,b-2.6*turn,.56,.012,bright,190);
    if(i%16<7)arc(a-2.6*turn,b-2.6*turn,1.09,.032,c,207);
   }
  }
  for(int s:new int[]{-1,1}){
   panel(-.34,s*.32,.68,.012,bright,224);panel(s*.34,-.32,.012,.64,bright,224);
   panel(s*.28-.028,s*.26-.028,.056,.056,bright,225);
  }
  for(int k=-9;k<=9;k++){
   double u=.04+.15*abs(sin(age*.28+k*.71))*abs(cos(k*.18));
   panel(k*.031,-u,.016,u*2,bright,232);
  }
 }
 static void system(Entity e,Trace f,double age){
  boolean release=f.art.kind().equals("release");
  double grow=min(1,min((age+1)/6,(40-age)/5));if(grow<=0)return;
  int c=f.art.rgb();Matrix4f base=mat;
  mat=new Matrix4f(base).translate(0,.048f,0).scale((float)(grow*(release?3.1:2.27)));
  dial(age,c,release,false);
  double rot=-toRadians(e.getYRot());
  for(int side:new int[]{-1,1}){
   float r=(float)(grow*(side==1?.42:.62));
   mat=new Matrix4f(base).rotateY((float)rot).translate(side*.98f,side==1?1.33f:1.82f,1.47f).rotateY(-side*.36f).rotateX((float)(PI/2)).scale(r);
   dial(age,c,release,true);
   mat.translate(.74f,0,.72f).scale(.33f);dial(age,0xffffff,true,true);
  }
  mat=base;
 }
 static void glyph(net.minecraft.client.gui.GuiGraphics g,Trace f,int width,int height,double now){
  double age=now-f.start;
  int color=f.art.rgb(),x=width*3/4,y=height*2/3;
  double radius=min(1,min((age+1)/6,(40-age)/5))*min(width,height)*.087;
  if(radius<1)return;
  for(int i=0;i<96;i++){
   double a=i*PI/48+age*.047;
   for(int k=0;k<(f.art.kind().equals("release")?3:2);k++){
    double r=radius*(1-k*.23),b=a-k*age*.104;
    if(k==1&&i%12>8)continue;
    int u=x+(int)round(r*cos(b)),v=y+(int)round(r*sin(b));
    g.fill(u,v,u+(i%8==0?2:1),v+2,(k==0?0xce000000:0x89000000)|color);
   }
  }
  int len=(int)(age*width*.0025);
  g.fill(width/2-width/20,height*3/4,width/2-width/20+len,height*3/4+2,0xef000000|color);
 }

}
