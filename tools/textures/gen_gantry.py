#!/usr/bin/env python3
"""Builds the assembly platform (suit_gantry) of Stark Fusion: block textures and models, the robot arm, and previews.

Run from the repo root:  python tools/textures/gen_gantry.py [--preview FILE.png]
Tests:                   python tools/textures/test_gen_gantry.py

The top is drawn as one picture of 48 x 48 pixels and cut into the middle, one edge and one corner. The block states turn
the last two, so the picture has to look the same from all four sides. The arm is one Bedrock model that Palladium loads,
with a bone for each part. Every bone has its joint at the pivot and points along z; GantryRenderer puts them together.
"""
import json
import math
import os
import sys

from PIL import Image

import gen_suits
import gen_textures
from gen_suits import Cube
from gen_textures import BENCH_PAL, hexc, shade

HEIGHT = 6  # of the platform, as SuitGantryBlock.SHAPE
PAL = {**BENCH_PAL, "y": "#e2b33c", "r": "#b3231c"}
ARM_TEX = 64
# The same numbers as GantryArm.java. The tests compare them.
SHOULDER_RADIUS, UPPER, FORE, TOOL = 18.0, 14.0, 12.0, 4.0
SHOULDER_HEIGHT, FOLDED_HEIGHT, DRAW_BACK = 8.5, 3.25, 3.0
TARGETS = ((5.5, 3), (5.5, 9), (9, 18), (9, 16), (6, 26), (6, 26))
LANDINGS = (0.2, 0.4, 0.6, 0.76, 0.88, 1.0)  # SuitUpTimeline.BOTTOM_UP


# ------------------------------------------------------------------ the platform

