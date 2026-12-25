#!/usr/bin/env python3
"""Builds the 3D suit models of Stark Fusion: Palladium model layers, their textures, render layers, and previews.

Run from the repo root:  python tools/textures/gen_suits.py [--preview DIR [--tint CHANNEL=#RRGGBB ...]]
Tests:                   python tools/textures/test_gen_suits.py

Every suit piece has four render layers on the same model, one texture each (stark_fusion:suit/<mark>_<piece>_<layer>,
the naming SuitStyles.java uses): primary and secondary hold the paintable plates as near-grey texels that the
stark_fusion:suit_paint value tints, detail keeps its own colours, and glow holds the lights, tinted and emissive.
A plate texel is colour / default tint, and the default tint is the main key colour / 0.9. A light is a white texel, and
its default tint is the colour of the lights on that piece (GLOW_LETTERS). `--tint primary=#3C44AA` renders the previews with that paint instead of the defaults.

Every suit is a list of boxes on the player's bones (Bedrock geometry, which Palladium loads as model layers).
Each box is painted from TEXELS, face by face. The texture stays at 1 texel per model unit, the same density as vanilla armor.

The suits follow the films' design language, adapted to Minecraft:
  mark_1  crude and bulky: dull iron plates, welded, riveted and uneven, with a flamethrower on the right arm.
  mark_2  the prototype: smooth bare silver with light panel lines, small round shoulders and slim cuffs.
  mark_3  red and gold: a chest that rises towards the reactor, gold upper arms and thighs, red outer plates.
  mark_5  the suitcase suit: slim silver and red, built of low slats with gaps between, as if folded out of a case. No
          shoulder plates, and no thrusters, for it cannot fly.
  mark_6  the Mark III family, sleeker and darker: a triangular reactor, a V of plates below it, close-fitting arms with
          a laser emitter on the wrist, red thighs with gold sides, fins on the boots.
They slant plates by rotating a box, and paint their plates with the
three neutral steps of RAMP instead of a shaded key colour. A part that moves is a bone of its own, turned by MoLang
expressions in the render layers: the mask (visor_motion) when the helmet opens, and every plate (PLATE_MOTION) while
the suit goes on. The preview works out the same expressions, so it shows what the game does.
"""
import functools
import itertools
import json
import math
import os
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
             # Hinges for back flaps. They swing in while the suit goes on.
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
# The Marks with a helmet that opens -> the ticks its mask takes.
OPEN_TICKS = {"mark_2": 8, "mark_3": 8, "mark_5": 8, "mark_6": 8}


def r4(v):
    return round(v, 4)


def suit_up(start, end):
    """MoLang: 0 to 1 while the suit-up goes from `start` to `end`, as shares of the whole time. 1 when nothing goes on."""
    return f"stark_fusion.suit_up({r4(start):g}, {r4(end):g})"


# When the helmet and the mask go on, in every suit. See PLATE_MOTION for the rest.
HELMET_UP, MASK_DOWN = (0.74, 0.88), (0.88, 1)
# How open the mask is. While the suit goes on it waits on top of the helmet, and claps shut at the very end.
MASK_OPEN = f"math.max(stark_fusion.helmet_open(), 1 - {suit_up(*MASK_DOWN)})"


def eased(start, end):
    """MoLang: 0 to 1 with soft ends while the helmet opens from `start` to `end`."""
    return f"math.hermite_blend(math.clamp(({MASK_OPEN} - {start}) / {r4(end - start)}, 0, 1))"


# How the mask moves, as MoLang for the render layers. `this` is the value the model gives the part. Model space has y
# down and the face towards -z, so -y is up, -z is forwards and a negative x_rot lifts the chin. The mask first comes
# out and up while it tilts, then slides back until it lies on top of the helmet with its outside up.
def visor_motion(back):
    """While the helmet rises, the mask hides just under its crown, `back` pixels further in, and comes out on top."""
    hidden = f"(1 - {suit_up(0.8, 0.88)})"
    return {
        "x_rot": f"-90 * {eased(0.05, 0.6)}",
        "y": f"this - 3.05 * {eased(0, 0.5)} + 3 * {hidden}",
        "z": f"this - 1.2 * {eased(0, 0.2)} + 7.2 * {eased(0.35, 1)} + {back} * {hidden}",
    }


# How far back the mask has to be to hide inside the helmet, for masks of different lengths.
VISOR_MOTIONS = {"mark_2": visor_motion(0.5), "mark_3": visor_motion(0.7), "mark_5": visor_motion(0.5),
                 "mark_6": visor_motion(0.35)}
VISOR_MOTION = VISOR_MOTIONS["mark_3"]
# The helmet rises from the collar. It is drawn from the first moment it moves, and before that it has no size at all:
# with only its height at 0 it would lie as a flat plate through the neck.
HELMET_MOTION = {
    "x_scale": f"this * math.clamp(20 * {suit_up(*HELMET_UP)}, 0, 1)",
    "y_scale": f"this * {suit_up(*HELMET_UP)}",
    "z_scale": f"this * math.clamp(20 * {suit_up(*HELMET_UP)}, 0, 1)",
}
SLOT_OF = {"helmet": "head", "chestplate": "chest", "leggings": "legs", "boots": "feet"}
SHRINK = {"helmet": ["hat"], "chestplate": ["jacket", "left_sleeve", "right_sleeve"],
          "leggings": ["left_pants_leg", "right_pants_leg"], "boots": ["left_pants_leg", "right_pants_leg"]}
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
        self.slim = False  # a pixel narrower than it is drawn in TEXELS, for slim arms
        self.uv = None
        self.plate = None  # the name of the bone of its own that moves it, and
        self.hinge = None  # that bone's pivot
        self.motion = VISOR_MOTION if bone == "visor" else {}  # MoLang for the bone that moves it
        self.limb_motion = {}  # and for the player's part that bone is on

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


@functools.lru_cache(maxsize=None)
def molang(code, base, opened, worn=1.0):
    """Works out an `overrides` expression in Python, with the mask `opened` and the suit-up at `worn`, both 0 to 1.
    suit_up is SuitUpTimeline.progress in Java."""
    def progress(start, end):
        left = 1 - max(0, min(1, (worn - start) / (end - start)))
        return 1 - left * left
    code = (code.replace("stark_fusion.helmet_open()", "opened").replace("stark_fusion.", "").replace("math.", "")
            .replace("this", "base"))
    names = {"opened": opened, "base": base, "suit_up": progress, "clamp": lambda v, a, b: max(a, min(b, v)),
             "max": max, "hermite_blend": lambda t: 3 * t * t - 2 * t * t * t}
    return eval(code, {"__builtins__": {}}, names)


def visor_value(key, base, opened):
    return molang(VISOR_MOTION[key], base, opened)


def moved(point, pivot, motion, opened, worn):
    """A point on a bone that `motion` moves: scaled and turned around the bone's pivot, then shifted, as ModelPart does."""
    def value(key, base):
        return molang(motion[key], base, opened, worn) if key in motion else base
    scale = [value(axis + "_scale", 1) for axis in "xyz"]
    point = tuple(p + (q - p) * f for p, q, f in zip(pivot, point, scale))
    x, y, z = rotate(point, pivot, [value(axis + "_rot", 0) for axis in "xyz"])
    return x + value("x", 0), y - value("y", 0), z + value("z", 0)


def place(cube, point, opened, pose=None, worn=1):
    """Where a point of the box ends up, with the mask `opened` from 0 to 1, the player's parts turned by `pose`, and the
    suit-up come as far as `worn`."""
    if any(cube.rotation):
        point = rotate(point, cube.pivot, cube.rotation)
    bone, pivot = SUB_BONES.get(cube.bone, (cube.bone, None))
    if cube.motion:
        point = moved(point, cube.hinge or pivot, cube.motion, opened, worn)
    if cube.limb_motion:
        point = moved(point, PIVOTS[bone], cube.limb_motion, opened, worn)
    if pose and bone in pose:
        point = rotate(point, PIVOTS[bone], pose[bone])
    return point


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


def pair(cubes, bone, origin, size, inflate, part, pivot=None, rotation=(0, 0, 0), lift=0):
    """The box on the right side of the player, and its mirror image on the left. Two that cut into each other in the
    middle need a small `lift` of the left one, or their tops and bottoms flicker."""
    a, b, c = rotation
    right = Cube(bone, origin, size, inflate, part, pivot, rotation)
    (px, py, pz) = right.pivot
    cubes.append(right)
    x, y, z = mirror_x(origin, size)
    cubes.append(Cube(bone.replace("right", "left"), (x, y + lift, z), size, inflate, part, (-px, py + lift, pz),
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
        result[-1].slim = narrow
    return result


def reactor(cubes, bottom, front, part):
    """The arc reactor: a round light in a dark rim, always in the middle of the chest."""
    cubes.append(Cube("body", (-2.5, bottom, front), (5, 5, 1), 0.0, part))


def mark1_geometry():
    """Iron plates bent and welded around a man. No two sides alike, and the fuel tank hangs on the back."""
    hel, ch, lg, bt = [], [], [], []
    hel.append(Cube("head", (-4, 24, -4), (8, 8, 8), 0.5, "m1_shell"))
    hel.append(Cube("head", (-3.4, 31.8, -3.6), (7, 1, 7), 0.0, "m1_top"))
    hel.append(Cube("head", (-3.5, 24.2, -5.1), (7, 6, 1), 0.0, "m1_face", pivot=(0, 24.2, -4.6), rotation=(5, 0, 0)))
    hel.append(Cube("head", (-4, 29.4, -6), (8, 2, 2), 0.0, "m1_brow", rotation=(0, 0, 1.5)))
    hel.append(Cube("head", (-5.2, 25.6, -2), (1, 4, 4), 0.0, "m1_patch"))
    hel.append(Cube("head", (4.2, 26.5, -1.4), (1, 2, 2), 0.0, "m1_bolt"))

    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.25, "m1_torso"))
    ch.append(Cube("body", (-4, 16.6, -3.8), (8, 7, 2), 0.0, "m1_plate"))
    reactor(ch, 17.4, -4.4, "m1_reactor")
    ch.append(Cube("body", (-3.5, 13.4, -3.3), (7, 3, 1), 0.0, "m1_belly", rotation=(-6, 0, 2)))
    ch.append(Cube("body", (-3.5, 14, 2.1), (7, 9, 3), 0.0, "m1_tank"))
    pair(ch, "right_arm", (-8, 12, -2), (4, 12, 4), 0.2, "m1_sleeve")
    ch.append(Cube("right_arm", (-9.9, 20.2, -3), (5, 5, 6), 0.0, "m1_bigshoulder", rotation=(0, 0, -10)))
    ch.append(Cube("left_arm", (4.7, 20.6, -3), (5, 4, 6), 0.0, "m1_shoulder", rotation=(0, 0, 5)))
    pair(ch, "right_arm", (-8.8, 12.2, -2.6), (5, 5, 5), 0.1, "m1_gauntlet")
    ch.append(Cube("right_arm", (-10.6, 11, -1.5), (2, 7, 3), 0.0, "m1_flamer"))
    ch.append(Cube("left_arm", (8.6, 13.2, -1.5), (1, 3, 3), 0.0, "m1_weld"))

    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.35, "m1_waist"))
    pair(lg, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.2, "m1_leg")
    pair(lg, "right_leg", (-4, 7.6, -3), (4, 4, 1), 0.0, "m1_thigh", rotation=(3, 0, 0))
    pair(lg, "right_leg", (-4.8, 6.6, -2.1), (1, 5, 4), 0.0, "m1_hip")
    lg.append(Cube("right_leg", (-4.05, 4.8, -3.6), (4, 3, 2), 0.0, "m1_bigknee"))
    lg.append(Cube("left_leg", (0.5, 5.2, -3.1), (3, 2, 1), 0.0, "m1_knee"))
    pair(bt, "right_leg", (-3.9, 0, -2), (4, 5, 4), 0.45, "m1_boot")
    pair(bt, "right_leg", (-4.1, -0.4, -4.3), (4, 3, 2), 0.0, "m1_toe")
    pair(bt, "right_leg", (-4.9, 0.4, -1.5), (1, 3, 3), 0.0, "m1_clamp")
    return {"helmet": hel, "chestplate": ch, "leggings": lg, "boots": bt, "chestplate_slim": slim_arms(ch)}


