#!/usr/bin/env python3
"""fix386 preview: swords crossed on the back, blade flat visible.

Arc Strike side (Scabbard.render sprint back-carry). Asserts the
wiring in the Arc source, then draws a back-view schematic with the
actual Elucidator / Dark Repulser held textures. Idempotent.
"""
import hashlib
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ARC = ROOT.parent / "arcstrike" / "project" / "src" / "arc" / "Scabbard.java"
SRC = ARC.read_text(encoding="utf-8")

# Reference pose: hilts over shoulders, steeper X cross, blade flat
# facing straight back, clear of the body, whole blade on the back.
assert "rotationZ(-side*.62f)" in SRC
assert "rotationY((float)Math.PI)" in SRC
assert "pair&&!primary?.40f:.32f" in SRC
assert "ps.m_85841_(.80f,.80f,.80f)" in SRC
assert "-side*(.14f+.05f*lift),.20f-.16f*lift" in SRC
# Sprint-only trigger and katana saya unchanged.
assert "s.timer.update(p.f_19797_,sprint)" in SRC
assert "Saya at the waist" in SRC

W, H = 960, 600
img = Image.new("RGB", (W, H), (22, 26, 36))
d = ImageDraw.Draw(img)
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
except Exception:
    jp = jps = ImageFont.load_default()

d.text((28, 20), "fix386 剣は背中で交差・刀身が見える", font=jp,
       fill=(240, 244, 250))
d.text((28, 62), "Arc Strike ダッシュ時：柄は肩の上／刀身の平面が後ろ向き／二刀流はX字",
       font=jps, fill=(170, 185, 205))


def sword(name, height):
    p = (ROOT / "src/main/resources/assets/saomod/textures/item"
         / f"{name}_held.png")
    im = Image.open(p).convert("RGBA")
    im = im.crop(im.getchannel("A").getbbox())
    w = round(im.width * height / im.height)
    return im.resize((w, height), Image.LANCZOS)


def back_view(cx, top, dual):
    # Coat silhouette (back view) + head.
    d.rounded_rectangle([cx - 105, top + 92, cx + 105, top + 400],
                        26, fill=(26, 30, 42), outline=(70, 82, 104),
                        width=3)
    d.polygon([(cx - 105, top + 400), (cx + 105, top + 400),
               (cx + 78, top + 452), (cx - 78, top + 452)],
              fill=(22, 26, 38), outline=(70, 82, 104))
    d.ellipse([cx - 42, top, cx + 42, top + 96], fill=(30, 36, 50),
              outline=(90, 104, 130), width=3)
    # Crossed straps.
    d.line([cx - 92, top + 130, cx + 92, top + 330],
           fill=(52, 62, 82), width=16)
    d.line([cx + 92, top + 130, cx - 92, top + 330],
           fill=(44, 54, 74), width=16)
    # Swords: artwork is tip-up; rotate ~145deg so the hilt is up.
    # Rotate so the hilt sits over one shoulder, tip to opposite hip.
    elu = sword("elucidator", 400).rotate(180, expand=True,
                                          resample=Image.BICUBIC)
    img.paste(elu, (cx - elu.width // 2 + 58, top - 28), elu)
    if dual:
        rep = sword("dark_repulser", 400).transpose(
            Image.FLIP_LEFT_RIGHT).rotate(180, expand=True,
                                                 resample=Image.BICUBIC)
        img.paste(rep, (cx - rep.width // 2 - 58, top - 28), rep)


back_view(250, 120, dual=True)
back_view(690, 120, dual=False)
d.text((150, 552), "二刀流：背中でX字に交差", font=jps,
       fill=(200, 214, 232))
d.text((600, 552), "一刀：肩から反対の腰へ斜め", font=jps,
       fill=(200, 214, 232))

out = ROOT / "preview_fix386_back_cross_swords.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
