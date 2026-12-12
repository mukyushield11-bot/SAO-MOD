#!/usr/bin/env python3
"""fix20: boss sprite atlases from user images (cutout -> parts -> atlas + Java data).

Input cutouts: tools/fix20_cutouts/<boss>.png (rembg for JPG, original alpha for PNG).
Output:
  src/main/resources/assets/saomod/textures/entity/boss_sprite/<boss>.png  (atlas)
  src/main/java/com/example/saomod/client/BossSpriteData.java
  preview_fix20_parts.png (cutout + part outlines)
"""
import os, math, json
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.expanduser('~/workspace/minecraft-mod')
CUT = os.path.join(ROOT, 'tools/fix20_cutouts')
TEXDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/textures/entity/boss_sprite')
os.makedirs(TEXDIR, exist_ok=True)

# anim codes (must match BossRenderer)
NONE, FLAP_L, FLAP_R, SWING_L, SWING_R, WAVE, LEG_L, LEG_R, TAIL, SLAM_L, SLAM_R, HEAD, SWAY, PULSE = range(14)

def R(x0, y0, x1, y1):
    return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]

def mirror(poly):
    return [(1 - x, y) for x, y in reversed(poly)]

# part = (name, polygon(norm, y down), pivot(norm), z, anim, amp_deg, phase, inpaint_base)
BOSSES = {
 'sword_golem': dict(height=6.4, fly=False, parts=[
   ('armL', [(0,0),(0.37,0.06),(0.35,0.72),(0.01,0.80)], (0.34,0.20), 3, SWING_L, 10, 0, False),
   ('armR', mirror([(0,0),(0.37,0.06),(0.35,0.72),(0.01,0.80)]), (0.66,0.20), 3, SWING_R, 10, 0, False),
   ('legL', R(0.04,0.52,0.43,1.0), (0.34,0.56), 2, LEG_L, 7, 0, False),
   ('legR', R(0.57,0.52,0.96,1.0), (0.66,0.56), 2, LEG_R, 7, 0, False),
 ]),
 'xrphan_white_wyrm': dict(height=4.3, fly=True, parts=[
   ('wingL', [(0,0.02),(0.41,0.08),(0.41,0.58),(0.06,0.80)], (0.40,0.30), 1, FLAP_L, 13, 0, False),
   ('wingR', mirror([(0,0.02),(0.41,0.08),(0.41,0.58),(0.06,0.80)]), (0.60,0.30), 1, FLAP_R, 13, 0, False),
   ('tail', R(0.54,0.66,1.0,0.94), (0.56,0.80), 1, TAIL, 6, 0, False),
   ('head', R(0.42,0.0,0.68,0.32), (0.51,0.30), 3, HEAD, 5, 0, True),
 ]),
 'fatal_scythe': dict(height=5.4, fly=True, parts=[
   ('scythe', [(0,0.10),(0.28,0.28),(0.64,0.80),(0.46,0.95),(0.03,0.58)], (0.50,0.58), 3, SWING_L, 14, 0, False),
   ('armR', R(0.66,0.16,0.94,0.46), (0.70,0.26), 3, SWING_R, 8, 0, True),
   ('robe', R(0.36,0.52,0.98,1.0), (0.66,0.54), 2, SWAY, 4, 0, True),
 ]),
 'skull_reaper': dict(height=3.7, fly=False, parts=[
   ('armL', [(0,0.04),(0.35,0.04),(0.37,0.64),(0.01,0.70)], (0.33,0.22), 3, SWING_L, 12, 0, False),
   ('armR', [(0.42,0.04),(0.74,0.04),(0.72,0.64),(0.44,0.56)], (0.46,0.22), 3, SWING_R, 12, 0, False),
   ('legs', R(0.03,0.54,0.52,0.98), (0.28,0.56), 2, LEG_L, 4, 0, False),
   ('tail1', R(0.52,0.44,0.70,0.88), (0.53,0.62), 1, WAVE, 5, 0.0, False),
   ('tail2', R(0.70,0.44,0.87,0.86), (0.71,0.62), 1, WAVE, 6, 1.2, False),
   ('tail3', R(0.87,0.44,1.0,0.82), (0.88,0.60), 1, WAVE, 7, 2.4, False),
 ]),
 'incarnate_of_radius': dict(height=7.2, fly=True, parts=[
   ('appendL', R(0.0,0.16,0.35,0.64), (0.33,0.34), 1, WAVE, 6, 0.0, False),
   ('appendR', R(0.65,0.16,1.0,0.64), (0.67,0.34), 1, WAVE, 6, 1.6, False),
   ('weaponL', R(0.0,0.04,0.31,0.78), (0.27,0.44), 3, SWING_L, 9, 0, False),
   ('weaponR', R(0.69,0.04,1.0,0.78), (0.73,0.44), 3, SWING_R, 9, 0, False),
   ('skirt', R(0.24,0.56,0.76,1.0), (0.50,0.58), 2, SWAY, 3, 0, True),
   ('head', R(0.34,0.0,0.66,0.34), (0.50,0.32), 4, HEAD, 3, 0, True),
 ]),
 'gleam_eyes': dict(height=4.8, fly=False, parts=[
   ('sword', R(0.50,0.16,1.0,0.56), (0.54,0.42), 3, SWING_R, 13, 0, False),
   ('tail', R(0.0,0.30,0.31,0.64), (0.29,0.44), 1, TAIL, 9, 0, False),
   ('legL', R(0.16,0.54,0.49,1.0), (0.36,0.58), 2, LEG_L, 8, 0, True),
   ('legR', R(0.49,0.54,0.80,1.0), (0.58,0.58), 2, LEG_R, 8, 0, True),
 ]),
 'kagachi_samurai_lord': dict(height=4.6, fly=False, parts=[
   ('swordArm', [(0,0.42),(0.39,0.33),(0.43,0.74),(0.04,0.98)], (0.37,0.48), 3, SWING_L, 14, 0, False),
   ('armR', R(0.61,0.30,0.97,0.74), (0.66,0.40), 3, SWING_R, 9, 0, True),
   ('legL', R(0.10,0.58,0.49,1.0), (0.36,0.62), 2, LEG_L, 7, 0, True),
   ('legR', R(0.51,0.58,0.90,1.0), (0.62,0.62), 2, LEG_R, 7, 0, True),
 ]),
 'nicholas_renegade': dict(height=4.4, fly=False, parts=[
   ('armL', R(0.01,0.24,0.35,0.80), (0.31,0.30), 3, SLAM_L, 11, 0, False),
   ('armR', R(0.65,0.24,0.99,0.80), (0.69,0.30), 3, SLAM_R, 11, 0, False),
   ('legL', R(0.20,0.64,0.49,1.0), (0.38,0.68), 2, LEG_L, 7, 0, True),
   ('legR', R(0.51,0.64,0.80,1.0), (0.62,0.68), 2, LEG_R, 7, 0, True),
 ]),
 'abyssal_horror': dict(height=5.6, fly=True, parts=[
   ('tentL', R(0.0,0.04,0.37,0.97), (0.35,0.48), 1, WAVE, 7, 0.0, False),
   ('tentR', R(0.63,0.04,1.0,0.97), (0.65,0.48), 1, WAVE, 7, 1.6, False),
   ('tentTop', R(0.24,0.0,0.76,0.36), (0.50,0.34), 1, WAVE, 5, 3.1, False),
   ('body', R(0.31,0.24,0.69,0.78), (0.50,0.50), 3, PULSE, 4, 0, True),
 ]),
}
# illfang: two forms in one image, split at x=0.5
ILLFANG_PARTS = [
   ('armL', R(0.0,0.08,0.31,0.78), (0.27,0.24), 3, SWING_L, 11, 0, False),
   ('armR', R(0.69,0.22,1.0,0.88), (0.73,0.36), 3, SWING_R, 11, 0, False),
   ('legL', R(0.13,0.66,0.49,1.0), (0.36,0.70), 2, LEG_L, 7, 0, True),
   ('legR', R(0.51,0.66,0.87,1.0), (0.64,0.70), 2, LEG_R, 7, 0, True),
]

