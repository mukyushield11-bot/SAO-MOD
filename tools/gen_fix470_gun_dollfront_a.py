#!/usr/bin/env python3
"""fix470: guns dollfront-style detailed models + category size + FP hold.

User approved: plan A (SR rear partly off-screen), AR like the
reference image (barrel away toward crosshair, rear large at lower
right, rear half clipped), pistol plan B / reference image-4bf47fd4
(whole pistol visible, slide rear large at lower right, top+left
side visible, muzzle away toward centre).  All 67 guns (lightblades
excluded), every category:

- *_3d model rebuilt as 25-40 named parts (stock/receiver/rail/
  sights/handguard vents/barrel/muzzle/grip/trigger/magazine ribs/
  selector/ejection port/charging handle; scope+bipod for SR/AMR,
  feed box/belt for LMG, pump+tube for SG, drum for GL), with
  per-gun variation (bullpup, wood furniture, suppressor, scope,
  curved/straight magazine, carry handle) and palette sampled from
  each gun's own 64x64 icon.
- New 64x64 atlas per gun (8 colour cells, panel line + rivets +
  edge highlight) replacing the flat 16x16 quadrant atlas; the 11
  shared skin atlases are rebuilt in the same 8-cell layout from
  GunSkin swatches so skin models (parent *_3d) keep working.
  Textures are binary: delivered as one ZIP (78 files <= 90).
- Category size difference in display scale (TP+FP):
  HG 1.30 / SMG 1.45 / AR 1.65 / BR 1.80 / SG 1.75 / SR 1.95 /
  AMR 2.10 / LMG 1.90 / GL 1.55 (gui/ground/fixed unchanged, so
  inventory icon and customize preview size are unchanged).
- ClientSetup FP hip pose per category: long guns pushed right/
  down/closer so the rear clips off-screen (SR plan A, AR like the
  reference), pistol whole-visible at lower right (plan B), SMG in
  between; ADS blend, recoil, cocking, reload, scope-hide and
  dual-pistol kick unchanged.  Arms follow the same offsets.
Idempotent: all written values are absolute; palette comes from the
unchanged icons / GunSkin.java.
"""
import colorsys, json, math, os, re, zipfile
from collections import Counter
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
CLIENT = ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java"
OUT = ROOT / "preview_fix470_gun_dollfront_a.png"
ZIP_OUT = Path.home() / "workspace/your_files/sao-mod-fix470-gun-textures.zip"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"

SCALE = {"HANDGUN": 1.30, "SMG": 1.45, "ASSAULT_RIFLE": 1.65,
         "BATTLE_RIFLE": 1.80, "SHOTGUN": 1.75, "SNIPER": 1.95,
         "ANTIMATERIEL": 2.10, "LMG": 1.90, "GRENADE_LAUNCHER": 1.55}
CM = {"HANDGUN": 20, "SMG": 68, "ASSAULT_RIFLE": 84, "BATTLE_RIFLE": 110,
      "SHOTGUN": 100, "SNIPER": 120, "ANTIMATERIEL": 138, "LMG": 115,
      "GRENADE_LAUNCHER": 70}
CELLS = ["body", "dark", "metal", "accent", "furn", "steel", "glass", "mag"]

txt = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
CATS = {}
for m in re.finditer(r'gun\("([^"]+)",\s*(?:GunItem\.ActionType\.\w+,\s*)?'
                     r'GunItem\.GunClass\.(\w+)', txt):
    CATS[m.group(1)] = m.group(2)
CATS["hecate_ii"] = "ANTIMATERIEL"
GUNS = {k: v for k, v in CATS.items() if v != "LIGHTBLADE"}
assert len(GUNS) == 67, len(GUNS)

BULLPUP = {"famas", "steyr_aug", "sar21", "p90", "p90_llenn", "uts15", "ksg"}
WOOD = {"ak47", "aks74", "aks74u", "sks_carbine", "lee_enfield_no4_mk1t",
        "ithaca_m37", "type100_smg", "galil", "ktr09", "vz61_skorpion",
        "pkm", "mg3", "m60e3"}
SUPPRESSOR = {"vss", "mp7a1", "pp19_bison", "mp5"}
SCOPED = {"g3a3zf", "m14_ebr", "msg90", "vss", "savage_110ba", "r93_tactical2"}
CARRY = {"m16a2", "xm177e2", "famas", "l86a2", "minimi", "fn_mag", "m240b",
         "hk21", "negev", "gr9", "pkm", "mg3", "m60e3", "m107a1"}


def P(name, fx, fy, fz, tx, ty, tz, c, rot=0):
    assert fx < tx and fy < ty and fz < tz, (name, fx, fy, fz, tx, ty, tz)
    assert rot in (-45, -22.5, 0, 22.5, 45), (name, rot)
    return dict(name=name, frm=[fx, fy, fz], to=[tx, ty, tz], color=c, rot=rot)


def shade(rgb, f):
    return tuple(max(0, min(255, int(v * f))) for v in rgb)


