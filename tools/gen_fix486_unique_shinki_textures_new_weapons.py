#!/usr/bin/env python3
"""fix486: ユニーク/神器グラフィック一括差し替え + 新規ユニーク5種.

User approved the recommended plan (2026-12-16 おすすめで):
- Batch1 ZIP (24 webp) + 3.7z (20 webp) art replaces existing
  神器14 / ユニーク11 textures (エリュシデータ fix480/481 and
  リベレイター剣 fix483 and ギルティソーン fix479/485 already done,
  untouched here). Swords: 1 image -> icon + held. Bows: diagonal =
  icon, vertical 4 stages (通常/引き始め pulling_0/引き中間/引き切り)
  from 3.7z for both bows (pulling_0 model already existed and was
  wired; it previously reused the normal art). シルヴァリー 4 forms.
  リベレイターの盾: front A (flat) = icon, front B (shaded) = held
  front, supplied back = held back (A/B assignment was undecidable
  from the art alone; swap is a 2-file exchange if wrong).
- Extraction: 64x64 median of the 2048 source (fix483 method;
  silhouette is a 32 grid + diagonal shading, 32 would crush it).
  Icon = 64 art as-is (Radius icon 128 median), held = nearest
  upscale of the same art (神器 2048, ユニーク 1024, Radius 2048),
  no redraw. Held model edge/thickness regenerated from the new
  64-grid alpha boundary (2 faces + boundary edge cubes spanning
  face-to-face, exposed sides only), canvas 0..16 and display
  transforms preserved from each old held model (twin-wing keeps
  its thick z 7.45..8.55; shield front/back faces + edge).
- 金木犀 transparent variant derived like the old one: blade part
  (x-y >= -15 on the 64 grid) alpha x0.1, handle opaque.
- 霜鱗鞭 handle-only / ヴァリアブル・シックル handle+blade sub
  models: UV windows moved onto the new art's handle/blade regions.
- New unique weapons x5 (art from 3.7z, named files):
  ゲイ・ボルグ / スピア・ザ・グングニル / ゲイ・ジャルグ /
  ゲイ・ボウ (LANCE) and デスガンのレイピア (RAPIER, エストック).
  Item registration / category / creative tab / lang / skill
  assignment / デスガン NPC equip+drop are Java edits made with
  this fix (see ABILITIES_CURRENT fix486 section); this script
  generates their icon/held textures and models (spear display =
  unique-sword standard, rapier display = ランベントライト).
- Idempotent: deterministic from the two supplied archives.
  PNGs are binary -> user-upload ZIP (bundled with the held
  fix483+fix485 textures per user bundle-later instruction);
  model JSONs + Java + lang + this script push as text. Until the
  ZIP is uploaded the new held models sample the old textures.
"""
import glob
import hashlib
import json
import os
import sys
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
BASE = ROOT / "src/main/resources/assets/saomod"
TEX = BASE / "textures/item"
MODELS = BASE / "models/item"
BATCH1 = Path.home() / "workspace/user/files/__________3__0_92nv.zip"
BATCH3_DIR = Path("/tmp/batch3")
OUT = ROOT / "preview_fix486_unique_shinki_new_weapons.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

# ---- load supplied art (index = filename order, as previewed) ----
z = zipfile.ZipFile(BATCH1)
b1_names = sorted(n for n in z.namelist() if n.lower().endswith(".webp"))
assert len(b1_names) == 24
B1 = {i: Image.open(z.open(n)).convert("RGBA")
      for i, n in enumerate(b1_names)}
if not glob.glob(str(BATCH3_DIR / "**" / "*.webp"), recursive=True):
    sys.path.insert(0, "/tmp/py7zr_pkg")
    import py7zr
    BATCH3_DIR.mkdir(parents=True, exist_ok=True)
    with py7zr.SevenZipFile(
            str(Path.home() / "workspace/user/files/3.7z"), "r") as zz:
        zz.extractall(str(BATCH3_DIR))
b3_names = sorted(glob.glob(str(BATCH3_DIR / "**" / "*.webp"),
                            recursive=True),
                  key=lambda p: os.path.basename(p))
assert len(b3_names) == 20
B3 = {i: Image.open(n).convert("RGBA") for i, n in enumerate(b3_names)}
assert all(im.size == (2048, 2048) for im in list(B1.values())
           + list(B3.values()))


def extract(im, n=64):
    """Median extraction to n x n (fix483 method)."""
    a = np.array(im).astype(np.int32)
    s = 2048 // n
    out = np.median(a.reshape(n, s, n, s, 4), axis=(1, 3))
    out = np.clip(np.round(out), 0, 255).astype(np.uint8)
    # Binarize alpha (median of a 32-grid silhouette is near-binary;
    # keep the art's hard edge like fix479-485 extractions).
    out[:, :, 3] = np.where(out[:, :, 3] > 128, 255, 0)
    out[out[:, :, 3] == 0] = 0
    return Image.fromarray(out)


