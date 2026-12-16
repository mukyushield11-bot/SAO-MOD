#!/usr/bin/env python3
"""fix494: full-auto fire fix wiring asserts + preview image.

User report: AR/BR/SMG cannot rapid-fire, asked if an attachment
fixes it. Asserts: auto classes are FULL_AUTO (not SEMI_AUTO),
intervals SMG/LMG 3 / AR 4 / BR 5 ticks, client fire loop polls
the physical attack button (attackHeld) and sends the press
itself, server cooldown gate survives clock-backwards, cocking
cycle fits inside the interval. Renders
preview_fix494_full_auto.png. Idempotent.
"""
import re
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent


def read(p):
    return (ROOT / p).read_text()


guns = read("src/main/java/com/example/saomod/ModGunItems.java")
rates = {"SMG": 3, "ASSAULT_RIFLE": 4, "BATTLE_RIFLE": 5, "LMG": 3}
counts = {}
for cls, interval in re.findall(
        r"GunClass\.(SMG|ASSAULT_RIFLE|BATTLE_RIFLE|LMG),"
        r" [0-9.]+F, (\d+)", guns):
    counts[cls] = counts.get(cls, 0) + 1
    assert int(interval) == rates[cls], (cls, interval)
assert counts == {"ASSAULT_RIFLE": 22, "LMG": 10, "SMG": 8,
                  "BATTLE_RIFLE": 5}, counts

gun_item = read("src/main/java/com/example/saomod/item/GunItem.java")
assert 'FULL_AUTO("フルオート")' in gun_item
assert "case SMG, ASSAULT_RIFLE, BATTLE_RIFLE, LMG" in gun_item
assert "public boolean isFullAuto()" in gun_item
assert "左長押し連射" in gun_item  # tooltip rate line
assert "shotCooldownReady" in gun_item
assert "now < last" in gun_item  # clock-backwards guard
assert "getOrDefault(player.getUUID(), -1000L)" not in gun_item
assert "!player.isAlive() || player.isSpectator()" in gun_item
# Semi-auto overrides stay semi (MSG90 / VSS / M107A1).
assert guns.count("ActionType.SEMI_AUTO") == 3

client = read(
    "src/main/java/com/example/saomod/client/ClientSetup.java")
assert "private static boolean attackHeld(Minecraft mc)" in client
assert "glfwGetMouseButton" in client
assert "holdingGunItem(mc) && attackHeld(mc)" in client
assert "keyAttack.isDown()) {\n            ModNetwork" not in client
# Press packet for every gun (server interval gate dedups).
assert "fix494: send the press itself for every gun" in client
# Reload motion + sound cues cover FULL_AUTO; cocking fits interval.
assert client.count("case SEMI_AUTO, FULL_AUTO") == 2
assert "case FULL_AUTO -> {" in client
assert "cockDurationTicks = 3.0F" in client
assert "cockDurationTicks = 5.0F" in client

# --- preview ---------------------------------------------------------------
W, H = 1600, 1000
BG = (23, 25, 31); CARD = (37, 40, 49)
INK = (238, 240, 246); MUT = (168, 175, 190)
PINK = (244, 114, 182); CYAN = (103, 216, 240)
GOLD = (245, 197, 92); GREEN = (110, 220, 150)
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"


def font(path, size):
    return ImageFont.truetype(path, size)


img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img)
d.text((60, 48), "fix494 連射（フルオート）修正", font=font(FB, 54),
       fill=INK)
d.text((60, 122), "アタッチメント不要。左クリック長押しで連射（仕様通り）",
       font=font(F, 32), fill=CYAN)

rows = [
    ("SMG（8種）", "4tick・秒5.0発", "3tick・秒6.7発"),
    ("アサルトライフル（22種）", "5tick・秒4.0発", "4tick・秒5.0発"),
    ("バトルライフル（5種）", "9tick・秒2.2発", "5tick・秒4.0発"),
    ("LMG（10種）", "4tick・秒5.0発", "3tick・秒6.7発"),
]
y = 210
d.rounded_rectangle((60, y, W - 60, y + 330), 18, fill=CARD)
d.text((100, y + 28), "カテゴリ", font=font(FB, 30), fill=MUT)
d.text((640, y + 28), "今まで", font=font(FB, 30), fill=MUT)
d.text((1060, y + 28), "修正後", font=font(FB, 30), fill=GREEN)
for i, (name, before, after) in enumerate(rows):
    yy = y + 92 + i * 58
    d.text((100, yy), name, font=font(F, 34), fill=INK)
    d.text((640, yy), before, font=font(F, 34), fill=MUT)
    d.text((1060, yy), after, font=font(FB, 34), fill=GREEN)

notes = [
    "・作動方式表示を「セミオート」→「フルオート（左長押し連射・発/秒）」に修正",
    "・長押し判定を物理ボタン直接確認に（画面開閉等でキー状態が消えても連射が止まらない）",
    "・押した瞬間も射撃送信（サーバー間隔判定で二重発射なし）",
    "・作動モーションを間隔内に収まる短さに（連射中も作動が完了して見える）",
    "・威力・弾倉・リロード・反動は不変。数値は仮置き",
]
y = 590
for note in notes:
    d.text((60, y), note, font=font(F, 32), fill=INK)
    y += 56
d.text((60, y + 24), "緑ビルド・実機未確認", font=font(F, 30),
       fill=GOLD)
img.save(ROOT / "preview_fix494_full_auto.png")
print("preview_fix494_full_auto.png written; counts", counts)
