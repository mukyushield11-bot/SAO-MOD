# fix251 preview: Aincrad terrain themes per 10-floor band.
# Reads BAND_NAMES from Aincrad.java and asserts the assignment
# order, then draws each band as a top-down island mock with its
# palette, field terrain and two field-quadrant landmarks.
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
src = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
m = re.search(r"BAND_NAMES = \{(.*?)\};", src, re.S)
assert m, "BAND_NAMES missing"
names = re.findall(r'"([^"]+)"', m.group(1))
expected = ["草原・森林", "岩山・牧草地", "巨大樹林", "水路・湖", "古代遺跡",
            "迷宮", "竹林・和風集落", "湿地・毒沼", "荒野・峡谷", "火山・竜の巣"]
assert names == expected, names
for token in ["buildBandThemeLandmarks", "bandFieldCell", "buildTorii",
              "buildVolcano", "buildDragonNest", "buildPoisonSwamp"]:
    assert token in src, token

# band: (ground, accent, landmark A, landmark B, field note)
BANDS = [
    ((0x6E, 0x9E, 0x52), (0x3E, 0x6E, 0x34), "市場・黒鉄宮", "森と草原", "1-10層は既存の作り込み維持"),
    ((0x7FA85C), (0x8A, 0x8A, 0x8A), "岩山ピーク", "牧場", "岩塊＋牧草・牛"),
    ((0x4E, 0x7A, 0x3E), (0x2E, 0x4E, 0x26), "巨大樹", "キノコの輪", "苔・シダ・太い幹"),
    ((0x6E, 0x9E, 0x52), (0x3E, 0x7E, 0xC8), "湖", "滝", "池・砂浜・水路"),
    ((0x8A, 0x8A, 0x82), (0x5E, 0x7A, 0x4E), "古代神殿", "壊れた巨像", "苔石レンガの瓦礫"),
    ((0x7A, 0x7A, 0x7A), (0x4A, 0x4A, 0x52), "屋外迷路", "見張り塔", "壁グリッド・大規模ダンジョン"),
    ((0x6E, 0x9E, 0x52), (0xC8, 0x3A, 0x2E), "鳥居＋竹林", "和風家屋", "竹・石灯籠・桜の花びら"),
    ((0x5E, 0x7A, 0x46), (0x7E, 0xC8, 0x4E), "毒沼＋マングローブ", "高床小屋", "スライム毒池・泥・キノコ"),
    ((0xC8, 0x7A, 0x4E), (0x9E, 0x4E, 0x2E), "メサ", "巨獣の化石", "テラコッタ地層・枯れ木"),
    ((0x3A, 0x3A, 0x40), (0xE8, 0x5A, 0x1E), "火山", "竜の巣（竜の卵）", "溶岩池・玄武岩"),
]
# fix hex typo guard
BANDS[1] = ((0x7F, 0xA8, 0x5C),) + BANDS[1][1:]

W, H = 1440, 980
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 21)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 15)

d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "アインクラッド地形テーマ 10層ごと（fix251）", font=font, fill="white")
d.text((W - 520, 20), "未訪問の層から反映・既存の層は再生成しない", font=small,
       fill=(0xB8, 0xDC, 0xF2))

cols, rows = 5, 2
pw, ph = (W - 48) // cols, 400
for i, (name, band) in enumerate(zip(names, BANDS)):
    ground, accent, la, lb, note = band
    x0 = 24 + (i % cols) * pw
    y0 = 84 + (i // cols) * (ph + 16)
    d.rectangle([x0, y0, x0 + pw - 12, y0 + ph], fill=(255, 255, 255, 235),
                outline=(0x22, 0x22, 0x22), width=2)
    d.text((x0 + 14, y0 + 10), f"{i * 10 + 1}〜{i * 10 + 10}層", font=small,
           fill=(0x66, 0x66, 0x66))
    d.text((x0 + 14, y0 + 34), name, font=mid, fill=(0x14, 0x2A, 0x3A))
    # island mock: disc, cross walls, town centre, landmarks
    cx, cy, r = x0 + (pw - 12) // 2, y0 + 205, 108
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=ground,
              outline=(0x33, 0x33, 0x33), width=3)
    for k in range(60):  # terrain speckle
        import math, random
        rng = random.Random(i * 100 + k)
        a, rr = rng.uniform(0, 6.28), rng.uniform(20, r - 8)
        px, py = cx + rr * math.cos(a), cy + rr * math.sin(a)
        d.ellipse([px - 5, py - 3, px + 5, py + 3], fill=accent + (150,))
    d.line([cx - r, cy, cx + r, cy], fill=(0x55, 0x55, 0x55), width=3)
    d.line([cx, cy - r, cx, cy + r], fill=(0x55, 0x55, 0x55), width=3)
    d.ellipse([cx - 26, cy - 26, cx + 26, cy + 26], fill=(0xE8, 0xE2, 0xD2),
              outline=(0x88, 0x88, 0x88), width=2)
    d.text((cx - 18, cy - 10), "町・門", font=tiny, fill=(0x44, 0x44, 0x44))
    for (lx, ly) in [(cx - 62, cy - 58), (cx + 62, cy + 58)]:
        d.ellipse([lx - 13, ly - 13, lx + 13, ly + 13], fill=accent,
                  outline="white", width=2)
        d.text((lx - 6, ly - 9), "★", font=small, fill="white")
    d.text((x0 + 14, y0 + ph - 78), f"★ {la}／{lb}", font=small,
           fill=(0x14, 0x2A, 0x3A))
    d.text((x0 + 14, y0 + ph - 50), note, font=tiny, fill=(0x55, 0x55, 0x55))
    d.text((x0 + 14, y0 + ph - 28), "町村=圏内・迷宮区画は従来通り",
           font=tiny, fill=(0x88, 0x88, 0x88))

img.save(ROOT / "preview_fix251_aincrad_themes.png")
print("ok", names)
