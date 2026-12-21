"""Builds resource-packs/NEXORA_Scoreboard.mcpack: transparent scoreboard + custom NEXORA wordmark glyphs.

Glyph page E1 (U+E100..): E100..E105 = N E X O R A, E106 = left sparkle, E107 = right sparkle.
Run: python3 resource-packs/build/make_scoreboard_pack.py   (needs Pillow, numpy)
"""
import io, math, zipfile, pathlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

S = 16            # supersampling: px per grid unit while drawing
CELL = 16         # final glyph cell, px
ROOT = pathlib.Path(__file__).resolve().parents[2]


def seg(p0, p1, w):
    """Flat-ended stroke between two points as a quad."""
    (x0, y0), (x1, y1) = p0, p1
    dx, dy = x1 - x0, y1 - y0
    n = math.hypot(dx, dy) or 1
    nx, ny = -dy / n * w / 2, dx / n * w / 2
    return [(x0 + nx, y0 + ny), (x1 + nx, y1 + ny), (x1 - nx, y1 - ny), (x0 - nx, y0 - ny)]


def mask_of(add, sub=(), erase=()):
    im = Image.new("L", (16 * S, 16 * S), 0)
    d = ImageDraw.Draw(im)
    for poly in add:
        d.polygon([(x * S, y * S) for x, y in poly], fill=255)
    for poly in list(sub) + list(erase):
        d.polygon([(x * S, y * S) for x, y in poly], fill=0)
    return im


def octagon(x0, y0, x1, y1, c):
    return [(x0 + c, y0), (x1 - c, y0), (x1, y0 + c), (x1, y1 - c), (x1 - c, y1), (x0 + c, y1), (x0, y1 - c), (x0, y0 + c)]


from PIL import ImageFont

FONT = "/usr/share/fonts/truetype/google-fonts/ofl/montserrat/Montserrat[wght].ttf"


def font_letters():
    """Letters from Montserrat ExtraBold, cut into mask form (supersampled 16x16-unit page)."""
    f = ImageFont.truetype(FONT, 11 * S)
    try:
        f.set_variation_by_axes([800])
    except Exception:
        pass
    out = {}
    for ch in "NEXORA":
        im = Image.new("L", (16 * S, 16 * S), 0)
        d = ImageDraw.Draw(im)
        bb = d.textbbox((0, 0), ch, font=f)
        w, h = bb[2] - bb[0], bb[3] - bb[1]
        d.text(((16 * S - w) / 2 - bb[0], (16 * S - h) / 2 - bb[1]), ch, font=f, fill=255)
        out[ch] = im
    return out


def letters():
    L = {}
    # N: two blades joined by a slash, the stems start at different heights
    L["N"] = mask_of([[(1.5, 14), (1.5, 3.4), (3.9, 2), (3.9, 14)],
                      [(12.1, 14), (12.1, 2), (14.5, 2), (14.5, 12.6)],
                      seg((4.7, 3.2), (11.5, 12.8), 2.5)])
    # E: stem + three bars with angled cuts, the middle one shorter
    L["E"] = mask_of([[(1.5, 2), (3.9, 2), (3.9, 14), (1.5, 14)],
                      [(4.6, 2), (14.3, 2), (12.7, 4.3), (4.6, 4.3)],
                      [(4.6, 6.8), (12, 6.8), (10.9, 9.1), (4.6, 9.1)],
                      [(4.6, 11.7), (14.5, 11.7), (14.5, 14), (4.6, 14)]])
    # X: four blades around an empty diamond
    c = (8, 8)
    arms = []
    for ex, ey in ((2, 2), (14, 2), (2, 14), (14, 14)):
        dx, dy = c[0] - ex, c[1] - ey
        n = math.hypot(dx, dy)
        arms.append(seg((ex, ey), (c[0] - dx / n * 1.7, c[1] - dy / n * 1.7), 2.7))
    L["X"] = mask_of(arms)
    # O: octagon ring with two stencil gaps
    L["O"] = mask_of([octagon(1.5, 2, 14.5, 14, 3.6)], sub=[octagon(4.1, 4.5, 11.9, 11.5, 1.6)],
                     erase=[seg((9.6, 1), (14.8, 6.2), 0.8)[:], seg((6.4, 15), (1.2, 9.8), 0.8)])
    # R: stem + angular bowl + sharp leg
    L["R"] = mask_of([[(1.5, 2), (3.9, 2), (3.9, 14), (1.5, 14)],
                      [(4.6, 2), (11.4, 2), (14.3, 4.6), (14.3, 6.6), (11.6, 9.2), (4.6, 9.2)],
                      seg((8.6, 10.2), (13.6, 14.6), 2.6)],
                     sub=[[(6.3, 4.3), (10.6, 4.3), (11.9, 5.6), (10.6, 6.9), (6.3, 6.9)]],
                     erase=[[(0, 14), (16, 14), (16, 16), (0, 16)]])
    # A: two blades with a floating diamond instead of a bar
    L["A"] = mask_of([seg((1.9, 14), (6.8, 2.6), 2.7), seg((14.1, 14), (9.2, 2.6), 2.7),
                      [(8, 6.6), (10.2, 9), (8, 11.4), (5.8, 9)]],
                     erase=[[(0, 14), (16, 14), (16, 16), (0, 16)]])
    return L


def star(scale):
    """A small diamond (reads better than a thin star at text size)."""
    r = 4.8 * scale
    return mask_of([[(8, 8 - r), (8 + r * 0.7, 8), (8, 8 + r), (8 - r * 0.7, 8)]])


STOPS = [(0.0, (34, 211, 238)), (0.42, (129, 140, 248)), (0.75, (192, 96, 250)), (1.0, (244, 114, 182))]


