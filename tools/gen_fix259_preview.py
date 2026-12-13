#!/usr/bin/env python3
"""fix259 preview: SAO-style enemy HP arc gauges + stacked boss bars.

Reads HP_PER_BAR from EnemyHpBar.java and boss HP from
ModEntities.java, asserts the vanilla boss bar is gone, and draws a
mock scene after the user's reference images (red cursor + name
over the head, arc gauge on the right side, many stacked arcs for
the boss). Idempotent: same sources -> same PNG bytes.
"""
import math
import pathlib
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
BOSS = (ROOT / "src/main/java/com/example/saomod/entity/BossEntity.java").read_text()
ENT = (ROOT / "src/main/java/com/example/saomod/ModEntities.java").read_text()

assert "ServerBossEvent" not in BOSS and "bossEvent" not in BOSS, \
    "vanilla boss bar still present"
assert "enemy_hp_bar" in BAR and "HP_PER_BAR" in BAR
hp_per_bar = float(re.search(r"HP_PER_BAR = ([\d.]+)F", BAR).group(1))
boss_hp = [float(v) for v in
           re.findall(r"BossEntity\.attributes\(([\d.]+),", ENT)]
assert len(boss_hp) == 10, boss_hp
bars = [math.ceil(hp / hp_per_bar) for hp in boss_hp]
print("boss HP", boss_hp, "-> bars", bars)
assert min(bars) >= 3 and max(bars) <= 8, bars

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
name_font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "敵HPバーはSAO風（fix259）", font=font, fill="white")
d.text((W - 620, 20), "バニラのボスバー廃止／ボスはゲージがたくさん",
       font=small, fill=(0xB8, 0xDC, 0xF2))
d.rectangle([0, H - 90, W, H], fill=(0x6E, 0x9E, 0x4E))


def cursor(cx, cy, size):
    d.polygon([(cx, cy - size), (cx + size, cy), (cx, cy + size),
               (cx - size, cy)], fill=(0xE0, 0x20, 0x20))
    core = size // 3
    d.polygon([(cx, cy - core), (cx + core, cy), (cx, cy + core),
               (cx - core, cy)], fill=(0x8F, 0x0E, 0x0E))


def arc(cx, cy, radius, thick, half_span, frac, ghost):
    for i in range(61):
        t = i / 60
        angle = half_span - 2 * half_span * t
        x = cx + math.cos(angle) * radius
        y = cy + math.sin(angle) * radius
        if t <= frac:
            color = (0x35, 0xD1, 0x3B) if frac > 0.5 else \
                (0xF5, 0xC5, 0x18) if frac > 0.25 else (0xF0, 0x30, 0x30)
        elif t <= ghost:
            color = (0xE8, 0xE0, 0xD0)
        else:
            color = (0x10, 0x14, 0x18)
        d.ellipse([x - thick / 2, y - thick / 2,
                   x + thick / 2, y + thick / 2], fill=color)
    if 0 < frac < 1:
        angle = half_span - 2 * half_span * frac
        x = cx + math.cos(angle) * radius
        y = cy + math.sin(angle) * radius
        d.rectangle([x - 2, y - thick / 2 - 2, x + 3, y + thick / 2 + 2],
                    fill=(0xFF, 0x30, 0x30))


def monster(cx, ground, scale, body, head, horns=False):
    bw, bh = 90 * scale, 150 * scale
    d.rectangle([cx - bw / 2, ground - bh, cx + bw / 2, ground],
                fill=body, outline=(0x55, 0x55, 0x55), width=3)
    r = 42 * scale
    hy = ground - bh - r + 6
    d.ellipse([cx - r, hy - r, cx + r, hy + r], fill=head,
              outline=(0x55, 0x55, 0x55), width=3)
    if horns:
        d.polygon([(cx - r, hy - r * 0.4), (cx - r - 26, hy - r - 18),
                   (cx - r + 18, hy - r * 0.9)], fill=(0x22, 0x22, 0x22))
        d.polygon([(cx + r, hy - r * 0.4), (cx + r + 26, hy - r - 18),
                   (cx + r - 18, hy - r * 0.9)], fill=(0x22, 0x22, 0x22))
    for ex in (-16 * scale, 16 * scale):
        d.ellipse([cx + ex - 6, hy - 8, cx + ex + 6, hy + 4],
                  fill=(0xE0, 0x20, 0x20))
    return hy - r  # top of head


# Normal enemy: one arc, partly drained with ghost.
top = monster(300, H - 90, 1.0, (0x5A, 0x6E, 0x72), (0x2E, 0x7E, 0x86))
cursor(300, top - 58, 14)
label = "ダイアウルフ"
d.text((300 - d.textlength(label, font=name_font) / 2, top - 38),
       label, font=name_font, fill="white", stroke_width=2,
       stroke_fill=(0x33, 0x33, 0x33))
arc(300 + 45 + 18, H - 90 - 110, 92, 15, 1.25, 0.55, 0.72)
d.text((150, H - 60), "通常の敵：弧ゲージ1本", font=small, fill="white")

# Boss: stacked arcs, top one draining.
top = monster(880, H - 90, 1.55, (0x66, 0x66, 0x66), (0x7E, 0x9E, 0xD8),
              horns=True)
cursor(880, top - 66, 18)
label = "イルファング・ザ・コボルト・ロード"
d.text((880 - d.textlength(label, font=name_font) / 2, top - 42),
       label, font=name_font, fill="white", stroke_width=2,
       stroke_fill=(0x33, 0x33, 0x33))
n = 5
for i in range(n):
    frac = 0.45 if i == n - 1 else 1.0
    ghost = 0.62 if i == n - 1 else 1.0
    cy = H - 90 - 190 + ((n - 1) / 2 - i) * 34
    arc(880 + 70 + 26, cy, 128, 17, 0.95, frac, ghost)
d.text((700, H - 60), "ボス：100HPごとに1本（3〜8本）積み重なる",
       font=small, fill="white")

out = ROOT / "preview_fix259_enemy_hp_bar.png"
img.save(out)
print("wrote", out)
