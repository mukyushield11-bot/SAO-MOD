#!/usr/bin/env python3
"""fix189 preview: E-key SAO menu (white/orange, no Welcome) +
InvMove movement while open. Idempotent."""
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
img = Image.new('RGB', (W, H), (92, 140, 120))
d = ImageDraw.Draw(img, 'RGBA')
# fake world behind (grass / sky / blocks) to show translucency
for y in range(H):
    t = y / H
    d.line([(0, y), (W, y)], fill=(int(120 + 40 * t), int(175 - 30 * t),
                                   int(225 - 60 * t)))
d.rectangle([0, 520, W, H], fill=(86, 150, 74, 255))
for x in range(0, W, 64):
    d.rectangle([x, 520, x + 62, 584], outline=(70, 125, 60, 255), width=2)
    d.rectangle([x, 586, x + 62, 650], fill=(120, 88, 60, 255),
                outline=(95, 68, 45, 255), width=2)
d.rectangle([0, 0, W, H], fill=(8, 26, 42, 56))  # menu dim

F = '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
FB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'


def f(s, b=False):
    return ImageFont.truetype(FB if b else F, s)


def card(x, y, w, h):
    d.rounded_rectangle([x + 6, y + 8, x + w + 6, y + h + 8], 6,
                        fill=(0, 0, 0, 70))
    d.rounded_rectangle([x, y, x + w, y + h], 6, fill=(252, 252, 252, 242))


# player card
card(150, 130, 210, 430)
d.text((255, 162), '橋本', font=f(26), fill=(45, 55, 65), anchor='mm')
d.line([(175, 188), (335, 188)], fill=(180, 190, 200), width=2)
d.ellipse([180, 205, 330, 355], outline=(198, 210, 220), width=4)
d.rectangle([215, 235, 295, 330], fill=(35, 35, 45))
d.rectangle([225, 275, 285, 330], fill=(240, 205, 180))
d.rectangle([238, 292, 252, 306], fill=(30, 30, 30))
d.rectangle([262, 292, 276, 306], fill=(30, 30, 30))
d.rectangle([150, 452, 360, 560], fill=(240, 243, 246, 255))
d.text((255, 478), 'Lv. 48', font=f(24, True), fill=(45, 55, 65),
       anchor='mm')
d.rounded_rectangle([172, 500, 338, 516], 4, fill=(220, 226, 232))
d.rounded_rectangle([172, 500, 318, 516], 4, fill=(88, 200, 50))
d.text((255, 538), '18 / 20', font=f(20), fill=(100, 112, 124),
       anchor='mm')

# cascade menu
items = [('i', '装備', 'Equipment'), ('S', 'ステイシアの窓', 'Stacia Window'),
         ('★', 'スキル', 'Skills'), ('G', 'GGOカスタマイズ', 'GGO Customize'),
         ('!', 'ギルド', 'Guild'), ('≡', 'システム', 'System')]
sel = 2
mx, my, mw = 392, 130, 330
for i, (icon, label, eng) in enumerate(items):
    y = my + i * 66
    active = i == sel
    d.rounded_rectangle([mx + 4, y + 5, mx + mw + 4, y + 62], 6,
                        fill=(0, 0, 0, 55))
    d.rounded_rectangle([mx, y, mx + mw, y + 57], 6,
                        fill=(255, 176, 0, 255) if active
                        else (252, 252, 252, 242))
    if active:
        d.polygon([(mx + mw, y + 16), (mx + mw + 20, y + 28),
                   (mx + mw, y + 41)], fill=(255, 176, 0, 255))
    d.ellipse([mx + 14, y + 11, mx + 50, y + 47], fill=(70, 80, 90, 255))
    d.text((mx + 32, y + 29), icon, font=f(20, True), fill=(255, 255, 255),
           anchor='mm')
    col = (255, 255, 255) if active else (45, 55, 65)
    sub = (255, 240, 208) if active else (100, 112, 124)
    d.text((mx + 64, y + 20), label, font=f(23, active), fill=col,
           anchor='lm')
    d.text((mx + 64, y + 43), eng, font=f(16), fill=sub, anchor='lm')

# detail panel
card(760, 130, 300, 430)
d.text((910, 168), 'スキル', font=f(28, True), fill=(45, 55, 65),
       anchor='mm')
d.text((910, 200), 'SKILLS', font=f(18), fill=(100, 112, 124),
       anchor='mm')
d.line([(785, 222), (1035, 222)], fill=(180, 190, 200), width=2)
for i, line in enumerate(['スキルツリーと動作別', 'ソードスキルセット、',
                          'ユニークスキルの進捗。']):
    d.text((788, 250 + i * 34), line, font=f(21), fill=(100, 112, 124))
d.rounded_rectangle([800, 492, 1020, 532], 5, outline=(255, 176, 0),
                    width=3)
d.text((910, 512), '[ 開く ]', font=f(22, True), fill=(230, 140, 0),
       anchor='mm')

d.text((W // 2, 608), 'E：閉じる　↑↓：選択　Enter：開く　WASD：移動したまま操作可',
       font=f(24, True), fill=(255, 255, 255), anchor='mm',
       stroke_width=2, stroke_fill=(40, 60, 80))
d.text((W // 2, 652),
       'インベントリ／チェスト等を開いている間も WASD・ジャンプ・スニーク・ダッシュ可（InvMove方式）',
       font=f(21), fill=(235, 245, 255), anchor='mm',
       stroke_width=2, stroke_fill=(40, 60, 80))
d.text((W // 2, 692), 'fix189: EキーでSAOメニュー開閉（Welcome表示なし）',
       font=f(19), fill=(210, 228, 240), anchor='mm')

img.save('/home/hatch/workspace/minecraft-mod/preview_fix189_sao_menu.png')
print('wrote preview_fix189_sao_menu.png')