def top_key(x, y):
    """The palette letter of a pixel of the whole top, or a pair of letters for a mix. It repeats every quarter turn."""
    dx, dy = abs(x - 23.5), abs(y - 23.5)
    far, near = max(dx, dy), min(dx, dy)
    radius = math.hypot(dx, dy)
    if far > 23:
        return "o"
    if far > 22:
        return "h"
    if near < 3 and 10 < far < 22:  # the lids the arms come out of
        return "o" if near > 2 or far > 21 or far < 11 else "k" if near < 1 else "s"
    if near < 4 and 9.5 < far:
        return "h" if far < 22 else "b"
    if 8.5 <= radius < 9.6:
        return "c"
    if 7.5 <= radius < 10.6:
        return "s"
    if radius < 7.5:  # where one stands
        return "C" if radius < 1 else "c" if radius < 2 else "s" if 5 <= radius < 6 or near < 1 else "d"
    if near > 15:  # warning stripes in the corners
        return "s" if far > 21 or near < 16 else "y" if (int(dx - dy) // 2) % 2 == 0 else "o"
    if far == 16.5 or near == 11.5:
        return "s"
    if dx == 13.5 and dy == 13.5:
        return "h"
    return "b"


def platform_top():
    img = Image.new("RGBA", (48, 48))
    rng = gen_textures.random.Random(61)
    pal = {**PAL, "k": "#16181c"}
    for y in range(24):
        for x in range(24):
            key = top_key(x, y)
            col = hexc(pal[key])
            if key not in "oCck":
                col = gen_textures.jitter(col, rng, 0.04)
            for at in ((x, y), (47 - y, x), (47 - x, 47 - y), (y, 47 - x)):
                img.putpixel(at, col)
    return img


SIDE = ["oooooooooooooooo"] * 10 + [
    "hhhhhhhhhhhhhhhh",
    "bbbbbbbbbbbbbbbb",
    "ssdddsccccsdddss",
    "bbbbbbbbbbbbbbbb",
    "bsbbbbbbbbbbbbsb",
    "oooooooooooooooo",
]


def make_platform():
    top = platform_top()
    for name, x, y in (("center", 16, 16), ("edge", 16, 0), ("corner", 0, 0)):
        gen_textures.save(top.crop((x, y, x + 16, y + 16)), "block", f"suit_gantry_{name}.png")
    gen_textures.save(gen_textures.grid_icon(SIDE, PAL, 62, 0.04), "block", "suit_gantry_side.png")


# Part of the block -> (model, turn). Parts are numbered along x, then z, and the picture has north up.
PARTS = {0: ("corner", 0), 1: ("edge", 0), 2: ("corner", 90), 3: ("edge", 270), 4: ("center", 0), 5: ("edge", 90),
         6: ("corner", 270), 7: ("edge", 180), 8: ("corner", 180)}
SIDES = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
BOTTOM = "stark_fusion:block/charging_bench_bottom"


def write_block_models():
    for name in ("center", "edge", "corner"):
        gen_textures.write_json(f"models/block/suit_gantry_{name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"top": f"stark_fusion:block/suit_gantry_{name}", "side": "stark_fusion:block/suit_gantry_side",
                         "bottom": BOTTOM, "particle": "stark_fusion:block/suit_gantry_side"},
            "elements": [{
                "from": [0, 0, 0], "to": [16, HEIGHT, 16],
                "faces": {
                    "up": {"texture": "#top"}, "down": {"texture": "#bottom", "cullface": "down"},
                    **{side: {"texture": "#side", "cullface": side} for side in SIDES},
                },
            }],
        })
    gen_textures.write_json("blockstates/suit_gantry.json", {"variants": {
        f"part={part}": {"model": f"stark_fusion:block/suit_gantry_{name}", **({"y": turn} if turn else {})}
        for part, (name, turn) in PARTS.items()}})
    # The item is the whole platform, made small.
    elements = []
    for part, (name, turn) in PARTS.items():
        px, pz = part % 3 - 1, part // 3 - 1
        x, z = px * 16, pz * 16
        elements.append({
            "from": [x, 0, z], "to": [x + 16, HEIGHT, z + 16],
            "faces": {
                "up": {"texture": f"#{name}", "uv": [0, 0, 16, 16], **({"rotation": turn} if turn else {})},
                "down": {"texture": "#bottom", "uv": [0, 0, 16, 16]},
                **{side: {"texture": "#side", "uv": [0, 16 - HEIGHT, 16, 16]}
                   for side, (dx, dz) in SIDES.items() if (dx and dx == px) or (dz and dz == pz)},
            },
        })
    small = {"translation": [0, 2, 0], "scale": [0.15, 0.15, 0.15]}
    gen_textures.write_json("models/item/suit_gantry.json", {
        "parent": "minecraft:block/block",
        "textures": {**{name: f"stark_fusion:block/suit_gantry_{name}" for name in ("center", "edge", "corner", "side")},
                     "bottom": BOTTOM, "particle": "stark_fusion:block/suit_gantry_side"},
        "elements": elements,
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 1.2, 0], "scale": [0.23, 0.23, 0.23]},
            "ground": small, "fixed": {"rotation": [-90, 0, 0], "translation": [0, 0, -4], "scale": [0.3, 0.3, 0.3]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.15, 0.15, 0.15]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 3, 0], "scale": [0.16, 0.16, 0.16]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 3, 0], "scale": [0.16, 0.16, 0.16]},
        },
    })
    gen_textures.write_json("items/suit_gantry.json",
                            {"model": {"type": "minecraft:model", "model": "stark_fusion:item/suit_gantry"}})


# ------------------------------------------------------------------ the arm

def arm_boxes():
    """Bone -> boxes, with the joint at the origin and the part along z."""
    def box(bone, look, origin, size):
        return Cube(bone, origin, size, 0.0, look)
    return [
        box("base", "dark", (-3, -3, -3), (6, 4, 6)),
        box("upper", "joint", (-2, -2, -2), (4, 4, 4)), box("upper", "steel", (-1.5, -1.5, 2), (3, 3, 10)),
        box("upper", "rod", (-0.5, 1.5, 3), (1, 1, 8)), box("upper", "joint", (-2.5, -2.5, 11.5), (5, 5, 5)),
        box("fore", "steel", (-1, -1, 2), (2, 2, 9)), box("fore", "dark", (-1.5, -1.5, 10.5), (3, 3, 3)),
        box("tool", "rod", (-1, -1, 1), (2, 2, 2)), box("light", "light", (-1, -1, 3), (2, 2, 1)),
    ]


