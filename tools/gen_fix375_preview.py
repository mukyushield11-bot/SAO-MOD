#!/usr/bin/env python3
"""fix375プレビュー: SAコア暴走チートコード演出（模式図）。

左上エラーウィンドウ＋インベントリ内のグリッチスロット＋
16フレームのアニメーション一覧。配線assert付き、冪等。
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "preview_fix375_sa_core_runaway.png"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item/sa_core.png"
JAVA = ROOT / ("src/main/java/com/example/saomod/client/"
               "InventoryGlow.java")

JP = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
MONO = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"


def font(path, size):
    return ImageFont.truetype(path, size)


def main():
    # ---- 配線assert ----
    strip = Image.open(TEX).convert("RGBA")
    assert strip.size == (64, 1024), strip.size
    mcmeta = json.loads(Path(str(TEX) + ".mcmeta").read_text())
    assert mcmeta["animation"]["frametime"] == 2
    src = JAVA.read_text()
    for needle in ("drawSaCoreErrorWindows", "drawSaCoreSlotGlitch",
                   "drawSaCoreHudTag", "SYSTEM ERROR",
                   "CHEAT CODE: ACTIVE", "RUNAWAY RISK",
                   "CORE UNSTABLE", "isSaCore"):
        assert needle in src, needle
    frames = [strip.crop((0, 64 * i, 64, 64 * i + 64))
              for i in range(16)]
    # フレームが実際に動いている（全同一でない）
    assert len({f.tobytes() for f in frames}) >= 12

    W, H = 980, 640
    im = Image.new("RGBA", (W, H), (18, 22, 30, 255))
    d = ImageDraw.Draw(im)
    d.text((24, 16), "fix375 SAコア暴走チートコード演出",
           font=font(JP, 30), fill=(235, 245, 255))
    d.text((24, 56), "インベントリで動く／左上にシステムエラー／"
           "ホットバー所持でエラータグ（模式図）",
           font=font(JP, 19), fill=(160, 190, 210))

    # ---- インベントリ画面モック ----
    gx, gy, gw, gh = 330, 120, 560, 330
    d.rounded_rectangle([gx, gy, gx + gw, gy + gh], 10,
                        fill=(198, 198, 198), outline=(70, 70, 70),
                        width=3)
    d.text((gx + 18, gy + 12), "インベントリ",
           font=font(JP, 20), fill=(60, 60, 60))
    # スロット格子
    core_slot = None
    for row in range(3):
        for col in range(9):
            sx = gx + 34 + col * 56
            sy = gy + 58 + row * 56
            d.rectangle([sx, sy, sx + 48, sy + 48],
                        fill=(139, 139, 139), outline=(90, 90, 90),
                        width=2)
            d.rectangle([sx + 3, sy + 3, sx + 45, sy + 45],
                        fill=(160, 160, 160))
            if (row, col) == (1, 4):
                core_slot = (sx, sy)
    for col in range(9):               # ホットバー行
        sx = gx + 34 + col * 56
        sy = gy + 244
        d.rectangle([sx, sy, sx + 48, sy + 48], fill=(139, 139, 139),
                    outline=(90, 90, 90), width=2)
        d.rectangle([sx + 3, sy + 3, sx + 45, sy + 45],
                    fill=(160, 160, 160))
    # SAコア（グリッチフレーム）＋RGBゴースト＋角括弧
    sx, sy = core_slot
    icon = frames[11].resize((44, 44), Image.NEAREST)
    ghost_r = icon.copy()
    ghost_r.putalpha(ghost_r.split()[3].point(lambda v: v // 2))
    im.alpha_composite(ghost_r, (sx + 6, sy + 2))
    im.alpha_composite(icon, (sx + 2, sy + 2))
    d = ImageDraw.Draw(im)
    for (cx, cy, dx, dy, col) in [
            (sx - 4, sy - 4, 1, 1, (53, 200, 255)),
            (sx + 52, sy - 4, -1, 1, (255, 51, 85)),
            (sx - 4, sy + 52, 1, -1, (53, 200, 255)),
            (sx + 52, sy + 52, -1, -1, (255, 51, 85))]:
        d.line([cx, cy, cx + dx * 14, cy], fill=col, width=3)
        d.line([cx, cy, cx, cy + dy * 14], fill=col, width=3)
    d.line([sx - 4, sy + 26, sx + 52, sy + 26],
           fill=(255, 51, 85), width=2)
    d.text((sx - 10, sy + 58), "SAコア", font=font(JP, 17),
           fill=(40, 40, 40))

    # ---- 左上エラーウィンドウ ----
    def window(x, y, w, h, border, header, lines, header_col):
        d.rectangle([x, y, x + w, y + h], fill=(10, 20, 32, 235),
                    outline=border, width=2)
        d.rectangle([x + 2, y + 2, x + w - 2, y + 30],
                    fill=(90, 14, 34))
        d.text((x + 10, y + 6), header, font=font(MONO, 19),
               fill=header_col)
        for i, (s, col) in enumerate(lines):
            d.text((x + 10, y + 40 + i * 24), s,
                   font=font(MONO, 17), fill=col)

    window(24, 110, 300, 196, (255, 51, 85), "! SYSTEM ERROR  0x3F9A",
           [("> SA_CORE // OVERRIDE", (232, 251, 255)),
            ("> CHEAT CODE: ACTIVE", (155, 232, 255)),
            ("> LIMITER ....... FAIL", (95, 150, 172)),
            ("RUNAWAY RISK 98.7%", (255, 85, 119))],
           (255, 85, 119))
    # グリッチバー
    bx, by, bw = 34, 278, 280
    d.rectangle([bx, by, bx + bw, by + 14], fill=(18, 34, 46))
    for i in range(0, int(bw * 0.987), 12):
        col = (53, 200, 255) if (i // 12) % 9 == 0 else (255, 51, 85)
        d.rectangle([bx + i, by + 2, bx + i + 8, by + 12], fill=col)
    window(52, 322, 252, 104, (255, 201, 77), "! WARNING",
           [("CORE UNSTABLE", (232, 251, 255)),
            ("DO NOT REMOVE", (155, 232, 255))],
           (255, 201, 77))
    d.text((24, 440), "左上：エラーウィンドウ（点滅・震え・"
           "コード行スクロール）", font=font(JP, 17),
           fill=(170, 205, 225))

    # ---- 16フレーム一覧 ----
    d.text((24, 486), "アニメーション16フレーム（frametime 2、"
           "浮遊・脈動・グリッチ・走査線）",
           font=font(JP, 19), fill=(235, 245, 255))
    for i, f in enumerate(frames):
        x = 24 + i * 58
        d.rectangle([x, 522, x + 52, 574], fill=(40, 48, 60),
                    outline=(255, 51, 85) if i in (3, 7, 11, 14)
                    else (80, 100, 120), width=2)
        im.alpha_composite(f.resize((48, 48), Image.NEAREST),
                           (x + 2, 524))
    d.text((24, 590), "赤枠＝グリッチフレーム（スライスずれ・"
           "RGB分離・警告色）／ホットバーでは上部に小エラータグ",
           font=font(JP, 17), fill=(170, 205, 225))

    im.convert("RGB").save(OUT, optimize=True)
    print("wrote", OUT.name)


if __name__ == "__main__":
    main()
