#!/usr/bin/env python3
"""fix283 preview: transfer-gate floor list with unvisited floors
masked as ？？？ and grey padlocks. Asserts the masking/lock
wiring in the Java sources; idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"
screen = (JAVA / "client/GateSelectScreen.java").read_text()
aincrad = (JAVA / "aincrad/Aincrad.java").read_text()
gate = (JAVA / "block/AincradGateBlock.java").read_text()
network = (JAVA / "network/ModNetwork.java").read_text()
for token in ("GREY_PILL = 0xB9BDC2", "private boolean locked(int row)",
              "padlock(g, x + LIST_W - 14", "[ ロック ]",
              "if (locked(row))"):
    assert token in screen, token
for token in ("displayFloorName", "？？？", "hasVisited", "markVisited",
              "TAG_VISITED_LO"):
    assert token in aincrad, token
assert "new String[100]" in gate and "displayFloorName" in gate
assert "33-gatelock1" in network and "writeBoolean(packet.creative)" in network

S = 3
W, H = 1080, 640
img = Image.new("RGB", (W, H), (0x2A, 0x3B, 0x4A))
d = ImageDraw.Draw(img, "RGBA")
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
title = ImageFont.truetype(FB, 30)
small = ImageFont.truetype(FR, 19)
row_f = ImageFont.truetype(FR, 17)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "未訪問階層は？？？＋灰色ロック（fix283）",
       font=title, fill="white")
d.text((W - 430, 20), "転移門の階層選択・全100層表示",
       font=small, fill=(0xB8, 0xDC, 0xF2))

ORANGE = (0xF5, 0xA4, 0x00)
PAPER = (0xF4, 0xF4, 0xF4)
INK = (0x2D, 0x37, 0x41)
GREY = (0xB9, 0xBD, 0xC2)
GREY_SEL = (0x9A, 0xA0, 0xA6)
GREY_INK = (0x5F, 0x66, 0x6D)

rows = [
    ("第1層 はじまりの街", "解放済み", False, False),
    ("第2層 ウルバス", "解放済み", False, False),
    ("第3層 ズムフト", "現在地", False, True),
    ("第4層 ？？？", "", True, False),
    ("第5層 ？？？", "", True, False),
    ("第6層 ？？？", "", True, False),
    ("第7層 ？？？", "", True, False),
    ("第8層 ？？？", "", True, False),
]
x, y, lw, rh, gap = 120, 142, 430, 46, 8


def padlock(cx, cy):
    sh = (0x7A, 0x80, 0x87)
    d.rectangle([cx - 12, cy - 18, cx + 12, cy - 2], outline=sh, width=5)
    d.rectangle([cx - 17, cy - 4, cx + 17, cy + 16], fill=(0x8A, 0x90, 0x97))
    d.rectangle([cx - 17, cy - 4, cx + 17, cy - 1], fill=(0xA6, 0xAC, 0xB3))
    d.ellipse([cx - 3, cy + 2, cx + 3, cy + 8], fill=(0x3E, 0x43, 0x49))
    d.rectangle([cx - 1, cy + 6, cx + 1, cy + 12], fill=(0x3E, 0x43, 0x49))


d.text((x, y - 44), "転移門  Transfer Gate", font=small, fill="white")
d.text((x, y - 20), "アクティベート済み: 第3層まで",
       font=small, fill=(0xC8, 0xD4, 0xDE))
# gate icon
d.ellipse([x - 78, y, x - 78 + 64, y + 64], fill=(0x2B, 0x2F, 0x33))
d.text((x - 62, y + 16), "門", font=title, fill="white")
for i, (label, tag, lock, sel) in enumerate(rows):
    ry = y + i * (rh + gap)
    fill = (GREY_SEL if sel else GREY) if lock else (ORANGE if sel else PAPER)
    d.rectangle([x + 4, ry + 4, x + lw + 4, ry + rh + 4],
                fill=(0, 0, 0, 80))
    d.rectangle([x, ry, x + lw, ry + rh], fill=fill)
    d.text((x + 22, ry + 12), label, font=row_f,
           fill=GREY_INK if lock else ("white" if sel else INK))
    if lock:
        padlock(x + lw - 34, ry + rh // 2)
    else:
        tw = d.textlength(tag, font=row_f)
        d.text((x + lw - tw - 18, ry + 12), tag, font=row_f,
               fill="white" if sel else (0x6B, 0x76, 0x80))
d.text((x, y + len(rows) * (rh + gap) + 6), "▲▼ ホイールでスクロール（全100層）",
       font=small, fill=(0xC8, 0xD4, 0xDE))

# Locked detail panel (selected = floor 4 in the mock state).
px, pw = x + lw + 40, 330
d.rectangle([px, y, px + pw, y + rh], fill=GREY_SEL)
d.text((px + 22, y + 12), "第4層 ？？？", font=row_f, fill="white")
d.rectangle([px, y + rh, px + pw, y + rh + 170], fill=PAPER)
d.text((px + 22, y + rh + 22), "まだ解放されていない階層。",
       font=row_f, fill=INK)
d.text((px + 22, y + rh + 52), "ボスを倒して上層の門を",
       font=row_f, fill=INK)
d.text((px + 22, y + rh + 78), "起動しよう。", font=row_f, fill=INK)
by = y + rh + 118
d.rectangle([px + 24, by, px + pw - 24, by + rh], fill=GREY)
btn = "[ ロック ]"
tw = d.textlength(btn, font=row_f)
d.text((px + (pw - tw) / 2 - 14, by + 12), btn, font=row_f, fill=GREY_INK)
padlock(int(px + pw / 2 + tw / 2 + 16), by + rh // 2)
d.text((px, by + rh + 26), "ロック行はクリックしても転移しない",
       font=small, fill=(0xC8, 0xD4, 0xDE))
d.text((px, by + rh + 54), "名前はサーバー側で伏せる（未送信）",
       font=small, fill=(0xC8, 0xD4, 0xDE))

out = ROOT / "preview_fix283_gate_lock.png"
img.save(out)
print(out)
