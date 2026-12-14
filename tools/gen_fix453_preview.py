#!/usr/bin/env python3
"""fix453 preview: sword-skill FX as crescent light trails
(SlashFx), no square smoke. Asserts wiring, idempotent."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"

slash = (JAVA / "fx/SlashFx.java").read_text()
ability = (JAVA / "ability/AbilityManager.java").read_text()
saop = (JAVA / "ability/SaopSkills.java").read_text()

# --- wiring asserts ---
for token in ["public static void arc", "public static void thrust",
              "public static void ring", "public static void burst",
              "isSquareSmoke"]:
    assert token in slash, token
assert "ParticleTypes.CLOUD" not in saop
assert "ParticleTypes.EXPLOSION," not in saop
assert "SlashFx.arc" in ability and "SlashFx.thrust" in ability
assert "SlashFx.arc" in saop and "SlashFx.thrust" in saop
assert "SlashFx.burst" in saop  # hammer slam, was EXPLOSION
assert "SlashFx.ring(player.serverLevel()" in ability
# Mate Chopper black aura is weapon identity, kept on purpose.
assert "ParticleTypes.SMOKE" in ability

W, H = 1280, 760
img = Image.new("RGB", (W, H), (16, 20, 34))
d = ImageDraw.Draw(img, "RGBA")
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 26)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 19)
except OSError:
    font = small = ImageFont.load_default()

d.text((36, 24), "fix453  Sword-skill FX: light trails, no square smoke",
       fill=(230, 240, 255), font=font)

SKILL = (77, 204, 255)
DEEP = (26, 102, 242)
CORE = (235, 252, 255)
ENDROD = (255, 240, 190)


def arc(cx, cy, scale, variant, crossed=False, main=SKILL, deep=DEEP):
    # mirror of SlashFx.arc geometry (side=+x, up=-y on screen)
    tilts = {0: ((0.8, 0.6), (0.6, -0.8)), 1: ((-0.8, 0.6), (-0.6, -0.8)),
             2: ((1, 0), (0, -1)), 3: ((0, 1), (1, 0))}
    (ux, uy), (vx, vy) = tilts[variant % 4]
    radius = 1.35 * scale
    steps = max(14, round(22 * scale))
    for i in range(steps + 1):
        t = i / steps
        ang = (t - 0.5) * 2.0
        taper = math.sin(t * math.pi)
        px = cx + (ux * math.sin(ang) * radius
                   + vx * (math.cos(ang) - math.cos(1.0)) * radius * 0.9) * 62
        py = cy + (uy * math.sin(ang) * radius
                   + vy * (math.cos(ang) - math.cos(1.0)) * radius * 0.9) * 62
        for off, col, r in [(-0.17, deep, 7), (0.0, main, 6), (0.13, CORE, 3.5)]:
            if col is CORE and i % 2:
                continue
            ox, oy = vx * off * scale * taper * 62, vy * off * scale * taper * 62
            d.ellipse([px + ox - r, py + oy - r, px + ox + r, py + oy + r],
                      fill=col + (235,))
        if i % 5 == 2:
            d.ellipse([px - 2.5, py - 2.5, px + 2.5, py + 2.5],
                      fill=ENDROD + (255,))
    if crossed:
        arc(cx, cy, scale * 0.92, variant + 1, main=main, deep=deep)


def thrust(x0, y0, x1, y1, thick):
    steps = 42
    dx, dy = x1 - x0, y1 - y0
    length = math.hypot(dx, dy)
    px, py = -dy / length, dx / length
    for i in range(steps + 1):
        t = i / steps
        x, y = x0 + dx * t, y0 + dy * t
        for off, col, r in [(0, SKILL, 5), (thick, SKILL, 4),
                            (-thick, SKILL, 4), (0, CORE, 2.5)]:
            if i % 2 and off != 0:
                continue
            d.ellipse([x + px * off - r, y + py * off - r,
                       x + px * off + r, y + py * off + r], fill=col + (235,))


def ring(cx, cy, radius):
    for i in range(56):
        a = math.pi * 2 * i / 56
        x, y = cx + math.cos(a) * radius, cy + math.sin(a) * radius * 0.36
        d.ellipse([x - 5, y - 5, x + 5, y + 5], fill=SKILL + (235,))
        if i % 2 == 0:
            xi = cx + math.cos(a) * radius * 0.88
            yi = cy + math.sin(a) * radius * 0.88 * 0.36 - 4
            d.ellipse([xi - 3, yi - 3, xi + 3, yi + 3], fill=CORE + (235,))


def burst(cx, cy, scale):
    for i in range(-9, 10):
        f = i / 9
        for sx in (1, -1):
            x, y = cx + sx * f * scale, cy + f * scale * 1.15
            d.ellipse([x - 5, y - 5, x + 5, y + 5], fill=SKILL + (235,))
            if i % 2 == 0:
                d.ellipse([x - 2.5, y - 2.5, x + 2.5, y + 2.5],
                          fill=CORE + (255,))


# panels
panels = [(36, 84, 620, 420), (660, 84, 1244, 420),
          (36, 452, 620, 724), (660, 452, 1244, 724)]
for x0, y0, x1, y1 in panels:
    d.rounded_rectangle([x0, y0, x1, y1], 14, fill=(24, 32, 54, 255),
                        outline=(70, 110, 170, 255), width=2)

arc(210, 270, 1.1, 0)
arc(430, 270, 1.1, 1, crossed=True)
d.text((56, 100), "combo arcs / final crossed", fill=(200, 225, 255),
       font=small)

thrust(720, 330, 1180, 170, 9)
d.text((680, 100), "vorpal thrust line", fill=(200, 225, 255), font=small)

ring(220, 590, 130)
burst(470, 590, 78)
d.text((56, 468), "light ring / cross burst", fill=(200, 225, 255),
       font=small)

arc(830, 600, 1.05, 0, main=(51, 230, 191), deep=(89, 26, 153))
arc(1090, 600, 1.05, 1, crossed=True, main=(89, 26, 153),
    deep=(51, 230, 191))
d.text((680, 468), "starburst weapon colours", fill=(200, 225, 255),
       font=small)

out = ROOT / "preview_fix453_skill_fx.png"
img.save(out)
print("wrote", out)
