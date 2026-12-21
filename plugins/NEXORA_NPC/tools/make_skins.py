# Generates 64x64 player skins for NEXORA_NPC. Needs Pillow + numpy.
import numpy as np, sys, os
from PIL import Image
rng = np.random.default_rng(7)
OUT = sys.argv[1] if len(sys.argv) > 1 else "."

def c(h): return np.array([int(h[i:i+2], 16) for i in (1, 3, 5)], float)

class Skin:
    def __init__(s): s.a = np.zeros((64, 64, 4), float)
    def rect(s, x, y, w, h, col, grad=0.18, noise=0.05, side=0.0):
        col = np.array(col, float)
        for j in range(h):
            for i in range(w):
                k = 1 + grad * (0.5 - j / max(1, h - 1)) + rng.normal(0, noise)
                k *= 1 - side * (abs(i - (w - 1) / 2) / max(1, w / 2))
                s.a[y + j, x + i] = (*np.clip(col * k, 0, 255), 255)
    def px(s, x, y, col): s.a[y, x] = (*col, 255)
    def img(s): return Image.fromarray(s.a.astype(np.uint8), "RGBA")

def box(s, x, y, w, h, d, col, top=None, **k):
    """Paint one cuboid in the classic skin layout: w wide, h high, d deep."""
    top = top if top is not None else col * 1.12
    s.rect(x + d, y, w, d, top, grad=0, **{a: b for a, b in k.items() if a != 'grad'})
    s.rect(x + d + w, y, w, d, col * 0.7, grad=0)
    s.rect(x, y + d, d, h, col * 0.85, **k)
    s.rect(x + d, y + d, w, h, col, **k)
    s.rect(x + d + w, y + d, d, h, col * 0.85, **k)
    s.rect(x + 2 * d + w, y + d, w, h, col * 0.78, **k)

def make(name, skin, hair, shirt, shirt2, pants, boots, trim, eyes, extra=None):
    s = Skin()
    skin, hair, shirt, shirt2, pants, boots, trim, eyes = map(c, (skin, hair, shirt, shirt2, pants, boots, trim, eyes))
    box(s, 0, 0, 8, 8, 8, skin, top=hair, grad=0.12)
    # hair: top, back and fringe
    s.rect(24, 8, 8, 8, hair, grad=0.25, noise=0.08)
    s.rect(8, 8, 8, 2, hair, noise=0.08); s.rect(8, 8, 1, 3, hair); s.rect(15, 8, 1, 3, hair)
    s.rect(0, 8, 8, 3, hair * 0.85); s.rect(16, 8, 8, 3, hair * 0.85)
    # face (front is x8..15, y8..15)
    s.px(9, 12, (255, 255, 255)); s.px(14, 12, (255, 255, 255))
    s.px(10, 12, eyes); s.px(13, 12, eyes); s.px(10, 11, hair * 0.9); s.px(13, 11, hair * 0.9)
    s.px(11, 14, skin * 0.72); s.px(12, 14, skin * 0.72)
    s.px(11, 13, skin * 0.9); s.px(12, 13, skin * 0.9)
    box(s, 16, 16, 8, 12, 4, shirt, grad=0.2)
    box(s, 40, 16, 4, 12, 4, shirt2, grad=0.2)
    box(s, 32, 48, 4, 12, 4, shirt2, grad=0.2)
    box(s, 0, 16, 4, 12, 4, pants, grad=0.2)
    box(s, 16, 48, 4, 12, 4, pants, grad=0.2)
    for ox, oy in ((0, 16), (16, 48)):          # boots
        for dx, w in ((0, 4), (4, 4), (8, 4), (12, 4)):
            s.rect(ox + dx, oy + 8, w, 4, boots, grad=0.25)
    for ox, oy in ((40, 16), (32, 48)):         # hands + cuffs
        for dx in (0, 4, 8, 12):
            s.rect(ox + dx, oy + 8, 4, 3, skin, grad=0.1)
            s.rect(ox + dx, oy + 7, 4, 1, trim)
    # trim: collar, belt, centre line on torso front/back
    s.rect(20, 20, 8, 1, trim, grad=0); s.rect(32, 20, 8, 1, trim, grad=0)
    s.rect(20, 26, 8, 2, trim, grad=0.1); s.rect(32, 26, 8, 2, trim, grad=0.1)
    s.rect(23, 21, 2, 5, trim * 0.85, grad=0.1)
    if extra: extra(s, skin, hair, shirt, shirt2, trim)
    s.img().save(os.path.join(OUT, name + ".png"))

def beard(s, skin, hair, *_):
    for x in range(10, 14): s.px(x, 14, tuple(hair * 0.9))
    s.px(9, 13, tuple(hair * 0.9)); s.px(14, 13, tuple(hair * 0.9))
def apron(s, skin, hair, shirt, shirt2, trim):
    s.rect(21, 22, 6, 6, c('#d8d2c0'), grad=0.1)
    s.rect(21, 22, 6, 1, c('#8a6b3b'), grad=0)
