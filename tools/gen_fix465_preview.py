#!/usr/bin/env python3
"""fix465 preview: per-weapon sword-skill sets. Idempotent."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
ROOT = Path(__file__).resolve().parent.parent
st = (ROOT/"src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
for m in ["weaponSetKey", "setTagKey", '"mothers_rosario" -> "SWORD".equals(weapon)',
          '"starry_tear" -> "RAPIER".equals(weapon)',
          "今の武器には付けられない", "case MARTIAL -> player.getMainHandItem().isEmpty()"]:
    assert m in st, m
panel = (ROOT/"src/main/java/com/example/saomod/client/SkillSetPanel.java").read_text()
assert "SkillTree.canUseWithHeld(mc.player, skill)" in panel
state = (ROOT/"src/main/java/com/example/saomod/client/SkillClientState.java").read_text()
assert "Map<String, String[]> SETS" in state
W,H=1500,640
img=Image.new("RGB",(W,H),(10,16,24)); d=ImageDraw.Draw(img)
F="/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
font=ImageFont.truetype(F,30); small=ImageFont.truetype(F,20); tiny=ImageFont.truetype(F,17)
d.text((32,20),"fix465 ソードスキルは武器種別ごとに設定",fill=(235,242,255),font=font)
d.text((32,58),"カスタマイズのアイコンは今の武器に付けられる技だけ表示／付けられない技はサーバーでも拒否",fill=(160,200,235),font=small)
panels=[("片手剣 SWORD","片手剣技＋マザーズ・ロザリオ","通常: ヴォーパル\n走り: ソニックリープ",(80,200,255)),
("刀 KATANA","刀技のみ（ロザリオ非表示）","通常: 絶空\n走り: 辻風",(255,170,80)),
("細剣 RAPIER","細剣技＋スターリィ・ティアー","通常: リニアー\n走り: フラッシング",(255,120,200)),
("大剣 GREATSWORD","大剣技＋ヴォルカニック","通常: カスケード\n走り: アバランシュ",(140,255,170))]
for i,(title,desc,slots,col) in enumerate(panels):
    x0=32+i*368; x1=x0+340; y0=110; y1=560
    d.rounded_rectangle([x0,y0,x1,y1],14,fill=(18,28,42),outline=col,width=2)
    d.text((x0+18,y0+14),title,fill=col,font=small)
    d.text((x0+18,y0+52),desc,fill=(220,235,250),font=tiny)
    for r in range(3):
        for c in range(6):
            ix=x0+24+c*50; iy=y0+110+r*54
            d.rounded_rectangle([ix,iy,ix+40,iy+40],6,fill=(28,44,62),outline=(90,130,165))
            d.line([ix+8,iy+32,ix+32,iy+8],fill=col,width=4)
    d.text((x0+18,y0+292),slots,fill=(235,242,255),font=small)
    d.text((x0+18,y1-34),"セットは武器種別ごとに保存",fill=(150,180,205),font=tiny)
img.save(ROOT/"preview_fix465_weapon_skill_sets.png")
print("ok")
