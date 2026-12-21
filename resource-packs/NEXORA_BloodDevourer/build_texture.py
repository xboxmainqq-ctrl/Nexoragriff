from PIL import Image, ImageDraw, ImageFilter
import json, math, os, random

ROOT = "resource-packs/NEXORA_BloodDevourer"
MODEL = os.path.join(ROOT, "models/entity/blood_devourer.geo.json")
OUT = os.path.join(ROOT, "textures/entity/blood_devourer.png")
SIZE = 2048
PAD = 5
SEED = 20261207

with open(MODEL, "r", encoding="utf-8") as f:
    geo = json.load(f)

# Each face of every cube gets its own padded atlas cell. The padding is
# filled by edge extrusion so mipmaps cannot sample a neighboring body part.
cursor_x = cursor_y = 2
row_h = 0

def alloc(w, h):
    global cursor_x, cursor_y, row_h
    w, h = max(2, int(math.ceil(w))), max(2, int(math.ceil(h)))
    aw, ah = w + PAD * 2, h + PAD * 2
    if cursor_x + aw + 2 > SIZE:
        cursor_x = 2
        cursor_y += row_h + 3
        row_h = 0
    if cursor_y + ah + 2 > SIZE:
        raise RuntimeError("UV atlas overflow: increase SIZE")
    result = (cursor_x + PAD, cursor_y + PAD, w, h)
    cursor_x += aw + 3
    row_h = max(row_h, ah)
    return result

# One restrained material family: black symbiote flesh, charcoal shell,
# scorched keratin and molten blood. No unrelated rainbow colors.
MATERIALS = {
    "body":      ((17, 15, 19), (37, 17, 22)),
    "head":      ((12, 12, 17), (30, 13, 19)),
    "arm":       ((15, 14, 18), (34, 15, 20)),
    "leg":       ((13, 14, 18), (31, 15, 20)),
    "tail":      ((13, 13, 17), (33, 14, 19)),
    "flesh":     ((24, 10, 16), (48, 13, 20)),
    "carapace":  ((9, 11, 15), (25, 13, 19)),
    "shoulder":  ((10, 11, 15), (29, 13, 19)),
    "spike":     ((12, 10, 15), (36, 13, 19)),
    "horn":      ((22, 17, 19), (48, 25, 25)),
    "bone":      ((27, 21, 22), (57, 31, 29)),
    "jaw":       ((31, 22, 22), (65, 34, 29)),
    "wound":     ((5, 3, 7), (27, 5, 12)),
    "scar":      ((20, 7, 13), (55, 10, 18)),
    "waist":     ((12, 11, 16), (30, 12, 18)),
    "wing_membrane": ((8, 4, 10), (34, 7, 16)),
    "wing_rib":      ((13, 9, 14), (48, 16, 20)),
    "tentacle":      ((11, 9, 14), (39, 12, 19)),
    "weapon":        ((8, 7, 11), (42, 9, 15)),
}

def material_for(bone):
    b = bone.lower()
    if "weapon" in b or "axe" in b: return "weapon"
    if "wing" in b and "rib" in b: return "wing_rib"
    if "wing" in b: return "wing_membrane"
    if "tentacle" in b: return "tentacle"
    if "wound" in b: return "wound"
    if "scar" in b: return "scar"
    if any(k in b for k in ("bone", "spur", "knuckle", "fang", "claw")): return "bone"
    if "horn" in b or "crown" in b: return "horn"
    if "jaw" in b: return "jaw"
    if "carapace" in b or "rib_cage" in b: return "carapace"
    if "armor" in b or "shoulder" in b: return "shoulder"
    if "spike" in b: return "spike"
    if "lesion" in b or "tendon" in b or "hump" in b or "growth" in b or "nodule" in b or "bulge" in b or "ridge" in b:
        return "flesh"
    if "arm" in b: return "arm"
    if "leg" in b: return "leg"
    if "tail" in b: return "tail"
    if "waist" in b: return "waist"
    if "head" in b: return "head"
    return "body"

