#!/usr/bin/env python3
"""fix339 preview: insect named 26 hitboxes enlarged (InsectMobEntity)."""
import hashlib, json, os, re
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
src = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/entity/InsectMobEntity.java"),
    encoding="utf-8").read()
entities = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/ModEntities.java"),
    encoding="utf-8").read()
lang = json.load(open(os.path.join(
    ROOT, "src/main/resources/assets/saomod/lang/ja_jp.json"),
    encoding="utf-8"))

EXPECTED = [
    ("mk_wolf_f828622915", 2.7, 2.7, "1.242×1.242"),
    ("mk_wolf_dfdf77481c", 4.5, 2.4, "2.07×1.104"),
    ("mk_bee_12981a7697", 2.7, 5.1, "1.242×2.346"),
    ("mk_wolf_1a8f776cb8", 3.0, 2.4, "1.38×1.104"),
    ("mk_spider_b2bb27aec5", 4.8, 3.3, "2.208×1.518"),
    ("mk_bee_cb96e1153a", 3.6, 3.0, "1.656×1.38"),
    ("mk_wolf_1cb6a30fc4", 2.7, 2.1, "1.242×0.966"),
    ("mk_spider_6ca9362ac7", 4.2, 3.0, "1.932×1.38"),
    ("mk_spider_ea0b40f3a3", 3.3, 2.7, "1.518×1.242"),
    ("mk_bee_c8d078adb0", 3.6, 3.0, "1.656×1.38"),
    ("mk_wolf_20887a7150", 3.9, 3.3, "1.794×1.518"),
    ("mk_wolf_c9c3965858", 3.0, 3.0, "1.38×1.38"),
    ("mk_wolf_74d1543a32", 3.6, 2.7, "1.656×1.242"),
    ("mk_bee_1a7da4e5f4", 3.6, 3.3, "1.656×1.518"),
    ("mk_spider_05e1c351f2", 4.8, 3.6, "2.208×1.656"),
    ("mk_spider_fa858a90a2", 4.8, 3.6, "2.208×1.656"),
    ("mk_bee_72d91d5969", 3.9, 3.3, "1.794×1.518"),
    ("mk_bee_ee71817a7e", 3.9, 3.6, "1.794×1.656"),
    ("mk_spider_1722c205d5", 4.2, 3.3, "1.932×1.518"),
    ("mk_knight_fd953d4031", 3.3, 3.0, "1.518×1.38"),
    ("mk_wolf_428ff0eafe", 3.9, 4.5, "1.794×2.07"),
    ("mk_bee_db07fd0ac5", 3.9, 3.3, "1.794×1.518"),
    ("mk_bee_dead1bb6ad", 3.0, 3.0, "1.38×1.38"),
    ("mk_wolf_d72e3baa78", 4.2, 4.2, "1.932×1.932"),
    ("mk_spider_262568878d", 5.1, 3.9, "2.346×1.794"),
    ("mk_bee_35df71097f", 4.8, 4.2, "2.208×1.932"),
]
assert len(EXPECTED) == 26
for mob_id, w, h, _old in EXPECTED:
    m = re.search(r'"' + mob_id + r'", \d+, 3, [\d.]+, [\d.]+, '
                  r'[\d.]+, \d+, ([\d.]+)F, ([\d.]+)F,', src)
    assert m, mob_id
    assert float(m.group(1)) == w and float(m.group(2)) == h, \
        (mob_id, m.groups())
    meta = json.load(open(os.path.join(
        ROOT, "src/main/resources/assets/saomod/mobkit/"
        + mob_id + ".mob.json"), encoding="utf-8"))
    assert meta["width"] == w and meta["height"] == h, mob_id
assert ".sized(kind.width(), kind.height())" in entities
assert "fix339" in src

W, H = 1280, 760
img = Image.new("RGB", (W, H), (24, 28, 36))
d = ImageDraw.Draw(img)
fp = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
if not os.path.exists(fp):
    fp = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"
title = ImageFont.truetype(fp, 36)
body = ImageFont.truetype(fp, 19)
small = ImageFont.truetype(fp, 17)
d.rectangle([0, 0, W, 88], fill=(232, 163, 61))
d.text((36, 22), "fix339 昆虫ネームド26体 当たり判定更新",
       font=title, fill=(30, 24, 12))
d.text((36, 102), "InsectMobEntity（fix290登録側）で幅×高さを拡大。"
       "モデル表示は従来通り。mob.jsonも同期。",
       font=small, fill=(190, 200, 215))
for i, (mob_id, w, h, old) in enumerate(EXPECTED):
    col, row = divmod(i, 13)
    x = 36 + col * 632
    y = 142 + row * 45
    name = lang.get("entity.saomod." + mob_id, mob_id)
    d.text((x, y), name, font=body, fill=(235, 235, 235))
    d.text((x + 368, y + 2), f"{old} → {w}×{h}",
           font=small, fill=(150, 255, 170))
    # hitbox width bar (5.1 max)
    d.rectangle([x + 368, y + 26, x + 330 + int(w / 5.1 * 240), y + 32],
                fill=(90, 170, 255))
out = os.path.join(ROOT, "preview_fix339_insect_hitboxes.png")
img.save(out)
print(out, hashlib.md5(open(out, "rb").read()).hexdigest())
