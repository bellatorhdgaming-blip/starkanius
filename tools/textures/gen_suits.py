#!/usr/bin/env python3
"""Builds the 3D suit models of Stark Fusion: Palladium model layers, their textures, render layers, and previews.

Run from the repo root:  python tools/textures/gen_suits.py [--preview DIR [--tint CHANNEL=#RRGGBB ...]]
Tests:                   python tools/textures/test_gen_suits.py

Every suit piece has four render layers on the same model, one texture each (stark_fusion:suit/<mark>_<piece>_<layer>,
the naming SuitStyles.java uses): primary and secondary hold the paintable plates as near-grey texels that the
stark_fusion:suit_paint value tints, detail keeps its own colours, and glow holds the lights, tinted and emissive.
A texel is colour / default tint, and the default tint is the main key colour / 0.9, so the unpainted suit looks as
before (within rounding). `--tint primary=#3C44AA` renders the previews with that paint instead of the defaults.

Every suit is a list of boxes on the player's bones (Bedrock geometry, which Palladium loads as model layers).
Each box is painted by a style function that gets the 3D position of every texel, so a stripe or a faceplate lines
up across boxes. The texture stays at 1 texel per model unit, the same density as vanilla armor.

The redesigned suits are Stark Fusion's own designs, each with a codename, a silhouette and colours of its own:
  mark_3 "Vokter"  a knight's harness in petrol and bone, louvred visor, and a tall amber lantern slit in the chest.
They slant plates by rotating a box, and paint their plates with the
three neutral steps of RAMP instead of a shaded key colour. A part that moves is a bone of its own (SUB_BONES), turned
by a MoLang expression in the render layers (OVERRIDES).
"""
import functools
import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "stark_fusion")
TEX_SIZE = 128

PIVOTS = {
    "head": (0, 24, 0), "body": (0, 24, 0),
    "right_arm": (-5, 22, 0), "left_arm": (5, 22, 0),
    "right_leg": (-1.9, 12, 0), "left_leg": (1.9, 12, 0),
}
# Moving part -> (parent bone, pivot).
SUB_BONES = {"visor": ("head", (0, 30, -4)),
             # Hinges for back flaps. Nothing turns them yet.
             "right_flap": ("body", (-2, 22, 2)), "left_flap": ("body", (2, 22, 2))}
# Heights where one piece takes over from another. Every suit covers the player right up to them with an upright box,
# so pieces of different suits can be mixed without a gap.
JOINTS = {"neck": 24, "waist": 12, "wrist": 12, "ankle": 5}
# Poses for previews and tests: bone -> the part's x, y and z rotation in degrees, as the game sets them.
POSES = {
    "arms_forward": {"right_arm": (-90, 0, 0), "left_arm": (-90, 0, 0)},
    "arms_out": {"right_arm": (0, 0, 90), "left_arm": (0, 0, -90)},
    "walk": {"right_arm": (-40, 0, 0), "left_arm": (40, 0, 0), "right_leg": (40, 0, 0), "left_leg": (-40, 0, 0)},
}
# Ticks the mask of an openable helmet takes to open.
OPEN_TICKS = {"mark_3": 8}


def eased(start, end):
    """MoLang: 0 to 1 with soft ends while the helmet opens from `start` to `end`."""
    return f"math.hermite_blend(math.clamp((stark_fusion.helmet_open() - {start}) / {r4(end - start)}, 0, 1))"


def r4(v):
    return round(v, 4)


# How the mask moves, as MoLang for the render layers. `this` is the value the model gives the part. Model space has y
# down and the face towards -z, so -y is up, -z is forwards and a negative x_rot lifts the chin. The mask first comes
# out and up while it tilts, then slides back until it lies on top of the helmet with the gold side up.
VISOR_MOTION = {
    "x_rot": f"-90 * {eased(0.05, 0.6)}",
    "y": f"this - 3.05 * {eased(0, 0.5)}",
    "z": f"this - 1.2 * {eased(0, 0.2)} + 7.2 * {eased(0.35, 1)}",
}
# (mark, piece) -> `overrides` of its render layers.
OVERRIDES = {("mark_3", "helmet"): {"head.visor": VISOR_MOTION}}
SLOT_OF = {"helmet": "head", "chestplate": "chest", "leggings": "legs", "boots": "feet"}
SHRINK = {"helmet": ["hat"], "chestplate": ["jacket", "left_sleeve", "right_sleeve"],
          "leggings": ["left_pants", "right_pants"], "boots": ["left_pants", "right_pants"]}
GLOW_KEYS = set("ECT")
LAYERS = ("primary", "secondary", "detail", "glow")
HEADROOM = 0.9  # a plate texel is at most 0.9 of its tint, so bright edges (shade up to ~1.12) still fit
# The lightness steps of a redesigned plate, as texel values on a paint layer. They are neutral grey, so any paint keeps
# its hue in all three; hue shifts belong on detail. With the default tint, "mid" is exactly the main key colour.
RAMP = {"light": 1.0, "mid": 0.9, "shadow": 0.62}


def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def shade(c, f):
    return tuple(max(0, min(255, int(round(v * f)))) for v in c[:3]) + (c[3],)


# ------------------------------------------------------------------ geometry

class Cube:
    """A box. `rotation` is in degrees around `pivot`, with the axes and signs of a Bedrock cube."""

    def __init__(self, bone, origin, size, inflate, part, pivot=None, rotation=(0, 0, 0), flip=False):
        self.bone, self.origin, self.size, self.inflate, self.part = bone, origin, size, inflate, part
        self.pivot = pivot if pivot is not None else tuple(o + s / 2 for o, s in zip(origin, size))
        self.rotation = rotation
        self.flip = flip  # the left one of a pair, painted as a mirror image
        self.uv = None

    def box(self, grow=0.0):
        (x, y, z), (w, h, d) = self.origin, self.size
        return (x - grow, y - grow, z - grow, x + w + grow, y + h + grow, z + d + grow)

    def faces(self, grow=0.0):
        """face -> (P0, U, V, cols, rows): texel (i, j) spans P0 + i*U + j*V."""
        x0, y0, z0, x1, y1, z1 = self.box(grow)
        w, h, d = self.size
        dx, dy, dz = (x1 - x0), (y1 - y0), (z1 - z0)
        return {
            "front": ((x0, y1, z0), (dx / w, 0, 0), (0, -dy / h, 0), w, h),
            "back": ((x1, y1, z1), (-dx / w, 0, 0), (0, -dy / h, 0), w, h),
            "right": ((x0, y1, z1), (0, 0, -dz / d), (0, -dy / h, 0), d, h),
            "left": ((x1, y1, z0), (0, 0, dz / d), (0, -dy / h, 0), d, h),
            "top": ((x0, y1, z1), (dx / w, 0, 0), (0, 0, -dz / d), w, d),
            "bottom": ((x0, y0, z0), (dx / w, 0, 0), (0, 0, dz / d), w, d),
        }

    def uv_rects(self):
        u, v = self.uv
        w, h, d = self.size
        return {
            "top": (u + d, v), "bottom": (u + d + w, v), "right": (u, v + d),
            "front": (u + d, v + d), "left": (u + d + w, v + d), "back": (u + d + w + d, v + d),
        }

    def uv_size(self):
        w, h, d = self.size
        return 2 * (w + d), d + h


