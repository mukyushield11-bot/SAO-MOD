#!/usr/bin/env python3
"""fix457 preview: roll 14 -> 20 ticks, longer travel,
matching Arc Strike 1.6.52's slower flip. Asserts wiring in
RollManager.java / RollClient.java, idempotent."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
mgr = (ROOT / "src/main/java/com/example/saomod/ability/"
       "RollManager.java").read_text()
client = (ROOT / "src/main/java/com/example/saomod/client/"
          "RollClient.java").read_text()

# --- wiring asserts ---
for token in [
    "public static final int DURATION_TICKS = 20;",
    "public static final int IFRAME_TICKS = 18;",
    "public static final int COOLDOWN_TICKS = 26;",
    "public static final double START_SPEED = 0.72;",
    "public static final double END_SPEED = 0.42;",
    "public static final double STEER_RAD_PER_TICK = 0.09;",
    # server broadcast carries the (new) duration to trackers
    "new ModNetwork.StarburstSpinPacket(player.getId(),\n"
    "                        DURATION_TICKS, true)",
]:
    assert token in mgr, token
# client derives everything from the same constants
for token in [
    "RollManager.DURATION_TICKS",
    "RollManager.COOLDOWN_TICKS",
    "RollManager.START_SPEED",
    "RollManager.speedAt(now - rollStartTick)",
    "RollManager.STEER_RAD_PER_TICK",
]:
    assert token in client, token
assert "DURATION_TICKS = 14" not in mgr

# --- numbers (mirror of RollManager.speedAt) ---
def travel(ticks, start, end):
    total = 0.0
    for elapsed in range(ticks):
        t = elapsed / ticks
        eased = 1.0 - (1.0 - t) * (1.0 - t)
        total += start + (end - start) * eased
    return total

old = travel(14, 0.66, 0.36)
new = travel(20, 0.72, 0.42)
print(f"travel old 14t: {old:.2f} blocks")
print(f"travel new 20t: {new:.2f} blocks (+{(new/old-1)*100:.0f}%)")
assert 6.4 < old < 6.8
assert 10.3 < new < 10.8
# total steering curve stays about a right angle
assert abs(math.degrees(0.09 * 20) - 103) < 1
# cooldown gap after roll end preserved (6 ticks)
assert 26 - 20 == 20 - 14

W, H = 1280, 620
img = Image.new("RGB", (W, H), (14, 18, 30))
d = ImageDraw.Draw(img, "RGBA")
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 25)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 18)
except OSError:
    font = small = ImageFont.load_default()

d.text((36, 22), "fix457  Roll: 14t -> 20t (Arc 1.6.52), "
       "travel ~6.6 -> ~10.6 blocks",
       fill=(230, 240, 255), font=font)

# ground line + distance markers every 2 blocks
gx0, gy, scale = 80, 470, 100.0  # px per block
d.line([gx0, gy, gx0 + 11 * scale, gy], fill=(90, 105, 130), width=3)
for b in range(0, 12, 2):
    x = gx0 + b * scale
    d.line([x, gy, x, gy + 12], fill=(90, 105, 130), width=2)
    d.text((x - 8, gy + 18), f"{b}", fill=(150, 160, 175), font=small)
d.text((gx0 + 11 * scale - 60, gy + 18), "blocks",
       fill=(150, 160, 175), font=small)

def flip_arc(ticks, start, end, y_base, color, label):
    """Body centre along the roll: x from speed profile,
    y a single somersault hop; tick marks show rotation."""
    pts = []
    x = 0.0
    for elapsed in range(ticks + 1):
        t = elapsed / ticks
        y = y_base - 90 * math.sin(t * math.pi)
        pts.append((gx0 + x * scale, y, t))
        if elapsed < ticks:
            eased = 1.0 - (1.0 - t) * (1.0 - t)
            x += start + (end - start) * eased
    for i in range(len(pts) - 1):
        d.line([pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1]],
               fill=color, width=3)
    for px, py, t in pts[::2]:
        # body orientation: one full flip over the roll
        ang = t * 2 * math.pi
        hx, hy = px + 16 * math.sin(ang), py - 16 * math.cos(ang)
        d.ellipse([px - 5, py - 5, px + 5, py + 5], fill=color)
        d.line([px, py, hx, hy], fill=color, width=3)
        d.ellipse([hx - 4, hy - 4, hx + 4, hy + 4],
                  fill=(235, 240, 250))
    end_x = gx0 + x * scale
    d.line([end_x, y_base - 120, end_x, gy],
           fill=color + (120,), width=2)
    d.text((gx0, y_base - 150), label, fill=color, font=small)
    return x

flip_arc(14, 0.66, 0.36, 300, (150, 160, 175),
         "before: 14t, speed 0.66 -> 0.36, ~6.6 blocks, "
         "i-frame 12t, CD 20t")
flip_arc(20, 0.72, 0.42, 470, (64, 224, 208),
         "after: 20t, speed 0.72 -> 0.42, ~10.6 blocks, "
         "i-frame 18t, CD 26t (6t gap kept), steer 0.09 rad/t")

out = ROOT / "preview_fix457_roll.png"
img.save(out)
print(out)
