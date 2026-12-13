import numpy as np, math,struct,os,json
from math import *
from pathlib import Path

models={}
def bone(p=(0,0,0),motion=0,side=1,phase=0,parent=0):
 global group
 group=[]
 bones.append((parent,motion,side,phase,*p,group));return len(bones)-1
def start(name,height,motion=0):
 global bones,model
 bones=[];model=name;models[name]=(height,bones)
 bone((0,5,0),motion,parent=-1)
def tint(c,t):
 return int.from_bytes(bytes(min(255,round(t*x)) for x in c.to_bytes(3,'big')),'big')
def face(a,b,c,d,col,g=0):
 n=np.cross(b-a,c-a);h=np.linalg.norm(n)
 if h<1e-9:return
 n/=h
 group.append(struct.pack('>I15f',col+g*16777216,*n,*a,*b,*c,*d))
def loft(rows,c,g=0):
 for j,(a,b) in enumerate(zip(rows,rows[1:])):
  for i in range(len(a)):
   k=(i+1)%len(a)
   face(a[i],a[k],b[k],b[i],tint(c,[1.05,.91,1,.96][i%4]),g)
 for row,rev in [(rows[0],True),(rows[-1],False)]:
  if rev:row=row[::-1]
  for i in range(1,len(row)-1):face(row[0],row[i],row[i+1],row[i+1],c,g)
def tube(a,b,r,c,end=None,n=6,g=0):
 a=np.array(a,float);b=np.array(b,float);v=b-a;v/=np.linalg.norm(v)
 u=np.cross(v,[0,0,1] if abs(v[2])<.96 else [0,1,0]);u/=np.linalg.norm(u);w=np.cross(v,u)
 arr=np.array([u*cos(t*2*pi/n)+w*sin(t*2*pi/n) for t in range(n)])
 loft([a+r*arr,b+(r if end==None else max(.004,end))*arr],c,g)
def bead(p,size,c,g=0,N=8):
 x,y,z=p;a,b,d=size
 ring=np.array([[a*cos(i*2*pi/N),0,-d*sin(i*2*pi/N)] for i in range(N)])
 loft([ring*r+[x,y+b*h,z] for r,h in [(.48,-1),(.92,-.56),(1,.18),(.77,.8),(.36,1)]],c,g)
def line(points,c,r,n=6,g=0):
 for i,(a,b) in enumerate(zip(points,points[1:])):tube(a,b,r[i],c,r[i+1],n,g)
# Local axes: forward +Z, model units before the renderer scale.
S=(-1,1)
ice=0xe6f6ff; white=0xfaffff; blue=0xb4d1ec; mid=0x7898bd; navy=0x364e75; deep=0x1c2a49
def path(points,r,c,n=6):
 line(points,c,r,n)
def hull(rows,c,N=10):
 loft([np.array([(x+w*sin(i*tau/N),y,z+d*cos(i*tau/N)) for i in range(N)]) for x,y,z,w,d in rows],c)
def jaw(rows,c):
 loft([np.array([(w*x,y+h*v,z) for x,v in [(-1,0),(-.68,.72),(0,1),(.68,.72),(1,0),(.73,-.78),(0,-1),(-.73,-.78)]][::-1]) for z,y,w,h in rows],c)
def spine(a,b,r,c=ice):
 a=np.array(a);b=np.array(b);q=a*.56+b*.44+[0,r*.45,0]
 path([a,q,b],[r,r*.62,0],c,5)
def talon(a,b,c,r):
 path([a,b,c],[r,r*.72,0],white,5)
start('XRPHAN',8.48,12)
hull([(0,1.72,-.22,.73,.82),(0,2.36,-.28,1.66,1.74),(0,3.72,-.22,2.12,2.09),(0,5.1,-.16,1.99,1.77),(0,6.22,.02,2.09,1.52),(0,7.02,.08,1.24,1.1)],navy,12)
for i in range(5):
 y=2.27+.67*i;w=[.85,1.24,1.41,1.38,1.18][i];z=[1.08,1.51,1.73,1.78,1.63][i]
 hull([(0,y-.14,z,w*.54,.16),(0,y+.16,z,w,.35),(0,y+.79,z-.11,w*.96,.31)], [mid,blue,ice,ice,blue][i])
for s in S:
 hull([(s*.82,5.43,1.29,.54,.43),(s*.95,5.74,1.33,1.01,.59),(s*.87,6.49,1.12,.93,.61),(s*.78,6.91,.84,.62,.43)],blue,8)
 hull([(s*.71,5.77,1.81,.19,.19),(s*.89,6.13,1.63,.87,.49),(s*.91,6.74,1.26,.79,.56),(s*.93,6.96,1.09,.48,.38)],ice,6)
 for i in range(3):
  bead((s*1.59,5.29-i*.69,.73),(.54,.56,.64),[blue,mid,mid][i],0,6)
  spine((s*1.57,5.1+i*.75,-.58),(s*2.27,5.64+i*.75,-1.54),.31)