def clean_alpha(im):
    """Erode alpha a touch + kill saturated fringe pixels at the edge."""
    a = np.array(im).astype(np.int16)
    alpha = a[:, :, 3]
    # erode: min over 3x3 twice (approx 2px at source res)
    for _ in range(2):
        p = np.pad(alpha, 1, mode='edge')
        alpha = np.minimum.reduce([p[i:i+alpha.shape[0], j:j+alpha.shape[1]]
                                   for i in range(3) for j in range(3)])
    # fringe: semi-transparent pixels that are hyper-saturated (yellow/red/blue halos)
    rgb = a[:, :, :3]
    sat = rgb.max(axis=2) - rgb.min(axis=2)
    fringe = (alpha > 0) & (alpha < 200) & (sat > 140)
    alpha = np.where(fringe, 0, alpha)
    a[:, :, 3] = alpha
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')

def poly_mask(size, poly):
    m = Image.new('L', size, 0)
    ImageDraw.Draw(m).polygon([(x * size[0], y * size[1]) for x, y in poly], fill=255)
    return np.array(m) > 0

def inpaint(im, hole):
    """Fill hole RGB by iterative blur diffusion; alpha untouched."""
    arr = np.array(im).astype(np.float32)
    filled = arr.copy()
    cur = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))
    for radius in (48, 32, 20, 12, 7, 4):
        blurred = np.array(cur.filter(ImageFilter.GaussianBlur(radius))).astype(np.float32)
        filled[hole] = blurred[hole]
        cur = Image.fromarray(np.clip(filled, 0, 255).astype(np.uint8))
    return cur

