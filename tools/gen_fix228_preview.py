#!/usr/bin/env python3
"""fix228 preview: render the three FieldMobs rigs (front 3/4 view,
painter-sorted quads with vertex colours) + spawn rules summary.
Idempotent: same inputs -> same PNG."""
import struct
from PIL import Image, ImageDraw, ImageFont

ROOT = "src/main/resources/assets/saomod/rig"
MOBS = [
    ("kobold_warrior", "コボルト・ウォーリア", "ボス部屋のみ（イルファングの横）", "HP45 / 攻撃7"),
    ("dire_wolf", "ダイアウルフ", "1層 森・平原／迷宮", "HP30 / 攻撃6・飛びかかり・群れ"),
    ("aqua_slime", "アクアスライム", "1層 平原（水辺寄り）／迷宮", "HP24 / 攻撃4・跳ね移動"),
]


def load_rig(name):
    d = open(f"{ROOT}/{name}.rig", "rb").read()
    scale, n = struct.unpack(">fi", d[:8])
    off = 8
    quads = []
    for _ in range(n):
        cnt = struct.unpack(">i", d[off + 28:off + 32])[0]
        off += 32
        for _ in range(cnt):
            ink = struct.unpack(">I", d[off:off + 4])[0]
            pts = struct.unpack(">15f", d[off + 4:off + 64])
            off += 64
            verts = [(pts[3 + j * 3], pts[4 + j * 3], pts[5 + j * 3])
                     for j in range(4)]
            quads.append((ink, pts[0], pts[1], pts[2], verts))
    assert off == len(d), name
    return scale, quads


def render(draw, name, cx, ground_y, px_per_block):
    scale, quads = load_rig(name)
    # 3/4 view: yaw -30deg (front is +Z in rig space), slight top-down.
    import math
    yaw = math.radians(-32)
    pitch = math.radians(14)
    projected = []
    for ink, nx, ny, nz, verts in quads:
        pts = []
        depth = 0.0
        for x, y, z in verts:
            x, y, z = x * scale, y * scale, z * scale
            rx = x * math.cos(yaw) + z * math.sin(yaw)
            rz = -x * math.sin(yaw) + z * math.cos(yaw)
            ry = y * math.cos(pitch) - rz * math.sin(pitch)
            depth += rz
            pts.append((cx + rx * px_per_block,
                        ground_y - ry * px_per_block))
        # directional shading like FieldMobRenderer
        if (ink >> 24) == 1:
            f = 1.0
        else:
            dot = max(0.0, nx * -0.35 + ny * 0.82 + nz * 0.45)
            f = 0.55 + 0.55 * dot
        col = tuple(min(255, int(((ink >> s) & 255) * f))
                    for s in (16, 8, 0))
        projected.append((depth, pts, col))
    for _, pts, col in sorted(projected, key=lambda q: q[0]):
        draw.polygon(pts, fill=col)


def font(size):
    for path in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
                 "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
                 "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc",
                 "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            continue
    return ImageFont.load_default()


def main():
    W, H = 1200, 620
    img = Image.new("RGB", (W, H), (24, 28, 38))
    draw = ImageDraw.Draw(img)
    # twilight gradient band + ground
    for y in range(430):
        t = y / 430
        draw.line([(0, y), (W, y)],
                  fill=(int(38 + 60 * t), int(34 + 30 * t),
                        int(58 - 10 * t)))
    draw.rectangle([0, 430, W, H], fill=(46, 64, 44))
    draw.line([(0, 430), (W, 430)], fill=(90, 120, 80), width=2)
    title_f, name_f, sub_f = font(34), font(26), font(19)
    draw.text((36, 26), "fix228  1層 敵MOB追加", font=title_f,
              fill=(255, 230, 180))
    draw.text((36, 72), "町村・転移門の安全圏には湧かない / コボルトはフィールドに出ない",
              font=sub_f, fill=(210, 220, 235))
    for i, (rig, label, where, stats) in enumerate(MOBS):
        cx = 210 + i * 390
        # shadow ellipse
        draw.ellipse([cx - 95, 418, cx + 95, 446], fill=(30, 44, 30))
        render(draw, rig, cx, 432, 128)
        draw.text((cx, 462), label, font=name_f, fill=(255, 255, 255),
                  anchor="ma")
        draw.text((cx, 500), where, font=sub_f, fill=(255, 214, 150),
                  anchor="ma")
        draw.text((cx, 530), stats, font=sub_f, fill=(200, 212, 228),
                  anchor="ma")
    img.save("preview_fix228_field_mobs.png")
    print("preview_fix228_field_mobs.png")


if __name__ == "__main__":
    main()
