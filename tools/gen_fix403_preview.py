#!/usr/bin/env python3
"""fix403プレビュー生成＋配線assert。冪等。
ラディアント・ライトのみ淡いピンク発光（0xFFB9D9、旧・金）、
白いオーラが溜まる感じ（白寄りハローが溜まるほど膨らみ、
溜め中は白＋淡ピンクの光塵が渦巻いて集まる）。
マザーズ・ロザリオの突き線もラディアント時だけ淡ピンク＋白芯、
マクアフィテル／セット技は従来の紫のまま。"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
glow = (J / "client/SwordGlowRenderer.java").read_text()
ability = (J / "ability/AbilityManager.java").read_text()

# 淡いピンク発光（金は残っていない）
assert 'Map.entry("radiant_light", 0xFFB9D9)' in glow
assert 'Map.entry("radiant_light", 0xFFC94D)' not in glow
# 白いオーラ：白寄りハロー＋溜まるほど膨らむ
assert "mixWhite(base, 0.72F)" in glow
assert "haloScale * (1.0F + 0.14F * intensity)" in glow
# 溜め中の白＋淡ピンク光塵が渦巻いて集まる
assert "whiteMote" in glow
assert "used * 0.55" in glow
assert "radiant && i % 2 == 0 ? whiteMote : mote" in glow
# ラディアント判定はこの武器だけ
assert 'SaoMod.MOD_ID + ":radiant_light"' in glow
# ロザリオ突き線：ラディアント時だけ淡ピンク＋白芯、他は紫
assert "RADIANT_PINK" in ability and "RADIANT_WHITE" in ability
assert "radiantHeld(player) ? RADIANT_PINK : ROSARIO_PURPLE" in ability
assert "radiantHeld(player) ? RADIANT_WHITE : ROSARIO_CORE" in ability
assert "sendParticles(ROSARIO_PURPLE," not in ability
assert "sendParticles(ROSARIO_CORE," not in ability

W, H = 1180, 640
sheet = Image.new("RGB", (W, H), (26, 24, 36))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix403 ラディアント・ライト 淡いピンク発光",
       font=font, fill=(255, 185, 217))
d.text((36, 76), "この武器だけ／白いオーラが溜まる感じ（溜め・発動中・発生条件）",
       font=small, fill=(205, 200, 220))

# 実テクスチャを白オーラ＋淡ピンクの後光で描く模式図
tex = Image.open(
    ROOT / "src/main/resources/assets/saomod/textures/item/"
           "radiant_light_held.png").convert("RGBA")
tex.thumbnail((360, 460))
cx, cy = 300, 370

def silhouette(img, color):
    alpha = img.split()[3]
    out = Image.new("RGBA", img.size, color + (255,))
    out.putalpha(alpha)
    return out

for scale, color, blur in [(1.22, (255, 250, 252), 26),
                           (1.12, (255, 214, 232), 16),
                           (1.05, (255, 185, 217), 8)]:
    layer = silhouette(tex, color).resize(
        (int(tex.width * scale), int(tex.height * scale)),
        Image.LANCZOS).filter(ImageFilter.GaussianBlur(blur))
    sheet.paste(layer, (cx - layer.width // 2, cy - layer.height // 2),
                layer)
sheet.paste(tex, (cx - tex.width // 2, cy - tex.height // 2), tex)

# 渦巻いて集まる白＋淡ピンクの光塵
rng = random.Random(403)
for i in range(90):
    ang = rng.uniform(0, math.pi * 2)
    rad = rng.uniform(90, 250)
    x = cx + math.cos(ang) * rad
    y = cy + math.sin(ang) * rad * 1.25
    r = rng.uniform(2, 6)
    col = (255, 252, 253) if i % 2 == 0 else (255, 185, 217)
    d.ellipse([x - r, y - r, x + r, y + r], fill=col)
d.text((170, 592), "ラディアント・ライト", font=mid, fill=(255, 220, 236))

rows = [
    ("発光色", "金 0xFFC94D → 淡いピンク 0xFFB9D9"),
    ("白いオーラ", "白寄りハローが溜まるほど大きく膨らむ"),
    ("溜め中", "白＋淡ピンクの光塵が渦巻いて刀身へ集まる"),
    ("ロザリオ突き線", "ラディアント時だけ淡ピンク＋白芯"),
    ("他は従来通り", "マクアフィテル／セット技は紫、他武器も不変"),
    ("インベントリ", "脈動ハローも淡いピンクに"),
]
y = 170
for label, value in rows:
    d.text((600, y), label, font=mid, fill=(255, 205, 228))
    d.text((600, y + 34), value, font=small, fill=(225, 220, 238))
    y += 76

out = ROOT / "preview_fix403_radiant_pink_aura.png"
sheet.save(out)
print(out)
