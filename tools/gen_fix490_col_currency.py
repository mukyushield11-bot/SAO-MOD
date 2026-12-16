#!/usr/bin/env python3
"""fix490: Col currency (approved preview A).

Asserts the wiring, generates the 4 new textures (col_bag item +
exchange machine front/side/top, 64x64), the implementation
preview, and the user-upload texture ZIP (binaries cannot travel
through the GitHub connector). Idempotent: same md5 on re-run.
"""
import hashlib
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources"
TEX_ITEM = RES / "assets/saomod/textures/item"
TEX_BLOCK = RES / "assets/saomod/textures/block"
YOUR = ROOT.parent / "your_files"

# ------------------------------------------------------------- asserts
manager = (SRC / "currency/ColManager.java").read_text()
assert 'TAG = "saomod_col_balance"' in manager
assert "MAX_BALANCE = 999_999_999L" in manager
assert "BAG_MAX = 10_000_000L" in manager
assert "RATE = 100L" in manager
assert "rewardFromCredits" in manager and "chestBag" in manager
assert "findMachineNear" in manager  # Glocken retrofit
assert "KNOWN_MACHINES" in manager
assert "payOrDrop" in manager
network = (SRC / "network/ModNetwork.java").read_text()
assert '"43-col1"' in network
for packet in ("ColSyncPacket", "ColActionPacket",
               "OpenColExchangePacket"):
    assert network.count(packet) >= 4, packet
# Aincrad rewards converted; GGO credit income untouched.
for f in ("entity/BossEntity.java", "entity/RadiusBossEntity.java",
          "entity/FieldMobEntity.java", "entity/SlimeMobEntity.java",
          "entity/DemihumanWarriorEntity.java",
          "entity/InsectMobEntity.java",
          "entity/MammalMobEntity.java", "mobkit/KitMobs.java"):
    assert "CREDIT.get()" not in (SRC / f).read_text(), f
    assert "rewardFromCredits" in (SRC / f).read_text(), f
assert "CREDIT.get()" in (SRC / "entity/ArmedGroupEntity.java").read_text()
assert "CREDIT.get()" in (SRC / "entity/SaoNpcEntity.java").read_text()
assert "chestBag" in (SRC / "worldtree/WorldTree.java").read_text()
snapshot = (ROOT / ".fix490-scratch/snapshot/src/main/java"
            "/com/example/saomod/aincrad/Aincrad.java").read_text()
assert "ColManager.chestBag" in snapshot
assert "CREDIT.get()" not in snapshot
menu = (SRC / "client/SaoMenuScreen.java").read_text()
assert "ColScreen.wallet()" in menu and "ColClientState" in menu
events = (SRC / "ModEvents.java").read_text()
assert "ColManager.TAG" in events  # balance survives death
for model in ("assets/saomod/models/item/col_bag.json",
              "assets/saomod/models/block/col_exchange_machine.json",
              "assets/saomod/blockstates/col_exchange_machine.json",
              "assets/saomod/models/item/col_exchange_machine.json",
              "data/saomod/loot_tables/blocks/col_exchange_machine.json"):
    assert (RES / model).exists(), model

