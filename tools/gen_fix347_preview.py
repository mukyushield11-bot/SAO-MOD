#!/usr/bin/env python3
"""fix347 preview: お手伝いロボット in 総督府.

Asserts the wiring (ROBOT kind, stroll goal, weapon offers,
placement x3, renderer texture, lang) then draws a schematic:
robot front assembled from the skin, wandering around the
merchant counters, talk -> weapon trade screen.
"""
import hashlib
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"


def read(p):
    return (JAVA / p).read_text()


def check():
    ent = read("entity/GgoMerchantEntity.java")
    assert "WEAPON, AMMO, ITEM, ROBOT" in ent
    assert "WaterAvoidingRandomStrollGoal" in ent
    assert "kind() == Kind.ROBOT && tradingPlayer == null" in ent
    assert "case WEAPON, ROBOT ->" in ent
    place = read("npc/SaoNpcPlacement.java")
    assert "placeGlockenHelperRobots" in place
    assert "for (int i = robots.size(); i < 3; i++)" in place
    assert "robot.restrictTo(center, 28)" in place
    rend = read("client/GgoMerchantRenderer.java")
    assert "ggo_helper_robot.png" in rend
    for lang in ["ja_jp", "en_us"]:
        text = (ROOT / f"src/main/resources/assets/saomod/lang/{lang}.json").read_text()
        assert '"merchant.saomod.robot"' in text
    skin = Image.open(ROOT / "src/main/resources/assets/saomod"
                      / "textures/entity/ggo_helper_robot.png")
    assert skin.size == (64, 64)
    return skin


def font(size):
    for path in ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                 "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]:
        if pathlib.Path(path).exists():
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def jp_font(size):
    import glob
    for pat in ["/usr/share/fonts/**/NotoSansCJK*.ttc",
                "/usr/share/fonts/**/NotoSansJP*.otf",
                "/usr/share/fonts/**/ipag*.ttf"]:
        hits = glob.glob(pat, recursive=True)
        if hits:
            return ImageFont.truetype(hits[0], size)
    return font(size)


def main():
    skin = check()
    W, H = 1100, 640
    im = Image.new("RGB", (W, H), (24, 28, 38))
    d = ImageDraw.Draw(im)
    title, body, small = jp_font(34), jp_font(21), jp_font(17)

    d.text((36, 24), "fix347 総督府のお手伝いロボット", font=title,
           fill=(255, 220, 140))
    d.text((36, 72), "商人の周りを3体が徘徊 / 話しかけると武器購入（武器商人と同じ品揃え）",
           font=body, fill=(220, 228, 238))

    # ---- robot front assembled from skin fronts ----
    # head front (8,8,8,8), torso (20,20,8,12),
    # r arm (44,20,4,12), l arm (36,52,4,12),
    # r leg (4,20,4,12), l leg (20,52,4,12)
    scale = 12
    ox, oy = 100, 140

    def paste(box, dx, dy):
        part = skin.crop(box)
        part = part.resize((part.width * scale, part.height * scale),
                           Image.NEAREST)
        im.paste(part, (ox + dx * scale, oy + dy * scale), part)

    paste((44, 20, 48, 32), 0, 8)      # right arm (viewer left)
    paste((36, 52, 40, 64), 12, 8)     # left arm
    paste((4, 20, 8, 32), 4, 20)       # right leg
    paste((20, 52, 24, 64), 8, 20)     # left leg
    paste((20, 20, 28, 32), 4, 8)      # torso
    paste((8, 8, 16, 16), 4, 0)        # head
    d.rectangle([ox - 18, oy - 18, ox + 16 * scale + 18,
                 oy + 32 * scale + 18], outline=(90, 110, 135), width=2)
    d.text((ox + 8, oy + 32 * scale + 30), "お手伝いロボット（少し小柄）",
           font=small, fill=(190, 205, 220))

    # ---- schematic: counters + wandering robots ----
    sx, sy = 430, 150
    d.rectangle([sx, sy, sx + 620, sy + 300], fill=(38, 46, 62),
                outline=(90, 110, 135), width=2)
    d.text((sx + 18, sy + 12), "総督府 商店エリア", font=body,
           fill=(255, 220, 140))
    # counters
    for i, label in enumerate(["武器商人", "弾薬商人", "アイテム商人"]):
        cx = sx + 30 + i * 200
        d.rectangle([cx, sy + 70, cx + 150, sy + 110],
                    fill=(70, 60, 48), outline=(200, 170, 110), width=2)
        d.text((cx + 28, sy + 80), label, font=small,
               fill=(255, 235, 200))
    # wandering path + robots
    import math
    pts = []
    for t in range(0, 361, 6):
        a = math.radians(t)
        pts.append((sx + 310 + 250 * math.cos(a),
                    sy + 205 + 62 * math.sin(a)))
    d.line(pts + [pts[0]], fill=(46, 196, 182), width=3)
    for t in [20, 150, 280]:
        a = math.radians(t)
        rx, ry = sx + 310 + 250 * math.cos(a), sy + 205 + 62 * math.sin(a)
        d.ellipse([rx - 17, ry - 17, rx + 17, ry + 17],
                  fill=(232, 238, 242), outline=(46, 196, 182), width=3)
        d.rectangle([rx - 10, ry - 6, rx + 10, ry + 4], fill=(28, 36, 46))
        d.ellipse([rx - 7, ry - 3, rx - 3, ry + 1], fill=(120, 240, 255))
        d.ellipse([rx + 3, ry - 3, rx + 7, ry + 1], fill=(120, 240, 255))
    d.text((sx + 18, sy + 262), "徘徊範囲: 商人から28ブロック以内（ホーム制限）",
           font=small, fill=(190, 220, 215))

    # ---- trade mock ----
    tx, ty = 430, 480
    d.rectangle([tx, ty, tx + 620, ty + 120], fill=(240, 240, 240),
                outline=(120, 120, 120), width=2)
    d.text((tx + 18, ty + 12), "右クリックで話しかける → 武器購入画面",
           font=body, fill=(40, 40, 40))
    d.text((tx + 18, ty + 48),
           "銃69種＋ヘカートⅡ / クレジット払い（武器商人と同じ価格）",
           font=small, fill=(70, 70, 70))
    d.text((tx + 18, ty + 78),
           "取引中は立ち止まってこちらを向く / 終わるとまた徘徊",
           font=small, fill=(70, 70, 70))

    d.text((36, H - 34),
           "javac確認は報告参照 / テクスチャ1枚ZIPアップロード必要",
           font=small, fill=(160, 175, 190))

    out = ROOT / "preview_fix347_helper_robot.png"
    im.save(out)
    print(out, hashlib.md5(out.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
