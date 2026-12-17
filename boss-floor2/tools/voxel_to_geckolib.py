#!/usr/bin/env python3
"""fix528: boss-voxel/1 JSON -> GeckoLib geo.json + palette atlas PNG (+ glowmask).

Usage:
  voxel_to_geckolib.py <model.voxel.json> <geo_out.json> <texture_out.png> \
      <glowmask_out.png> <geometry_id> <report_out.json>

Conversion rules
  * The voxel file stores only the outside-visible shell (surface voxels).
    The hidden interior is recovered by flood-filling the outside air; an
    interior cell is assigned to the bone of its nearest shell voxel (BFS).
  * Greedy merge per (bone, palette colour): a box grows over shell cells of
    the same bone + colour, and may pass through hidden interior cells of
    the same bone (they are never visible, so their colour is irrelevant).
    Shell cells already covered may be re-covered by a same-colour box
    (coplanar same-colour faces are invisible). Every shell voxel is
    covered by exactly the colour it had in the source -> art unchanged.
  * Axes: voxel x=right(+)/z=front(+) (character right at -x, faces +z);
    Bedrock/GeckoLib faces -Z with character right at +X, so the model is
    rotated 180 degrees about Y (no mirroring). 12 voxels per block ->
    16/12 px per voxel. Root pivot x/z is the model centre, feet at y=0.
  * Texture: one 8x8 cell per palette colour on a 64x64 atlas; every cube
    face samples the 4x4 centre of its colour cell (no bleeding). Glowing
    palette entries are also written to <name>_glowmask.png for GeckoLib's
    AutoGlowingGeoLayer.
"""
import json
import sys
from collections import deque

import numpy as np
from PIL import Image

CELL = 8
ATLAS = 64


