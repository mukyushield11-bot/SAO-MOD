#!/usr/bin/env python3
"""fix477: An Incarnate of the Radius - voxel master -> baked quad mesh.

Master: ~/workspace/mobkit-boss-100/radius-reproduce/radius_voxels_side_top.npz
(spec: RADIUS_SPEC.md in the same folder; height 9.90 blocks, width 14.35,
depth 5.57 after Z x0.62; front silhouette/colours are the source of truth).

Pipeline (quality first, but the mesh is submitted through VertexConsumer
every frame, so quad count matters - existing incarnate.rig is 15.5k quads):
  1. downsample x/y by 3, z by 5 (z cells are 0.62-compressed, so this is
     isotropic in world units: ~0.144 blocks per cell, grid 100x69x38)
  2. binary closing 3x3x3 on occupancy (fills sculpt noise pinholes;
     opening was tested and erodes sword/wing tips - rejected)
  3. colour = mean of surface voxels in the cell, quantised to 5 bits/channel
  4. group by part id with priority thresholds (core / wing UL UR LL LR /
     arm+white sword / arm+black sword / glow orbs+eyes)
  5. hidden-face removal + greedy meshing per group/direction/colour

Output: client/RadiusMeshData.java with the quads bit-packed (7 bytes/quad),
gzipped and base64-embedded (text, so it pushes through the GitHub
integration - no binary upload needed), plus preview_fix477_radius.png
rasterised from the exact quads the game will draw.
"""
import base64
import gzip
import math
import os

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

ROOT = os.path.expanduser("~/workspace/minecraft-mod")
MASTER = os.path.expanduser(
    "~/workspace/mobkit-boss-100/radius-reproduce/radius_voxels_side_top.npz")
S = 9.90 / 207.0            # blocks per master cell
FX, FY, FZ = 3, 3, 5        # downsample factors
QBITS = 5                   # colour quantisation bits per channel

# group ids: 0 core, 1 wing upper-left, 2 wing upper-right,
# 3 wing lower-left, 4 wing lower-right, 5 arm+white sword (x<0),
# 6 arm+black sword (x>0), 7 glow (orbs/eyes)