# arched neck and overlapping chevrons
neck=[(6.38,.28,1.14),(7.18,.19,1.02),(8.03,.1,.86),(8.88,.18,.75),(9.71,.4,.67),(10.43,.85,.64),(10.94,1.43,.6)]
hull([(0,y,z,w,w*1.13) for y,z,w in neck],mid)
for i,((y,z,w),(Y,Z,W)) in enumerate(zip(neck,neck[1:])):
 spine((0,y,z-w*.92),(0,y+1.19,z-w-1.06+i*.05),.31 if i<3 else .21,blue)
 for s in S:
  a=np.array([0,y-.14,z+w*1.32]);b=np.array([s*w*.91,y+.29,z+w*.61])
  c=np.array([s*W*.88,Y+.24,Z+W*.62]);d=np.array([0,Y-.19,Z+W*1.32])
  face(a,b,c,d,white if s==1 else ice)
  face(a,b,b-[0,.083,.01],a-[0,.083,.01],navy)
  e=np.array([s*w*.99,y+.01,z-w*.37]);f=np.array([s*W*.99,Y+.04,Z-W*.37])
  face(b,e,f,c,blue)
  face(b,e,e-[0,.06,0],b-[0,.06,0],navy)
head=bone((0,10.48,1),10)
jaw([(.56,10.86,.45,.53),(1.44,11.1,.88,.87),(2.14,10.99,.84,.66),(2.82,10.67,.59,.42),(3.82,10.13,.32,.26),(4.02,9.99,.19,.14)],ice)
jaw([(1.86,10.46,.65,.24),(2.79,10.29,.51,.13),(3.81,9.92,.26,.095)],deep)
jaw([(1.65,10.39,.58,.29),(2.28,10.04,.51,.24),(3.26,9.17,.29,.14),(3.46,9.09,.18,.085)],blue)
jaw([(1.98,10.35,.47,.13),(2.37,10.17,.45,.116),(3.32,9.31,.23,.077)],0x662443)
spine((0,11.5,1.59),(0,12.95,-.41),.42,white)
for s in S:
 def P(x,y,z):return (s*x,y,z)
 path([P(.59,11.42,1.75),P(1.14,11.75,1.23),P(1.57,12.24,.42),P(1.79,12.87,-.69)],[.36,.27,.17,0],white,7)
 for i in range(4):
  spine(P(.18+i*.152,11.51-i*.24,1.29),P(.56+i*.37,12.69-i*.69,-.59),.312,ice if i<2 else blue)
 for j in range(3):
  spine(P(.62,10.87-.19*j,2.1),P(1.59-j*.15,11.23-.59*j,1.09),.24,blue if j else white)
 path([P(.4,10.94,2.72),P(.72,11.11,2.42),P(.92,11.2,2.03)],[.105,.205,.027],deep)
 tube(P(.513,10.97,2.792),P(.818,11.136,2.449),.067,0x41e7ff,.035,5,1)
 path([P(.31,11.12,2.78),P(.64,11.31,2.42),P(1.14,11.69,1.55)],[.132,.193,0],white)
 tube(P(.25,10.25,3.72),P(.31,10.34,3.53),.059,navy,.015,5)
 for i in range(6):
  z=2.45+i*.247;y=10.25-.295*(z-2.45);x=.49-.184*(z-2.45)
  tube(P(x,y,z),P(x*.95,y-(.29 if i in (1,5) else .164),z-.048),.084,white,0,5)
  if i<4:tube(P(x*.85,10.07-i*.21,z),P(x*.88,10.25-i*.21,z-.049),.068,white,0,4)