def build_variant(im, parts):
    """Return (base_image, [part images with bbox]) at working resolution."""
    w, h = im.size
    alpha = np.array(im)[:, :, 3] > 10
    base = im.copy()
    hole_inpaint = np.zeros((h, w), bool)
    hole_cut = np.zeros((h, w), bool)
    part_imgs = []
    for (name, poly, pivot, z, anim, amp, phase, inp) in parts:
        m = poly_mask((w, h), poly)
        if inp:
            hole_inpaint |= m & alpha
        else:
            hole_cut |= m & alpha
        pm = m & alpha
        ys, xs = np.where(pm)
        if len(xs) == 0:
            part_imgs.append(None); continue
        x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
        crop = np.array(im)[y0:y1, x0:x1].copy()
        crop[~pm[y0:y1, x0:x1], 3] = 0
        part_imgs.append((Image.fromarray(crop, 'RGBA'), (x0, y0, x1, y1)))
    if hole_inpaint.any():
        base = inpaint(base, hole_inpaint)
    barr = np.array(base)
    barr[hole_cut, 3] = 0
    base = Image.fromarray(barr, 'RGBA')
    # trim base to alpha bbox
    ys, xs = np.where(np.array(base)[:, :, 3] > 10)
    bx0, bx1, by0, by1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    return base.crop((bx0, by0, bx1, by1)), (bx0, by0, bx1, by1), part_imgs

def pack_atlas(images, max_size=2048, pad=4):
    """Shelf-pack images; returns (atlas, [(x,y,w,h)...]) scaling down if needed."""
    scale = 1.0
    while True:
        items = [(max(1, int(im.width * scale)), max(1, int(im.height * scale))) for im in images]
        order = sorted(range(len(images)), key=lambda i: -items[i][1])
        x = y = shelf_h = 0
        pos = [None] * len(images)
        ok = True
        for i in order:
            iw, ih = items[i]
            if x + iw + pad > max_size:
                x = 0; y += shelf_h + pad; shelf_h = 0
            if y + ih + pad > max_size or iw > max_size:
                ok = False; break
            pos[i] = (x, y, iw, ih)
            x += iw + pad; shelf_h = max(shelf_h, ih)
        if ok:
            atlas = Image.new('RGBA', (max_size, max_size), (0, 0, 0, 0))
            for im, (px, py, iw, ih) in zip(images, pos):
                atlas.paste(im.resize((iw, ih), Image.LANCZOS), (px, py))
            return atlas, pos
        scale *= 0.85

