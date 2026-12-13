#!/usr/bin/env python3
"""
NEXORA_Artifacts: генератор скинов.

Из списка тем (THEMES) и типов предметов (KINDS) делает:
  1. PNG-текстуры 128x128 (объёмное освещение, свечение, без обводки) для каждой пары «тема x тип» (мечи, сферы, талисманы, зелья);
  2. ресурспак NEXORA_Artifact_Skins.mcpack;
  3. Java-файл SkinItems.java с кастомными предметами nexora:sk_<тема>_<тип>.

Нужны Pillow, numpy и scipy. Запуск из корня репозитория:
    python3 resource-packs/build/make_artifact_skins.py

Чтобы добавить новый скин, допиши тему в THEMES и запусти скрипт ещё раз.
Не забудь добавить её же в plugins/NEXORA_Artifacts/src/ru/nexora/artifacts/Skins.java (каталог).
"""
import json
import math
import os
import sys
import zipfile

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
PLUGIN = os.path.join(ROOT, "plugins", "NEXORA_Artifacts")
JAVA_OUT = os.path.join(PLUGIN, "src", "ru", "nexora", "artifacts", "SkinItems.java")
PACK_NAME = "NEXORA_Artifact_Skins.mcpack"
PACK_OUTS = [os.path.join(PLUGIN, "runtime", PACK_NAME), os.path.join(ROOT, "resource-packs", PACK_NAME)]

import numpy as np
from scipy import ndimage as ndi

N = 128        # итоговый размер иконки
W = 384        # рабочее разрешение (x3)

# kind -> (суффикс id, русское название, размер стопки)
KINDS = {
    "sword":    ("sword",  "Меч",      1),
    "sphere":   ("orb",    "Сфера",    1),
    "talisman": ("totem",  "Талисман", 1),
    "potion":   ("potion", "Зелье",   16),
}

# blade — цвет металла (у острия светлее), metal — оправа, accent — свечение, core — раскалённая сердцевина
THEMES = [
    dict(id="glacier", name="Ледник", blade=((214, 240, 255), (120, 182, 232)), metal=(150, 176, 204),
         dark=(18, 46, 78), accent=(110, 220, 255), core=(235, 255, 255), motif="ice"),
    dict(id="inferno", name="Инферно", blade=((92, 78, 78), (42, 34, 36)), metal=(96, 64, 52),
         dark=(40, 10, 4), accent=(255, 104, 24), core=(255, 214, 120), motif="lava"),
    dict(id="toxin", name="Токсин", blade=((112, 132, 112), (52, 68, 54)), metal=(74, 96, 76),
         dark=(8, 36, 14), accent=(118, 255, 64), core=(226, 255, 170), motif="acid"),
    dict(id="void", name="Бездна", blade=((64, 46, 98), (16, 10, 30)), metal=(52, 40, 80),
         dark=(8, 2, 22), accent=(184, 84, 255), core=(244, 204, 255), motif="void"),
    dict(id="solar", name="Солнечное золото", blade=((255, 240, 170), (226, 158, 46)), metal=(232, 172, 62),
         dark=(70, 38, 4), accent=(255, 196, 64), core=(255, 255, 232), motif="sun"),
]


# ------------------------------------------------------------------------------------------ engine
def col(c):
    return np.array(c, np.float32) / 255.0


def lerp(a, b, t):
    t = np.asarray(t, np.float32)
    return a + (b - a) * t[..., None] if t.ndim else a + (b - a) * t


def grid(size):
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    return xx, yy


def pil_mask(size, fn):
    m = Image.new("L", (size, size), 0)
    fn(ImageDraw.Draw(m))
    return ndi.gaussian_filter(np.asarray(m, np.float32) / 255.0, 0.8)


def fbm(size, seed, base=4, octaves=5, persistence=0.5):
    rng = np.random.default_rng(seed)
    out = np.zeros((size, size), np.float32)
    amp, tot = 1.0, 0.0
    for o in range(octaves):
        n = base * 2 ** o
        g = rng.random((n + 1, n + 1)).astype(np.float32)
        z = ndi.zoom(g, size / n, order=3)[:size, :size]
        out += amp * z
        tot += amp
        amp *= persistence
    out /= tot
    return (out - out.min()) / max(1e-6, out.max() - out.min())


class Layer:
    """Предумноженный RGBA в float: rgb уже умножен на a."""

    def __init__(self, size):
        self.rgb = np.zeros((size, size, 3), np.float32)
        self.a = np.zeros((size, size), np.float32)

    def over(self, rgb, a):
        a = np.clip(a, 0, 1)
        self.rgb = np.clip(rgb, 0, 1.6) * a[..., None] + self.rgb * (1 - a)[..., None]
        self.a = a + self.a * (1 - a)

    def add(self, rgb, strength=1.0):
        """Светящийся слой: добавляется к цвету и немного к непрозрачности."""
        self.rgb = self.rgb + rgb * strength
        self.a = np.clip(np.maximum(self.a, np.clip(rgb.max(axis=2) * strength, 0, 1)), 0, 1)

    def bloom(self, emissive, tint, power=1.0):
        e = emissive * tint
        halo = ndi.gaussian_filter(e, (8, 8, 0)) * 0.9 + ndi.gaussian_filter(e, (22, 22, 0)) * 0.9
        self.add(halo, power)

    def image(self):
        a = np.clip(self.a, 0, 1)
        rgb = np.clip(self.rgb, 0, 1)
        px = np.dstack([rgb, a])
        return Image.frombytes("RGBa", (self.a.shape[1], self.a.shape[0]), (px * 255).astype(np.uint8).tobytes())