def palette(name):
    icon = Image.open(TEX / f"{name}.png").convert("RGBA")
    px = [p[:3] for p in icon.getdata() if p[3] > 60]
    q = Counter(tuple(v // 24 * 24 + 12 for v in p) for p in px)
    cols = [c for c, _ in q.most_common(40)]
    lum = lambda c: sum(c) / 3
    sat = lambda c: colorsys.rgb_to_hsv(c[0]/255, c[1]/255, c[2]/255)[1]
    dark = min(cols, key=lum)
    steel = max(cols, key=lum)
    accent = max(cols, key=lambda c: sat(c) * (0.4 + lum(c) / 255))
    brown = [c for c in cols if c[0] > c[1] > c[2] and 60 < lum(c) < 190]
    furn = max(brown, key=lambda c: q[c]) if (brown and name in WOOD) \
        else shade(max(cols, key=lambda c: q[c]), 0.8)
    body = max(cols, key=lambda c: q[c] * (1.2 if 25 < lum(c) < 130 else 0.4))
    if name == "p90_llenn":
        body, accent = (216, 130, 165), (240, 170, 195)
    body = tuple(int(v * 0.72 + 62) for v in body)  # lift near-black icons
    return {"body": body, "dark": shade(dark, 0.9),
            "metal": shade(body, 1.35), "accent": accent, "furn": shade(furn, 1.12),
            "steel": shade(steel, 0.95), "glass": (74, 148, 176),
            "mag": shade(body, 0.68)}


def atlas(pal, path):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)
    for i, k in enumerate(CELLS):
        rgb = pal[k]; cx = i * 8
        d.rectangle([cx, 0, cx + 7, 63], fill=rgb + (255,))
        for y in range(0, 64, 8):  # panel rows
            d.rectangle([cx, y, cx + 7, y], fill=shade(rgb, 1.35) + (255,))
            d.rectangle([cx, y + 7, cx + 7, y + 7], fill=shade(rgb, 0.62) + (255,))
        d.rectangle([cx, 0, cx, 63], fill=shade(rgb, 1.22) + (255,))
        d.rectangle([cx + 7, 0, cx + 7, 63], fill=shade(rgb, 0.7) + (255,))
        for y in (3, 19, 35, 51):  # rivets
            d.point((cx + 2, y), fill=shade(rgb, 1.55) + (255,))
            d.point((cx + 5, y + 4), fill=shade(rgb, 0.55) + (255,))
    img.save(path)


def trigger_group(x=5.4):
    return [P("trigger_guard", x, 7.15, 7.75, x + 1.4, 7.5, 8.25, "dark"),
            P("trigger", x + 0.55, 7.5, 7.85, x + 0.8, 8.4, 8.15, "steel", 22.5)]


def grip(x=3.9, y0=4.9, c="furn"):
    return [P("grip", x, y0, 7.25, x + 1.2, 8.5, 8.75, c, -22.5),
            P("grip_cap", x - 0.15, y0 - 0.35, 7.2, x + 1.05, y0 + 0.1, 8.8, "dark", -22.5),
            P("grip_texture", x + 0.25, y0 + 0.7, 8.75, x + 1.05, 7.6, 8.9, "dark", -22.5)]


def mag_curved(x=6.7):
    return [P("mag_top", x, 6.0, 7.15, x + 1.3, 8.5, 8.85, "mag", 22.5),
            P("mag_mid", x + 0.5, 4.0, 7.2, x + 1.75, 7.0, 8.8, "mag", 22.5),
            P("mag_low", x + 1.25, 2.2, 7.25, x + 2.4, 4.9, 8.75, "mag", 22.5),
            P("mag_base", x + 1.9, 1.95, 7.15, x + 3.05, 2.45, 8.85, "dark", 22.5),
            P("mag_rib1", x + 0.85, 5.2, 8.8, x + 2.05, 5.5, 8.95, "dark", 22.5),
            P("mag_rib2", x + 1.6, 3.3, 8.75, x + 2.75, 3.6, 8.9, "dark", 22.5)]


def mag_straight(x=7.0, y0=3.4):
    return [P("mag_well", x - 0.15, 7.3, 7.1, x + 1.1, 8.5, 8.9, "metal"),
            P("mag", x, y0 + 0.5, 7.25, x + 1.0, 7.6, 8.75, "mag", 22.5),
            P("mag_base", x + 0.35, y0, 7.15, x + 1.5, y0 + 0.5, 8.85, "dark", 22.5),
            P("mag_rib1", x + 0.15, y0 + 1.6, 8.75, x + 1.15, y0 + 1.9, 8.9, "dark", 22.5),
            P("mag_rib2", x - 0.05, y0 + 3.0, 8.75, x + 0.95, y0 + 3.3, 8.9, "dark", 22.5)]


def scope(x0=4.4, x1=7.6, y=11.75):
    return [P("scope_tube", x0, y, 7.6, x1, y + 0.7, 8.4, "dark"),
            P("scope_objective", x1, y - 0.2, 7.45, x1 + 0.75, y + 0.9, 8.55, "metal"),
            P("scope_lens", x1 + 0.75, y, 7.65, x1 + 0.9, y + 0.7, 8.35, "glass"),
            P("scope_ocular", x0 - 0.55, y - 0.1, 7.55, x0, y + 0.8, 8.45, "body"),
            P("scope_turret", (x0 + x1) / 2 - 0.3, y + 0.7, 7.7, (x0 + x1) / 2 + 0.3, y + 1.3, 8.3, "metal"),
            P("scope_mount1", x0 + 0.5, y - 0.55, 7.75, x0 + 0.9, y + 0.05, 8.25, "dark"),
            P("scope_mount2", x1 - 0.8, y - 0.55, 7.75, x1 - 0.4, y + 0.05, 8.25, "dark")]


def rifle(name, cat):
    bp = name in BULLPUP
    parts = []
    if bp:
        parts += [P("stock", 0, 8.4, 7.15, 4.6, 11.0, 8.85, "furn"),
                  P("buttplate", -0.25, 8.2, 7.1, 0.05, 11.1, 8.9, "dark"),
                  P("receiver", 3.2, 8.4, 6.95, 8.8, 10.95, 9.05, "body")]
    else:
        parts += [P("stock", 0, 8.6, 7.2, 3.4, 10.6, 8.8, "furn"),
                  P("stock_top", 0.2, 10.6, 7.3, 3.2, 11.0, 8.7, "furn"),
                  P("buttplate", -0.25, 8.3, 7.15, 0.05, 10.9, 8.85, "dark"),
                  P("receiver", 3.4, 8.4, 6.9, 8.6, 10.9, 9.1, "body"),
                  P("dust_cover", 3.6, 10.9, 7.1, 8.4, 11.35, 8.9, "metal")]
    parts += [P("rail_top", 4.0, 11.3, 7.45, 11.6, 11.62, 8.55, "dark"),
              P("rear_sight", 4.3, 11.62, 7.5, 5.1, 12.3, 8.5, "dark"),
              P("ejection_port", 5.9, 9.95, 9.05, 7.3, 10.65, 9.2, "dark"),
              P("selector", 4.3, 9.5, 9.05, 5.3, 9.85, 9.22, "steel"),
              P("charging_handle", 7.3, 10.2, 9.05, 7.8, 10.6, 9.65, "dark"),
              P("handguard", 8.6, 8.7, 6.95, 11.9, 10.9, 9.05, "furn"),
              P("hg_vent1", 9.2, 9.4, 9.05, 9.8, 10.1, 9.18, "dark"),
              P("hg_vent2", 10.4, 9.4, 9.05, 11.0, 10.1, 9.18, "dark"),
              P("hg_rail_rib", 9.9, 8.45, 7.5, 10.3, 8.75, 8.5, "dark"),
              P("gas_block", 12.5, 9.4, 7.45, 13.0, 11.2, 8.55, "metal"),
              P("barrel", 11.9, 9.6, 7.65, 15.1, 10.2, 8.35, "dark"),
              P("front_sight_post", 12.62, 11.2, 7.85, 12.9, 11.95, 8.15, "dark"),
              P("front_sight_l", 12.55, 11.0, 7.3, 12.95, 11.9, 7.6, "dark"),
              P("front_sight_r", 12.55, 11.0, 8.4, 12.95, 11.9, 8.7, "dark")]
    if name in SUPPRESSOR:
        parts += [P("suppressor", 13.4, 9.25, 7.35, 16.1, 10.55, 8.65, "body"),
                  P("suppressor_ring", 13.4, 9.15, 7.25, 13.75, 10.65, 8.75, "dark")]
    else:
        parts += [P("muzzle", 15.1, 9.45, 7.5, 16.05, 10.35, 8.5, "metal"),
                  P("muzzle_slot", 15.45, 9.8, 8.5, 15.9, 10.05, 8.62, "dark")]
    if name in CARRY:
        parts.append(P("carry_handle", 4.6, 12.3, 7.65, 7.6, 12.75, 8.35, "dark"))
    if name in SCOPED:
        parts += scope(4.6, 7.4, 12.0)
    parts += grip(2.6 if bp else 3.9)
    parts += trigger_group(4.1 if bp else 5.4)
    parts += mag_curved(4.9 if bp else 6.7) if name not in (
        "m4a1", "hk416c", "hk416d", "m16a2", "scar_l", "scar_h", "g36k",
        "xm8", "type89_rifle", "ac_556f", "stm556", "sig_sg550", "k1",
        "hk53", "xm177e2") else mag_straight(7.0)
    return parts


def handgun(name):
    return [P("slide", 3.6, 10.0, 7.15, 12.2, 11.5, 8.85, "body"),
            P("slide_top", 3.8, 11.5, 7.45, 12.0, 11.8, 8.55, "metal"),
            P("slide_rear", 3.35, 10.05, 7.25, 3.65, 11.45, 8.75, "dark"),
            P("muzzle_face", 12.2, 10.15, 7.3, 12.45, 11.35, 8.7, "dark"),
            P("barrel_hole", 12.45, 10.55, 7.75, 12.6, 11.0, 8.25, "dark"),
            P("front_sight", 11.55, 11.8, 7.85, 11.85, 12.35, 8.15, "dark"),
            P("rear_sight", 3.85, 11.8, 7.4, 4.55, 12.3, 8.6, "dark"),
            P("rear_notch", 4.05, 12.05, 7.85, 4.4, 12.32, 8.15, "steel"),
            P("ejection_port", 6.4, 10.75, 8.85, 8.0, 11.4, 9.0, "dark"),
            P("extractor", 8.0, 10.9, 8.85, 8.45, 11.25, 9.05, "steel"),
            P("serration1", 4.0, 10.25, 8.85, 4.3, 11.3, 9.0, "dark"),
            P("serration2", 4.55, 10.25, 8.85, 4.85, 11.3, 9.0, "dark"),
            P("serration3", 5.1, 10.25, 8.85, 5.4, 11.3, 9.0, "dark"),
            P("serration4", 5.65, 10.25, 8.85, 5.95, 11.3, 9.0, "dark"),
            P("frame", 3.6, 8.9, 7.25, 11.9, 10.05, 8.75, "furn"),
            P("rail_under", 9.2, 8.45, 7.5, 11.7, 8.95, 8.5, "metal"),
            P("rail_slot", 10.2, 8.4, 8.5, 10.55, 8.9, 8.65, "dark"),
            P("takedown", 6.1, 9.35, 8.75, 6.7, 9.7, 8.95, "steel"),
            P("slide_stop", 5.2, 9.55, 8.75, 5.95, 9.9, 8.95, "metal"),
            P("grip", 3.9, 3.6, 7.2, 6.1, 9.0, 8.8, "furn", -22.5),
            P("beavertail", 3.55, 8.75, 7.3, 4.5, 9.35, 8.7, "body"),
            P("grip_texture", 4.35, 4.6, 8.8, 5.9, 7.6, 8.95, "dark", -22.5),
            P("finger_groove1", 5.75, 6.9, 8.8, 6.35, 7.25, 8.95, "dark", -22.5),
            P("finger_groove2", 5.45, 5.7, 8.8, 6.05, 6.05, 8.95, "dark", -22.5),
            P("mag_baseplate", 3.7, 3.05, 7.1, 6.0, 3.65, 8.9, "dark", -22.5),
            P("trigger_guard", 6.2, 7.55, 7.7, 8.6, 7.95, 8.3, "furn"),
            P("trigger_guard_front", 8.3, 7.9, 7.7, 8.65, 9.0, 8.3, "furn"),
            P("trigger", 6.9, 7.95, 7.82, 7.25, 9.0, 8.18, "dark", 22.5),
            P("mag_release", 5.85, 8.55, 8.8, 6.35, 9.0, 9.05, "metal")]


def smg(name):
    bp = name in BULLPUP
    parts = [P("stock", 0, 8.7, 7.25, 3.0, 10.7, 8.75, "furn"),
             P("buttplate", -0.25, 8.45, 7.15, 0.05, 10.9, 8.85, "dark"),
             P("receiver", 3.0, 8.5, 6.95, 9.2, 11.0, 9.05, "body"),
             P("rail_top", 3.6, 11.0, 7.45, 10.8, 11.32, 8.55, "dark"),
             P("rear_sight", 4.0, 11.32, 7.5, 4.8, 12.05, 8.5, "dark"),
             P("ejection_port", 6.0, 9.9, 9.05, 7.3, 10.6, 9.2, "dark"),
             P("selector", 4.2, 9.4, 9.05, 5.1, 9.75, 9.22, "steel"),
             P("charging_handle", 8.2, 10.3, 9.05, 8.7, 10.7, 9.6, "dark"),
             P("handguard", 9.2, 8.8, 7.0, 12.2, 10.8, 9.0, "furn"),
             P("hg_vent1", 9.8, 9.4, 9.0, 10.4, 10.1, 9.15, "dark"),
             P("hg_vent2", 11.0, 9.4, 9.0, 11.6, 10.1, 9.15, "dark"),
             P("barrel", 12.2, 9.65, 7.65, 15.2, 10.25, 8.35, "dark"),
             P("front_sight", 13.2, 10.6, 7.8, 13.55, 11.7, 8.2, "dark")]
    if name in SUPPRESSOR:
        parts += [P("suppressor", 13.6, 9.3, 7.4, 16.1, 10.6, 8.6, "body"),
                  P("suppressor_ring", 13.6, 9.2, 7.3, 13.95, 10.7, 8.7, "dark")]
    else:
        parts += [P("muzzle", 15.2, 9.5, 7.5, 16.05, 10.4, 8.5, "metal"),
                  P("muzzle_slot", 15.55, 9.85, 8.5, 15.95, 10.1, 8.62, "dark")]
    if name in ("p90", "p90_llenn"):
        parts += [P("top_mag", 5.2, 11.35, 7.35, 10.6, 12.15, 8.65, "mag"),
                  P("top_mag_rib", 7.4, 12.15, 7.5, 7.8, 12.4, 8.5, "dark"),
                  P("front_grip", 10.2, 6.2, 7.3, 11.2, 8.8, 8.7, "furn", -22.5),
                  P("shell_eject", 5.6, 7.9, 7.55, 6.8, 8.45, 8.45, "dark"),
                  P("mag_release", 9.9, 10.9, 8.55, 10.5, 11.35, 8.95, "steel"),
                  P("sling_mount", 2.2, 8.15, 8.75, 2.7, 8.6, 9.05, "steel")]
        parts += grip(3.4, 5.2)
    elif name == "ar57":
        parts += [P("top_mag", 5.0, 11.35, 7.3, 10.8, 12.2, 8.7, "mag"),
                  P("mag_rib", 7.6, 12.2, 7.45, 8.0, 12.45, 8.55, "dark")]
        parts += grip(3.9)
        parts += mag_straight(7.0, 4.6)
    else:
        parts += grip(3.9)
        parts += mag_straight(6.9, 2.9)
    parts += trigger_group(5.3)
    return parts


def shotgun(name):
    bp = name in BULLPUP
    parts = [P("stock", 0, 8.6, 7.2, 3.4, 10.7, 8.8, "furn"),
             P("buttpad", -0.25, 8.35, 7.15, 0.05, 10.95, 8.85, "dark"),
             P("receiver", 3.4, 8.5, 6.95, 8.2, 11.0, 9.05, "body"),
             P("rail_top", 4.2, 11.0, 7.45, 9.6, 11.3, 8.55, "dark"),
             P("rear_sight", 4.6, 11.3, 7.55, 5.3, 12.0, 8.45, "dark"),
             P("ejection_port", 6.2, 9.9, 9.05, 7.5, 10.65, 9.2, "dark"),
             P("loading_port", 5.4, 8.35, 7.5, 6.8, 8.65, 8.5, "dark"),
             P("barrel", 8.2, 9.9, 7.55, 15.6, 10.65, 8.45, "metal"),
             P("rib_top", 8.4, 10.65, 7.8, 15.4, 10.9, 8.2, "dark"),
             P("bead_sight", 15.15, 10.9, 7.88, 15.45, 11.35, 8.12, "steel"),
             P("muzzle", 15.6, 9.8, 7.45, 16.1, 10.75, 8.55, "dark"),
             P("tube_mag", 8.2, 8.75, 7.6, 15.0, 9.35, 8.4, "body"),
             P("tube_cap", 15.0, 8.65, 7.5, 15.45, 9.45, 8.5, "dark"),
             P("pump", 9.6, 8.35, 7.1, 12.4, 9.65, 8.9, "furn"),
             P("pump_rib1", 10.2, 8.35, 8.9, 10.55, 9.65, 9.05, "dark"),
             P("pump_rib2", 11.0, 8.35, 8.9, 11.35, 9.65, 9.05, "dark"),
             P("pump_rib3", 11.8, 8.35, 8.9, 12.15, 9.65, 9.05, "dark"),
             P("shell_carrier", 4.0, 9.2, 9.05, 5.6, 10.2, 9.25, "mag"),
             P("shell1", 4.25, 9.45, 9.25, 4.65, 10.15, 9.45, "accent"),
             P("shell2", 4.95, 9.45, 9.25, 5.35, 10.15, 9.45, "accent")]
    parts += grip(2.8 if bp else 3.9)
    parts += trigger_group(4.4 if bp else 5.4)
    if bp:
        parts += mag_straight(5.6, 3.8)
    return parts


def sniper(name, amr=False):
    parts = [P("stock", 0, 8.5, 7.25, 3.2, 10.7, 8.75, "furn"),
             P("cheek_riser", 0.3, 10.7, 7.35, 2.7, 11.25, 8.65, "body"),
             P("buttpad", -0.3, 8.2, 7.15, 0.0, 11.0, 8.85, "dark"),
             P("stock_hole", 1.1, 9.1, 8.75, 2.3, 10.1, 8.9, "dark"),
             P("receiver", 3.2, 8.6, 6.9, 7.8, 10.9, 9.1, "body"),
             P("rail_top", 3.8, 10.9, 7.45, 8.6, 11.25, 8.55, "dark"),
             P("bolt_handle", 5.0, 10.0, 9.1, 5.45, 10.45, 9.85, "steel"),
             P("bolt_knob", 5.0, 9.75, 9.8, 5.5, 10.3, 10.25, "dark"),
             P("ejection_port", 5.9, 10.0, 9.1, 7.2, 10.65, 9.25, "dark"),
             P("handguard", 7.8, 9.0, 7.05, 10.6, 10.7, 8.95, "furn"),
             P("hg_vent1", 8.5, 9.5, 8.95, 9.0, 10.1, 9.1, "dark"),
             P("hg_vent2", 9.5, 9.5, 8.95, 10.0, 10.1, 9.1, "dark"),
             P("barrel", 10.6, 9.7, 7.7, 15.0, 10.25, 8.3, "metal"),
             P("barrel_flute", 11.5, 10.25, 7.85, 14.2, 10.42, 8.15, "steel")]
    parts += scope(4.4, 7.6, 11.75)
    if amr:
        parts += [P("muzzle_brake", 15.0, 9.45, 7.5, 16.05, 10.5, 8.5, "dark"),
                  P("brake_slot1", 15.35, 9.8, 8.5, 15.6, 10.2, 8.65, "steel"),
                  P("brake_slot2", 15.75, 9.8, 8.5, 16.0, 10.2, 8.65, "steel"),
                  P("carry_handle", 8.2, 11.0, 7.7, 10.2, 11.45, 8.3, "dark")]
    elif name in SUPPRESSOR:
        parts += [P("suppressor", 13.2, 9.35, 7.4, 16.1, 10.6, 8.6, "body"),
                  P("suppressor_ring", 13.2, 9.25, 7.3, 13.55, 10.7, 8.7, "dark")]
    else:
        parts += [P("muzzle", 15.0, 9.55, 7.55, 16.0, 10.4, 8.45, "dark"),
                  P("muzzle_ring", 15.55, 9.45, 7.45, 15.85, 10.5, 8.55, "steel")]
    parts += [P("bipod_mount", 10.2, 8.45, 7.55, 10.7, 9.05, 8.45, "dark"),
              P("bipod_leg_l", 10.3, 4.6, 5.6, 10.65, 8.6, 6.0, "metal"),
              P("bipod_leg_r", 10.3, 4.6, 10.0, 10.65, 8.6, 10.4, "metal"),
              P("bipod_foot_l", 10.15, 4.3, 5.35, 10.8, 4.65, 6.25, "dark"),
              P("bipod_foot_r", 10.15, 4.3, 9.75, 10.8, 4.65, 10.65, "dark")]
    parts += grip(3.9, 5.2)
    parts += trigger_group(5.4)
    parts += [P("mag", 6.6, 4.9, 7.2, 7.9, 8.6, 8.8, "mag"),
              P("mag_base", 6.5, 4.5, 7.1, 8.0, 4.95, 8.9, "dark"),
              P("mag_rib", 6.6, 6.2, 8.8, 7.9, 6.5, 8.95, "dark")]
    return parts


def lmg(name):
    parts = [P("stock", 0, 8.6, 7.2, 3.2, 10.8, 8.8, "furn"),
             P("buttplate", -0.25, 8.35, 7.15, 0.05, 11.0, 8.85, "dark"),
             P("receiver", 3.2, 8.3, 6.85, 8.8, 11.0, 9.15, "body"),
             P("feed_cover", 4.2, 11.0, 7.1, 8.2, 11.55, 8.9, "metal"),
             P("rail_top", 4.4, 11.55, 7.45, 10.6, 11.85, 8.55, "dark"),
             P("rear_sight", 4.6, 11.85, 7.5, 5.4, 12.55, 8.5, "dark"),
             P("ejection_port", 6.4, 9.8, 9.15, 7.7, 10.5, 9.3, "dark"),
             P("charging_handle", 4.0, 9.6, 9.15, 4.6, 10.05, 9.75, "dark"),
             P("handguard", 8.8, 8.8, 7.0, 11.8, 10.8, 9.0, "furn"),
             P("hg_vent1", 9.5, 9.4, 9.0, 10.1, 10.1, 9.15, "dark"),
             P("hg_vent2", 10.7, 9.4, 9.0, 11.3, 10.1, 9.15, "dark"),
             P("gas_tube", 8.8, 8.35, 7.55, 13.6, 8.8, 8.45, "metal"),
             P("barrel", 11.8, 9.65, 7.65, 15.2, 10.3, 8.35, "dark"),
             P("front_sight", 13.6, 10.5, 7.8, 13.95, 11.8, 8.2, "dark"),
             P("muzzle", 15.2, 9.5, 7.5, 16.1, 10.45, 8.5, "metal"),
             P("carry_handle", 8.6, 11.3, 7.7, 10.8, 11.7, 8.3, "dark"),
             P("ammo_box", 5.6, 4.6, 6.9, 8.0, 8.3, 9.1, "mag"),
             P("ammo_box_lid", 5.5, 8.05, 6.8, 8.1, 8.45, 9.2, "dark"),
             P("belt_link1", 5.9, 7.6, 9.1, 6.5, 8.3, 9.45, "accent"),
             P("belt_link2", 6.7, 7.6, 9.1, 7.3, 8.3, 9.45, "steel"),
             P("bipod_mount", 11.6, 8.3, 7.55, 12.1, 8.9, 8.45, "dark"),
             P("bipod_leg_l", 11.7, 4.8, 5.7, 12.05, 8.5, 6.1, "metal"),
             P("bipod_leg_r", 11.7, 4.8, 9.9, 12.05, 8.5, 10.3, "metal"),
             P("bipod_foot_l", 11.55, 4.5, 5.45, 12.2, 4.85, 6.35, "dark"),
             P("bipod_foot_r", 11.55, 4.5, 9.65, 12.2, 4.85, 10.55, "dark")]
    parts += grip(3.9)
    parts += trigger_group(5.4)
    return parts


def launcher(name):
    parts = [P("stock", 0, 8.6, 7.2, 3.0, 10.8, 8.8, "furn"),
             P("buttpad", -0.25, 8.35, 7.15, 0.05, 11.0, 8.85, "dark"),
             P("receiver", 3.0, 8.4, 6.9, 7.4, 11.1, 9.1, "body"),
             P("rail_top", 3.8, 11.1, 7.45, 10.4, 11.42, 8.55, "dark"),
             P("rear_sight", 4.2, 11.42, 7.5, 5.0, 12.2, 8.5, "dark"),
             P("drum", 5.2, 6.4, 6.6, 8.4, 9.6, 9.4, "mag"),
             P("drum_front", 8.4, 6.9, 6.95, 8.75, 9.1, 9.05, "metal"),
             P("chamber1", 8.75, 8.35, 7.55, 8.95, 8.95, 8.15, "dark"),
             P("chamber2", 8.75, 7.15, 7.55, 8.95, 7.75, 8.15, "dark"),
             P("chamber3", 8.75, 7.75, 8.35, 8.95, 8.35, 8.95, "dark"),
             P("barrel", 8.75, 9.55, 7.35, 15.4, 10.75, 8.65, "metal"),
             P("barrel_ring", 11.6, 9.4, 7.2, 12.05, 10.9, 8.8, "dark"),
             P("muzzle", 15.4, 9.4, 7.2, 16.1, 10.9, 8.8, "dark"),
             P("muzzle_hole", 16.1, 9.8, 7.65, 16.25, 10.5, 8.35, "dark"),
             P("front_sight", 14.2, 10.9, 7.8, 14.55, 11.9, 8.2, "dark"),
             P("handguard", 9.4, 8.55, 7.15, 12.6, 9.55, 8.85, "furn"),
             P("hg_vent1", 10.0, 8.8, 8.85, 10.6, 9.3, 9.0, "dark"),
             P("hg_vent2", 11.2, 8.8, 8.85, 11.8, 9.3, 9.0, "dark"),
             P("ejection_port", 4.4, 9.8, 9.1, 5.6, 10.5, 9.25, "dark"),
             P("selector", 3.6, 9.3, 9.1, 4.4, 9.65, 9.27, "steel")]
    parts += grip(3.6)
    parts += trigger_group(4.9)
    return parts


BUILDERS = {"HANDGUN": handgun, "SMG": smg, "SHOTGUN": shotgun,
            "LMG": lmg, "GRENADE_LAUNCHER": launcher}


def parts_for(name, cat):
    if cat == "SNIPER":
        return sniper(name, False)
    if cat == "ANTIMATERIEL":
        return sniper(name, True)
    if cat in BUILDERS:
        return BUILDERS[cat](name)
    return rifle(name, cat)


def write_gun(name, cat):
    pal = palette(name)
    atlas(pal, TEX / f"{name}_3d.png")
    parts = parts_for(name, cat)
    assert 25 <= len(parts) <= 42, (name, len(parts))
    elements = []
    for p in parts:
        i = CELLS.index(p["color"])
        uv = [i * 2, 0, i * 2 + 2, 16]
        e = {"name": p["name"], "from": p["frm"], "to": p["to"],
             "faces": {f: {"uv": uv, "texture": "#all"} for f in
                       ("north", "south", "east", "west", "up", "down")}}
        if p["rot"]:
            e["rotation"] = {"origin": [(p["frm"][0] + p["to"][0]) / 2,
                                        p["to"][1], 8],
                             "axis": "z", "angle": p["rot"]}
        elements.append(e)
    old = json.loads((MODELS / f"{name}_3d.json").read_text())
    display = old["display"]
    s = SCALE[cat]
    for hand in ("thirdperson_righthand", "thirdperson_lefthand",
                 "firstperson_righthand", "firstperson_lefthand"):
        display[hand]["scale"] = [s, s, s]
        display[hand]["rotation"] = [0, 90, 0]
    display["thirdperson_righthand"]["translation"] = [0, 3.5, -1.0]
    display["thirdperson_lefthand"]["translation"] = [0, 3.5, -1.0]
    display["firstperson_righthand"]["translation"] = [0, 2.2, 0.5]
    display["firstperson_lefthand"]["translation"] = [0, 2.2, 0.5]
    model = {"textures": {"all": f"saomod:item/{name}_3d",
                          "particle": f"saomod:item/{name}_3d"},
             "elements": elements, "display": display}
    (MODELS / f"{name}_3d.json").write_text(json.dumps(model, indent=1) + "\n")
    return pal, parts


def write_skins():
    src = (ROOT / "src/main/java/com/example/saomod/ggo/GunSkin.java").read_text()
    skins = re.findall(r'^\s+(\w+)\("(\w+)",[^)]*?new int\[\]\{([^}]+)\}',
                       src, re.M)
    assert len(skins) == 12, skins
    out = []
    for _enum, sid, sw in skins:
        if sid == "default":
            continue
        c = [tuple(int(v, 16) >> sh & 255 for sh in (16, 8, 0))
             for v in re.findall(r'0x([0-9A-Fa-f]{6})', sw)]
        assert len(c) == 3, (sid, c)
        pal = {"body": c[0], "dark": shade(c[1], 0.7), "metal": shade(c[0], 1.3),
               "accent": c[2], "furn": shade(c[0], 0.82), "steel": shade(c[2], 1.1),
               "glass": (74, 148, 176), "mag": shade(c[1], 0.95)}
        atlas(pal, TEX / "skin" / f"{sid}.png")
        out.append(sid)
    assert len(out) == 11
    return out


HELPER = '''
    /** fix470: FP hip pose per gun category {x, y, z} (hip only;
     *  ADS blends back to the fix99 pose).  Long guns sit right /
     *  down / closer so the rear clips off-screen and the length
     *  reads (SR plan A, AR like the reference image); the pistol
     *  stays whole-visible at the lower right (plan B, reference
     *  image-4bf47fd4); SMG in between. */
    private static double[] gunHipPose(GunItem gun) {
        return switch (gun.gunClass()) {
            case HANDGUN -> new double[]{0.16, -0.14, 0.06};
            case SMG -> new double[]{0.22, -0.16, 0.04};
            case ASSAULT_RIFLE -> new double[]{0.28, -0.18, 0.10};
            case BATTLE_RIFLE -> new double[]{0.30, -0.19, 0.13};
            case SHOTGUN -> new double[]{0.30, -0.19, 0.13};
            case SNIPER -> new double[]{0.34, -0.20, 0.18};
            case ANTIMATERIEL -> new double[]{0.38, -0.22, 0.22};
            case LMG -> new double[]{0.32, -0.20, 0.15};
            case GRENADE_LAUNCHER -> new double[]{0.24, -0.17, 0.06};
            case LIGHTBLADE -> new double[]{0.14, -0.12, -0.08};
        };
    }

    private static void onRenderHand(RenderHandEvent event) {'''


def patch_client(path):
    src = path.read_text()
    if "gunHipPose" in src:
        assert "fix470" in src
        return False
    assert "    private static void onRenderHand(RenderHandEvent event) {" in src
    src = src.replace("    private static void onRenderHand(RenderHandEvent event) {",
                      HELPER, 1)
    # offhand pistol mirrors pistol plan B
    old = """                event.getPoseStack().translate(
                        offSide * (0.10 + 0.02 * dualOffKick),
                        -0.10 + 0.055 * dualOffKick,
                        -0.08 + 0.05 * dualOffKick);"""
    new = """                // fix470: pistol plan B, mirrored.
                event.getPoseStack().translate(
                        offSide * (0.16 + 0.02 * dualOffKick),
                        -0.14 + 0.055 * dualOffKick,
                        0.06 + 0.05 * dualOffKick);"""
    assert old in src; src = src.replace(old, new, 1)
    old = """        double hipX = handgun ? 0.09 : 0.14;
        double hipY = handgun ? -0.09 : -0.12;"""
    new = """        // fix470: per-category hip pose (see gunHipPose).
        double[] hipPose = gunHipPose(gun);
        double hipX = hipPose[0];
        double hipY = hipPose[1];
        double hipZ = hipPose[2];"""
    assert old in src; src = src.replace(old, new, 1)
    old = "                -0.08 * hip - 0.06 * adsBlend"
    new = "                hipZ * hip - 0.06 * adsBlend"
    assert old in src; src = src.replace(old, new, 1)
    # arms follow the category offsets (half strength, hip only)
    old = """        float side = player.getMainArm() == HumanoidArm.RIGHT
                ? 1.0F : -1.0F;
        float raise = adsBlend;"""
    new = """        float side = player.getMainArm() == HumanoidArm.RIGHT
                ? 1.0F : -1.0F;
        // fix470: arms follow the per-category hip pose.
        double[] hipPose = gunHipPose(gun);
        float armDX = (float) (hipPose[0] - 0.14) * 0.5F;
        float armDY = (float) (hipPose[1] + 0.12) * 0.5F;
        float raise = adsBlend;"""
    assert old in src; src = src.replace(old, new, 1)
    old = """                    side * (-0.34 + 0.30 * raise + 0.10 * hip
                            + 0.09 * cock + reload.supX()),
                    -0.98 + 0.30 * raise - 0.09 * hip"""
    new = """                    side * (-0.34 + 0.30 * raise + 0.10 * hip
                            + armDX * hip
                            + 0.09 * cock + reload.supX()),
                    -0.98 + 0.30 * raise - 0.09 * hip + armDY * hip"""
    assert old in src; src = src.replace(old, new, 1)
    old = """                side * (0.60 + 0.13 * hip + reload.gripX()),
                -0.92 + 0.18 * raise - 0.11 * hip"""
    new = """                side * (0.60 + 0.13 * hip + armDX * hip
                        + reload.gripX()),
                -0.92 + 0.18 * raise - 0.11 * hip + armDY * hip"""
    assert old in src; src = src.replace(old, new, 1)
    path.write_text(src)
    return True


def preview(data):
    W, H = 1920, 1080
    img = Image.new("RGB", (W, H), (24, 26, 32))
    dr = ImageDraw.Draw(img, "RGBA")
    font = ImageFont.truetype(FONT, 34); small = ImageFont.truetype(FONT, 23)
    tiny = ImageFont.truetype(FONT, 20)
    dr.text((28, 18), "fix470 銃ドルフロ風モデル・サイズ差・持ち方A／ピストルB",
            font=font, fill=(244, 244, 244))
    dr.text((28, 64), "銃身は奥＝照準方向、後ろが右下で大きい。AR/SRは後ろが画面外に切れ、ピストルは全部見える。全67丁・25〜42要素・64×64アトラス。",
            font=small, fill=(192, 197, 207))
    panels = [("glock21", "HG ピストルB 全部見える"),
              ("mp5", "SMG 少し画面外"),
              ("m4a1", "AR 参考画像の感じ"),
              ("hecate_ii", "SR/AMR A案 もっと画面外")]
    bw, bh, by = (W - 56 - 36) // 4, 560, 116
    for i, (name, label) in enumerate(panels):
        bx = 28 + i * (bw + 12)
        # backdrop
        dr.rectangle([bx, by, bx + bw, by + bh], fill=(116, 172, 92))
        dr.rectangle([bx, by, bx + bw, by + bh * 0.42], fill=(126, 184, 232))
        for tx, th in [(0.18, 150), (0.78, 110)]:
            x = bx + bw * tx
            dr.rectangle([x - 8, by + bh * 0.42 - th * 0.3, x + 8, by + bh * 0.55],
                         fill=(104, 74, 44))
            dr.rectangle([x - 34, by + bh * 0.42 - th, x + 34, by + bh * 0.42],
                         fill=(52, 116, 52))
        pal, parts = data[name]
        cat = GUNS[name]
        # FP projection: rear (x=0) lower-right & large, muzzle away
        k = {"HANDGUN": 26, "SMG": 30, "ASSAULT_RIFLE": 34,
             "ANTIMATERIEL": 40}[cat]
        cx, cy = bx + bw * (1.02 if cat in ("ASSAULT_RIFLE", "ANTIMATERIEL") else 0.88 if cat == "SMG" else 0.80), by + bh * 0.82
        def proj(x, y, z):
            d = x / 16.0
            s = k * (1.25 - 0.62 * d)
            return (cx - d * bw * 0.52 + (z - 8) * s * 0.30,
                    cy - (y - 7.5) * s * 0.78 - d * bh * 0.34
                    + (z - 8) * s * 0.12)
        clip = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
        cd = ImageDraw.Draw(clip, "RGBA")
        for p in sorted(parts, key=lambda p: -p["frm"][0]):
            x1, y1, z1 = p["frm"]; x2, y2, z2 = p["to"]
            rgb = pal[p["color"]]
            def pr(x, y, z, bx=bx, by=by, p=p):
                if p["rot"]:
                    ox = (p["frm"][0] + p["to"][0]) / 2; oy = p["to"][1]
                    r = math.radians(p["rot"])
                    x, y = (ox + (x - ox) * math.cos(r) - (y - oy) * math.sin(r),
                            oy + (x - ox) * math.sin(r) + (y - oy) * math.cos(r))
                a, b = proj(x, y, z); return (a - bx, b - by)
            cd.polygon([pr(x1, y1, z2), pr(x2, y1, z2), pr(x2, y2, z2),
                        pr(x1, y2, z2)], fill=rgb + (255,), outline=(10, 10, 12, 255))
            cd.polygon([pr(x1, y2, z1), pr(x2, y2, z1), pr(x2, y2, z2),
                        pr(x1, y2, z2)], fill=shade(rgb, 1.25) + (255,),
                       outline=(10, 10, 12, 255))
            cd.polygon([pr(x1, y1, z1), pr(x1, y1, z2), pr(x1, y2, z2),
                        pr(x1, y2, z1)], fill=shade(rgb, 0.8) + (255,),
                       outline=(10, 10, 12, 255))
        img.paste(clip, (bx, by), clip)
        dr = ImageDraw.Draw(img, "RGBA")
        # crosshair + hotbar + label
        mx, my = bx + bw // 2, by + bh // 2
        dr.line([mx - 12, my, mx + 12, my], fill=(255, 255, 255), width=3)
        dr.line([mx, my - 12, mx, my + 12], fill=(255, 255, 255), width=3)
        for s in range(9):
            x = bx + 28 + s * 42
            dr.rectangle([x, by + bh - 52, x + 38, by + bh - 14],
                         outline=(40, 40, 40), width=3)
        dr.rectangle([bx + 14, by + bh - 104, bx + bw - 14, by + bh - 62],
                     fill=(16, 20, 24, 215))
        dr.rectangle([bx + 14, by + bh - 104, bx + 20, by + bh - 62],
                     fill=(0, 200, 190))
        dr.text((bx + 30, by + bh - 96), f"{label} 約{CM[cat]}cm",
                font=tiny, fill=(255, 255, 255))
        dr.rectangle([bx, by, bx + bw, by + bh], outline=(90, 96, 108), width=2)
    ny = by + bh + 26
    dr.text((28, ny), "カテゴリ別表示スケール（3人称・1人称）／要素数", font=small,
            fill=(244, 244, 244))
    counts = Counter(GUNS.values())
    y = ny + 44
    for cat in SCALE:
        n = counts[cat]
        dr.text((28, y), f"{cat}  {n}丁  約{CM[cat]}cm  scale {SCALE[cat]:.2f}",
                font=tiny, fill=(210, 215, 225))
        dr.rectangle([520, y + 4, 520 + SCALE[cat] * 230, y + 20],
                     fill=(0, 200, 190))
        y += 28
    dr.text((1050, ny + 44),
            "テクスチャZIP 78枚（銃67＋スキン11）をアップロードするまで\n"
            "色は旧テクスチャのまま（形・サイズ・持ち方は反映）。\n"
            "ADS・反動・コッキング・リロード・スコープ非表示は従来通り。\n"
            "インベントリアイコン／カスタマイズ表示サイズは不変。",
            font=tiny, fill=(192, 197, 207))
    img.save(OUT)
    print(OUT)


def main():
    data = {}
    for name, cat in sorted(GUNS.items()):
        data[name] = write_gun(name, cat)
    skins = write_skins()
    changed = patch_client(CLIENT)
    ZIP_OUT.parent.mkdir(parents=True, exist_ok=True)
    files = [f"src/main/resources/assets/saomod/textures/item/{n}_3d.png"
             for n in sorted(GUNS)]
    files += [f"src/main/resources/assets/saomod/textures/item/skin/{s}.png"
              for s in skins]
    assert len(files) == 78 and len(files) <= 90
    with zipfile.ZipFile(ZIP_OUT, "w", zipfile.ZIP_DEFLATED) as z:
        for f in files:
            info = zipfile.ZipInfo(f, date_time=(2026, 12, 15, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, (ROOT / f).read_bytes())
    preview(data)
    counts = {n: len(p) for n, (_pal, p) in data.items()}
    print("guns", len(data), "elements", min(counts.values()),
          max(counts.values()), "skins", len(skins),
          "client_patched", changed, "zip", ZIP_OUT, len(files))


if __name__ == "__main__":
    main()
