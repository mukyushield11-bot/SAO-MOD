#!/usr/bin/env python3
"""fix445 preview: ステイシアの窓を開くとき空中にSを書く演出.

Recomputes the exact Bezier stroke from fx/StaciaGesture.java,
asserts the wiring (packet -> gesture -> delayed open, inventory
tab / SAO menu close their screen first), and renders the stroke
at three progress points over a dark backdrop.
"""
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
# In the repo the script lives in tools/; in the fix445 snapshot
# the same layout is kept, so ROOT is the project root either way.
SRC = ROOT / "src/main/java/com/example/saomod"

gesture = (SRC / "fx/StaciaGesture.java").read_text()
network = (SRC / "network/ModNetwork.java").read_text()
button = (SRC / "client/StaciaInventoryButton.java").read_text()
menu = (SRC / "client/SaoMenuScreen.java").read_text()

# Wiring asserts.
assert "StaciaGesture.begin(player" in network
assert "openStacia(player)" in network
assert "DURATION_TICKS = 16" in gesture
assert "player.swing(InteractionHand.MAIN_HAND, true)" in gesture
assert "containerMenu == player.inventoryMenu" in gesture
assert "setScreen(null)" in button
assert "fix445: close the menu" in menu
# No protocol change: the packet is still payload-free.
assert "public static void encode(OpenStaciaPacket packet, FriendlyByteBuf buf) {}" in network

SEGMENTS = [
    (0.24, 0.42, 0.05, 0.56, -0.28, 0.50, -0.24, 0.25),
    (-0.24, 0.25, -0.20, 0.05, 0.24, 0.02, 0.24, -0.18),
    (0.24, -0.18, 0.24, -0.42, -0.05, -0.56, -0.26, -0.42),
]


def point(t):
    scaled = max(0.0, min(1.0, t)) * len(SEGMENTS)
    seg = min(len(SEGMENTS) - 1, int(scaled))
    u = scaled - seg
    s = SEGMENTS[seg]
    v = 1.0 - u
    x = v**3 * s[0] + 3 * v * v * u * s[2] + 3 * v * u * u * s[4] + u**3 * s[6]
    y = v**3 * s[1] + 3 * v * v * u * s[3] + 3 * v * u * u * s[5] + u**3 * s[7]
    return x, y


# Stroke sanity: starts top-right, ends bottom-left, crosses the
# middle, and stays inside the glyph box.
assert point(0.0) == (0.24, 0.42)
ex, ey = point(1.0)
assert abs(ex + 0.26) < 1e-9 and abs(ey + 0.42) < 1e-9
pts = [point(i / 200) for i in range(201)]
assert max(abs(x) for x, _ in pts) < 0.32
assert max(abs(y) for _, y in pts) < 0.58
assert any(x < -0.2 and y > 0.15 for x, y in pts)   # upper-left curve
assert any(x > 0.2 and y < -0.1 for x, y in pts)    # lower-right curve

W, H = 1080, 560
img = Image.new("RGB", (W, H), (10, 16, 28))
d = ImageDraw.Draw(img, "RGBA")
for yy in range(H):  # vertical gradient backdrop
    f = yy / H
    d.line([(0, yy), (W, yy)],
           fill=(int(10 + 14 * f), int(16 + 22 * f), int(28 + 34 * f)))

try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 21)
except OSError:
    font = small = ImageFont.load_default()

d.text((36, 26), "fix445  Stacia window: S traced in the air",
       font=font, fill=(220, 240, 255))
d.text((36, 68),
       "V key / inventory S tab / SAO menu -> glowing blue S (0.8s) "
       "-> window opens",
       font=small, fill=(160, 195, 225))

panels = [(0.3, "writing..."), (0.65, "writing..."), (1.0, "window opens")]
for i, (progress, label) in enumerate(panels):
    cx = 190 + i * 350
    cy = 320
    scale = 300
    # Chest-height guide + faint player silhouette block.
    d.rounded_rectangle([cx - 130, cy - 190, cx + 130, cy + 190],
                        radius=18, outline=(70, 110, 150, 160), width=2)
    d.ellipse([cx - 34, cy - 150, cx + 34, cy - 82],
              fill=(38, 52, 74, 200))
    d.rounded_rectangle([cx - 52, cy - 78, cx + 52, cy + 150],
                        radius=16, fill=(30, 42, 62, 200))
    # Glow passes, then the bright core, then the writing tip.
    written = [point(t / 200 * progress) for t in range(201)]
    xy = [(cx + x * scale, cy - y * scale) for x, y in written]
    for width, alpha in ((26, 36), (16, 60), (9, 110)):
        d.line(xy, fill=(60, 180, 255, alpha), width=width, joint="curve")
    d.line(xy, fill=(190, 235, 255, 255), width=4, joint="curve")
    tx, ty = xy[-1]
    r = 13 if progress < 1.0 else 8
    d.ellipse([tx - r, ty - r, tx + r, ty + r],
              fill=(150, 220, 255, 120))
    d.ellipse([tx - 5, ty - 5, tx + 5, ty + 5],
              fill=(240, 252, 255, 255))
    if progress >= 1.0:  # completion sparkles
        for k in range(14):
            a = k / 14 * math.tau
            sx, sy = cx + math.cos(a) * 95, cy + math.sin(a) * 150
            d.ellipse([sx - 3, sy - 3, sx + 3, sy + 3],
                      fill=(200, 240, 255, 200))
    d.text((cx - 70, cy + 205), f"{int(progress * 100)}%  {label}",
           font=small, fill=(190, 220, 245))

out = ROOT / "preview_fix445_stacia_s.png"
img.save(out)
print("wrote", out)
