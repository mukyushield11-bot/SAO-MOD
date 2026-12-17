#!/usr/bin/env python3
"""Floor 2 boss: Baran the General Taurus (bipedal bull warlord) - procedural voxel model.

Output: boss-voxel/1 JSON (palette + flat voxels [x,y,z,p,...]) plus additive keys:
  parts        : list of {name, parent, pivot[x,y,z]}  (GeckoLib bone plan, voxel coords)
  voxel_parts  : flat array, part index per voxel (same order as voxels)
  voxels_per_block : 12  (1 block = 12 voxels)
Coordinates: x=right(+), y=up(+), z=front(+); origin = min corner; feet at y=0.
"""
import json, math, sys
import numpy as np

VPB = 12  # voxels per block
NX, NY, NZ = 128, 80, 104
CX, CZ = 64, 44

# ---------------------------------------------------------------- palette
PAL = []
PIDX = {}
def pal(name, rgb, glow=False):
    PIDX[name] = len(PAL)
    PAL.append({"name": name, "rgb": rgb, "glow": glow})

for i, c in enumerate(["#4a2b16", "#5a361d", "#6a4224", "#7b4f2c"]): pal(f"fur{i}", c)
for i, c in enumerate(["#24160d", "#2f1d11", "#3b2516"]): pal(f"mane{i}", c)
for i, c in enumerate(["#6e4c33", "#7e5a3e", "#8e6a4a"]): pal(f"muzzle{i}", c)
pal("nose", "#140c08")
for i, c in enumerate(["#1b1816", "#2a2420"]): pal(f"hoof{i}", c)
for i, c in enumerate(["#efe3c6", "#ddc9a0", "#c2a878", "#94784f", "#54432c"]): pal(f"horn{i}", c)
for i, c in enumerate(["#2b3037", "#373d45", "#454c56", "#5a626d"]): pal(f"iron{i}", c)
pal("iron_edge", "#8a939f")
for i, c in enumerate(["#8a5e1c", "#b4832b", "#d9a83f", "#f2cd6a"]): pal(f"gold{i}", c)
for i, c in enumerate(["#5c0c0c", "#7a1313", "#931b19", "#ab2620"]): pal(f"cloth{i}", c)
for i, c in enumerate(["#3a2516", "#4c321f", "#5e3f28"]): pal(f"leather{i}", c)
for i, c in enumerate(["#2e1d10", "#3d2817"]): pal(f"wood{i}", c)
for i, c in enumerate(["#5d6670", "#77818c", "#939ea9"]): pal(f"steel{i}", c)
pal("steel_edge", "#d3dce4")
pal("eye", "#ff6a10", True)
pal("eye_core", "#ffe27a", True)
pal("rune", "#ff4d12", True)
pal("gem", "#ff7a1c", True)
pal("gem_core", "#ffd27a", True)
pal("emblem", "#e9b43c", False)

PARTS = []
PART_IDX = {}
def part(name, parent, pivot):
    PART_IDX[name] = len(PARTS)
    PARTS.append({"name": name, "parent": parent, "pivot": [float(v) for v in pivot]})