def load_cells():
    d = np.load(MASTER)
    v = d["voxels"]
    xyz = v[:, :3].astype(np.int32)
    rgb = np.clip(v[:, 3:6], 0, 255)
    part = v[:, 6].astype(np.int32)
    x, y = xyz[:, 0], xyz[:, 1]
    grp = np.zeros(len(v), dtype=np.int32)
    m = part == 4
    grp[m & (x < 0) & (y >= 128)] = 1
    grp[m & (x > 0) & (y >= 128)] = 2
    grp[m & (x < 0) & (y < 128)] = 3
    grp[m & (x > 0) & (y < 128)] = 4
    grp[((part == 5) & (x < 0)) | (part == 7)] = 5
    grp[((part == 5) & (x > 0)) | (part == 8)] = 6
    grp[part == 9] = 7

    enc = ((xyz[:, 0].astype(np.int64) + 200) * 512 + xyz[:, 1]) * 512 \
        + (xyz[:, 2] + 200)
    occ = np.sort(enc)

    def has(dx, dy, dz):
        n = ((xyz[:, 0].astype(np.int64) + dx + 200) * 512
             + (xyz[:, 1] + dy)) * 512 + (xyz[:, 2] + dz + 200)
        i = np.minimum(np.searchsorted(occ, n), len(occ) - 1)
        return occ[i] == n

    surf = ~(has(1, 0, 0) & has(-1, 0, 0) & has(0, 1, 0)
             & has(0, -1, 0) & has(0, 0, 1) & has(0, 0, -1))

    cx = np.floor_divide(xyz[:, 0] + 150, FX)
    cy = np.floor_divide(xyz[:, 1] - 1, FY)
    cz = np.floor_divide(xyz[:, 2] + 109, FZ)
    key = (cx.astype(np.int64) * 512 + cy) * 512 + cz
    uniq, inv, counts = np.unique(key, return_inverse=True,
                                   return_counts=True)
    colsum = np.zeros((len(uniq), 3))
    colcnt = np.zeros(len(uniq))
    np.add.at(colsum, inv[surf], rgb[surf])
    np.add.at(colcnt, inv[surf], 1)
    allsum = np.zeros((len(uniq), 3))
    np.add.at(allsum, inv, rgb)
    col = np.where(colcnt[:, None] > 0,
                   colsum / np.maximum(colcnt, 1)[:, None],
                   allsum / counts[:, None])
    gcount = np.zeros((len(uniq), 8), dtype=np.int32)
    np.add.at(gcount, (inv, grp), 1)
    frac = gcount / counts[:, None]
    g = np.zeros(len(uniq), dtype=np.int32)
    for gi, thr in [(7, 0.12), (5, 0.25), (6, 0.25),
                    (1, 0.25), (2, 0.25), (3, 0.25), (4, 0.25)]:
        g[(frac[:, gi] >= thr) & (g == 0)] = gi
    coords = np.stack([uniq // (512 * 512), (uniq // 512) % 512,
                       uniq % 512], axis=1).astype(np.int32)

    # binary closing to fill sculpt pinholes; colour/group of filled
    # cells comes from the nearest original cell.
    dims = tuple(coords.max(axis=0) + 1)
    occg = np.zeros(dims, bool)
    occg[tuple(coords.T)] = True
    closed = ndimage.binary_closing(occg, structure=np.ones((3, 3, 3)))
    nc = np.argwhere(closed).astype(np.int32)
    _, inds = ndimage.distance_transform_edt(~occg, return_indices=True)
    lut = -np.ones(dims, dtype=np.int32)
    lut[tuple(coords.T)] = np.arange(len(coords))
    src = lut[tuple(inds[:, nc[:, 0], nc[:, 1], nc[:, 2]])]
    assert (src >= 0).all()
    col, grp = col[src], g[src]
    # Moving groups drop small stray components (<40 cells): sculpt
    # fragments classified as arm/wing would otherwise detach and
    # float when the group rotates. They become core. Larger
    # components stay - wing spikes and the swords are legitimately
    # disconnected from the arm in the master classification.
    structure = np.zeros((3, 3, 3), dtype=int)
    structure[1, 1, :] = structure[1, :, 1] = structure[:, 1, 1] = 1
    for gi in range(1, 7):
        mask = np.zeros(dims, bool)
        sel = grp == gi
        mask[tuple(nc[sel].T)] = True
        lab, n = ndimage.label(mask, structure=structure)
        if n <= 1:
            continue
        sizes = np.bincount(lab.ravel())
        sizes[0] = 0
        keep = sizes[lab[tuple(nc[sel].T)]] >= 40
        idx = np.where(sel)[0]
        grp[idx[~keep]] = 0
        print("group", gi, "components", n, "stray cells -> core",
              int((~keep).sum()))
    return nc, col, grp, dims


DIRS = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]


