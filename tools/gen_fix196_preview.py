#!/usr/bin/env python3
"""fix196 preview: SAO UI menu - white circle rail, cascade rows,
left profile panel (model + slot ring + grey stats), blue cursor.
Mirrors SaoMenuScreen layout at 2x GUI scale. Idempotent."""
from PIL import Image, ImageDraw, ImageFont
import math
import os

S = 2
W, H = 1280, 720
img = Image.new('RGB', (W, H), (52, 92, 44))
d = ImageDraw.Draw(img, 'RGBA')
# fake world: grass blocks + dark leaves
for y in range(0, H, 32):
    for x in range(0, W, 32):
        c = (58 + (x * 7 + y * 13) % 26, 104 + (x + y) % 30, 46)
        if y < 300:
            c = (30 + (x * 5 + y) % 22, 66 + (x + y * 3) % 26, 30)
        d.rectangle([x, y, x + 31, y + 31], fill=c)
d.rectangle([760, 330, 980, 520], fill=(150, 108, 58))
d.rectangle([760, 330, 980, 360], fill=(178, 132, 72))
d.rectangle([760, 330, 980, 520], outline=(60, 42, 24), width=6)

try:
    F = ImageFont.truetype(
        '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 15 * S // 2 + 7)
    Fs = ImageFont.truetype(
        '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 22)
    Fj = ImageFont.truetype(
        '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc', 22)
except Exception:
    F = Fs = Fj = ImageFont.load_default()

ORANGE = (232, 163, 61)
PAPER = (255, 255, 255)
TEXT = (136, 136, 136)
DISC = (74, 74, 74)

# geometry (GUI px * S), profile open
ICON = 26 * S
GAP = 7 * S
ROW_W, ROW_H = 150 * S, 22 * S
total = ICON + 12 * S + ROW_W + 10 * S + ROW_W
rail_x = (W // S - total // S - 164) // 2 * S + (150 + 14) * S
rail_y = (H // S - (5 * 33 - 7)) // 2 * S
prof_w, prof_h = 150 * S, 320 * S
prof_x = rail_x - (150 + 14) * S
prof_y = (H - prof_h) // 2
white_h = int(prof_h * 0.62)

# profile panel
d.rectangle([prof_x + 4, prof_y + 6, prof_x + prof_w + 4,
             prof_y + prof_h + 6], fill=(0, 0, 0, 80))
d.rectangle([prof_x, prof_y, prof_x + prof_w, prof_y + white_h],
            fill=(255, 255, 255, 247))
d.rectangle([prof_x, prof_y + white_h, prof_x + prof_w,
             prof_y + prof_h], fill=(189, 189, 189, 247))
d.polygon([(prof_x + 16, prof_y + white_h),
           (prof_x + 44, prof_y + white_h),
           (prof_x + 30, prof_y + white_h + 14)], fill=PAPER)
name = 'Mukyu_K'
tw = d.textlength(name, font=Fs)
d.text((prof_x + (prof_w - tw) / 2, prof_y + 14), name,
       font=Fs, fill=TEXT)
cx, cy = prof_x + prof_w // 2, prof_y + 48 + (white_h - 60) // 2
ring_r = 116
for i in range(10):
    a = -math.pi / 2 + math.pi * 2 * i / 10
    sx, sy = cx + ring_r * math.cos(a), cy + ring_r * math.sin(a)
    d.ellipse([sx - 20, sy - 20, sx + 20, sy + 20],
              fill=(142, 142, 142), outline=PAPER, width=2)
# blocky player model
d.rectangle([cx - 26, cy - 96, cx + 26, cy - 44], fill=(222, 184, 150))
d.rectangle([cx - 26, cy - 96, cx + 26, cy - 76], fill=(42, 36, 32))
d.rectangle([cx - 30, cy - 44, cx + 30, cy + 34], fill=(44, 92, 140))
d.rectangle([cx - 52, cy - 44, cx - 30, cy + 26], fill=(44, 92, 140))
d.rectangle([cx + 30, cy - 44, cx + 52, cy + 26], fill=(44, 92, 140))
d.rectangle([cx - 52, cy + 12, cx - 30, cy + 26], fill=(222, 184, 150))
d.rectangle([cx + 30, cy + 12, cx + 52, cy + 26], fill=(222, 184, 150))
d.rectangle([cx - 28, cy + 34, cx - 2, cy + 96], fill=(52, 58, 96))
d.rectangle([cx + 2, cy + 34, cx + 28, cy + 96], fill=(52, 58, 96))
ty = prof_y + white_h + 24
d.text((prof_x + 28, ty), 'Profile', font=Fs, fill=(85, 85, 85))
ty += 40
for line in ['Level: 10', 'Experience: 35%', 'Health: 20.0/20.0',
             'Strength: 1', 'Agility: 1.0', 'Resistance: 0']:
    d.text((prof_x + 28, ty), line, font=Fs, fill=(85, 85, 85))
    ty += 28


def glyph(cx, cy, kind, col):
    if kind == 'person':
        d.ellipse([cx - 8, cy - 16, cx + 8, cy], fill=col)
        d.pieslice([cx - 16, cy - 2, cx + 16, cy + 30], 180, 360,
                   fill=col)
    elif kind == 'social':
        for dx in (-10, 10):
            d.ellipse([cx + dx - 7, cy - 14, cx + dx + 7, cy - 1],
                      fill=col)
            d.pieslice([cx + dx - 13, cy - 2, cx + dx + 13,
                        cy + 26], 180, 360, fill=col)
    elif kind == 'message':
        d.rounded_rectangle([cx - 16, cy - 14, cx + 8, cy + 2], 4,
                            fill=col)
        d.polygon([(cx - 10, cy + 2), (cx - 4, cy + 2),
                   (cx - 12, cy + 12)], fill=col)
        d.rounded_rectangle([cx - 4, cy - 4, cx + 18, cy + 12], 4,
                            fill=col)
    elif kind == 'pin':
        d.ellipse([cx - 11, cy - 18, cx + 11, cy + 4], fill=col)
        d.polygon([(cx - 8, cy), (cx + 8, cy), (cx, cy + 18)],
                   fill=col)
        d.ellipse([cx - 4, cy - 12, cx + 4, cy - 4],
                  fill=(255, 255, 255))
    elif kind == 'gear':
        for i in range(8):
            a = i * math.pi / 4
            d.line([cx + 9 * math.cos(a), cy + 9 * math.sin(a),
                    cx + 17 * math.cos(a), cy + 17 * math.sin(a)],
                   fill=col, width=6)
        d.ellipse([cx - 12, cy - 12, cx + 12, cy + 12], fill=col)
        d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5],
                  fill=(255, 255, 255))
    elif kind == 'bag':
        d.rounded_rectangle([cx - 12, cy - 6, cx + 12, cy + 14], 4,
                            fill=col)
        d.arc([cx - 7, cy - 15, cx + 7, cy + 3], 180, 360,
              fill=col, width=4)
    elif kind == 'star':
        pts = []
        for i in range(10):
            r = 16 if i % 2 == 0 else 7
            a = -math.pi / 2 + i * math.pi / 5
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
        d.polygon(pts, fill=col)


# rail
kinds = ['person', 'social', 'message', 'pin', 'gear']
for i, kind in enumerate(kinds):
    cy = rail_y + i * (ICON + GAP) + ICON // 2
    cx = rail_x + ICON // 2
    active = i == 0
    d.ellipse([cx - ICON // 2 + 2, cy - ICON // 2 + 4,
               cx + ICON // 2 + 2, cy + ICON // 2 + 4],
              fill=(0, 0, 0, 70))
    d.ellipse([cx - ICON // 2, cy - ICON // 2,
               cx + ICON // 2, cy + ICON // 2],
              fill=ORANGE if active else (255, 255, 255, 240),
              outline=(255, 255, 255) if active else DISC, width=2)
    glyph(cx, cy, kind, (255, 255, 255) if active else DISC)

# cascade: Equipment / Items (hover) / Skills
rows = [('Equipment', 'person'), ('Items', 'bag'),
        ('Skills', 'person')]
row_x = rail_x + ICON + 12 * S
top = rail_y + ICON // 2 - (3 * (ROW_H + 2) - 2) // 2
for r, (label, kind) in enumerate(rows):
    y = top + r * (ROW_H + 2)
    active = r == 1
    if r == 1:
        d.polygon([(row_x - 12, y + ROW_H // 2),
                   (row_x, y + ROW_H // 2 - 12),
                   (row_x, y + ROW_H // 2 + 12)],
                  fill=ORANGE if active else PAPER)
    d.rectangle([row_x + 2, y + 4, row_x + ROW_W + 2, y + ROW_H + 4],
                fill=(0, 0, 0, 60))
    d.rectangle([row_x, y, row_x + ROW_W, y + ROW_H],
                fill=ORANGE if active else (255, 255, 255, 242))
    d.ellipse([row_x + 10, y + 6, row_x + 42, y + ROW_H - 6],
              fill=DISC)
    glyph(row_x + 26, y + ROW_H // 2, kind, (255, 255, 255))
    d.text((row_x + 54, y + 12), label, font=F,
           fill=(255, 255, 255) if active else TEXT)

# second cascade from Items
child_x = row_x + ROW_W + 10 * S
child_top = top + (ROW_H + 2)
for r, label in enumerate(['ステイシアの窓', 'GGOカスタマイズ']):
    y = child_top + r * (ROW_H + 2)
    d.rectangle([child_x + 2, y + 4, child_x + ROW_W + 2,
                 y + ROW_H + 4], fill=(0, 0, 0, 60))
    d.rectangle([child_x, y, child_x + ROW_W, y + ROW_H],
                fill=(255, 255, 255, 242))
    d.ellipse([child_x + 10, y + 6, child_x + 42, y + ROW_H - 6],
              fill=DISC)
    glyph(child_x + 26, y + ROW_H // 2, 'bag', (255, 255, 255))
    d.text((child_x + 54, y + 12), label, font=Fj, fill=TEXT)

# blue ring cursor over Items row
mx, my = row_x + 190, top + ROW_H + 24
d.ellipse([mx - 13, my - 13, mx + 13, my + 13],
          outline=(30, 127, 224), width=5)
d.ellipse([mx - 3, my - 3, mx + 3, my + 3], fill=(30, 127, 224))

out = os.path.expanduser(
    '~/workspace/minecraft-mod/preview_fix196_sao_menu.png')
img.save(out)
print(out)
