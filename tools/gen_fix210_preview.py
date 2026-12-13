#!/usr/bin/env python3
"""fix210 preview: normal-skill buffs (weak enchant-like, B key,
timed + cooldown, max-not-stack with existing enchantments)."""
from PIL import Image, ImageDraw, ImageFont
import pathlib
root = pathlib.Path(__file__).resolve().parent.parent
W, H = 1280, 720
img = Image.new("RGB", (W, H), (126, 178, 222))
d = ImageDraw.Draw(img)
for i in range(0, W, 64):
    d.rectangle([i, 560, i + 63, H],
                fill=(82, 116, 66) if (i // 64) % 2 else (98, 136, 78))
d.rectangle([0, 500, W, 560], fill=(70, 110, 58))

def jf(s):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, s)
        except Exception:
            pass
    return ImageFont.load_default()

F, Fs, Ft = jf(20), jf(16), jf(26)
ORANGE, PAPER, GREY, DISC = (232, 163, 61), (255, 255, 255), (110, 110, 110), (74, 74, 74)

# HP gauge top-left (existing)
d.rectangle([18, 16, 150, 44], fill=(40, 40, 40))
d.text((28, 20), "Mukyu_K", font=Fs, fill=(255, 255, 255))
d.rectangle([154, 16, 640, 44], fill=(40, 40, 40))
d.rectangle([158, 20, 636, 40], fill=(110, 210, 60))

d.text((24, 64), "fix210: スキルバフ（Bキー発動 / Shift+Bで対象切替）",
       font=Ft, fill=(255, 255, 255))
d.text((24, 100), "弱エンチャント風・レベル=ランク(1〜5)・20〜40秒・再使用120秒・同時1つ",
       font=F, fill=(255, 255, 255))

# Buff table (white cascade rows)
buffs = [
    ("武器防御", "防護"), ("索敵", "幸運＋索敵拡大"),
    ("応急手当", "追加体力"), ("料理", "満腹度回復"),
    ("食材知識", "再生"), ("保存食", "満腹度減少無効"),
    ("採掘", "効率強化"), ("木こり", "効率強化"),
    ("採集", "幸運"), ("鍛冶", "耐久力"),
    ("修理", "修繕"), ("強化", "ダメージ増加"),
]
for i, (skill, buff) in enumerate(buffs):
    x = 24 + (i // 6) * 430
    y = 150 + (i % 6) * 46
    active = skill == "採掘"
    d.rectangle([x + 3, y + 3, x + 403, y + 41], fill=(0, 0, 0))
    d.rectangle([x, y, x + 400, y + 38], fill=ORANGE if active else PAPER)
    d.ellipse([x + 7, y + 6, x + 33, y + 32], fill=DISC)
    ink = (255, 255, 255) if active else GREY
    d.text((x + 42, y + 8), f"《{skill}》 {buff}", font=F, fill=ink)
    if active:
        d.text((x + 300, y + 10), "発動中", font=Fs, fill=ink)

# Non-stack example panel
px, py, pw = 884, 150, 372
d.rectangle([px + 3, py + 3, px + pw + 3, py + 243], fill=(0, 0, 0))
d.rectangle([px, py, px + pw, py + 240], fill=PAPER)
d.rectangle([px, py, px + pw, py + 42], fill=ORANGE)
d.text((px + 14, py + 8), "既存エンチャントと重複しない",
       font=F, fill=(255, 255, 255))
lines = [
    "剣: ダメージ増加 5",
    "バフ: ダメージ増加 Lv.5",
    "→ 実効 5（合計10にならない）",
    "",
    "剣: ダメージ増加 2",
    "バフ: ダメージ増加 Lv.5",
    "→ 実効 5（差分だけ上乗せ）",
]
for i, line in enumerate(lines):
    d.text((px + 16, py + 58 + i * 26), line, font=Fs, fill=GREY)

# Hotbar + buff HUD bottom-right (as implemented)
for i in range(9):
    x = W // 2 - 180 + i * 40
    d.rectangle([x, H - 48, x + 38, H - 10], fill=(30, 30, 30),
                outline=(200, 200, 200), width=2)
text = "[B] 《採掘》効率強化 Lv.3 残り25秒"
tw = int(d.textlength(text, font=Fs)) + 28
x, y = W - tw - 16, H - 104
d.rectangle([x, y, x + tw, y + 32], fill=(16, 30, 38))
d.rectangle([x, y, x + 6, y + 32], fill=(255, 158, 46))
d.text((x + 14, y + 7), text, font=Fs, fill=(232, 251, 255))
d.text((24, H - 40), "右下HUD: 発動中は残り秒 / 再使用待ち / 発動可",
       font=F, fill=(255, 255, 255))

out = root / "preview_fix210_skill_buff.png"
img.save(out)
print(out)
