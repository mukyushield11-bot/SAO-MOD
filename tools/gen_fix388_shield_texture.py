#!/usr/bin/env python3
"""fix388: リベレイターの盾テクスチャ修正.

Screenshot (first person, offhand idle): the shield reads as a thick
grey slab with black zigzag stripes down its edge, and the decorated
face is barely visible.

Causes found in the assets, not the pose (fix154 frontal plane):
1. liberator_shield_held.png keeps the source art's grey radial-burst
   background in the RGB of its transparent pixels (avg ~95,95,100;
   other held textures are cleaned to black).  Mipmapping averages
   that grey into the silhouette edge, so the rim fringes grey/black
   at gameplay distance.
2. The extruded strip elements sample their west/east/up/down side
   faces from interior texture columns (e.g. the red-cross column),
   stretched across the plate depth -- that is the striped slab.
3. Plate depth 0.64 (z 7.68..8.32) at FP scale 1.25 is very thick
   for a shield plate.

Fix:
- Dilate opaque colours into transparent pixels (alpha and opaque
  RGB untouched, asserted) so mip/edge sampling bleeds shield colour
  instead of the grey burst.
- Point every strip side face at a small uniform silver-rim patch of
  the same texture, so the plate edge renders as plain silver rim.
- Halve plate depth (z 7.84..8.16) in held + blocking models.
Display transforms (fix154 frontal / fix242 lowered blocking) and
the inventory icon are unchanged.  Idempotent.
"""
import json
from collections import deque
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

# Uniform silver rim patch in the held texture, in 0..16 UV space
# (pixels ~(307..313, 297..303) of 1024, colour ~(209,208,218)).
RIM_UV = [4.80, 4.65, 4.90, 4.75]
DEPTH_HALF = 0.16  # z 8 +/- 0.16 (was +/- 0.32)


def clean_transparent_rgb(im):
    """Fill transparent RGB with nearest opaque colour (BFS dilation)."""
    w, h = im.size
    px = im.load()
    dist = [[-1] * w for _ in range(h)]
    q = deque()
    for y in range(h):
        for x in range(w):
            if px[x, y][3] > 10:
                dist[y][x] = 0
                q.append((x, y))
    while q:
        x, y = q.popleft()
        r, g, b, _ = px[x, y]
        for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if 0 <= nx < w and 0 <= ny < h and dist[ny][nx] < 0:
                dist[ny][nx] = dist[y][x] + 1
                a = px[nx, ny][3]
                px[nx, ny] = (r, g, b, a)
                q.append((nx, ny))
    return im


def fix_model(name):
    path = MODEL / name
    model = json.loads(path.read_text())
    cur_half = max(abs(e[k][2] - 8) for e in model["elements"]
                   for k in ("from", "to"))
    factor = DEPTH_HALF / cur_half if cur_half > DEPTH_HALF else 1.0
    for el in model["elements"]:
        for key in ("from", "to"):
            z = el[key][2]
            el[key][2] = round(8 + (z - 8) * factor, 4)
        for face_name, face in el["faces"].items():
            if face_name in ("west", "east", "up", "down"):
                face["uv"] = list(RIM_UV)
    path.write_text(json.dumps(model, indent=2) + "\n")
    return model


def main():
    tex_path = TEX / "liberator_shield_held.png"
    before = Image.open(tex_path).convert("RGBA")
    alpha_before = before.getchannel("A").tobytes()
    opaque_before = [p for p in before.getdata() if p[3] > 10]

    # Idempotence guard: if transparent RGB already equals the dilated
    # result, rewriting yields identical bytes via the same BFS.
    after = clean_transparent_rgb(before.copy())
    assert after.getchannel("A").tobytes() == alpha_before, "alpha changed"
    assert [p for p in after.getdata() if p[3] > 10] == opaque_before, \
        "opaque pixels changed"
    after.save(tex_path)

    held = fix_model("liberator_shield_held.json")
    blocking = fix_model("liberator_shield_blocking.json")
    assert held["elements"] == blocking["elements"], "held/blocking drift"
    zs = [e[k][2] for e in held["elements"] for k in ("from", "to")]
    assert abs(min(zs) - (8 - DEPTH_HALF)) < 0.01, min(zs)
    assert abs(max(zs) - (8 + DEPTH_HALF)) < 0.01, max(zs)
    for e in held["elements"]:
        for fn, f in e["faces"].items():
            if fn in ("west", "east", "up", "down"):
                assert f["uv"] == RIM_UV
    print("fix388 shield texture/model ok")


if __name__ == "__main__":
    main()