def r3(v):
    return round(float(v), 3)


def held_model(tex_id, art64, display, z_lo=7.68, z_hi=8.32,
               back_tex_id=None, back_art64=None):
    """2 faces + boundary edge cubes on a 0..16 canvas."""
    im = np.array(art64)
    mask = im[:, :, 3] > 128
    n = im.shape[0]
    cell = 16.0 / n
    face_lo, face_hi = z_lo + 0.04, z_hi - 0.04
    elements = [
        {"from": [0, 0, r3(face_hi - 0.04)], "to": [16, 16, r3(face_hi)],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [0, 0, r3(face_lo)], "to": [16, 16, r3(face_lo + 0.04)],
         "faces": {"north": {"uv": [16, 0, 0, 16],
                             "texture": "#back" if back_tex_id else "#all"}}},
    ]
    pad = np.pad(mask, 1)
    boundary = mask & (~pad[:-2, 1:-1] | ~pad[2:, 1:-1]
                       | ~pad[1:-1, :-2] | ~pad[1:-1, 2:])
    for cy in range(n):
        for cx in range(n):
            if not boundary[cy, cx]:
                continue
            u_c = (cx + 0.5) / n * 16
            v_c = (cy + 0.5) / n * 16
            uv = [round(u_c - 0.03, 4), round(v_c - 0.03, 4),
                  round(u_c + 0.03, 4), round(v_c + 0.03, 4)]
            faces = {}
            if cx == 0 or not mask[cy, cx - 1]:
                faces["west"] = {"uv": uv, "texture": "#all"}
            if cx == n - 1 or not mask[cy, cx + 1]:
                faces["east"] = {"uv": uv, "texture": "#all"}
            if cy == 0 or not mask[cy - 1, cx]:
                faces["up"] = {"uv": uv, "texture": "#all"}
            if cy == n - 1 or not mask[cy + 1, cx]:
                faces["down"] = {"uv": uv, "texture": "#all"}
            ex, ey = cx * cell, (n - 1 - cy) * cell
            elements.append({
                "from": [r3(ex), r3(ey), r3(z_lo)],
                "to": [r3(ex + cell), r3(ey + cell), r3(z_hi)],
                "faces": faces})
    textures = {"all": f"saomod:item/{tex_id}",
                "particle": f"saomod:item/{tex_id}"}
    if back_tex_id:
        textures["back"] = f"saomod:item/{back_tex_id}"
    model = {"gui_light": "front", "textures": textures,
             "elements": elements, "display": display}
    return model


def old_display(model_name):
    m = json.loads((MODELS / f"{model_name}.json").read_text())
    return m["display"]


written = []          # (path, size) for the upload ZIP manifest
preview_cells = []    # (art64, label)


def save_tex(name, im):
    p = TEX / f"{name}.png"
    im.save(p)
    written.append(p)
    return p


def save_model(name, model):
    (MODELS / f"{name}.json").write_text(
        json.dumps(model, indent=2) + "\n")


def replace_weapon(item_id, art, held_size, label, icon=True,
                   held_suffix="_held", z_lo=7.68, z_hi=8.32,
                   display_from=None):
    """icon (64) + held (upscale) + held model regen, display kept."""
    art64 = extract(art)
    if icon:
        save_tex(item_id, art64)
    held_name = item_id + held_suffix
    save_tex(held_name, art64.resize((held_size, held_size),
                                     Image.NEAREST))
    disp = old_display(display_from or held_name)
    save_model(held_name, held_model(held_name, art64, disp, z_lo, z_hi))
    preview_cells.append((art64, label))
    return art64


# ================= 神器 =================
# Batch3: 夜空 / 金木犀
replace_weapon("night_sky_sword", B3[2], 2048, "夜空の剣")
olive = replace_weapon("fragrant_olive_sword", B3[10], 2048, "金木犀の剣")
# 金木犀 transparent: blade (x-y>=-15) alpha x0.1, handle opaque.
oa = np.array(olive).astype(np.float32)
yy, xx = np.mgrid[0:64, 0:64]
oa[(xx - yy) >= -15, 3] *= 0.1
olive_t = Image.fromarray(np.clip(np.round(oa), 0, 255).astype(np.uint8))
save_tex("fragrant_olive_sword_transparent", olive_t)
save_tex("fragrant_olive_sword_transparent_held",
         olive_t.resize((2048, 2048), Image.NEAREST))
save_model("fragrant_olive_sword_transparent_held",
           held_model("fragrant_olive_sword_transparent_held", olive,
                      old_display("fragrant_olive_sword_transparent_held")))
