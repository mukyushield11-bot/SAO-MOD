#!/usr/bin/env python3
"""fix431プレビュー生成＋配線assert。冪等。
ソードスキルセット画面クラッシュ修正:
Screen.fontはコンストラクタ時点ではnull（initで代入）なのに
GgoWorkbenchScreenがnew SkillSetPanel(font)で捕捉していたため、
描画時のfont.widthでNPE。パネルがMinecraft.fontを遅延取得。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
panel = (ROOT / "src/main/java/com/example/saomod/client"
         / "SkillSetPanel.java").read_text()
screen = (ROOT / "src/main/java/com/example/saomod/client"
          / "GgoWorkbenchScreen.java").read_text()

assert "new SkillSetPanel()" in screen
assert "new SkillSetPanel(font)" not in screen
assert "public SkillSetPanel() {" in panel
assert "Minecraft.getInstance().font" in panel
assert "SkillSetPanel(Font" not in panel
# no bare font. usages left (all go through font())
import re
assert not re.search(r"(?<![\w.])font\.(width|plainSubstrByWidth)", panel)
assert "drawString(font," not in panel
assert "renderTooltip(font," not in panel

W, H = 1280, 620
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 34)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
dr.text((48, 40), "fix431 ソードスキルセット画面クラッシュ修正",
        font=font, fill=(240, 200, 120))
lines = [
    "症状: ソードスキルセットを開くと Rendering screen で落ちる",
    "　NullPointerException: Font.m_92718_() / p_283343_ is null",
    "",
    "原因: Screen.font はコンストラクタ時点では null",
    "　（init() で代入される）のに、画面生成時に",
    "　new SkillSetPanel(font) で null を捕捉していた",
    "　→ 描画時の font.width(...) で NPE",
    "",
    "修正: パネルが描画時に Minecraft.getInstance().font を遅延取得",
    "　コンストラクタ引数を廃止、他画面に同パターンなし確認済み",
    "　表示・操作・プロトコル変更なし、ZIP不要",
]
y = 120
for line in lines:
    dr.text((48, y), line, font=mid if line and not line.startswith("　")
            else small, fill=(230, 232, 240))
    y += 40
out = ROOT / "preview_fix431_skill_set_crash.png"
sheet.save(out)
print(out)