def normals_from_height(h, k=1.0):
    gy, gx = np.gradient(h)
    nx, ny, nz = -gx * k, -gy * k, np.ones_like(h)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    return nx * inv, ny * inv, nz * inv


LIGHT = np.array([-0.55, -0.65, 0.52], np.float32)
LIGHT /= np.linalg.norm(LIGHT)
HALF = LIGHT + np.array([0, 0, 1.0], np.float32)
HALF /= np.linalg.norm(HALF)


def shade(nx, ny, nz, albedo, amb=0.32, dif=0.9, spec=0.5, shin=34, tint=None):
    d = np.clip(nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2], 0, 1)
    s = np.clip(nx * HALF[0] + ny * HALF[1] + nz * HALF[2], 0, 1) ** shin
    spec_col = 1.0 if tint is None else tint
    return albedo * (amb + dif * d)[..., None] + (spec * s)[..., None] * spec_col


def lit(height, albedo, k=1.0, **kw):
    nx, ny, nz = normals_from_height(height, k)
    return shade(nx, ny, nz, albedo, **kw)


def sphere_normals(xx, yy, cx, cy, radius):
    dx, dy = (xx - cx) / radius, (yy - cy) / radius
    r2 = dx * dx + dy * dy
    nz = np.sqrt(np.clip(1 - r2, 0, 1))
    return dx, dy, nz, r2


def disc(xx, yy, cx, cy, radius, soft=1.2):
    return np.clip((radius - np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)) / soft + 0.5, 0, 1)


def sparkles(layer, size, seed, count, color, minr=2.0, maxr=5.0, avoid=None):
    rng = np.random.default_rng(seed)
    xx, yy = grid(size)
    e = np.zeros((size, size, 3), np.float32)
    for _ in range(count):
        x, y = rng.uniform(0.08, 0.92, 2) * size
        r = rng.uniform(minr, maxr)
        if avoid is not None and avoid(x, y):
            continue
        # четырёхлучевая звёздочка
        sx = np.exp(-(((xx - x) / (r * 2.4)) ** 2 + ((yy - y) / (r * .55)) ** 2))
        sy = np.exp(-(((xx - x) / (r * .55)) ** 2 + ((yy - y) / (r * 2.4)) ** 2))
        e += np.clip(sx + sy, 0, 1)[..., None] * color
    layer.add(np.clip(e, 0, 1), 1.0)


def finish(img, crop=None):
    img = img.convert("RGBA")
    if crop:
        img = img.crop(crop)
    return img.resize((N, N), Image.LANCZOS)