FACE_DIMS = {
    "north": lambda x,y,z: (x,y),
    "south": lambda x,y,z: (x,y),
    "east":  lambda x,y,z: (z,y),
    "west":  lambda x,y,z: (z,y),
    "up":    lambda x,y,z: (x,z),
    "down":  lambda x,y,z: (x,z),
}
FACE_SHADE = {"north":1.08, "south":0.84, "east":0.96, "west":0.91, "up":1.14, "down":0.72}

def clamp(v):
    return max(0, min(255, int(v)))

def edge_extrude(tile, rect):
    x, y, w, h = rect
    # Copy the outermost texels into a 5px gutter on all four sides.
    img.paste(tile.crop((0, 0, w, 1)).resize((w, PAD)), (x, y-PAD))
    img.paste(tile.crop((0, h-1, w, h)).resize((w, PAD)), (x, y+h))
    img.paste(tile.crop((0, 0, 1, h)).resize((PAD, h)), (x-PAD, y))
    img.paste(tile.crop((w-1, 0, w, h)).resize((PAD, h)), (x+w, y))
    for ox in (-PAD, w):
        for oy in (-PAD, h):
            px = 0 if ox < 0 else w-1
            py = 0 if oy < 0 else h-1
            img.paste(tile.crop((px, py, px+1, py+1)).resize((PAD, PAD)), (x+ox, y+oy))