def greedy(coords, col, grp):
    from collections import defaultdict
    occ = ((coords[:, 0].astype(np.int64) + 10) * 512
           + (coords[:, 1] + 10)) * 512 + (coords[:, 2] + 10)
    occ_arr = np.sort(occ)
    q = col.astype(np.int32) >> (8 - QBITS)
    c = ((q[:, 0] << 16) | (q[:, 1] << 8) | q[:, 2]).astype(np.int64)
    key_base = grp.astype(np.int64) * (1 << 24) + c
    quads = []  # group, dir, plane, a, b, w, h, r5, g5, b5
    for di, (dx, dy, dz) in enumerate(DIRS):
        nenc = ((coords[:, 0].astype(np.int64) + dx + 10) * 512
                + (coords[:, 1] + dy + 10)) * 512 + (coords[:, 2] + dz + 10)
        idx = np.minimum(np.searchsorted(occ_arr, nenc), len(occ_arr) - 1)
        em = occ_arr[idx] != nenc
        axis = di // 2
        others = [a for a in range(3) if a != axis]
        planes = defaultdict(dict)
        for cc, k in zip(coords[em], key_base[em]):
            planes[int(cc[axis])][(int(cc[others[0]]),
                                   int(cc[others[1]]))] = int(k)
        for plane, grid in planes.items():
            used = set()
            for (a, b), k in list(grid.items()):
                if (a, b) in used:
                    continue
                w = 1
                while grid.get((a + w, b)) == k and (a + w, b) not in used:
                    w += 1
                h = 1
                while all(grid.get((a + i, b + h)) == k
                          and (a + i, b + h) not in used for i in range(w)):
                    h += 1
                for i in range(w):
                    for j in range(h):
                        used.add((a + i, b + j))
                colq = k & 0xFFFFFF
                quads.append((k >> 24, di, plane, a, b, w, h,
                              (colq >> 16) & 31, (colq >> 8) & 31, colq & 31))
    quads.sort(key=lambda t: t[0])
    return quads


def corner_world(axis, c):
    """World coordinate of a cell-corner index along one axis."""
    if axis == 0:
        return (c * FX - 150) * S
    if axis == 1:
        return c * FY * S
    return ((c * FZ - 93.5) * 0.62) * S


def quad_corners(quad):
    """4 world-space corners, wound so the normal points outward.
    RadiusMeshData.java implements the identical construction."""
    group, di, plane, a, b, w, h = quad[:7]
    axis = di // 2
    sign = 1 if di % 2 == 0 else -1
    others = [x for x in range(3) if x != axis]
    p = plane + (1 if sign > 0 else 0)
    pts = []
    for (u, v) in [(a, b), (a + w, b), (a + w, b + h), (a, b + h)]:
        cell = [0, 0, 0]
        cell[axis] = p
        cell[others[0]] = u
        cell[others[1]] = v
        pts.append(tuple(corner_world(ax, cell[ax]) for ax in range(3)))
    # winding check
    e1 = np.array(pts[1]) - np.array(pts[0])
    e2 = np.array(pts[3]) - np.array(pts[0])
    n = np.cross(e1, e2)
    if n[axis] * sign < 0:
        pts = [pts[0], pts[3], pts[2], pts[1]]
    return pts


def pack(quads):
    out = bytearray()
    for (g, di, plane, a, b, w, h, r, gg, bb) in quads:
        assert g < 8 and di < 6 and plane < 128 and a < 128 and b < 128 \
            and w < 128 and h < 128
        val = (g << 53) | (di << 50) | (plane << 43) | (a << 36) \
            | (b << 29) | (w << 22) | (h << 15) | (r << 10) | (gg << 5) | bb
        out += val.to_bytes(7, "big")
    return bytes(out)