LOOKS = {"dark": ("d", "s"), "joint": ("r", "o"), "steel": ("h", "b"), "rod": ("s", "o"), "light": ("C", "c")}


def paint_arm(boxes):
    """Gives each box its place in the texture and paints it: a middle and a darker rim."""
    img = Image.new("RGBA", (ARM_TEX, ARM_TEX))
    rng = gen_textures.random.Random(63)
    x = y = shelf = 0
    for c in boxes:
        w, h = c.uv_size()
        if x + w > ARM_TEX:
            x, y, shelf = 0, y + shelf, 0
        if y + h > ARM_TEX:
            raise SystemExit("arm texture overflow")
        c.uv = (x, y)
        x, shelf = x + w, max(shelf, h)
        middle, rim = (hexc(PAL[key]) for key in LOOKS[c.part])
        faces = c.faces()
        for face, (u, v) in c.uv_rects().items():
            cols, rows = faces[face][3:]
            for i in range(cols):
                for j in range(rows):
                    edge = min(cols, rows) > 2 and (i in (0, cols - 1) or j in (0, rows - 1))
                    if min(cols, rows) <= 2 < max(cols, rows):
                        edge = (i if cols > rows else j) % 4 == 3  # bands across what is long and thin
                    col = rim if edge else middle
                    img.putpixel((u + i, v + j), col if c.part == "light" else gen_textures.jitter(col, rng, 0.05))
    return img


def make_arm():
    boxes = arm_boxes()
    gen_textures.save(paint_arm(boxes), "entity", "suit_gantry_arm.png")
    bones = {}
    for c in boxes:
        # Bedrock measures from the ground up and the game from 24 down, so a pivot at 24 is the game's origin.
        bones.setdefault(c.bone, []).append({"origin": [c.origin[0], c.origin[1] + 24, c.origin[2]], "size": list(c.size),
                                             "uv": list(c.uv)})
    gen_textures.write_json("palladium/model_layers/suit_gantry_arm.json", {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": "geometry.stark_fusion:suit_gantry_arm", "texture_width": ARM_TEX,
                            "texture_height": ARM_TEX},
            "bones": [{"name": name, "pivot": [0, 24, 0], "cubes": cubes} for name, cubes in bones.items()],
        }],
    })
    return boxes


# ------------------------------------------------------------------ preview

def arm_pose(raised, position):
    """GantryArm.pose: (lift, upper, fore, tool)."""
    n = 0
    while n < len(LANDINGS) - 1 and position > LANDINGS[n]:
        n += 1
    start = LANDINGS[n - 1] if n else 0
    way = max(0, min(1, (position - start) / (LANDINGS[n] - start)))
    smooth = way * way * (3 - 2 * way)
    a, b = TARGETS[max(0, n - 1)], TARGETS[n]
    radius = a[0] + (b[0] - a[0]) * smooth + DRAW_BACK * math.sin(math.pi * way)
    height = HEIGHT + a[1] + (b[1] - a[1]) * smooth
    inwards, up = SHOULDER_RADIUS - radius - TOOL, height - SHOULDER_HEIGHT
    reach = max(UPPER - FORE + 0.01, min(UPPER + FORE - 0.01, math.hypot(inwards, up)))
    line = math.atan2(up, inwards)

    def corner(p, q, opposite):
        return math.acos(max(-1, min(1, (p * p + q * q - opposite * opposite) / (2 * p * q))))
    upper, fore = line + corner(UPPER, reach, FORE), line - corner(FORE, reach, UPPER)
    share = raised * raised * (3 - 2 * raised)
    return (FOLDED_HEIGHT + (SHOULDER_HEIGHT - FOLDED_HEIGHT) * share, upper * share, math.pi + (fore - math.pi) * share,
            math.pi * (1 - share))


def joints(pose):
    """Bone -> (radius, height, angle)."""
    lift, upper, fore, tool = pose
    elbow = SHOULDER_RADIUS - UPPER * math.cos(upper), lift + UPPER * math.sin(upper)
    wrist = elbow[0] - FORE * math.cos(fore), elbow[1] + FORE * math.sin(fore)
    return {"base": (SHOULDER_RADIUS, lift, 0), "upper": (SHOULDER_RADIUS, lift, upper), "fore": (*elbow, fore),
            "tool": (*wrist, tool), "light": (*wrist, tool)}


