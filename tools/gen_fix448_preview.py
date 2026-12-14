#!/usr/bin/env python3
"""fix448 preview: 大剣ソードスキル 大振り・長溜め・高火力."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/example/saomod"
am = (SRC / "ability/AbilityManager.java").read_text()
saop = (SRC / "ability/SaopSkills.java").read_text()
ss = (SRC / "ability/SwordSkill.java").read_text()
charge = (SRC / "item/ChargeAbilityItem.java").read_text()
glow = (SRC / "client/SwordGlowRenderer.java").read_text()

assert "GREATSWORD_CHARGE_TICKS = 30" in am
assert "大剣は大きく溜めて振る（1.5秒長押し）" in am
assert "requiredChargeTicks(stack)" in charge
assert "GREATSWORD_CHARGE_FULL_TICKS = 30" in glow
for token in ["26.0F", "10.0F", "32.0F", "20.0F", "16.0F, 13", "38.0F",
              "greatSlashArc"]:
    assert token in saop, token
assert "greatsword ? 1.7F" in ss

rows = [
    ("溜め", "0.6s", "1.5s"),
    ("カスケード", "16 / 6.5m", "26 / 8.0m"),
    ("トーレント", "6 / KB2.2", "10 / KB2.8"),
    ("バックラッシュ", "20・13 / 5.5m", "32・20 / 7.5m"),
    ("カタラクト", "10x2", "16x2"),
    ("アバランシュ", "24 / 7.5m", "38 / 9.0m"),
    ("サイクロン等", "汎用値", "威力x1.7 範囲+2m"),
]
img = Image.new("RGB", (1100, 760), (18, 20, 28))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 24)
except OSError:
    font = small = ImageFont.load_default()
d.text((40, 28), "fix448 greatsword skills: big swing / long charge / high damage",
       fill=(255, 210, 120), font=font)
# big arc illustration
for i in range(40):
    import math
    a = -1.2 + i / 39 * 2.4
    x = 480 + math.sin(a) * 300
    y = 300 - math.cos(a) * 150
    d.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(140, 220, 255))
d.line([480, 470, 480, 300], fill=(255, 255, 255), width=6)
y = 510
# table as text lines (Japanese may not render in DejaVu; keep numbers)
for name, before, after in rows:
    d.text((40, y), f"{before:>18}  ->  {after}", fill=(230, 230, 230),
           font=small)
    y += 32
img.save(ROOT / "preview_fix448_greatsword_skills.png")
print("ok", rows)