# ------------------------------------------------------------------------------------------ sword
def draw_sword(t):
    C = 560
    xx, yy = grid(C)
    cx = C / 2
    dx = xx - cx
    L = Layer(C)
    accent, core = col(t["accent"]), col(t["core"])
    top, bot = col(t["blade"][0]), col(t["blade"][1])
    metal = col(t["metal"])
    emis = np.zeros((C, C, 3), np.float32)

    # ---- клинок
    tip, y_guard = 16, 372
    half = np.clip((yy - tip) / 100.0, 0, 1) * 36.0
    inside = ((yy >= tip) & (yy <= y_guard)).astype(np.float32)
    bmask = ndi.gaussian_filter(inside * (np.abs(dx) <= half), 0.8)
    ridge = np.clip(1 - np.abs(dx) / np.maximum(half, 1), 0, 1)
    edge = np.clip((half - np.abs(dx)) / 8.0, 0, 1)
    groove_y = np.clip((yy - 150) / 30.0, 0, 1) * np.clip((y_guard - 26 - yy) / 30.0, 0, 1)
    groove = np.exp(-(dx / 6.5) ** 2) * groove_y
    height = ridge * 15 + edge * 5 - groove * 9
    grain = (fbm(C, 7, base=24, octaves=2) - 0.5) * 0.10
    along = np.clip((yy - tip) / (y_guard - tip), 0, 1)
    alb = lerp(top, bot, along ** 0.8) * (1 + grain[..., None])
    if t["motif"] == "ice":
        frost = fbm(C, 11, base=6, octaves=5)
        alb = lerp(alb, col((246, 252, 255)), np.clip((frost - 0.55) * 2.4, 0, 1) * (1 - ridge * .4))
    blade = lit(height, alb, k=1.15, spec=0.95, shin=26, tint=lerp(col((255, 255, 255)), metal, 0.25))
    L.over(blade, bmask)

    # ---- свечение клинка по теме
    gl = groove / max(1e-6, groove.max())
    m = t["motif"]
    if m == "lava":
        v = np.abs(fbm(C, 21, base=5, octaves=5) * 2 - 1)
        veins = np.clip((0.26 - v) / 0.26, 0, 1) ** 1.3 * bmask * np.clip(0.55 + along * 0.7, 0, 1)
        emis += accent * veins[..., None] * 1.5 + core * (veins ** 3)[..., None] * 1.2
        emis += accent * gl[..., None] * 1.0
    elif m == "ice":
        emis += core * gl[..., None] * 0.9 + accent * (gl ** 2)[..., None] * 0.6
        streak = np.clip((fbm(C, 5, base=3, octaves=3) - 0.62) * 5, 0, 1) * bmask * (1 - ridge)
        emis += accent * streak[..., None] * 0.35
    elif m == "acid":
        emis += accent * gl[..., None] * 1.5 + core * (gl ** 3)[..., None]
        for (bx, by, br) in ((cx - 4, 210, 4), (cx + 3, 262, 3), (cx - 2, 312, 3.5)):
            emis += core * disc(xx, yy, bx, by, br, 1.0)[..., None] * 0.9
    elif m == "void":
        band = np.clip((10 - (half - np.abs(dx))) / 10.0, 0, 1) * bmask
        emis += accent * band[..., None] * 1.1 + accent * gl[..., None] * 0.9
        rng = np.random.default_rng(33)
        for _ in range(26):
            sx = cx + rng.uniform(-24, 24)
            sy = rng.uniform(70, 350)
            if abs(sx - cx) < half[int(sy), 0] - 3:
                emis += core * disc(xx, yy, sx, sy, rng.uniform(1.2, 2.4), 1.0)[..., None]
    else:  # sun
        emis += core * gl[..., None] * 1.7 + accent * (gl ** 0.6)[..., None] * 0.7
        tipglow = np.exp(-((yy - tip - 30) / 50.0) ** 2) * np.exp(-(dx / 22.0) ** 2)
        emis += core * tipglow[..., None] * 0.5

    # ---- рукоять и навершие
    grip_m = pil_mask(C, lambda d: d.rounded_rectangle([cx - 16, 400, cx + 16, 494], radius=8, fill=255))
    stripe = np.sin((yy + dx * 0.9) / 5.2)
    g_h = ndi.gaussian_filter(grip_m, 3) * 14 + np.clip(stripe, 0, 1) * 3 * grip_m
    g_alb = lerp(col((58, 38, 30)), col((24, 16, 14)), np.clip((stripe + 1) / 2, 0, 1) * 0.6)
    grip = lit(g_h, g_alb, k=1.2, spec=0.25, shin=14)
    L.over(grip, grip_m)

    pcx, pcy, pr = cx, 514, 25
    pnx, pny, pnz, _ = sphere_normals(xx, yy, pcx, pcy, pr)
    pm = disc(xx, yy, pcx, pcy, pr)
    pom = shade(pnx, pny, pnz, np.ones((C, C, 3), np.float32) * metal, spec=0.9, shin=22)
    L.over(pom, pm)
    gem_m = disc(xx, yy, pcx, pcy + 1, 9)
    gnx, gny, gnz, _ = sphere_normals(xx, yy, pcx, pcy + 1, 10)
    L.over(shade(gnx, gny, gnz, np.ones((C, C, 3), np.float32) * accent, amb=0.5, spec=1.0, shin=14), gem_m)
    emis += accent * gem_m[..., None] * 0.8

    # ---- гарда
    def guard_poly(d):
        d.polygon([(cx - 138, 400), (cx - 108, 372), (cx - 40, 364), (cx, 358), (cx + 40, 364), (cx + 108, 372),
                   (cx + 138, 400), (cx + 104, 410), (cx + 40, 404), (cx, 408), (cx - 40, 404), (cx - 104, 410)],
                  fill=255)

    gmask = pil_mask(C, guard_poly)
    gh = ndi.gaussian_filter(gmask, 5) * 26
    gn = (fbm(C, 3, base=30, octaves=2) - 0.5) * 0.12
    galb = lerp(metal * 0.8, metal * 1.25, np.clip(1 - np.abs(dx) / 140.0, 0, 1)) * (1 + gn[..., None])
    guard = lit(gh, galb, k=1.1, spec=1.0, shin=24, tint=lerp(col((255, 255, 255)), metal, 0.3))
    L.over(guard, gmask)
    # накладка-канал по гарде
    chan = pil_mask(C, lambda d: d.rounded_rectangle([cx - 94, 384, cx + 94, 391], radius=3, fill=255))
    L.over(np.ones((C, C, 3), np.float32) * (metal * 0.18), chan * 0.8 * gmask)
    emis += accent * (chan * gmask)[..., None] * 0.35
    # камень в центре гарды
    gcx, gcy, gr = cx, 386, 22
    snx, sny, snz, r2 = sphere_normals(xx, yy, gcx, gcy, gr)
    sm = disc(xx, yy, gcx, gcy, gr)
    ring = disc(xx, yy, gcx, gcy, gr + 6) - sm
    L.over(shade(*normals_from_height(ndi.gaussian_filter(ring, 2) * 10), np.ones((C, C, 3), np.float32) * metal * 1.1,
                 spec=0.8), ring)
    facet = 0.65 + 0.35 * np.cos(np.arctan2(sny, snx) * 3 - 0.9)
    gem = (accent * 0.55 + core * 0.15) * facet[..., None] * (0.55 + 0.6 * snz)[..., None]
    gem = shade(snx, sny, snz, np.ones((C, C, 3), np.float32) * accent * 0.9, amb=0.45, spec=1.2, shin=16) * 0.7 + gem * 0.5
    L.over(gem, sm)
    emis += (accent * 0.9 + core * 0.4) * (sm * snz ** 2)[..., None] * 1.0

    # ---- особенности темы вокруг гарды
    if m == "ice":
        rng = np.random.default_rng(9)
        for sx, base in ((-70, 1), (-48, 1), (50, 1), (72, 1)):
            h = rng.uniform(30, 60)
            shard = pil_mask(C, lambda d, sx=sx, h=h: d.polygon(
                [(cx + sx - 8, 366), (cx + sx, 366 - h), (cx + sx + 8, 366)], fill=255))
            sh = lit(ndi.gaussian_filter(shard, 2) * 16, np.ones((C, C, 3), np.float32) * col((200, 236, 255)),
                     k=1.2, spec=1.0, shin=18)
            L.over(sh, shard * 0.92)
            emis += accent * shard[..., None] * 0.25
    elif m == "lava":
        for sx in (-110, 110):
            fl = pil_mask(C, lambda d, sx=sx: d.polygon(
                [(cx + sx - 7, 388), (cx + sx, 358), (cx + sx + 7, 388)], fill=255))
            emis += (accent * 0.9 + core * 0.4) * fl[..., None]
    elif m == "sun":
        for i in range(8):
            a = i * math.pi / 4 + math.pi / 8
            ray = pil_mask(C, lambda d, a=a: d.polygon(
                [(gcx + math.cos(a - .12) * 28, gcy + math.sin(a - .12) * 28),
                 (gcx + math.cos(a) * 48, gcy + math.sin(a) * 48),
                 (gcx + math.cos(a + .12) * 28, gcy + math.sin(a + .12) * 28)], fill=255))
            emis += core * ray[..., None] * 0.8
    elif m == "acid":
        for sx, ln in ((-60, 38), (24, 26), (70, 32)):
            dr = pil_mask(C, lambda d, sx=sx, ln=ln: (d.line([(cx + sx, 408), (cx + sx, 408 + ln)], fill=255, width=4),
                                                    d.ellipse([cx + sx - 5, 408 + ln - 4, cx + sx + 5, 408 + ln + 8], fill=255)))
            emis += (accent * 0.9) * dr[..., None] * 0.9
    elif m == "void":
        rng = np.random.default_rng(4)
        for _ in range(10):
            ox, oy = rng.uniform(-120, 120), rng.uniform(340, 440)
            emis += accent * disc(xx, yy, cx + ox, oy, rng.uniform(1.5, 3.0), 1.0)[..., None]

    # ---- свечение
    aura = ndi.gaussian_filter(bmask + gmask * 0.5, 26)
    base = Layer(C)
    base.add(accent * 0.55 * aura[..., None], 0.9)
    base.over(L.rgb / np.maximum(L.a[..., None], 1e-6), L.a)
    base.add(np.clip(emis, 0, 1.2) * 0.85, 1.0)
    base.bloom(np.clip(emis, 0, 1), accent * 0.8 + core * 0.2, 0.55)
    img = base.image().convert("RGBa").rotate(-45, resample=Image.BICUBIC, center=(C / 2, C / 2))
    return finish(img, (40, 40, 520, 520))


