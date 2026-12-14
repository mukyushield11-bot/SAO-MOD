# fix304 preview: cocking motion was invisible in game.
# Causes: auto classes moved ~6cm for 5 ticks, and rifle ADS hid the
# cycling gun behind the black scope mask. Fix: ~2x larger/longer
# cycle + scope mask/FOV come off while cocking.
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
cs = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
pose = (ROOT / "src/main/java/com/example/saomod/client/GunAdsPose.java").read_text()

assert "startCocking(mc, gun, now)" in cs
assert "a *= 1.0F - 0.88F * cock;" in cs, "scope mask must fade while cocking"
assert "adsBlend * (1.0F - 0.65F * cock)" in cs, "FOV must relax while cocking"
assert "0.24 * cock" in cs and "18.0F * cock" in cs, "FP pull too small"
assert "0.85F * cock" in pose, "TP support arm pull too small"

def cycle(case):
    m = re.search(case + r" -> \{[^}]*?cockDurationTicks = ([\d.]+)F;"
                  r"\s*cockAmplitude = ([\d.]+)F;", cs)
    assert m, case
    return float(m.group(1)), float(m.group(2))

ROWS = [
    ("スナイパー／対物", cycle("case SNIPER, ANTIMATERIEL"), (12, 1.0)),
    ("ショットガン", cycle("case SHOTGUN"), (9, 1.0)),
    ("グレネード", cycle("case GRENADE_LAUNCHER"), (10, 0.9)),
    ("ハンドガン", cycle("case HANDGUN"), (6, 0.8)),
    ("バトルライフル", cycle("case BATTLE_RIFLE"), (7, 0.7)),
    ("SMG／AR／LMG", cycle("default"), (5, 0.45)),
]
for name, (dur, amp), (od, oa) in ROWS:
    assert dur > od and amp > oa, name
    print(name, f"{od}->{dur:.0f}tick amp{oa}->{amp}")

W, H = 1280, 820
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
TEAL = (0x2E, 0xE6, 0xC8)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "コッキングが見えない問題を修正（fix304）", font=font, fill="white")
d.text((W - 430, 20), "大きく・長く・スコープ解除", font=small, fill=(0xB8, 0xDC, 0xF2))

# Left: scope ADS before/after
d.rectangle([50, 100, 640, 760], fill=(255, 255, 255))
d.text((66, 112), "スコープADS中（スナイパー）", font=small, fill=(40, 40, 40))
def scope(cx, cy, r, mask_alpha, gun_dip, label):
    d.rectangle([cx - r - 30, cy - r - 30, cx + r + 30, cy + r + 30],
                fill=(120, 170, 120))
    # gun silhouette low in frame
    gy = cy + r - 46 + gun_dip
    d.rectangle([cx - 90, gy, cx + 110, gy + 16], fill=(45, 45, 52))
    d.rectangle([cx - 60, gy + 16, cx - 42, gy + 44], fill=(45, 45, 52))
    d.ellipse([cx + 30, gy + 8, cx + 58, gy + 34], fill=(0xE8, 0xB8, 0x8A))
    # black mask outside circle, drawn as 4 rects + rim approx
    m = (0, 0, 0, mask_alpha)
    d.rectangle([cx - r - 30, cy - r - 30, cx + r + 30, cy - r], fill=m)
    d.rectangle([cx - r - 30, cy + r, cx + r + 30, cy + r + 30], fill=m)
    d.rectangle([cx - r - 30, cy - r, cx - r, cy + r], fill=m)
    d.rectangle([cx + r, cy - r, cx + r + 30, cy + r], fill=m)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(10, 10, 10), width=5)
    d.line([cx - r, cy, cx + r, cy], fill=(0, 0, 0, mask_alpha), width=2)
    d.line([cx, cy - r, cx, cy + r], fill=(0, 0, 0, mask_alpha), width=2)
    d.text((cx - 110, cy + r + 42), label, font=tiny, fill=(60, 60, 60))
scope(205, 330, 120, 255, 26, "前：黒マスクで銃が見えない")
scope(485, 330, 120, 31, 0, "後：作動中はマスクが薄れて銃が見える")
d.text((66, 560), "・作動中だけスコープの黒マスクが薄れ、ズームも緩む", font=tiny, fill=(70, 70, 70))
d.text((66, 592), "・銃が手前に大きく引かれて傾き、支える手が戻る", font=tiny, fill=(70, 70, 70))
d.text((66, 624), "・戻り切るとスコープ表示に戻る", font=tiny, fill=(70, 70, 70))
d.text((66, 656), "・腰撃ち／F5でも腕の動きを大きくした", font=tiny, fill=(70, 70, 70))
d.text((66, 688), "・カチャッ／ガチャッ音も大きくした", font=tiny, fill=(70, 70, 70))

# Right: per-class before/after
d.rectangle([680, 100, W - 40, 760], fill=(255, 255, 255))
d.text((696, 112), "銃種ごとの作動（前→後）", font=small, fill=(40, 40, 40))
y = 164
for name, (dur, amp), (od, oa) in ROWS:
    d.text((696, y), name, font=tiny, fill=(40, 40, 40))
    d.text((696, y + 24),
           f"{od}tick・大きさ{oa} → {dur:.0f}tick（{dur/20:.2f}秒）・大きさ{amp}",
           font=tiny, fill=(110, 110, 110))
    d.rectangle([696, y + 50, 696 + int(180 * oa), y + 58], fill=(190, 190, 190))
    d.rectangle([696, y + 62, 696 + int(180 * amp), y + 72], fill=TEAL)
    y += 96

out = ROOT / "preview_fix304_cocking.png"
img.save(out)
print("wrote", out)