def mark2_geometry():
    """The sleek one: the same build as Mark III with thinner plates that lie close to the body."""
    hel, ch, lg, bt = [], [], [], []
    hel.append(Cube("head", (-4, 24, -4), (8, 8, 8), 0.5, "m2_shell"))
    pair(hel, "head", (-4.9, 26, -1.5), (1, 3, 3), 0.0, "m2_ear")
    pair(hel, "visor", (-3, 28.9, -5.3), (3, 3, 1), 0.0, "m2_brow", pivot=(0, 28.9, -5.3), rotation=(0, 8, 0),
         lift=0.05)
    hel.append(Cube("visor", (-3, 27.4, -4.65), (6, 2, 1), 0.0, "m2_eyes"))
    hel.append(Cube("visor", (-1, 27.2, -5.35), (2, 2, 1), 0.0, "m2_bridge"))
    pair(hel, "visor", (-3, 24.2, -5.2), (3, 4, 1), 0.0, "m2_cheek", pivot=(0, 28.2, -5.2), rotation=(0, 8, 0),
         lift=0.05)
    hel.append(Cube("visor", (-2, 23.2, -5.3), (4, 2, 1), 0.0, "m2_chin"))

    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.25, "m2_torso"))
    pair(ch, "body", (-4, 18, -2.9), (4, 5, 2), 0.0, "m2_breast", pivot=(0, 20, -2.9), rotation=(0, 8, 0), lift=0.05)
    reactor(ch, 17.1, -3.5, "m2_reactor")
    ch.append(Cube("body", (-3, 15.6, -2.7), (6, 2, 1), 0.0, "m2_belly"))
    ch.append(Cube("body", (-2, 13.5, -2.6), (4, 2, 1), 0.0, "m2_belly2"))
    pair(ch, "right_flap", (-3.8, 15.8, 1.9), (3, 6, 1), 0.0, "m2_flap", pivot=(-0.8, 21.8, 1.9), rotation=(5, 0, 0))
    pair(ch, "right_arm", (-8, 12, -2), (4, 12, 4), 0.2, "m2_sleeve")
    pair(ch, "right_arm", (-8.4, 22.6, -2.5), (4, 2, 5), 0.05, "m2_cap", rotation=(0, 0, -6))
    pair(ch, "right_arm", (-8.9, 20.2, -2.5), (2, 3, 5), 0.0, "m2_capside", rotation=(0, 0, 12))
    pair(ch, "right_arm", (-8.4, 12.4, -2.5), (4, 4, 5), 0.0, "m2_cuff", rotation=(4, 0, 0))

    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.35, "m2_waist"))
    pair(lg, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.2, "m2_leg")
    pair(lg, "right_leg", (-3.5, 7.6, -2.6), (3, 4, 1), 0.0, "m2_thigh", rotation=(3, 0, 0))
    pair(lg, "right_leg", (-2.9, 5.4, -2.7), (2, 2, 1), 0.0, "m2_knee")
    pair(bt, "right_leg", (-3.9, 0, -2), (4, 5, 4), 0.45, "m2_boot")
    pair(bt, "right_leg", (-3.9, -0.4, -3.4), (4, 2, 1), 0.0, "m2_toe")
    pair(bt, "right_leg", (-2.9, 1.6, 1.8), (2, 3, 1), 0.0, "m2_heel", rotation=(-5, 0, 0))
    return {"helmet": hel, "chestplate": ch, "leggings": lg, "boots": bt, "chestplate_slim": slim_arms(ch)}


def mark3_geometry():
    """The strong one: breastplates that meet in a raised centre, broad shoulders, heavy gauntlets and boots."""
    ch, lg, bt = [], [], []
    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.25, "m3_torso"))
    pair(ch, "body", (-4, 18, -3.3), (4, 5, 2), 0.0, "m3_breast", pivot=(0, 20, -3.3), rotation=(0, 12, 0), lift=0.05)
    reactor(ch, 17.1, -4.0, "m3_reactor")
    ch.append(Cube("body", (-3, 22.4, -2.9), (6, 1, 6), 0.1, "m3_collar"))
    ch.append(Cube("body", (-3, 15.7, -2.95), (6, 2, 1), 0.0, "m3_belly", rotation=(-6, 0, 0)))
    ch.append(Cube("body", (-2, 13.5, -2.8), (4, 2, 1), 0.0, "m3_belly2", rotation=(-6, 0, 0)))
    ch.append(Cube("body", (-1, 13.4, 2.0), (2, 9, 1), 0.0, "m3_spine"))
    pair(ch, "right_flap", (-4.1, 16.4, 2.3), (3, 6, 1), 0.0, "m3_flap", pivot=(-1.1, 22, 2.3), rotation=(5, 8, 0))
    pair(ch, "right_arm", (-8, 12, -2), (4, 12, 4), 0.2, "m3_sleeve")
    pair(ch, "right_arm", (-8.9, 20.7, -3), (4, 4, 6), 0.0, "m3_pauldron", pivot=(-6.9, 23, 0), rotation=(0, 0, -12))
    pair(ch, "right_arm", (-8.55, 17.4, -2), (4, 3, 4), 0.3, "m3_bicep")
    pair(ch, "right_arm", (-8.9, 12.1, -2.5), (5, 4, 5), 0.0, "m3_gauntlet")
    pair(ch, "right_arm", (-9.3, 12.8, -1.5), (1, 4, 3), 0.0, "m3_vambrace", rotation=(0, 0, -3))

    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.35, "m3_waist"))
    lg.append(Cube("body", (-1, 12.2, -2.9), (2, 1, 1), 0.0, "m3_buckle"))
    pair(lg, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.2, "m3_leg")
    pair(lg, "right_leg", (-3.5, 7.6, -2.8), (3, 4, 1), 0.0, "m3_thigh", rotation=(4, 0, 0))
    pair(lg, "right_leg", (-4.6, 7.4, -1.5), (1, 4, 3), 0.0, "m3_hip", rotation=(0, 0, -3))
    pair(lg, "right_leg", (-3.55, 4.9, -3.3), (3, 3, 1), 0.0, "m3_knee", rotation=(-8, 0, 0))
    pair(bt, "right_leg", (-3.9, 0, -2), (4, 5, 4), 0.45, "m3_boot")
    pair(bt, "right_leg", (-3.4, 1.6, -3), (3, 3, 1), 0.0, "m3_shin", rotation=(-5, 0, 0))
    pair(bt, "right_leg", (-3.9, -0.4, -3.9), (4, 2, 2), 0.0, "m3_toe")
    return {"helmet": mark3_helmet(), "chestplate": ch, "leggings": lg, "boots": bt, "chestplate_slim": slim_arms(ch)}


def mark5_geometry():
    """The one from the suitcase: slats that lap over each other like a folded case, tight on the arms, bare shoulders."""
    hel, ch, lg, bt = [], [], [], []
    hel.append(Cube("head", (-4, 24, -4), (8, 8, 8), 0.5, "m5_shell"))
    hel.append(Cube("visor", (-3, 29.3, -5.35), (6, 2, 1), 0.1, "m5_brow"))
    hel.append(Cube("visor", (-3, 27.3, -4.65), (6, 2, 1), 0.0, "m5_eyes"))
    hel.append(Cube("visor", (-1, 25.3, -5.35), (2, 3, 1), 0.0, "m5_nose"))
    pair(hel, "visor", (-3.1, 24.3, -5), (3, 4, 1), 0.0, "m5_cheek", pivot=(-2.1, 28.3, -5), rotation=(0, 10, -7),
         lift=0.05)
    hel.append(Cube("visor", (-2, 23.2, -5.25), (4, 2, 1), 0.0, "m5_chin"))

    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.25, "m5_torso"))
    pair(ch, "body", (-4, 20.6, -2.9), (4, 2, 1), 0.0, "m5_breast", pivot=(0, 21.6, -2.9), rotation=(0, 6, 0), lift=0.05)
    pair(ch, "body", (-4, 18, -2.75), (4, 2, 1), 0.0, "m5_chest", pivot=(0, 19, -2.75), rotation=(0, 6, 0), lift=0.05)
    reactor(ch, 17.4, -3.5, "m5_reactor")
    ch.append(Cube("body", (-3.5, 15.5, -2.8), (7, 2, 1), 0.0, "m5_belly", rotation=(-6, 0, 0)))
    ch.append(Cube("body", (-2.5, 13.1, -2.7), (5, 2, 1), 0.0, "m5_belly2", rotation=(-6, 0, 0)))
    for n, y in enumerate((20.5, 17.9, 15.3)):
        ch.append(Cube("body", (-3.5 + n / 2, y, 1.7), (7 - n, 2, 1), 0.0, f"m5_back{n + 1}", rotation=(8, 0, 0)))
    pair(ch, "right_arm", (-8, 12, -2), (4, 12, 4), 0.2, "m5_sleeve")
    pair(ch, "right_arm", (-8.6, 18.6, -2), (4, 2, 4), 0.3, "m5_upper", rotation=(0, 0, 3))
    pair(ch, "right_arm", (-8.6, 15.6, -2), (4, 2, 4), 0.3, "m5_bicep", rotation=(0, 0, 3))
    pair(ch, "right_arm", (-8.6, 12.1, -2.6), (4, 3, 5), 0.0, "m5_cuff", rotation=(0, 0, 4))

    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.35, "m5_waist"))
    pair(lg, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.2, "m5_leg")
    pair(lg, "right_leg", (-3.5, 9.7, -2.75), (3, 2, 1), 0.0, "m5_thigh", rotation=(5, 0, 0))
    pair(lg, "right_leg", (-3.5, 7.3, -2.75), (3, 2, 1), 0.0, "m5_thigh2", rotation=(5, 0, 0))
    pair(lg, "right_leg", (-2.9, 4.9, -2.95), (2, 2, 1), 0.0, "m5_knee")
    pair(lg, "right_leg", (-4.8, 9.2, -1.5), (1, 2, 3), 0.0, "m5_hip", rotation=(0, 0, 4))
    pair(lg, "right_leg", (-4.8, 6.8, -1.5), (1, 2, 3), 0.0, "m5_hip", rotation=(0, 0, 4))
    pair(bt, "right_leg", (-3.9, 0, -2), (4, 5, 4), 0.45, "m5_boot")
    pair(bt, "right_leg", (-3.4, 2.4, -2.95), (3, 2, 1), 0.0, "m5_shin", rotation=(5, 0, 0))
    pair(bt, "right_leg", (-3.9, -0.4, -3.7), (4, 2, 2), 0.0, "m5_toe")
    pair(bt, "right_leg", (-5, 1.9, -1.5), (1, 2, 3), 0.0, "m5_ankle", rotation=(0, 0, 4))
    pair(bt, "right_leg", (-3.4, 2.3, 1.9), (3, 2, 1), 0.0, "m5_calf", rotation=(-6, 0, 0))
    return {"helmet": hel, "chestplate": ch, "leggings": lg, "boots": bt, "chestplate_slim": slim_arms(ch)}


