#!/usr/bin/env python3
"""fix398プレビュー生成＋配線assert。冪等。
アインクラッドのボスはブロッククリックではなく、ボス部屋に
入ったらボス戦開始。一部のボス（正史10体）は勝つか負けるか
まで出られない（入口封鎖）。階層移動したらボスがもう1回湧く
（リセット）。"""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
AIN = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
GATE = (ROOT / "src/main/java/com/example/saomod/block/AincradGateBlock.java").read_text()

# 入室トリガー配線
assert "checkBossRoomEntry(player)" in AIN
assert "sweepBossFights(aincrad)" in AIN
assert "BOSS_ROOM_RADIUS = 12.0" in AIN
assert "boss.setTarget(player)" in AIN
# ブロッククリック召喚は消滅
assert "summonFloorBoss" not in GATE
assert "入ればボス戦が始まる" in GATE
# 一部ボス封鎖: 正史10体 (bossTypeFor) のみ
assert "isLockedBossFloor" in AIN
assert "return bossTypeFor(floor) != null" in AIN
assert "sealBossRoom(level, floor, true)" in AIN
assert "勝つか負けるかまで出られない" in AIN
# 勝ち: 解除＋再出現クールダウン
assert "BOSS_DEFEATED_AT.put(floor, level.getGameTime())" in AIN
assert "BOSS_RESPAWN_COOLDOWN_TICKS = 6000L" in AIN
# 階層移動/全滅/ログアウトでリセット→次回入室で再湧き
assert "ACTIVE_BOSS_FIGHTS" in AIN
assert "resetFloorBoss(level, floor)" in AIN
assert "anyPlayerOnFloor(level, floor)" in AIN
assert "anyPlayerInBossRoom(level, floor)" in AIN

W, H = 1080, 720
sheet = Image.new("RGB", (W, H), (26, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 24), "fix398 ボス部屋に入ったらボス戦開始", font=font, fill=(255, 220, 130))
d.text((36, 68), "ブロッククリック召喚は廃止。門は目印だけ", font=small, fill=(200, 208, 225))

# --- 左: ボス部屋俯瞰図 ---
cx, cy, R = 300, 410, 220
# 迷宮側 (左下)
d.rectangle([36, 596, 216, 692], fill=(52, 56, 72), outline=(120, 130, 160))
d.text((52, 606), "迷宮区", font=mid, fill=(200, 208, 225))
d.text((52, 638), "門ブロック", font=small, fill=(160, 170, 195))
# 部屋
d.ellipse([cx - R, cy - R, cx + R, cy + R], fill=(66, 60, 78), outline=(210, 215, 230), width=10)
d.ellipse([cx - R + 34, cy - R + 34, cx + R - 34, cy + R - 34],
          outline=(120, 110, 140), width=3)
# 入口 (左下対角) と封鎖
ang = math.radians(135)
ex, ey = cx + R * math.cos(ang), cy + R * math.sin(ang)
d.line([ex - 34, ey + 34, ex + 34, ey - 34], fill=(255, 90, 90), width=16)
d.text((ex + 40, ey + 6), "入口封鎖", font=mid, fill=(255, 130, 130))
d.text((ex + 40, ey + 38), "(正史10ボス)", font=small, fill=(255, 170, 170))
# 入室矢印
d.line([170, 590, ex - 40, ey + 40], fill=(130, 230, 160), width=6)
d.text((60, 540), "入室で開始", font=mid, fill=(150, 240, 180))
# ボス
d.ellipse([cx - 52, cy - 52, cx + 52, cy + 52], fill=(150, 40, 50),
          outline=(255, 160, 160), width=4)
d.text((cx - 34, cy - 16), "BOSS", font=mid, fill=(255, 235, 235))
# プレイヤー
px, py = cx - 100, cy + 70
d.ellipse([px - 18, py - 18, px + 18, py + 18], fill=(90, 170, 255),
          outline=(220, 240, 255), width=3)
d.text((px - 44, py + 26), "プレイヤー", font=small, fill=(190, 220, 255))
# 奥の階段
sx, sy = cx + R - 46, cy - 30
d.rectangle([sx, sy, sx + 60, sy + 60], fill=(90, 96, 120), outline=(200, 208, 225))
d.text((sx - 8, sy + 68), "上層への階段", font=small, fill=(200, 208, 225))

# --- 右: ルール ---
x = 620
lines = [
    ("開始条件", "ボス部屋に入る (半径12以内)"),
    ("", "→ ボス出現＋入室者を狙う"),
    ("封鎖ボス", "正史10体のみ入口を封鎖"),
    ("", "1/10/35/55/74/75/85/90/95/100層"),
    ("", "勝つか負けるかまで出られない"),
    ("勝ち", "封鎖解除・奥の道が開く (従来通り)"),
    ("", "再出現は5分後 (回収・階段用)"),
    ("負け/移動", "全滅・階層移動・転移結晶・"),
    ("", "ログアウトでボスリセット"),
    ("", "→ 次に入ると満タンで再湧き"),
    ("通常ボス", "封鎖なし。階層を離れると"),
    ("", "リセットされ、再入室で再湧き"),
]
y = 150
for head, body in lines:
    if head:
        d.text((x, y), head, font=mid, fill=(255, 220, 130))
    d.text((x + 130, y + 2), body, font=small, fill=(215, 222, 238))
    y += 42

out = ROOT / "preview_fix398_boss_room_entry.png"
sheet.save(out)
print(out)