# Batch1 神器 swords
replace_weapon("blue_rose_sword", B1[12], 2048, "青薔薇の剣")
replace_weapon("red_rose_sword", B1[7], 2048, "赤薔薇の剣")
replace_weapon("time_piercing_sword", B1[6], 2048, "時穿剣")
replace_weapon("heaven_piercing_sword", B1[5], 2048, "天穿剣")
replace_weapon("black_lily_sword", B1[1], 2048, "黒百合の剣")
replace_weapon("twin_wing_blade", B1[21], 1024, "雙翼刃",
               z_lo=7.45, z_hi=8.55)
replace_weapon("frost_scale_whip", B1[14], 2048, "霜鱗鞭")
replace_weapon("radiant_light", B1[10], 2048, "ラディアント・ライト")
replace_weapon("verduras_anima", B1[3], 2048, "ヴァーデュラス・アニマ")
replace_weapon("silvary_eternity", B1[18], 2048, "シルヴァリー剣")
# シルヴァリー other forms: held only (icon stays sword form)
for suffix, idx, label in [("_katana_held", 5, "シルヴァリー刀"),
                           ("_spear_held", 4, "シルヴァリー槍/レイピア"),
                           ("_scythe_held", 0, "シルヴァリー杖")]:
    art64 = extract(B3[idx])
    name = "silvary_eternity" + suffix
    save_tex(name, art64.resize((2048, 2048), Image.NEAREST))
    save_model(name, held_model(name, art64, old_display(name)))
    preview_cells.append((art64, label))

# Bows: icon = diagonal (batch1), held stages = vertical 4 (batch3)
for bow, icon_idx, stages, label in [
        ("scorching_flame_bow", 9, [14, 8, 11, 6], "熾焔弓"),
        ("annihilate_ray", 2, [12, 7, 13, 3], "アニヒレート・レイ")]:
    save_tex(bow, extract(B1[icon_idx]))
    preview_cells.append((extract(B1[icon_idx]), label + " アイコン"))
    for stage, idx in zip(["_held", "_pulling_0", "_pulling_1",
                           "_pulling_2"], stages):
        art64 = extract(B3[idx])
        name = bow + stage
        save_tex(name, art64.resize((2048, 2048), Image.NEAREST))
        save_model(name, held_model(name, art64, old_display(name)))
        preview_cells.append((art64, label + stage))

# ================= ユニーク =================
replace_weapon("dark_repulser", B1[13], 1024, "ダークリパルサー")
replace_weapon("sweep_saber", B1[8], 1024, "スウィープセイバー")
replace_weapon("macuahuitl", B1[19], 1024, "マクアフィテル")
replace_weapon("variable_sickle", B1[11], 1024, "ヴァリアブル・シックル")
replace_weapon("lambent_light", B3[1], 1024, "ランベントライト")
replace_weapon("excalibur", B3[9], 1024, "エクスキャリバー")
# Radius: icon 128 / held 2048
radius128 = extract(B1[16], 128)
save_tex("an_incarnate_of_the_radius", radius128)
radius64 = extract(B1[16])
save_tex("an_incarnate_of_the_radius_held",
         radius64.resize((2048, 2048), Image.NEAREST))
save_model("an_incarnate_of_the_radius_held",
           held_model("an_incarnate_of_the_radius_held", radius64,
                      old_display("an_incarnate_of_the_radius_held")))
preview_cells.append((radius64, "An Incarnate of the Radius"))

# リベレイターの盾: front A = icon, front B = held front, back = held back
shield_icon = extract(B1[17])
shield_front = extract(B1[22])
shield_back = extract(B1[0])
save_tex("liberator_shield", shield_icon)
save_tex("liberator_shield_held",
         shield_front.resize((1024, 1024), Image.NEAREST))
save_tex("liberator_shield_held_back",
         shield_back.resize((1024, 1024), Image.NEAREST))
for mname in ["liberator_shield_held", "liberator_shield_blocking"]:
    save_model(mname, held_model(
        "liberator_shield_held", shield_front, old_display(mname),
        z_lo=7.84, z_hi=8.16,
        back_tex_id="liberator_shield_held_back"))
preview_cells.append((shield_icon, "リベレイター盾 表A=アイコン"))
preview_cells.append((shield_front, "リベレイター盾 表B=持った時"))
preview_cells.append((shield_back, "リベレイター盾 裏"))

# ---- sub-part UV windows on new art (whip handle / sickle parts) ----
def sub_model(name, tex_id, windows, display):
    """windows: list of (uv_rect in 16-space, from_xy, to_xy)."""
    elements = []
    for uv, frm, to in windows:
        elements.append({
            "from": [frm[0], frm[1], 8.28], "to": [to[0], to[1], 8.32],
            "faces": {"south": {"uv": uv, "texture": "#all"}}})
        elements.append({
            "from": [frm[0], frm[1], 7.68], "to": [to[0], to[1], 7.72],
            "faces": {"north": {"uv": [uv[2], uv[1], uv[0], uv[3]],
                                "texture": "#all"}}})
    save_model(name, {"gui_light": "front",
                      "textures": {"all": f"saomod:item/{tex_id}",
                                   "particle": f"saomod:item/{tex_id}"},
                      "elements": elements, "display": display})