# Wings with a fluted trailing edge and snow-coloured tips
for s in S:
 bone(P(1.22,6.68,-.64),13,s)
 ridge=[P(1,6.69,-.74),P(2.87,7.57,-1.37),P(4.37,8.88,-1.43),P(5.95,11.38,-1.22),P(7.45,10.69,-1.45),P(9.38,9.43,-1.92),P(10.84,7.55,-2.19),P(11.91,5.17,-2.56),P(12.57,2.62,-2.93),P(12.68,.78,-3.47)]
 for node in ridge[1:8]:bead(node,(.139,)*3,ice,0,6)
 path(ridge,[.36,.27,.224,.31,.25,.219,.176,.136,.089,0],ice,7)
 bead(ridge[3],(.35,.34,.33),blue)
 for j in range(3):spine(P(5.92+j*.16,11.32,-1.18),P(5.69+j*.45,12.04-j*.18,-1.62),.155)
 bottom=[P(1,5.58,-1),P(2.9,4.75,-2.3),P(4.42,3.51,-3.21),P(5.92,1.65,-4.27),P(7.45,5.07,-4.46),P(9.38,3.54,-4.57),P(10.84,4.44,-4.04),P(11.91,3.14,-3.77),P(12.57,1.57,-3.57),ridge[-1]]
 def station(t):
  i=min(int(t),8);u=t-i
  a=(1-u)*np.array(ridge[i])+u*np.array(ridge[i+1])
  b=(1-u)*np.array(bottom[i])+u*np.array(bottom[i+1])
  b[1]+=sin(pi*u)*[.19,.24,.25,.91,.95,.38,.17,.04,0][i]
  return a,b
 def band(j):
  a,b=station(j/6)
  k=.62+.035*sin(j*2.3)+.135*(j%3==0)
  return [a+(b-a)*v+[0,0,-(.47+.28*sin(pi*j/6))*sin(pi*v)*min(1,(54-j)/9)] for v in (0,.18,k-.045,k,1)]
 for j in range(54):
  l,r=band(j),band(j+1)
  for m,col in enumerate([0x617fa3,0x7194b7,0x88adcd,0xcfe7fb]):
   q=[l[m],l[m+1],r[m+1],r[m]]
   if s<0:q.reverse()
   face(*q,tint(col,1+.041*cos(j*pi/3)))
 for i in [3,5,7]:
  a,b=station(i)
  path([a,a*.48+b*.52-[0,0,.44],b],[.091,.062,.003],0xa6c9e5,5)
 # planted, digitigrade legs
 bone(P(1.46,3.84,0),14,s)
 path([P(1.37,3.92,0),P(2.59,2.43,1.03),P(2.33,.92,-.24),P(2.38,.32,.57)],[1.03,.83,.44,.38],navy,8)
 bead(P(2.11,3.32,.37),(1.12,1.48,1.08),blue)
 bead(P(2.39,3.49,.91),(.81,1.12,.706),ice,0,7)
 bead(P(2.67,2.47,1.27),(.699,.76,.57),blue,0,6)
 spine(P(2.89,3.53,.44),P(3.52,4.62,-.03),.31)
 path([P(2.79,2.16,1.18),P(2.51,1.08,.13)],[.43,.26],mid)
 bead(P(2.37,.409,.61),(.72,.377,.87),blue)
 for j in [-1,0,1]:
  a=P(2.37+j*.36,.43,.85);b=P(2.37+j*.61,.36,1.67-.27*abs(j))
  tube(a,b,.284,ice,.18)
  talon(b,np.array(b)+[s*j*.14,-.06,.23],np.array(b)+[s*j*.22,-.32,.49],.183)
 # lifted forearms
 bone(P(1.76,6.47,.12),9,s)
 v=.34*s
 path([P(1.7,6.43,.14),P(2.8,5.16,.79),P(3.66,5.57+v,2.1)],[.72,.49,.34],navy)
 bead(P(1.98,6.37,.42),(.784,.73,.77),ice,0,7)
 bead(P(2.49,5.8,.74),(.53,.59,.64),blue,0,7)
 tube(P(2.85,5.21,1.08),P(3.58,5.59+v,1.99),.53,mid,.37,7)
 spine(P(2.83,5.05,.92),P(3.42,4.73,-.31),.28)
 bead(P(3.7,5.61+v,2.32),(.51,.396,.47),navy)
 for j in [-1,0,1]:
  a=P(3.7+j*.27,5.68+v,2.47);b=P(3.84+j*.47,6.2+v-.17*j*j,2.74)
  tube(a,b,.169,mid,.124)
  talon(b,np.array(b)+[-s*.083,.137,.174],np.array(b)+[-s*.243,.075,.447],.131)
 talon(P(3.41,5.58+v,2.39),P(3.06,5.81+v,2.55),P(3.02,5.71+v,2.98),.194)
tail=[(0,3.49,-1.11),(.12,2.51,-2.88),(.61,1.39,-3.98),(1.93,.84,-4.75),(3.72,.66,-4.19),(4.69,.86,-2.61),(5.19,1.27,-1.02),(5.08,2.17,-.03),(4.51,3.04,.49)]
r=[1.22,1,.786,.58,.495,.38,.29,.197,0]
parent=0
for i,(a,b) in enumerate(zip(tail,tail[1:])):
 parent=bone(a,6,1 if i%2 else -1,i*.45,parent)
 tube(a,b,r[i],blue if i>4 else mid,r[i+1],8)
 bead(a,(r[i],)*3,blue if i>4 else mid)
 spine(a,np.array(a)+[-.28,.89,-.41],r[i]*.436,ice)
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/saomod/rig/xrphan.rig'
with out.open('wb') as fp:
 fp.write(struct.pack('>fi',models[model][0]/10,len(bones)))
 for j,(parent,m,s,f,x,y,z,fs) in enumerate(bones):
  assert parent<j
  fp.write(struct.pack('>ii5fi',parent,m,s,f,x,y,z,len(fs))+b''.join(fs))
