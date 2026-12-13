# fix256 preview: cocking motion on every shot.
# Reads the cocking wiring from ClientSetup.java / GunAdsPose.java
# and asserts it, then draws the pull curve + per-class cycle table.
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
cs = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
pose = (ROOT / "src/main/java/com/example/saomod/client/GunAdsPose.java").read_text()

assert "startCocking(mc, gun, now)" in cs, "cocking not triggered per shot"
assert "cockPull(mc, event.getPartialTick())" in cs, "FP cocking not rendered"
assert "cock <= 0.01F" in cs, "rifle scope must dip into view while cocking"
assert "CROSSBOW_LOADING_MIDDLE" in cs and "CROSSBOW_LOADING_END" in cs
assert "cockPullThirdPerson" in pose, "third-person cocking missing"

# (label, duration ticks, amplitude) parsed from startCocking switch
def cycle(case):
    m = re.search(case + r" -> \{[^}]*?cockDurationTicks = ([\d.]+)F;"
                  r"\s*cockAmplitude = ([\d.]+)F;", cs)
    assert m, case + " cycle missing"
    return float(m.group(1)), float(m.group(2))

ROWS = [
    ("スナイパー／対物（ボルト）", cycle("case SNIPER, ANTIMATERIEL")),
    ("ショットガン（ポンプ）", cycle("case SHOTGUN")),
    ("グレネードランチャー", cycle("case GRENADE_LAUNCHER")),
    ("ハンドガン（スライド）", cycle("case HANDGUN")),
    ("バトルライフル", cycle("case BATTLE_RIFLE")),
    ("SMG／AR／LMG（高速・小）", cycle("default")),
]
for name, (dur, amp) in ROWS:
    print(name, f"{dur:.0f}tick amp{amp}")
assert ROWS[0][1][0] > ROWS[5][1][0], "bolt cycle must be longest"
assert ROWS[5][1][1] < ROWS[0][1][1], "auto cycle must be smaller"

def smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)

def pull(p):
    if p < 0.35:
        return smooth(p / 0.35)
    if p < 0.55:
        return 1.0
    return 1.0 - smooth((p - 0.55) / 0.45)

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
TEAL = (0x2E, 0xE6, 0xC8)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "銃を一発撃つたびにコッキング（fix256）", font=font, fill="white")
d.text((W - 470, 20), "空撃ちでは出ない・1射撃1回", font=small,
       fill=(0xB8, 0xDC, 0xF2))

# Pull curve panel
x0, y0, x1, y1 = 60, 110, 760, 430
d.rectangle([x0, y0, x1, y1], fill=(255, 255, 255))
d.text((x0 + 16, y0 + 10), "作動カーブ（引く→保持→戻る）", font=small, fill=(40, 40, 40))
gx0, gy0, gx1, gy1 = x0 + 50, y0 + 70, x1 - 30, y1 - 50
d.line([gx0, gy1, gx1, gy1], fill=(160, 160, 160), width=2)
d.line([gx0, gy0, gx0, gy1], fill=(160, 160, 160), width=2)
pts = []
for i in range(101):
    p = i / 100
    pts.append((gx0 + (gx1 - gx0) * p, gy1 - (gy1 - gy0) * pull(p)))
d.line(pts, fill=TEAL, width=5)
for p, label in [(0.0, "発砲"), (0.35, "引き切り"), (0.55, "戻り始め"), (1.0, "完了")]:
    x = gx0 + (gx1 - gx0) * p
    d.line([x, gy0, x, gy1], fill=(210, 210, 210), width=1)
    d.text((x - 24, gy1 + 8), label, font=tiny, fill=(80, 80, 80))
d.text((gx0 - 8, gy0 - 26), "引き量", font=tiny, fill=(80, 80, 80))

# Gun silhouettes at three phases (schematic side view)
def gun(cx, cy, pullv, label):
    back = pullv * 46
    dip = pullv * 16
    cant = pullv * 10
    # receiver + barrel, shifted back/dipped by pull
    d.rectangle([cx - 90 - back, cy - 12 + dip, cx + 130 - back, cy + 2 + dip],
                fill=(45, 45, 52))
    d.rectangle([cx - 60 - back, cy + 2 + dip, cx - 38 - back, cy + 34 + dip],
                fill=(45, 45, 52))  # grip
    d.rectangle([cx + 20 - back, cy + 2 + dip, cx + 44 - back, cy + 26 + dip],
                fill=(45, 45, 52))  # magazine
    # support hand sliding back with pull
    hx = cx + 84 - back - pullv * 52
    d.ellipse([hx - 15, cy + 4 + dip, hx + 15, cy + 30 + dip],
              fill=(0xE8, 0xB8, 0x8A))
    d.text((cx - 40, cy + 52), label, font=small, fill=(40, 40, 40))

py = 560
d.rectangle([60, 470, 760, 800], fill=(255, 255, 255))
d.text((76, 482), "一人称イメージ（銃が引かれて傾き、支える手が戻る）",
       font=small, fill=(40, 40, 40))
gun(210, py + 60, 0.0, "発砲直後")
gun(430, py + 60, 1.0, "引き切り")
gun(640, py + 60, 0.25, "戻る途中")
d.text((76, 740), "スコープADS中も照準の下に下がって作動が見える／F5でも腕が引く",
       font=tiny, fill=(90, 90, 90))

# Per-class table
tx0, ty0 = 800, 110
d.rectangle([tx0, ty0, W - 40, 800], fill=(255, 255, 255))
d.text((tx0 + 16, ty0 + 12), "銃種ごとの作動", font=small, fill=(40, 40, 40))
y = ty0 + 64
for name, (dur, amp) in ROWS:
    d.text((tx0 + 16, y), name, font=tiny, fill=(40, 40, 40))
    d.text((tx0 + 16, y + 24), f"{dur:.0f}tick（{dur/20:.2f}秒）・大きさ{amp}",
           font=tiny, fill=(110, 110, 110))
    bw = int(300 * amp)
    d.rectangle([tx0 + 16, y + 50, tx0 + 16 + bw, y + 62], fill=TEAL)
    y += 104
d.text((tx0 + 16, y + 4), "引き音カチャッ／戻り音ガチャッ", font=tiny,
       fill=(90, 90, 90))

out = ROOT / "preview_fix256_cocking.png"
img.save(out)
print("wrote", out)
