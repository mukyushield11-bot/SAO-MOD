#!/usr/bin/env python3
"""fix442 preview + wiring asserts. Idempotent.
Canonical floor themes/towns from the source list."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT/"src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
data = (ROOT/"src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()
floors = [1,2,3,4,5,6,8,11,19,20,22,27,28,35,39,47,48,49,50,55,56,57,59,61,65,74,75,100]
assert "canonical442Floor" in ain and "ensureCanonical442" in ain
assert ain.count("ensureCanonical442(level, floor, data);") >= 3
for name in ["はじまりの街","黒鉄宮","ホルンカ","トールバーナ","ウルバス","マロメ","タラン",
             "ズムフト","迷い霧の森","黒エルフの野営地","女王蜘蛛の洞窟","ロービア","ヨフェル城",
             "カルルイン","シヤーヤの村","マナナレナの村","地下墓地","スタキオン","スリバスの街",
             "ガレ城","タルファ湖","ムルツキの村","フリーベン","タフト","ラーベルグ","グリセルダの墓",
             "ひだまりの森","コラルの村","ロンバール","狼ヶ原","ミーシェ","ノルフィレット",
             "フローリア","リンダース","ミュージェン","アルゲード","グランザム","パニの村",
             "聖竜連合本部","マーテン","ダナク","セルムブルグ","古城迷宮","カームデット","コリニア","紅玉宮"]:
    assert name in ain, name
for t in ["hasLayout442","markLayout442","layout442"]:
    assert t in data, t
W,H=1400,900
img=Image.new("RGB",(W,H),(24,28,38)); d=ImageDraw.Draw(img)
def font(sz):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]:
        try: return ImageFont.truetype(p,sz)
        except Exception: pass
    return ImageFont.load_default()
d.text((48,32),"fix442 アインクラッド原作階層テーマ／街",font=font(40),fill=(245,205,120))
d.text((48,88),"対象28階層：主街区＋原作の名所を後付け生成（1回だけ・既存階層にも反映）",font=font(24),fill=(220,225,235))
rows=[
 ("1 はじまりの街","黒鉄宮・西フィールド・ホルンカ・トールバーナ"),
 ("2 ウルバス","牛の層・マロメ・タラン・体術の高台"),
 ("3 ズムフト","森・迷い霧の森・黒エルフ野営地・女王蜘蛛の洞窟"),
 ("4 ロービア","水路の都・ヨフェル城"),
 ("5 カルルイン","遺跡・シヤーヤ・マナナレナ・地下墓地"),
 ("6 スタキオン","パズル・スリバス・ガレ城・タルファ湖・ムルツキ"),
 ("8 フリーベン / 11 タフト","牧歌的な村 / レンガと石の街"),
 ("19 ラーベルグ / 20 ひだまりの森","ゴーストタウン・グリセルダの墓 / 昆虫の森"),
 ("22 コラルの村 / 27 ロンバール / 28 狼ヶ原","湖とログハウス / 迷宮区 / 岩と狼"),
 ("35 ミーシェ / 39 ノルフィレット","迷いの森 / 緑豊かな田舎町・旧血盟本部"),
 ("47 フローリア / 48 リンダース","思い出の丘 / 水車・リズベット武具店"),
 ("49 ミュージェン / 50 アルゲード","石造りの街 / 迷路の下町・エギルの店"),
 ("55 グランザム / 56 パニの村","鉄の都・西の山 / 聖竜連合の要塞"),
 ("57 マーテン / 59 ダナク / 61 セルムブルグ","観光の街 / 高地の田舎町 / 城塞都市"),
 ("65 古城迷宮 / 74 カームデット","ホラー迷宮 / 岩山・グリームアイズ"),
 ("75 コリニア / 100 紅玉宮","ローマ風・コロシアム / 階層全体がボス部屋"),
]
y=150
for a,b in rows:
    d.rounded_rectangle([48,y,1352,y+38],8,fill=(36,42,56),outline=(70,80,100))
    d.text((64,y+6),a,font=font(22),fill=(245,225,170))
    d.text((560,y+6),b,font=font(22),fill=(225,230,240))
    y+=44
d.text((48,y+8),"専用ビルダー済みの階層は上書きせず不足分だけ追加。プロトコル変更なし、ZIP不要。",font=font(22),fill=(180,200,220))
out=ROOT/"preview_fix442_canonical_floors.png"; img.save(out); print(out)