def mark6_geometry():
    """The refined one: Mark III's build with narrow shoulders, long slim forearms and calves, and a triangular reactor."""
    hel, ch, lg, bt = [], [], [], []
    hel.append(Cube("head", (-4, 24, -4), (8, 8, 8), 0.5, "m6_shell"))
    pair(hel, "head", (-5, 25.6, -1.5), (1, 4, 3), 0.0, "m6_ear")
    hel.append(Cube("visor", (-3, 29.1, -5.35), (6, 2, 1), 0.1, "m6_brow"))
    hel.append(Cube("visor", (-2, 31.1, -5.3), (4, 1, 1), 0.0, "m6_peak"))
    hel.append(Cube("visor", (-3, 27.3, -4.65), (6, 2, 1), 0.0, "m6_eyes"))
    hel.append(Cube("visor", (-1, 24.1, -5.2), (2, 5, 1), 0.0, "m6_nose"))
    pair(hel, "visor", (-3.05, 24.2, -4.95), (3, 4, 1), 0.0, "m6_cheek", pivot=(-2.05, 28.2, -4.95), rotation=(0, 8, -10),
         lift=0.05)
    hel.append(Cube("visor", (-2, 23.2, -5.3), (4, 2, 1), 0.0, "m6_chin"))

    ch.append(Cube("body", (-4, 12, -2), (8, 12, 4), 0.25, "m6_torso"))
    pair(ch, "body", (-4, 18.2, -3.1), (4, 5, 2), 0.0, "m6_breast", pivot=(0, 20, -3.1), rotation=(0, 9, 0), lift=0.05)
    ch.append(Cube("body", (-3.5, 17.5, -3.6), (7, 5, 1), 0.0, "m6_reactor"))
    pair(ch, "body", (-3.2, 14.9, -2.75), (3, 3, 1), 0.0, "m6_rib", pivot=(-0.2, 14.9, -2.75), rotation=(0, 6, 18), lift=0.05)
    ch.append(Cube("body", (-1, 13.1, -2.6), (2, 3, 1), 0.1, "m6_belly"))
    ch.append(Cube("body", (-1, 13.4, 1.8), (2, 9, 1), 0.0, "m6_spine"))
    pair(ch, "right_flap", (-3.9, 17.4, 2), (3, 5, 1), 0.0, "m6_flap", pivot=(-0.9, 22, 2), rotation=(5, 0, -8))
    pair(ch, "right_arm", (-8, 12, -2), (4, 12, 4), 0.2, "m6_sleeve")
    pair(ch, "right_arm", (-8.9, 21.1, -2.5), (4, 3, 5), 0.05, "m6_pauldron", pivot=(-6.9, 23, 0), rotation=(0, 0, -16))
    pair(ch, "right_arm", (-8.3, 17.7, -2.3), (4, 2, 4), 0.1, "m6_bicep")
    pair(ch, "right_arm", (-8.5, 12.3, -2.5), (4, 5, 5), 0.0, "m6_gauntlet", rotation=(0, 0, 3))
    pair(ch, "right_arm", (-9.2, 12.9, -1), (1, 4, 2), 0.0, "m6_emitter", rotation=(0, 0, 3))

    lg.append(Cube("body", (-4, 12, -2), (8, 3, 4), 0.35, "m6_waist"))
    pair(lg, "right_leg", (-3.9, 0, -2), (4, 12, 4), 0.2, "m6_leg")
    pair(lg, "right_leg", (-3.5, 7.4, -2.7), (3, 5, 1), 0.0, "m6_thigh", rotation=(4, 0, 0))
    pair(lg, "right_leg", (-3, 5.2, -2.95), (2, 2, 1), 0.0, "m6_knee", rotation=(-6, 0, 0))
    pair(bt, "right_leg", (-3.9, 0, -2), (4, 5, 4), 0.45, "m6_boot")
    pair(bt, "right_leg", (-2.8, 1.4, -2.95), (2, 4, 1), 0.0, "m6_shin", rotation=(-4, 0, 0))
    pair(bt, "right_leg", (-3.4, 1.7, 2), (3, 4, 1), 0.0, "m6_calf", rotation=(6, 0, 0))
    pair(bt, "right_leg", (-5.1, 1.1, -1.4), (1, 4, 3), 0.0, "m6_fin", rotation=(0, 0, 4))
    pair(bt, "right_leg", (-3.9, -0.4, -3.6), (4, 2, 2), 0.0, "m6_toe")
    return {"helmet": hel, "chestplate": ch, "leggings": lg, "boots": bt, "chestplate_slim": slim_arms(ch)}


# mark -> function that returns its boxes per slot, and as chestplate_slim the chestplate for slim arms
GEOMETRY = {"mark_1": mark1_geometry, "mark_2": mark2_geometry, "mark_3": mark3_geometry, "mark_5": mark5_geometry,
            "mark_6": mark6_geometry}


# ------------------------------------------------------------------ the suit-up

class Move:
    """How a plate gets into place between `start` and `end` of the suit-up. It is drawn from the first moment it moves.

    hinge   the point it turns around: per axis -1, 0 or 1 for the low side, the middle or the high side of the box on
            the player's right (the left one is mirrored). None for a flap that has a hinge already.
    slide   where it comes from, in pixels: x towards the middle of the player, y up, z backwards.
    turn    how it is turned at first, in degrees around x, y and z.
    grow    the axes it grows along from the hinge, all the way. On the others it has its full size at once.
    lift    how far out it floats (x, y, z like slide) until it is pressed in and locks, in the last third.
    """

    def __init__(self, start, end, hinge=(0, 0, 0), slide=(0, 0, 0), turn=(0, 0, 0), grow="", lift=(0, 0, 0)):
        self.start, self.end, self.hinge, self.slide, self.turn = start, end, hinge, slide, turn
        self.grow, self.lift = grow, lift

    def pivot(self, cube):
        side = -1 if cube.flip or cube.bone.startswith("left") else 1
        signs = (self.hinge[0] * side, self.hinge[1], self.hinge[2])
        x0, y0, z0, x1, y1, z1 = cube.box(cube.inflate)
        return tuple(r4((a + b) / 2 + sign * (b - a) / 2) for a, b, sign in zip((x0, y0, z0), (x1, y1, z1), signs))

    def overrides(self, left):
        """The channels of a render layer's `overrides`. Slide first, then turn, then lock."""
        at = lambda part: self.start + part * (self.end - self.start)
        slid, turned, locked = (suit_up(self.start, at(0.7)), suit_up(at(0.25), at(0.9)), suit_up(at(0.65), self.end))
        side = -1 if left else 1
        result = {}
        for axis, sign, slide, lift in zip("xyz", (side, -1, 1), self.slide, self.lift):
            terms = "".join(f" {'+' if v * sign > 0 else '-'} {abs(r4(v)):g} * (1 - {when})"
                            for v, when in ((slide, slid), (lift, locked)) if v)
            if terms:
                result[axis] = "this" + terms
        for axis, sign, turn in zip("xyz", (1, side, side), self.turn):
            if turn:
                result[axis + "_rot"] = f"this {'+' if turn * sign > 0 else '-'} {abs(r4(turn)):g} * (1 - {turned})"
        for axis in "xyz":
            size = suit_up(self.start, self.end) if axis in self.grow else f"math.clamp(20 * {suit_up(self.start, self.end)}, 0, 1)"
            result[axis + "_scale"] = f"this * {size}"
        return result


def tube(start, end, top=True):
    """A sleeve that rolls out along the limb, down from its top or up from its bottom."""
    return Move(start, end, hinge=(0, 1 if top else -1, 0), grow="y")


def flap(start, end, face, top=True, slide=2.0, turn=95):
    """A plate that slides out from the one before it and folds down flat, on a hinge at its top or bottom edge."""
    edge = 1 if top else -1
    out = {"front": (0, 0, -0.5), "back": (0, 0, 0.5), "side": (-0.5, 0, 0)}[face]
    turned = {"front": (-turn * edge, 0, 0), "back": (turn * edge, 0, 0), "side": (0, 0, turn * edge)}[face]
    hinge = {"front": (0, edge, 1), "back": (0, edge, -1), "side": (1, edge, 0)}[face]
    return Move(start, end, hinge=hinge, slide=(0, slide * edge, 0), turn=turned, lift=out)


def page(start, end, slide=0.0):
    """One of two chest plates that open like a book from the middle of the chest."""
    return Move(start, end, hinge=(1, 0, 1), slide=(0, slide, 0), turn=(0, 100, 0), lift=(0, 0, -0.5))


def cuff(start, end, slide=4.0, turn=90):
    """A ring that slides down the arm and twists until it locks."""
    return Move(start, end, slide=(0, slide, 0), turn=(0, turn, 0))


def twist(start, end):
    """The reactor: screwed into the chest."""
    return Move(start, end, slide=(0, 0, -1.5), turn=(0, 0, 180), lift=(0, 0, -0.8))


def push(start, end, slide):
    return Move(start, end, slide=slide)


def swing(start, end, turn, slide=0.0):
    """A back flap that already hangs on a hinge."""
    return Move(start, end, hinge=None, slide=(0, slide, 0), turn=(turn, 0, 0), lift=(0, 0, 0.5))