def mirror_x(origin, size):
    (x, y, z), (w, _, _) = origin, size
    return (-(x + w), y, z)


def rotate(point, pivot, degrees):
    """Turns a point as the game does: x, then y, then z, in model space where y points down."""
    x, y, z = (point[0] - pivot[0], pivot[1] - point[1], point[2] - pivot[2])
    a, b, c = (math.radians(v) for v in degrees)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    x, z = x * math.cos(b) + z * math.sin(b), -x * math.sin(b) + z * math.cos(b)
    x, y = x * math.cos(c) - y * math.sin(c), x * math.sin(c) + y * math.cos(c)
    return pivot[0] + x, pivot[1] - y, pivot[2] + z


def place(cube, point, opened, pose=None):
    """Where a point of the box ends up, with the mask `opened` from 0 to 1 and the player's parts turned by `pose`."""
    if any(cube.rotation):
        point = rotate(point, cube.pivot, cube.rotation)
    if cube.bone == "visor":
        px, py, pz = SUB_BONES["visor"][1]
        x, y, z = rotate(point, (px, py, pz), (visor_value("x_rot", 0, opened), 0, 0))
        point = x, y - visor_value("y", 0, opened), z + visor_value("z", 0, opened)
    bone = SUB_BONES.get(cube.bone, (cube.bone,))[0]
    if pose and bone in pose:
        point = rotate(point, PIVOTS[bone], pose[bone])
    return point


@functools.lru_cache(maxsize=None)
def visor_value(key, base, opened):
    """Works out a VISOR_MOTION expression in Python, so previews and tests follow exactly what the game is given."""
    code = VISOR_MOTION[key].replace("stark_fusion.helmet_open()", "opened").replace("math.", "").replace("this", "base")
    names = {"opened": opened, "base": base, "clamp": lambda v, a, b: max(a, min(b, v)),
             "hermite_blend": lambda t: 3 * t * t - 2 * t * t * t}
    return eval(code, {"__builtins__": {}}, names)


def limb_pair(cubes, bone_r, bone_l, origin, size, inflate, part):
    cubes.append(Cube(bone_r, origin, size, inflate, part))
    cubes.append(Cube(bone_l, mirror_x(origin, size), size, inflate, part))


def box_geometry(bulky):
    """Boxes per slot of the first, upright design. `bulky` is the cave-built Mark I: thicker plates everywhere."""
    g = 0.25 if bulky else 0.0
    slots = {"helmet": [], "chestplate": [], "leggings": [], "boots": []}
    hel = slots["helmet"]
    hel.append(Cube("head", (-4, 24, -4), (8, 8, 8), 0.65 + g, "helmet"))
    hel.append(Cube("head", (-3, 24.5, -5.1 - g), (6, 6, 1), 0.0, "faceplate"))

    ch = slots["chestplate"]
    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.4 + g, "chest"))
    ch.append(Cube("body", (-2, 18.5, -3.0 - g), (4, 4, 1), 0.0, "reactor"))
    ch.append(Cube("body", (-3.5, 16, 2.1 + g), (2, 5, 1), 0.0, "backflap"))
    ch.append(Cube("body", (1.5, 16, 2.1 + g), (2, 5, 1), 0.0, "backflap"))
    limb_pair(ch, "right_arm", "left_arm", (-8, 12, -2), (4, 12, 4), 0.4 + g, "arm")
    if bulky:
        limb_pair(ch, "right_arm", "left_arm", (-9, 20, -3), (6, 5, 6), 0.0, "pauldron")
        limb_pair(ch, "right_arm", "left_arm", (-9, 12.5, -3), (6, 5, 6), 0.0, "gauntlet")
    else:
        limb_pair(ch, "right_arm", "left_arm", (-8.6, 20.6, -2.6), (5, 4, 5), 0.0, "pauldron")
        limb_pair(ch, "right_arm", "left_arm", (-8.6, 12.6, -2.6), (5, 4, 5), 0.0, "gauntlet")

    lg = slots["leggings"]
    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.3 + g, "waist"))
    limb_pair(lg, "right_leg", "left_leg", (-3.9, 0, -2), (4, 12, 4), 0.3 + g, "leg")
    limb_pair(lg, "right_leg", "left_leg", (-3.4, 5, -3.0 - g), (3, 2, 1), 0.0, "knee")

    bt = slots["boots"]
    limb_pair(bt, "right_leg", "left_leg", (-3.9, 0, -2), (4, 5, 4), 0.45 + g, "boot")
    limb_pair(bt, "right_leg", "left_leg", (-3.9, -0.45 - g, -3.2 - g), (4, 2, 1), 0.0, "toe")
    return slots


def mark3_helmet():
    """An open shell with the mask on its own bone: brow in front, eyes set back under it, cheeks slanting to the jaw."""
    return [
        Cube("head", (-4, 24, -4), (8, 8, 8), 0.5, "m3_shell"),
        Cube("head", (-5.2, 26, -1.5), (1, 3, 3), 0.0, "m3_ear"),
        Cube("head", (4.2, 26, -1.5), (1, 3, 3), 0.0, "m3_ear"),
        Cube("visor", (-3, 29.1, -5.4), (6, 2, 1), 0.1, "m3_brow"),
        Cube("visor", (-3, 27.3, -4.65), (6, 2, 1), 0.0, "m3_eyes"),
        Cube("visor", (-2, 24.1, -5.2), (4, 5, 1), 0.0, "m3_center"),
        Cube("visor", (-3.05, 24.2, -4.85), (2, 4, 1), 0.0, "m3_cheek", pivot=(-2.05, 28.2, -4.85), rotation=(0, 15, -12)),
        Cube("visor", (1.05, 24.2, -4.85), (2, 4, 1), 0.0, "m3_cheek", pivot=(2.05, 28.2, -4.85), rotation=(0, -15, 12)),
        Cube("visor", (-2, 23.2, -5.4), (4, 2, 1), 0.1, "m3_chin"),
    ]


def pair(cubes, bone, origin, size, inflate, part, pivot=None, rotation=(0, 0, 0)):
    """The box on the right side of the player, and its mirror image on the left."""
    a, b, c = rotation
    right = Cube(bone, origin, size, inflate, part, pivot, rotation)
    (px, py, pz) = right.pivot
    cubes.append(right)
    cubes.append(Cube(bone.replace("right", "left"), mirror_x(origin, size), size, inflate, part, (-px, py, pz),
                      (a, -b, -c), flip=True))


