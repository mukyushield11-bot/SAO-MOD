#!/usr/bin/env python3
"""fix290: 昆虫・節足動物 104種 integration + preview.

Reads the user-supplied SAO-MobKit-Insect104_0_f9fl.zip:
- textures (body + glowmask, 208 PNG) copied byte-identical
  into src/.../textures/entity/ (never altered), and packed
  into texture ZIPs of at most 23 files for web upload;
- geo / animation / mob.json values copied as-is (JSON
  minified only, numbers unchanged);
- InsectMobEntity.Kind enum regenerated between markers
  from the supplied .mob.json stats (egg colours sampled
  from each supplied texture's dominant opaque colours);
- ja_jp / en_us lang keys merged (entity + spawn egg);
- preview contact sheet from the supplied review renders.
Asserts counts, byte identity and registration wiring.
Idempotent.
"""
import collections, hashlib, io, json, pathlib, re, zipfile
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
WS = ROOT.parent
SUPPLIED = WS / "user/files/SAO-MobKit-Insect104_0_f9fl.zip"
RES = ROOT / "src/main/resources/assets/saomod"
JAVA = ROOT / "src/main/java/com/example/saomod"

zf = zipfile.ZipFile(SUPPLIED)
names = zf.namelist()

def read_json(path):
    return json.loads(zf.read(path).decode("utf-8"))

mobs = []
for n in names:
    if n.startswith("src/main/resources/assets/saomod/mobkit/") \
            and n.endswith(".mob.json"):
        mobs.append(read_json(n))
assert len(mobs) == 104, len(mobs)
# INDEX order: floor asc, family (base) order of first
# appearance in INDEX.md, variant 0..3.
index = zf.read("review/INDEX.md").decode("utf-8")
order = re.findall(r"`(mk_[a-z]+_[0-9a-f]+)`", index)
assert len(order) == 104 and len(set(order)) == 104
by_id = {m["id"]: m for m in mobs}
mobs = [by_id[i] for i in order]
assert [m["source"]["variant"] for m in mobs] == [0, 1, 2, 3] * 26

def egg_colours(mid):
    data = zf.read(
        f"src/main/resources/assets/saomod/textures/entity/{mid}.png")
    im = Image.open(io.BytesIO(data)).convert("RGBA")
    counts = collections.Counter()
    for r, g, b, a in im.getdata():
        if a > 200:
            counts[(r // 32 * 32 + 16, g // 32 * 32 + 16,
                    b // 32 * 32 + 16)] += 1
    top = [c for c, _ in counts.most_common(8)]
    bg = top[0]
    spot = next((c for c in top[1:]
                 if sum(abs(c[i] - bg[i]) for i in range(3)) > 120),
                top[1] if len(top) > 1 else bg)
    return (bg[0] << 16 | bg[1] << 8 | bg[2],
            spot[0] << 16 | spot[1] << 8 | spot[2])

def flags(m):
    name, base = m["name"], m["source"]["base"]
    f = 0
    if "毒" in name:
        f |= 1
    if base == "樹氷蜘蛛":
        f |= 2
    if base in ("硫黄蠍", "爆弾甲虫"):
        f |= 4
    return f

# --- copy resources -------------------------------------------------
tex_dir = RES / "textures/entity"
tex_dir.mkdir(parents=True, exist_ok=True)
tex_files = []
for m in mobs:
    for suffix in (".png", "_glowmask.png"):
        src = ("src/main/resources/assets/saomod/textures/entity/"
               + m["id"] + suffix)
        data = zf.read(src)
        dst = tex_dir / (m["id"] + suffix)
        dst.write_bytes(data)
        assert hashlib.md5(dst.read_bytes()).hexdigest() == \
            hashlib.md5(data).hexdigest(), dst
        tex_files.append(dst)
assert len(tex_files) == 208

for sub, suffix in (("geo", ".geo.json"),
                    ("animations", ".animation.json"),
                    ("mobkit", ".mob.json")):
    out_dir = RES / sub
    out_dir.mkdir(parents=True, exist_ok=True)
    for m in mobs:
        src = f"src/main/resources/assets/saomod/{sub}/{m['id']}{suffix}"
        value = read_json(src)
        text = json.dumps(value, separators=(",", ":"),
                          ensure_ascii=False)
        # values unchanged: re-parsing gives the same object
        assert json.loads(text) == value, src
        (out_dir / (m["id"] + suffix)).write_text(
            text + "\n", encoding="utf-8")

# --- regenerate enum ------------------------------------------------
lines = []
for m in mobs:
    bg, spot = egg_colours(m["id"])
    const = m["id"].upper()
    lines.append(
        f'        {const}("{m["id"]}", {m["source"]["floor"]}, '
        f'{m["source"]["variant"]}, {m["health"]}.0, '
        f'{m["damage"]}.0, {m["speed"]}, {m["xp"]}, '
        f'{m["width"]}F, {m["height"]}F, '
        f'0x{bg:06X}, 0x{spot:06X}, {flags(m)}),')
lines[-1] = lines[-1][:-1]  # last constant: no trailing comma
entity_path = JAVA / "entity/InsectMobEntity.java"
text = entity_path.read_text(encoding="utf-8")
new_text = re.sub(
    r"(        // GENERATED fix290[^\n]*\n).*?(        // END GENERATED)",
    r"\g<1>" + "\n".join(lines) + "\n" + r"\g<2>",
    text, flags=re.S)
assert new_text != text or lines[0] in text
entity_path.write_text(new_text, encoding="utf-8")
assert new_text.count('("mk_') == 104

# --- lang merge -----------------------------------------------------
ja_merge = read_json("review/ja_jp.merge.json")
assert len(ja_merge) == 104
for lang, egg_suffix in (("ja_jp", " スポーンエッグ"),
                         ("en_us", " Spawn Egg")):
    path = RES / f"lang/{lang}.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    for m in mobs:
        name = ja_merge[f'entity.saomod.{m["id"]}']
        assert name == m["name"]
        data[f'entity.saomod.{m["id"]}'] = name
        data[f'item.saomod.{m["id"]}_spawn_egg'] = name + egg_suffix
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2)
                    + "\n", encoding="utf-8")