def turned(face, move):
    """A face with its points moved; `move` keeps shapes."""
    p0, u, v, cols, rows, normal, texel = face
    zero, at = move((0, 0, 0)), move(p0)
    return (at, *(gen_suits.subtract(move(d), zero) for d in (u, v)), cols, rows, gen_suits.subtract(move(normal), zero), texel)


def arm_faces(boxes, texture, pose):
    """The four arms, where the top of the platform is at height 0."""
    pixels, at = texture.load(), joints(pose)
    for quarter in range(4):
        cos, sin = round(math.cos(quarter * math.pi / 2)), round(math.sin(quarter * math.pi / 2))
        for c in boxes:
            radius, height, angle = at[c.bone]

            def move(p):
                y = p[1] * math.cos(angle) + p[2] * math.sin(angle) + height - HEIGHT
                z = p[2] * math.cos(angle) - p[1] * math.sin(angle) - radius
                return p[0] * cos + z * sin, y, z * cos - p[0] * sin
            for face, (p0, u, v, cols, rows) in c.faces().items():
                def texel(i, j, rect=c.uv_rects()[face], lit=c.bone == "light"):
                    return pixels[rect[0] + i, rect[1] + j], lit
                yield turned((p0, u, v, cols, rows, gen_suits.NORMALS[face], texel), move)


def platform_faces():
    """Read back through the block states, so a wrong turn shows."""
    load = {name: Image.open(os.path.join(gen_textures.TEX, "block", f"suit_gantry_{name}.png")).convert("RGBA").load()
            for name in ("center", "edge", "corner", "side")}
    for part, (name, turn) in PARTS.items():
        x, z = (part % 3 - 1) * 16, (part // 3 - 1) * 16
        cos, sin = round(math.cos(math.radians(turn))), round(math.sin(math.radians(turn)))

        def move(p):
            return p[0] * cos - p[2] * sin + x, p[1], p[0] * sin + p[2] * cos + z
        yield turned(((-8, 0, -8), (1, 0, 0), (0, 0, 1), 16, 16, (0, 1, 0),
                      lambda i, j, name=name: (load[name][i, j], False)), move)
        for quarter in range(4):
            def around(p, c=round(math.cos(quarter * math.pi / 2)), s=round(math.sin(quarter * math.pi / 2))):
                return p[0] * c - p[2] * s + x, p[1], p[0] * s + p[2] * c + z
            yield turned(((8, 0, -8), (-1, 0, 0), (0, -1, 0), 16, HEIGHT, (0, 0, -1),
                          lambda i, j: (load["side"][i, j + 16 - HEIGHT], False)), around)


def preview(path):
    """Idle with the suit in it, the arms rising, at work at each group, and finished; then the same from the front."""
    boxes, arm = make_arm(), None
    arm = Image.open(os.path.join(gen_textures.TEX, "entity", "suit_gantry_arm.png")).convert("RGBA")
    built, rows = gen_suits.build_all(), []
    for mark, yaw, pitch in (("mark_3", 30, 28), ("mark_6", 0, 12), ("mark_2", 60, 45)):
        textures, cubes = gen_suits.preview_textures(mark, built[mark], {}), gen_suits.worn(built[mark])

        def show(raised, position, who, sunk=0.0):
            extra = list(platform_faces()) + (list(arm_faces(boxes, arm, arm_pose(raised, position))) if raised else [])
            return gen_suits.render(cubes if who != "player" else [], textures, yaw, 0, scale=5, pitch_deg=pitch, width=72,
                                    bottom=-34, top=54, worn=position, bare=who != "suit", extra=extra)
        rows.append([show(0, 1, "suit"), show(0.5, 0, "player"), show(1, 0.1, "both"), show(1, 0.4, "both")])
        rows.append([show(1, 0.6, "both"), show(1, 0.88, "both"), show(1, 1, "both"), show(0, 1, "both")])
    gen_suits.sheet(rows).save(path)


def main():
    make_platform()
    write_block_models()
    make_arm()
    print("platform written")
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
