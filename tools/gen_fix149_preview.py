from PIL import Image, ImageDraw
import math, random
W, H = 1280, 860
img = Image.new("RGB", (W, H), (26, 30, 26))
d = ImageDraw.Draw(img, "RGBA")
random.seed(149)
# stone-tile ground, perspective-ish top-down
for gy in range(18):
    for gx in range(30):
        x, y = gx * 44 - 20, gy * 48 - 10
        c = random.choice([(112, 96, 78), (124, 106, 84), (102, 88, 72), (132, 114, 90)])
        d.rectangle([x, y, x + 43, y + 47], fill=c, outline=(70, 60, 48))
cx, cy, rx, ry = 640, 445, 560, 360
blue, bright, white = (50, 186, 255), (170, 230, 255), (244, 251, 255)
# translucent fill, brighter at rim
for s in [1.0, .92, .8, .65, .48, .3]:
    d.ellipse([cx - rx * s, cy - ry * s, cx + rx * s, cy + ry * s],
              fill=(20, 160, 190, 34))
def ring(s, w, col, a, cx0=cx, cy0=cy, rx0=rx, ry0=ry):
    d.ellipse([cx0 - rx0 * s, cy0 - ry0 * s, cx0 + rx0 * s, cy0 + ry0 * s],
              outline=col + (a,), width=w)
def arc(s, w, col, a, a0, a1):
    d.arc([cx - rx * s, cy - ry * s, cx + rx * s, cy + ry * s],
          math.degrees(a0), math.degrees(a1), fill=col + (a,), width=w)
# big circle: white double rim + concentric / dashed rotating rings
ring(.995, 9, white, 245); ring(.955, 4, bright, 190); ring(.93, 3, blue, 160)
ring(.86, 3, bright, 150)
for i in range(9):
    arc(.78, 5, bright, 200, i * 2 * math.pi / 9 + .4, i * 2 * math.pi / 9 + .4 + 2 * math.pi / 9 * .62)
ring(.68, 3, blue, 130)
for i in range(7):
    arc(.58, 5, bright, 190, -i * 2 * math.pi / 7, -i * 2 * math.pi / 7 + 2 * math.pi / 7 * .5)
ring(.44, 3, blue, 120)
for i in range(5):
    arc(.30, 4, bright, 170, i * 2 * math.pi / 5 + 1, i * 2 * math.pi / 5 + 1 + 2 * math.pi / 5 * .55)
arc(.975, 7, white, 245, .3, .3 + math.pi * .85)
arc(.73, 5, white, 210, 2.6, 2.6 + math.pi * .6)
# radial ticks / data dashes inside rim
for i in range(72):
    a = i * math.pi / 36
    if i % 2 == 0:
        r0 = .885 if i % 6 == 0 else .905
        d.line([cx + rx * r0 * math.cos(a), cy + ry * r0 * math.sin(a),
                cx + rx * .94 * math.cos(a), cy + ry * .94 * math.sin(a)],
               fill=bright + (190,), width=3)
    else:
        d.line([cx + rx * .915 * math.cos(a), cy + ry * .915 * math.sin(a),
                cx + rx * .915 * math.cos(a + .03), cy + ry * .915 * math.sin(a + .03)],
               fill=blue + (180,), width=5)
def data_row(x, y, length, n, col=bright, a=190):
    step = length / n
    for i in range(n):
        dash = step * (.35 + .55 * abs(math.sin(i * 2.399 + x * .01 + y * .02)))
        d.line([x + i * step, y, x + i * step + dash, y], fill=col + (a,), width=4)
def sub_window(fx, fy, fr):
    x, y, r_x, r_y = cx + rx * fx, cy + ry * fy, rx * fr, ry * fr
    ring(1, 5, white, 235, x, y, r_x, r_y)
    ring(.82, 3, blue, 150, x, y, r_x, r_y)
    d.arc([x - r_x * .62, y - r_y * .62, x + r_x * .62, y + r_y * .62],
          20, 150, fill=white + (220,), width=5)
    for i in range(12):
        a = i * math.pi / 6 + .5
        d.line([x + r_x * .88 * math.cos(a), y + r_y * .88 * math.sin(a),
                x + r_x * .98 * math.cos(a), y + r_y * .98 * math.sin(a)],
               fill=bright + (190,), width=3)
    data_row(x - r_x * .45, y + r_y * .28, r_x * .9, 5)
sub_window(.34, -.52, .235)
sub_window(.66, .62, .27)
sub_window(-.88, -.05, .20)
sub_window(-.52, .55, .155)
# circuit blocks on right rim
for i in range(7):
    a = -.95 + i * .32
    rr = .90 + (i % 2) * .055
    x, y = cx + rx * rr * math.cos(a), cy + ry * rr * math.sin(a)
    d.rectangle([x - 24, y - 13, x + 24, y + 13],
                outline=(bright if i % 2 == 0 else blue) + (200,), width=3)
    if i % 2 == 0:
        data_row(x - 18, y + 20, 36, 3, a=170)
# waveform left
wx, wy, wlen = cx - rx * .82, cy - ry * .10, rx * .42
pts = []
for i in range(29):
    t = i / 28
    pts.append((wx + wlen * t,
                wy + math.sin(t * 22) * 16 * (.35 + .65 * math.sin(t * math.pi))
                * (1.7 if i % 5 == 0 else 1)))
d.line(pts, fill=white + (215,), width=3)
data_row(wx, wy - 30, wlen, 9, a=170)
# cube glyph lower-left
gx, gy, gr = cx - rx * .38, cy + ry * .34, 44
hexpts = [(gx + gr * math.cos(i * math.pi / 3 + math.pi / 6),
           gy + gr * .72 * math.sin(i * math.pi / 3 + math.pi / 6)) for i in range(6)]
d.line(hexpts + [hexpts[0]], fill=white + (215,), width=4)
for i in (0, 2, 4):
    d.line([(gx, gy), hexpts[i]], fill=bright + (190,), width=3)
# scattered data rows
data_row(cx - rx * .18, cy - ry * .82, rx * .36, 8, a=165)
data_row(cx + rx * .08, cy + ry * .84, rx * .30, 7, a=165)
data_row(cx - rx * .72, cy + ry * .78, rx * .26, 6, blue, 180)
data_row(cx + rx * .30, cy - ry * .16, rx * .22, 5, blue, 155)
# user marker + centre ring
ring(.055, 4, white, 200)
d.ellipse([cx - 9, cy - 9, cx + 9, cy + 9], fill=(255, 255, 255, 255))
d.text((28, 24), "fix149: big circle + small sub-windows, rotating rings, data rows (radius 30m, blue rose)",
       fill=(255, 255, 255))
img.save("/home/hatch/workspace/minecraft-mod/preview_fix149_system_field.png")
print("saved")
