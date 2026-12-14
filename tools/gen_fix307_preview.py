# fix307 preview: only floor 1 keeps the centre main town;
# floors 2-100 have no centre plaza and exactly one peripheral
# transfer gate, and teleporting arrives at that gate.
from PIL import Image, ImageDraw, ImageFont
import math, pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()
npc = (ROOT / "src/main/java/com/example/saomod/npc/SaoNpcPlacement.java").read_text()

# --- wiring asserts ---
assert "static boolean mainTownFloor(int floor)" in ain
assert "return floor == 1;" in ain
assert "public static BlockPos arrivalGatePos(int floor)" in ain
assert "BlockPos gate = arrivalGatePos(floor);" in ain  # teleport arrival
assert "gate.getZ() + 4.5" in ain
# centre plaza / town houses only on the main-town floor
assert "if (mainTownFloor(floor)) {\n            buildTransferGatePlaza" in ain
assert "buildTownHouses(level" not in ain
# exactly one peripheral gate on floors 2+
assert "new int[]{peripheralGateQuadrant(floor)}" in ain
assert "out.add(peripheralGateCenter(floor, cx, cz));" in ain
# centre safe zone only on floor 1
assert "if (mainTownFloor(floor)\n                && Math.hypot(x - cx, z - cz) < gateSafeRadius(floor))" in ain
# one-time retrofit of already-generated floors, recorded
assert "retrofitPeripheralLayout(level, floor, data);" in ain
assert "data.markPeripheralLayout(floor);" in ain
assert "peripheral_layout" in data
assert "hasPeripheralLayout" in data
# NPCs wait by the arrival gate, old centre NPCs migrate
assert "Aincrad.arrivalGatePos(floor)" in npc
assert "ensureNpc(level, kind, home, true);" in npc

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "主街地以外は中央なし・外周転移門1つ（fix307）", font=font, fill="white")


def island(cx, cy, r, title, sub, centre, gates, arrival):
    d.rectangle([cx - r - 30, cy - r - 64, cx + r + 30, cy + r + 58],
                fill=(255, 255, 255))
    d.text((cx - r - 12, cy - r - 56), title, font=small, fill=(30, 30, 30))
    d.text((cx - r - 12, cy - r - 28), sub, font=tiny, fill=(110, 110, 110))
    # island disc + quadrant cross walls
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(0x9E, 0xC8, 0x7A),
              outline=(90, 90, 90), width=3)
    d.line([cx - r, cy, cx + r, cy], fill=(120, 120, 120), width=3)
    d.line([cx, cy - r, cx, cy + r], fill=(120, 120, 120), width=3)
    # dungeon quadrant (NE) maze block
    d.rectangle([cx + r * 0.45, cy - r * 0.88, cx + r * 0.88, cy - r * 0.45],
                fill=(0x6A, 0x6A, 0x72))
    d.text((cx + r * 0.56, cy - r * 0.72), "迷宮", font=tiny, fill="white")
    # outer settlements / districts (kept)
    for (ox, oy) in [(-0.62, 0.45), (-0.45, 0.68), (0.55, 0.62)]:
        x, y = cx + ox * r, cy + oy * r
        d.rectangle([x - 13, y - 10, x + 13, y + 10], fill=(0xD8, 0x9A, 0x5A),
                    outline=(120, 80, 40))
    d.text((cx - r * 0.78, cy + r * 0.78), "集落・外周地区は残る",
           font=tiny, fill=(70, 70, 70))
    if centre:
        # centre plaza + monument + clock tower
        d.ellipse([cx - 42, cy - 42, cx + 42, cy + 42],
                  fill=(0xC8, 0xC8, 0xC8), outline=(0xE8, 0xA3, 0x3D), width=4)
        d.rectangle([cx - 16, cy - 8, cx + 16, cy + 8], fill=(40, 40, 48))
        d.rectangle([cx - 5, cy - 34, cx + 5, cy - 12], fill=(240, 240, 240),
                    outline=(120, 120, 120))
        d.text((cx - 34, cy + 48), "中央広場・主街地", font=tiny,
               fill=(0xB0, 0x6A, 0x1E))
    else:
        # empty centre: field terrain, no plaza
        d.ellipse([cx - 42, cy - 42, cx + 42, cy + 42],
                  outline=(255, 255, 255, 160), width=3)
        d.line([cx - 30, cy - 30, cx + 30, cy + 30], fill=(200, 60, 60), width=5)
        d.line([cx + 30, cy - 30, cx - 30, cy + 30], fill=(200, 60, 60), width=5)
        d.text((cx - 52, cy + 48), "真ん中なし（フィールド）", font=tiny,
               fill=(180, 50, 50))
    for (gx, gy) in gates:
        x, y = cx + gx * r, cy + gy * r
        # 20-block safe circle
        d.ellipse([x - 34, y - 34, x + 34, y + 34],
                  outline=(0x2E, 0xB8, 0xC8), width=3)
        d.rectangle([x - 12, y - 6, x + 12, y + 6], fill=(30, 30, 38))
        d.rectangle([x - 3, y - 3, x + 3, y + 3], fill=(0x7A, 0xE8, 0xF2))
    ax, ay = cx + arrival[0] * r, cy + arrival[1] * r
    d.polygon([(ax, ay + 26), (ax - 10, ay + 44), (ax + 10, ay + 44)],
              fill=(0xE8, 0xA3, 0x3D))
    d.text((ax - 28, ay + 48), "到着", font=tiny, fill=(0xB0, 0x6A, 0x1E))


# floor 1: centre main town + quadrant gates, arrive at centre
island(320, 430, 230, "1層 はじまりの街（主街地）",
       "中央広場・時計塔・列柱回廊あり／区画門4つ",
       centre=True,
       gates=[(0.30, -0.62), (-0.62, -0.55), (0.62, 0.55), (-0.62, 0.55)],
       arrival=(0, 0.18))
# floors 2-100: no centre, one peripheral gate, arrive there
island(960, 430, 230, "2〜100層（主街地以外）",
       "中央広場なし／外周転移門1つだけ（圏内20）",
       centre=False,
       gates=[(-0.62, -0.55)],
       arrival=(-0.62, -0.55))

y = 760
d.rectangle([40, y, W - 40, H - 24], fill=(255, 255, 255))
d.text((58, y + 10),
       "転移すると外周門の南側に到着。中央は圏内ではなくなりフィールド／ダンジョン扱い。",
       font=tiny, fill=(40, 40, 40))
d.text((58, y + 38),
       "生成済み階層も一度だけ移行（中央広場半径18撤去・余分な区画門撤去・外周門建設）。100層は紅玉宮を残し中央門だけ撤去。",
       font=tiny, fill=(40, 40, 40))

out = ROOT / "preview_fix307_peripheral_gate.png"
img.save(out)
print("wrote", out)
