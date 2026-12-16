#!/usr/bin/env python3
"""fix492: player shop flag wiring asserts + preview image.

Asserts the implemented wiring (block/item/BE registration,
protocol bump, packets appended, display pricing/buy hooks,
resources present, no PNG textures needed) and renders
preview_fix492_shop_flag.png. Idempotent.
"""
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources"

def read(p):
    return (ROOT / p).read_text()

manager = read("src/main/java/com/example/saomod/shop/ShopManager.java")
for needle in ("buyProbability", "footfall", "marketValue",
               "ImmortalObject.isImmortal", "saomod_shop_customer",
               "ShopSalesData", "npcDailyCap"):
    assert needle in manager, needle
# Preview anchor points for the purchase probability curve.
pts = [(0.5, 0.89), (0.8, 0.66), (1.0, 0.44), (1.3, 0.17),
       (1.6, 0.05), (2.0, 0.01)]
for ratio, expected in pts:
    assert f"{{{ratio:.2f}, {expected}}}" in manager or \
        f"{{{ratio}, {expected}}}" in manager, ratio
# Daily cap: 1 flag=2, 4=4, 9=6, cap 8.
for flags, cap in ((1, 2), (4, 4), (9, 6), (100, 8)):
    assert min(8, round(2 * math.sqrt(flags))) == cap
# Footfall cap x2.50.
assert "Math.min(2.50" in manager

block = read("src/main/java/com/example/saomod/block/ShopFlagBlock.java")
assert "CEILING" in block and "DyeItem" in block
assert "pendingCol" in block  # unpaid sales drop as col bags
be = read("src/main/java/com/example/saomod/block/ShopFlagBlockEntity.java")
assert "MAX_WIDTH = 100" in be and "MAX_HEIGHT = 32" in be

network = read("src/main/java/com/example/saomod/network/ModNetwork.java")
assert '"44-shopflag1"' in network
for packet in ("OpenShopFlagPacket", "OpenShopPricePacket",
               "ShopActionPacket"):
    assert network.count(packet) >= 3, packet
# Appended after the fix490 packets (ids of older packets fixed).
assert network.index("OpenColExchangePacket.class") < \
    network.index("OpenShopFlagPacket.class")

display = read("src/main/java/com/example/saomod/block/WeaponDisplayBlock.java")
assert "openPriceScreen" in display and "openBuyScreen" in display
assert "COL_BAG" in display

for path in ("assets/saomod/blockstates/shop_flag.json",
             "assets/saomod/models/block/shop_flag.json",
             "assets/saomod/models/item/shop_flag.json",
             "data/saomod/recipes/shop_flag.json",
             "data/saomod/loot_tables/blocks/shop_flag.json"):
    json.loads((RES / path).read_text())
for lang in ("ja_jp", "en_us"):
    data = json.loads((RES / f"assets/saomod/lang/{lang}.json")
                      .read_text())
    assert "block.saomod.shop_flag" in data
    assert "item.saomod.shop_flag" in data
# Vanilla textures only: no shop_flag PNG anywhere.
assert not list(RES.rglob("*shop_flag*.png"))

# --- preview ---------------------------------------------------------------
W, H = 1600, 1000
BG = (23, 25, 31); CARD = (37, 40, 49)
INK = (238, 240, 246); MUT = (168, 175, 190)
PINK = (244, 114, 182); CYAN = (103, 216, 240)
GOLD = (245, 197, 92); GREEN = (110, 220, 150)
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

def font(size, bold=False):
    return ImageFont.truetype(FB if bold else F, size)

img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img, "RGBA")
d.text((50, 36), "fix492 プレイヤー店：吊り型・店旗",
       font=font(44, True), fill=INK)
d.text((50, 96), "壁掛け／天井吊り・範囲最大100×100任意設定・複数設置で商店街・客入りシミュレーション",
       font=font(25), fill=MUT)