# 霜鱗鞭 new art: handle is bottom-left gold/blue grip
# (approx x 1.5..5.5, y-from-top 11..15.5 in 16-space).
sub_model("frost_scale_whip_handle", "frost_scale_whip_held",
          [([1.5, 11.0, 5.5, 15.5], (4.6875, 3.1875), (7.9688, 7.1719))],
          old_display("frost_scale_whip_handle"))
# ヴァリアブル・シックル new art: blade = top-right curve
# (x 8..16, y-top 0..7), handle = diagonal shaft bottom-left
# (x 0..10, y-top 6..16).
sub_model("variable_sickle_blade", "variable_sickle_held",
          [([8.0, 0.0, 16.0, 7.0], (4.9219, 9.4062), (11.0781, 13.2344))],
          old_display("variable_sickle_blade"))
sub_model("variable_sickle_handle", "variable_sickle_held",
          [([0.0, 6.0, 10.0, 16.0], (2.0312, 2.4062), (11.4062, 10.375))],
          old_display("variable_sickle_handle"))

# ================= 新規ユニーク5種 =================
spear_display = old_display("dark_repulser_held")
rapier_display = old_display("lambent_light_held")
NEW = [("gae_bolg", 15, "ゲイ・ボルグ", spear_display),
       ("spear_the_gungnir", 16, "スピア・ザ・グングニル", spear_display),
       ("gae_jarg", 17, "ゲイ・ジャルグ", spear_display),
       ("gae_bow", 18, "ゲイ・ボウ", spear_display),
       ("death_gun_rapier", 19, "デスガンのレイピア", rapier_display)]
for item_id, idx, label, disp in NEW:
    art64 = extract(B3[idx])
    save_tex(item_id, art64)
    save_tex(item_id + "_held",
             art64.resize((1024, 1024), Image.NEAREST))
    save_model(item_id, {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": f"saomod:item/{item_id}"},
        "overrides": [{"predicate": {"saomod:held": 1},
                       "model": f"saomod:item/{item_id}_held"}]})
    save_model(item_id + "_held",
               held_model(item_id + "_held", art64, disp))
    preview_cells.append((art64, label + " ※新規"))

# ================= preview sheet =================
def font(sz, bold=False):
    p = FONTB if bold else FONT
    return ImageFont.truetype(p, sz) if os.path.exists(p) \
        else ImageFont.load_default()


COLS, CELL, LAB = 6, 240, 44
rows = (len(preview_cells) + COLS - 1) // COLS
W = COLS * CELL + 40
H = 140 + rows * (CELL + LAB) + 90
img = Image.new("RGB", (W, H), (24, 26, 34))
d = ImageDraw.Draw(img)
d.text((24, 18), "fix486 ユニーク/神器グラフィック差し替え＋新規5種",
       font=font(36, True), fill=(255, 215, 120))
d.text((24, 70), "送付絵を64ドット抽出（改変なし）→アイコン＋持った時。"
                 "弓は4段階、盾は表A=アイコン/表B=持った時。",
       font=font(22), fill=(210, 215, 230))
for k, (art, label) in enumerate(preview_cells):
    x = 20 + (k % COLS) * CELL
    y = 140 + (k // COLS) * (CELL + LAB)
    for yy in range(y, y + CELL - 8, 16):
        for xx in range(x, x + CELL - 8, 16):
            c = (58, 62, 74) if ((xx // 16 + yy // 16) % 2 == 0) \
                else (40, 43, 54)
            d.rectangle([xx, yy, min(xx + 15, x + CELL - 9),
                         min(yy + 15, y + CELL - 9)], fill=c)
    thumb = art.resize((CELL - 28, CELL - 28), Image.NEAREST)
    img.paste(thumb, (x + 10, y + 10), thumb)
    d.rectangle([x, y, x + CELL - 8, y + CELL - 8],
                outline=(95, 100, 120), width=2)
    d.text((x + 2, y + CELL - 4), label,
           font=font(19 if len(label) <= 14 else 15, True),
           fill=(255, 255, 255))
d.text((24, H - 70),
       "エリュシデータ/リベレイター剣/ギルティソーンは差し替え済みのため対象外。"
       "テクスチャZIPアップロード後に実機確認。",
       font=font(21), fill=(215, 220, 235))
img.save(OUT)
print(OUT, img.size,
      hashlib.md5(OUT.read_bytes()).hexdigest())
print(f"textures written: {len(written)}")
for p in written:
    print(" ", p.relative_to(ROOT), Image.open(p).size)