def slim_arms(cubes):
    """The same chestplate for slim arms: arm boxes lose the outermost pixel of their width, thin plates move in."""
    result = []
    for c in cubes:
        if not c.bone.endswith("_arm"):
            result.append(c)
            continue
        (x, y, z), (w, h, d), (px, py, pz) = c.origin, c.size, c.pivot
        narrow, side = w > 2, 1 if c.bone == "right_arm" else -1
        moved = x if narrow and side < 0 else x + side
        result.append(Cube(c.bone, (moved, y, z), (w - narrow, h, d), c.inflate, c.part, (px + side, py, pz),
                           c.rotation, c.flip))
    return result


def mark3_geometry():
    """Vokter: breastplates that meet in a ridge around the lantern, layered shoulders, bone-edged gauntlets."""
    ch, lg, bt = [], [], []
    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.25, "m3_torso"))
    pair(ch, "body", (-4, 18, -3.3), (4, 5, 2), 0.0, "m3_breast", pivot=(0, 20, -3.3), rotation=(0, 12, 0))
    ch.append(Cube("body", (-1.5, 17.4, -4.1), (3, 5, 1), 0.0, "m3_core"))
    ch.append(Cube("body", (-3, 22.4, -2.9), (6, 1, 6), 0.1, "m3_collar"))
    ch.append(Cube("body", (-3, 15.7, -2.95), (6, 2, 1), 0.0, "m3_belly", rotation=(-6, 0, 0)))
    ch.append(Cube("body", (-2, 13.5, -2.8), (4, 2, 1), 0.0, "m3_belly2", rotation=(-6, 0, 0)))
    ch.append(Cube("body", (-1, 13.4, 2.0), (2, 9, 1), 0.0, "m3_spine"))
    pair(ch, "right_flap", (-4.1, 16.4, 2.3), (3, 6, 1), 0.0, "m3_flap", pivot=(-1.1, 22, 2.3), rotation=(5, 8, 0))
    pair(ch, "right_arm", (-8, 12, -2), (4, 12, 4), 0.25, "m3_sleeve")
    pair(ch, "right_arm", (-8.9, 20.7, -3), (4, 4, 6), 0.0, "m3_pauldron", pivot=(-6.9, 23, 0), rotation=(0, 0, -12))
    pair(ch, "right_arm", (-8.7, 18.8, -2.5), (4, 2, 5), 0.0, "m3_lame", pivot=(-5, 20, 0), rotation=(0, 0, -8))
    pair(ch, "right_arm", (-8.8, 12.2, -2.5), (5, 5, 5), 0.0, "m3_gauntlet")
    pair(ch, "right_arm", (-9.3, 13, -1.5), (1, 5, 3), 0.0, "m3_blade", rotation=(0, 0, 5))

    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.35, "m3_waist"))
    lg.append(Cube("body", (-1, 12.4, -3), (2, 1, 1), 0.0, "m3_buckle"))
    pair(lg, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.2, "m3_leg")
    pair(lg, "right_leg", (-3.5, 7.4, -2.8), (3, 4, 1), 0.0, "m3_thigh", rotation=(4, 0, 0))
    pair(lg, "right_leg", (-4.6, 7.2, -1.5), (1, 4, 3), 0.0, "m3_hip", rotation=(0, 0, 5))
    pair(lg, "right_leg", (-3.5, 4.9, -3.2), (3, 3, 1), 0.0, "m3_knee", rotation=(-8, 0, 0))
    pair(bt, "right_leg", (-3.9, 0, -2), (4, 5, 4), 0.45, "m3_boot")
    pair(bt, "right_leg", (-3.4, 1.6, -3), (3, 3, 1), 0.0, "m3_shin", rotation=(-5, 0, 0))
    pair(bt, "right_leg", (-3.9, -0.4, -3.9), (4, 2, 2), 0.0, "m3_toe")
    return {"helmet": mark3_helmet(), "chestplate": ch, "leggings": lg, "boots": bt, "chestplate_slim": slim_arms(ch)}


# mark -> function that returns its boxes per slot, and as chestplate_slim the chestplate for slim arms
GEOMETRY = {"mark_1": lambda: box_geometry(True), "mark_2": lambda: box_geometry(False), "mark_3": mark3_geometry}


def pack_suit(slots):
    unique = {id(c): c for cubes in slots.values() for c in cubes}
    pack(list(unique.values()))


def pack(cubes, y=0):
    """Shelf-packs boxes into a TEX_SIZE square texture from row `y`, and returns the first free row."""
    cubes = sorted(cubes, key=lambda c: -c.uv_size()[1])
    x = shelf = 0
    for c in cubes:
        w, h = c.uv_size()
        if x + w > TEX_SIZE:
            x, y, shelf = 0, y + shelf, 0
        if y + h > TEX_SIZE:
            raise SystemExit("suit texture overflow")
        c.uv = (x, y)
        x += w
        shelf = max(shelf, h)
    return y + shelf


# ------------------------------------------------------------------ styles

def inr(v, a, b):
    return a <= v <= b


def noise(x, y, z, salt=0):
    return random.Random(hash_xyz(x, y, z, salt)).random()


def hash_xyz(x, y, z, salt):
    return int((x * 73.1 + y * 179.3 + z * 283.7 + salt * 997.0) * 1000) & 0x7FFFFFFF


