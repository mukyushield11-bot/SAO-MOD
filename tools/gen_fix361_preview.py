#!/usr/bin/env python3
"""fix361 preview: helper robot as white cylinder + blue dome smile.
Schematic front/side drawn from the same proportions as
GgoMerchantRenderer.renderRobot; asserts the wiring."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
src = (ROOT / "src/main/java/com/example/saomod/client/"
       "GgoMerchantRenderer.java").read_text(encoding="utf-8")
for needle in ["renderRobot", "Kind.ROBOT", "dome(", "0xF2F4F7",
               "0x0B3FA8", "entityTranslucent", "shouldShowName",
               "yHeadRot"]:
    assert needle in src, needle
assert "pose.scale(0.82F" not in src  # humanoid skin path gone

W, H = 980, 660
img = Image.new("RGB", (W, H), (24, 28, 36))
d = ImageDraw.Draw(img, "RGBA")
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 26)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 19)
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except Exception:
    font = small = jp = ImageFont.load_default()

d.text((30, 22), "fix361 helper robot", fill=(255, 255, 255), font=font)
d.text((30, 58), "white cylinder body / blue dome / smile face",
       fill=(170, 190, 215), font=small)


def robot(cx, ground, s, side=False):
    # s = pixels per block; heights mirror the renderer (total 1.42)
    def X(v):
        return cx + v * s

    def Y(v):
        return ground - v * s

    # base skirt + dark ring
    d.polygon([(X(-0.44), Y(0)), (X(0.44), Y(0)),
               (X(0.40), Y(0.07)), (X(-0.40), Y(0.07))],
              fill=(46, 50, 56))
    d.polygon([(X(-0.40), Y(0.07)), (X(0.40), Y(0.07)),
               (X(0.35), Y(0.18)), (X(-0.35), Y(0.18))],
              fill=(216, 220, 226))
    # body cylinder with round shading
    for i in range(48):
        t0, t1 = i / 48, (i + 1) / 48
        x0 = -0.35 + 0.70 * t0
        x1 = -0.35 + 0.70 * t1
        shade = 0.78 + 0.22 * math.cos((t0 - 0.5) * math.pi)
        c = tuple(int(v * shade) for v in (242, 244, 247))
        d.rectangle([X(x0), Y(0.92), X(x1) + 1, Y(0.18)], fill=c)
    # side units
    for sgn in (-1, 1):
        x0, x1 = (0.33, 0.42) if sgn > 0 else (-0.42, -0.33)
        d.rectangle([X(x0), Y(0.58), X(x1), Y(0.20)],
                    fill=(201, 206, 214), outline=(90, 97, 108))
        for i in range(3):
            by = 0.30 + i * 0.11
            bx = (x0 + x1) / 2
            d.ellipse([X(bx) - 7, Y(by) - 7, X(bx) + 7, Y(by) + 7],
                      fill=(58, 64, 72))
            dot = (53, 224, 200) if i == 1 else (232, 244, 255)
            d.ellipse([X(bx) - 3, Y(by) - 3, X(bx) + 3, Y(by) + 3],
                      fill=dot)
    if not side:
        # front oval vent + slats
        d.ellipse([X(-0.085), Y(0.815), X(0.085), Y(0.505)],
                  fill=(89, 97, 108))
        d.ellipse([X(-0.068), Y(0.798), X(0.068), Y(0.522)],
                  fill=(221, 226, 233))
        for i in range(6):
            sy = 0.56 + i * 0.04
            d.rectangle([X(-0.045), Y(sy + 0.012), X(0.045), Y(sy)],
                        fill=(122, 131, 143))
        # front handle
        d.rectangle([X(-0.055), Y(0.44), X(0.055), Y(0.16)],
                    fill=(51, 56, 63))
    # collar rings
    d.rectangle([X(-0.40), Y(0.97), X(0.40), Y(0.92)], fill=(58, 64, 72))
    d.rectangle([X(-0.42), Y(1.01), X(0.42), Y(0.97)], fill=(89, 97, 108))
    d.rectangle([X(-0.40), Y(1.06), X(0.40), Y(1.01)], fill=(46, 50, 56))
    # blue dome
    for i in range(40):
        t = i / 40
        y = 1.06 + 0.36 * t
        r = 0.36 * math.sqrt(max(0.0, 1 - t * t))
        c = (int(11 + 19 * t), int(63 + 60 * t), int(168 + 87 * t), 235)
        d.rectangle([X(-r), Y(y + 0.01), X(r), Y(y)], fill=c)
    d.arc([X(-0.36), Y(1.42), X(0.36), Y(0.70)],
          start=180, end=360, fill=(160, 210, 255), width=3)
    if not side:
        # cyan glow + smile face
        d.ellipse([X(-0.185), Y(1.168), X(-0.015), Y(1.092)],
                  fill=(53, 200, 255, 150))
        for sgn in (-1, 1):
            ex = sgn * 0.115
            d.ellipse([X(ex) - 10, Y(1.31) - 10, X(ex) + 10, Y(1.31) + 10],
                      fill=(255, 255, 255))
        pts = []
        for i in range(21):
            a = math.pi * (0.15 + 0.70 * i / 20)
            pts.append((X(math.cos(a) * 0.115),
                        Y(1.275 - math.sin(a) * 0.085)))
        d.line(pts, fill=(234, 246, 255), width=7)


robot(300, 500, 300)
robot(700, 500, 300, side=True)
d.text((240, 512), "front", fill=(200, 215, 235), font=small)
d.text((665, 512), "side", fill=(200, 215, 235), font=small)
notes = ["人型スキン廃止 -> 専用モデル描画",
         "白い円筒ボディ＋前面ベント＋側面ユニット",
         "青い半透明ドーム＋光る笑顔（頭の向きに追従）",
         "ZIP不要（頂点カラー描画）"]
for i, line in enumerate(notes):
    d.text((30, 545 + i * 28), line, fill=(215, 228, 245), font=jp)

out = ROOT / "preview_fix361_helper_robot.png"
img.save(out)
print(out)
