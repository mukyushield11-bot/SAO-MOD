"""fix104: ノサダN2刀身中心の暗色ライン/透過穴を白い芯に補完。ムラマサは点検のみ(変更なし)。"""
from PIL import Image
from collections import deque
import os
base=os.path.expanduser("~/workspace/minecraft-mod/src/main/resources/assets/saomod/textures/item/")
CORE=(245,255,245,255)
def is_green(c): return c[3]>=128 and c[1]>170 and c[1]>c[0]+15
def is_pink(c): return c[3]>=128 and c[0]>180 and c[2]>120

def fix(name, is_blade, apply=True):
    im=Image.open(base+name).convert("RGBA"); w,h=im.size; px=im.load()
    orig=[[px[x,y] for x in range(w)] for y in range(h)]
    # enclosed transparent holes
    seen=[[False]*w for _ in range(h)]; q=deque()
    for x in range(w):
        for y in (0,h-1):
            if orig[y][x][3]<128 and not seen[y][x]: seen[y][x]=True; q.append((x,y))
    for y in range(h):
        for x in (0,w-1):
            if orig[y][x][3]<128 and not seen[y][x]: seen[y][x]=True; q.append((x,y))
    while q:
        x,y=q.popleft()
        for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
            nx,ny=x+dx,y+dy
            if 0<=nx<w and 0<=ny<h and not seen[ny][nx] and orig[ny][nx][3]<128:
                seen[ny][nx]=True; q.append((nx,ny))
    holes=[(x,y) for y in range(h) for x in range(w) if orig[y][x][3]<128 and not seen[y][x]]
    # dark pixels with blade color on BOTH perpendicular sides (NW & SE, blade runs NE)
    # outer outline has blade on one side only, so it is preserved
    maxd=6 if w>100 else 3
    center=[]
    for y in range(h):
        for x in range(w):
            c=orig[y][x]
            if (c[3]>=200 and max(c[:3])>165) or is_blade(c): continue  # semi-transparent/gray center
            nw=any(0<=x-d<w and 0<=y-d<h and is_blade(orig[y-d][x-d]) for d in range(1,maxd+1))
            se=any(0<=x+d<w and 0<=y+d<h and is_blade(orig[y+d][x+d]) for d in range(1,maxd+1))
            # also N/S and E/W pairs for near-tip curvature
            ns=(any(0<=y-d<h and is_blade(orig[y-d][x]) for d in range(1,maxd+1)) and
                any(0<=y+d<h and is_blade(orig[y+d][x]) for d in range(1,maxd+1)))
            if c[3]>0 and ((nw and se) or ns):
                center.append((x,y))
    print(name,"holes",len(holes),"dark-center",len(center),"apply",apply)
    if apply and (holes or center):
        for x,y in holes+center: px[x,y]=CORE
        im.save(base+name)
    return len(holes)+len(center)

fix("nosada_n2.png", is_green)
fix("nosada_n2_held.png", is_green)
fix("muramasa_f9_pink.png", is_pink, apply=False)
fix("muramasa_f9_pink_held.png", is_pink, apply=False)

# icon: regenerate from fixed held texture so core matches (was soft-alpha with missing center)
held=Image.open(base+"nosada_n2_held.png").convert("RGBA")
bbox=held.getchannel("A").getbbox()
crop=held.crop(bbox); side=max(crop.size)+8
sq=Image.new("RGBA",(side,side),(0,0,0,0)); sq.alpha_composite(crop,((side-crop.size[0])//2,(side-crop.size[1])//2))
icon=sq.resize((64,64),Image.LANCZOS)
px=icon.load()
for y in range(64):
    for x in range(64):
        r,g,b,a=px[x,y]
        px[x,y]=(r,g,b,255 if a>=110 else 0)
icon.save(base+"nosada_n2.png")
print("nosada icon regenerated from held")