# ------------------------------------------------------------------------------------------ sphere
def energy(t, xx, yy, cx, cy, R):
    """Что происходит внутри сферы (0..1.2). У каждой темы свой характер."""
    m = t["motif"]
    dx, dy = (xx - cx) / R, (yy - cy) / R
    r = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)
    n1 = fbm(W, 3 + len(t["id"]), base=3, octaves=5)
    inner = np.clip(1 - r, 0, 1)
    if m == "lava":
        p = np.clip((n1 - 0.30) * 2.3, 0, 1) ** 1.5 * (0.5 + inner) + inner ** 2 * 0.5
    elif m == "ice":
        v = np.abs(n1 * 2 - 1)
        p = np.clip((0.16 - v) / 0.16, 0, 1) ** 1.2 * 0.95 + inner * 0.35
    elif m == "acid":
        p = np.clip((n1 - 0.52) * 5, 0, 1) * 0.9 + inner * 0.45
    elif m == "void":
        p = np.clip(r, 0, 1) ** 2.4 * np.clip(0.3 + n1 * 1.3, 0, 1) * 1.1
    else:
        p = inner ** 1.5 + 0.4 * (0.5 + 0.5 * np.cos(ang * 10 + n1 * 6)) * inner ** 1.2
    return np.clip(p, 0, 1.25)


