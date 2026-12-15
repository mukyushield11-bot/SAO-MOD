#!/usr/bin/env python3
"""fix476: scope-as-attachment assets + preview + wiring asserts.

Generates (idempotent; rerunning produces identical files):
  * item model JSONs for the ten optic attachments
  * 128x128 optic icons (binary: delivered to the user as a ZIP
    for GitHub web upload, like other texture fixes)
  * ja/en lang entries for the ten optics
  * iron-sight variants (_3d_iron + 11 skin variants) of the
    eleven baked-scope guns, and the saomod:iron_sight
    overrides appended to their base models
  * preview_fix476_scope_ads.png

Also asserts the Java wiring matches the confirmed spec
(GunOptic ids, Hecate II fixed set, protocol 40-scope-ads1,
rail anchors vs every gun model).
"""
import copy
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/saomod"
MODELS = ASSETS / "models/item"
TEXTURES = ASSETS / "textures/item"
JAVA = ROOT / "src/main/java/com/example/saomod"

# id, ja, en, min, max, reticle, digital
OPTICS = [
    ("hcog_classic", "1倍 HCOGクラシック", "1x HCOG Classic",
     1, 1, "chevron", False),
    ("holo_sight", "1倍 ホロサイト", "1x Holo Sight",
     1, 1, "holo", False),
    ("variable_holo_sight", "1〜2倍 可変式ホロサイト",
     "1-2x Variable Holo Sight", 1, 2, "holo", False),
    ("hcog_bruiser", "2倍 HCOGブルーザー", "2x HCOG Bruiser",
     2, 2, "chevron", False),
    ("digital_threat_sight", "1倍 デジタルスレット",
     "1x Digital Threat", 1, 1, "digital", True),
    ("hcog_ranger", "3倍 HCOGレンジャー", "3x HCOG Ranger",
     3, 3, "chevron", False),
    ("variable_aog", "2〜4倍 可変式AOG", "2-4x Variable AOG",
     2, 4, "aog", False),
    ("sniper_scope_6x", "6倍 スナイパー", "6x Sniper Scope",
     6, 6, "mildot", False),
    ("variable_sniper_scope", "4〜8倍 可変式スナイパー",
     "4-8x Variable Sniper Scope", 4, 8, "mildot", False),
    ("digital_threat_sniper_scope", "4〜10倍 デジタルスレット",
     "4-10x Digital Threat", 4, 10, "digital", True),
]

# Skin ordinal (saomod:skin predicate) -> model suffix id.
SKINS = ["camo", "desert", "arctic", "pink", "gold", "cyber",
         "abyss", "crystal", "argent", "champion", "rogue"]

# Guns whose _3d model has baked-in scope_* elements.
# Hecate II is excluded: its optic is fixed.
BAKED_SCOPE_GUNS = [
    "g3a3zf", "lee_enfield_no4_mk1t", "m107a1", "m14_ebr",
    "m24", "m40a3", "msg90", "ptrd1941", "r93_tactical2",
    "savage_110ba", "vss",
]

# GunOpticRenderer.railAnchor: class -> (centre x, rail top y).
# Base y in Java is rail top - 0.1 (mounts sink slightly).
RAIL_ANCHORS = {
    "HANDGUN": (7.9, 11.5),
    "SMG": (7.2, 11.32),
    "ASSAULT_RIFLE": (7.8, 11.62),
    "BATTLE_RIFLE": (7.8, 11.62),
    "SHOTGUN": (6.9, 11.3),
    "SNIPER": (6.2, 11.25),
    "ANTIMATERIEL": (6.2, 11.25),
    "LMG": (7.5, 11.85),
    "GRENADE_LAUNCHER": (7.1, 11.42),
}


def write_text(path, text):
    if path.exists() and path.read_text() == text:
        return False
    path.write_text(text)
    return True


def write_json(path, data):
    return write_text(
        path, json.dumps(data, ensure_ascii=False, indent=2) + "\n")


def optic_models():
    changed = 0
    for oid, *_ in OPTICS:
        changed += write_json(MODELS / f"{oid}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"saomod:item/{oid}"},
        })
    return changed


def lang_entries():
    changed = 0
    for lang, index in (("ja_jp", 1), ("en_us", 2)):
        path = ASSETS / f"lang/{lang}.json"
        data = json.loads(path.read_text())
        rebuilt = {}
        for key, value in data.items():
            if key.startswith("item.saomod.") and any(
                    key == f"item.saomod.{o[0]}" for o in OPTICS):
                continue  # re-inserted below in spec order
            rebuilt[key] = value
            if key == "item.saomod.variable_scope":
                for optic in OPTICS:
                    rebuilt[f"item.saomod.{optic[0]}"] = optic[index]
        changed += write_json(path, rebuilt)
    return changed


