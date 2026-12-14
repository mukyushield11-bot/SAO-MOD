#!/usr/bin/env python3
"""fix421プレビュー生成＋配線assert。冪等。
特殊ブーメラン3種、供給SAO-Special-3.zipテクスチャ無改変。"""
import hashlib, json, zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"
ITEMS = [("silver_eclipse_boomerang","シルバーエクリプス","Silver Eclipse Boomerang","投擲10・貫通3"),
("crimson_fang_boomerang","クリムゾンファング","Crimson Fang Boomerang","投擲12・貫通1"),
("azure_talon_boomerang","アズールタロン","Azure Talon Boomerang","投擲10・貫通2・高速")]
java = (J/"ModSaopItems.java").read_text()
ja = (RES/"lang/ja_jp.json").read_text(); en = (RES/"lang/en_us.json").read_text()
supplied = zipfile.ZipFile(Path.home()/"workspace/user/files/SAO-Special-3.zip")
assert sorted(supplied.namelist()) == sorted(f"assets/saomod/textures/item/{i}.png" for i,_,_,_ in ITEMS)
for id_,name,en_name,_ in ITEMS:
    assert f'returning("{id_}"' in java
    model = json.loads((RES/f"models/item/{id_}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{id_}"
    assert f'"item.saomod.{id_}": "{name}・ブーメラン"' in ja
    assert f'"item.saomod.{id_}": "{en_name}"' in en
    local = RES/f"textures/item/{id_}.png"
    assert hashlib.md5(local.read_bytes()).hexdigest() == hashlib.md5(supplied.read(f"assets/saomod/textures/item/{id_}.png")).hexdigest()
    assert Image.open(local).size == (64,64)
W,H = 1100,620
sheet = Image.new("RGB",(W,H),(28,30,40)); d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",30)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",20)
except OSError:
    font = small = ImageFont.load_default()
d.text((36,26),"fix421 特殊ブーメラン3種",font=font,fill=(255,220,130))
d.text((36,70),"供給SAO-Special-3.zip統合・テクスチャ無改変（md5一致）・数値仮",font=small,fill=(200,208,225))
for col,(id_,name,_,stat) in enumerate(ITEMS):
    x = 36+col*340
    bg = Image.new("RGB",(300,300),(60,64,80))
    icon = Image.open(RES/f"textures/item/{id_}.png").resize((280,280),Image.NEAREST)
    bg.paste(icon,(10,10),icon); sheet.paste(bg,(x,120))
    d.text((x,436),name,font=small,fill=(230,235,245))
    d.text((x,468),stat,font=small,fill=(200,208,225))
d.text((36,540),"戻ってくる投擲武器・入手経路未定",font=small,fill=(200,208,225))
sheet.save(ROOT/"preview_fix421_special_boomerangs.png")
print("ok")