def draw_orb(t):
    xx, yy = grid(W)
    cx, cy, R = W / 2, W / 2 + 4, 0.36 * W
    nx, ny, nz, r2 = sphere_normals(xx, yy, cx, cy, R)
    mask = disc(xx, yy, cx, cy, R)
    accent, core, dark = col(t["accent"]), col(t["core"]), col(t["dark"])
    p = energy(t, xx, yy, cx, cy, R)
    base_alb = np.ones((W, W, 3), np.float32) * (dark * 0.85 + accent * 0.06)
    surf = shade(nx, ny, nz, base_alb, amb=0.5, dif=0.4, spec=0.0)
    pc = np.clip(p, 0, 1)
    plasma = (accent * 0.5 + (core - accent * 0.5) * (pc ** 1.4)[..., None]) * np.clip(p, 0, 1.25)[..., None]
    depth = (0.40 + 0.60 * nz)[..., None]
    rgb = surf + plasma * depth * 1.15
    fres = ((1 - nz) ** 2.2)[..., None]
    rgb = rgb + accent * fres * 1.25
    # блики стекла
    def blob(u0, v0, a, b, rot):
        u, v = (dx_ - u0), (dy_ - v0)
        c, s_ = math.cos(rot), math.sin(rot)
        return np.exp(-(((u * c + v * s_) / a) ** 2 + ((-u * s_ + v * c) / b) ** 2))
    dx_, dy_ = (xx - cx) / R, (yy - cy) / R
    h1 = blob(-0.40, -0.44, 0.26, 0.085, -0.62)
    h2 = blob(0.36, 0.40, 0.14, 0.05, -0.62)
    rgb = rgb + (h1 * 0.95)[..., None] + (accent * 0.7 + 0.2) * (h2 * 0.8)[..., None]
    rim_dark = np.clip((r2 - 0.86) * 5, 0, 1)[..., None]
    rgb = rgb * (1 - rim_dark * 0.25)

    L = Layer(W)
    aura = ndi.gaussian_filter(mask, 30)
    L.add(accent * 0.7 * aura[..., None], 0.85)
    L.over(rgb, mask)
    emis = plasma * depth * mask[..., None]
    L.add(np.clip(emis, 0, 1) * 0.35, 1.0)
    L.bloom(np.clip(emis, 0, 1), accent, 0.5)
    sparkles(L, W, 17 + len(t["id"]), 9, core * 0.95, 2.5, 6.0,
             avoid=lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 < (R * 0.97) ** 2)
    return finish(L.image())