# ------------------------------------------------------------- textures
def coin(d, cx, cy, r):
    d.ellipse([cx - r, cy - r, cx + r, cy + r],
              fill=(250, 204, 21), outline=(180, 124, 35),
              width=max(2, r // 7))
    d.ellipse([cx - r * 0.7, cy - r * 0.7,
               cx + r * 0.7, cy + r * 0.7],
              outline=(255, 236, 170), width=max(1, r // 10))
    d.arc([cx - r * 0.45, cy - r * 0.45,
           cx + r * 0.45, cy + r * 0.45],
          60, 300, fill=(146, 90, 10), width=max(2, r // 5))


def col_bag():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    coin(d, 20, 13, 8)
    coin(d, 44, 12, 9)
    coin(d, 32, 9, 10)
    # pouch body
    d.polygon([(14, 24), (50, 24), (56, 50), (46, 60),
               (18, 60), (8, 50)], fill=(146, 92, 52),
              outline=(83, 48, 25))
    d.polygon([(20, 14), (44, 14), (50, 25), (14, 25)],
              fill=(176, 116, 64), outline=(83, 48, 25))
    d.rectangle([12, 23, 52, 29], fill=(190, 24, 93),
                outline=(120, 12, 58))
    d.ellipse([27, 22, 37, 32], fill=(245, 197, 92),
              outline=(180, 124, 35), width=2)
    # stitched patch + coin emblem
    d.rounded_rectangle([20, 36, 44, 56], radius=4,
                        fill=(196, 138, 78), outline=(110, 66, 32),
                        width=2)
    coin(d, 32, 46, 7)
    # shading
    d.polygon([(44, 25), (50, 24), (56, 50), (46, 60), (42, 58)],
              fill=(120, 72, 38, 160))
    return img


def exchange_front():
    img = Image.new("RGBA", (64, 64), (38, 48, 62, 255))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 63, 63], outline=(110, 140, 165), width=3)
    d.rectangle([4, 4, 59, 13], fill=(16, 24, 34),
                outline=(45, 212, 191), width=2)
    for i in range(5):  # sign lights
        d.ellipse([10 + i * 11, 7, 14 + i * 11, 11],
                  fill=(45, 212, 191))
    # screen
    d.rounded_rectangle([8, 17, 55, 42], radius=3,
                        fill=(8, 28, 36), outline=(45, 212, 191),
                        width=2)
    coin(d, 20, 29, 8)
    d.line([31, 29, 40, 29], fill=(45, 212, 191), width=3)
    d.polygon([(40, 25), (46, 29), (40, 33)], fill=(45, 212, 191))
    d.rounded_rectangle([47, 23, 54, 35], radius=2,
                        fill=(96, 211, 238), outline=(20, 90, 110),
                        width=1)
    # slot + keypad + tray
    d.rounded_rectangle([12, 46, 51, 51], radius=2,
                        fill=(12, 16, 22), outline=(90, 110, 130))
    d.rectangle([18, 48, 45, 49], fill=(45, 212, 191))
    for r in range(2):
        for c in range(4):
            bx, by = 10 + c * 12, 54 + r * 6
            d.rounded_rectangle([bx, by, bx + 9, by + 4], radius=1,
                                fill=(58, 72, 90),
                                outline=(110, 140, 165))
    return img


def exchange_side():
    img = Image.new("RGBA", (64, 64), (30, 38, 50, 255))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 63, 63], outline=(90, 110, 130), width=3)
    for i in range(5):  # vents
        y = 14 + i * 7
        d.rectangle([12, y, 51, y + 3], fill=(16, 22, 30))
        d.rectangle([12, y, 51, y], fill=(70, 95, 115))
    d.rectangle([8, 54, 55, 59], fill=(16, 22, 30),
                outline=(45, 212, 191), width=1)
    coin(d, 32, 56, 0) if False else None
    d.ellipse([28, 53, 35, 60], fill=(250, 204, 21),
              outline=(180, 124, 35))
    return img


def exchange_top():
    img = Image.new("RGBA", (64, 64), (24, 32, 44, 255))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 63, 63], outline=(110, 140, 165), width=3)
    d.rounded_rectangle([10, 10, 53, 53], radius=4,
                        fill=(16, 24, 34), outline=(45, 212, 191),
                        width=2)
    coin(d, 32, 32, 13)
    return img


textures = {
    TEX_ITEM / "col_bag.png": col_bag(),
    TEX_BLOCK / "col_exchange_front.png": exchange_front(),
    TEX_BLOCK / "col_exchange_side.png": exchange_side(),
    TEX_BLOCK / "col_exchange_top.png": exchange_top(),
}
for path, img in textures.items():
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    assert Image.open(path).size == (64, 64)