def style_modern(part, face, x, y, z, i, j, cols, rows, opened):
    """Mark II, not redesigned yet: keys R/r main/seam, G/g accent, D undersuit."""
    if part == "helmet":
        if face == "front":
            if inr(x, -3, 3) and inr(y, 24.5, 30.5):
                return None if opened else "G"
            return "R"
        if face in ("right", "left"):
            if z < -2.6 and y < 30:
                return "G"
            if inr(y, 26, 29) and inr(z, -1.5, 1.5):
                return "g" if inr(y, 27, 28) and inr(z, -0.5, 0.5) else "r"
            return "R"
        if face == "top":
            return "r" if abs(abs(x) - 1.5) < 0.5 and z > -3 else "R"
        if face == "back":
            return "r" if inr(y, 26.5, 27.5) else "R"
        return "D"
    if part == "faceplate":
        if opened:
            return None
        if face != "front":
            return "g"
        if j == 1 and i in (0, 1, 4, 5):
            return "E"
        if j == 4 and 1 <= i <= 4:
            return "g"
        if j == 2 and i in (0, 5):
            return "g"
        return "G"
    if part == "chest":
        if face == "front":
            if y < 17:
                if abs(x) > 2.6:
                    return "G"
                return "r" if (inr(y, 13.4, 13.6) or inr(y, 15.4, 15.6) or abs(x) < 0.6) else "R"
            return "r" if inr(y, 17, 18) or (y > 22 and abs(x) > 2.5) else "R"
        if face in ("right", "left"):
            return "G" if y < 17 else "R"
        if face == "back":
            return "r" if abs(x) < 0.6 or inr(y, 13.5, 14.5) else "R"
        return "R" if face == "top" else "D"
    if part == "reactor":
        if face != "front":
            return "W"
        edge_i, edge_j = i in (0, 3), j in (0, 3)
        if edge_i and edge_j:
            return "r"
        return "W" if edge_i or edge_j else "C"
    if part == "backflap":
        return "g" if (i in (0, cols - 1) or j in (0, rows - 1)) and face == "back" else "G"
    if part == "arm":
        if face == "bottom":
            return "C" if inr(i, 1, 2) and inr(j, 1, 2) else "D"
        if y > 20.5:
            return "R"
        if y > 16.5:
            return "G"
        return "R"
    if part == "pauldron":
        if face == "bottom":
            return "D"
        return "r" if j == rows - 1 and face != "top" else "R"
    if part == "gauntlet":
        if face == "bottom":
            return "D"
        if face == "top":
            return "g"
        return "G" if j == 0 else ("r" if j == rows - 1 else "R")
    if part == "waist":
        if face == "front" and abs(x) < 2:
            return "G"
        return "r" if j == 0 else "R"
    if part == "leg":
        if face == "top":
            return "D"
        if inr(y, 7.5, 11.5) and face != "back":
            return "G"
        return "r" if inr(y, 2.5, 3.5) else "R"
    if part == "knee":
        return "r" if face == "front" and (i in (0, 2) or j == 1) else "R"
    if part == "boot":
        if face == "bottom":
            return "T" if inr(i, 1, 2) and inr(j, 1, 2) else "K"
        if j == 0:
            return "G"
        return "K" if j == rows - 1 else "R"
    if part == "toe":
        if face == "bottom":
            return "K"
        return "K" if j == rows - 1 else ("r" if face == "top" else "R")
    return "D"