# ------------------------------------------------------------------------------------------ talisman
def draw_totem(t):
    xx, yy = grid(W)
    cx, cy, R = W / 2, 0.58 * W, 0.30 * W
    accent, core, dark, metal = col(t["accent"]), col(t["core"]), col(t["dark"]), col(t["metal"])
    L = Layer(W)
    emis = np.zeros((W, W, 3), np.float32)
    ones = np.ones((W, W, 3), np.float32)

    # цепочка: проушина и звено
    def ring_mask(cx_, cy_, ow, oh, iw, ih):
        return pil_mask(W, lambda d: (d.ellipse([cx_ - ow, cy_ - oh, cx_ + ow, cy_ + oh], fill=255),
                                      d.ellipse([cx_ - iw, cy_ - ih, cx_ + iw, cy_ + ih], fill=0)))

    for (rx, ry, rw, rh, iw, ih) in ((cx, 64, 20, 30, 10, 20), (cx, 112, 28, 22, 17, 12)):
        m_ = ring_mask(rx, ry, rw, rh, iw, ih)
        h_ = ndi.gaussian_filter(m_, 4) * 20
        L.over(lit(h_, ones * metal, k=1.1, spec=1.0, shin=22), m_)

    # оправа
    outer = disc(xx, yy, cx, cy, R)
    inner_r = R * 0.80
    ring = outer - disc(xx, yy, cx, cy, inner_r)
    ring = np.clip(ring, 0, 1)
    rh = ndi.gaussian_filter(ring, 7) * 30
    ang = np.arctan2(yy - cy, xx - cx)
    brushed = (fbm(W, 12, base=40, octaves=2) - 0.5) * 0.18
    ralb = ones * metal * (1.0 + brushed[..., None])
    L.over(lit(rh, ralb, k=1.0, spec=1.1, shin=20, tint=lerp(col((255, 255, 255)), metal, 0.3)), ring)
    # заклёпки
    for i in range(8):
        a = i * math.pi / 4 + math.pi / 8
        sx, sy = cx + math.cos(a) * (R + inner_r) / 2, cy + math.sin(a) * (R + inner_r) / 2
        sm = disc(xx, yy, sx, sy, 8.5)
        snx, sny, snz, _ = sphere_normals(xx, yy, sx, sy, 9)
        L.over(shade(snx, sny, snz, ones * (metal * 1.15), spec=1.0, shin=16), sm)

    # пластина внутри
    plate = disc(xx, yy, cx, cy, inner_r * 0.985)
    pn = (fbm(W, 5, base=50, octaves=2) - 0.5) * 0.25
    ring_pat = 0.5 + 0.5 * np.sin(np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / 4.2)
    palb = lerp(dark * 0.9, dark * 1.8 + accent * 0.06, ring_pat * 0.5) * (1 + pn[..., None])
    ph = ndi.gaussian_filter(plate, 12) * 10
    L.over(lit(ph, palb, k=1.0, spec=0.2, shin=10, amb=0.5), plate)
    groove = np.clip(disc(xx, yy, cx, cy, inner_r * 0.93, 1.0) - disc(xx, yy, cx, cy, inner_r * 0.905, 1.0), 0, 1)
    emis += accent * groove[..., None] * 0.9

    # камень: шесть граней
    gR = inner_r * 0.62
    verts = [(cx + gR * math.cos(i * math.pi / 3 - math.pi / 2), cy + gR * math.sin(i * math.pi / 3 - math.pi / 2))
             for i in range(6)]
    light_ang = math.atan2(-0.65, -0.55)
    gem_rgb = np.zeros((W, W, 3), np.float32)
    gem_mask = np.zeros((W, W), np.float32)
    facet_lines = np.zeros((W, W), np.float32)
    for i in range(6):
        v1, v2 = verts[i], verts[(i + 1) % 6]
        tri = pil_mask(W, lambda d, v1=v1, v2=v2: d.polygon([(cx, cy), v1, v2], fill=255))
        mid = (i + 0.5) * math.pi / 3 - math.pi / 2
        b = 0.25 + 0.75 * (0.5 + 0.5 * math.cos(mid - light_ang))
        c = lerp(dark * 1.6 + accent * 0.25, accent * 1.05 + core * 0.15, b)
        gem_rgb = gem_rgb * (1 - tri[..., None]) + c * tri[..., None]
        gem_mask = np.maximum(gem_mask, tri)
        facet_lines = np.maximum(facet_lines, pil_mask(W, lambda d, v1=v1: d.line([(cx, cy), v1], fill=255, width=2)))
    table = pil_mask(W, lambda d: d.polygon([(cx + gR * .46 * math.cos(i * math.pi / 3 - math.pi / 2),
                                              cy + gR * .46 * math.sin(i * math.pi / 3 - math.pi / 2)) for i in range(6)],
                                            fill=255))
    gem_rgb = gem_rgb * (1 - table[..., None] * 0.85) + (accent * 0.7 + core * 0.45) * table[..., None] * 0.85
    gem_rgb = gem_rgb + core * facet_lines[..., None] * 0.35
    spec_dot = np.exp(-(((xx - (cx - gR * .22)) / 14) ** 2 + ((yy - (cy - gR * .3)) / 8) ** 2))
    gem_rgb = gem_rgb + spec_dot[..., None] * 0.9
    shadow = ndi.gaussian_filter(gem_mask, 6) * 0.35
    L.over(np.zeros((W, W, 3), np.float32), shadow)
    L.over(gem_rgb, gem_mask)
    emis += (accent * 0.8 + core * 0.3) * (gem_mask * (0.35 + 0.65 * table))[..., None] * 0.9

    # знак темы на пластине над камнем: маленькие искры
    aura = ndi.gaussian_filter(outer, 30)
    base = Layer(W)
    base.add(accent * 0.6 * aura[..., None], 0.85)
    base.over(L.rgb / np.maximum(L.a[..., None], 1e-6), L.a)
    base.add(np.clip(emis, 0, 1.2) * 0.5, 1.0)
    base.bloom(np.clip(emis, 0, 1), accent, 0.5)
    sparkles(base, W, 40 + len(t["id"]), 8, core * 0.95, 2.5, 6.0,
             avoid=lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 < (R * 1.05) ** 2 or y < 80)
    return finish(base.image())