def draw_lava_veins(tile, mat, rng, face, bone):
    w, h = tile.size
    if w < 5 or h < 5 or mat in ("jaw", "waist"):
        return
    # Lava is strongest beneath living tissue. On hard shell and keratin it
    # appears only as rare hairline heat fractures, never painted stripes.
    strength = {
        "body": 3, "head": 2, "arm": 2, "leg": 2, "tail": 2,
        "flesh": 4, "carapace": 1, "shoulder": 1, "spike": 0,
        "horn": 0, "bone": 0, "wound": 2, "scar": 2,
        "wing_membrane": 2, "wing_rib": 0, "tentacle": 3, "weapon": 2
    }.get(mat, 1)
    if strength == 0:
        return
    density = strength if min(w, h) >= 11 else 1
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    ld = ImageDraw.Draw(layer)
    living = mat in ("body", "head", "arm", "leg", "tail", "flesh", "wound", "scar", "tentacle")
    width = max(2, min(4, min(w, h)//7)) if living else 1

    for i in range(density):
        if face in ("up", "down"):
            x0 = rng.randint(1, max(1, w//3))
            points = [(x0, -1)]
            y, x = -1, x0
            while y < h:
                y += max(3, h//5)
                x = max(1, min(w-2, x + rng.randint(-max(1,w//8), max(1,w//8))))
                points.append((x, min(h-1,y)))
        else:
            y0 = rng.randint(1, max(1, h-2))
            points = [(-1, y0)]
            x, y = -1, y0
            while x < w:
                x += max(3, w//5)
                y = max(1, min(h-2, y + rng.randint(-max(1,h//8), max(1,h//8))))
                points.append((min(w-1,x), y))
        if len(points) < 2:
            continue
        if living:
            gd.line(points, fill=(255, 28, 4, 118), width=width+5, joint="curve")
            ld.line(points, fill=(92, 5, 13, 255), width=width+2, joint="curve")
            ld.line(points, fill=(205, 24, 9, 255), width=width, joint="curve")
            ld.line(points, fill=(255, 105, 22, 245), width=max(1,width//2), joint="curve")
        else:
            # Heat has cracked the obsidian plate; the fissure stays narrow.
            ld.line(points, fill=(92, 8, 14, 220), width=2, joint="curve")
            ld.line(points, fill=(235, 47, 12, 190), width=1, joint="curve")
        if living and min(w,h) >= 14:
            for bx, by in points[1:-1]:
                if rng.random() < 0.48:
                    ex = max(1, min(w-2, bx + rng.choice((-1,1))*rng.randint(2,max(2,w//6))))
                    ey = max(1, min(h-2, by + rng.choice((-1,1))*rng.randint(2,max(2,h//6))))
                    branch = [(bx,by), ((bx+ex)//2, (by+ey)//2), (ex,ey)]
                    gd.line(branch, fill=(255, 32, 4, 85), width=width+2, joint="curve")
                    ld.line(branch, fill=(145, 10, 13, 245), width=max(1,width-1), joint="curve")
                    ld.line(branch, fill=(255, 91, 20, 210), width=1, joint="curve")

    glow = glow.filter(ImageFilter.GaussianBlur(radius=max(1.0, min(w,h)/20)))
    tile.alpha_composite(glow)
    tile.alpha_composite(layer)

def paint_tile(rect, bone, face, cube_index):
    x0,y0,w,h = rect
    mat = material_for(bone)
    base, high = MATERIALS[mat]
    shade = FACE_SHADE[face]
    rng = random.Random(SEED + cube_index * 97 + sum(ord(c) for c in face))
    tile = Image.new("RGBA", (w,h), (0,0,0,255))
    pix = tile.load()

    # Low-contrast organic marbling: almost-black skin with subtle raised tissue.
    for yy in range(h):
        for xx in range(w):
            grain = rng.randint(-2,2)
            flow = (math.sin(xx*0.075 + math.sin(yy*0.045 + cube_index)*1.7) +
                    math.sin(yy*0.11 + xx*0.025 + cube_index*0.3)) * 0.5
            mix = max(0.0, min(0.52, 0.12 + flow*0.10 + rng.random()*0.05))
            pix[xx,yy] = (
                clamp((base[0]*(1-mix)+high[0]*mix)*shade+grain),
                clamp((base[1]*(1-mix)+high[1]*mix)*shade+grain),
                clamp((base[2]*(1-mix)+high[2]*mix)*shade+grain),
                255
            )

    d = ImageDraw.Draw(tile, "RGBA")
    # Anatomical surface relief: broad muscle fibers on flesh, compact
    # striations on limbs, and fine stress lines on the skull.
    if mat in ("body", "arm", "leg", "head", "flesh", "tentacle") and w >= 12 and h >= 12:
        fiber_color = (77, 13, 22, 92) if mat != "head" else (57, 10, 18, 105)
        count = 3 if mat in ("body", "arm", "leg") else 2
        for k in range(count):
            if face in ("up", "down"):
                xx = int((k + 1) * w / (count + 1))
                d.line((xx, 2, max(1, xx-2), h//3, min(w-2, xx+2), 2*h//3, xx, h-3),
                       fill=fiber_color, width=1)
            else:
                yy = int((k + 1) * h / (count + 1))
                d.arc((1, yy-4, w-2, min(h-1, yy+5)), 185, 350,
                      fill=fiber_color, width=1)
    # Fine pores and soft muscle striation, never checkerboard blocks.
    if w >= 8 and h >= 8:
        for _ in range(max(1, (w*h)//260)):
            px, py = rng.randrange(w), rng.randrange(h)
            d.point((px,py), fill=(2,1,4,125))
        if mat in ("body", "arm", "leg", "flesh", "tail") and w >= 14:
            for k in range(2):
                yy = int((k+1)*h/3)
                d.arc((1, yy-3, w-2, min(h-1, yy+5)), 5, 170,
                      fill=(61,12,22,105), width=1)

    # Torn wing membrane: stretched sinew grain and ragged dark-red stress folds.
    if mat == "wing_membrane" and w >= 8 and h >= 8:
        for k in range(3):
            yy = int((k + 1) * h / 4)
            d.arc((1, yy-5, w-2, min(h-1, yy+7)), 185, 345,
                  fill=(83, 12, 25, 115), width=1)
        if w >= 18 and h >= 18:
            d.line((2, h//3, w//3, h//2, 2*w//3, h//2-2, w-3, 2*h//3),
                   fill=(105, 13, 27, 105), width=1)

    # Matte obsidian plates: bevel and shallow segmented grooves, no bright trim.
    if mat in ("carapace", "shoulder") and w >= 7 and h >= 7:
        d.line((1,1,w-2,1), fill=(66,20,25,220), width=1)
        d.line((1,1,1,h-2), fill=(42,17,22,180), width=1)
        d.line((w-2,2,w-2,h-2), fill=(3,4,8,255), width=2)
        if w >= 16 and h >= 16:
            d.line((w//3,3,w//2,h//2,w-4,h//3), fill=(4,3,7,220), width=2)

    # Scorched keratin: dark striations instead of ivory spikes.
    if mat in ("bone", "horn", "spike", "wing_rib") and w >= 5 and h >= 5:
        d.line((1,h-2,w//3,h//2,w-2,1), fill=(87,43,37,190), width=1)
        if w >= 10:
            for k in range(1,3):
                xx = k*w//3
                d.line((xx,2,max(1,xx-2),h-3), fill=(7,5,9,180), width=1)

    # Open wounds are deep black-red fissures with a hot molten center.
    if mat == "weapon" and w >= 8 and h >= 8:
        # A brutal volcanic edge: black iron body, glowing magma fuller and hot bevels.
        d.line((2, h//2, w-3, h//2), fill=(70,5,10,255), width=max(2,min(5,h//5)))
        d.line((3, h//2-1, w-4, h//2-1), fill=(235,35,8,245), width=max(1,min(3,h//8)))
        d.line((4, h//2-2, w-5, h//2-2), fill=(255,126,24,235), width=1)
        if w >= 18 and h >= 18:
            for k in (1, 2):
                xx = w*k//3
                d.line((xx, 2, max(1,xx-3), h//3, min(w-2,xx+2), 2*h//3, xx, h-3), fill=(255,66,12,210), width=2)
    if mat in ("wound", "scar") and w >= 3 and h >= 3:
        cy = h//2
        d.line((1,cy,w-2,cy), fill=(2,0,4,255), width=max(1,min(4,h//4)))
        if h >= 5:
            d.line((1,cy-1,w//2,cy-2,w-2,cy-1), fill=(170,15,15,255), width=1)
            d.line((2,cy-2,w//2,cy-3,w-3,cy-2), fill=(255,74,13,235), width=1)

    draw_lava_veins(tile, mat, rng, face, bone)

    # The eyes are the brightest point on the creature: two narrow orange cores.
    if bone == "head" and face == "north" and w >= 18 and h >= 16:
        d = ImageDraw.Draw(tile, "RGBA")
        eye_y = h//3
        for ex in (w//4, 3*w//4):
            d.line((ex-5,eye_y-2,ex+5,eye_y-2), fill=(255,70,12,120), width=5)
            d.line((ex-4,eye_y,ex+4,eye_y), fill=(255,120,24,255), width=2)
            d.line((ex-2,eye_y,ex+2,eye_y), fill=(255,226,145,255), width=1)

    # A subtle molten heart/core, surrounded by dark tissue rather than a bright gem.
    if bone == "body" and cube_index == 0 and face == "north" and w >= 20 and h >= 20:
        d = ImageDraw.Draw(tile, "RGBA")
        cx,cy = w//2,h//2
        d.ellipse((cx-5,cy-5,cx+5,cy+5), fill=(35,2,8,255), outline=(180,20,9,255), width=2)
        d.ellipse((cx-2,cy-2,cx+2,cy+2), fill=(255,78,13,255))

    img.paste(tile, (x0,y0))
    edge_extrude(tile, rect)

img = Image.new("RGBA", (SIZE,SIZE), (4,3,6,255))
face_names = ("north","east","south","west","up","down")
cube_count = 0

def visit(bones):
    global cube_count
    for bone in bones:
        name = bone["name"]
        for cube in bone.get("cubes", []):
            sx,sy,sz = [float(v) for v in cube["size"]]
            uv = {}
            for face in face_names:
                fw,fh = FACE_DIMS[face](sx,sy,sz)
                rect = alloc(fw,fh)
                uv[face] = {"uv":[rect[0],rect[1]],"uv_size":[rect[2],rect[3]]}
                paint_tile(rect,name,face,cube_count)
            cube["uv"] = uv
            cube_count += 1
        visit(bone.get("children", []))

for geometry in geo.get("minecraft:geometry", []):
    geometry["description"]["texture_width"] = SIZE
    geometry["description"]["texture_height"] = SIZE
    visit(geometry.get("bones", []))

with open(MODEL, "w", encoding="utf-8") as f:
    json.dump(geo, f, ensure_ascii=False, indent=2)
    f.write("\n")
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT, optimize=True)
print(f"Generated {OUT}: {cube_count} cubes, {SIZE}x{SIZE} atlas, padded unique face UVs, used through y={cursor_y+row_h}")
