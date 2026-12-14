#!/usr/bin/env python3
"""fix430プレビュー生成＋配線assert。冪等。
神器の武装/記憶がSAO MOBに効かない原因修正:
isBossのHP>=200判定で非ボスMobKit762/1096体がボス扱いになり
硬直系（青薔薇氷結・夜空枝拘束・霜鱗鞭引き寄せ）から外れていた。
実ボスのみに変更。敵対判定にMONSTERカテゴリ（武装集団・敵対
デスガン）とボスキャラクター（ヒースクリフ/ユウキ/オベイロン）追加。"""
import re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
a = (ROOT / "src/main/java/com/example/saomod/ability"
     / "AbilityManager.java").read_text()
kit = (ROOT / "src/main/java/com/example/saomod/mobkit"
       / "KitMobs.java").read_text()

for needle in [
    "e instanceof BossEntity",
    "e instanceof SaoCharacterEntity",
    "kit.isFloorBoss()",
    "MobCategory.MONSTER",
    "enemies(player, 24.0, false)",   # 青薔薇氷結
    "enemies(player, radius, false)",  # 夜空枝拘束
    "enemies(player, 20.0, false)",    # 霜鱗鞭引き寄せ
]:
    assert needle in a, needle
assert "BOSS_MAX_HEALTH" not in a
assert "getMaxHealth() >= " not in a.split("static boolean isBoss")[1][:600]

rows = re.findall(
    r'add\("([^"]+)",\s*[\d.]+F,\s*[\d.]+F,\s*(\d+),\s*\d+,\s*[\d.]+,'
    r'\s*\d+,\s*"[^"]*",\s*"([^"]*)"', kit)
nonboss = [int(r[1]) for r in rows if r[2] != "階層ボス"]
boss = [int(r[1]) for r in rows if r[2] == "階層ボス"]
assert len(rows) == 1196 and len(boss) == 100, (len(rows), len(boss))
immune = sum(1 for hp in nonboss if hp >= 200)
assert immune == 762, immune

W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 34)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
dr.text((48, 40), "fix430 神器がSAO MOBに効かない原因修正",
        font=font, fill=(240, 200, 120))
lines = [
    "原因: isBoss = 最大HP200以上。SAO MOBは階層でHPが伸びるため",
    f"　非ボスMobKit {len(nonboss)}体中 {immune}体がボス扱い → 硬直系から除外",
    "　青薔薇の氷結 / 夜空の枝拘束 / 霜鱗鞭の引き寄せが効かなかった",
    "　（バニラMOBはHP200未満なので効いていた）",
    "",
    "修正: ボス判定は実ボスのみ",
    "　正史ボス10体・階層ボス100体・ヒースクリフ/ユウキ/オベイロン",
    "　・ドラゴン/ウィザー/ウォーデン（硬直は従来通り効かない）",
    "　通常のSAO MOBはHPに関係なく氷結・拘束・引き寄せが効く",
    "",
    "神器全般の見直し: 全14武器の武装/記憶は同じ敵対判定経由",
    "　敵対判定にMONSTERカテゴリ追加 → 武装集団・敵対デスガンにも当たる",
    "　ヒースクリフ/ユウキ/オベイロンにもダメージ系の術が当たる",
    "　友好NPC（キリト等）は従来通り対象外",
]
y = 120
for line in lines:
    dr.text((48, y), line, font=mid if line and not line.startswith("　")
            else small, fill=(230, 232, 240))
    y += 40
out = ROOT / "preview_fix430_shinki_vs_sao_mobs.png"
sheet.save(out)
print(out, immune, len(nonboss), len(boss))
