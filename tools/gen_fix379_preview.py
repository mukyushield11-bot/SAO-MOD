#!/usr/bin/env python3
"""fix379プレビュー生成＋配線assert。冪等。
総督府ミニゲームNPC（Untouchable gunman）のスキンを
ユーザー供給 SAO-Puppet.png そのまま（改変なし）に差し替え。"""
import hashlib
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/entity/untouchable_gunman.png"
SRC = Path.home() / "workspace/user/media_library/image/SAO-Puppet.png"
RENDERER = ROOT / "src/main/java/com/example/saomod/client/UntouchableGunmanRenderer.java"

# 改変なし: バイト一致
assert hashlib.md5(TEX.read_bytes()).hexdigest() == \
    hashlib.md5(SRC.read_bytes()).hexdigest(), "skin modified"
skin = Image.open(TEX).convert("RGBA")
assert skin.size == (64, 64), skin.size
assert "textures/entity/untouchable_gunman.png" in RENDERER.read_text()

# 64x64スキンの前面を組み立てて見た目確認（表示のみ、テクスチャ不変）
def part(box, scale=14):
    return skin.crop(box).resize(
        ((box[2] - box[0]) * scale, (box[3] - box[1]) * scale),
        Image.NEAREST)

figure = Image.new("RGBA", (16 * 14, 32 * 14), (0, 0, 0, 0))
figure.alpha_composite(part((8, 8, 16, 16)), (4 * 14, 0))          # 頭
figure.alpha_composite(part((40, 8, 48, 16)), (4 * 14, 0))         # 頭レイヤー
figure.alpha_composite(part((20, 20, 28, 32)), (4 * 14, 8 * 14))   # 胴
figure.alpha_composite(part((20, 36, 28, 48)), (4 * 14, 8 * 14))   # 胴レイヤー
figure.alpha_composite(part((44, 20, 48, 32)), (0, 8 * 14))        # 右腕
figure.alpha_composite(part((36, 52, 40, 64)), (12 * 14, 8 * 14))  # 左腕
figure.alpha_composite(part((4, 20, 8, 32)), (4 * 14, 20 * 14))    # 右脚
figure.alpha_composite(part((20, 52, 24, 64)), (8 * 14, 20 * 14))  # 左脚

W, H = 900, 640
sheet = Image.new("RGBA", (W, H), (32, 32, 42, 255))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 22)
except OSError:
    font = small = ImageFont.load_default()
d.text((30, 24), "fix379  総督府ミニゲームNPCスキン", font=font,
       fill=(255, 255, 255))

d.rounded_rectangle([30, 90, 30 + 224, 90 + 448], 12, fill=(44, 44, 58, 255))
sheet.alpha_composite(figure, (30, 90))
d.text((30, 548), "前面イメージ", font=small, fill=(230, 230, 240))

raw = skin.resize((384, 384), Image.NEAREST)
d.rounded_rectangle([300, 90, 300 + 384, 90 + 384], 12,
                    fill=(44, 44, 58, 255))
sheet.alpha_composite(raw, (300, 90))
d.text((300, 484), "供給スキン64x64（改変なし・md5一致）", font=small,
       fill=(230, 230, 240))

notes = [
    "UntouchableミニゲームのガンマンNPCに供給スキンをそのまま適用",
    "旧カウボーイスキンから差し替え。性能・コース・プロトコル変更なし",
    "テクスチャ1枚はZIPアップロードが必要",
]
y = 560
for n in notes:
    d.text((300, y), "・" + n, font=small, fill=(200, 200, 215))
    y += 30

out = ROOT / "preview_fix379_untouchable_skin.png"
sheet.convert("RGB").save(out)
print("OK", out)
