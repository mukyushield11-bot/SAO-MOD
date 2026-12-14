#!/usr/bin/env python3
"""fix433プレビュー生成＋配線assert。冪等。
テイム(使い魔)+スイッチ:
- 獣系モンスターに食料右クリックで確率テイム(HP減・良い食料でUP、
  ボス/亜人/アンデッド等不可、ネームド低確率、1人1体)
- 使い魔は追従・共闘・所有者回復、待機/追従切替、食料回復、解放
- スイッチ: 離れる側がHで叫び、近づく側のチームメンバーと交代。
  離れる側は大きく距離を取り、近づく側は跳び込んで次の一撃1.5倍、
  ボス攻撃中は受け流してカウンター"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
mgr = (ROOT / "src/main/java/com/example/saomod/ability"
       / "TameSwitchManager.java").read_text()
net = (ROOT / "src/main/java/com/example/saomod/network"
       / "ModNetwork.java").read_text()
client = (ROOT / "src/main/java/com/example/saomod/client"
          / "ClientSetup.java").read_text()
ability = (ROOT / "src/main/java/com/example/saomod/ability"
           / "AbilityManager.java").read_text()
kit = (ROOT / "src/main/java/com/example/saomod/mobkit"
       / "KitMobs.java").read_text()

# taming rules
for cat in ("獣・哺乳類", "鳥・飛行生物", "爬虫類・両生類",
            "水棲生物", "スライム", "昆虫・節足動物",
            "ドラゴン", "神獣・天使"):
    assert f'"{cat}"' in mgr, cat
assert "kit.isFloorBoss()" in mgr
assert "field.isKobold() ? -1" in mgr
assert "(1.6 - hpFrac)" in mgr and "foodFactor(stack)" in mgr
assert "使い魔は1体まで" in mgr
assert "setPersistenceRequired" in mgr
# familiar behaviour
assert "owner.getLastHurtMob()" in mgr
assert "owner.getLastHurtByMob()" in mgr
assert "distSqr > 32.0 * 32.0" in mgr  # teleport catch-up
assert "owner.heal(1.0F)" in mgr       # Pina-style heal
assert "待機" in mgr and "を解放した" in mgr
assert "LivingChangeTargetEvent" in mgr
assert "TameSwitchManager.isFamiliar(e)" in ability
assert kit.count("saomod_familiar_owner") == 2  # no despawn/drop
# switch: movement directions + team + parry counter
assert "moveDirection(player, enemy) >= 0" in mgr
assert "moveDirection(other, enemy) <= 0" in mgr
assert "ボスから離れる動作をしながら叫ぶ" in mgr
assert "ボスに近づく動作をしているチームメンバーがいない" in mgr
assert "scale(1.7)" in mgr             # big retreat hop
assert "Math.min(1.5, 0.35 + dist * 0.12)" in mgr  # dive in
assert "event.getAmount() * 1.5F" in mgr
assert "bossAttacking" in mgr and "受け流してカウンター" in mgr
assert "parryUntil" in mgr
assert "guild.equals" in mgr           # team = same guild first
# wiring: packet + key + protocol
assert "SwitchPacket" in net and "38-tame-switch1" in net
assert "GLFW_KEY_H" in client and "SWITCH_KEY" in client
assert "new ModNetwork.SwitchPacket()" in client

W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 34)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
dr.text((48, 36), "fix433 テイム（使い魔）＋スイッチ",
        font=font, fill=(240, 200, 120))

# left: taming diagram
dr.rounded_rectangle((48, 110, 610, 700), 18, fill=(38, 42, 56))
dr.text((76, 132), "テイム", font=mid, fill=(140, 230, 160))
dr.ellipse((110, 210, 250, 320), fill=(90, 140, 90))
dr.polygon([(130, 215), (150, 165), (175, 210)], fill=(90, 140, 90))
dr.polygon([(205, 210), (230, 165), (245, 218)], fill=(90, 140, 90))
dr.ellipse((150, 250, 168, 268), fill=(20, 20, 20))
dr.ellipse((200, 250, 218, 268), fill=(20, 20, 20))
dr.text((120, 335), "ダイアウルフ", font=small, fill=(140, 230, 160))
for x, y in ((300, 200), (350, 170), (400, 210), (330, 250)):
    dr.text((x, y), "♥", font=mid, fill=(240, 120, 160))
lines = [
    "獣系に食料を右クリックで確率テイム",
    "HPが減っている・良い食料ほど成功率UP",
    "ボス／亜人／アンデッド等は不可、ネームド低確率",
    "使い魔は1人1体、追従して一緒に戦う",
    "近くにいると所有者を少し回復（ピナ式）",
    "右クリック=待機⇔追従、食料=回復",
    "スニーク+右クリック=解放、味方からは無傷",
]
y = 400
for line in lines:
    dr.text((76, y), "・" + line, font=small, fill=(225, 228, 238))
    y += 40

# right: switch diagram
dr.rounded_rectangle((650, 110, 1232, 700), 18, fill=(38, 42, 56))
dr.text((678, 132), "スイッチ（Hキー）", font=mid,
        fill=(140, 210, 240))
# boss centre
dr.ellipse((880, 200, 1020, 340), fill=(150, 70, 70))
dr.polygon([(895, 210), (880, 160), (925, 195)], fill=(200, 180, 120))
dr.polygon([(975, 195), (1020, 160), (1005, 210)], fill=(200, 180, 120))
dr.ellipse((915, 255, 933, 273), fill=(20, 20, 20))
dr.ellipse((965, 255, 983, 273), fill=(20, 20, 20))
dr.text((915, 350), "ボス", font=small, fill=(240, 160, 160))
# retreating player left, arrow away; approaching right, arrow in
dr.ellipse((700, 250, 760, 330), fill=(90, 130, 200))
dr.text((678, 340), "離れる側", font=small, fill=(170, 200, 240))
dr.line((700, 290, 790, 290), fill=(140, 210, 240), width=5)
dr.polygon([(790, 290), (765, 278), (765, 302)], fill=(140, 210, 240))
dr.ellipse((1120, 250, 1180, 330), fill=(200, 160, 90))
dr.text((1100, 340), "近づく側", font=small, fill=(240, 210, 150))
dr.line((1120, 290, 1030, 290), fill=(240, 210, 150), width=5)
dr.polygon([(1030, 290), (1055, 278), (1055, 302)],
           fill=(240, 210, 150))
lines = [
    "チームメンバー同士（同じギルド優先）",
    "離れる動作の側がHで「スイッチ！」",
    "近づく動作のメンバーと交代、ヘイトも移る",
    "離れる側は大きく距離を取って下がる",
    "近づく側は跳び込んで次の一撃1.5倍",
    "ボスが攻撃中なら受け流してカウンター",
    "ソロでは自分の使い魔とも可、CD8秒",
]
y = 400
for line in lines:
    dr.text((678, y), "・" + line, font=small, fill=(225, 228, 238))
    y += 40

out = ROOT / "preview_fix433_tame_switch.png"
sheet.save(out)
print(out)