def grad(t):
    t = min(1, max(0, t))
    for (a, ca), (b, cb) in zip(STOPS, STOPS[1:]):
        if t <= b:
            k = (t - a) / (b - a)
            return tuple(ca[i] + (cb[i] - ca[i]) * k for i in range(3))
    return STOPS[-1][1]


LETTER_SCALE = 1.0   # letters are drawn at this fraction of the cell, so the title is text-sized
TOP = 0.0             # grid units from the top of the cell to the letters


def render(mask, t0, t1, flat=None, squeeze=1.0, scale=LETTER_SCALE):
    """mask (supersampled L) -> CELL x CELL pixel-crisp RGBA glyph: gradient fill, light top edge, dark drop shadow."""
    w0 = mask.width
    f = scale if scale else 1
    nw, nh = int(w0 * squeeze * f), int(mask.height * f)
    small = mask.resize((nw, nh), Image.LANCZOS)
    page = Image.new("L", (w0, mask.height), 0)
    page.paste(small, ((w0 - nw) // 2, int(TOP * S)))
    m = np.asarray(page, dtype=np.float32) / 255
    k = S * 16 // CELL
    cov = m.reshape(CELL, k, CELL, k).mean(axis=(1, 3))
    # smooth (anti-aliased) glyph: gradient fill, lighter top, soft violet drop shadow one pixel down-right
    cov = np.clip(cov * 1.15, 0, 1)
    rows = np.where((cov > 0.3).any(axis=1))[0]
    r0, r1 = (rows.min(), rows.max()) if len(rows) else (0, 1)
    rgb = np.zeros((CELL, CELL, 3), dtype=np.float32)
    for y in range(CELL):
        v = min(1.0, max(0.0, (y - r0) / max(1, r1 - r0)))
        for x in range(CELL):
            c = np.array(flat or grad(t0 + (t1 - t0) * (x + 0.5) / CELL), dtype=np.float32)
            c = c * (1 - 0.35 * max(0, 1 - v * 2.2)) + 255 * 0.35 * max(0, 1 - v * 2.2)
            c = c * (1 - 0.25 * max(0, v - 0.5) * 2) + np.array([90, 40, 170]) * 0.25 * max(0, v - 0.5) * 2
            rgb[y, x] = c
    sh = np.zeros_like(cov)
    sh[1:, 1:] = cov[:-1, :-1]
    sh_a = sh * 0.55
    sh_c = np.array([22, 10, 60], dtype=np.float32)
    a = cov + sh_a * (1 - cov)
    col = (rgb * cov[..., None] + sh_c * (sh_a * (1 - cov))[..., None]) / np.maximum(a, 1e-6)[..., None]
    out = np.dstack([np.clip(col, 0, 255), np.clip(a * 255, 0, 255)])
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def build_page():
    L = font_letters()
    order = "NEXORA"
    page = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    n = len(order)
    for i, ch in enumerate(order):
        g = render(L[ch], i / n, (i + 1) / n)
        page.paste(g, (i * CELL, 0))             # row 0: U+E100.. (page E1 starts at U+E100)
    page.paste(render(star(1.0), 0, 1, flat=(34, 211, 238), squeeze=1, scale=0.62), (6 * CELL, 0))
    page.paste(render(star(1.0), 0, 1, flat=(244, 114, 182), squeeze=1, scale=0.62), (7 * CELL, 0))
    return page


def pack_icon(page):
    ic = Image.new("RGBA", (256, 256), (14, 8, 36, 255))
    word = page.crop((0, 0, 6 * CELL, CELL)).resize((6 * CELL * 6, CELL * 6), Image.NEAREST)
    ic.alpha_composite(word, (256 // 2 - word.width // 2 + 0, 100))
    return ic


def png(im):
    b = io.BytesIO()
    im.save(b, "PNG")
    return b.getvalue()


def main():
    clean = ROOT / "resource-packs" / "NEXORA_Scoreboard_Clean"
    page = build_page()
    manifest = """{
  "format_version": 2,
  "header": {
    "name": "NEXORA Scoreboard",
    "description": "Прозрачный скорборд без номеров + кастомное название NEXORA",
    "uuid": "c7d2f1a4-3b58-4e0a-9f6e-1a2b3c4d5e61",
    "version": [1, 0, 0],
    "min_engine_version": [1, 20, 0]
  },
  "modules": [{"type": "resources", "uuid": "d8e3a2b5-4c69-4f1b-8a7f-2b3c4d5e6f72", "version": [1, 0, 0]}]
}
"""
    out = ROOT / "resource-packs" / "NEXORA_Scoreboard.mcpack"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("manifest.json", manifest)
        z.writestr("pack_icon.png", png(pack_icon(page)))
        z.writestr("ui/scoreboards.json", (clean / "ui" / "scoreboards.json").read_bytes())
        z.writestr("textures/ui/Black.png", (clean / "textures" / "ui" / "Black.png").read_bytes())
        z.writestr("textures/font/glyph_E1.png", png(page))
        z.writestr("font/glyph_E1.png", png(page))
        z.writestr("README.txt", "NEXORA Scoreboard 1.0.0\nПрозрачный фон скорборда, без красных номеров и название NEXORA кастомными буквами "
                   "(глифы U+E100..U+E107). Поставь пак в resource_packs.yml.\n")
    page.save("/tmp/glyph_E1.png")
    bg = Image.new("RGBA", (256, CELL), (60, 110, 60, 255))
    bg.alpha_composite(page.crop((0, 0, 256, CELL)))
    bg.resize((256 * 5, CELL * 5), Image.NEAREST).save("/tmp/word_preview.png")
    print("wrote", out, out.stat().st_size)


if __name__ == "__main__":
    main()
