# fix253 preview: guns weakened, swords strengthened.
# Reads the new numbers from the Java sources and asserts them, then
# draws old -> new tables (gun DPS and sword attack).
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
guns = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
items = (ROOT / "src/main/java/com/example/saomod/ModItems.java").read_text()
saop = (ROOT / "src/main/java/com/example/saomod/ModSaopItems.java").read_text()
ability = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()

def gun_stats(cls):
    m = re.search(r'GunClass\.' + cls + r', ([\d.]+)F, (\d+),', guns)
    assert m, cls
    return float(m.group(1)), int(m.group(2))

assert "SWORD_DAMAGE_MULTIPLIER = 1.4F" in ability
assert "Math.round(damageBonus)" in saop, "SAOP damageBonus must be applied"
assert 'sword("night_sky_sword", 8.0F' in items
assert "ANTIMATERIEL, 26.0F, 45" in items  # hecate_ii

# (label, class, old damage, old interval, pellets)
GUN_ROWS = [
    ("ハンドガン", "HANDGUN", 6.0, 6, 1),
    ("SMG", "SMG", 5.0, 3, 1),
    ("アサルトライフル", "ASSAULT_RIFLE", 7.0, 4, 1),
    ("LMG", "LMG", 6.0, 3, 1),
    ("バトルライフル", "BATTLE_RIFLE", 10.0, 8, 1),
    ("ショットガン(全弾)", "SHOTGUN", 4.0, 16, 6),
    ("スナイパー", "SNIPER", 22.0, 30, 1),
    ("対物/ヘカートⅡ", "ANTIMATERIEL", 36.0, 45, 1),
    ("グレネード", "GRENADE_LAUNCHER", 18.0, 30, 1),
]
rows = []
for label, cls, od, oi, pellets in GUN_ROWS:
    nd, ni = gun_stats(cls)
    assert nd < od, (cls, nd, od)
    rows.append((label, od * pellets, oi, nd * pellets, ni))

# (label, old attack, new attack) -- SAOP old was 4 for everything
# (damageBonus ignored); shinki old = 1+3+old bonus, new = 1+3+new bonus.
SWORD_ROWS = [
    ("片手剣(エリュシデータ)", 4, 9),
    ("リベレイター", 4, 10),
    ("細剣(プレーン)", 4, 5),
    ("カタナ", 4, 8),
    ("大剣(グレートソード)", 4, 11),
    ("夜空の剣", 10, 12),
    ("青薔薇の剣", 9, 11),
    ("シルヴァリー・エタニティ", 12, 14),
    ("光剣(ノサダN2)", 9, 12),
]
assert 'weapon("elucidator", "SWORD", 8.0F' in saop
assert 'weapon("greatsword", "GREATSWORD", 10.0F' in saop
assert gun_stats("LIGHTBLADE") == (12.0, 0)

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
bold = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 19)

d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "銃を弱く・剣を強く（fix253）", font=font, fill="white")
d.text((W - 520, 20), "ソードスキル/武装/記憶の威力 ×1.4", font=small,
       fill=(0xB8, 0xDC, 0xF2))

def panel(x, y, w, h, title, color):
    d.rectangle([x, y, x + w, y + h], fill="white", outline=(0x22, 0x22, 0x22), width=2)
    d.rectangle([x, y, x + w, y + 40], fill=color)
    d.text((x + 14, y + 8), title, font=bold, fill="white")

# Left: guns
panel(24, 88, 604, 560, "銃：威力ダウン＋連射も遅く", (0x8A, 0x2E, 0x2E))
y = 146
d.text((44, y), "種類", font=tiny, fill=(0x55, 0x55, 0x55))
d.text((300, y), "威力 旧→新", font=tiny, fill=(0x55, 0x55, 0x55))
d.text((470, y), "DPS 旧→新", font=tiny, fill=(0x55, 0x55, 0x55))
y += 34
for label, od, oi, nd, ni in rows:
    d.text((44, y), label, font=small, fill=(0x22, 0x22, 0x22))
    d.text((300, y), f"{od:g} → {nd:g}", font=small, fill=(0x8A, 0x2E, 0x2E))
    d.text((470, y), f"{od*20/oi:.0f} → {nd*20/ni:.0f}", font=small,
           fill=(0x8A, 0x2E, 0x2E))
    y += 46
    d.line([44, y - 8, 608, y - 8], fill=(0xDD, 0xDD, 0xDD), width=1)
d.text((44, y + 6), "自動火器のDPSはおおよそ半分。弾道・円は従来通り。",
       font=tiny, fill=(0x44, 0x44, 0x44))

# Right: swords
panel(652, 88, 604, 560, "剣：攻撃力アップ", (0x1E, 0x5A, 0x8A))
y = 146
d.text((672, y), "武器", font=tiny, fill=(0x55, 0x55, 0x55))
d.text((1060, y), "攻撃力 旧→新", font=tiny, fill=(0x55, 0x55, 0x55))
y += 34
for label, oa, na in SWORD_ROWS:
    d.text((672, y), label, font=small, fill=(0x22, 0x22, 0x22))
    d.text((1060, y), f"{oa} → {na}", font=small, fill=(0x1E, 0x5A, 0x8A))
    y += 46
    d.line([672, y - 8, 1236, y - 8], fill=(0xDD, 0xDD, 0xDD), width=1)
d.text((672, y + 6), "SAO武器は攻撃力指定が効いていなかった分も修正。",
       font=tiny, fill=(0x44, 0x44, 0x44))

d.rectangle([24, 672, W - 24, 836], fill="white",
            outline=(0x22, 0x22, 0x22), width=2)
notes = [
    "・ソードスキル／武装完全支配術／記憶解放術のダメージは全部 ×1.4（銃には掛からない）",
    "・神器14＋ユニークは攻撃力 +2。雙翼刃の投擲 12→15、チャクラム 10→12 など投擲も強化",
    "・メイトチョッパー（3→10成長）とハンマー（鍛冶道具）は従来通り。ソルス(ヘカート化)50も従来通り",
    "・数値は仮置き。強すぎ／弱すぎは実機の感触で再調整",
]
y = 692
for n in notes:
    d.text((44, y), n, font=small, fill=(0x22, 0x22, 0x22))
    y += 38

out = ROOT / "preview_fix253_balance.png"
img.save(out)
print(out)
