#!/usr/bin/env python3
"""fix294 preview: slime silhouette rebuilt to the user's
reference sheet (image-223903ab) -- stepped pyramid tiers,
diamond core gem, white highlight, per-family top decoration,
floating halo for lords. Isometric render from the supplied
palette textures (byte-identical to SAOMOD-Slimes28-PNG.zip).
Asserts the renderer carries the new plan and no cheeks /
droplet / crown band remain."""
import hashlib, io, math, pathlib, zipfile
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = pathlib.Path.home() / "workspace/user/files/SAOMOD-Slimes28-PNG.zip"
TEXDIR = ROOT / "src/main/resources/assets/saomod/textures/entity"
renderer = (ROOT / "src/main/java/com/example/saomod/client/SlimeMobRenderer.java").read_text()
for marker in ["Stepped pyramid", "Diamond core gem", "shardCrown",
               "Floating segmented halo", "platePatches"]:
    assert marker in renderer, marker
for gone in ["Cheeks", "Droplet on top", "case CROWN", "case PLATE",
             "case SHARD", "case PUFF"]:
    assert gone not in renderer, gone
ORDER = """aqua_slime poison_slime metal_slime crystal_slime
sludge_slime mire_slime static_sludge_slime bog_lord_slime
salt_slime brine_slime static_salt_slime salt_lord_slime
geode_slime amethyst_slime armored_geode_slime cavern_lord_slime
ice_slime thin_ice_slime static_ice_slime glacier_lord_slime
magma_slime lava_slime armored_magma_slime caldera_lord_slime
cloud_slime cumulus_slime armored_cloud_slime sky_lord_slime""".split()
tex = {}
with zipfile.ZipFile(PACK) as z:
    for n in ORDER:
        data = z.read(f"assets/saomod/textures/entity/{n}.png")
        local = (TEXDIR / f"{n}.png").read_bytes()
        assert hashlib.md5(data).digest() == hashlib.md5(local).digest(), n
        tex[n] = Image.open(io.BytesIO(data)).convert("RGBA")