def java_float(v):
    return f'{v:.5f}F'

def process(boss_id, cfg, variants):
    """variants: list of (image, parts). Returns java snippet + preview tile."""
    all_images, variant_data = [], []
    for im, parts in variants:
        # working resolution: height <= 900
        if im.height > 900:
            im = im.resize((int(im.width * 900 / im.height), 900), Image.LANCZOS)
        im = clean_alpha(im)
        base, bbox, part_imgs = build_variant(im, parts)
        idx_base = len(all_images); all_images.append(base)
        pdata = []
        for (part, pimg) in zip(parts, part_imgs):
            if pimg is None:
                continue
            img, pb = pimg
            idx = len(all_images); all_images.append(img)
            pdata.append((part, pb, idx))
        variant_data.append((im.size, bbox, idx_base, pdata))
    atlas, pos = pack_atlas(all_images)
    atlas.save(os.path.join(TEXDIR, boss_id + '.png'))
    # java data
    var_strs = []
    for (size, bbox, idx_base, pdata) in variant_data:
        w, h = size
        def norm_rect(b):
            # normalized image coords, y from bottom
            return (b[0] / w, 1 - b[3] / h, b[2] / w, 1 - b[1] / h)
        def uv_rect(idx):
            px, py, iw, ih = pos[idx]
            return (px / 2048, py / 2048, (px + iw) / 2048, (py + ih) / 2048)
        parts_java = []
        # base first (z=0, no anim)
        r, u = norm_rect(bbox), uv_rect(idx_base)
        parts_java.append(
            f'new Part({java_float(r[0])},{java_float(r[1])},{java_float(r[2])},{java_float(r[3])},'
            f'{java_float(u[0])},{java_float(u[1])},{java_float(u[2])},{java_float(u[3])},'
            f'0.5F,0.5F,0,0,0F,0F)')
        for (part, pb, idx) in sorted(pdata, key=lambda t: t[0][3]):
            name, poly, pivot, z, anim, amp, phase, inp = part
            r, u = norm_rect(pb), uv_rect(idx)
            parts_java.append(
                f'new Part({java_float(r[0])},{java_float(r[1])},{java_float(r[2])},{java_float(r[3])},'
                f'{java_float(u[0])},{java_float(u[1])},{java_float(u[2])},{java_float(u[3])},'
                f'{java_float(pivot[0])},{java_float(1 - pivot[1])},{z},{anim},'
                f'{java_float(amp)},{java_float(phase)})')
        aspect = w / h
        var_strs.append(
            f'new Variant({java_float(aspect)}, new Part[]{{{", ".join(parts_java)}}})')
    kind = {'xrphan_white_wyrm':'XRPHAN','illfang_kobold_lord':'ILLFANG','fatal_scythe':'FATAL_SCYTHE',
            'incarnate_of_radius':'INCARNATE','skull_reaper':'SKULL_REAPER','gleam_eyes':'GLEAM_EYES',
            'nicholas_renegade':'NICHOLAS','kagachi_samurai_lord':'KAGACHI',
            'abyssal_horror':'ABYSSAL_HORROR','sword_golem':'SWORD_GOLEM'}[boss_id]
    return (f'        map.put(BossEntity.Kind.{kind}, new Sprite({java_float(cfg["height"])}, '
            f'{"true" if cfg["fly"] else "false"}, new Variant[]{{{", ".join(var_strs)}}}));')