# What the letters in TEXELS paint: (layer, step of RAMP), or (detail, colour).
TEXEL_KEYS = {
    "+": ("primary", "light"), "R": ("primary", "mid"), "r": ("primary", "shadow"),
    "*": ("secondary", "light"), "G": ("secondary", "mid"), "g": ("secondary", "shadow"),
    "K": ("detail", "#1c2027"), "J": ("detail", "#393e49"),
}
# The redesigned suits drawn face by face, as each face is seen from outside. E is an eye, C the core, T a thruster and
# . a hole. A face that is not listed is filled with the part's "rest" letter. The left one of a pair is mirrored, and a
# box that is a pixel narrower on slim arms leaves out a column in the middle.
TEXELS = {
    "m3_shell": {
        "front": ["RRrGGrRR", "RRRRRRRR", "Rr....rR", "Rr....rR", "Rr....rR", "Rr....rR", "Rr....rR", "RrRRRRrR"],
        "top": ["RRrGGrRR"] * 7 + ["RRr**rRR"],
        "right": ["RRR+++RR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "rrRRRRRR", "RRRRRRRR", "RRRrRRRR", "RRRrRRRR"],
        "left": ["RR+++RRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRrr", "RRRRRRRR", "RRRRrRRR", "RRRRrRRR"],
        "back": ["RRrGGrRR", "RRrGGrRR", "RRrggrRR", "RRRRRRRR", "rrrrrrrr", "RRRRRRRR", "RRRRRRRR", "KKKKKKKK"],
        "rest": "K",
    },
    "m3_ear": {"right": ["rrr", "r*r", "rrr"], "left": ["rrr", "r*r", "rrr"], "rest": "r"},
    "m3_brow": {"front": ["G****G", "GGGGGG"], "top": ["GGGGGG"], "bottom": ["gggggg"], "back": "K", "rest": "G"},
    "m3_eyes": {"front": ["EEKKEE", "KKKKKK"], "rest": "K"},
    "m3_center": {"front": [".**.", "g**g", "g**g", "gGGg", "gGGg"], "top": [".GG."], "back": "K",
                  "right": [".", "G", "g", "G", "g"], "left": [".", "G", "g", "G", "g"], "rest": "g"},
    "m3_cheek": {"front": ["GG", "GG", "gg", "KK"], "back": "K", "bottom": "g", "rest": "G"},
    "m3_chin": {"front": ["K**K", "gGGg"], "back": "K", "bottom": "g", "rest": "G"},
    "m3_torso": {
        "front": ["RRRRRRRR"] * 2 + ["KKKKKKKK"] * 4 + ["KKKKKKKK", "KJKKKKJK", "KKKKKKKK", "KJKKKKJK", "KKKKKKKK", "KKKKKKKK"],
        "right": ["RRRR", "RRRR", "rRRr", "KKKK", "JJJJ", "KKKK", "JJJJ", "RRRR", "RRRR", "rRRr", "KKKK", "KKKK"],
        "back": ["rRRRRRRr"] + ["KKKKKKKK"] * 6 + ["KJJKKJJK", "KKKKKKKK", "KJJKKJJK", "KKKKKKKK", "KKKKKKKK"],
        "top": "R", "rest": "K"},
    "m3_breast": {"front": ["R+++", "RRRR", "RRRR", "RRRr", "GGGg"], "right": ["R", "R", "R", "r", "g"], "top": "+",
                  "bottom": "r", "back": "K", "rest": "r"},
    "m3_core": {"front": ["gGg", "KTK", "KCK", "KTK", "gGg"], "top": "G", "back": "K", "bottom": "g", "rest": "g"},
    "m3_collar": {"top": "K", "bottom": "K", "rest": "g"},
    "m3_belly": {"front": ["RR++RR", "rRRRRr"], "bottom": "r", "back": "K", "rest": "R"},
    "m3_belly2": {"front": ["RRRR", "rRRr"], "bottom": "r", "back": "K", "rest": "R"},
    "m3_spine": {"back": ["GG", "gg", "GG", "gg", "GG", "gg", "GG", "gg", "GG"], "top": "G", "rest": "g"},
    "m3_flap": {"back": ["R+R", "RRR", "RrR", "RrR", "RRR", "GGG"], "top": "R", "front": "K", "bottom": "g", "rest": "r"},
    "m3_sleeve": {
        "front": ["RRRR"] + ["KKKK"] * 4 + ["KRRK", "KJJK", "KKKK", "KJJK"] + ["KKKK"] * 3,
        "back": ["RRRR"] + ["KKKK"] * 4 + ["KRRK", "KJJK", "KKKK", "KJJK"] + ["KKKK"] * 3,
        "right": ["RRRR"] + ["KKKK"] * 4 + ["RRRR", "JJJJ", "KKKK", "JJJJ"] + ["KKKK"] * 3,
        "top": "R", "bottom": ["KKKK", "KTTK", "KTTK", "KKKK"], "rest": "K"},
    "m3_pauldron": {
        "front": ["R++R", "RRRR", "RRRr", "GGGg"], "back": ["RRRR", "RRRR", "rRRR", "gGGG"],
        "right": ["RR++RR", "RRRRRR", "RRRRRR", "GGGGGG"], "top": ["RRRR", "+RRR", "+RRR", "+RRR", "+RRR", "RRRR"],
        "left": "r", "rest": "K"},
    "m3_lame": {"front": ["RRRR", "rRRr"], "back": ["RRRR", "rRRr"], "right": ["RRRRR", "rrrrr"], "left": "r", "rest": "K"},
    "m3_gauntlet": {
        "front": ["GGGGg", "RRRRr", "R++Rr", "RRRRr", "rrrrr"], "back": ["gGGGG", "rRRRR", "rRRRR", "rRRRR", "rrrrr"],
        "right": ["GGGGG", "RRRRR", "RRRRR", "RRRRR", "rrrrr"], "left": ["ggggg", "rRRRr", "rRRRr", "rRRRr", "rrrrr"],
        "top": "g", "rest": "K"},
    "m3_blade": {"right": ["G*G", "GGG", "GGG", "gGg", "gGg"], "top": "*", "rest": "g"},
    "m3_waist": {
        "front": ["JJJJJJJJ", "RRRKKRRR", "rRrKKrRr"], "back": ["JJJJJJJJ", "RRRrrRRR", "rRRrrRRr"],
        "right": ["JJJJ", "RRRR", "rRRr"], "left": ["JJJJ", "RRRR", "rRRr"], "rest": "K"},
    "m3_buckle": {"front": ["GG"], "top": "*", "rest": "g"},
    "m3_leg": {
        "front": ["RRRR"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "back": ["RRRR", "RRRR", "RRRR", "rRRr", "KKKK", "JJJJ", "KKKK", "JJJJ"] + ["RRRR"] * 4,
        "right": ["RRRR", "RRRR", "RRRR", "RRRR", "rrrr", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "left": ["rrrr"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["rrrr"] * 4, "rest": "K"},
    "m3_thigh": {"front": ["R++", "RRR", "RRR", "GGG"], "top": "+", "bottom": "g", "back": "K", "rest": "r"},
    "m3_hip": {"right": ["R+R", "RRR", "RRR", "GGG"], "top": "+", "bottom": "g", "rest": "r"},
    "m3_knee": {"front": ["G*G", "GGG", "gGg"], "top": "*", "back": "K", "rest": "g"},
    "m3_boot": {
        "front": ["RRRR", "RRRR", "RRRR", "RRRR", "KKKK"], "back": ["GGGG", "RRRR", "RrrR", "RRRR", "KKKK"],
        "right": ["GGGG", "RRRR", "RRRR", "rRRR", "KKKK"], "left": ["gggg", "rrrr", "rrrr", "rrrr", "KKKK"],
        "top": "K", "bottom": ["KKKK", "KTTK", "KTTK", "KKKK"], "rest": "K"},
    "m3_shin": {"front": ["R+R", "RRR", "RRR"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m3_toe": {"front": ["GGGG", "KKKK"], "top": ["RRRR", "RRRR"], "right": ["RG", "KK"], "left": ["GR", "KK"],
               "rest": "K"},
}


def drawn_key(cube, face, i, j):
    """What TEXELS puts on a texel of the box: None for a hole, a palette letter, or a pair from TEXEL_KEYS."""
    if cube.flip:
        face = {"right": "left", "left": "right"}.get(face, face)
        i = cube.faces()[face][3] - 1 - i
    faces = TEXELS[cube.part]
    drawn = faces.get(face, faces["rest"])
    if isinstance(drawn, str):
        letter = drawn
    else:
        cols, row = cube.faces()[face][3], drawn[j]
        letter = row[i if i < cols // 2 else i + len(row) - cols]
    return None if letter == "." else TEXEL_KEYS.get(letter, letter)


def style_mark1(part, face, x, y, z, i, j, cols, rows, opened):
    """Mark I: scrap iron plates, rivets, rust, dark slits. M/m iron, H rivet, U rust, K black."""
    rust = "U" if noise(x, y, z, 3) < 0.03 else None
    edge = i in (0, cols - 1) and j in (0, rows - 1)
    if part == "helmet":
        if face == "bottom":
            return "K"
        if face == "front" and inr(x, -3, 3) and inr(y, 24.5, 30.5) and opened:
            return None
        if edge:
            return "H"
        if face == "top" and abs(x) < 0.6:
            return "m"
        return rust or ("m" if inr(y, 30, 30.9) else "M")
    if part == "faceplate":
        if opened:
            return None
        if face != "front":
            return "m"
        if j == 1 and i in (0, 1, 4, 5):
            return "K"
        if j == 4 and 1 <= i <= 4:
            return "K" if i % 2 else "m"
        if edge:
            return "H"
        return rust or "M"
    if part == "reactor":
        if face != "front":
            return "m"
        edge_i, edge_j = i in (0, 3), j in (0, 3)
        if edge_i and edge_j:
            return "K"
        return "m" if edge_i or edge_j else "C"
    if face == "bottom":
        if part == "boot":
            return "K"
        if part == "arm":
            return "m"
        return "K"
    if part in ("chest", "leg", "arm"):
        seam = inr(y % 4, 0, 0.6) and face not in ("top",)
        if seam:
            return "m"
        if part != "leg" and (i in (0, cols - 1)) and inr(y % 4, 3, 3.9):
            return "H"
        return rust or "M"
    if edge and j == 0 and part in ("pauldron", "gauntlet"):
        return "H"
    if part == "boot" and j == rows - 1:
        return "K"
    return rust or ("m" if j == rows - 1 else "M")


PALETTES = {
    "mark_1": {"M": "#6d6c68", "m": "#4b4a47", "H": "#9b9a95", "U": "#7e5638", "K": "#1d1d1f",
               "C": "#79d2ff", "D": "#2b2b2d"},
    "mark_2": {"R": "#c3c9d2", "r": "#737a85", "G": "#949ca8", "g": "#626973", "D": "#3a3e45",
               "K": "#25272b", "W": "#e9eef4", "E": "#d2f8ff", "C": "#bff3ff", "T": "#9fe9ff"},
    "mark_3": {"R": "#1f6660", "G": "#d9ccab", "E": "#ffbe45", "C": "#fff4d2", "T": "#f2a43c"},
}
# Paint channel -> (keys on that layer, key whose colour / HEADROOM is the default tint). Every other key is detail.
CHANNELS = {
    "mark_1": {"primary": ("Mm", "M"), "secondary": ("", "M"), "glow": ("C", "C")},
    "mark_2": {"primary": ("Rr", "R"), "secondary": ("Gg", "G"), "glow": ("ECT", "E")},
    "mark_3": {"primary": ("Rr", "R"), "secondary": ("Gg", "G"), "glow": ("ECT", "E")},
}
STYLES = {"mark_1": style_mark1, "mark_2": style_modern}
OPENABLE = {"mark_1": False, "mark_2": True, "mark_3": True}
# Marks whose open helmet is a second texture with a hole for the face, instead of a mask that moves.
OPEN_TEXTURE = {"mark_2"}


def texel_center(face_def, i, j):
    p0, u, v, _, _ = face_def
    return tuple(p0[k] + (i + 0.5) * u[k] + (j + 0.5) * v[k] for k in range(3))


def color_for(mark, key, x, y, z, i, j, cols, rows):
    base = hexc(PALETTES[mark][key])
    if key in GLOW_KEYS:
        return base
    f = 1.0 + (noise(x, y, z, 1) - 0.5) * 0.08
    if i == 0 or j == 0:
        f *= 1.08
    elif i == cols - 1 or j == rows - 1:
        f *= 0.86
    return shade(base, f)


def default_tint(mark, channel):
    key = CHANNELS[mark][channel][1]
    return tuple(min(255, int(round(v / HEADROOM))) for v in hexc(PALETTES[mark][key])[:3])


def tint_hex(rgb):
    return "#%02X%02X%02X" % tuple(rgb[:3])


def layer_of(mark, key):
    if isinstance(key, tuple):
        return key[0]
    for channel, (keys, _) in CHANNELS[mark].items():
        if key in keys:
            return channel
    return "detail"


def to_texel(col, tint):
    """The texel that, multiplied by `tint` (as the game does), gives back `col`."""
    return tuple(max(0, min(255, int(round(c * 255 / max(1, t))))) for c, t in zip(col[:3], tint)) + (col[3],)


def apply_tint(texel, tint):
    return tuple(int(round(c * t / 255)) for c, t in zip(texel[:3], tint)) + (texel[3],)


def paint(mark, slots, opened):
    """One texture per layer. A glow texel is also drawn on detail, so the glow layer always sits on a solid plate."""
    images = {layer: Image.new("RGBA", (TEX_SIZE, TEX_SIZE), (0, 0, 0, 0)) for layer in LAYERS}
    tints = {ch: default_tint(mark, ch) for ch in CHANNELS[mark]}
    style = STYLES.get(mark)
    for cubes in slots.values():
        for c in cubes:
            rects = c.uv_rects()
            for face, fd in c.faces().items():
                _, _, _, cols, rows = fd
                ox, oy = rects[face]
                for j in range(rows):
                    for i in range(cols):
                        x, y, z = texel_center(fd, i, j)
                        key = (style(c.part, face, x, y, z, i, j, cols, rows, opened) if style
                               else drawn_key(c, face, i, j))
                        if key is None:
                            continue
                        layer = layer_of(mark, key)
                        if isinstance(key, tuple) and layer != "detail":
                            step = int(round(255 * RAMP[key[1]]))
                            images[layer].putpixel((ox + i, oy + j), (step, step, step, 255))
                            continue
                        col = hexc(key[1]) if isinstance(key, tuple) else color_for(mark, key, x, y, z, i, j, cols, rows)
                        if layer == "detail":
                            images["detail"].putpixel((ox + i, oy + j), col)
                            continue
                        images[layer].putpixel((ox + i, oy + j), to_texel(col, tints[layer]))
                        if layer == "glow":
                            images["detail"].putpixel((ox + i, oy + j), col)
    return images


# ------------------------------------------------------------------ output files

def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


def model_ref(slots, name, piece):
    """The model layer id; a chestplate with a slim version gives Palladium one id per arm width."""
    model = f"stark_fusion:suit/{name}#main"
    return {"wide": model, "slim": f"stark_fusion:suit/{name}_slim#main"} if f"{piece}_slim" in slots else model


def bone_json(name, cubes):
    if name in SUB_BONES:
        parent, pivot = SUB_BONES[name]
        return {"name": name, "parent": parent, "pivot": list(pivot), "cubes": cubes}
    return {"name": name, "pivot": list(PIVOTS[name]), "cubes": cubes}


def model_layer_json(cubes):
    bones = {}
    for c in cubes:
        cube = {"origin": [r4(v) for v in c.origin], "size": list(c.size), "inflate": r4(c.inflate), "uv": list(c.uv)}
        if any(c.rotation):
            cube["pivot"] = [r4(v) for v in c.pivot]
            cube["rotation"] = [r4(v) for v in c.rotation]
        bones.setdefault(c.bone, []).append(cube)
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.stark_fusion:suit",
                "texture_width": TEX_SIZE, "texture_height": TEX_SIZE,
                "visible_bounds_width": 3, "visible_bounds_height": 3.5, "visible_bounds_offset": [0, 1.25, 0],
            },
            "bones": [bone_json(b, cs) for b, cs in bones.items()],
        }],
    }


def texture_ref(mark, layer, open_texture):
    if not open_texture:
        return f"stark_fusion:textures/entity/suit/{mark}_{layer}.png"
    return {
        "type": "palladium:configured",
        "base": f"stark_fusion:textures/entity/suit/{mark}#OPENED_{layer}.png",
        "variables": {"OPENED": {"type": "palladium:item_open", "on_false": "", "on_true": "_open"}},
    }


def layer_ids(mark, piece):
    return [f"stark_fusion:suit/{mark}_{piece}_{layer}" for layer in LAYERS]


def clean_old(mark):
    """Drops this Mark's files from before the four-layer split, and open textures it no longer uses."""
    tex_dir = os.path.join(ASSETS, "textures", "entity", "suit")
    old = [f"{mark}.png", f"{mark}_open.png"]
    if mark not in OPEN_TEXTURE:
        old += [f"{mark}_open_{layer}.png" for layer in LAYERS]
    for name in old:
        path = os.path.join(tex_dir, name)
        if os.path.exists(path):
            os.remove(path)
    rl_dir = os.path.join(ASSETS, "palladium", "render_layers", "suit")
    wanted = {f"{mark}_{piece}_{layer}.json" for piece in SLOT_OF for layer in LAYERS}
    if os.path.isdir(rl_dir):
        for name in os.listdir(rl_dir):
            if name.startswith(mark + "_") and name not in wanted:
                os.remove(os.path.join(rl_dir, name))


def write_suit(mark):
    clean_old(mark)
    slots = GEOMETRY[mark]()
    pack_suit(slots)
    tex_dir = os.path.join(ASSETS, "textures", "entity", "suit")
    os.makedirs(tex_dir, exist_ok=True)
    for opened, prefix in ((False, mark), (True, f"{mark}_open")):
        if opened and mark not in OPEN_TEXTURE:
            continue
        for layer, img in paint(mark, slots, opened).items():
            img.save(os.path.join(tex_dir, f"{prefix}_{layer}.png"))

    layers = {}
    for piece, cubes in slots.items():
        name = f"{mark}_{piece}"
        write_json(os.path.join(ASSETS, "palladium", "model_layers", "suit", f"{name}.json"), model_layer_json(cubes))
        if piece not in SLOT_OF:
            continue
        open_texture = mark in OPEN_TEXTURE and piece == "helmet"
        common = {"model_layer": model_ref(slots, name, piece), "shrink_player_parts": SHRINK[piece]}
        for layer in LAYERS:
            data = {"type": "palladium:render_layer", **common, "texture": texture_ref(mark, layer, open_texture)}
            if layer == "glow":
                data["render_type"] = "palladium:glow"
                data["light_emission"] = 15
            if layer != "detail":
                data["tint"] = {"type": "stark_fusion:suit_paint", "channel": layer,
                                "default": tint_hex(default_tint(mark, layer))}
            if (mark, piece) in OVERRIDES:
                data["overrides"] = OVERRIDES[mark, piece]
            write_json(os.path.join(ASSETS, "palladium", "render_layers", "suit", f"{name}_{layer}.json"), data)
        layers[piece] = layer_ids(mark, piece)
    return slots, layers


def patch_suit_set(mark, layers):
    path = os.path.join(ROOT, "addon", "stark_fusion", "suit_set", f"{mark}.json")
    with open(path, encoding="utf-8") as fh:
        data = json.load(fh)
    data["armor_material"].pop("asset_id", None)
    for piece, ids in layers.items():
        comps = data["slots"].setdefault(piece, {}).setdefault("components", {})
        comps["palladium:render_layers"] = {SLOT_OF[piece]: ids}
        if piece == "helmet" and OPENABLE[mark]:
            comps["palladium:openable"] = {
                "animation": "palladium:toggle_helmet",
                "opening_sound": "minecraft:block.piston.contract",
                "closing_sound": "minecraft:block.piston.extend",
            }
            if mark in OPEN_TICKS:
                comps["palladium:openable"]["time"] = OPEN_TICKS[mark]
    write_json(path, data)


# ------------------------------------------------------------------ preview renderer

NORMALS = {"front": (0, 0, -1), "back": (0, 0, 1), "right": (-1, 0, 0), "left": (1, 0, 0), "top": (0, 1, 0),
           "bottom": (0, -1, 0)}
LIGHT = {"front": 1.0, "back": 0.8, "right": 0.88, "left": 0.88, "top": 1.0, "bottom": 0.6}
PREVIEW_BACKGROUND = (228, 222, 204, 255)
# A plain player head (hair, skin, eyes) to wear the helmets, so an open one shows what is inside it.
PLAYER_FACE = ["HHHHHHHH", "HHHHHHHH", "HSSSSSSH", "SSSSSSSS", "SWBSSBWS", "SSSNNSSS", "SSMMMMSS", "SSSSSSSS"]
BODY_SKIN = "#c69474"
PLAYER_COLORS = {"H": "#4a3222", "S": "#c69474", "W": "#f4f4f4", "B": "#4a3a8a", "N": "#a87458", "M": "#8a5140"}


def subtract(a, b):
    return tuple(p - q for p, q in zip(a, b))


def player(slim=False):
    """The player inside the suit, so a gap in the armor shows as bare skin."""
    arm, left = ((3, 12, 4), -7) if slim else ((4, 12, 4), -8)
    boxes = [Cube("head", (-4, 24, -4), (8, 8, 8), 0.0, "player"), Cube("body", (-4, 12, -2), (8, 12, 4), 0.0, "skin")]
    pair(boxes, "right_arm", (left, 12, -2), arm, 0.0, "skin")
    pair(boxes, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.0, "skin")
    return boxes


def player_texel(part, face, i, j):
    if part != "player":
        return hexc(BODY_SKIN)
    if face == "front":
        return hexc(PLAYER_COLORS[PLAYER_FACE[j][i]])
    return hexc(PLAYER_COLORS["H" if face == "top" or (face != "bottom" and j < 5) else "S"])


def preview_textures(mark, slots, paint_override):
    """closed/open -> (plates, glow): the generated layers put together the way the game draws them."""
    result = {}
    for opened in (False, True):
        layers = paint(mark, slots, opened and mark in OPEN_TEXTURE)
        for channel in CHANNELS[mark]:
            tint = paint_override.get(channel, default_tint(mark, channel))
            img = layers[channel]
            img.putdata([apply_tint(px, tint) if px[3] else px for px in img.getdata()])
        plates = layers["primary"]
        plates.alpha_composite(layers["secondary"])
        plates.alpha_composite(layers["detail"])
        result[opened] = plates.load(), layers["glow"].load()
    return result


def preview_faces(cubes, textures, opened, pose=None):
    """(corner, U, V, cols, rows, normal, texel function) per visible face, in the suit's own space."""
    plates, glow = textures[opened > 0]
    for c in cubes:
        rects = c.uv_rects() if c.uv else None
        for face, (p0, u, v, cols, rows) in c.faces(grow=c.inflate).items():
            corner = place(c, p0, opened, pose)
            u = subtract(place(c, tuple(a + b for a, b in zip(p0, u)), opened, pose), corner)
            v = subtract(place(c, tuple(a + b for a, b in zip(p0, v)), opened, pose), corner)
            origin = place(c, (0, 0, 0), opened, pose)
            normal = subtract(place(c, NORMALS[face], opened, pose), origin)
            if rects is None:
                def texel(i, j, face=face, part=c.part):
                    return player_texel(part, face, i, j), False
            else:
                def texel(i, j, rect=rects[face]):
                    at = rect[0] + i, rect[1] + j
                    return (glow[at], True) if glow[at][3] else (plates[at], False)
            yield corner, u, v, cols, rows, normal, texel


def render(cubes, textures, yaw_deg, opened, scale=12, pitch_deg=12, width=26, bottom=-3, top=35, pose=None,
           slim=False):
    """Draws the boxes with a depth buffer, so plates that cut into each other come out as in the game."""
    a, p = math.radians(yaw_deg), math.radians(pitch_deg)

    def project(pt):
        x, y, z = pt
        xr = x * math.cos(a) - z * math.sin(a)
        zr = x * math.sin(a) + z * math.cos(a)
        return xr, y * math.cos(p) + zr * math.sin(p), zr * math.cos(p) - y * math.sin(p)

    w, h = int(round(width * scale)), int(round((top - bottom) * scale))
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pixels, depths = img.load(), {}
    for corner, u, v, cols, rows, normal, texel in preview_faces(player(slim) + cubes, textures, opened, pose):
        # The suits are drawn without backface culling, as Palladium's default render type does.
        (ox, oy, od), (ux, uy, ud), (vx, vy, vd) = project(corner), project(u), project(v)
        det = ux * vy - uy * vx
        if abs(det) < 1e-9:
            continue
        light = sum(n * n * LIGHT[name] for n, name in
                    ((normal[0], "right"), (normal[1], "top" if normal[1] > 0 else "bottom"),
                     (normal[2], "back" if normal[2] > 0 else "front")))
        xs = [ox + ux * i + vx * j for i in (0, cols) for j in (0, rows)]
        ys = [oy + uy * i + vy * j for i in (0, cols) for j in (0, rows)]
        for py in range(max(0, int((top - max(ys)) * scale)), min(h, int((top - min(ys)) * scale) + 2)):
            sy = top - (py + 0.5) / scale - oy
            for px in range(max(0, int((min(xs) + width / 2) * scale)), min(w, int((max(xs) + width / 2) * scale) + 2)):
                sx = (px + 0.5) / scale - width / 2 - ox
                i, j = (sx * vy - sy * vx) / det, (ux * sy - uy * sx) / det
                if not (0 <= i < cols and 0 <= j < rows):
                    continue
                depth = od + ud * i + vd * j
                if depth >= depths.get((px, py), 1e9):
                    continue
                col, glows = texel(int(i), int(j))
                if col[3]:
                    depths[px, py] = depth
                    pixels[px, py] = col if glows else shade(col, light)
    return img


def sheet(rows, gap=14):
    """Rows of images on one background."""
    width = max(sum(t.width + gap for t in row) for row in rows) + gap
    out = Image.new("RGBA", (width, sum(max(t.height for t in row) + gap for row in rows) + gap), PREVIEW_BACKGROUND)
    y = gap
    for row in rows:
        x = gap
        for t in row:
            out.paste(t, (x, y), t)
            x += t.width + gap
        y += max(t.height for t in row) + gap
    return out


def helmet_sheet(mark, slots, paint_override, second_paint):
    """Closed from four sides, the mask at every quarter of the way, another paint, and the sizes seen in play."""
    textures = preview_textures(mark, slots, paint_override)
    other = preview_textures(mark, slots, second_paint)
    helmet, everything = slots["helmet"], worn(slots)
    close = {"scale": 20, "width": 21, "bottom": 19, "top": 36, "pitch_deg": 8}
    near = [c for c in everything if c.bone in ("head", "visor", "body")]
    steps = (0, 0.25, 0.5, 0.75, 1)
    small = [render(cubes, textures, yaw, opened, scale=px / size, width=width, bottom=bottom, top=bottom + size)
             for cubes, size, width, bottom in ((everything, 36, 20, -1), (helmet, 15, 17, 20))
             for px in (32, 64, 128) for yaw, opened in ((0, 0), (35, 0), (35, 1))]
    return sheet([
        [render(near, textures, yaw, 0, **close) for yaw in (0, 35, 90, 180)],
        [render(near, textures, 35, opened, **close) for opened in steps],
        [render(near, textures, 90, opened, **close) for opened in steps],
        [render(near, textures, 0, opened, **close) for opened in steps],
        [render(near, other, yaw, opened, **close) for yaw, opened in ((0, 0), (35, 0), (90, 0), (0, 1), (35, 1))],
        small[:9], small[9:],
    ])


def worn(slots, slim=False):
    """Every box one player wears, with the chestplate that fits the arms."""
    chest = slots["chestplate_slim"] if slim and "chestplate_slim" in slots else slots["chestplate"]
    return slots["helmet"] + chest + slots["leggings"] + slots["boots"]


GREY = {"primary": (0xA0, 0xA0, 0xA0), "secondary": (0xA0, 0xA0, 0xA0)}
BLUE = {"primary": (0x3C, 0x44, 0xAA)}


def suit_sheet(built, scale=12):
    """The suits side by side: four sides, all grey, blue paint, poses, slim arms and open masks, and small sizes."""
    marks = list(built)
    looks = {name: {m: preview_textures(m, built[m], paint) for m in marks}
             for name, paint in (("own", {}), ("grey", GREY), ("blue", BLUE))}

    def show(mark, yaw, look="own", opened=0, slim=False, **options):
        options = {"scale": scale, "width": 24, "bottom": -4, "top": 37, **options}
        return render(worn(built[mark], slim), looks[look][mark], yaw, opened, slim=slim, **options)

    rows = [[show(m, yaw) for yaw in (0, 35, 90, 180, 215)] for m in marks]
    for look in ("grey", "blue"):
        rows.append([show(m, yaw, look, scale=scale * 0.75) for yaw in (0, 35) for m in marks])
    for name, pose in POSES.items():
        wide = {"pose": pose, "width": 32, "scale": scale * 0.75}
        rows.append([show(m, yaw, **wide) for m in marks for yaw in ((35, 90) if name != "arms_out" else (0, 180))])
    rows.append([show(m, yaw, slim=True, scale=scale * 0.75) for m in marks for yaw in (0, 35)])
    rows.append([show(m, 35, opened=1, scale=scale * 0.75) for m in marks if OPENABLE[m]])
    rows.append([show(m, yaw, scale=px / 41) for px in (32, 64, 128) for m in marks for yaw in (0, 35)])
    return sheet(rows)


def preview(out_dir, built, paint_override):
    os.makedirs(out_dir, exist_ok=True)
    views = [(0, 0), (35, 0), (180, 0), (0, 1)]
    suffix = "".join(f"_{ch}-{tint_hex(c)[1:]}" for ch, c in sorted(paint_override.items()))
    for mark, slots in built.items():
        textures = preview_textures(mark, slots, paint_override)
        cubes = worn(slots)
        tiles = [render(cubes, textures, yaw, opened) for yaw, opened in views if OPENABLE[mark] or not opened]
        sheet([tiles]).save(os.path.join(out_dir, f"{mark}_preview{suffix}.png"))
    suit_sheet(built).save(os.path.join(out_dir, "drakter-ark.png"))
    helmet_sheet("mark_3", built["mark_3"], paint_override, BLUE).save(os.path.join(out_dir, f"hjelm-ark{suffix}.png"))


def build_all():
    """Writes every suit and returns mark -> slots, the boxes with their place in the texture."""
    built = {}
    for mark in ("mark_1", "mark_2", "mark_3"):
        slots, layers = write_suit(mark)
        patch_suit_set(mark, layers)
        built[mark] = slots
    return built


def main():
    built = build_all()
    if "--preview" in sys.argv:
        paint_override = {}
        for n, arg in enumerate(sys.argv):
            if arg == "--tint":
                channel, color = sys.argv[n + 1].split("=")
                if channel not in ("primary", "secondary", "glow"):
                    raise SystemExit(f"unknown paint channel: {channel}")
                paint_override[channel] = hexc(color)[:3]
        preview(sys.argv[sys.argv.index("--preview") + 1], built, paint_override)
    print("suits written")


if __name__ == "__main__":
    main()
