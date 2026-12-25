#!/usr/bin/env python3
"""Tests for gen_suits.py. Run from the repo root:  python tools/textures/test_gen_suits.py

Everything is generated into a temporary copy, so the tests never touch the checked-in resources.
"""
import functools
import hashlib
import json
import math
import os
import re
import shutil
import tempfile
import unittest
import unittest.mock

from PIL import Image

import gen_suits as gen

REPO_ROOT = gen.ROOT
SUIT_PATHS = (("palladium", "model_layers", "suit"), ("palladium", "render_layers", "suit"),
              ("textures", "entity", "suit"))
PIECES = ("helmet", "chestplate", "leggings", "boots")
REDESIGNED = ("mark_1", "mark_2", "mark_3", "mark_5", "mark_6")
MASKED = ("mark_2", "mark_3", "mark_5", "mark_6")
# Corners of two boxes read from the model Palladium's BedrockModel bakes, at rest and with the parts turned by the game:
# the arm x -90 and z 25 degrees, the visor as an open mask. They hold rotate() and place() to the game's conventions.
BAKED_ARM = ("right_arm", (-9, 20, -3), (5, 4, 6), 0.25, (-6, 23, 1), (10, 20, 30))
BAKED_ARM_REST = [(-11.6867, 21.7353, -1.2911), (-2.7661, 23.0055, 2.1087), (-4.7504, 19.0339, 2.8430),
                  (-5.2265, 23.1227, -3.9065), (-7.2108, 19.1511, -3.1722), (-7.2420, 25.5896, 3.9898),
                  (-9.2263, 21.6181, 4.7241), (-9.7024, 25.7068, -2.0254)]
BAKED_ARM_POSED = [(-10.5146, 25.9961, -0.2647), (-10.8268, 19.5047, -0.3819), (-3.5543, 25.6362, 1.1227),
                   (-3.8665, 19.1448, 1.0055), (-5.6630, 25.8094, -2.8489), (-5.9753, 19.3179, -2.9661),
                   (-8.4058, 25.8230, 3.7068), (-8.7181, 19.3315, 3.5896)]
BAKED_VISOR = ("visor", (1, 24, -5), (2, 4, 1), 0.0, (2, 28, -5), (0, -15, 12))
BAKED_VISOR_REST = [(-0.0296, 24.3420, -4.2929), (0.2235, 24.2882, -5.2588), (0.8020, 28.2546, -4.2929),
                    (1.0552, 28.2008, -5.2588), (1.8600, 23.9404, -3.7753), (2.1132, 23.8866, -4.7412),
                    (2.6917, 27.8530, -3.7753), (2.9448, 27.7992, -4.7412)]
BAKED_VISOR_OPEN = [(-0.0296, 33.3429, -3.6580), (0.2235, 34.3088, -3.7118), (0.8020, 33.3429, 0.2546),
                    (1.0552, 34.3088, 0.2008), (1.8600, 32.8253, -4.0596), (2.1132, 33.7912, -4.1134),
                    (2.6917, 32.8253, -0.1470), (2.9448, 33.7912, -0.2008)]
# The helmet the owner approved, commit 4a520af: SHA-256 of its model and render layers (as sorted JSON) and of the rows
# it has in each texture. To see a difference: git diff 4a520af -- <file>.
APPROVED_HELMET_ROWS = (0, 32, 128, 48)
APPROVED_HELMET = {
    "model": "792f3c1a29290ab21e913687599e7586dd91e56c2871105600520278ade16e9e",
    "primary render layer": "00a5173562aa8a73f3edb04ec3c293f697010f8ae83dc40b053c3ce783815cfe",
    "primary texture": "dd7dda5469c126e089c594f3ae472ae29d166ff784d571f6700fd26946aeeb4a",
    "secondary render layer": "046ed260eb2b37adbecde7262565e78e7dc3af52354953fadb4aa01cbf095951",
    "secondary texture": "0fb5c51a3596f773481fa483b2d80ad43ea0f1d3e3d18ded60346dff92ed3ff5",
    "detail render layer": "7bec87a7e21d3e7ae038a5ca564751ccec67dfb7b783b3723e1dfc18f523bb8d",
    "detail texture": "093e9885608c35297e3cd82fd9a75c622d07e274396a59918c3180c34adcff39",
    "glow render layer": "6b3c59b4c2b09a544fe7a6cace588a05ebf148da3599acb328efb8c70e96f32b",
    "glow texture": "a2bf219dbf36b2dc3358f19255246ef0a3bfad8115c07066d8eaad5ca7e1fdc9",
}
# The colours each suit starts with, as tints: primary, secondary, glow.
DEFAULT_TINTS = {"mark_1": ("#797874", "#797874", "#86E9FF"), "mark_2": ("#D9DFE9", "#A4ADBB", "#E9FFFF"),
                 "mark_3": ("#C4271E", "#F1B838", "#FBFFFF"), "mark_5": ("#D9DFE9", "#BB271F", "#FBFFFF"),
                 "mark_6": ("#B0201A", "#F1B838", "#FBFFFF")}
# The pieces with lights that are not the colour of that Mark's eyes. Their glow starts in the colour of their own lights.
OWN_GLOW = {("mark_1", "chestplate"): "#79D2FF", ("mark_2", "chestplate"): "#BFF3FF", ("mark_2", "boots"): "#9FE9FF",
            ("mark_2", "helmet"): "#D2F8FF", ("mark_3", "chestplate"): "#B3F1FF", ("mark_3", "boots"): "#FFD27A",
            ("mark_5", "helmet"): "#E2FCFF", ("mark_5", "chestplate"): "#C4F1FF",
            ("mark_6", "helmet"): "#E2FCFF", ("mark_6", "chestplate"): "#C8F4FF", ("mark_6", "boots"): "#FFD27A"}
# The player's own parts, which the armor has to cover: bone -> (from, to).
PLAYER_PARTS = {"head": (-4, 24, -4, 4, 32, 4), "body": (-4, 12, -2, 4, 24, 2), "right_arm": (-8, 12, -2, -4, 24, 2),
                "left_arm": (4, 12, -2, 8, 24, 2), "right_leg": (-3.9, 0, -2, 0.1, 12, 2), "left_leg": (-0.1, 0, -2, 3.9, 12, 2)}
PLAYER_ARM = {False: ((-8, 12, -2), (-4, 24, 2)), True: ((-7, 12, -2), (-4, 24, 2))}


def read_json(path):
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def corners(cube, opened, pose=None, worn=1):
    x0, y0, z0, x1, y1, z1 = cube.box(cube.inflate)
    return [gen.place(cube, (x, y, z), opened, pose, worn) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]


def placed_faces(cube):
    """(normal, corners in order) of every face of the box at rest, in the suit's own space."""
    origin = gen.place(cube, (0, 0, 0), 0)
    for face, (p0, u, v, cols, rows) in cube.faces(cube.inflate).items():
        quad = [tuple(p + i * a + j * b for p, a, b in zip(p0, u, v)) for i, j in ((0, 0), (cols, 0), (cols, rows), (0, rows))]
        yield gen.subtract(gen.place(cube, gen.NORMALS[face], 0), origin), [gen.place(cube, q, 0) for q in quad]


def dot(a, b):
    return sum(p * q for p, q in zip(a, b))


