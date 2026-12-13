#!/usr/bin/env python3
"""fix151 preview: 心意 gauge HUD (top-left), 4 states at 3x scale."""
from PIL import Image, ImageDraw, ImageFont

S = 3  # scale
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
try:
    font = ImageFont.truetype(FONT, 9 * S)
    font_small = ImageFont.truetype(FONT, 8 * S)
except Exception:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc", 9 * S)
    font_small = font


def rgba(argb, fade=1.0):
    a = int(((argb >> 24) & 0xFF) * fade)
    return ((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, a)


def lerp(c1, c2, t):
    return tuple(int(a + (b - a) * t) for a, b in zip(c1, c2))


def draw_gauge(img, ox, oy, gauge, combat, tier, fade=1.0):
    d = ImageDraw.Draw(img, "RGBA")
    x, y, w, h = ox, oy, 132 * S, 30 * S
    border = rgba(0xCC2EE6C8, fade)
    d.rectangle([x, y, x + w, y + h], fill=rgba(0xB0101E26, fade))
    d.rectangle([x, y, x + w, y + S], fill=border)
    d.rectangle([x, y + h - S, x + w, y + h], fill=border)
    d.rectangle([x, y, x + S, y + h], fill=border)
    d.rectangle([x + w - S, y, x + w, y + h], fill=border)
    charging = combat < 1.0
    label = rgba(0xFF9FB6C0 if charging else 0xFFE8FBFF, fade)
    d.text((x + 6 * S + S, y + 4 * S + S), "心意", font=font,
           fill=(0, 0, 0, int(160 * fade)))
    d.text((x + 6 * S, y + 4 * S), "心意", font=font, fill=label)
    if charging:
        state = f"蓄積まで {int((1 - combat) * 120 + 0.999)}秒"
    elif tier >= 1:
        state = f"段階{tier}  {int(gauge)}%"
    else:
        state = f"{int(gauge)}%"
    scol = rgba(0xFFFFC94D if tier >= 3 else
                0xFF9FB6C0 if charging else 0xFFBFF3E6, fade)
    tw = d.textlength(state, font=font)
    d.text((x + w - 6 * S - tw + S, y + 4 * S + S), state, font=font,
           fill=(0, 0, 0, int(160 * fade)))
    d.text((x + w - 6 * S - tw, y + 4 * S), state, font=font, fill=scol)
    bar_x, bar_y, bar_w, bar_h = x + 6 * S, y + 16 * S, w - 12 * S, 7 * S
    d.rectangle([bar_x - S, bar_y - S, bar_x + bar_w + S, bar_y + bar_h + S],
                fill=rgba(0xAA2EE6C8, fade))
    d.rectangle([bar_x, bar_y, bar_x + bar_w, bar_y + bar_h],
                fill=rgba(0xFF0A141A, fade))
    if charging:
        fill_w, c_from, c_to = int(bar_w * combat), 0xFF3E6E7E, 0xFF5A94A8
    else:
        fill_w = int(bar_w * min(1.0, gauge / 100.0))
        c_from, c_to = {
            3: (0xFFFF9E2E, 0xFFFFE08A), 2: (0xFF1FD68F, 0xFF9DFFC4),
            1: (0xFF14B8D4, 0xFF2EE6C8)}.get(tier, (0xFF1E7E96, 0xFF35C8E6))
    for i in range(fill_w):
        t = i / max(1, bar_w)
        col = lerp(rgba(c_from, fade), rgba(c_to, fade), t)
        d.line([(bar_x + i, bar_y), (bar_x + i, bar_y + bar_h)], fill=col)
    if not charging and fill_w > 0:
        d.rectangle([bar_x + fill_w - S, bar_y, bar_x + fill_w, bar_y + bar_h],
                    fill=rgba(0xFFFFFFFF, fade))
    for th in (33, 66):
        tx = bar_x + int(bar_w * th / 100.0)
        d.rectangle([tx, bar_y - S, tx + S, bar_y + bar_h + S],
                    fill=rgba(0xDDE8FBFF, fade))


W, H = 700, 470
img = Image.new("RGB", (W, H), (24, 34, 40))
d = ImageDraw.Draw(img)
for yy in range(H):  # fake in-game backdrop gradient
    d.line([(0, yy), (W, yy)], fill=lerp((38, 58, 66), (14, 20, 26), yy / H))
d.text((16, 10), "fix151 心意ゲージ HUD（画面左上・3倍表示）",
       font=font, fill=(232, 251, 255))

states = [
    ("戦闘継続中（2分まで蓄積待ち）", 0, 0.5, 0, 1.0),
    ("段階1（33%〜 攻撃力上昇I）", 45, 1.0, 1, 1.0),
    ("段階2（66%〜 ＋速度上昇I）", 80, 1.0, 2, 1.0),
    ("段階3（100% 攻撃力II＋発光・金色脈動）", 100, 1.0, 3, 1.0),
    ("戦闘が途切れてリセット間近（薄くなる）", 80, 1.0, 2, 0.35),
]
yy = 48
for caption, gauge, combat, tier, fade in states:
    draw_gauge(img, 16, yy, gauge, combat, tier, fade)
    d.text((16 + 132 * S + 18, yy + 8), caption, font=font_small,
           fill=(190, 220, 228))
    yy += 30 * S + 14

img.save("preview_fix151_incarnation_hud.png")
print("preview_fix151_incarnation_hud.png")
