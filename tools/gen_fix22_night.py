"""fix22: night sky sword held texture from user full-view image.
Mirror to texture convention (grip bottom-left, tip top-right),
strip cyan fringe, fit into 512x512 transparent canvas."""
from PIL import Image
import numpy as np, os

SRC = '/home/hatch/workspace/user/media_library/image/image-87c4122c.png'
DST = 'src/main/resources/assets/saomod/textures/item/night_sky_sword_held.png'

im = Image.open(SRC).convert('RGBA')
a = np.array(im).astype(np.int16)
r, g, b, al = a[:,:,0], a[:,:,1], a[:,:,2], a[:,:,3]
# Cyan fringe pixels (bright cyan, not part of the blade edge glow which
# is pale blue-white): kill alpha where strongly cyan and semi-transparent
# or at the silhouette edge.
cyan = (g > 140) & (b > 140) & (r < g - 60) & (r < 130)
al2 = al.copy()
al2[cyan & (al < 250)] = 0
# Erode remaining cyan edge pixels: cyan with a transparent neighbour.
pad = np.pad(al2 > 0, 1)
edge = ~(pad[:-2,1:-1] & pad[2:,1:-1] & pad[1:-1,:-2] & pad[1:-1,2:])
al2[cyan & edge] = 0
a[:,:,3] = al2
im = Image.fromarray(a.astype(np.uint8), 'RGBA')
im = im.crop(im.getchannel('A').getbbox())
im = im.transpose(Image.FLIP_LEFT_RIGHT)  # tip -> top-right
canvas = Image.new('RGBA', (512, 512), (0, 0, 0, 0))
scale = min(500 / im.width, 500 / im.height)
nw, nh = round(im.width * scale), round(im.height * scale)
im = im.resize((nw, nh), Image.LANCZOS)
canvas.alpha_composite(im, ((512 - nw) // 2, (512 - nh) // 2))
os.makedirs(os.path.dirname(DST), exist_ok=True)
canvas.save(DST)
print(DST, canvas.size)
