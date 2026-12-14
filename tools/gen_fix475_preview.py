#!/usr/bin/env python3
"""fix475 preview + wiring asserts.

User: upper rows are the base (base 70% / standing non-ADS 100%,
SMG x0.85, SR length x1.30), ADS position SR plan B / others
plan C, LMG implemented in Arc Strike (untouched here).

Asserts:
  - GunThirdPersonScale constants and grip-target table match all
    60 non-pistol models (grip element + fix470 hand point).
  - GunAdsPose offsets: SR/AMR B, others C, LMG/lightblade zero,
    reload (non-ADS) zero.
  - Mixin registered client-only, refmap SRG entry present.
Draws size rows from packaged model elements + atlas colours.
"""
import json, math, pathlib, re
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"

scale_java = (ROOT / "src/main/java/com/example/saomod/client"
              "/GunThirdPersonScale.java").read_text()
for token in ("BASE = 0.70F", "STANDING = 1.00F", "SMG_FACTOR = 0.85F",
              "SR_LENGTH = 1.30F", "HANDGUN", "LIGHTBLADE",
              "THIRD_PERSON_RIGHT_HAND", "Pose.STANDING"):
    assert token in scale_java, token

ads_java = (ROOT / "src/main/java/com/example/saomod/client"
            "/GunAdsPose.java").read_text()
for token in ("case SNIPER, ANTIMATERIEL", "lower = 0.18F",
              "centre = 0.18F", "lower = 0.30F", "centre = 0.32F",
              "case LMG, LIGHTBLADE", "entity.isUsingItem()"):
    assert token in ads_java, token

mixins = json.loads((ROOT / "src/main/resources/saomod.mixins.json")
                    .read_text())
assert mixins["client"] == ["GunItemRendererMixin"], mixins
assert "GunItemRendererMixin" not in mixins["mixins"]
refmap = (ROOT / "src/main/resources/saomod.refmap.json").read_text()
assert "m_269491_" in refmap and "GunItemRendererMixin" in refmap

# Grip table in Java vs every packaged model.
GRIP = {
    "SMG": (1.615, 4.075), "ASSAULT_RIFLE": (1.355, 4.775),
    "BATTLE_RIFLE": (1.160, 5.300), "SHOTGUN": (1.225, 5.125),
    "SNIPER": (1.257, 5.825), "ANTIMATERIEL": (1.085, 6.350),
    "LMG": (1.030, 5.650), "GRENADE_LAUNCHER": (1.485, 4.890),
}
EXC = {"famas": (1.355, 6.920), "sar21": (1.355, 6.920),
       "steyr_aug": (1.355, 6.920), "ksg": (1.225, 7.050),
       "uts15": (1.225, 7.050), "p90": (1.832, 4.800),
       "p90_llenn": (1.832, 4.800), "mgl_140": (1.485, 4.890)}
java = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
cls = dict(re.findall(
    r'gun\("([^"]+)",\s*(?:GunItem\.ActionType\.\w+,\s*)?'
    r'GunItem\.GunClass\.(\w+)', java))
cls["hecate_ii"] = "ANTIMATERIEL"
checked = 0
for gid, c in sorted(cls.items()):
    if c in ("HANDGUN", "LIGHTBLADE"):
        continue
    m = json.loads((MODELS / f"{gid}_3d.json").read_text())
    grip = [e for e in m["elements"] if e.get("name") == "grip"]
    assert len(grip) == 1, gid
    g = [(grip[0]["from"][i] + grip[0]["to"][i]) / 2 for i in range(2)]
    old = m["display"]["firstperson_righthand"]["scale"][0]
    target = (3.5 + old * (g[1] - 8), -1 - old * (g[0] - 8))
    want = EXC.get(gid, GRIP[c])
    assert abs(target[0] - want[0]) < 0.001, (gid, target, want)
    assert abs(target[1] - want[1]) < 0.001, (gid, target, want)
    checked += 1
assert checked == 60, checked

SHOW = [("mp5", "MP5 (SMG)", 68, 0.85, 1.0),
        ("ak47", "AK47 (AR)", 87, 1.0, 1.0),
        ("m4a1", "M4A1 (AR)", 84, 1.0, 1.0),
        ("hecate_ii", "Ultima Ratio Hécate II (対物)", 138, 1.0, 1.30)]
ROWS = [("基本 70%（ADS・移動）", 0.70, (235, 238, 245)),
        ("立ち非ADS 100%", 1.00, (140, 230, 170))]

def current_len_m(real_cm):
    return min(0.45 + 1.25 * real_cm / 100, 2.20)

guns = {}
for gid, label, real, cat, stretch in SHOW:
    m = json.loads((MODELS / f"{gid}_3d.json").read_text())
    els = m["elements"]
    extent = max(max(e["from"][0], e["to"][0]) for e in els) - \
        min(min(e["from"][0], e["to"][0]) for e in els)
    tp = m["display"]["thirdperson_righthand"]["scale"][0]
    assert abs(tp * extent / 16 - current_len_m(real)) < 0.01, gid
    g = [e for e in els if e.get("name") == "grip"][0]
    grip = [(g["from"][i] + g["to"][i]) / 2 for i in range(2)]
    guns[gid] = dict(els=els, extent=extent, grip=grip,
                     atlas=Image.open(TEX / f"{gid}_3d.png").convert("RGB"),
                     cur=tp * extent / 16, cat=cat, stretch=stretch)

W, H = 1900, 1240
img = Image.new("RGB", (W, H), (24, 26, 34))
dr = ImageDraw.Draw(img)
def font(sz, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, sz)
def text(x, y, s, sz=24, color=(235, 238, 245), bold=False, anchor="la"):
    dr.text((x, y), s, font=font(sz, bold), fill=color, anchor=anchor)

