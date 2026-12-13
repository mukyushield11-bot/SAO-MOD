#!/usr/bin/env python3
"""fix83: Sword Golem forehead crystal + body purple line black, eyes purple kept.
Body = fix76. Head rebuilt as angular orange/gold blade-helm:
faceted plates, central blade ridge, purple thin diagonal slit
eyes (base kept), crown spikes. No vent slits. Forehead crystal black (fix83).
Dark head quads recoloured to gold/orange plate; purple slit eyes kept. Idempotent: reads rig_fix76."""
import math, os, importlib.util
HERE=os.path.dirname(__file__); ROOT=os.path.join(HERE,'..')
RIGDIR=os.path.join(ROOT,'src/main/resources/assets/saomod/rig')
BACKUP=os.path.join(HERE,'rig_fix76')
spec=importlib.util.spec_from_file_location('g62',os.path.join(HERE,'gen_fix62.py'))
g62=importlib.util.module_from_spec(spec); spec.loader.exec_module(g62)
g52=g62.g52; load,save,add_plate=g52.load,g52.save,g52.add_plate
quad,prism,spike=g62.quad,g62.prism,g62.spike
ORANGE=(232,116,24); ORANGE_L=(250,164,52); ORANGE_D=(168,72,16)
GOLD=(216,150,34); GOLD_L=(248,202,88); GOLD_D=(150,100,22)
DARK=(150,100,22); PURPLE=(176,64,255); PURPLE_L=(232,190,255)
OLD_FACE={0xa83cff,0x4b1b72,0xe8beff,0x685572,0xb654ff,0xaf51f5}
def diamond(q,cx,cy,w,h,z,c,em=False,thick=0.07):
    add_plate(q,[(cx,cy+h/2),(cx+w/2,cy),(cx,cy-h/2),(cx-w/2,cy)],z,c,emissive=em,thick=thick)
def eye(q,cx,cy,side,z):
    ang=math.radians(38); ux,uy=side*math.cos(ang),math.sin(ang); vx,vy=-uy,ux
    for length,width,c,dz in ((0.52,0.19,(216,150,34),0.0),(0.46,0.13,PURPLE,0.035),(0.30,0.06,PURPLE_L,0.06)):
        pts=[(cx+ux*length/2,cy+uy*length/2),(cx+vx*width/2,cy+vy*width/2),(cx-ux*length/2,cy-uy*length/2),(cx-vx*width/2,cy-vy*width/2)]
        add_plate(q,pts,z+dz,c,emissive=True,thick=0.06)
def golem():
    scale,joints=load(os.path.join(BACKUP,'sword_golem.rig'))
    head=joints[1]; kept=[]
    for ink,p in head['quads']:
        cy=sum(p[4+k*3] for k in range(4))/4; cz=sum(p[5+k*3] for k in range(4))/4
        if (ink&0xffffff) in OLD_FACE and cy<9.35 and cz>0.45: continue
        kept.append([ink,p])
    head['quads']=kept; hd=head['quads']
    # angular orange helm shell: faceted plates, pointed lower blade
    add_plate(hd,[(-0.46,9.04),(0.0,9.14),(0.0,7.92),(-0.30,8.16)],1.08,ORANGE_D,thick=0.10)
    add_plate(hd,[(0.46,9.04),(0.0,9.14),(0.0,7.92),(0.30,8.16)],1.08,ORANGE,thick=0.10)
    add_plate(hd,[(-0.46,9.04),(-0.30,8.16),(-0.58,8.34),(-0.56,8.92)],1.04,GOLD_D,thick=0.08)
    add_plate(hd,[(0.46,9.04),(0.30,8.16),(0.58,8.34),(0.56,8.92)],1.04,GOLD,thick=0.08)
    # central blade ridge (sword edge down the middle, not a nose)
    prism(hd,[0,9.20,1.02],[0,7.98,1.30],0.16,0.10,0.03,0.02,top=GOLD_L,side=ORANGE_L,belly=ORANGE_D)
    # brow blade bars
    for s in (-1,1):
        add_plate(hd,[(s*0.02,8.88),(s*0.52,9.12),(s*0.54,8.96),(s*0.04,8.74)],1.18,GOLD,thick=0.08)
        eye(hd,s*0.24,8.52,s,1.16)
        # cheek blade fins
        prism(hd,[s*0.44,8.66,0.9],[s*0.86,8.20,0.55],0.22,0.12,0.04,0.03,top=GOLD_L,side=ORANGE,belly=ORANGE_D)
    diamond(hd,0,9.34,0.34,0.56,1.04,GOLD,thick=0.08)
    spike(hd,[0,9.48,0.1],[0,10.60,-0.15],0.34,rgb=ORANGE_L)
    for s in (-1,1):
        spike(hd,[s*0.34,9.38,0.05],[s*0.60,10.34,-0.2],0.28,rgb=ORANGE)
        prism(hd,[s*0.42,9.05,0.0],[s*1.04,9.98,-0.25],0.34,0.20,0.05,0.05,top=ORANGE_L,side=ORANGE,belly=ORANGE_D)
        prism(hd,[s*0.48,8.70,0.0],[s*1.12,8.96,-0.2],0.26,0.16,0.04,0.04,top=GOLD_L,side=GOLD,belly=GOLD_D)
    spike(hd,[0,8.02,0.55],[0,7.48,0.78],0.22,rgb=ORANGE_D)
    # fix81: eliminate black/dark parts on the head -> gold/orange plate tones.
    # Purple emissive eyes (b dominant, bright) are preserved as-is.
    def brighten(ink):
        flag=ink & 0xff000000; rgb=ink & 0xffffff
        r,g,b=(rgb>>16)&255,(rgb>>8)&255,rgb&255
        if b>r and b>90: return ink  # purple eye / core
        mx=max(r,g,b)
        if mx>=150: return ink
        # map luminance onto orange-dark -> gold-light ramp
        t=mx/150.0
        lo=(168,72,16); hi=(248,202,88)
        nr,ng,nb=(int(lo[i]+(hi[i]-lo[i])*t) for i in range(3))
        return flag | (nr<<16) | (ng<<8) | nb
    head['quads']=[[brighten(ink),p] for ink,p in head['quads']]
    # fix83: forehead crystal black (added after brighten so it stays black)
    hd=head['quads']
    diamond(hd,0,9.34,0.22,0.42,1.10,(18,18,22),em=False)
    diamond(hd,0,9.34,0.10,0.20,1.14,(58,58,66),em=False)
    # fix83b: body purple line -> black; head (eyes) untouched, cyan parts untouched
    def blacken(ink):
        flag=ink & 0xff000000; rgb=ink & 0xffffff
        r,g,b=(rgb>>16)&255,(rgb>>8)&255,rgb&255
        if r>80 and b>r:  # purple (not cyan)
            v=12+int(58*max(r,g,b)/255.0)
            return (v<<16) | (v<<8) | v  # drop emissive flag so black stays black
        return ink
    for ji,j in enumerate(joints):
        if ji==1: continue
        j['quads']=[[blacken(ink),q] for ink,q in j['quads']]
    save(os.path.join(RIGDIR,'sword_golem.rig'),scale,joints)
    return sum(len(j['quads']) for j in joints)
if __name__=='__main__': print('sword_golem fix83',golem())