# mark -> part -> how it gets on. The times are shares of the whole suit-up. The last plate of every group ends exactly
# when SuitUpTimeline (Java) plays its clack; a JUnit test compares the two.
# Mark V folds out of the chest: chest 0.3, arms and hips 0.52, legs 0.66, boots 0.78. All others are built from the ground
# up: boots 0.2, legs 0.4, chest 0.6, arms 0.76. Then the helmet and the mask, 0.88 and 1.
PLATE_MOTION = {
    "mark_1": {
        "m1_boot": tube(0, 0.12, top=False), "m1_toe": push(0.06, 0.15, (0, 0, 2.5)),
        "m1_clamp": flap(0.1, 0.2, "side", top=False),
        "m1_leg": tube(0.16, 0.3, top=False), "m1_knee": flap(0.23, 0.33, "front", top=False),
        "m1_bigknee": flap(0.23, 0.33, "front", top=False), "m1_thigh": flap(0.26, 0.36, "front", top=False),
        "m1_hip": flap(0.29, 0.39, "side", top=False), "m1_waist": tube(0.3, 0.4, top=False),
        "m1_torso": tube(0.36, 0.48, top=False), "m1_belly": flap(0.4, 0.5, "front", top=False),
        "m1_tank": push(0.42, 0.55, (0, -3, 0)), "m1_plate": flap(0.44, 0.55, "front", top=False),
        "m1_reactor": twist(0.52, 0.6),
        "m1_sleeve": tube(0.56, 0.68), "m1_bigshoulder": flap(0.58, 0.69, "side", slide=0.5, turn=70),
        "m1_shoulder": flap(0.58, 0.69, "side", slide=0.5, turn=70), "m1_gauntlet": cuff(0.64, 0.74), "m1_weld": push(0.68, 0.75, (0, 3, 0)),
        "m1_flamer": push(0.67, 0.76, (0, 3, 0)),
        "m1_face": flap(*MASK_DOWN, "front", slide=0, turn=100), "m1_brow": flap(0.8, 0.88, "front", slide=1),
    },
    "mark_2": {
        "m2_boot": tube(0, 0.12, top=False), "m2_toe": push(0.06, 0.15, (0, 0, 2)),
        "m2_heel": flap(0.1, 0.2, "back", top=False),
        "m2_leg": tube(0.16, 0.3, top=False), "m2_knee": flap(0.23, 0.33, "front", top=False),
        "m2_thigh": flap(0.27, 0.38, "front", top=False), "m2_waist": tube(0.3, 0.4, top=False),
        "m2_torso": tube(0.36, 0.48, top=False), "m2_belly2": flap(0.39, 0.48, "front", top=False),
        "m2_belly": flap(0.42, 0.51, "front", top=False), "m2_flap": swing(0.44, 0.56, 95),
        "m2_breast": page(0.45, 0.56), "m2_reactor": twist(0.52, 0.6),
        "m2_sleeve": tube(0.56, 0.68), "m2_cap": push(0.58, 0.67, (-1.5, 1.5, 0)), "m2_capside": flap(0.61, 0.71, "side", slide=0.5, turn=70),
        "m2_cuff": cuff(0.65, 0.76),
    },
    "mark_3": {
        "m3_boot": tube(0, 0.12, top=False), "m3_toe": push(0.06, 0.15, (0, 0, 2.5)),
        "m3_shin": flap(0.1, 0.2, "front", top=False),
        "m3_leg": tube(0.16, 0.3, top=False), "m3_knee": flap(0.23, 0.33, "front", top=False),
        "m3_thigh": flap(0.26, 0.36, "front", top=False), "m3_hip": flap(0.29, 0.39, "side", top=False),
        "m3_waist": tube(0.3, 0.4, top=False), "m3_buckle": push(0.34, 0.4, (0, 0, 2.5)),
        "m3_torso": tube(0.36, 0.48, top=False), "m3_belly2": flap(0.39, 0.48, "front", top=False),
        "m3_belly": flap(0.42, 0.51, "front", top=False), "m3_spine": push(0.42, 0.52, (0, -4, 0)),
        "m3_flap": swing(0.46, 0.58, 95), "m3_breast": page(0.45, 0.56), "m3_collar": push(0.48, 0.57, (0, -3, 0)),
        "m3_reactor": twist(0.52, 0.6),
        "m3_sleeve": tube(0.56, 0.68), "m3_pauldron": flap(0.58, 0.69, "side", slide=0.5, turn=70), "m3_bicep": cuff(0.61, 0.7, 3),
        "m3_gauntlet": cuff(0.64, 0.74), "m3_vambrace": push(0.68, 0.76, (0, 4, 0)),
    },
    "mark_5": {
        "m5_reactor": twist(0, 0.1), "m5_torso": Move(0.02, 0.22, hinge=(0, 0.3, -1), grow="xyz"),
        "m5_breast": page(0.05, 0.17), "m5_chest": page(0.08, 0.2, 2), "m5_belly": flap(0.12, 0.23, "front", slide=2.5),
        "m5_belly2": flap(0.16, 0.28, "front", slide=2.4), "m5_back1": flap(0.14, 0.24, "back", top=False, slide=1),
        "m5_back2": flap(0.17, 0.27, "back", slide=2.6), "m5_back3": flap(0.2, 0.3, "back", slide=2.6),
        "m5_sleeve": tube(0.26, 0.44), "m5_upper": cuff(0.29, 0.4, 3), "m5_bicep": cuff(0.34, 0.45, 3),
        "m5_cuff": cuff(0.4, 0.52, 4), "m5_waist": tube(0.28, 0.42),
        "m5_leg": tube(0.46, 0.58), "m5_thigh": flap(0.47, 0.56, "front", slide=1.5), "m5_thigh2": flap(0.5, 0.6, "front", slide=2.4),
        "m5_knee": flap(0.55, 0.65, "front", slide=2.4), "m5_hip": flap(0.49, 0.6, "side", slide=1.5),
        "m5_hip2": flap(0.55, 0.66, "side", slide=2.4),
        "m5_boot": tube(0.61, 0.7), "m5_shin": flap(0.64, 0.73, "front", slide=1.5), "m5_ankle": flap(0.65, 0.74, "side", slide=1.5),
        "m5_calf": flap(0.66, 0.75, "back", slide=1.5), "m5_toe": push(0.7, 0.78, (0, 0.5, 2.5)),
    },
    "mark_6": {
        "m6_boot": tube(0, 0.12, top=False), "m6_toe": push(0.05, 0.13, (0, 0, 2.5)),
        "m6_shin": flap(0.08, 0.17, "front", top=False), "m6_calf": flap(0.09, 0.18, "back", top=False),
        "m6_fin": flap(0.11, 0.2, "side", top=False),
        "m6_leg": tube(0.16, 0.3, top=False), "m6_knee": flap(0.23, 0.33, "front", top=False),
        "m6_thigh": flap(0.27, 0.38, "front", top=False), "m6_waist": tube(0.3, 0.4, top=False),
        "m6_torso": tube(0.36, 0.48, top=False), "m6_belly": flap(0.39, 0.48, "front", top=False),
        "m6_rib": page(0.41, 0.51), "m6_spine": push(0.42, 0.52, (0, -4, 0)), "m6_flap": swing(0.46, 0.58, 95),
        "m6_breast": page(0.45, 0.56), "m6_reactor": Move(0.51, 0.6, slide=(0, 0, -1.5), lift=(0, 0, -0.8), grow="xy"),
        "m6_sleeve": tube(0.56, 0.68), "m6_pauldron": flap(0.58, 0.69, "side", slide=0.5, turn=70), "m6_bicep": cuff(0.61, 0.7, 3),
        "m6_gauntlet": cuff(0.64, 0.74), "m6_emitter": push(0.68, 0.76, (0, 4, 0)),
    },
}


def add_motion(mark, slots):
    """Gives every plate its bone and motion, and returns the `overrides` of each piece's render layers."""
    result = {}
    for slot, cubes in slots.items():
        moves = result.setdefault(slot.removesuffix("_slim"), {})
        seen = {}
        for c in cubes:
            if slot == "helmet":
                c.limb_motion = moves.setdefault("head", HELMET_MOTION)
                if c.bone == "visor":
                    c.motion = moves["head.visor"] = VISOR_MOTIONS[mark]
            nth = seen[c.bone, c.part, c.flip] = seen.get((c.bone, c.part, c.flip), 0) + 1
            name = c.part + (str(nth) if nth > 1 else "")
            move = PLATE_MOTION[mark].get(name)
            if move is None:
                if slot != "helmet":
                    raise ValueError(f"{mark}: nothing puts {name} on")
                continue
            c.motion = move.overrides(c.flip or c.bone.startswith("left"))
            limb = SUB_BONES.get(c.bone, (None,))[0]
            if limb:
                moves[f"{limb}.{c.bone}"] = c.motion
                continue
            left = c.bone.startswith("left") or c.flip and c.bone in ("body", "head")
            c.plate = name + ("_left" if left else "")  # one name for every bone in the model
            c.hinge = move.pivot(c)
            moves[f"{c.bone}.{c.plate}"] = c.motion
    return result


# Texture rows kept for a helmet of its own. The Mark III helmet is approved, so it keeps the place it had then too.
HELMET_ROWS = {"mark_3": (32, 48)}


def pack_suit(mark, slots):
    unique = {id(c): c for piece, cubes in slots.items() for c in cubes if not (piece == "helmet" and mark in HELMET_ROWS)}
    if mark in HELMET_ROWS:
        first, end = HELMET_ROWS[mark]
        if pack(slots["helmet"], first) != end:
            raise SystemExit("the helmet does not fit its rows")
    pack(list(unique.values()), taken=HELMET_ROWS.get(mark))


def pack(cubes, y=0, taken=None):
    """Shelf-packs boxes into a TEX_SIZE square texture from row `y`, past the `taken` rows, and returns the first free row."""
    cubes = sorted(cubes, key=lambda c: -c.uv_size()[1])
    x = shelf = 0
    for c in cubes:
        w, h = c.uv_size()
        if x + w > TEX_SIZE:
            x, y, shelf = 0, y + shelf, 0
        if taken and x == 0 and y < taken[1] and y + h > taken[0]:
            y = taken[1]
        if y + h > TEX_SIZE:
            raise SystemExit("suit texture overflow")
        c.uv = (x, y)
        x += w
        shelf = max(shelf, h)
    return y + shelf


# ------------------------------------------------------------------ styles

# What the letters in TEXELS paint: (layer, step of RAMP), or (detail, colour).
TEXEL_KEYS = {
    "+": ("primary", "light"), "R": ("primary", "mid"), "r": ("primary", "shadow"),
    "*": ("secondary", "light"), "G": ("secondary", "mid"), "g": ("secondary", "shadow"),
    "K": ("detail", "#242832"), "J": ("detail", "#393e49"), "U": ("detail", "#925032"),
    "I": ("detail", "#31465a"), "B": ("detail", "#86c2d8"),
}
# The redesigned suits drawn face by face, as each face is seen from outside. E is an eye or the middle of the reactor,
# C the light around it and the repulsors, T a boot thruster, I the rim of the reactor, B its dim corners and . a hole.
# A face that is not listed is filled with the part's "rest" letter. The left one of a pair is mirrored. A box that is a
# pixel narrower on slim arms has its own drawing in "<face>_slim", or else leaves out a column in the middle.
REACTOR = {"front": [".III.", "IBCBI", "ICECI", "IBCBI", ".III."], "top": [".III."], "bottom": [".III."],
           "right": [".", "I", "I", "I", "."], "left": [".", "I", "I", "I", "."],
           "back": [".III.", "IIIII", "IIIII", "IIIII", ".III."], "rest": "I"}