def iron_element(name, frm, to):
    faces = {}
    for face in ("north", "south", "east", "west", "up", "down"):
        faces[face] = {"uv": [2, 0, 4, 16], "texture": "#all"}
    return {"name": name, "from": frm, "to": to, "faces": faces}


def iron_variants():
    changed = 0
    for gun in BAKED_SCOPE_GUNS:
        source = json.loads((MODELS / f"{gun}_3d.json").read_text())
        iron = copy.deepcopy(source)
        iron["elements"] = [
            e for e in source["elements"]
            if not e.get("name", "").startswith("scope_")]
        names = {e.get("name") for e in iron["elements"]}
        assert len(iron["elements"]) < len(source["elements"]), gun
        if "rear_sight" not in names:
            # Aperture rear sight on the rail + front post on
            # the barrel (SR/AMR template geometry).
            iron["elements"] += [
                iron_element("iron_rear_l",
                             [4.05, 11.25, 7.45], [4.65, 12.1, 7.75]),
                iron_element("iron_rear_r",
                             [4.05, 11.25, 8.25], [4.65, 12.1, 8.55]),
                iron_element("iron_rear_top",
                             [4.05, 11.9, 7.45], [4.65, 12.1, 8.55]),
                iron_element("iron_front_post",
                             [13.9, 10.2, 7.85], [14.15, 11.95, 8.15]),
                iron_element("iron_front_l",
                             [13.85, 10.2, 7.45], [14.2, 11.75, 7.7]),
                iron_element("iron_front_r",
                             [13.85, 10.2, 8.3], [14.2, 11.75, 8.55]),
            ]
        changed += write_json(MODELS / f"{gun}_3d_iron.json", iron)
        for skin in SKINS:
            skin_model = json.loads(
                (MODELS / f"{gun}_3d_{skin}.json").read_text())
            changed += write_json(
                MODELS / f"{gun}_3d_iron_{skin}.json", {
                    "parent": f"saomod:item/{gun}_3d_iron",
                    "textures": skin_model["textures"],
                })
        # Base model: append iron overrides last (later wins).
        base_path = MODELS / f"{gun}.json"
        base = json.loads(base_path.read_text())
        overrides = [
            o for o in base.get("overrides", [])
            if "saomod:iron_sight" not in o.get("predicate", {})]
        overrides.append({
            "predicate": {"saomod:held": 1, "saomod:iron_sight": 1},
            "model": f"saomod:item/{gun}_3d_iron",
        })
        for ordinal, skin in enumerate(SKINS, start=1):
            overrides.append({
                "predicate": {"saomod:held": 1, "saomod:skin": ordinal,
                              "saomod:iron_sight": 1},
                "model": f"saomod:item/{gun}_3d_iron_{skin}",
            })
        base["overrides"] = overrides
        changed += write_json(base_path, base)
    return changed


def draw_icon(optic):
    from PIL import Image, ImageDraw, ImageFont
    oid, _ja, _en, mn, mx, reticle, digital = optic
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    body = (42, 46, 51, 255)
    dark = (24, 28, 32, 255)
    edge = (92, 102, 110, 255)
    glass = (255, 119, 51, 255) if digital else (53, 182, 242, 255)
    accent = (255, 85, 51, 255) if digital else (232, 58, 48, 255)
    # Rail + mounts.
    d.rectangle([8, 104, 120, 111], fill=dark)
    for x in range(12, 116, 12):
        d.rectangle([x, 99, x + 6, 104], fill=body)
    if mx <= 1:
        # Open frame sight.
        d.rectangle([34, 90, 94, 101], fill=body)
        d.rectangle([37, 28, 47, 92], fill=body)
        d.rectangle([81, 28, 91, 92], fill=body)
        d.rectangle([37, 22, 91, 32], fill=body)
        d.rectangle([37, 22, 91, 26], fill=edge)
        if reticle == "holo":
            d.ellipse([47, 38, 81, 72], outline=accent, width=5)
            d.ellipse([60, 51, 68, 59], fill=accent)
        elif reticle == "digital":
            for x0, y0, x1, y1 in ((46, 38, 60, 43), (46, 38, 51, 54),
                                   (68, 38, 82, 43), (77, 38, 82, 54),
                                   (46, 67, 60, 72), (46, 56, 51, 72),
                                   (68, 67, 82, 72), (77, 56, 82, 72)):
                d.rectangle([x0, y0, x1, y1], fill=accent)
            d.ellipse([60, 51, 68, 59], fill=accent)
        else:  # chevron
            d.line([48, 70, 64, 44], fill=accent, width=7)
            d.line([80, 70, 64, 44], fill=accent, width=7)
            d.line([64, 70, 64, 86], fill=accent, width=5)
    else:
        # Tube scope; length grows with magnification.
        length = int(58 + min(38, mx * 5))
        x0 = 64 - length // 2
        x1 = 64 + length // 2
        d.rectangle([x0 + 8, 82, x0 + 18, 101], fill=dark)
        d.rectangle([x1 - 18, 82, x1 - 8, 101], fill=dark)
        d.rectangle([x0, 46, x1, 82], fill=body)
        d.rectangle([x0, 46, x1, 53], fill=edge)
        # Objective bell + lens (right), ocular (left).
        d.rectangle([x1, 39, x1 + 15, 89], fill=body)
        d.rectangle([x1 + 15, 47, x1 + 20, 81], fill=glass)
        d.rectangle([x0 - 14, 42, x0, 86], fill=dark)
        # Turret.
        d.rectangle([53, 24, 75, 46], fill=dark)
        d.rectangle([53, 24, 75, 29], fill=edge)
        if mn != mx:
            # Variable: two magnification rings.
            d.rectangle([x0 + 22, 42, x0 + 29, 86], fill=edge)
            d.rectangle([x1 - 29, 42, x1 - 22, 86], fill=edge)
        if digital:
            d.rectangle([x0 + 4, 57, x0 + 11, 71], fill=accent)
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20)
    label = f"{mn}x" if mn == mx else f"{mn}-{mx}x"
    tw = d.textlength(label, font=font)
    d.text((124 - tw, 102), label, font=font,
           fill=(255, 255, 255, 255), stroke_width=3,
           stroke_fill=(10, 14, 18, 255))
    return img


