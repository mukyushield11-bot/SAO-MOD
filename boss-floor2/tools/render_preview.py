#!/usr/bin/env python3
"""Software voxel renderer for boss-voxel/1 JSON -> 3-view preview PNG with player scale + captions."""
import json, math, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import convolve

SS = 2            # supersample
PPV = 6.6         # output pixels per voxel
FONT_B = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FONT_R = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"


def hex2rgb(h):
    h = h.lstrip("#"); return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def load(path):
    m = json.load(open(path))
    v = np.array(m["voxels"], np.int32).reshape(-1, 4)
    return m, v


FACES = [  # normal, 4 corners (unit cube offsets)
    ((1, 0, 0), [(1, 0, 0), (1, 1, 0), (1, 1, 1), (1, 0, 1)]),
    ((-1, 0, 0), [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)]),
    ((0, 1, 0), [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)]),
    ((0, -1, 0), [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)]),
    ((0, 0, 1), [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)]),
    ((0, 0, -1), [(0, 0, 0), (0, 1, 0), (1, 1, 0), (1, 0, 0)]),
]


def render_view(m, vox, yaw_deg, pitch_deg, out_w, out_h, ground_px):
    size = m["size"]
    pal = m["palette"]
    cols = np.array([hex2rgb(p["rgb"]) for p in pal])
    glow = np.array([bool(p.get("glow")) for p in pal])
    occ = np.zeros((size[0] + 2, size[1] + 2, size[2] + 2), bool)
    occ[vox[:, 0] + 1, vox[:, 1] + 1, vox[:, 2] + 1] = True
    aoN = convolve(occ.astype(np.int16), np.ones((3, 3, 3), np.int16), mode="constant")

    yaw, pitch = math.radians(yaw_deg), math.radians(pitch_deg)
    # camera basis: camera looks toward -forward. yaw rotates around y.
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)
    fwd = np.array([sy * cp, sp, cy * cp])        # direction from model to camera
    right = np.array([cy, 0, -sy])
    up = np.cross(fwd, right)
    up = -up if up[1] < 0 else up
    cx0, cz0 = size[0] / 2, size[2] / 2
    L = np.array([-0.45, 0.8, 0.55]); L /= np.linalg.norm(L)
    L2 = np.array([0.7, 0.2, -0.6]); L2 /= np.linalg.norm(L2)   # cool rim light from back-right

    S = PPV * SS
    W, H = out_w * SS, out_h * SS
    polys = []
    for n, corners in FACES:
        n = np.array(n)
        if n @ fwd <= 1e-6:
            continue
        nb = occ[vox[:, 0] + 1 + n[0], vox[:, 1] + 1 + n[1], vox[:, 2] + 1 + n[2]]
        sel = vox[~nb]
        if len(sel) == 0:
            continue
        ao = aoN[sel[:, 0] + 1 + n[0], sel[:, 1] + 1 + n[1], sel[:, 2] + 1 + n[2]]
        aof = np.clip(1.08 - 0.045 * ao, 0.5, 1.0)
        diff = max(0.0, float(n @ L)); rim = max(0.0, float(n @ L2))
        base = cols[sel[:, 3]]
        lit = base * (0.42 + 0.72 * diff) * aof[:, None] + np.array([70, 90, 125]) * 0.18 * rim * aof[:, None]
        # subtle height gradient (lighter top)
        lit *= (0.88 + 0.18 * sel[:, 1] / size[1])[:, None]
        g = glow[sel[:, 3]]
        lit[g] = base[g] * 1.12 + 25
        lit = np.clip(lit, 0, 255).astype(np.uint8)
        for k in range(len(sel)):
            x, y, z, p = sel[k]
            pts = []
            for c in corners:
                wx = x + c[0] - cx0; wy = y + c[1]; wz = z + c[2] - cz0
                pts.append((wx, wy, wz))
            pts = np.array(pts, float)
            sx = pts @ right; syy = pts @ up; dep = pts @ fwd
            scr = [(W / 2 + sx[i] * S, ground_px * SS - syy[i] * S) for i in range(4)]
            polys.append((dep.mean(), scr, tuple(lit[k]), g[k]))
    polys.sort(key=lambda t: t[0])
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gl = Image.new("RGB", (W, H), (0, 0, 0))
    d = ImageDraw.Draw(img); dg = ImageDraw.Draw(gl)
    for dep, scr, col, g in polys:
        d.polygon(scr, fill=col + (255,))
        if g:
            dg.polygon(scr, fill=col)
        else:
            dg.polygon(scr, fill=(0, 0, 0))
    # edges darkening via alpha outline: cheap silhouette outline
    a = img.split()[3]
    edge = a.filter(ImageFilter.MaxFilter(5))
    outline = Image.new("RGBA", (W, H), (8, 6, 10, 255)); outline.putalpha(edge)
    outline.alpha_composite(img)
    img = outline.resize((out_w, out_h), Image.LANCZOS)
    gl = gl.resize((out_w, out_h), Image.LANCZOS)
    return img, gl