# --- wiring asserts -------------------------------------------------
def grep(path, needle):
    assert needle in (JAVA / path).read_text(encoding="utf-8"), \
        (path, needle)

grep("ModEntities.java", "INSECTS = registerInsects()")
grep("ModEntities.java", "InsectMobEntity.attributes(kind)")
grep("ModBossItems.java", "INSECT_EGGS")
grep("client/ClientSetup.java", "ModEntities.insect(kind)")
grep("aincrad/Aincrad.java", "InsectMobEntity.Kind.values()")
grep("client/GeoMobRenderer.java", "class GeoMobRenderer<T extends LivingEntity>")

# --- texture ZIPs (<=23 files each) ---------------------------------
rel = [p.relative_to(ROOT) for p in tex_files]
parts = [rel[i:i + 23] for i in range(0, len(rel), 23)]
zip_paths = []
for i, part in enumerate(parts, 1):
    zp = WS / f"sao-mod-fix290-textures-part{i}.zip"
    with zipfile.ZipFile(zp, "w", zipfile.ZIP_DEFLATED) as out:
        for p in part:
            out.write(ROOT / p, p.as_posix())
    assert len(part) <= 23
    zip_paths.append(zp)
print("texture ZIPs:", [(z.name, len(p))
                         for z, p in zip(zip_paths, parts)])

# --- preview ---------------------------------------------------------
review = {pathlib.Path(n).stem: n for n in names
          if n.startswith("review/mk_") and n.endswith(".png")}
assert len(review) == 104, len(review)
cols, rows, cell = 8, 13, 190
W, H = cols * cell, rows * cell + 64
img = Image.new("RGB", (W, H), (24, 26, 32))
draw = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc", 15)
except Exception:
    font = small = ImageFont.load_default()
draw.text((16, 14),
          "fix290 insect / arthropod 104 (26 families x 4 tiers)",
          fill=(240, 240, 240), font=font)
for i, m in enumerate(mobs):
    x, y = (i % cols) * cell, 64 + (i // cols) * cell
    thumb = Image.open(io.BytesIO(zf.read(review[m["id"]])))
    thumb = thumb.convert("RGBA")
    thumb.thumbnail((cell - 8, cell - 30))
    img.paste(thumb, (x + (cell - thumb.width) // 2, y + 2), thumb)
    label = m["name"]
    draw.text((x + 4, y + cell - 24), label[:16],
              fill=(220, 220, 220), font=small)
    if m["source"]["variant"] == 3:
        draw.rectangle([x + 2, y + 2, x + cell - 3, y + cell - 3],
                       outline=(232, 163, 61), width=2)
out = ROOT / "preview_fix290_insects.png"
img.save(out)
print("preview", out, img.size,
      "md5", hashlib.md5(out.read_bytes()).hexdigest())
print("families:", len({m['source']['base'] for m in mobs}),
      "floors:", sorted({m['source']['floor'] for m in mobs}))
