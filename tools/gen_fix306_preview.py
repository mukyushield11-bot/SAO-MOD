# fix306 preview: reload motion per action type
# (bolt / lever / pump / semi-auto) + reload times
# (rifle 2 s, pistol 0.5 s).
from PIL import Image, ImageDraw, ImageFont
import math, pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
cs = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
gi = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()
mg = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
pose = (ROOT / "src/main/java/com/example/saomod/client/GunAdsPose.java").read_text()

# --- wiring asserts ---
for name in ("BOLT", "LEVER", "PUMP", "SEMI_AUTO"):
    assert f"case {name} ->" in cs, name
    assert name in gi, name
assert "startReloadAnim(mc, gun)" in cs
assert "tickReloadAnim(mc)" in cs
assert "reloadScopeAmount()" in cs
assert "isReloadingLocal()" in pose
assert "switch (gun.actionType())" in cs, "cocking by action type"
# semi-auto sniper overrides
for gid in ("msg90", "vss", "m107a1"):
    assert f'gun("{gid}", GunItem.ActionType.SEMI_AUTO,' in mg, gid
# reload times: pistol 10 ticks, rifles 40 ticks
assert "case HANDGUN -> 10;" in gi
assert re.search(r"case SMG, ASSAULT_RIFLE, BATTLE_RIFLE, SNIPER,\s*"
                 r"ANTIMATERIEL -> 40;", gi), "rifle reload 40 ticks"
# action assignment counts from the gun table
guns = re.findall(r'gun\("(\w+)",\s*(?:GunItem\.ActionType\.(\w+),\s*)?'
                  r'GunItem\.GunClass\.(\w+)', mg)
assert len(guns) == 68, len(guns)
def action(gid, override, cls):
    if override:
        return override
    return {"SHOTGUN": "PUMP", "SNIPER": "BOLT",
            "ANTIMATERIEL": "BOLT"}.get(cls, "SEMI_AUTO")
from collections import Counter
counts = Counter(action(*g) for g in guns)
counts["BOLT"] += 1  # hecate_ii in ModItems
print("action counts:", dict(counts))
assert counts["PUMP"] == 4 and counts["BOLT"] == 7

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "リロードモーション：作動方式ごと（fix306）", font=font, fill="white")
d.text((W - 460, 20), "ライフル2秒／ピストル0.5秒", font=small,
       fill=(0xB8, 0xDC, 0xF2))

PANELS = [
    ("ボルトアクション", "M24・ヘカートⅡなど7種",
     ["銃を傾けてボルトを引く", "弾倉に手を落とす", "ボルトを押し込んでロック"],
     "roll+28 / 手が後ろへ"),
    ("レバーアクション", "現行ラインナップに該当銃なし",
     ["グリップ手がレバーを下へ振る", "銃口が下がって装填", "レバーを跳ね上げて閉鎖"],
     "roll-22 / グリップ手が弧"),
    ("ポンプアクション", "ショットガン4種",
     ["フォアエンドを前後3ストローク", "合間に装填口へ手を落とす", "最後にガチャッと閉鎖"],
     "支える手が前後にスライド"),
    ("セミオート", "AR・SMG・ハンドガンなど",
     ["弾倉を抜く（手が下がる）", "弾倉を入れる（手が上がる）", "チャージング／スライドを引く"],
     "MSG90・VSS・M107A1もこちら"),
]

def gun_silhouette(cx, cy, roll_deg, pitch_deg, sup_dx, sup_dy,
                   grip_dx, grip_dy):
    """Side-view gun + two hands, rotated by roll/pitch approx."""
    a = math.radians(pitch_deg)
    def pt(x, y):
        return (cx + x * math.cos(a) - y * math.sin(a),
                cy + x * math.sin(a) + y * math.cos(a))
    body = [pt(-150, -8), pt(150, -8), pt(150, 6), pt(-60, 6),
            pt(-60, 34), pt(-92, 34), pt(-104, 6), pt(-150, 6)]
    d.polygon(body, fill=(45, 45, 52))
    d.polygon([pt(60, 6), pt(84, 6), pt(80, 40), pt(62, 40)],
              fill=(60, 60, 68))                      # magazine
    d.polygon([pt(-150, -8), pt(-196, 2), pt(-196, 26), pt(-150, 14)],
              fill=(70, 52, 36))                      # stock
    sx, sy = pt(110 + sup_dx, 26 + sup_dy)
    d.ellipse([sx - 15, sy - 15, sx + 15, sy + 15], fill=(0xE8, 0xB8, 0x8A))
    gx, gy = pt(-76 + grip_dx, 44 + grip_dy)
    d.ellipse([gx - 15, gy - 15, gx + 15, gy + 15], fill=(0xD8, 0xA0, 0x72))
    # cant indicator: short arc above the gun showing roll sign
    pts = []
    for t in range(21):
        ang = math.radians(-90 + roll_deg * t / 20)
        pts.append((cx + 210 * math.cos(ang), cy + 78 * math.sin(ang)))
    d.line(pts, fill=(0xE8, 0xA3, 0x3D), width=5)

# mid-motion pose per panel (roll, pitch, sup dx/dy, grip dx/dy)
POSES = [(28, -7, -70, -18, 0, 6), (-22, 16, 0, 22, -26, 52),
         (12, -5, -64, 20, 0, 4), (-20, 8, -40, 58, 0, 6)]
for i, ((title, sub, lines, note), posev) in enumerate(zip(PANELS, POSES)):
    x0 = 40 + (i % 2) * 620
    y0 = 92 + (i // 2) * 330
    d.rectangle([x0, y0, x0 + 580, y0 + 310], fill=(255, 255, 255))
    d.text((x0 + 18, y0 + 12), title, font=small, fill=(30, 30, 30))
    d.text((x0 + 18, y0 + 42), sub, font=tiny, fill=(110, 110, 110))
    d.rectangle([x0 + 18, y0 + 72, x0 + 562, y0 + 212],
                fill=(0xC8, 0xDC, 0xC0))
    gun_silhouette(x0 + 300, y0 + 140, *posev)
    for j, line in enumerate(lines):
        d.text((x0 + 24, y0 + 224 + j * 24),
               f"{j + 1}. {line}", font=tiny, fill=(60, 60, 60))
    d.text((x0 + 330, y0 + 272), note, font=tiny, fill=(0xB0, 0x6A, 0x1E))

y = 92 + 2 * 330 + 6
d.rectangle([40, y, W - 40, H - 24], fill=(255, 255, 255))
d.text((58, y + 10),
       "リロード時間：ライフル（AR/BR/SR/AMR・SMG）2.0秒 ／ ピストル 0.5秒"
       " ／ ショットガン2.5秒・LMG4.5秒・グレネード3秒（従来通り）",
       font=tiny, fill=(40, 40, 40))
d.text((58, y + 38),
       "モーションはリロード時間ぴったりで再生。スコープADS中もマスクが薄れて見える。"
       "F5でも腕が動く。弾倉満タン／弾薬なしでは再生しない。",
       font=tiny, fill=(40, 40, 40))

out = ROOT / "preview_fix306_reload_actions.png"
img.save(out)
print("wrote", out)