def glow(s, skin, hair, shirt, shirt2, trim):
    for x in (9, 10, 13, 14): s.px(x, 12, (120, 255, 255))
def shades(s, skin, hair, shirt, shirt2, trim):
    for x in range(9, 15): s.px(x, 12, (15, 15, 20))
    s.px(11, 12, (40, 40, 50)); s.px(12, 12, (40, 40, 50))

make("donate",    '#e8b690', '#17141f', '#3b1d6e', '#2f1758', '#1c1130', '#0f0a1a', '#f0c040', '#6a3bd0')
make("seller",    '#d9a47c', '#5a3a20', '#6a8a3a', '#7d5a30', '#4a3a28', '#2a1c10', '#8a6b3b', '#3a2a18', apron)
make("shop",      '#e3b08a', '#9a9a9a', '#2c5fa8', '#e8e8ee', '#2a3550', '#16181f', '#d8d8e0', '#2a4a7a', beard)
make("teleporter", '#e0b8a0', '#e8f0ff', '#0e7490', '#155e75', '#0c3a4a', '#08202a', '#5eead4', '#67e8f9', glow)
make("cases",     '#d6a07a', '#1a1a1a', '#a31d2b', '#7a1420', '#2a2020', '#120c0c', '#f0c040', '#222222', shades)
def farmer_hat(s, skin, hair, shirt, shirt2, trim):
    straw = c('#d9b45a')
    dark = c('#8a642c')
    # Straw hat brim and crown on the front and top of the head.
    s.rect(8, 8, 8, 2, straw, grad=0.08)
    s.rect(7, 9, 10, 1, dark, grad=0)
    s.rect(8, 10, 8, 1, straw, grad=0)
    s.rect(24, 0, 8, 8, straw, grad=0.08)
    s.rect(0, 0, 8, 2, straw, grad=0)
    # Work apron and a small leaf emblem.
    s.rect(21, 22, 6, 6, c('#d8d0b8'), grad=0.08)
    s.rect(23, 23, 2, 2, c('#3d8b42'), grad=0)

def helm(s, skin, hair, shirt, shirt2, trim):
    for y in range(8, 10):
        for x in range(8, 16): s.px(x, y, (150, 155, 165))
    for x in (8, 15):
        for y in range(10, 13): s.px(x, y, (150, 155, 165))
def hood(s, skin, hair, shirt, shirt2, trim):
    for y in range(8, 10):
        for x in range(8, 16): s.px(x, y, (30, 90, 50))
    for x in (8, 9, 14, 15):
        for y in range(10, 14): s.px(x, y, (30, 90, 50))
make("auction",  '#e0ad88', '#3a2a1a', '#7a4a14', '#5a3410', '#2a2218', '#140e08', '#f0c040', '#3a2a18', beard)
make("farmer",   '#e3b18a', '#5b3b20', '#4f7836', '#7c5a32', '#4a3825', '#25180e', '#d9b45a', '#342416', farmer_hat)
make("quests",   '#e6b99a', '#6b4a2a', '#2f6b3a', '#245530', '#2a3a2a', '#101810', '#d8c070', '#2a4a2a', hood)
make("arena",    '#d9a47c', '#2a1a14', '#6a6f7a', '#555a66', '#3a3a44', '#14141a', '#c0392b', '#802020', helm)
make("kits",     '#e3b08a', '#8a3a14', '#d9731a', '#b85a10', '#3a2a20', '#18100a', '#f6e0a0', '#6a3a14', apron)
def straw(s, skin, hair, shirt, shirt2, trim):
    straw_c = c('#d6b254')
    for x in range(8, 16):
        for y in (8, 9): s.px(x, y, tuple(np.clip(straw_c * (1 + rng.normal(0, .05)), 0, 255)))
    for x in (8, 9, 14, 15): s.px(x, 10, straw_c)
    for x in range(0, 24):
        for y in (8, 9):
            if 0 <= x < 8 or 16 <= x < 32: s.px(x, y, straw_c)
    s.rect(8, 0, 8, 8, c('#d6b254'), grad=0.15, noise=0.06)
    s.rect(24, 8, 8, 2, c('#d6b254'))
    # overalls: blue bib on torso front, straps and trousers
    s.rect(21, 23, 6, 5, c('#2b5aa8'), grad=0.18)
    s.rect(21, 21, 1, 2, c('#2b5aa8')); s.rect(26, 21, 1, 2, c('#2b5aa8'))
    s.px(22, 24, (230, 200, 90)); s.px(25, 24, (230, 200, 90))
    for x in range(32, 40): s.px(x, 27, (43, 90, 168))
make("farmer_v2", '#dcae88', '#6b4a2a', '#b5483a', '#9a3b30', '#2b5aa8', '#4a2e1a', '#d6b254', '#2a3a18', straw)
print("ok")