def player_silhouette(draw, x, ground, ppb, color):
    s = ppb / 16.0  # 1 block = 16 player pixels; player 32 tall (= 2?) -> use 1.8 blocks: 28.8px
    h = 1.8 * ppb
    hw = 0.5 * ppb * 0.5
    # head 0.5 block, body 0.65, legs 0.65 (sum 1.8)
    hd = 0.5 * ppb; bd = 0.65 * ppb; lg = 0.65 * ppb
    draw.rectangle([x - hd / 2, ground - h, x + hd / 2, ground - h + hd], fill=color)
    draw.rectangle([x - hd / 2, ground - lg - bd, x + hd / 2, ground - lg], fill=color)
    draw.rectangle([x - hd / 2 - 0.25 * ppb, ground - lg - bd, x - hd / 2 - 1, ground - lg - 0.05 * ppb], fill=color)
    draw.rectangle([x + hd / 2 + 1, ground - lg - bd, x + hd / 2 + 0.25 * ppb, ground - lg - 0.05 * ppb], fill=color)
    draw.rectangle([x - hd / 2, ground - lg, x - 1, ground], fill=color)
    draw.rectangle([x + 1, ground - lg, x + hd / 2, ground], fill=color)
    # sword in player hand for flavour
    draw.line([x + hd / 2 + 0.12 * ppb, ground - lg - 0.05 * ppb, x + hd / 2 + 0.55 * ppb, ground - lg - 0.75 * ppb], fill=color, width=max(2, int(ppb * 0.06)))