# ---------------------------------------------------------------- grid
G = np.full((NX, NY, NZ), -1, np.int16)   # palette index
P = np.full((NX, NY, NZ), -1, np.int16)   # part index
X, Y, Z = np.meshgrid(np.arange(NX) + 0.5, np.arange(NY) + 0.5, np.arange(NZ) + 0.5, indexing="ij")
rng = np.random.default_rng(2026_12_17)
NOISE = rng.random((NX, NY, NZ))
# low-frequency noise (blocky blotches) for fur/metal variation
_lf = rng.random((NX // 4 + 2, NY // 4 + 2, NZ // 4 + 2))
LF = _lf[(np.arange(NX) // 4)[:, None, None], (np.arange(NY) // 4)[None, :, None], (np.arange(NZ) // 4)[None, None, :]]


def shade(names, mask, mode="noise", bias=0.0):
    """Return palette index array over mask choosing among shades."""
    n = len(names)
    if mode == "noise":
        v = 0.55 * NOISE[mask] + 0.45 * LF[mask] + bias
    elif mode == "y":  # lighter towards top
        v = (Y[mask] / NY) * 0.6 + 0.4 * NOISE[mask] + bias
    else:
        v = NOISE[mask]
    k = np.clip((v * n).astype(int), 0, n - 1)
    return np.array([PIDX[names[i]] for i in range(n)], np.int16)[k]


def put(mask, names, partname, mode="noise", bias=0.0, overwrite=True):
    if isinstance(names, str):
        names = [names]
    if not overwrite:
        mask = mask & (G < 0)
    if not mask.any():
        return
    G[mask] = shade(names, mask, mode, bias)
    P[mask] = PART_IDX[partname]


def ellipsoid(c, r):
    return ((X - c[0]) / r[0]) ** 2 + ((Y - c[1]) / r[1]) ** 2 + ((Z - c[2]) / r[2]) ** 2 <= 1.0


def ell_val(c, r):
    return np.sqrt(((X - c[0]) / r[0]) ** 2 + ((Y - c[1]) / r[1]) ** 2 + ((Z - c[2]) / r[2]) ** 2)


def seg(a, b):
    """distance to segment a-b and param t."""
    a = np.array(a, float); b = np.array(b, float)
    ab = b - a
    L2 = float(ab @ ab)
    t = ((X - a[0]) * ab[0] + (Y - a[1]) * ab[1] + (Z - a[2]) * ab[2]) / L2
    t = np.clip(t, 0, 1)
    dx = X - (a[0] + t * ab[0]); dy = Y - (a[1] + t * ab[1]); dz = Z - (a[2] + t * ab[2])
    return np.sqrt(dx * dx + dy * dy + dz * dz), t


def capsule(a, b, r1, r2):
    d, t = seg(a, b)
    return d <= r1 + (r2 - r1) * t, d, t


def box(x0, x1, y0, y1, z0, z1):
    return (X >= x0) & (X < x1) & (Y >= y0) & (Y < y1) & (Z >= z0) & (Z < z1)


def bbox_mask(c, r):
    return (np.abs(X - c[0]) <= r) & (np.abs(Y - c[1]) <= r) & (np.abs(Z - c[2]) <= r)


def norm(v):
    v = np.array(v, float); return v / np.linalg.norm(v)

FUR = ["fur0", "fur1", "fur2", "fur3"]
MANE = ["mane0", "mane1", "mane2"]
IRON = ["iron0", "iron1", "iron2", "iron3"]
GOLD = ["gold1", "gold2", "gold3"]
CLOTH = ["cloth0", "cloth1", "cloth2", "cloth3"]
LEATHER = ["leather0", "leather1", "leather2"]

# ---------------------------------------------------------------- bones
HIP_Y = 28
part("root", None, (CX, 0, CZ))
part("body", "root", (CX, HIP_Y, CZ))
part("chest", "body", (CX, 36, CZ))
part("head", "chest", (CX, 51, 50))
part("horns", "head", (CX, 58, 52))
part("arm_r_upper", "chest", (CX - 18, 47, 45))
part("arm_r_lower", "arm_r_upper", (CX - 22, 34, 50))
part("weapon", "arm_r_lower", (CX - 21, 24, 57))
part("arm_l_upper", "chest", (CX + 18, 47, 45))
part("arm_l_lower", "arm_l_upper", (CX + 22, 34, 47))
for s, n in ((-1, "r"), (1, "l")):
    part(f"leg_{n}_upper", "body", (CX + s * 8, HIP_Y, CZ))
    part(f"leg_{n}_lower", f"leg_{n}_upper", (CX + s * 11, 17, 48))
part("tail", "body", (CX, 30, 34))
part("banner_r", "chest", (CX - 6, 40, 32))
part("banner_l", "chest", (CX + 6, 40, 32))

# ---------------------------------------------------------------- legs (digitigrade bull legs)
for s, n in ((-1, "r"), (1, "l")):
    H = (CX + s * 8, HIP_Y, CZ); K = (CX + s * 11.5, 17, 48); A = (CX + s * 11.5, 8, 39); F = (CX + s * 11.5, 3, 43)
    m, d, t = capsule(H, K, 7.0, 5.2); put(m, FUR, f"leg_{n}_upper")
    # thigh muscle bulge
    put(ellipsoid((CX + s * 10, 23, 45), (6.5, 6, 6.5)), FUR, f"leg_{n}_upper")
    m, d, t = capsule(K, A, 4.8, 3.6); put(m, FUR, f"leg_{n}_lower")
    m, d, t = capsule(A, F, 3.4, 3.0); put(m, FUR, f"leg_{n}_lower")
    # fetlock fur tuft
    put(ellipsoid((F[0], 5.5, F[2]), (5, 2.2, 5)), MANE, f"leg_{n}_lower")
    # cloven hoof
    hm = box(F[0] - 4, F[0] + 4, 0, 4, F[2] - 3, F[2] + 6)
    hm &= ~((np.abs(X - F[0]) < 0.6) & (Z > F[2] + 1))
    hm &= ~((Y > 3) & (Z > F[2] + 4))
    put(hm, ["hoof0", "hoof1"], f"leg_{n}_lower", "y")
    # greave: iron shell on front of shin + knee cop
    m2, d2, t2 = capsule(K, A, 6.2, 5.0)
    shell = m2 & ~capsule(K, A, 4.8, 3.6)[0] & (Z > 40 + 8 * t2 - 0.5) & (t2 > 0.08)
    put(shell, IRON, f"leg_{n}_lower")
    put(shell & ((np.abs(t2 - 0.35) < 0.05) | (np.abs(t2 - 0.7) < 0.05)), GOLD, f"leg_{n}_lower")
    kc = ell_val((K[0], K[1] + 0.5, K[2] + 2.5), (5.0, 4.0, 3.2))
    put((kc <= 1) & (kc > 0.55) & (Z > K[2] + 1), IRON, f"leg_{n}_lower")
    put(capsule((K[0], K[1] + 1, K[2] + 5), (K[0], K[1] + 1, K[2] + 8.5), 1.6, 0.3)[0], ["iron_edge"], f"leg_{n}_lower")

# ---------------------------------------------------------------- torso
put(ellipsoid((CX, 30, 44), (13.5, 6.5, 9.5)), FUR, "body")
put(ellipsoid((CX, 36, 46), (12.5, 8, 9.5)), FUR, "body")
put(ellipsoid((CX, 43.5, 46), (17, 10, 11)), FUR, "chest")
put(ellipsoid((CX, 49, 40), (14, 7, 9)), MANE, "chest")          # shoulder hump
put(ellipsoid((CX, 50.5, 48), (8.5, 6.5, 7)), MANE, "chest")      # neck

# cuirass (front + sides), gold trim, ribbed plates
cv = ell_val((CX, 43.5, 46.5), (18.6, 11.4, 12.4))
cuir = (cv <= 1) & (cv > 0.84) & (Y > 38) & (Y < 51) & (Z > 41)
put(cuir, IRON, "chest", bias=0.05)
trim = cuir & ((Y < 39.6) | (Y > 49.4) | (Z < 42.5) | (np.abs(X - CX) < 0.8))
put(trim, GOLD, "chest")
ribs = cuir & ((np.abs(Y - 42.5) < 0.5)) & (Z > 50)
put(ribs, ["iron3", "iron_edge"], "chest")
# pectoral plate relief lines (bull-skull motif: two curved ridges)
for s in (-1, 1):
    rr = np.sqrt(((X - (CX + s * 7)) / 7) ** 2 + ((Y - 47) / 5) ** 2)
    put(cuir & (np.abs(rr - 1) < 0.12) & (Y < 47) & (Z > 52), ["gold0", "gold1"], "chest")
# chest gem
gemc = (CX, 43.5, 58.0)
put(ellipsoid(gemc, (3.6, 4.2, 1.8)), GOLD, "chest")
put(ellipsoid((CX, 43.5, 59.0), (2.2, 2.8, 1.4)), ["gem"], "chest")
put(ellipsoid((CX, 44.0, 59.8), (1.0, 1.3, 0.8)), ["gem_core"], "chest")
# belt
bv = ell_val((CX, 30.5, 44.5), (14.6, 7, 10.6))
belt = (bv <= 1) & (bv > 0.78) & (Y > 28) & (Y < 33)
put(belt, LEATHER, "body")
put(belt & (np.abs(Y - 30.5) < 0.5), ["gold0"], "body")
put(box(CX - 3.5, CX + 3.5, 27, 34, 53, 56), GOLD, "body", "y")
put(box(CX - 1.5, CX + 1.5, 29, 32, 55, 56.5), ["gem"], "body")
# front fauld cloth (red war apron) with gold border, tattered tail
for zf, sign in ((53.5, 1), (34.0, -1)):
    ap = box(CX - 8, CX + 8, 9, 29, zf, zf + 1.6)
    hang = 29 - Y
    ap &= ~((Y < 12) & (NOISE > 0.55))
    ap &= ~((Y < 15) & (np.abs(X - CX) < (15 - Y) * 0.9))  # V-cut
    # slight forward/back sway following the legs
    put(ap, CLOTH, "body", "y")
    edge = ap & ((np.abs(X - CX) > 6.8) | (Y > 27.5))
    put(edge, GOLD, "body")
    # emblem stripe
    put(ap & (np.abs(X - CX) < 1.2) & (Y > 16) & (Y < 26), GOLD, "body")
# side tassets (iron lames)
for s in (-1, 1):
    for i, y0 in enumerate((23,)):
        tv = ell_val((CX + s * 13.0, y0 + 2.5, 45), (3.6, 2.8, 7.0))
        put((tv <= 1) & (tv > 0.6) & (s * (X - CX) > 11), IRON, "body")
        put((tv <= 1) & (tv > 0.6) & (s * (X - CX) > 11) & (Y < y0 + 0.8), GOLD, "body")

# back plate + banner mount
put(box(CX - 9, CX + 9, 36, 48, 31, 34), LEATHER, "chest")
put(box(CX - 9, CX + 9, 41, 43, 30.5, 34), GOLD, "chest")

# ---------------------------------------------------------------- mane / beard over the collar
for i in range(44):
    ang = rng.uniform(-1.6, 1.6)
    r0 = rng.uniform(6, 9)
    a = (CX + math.sin(ang) * r0, rng.uniform(48, 53), 48 + math.cos(ang) * r0)
    ln = rng.uniform(4, 9)
    b = (a[0] + rng.uniform(-1, 1), a[1] - ln, a[2] + rng.uniform(0.5, 2.5))
    put(capsule(a, b, 1.7, 0.6)[0], MANE, "chest")
put(ellipsoid((CX, 49.0, 61), (5.0, 5.0, 3.0)), MANE, "head")  # chin beard

# ---------------------------------------------------------------- head (big, thrust forward)
HY, HZ = 57.0, 56.0       # skull centre
put(ellipsoid((CX, HY, HZ), (8.6, 7.4, 8.0)), FUR, "head")
put(ellipsoid((CX, HY + 1.5, HZ - 3), (7.6, 6.0, 6.0)), MANE, "head")            # shaggy poll
put(ellipsoid((CX, HY - 3.2, HZ + 8.0), (6.6, 5.4, 5.8)), ["muzzle0", "muzzle1", "muzzle2"], "head")
put(ellipsoid((CX, HY - 5.4, HZ + 7.0), (5.6, 2.8, 5.2)), ["muzzle0", "muzzle1"], "head")   # jaw
put((np.abs(Y - (HY - 5.0)) < 0.6) & (Z > HZ + 8) & ellipsoid((CX, HY - 4, HZ + 8.5), (7.0, 6, 6.2)), ["nose"], "head")
for s in (-1, 1):
    put(ellipsoid((CX + s * 2.8, HY - 2.4, HZ + 13.4), (1.5, 1.2, 1.0)), ["nose"], "head")   # nostrils
    put(capsule((CX + s * 4.2, HY - 5.4, HZ + 11.0), (CX + s * 5.2, HY - 1.6, HZ + 11.8), 1.0, 0.35)[0], ["horn0", "horn1"], "head")  # tusks
    put(ellipsoid((CX + s * 10.5, HY - 0.5, HZ - 2.5), (3.8, 1.4, 2.2)), FUR, "head")          # ears
    put(ellipsoid((CX + s * 10.9, HY - 0.5, HZ - 1.7), (2.5, 0.9, 1.1)), ["muzzle1"], "head")
rr = np.sqrt((X - CX) ** 2 + (Y - (HY - 6.4)) ** 2)
put((np.abs(rr - 3.0) < 0.8) & (np.abs(Z - (HZ + 13.9)) < 0.75) & (Y < HY - 4.2), ["gold2", "gold3"], "head")   # nose ring
put(ellipsoid((CX, HY + 2.6, HZ + 4.8), (8.8, 2.2, 3.4)), MANE, "head")                     # heavy brow
for s in (-1, 1):
    put(ellipsoid((CX + s * 5.0, HY + 0.6, HZ + 6.6), (2.3, 1.0, 1.2)), ["eye"], "head")
    put(ellipsoid((CX + s * 4.7, HY + 0.6, HZ + 7.4), (1.0, 0.6, 0.7)), ["eye_core"], "head")
    put(capsule((CX + s * 6.4, HY - 1.0, HZ + 6.5), (CX + s * 4.6, HY - 4.2, HZ + 9.6), 0.6, 0.5)[0], ["cloth3"], "head")  # war paint
# helmet cap
hv = ell_val((CX, HY, HZ - 0.5), (9.8, 8.6, 9.0))
helm = (hv <= 1) & (hv > 0.84) & (Y > HY + 2.6) & (Z < HZ + 5)
put(helm, IRON, "head", bias=0.1)
put(helm & (Y < HY + 3.8), GOLD, "head")
crest = box(CX - 1, CX + 1, HY + 3, HY + 11, HZ - 8, HZ + 5) & (Y < HY + 3 + (Z - (HZ - 8)) * 0.45) & ~ellipsoid((CX, HY, HZ - 0.5), (9.0, 7.8, 8.2))
put(crest, ["iron2", "iron3"], "head")
put(crest & (Y > HY + 3 + (Z - (HZ - 8)) * 0.45 - 1.0), ["gold2"], "head")
put(box(CX - 2, CX + 2, HY + 0.5, HY + 4, HZ + 5.5, HZ + 8.0), IRON, "head")               # nasal plate
put(box(CX - 0.7, CX + 0.7, HY - 1.5, HY + 4, HZ + 7.0, HZ + 8.6), GOLD, "head")

# ---------------------------------------------------------------- horns (huge aurochs horns)
def spline(pts, n):
    pts = [np.array(p, float) for p in pts]
    out = []
    P_ = [pts[0]] + pts + [pts[-1]]
    for i in range(1, len(P_) - 2):
        p0, p1, p2, p3 = P_[i - 1], P_[i], P_[i + 1], P_[i + 2]
        for k in range(n):
            t = k / n
            out.append(0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
    out.append(pts[-1])
    return out

for s in (-1, 1):
    ctrl = [(CX + s * 7, HY + 2.5, HZ - 1), (CX + s * 13.5, HY + 2.5, HZ - 1.0), (CX + s * 19.5, HY + 4.5, HZ + 1.0),
            (CX + s * 23, HY + 8.5, HZ + 3.0), (CX + s * 24, HY + 11.5, HZ + 5.5), (CX + s * 22, HY + 14.0, HZ + 8.5)]
    pts = spline(ctrl, 6)
    N = len(pts)
    for i in range(N - 1):
        u = i / (N - 1)
        r1 = 4.0 * (1 - u) ** 0.75 + 0.5
        r2 = 4.0 * (1 - (i + 1) / (N - 1)) ** 0.75 + 0.5
        a, b = pts[i], pts[i + 1]
        lo, hi = np.minimum(a, b) - 5, np.maximum(a, b) + 5
        sub = (X > lo[0]) & (X < hi[0]) & (Y > lo[1]) & (Y < hi[1]) & (Z > lo[2]) & (Z < hi[2])
        m = capsule(a, b, r1, r2)[0] & sub
        if u < 0.12:
            names = ["horn3", "horn2"]
        elif u < 0.6:
            names = ["horn0", "horn1", "horn1", "horn2"]
        elif u < 0.85:
            names = ["horn1", "horn2", "horn3"]
        else:
            names = ["horn3", "horn4"]
        put(m, names, "horns")
        # growth ridges
        if i % 4 == 2 and u < 0.7:
            put(m & (NOISE > 0.3), ["horn2"], "horns")
    # bronze war-rings
    for u0 in (0.10, 0.18):
        i = int(u0 * (N - 1)); a = pts[i]
        r = 3.6 * (1 - u0) ** 0.8 + 0.5 + 0.9
        put(bbox_mask(a, r + 1) & (np.sqrt((X - a[0]) ** 2 + (Y - a[1]) ** 2 + (Z - a[2]) ** 2) < r) &
            (np.abs((X - a[0]) * s * 0.9 + (Y - a[1]) * 0.25) < 0.9), GOLD, "horns")

# ---------------------------------------------------------------- pauldrons
for s in (-1, 1):
    side = "arm_r_upper" if s < 0 else "arm_l_upper"
    put(ellipsoid((CX + s * 16.5, 47, 45), (6.5, 6.5, 6.5)), FUR, side)
    for layer, (cy, ry, gold_band) in enumerate(((50.0, 5.4, 47.0), (47.0, 4.4, 43.6))):
        pv = ell_val((CX + s * (18.0 + layer * 1.0), cy, 45), (7.4 - layer * 0.3, ry, 7.6 - layer * 0.3))
        sh = (pv <= 1) & (pv > 0.72) & (Y > cy - ry * 0.45) & (s * (X - CX) > 10)
        put(sh, IRON, side, bias=0.05 * layer)
        put(sh & (Y < cy - ry * 0.45 + 1.0), GOLD, side)
    # spikes
    base = np.array((CX + s * 20, 53.5, 45))
    for dirv, L in (((s * 0.25, 1, 0.05), 8), ((s * 0.9, 0.7, 0.2), 7), ((s * 0.8, 0.55, -0.5), 6)):
        dv = norm(dirv)
        b0 = base + np.array((s * 0.5, -1.5, 0)) * (0 if L == 8 else 1)
        tip = b0 + dv * L
        put(capsule(b0, tip, 1.9, 0.25)[0], ["iron2", "iron3", "iron_edge"], side, "y")

# ---------------------------------------------------------------- arms
# right (weapon) arm, viewer-left (x low)
S = (CX - 18, 46, 45); E = (CX - 22.5, 34, 50); W = (CX - 21, 25.5, 56); Hd = (CX - 21, 23.5, 57)
put(capsule(S, E, 6.0, 5.0)[0], FUR, "arm_r_upper")
put(ellipsoid((CX - 19.5, 41, 46.5), (5, 6, 5)), FUR, "arm_r_upper")  # biceps
m, d, t = capsule(E, W, 5.0, 4.2); put(m, FUR, "arm_r_lower")
br = capsule(E, W, 6.0, 5.3)[0] & ~m & (t > 0.25)
put(br, IRON, "arm_r_lower"); put(br & (np.abs(t - 0.3) < 0.06), GOLD, "arm_r_lower")
put(ellipsoid(Hd, (4.3, 4.0, 4.3)), ["leather0", "leather1"], "arm_r_lower")
# left arm, clenched gauntlet with knuckle spikes
S2 = (CX + 18, 46, 45); E2 = (CX + 22.5, 34, 47); W2 = (CX + 21.5, 25, 51); H2 = (CX + 21.5, 22.5, 52)
put(capsule(S2, E2, 6.0, 5.0)[0], FUR, "arm_l_upper")
put(ellipsoid((CX + 19.5, 41, 46.5), (5, 6, 5)), FUR, "arm_l_upper")
m, d, t = capsule(E2, W2, 5.0, 4.2); put(m, FUR, "arm_l_lower")
br = capsule(E2, W2, 6.0, 5.3)[0] & ~m & (t > 0.25)
put(br, IRON, "arm_l_lower"); put(br & (np.abs(t - 0.3) < 0.06), GOLD, "arm_l_lower")
put(ellipsoid(H2, (4.6, 4.4, 4.6)), IRON, "arm_l_lower")
for k in (-2.4, 0, 2.4):
    a = (H2[0] + k * 0.6, H2[1] - 0.5, H2[2] + 3.6)
    put(capsule(a, (a[0], a[1] - 0.5, a[2] + 3.2), 1.1, 0.2)[0], ["iron_edge", "iron3"], "arm_l_lower")

# ---------------------------------------------------------------- weapon: "Taurus Cleaver" great-cleaver sword
grip = np.array((CX - 21, 24.0, 57.0))
d = norm((-0.30, 0.90, 0.32))                 # blade axis (up, outward, slightly forward)
w = norm(np.cross(d, (0, 0, 1)))              # width axis (in-plane, flat faces the front)
if w[0] > 0: w = -w                           # edge faces outward (viewer-left)
th = np.cross(d, w)                           # thickness axis
RX, RY, RZ = X - grip[0], Y - grip[1], Z - grip[2]
U = RX * d[0] + RY * d[1] + RZ * d[2]
V = RX * w[0] + RY * w[1] + RZ * w[2]
T = RX * th[0] + RY * th[1] + RZ * th[2]
near = (np.abs(RX) < 52) & (np.abs(RY) < 52) & (np.abs(RZ) < 52)
L0, L = 6.0, 46.0     # guard at u=6, tip at u=46
uu = U - L0
spine = -3.2
edge_v = np.where(uu < 30, 3.6 + uu * 0.11, 3.6 + 30 * 0.11 - (uu - 30) * 0.55)
tip_cut = V < spine + (L - L0 - uu) * 1.4   # angled cleaver tip
blade = near & (uu >= 0) & (uu <= L - L0) & (V >= spine) & (V <= edge_v) & tip_cut
half_t = 1.6 - 1.1 * np.clip((V - spine) / 8.0, 0, 1)
blade &= np.abs(T) <= half_t
# serrated notches on the edge
blade &= ~((V > edge_v - 1.2) & (np.mod(uu, 7.0) < 1.3) & (uu > 4) & (uu < 30))
put(blade, ["steel0", "steel1", "steel2"], "weapon")
put(blade & (V > edge_v - 1.2), ["steel_edge"], "weapon")
put(blade & (V < spine + 1.0), ["iron1", "iron2"], "weapon")
# glowing rune fuller
fuller = blade & (np.abs(V - 0.2) < 0.75) & (uu > 4) & (uu < 33) & (np.abs(T) > half_t - 1.0)
put(fuller, ["iron0"], "weapon")
glyph = fuller & ((np.mod(uu, 4.0) < 2.2) | (np.abs(V - 0.2) < 0.3))
put(glyph, ["rune"], "weapon")
# crossguard with curled bull-horn quillons
cg = near & (np.abs(U - L0 + 0.5) < 1.6) & (np.abs(V) < 8.5) & (np.abs(T) < 2.6)
put(cg, GOLD, "weapon", "y")
for sv in (-1, 1):
    qa = grip + d * (L0 - 0.5) + w * sv * 8
    qb = qa + d * 4.5 + w * sv * 1.5
    put(capsule(qa, qb, 1.8, 0.5)[0], ["gold1", "gold2"], "weapon")
put(near & (np.abs(U - L0 + 0.5) < 1.7) & (np.abs(V) < 1.6) & (np.abs(T) < 2.9), ["gem"], "weapon")
# grip + pommel
gm = near & (U > -9) & (U < L0 - 2) & (np.sqrt(V ** 2 + T ** 2) < 1.6)
put(gm, LEATHER, "weapon")
put(gm & (np.mod(U, 2.0) < 0.6), ["gold0"], "weapon")
pm = grip - d * 10.5
put(ellipsoid(pm, (2.4, 2.4, 2.4)), GOLD, "weapon")
# re-draw the hand around the grip so fingers wrap it
put(ellipsoid(Hd, (4.0, 3.2, 4.0)) & ~gm, ["leather0", "leather1"], "arm_r_lower")

# ---------------------------------------------------------------- tail
tp = spline([(CX, 30, 35), (CX, 24, 31), (CX + 2, 16, 29), (CX + 4, 10, 30)], 4)
for i in range(len(tp) - 1):
    put(capsule(tp[i], tp[i + 1], 1.6, 1.3)[0], FUR, "tail")
put(ellipsoid((CX + 4.5, 7.5, 30.5), (2.6, 4.0, 2.6)), MANE, "tail")

# ---------------------------------------------------------------- war banners (sashimono on back)
for s, nm in ((-1, "banner_r"), (1, "banner_l")):
    base = np.array((CX + s * 6, 36, 32.0)); top = np.array((CX + s * 17, 62, 28.0))
    put(capsule(base, top, 1.1, 1.0)[0], ["wood0", "wood1"], nm)
    for tb in (0.1, 0.45):
        c = base + (top - base) * tb
        put(capsule(c - (top - base) * 0.03, c + (top - base) * 0.03, 1.5, 1.5)[0], GOLD, nm)
    # finial: gold spear head
    put(capsule(top, top + np.array((s * 0.8, 5.5, -0.3)), 1.5, 0.2)[0], ["gold2", "gold3"], nm)
    put(capsule(top + np.array((-1.8, 0.8, 0)), top + np.array((1.8, 0.8, 0)), 0.6, 0.6)[0], ["gold1"], nm)
    # crossbar at top, flag hangs outward
    cb0 = top + np.array((0, -1.5, 0)); cb1 = cb0 + np.array((s * 18, 0.8, 0.5))
    put(capsule(cb0, cb1, 0.75, 0.6)[0], ["wood1"], nm)
    put(ellipsoid(cb1, (1.2, 1.2, 1.2)), ["gold2"], nm)
    # flag cloth
    for xi in range(18):
        fx = cb0[0] + s * (xi + 0.5)
        xo = xi / 17.0
        z0 = cb0[2] + 0.5 + 1.4 * math.sin(xi * 0.55 + (0 if s > 0 else 1.3))
        ytop = cb0[1] - 0.6 + xo * 0.8
        ybot = 45.0 + (abs(xo - 0.5) * 2) * 3.5 - (1 - abs(xo - 0.5) * 2) * 0.5   # swallowtail
        ybot = 36.5 + (5.0 if abs(xo - 0.5) < 0.2 else 0)
        for yi in range(int(ybot), int(ytop)):
            if yi < ybot + 2 and rng.random() < 0.35:
                continue
            zz = z0 + 0.35 * math.sin(yi * 0.4)
            ix, iy, iz = int(fx), yi, int(round(zz))
            # pole-local flag coords
            fu = xi - 8.5; fv = yi - 50.0
            col = CLOTH[min(3, max(0, int(rng.random() * 2 + (yi - 38) / 10)))]
            if xi in (0, 17) or yi >= int(ytop) - 1:
                col = "gold1"
            # emblem: horned crescent + ring
            rr2 = math.hypot(fu, fv - 0.5)
            if (4.2 <= rr2 <= 5.8 and fv >= 0.0) or (rr2 <= 2.0) or (abs(fu) <= 0.7 and -7.5 < fv < -2.0) \
               or (abs(abs(fu) - 5.0) < 0.9 and 0 < fv - 4.5 < 3.5):
                col = "emblem"
            for dz in (0,):
                G[ix, iy, iz + dz] = PIDX[col]; P[ix, iy, iz + dz] = PART_IDX[nm]

# ---------------------------------------------------------------- export
occ = G >= 0
pad = np.pad(occ, 1)
interior = pad[2:, 1:-1, 1:-1] & pad[:-2, 1:-1, 1:-1] & pad[1:-1, 2:, 1:-1] & pad[1:-1, :-2, 1:-1] & pad[1:-1, 1:-1, 2:] & pad[1:-1, 1:-1, :-2]
surf = occ & ~interior
idx = np.argwhere(occ)
mn = idx.min(0); mx = idx.max(0)
sidx = np.argwhere(surf)
vox = []
vparts = []
for (x, y, z) in sidx:
    vox += [int(x - mn[0]), int(y - mn[1]), int(z - mn[2]), int(G[x, y, z])]
    vparts.append(int(P[x, y, z]))
size = (mx - mn + 1).tolist()
for p in PARTS:
    p["pivot"] = [round(p["pivot"][0] - mn[0], 2), round(p["pivot"][1] - mn[1], 2), round(p["pivot"][2] - mn[2], 2)]
part_counts = {p["name"]: 0 for p in PARTS}
for v in vparts:
    part_counts[PARTS[v]["name"]] += 1

out = {
    "format": "boss-voxel/1",
    "floor": 2,
    "name": "Baran the General Taurus",
    "name_ja": "バラン・ザ・ジェネラルトーラス",
    "area": "Pasture (牧草地)",
    "archetype": "human",
    "features": ["beast", "bull", "horns", "armor", "greatsword", "banner", "glow_eyes"],
    "motif": "Bipedal bull warlord: aurochs horns, iron cuirass, twin war banners on the back, rune-lit great-cleaver",
    "colors": {"main": "#4b301b", "sub": "#373d45", "accent": "#d9a83f", "eye": "#ff6a10"},
    "axes": "x=right(+), y=up(+), z=front(+); origin = min corner; 1 unit = 1 voxel",
    "voxels_per_block": VPB,
    "size": size,
    "size_blocks": [round(s / VPB, 2) for s in size],
    "body_height_blocks": round((HY + 8.6 - mn[1]) / VPB, 2),
    "head": [CX - int(mn[0]), 55 - int(mn[1]), 58 - int(mn[2])],
    "palette": [{"rgb": p["rgb"], "glow": p["glow"], "name": p["name"]} for p in PAL],
    "parts": PARTS,
    "part_voxel_counts": part_counts,
    "voxel_count": len(vox),
    "voxel_count_note": "flat array length (x4), same convention as boss_voxels_94; actual voxels = voxel_count_actual",
    "voxel_count_actual": len(vparts),
    "voxels_layout": "flat [x,y,z,paletteIndex, ...]",
    "voxels": vox,
    "voxel_parts_layout": "flat [partIndex, ...] aligned with voxels (one entry per voxel)",
    "voxel_parts": vparts,
}
path = sys.argv[1]
with open(path, "w") as f:
    json.dump(out, f, separators=(",", ":"))
print("surface voxels:", len(vparts), "filled:", int(occ.sum()), "size(vox):", size, "blocks:", out["size_blocks"])
print(part_counts)
