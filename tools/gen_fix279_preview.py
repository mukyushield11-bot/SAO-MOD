#!/usr/bin/env python3
"""fix279 preview: supplied-sheet monsters, dedupe + rename by look,
1300 catalog, kobold warrior, otter removed. Asserts textures are
byte-identical to supplied files (no alteration). Idempotent."""
import hashlib, json, pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT=pathlib.Path(__file__).resolve().parent.parent
MEDIA=pathlib.Path.home()/"workspace/user/media_library/image"
TEX=ROOT/"src/main/resources/assets/saomod/textures/entity"
MOBS=[("dire_wolf","ダイアウルフ","Code_Generated_Image__13.png"),
("night_wolf","ナイトウルフ","Code_Generated_Image__12.png"),
("frost_wolf","フロストウルフ","Code_Generated_Image__11.png"),
("red_fang_rugul","《赤牙》ルグル","Code_Generated_Image__10.png"),
("frenzy_boar","フレンジーボア","Code_Generated_Image__9.png"),
("flame_boar","フレイムボア","Code_Generated_Image__8.png"),
("armored_boar","アーマードボア","Code_Generated_Image__7.png"),
("grado_forest_tyrant","《森の暴君》グラド","Code_Generated_Image__6.png"),
("horn_rabbit","ホーンラビット","Code_Generated_Image__5.png"),
("snow_rabbit","スノーラビット","Code_Generated_Image__4.png"),
("blade_rabbit","ブレードラビット","Code_Generated_Image__3.png"),
("golden_rabbit","ゴールデンラビット","Code_Generated_Image__2.png"),
("kobold_warrior","コボルト・ウォーリア","Code_Generated_Image__14.png")]
for mob,_n,src in MOBS:
 a=hashlib.md5((TEX/f"{mob}.png").read_bytes()).hexdigest()
 b=hashlib.md5((MEDIA/src).read_bytes()).hexdigest()
 assert a==b,(mob,a,b)
# duplicate look removed: base and __1 identical, not used
assert hashlib.md5((MEDIA/"Code_Generated_Image.png").read_bytes()).hexdigest()==hashlib.md5((MEDIA/"Code_Generated_Image__1.png").read_bytes()).hexdigest()
cat=json.loads((ROOT/"src/main/resources/data/saomod/monsters.json").read_text())
assert cat["total"]==1300 and len(cat["monsters"])==1300
assert len({m["name"] for m in cat["monsters"]})==1300
assert sum(m["boss"] for m in cat["monsters"])==100
java="".join(p.read_text() for p in (ROOT/"src/main/java").rglob("*.java"))
assert "RIVER_OTTER" not in java and "river_otter" not in java
for mob,_n,_s in MOBS[4:]:
 assert mob.upper() in java or mob in java, mob
# preview sheet
try: font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",15)
except Exception: font=ImageFont.load_default()
W,H=1180,760
img=Image.new("RGB",(W,H),(24,26,34)); d=ImageDraw.Draw(img)
d.text((24,16),"fix279 supplied-sheet monsters (dedupe / rename by look) + 1300 catalog",fill=(255,220,120),font=font)
d.text((24,42),"duplicate gray wolf + red sheet removed / otter removed / kobold warrior added",fill=(200,205,220),font=font)
x,y=24,84
for i,(mob,name,src) in enumerate(MOBS):
 sheet=Image.open(TEX/f"{mob}.png").convert("RGBA")
 scale=3 if sheet.width<=64 else 2
 thumb=sheet.resize((sheet.width*scale,sheet.height*scale),Image.NEAREST)
 cell=Image.new("RGBA",(270,190),(38,42,54,255))
 cell.alpha_composite(thumb,((270-thumb.width)//2,8))
 img.paste(cell,(x,y))
 d.text((x+8,y+168),mob,fill=(255,255,255),font=font)
 x+=286
 if x+270>W: x=24; y+=206
img.save(ROOT/"preview_fix279_monsters.png")
print("ok",len(MOBS))