def write_java(quads):
    raw = pack(quads)
    blob = base64.b64encode(gzip.compress(raw, 9, mtime=0)).decode()
    chunks = [blob[i:i + 30000] for i in range(0, len(blob), 30000)]
    counts = [0] * 8
    for q in quads:
        counts[q[0]] += 1
    starts = []
    acc = 0
    for c in counts:
        starts.append(acc)
        acc += c
    lines = []
    lines.append("package com.example.saomod.client;")
    lines.append("")
    lines.append("/**")
    lines.append(" * fix477: baked quad mesh for An Incarnate of the Radius,")
    lines.append(" * generated by tools/gen_fix477_radius.py from the voxel")
    lines.append(" * master (radius_voxels_side_top.npz, RADIUS_SPEC.md):")
    lines.append(" * downsampled 3/3/5 (isotropic after the Z x0.62 squash),")
    lines.append(" * binary-closed, greedy-meshed, colour-quantised to")
    lines.append(" * 5 bits/channel. %d quads in 8 groups (core / wing UL UR"
                 % len(quads))
    lines.append(" * LL LR / arm+white sword / arm+black sword / glow).")
    lines.append(" * Bit-packed 7 bytes/quad, gzipped, base64-embedded so")
    lines.append(" * no binary upload is needed. Client only.")
    lines.append(" */")
    lines.append("public final class RadiusMeshData {")
    lines.append("    public static final int QUADS = %d;" % len(quads))
    lines.append("    /** First quad index per group (quads are sorted). */")
    lines.append("    public static final int[] GROUP_START = {%s};"
                 % ", ".join(str(s) for s in starts))
    lines.append("    public static final int[] GROUP_COUNT = {%s};"
                 % ", ".join(str(c) for c in counts))
    lines.append("    /** xyz per vertex, 4 vertices per quad. */")
    lines.append("    public static final float[] VERTS = new float[QUADS * 12];")
    lines.append("    /** Packed 0xRRGGBB per quad, direction shading baked. */")
    lines.append("    public static final int[] COLORS = new int[QUADS];")
    lines.append("    /** Outward normal per quad. */")
    lines.append("    public static final float[] NORMALS = new float[QUADS * 3];")
    lines.append("")
    lines.append("    // Direction shading: vertex colours already carry the")
    lines.append("    // sculpt shading, so this is only a gentle form cue.")
    lines.append("    private static final float[] SHADE =")
    lines.append("            {0.86F, 0.86F, 1.04F, 0.55F, 1.0F, 0.72F};")
    lines.append("    private static final float S = 9.90F / 207.0F;")
    lines.append("")
    lines.append("    private static final String[] DATA = {")
    for ch in chunks:
        lines.append('            "%s",' % ch)
    lines.append("    };")
    lines.append("")
    lines.append("    static {")
    lines.append("        byte[] raw = decode();")
    lines.append("        for (int i = 0; i < QUADS; i++) {")
    lines.append("            long v = 0;")
    lines.append("            for (int j = 0; j < 7; j++) {")
    lines.append("                v = (v << 8) | (raw[i * 7 + j] & 0xFFL);")
    lines.append("            }")
    lines.append("            int dir = (int) (v >>> 50) & 7;")
    lines.append("            int plane = (int) (v >>> 43) & 127;")
    lines.append("            int a = (int) (v >>> 36) & 127;")
    lines.append("            int b = (int) (v >>> 29) & 127;")
    lines.append("            int w = (int) (v >>> 22) & 127;")
    lines.append("            int h = (int) (v >>> 15) & 127;")
    lines.append("            int r5 = (int) (v >>> 10) & 31;")
    lines.append("            int g5 = (int) (v >>> 5) & 31;")
    lines.append("            int b5 = (int) v & 31;")
    lines.append("            float shade = SHADE[dir];")
    lines.append("            int r = Math.min(255, (int) (((r5 << 3) | (r5 >> 2)) * shade));")
    lines.append("            int g = Math.min(255, (int) (((g5 << 3) | (g5 >> 2)) * shade));")
    lines.append("            int bl = Math.min(255, (int) (((b5 << 3) | (b5 >> 2)) * shade));")
    lines.append("            COLORS[i] = (r << 16) | (g << 8) | bl;")
    lines.append("            int axis = dir / 2;")
    lines.append("            int sign = dir % 2 == 0 ? 1 : -1;")
    lines.append("            NORMALS[i * 3 + axis] = sign;")
    lines.append("            int uAxis = axis == 0 ? 1 : 0;")
    lines.append("            int vAxis = axis == 2 ? 1 : 2;")
    lines.append("            int p = plane + (sign > 0 ? 1 : 0);")
    lines.append("            int[][] uv = {{a, b}, {a + w, b},")
    lines.append("                    {a + w, b + h}, {a, b + h}};")
    lines.append("            // Winding: flip for -x/+y/-z so normals face out")
    lines.append("            // (asserted against the generator's cross product).")
    lines.append("            boolean flip = dir == 1 || dir == 2 || dir == 5;")
    lines.append("            for (int k = 0; k < 4; k++) {")
    lines.append("                int[] corner = uv[flip ? (k == 1 ? 3 : k == 3 ? 1 : k) : k];")
    lines.append("                int[] cell = new int[3];")
    lines.append("                cell[axis] = p;")
    lines.append("                cell[uAxis] = corner[0];")
    lines.append("                cell[vAxis] = corner[1];")
    lines.append("                VERTS[i * 12 + k * 3] = cornerWorld(0, cell[0]);")
    lines.append("                VERTS[i * 12 + k * 3 + 1] = cornerWorld(1, cell[1]);")
    lines.append("                VERTS[i * 12 + k * 3 + 2] = cornerWorld(2, cell[2]);")
    lines.append("            }")
    lines.append("        }")
    lines.append("    }")
    lines.append("")
    lines.append("    private static float cornerWorld(int axis, int c) {")
    lines.append("        return switch (axis) {")
    lines.append("            case 0 -> (c * 3 - 150) * S;")
    lines.append("            case 1 -> c * 3 * S;")
    lines.append("            default -> (float) ((c * 5 - 93.5) * 0.62) * S;")
    lines.append("        };")
    lines.append("    }")
    lines.append("")
    lines.append("    private static byte[] decode() {")
    lines.append("        try {")
    lines.append("            byte[] gz = java.util.Base64.getDecoder()")
    lines.append("                    .decode(String.join(\"\", DATA));")
    lines.append("            try (java.io.InputStream in =")
    lines.append("                    new java.util.zip.GZIPInputStream(")
    lines.append("                            new java.io.ByteArrayInputStream(gz))) {")
    lines.append("                return in.readAllBytes();")
    lines.append("            }")
    lines.append("        } catch (java.io.IOException e) {")
    lines.append("            throw new IllegalStateException(e);")
    lines.append("        }")
    lines.append("    }")
    lines.append("")
    lines.append("    private RadiusMeshData() {")
    lines.append("    }")
    lines.append("}")
    path = os.path.join(
        ROOT, "src/main/java/com/example/saomod/client/RadiusMeshData.java")
    with open(path, "w") as f:
        f.write("\n".join(lines) + "\n")
    return path, len(raw), len(blob)


