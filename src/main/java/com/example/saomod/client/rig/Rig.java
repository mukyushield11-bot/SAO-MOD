/**
 * fix44: joint-rig boss model runtime from Bloom9 (Codex), embedded into
 * saomod so no separate bloomrig dependency MOD is needed. Reads the
 * binary .rig geometry under assets/saomod/rig/ and poses joints from
 * walk/attack animation inputs. Client only.
 */
package com.example.saomod.client.rig;
import org.joml.Matrix4f;
import java.io.*;
import static java.lang.Math.*;
public final class Rig {
 public static final class Joint{
  public final int parent,type;
  public final float side,phase,x,y,z;
  public final int[] ink;
  public final float[] points;
  public final Matrix4f mat=new Matrix4f();
  Joint(DataInputStream d,int index)throws IOException{
   parent=d.readInt();type=d.readInt();side=d.readFloat();phase=d.readFloat();x=d.readFloat();y=d.readFloat();z=d.readFloat();
   if(parent>=index||parent< -1)throw new IOException();
   int n=d.readInt();ink=new int[n];points=new float[n*15];
   for(int i=0;i<n;i++){ink[i]=d.readInt();for(int j=0;j<15;j++)points[i*15+j]=d.readFloat();}
  }
 }
 public final float scale;
 public final Joint[] joints;
 public Rig(InputStream input){
  try(DataInputStream d=new DataInputStream(new BufferedInputStream(input))){
   scale=d.readFloat();joints=new Joint[d.readInt()];
   for(int i=0;i<joints.length;i++)joints[i]=new Joint(d,i);
   if(d.read()!=-1)throw new IOException();
  }catch(IOException e){throw new IllegalStateException(e);}
 }
 static double ramp(double u){return max(0,min(1,u));}
 static double step(double u){u-=floor(u);return ramp((u-.1)*7)-ramp((u-.57)*7);}
 public void pose(float t,float walk,float speed,float atk){
  for(Joint j:joints){
   Matrix4f m=j.mat;
   if(j.parent<0)m.identity();else m.set(joints[j.parent].mat);
   double s=j.side,p=j.phase,w=walk*.17+p*.5+(s<0?.5:0),x=0,y=0,z=0;
   double snap=ramp((atk-.44)*3.6);
   switch(j.type){
    case 1 -> {z=s*(step(t/84+s*.09)*.075-.53*snap);x=-.31*snap;}
    case 2 -> {x=-.67*ramp((atk-.54)*4);z=s*.16*step(t/84+.25);}
    case 3 -> {x=speed*(step(w)-.5)*.46;m.translate(0,(float)(speed*.32*(step(w-.09)-step(w-.22))),0);}
    case 4 -> z=s*.21*speed*step(w-.13);
    case 5 -> m.translate(0,(float)(.14*sin(t*.078)),0);
    case 6 -> {z=s*.09*sin(t*.059+p);y=s*(.18*cos(t*.08+p)+atk*.38);}
    case 7 -> y=(step(t/104)-.5)*.21;
    case 8 -> x=.16*snap;
    case 9 -> {x=-.34*speed*s*sin(walk)-1.19*atk;z=.044*s*sin(t*.085);}
    case 10 -> y=.14*sin(t*.045);
    case 11 -> {x=.16*sin(t*.094+p);z=.16*cos(t*.087+p);}
    case 12 -> x=.034*sin(t*.07)+.12*atk;
    case 13 -> {z=s*.23*sin(t*.14);y=s*.14*cos(t*.14);}
    case 14 -> x=.48*speed*s*sin(walk+p*3.14);
   }
   m.translate(j.x,j.y,j.z).rotateXYZ((float)x,(float)y,(float)z).translate(-j.x,-j.y,-j.z);
  }
 }
}