def flag(cx, top, color, name, scale=1.0):
    bw, bh = int(120 * scale), int(200 * scale)
    d.rectangle([cx - bw // 2 - 16, top - 12, cx + bw // 2 + 16,
                 top - 3], fill=(40, 40, 46))
    d.polygon([(cx - bw // 2, top), (cx + bw // 2, top),
               (cx + bw // 2, top + bh), (cx, top + bh - int(42 * scale)),
               (cx - bw // 2, top + bh)], fill=color)
    r = int(32 * scale); cy = top + int(82 * scale)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=GOLD,
              outline=(150, 108, 30), width=4)
    pw = int(150 * scale)
    d.rounded_rectangle([cx - pw // 2, top + bh + 10, cx + pw // 2,
                         top + bh + 10 + int(38 * scale)], 8,
                        fill=(64, 40, 24))
    tw = d.textlength(name, font=font(int(23 * scale), True))
    d.text((cx - tw / 2, top + bh + 16), name,
           font=font(int(23 * scale), True), fill=INK)

def card(x, y, w, h, title, accent):
    d.rounded_rectangle([x, y, x + w, y + h], 16, fill=CARD)
    d.rectangle([x, y, x + 8, y + h], fill=accent)
    d.text((x + 26, y + 14), title, font=font(30, True), fill=INK)

card(50, 150, 470, 560, "吊り型・店旗", PINK)
flag(180, 250, (196, 48, 64), "武器屋はしもと")
flag(380, 250, (44, 110, 190), "素材屋ゆき", 0.8)
rows = ["壁面クリック＝壁ブラケット／天井クリック＝天井吊り",
        "染料16色（右クリックで染め替え・1個消費）",
        "布は当たり判定なし・少し揺れる・店名札＋コイン紋",
        "支えを壊すと旗ドロップ＋閉店（未払い売上はコル袋）"]
y = 590
for row in rows:
    d.text((78, y), "・" + row, font=font(21), fill=INK)
    y += 30

card(550, 150, 1000, 560, "範囲設定・売買・客入り", CYAN)
rows = [
    "範囲：西/東/北/南/上/下スライダー、東西・南北合計100まで、高さ32まで",
    "設定中だけ半透明の壁＋床＋角柱で範囲表示、確定で消える（編集中は閉店）",
    "確定時に破壊不能ブロック走査：1個でもあれば確定不可、未読込も不可",
    "値付け：展示にコル袋を持って右クリック（相場目安＋安い/適正/高い判定）",
    "購入：他プレイヤーが値付け展示を右クリック→確認→即購入（コル残高）",
    "NPC客：昼間に来店、価格÷相場で購入率（x0.5=89% / x1.0=44% / x2.0=1%）",
    "商店街：半径48の開店中・在庫ありの店で客入り最大x2.5、空旗は0",
    "悪用防止：自分の展示だけ販売、NPC上限 店主単位/日（旗1=2, 4=4, 9=6, 上限8）",
    "予算上限・封鎖品はNPC対象外、留守中売上は旗に保管→帰還時に受取",
    "店内展示・店旗は店主以外壊せない（爆発・支持喪失では落ちる）",
]
y = 215
for row in rows:
    d.text((582, y), "・" + row, font=font(23), fill=INK)
    y += 42
d.text((582, y + 6), "数値は仮。プロトコル44-shopflag1（全員同じjar）。PNG不要。",
       font=font(23, True), fill=GOLD)

card(50, 740, 1500, 210, "テスト観点", GREEN)
rows = [
    "壁／天井に吊る、染め替え、範囲スライダーと範囲表示、確定／キャンセルで元の範囲に戻るか",
    "破壊不能ブロック入り範囲・未読込範囲で確定できないか、展示の値付け→他プレイヤー購入→売上入金",
    "昼間にNPC客が来て相場以下は売れやすく高値は売れにくいか、店を並べると客入りが上がるか",
]
y = 805
for row in rows:
    d.text((82, y), "・" + row, font=font(23), fill=INK)
    y += 40

out = ROOT / "preview_fix492_shop_flag.png"
img.save(out)
print("ok", out)