def tile_rgb(t, idx):
    x, y = (idx % 16) * 8, (idx // 16) * 8
    px = [c for c in t.crop((x, y, x + 8, y + 8)).getdata() if c[3] > 10]
    if not px:
        return (200, 200, 200)
    return tuple(sum(c[i] for c in px) // len(px) for i in range(3))

def shade(c, f):
    return tuple(min(255, int(v * f)) for v in c)

# isometric: x right-down, z left-down, y up
def proj(cx, base, x, y, z, s):
    return (cx + (x - z) * 0.866 * s, base + (x + z) * 0.5 * s - y * s)

def box(d, cx, base, x, y, z, sx, sy, sz, rgb, s):
    # top, right(+x), left(+z front) faces
    p = lambda X, Y, Z: proj(cx, base, X, Y, Z, s)
    d.polygon([p(x, y + sy, z), p(x + sx, y + sy, z),
               p(x + sx, y + sy, z + sz), p(x, y + sy, z + sz)],
              fill=shade(rgb, 1.08))
    d.polygon([p(x + sx, y, z), p(x + sx, y + sy, z),
               p(x + sx, y + sy, z + sz), p(x + sx, y, z + sz)],
              fill=shade(rgb, 0.78))
    d.polygon([p(x, y, z + sz), p(x + sx, y, z + sz),
               p(x + sx, y + sy, z + sz), p(x, y + sy, z + sz)],
              fill=shade(rgb, 0.94))

def draw_slime(d, name, cx, base, s=4.6):
    t = tex[name]
    flat = any(k in name for k in ("sludge", "mire", "bog", "cloud", "cumulus", "sky_lord"))
    tiers = ([(18, 1.5), (16.5, 1.9), (14.5, 1.9), (12, 1.7), (9.5, 1.4)]
             if flat else
             [(17, 1.6), (15.5, 2.2), (13.5, 2.2), (11, 2.0), (8.5, 1.6)])
    y = 0.0
    for i, (w, h) in enumerate(tiers):
        dep = w * 0.92
        box(d, cx, base, -w / 2, y, -dep / 2, w, h, dep,
            tile_rgb(t, 1 + i), s)
        y += h
    top = y
    front2 = tiers[1][0] * 0.46
    # diamond gem front-right + white centre, highlight upper-left
    gx, gy = proj(cx, base, 2.25, 3.45, front2 + 0.4, s)
    r = 2.25 * s
    d.polygon([(gx, gy - r), (gx + r * 0.8, gy), (gx, gy + r),
               (gx - r * 0.8, gy)], fill=tile_rgb(t, 10),
              outline=shade(tile_rgb(t, 9), 0.9))
    r2 = r * 0.42
    d.polygon([(gx, gy - r2), (gx + r2 * 0.8, gy), (gx, gy + r2),
               (gx - r2 * 0.8, gy)], fill=(255, 255, 255))
    hx, hy = proj(cx, base, -3.0, top - 2.0, tiers[3][0] * 0.46 + 0.3, s)
    d.rectangle([hx - 0.55 * s, hy - 0.55 * s, hx + 0.55 * s,
                 hy + 0.55 * s], fill=(255, 255, 255))
    # top decoration per family
    if name in ("crystal_slime",) or name.startswith(("geode", "amethyst",
            "cavern", "ice", "thin_ice", "static_ice", "glacier")):
        for i, ang in enumerate((-38, -25, -12, 0, 12, 25, 38)):
            bx = (i - 3) * 1.55
            h = (2.6, 3.6, 4.4, 4.9, 4.4, 3.6, 2.6)[i]
            tipx = bx + math.sin(math.radians(ang)) * h
            p0 = proj(cx, base, bx - 0.75, top - 0.4, -0.75, s)
            p1 = proj(cx, base, bx + 0.75, top - 0.4, -0.75, s)
            p2 = proj(cx, base, tipx, top - 0.4 + h, -0.75, s)
            d.polygon([p0, p1, p2], fill=tile_rgb(t, 15 + i % 5))
    elif name in ("aqua_slime", "poison_slime", "metal_slime"):
        p0 = proj(cx, base, -3.2, top - 0.3, -0.6, s)
        p1 = proj(cx, base, -1.2, top - 0.3, -0.6, s)
        p2 = proj(cx, base, -3.4, top + 2.9, -0.6, s)
        d.polygon([p0, p1, p2], fill=tile_rgb(t, 15))
        p0 = proj(cx, base, -0.4, top - 0.3, -0.4, s)
        p1 = proj(cx, base, 0.9, top - 0.3, -0.4, s)
        p2 = proj(cx, base, 0.9, top + 1.9, -0.4, s)
        d.polygon([p0, p1, p2], fill=tile_rgb(t, 16))
    elif "salt" in name or "brine" in name:
        for i, (bx, bz) in enumerate(((-3.6, -2.6), (-1.4, -3.4),
                (1.2, -3.2), (3.4, -2.2), (-2.6, 2.4), (2.8, 2.6))):
            box(d, cx, base, bx, top - 0.25, bz, 1.15, 1.5, 1.15,
                tile_rgb(t, 15 + i % 4), s)
    elif any(k in name for k in ("sludge", "mire", "bog")):
        box(d, cx, base, -3.4, top - 0.4, -2.2, 3.2, 1.5, 3.0,
            tile_rgb(t, 15), s)
        box(d, cx, base, 1.6, top - 0.4, -3.0, 2.4, 1.9, 2.4,
            tile_rgb(t, 16), s)
    elif any(k in name for k in ("magma", "lava", "caldera")):
        box(d, cx, base, -4.6, top - 0.5, -1.6, 2.0, 2.6, 2.2,
            tile_rgb(t, 15), s)
        box(d, cx, base, 2.8, top - 0.5, -1.6, 2.0, 2.6, 2.2,
            tile_rgb(t, 15), s)
        for x0, x1 in ((-4.9, -3.4), (4.6, 3.4)):
            d.line([proj(cx, base, x0, 5.2, front2 + 0.3, s),
                    proj(cx, base, x1, 1.8, front2 + 0.3, s)],
                   fill=tile_rgb(t, 12), width=max(2, int(s)))
    elif any(k in name for k in ("cloud", "cumulus", "sky_lord")):
        box(d, cx, base, -4.8, top - 0.35, -3.2, 6.4, 1.3, 5.6,
            tile_rgb(t, 15), s)
        box(d, cx, base, -1.2, top + 0.75, -2.4, 4.6, 1.2, 4.2,
            tile_rgb(t, 16), s)
    if name.startswith("static_"):
        patch = tile_rgb(t, 20 if "sludge" in name else 22)
        box(d, cx, base, 7.6, 4.6, 0.6, 0.55, 2.2, 4.0, patch, s)
        box(d, cx, base, -5.4, top - 1.9, tiers[3][0] * 0.46, 2.8,
            1.1, 0.4, patch, s)
    if "armored" in name:
        plate = tile_rgb(t, 22 if "geode" in name else 15)
        box(d, cx, base, 7.55, 3.2, -3.0, 0.6, 3.0, 6.0, plate, s)
    if "lord" in name:
        gold = {"bog_lord_slime": 24, "salt_lord_slime": 23,
                "cavern_lord_slime": 23, "glacier_lord_slime": 23,
                "caldera_lord_slime": 23, "sky_lord_slime": 19}[name]
        hy = top + 5.2
        for i in range(12):
            a = i * math.pi / 6
            hx2, hz2 = math.cos(a) * 5.6, math.sin(a) * 5.6
            px, py = proj(cx, base, hx2, hy, hz2, s)
            rgb = tile_rgb(t, gold) if i % 2 == 0 else (255, 255, 255)
            d.ellipse([px - 1.25 * s, py - 0.35 * s, px + 1.25 * s,
                       py + 0.35 * s], fill=rgb)

W, H = 1280, 1720
img = Image.new("RGB", (W, H), (52, 64, 84))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
except OSError:
    font = small = ImageFont.load_default()
d.text((32, 18), "fix294 スライム28種（参考シート通りの体型）",
       fill=(240, 244, 248), font=font)
d.text((32, 58), "段々ピラミッド＋菱形コア＋白ハイライト／結晶冠・塩の欠片・"
       "マグマの角と亀裂・雲の層／ロードは浮遊リング。テクスチャ改変なし",
       fill=(190, 205, 225), font=small)
for i, n in enumerate(ORDER):
    col, row = i % 4, i // 4
    cx, base = 165 + col * 320, 300 + row * 205
    draw_slime(d, n, cx, base)
    tw = d.textlength(n, font=small)
    d.text((cx - tw / 2, base + 72), n, fill=(225, 232, 242), font=small)
img.save(ROOT / "preview_fix294_slimes.png")
print("ok fix294 preview, 28 textures byte-identical, new silhouette")