# ------------------------------------------------------------------------------------------ potion
def draw_potion(t):
    xx, yy = grid(W)
    cx = W / 2
    bcy, Rb = 0.64 * W, 0.29 * W
    accent, core, dark = col(t["accent"]), col(t["core"]), col(t["dark"])
    ones = np.ones((W, W, 3), np.float32)

    body = disc(xx, yy, cx, bcy, Rb)
    neck = pil_mask(W, lambda d: d.rectangle([cx - 24, 70, cx + 24, bcy - Rb * 0.6], fill=255))
    lip = pil_mask(W, lambda d: d.rounded_rectangle([cx - 36, 62, cx + 36, 84], radius=8, fill=255))
    glass = np.clip(np.maximum(np.maximum(body, neck), lip), 0, 1)
    dist = ndi.distance_transform_edt(glass > 0.5).astype(np.float32)
    rim = np.exp(-dist / 5.5) * (glass > 0.5)

    L = Layer(W)
    aura = ndi.gaussian_filter(glass, 28)
    L.add(accent * 0.6 * aura[..., None], 0.85)

    # стекло сзади: лёгкая дымка и яркий край
    glass_col = col((205, 228, 245))
    L.over(ones * glass_col, glass * (0.12 + rim * 0.40))

    # жидкость
    liq_y = 0.52 * W
    lm = disc(xx, yy, cx, bcy, Rb - 9) * np.clip((yy - liq_y) / 1.5 + 0.5, 0, 1)
    nx_, ny_, nz_, _ = sphere_normals(xx, yy, cx, bcy, Rb - 9)
    vert = np.clip((yy - liq_y) / (bcy + Rb - liq_y), 0, 1)
    liq_alb = lerp(accent * 0.85 + core * 0.1, dark * 1.4 + accent * 0.25, vert ** 0.8)
    liq = shade(nx_, ny_, nz_, liq_alb, amb=0.55, dif=0.5, spec=0.0) + accent * ((1 - nz_) ** 2)[..., None] * 0.35
    liq = liq + (accent * 0.4)[None, None, :] * 0.0
    L.over(liq, lm * 0.96)
    # поверхность жидкости
    sx_half = math.sqrt(max(1.0, (Rb - 9) ** 2 - (liq_y - bcy) ** 2))
    surf = pil_mask(W, lambda d: d.ellipse([cx - sx_half, liq_y - 9, cx + sx_half, liq_y + 9], fill=255))
    L.over(ones * (accent * 0.55 + core * 0.55), surf * lm.max() * 0.85 * np.clip((disc(xx, yy, cx, bcy, Rb - 9)), 0, 1))

    # пузырьки и частицы
    rng = np.random.default_rng(60 + len(t["id"]))
    emis = np.zeros((W, W, 3), np.float32)
    for _ in range(9):
        a = rng.uniform(0, 2 * math.pi)
        rr = rng.uniform(0, Rb - 36)
        bx, by = cx + math.cos(a) * rr, bcy + 8 + math.sin(a) * rr * 0.8
        if by < liq_y + 14:
            continue
        br = rng.uniform(4, 9)
        bm = disc(xx, yy, bx, by, br) - disc(xx, yy, bx, by, br - 2.0)
        L.over(ones * core, np.clip(bm, 0, 1) * 0.55)
        emis += core * disc(xx, yy, bx - br * .3, by - br * .3, 1.8)[..., None] * 0.9
    e2 = ndi.gaussian_filter(lm, 2)
    emis += accent * (e2 * (1 - vert))[..., None] * 0.25
    L.add(np.clip(emis, 0, 1), 0.8)
    L.bloom(np.clip(emis, 0, 1), accent, 0.4)

    # блики на стекле
    d_c = np.sqrt((xx - cx) ** 2 + (yy - bcy) ** 2)
    ang = np.degrees(np.arctan2(yy - bcy, xx - cx)) % 360
    streak = np.exp(-((d_c - (Rb - 16)) / 5.0) ** 2) * np.clip(1 - np.abs(ang - 195) / 38, 0, 1)
    streak2 = np.exp(-((d_c - (Rb - 14)) / 3.0) ** 2) * np.clip(1 - np.abs(ang - 330) / 18, 0, 1) * 0.5
    nstreak = np.exp(-((xx - (cx - 13)) / 3.2) ** 2) * (yy > 92) * (yy < bcy - Rb * 0.62) * 0.75
    hl = np.clip(streak + streak2 + nstreak, 0, 1) * glass
    L.over(ones * 1.0, hl * 0.8)
    dot = np.exp(-(((xx - (cx - Rb * .42)) / 9) ** 2 + ((yy - (bcy - Rb * .46)) / 5) ** 2))
    L.over(ones * 1.0, dot * 0.9 * glass)
    # тёмная кромка стекла
    L.over(ones * (dark * 0.6), np.clip(rim * 0.0 + (np.exp(-np.abs(dist - 1.2) / 1.2) * (glass > 0.2)) * 0.18, 0, 1))

    # пробка
    cm = pil_mask(W, lambda d: d.rounded_rectangle([cx - 28, 26, cx + 28, 72], radius=9, fill=255))
    cn = fbm(W, 2, base=60, octaves=3)
    corkh = ndi.gaussian_filter(cm, 4) * 14 + cn * 3
    calb = lerp(col((178, 124, 70)), col((96, 60, 30)), cn) * 1.0
    L.over(lit(corkh, calb, k=1.2, spec=0.15, shin=8, amb=0.4), cm)
    sparkles(L, W, 77 + len(t["id"]), 6, core * 0.9, 2.5, 5.5,
             avoid=lambda x, y: (x - cx) ** 2 + (y - bcy) ** 2 < (Rb + 6) ** 2 or abs(x - cx) < 60 and y < 90)
    return finish(L.image())


DRAW = {"sword": draw_sword, "sphere": draw_orb, "talisman": draw_totem, "potion": draw_potion}


# ------------------------------------------------------------------------------------------ outputs
def class_name(theme_id, suffix):
    return "Sk" + theme_id.capitalize() + suffix.capitalize()