TEXELS = {
    "m1_reactor": {**REACTOR, "front": [".III.", "IBEBI", "IECEI", "IBEBI", ".III."]},
    "m2_reactor": REACTOR, "m3_reactor": REACTOR, "m5_reactor": REACTOR,
    "m1_shell": {
        "front": ["RRRRRRRR"] * 7 + ["rrrrrrrr"],
        "right": ["RRRRRRRR", "+RRRrRR+", "RRRRrRRR", "RRRRrRRR", "RRRRrRRR", "+RRRrRR+", "RRRRrRRU", "rrrrrrUU"],
        "left": ["RRRRRRRR", "+RRrRRR+", "RRRrRRRR", "RRRrRRRR", "RRRrRRRR", "+RRrRRR+", "RRRrRRRR", "rrrrrrrr"],
        "back": ["RRRRRRRR", "+RR++RR+", "RRRrrRRR", "RRRrrRRR", "RRRrrRRR", "+RR++RR+", "RRRrrRRR", "UUrrrrrr"], "rest": "r"},
    "m1_top": {"front": ["RRRRRRR"], "back": ["RRRRRRR"], "right": ["RRRRRRR"], "left": ["RRRRRRR"],
               "top": ["+RRrRR+", "RRRrRRR", "RRRrRRR", "RRRrRRR", "RRRrRRR", "RRRrRRR", "+RRrRR+"], "rest": "r"},
    "m1_face": {"front": ["RRRRRRR", "RKKRKKR", "+RRRRR+", "RRRRRRR", "RRKKKRR", "+RRRRU+"], "top": "R", "back": "K",
                "right": ["R", "R", "R", "R", "R", "r"], "left": ["R", "R", "R", "R", "R", "r"], "rest": "r"},
    "m1_brow": {"front": ["+RR++RR+", "rrrrrrrr"], "back": "K", "bottom": "r", "rest": "R"},
    "m1_patch": {"right": ["+RR+", "RRRR", "RRRR", "+RU+"], "top": "R", "rest": "r"},
    "m1_bolt": {"left": ["+R", "Rr"], "rest": "r"},
    "m1_torso": {
        "front": ["RRRRRRRR"] + ["KKKKKKKK"] * 6 + ["rrrrrrrr"] + ["KKKKKKKK"] * 4,
        "right": ["RRRR", "RRRR", "RRRR", "rrrr", "RRRR", "RRRR", "RRRR", "rrrr"] + ["KKKK"] * 4,
        "left": ["RRRR", "RRRR", "RRRR", "rrrr", "RRRR", "RRRR", "RRRR", "rrrr"] + ["KKKK"] * 4,
        "back": ["RRRRRRRR"] * 7 + ["rrrrrrrr"] + ["KKKKKKKK"] * 4, "top": "R", "rest": "K"},
    "m1_plate": {
        "front": ["+RRRRRR+", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRU", "+rrrrrU+"], "top": "R",
        "right": ["RR", "R+", "RR", "RR", "RR", "R+", "rr"], "left": ["RR", "+R", "RR", "RR", "RR", "+R", "rr"], "rest": "r"},
    "m1_belly": {"front": ["RRRrRRR", "+RRrRR+", "rrrrrrr"], "top": "R", "back": "K", "rest": "r"},
    "m1_tank": {
        "back": ["RRRrRRR", "GGGgGGG", "RRRrRRR", "R+RrR+R", "RRRrRRR", "RRRrRRR", "GGGgGGG", "RRRrRRR", "rrrrUUr"],
        "right": ["RRR", "GGG", "RRR", "RRR", "RRR", "RRR", "GGG", "RRR", "rrr"],
        "left": ["RRR", "GGG", "RRR", "RRR", "RRR", "RRR", "GGG", "RRR", "rrr"], "top": "R", "rest": "r"},
    "m1_sleeve": {
        **{face: ["RRRR"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["KKKK"] * 4 for face in ("front", "back", "right", "left")},
        "top": "R", "bottom": ["JJJJ", "JKKJ", "JKKJ", "JJJJ"], "rest": "K"},
    "m1_bigshoulder": {
        "front": ["RRRRR", "+RRR+", "RRRRR", "+RRR+", "rrrrr"], "back": ["RRRRR", "+RRR+", "RRRRR", "+RRR+", "rrrrr"],
        "right": ["RRRRRR", "+RrRR+", "RRrRRR", "+RrUU+", "rrrrrr"],
        "top": ["+RRR+", "RRRRR", "rrrrr", "RRRRR", "RRRRR", "+RRR+"], "left": "r", "rest": "K"},
    "m1_shoulder": {
        "front": ["RRRRR", "+RRR+", "RRRRR", "rrrrr"], "back": ["RRRRR", "+RRR+", "RRRRR", "rUUrr"],
        "left": ["RRRRRR", "+RRRR+", "RRRRRR", "rrrrrr"], "top": "R", "right": "r", "rest": "K"},
    "m1_gauntlet": {
        "front": ["RRRRr", "+RR+r", "RRRRr", "RRRRr", "rrrrr"], "back": ["rRRRR", "r+RR+", "rRRRR", "rRRRR", "rrrrr"],
        "right": ["RRRRR", "+RRR+", "RRRRR", "RRRRR", "rrrrr"], "left": "r", "top": "R", "rest": "K"},
    "m1_flamer": {
        **{face: ["ggg", "GGG", "GGG", "ggg", "GGG", "JJJ", "KKK"] for face in ("right", "left")},
        **{face: ["gg", "G*", "G*", "gg", "GG", "JJ", "KK"] for face in ("front", "back")},
        "bottom": ["KK", "UU", "KK"], "rest": "G"},
    "m1_weld": {"left": ["+R+", "RRR", "+U+"], "top": "R", "rest": "r"},
    "m1_waist": {
        "front": ["GGGJJGGG", "RRRrrRRR", "rrrrrrrr"], "back": ["GGGGGGGG", "RRRrrRRR", "rrrrrrrr"],
        "right": ["GGGG", "RRRR", "rrrr"], "left": ["GGGG", "RRRR", "rrrr"], "rest": "K"},
    "m1_leg": {
        **{face: ["RRRR", "RRRR", "+RR+", "RRRR", "rrrr", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4 for face in ("front", "back", "right")},
        "left": ["rrrr"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["rrrr"] * 4, "rest": "K"},
    "m1_thigh": {"front": ["RRRR", "+RR+", "RRRR", "rrrr"], "top": "R", "back": "K", "rest": "r"},
    "m1_hip": {"right": ["RRRR", "+RR+", "RRRR", "+RR+", "rrrU"], "top": "R", "rest": "r"},
    "m1_bigknee": {"front": ["RRRR", "R++R", "rrrr"], "top": "R", "back": "K", "rest": "r"},
    "m1_knee": {"front": ["+R+", "rrr"], "top": "R", "back": "K", "rest": "r"},
    "m1_boot": {
        "front": ["RRRR", "RRRR", "RRRR", "RRRR", "KKKK"], "back": ["RRRR", "rrrr", "+RR+", "RUUR", "KKKK"],
        "right": ["RRRR", "rrrr", "RRRR", "RRRU", "KKKK"], "left": ["rrrr", "rrrr", "rrrr", "rrrr", "KKKK"], "rest": "K"},
    "m1_toe": {"front": ["R++R", "RRRR", "rUrr"], "top": ["RRRR", "RRRR"], "right": ["RR", "RR", "rr"],
               "left": ["rr", "rr", "rr"], "rest": "K"},
    "m1_clamp": {"right": ["RRR", "R+R", "rrr"], "top": "R", "rest": "r"},

    "m2_shell": {
        "front": ["RRR++RRR", "RRR++RRR", "RG....GR", "RG....GR", "RG....GR", "RG....GR", "RG....GR", "RGRRRRGR"],
        "top": ["RRR++RRR"] * 8,
        "right": ["RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "GGRRRRRR", "RRGRRRRR", "RRGRRRRR", "RRGRRRRR"],
        "left": ["RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRGG", "RRRRRGRR", "RRRRRGRR", "RRRRRGRR"],
        "back": ["RRR++RRR", "RRR++RRR", "RRR++RRR", "RRRRRRRR", "GGGGGGGG", "RRRRRRRR", "RRRRRRRR", "KKKKKKKK"], "rest": "K"},
    "m2_ear": {"right": ["GGG", "GgG", "GGG"], "top": "+", "rest": "G"},
    "m2_brow": {"front": ["GG*", "GG*", "GGG"], "top": "G", "bottom": "g", "back": "K", "rest": "G"},
    "m2_eyes": {"front": ["EEKKEE", "KKKKKK"], "rest": "K"},
    "m2_bridge": {"front": ["GG", "**"], "back": "K", "rest": "g"},
    "m2_cheek": {"front": ["*G*", "GG*", "GGG", "GGG"], "back": "K", "top": "G", "bottom": "g", "rest": "G"},
    "m2_chin": {"front": ["gggg", "GGGG"], "back": "K", "bottom": "g", "rest": "G"},
    "m2_torso": {
        "front": ["RRRRRRRR"] * 6 + ["GKKKKKKG"] + ["RKKKKKKR", "RKKKKKKR", "RKKKKKKR"] + ["KKKKKKKK"] * 2,
        "back": ["RRRRRRRR", "RRRGGRRR", "RRRGGRRR", "RRRGGRRR", "RRRGGRRR", "RRRGGRRR", "RRRGGRRR", "GGGGGGGG", "RRRGGRRR",
                 "RRRGGRRR", "KKKKKKKK", "KKKKKKKK"],
        "right": ["RRRR"] * 6 + ["GGGG", "RRRR", "RRRR", "RRRR", "KKKK", "KKKK"],
        "left": ["RRRR"] * 6 + ["GGGG", "RRRR", "RRRR", "RRRR", "KKKK", "KKKK"], "top": "R", "rest": "K"},
    "m2_breast": {"front": ["++++", "RRRR", "RRRR", "RRRR", "GGGG"], "right": ["RR"] * 4 + ["GG"], "top": "+",
                  "bottom": "g", "back": "K", "rest": "R"},
    "m2_belly": {"front": ["RRRRRR", "GRRRRG"], "top": "+", "bottom": "g", "back": "K", "rest": "R"},
    "m2_belly2": {"front": ["RRRR", "GRRG"], "top": "+", "bottom": "g", "back": "K", "rest": "R"},
    "m2_flap": {"back": ["R++", "RRR", "RRR", "RRR", "RRR", "GGG"], "top": "+", "bottom": "g", "front": "K", "rest": "G"},
    "m2_sleeve": {
        **{face: ["RRRR"] * 3 + ["GGGG", "RRRR", "RRRR", "RRRR", "KKKK", "JJJJ"] + ["KKKK"] * 3
           for face in ("front", "back", "right", "left")},
        "top": "R", "bottom": ["KKKK", "KCCK", "KCCK", "KKKK"], "bottom_slim": ["KKK", "KCC", "KCC", "KKK"],
        "rest": "K"},
    "m2_cap": {"front": ["RR++", "RRRR"], "back": ["++RR", "RRRR"], "right": ["RRRRR", "RRRRR"],
               "top": ["RR++", "RR++", "RR++", "RR++", "RR++"], "left": "r", "rest": "K"},
    "m2_capside": {"front": ["RR", "RR", "GG"], "back": ["RR", "RR", "GG"], "right": ["+++++", "RRRRR", "GGGGG"],
                   "top": "+", "rest": "r"},
    "m2_cuff": {
        "front": ["++++", "RRRR", "RRRR", "GGGG"], "back": ["++++", "RRRR", "RRRR", "GGGG"],
        "right": ["+++++", "RRRRR", "RRGRR", "GGGGG"], "left": ["RRRRR", "RRRRR", "RRRRR", "GGGGG"], "top": "G", "rest": "K"},
    "m2_waist": {
        "front": ["KKKKKKKK", "RRRGGRRR", "GRRGGRRG"], "back": ["KKKKKKKK", "RRRGGRRR", "GRRGGRRG"],
        "right": ["KKKK", "RRRR", "GGGG"], "left": ["KKKK", "RRRR", "GGGG"], "rest": "K"},
    "m2_leg": {
        "front": ["RRRR"] * 5 + ["KKKK", "KKKK"] + ["RRRR"] * 5,
        "back": ["RRRR"] * 4 + ["GGGG", "KKKK", "KKKK"] + ["RRRR"] * 5,
        "right": ["RRRR", "RRRR", "RRGR", "RRGR", "RRGR", "KKKK", "KKKK"] + ["RRRR"] * 5,
        "left": ["RRRR"] * 5 + ["KKKK", "KKKK"] + ["RRRR"] * 5, "rest": "K"},
    "m2_thigh": {"front": ["+++", "RRR", "RRR", "GGG"], "top": "+", "bottom": "g", "back": "K", "rest": "R"},
    "m2_knee": {"front": ["++", "RR"], "top": "+", "bottom": "r", "back": "K", "rest": "G"},
    "m2_boot": {
        "front": ["++++", "RRRR", "RRRR", "RRRR", "KKKK"], "back": ["++++", "RRRR", "RRRR", "GGGG", "KKKK"],
        "right": ["++++", "RRRR", "RRRR", "GGGG", "KKKK"], "left": ["++++", "RRRR", "RRRR", "GGGG", "KKKK"],
        "bottom": ["KKKK", "KTTK", "KTTK", "KKKK"], "rest": "K"},
    "m2_toe": {"front": ["RRRR", "KKKK"], "top": "+", "right": ["R", "K"], "left": ["R", "K"], "rest": "K"},
    "m2_heel": {"back": ["RR", "RR", "GG"], "top": "+", "front": "r", "bottom": "g", "rest": "G"},

    "m3_shell": {
        "front": ["RRr++rRR", "RRRRRRRR", "Rr....rR", "Rr....rR", "Rr....rR", "Rr....rR", "Rr....rR", "RrRRRRrR"],
        "top": ["RRrRRrRR"] * 7 + ["RRr++rRR"],
        "right": ["RRR+++RR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "rrRRRRRR", "RRRRRRRR", "RRRrRRRR", "RRRrRRRR"],
        "left": ["RR+++RRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRRrr", "RRRRRRRR", "RRRRrRRR", "RRRRrRRR"],
        "back": ["RRrRRrRR", "RRrRRrRR", "RRrRRrRR", "RRRRRRRR", "rrrrrrrr", "RRRRRRRR", "RRRRRRRR", "KKKKKKKK"],
        "rest": "K",
    },
    "m3_ear": {"right": ["rrr", "r*r", "rrr"], "left": ["rrr", "r*r", "rrr"], "rest": "r"},
    "m3_brow": {"front": ["G****G", "GGGGGG"], "top": ["GGGGGG"], "bottom": ["gggggg"], "back": "K", "rest": "G"},
    "m3_eyes": {"front": ["EEKKEE", "KKKKKK"], "rest": "K"},
    "m3_center": {"front": [".GG.", "G**G", "GGGG", "gggg", "GGGG"], "top": [".GG."], "back": "K",
                  "right": [".", "G", "G", "g", "G"], "left": [".", "G", "G", "g", "G"], "rest": "g"},
    "m3_cheek": {"front": ["**", "GG", "GG", "gg"], "back": "K", "bottom": "g", "rest": "G"},
    "m3_chin": {"front": ["GGGG", "gGGg"], "back": "K", "bottom": "g", "rest": "G"},
    "m3_torso": {
        "front": ["RRRRRRRR"] * 2 + ["KKKKKKKK"] * 5 + ["GKKKKKKG"] * 3 + ["KKKKKKKK"] * 2,
        "right": ["RRRR"] * 4 + ["rRRr", "KKKK", "GGGG", "GGGG", "GGGG", "gggg", "KKKK", "KKKK"],
        "left": ["RRRR"] * 4 + ["rRRr", "KKKK", "GGGG", "GGGG", "GGGG", "gggg", "KKKK", "KKKK"],
        "back": ["RRRRRRRR"] * 2 + ["RRKKKKRR"] * 4 + ["RRRKKRRR", "rrrKKrrr", "GRRKKRRG", "GRRKKRRG", "KKKKKKKK", "KKKKKKKK"],
        "top": "R", "rest": "K"},
    "m3_breast": {"front": ["R+++", "RRRR", "RRRR", "RRRR", "rrrr"], "right": ["RR", "RR", "RR", "RR", "rr"], "top": "+",
                  "bottom": "r", "back": "K", "rest": "r"},
    "m3_collar": {"top": "K", "bottom": "K", "rest": "r"},
    "m3_belly": {"front": ["RR++RR", "rRRRRr"], "bottom": "r", "back": "K", "rest": "R"},
    "m3_belly2": {"front": ["RRRR", "rRRr"], "bottom": "r", "back": "K", "rest": "R"},
    "m3_spine": {"back": ["rr"] * 9, "top": "r", "rest": "r"},
    "m3_flap": {"back": ["R++", "RRR", "RRR", "RRR", "RRR", "GGG"], "top": "R", "front": "K", "bottom": "g", "rest": "r"},
    "m3_sleeve": {
        **{face: ["RRRR"] * 4 + ["GGGG"] * 3 + ["KKKK", "JJJJ"] + ["KKKK"] * 3 for face in ("front", "back", "right", "left")},
        "top": "R", "bottom": ["KKKK", "KCCK", "KCCK", "KKKK"], "bottom_slim": ["KKK", "KCC", "KCC", "KKK"],
        "rest": "K"},
    "m3_pauldron": {
        "front": ["R++R", "RRRR", "RRRR", "rrrr"], "back": ["RRRR", "RRRR", "RRRR", "rrrr"],
        "right": ["RR++RR", "RRRRRR", "RRRRRR", "rrrrrr"], "top": ["RRRR", "+RRR", "+RRR", "+RRR", "+RRR", "RRRR"],
        "left": "r", "rest": "K"},
    "m3_bicep": {
        "front": ["G**G", "GGGG", "gggg"], "back": ["GGGG", "GGGG", "gggg"], "right": ["G**G", "GGGG", "gggg"],
        "left": "G", "top": "g", "bottom": "g", "rest": "G"},
    "m3_gauntlet": {
        "front": ["R++Rr", "RRRRr", "RRRRr", "rrrrr"], "back": ["rRRRR", "rRRRR", "rRRRR", "rrrrr"],
        "right": ["RRRRR", "RRRRR", "RRRRR", "rrrrr"], "left": ["rrrrr", "rRRRr", "rRRRr", "rrrrr"],
        "top": "r", "rest": "K"},
    "m3_vambrace": {"right": ["+++", "RRR", "RRR", "rGr"], "top": "+", "rest": "r"},
    "m3_waist": {
        "front": ["KKKKKKKK", "RRRRRRRR", "rRRrrRRr"], "back": ["KKKKKKKK", "RRRrrRRR", "rRRrrRRr"],
        "right": ["KKKK", "RRRR", "rRRr"], "left": ["KKKK", "RRRR", "rRRr"], "rest": "K"},
    "m3_buckle": {"front": ["GG"], "top": "*", "rest": "g"},
    "m3_leg": {
        "front": ["GGGG"] * 5 + ["KKKK", "KKKK", "KKKK"] + ["RRRR"] * 4,
        "back": ["GGGG"] * 4 + ["gggg", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "right": ["GGGG"] * 4 + ["gggg", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "left": ["gggg"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["rrrr"] * 4, "rest": "K"},
    "m3_thigh": {"front": ["G**", "GGG", "GGG", "ggg"], "top": "*", "bottom": "g", "back": "K", "rest": "g"},
    "m3_hip": {"right": ["G*G", "GGG", "GGG", "ggg"], "top": "*", "bottom": "g", "rest": "g"},
    "m3_knee": {"front": ["R+R", "RRR", "rRr"], "top": "+", "back": "K", "rest": "r"},
    "m3_boot": {
        "front": ["RRRR", "RRRR", "RRRR", "RRRR", "KKKK"], "back": ["RRRR", "RRRR", "RrrR", "RRRR", "KKKK"],
        "right": ["RRRR", "RRRR", "RRRR", "rRRR", "KKKK"], "left": ["rrrr", "rrrr", "rrrr", "rrrr", "KKKK"],
        "top": "K", "bottom": ["KKKK", "KTTK", "KTTK", "KKKK"], "rest": "K"},
    "m3_shin": {"front": ["R+R", "RRR", "RRR"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m3_toe": {"front": ["RRRR", "KKKK"], "top": ["RRRR", "++++"], "right": ["RR", "KK"], "left": ["rr", "KK"],
               "rest": "K"},

    "m5_shell": {
        "front": ["GG*RR*GG", "GGGRRGGG", "Gg....gG", "Gg....gG", "Gg....gG", "Gg....gG", "Gg....gG", "GgRRRRgG"],
        "top": ["GG*RR*GG", "gggrrggg", "GG*RR*GG", "GG*RR*GG", "gggrrggg", "GG*RR*GG", "GG*RR*GG", "gggrrggg"],
        "right": ["GgGGgGGg", "GgGGgGGg", "GgGGgGGG", "GgGGgggg", "GgGGGGGG", "GggGGGGG", "GGGgRRRR", "GGGgRRRR"],
        "left": ["gGGgGGgG", "gGGgGGgG", "GGGgGGgG", "ggggGGgG", "GGGGGGgG", "GGGGGggG", "RRRRgGGG", "RRRRgGGG"],
        "back": ["GG*RR*GG", "gggrrggg", "GG*RR*GG", "gggrrggg", "GG*RR*GG", "gggrrggg", "GGGGGGGG", "KKKKKKKK"], "rest": "K"},
    "m5_brow": {"front": ["RR++RR", "+RRRR+"], "top": "+", "bottom": "r", "back": "K", "rest": "R"},
    "m5_eyes": {"front": ["EEKKEE", "KKKKKK"], "rest": "K"},
    "m5_nose": {"front": ["++", "RR", "rr"], "top": "+", "back": "K", "rest": "r"},
    "m5_cheek": {"front": ["+RR", "RRR", "RRR", "rrr"], "back": "K", "top": "R", "bottom": "r", "rest": "R"},
    "m5_chin": {"front": ["rrrr", "RRRR"], "back": "K", "bottom": "r", "rest": "R"},
    "m5_torso": {
        "front": ["GGGRRGGG", "KKKKKKKK"] + ["GKKKKKKG"] * 8 + ["KKKKKKKK"] * 2,
        "right": ["GGGG", "GGGG", "gggg", "RRRR", "RRRR", "rrrr", "GGGG", "gggg", "RRRR", "rrrr", "KKKK", "KKKK"],
        "left": ["GGGG", "GGGG", "gggg", "RRRR", "RRRR", "rrrr", "GGGG", "gggg", "RRRR", "rrrr", "KKKK", "KKKK"],
        "back": ["GGGRRGGG"] + ["GKKKKKKG"] * 9 + ["KKKKKKKK"] * 2, "top": "G", "rest": "K"},
    "m5_breast": {"front": ["GG++", "GGRR"], "right": ["G", "g"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m5_chest": {"front": ["G+++", "GRRR"], "right": ["G", "g"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m5_belly": {"front": ["G+++++G", "gRRRRRg"], "top": "+", "bottom": "r", "back": "K", "rest": "g"},
    "m5_belly2": {"front": ["+++++", "RRRRR"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m5_back1": {"back": ["GG+++GG", "GGRRRGG"], "top": "+", "bottom": "r", "front": "K", "rest": "g"},
    "m5_back2": {"back": ["G++++G", "GRRRRG"], "top": "+", "bottom": "r", "front": "K", "rest": "g"},
    "m5_back3": {"back": ["+++++", "RRRRR"], "top": "+", "bottom": "r", "front": "K", "rest": "r"},
    "m5_sleeve": {
        **{face: ["RRRR", "RRRR", "rrrr"] + ["KKKK"] * 5 + ["JJJJ"] + ["KKKK"] * 3 for face in ("front", "back", "right", "left")},
        "top": "R", "bottom": ["KKKK", "KCCK", "KCCK", "KKKK"], "bottom_slim": ["KKK", "KCC", "KCC", "KKK"],
        "rest": "K"},
    "m5_upper": {**{face: ["****", "GGGG"] for face in ("front", "back", "right")}, "left": "g", "top": "*", "bottom": "g",
                 "rest": "G"},
    "m5_bicep": {**{face: ["++++", "RRRR"] for face in ("front", "back", "right")}, "left": "r", "top": "+", "bottom": "r",
                 "rest": "R"},
    "m5_cuff": {"front": ["++++", "RRRR", "GGGG"], "back": ["++++", "RRRR", "GGGG"], "right": ["+++++", "RRRRR", "GGGGG"],
                "left": ["rrrrr", "rrrrr", "ggggg"], "top": "+",
                "rest": "K"},
    "m5_waist": {
        "front": ["KKKKKKKK", "GRRRRRRG", "GrRRRRrG"], "back": ["KKKKKKKK", "GRRRRRRG", "GrRRRRrG"],
        "right": ["KKKK", "GGGG", "gggg"], "left": ["KKKK", "GGGG", "gggg"], "rest": "K"},
    "m5_leg": {
        "front": ["RRRR", "RRRR", "KKKK", "RRRR", "RRRR"] + ["KKKK"] * 3 + ["RRRR"] * 4,
        "back": ["RRRR", "rrrr", "KKKK", "RRRR", "rrrr", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "right": ["RRRR", "RRRR", "KKKK", "KKKK", "RRRR", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "left": ["rrrr"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["rrrr"] * 4, "rest": "K"},
    "m5_thigh": {"front": ["+++", "RRR"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m5_thigh2": {"front": ["***", "GGG"], "top": "*", "bottom": "g", "back": "K", "rest": "g"},
    "m5_knee": {"front": ["++", "RR"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m5_hip": {"right": ["***", "GGG"], "top": "*", "bottom": "g", "rest": "g"},
    "m5_boot": {
        "front": ["GGGG", "KKKK", "RRRR", "RRRR", "KKKK"], "back": ["GGGG", "KKKK", "RRRR", "rrrr", "KKKK"],
        "right": ["GGGG", "KKKK", "RRRR", "rrrr", "KKKK"], "left": ["gggg", "KKKK", "rrrr", "rrrr", "KKKK"], "rest": "K"},
    "m5_shin": {"front": ["+++", "RRR"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m5_toe": {"front": ["GGGG", "KKKK"], "top": ["GGGG", "****"], "right": ["GG", "KK"], "left": ["gg", "KK"], "rest": "K"},
    "m5_ankle": {"right": ["+++", "RRR"], "top": "+", "bottom": "r", "rest": "r"},
    "m5_calf": {"back": ["+++", "RRR"], "top": "+", "bottom": "r", "front": "K", "rest": "r"},

    # A triangle that points down. Around it the box is a plate of the suit, with a shadow along the two slanted sides.
    "m6_reactor": {"front": ["IIIIIII", "ICCECCI", "rICECIr", "RrICIrR", "RRrIrRR"], "top": "I", "back": "K",
                   "right": ["I", "I", "r", "R", "R"], "left": ["I", "I", "r", "R", "R"], "bottom": "r", "rest": "r"},
    "m6_shell": {
        "front": ["RRr++rRR", "RRRRRRRR", "Rr....rR", "Rr....rR", "Rr....rR", "Rr....rR", "Rr....rR", "RrRRRRrR"],
        "top": ["RRr++rRR"] * 8,
        "right": ["RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "rrrRRRRR", "RRRrRRRR", "RRRrRRRR", "RRRRrRRR", "RRRRrRRR"],
        "left": ["RRRRRRRR", "RRRRRRRR", "RRRRRRRR", "RRRRRrrr", "RRRRrRRR", "RRRRrRRR", "RRRrRRRR", "RRRrRRRR"],
        "back": ["RRr++rRR", "RRr++rRR", "RRrRRrRR", "RRRrrRRR", "RRRRRRRR", "rrrrrrrr", "RRRRRRRR", "KKKKKKKK"],
        "rest": "K"},
    "m6_ear": {"right": ["RRR", "RGR", "RGR", "rrr"], "top": "+", "rest": "r"},
    "m6_brow": {"front": ["G****G", "GGGGGG"], "bottom": "g", "back": "K", "rest": "G"},
    "m6_peak": {"front": ["G**G"], "back": "K", "rest": "G"},
    "m6_eyes": {"front": ["EEKKEE", "KKKKKK"], "rest": "K"},
    "m6_nose": {"front": ["GG", "**", "GG", "GG", "gg"], "back": "K", "rest": "g"},
    "m6_cheek": {"front": ["**G", "GGG", "GGG", "gGG"], "back": "K", "bottom": "g", "rest": "G"},
    "m6_chin": {"front": ["gggg", "GGGG"], "back": "K", "bottom": "g", "rest": "G"},
    "m6_torso": {
        "front": ["RRRRRRRR"] * 6 + ["KKKKKKKK"] * 2 + ["RKKKKKKR"] * 2 + ["RRKKKKRR", "KKKKKKKK"],
        "right": ["RRRR"] * 5 + ["rrrr", "KKKK", "RRRR", "RRRR", "rrrr", "KKKK", "KKKK"],
        "left": ["RRRR"] * 5 + ["rrrr", "KKKK", "RRRR", "RRRR", "rrrr", "KKKK", "KKKK"],
        "back": ["RRRRRRRR"] * 3 + ["RRRKKRRR"] * 3 + ["rRRKKRRr", "KrRKKRrK", "KKRKKRKK", "KKrKKrKK", "KKKKKKKK", "KKKKKKKK"],
        "top": "R", "rest": "K"},
    "m6_breast": {"front": ["++++", "RRRR", "RRRR", "rRRR", "rrrr"], "right": ["RR", "RR", "RR", "RR", "rr"], "top": "+",
                  "bottom": "r", "back": "K", "rest": "r"},
    "m6_rib": {"front": ["+++", "RRR", "rrr"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m6_belly": {"front": ["GG", "GG", "gg"], "top": "*", "bottom": "g", "back": "K", "rest": "g"},
    "m6_spine": {"back": ["GG"] + ["rr"] * 7 + ["GG"], "top": "r", "rest": "r"},
    "m6_flap": {"back": ["+++", "RRR", "RRR", "RRR", "GGG"], "top": "+", "front": "K", "bottom": "g", "rest": "r"},
    "m6_sleeve": {
        **{face: ["RRRR"] * 4 + ["GGGG"] * 2 + ["KKKK", "JJJJ"] + ["KKKK"] * 4 for face in ("front", "back", "right", "left")},
        "top": "R", "bottom": ["KKKK", "KCCK", "KCCK", "KKKK"], "bottom_slim": ["KKK", "KCC", "KCC", "KKK"],
        "rest": "K"},
    "m6_pauldron": {
        "front": ["R+++", "RRRR", "rrrr"], "back": ["+++R", "RRRR", "rrrr"], "right": ["+++++", "RRRRR", "rrrrr"],
        "top": ["R+++"] * 5, "left": "r", "rest": "K"},
    "m6_bicep": {"front": ["G**G", "GGGG"], "back": ["GGGG", "GGGG"], "right": ["G**G", "GGGG"], "left": "g", "top": "g",
                 "bottom": "g", "rest": "G"},
    "m6_gauntlet": {
        "front": ["++++", "RRRR", "RRRR", "RRRR", "rrrr"], "back": ["++++", "RRRR", "RRRR", "RRRR", "rrrr"],
        "right": ["+++++", "RRRRR", "RRRRR", "RRRRR", "rrrrr"], "left": ["rrrrr", "rRRRr", "rRRRr", "rRRRr", "rrrrr"],
        "top": "g", "rest": "K"},
    "m6_emitter": {"right": ["GG", "RR", "RR", "KK"], "front": ["*", "R", "R", "K"], "back": ["*", "R", "R", "K"], "top": "*",
                   "bottom": "K", "rest": "r"},
    "m6_waist": {
        "front": ["KKKKKKKK", "RRrGGrRR", "rRRrrRRr"], "back": ["KKKKKKKK", "RRRrrRRR", "rRRrrRRr"],
        "right": ["KKKK", "RRRR", "rrrr"], "left": ["KKKK", "RRRR", "rrrr"], "rest": "K"},
    "m6_leg": {
        "front": ["RRRR"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "back": ["RRRR"] * 4 + ["rrrr", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "right": ["RGGR"] * 4 + ["rggr", "KKKK", "JJJJ", "KKKK"] + ["RRRR"] * 4,
        "left": ["rrrr"] * 5 + ["KKKK", "JJJJ", "KKKK"] + ["rrrr"] * 4, "rest": "K"},
    "m6_thigh": {"front": ["+++", "RRR", "RRR", "RRR", "rRr"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m6_knee": {"front": ["**", "GG"], "top": "*", "bottom": "g", "back": "K", "rest": "g"},
    "m6_boot": {
        "front": ["RRRR", "RRRR", "RRRR", "RRRR", "KKKK"], "back": ["RRRR", "RRRR", "RRRR", "rrrr", "KKKK"],
        "right": ["RRRR", "RRRR", "RRRR", "rrrr", "KKKK"], "left": ["rrrr", "rrrr", "rrrr", "rrrr", "KKKK"],
        "top": "K", "bottom": ["KKKK", "KTTK", "KTTK", "KKKK"], "rest": "K"},
    "m6_shin": {"front": ["++", "RR", "RR", "rr"], "top": "+", "bottom": "r", "back": "K", "rest": "r"},
    "m6_calf": {"back": ["+++", "RRR", "RRR", "GGG"], "top": "+", "bottom": "g", "front": "K", "rest": "r"},
    "m6_fin": {"right": ["+++", "RGR", "RGR", "rrr"], "top": "+", "bottom": "K", "rest": "r"},
    "m6_toe": {"front": ["GGGG", "KKKK"], "top": ["RRRR", "++++"], "right": ["RR", "KK"], "left": ["rr", "KK"],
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
        cols, rows = cube.faces()[face][3:]
        width = cols
        if cube.slim and f"{face}_slim" in faces:
            drawn = faces[f"{face}_slim"]
        elif cube.slim and face not in ("right", "left"):
            width = cols + 1
        if [len(row) for row in drawn] != [width] * rows:
            raise ValueError(f"{cube.part} {face}: expected {rows} rows of {width} letters, got {drawn}")
        letter = drawn[j][i if i < cols // 2 else i + width - cols]
    return None if letter == "." else TEXEL_KEYS.get(letter, letter)


# The colours each suit starts with: R primary, G secondary, and the lights E, C and T.
PALETTES = {
    "mark_1": {"R": "#6d6c68", "G": "#6d6c68", "E": "#79d2ff", "C": "#86e9ff", "T": "#79d2ff"},
    "mark_2": {"R": "#c3c9d2", "G": "#949ca8", "E": "#d2f8ff", "C": "#bff3ff", "T": "#9fe9ff"},
    "mark_3": {"R": "#b0231b", "G": "#d9a632", "E": "#e2fcff", "C": "#b3f1ff", "T": "#ffd27a"},
    "mark_5": {"R": "#c3c9d2", "G": "#a8231c", "E": "#e2fcff", "C": "#c4f1ff"},
    "mark_6": {"R": "#9e1d17", "G": "#d9a632", "E": "#e2fcff", "C": "#c8f4ff", "T": "#ffd27a"},
}
# Paint channel -> the letter whose colour / HEADROOM is its default tint.
CHANNELS = {"primary": "R", "secondary": "G", "glow": "E"}
# (mark, piece) -> the letter of the lights on that piece, whose colour is the default glow tint there. The chest has one
# tint for the reactor and the palms. The Mark III helmet is not here: it is approved, and keeps its texels and its tint.
GLOW_LETTERS = {("mark_1", "chestplate"): "E", ("mark_2", "helmet"): "E", ("mark_2", "chestplate"): "C",
                ("mark_2", "boots"): "T", ("mark_3", "chestplate"): "C", ("mark_3", "boots"): "T",
                ("mark_5", "helmet"): "E", ("mark_5", "chestplate"): "C",
                ("mark_6", "helmet"): "E", ("mark_6", "chestplate"): "C", ("mark_6", "boots"): "T"}


def default_tint(mark, channel, piece=None):
    if channel == "glow" and (mark, piece) in GLOW_LETTERS:
        return hexc(PALETTES[mark][GLOW_LETTERS[mark, piece]])[:3]
    key = CHANNELS[channel]
    return tuple(min(255, int(round(v / HEADROOM))) for v in hexc(PALETTES[mark][key])[:3])


def tint_hex(rgb):
    return "#%02X%02X%02X" % tuple(rgb[:3])


def to_texel(col, tint):
    """The texel that, multiplied by `tint` (as the game does), gives back `col`."""
    return tuple(max(0, min(255, int(round(c * 255 / max(1, t))))) for c, t in zip(col[:3], tint)) + (col[3],)


def apply_tint(texel, tint):
    return tuple(int(round(c * t / 255)) for c, t in zip(texel[:3], tint)) + (texel[3],)


def paint(mark, slots):
    """One texture per layer. A glow texel is also drawn on detail, so the glow layer always sits on a solid plate.
    It is white, so any paint gives its full colour."""
    images = {layer: Image.new("RGBA", (TEX_SIZE, TEX_SIZE), (0, 0, 0, 0)) for layer in LAYERS}
    for slot, cubes in slots.items():
        piece = slot.removesuffix("_slim")
        for c in cubes:
            rects = c.uv_rects()
            for face, (_, _, _, cols, rows) in c.faces().items():
                ox, oy = rects[face]
                for j in range(rows):
                    for i in range(cols):
                        key, at = drawn_key(c, face, i, j), (ox + i, oy + j)
                        if key is None:
                            continue
                        if key in GLOW_KEYS:
                            tint = default_tint(mark, "glow", piece)
                            if (mark, piece) in GLOW_LETTERS:
                                col, texel = tint + (255,), (255, 255, 255, 255)
                            else:
                                col = hexc(PALETTES[mark][key])
                                texel = to_texel(col, tint)
                            images["glow"].putpixel(at, texel)
                            images["detail"].putpixel(at, col)
                        elif key[0] == "detail":
                            images["detail"].putpixel(at, hexc(key[1]))
                        else:
                            step = int(round(255 * RAMP[key[1]]))
                            images[key[0]].putpixel(at, (step, step, step, 255))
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
    bones, plates = {}, {}
    for c in cubes:
        cube = {"origin": [r4(v) for v in c.origin], "size": list(c.size), "inflate": r4(c.inflate), "uv": list(c.uv)}
        if any(c.rotation):
            cube["pivot"] = [r4(v) for v in c.pivot]
            cube["rotation"] = [r4(v) for v in c.rotation]
        own = bones.setdefault(c.bone, [])
        if c.plate:
            plates[c.bone, c.plate] = {"name": c.plate, "parent": c.bone, "pivot": list(c.hinge), "cubes": [cube]}
        else:
            own.append(cube)
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.stark_fusion:suit",
                "texture_width": TEX_SIZE, "texture_height": TEX_SIZE,
                "visible_bounds_width": 3, "visible_bounds_height": 3.5, "visible_bounds_offset": [0, 1.25, 0],
            },
            "bones": [bone_json(b, cs) for b, cs in bones.items()] + list(plates.values()),
        }],
    }


def layer_ids(mark, piece):
    return [f"stark_fusion:suit/{mark}_{piece}_{layer}" for layer in LAYERS]


def clean_old(mark):
    """Drops render layers of this Mark that are no longer written."""
    rl_dir = os.path.join(ASSETS, "palladium", "render_layers", "suit")
    wanted = {f"{mark}_{piece}_{layer}.json" for piece in SLOT_OF for layer in LAYERS}
    if os.path.isdir(rl_dir):
        for name in os.listdir(rl_dir):
            if name.startswith(mark + "_") and name not in wanted:
                os.remove(os.path.join(rl_dir, name))


def write_suit(mark):
    clean_old(mark)
    slots = GEOMETRY[mark]()
    overrides = add_motion(mark, slots)
    pack_suit(mark, slots)
    tex_dir = os.path.join(ASSETS, "textures", "entity", "suit")
    os.makedirs(tex_dir, exist_ok=True)
    for layer, img in paint(mark, slots).items():
        img.save(os.path.join(tex_dir, f"{mark}_{layer}.png"))

    layers = {}
    for piece, cubes in slots.items():
        name = f"{mark}_{piece}"
        write_json(os.path.join(ASSETS, "palladium", "model_layers", "suit", f"{name}.json"), model_layer_json(cubes))
        if piece not in SLOT_OF:
            continue
        common = {"model_layer": model_ref(slots, name, piece), "shrink_player_parts": SHRINK[piece]}
        for layer in LAYERS:
            data = {"type": "stark_fusion:suit", **common,
                    "texture": f"stark_fusion:textures/entity/suit/{mark}_{layer}.png"}
            if layer == "glow":
                data["render_type"] = "palladium:glow"
                data["light_emission"] = 15
            if layer != "detail":
                data["tint"] = {"type": "stark_fusion:suit_paint", "channel": layer,
                                "default": tint_hex(default_tint(mark, layer, piece))}
            data["overrides"] = overrides[piece]
            # What still moves when no suit-up is going on: only the mask. SuitRenderLayer works out nothing else then.
            data["resting_overrides"] = {part: motion for part, motion in overrides[piece].items()
                                         if any("helmet_open" in code for code in motion.values())}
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
        if piece == "helmet" and mark in OPEN_TICKS:
            comps["palladium:openable"] = {
                "animation": "palladium:toggle_helmet",
                "opening_sound": "stark_fusion:suit.helmet_open",
                "closing_sound": "stark_fusion:suit.helmet_close",
                "time": OPEN_TICKS[mark],
            }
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
    """(plates, glow): the generated layers put together the way the game draws them."""
    layers = paint(mark, slots)
    for channel in ("primary", "secondary"):
        tint = paint_override.get(channel, default_tint(mark, channel))
        img = layers[channel]
        img.putdata([apply_tint(px, tint) if px[3] else px for px in img.getdata()])
    glow = layers["glow"].load()
    for c, piece in {id(c): (c, slot.removesuffix("_slim")) for slot, cubes in slots.items() for c in cubes}.values():
        tint = paint_override.get("glow", default_tint(mark, "glow", piece))
        for face, (u, v) in c.uv_rects().items():
            _, _, _, cols, rows = c.faces()[face]
            for at in ((u + i, v + j) for i in range(cols) for j in range(rows)):
                if glow[at][3]:
                    glow[at] = apply_tint(glow[at], tint)
    plates = layers["primary"]
    plates.alpha_composite(layers["secondary"])
    plates.alpha_composite(layers["detail"])
    return plates.load(), glow


def preview_faces(cubes, textures, opened, pose=None, worn=1):
    """(corner, U, V, cols, rows, normal, texel function) per visible face, in the suit's own space."""
    plates, glow = textures
    for c in cubes:
        rects = c.uv_rects() if c.uv else None
        for face, (p0, u, v, cols, rows) in c.faces(grow=c.inflate).items():
            corner = place(c, p0, opened, pose, worn)
            u = subtract(place(c, tuple(a + b for a, b in zip(p0, u)), opened, pose, worn), corner)
            v = subtract(place(c, tuple(a + b for a, b in zip(p0, v)), opened, pose, worn), corner)
            origin = place(c, (0, 0, 0), opened, pose, worn)
            normal = subtract(place(c, NORMALS[face], opened, pose, worn), origin)
            if rects is None:
                def texel(i, j, face=face, part=c.part):
                    return player_texel(part, face, i, j), False
            else:
                def texel(i, j, rect=rects[face]):
                    at = rect[0] + i, rect[1] + j
                    return (glow[at], True) if glow[at][3] else (plates[at], False)
            yield corner, u, v, cols, rows, normal, texel


def render(cubes, textures, yaw_deg, opened, scale=12, pitch_deg=12, width=26, bottom=-3, top=35, pose=None,
           slim=False, worn=1, bare=True, extra=()):
    """Draws the boxes with a depth buffer, so plates that cut into each other come out as in the game. `extra` faces,
    like those of preview_faces, are drawn with them, and without `bare` there is no player inside."""
    a, p = math.radians(yaw_deg), math.radians(pitch_deg)

    def project(pt):
        x, y, z = pt
        xr = x * math.cos(a) - z * math.sin(a)
        zr = x * math.sin(a) + z * math.cos(a)
        return xr, y * math.cos(p) + zr * math.sin(p), zr * math.cos(p) - y * math.sin(p)

    w, h = int(round(width * scale)), int(round((top - bottom) * scale))
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pixels, depths = img.load(), {}
    boxes = (player(slim) if bare else []) + cubes
    faces = itertools.chain(preview_faces(boxes, textures, opened, pose, worn), extra)
    for corner, u, v, cols, rows, normal, texel in faces:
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
    rows.append([show(m, 35, opened=1, scale=scale * 0.75) for m in marks if m in OPEN_TICKS])
    rows.append([show(m, yaw, scale=px / 41) for px in (32, 64, 128) for m in marks for yaw in (0, 35)])
    return sheet(rows)


def suit_up_sheet(built, scale=10):
    """Mark V and Mark III at every quarter of the suit-up, and the steps between, from the front and from 35 degrees."""
    rows = []
    for mark in ("mark_5", "mark_3"):
        textures, cubes = preview_textures(mark, built[mark], {}), worn(built[mark])
        for size, steps in ((scale, [n / 4 for n in range(5)]), (scale / 2, [n / 20 + 0.025 for n in range(0, 20, 2)])):
            rows += [[render(cubes, textures, yaw, 0, scale=size, worn=step, width=24, bottom=-3, top=37) for step in steps]
                     for yaw in (0, 35)]
    return sheet(rows)


def suit_up_film(built, path, ticks=50, hold=16):
    """Mark V and Mark III side by side, one picture per game tick."""
    looks = [(preview_textures(mark, built[mark], {}), worn(built[mark])) for mark in ("mark_5", "mark_3")]
    pictures = [sheet([[render(cubes, textures, 25, 0, scale=7, worn=tick / ticks, width=26, bottom=-3, top=37)
                        for textures, cubes in looks]]).convert("RGB") for tick in range(ticks + 1)]
    pictures += pictures[-1:] * hold
    pictures[0].save(path, save_all=True, append_images=pictures[1:], duration=50, loop=0)


def preview(out_dir, built, paint_override):
    os.makedirs(out_dir, exist_ok=True)
    views = [(0, 0), (35, 0), (180, 0), (0, 1)]
    suffix = "".join(f"_{ch}-{tint_hex(c)[1:]}" for ch, c in sorted(paint_override.items()))
    for mark, slots in built.items():
        textures = preview_textures(mark, slots, paint_override)
        cubes = worn(slots)
        tiles = [render(cubes, textures, yaw, opened) for yaw, opened in views if mark in OPEN_TICKS or not opened]
        sheet([tiles]).save(os.path.join(out_dir, f"{mark}_preview{suffix}.png"))
    suit_sheet(built).save(os.path.join(out_dir, "drakter-ark.png"))
    if {"mark_3", "mark_5"} <= set(built):
        suit_up_sheet(built).save(os.path.join(out_dir, "paakledning-ark.png"))
        suit_up_film(built, os.path.join(out_dir, "paakledning.gif"))
    for mark, slots in built.items():
        if mark in OPEN_TICKS:
            helmet_sheet(mark, slots, paint_override, BLUE).save(os.path.join(out_dir, f"{mark}_hjelm-ark{suffix}.png"))


def build_all():
    """Writes every suit and returns mark -> slots, the boxes with their place in the texture."""
    built = {}
    for mark in GEOMETRY:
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