def hex2rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def main():
    src, geo_out, tex_out, glow_out, geo_id, report_out = sys.argv[1:7]
    m = json.load(open(src))
    vpb = m.get("voxels_per_block", 12)
    s = 16.0 / vpb
    vox = np.array(m["voxels"], np.int32).reshape(-1, 4)
    vparts = np.array(m["voxel_parts"], np.int32)
    parts = m["parts"]
    palette = m["palette"]
    assert len(vparts) == len(vox), "voxel_parts must align with voxels"
    assert len(palette) <= (ATLAS // CELL) ** 2, "palette too large for atlas"

    nx, ny, nz = (int(vox[:, i].max()) + 1 for i in range(3))
    # padded grids (1-cell air border) for the outside flood fill
    col = np.full((nx + 2, ny + 2, nz + 2), -1, np.int16)
    prt = np.full((nx + 2, ny + 2, nz + 2), -1, np.int16)
    col[vox[:, 0] + 1, vox[:, 1] + 1, vox[:, 2] + 1] = vox[:, 3]
    prt[vox[:, 0] + 1, vox[:, 1] + 1, vox[:, 2] + 1] = vparts
    shell = col >= 0

    # outside air = air reachable from the border
    outside = np.zeros_like(shell)
    dq = deque([(0, 0, 0)])
    outside[0, 0, 0] = True
    dims = shell.shape
    nbrs = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
    while dq:
        x, y, z = dq.popleft()
        for dx, dy, dz in nbrs:
            a, b, c = x + dx, y + dy, z + dz
            if 0 <= a < dims[0] and 0 <= b < dims[1] and 0 <= c < dims[2] \
                    and not outside[a, b, c] and not shell[a, b, c]:
                outside[a, b, c] = True
                dq.append((a, b, c))
    interior = ~outside & ~shell

    # interior bone = nearest shell bone (multi-source BFS)
    dq = deque(zip(*np.nonzero(shell)))
    assigned = shell.copy()
    while dq:
        x, y, z = dq.popleft()
        for dx, dy, dz in nbrs:
            a, b, c = x + dx, y + dy, z + dz
            if 0 <= a < dims[0] and 0 <= b < dims[1] and 0 <= c < dims[2] \
                    and interior[a, b, c] and not assigned[a, b, c]:
                prt[a, b, c] = prt[x, y, z]
                assigned[a, b, c] = True
                dq.append((a, b, c))

    covered = np.zeros_like(shell)

    def ok(x, y, z, bone, colour):
        if prt[x, y, z] != bone:
            return False
        if interior[x, y, z]:
            return True
        return shell[x, y, z] and col[x, y, z] == colour

    boxes = {i: [] for i in range(len(parts))}
    order = np.argwhere(shell)
    # y-major then z then x so slabs stack vertically
    order = order[np.lexsort((order[:, 0], order[:, 2], order[:, 1]))]
    for x, y, z in order:
        if covered[x, y, z]:
            continue
        bone = int(prt[x, y, z])
        colour = int(col[x, y, z])
        x1 = x + 1
        while x1 < dims[0] and ok(x1, y, z, bone, colour):
            x1 += 1
        z1 = z + 1
        while z1 < dims[2] and all(ok(i, y, z1, bone, colour) for i in range(x, x1)):
            z1 += 1
        y1 = y + 1
        while y1 < dims[1] and all(ok(i, y1, k, bone, colour)
                                   for i in range(x, x1) for k in range(z, z1)):
            y1 += 1
        blk = (slice(x, x1), slice(y, y1), slice(z, z1))
        covered[blk] |= shell[blk] & (col[blk] == colour)
        # coords back to unpadded voxel space
        boxes[bone].append((x - 1, x1 - 1, y - 1, y1 - 1, z - 1, z1 - 1, colour))

    assert covered[shell].all()

    root = parts[0]["pivot"]
    cx, cz = root[0], root[2]

    def gx(vx):
        return round(-(vx - cx) * s, 4)

    def gy(vy):
        return round(vy * s, 4)

    def gz(vz):
        return round(-(vz - cz) * s, 4)

    def face_uv(colour):
        u = (colour % (ATLAS // CELL)) * CELL + 2
        v = (colour // (ATLAS // CELL)) * CELL + 2
        return {"uv": [u, v], "uv_size": [4, 4]}

    bones = []
    total = 0
    per_bone = {}
    for i, p in enumerate(parts):
        bone = {"name": p["name"],
                "pivot": [gx(p["pivot"][0]), gy(p["pivot"][1]), gz(p["pivot"][2])]}
        if p.get("parent"):
            bone["parent"] = p["parent"]
        cubes = []
        for x0, x1, y0, y1, z0, z1, colour in boxes[i]:
            f = face_uv(colour)
            cubes.append({
                "origin": [gx(x1), gy(y0), gz(z1)],
                "size": [round((x1 - x0) * s, 4), round((y1 - y0) * s, 4),
                         round((z1 - z0) * s, 4)],
                "uv": {k: dict(f) for k in
                       ("north", "south", "east", "west", "up", "down")},
            })
        if cubes:
            bone["cubes"] = cubes
        bones.append(bone)
        per_bone[p["name"]] = len(cubes)
        total += len(cubes)

    size_blocks = [nx / vpb, ny / vpb, nz / vpb]
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry." + geo_id,
                "texture_width": ATLAS,
                "texture_height": ATLAS,
                "visible_bounds_width": round(max(size_blocks[0], size_blocks[2]) + 2, 1),
                "visible_bounds_height": round(size_blocks[1] + 2, 1),
                "visible_bounds_offset": [0, round(size_blocks[1] / 2, 2), 0],
            },
            "bones": bones,
        }],
    }
    with open(geo_out, "w") as fh:
        json.dump(geo, fh, separators=(",", ":"))

    tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    for i, p in enumerate(palette):
        u = (i % (ATLAS // CELL)) * CELL
        v = (i // (ATLAS // CELL)) * CELL
        rgb = hex2rgb(p["rgb"])
        for a in range(u, u + CELL):
            for b in range(v, v + CELL):
                tex.putpixel((a, b), rgb + (255,))
                if p.get("glow"):
                    glow.putpixel((a, b), rgb + (255,))
    tex.save(tex_out)
    glow.save(glow_out)

    report = {
        "source": src,
        "geometry": "geometry." + geo_id,
        "shell_voxels": int(shell.sum()),
        "interior_voxels": int(interior.sum()),
        "cubes_total": total,
        "cubes_per_bone": per_bone,
        "bones": [p["name"] for p in parts],
        "size_blocks": [round(v, 2) for v in size_blocks],
        "atlas": [ATLAS, ATLAS],
        "palette_colours": len(palette),
        "glow_colours": [p["name"] for p in palette if p.get("glow")],
    }
    with open(report_out, "w") as fh:
        json.dump(report, fh, indent=2)
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