def write_java(entries):
    lines = [
        "package ru.nexora.artifacts;",
        "",
        "import cn.nukkit.item.customitem.CustomItem;",
        "import cn.nukkit.item.customitem.CustomItemDefinition;",
        "import cn.nukkit.item.customitem.ItemCustom;",
        "import cn.nukkit.network.protocol.types.inventory.creative.CreativeItemCategory;",
        "",
        "import java.util.List;",
        "",
        "/**",
        " * GENERATED by resource-packs/build/make_artifact_skins.py. Do not edit by hand: change the script and run it again.",
        " * One custom item per pair «skin x item type». Textures come from NEXORA_Artifact_Skins.mcpack.",
        " */",
        "final class SkinItems {",
        "    private SkinItems() {",
        "    }",
        "",
        "    /** Base of all skinned items: one in a stack, glint, may be held in the left hand (spheres). */",
        "    abstract static class Skin extends ItemCustom {",
        "        Skin(String id, String name, String texture) {",
        "            super(\"nexora:\" + id, name, texture);",
        "        }",
        "",
        "        @Override",
        "        public CustomItemDefinition getDefinition() {",
        "            return CustomItemDefinition.simpleBuilder(this, CreativeItemCategory.ITEMS)",
        "                    .allowOffHand(true)",
        "                    .foil(true)",
        "                    .build();",
        "        }",
        "",
        "        @Override",
        "        public int getMaxStackSize() {",
        "            return 1;",
        "        }",
        "    }",
        "",
        "    /** Potions stack by sixteen. */",
        "    abstract static class SkinBrew extends Skin {",
        "        SkinBrew(String id, String name, String texture) {",
        "            super(id, name, texture);",
        "        }",
        "",
        "        @Override",
        "        public int getMaxStackSize() {",
        "            return 16;",
        "        }",
        "    }",
        "",
    ]
    for e in entries:
        base = "SkinBrew" if e["stack"] > 1 else "Skin"
        lines += [
            "    static final class %s extends %s {" % (e["cls"], base),
            "        %s() {" % e["cls"],
            "            super(\"%s\", \"%s\", \"%s\");" % (e["id"], e["title"], e["texture"]),
            "        }",
            "    }",
            "",
        ]
    lines.append("    /** All skinned items, in the same order as IDS. */")
    lines.append("    static final List<Class<? extends CustomItem>> CLASSES = List.of(")
    lines.append(",\n".join("            %s.class" % e["cls"] for e in entries))
    lines.append("    );")
    lines.append("")
    lines.append("    /** Item ids (without the namespace), same order as CLASSES. */")
    lines.append("    static final List<String> IDS = List.of(")
    lines.append(",\n".join("            \"%s\"" % e["id"] for e in entries))
    lines.append("    );")
    lines.append("}")
    lines.append("")
    with open(JAVA_OUT, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))


def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "_skins_pack")
    tex_dir = os.path.join(out_dir, "textures", "items")
    os.makedirs(tex_dir, exist_ok=True)

    entries = []
    texture_data = {}
    for theme in THEMES:
        for kind, (suffix, kind_name, stack) in KINDS.items():
            item_id = "sk_%s_%s" % (theme["id"], suffix)
            texture = "nexora_" + item_id
            DRAW[kind](theme).save(os.path.join(tex_dir, texture + ".png"))
            texture_data[texture] = {"textures": "textures/items/" + texture}
            entries.append(dict(id=item_id, texture=texture, stack=stack,
                                cls=class_name(theme["id"], suffix),
                                title="%s · %s" % (kind_name, theme["name"])))

    with open(os.path.join(out_dir, "textures", "item_texture.json"), "w", encoding="utf-8") as f:
        json.dump({"resource_pack_name": "nexora_artifact_skins", "texture_name": "atlas.items",
                   "texture_data": texture_data}, f, ensure_ascii=False, indent=1)
    manifest = {
        "format_version": 2,
        "header": {"name": "NEXORA Artifact Skins", "description": "Скины артефактов для /donshop",
                   "uuid": "7a4f1c92-6b3e-4d08-9c15-e2b8a07d3f46", "version": [1, 0, 0],
                   "min_engine_version": [1, 20, 0]},
        "modules": [{"type": "resources", "uuid": "c91e5d37-2f84-4a6b-b0d3-18a7f6e4c52d", "version": [1, 0, 0]}],
    }
    with open(os.path.join(out_dir, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False)
    # иконка пака — меч первой темы
    Image.open(os.path.join(tex_dir, "nexora_sk_%s_sword.png" % THEMES[0]["id"])).resize((128, 128), Image.NEAREST) \
        .save(os.path.join(out_dir, "pack_icon.png"))

    for target in PACK_OUTS:
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
            for folder, _, files in os.walk(out_dir):
                for name in sorted(files):
                    full = os.path.join(folder, name)
                    z.write(full, os.path.relpath(full, out_dir).replace(os.sep, "/"))
    write_java(entries)
    print("textures: %d, java: %s" % (len(entries), JAVA_OUT))
    for target in PACK_OUTS:
        print("pack:", target)


if __name__ == "__main__":
    main()