def main():
    model_path, out_path = sys.argv[1], sys.argv[2]
    m, vox = load(model_path)
    vpb = m.get("voxels_per_block", 12)
    ppb = PPV * vpb
    PW, PH = 600, 700
    ground = PH - 70
    views = [("FRONT", 0, 8), ("3/4 VIEW", 38, 14), ("SIDE", 90, 6)]
    hdr, ftr = 132, 110
    canvas = Image.new("RGB", (PW * 3 + 40, hdr + PH + ftr), (14, 16, 24))
    # vertical gradient background
    bg = np.zeros((canvas.height, canvas.width, 3), float)
    t = np.linspace(0, 1, canvas.height)[:, None]
    bg[:] = (np.array([18, 22, 34]) * (1 - t) + np.array([8, 9, 14]) * t)[:, None, :]
    canvas = Image.fromarray(bg.astype(np.uint8))
    d = ImageDraw.Draw(canvas)
    fB = lambda s: ImageFont.truetype(FONT_B, s)
    fR = lambda s: ImageFont.truetype(FONT_R, s)

    height_blocks = m["size"][1] / vpb
    for i, (label, yaw, pitch) in enumerate(views):
        ox, oy = 20 + i * PW, hdr
        panel = Image.new("RGBA", (PW, PH), (0, 0, 0, 0))
        pd = ImageDraw.Draw(panel)
        # panel bg with radial warm glow
        yy, xx = np.mgrid[0:PH, 0:PW]
        r = np.sqrt(((xx - PW / 2) / (PW * 0.6)) ** 2 + ((yy - PH * 0.45) / (PH * 0.6)) ** 2)
        base = np.stack([24 + 26 * np.clip(1 - r, 0, 1), 26 + 14 * np.clip(1 - r, 0, 1), 36 + 10 * np.clip(1 - r, 0, 1)], -1)
        # ground strip (dark pasture)
        gmask = yy > ground
        base[gmask] = np.array([22, 34, 22]) * (1 - (yy[gmask] - ground) / (PH - ground) * 0.6)[:, None]
        panel = Image.fromarray(base.astype(np.uint8)).convert("RGBA")
        pd = ImageDraw.Draw(panel)
        # block grid lines
        for b in range(0, 8):
            yb = ground - b * ppb
            if yb < 10: break
            pd.line([(46, yb), (PW - 10, yb)], fill=(48, 54, 72, 255), width=1)
            pd.text((10, yb - 10), f"{b}" if b else "0 blk", font=fR(15), fill=(120, 130, 160))
        # ground shadow
        sh = Image.new("L", (PW, PH), 0); sd = ImageDraw.Draw(sh)
        sd.ellipse([PW / 2 - 230, ground - 18, PW / 2 + 230, ground + 18], fill=150)
        sh = sh.filter(ImageFilter.GaussianBlur(10))
        panel.paste((5, 6, 8, 255), (0, 0), sh)
        img, gl = render_view(m, vox, yaw, pitch, PW, PH, ground)
        # bloom
        bloom = np.asarray(gl.filter(ImageFilter.GaussianBlur(14)), float) * 1.6 + np.asarray(gl.filter(ImageFilter.GaussianBlur(4)), float) * 0.9
        pan = np.asarray(panel.convert("RGB"), float)
        panel = Image.fromarray(np.clip(pan, 0, 255).astype(np.uint8)).convert("RGBA")
        panel.alpha_composite(img)
        pan = np.asarray(panel.convert("RGB"), float) + bloom
        panel = Image.fromarray(np.clip(pan, 0, 255).astype(np.uint8)).convert("RGBA")
        pd = ImageDraw.Draw(panel)
        # player silhouette
        px = PW - 62
        player_silhouette(pd, px, ground, ppb, (92, 196, 220, 255))
        pd.text((px - 58, ground + 8), "Player 1.8 blocks", font=fR(14), fill=(140, 205, 225))
        # height marker
        top = ground - height_blocks * ppb
        pd.line([(40, top), (PW - 100, top)], fill=(230, 170, 70, 255), width=1)
        pd.text((50, top - 22), f"{height_blocks:.1f} blocks (top of horns/banners)", font=fR(15), fill=(235, 185, 90))
        canvas.paste(panel.convert("RGB"), (ox, oy))
        d.rectangle([ox, oy, ox + PW - 1, oy + PH - 1], outline=(60, 66, 90))
        d.text((ox + 14, oy + PH + 8), label, font=fB(22), fill=(190, 200, 225))

    d.text((24, 14), m["name"], font=fB(44), fill=(245, 222, 160))
    d.text((26, 72), f"Aincrad Floor 2 Boss  ·  {m.get('name_ja','')}  ·  Theme: {m['area']}", font=fR(22), fill=(190, 198, 220))
    d.text((26, 100), f"Height {m['size_blocks'][1]:.1f} blocks (body {m.get('body_height_blocks', 0):.1f})  ·  Width {m['size_blocks'][0]:.1f}  ·  {m['voxel_count_actual']:,} voxels  ·  HP/ATK TBD (provisional)", font=fR(18), fill=(150, 160, 185))
    fy = hdr + PH + 46
    d.text((24, fy), "Preview only — not implemented. Original (non-canon) design; replace if a canon floor-2 boss look is specified.", font=fR(18), fill=(150, 156, 175))
    d.text((24, fy + 26), "Glow: eyes / chest gem / blade runes.  Parts: head, horns, chest, body, arms(upper/lower), legs(upper/lower), tail, weapon, banner_l/r", font=fR(16), fill=(120, 128, 150))
    canvas.save(out_path)
    print("saved", out_path, canvas.size)


if __name__ == "__main__":
    main()