# ------------------------------------------------------------- preview
W, H = 1600, 980
BG, CARD, INK, MUT = (23, 25, 31), (37, 40, 49), (238, 240, 246), (168, 175, 190)
ORANGE, GOLD, TEAL, PINK = (232, 163, 61), (245, 197, 92), (45, 212, 191), (244, 114, 182)
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(s, bold=False):
    return ImageFont.truetype(FB if bold else F, s)
img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img, "RGBA")
def text(x, y, s, size=22, color=INK, anchor="la", bold=False):
    d.text((x, y), s, font=font(size, bold), fill=color, anchor=anchor)
text(40, 26, "fix490 コル通貨（承認案A実装）", 38, INK, bold=True)
d.rectangle([40, 78, W - 40, 82], fill=GOLD)
cards = [
    ("残高はプレイヤーに付与", GOLD, [
        "インベントリ圧迫なし・サーバー保存・死亡後も保持",
        "上限 999,999,999コル、SAOメニュー Profile＋Col行に表示",
        "獲得時は右下に +N コル（連続分は2秒ぶん合算）",
        "履歴30件をコル画面で表示"]),
    ("コル袋＋直接送金", PINK, [
        "100／1,000／10,000／100,000＋金額入力でアイテム化",
        "1袋＝1枠・上限1,000万コル、右クリックで残高へ入金",
        "手渡し・ドロップ・チェスト保管可",
        "直接送金は16m以内・確認画面あり・手数料なし"]),
    ("総督府・両替機", TEAL, [
        "商人のそばに固定設置、生成済み総督府にも後付け",
        "100コル = 1クレジット、両方向・手数料なし",
        "端数は残高に残る、満杯分は変換せず地面に落とさない",
        "クラフト不可・サバイバル破壊不可"]),
    ("報酬の移行", ORANGE, [
        "アインクラッドの旧クレジット報酬は金額×100をコルへ",
        "通常モブ＝討伐者へ直接、ボス＝参加者で山分け",
        "ダンジョン／世界樹の宝箱はコル袋",
        "GGO側（武装集団・デスガン等）のクレジットは不変"]),
]
for i, (title, color, lines) in enumerate(cards):
    x = 40 + (i % 2) * 780
    y = 110 + (i // 2) * 300
    d.rounded_rectangle([x, y, x + 740, y + 270], radius=14,
                        fill=CARD, outline=(70, 76, 92), width=2)
    text(x + 26, y + 20, title, 29, color, bold=True)
    for j, line in enumerate(lines):
        text(x + 26, y + 78 + j * 44, "・" + line, 22, MUT)
# texture strip
y = 730
text(40, y, "新規テクスチャ4枚（ZIPアップロード待ち）", 26, INK, bold=True)
for i, path in enumerate(textures):
    tex = Image.open(path).convert("RGBA").resize((128, 128),
                                                  Image.NEAREST)
    x = 40 + i * 260
    d.rounded_rectangle([x, y + 46, x + 150, y + 196], radius=10,
                        fill=(52, 56, 66), outline=(90, 96, 110))
    img.paste(tex, (x + 11, y + 57), tex)
    text(x + 75, y + 204, path.name, 17, MUT, "ma")
text(1120, y + 70, "プロトコル 43-col1（全員同じjar）", 23, TEAL)
text(1120, y + 112, "緑ビルド・実機は未確認", 23, MUT)
out = ROOT / "preview_fix490_col_currency.png"
img.save(out)

# ------------------------------------------------------------- ZIP
YOUR.mkdir(parents=True, exist_ok=True)
zip_path = YOUR / "sao-mod-fix490-col-textures.zip"
with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as z:
    for path in textures:
        arc = "src/main/resources/" + str(
            path.relative_to(RES))
        z.write(path, arc)
with zipfile.ZipFile(zip_path) as z:
    assert z.testzip() is None
    names = z.namelist()
    assert len(names) == 4, names
    for name in names:
        data = z.read(name)
        local = (ROOT / name).read_bytes()
        assert hashlib.md5(data).hexdigest() == \
            hashlib.md5(local).hexdigest(), name
print("preview", out, hashlib.md5(out.read_bytes()).hexdigest())
print("zip", zip_path, names)