# ---- preview rasteriser (same quads, same group transforms as renderer) ----
PIVOTS = {1: (-2.46, 6.74, 0.46), 2: (2.51, 6.74, 0.46),
          3: (-2.46, 5.69, 0.46), 4: (2.51, 5.69, 0.46),
          5: (-3.13, 5.50, 1.63), 6: (3.18, 5.50, 1.63)}
SHADE = [0.86, 0.86, 1.04, 0.55, 1.0, 0.72]


def rot(pt, pivot, ax, ay, az):
    x, y, z = pt[0] - pivot[0], pt[1] - pivot[1], pt[2] - pivot[2]
    cx, sx = math.cos(ax), math.sin(ax)
    y, z = y * cx - z * sx, y * sx + z * cx
    cy, sy = math.cos(ay), math.sin(ay)
    x, z = x * cy + z * sy, -x * sy + z * cy
    cz, sz = math.cos(az), math.sin(az)
    x, y = x * cz - y * sz, x * sz + y * cz
    return (x + pivot[0], y + pivot[1], z + pivot[2])


def preview(quads):
    # poses: (label, {group: (ax, ay, az)})
    flap = 0.14
    idle = {1: (0, 0, -flap), 2: (0, 0, flap), 3: (0, 0, -flap * 0.7),
            4: (0, 0, flap * 0.7)}
    cross = dict(idle)
    cross[5] = (-0.55, 0, 0.85)    # white arm slashed inward/forward
    cross[6] = (-0.55, 0, -0.85)   # black arm slashed inward/forward
    views = [("FRONT idle", 0, idle), ("BACK idle", 180, idle),
             ("SIDE idle", 90, idle), ("DIAG combo-cross", 35, cross)]
    cell_w, cell_h, scale = 460, 380, 30
    img = Image.new("RGB", (cell_w * 2, cell_h * 2 + 30), (12, 12, 20))
    dr = ImageDraw.Draw(img)
    dr.text((12, 8), "fix477 Radius baked mesh preview "
            "(%d quads, rasterised from the shipped quads)" % len(quads),
            fill=(230, 230, 240))
    for vi, (label, yaw_deg, pose) in enumerate(views):
        ox = (vi % 2) * cell_w + cell_w // 2
        oy = 30 + (vi // 2) * cell_h + cell_h - 40
        yaw = math.radians(yaw_deg)
        polys = []
        for quad in quads:
            g, di = quad[0], quad[1]
            pts = quad_corners(quad)
            if g in pose:
                pts = [rot(p, PIVOTS[g], *pose[g]) for p in pts]
            # rotate around Y: front (+Z) toward viewer at yaw 0
            rp = []
            for (x, y, z) in pts:
                rx = x * math.cos(yaw) - z * math.sin(yaw)
                rz = x * math.sin(yaw) + z * math.cos(yaw)
                rp.append((rx, y, rz))
            depth = sum(p[2] for p in rp) / 4
            r5, g5, b5 = quad[7], quad[8], quad[9]
            sh = SHADE[di]
            col = tuple(min(255, int((((c << 3) | (c >> 2))) * sh))
                        for c in (r5, g5, b5))
            polys.append((depth, rp, col))
        polys.sort(key=lambda t: t[0])
        for depth, rp, col in polys:
            poly = [(ox + p[0] * scale, oy - p[1] * scale) for p in rp]
            dr.polygon(poly, fill=col)
        dr.text((ox - cell_w // 2 + 12, oy - cell_h + 48), label,
                fill=(200, 200, 215))
    path = os.path.join(ROOT, "preview_fix477_radius.png")
    img.save(path)
    return path


def main():
    coords, col, grp, dims = load_cells()
    quads = greedy(coords, col, grp)
    counts = [0] * 8
    for q in quads:
        counts[q[0]] += 1
    print("grid", dims, "cells", len(coords), "quads", len(quads),
          "per-group", counts)
    # winding flip table must match RadiusMeshData.java
    flips = set()
    for di in range(6):
        axis = di // 2
        sign = 1 if di % 2 == 0 else -1
        others = [x for x in range(3) if x != axis]
        pts = []
        for (u, v) in [(0, 0), (1, 0), (1, 1), (0, 1)]:
            cell = [0, 0, 0]
            cell[axis] = 1 if sign > 0 else 0
            cell[others[0]] = u
            cell[others[1]] = v
            pts.append(np.array([corner_world(ax, cell[ax])
                                 for ax in range(3)]))
        n = np.cross(pts[1] - pts[0], pts[3] - pts[0])
        if n[axis] * sign < 0:
            flips.add(di)
    print("flip dirs", sorted(flips))
    assert flips == {1, 2, 5}, flips
    # bounds
    xs = [corner_world(0, 0), corner_world(0, dims[0])]
    ys = [corner_world(1, 0), corner_world(1, dims[1])]
    zs = [corner_world(2, 0), corner_world(2, dims[2])]
    print("bounds x %.2f..%.2f y %.2f..%.2f z %.2f..%.2f"
          % (xs[0], xs[1], ys[0], ys[1], zs[0], zs[1]))
    path, raw_len, blob_len = write_java(quads)
    print("wrote", path, "raw", raw_len, "base64", blob_len)
    print("wrote", preview(quads))


if __name__ == "__main__":
    main()