def icons():
    TEXTURES.mkdir(parents=True, exist_ok=True)
    for optic in OPTICS:
        draw_icon(optic).save(TEXTURES / f"{optic[0]}.png")
    return len(OPTICS)


def preview():
    from PIL import Image, ImageDraw, ImageFont
    W, H = 1680, 1180
    img = Image.new("RGB", (W, H), (10, 16, 22))
    d = ImageDraw.Draw(img)
    jp = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
    title = ImageFont.truetype(jp, 44)
    head = ImageFont.truetype(jp, 30)
    body_f = ImageFont.truetype(jp, 24)
    small = ImageFont.truetype(jp, 21)
    ink = (242, 247, 250)
    dim = (159, 180, 192)
    blue = (53, 182, 242)
    teal = (46, 230, 200)
    orange = (255, 140, 60)
    d.text((40, 28), "fix476 スコープ＝アタッチメント化（全おすすめ確定・実装）",
           font=title, fill=ink)
    d.text((40, 88), "デフォルトは全銃アイアンサイト。倍率は装着した"
           "スコープで決まる。ヘカートⅡだけ全固定・外せない。",
           font=body_f, fill=dim)
    # Ten optics, two rows of five.
    for i, optic in enumerate(OPTICS):
        x = 40 + (i % 5) * 324
        y = 140 + (i // 5) * 230
        d.rounded_rectangle([x, y, x + 304, y + 210], 10,
                            fill=(20, 29, 36), outline=(53, 80, 94))
        icon = draw_icon(optic).resize((144, 144))
        img.paste(icon, (x + 80, y - 2), icon)
        label = optic[1]
        tw = d.textlength(label, font=small)
        d.text((x + (304 - tw) / 2, y + 140), label,
               font=small, fill=ink)
        compat = ("全銃（光剣除く・GL含む）" if i < 4 else
                  "SMG・SG・ピストル" if i == 4 else
                  "AR・LMG・BR・SR・AMR" if i < 7 else "SR・AMR")
        tw = d.textlength(compat, font=small)
        d.text((x + (304 - tw) / 2, y + 170), compat,
               font=small, fill=dim)
    y = 620
    d.text((40, y), "ADS操作（設定で2択・初期値＝切り替え）",
           font=head, fill=blue)
    lines = [
        "切り替え: 右クリックで 腰だめ → 最小倍率 → 最大倍率 → 解除",
        "　（固定倍率・アイアンは 腰だめ → ADS → 解除）。",
        "　離しても維持、次回は最小から。",
        "長押し: 押した瞬間に最大倍率（最小は使わない）、離して解除。",
        "解除条件: リロード開始 / 武器切替 /",
        "　スコープ装着中のダッシュ（1倍含む全10種）。",
        "　アイアンはダッシュ中も維持。歩行・単発ジャンプは維持。",
        "3倍以上: バレットサークルはスコープ内のみ表示、",
        "　はみ出しは縁にマーク（表示のみ・実際の拡散は不変）。",
        "デジタルスレット: ADS中のみ敵を強調、壁越しには見えない。",
        "ヘカートⅡ: 4〜10倍デジタルスレット / コンペンセイター /",
        "　バイポッド / 拡張マガジン / タクティカルストック固定",
        "　（グレー＋南京錠表示）。",
        "倍率は最小/最大のみ（1→2、2→4、4→8、4→10）。",
        "プロトコル 40-scope-ads1（全員同じjar）。",
    ]
    for i, line in enumerate(lines):
        d.text((40, y + 50 + i * 27), "・" + line,
               font=body_f, fill=ink if i < 2 else dim)
    # Bullet-circle clip diagram, bottom right.
    cx, cy, r = 1470, 845, 135
    d.ellipse([cx - r, cy - r, cx + r, cy + r],
              outline=blue, width=3)
    d.line([cx - r, cy, cx + r, cy], fill=(90, 110, 120), width=1)
    d.line([cx, cy - r, cx, cy + r], fill=(90, 110, 120), width=1)
    import math
    for i in range(72):
        ang = math.pi * 2 * i / 72
        px = cx + 30 + math.cos(ang) * 160
        py = cy - 20 + math.sin(ang) * 160
        dist = math.hypot(px - cx, py - cy)
        if dist <= r - 4:
            d.ellipse([px - 3, py - 3, px + 3, py + 3], fill=teal)
        elif dist <= r + 26:
            ex = cx + (px - cx) / dist * (r - 8)
            ey = cy + (py - cy) / dist * (r - 8)
            d.rectangle([ex - 4, ey - 4, ex + 4, ey + 4], fill=teal)
    d.text((cx - 175, cy + r + 14), "3倍以上: 円はスコープ内のみ＋縁マーク",
           font=small, fill=teal)
    d.text((40, H - 44), "数値（価格・FOV・強調距離80）は仮。"
           "実機未確認。", font=small, fill=orange)
    img.save(ROOT / "preview_fix476_scope_ads.png")


def asserts():
    gun_optic = (JAVA / "item/GunOptic.java").read_text()
    for oid, *_ in OPTICS:
        assert f'"{oid}"' in gun_optic, oid
        assert (MODELS / f"{oid}.json").exists(), oid
        assert (TEXTURES / f"{oid}.png").exists(), oid
    attachments = (JAVA / "ModAttachmentItems.java").read_text()
    for oid, *_ in OPTICS:
        assert f"GunOptic.{oid.upper()}" in attachments, oid
    equipment = (JAVA / "equipment/EquipmentData.java").read_text()
    assert "isHecateII" in equipment
    assert "DIGITAL_THREAT_SNIPER_SCOPE" in equipment
    network = (JAVA / "network/ModNetwork.java").read_text()
    assert "40-scope-ads1" in network
    assert "AdsPacket" in network
    client = (JAVA / "client/ClientSetup.java").read_text()
    assert "iron_sight" in client and "_3d_iron" in client
    # Rail anchors vs every gun model.
    mod_guns = (JAVA / "ModGunItems.java").read_text()
    pairs = re.findall(
        r'gun\("([a-z0-9_]+)",(?: GunItem\.ActionType\.[A-Z_]+,)?'
        r' GunItem\.GunClass\.([A-Z_]+)', mod_guns)
    assert len(pairs) == 68, len(pairs)
    for gid, cls in pairs:
        if cls == "LIGHTBLADE":
            continue
        model = json.loads((MODELS / f"{gid}_3d.json").read_text())
        elements = {e.get("name"): e for e in model["elements"]}
        rail = (elements.get("rail_top") or elements.get("slide"))
        assert rail is not None, gid
        cx = (rail["from"][0] + rail["to"][0]) / 2
        top = rail["to"][1]
        want_cx, want_top = RAIL_ANCHORS[cls]
        assert abs(cx - want_cx) < 0.01, (gid, cx, want_cx)
        assert abs(top - want_top) < 0.01, (gid, top, want_top)
    # Iron variants: no scope elements, overrides appended last.
    for gun in BAKED_SCOPE_GUNS:
        iron = json.loads((MODELS / f"{gun}_3d_iron.json").read_text())
        assert not any(e.get("name", "").startswith("scope_")
                       for e in iron["elements"]), gun
        for skin in SKINS:
            assert (MODELS / f"{gun}_3d_iron_{skin}.json").exists()
        base = json.loads((MODELS / f"{gun}.json").read_text())
        iron_overrides = [
            o for o in base["overrides"]
            if "saomod:iron_sight" in o["predicate"]]
        assert len(iron_overrides) == 12, gun
        assert base["overrides"][-12:] == iron_overrides, gun
    for lang in ("ja_jp", "en_us"):
        data = json.loads((ASSETS / f"lang/{lang}.json").read_text())
        for oid, *_ in OPTICS:
            assert f"item.saomod.{oid}" in data, (lang, oid)


def main():
    changed = optic_models() + lang_entries() + iron_variants()
    icons()
    preview()
    asserts()
    print(f"fix476 assets ok (text files changed: {changed}, "
          f"icons: {len(OPTICS)}, iron variants: "
          f"{len(BAKED_SCOPE_GUNS) * 12})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