def main():
    snippets = []
    preview_tiles = []
    for boss_id, cfg in BOSSES.items():
        im = Image.open(os.path.join(CUT, boss_id + '.png')).convert('RGBA')
        snippets.append(process(boss_id, cfg, [(im, cfg['parts'])]))
        preview_tiles.append((boss_id, im, cfg['parts']))
        print('done', boss_id)
    # illfang two forms
    im = Image.open(os.path.join(CUT, 'illfang_kobold_lord.png')).convert('RGBA')
    left = im.crop((0, 0, im.width // 2, im.height))
    right = im.crop((im.width // 2, 0, im.width, im.height))
    cfg = dict(height=3.6, fly=False)
    snippets.append(process('illfang_kobold_lord', cfg,
                            [(left, ILLFANG_PARTS), (right, ILLFANG_PARTS)]))
    preview_tiles.append(('illfang_kobold_lord (axe|katana)', im, []))
    print('done illfang')

    java = '''package com.example.saomod.client;

import com.example.saomod.entity.BossEntity;
import java.util.EnumMap;
import java.util.Map;

/**
 * fix20: generated by tools/gen_fix20.py - DO NOT EDIT BY HAND.
 * Boss sprite parts cut from the user's images. Coordinates are normalized
 * image space (x right, y up from bottom); uv is into the per-boss atlas
 * textures/entity/boss_sprite/<boss>.png (2048x2048).
 * Part: rect(x0,y0,x1,y1), uv(u0,v0,u1,v1), pivot(px,py), z layer,
 * anim code (see BossRenderer), amplitude degrees, phase.
 */
public final class BossSpriteData {
    public record Part(float x0, float y0, float x1, float y1,
                       float u0, float v0, float u1, float v1,
                       float px, float py, int z, int anim, float amp, float phase) {}
    public record Variant(float aspect, Part[] parts) {}
    public record Sprite(float height, boolean fly, Variant[] variants) {}

    public static final Map<BossEntity.Kind, Sprite> SPRITES = build();

    private static Map<BossEntity.Kind, Sprite> build() {
        Map<BossEntity.Kind, Sprite> map = new EnumMap<>(BossEntity.Kind.class);
%s
        return map;
    }

    private BossSpriteData() {}
}
''' % '\n'.join(snippets)
    path = os.path.join(ROOT, 'src/main/java/com/example/saomod/client/BossSpriteData.java')
    with open(path, 'w') as f:
        f.write(java)
    print('wrote', path)

    # preview sheet: cutout with part outlines
    sheet = Image.new('RGB', (2000, 1250), (45, 45, 45))
    dr = ImageDraw.Draw(sheet)
    for y in range(0, 1250, 25):
        for x in range(0, 2000, 25):
            if (x // 25 + y // 25) % 2:
                dr.rectangle([x, y, x + 24, y + 24], fill=(85, 85, 85))
    colors = [(255,80,80),(80,255,80),(80,160,255),(255,220,60),(255,80,255),(60,255,230),(255,140,40)]
    for i, (name, im, parts) in enumerate(preview_tiles):
        tile = im.copy(); tile.thumbnail((380, 520))
        x0, y0 = (i % 5) * 400 + 10, (i // 5) * 625 + 10
        sheet.paste(tile, (x0, y0), tile)
        sx, sy = tile.width / im.width, tile.height / im.height
        for j, part in enumerate(parts):
            pts = [(x0 + px * im.width * sx, y0 + py * im.height * sy) for px, py in part[1]]
            dr.line(pts + [pts[0]], fill=colors[j % len(colors)], width=3)
            pv = part[2]
            cx, cy = x0 + pv[0] * tile.width, y0 + pv[1] * tile.height
            dr.ellipse([cx-5, cy-5, cx+5, cy+5], fill=colors[j % len(colors)])
        dr.text((x0, y0 + 535), name, fill=(255, 255, 0))
    sheet.save(os.path.join(ROOT, 'preview_fix20_parts.png'))
    print('preview saved')

if __name__ == '__main__':
    main()