text(40, 22, "fix475 銃3人称サイズ＋ADS位置", 40, bold=True)
text(40, 74, "上＝基本70%／立ち非ADS 100%。SMG×0.85、SR・対物は長さだけ×1.30（太さそのまま）。", 23, (170, 180, 200))
text(40, 104, "ピストル・光剣・1人称は変更なし。立ち⇔基本は約90msで滑らかに補間、握り位置固定。", 23, (170, 180, 200))

PX = 104.0
PLAYER_H = 1.8 * PX
ANG = math.radians(38)
GRID_X, GRID_Y, CELL_H = 300, 176, 300
CELL_W = (W - GRID_X - 40) // 4
for i, (gid, label, *_) in enumerate(SHOW):
    text(GRID_X + i * CELL_W + CELL_W // 2, GRID_Y - 32, label, 22,
         bold=True, anchor="ma")

def player(cx, ground):
    px = cx - 62
    head = PLAYER_H * 0.155
    top = ground - PLAYER_H
    dr.rectangle([px - head / 2, top, px + head / 2, top + head],
                 fill=(232, 190, 160))
    dr.rectangle([px - head / 2, top, px + head / 2, top + head * 0.3],
                 fill=(70, 52, 40))
    dr.rectangle([px - 25, top + head, px + 25, ground - PLAYER_H * 0.44],
                 fill=(86, 104, 146))
    dr.rectangle([px - 25, ground - PLAYER_H * 0.44, px - 2, ground],
                 fill=(58, 62, 82))
    dr.rectangle([px + 2, ground - PLAYER_H * 0.44, px + 25, ground],
                 fill=(58, 62, 82))
    return px, top, head

def draw_gun(gid, hand, disp_len_m):
    g = guns[gid]
    unit_x = disp_len_m * PX / g["extent"]
    unit_y = unit_x / g["stretch"]
    cos_a, sin_a = math.cos(ANG), math.sin(ANG)
    def pt(x, y):
        dx, dy = (x - g["grip"][0]) * unit_x, -(y - g["grip"][1]) * unit_y
        return (hand[0] + dx * cos_a - dy * sin_a,
                hand[1] + dx * sin_a + dy * cos_a)
    for e in sorted(g["els"], key=lambda e: e["from"][2]):
        uv = e["faces"]["north"]["uv"]
        at = g["atlas"]
        u = min(at.width - 1, int((uv[0] + uv[2]) / 2 / 16 * at.width))
        v = min(at.height - 1, int((uv[1] + uv[3]) / 2 / 16 * at.height))
        x0, x1 = sorted((e["from"][0], e["to"][0]))
        y0, y1 = sorted((e["from"][1], e["to"][1]))
        dr.polygon([pt(x0, y0), pt(x1, y0), pt(x1, y1), pt(x0, y1)],
                   fill=at.getpixel((u, v)), outline=(12, 12, 16))
    dr.ellipse([hand[0] - 9, hand[1] - 9, hand[0] + 9, hand[1] + 9],
               fill=(232, 190, 160))

for r, (row_label, frac, col) in enumerate(ROWS):
    y0 = GRID_Y + r * CELL_H
    dr.rounded_rectangle([40, y0, W - 40, y0 + CELL_H - 14], 16,
                         fill=(34, 38, 50), outline=(70, 78, 98), width=2)
    text(58, y0 + 18, row_label, 27, col, bold=True)
    ground = y0 + CELL_H - 50
    for i, (gid, label, real, cat, stretch) in enumerate(SHOW):
        cx = GRID_X + i * CELL_W + CELL_W // 2
        if i:
            dr.line([GRID_X + i * CELL_W, y0 + 14,
                     GRID_X + i * CELL_W, y0 + CELL_H - 28],
                    fill=(52, 58, 74), width=2)
        px, top, head = player(cx, ground)
        hand = (px + 30, ground - PLAYER_H * 0.62)
        dr.line([px + 20, top + head + 8, hand[0], hand[1]],
                fill=(86, 104, 146), width=14)
        disp = guns[gid]["cur"] * frac * cat * stretch
        draw_gun(gid, hand, disp)
        tag = "（長さのみ）" if stretch > 1 else ""
        text(cx, ground + 10, f"表示{round(disp * 100)}cm{tag}", 20,
             (200, 208, 224), anchor="ma")

y0 = GRID_Y + 2 * CELL_H
dr.rounded_rectangle([40, y0, W - 40, H - 64], 16, fill=(34, 38, 50),
                     outline=(70, 78, 98), width=2)
text(58, y0 + 18, "ADS構え位置（3人称）", 27, (255, 205, 130), bold=True)
lines = [
    "SR・対物 = B案（下げ+0.18rad／中心寄せ0.18）",
    "その他（AR/SMG/BR/SG/HG/GL）= C案（下げ+0.30rad／中心寄せ0.32）",
    "LMG = Arc Strike実装済みのためSAO側は不変。リロード時も従来角度。",
    "1人称ADS・照準は今まで通り中央。プロトコル変更なし・ZIP不要。",
]
for i, s in enumerate(lines):
    text(58, y0 + 62 + i * 34, s, 22, (200, 208, 224))
text(40, H - 44, "javac・緑ビルド・実機は報告参照。数値は仮置き、実機で微調整。", 23,
     (170, 180, 200))
out = ROOT / "preview_fix475_gun_size_ads.png"
img.save(out)
print("wrote", out, "grip-checked", checked)
for gid, label, real, cat, stretch in SHOW:
    print(label, [round(guns[gid]["cur"] * f * cat * stretch * 100)
                  for _, f, _ in ROWS])