def shared_area(normal, one, other):
    """The area two rectangles in (nearly) the same plane have in common: `one` cut by every edge of `other`."""
    centre = tuple(sum(q[k] for q in other) / 4 for k in range(3))
    for a, b in zip(other, other[1:] + other[:1]):
        edge = gen.subtract(b, a)
        inward = (normal[1] * edge[2] - normal[2] * edge[1], normal[2] * edge[0] - normal[0] * edge[2],
                  normal[0] * edge[1] - normal[1] * edge[0])
        if dot(gen.subtract(centre, a), inward) < 0:
            inward = tuple(-v for v in inward)
        cut = []
        for p, q in zip(one, one[1:] + one[:1]):
            dp, dq = dot(gen.subtract(p, a), inward), dot(gen.subtract(q, a), inward)
            if dp >= 0:
                cut.append(p)
            if dp * dq < 0:
                cut.append(tuple(m + (n - m) * dp / (dp - dq) for m, n in zip(p, q)))
        one = cut
        if len(one) < 3:
            return 0.0
    # Twice the area of the triangles that fan out from the first corner.
    total = 0.0
    for p, q in zip(one[1:], one[2:]):
        a, b = gen.subtract(p, one[0]), gen.subtract(q, one[0])
        total += dot(normal, (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]))
    return abs(total) / 2


@functools.lru_cache(maxsize=None)
def flickering(a, b):
    """The area on which two boxes that move together show a face in the same plane, whatever way they are turned."""
    area = 0.0
    for na, qa in placed_faces(a):
        for nb, qb in placed_faces(b):
            if abs(dot(na, nb)) > 1 - 1e-7 and abs(dot(gen.subtract(qa[0], qb[0]), nb)) <= 0.04:
                area += shared_area(nb, qa, qb)
    return area


def moves_with(cube):
    """The part the box follows. The flaps lie still on the body, the visor is on its own."""
    return cube.bone if cube.bone == "visor" else gen.SUB_BONES.get(cube.bone, (cube.bone,))[0]


def covers(cube, low, high):
    box = cube.box(cube.inflate)
    return not any(cube.rotation) and all(box[k] <= low[k] and box[k + 3] >= high[k] for k in range(3))


def overlaps(cube, opened, box, pose=None, worn=1):
    """Separating axis test between a placed box and an upright one."""
    a = corners(cube, opened, pose, worn)
    b = [(x, y, z) for x in (box[0], box[3]) for y in (box[1], box[4]) for z in (box[2], box[5])]
    edges = [gen.subtract(a[k], a[0]) for k in (4, 2, 1)]
    upright = [(1, 0, 0), (0, 1, 0), (0, 0, 1)]
    crossed = [(e[1] * u[2] - e[2] * u[1], e[2] * u[0] - e[0] * u[2], e[0] * u[1] - e[1] * u[0])
               for e in edges for u in upright]
    for axis in edges + upright + crossed:
        length = math.sqrt(sum(v * v for v in axis))
        if length < 1e-6:
            continue
        pa, pb = ([sum(p * v for p, v in zip(q, axis)) / length for q in points] for points in (a, b))
        if min(max(pa), max(pb)) - max(min(pa), min(pb)) <= 1e-6:
            return False
    return True


class GenSuitsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.mkdtemp(prefix="gen_suits_")
        cls.saved = gen.ROOT, gen.ASSETS
        cls.repo_assets = gen.ASSETS
        cls.root = os.path.join(cls.tmp, "resources")
        cls.assets = os.path.join(cls.root, "assets", "stark_fusion")
        for parts in SUIT_PATHS:
            shutil.copytree(os.path.join(cls.repo_assets, *parts), os.path.join(cls.assets, *parts))
        shutil.copytree(os.path.join(REPO_ROOT, "addon"), os.path.join(cls.root, "addon"))
        gen.ROOT, gen.ASSETS = cls.root, cls.assets
        cls.built = gen.build_all()

    @classmethod
    def tearDownClass(cls):
        gen.ROOT, gen.ASSETS = cls.saved
        shutil.rmtree(cls.tmp)

    def model(self, name):
        return read_json(os.path.join(self.assets, "palladium", "model_layers", "suit", name + ".json"))

    def bones(self, name):
        return {b["name"]: b for b in self.model(name)["minecraft:geometry"][0]["bones"]}

    def helmet(self, mark="mark_3"):
        return self.built[mark]["helmet"]

    def helmet_texels(self, layer):
        return self.texels("mark_3", layer, self.helmet())

    def texels(self, mark, layer, cubes):
        """Every visible texel of the boxes on one layer."""
        img = Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"{mark}_{layer}.png")).convert("RGBA")
        for c in cubes:
            for face, (u, v) in c.uv_rects().items():
                _, _, _, cols, rows = c.faces()[face]
                for j in range(rows):
                    for i in range(cols):
                        px = img.getpixel((u + i, v + j))
                        if px[3]:
                            yield px

    def test_rotated_cube_is_written(self):
        cube = gen.Cube("head", (1, 2, 3), (2, 4, 1), 0.0, "plate", pivot=(2, 6, 3), rotation=(0, 0, 12))
        cube.uv = (0, 0)
        written = gen.model_layer_json([cube])["minecraft:geometry"][0]["bones"][0]["cubes"][0]
        self.assertEqual([2, 6, 3], written["pivot"])
        self.assertEqual([0, 0, 12], written["rotation"])
        straight = gen.Cube("head", (1, 2, 3), (2, 4, 1), 0.0, "plate")
        straight.uv = (0, 0)
        written = gen.model_layer_json([straight])["minecraft:geometry"][0]["bones"][0]["cubes"][0]
        self.assertNotIn("rotation", written)
        self.assertNotIn("pivot", written)

    def test_helmet_has_slanted_cheeks(self):
        rotations = sorted(c.rotation[2] for c in self.helmet() if c.rotation[2])
        self.assertEqual([-12, 12], rotations)

    def test_visor_bone_has_head_parent(self):
        bones = self.bones("mark_3_helmet")
        self.assertEqual("head", bones["visor"]["parent"])
        self.assertEqual([0, 30, -4], bones["visor"]["pivot"])
        self.assertIn("head", bones)
        self.assertNotIn("parent", bones["head"])

    def test_visor_follows_helmet_open(self):
        folder = os.path.join(self.assets, "palladium", "render_layers", "suit")
        for mark in MASKED:
            for layer in gen.LAYERS:
                data = read_json(os.path.join(folder, f"{mark}_helmet_{layer}.json"))
                self.assertEqual({"x_rot", "y", "z"}, set(data["overrides"]["head.visor"]))
                for expression in data["overrides"]["head.visor"].values():
                    self.assertIn("stark_fusion.helmet_open()", expression)
                self.assertEqual(f"stark_fusion:textures/entity/suit/{mark}_{layer}.png", data["texture"])
            suit = read_json(os.path.join(self.root, "addon", "stark_fusion", "suit_set", f"{mark}.json"))
            self.assertEqual(8, suit["slots"]["helmet"]["components"]["palladium:openable"]["time"])

    def test_mark_1_does_not_open(self):
        self.assertNotIn("visor", self.bones("mark_1_helmet"))
        suit = read_json(os.path.join(self.root, "addon", "stark_fusion", "suit_set", "mark_1.json"))
        self.assertNotIn("palladium:openable", suit["slots"]["helmet"]["components"])

    def mask(self, mark="mark_3"):
        return [c for c in self.helmet(mark) if c.bone == "visor"]

    def mask_corners(self, opened, mark="mark_3"):
        return [p for c in self.mask(mark) for p in corners(c, opened)]

    def test_closed_pose_is_the_model_pose(self):
        for base in (-6.0, -4.0, 0.0):
            for key in ("x_rot", "y", "z"):
                self.assertAlmostEqual(base if key != "x_rot" else 0.0, gen.visor_value(key, base, 0.0))

    def test_open_mask_rests_on_top(self):
        for mark in MASKED:
            shell = self.helmet(mark)[0].box(0.5)
            points = self.mask_corners(1, mark)
            low, high = min(y for _, y, _ in points), max(y for _, y, _ in points)
            self.assertGreater(low, shell[4] + 0.04, mark)
            self.assertLess(low, shell[4] + 0.4, f"{mark}: it should lie on the shell, not hover")
            self.assertLess(high, shell[4] + 2.5, mark)
            self.assertGreaterEqual(min(z for _, _, z in points), shell[2] - 1, mark)
            self.assertLessEqual(max(z for _, _, z in points), shell[5], mark)

    def test_open_mask_lies_gold_side_up_with_the_chin_in_front(self):
        chin = next(c for c in self.mask() if c.part == "m3_chin")
        brow = next(c for c in self.mask() if c.part == "m3_brow")
        (x, y, z), out = gen.place(chin, (0, 25, -5), 1), gen.place(chin, (0, 25, -6), 1)
        self.assertAlmostEqual(1, out[1] - y)
        self.assertAlmostEqual(z, out[2])
        self.assertLess(z, gen.place(brow, (0, 30, -5), 1)[2])

    def test_mask_never_cuts_the_shell_or_the_head_on_its_way(self):
        """Closed, the plates sit a little into the face opening. From there they may only come out, and once clear of
        the shell they must stay clear. The head is inside the shell, so clear of the shell is clear of the head."""
        for mark in MASKED:
            shell = self.helmet(mark)[0].box(0.5)
            sunk = max(z for _, _, z in self.mask_corners(0, mark)) - shell[2]
            clear = False
            for step in range(0, 81):
                opened = step / 80
                deepest = 0
                for cube in self.mask(mark):
                    if overlaps(cube, opened, shell):
                        deepest = max(deepest, max(z for _, _, z in corners(cube, opened)) - shell[2])
                self.assertLessEqual(deepest, sunk + 1e-6, f"{mark} cuts into the shell at {opened}")
                self.assertFalse(clear and deepest, f"{mark} hits the shell again at {opened}")
                clear = clear or not deepest
                if opened >= 0.125:
                    self.assertFalse(deepest, f"{mark} still in the shell one tick in, at {opened}")

    def test_closed_mask_is_slim_and_tapers(self):
        points = self.mask_corners(0)
        self.assertLessEqual(max(abs(x) for x, _, _ in points), 3.25)
        widths = []
        for part in ("m3_brow", "m3_cheek", "m3_chin"):
            widths.append(max(abs(x) for c in self.mask() if c.part == part for x, _, _ in corners(c, 0)))
        self.assertEqual(sorted(widths, reverse=True), widths, "brow, cheeks, chin: never wider further down")
        cheek = [p for c in self.mask() if c.part == "m3_cheek" for p in corners(c, 0)]
        top, bottom = max(y for _, y, _ in cheek), min(y for _, y, _ in cheek)
        low = max(abs(x) for x, y, _ in cheek if y < bottom + 0.6)
        self.assertLess(low, max(abs(x) for x, y, _ in cheek if y > top - 0.6) - 0.5)
        self.assertLess(abs(low - widths[2]), 0.25, "the cheeks should end where the chin plate begins")
        self.assertLessEqual(len(self.helmet()), 9)

    def suit(self, mark, slim=False):
        """Every box one player wears."""
        slots = self.built[mark]
        arms = slots["chestplate_slim"] if slim else slots["chestplate"]
        return slots["helmet"] + arms + slots["leggings"] + slots["boots"]

    def test_whole_pixel_sizes(self):
        for mark in REDESIGNED:
            for c in self.suit(mark) + self.suit(mark, True):
                for v in c.size:
                    self.assertIsInstance(v, int, c.part)
                    self.assertGreaterEqual(v, 1, c.part)
                self.assertLessEqual(c.inflate, 0.5, c.part)

    def test_box_budget(self):
        for mark in REDESIGNED:
            for slim in (False, True):
                self.assertLessEqual(len(self.suit(mark, slim)), 55, mark)

    def test_place_matches_palladiums_baked_model(self):
        for spec, rest, turned, opened, pose in (
                (BAKED_ARM, BAKED_ARM_REST, BAKED_ARM_POSED, 0, {"right_arm": (-90, 0, 25)}),
                (BAKED_VISOR, BAKED_VISOR_REST, BAKED_VISOR_OPEN, 1, None)):
            bone, origin, size, inflate, pivot, rotation = spec
            cube = gen.Cube(bone, origin, size, inflate, "baked", pivot=pivot, rotation=rotation)
            for expected, actual in ((rest, corners(cube, 0)), (turned, corners(cube, opened, pose))):
                for a, b in zip(sorted(expected), sorted(actual)):
                    for p, q in zip(a, b):
                        self.assertAlmostEqual(p, q, delta=0.0002)

    def test_all_layers_of_a_piece_move_alike(self):
        folder = os.path.join(self.assets, "palladium", "render_layers", "suit")
        for mark in REDESIGNED:
            for piece in PIECES:
                layers = [read_json(os.path.join(folder, f"{mark}_{piece}_{layer}.json")) for layer in gen.LAYERS]
                for key in ("overrides", "resting_overrides", "model_layer"):
                    for data in layers[1:]:
                        self.assertEqual(layers[0].get(key), data.get(key), f"{mark}_{piece} {key}")

    # ---- the suit-up

    def every_plate(self):
        for mark in REDESIGNED:
            for slim in (False, True):
                for c in self.suit(mark, slim):
                    yield mark, c

    @staticmethod
    def limb(cube):
        return gen.SUB_BONES.get(cube.bone, (cube.bone,))[0]

    def overrides(self, mark, piece):
        return read_json(os.path.join(self.assets, "palladium", "render_layers", "suit", f"{mark}_{piece}_primary.json"))["overrides"]

    def test_suit_up_progress_is_the_one_in_java(self):
        """The same numbers as SuitUpTimelineTest: 5 and 2.5 ticks into ten."""
        self.assertAlmostEqual(0.75, gen.molang("stark_fusion.suit_up(0.1, 0.3)", 0, 0, 0.2))
        self.assertAlmostEqual(0.4375, gen.molang("stark_fusion.suit_up(0.1, 0.3)", 0, 0, 0.15))
        self.assertEqual((0, 1), tuple(gen.molang("stark_fusion.suit_up(0.1, 0.3)", 0, 0, w) for w in (0.1, 0.3)))

    def test_every_moving_part_is_a_bone_of_the_model(self):
        for mark in REDESIGNED:
            for piece in PIECES:
                for name in (piece, "chestplate_slim") if piece == "chestplate" else (piece,):
                    bones = self.bones(f"{mark}_{name}")
                    paths = {f"{b['parent']}.{n}" if "parent" in b else n for n, b in bones.items()}
                    moving = set(self.overrides(mark, piece))
                    self.assertLessEqual(moving, paths, f"{mark}_{name}")
                    still = paths - moving - set(gen.PIVOTS)
                    self.assertFalse(still, f"{mark}_{name}: these would be there before the suit is")
                    for n, bone in bones.items():
                        if "parent" not in bone and n != "head":
                            self.assertEqual([], bone["cubes"], f"{mark}_{name}: {n} itself has boxes that never move")

    def test_bone_names_are_unique(self):
        """Palladium refuses to load a model with two bones of the same name."""
        folder = os.path.join(self.assets, "palladium", "model_layers", "suit")
        for name in os.listdir(folder):
            names = [bone["name"] for bone in read_json(os.path.join(folder, name))["minecraft:geometry"][0]["bones"]]
            self.assertEqual(len(set(names)), len(names), name)

    def test_a_suit_at_rest_stands_still(self):
        for mark in REDESIGNED:
            for piece in PIECES:
                for part, motion in self.overrides(mark, piece).items():
                    for key, code in motion.items():
                        for base in (1.0, -3.5):
                            rest = 0 if part == "head.visor" and key == "x_rot" else base
                            self.assertAlmostEqual(rest, gen.molang(code, base, 0, 1), places=9, msg=f"{mark} {part} {key}")

    def test_only_the_mask_is_worked_out_at_rest(self):
        """What is left out at rest has the model's own values then, with the mask open too (test_a_suit_at_rest above has
        it closed), so nothing jumps when a suit-up begins or ends."""
        for mark in REDESIGNED:
            for piece in PIECES:
                data = read_json(os.path.join(self.assets, "palladium", "render_layers", "suit", f"{mark}_{piece}_primary.json"))
                self.assertEqual("stark_fusion:suit", data["type"])
                moving, resting = data["overrides"], data["resting_overrides"]
                self.assertEqual({"head.visor"} if mark in MASKED and piece == "helmet" else set(), set(resting))
                for part, motion in moving.items():
                    if part in resting:
                        self.assertEqual(motion, resting[part])
                        continue
                    for key, code in motion.items():
                        for opened in (0, 0.5, 1):
                            self.assertAlmostEqual(2.5, gen.molang(code, 2.5, opened, 1), places=9, msg=f"{mark} {part} {key}")

    def test_nothing_is_seen_before_its_turn(self):
        for mark, c in self.every_plate():
            points = corners(c, 0, worn=0)
            for a, b in zip(points, points[1:]):
                self.assertLess(math.dist(a, b), 1e-9, f"{mark} {c.part} has a size before the suit-up")

    def test_plates_slide_or_turn_or_roll_out(self):
        """None of them just appears: some corner travels at least a pixel and a half while the plate is seen."""
        for mark, c in self.every_plate():
            path = [corners(c, 0, worn=n / 200) for n in range(201)]
            seen = [points for points in path if math.dist(points[0], points[-1]) > 1]
            far = max(math.dist(a, b) for points in seen for a, b in zip(points, seen[-1]))
            self.assertGreater(far, 1.5, f"{mark} {c.part}")

    def test_plates_stay_close_to_the_body(self):
        """Never more than their own size and a little away from the player, and on the forearm, which is what is seen in
        first person, within three pixels, so nothing hangs in front of the camera."""
        for mark, c in self.every_plate():
            box = PLAYER_PARTS[self.limb(c)]
            for n in range(101):
                for q in corners(c, 0, worn=n / 100):
                    away = max(max(box[k] - q[k], q[k] - box[k + 3]) for k in range(3))
                    self.assertLess(away, 8, f"{mark} {c.part} floats at {n} %")
                    if c.bone.endswith("_arm") and q[1] < 18:
                        self.assertLess(away, 3, f"{mark} {c.part} stands out from the forearm at {n} %")

    def test_no_plate_goes_through_the_face(self):
        head = (-3.7, 24.3, -3.7, 3.7, 31.7, 3.7)
        for mark, c in self.every_plate():
            if self.limb(c) != "head":
                for n in range(101):
                    self.assertFalse(overlaps(c, 0, head, worn=n / 100), f"{mark} {c.part} in the head at {n} %")

    def test_mask_waits_inside_the_rising_helmet_and_closes_last(self):
        for mark in MASKED:
            for n in range(74, 81):
                for c in self.mask(mark):
                    for _, _, z in corners(c, 0, worn=n / 100):
                        self.assertLessEqual(abs(z), 4.5, f"{mark} {c.part} comes out through the face at {n} %")
            up, shut = ([gen.place(c, (0, 26, -5), 0, None, w) for c in self.mask(mark)] for w in (0.88, 1))
            opened = [gen.place(c, (0, 26, -5), 1) for c in self.mask(mark)]
            for a, b, closed in zip(up, opened, shut):
                self.assertLess(math.dist(a, b), 1e-6, f"{mark}: fully open when the helmet is up")
                self.assertGreater(math.dist(a, closed), 5, f"{mark}: and shut at the end")

    def test_an_open_mask_stays_open_after_the_suit_up(self):
        for key in ("x_rot", "y", "z"):
            code = gen.VISOR_MOTION[key]
            self.assertAlmostEqual(gen.molang(code, 0, 1, 1), gen.molang(code, 0, 1, 0.93), msg="open all the way through")

    def test_bare_skin_is_covered_step_by_step(self):
        for mark in ("mark_3", "mark_5"):
            textures, cubes = gen.preview_textures(mark, self.built[mark], {}), self.suit(mark)
            skin = []
            for quarter in range(5):
                img = gen.render(cubes, textures, 0, 0, scale=4, worn=quarter / 4, bottom=-3)
                skin.append(sum(px[:3] == gen.hexc(gen.BODY_SKIN)[:3] for px in img.getdata()))
            self.assertEqual(sorted(skin, reverse=True), skin, mark)
            self.assertTrue(skin[0] > skin[1] > skin[2] > skin[3] >= skin[4] == 0, f"{mark} {skin}")

    def assert_meets_joints(self, helmet, chest, legs, boots, slim=False):
        """Upright boxes that cover the player on both sides of every joint, so any two pieces close it together."""
        j = gen.JOINTS
        self.assertEqual({"neck": 24, "waist": 12, "wrist": 12, "ankle": 5}, j)
        def covered(cubes, bone, low, high):
            self.assertTrue(any(c.bone == bone and covers(c, low, high) for c in cubes), (bone, low, high))
        covered(helmet, "head", (-4, j["neck"], -4), (4, 32, 4))
        covered(chest, "body", (-4, j["waist"], -2), (4, j["neck"], 2))
        covered(legs, "body", (-4, j["waist"], -2), (4, j["waist"] + 2, 2))
        (x0, _, z0), (x1, y1, z1) = PLAYER_ARM[slim]
        covered(chest, "right_arm", (x0, j["wrist"], z0), (x1, y1, z1))
        covered(chest, "left_arm", (-x1, j["wrist"], z0), (-x0, y1, z1))
        for bone, x in (("right_leg", -3.9), ("left_leg", -0.1)):
            covered(legs, bone, (x, j["ankle"], -2), (x + 4, 12, 2))
            covered(boots, bone, (x, 0, -2), (x + 4, j["ankle"], 2))

    def test_pieces_meet_at_joints(self):
        for mark in REDESIGNED:
            s = self.built[mark]
            self.assert_meets_joints(s["helmet"], s["chestplate"], s["leggings"], s["boots"])
            self.assert_meets_joints(s["helmet"], s["chestplate_slim"], s["leggings"], s["boots"], slim=True)

    def test_slim_arms_are_three_wide(self):
        for mark in REDESIGNED:
            wide, slim = self.built[mark]["chestplate"], self.built[mark]["chestplate_slim"]
            self.assertEqual([c.part for c in wide], [c.part for c in slim])
            for a, b in zip(wide, slim):
                if not a.bone.endswith("_arm"):
                    self.assertEqual((a.origin, a.size, a.uv), (b.origin, b.size, b.uv))
                    continue
                if a.size[0] == 4 and a.size[1] == 12:
                    self.assertEqual((3, 12, 4), b.size)
                self.assertAlmostEqual(1, max(abs(x) for x, _, _ in corners(a, 0)) -
                                       max(abs(x) for x, _, _ in corners(b, 0)), delta=0.1, msg=a.part)
            data = read_json(os.path.join(self.assets, "palladium", "render_layers", "suit",
                                          f"{mark}_chestplate_primary.json"))
            self.assertEqual({"wide": f"stark_fusion:suit/{mark}_chestplate#main",
                              "slim": f"stark_fusion:suit/{mark}_chestplate_slim#main"}, data["model_layer"])
            self.assertIn("right_arm", self.bones(f"{mark}_chestplate_slim"))

    def test_plates_stay_clear_of_the_helmet_in_every_pose(self):
        """An arm plate may touch the outermost 0.3 of the shell. Held straight out, the player's own shoulder swings into
        the head, so there a plate may follow it 0.75 further, but never come out through the face or the back."""
        for mark in REDESIGNED:
            shell = self.built[mark]["helmet"][0].box(0.2)
            for name, pose in gen.POSES.items():
                for slim in (False, True):
                    for c in self.suit(mark, slim):
                        if not c.bone.endswith("_arm") or c.size[1] == 12:
                            continue
                        message = f"{mark} {c.part} in the head, {name}"
                        if name != "arms_out":
                            self.assertFalse(overlaps(c, 0, shell, pose), message)
                            continue
                        inside = [q for q in corners(c, 0, pose) if q[1] > shell[1]]
                        for x, _, z in inside:
                            arm = min(abs(q[0]) for b in gen.player(slim) if b.bone == c.bone for q in corners(b, 0, pose))
                            self.assertGreaterEqual(abs(x), arm - 0.75, message)
                            self.assertLess(abs(z), 4, message)

    def test_flaps_have_hinges(self):
        bones = self.bones("mark_3_chestplate")
        for name in ("right_flap", "left_flap"):
            self.assertEqual("body", bones[name]["parent"])

    def test_no_coplanar_plates(self):
        """Two unrotated plates of the same bone never share a visible plane where they overlap (z-fighting)."""
        for mark in REDESIGNED:
            for slim in (False, True):
                self.assert_no_coplanar([c for c in self.suit(mark, slim) if not any(c.rotation)])

    def assert_no_flicker(self, cubes):
        for n, a in enumerate(cubes):
            for b in cubes[n + 1:]:
                if moves_with(a) == moves_with(b):
                    self.assertLess(flickering(a, b), 1e-6, f"{a.bone}: {a.part}/{b.part} share a plane")

    def test_no_coplanar_plates_however_they_are_turned(self):
        for mark in REDESIGNED:
            for slim in (False, True):
                with self.subTest(mark=mark, slim=slim):
                    self.assert_no_flicker(self.suit(mark, slim))

    def test_flicker_is_found_on_turned_boxes(self):
        def plate(x, z, rotation, pivot=(0, 0, 0)):
            return gen.Cube("body", (x, 0, z), (2, 2, 1), 0.0, "plate", pivot=pivot, rotation=rotation)
        for turn in ((0, 0, 0), (0, 0, 30), (10, 20, 30)):
            one = plate(0, 0, turn)
            self.assertAlmostEqual(6, flickering(one, plate(1, 0, turn)), msg="front and back 2 each, top and bottom 1")
            self.assertAlmostEqual(2, flickering(one, plate(2, 0, turn)), msg="side by side: only the sides that touch")
            self.assertAlmostEqual(0, flickering(one, plate(3, 0.05, turn)))
        self.assertAlmostEqual(8 / math.sqrt(3), flickering(plate(0, 0, (0, 0, 10)), plate(0, 0, (0, 0, -20))),
                               msg="two squares 30 degrees apart around a shared corner")

    def assert_no_coplanar(self, cubes):
        for n, a in enumerate(cubes):
            for b in cubes[n + 1:]:
                if a.bone != b.bone:
                    continue
                ba, bb = a.box(a.inflate), b.box(b.inflate)
                for axis in range(3):
                    others = [k for k in range(3) if k != axis]
                    if all(min(ba[k + 3], bb[k + 3]) - max(ba[k], bb[k]) > 1e-6 for k in others):
                        gap = min(abs(ba[p] - bb[q]) for p in (axis, axis + 3) for q in (axis, axis + 3))
                        self.assertGreater(gap, 0.04, f"{a.part}/{b.part} axis {axis}")

    def test_mask_hides_the_face_until_it_opens(self):
        """The head inside is drawn in one odd colour: closed, none of it may show from any side; open, the face does."""
        for mark in REDESIGNED:
            self.assert_hides_face(mark, opens=mark in MASKED)

    def assert_hides_face(self, mark, opens):
        textures = gen.preview_textures(mark, self.built[mark], {})
        saved = gen.PLAYER_COLORS
        gen.PLAYER_COLORS = dict.fromkeys(saved, "#ff00ff")
        try:
            def skin(yaw, opened, pitch=8):
                img = gen.render(self.helmet(mark), textures, yaw, opened, scale=8, pitch_deg=pitch, bottom=20)
                return sum(1 for r, g, b, a in img.getdata() if a and g == 0 and r == b)
            for yaw in (-60, -35, 0, 35, 60, 90, 180):
                for pitch in (-15, 8, 30):
                    self.assertEqual(0, skin(yaw, 0, pitch), f"{mark} yaw {yaw}, pitch {pitch}")
            if opens:
                self.assertGreater(skin(0, 1), 1200)
        finally:
            gen.PLAYER_COLORS = saved

    def test_paint_keeps_hue(self):
        texels = list(self.helmet_texels("primary"))
        self.assertTrue(texels)
        for px in texels:
            r, g, b, _ = gen.apply_tint(px, (0x3C, 0x44, 0xAA))
            self.assertGreater(b, max(r, g), px)

    def test_paint_is_three_neutral_steps(self):
        steps = {int(round(255 * v)) for v in gen.RAMP.values()}
        self.assertEqual({"light": 1.0, "mid": 0.9, "shadow": 0.62}, gen.RAMP)
        for mark in REDESIGNED:
            for layer in ("primary", "secondary"):
                seen = set(self.texels(mark, layer, self.suit(mark)))
                self.assertTrue(all(r == g == b and a == 255 for r, g, b, a in seen), seen)
                self.assertEqual(steps, {px[0] for px in seen})

    def test_paint_is_neutral_on_slim_arms_too(self):
        steps = {int(round(255 * v)) for v in gen.RAMP.values()}
        for mark in REDESIGNED:
            arms = [c for c in self.built[mark]["chestplate_slim"] if c.bone.endswith("_arm")]
            for layer in ("primary", "secondary"):
                seen = set(self.texels(mark, layer, arms))
                self.assertTrue(all(r == g == b and a == 255 for r, g, b, a in seen), (mark, layer, seen))
                self.assertLessEqual({px[0] for px in seen}, steps, (mark, layer))

    def test_glow_is_neutral(self):
        """A light that has a colour of its own in the texture turns dark when it is painted. The Mark III helmet is the
        approved one and keeps its texels, which are nearly white."""
        for mark in REDESIGNED:
            for piece, cubes in self.built[mark].items():
                seen = set(self.texels(mark, "glow", cubes))
                if (mark, piece) == ("mark_3", "helmet"):
                    self.assertEqual({(230, 252, 255, 255)}, seen)
                else:
                    self.assertLessEqual(seen, {(255, 255, 255, 255)}, f"{mark} {piece}")

    def test_lights_start_in_their_own_colour(self):
        """What the player sees unpainted: palm lights, thrusters and eyes in exactly the palette's colours."""
        for mark in REDESIGNED:
            _, glow = gen.preview_textures(mark, self.built[mark], {})
            for piece, cubes in self.built[mark].items():
                for c in cubes:
                    if c.part.endswith("_reactor"):
                        continue
                    for face, (u, v) in c.uv_rects().items():
                        _, _, _, cols, rows = c.faces()[face]
                        for i in range(cols):
                            for j in range(rows):
                                key = gen.drawn_key(c, face, i, j)
                                if key in gen.GLOW_KEYS:
                                    self.assertEqual(gen.hexc(gen.PALETTES[mark][key]), glow[u + i, v + j], (mark, c.part))

    def test_palm_lights_are_as_large_on_slim_arms(self):
        for mark in MASKED:
            for side in ("right_arm", "left_arm"):
                lit = []
                for slim in (False, True):
                    hand = [c for c in self.suit(mark, slim) if c.bone == side and c.size[1] == 12]
                    self.assertEqual(1, len(hand))
                    lit.append(sum(1 for _ in self.texels(mark, "glow", hand)))
                self.assertEqual([4, 4], lit, f"{mark} {side}")

    def test_no_two_boxes_share_texels(self):
        for mark in REDESIGNED:
            owner = {}
            for c in {id(c): c for cubes in self.built[mark].values() for c in cubes}.values():
                for face, (u, v) in c.uv_rects().items():
                    _, _, _, cols, rows = c.faces()[face]
                    self.assertTrue(u >= 0 and v >= 0 and u + cols <= gen.TEX_SIZE and v + rows <= gen.TEX_SIZE, c.part)
                    for at in ((u + i, v + j) for i in range(cols) for j in range(rows)):
                        self.assertNotIn(at, owner, f"{mark}: {c.part} {face} on top of {owner.get(at)}")
                        owner[at] = f"{c.part} {face}"

    def test_checked_in_files_are_what_the_generator_writes(self):
        """The repo's own files, untouched by the tests, against a fresh run. If it fails: run gen_suits.py."""
        folders = [(os.path.join(self.repo_assets, *parts), os.path.join(self.assets, *parts)) for parts in SUIT_PATHS]
        folders.append(tuple(os.path.join(root, "addon", "stark_fusion", "suit_set") for root in (REPO_ROOT, self.root)))
        for checked_in, written in folders:
            self.assertEqual(sorted(os.listdir(written)), sorted(os.listdir(checked_in)))
            for name in os.listdir(written):
                ours, fresh = os.path.join(checked_in, name), os.path.join(written, name)
                if name.endswith(".json"):
                    self.assertEqual(read_json(fresh), read_json(ours), name)
                else:
                    with Image.open(fresh) as a, Image.open(ours) as b:
                        self.assertEqual(a.size, b.size, name)
                        self.assertTrue(a.convert("RGBA").tobytes() == b.convert("RGBA").tobytes(), f"{name}: other pixels")

    def test_a_drawing_of_the_wrong_size_is_an_error(self):
        def draw(front, slim=False):
            cube = gen.Cube("right_arm", (0, 0, 0), (3, 2, 1), 0.0, "test_part")
            cube.slim = slim
            with unittest.mock.patch.dict(gen.TEXELS, {"test_part": {"front": front, "rest": "R"}}):
                return [gen.drawn_key(cube, "front", i, 0) for i in range(3)]
        self.assertEqual(3, len(draw(["RGR", "RRR"])))
        self.assertEqual(3, len(draw(["RGGR", "RRRR"], slim=True)), "one column more is left out on slim arms")
        for front, slim in ((["RR", "RRR"], False), (["RRRR", "RRRR"], False), (["RRR"], False), (["RRR"] * 3, False),
                            (["RRRRR", "RRRRR"], True), (["RR", "RR"], True), (["RRR", "RR"], False)):
            with self.assertRaises(ValueError, msg=str((front, slim))):
                draw(front, slim)

    def test_every_texel_is_on_one_paint_layer(self):
        for mark in REDESIGNED:
            images = {layer: Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"{mark}_{layer}.png"))
                      .convert("RGBA") for layer in ("primary", "secondary", "detail")}
            for x in range(gen.TEX_SIZE):
                for y in range(gen.TEX_SIZE):
                    self.assertLessEqual(sum(img.getpixel((x, y))[3] > 0 for img in images.values()), 1, (mark, x, y))

    def test_eyes_are_two_glowing_pixels_each(self):
        self.assertEqual(4, sum(1 for _ in self.helmet_texels("glow")))

    def test_mixed_pieces_meet(self):
        for h in REDESIGNED:
            for c in REDESIGNED:
                for l in REDESIGNED:
                    for b in REDESIGNED:
                        pieces = [self.built[m][p] for m, p in zip((h, c, l, b), PIECES)]
                        self.assert_meets_joints(*pieces)
                        self.assert_no_coplanar([q for piece in pieces for q in piece if not any(q.rotation)])
                        self.assert_no_flicker([q for piece in pieces for q in piece])

    def test_silhouettes_differ(self):
        def outline(mark, yaw):
            textures = gen.preview_textures(mark, self.built[mark], {})
            img = gen.render(self.suit(mark), textures, yaw, 0, scale=6, pitch_deg=0, width=30, bottom=-4, top=40)
            return [px[3] > 0 for px in img.getdata()]
        for yaw in (0, 90):
            shapes = {mark: outline(mark, yaw) for mark in REDESIGNED}
            for n, a in enumerate(REDESIGNED):
                for b in REDESIGNED[n + 1:]:
                    differ = sum(p != q for p, q in zip(shapes[a], shapes[b]))
                    share = differ / sum(p or q for p, q in zip(shapes[a], shapes[b]))
                    self.assertGreaterEqual(share, 0.05, f"{a}/{b} from {yaw}")

    def test_mark_3_helmet_is_the_approved_one(self):
        def digest(data):
            return hashlib.sha256(json.dumps(data, sort_keys=True).encode()).hexdigest()
        layers = os.path.join(self.assets, "palladium", "render_layers", "suit")
        found = {"model": digest(self.model("mark_3_helmet"))}
        for layer in gen.LAYERS:
            data = read_json(os.path.join(layers, f"mark_3_helmet_{layer}.json"))
            # Since then the suit-up was added to `overrides`, and nothing else: taken out again, they are the approved ones.
            self.assertEqual({"head", "head.visor"}, set(data["overrides"]))
            self.assertEqual({"head.visor": data["overrides"]["head.visor"]}, data.pop("resting_overrides"))
            self.assertEqual("stark_fusion:suit", data["type"])
            data["type"] = "palladium:render_layer"
            self.assertEqual({"x_scale", "y_scale", "z_scale"}, set(data["overrides"].pop("head")))
            mask = data["overrides"]["head.visor"]
            for key, code in mask.items():
                code = code.replace("math.max(stark_fusion.helmet_open(), 1 - stark_fusion.suit_up(0.88, 1))",
                                    "stark_fusion.helmet_open()")
                mask[key] = re.sub(r" \+ [0-9.]+ \* \(1 - stark_fusion\.suit_up\(0\.8, 0\.88\)\)$", "", code)
            found[layer + " render layer"] = digest(data)
            img = Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"mark_3_{layer}.png"))
            found[layer + " texture"] = hashlib.sha256(img.convert("RGBA").crop(APPROVED_HELMET_ROWS).tobytes()).hexdigest()
        self.assertEqual(APPROVED_HELMET, found)

    def test_default_colours(self):
        folder = os.path.join(self.assets, "palladium", "render_layers", "suit")
        for mark, tints in DEFAULT_TINTS.items():
            for piece in PIECES:
                for channel, tint in zip(("primary", "secondary", "glow"), tints):
                    if channel == "glow":
                        tint = OWN_GLOW.get((mark, piece), tint)
                    data = read_json(os.path.join(folder, f"{mark}_{piece}_{channel}.json"))
                    self.assertEqual(tint, data["tint"]["default"], f"{mark}_{piece}_{channel}")

    def front_layers(self, mark, part):
        """How many texels each layer has on the front of a part."""
        count = dict.fromkeys(gen.LAYERS, 0)
        for c in self.suit(mark):
            if c.part != part:
                continue
            (u, v), (_, _, _, cols, rows) = c.uv_rects()["front"], c.faces()["front"]
            for layer in gen.LAYERS:
                img = Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"{mark}_{layer}.png"))
                alpha = img.convert("RGBA").crop((u, v, u + cols, v + rows)).getchannel("A")
                count[layer] += sum(a > 0 for a in alpha.getdata())
        return count

    def test_mark_3_wears_red_and_gold(self):
        """Red outer plates, gold upper arms and thighs, and dark undersuit in the gaps."""
        for part in ("m3_breast", "m3_belly", "m3_pauldron", "m3_gauntlet", "m3_knee", "m3_shin", "m3_boot"):
            count = self.front_layers("mark_3", part)
            self.assertEqual(0, count["secondary"], part)
            self.assertGreater(count["primary"], count["detail"], part)
        for part in ("m3_bicep", "m3_thigh"):
            count = self.front_layers("mark_3", part)
            self.assertGreater(count["secondary"], 0, part)
            self.assertEqual(0, count["primary"], part)
        for part in ("m3_torso", "m3_sleeve", "m3_leg"):
            self.assertGreater(self.front_layers("mark_3", part)["detail"], 0, part)

    def test_mark_3_chest_is_raised_in_the_middle(self):
        for c in self.suit("mark_3"):
            if c.part == "m3_breast":
                front = sorted(corners(c, 0), key=lambda q: q[2])[:2]
                self.assertLess(max(abs(x) for x, _, _ in front), 1, "the edge in the middle is furthest forward")

    def test_reactor_is_a_round_pale_light_in_a_dark_rim(self):
        for mark in ("mark_1", "mark_2", "mark_3", "mark_5"):
            chest = [c for c in self.suit(mark) if c.part.endswith("_reactor")]
            self.assertEqual(1, len(chest), mark)
            box = chest[0].box()
            self.assertAlmostEqual(0, box[0] + box[3], msg=f"{mark}: in the middle")
            self.assertEqual(chest[0].size[0], chest[0].size[1], mark)
            self.assertFalse(any(chest[0].rotation), mark)
            for y in (box[1], box[4]):
                self.assertTrue(16 <= y <= 23.5, mark)
            plates, glow = gen.preview_textures(mark, self.built[mark], {})
            u, v = chest[0].uv_rects()["front"]
            n = chest[0].size[0]
            back_u, back_v = chest[0].uv_rects()["back"]
            for i in range(n):
                for j in range(n):
                    at = u + i, v + j
                    edge = (i in (0, n - 1)) + (j in (0, n - 1))
                    if edge == 2:
                        self.assertEqual(0, plates[at][3], f"{mark}: the corners are cut")
                        self.assertEqual(0, plates[back_u + i, back_v + j][3], f"{mark}: right through")
                    elif edge:
                        self.assertLess(max(plates[at][:3]), 100, f"{mark}: dark rim")
                        self.assertEqual(0, glow[at][3], mark)
                    else:
                        red, green, blue, alpha = plates[at]
                        self.assertEqual(255, alpha, mark)
                        self.assertTrue(red < green <= blue, f"{mark}: pale blue-white")
                        self.assertGreater(green, 180, mark)
            self.assertTrue(glow[u + n // 2, v + n // 2][3], f"{mark}: lit in the middle")

    def test_mark_6_reactor_is_a_triangle_that_points_down(self):
        """A pale light in a dark rim, narrower for every row, and nothing but suit colour outside the rim."""
        reactors = [c for c in self.suit("mark_6") if c.part.endswith("_reactor")]
        self.assertEqual(1, len(reactors))
        cube, box = reactors[0], reactors[0].box()
        self.assertAlmostEqual(0, box[0] + box[3], msg="in the middle")
        self.assertFalse(any(cube.rotation))
        self.assertTrue(16 <= box[1] and box[4] <= 23.5)
        images = {layer: Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"mark_6_{layer}.png"))
                  .convert("RGBA") for layer in gen.LAYERS}
        (u, v), (cols, rows) = cube.uv_rects()["front"], cube.faces()["front"][3:]
        lit_rows, rims = [], []
        for j in range(rows):
            def on(layer):
                return [i for i in range(cols) if images[layer].getpixel((u + i, v + j))[3]]
            lit, rim = on("glow"), [i for i in on("detail") if i not in on("glow")]
            inside = lit + rim
            self.assertEqual(list(range(min(inside), max(inside) + 1)), sorted(inside), "no holes in the triangle")
            self.assertEqual(cols - 1, min(inside) + max(inside), "the same on both sides")
            self.assertEqual([i for i in range(cols) if i not in inside], on("primary"), "suit colour outside it")
            self.assertEqual([], on("secondary"))
            for i in rim:
                self.assertLess(max(images["detail"].getpixel((u + i, v + j))[:3]), 100, "dark rim")
            if lit:
                self.assertTrue({min(lit) - 1, max(lit) + 1} <= set(rim), "the rim goes all the way round")
                lit_rows.append(len(lit))
            rims.append(len(inside))
        self.assertEqual(cols, rims[0], "as wide as the box at the top")
        self.assertEqual(1, rims[-1], "and a point at the bottom")
        self.assertEqual(sorted(rims, reverse=True), rims)
        self.assertEqual([5, 3, 1], lit_rows)
        red, green, blue, _ = gen.hexc(gen.PALETTES["mark_6"]["C"])
        self.assertTrue(180 < red < green <= blue, "pale blue-white")

    def assert_told_apart_in_grey(self, one, other):
        """Painted the same grey, at the size a player is seen at: a good part of the pixels must be clearly different."""
        for yaw in (0, 35, 180):
            looks = []
            for mark in (one, other):
                textures = gen.preview_textures(mark, self.built[mark], gen.GREY)
                img = gen.render(self.suit(mark), textures, yaw, 0, scale=4, width=26, bottom=-4, top=37)
                looks.append(list(img.getdata()))
            seen = [(p, q) for p, q in zip(*looks) if p[3] or q[3]]
            differ = sum(p[3] != q[3] or abs(sum(p[:3]) - sum(q[:3])) > 60 for p, q in seen)
            self.assertGreater(differ / len(seen), 0.2, f"{one}/{other} from {yaw}")

    def test_mark_6_is_told_from_mark_3_without_its_colours(self):
        self.assert_told_apart_in_grey("mark_3", "mark_6")

    def test_mark_5_is_told_from_the_others_without_its_colours(self):
        for other in ("mark_2", "mark_3", "mark_6"):
            self.assert_told_apart_in_grey("mark_5", other)

    def arm_width(self, mark):
        return max(abs(x) for c in self.suit(mark) if c.bone.endswith("_arm") for x, _, _ in corners(c, 0))

    def test_mark_5_is_slim_and_has_no_shoulder_plates(self):
        for other in ("mark_1", "mark_2", "mark_3", "mark_6"):
            self.assertLess(self.arm_width("mark_5"), self.arm_width(other), other)
        for slim in (False, True):
            for c in self.suit("mark_5", slim):
                if c.bone.endswith("_arm") and c.size[1] < 12:
                    self.assertLessEqual(max(y for _, y, _ in corners(c, 0)), 22, f"{c.part} is a shoulder plate")

    def test_mark_5_is_built_of_slats(self):
        """Every limb and both sides of the trunk carry at least two low plates above each other, with a gap between."""
        for bone, front in (("body", True), ("body", False), ("right_arm", None), ("left_arm", None),
                            ("right_leg", True), ("left_leg", True)):
            slats = []
            for c in self.suit("mark_5"):
                box = c.box(c.inflate)
                middle = (box[2] + box[5]) / 2
                if c.bone == bone and c.size[1] == 2 and (front is None or (middle < 0) == front):
                    slats.append((box[1], box[4]))
            levels = []
            for slat in sorted(slats):  # the left one of a pair lies 0.05 higher
                if not levels or slat[0] - levels[-1][0] > 0.1:
                    levels.append(slat)
            self.assertGreaterEqual(len(levels), 2, (bone, front))
            for (_, top), (bottom, _) in zip(levels, levels[1:]):
                self.assertGreater(bottom, top, f"{bone}: slats need a gap to look folded out")

    def test_mark_5_is_silver_and_red(self):
        self.assertEqual(("#c3c9d2", "#a8231c"), (gen.PALETTES["mark_5"]["R"], gen.PALETTES["mark_5"]["G"]))
        silver = red = 0
        for c in self.suit("mark_5"):
            silver += sum(1 for _ in self.texels("mark_5", "primary", [c]))
            red += sum(1 for _ in self.texels("mark_5", "secondary", [c]))
        self.assertGreater(silver, red, "silver first")
        self.assertGreater(red, silver / 4, "but the red is no trim")
        self.assertGreater(self.front_layers("mark_5", "m5_breast")["primary"], 0)
        self.assertEqual(0, self.front_layers("mark_5", "m5_brow")["secondary"], "a silver mask")

    def test_mark_5_has_no_thrusters(self):
        self.assertEqual([], list(self.texels("mark_5", "glow", self.built["mark_5"]["boots"])))

    def test_mark_6_is_a_sleeker_darker_mark_3(self):
        self.assertLess(self.arm_width("mark_6"), self.arm_width("mark_3"))
        self.assertEqual("#9e1d17", gen.PALETTES["mark_6"]["R"])
        self.assertEqual(gen.PALETTES["mark_3"]["G"], gen.PALETTES["mark_6"]["G"])
        for part in ("m6_breast", "m6_rib", "m6_pauldron", "m6_gauntlet", "m6_thigh", "m6_shin", "m6_boot"):
            count = self.front_layers("mark_6", part)
            self.assertGreater(count["primary"], count["secondary"] + count["detail"], part)
        for part in ("m6_brow", "m6_cheek", "m6_chin", "m6_belly", "m6_knee"):
            count = self.front_layers("mark_6", part)
            self.assertEqual(0, count["primary"], part)
            self.assertGreater(count["secondary"], 0, part)

    def test_nothing_sticks_out_of_the_helmets(self):
        """No crest, horns, wings or beak on a helmet, and nothing on the back that reaches above the shoulders."""
        for mark in REDESIGNED:
            points = [q for c in self.helmet(mark) for q in corners(c, 0)]
            self.assertLessEqual(max(y for _, y, _ in points), 33, mark)
            self.assertLessEqual(max(abs(x) for x, _, _ in points), 5.25, mark)
            self.assertGreaterEqual(min(z for _, _, z in points), -6.1, mark)
            self.assertLessEqual(max(z for _, _, z in points), 4.5, mark)
            for c in self.suit(mark):
                if c.bone in ("body", "right_flap", "left_flap"):
                    self.assertLessEqual(max(y for _, y, _ in corners(c, 0)), 24.4, c.part)

    def test_mark_2_is_bare_silver_with_its_own_face(self):
        for color in (gen.PALETTES["mark_2"]["R"], gen.PALETTES["mark_2"]["G"]):
            rgb = gen.hexc(color)[:3]
            self.assertLess(max(rgb) - min(rgb), 25, "bare metal has hardly any hue")
        for key in gen.GLOW_KEYS:
            red, green, blue, _ = gen.hexc(gen.PALETTES["mark_2"][key])
            self.assertTrue(red < green <= blue, "no green light")
        faces = [{(c.origin, c.size) for c in self.mask(mark)} for mark in MASKED]
        for n, face in enumerate(faces):
            for other in faces[n + 1:]:
                self.assertLess(len(face & other), 2, "every mask has a face of its own")
        self.assertFalse(faces[0] & faces[1])

    def test_mark_1_is_uneven_and_has_a_flamethrower(self):
        flamer = [c for c in self.suit("mark_1") if c.part == "m1_flamer"]
        self.assertEqual([("right_arm", (2, 7, 3))], [(c.bone, c.size) for c in flamer])
        plates = {side: sorted(c.size for c in self.suit("mark_1") if c.bone == side) for side in ("right_arm", "left_arm")}
        self.assertNotEqual(plates["right_arm"], plates["left_arm"])
        self.assertGreater(self.arm_width("mark_1"), self.arm_width("mark_3"))
        self.assertGreater(self.arm_width("mark_3"), self.arm_width("mark_2"))

    def test_the_first_design_is_gone(self):
        for name in ("box_geometry", "style_modern", "style_mark1", "STYLES", "OPEN_TEXTURE"):
            self.assertFalse(hasattr(gen, name), name)
        folder = os.path.join(self.assets, "textures", "entity", "suit")
        self.assertEqual([], [f for f in os.listdir(folder) if "_open" in f])


if __name__ == "__main__":
    unittest.main()
