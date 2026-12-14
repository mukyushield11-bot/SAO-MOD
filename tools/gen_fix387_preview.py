#!/usr/bin/env python3
"""fix387プレビュー生成＋配線assert。冪等。
正面に武器を構える（Arc Strike 1.6.25）。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ARC = ROOT.parent / "arcstrike"
SKIN = (ARC / "project/src/arc/Skin.java").read_text()
READY = (ARC / "project/src/arc/ReadyStance.java").read_text()
TEST = (ARC / "project/tests/CarryTest.java").read_text()

assert "Front ready stance (idle/walk)" in SKIN
assert "ReadyStance.applies(mainReady)" in SKIN
assert "ReadyStance.applies(offReady)" in SKIN
# 疾走時は背中交差・刀の鞘・大剣引きずりを維持
assert "!(p.m_20142_() && speed>.035f)" in SKIN
for kind in ["SWORD", "CURVED", "KATANA", "DAGGER", "AXE", "HAMMER", "LANCE", "SCYTHE"]:
    assert kind in READY
# レイピア/光剣の前方伸展・大剣・盾・銃は対象外
assert "default -> false" in READY
assert "front ready stance melee pose" in TEST
assert 'version="1.6.25"' in (ARC / "project/resources/META-INF/mods.toml").read_text()

W, H = 980, 620
sheet = Image.new("RGB", (W, H), (30, 32, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((30, 24), "fix387  正面に武器を構える（Arc Strike 1.6.25）", font=font, fill=(255, 255, 255))


def figure(cx, ready):
    d.rectangle([cx - 34, 150, cx + 34, 218], fill=(150, 210, 205), outline=(230, 240, 240))
    d.rectangle([cx - 46, 218, cx + 46, 340], fill=(210, 214, 220), outline=(120, 125, 135))
    d.rectangle([cx - 42, 340, cx - 6, 470], fill=(70, 90, 70))
    d.rectangle([cx + 6, 340, cx + 42, 470], fill=(70, 90, 70))
    if ready:
        d.line([cx - 46, 230, cx - 78, 300, cx - 18, 330], fill=(25, 25, 30), width=26)
        d.line([cx + 46, 230, cx + 72, 310], fill=(25, 25, 30), width=26)
        d.line([cx - 18, 330, cx + 95, 175], fill=(190, 225, 235), width=13)
        d.line([cx - 18, 330, cx + 95, 175], fill=(255, 255, 255), width=4)
        d.line([cx - 38, 312, cx + 2, 348], fill=(200, 160, 70), width=9)
    else:
        d.line([cx - 46, 230, cx - 62, 380], fill=(25, 25, 30), width=26)
        d.line([cx + 46, 230, cx + 62, 380], fill=(25, 25, 30), width=26)
        d.line([cx - 62, 380, cx - 50, 465], fill=(120, 160, 150), width=7)


d.rounded_rectangle([30, 90, 470, 540], 12, fill=(52, 44, 44))
d.text((55, 110), "いままで", font=mid, fill=(255, 190, 170))
figure(250, ready=False)
d.text((55, 495), "武器が体の横に垂れて見えない", font=small, fill=(245, 230, 225))

d.rounded_rectangle([510, 90, 950, 540], 12, fill=(38, 52, 44))
d.text((535, 110), "正面構え（待機・歩行）", font=mid, fill=(170, 235, 190))
figure(730, ready=True)
d.text((535, 495), "手を体の正面へ、刀身は斜め上向き", font=small, fill=(225, 240, 230))

out = ROOT / "preview_fix387_front_ready.png"
sheet.save(out)
print(out)
