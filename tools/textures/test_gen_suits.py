#!/usr/bin/env python3
"""Tests for gen_suits.py. Run from the repo root:  python tools/textures/test_gen_suits.py

Everything is generated into a temporary copy, so the tests never touch the checked-in resources.
"""
import json
import math
import os
import shutil
import tempfile
import unittest

from PIL import Image

import gen_suits as gen

REPO_ROOT = gen.ROOT
SUIT_PATHS = (("palladium", "model_layers", "suit"), ("palladium", "render_layers", "suit"),
              ("textures", "entity", "suit"))
PIECES = ("helmet", "chestplate", "leggings", "boots")


def read_json(path):
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def corners(cube, opened):
    x0, y0, z0, x1, y1, z1 = cube.box(cube.inflate)
    return [gen.place(cube, (x, y, z), opened) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]


def overlaps(cube, opened, box):
    """Separating axis test between a placed box and an upright one."""
    a = corners(cube, opened)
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

    def helmet(self):
        return self.built["mark_3"]["helmet"]

    def helmet_texels(self, layer):
        """Every visible texel of the Mark III helmet on one layer."""
        img = Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"mark_3_{layer}.png")).convert("RGBA")
        for c in self.helmet():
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
        for layer in gen.LAYERS:
            data = read_json(os.path.join(self.assets, "palladium", "render_layers", "suit", f"mark_3_helmet_{layer}.json"))
            self.assertEqual({"x_rot", "y", "z"}, set(data["overrides"]["head.visor"]))
            for expression in data["overrides"]["head.visor"].values():
                self.assertIn("stark_fusion.helmet_open()", expression)
            self.assertEqual(f"stark_fusion:textures/entity/suit/mark_3_{layer}.png", data["texture"])
        suit = read_json(os.path.join(self.root, "addon", "stark_fusion", "suit_set", "mark_3.json"))
        self.assertEqual(8, suit["slots"]["helmet"]["components"]["palladium:openable"]["time"])

    def mask(self):
        return [c for c in self.helmet() if c.bone == "visor"]

    def mask_corners(self, opened):
        return [p for c in self.mask() for p in corners(c, opened)]

    def test_closed_pose_is_the_model_pose(self):
        for base in (-6.0, -4.0, 0.0):
            for key in ("x_rot", "y", "z"):
                self.assertAlmostEqual(base if key != "x_rot" else 0.0, gen.visor_value(key, base, 0.0))

    def test_open_mask_rests_on_top(self):
        shell = self.helmet()[0].box(0.5)
        points = self.mask_corners(1)
        low, high = min(y for _, y, _ in points), max(y for _, y, _ in points)
        self.assertGreater(low, shell[4] + 0.04)
        self.assertLess(low, shell[4] + 0.3, "it should lie on the shell, not hover")
        self.assertLess(high, shell[4] + 2.5)
        self.assertGreaterEqual(min(z for _, _, z in points), shell[2] - 1)
        self.assertLessEqual(max(z for _, _, z in points), shell[5])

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
        shell = self.helmet()[0].box(0.5)
        sunk = max(z for _, _, z in self.mask_corners(0)) - shell[2]
        clear = False
        for step in range(0, 81):
            opened = step / 80
            deepest = 0
            for cube in self.mask():
                if overlaps(cube, opened, shell):
                    deepest = max(deepest, max(z for _, _, z in corners(cube, opened)) - shell[2])
            self.assertLessEqual(deepest, sunk + 1e-6, f"cuts into the shell at {opened}")
            self.assertFalse(clear and deepest, f"hits the shell again at {opened}")
            clear = clear or not deepest
            if opened >= 0.125:
                self.assertFalse(deepest, f"still in the shell one tick in, at {opened}")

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

    def test_whole_pixel_sizes(self):
        for c in self.helmet():
            for v in c.size:
                self.assertIsInstance(v, int, c.part)
                self.assertGreaterEqual(v, 1, c.part)
            self.assertLessEqual(c.inflate, 0.5, c.part)

    def test_no_coplanar_plates(self):
        """Two unrotated plates of the same bone never share a visible plane where they overlap (z-fighting)."""
        cubes = [c for c in self.helmet() if not any(c.rotation)]
        for n, a in enumerate(cubes):
            for b in cubes[n + 1:]:
                ba, bb = a.box(a.inflate), b.box(b.inflate)
                for axis in range(3):
                    others = [k for k in range(3) if k != axis]
                    if all(min(ba[k + 3], bb[k + 3]) - max(ba[k], bb[k]) > 1e-6 for k in others):
                        gap = min(abs(ba[p] - bb[q]) for p in (axis, axis + 3) for q in (axis, axis + 3))
                        self.assertGreater(gap, 0.04, f"{a.part}/{b.part} axis {axis}")

    def test_mask_hides_the_face_until_it_opens(self):
        """The head inside is drawn in one odd colour: closed, none of it may show from any side; open, the face does."""
        textures = gen.preview_textures("mark_3", self.built["mark_3"], {})
        saved = gen.PLAYER_COLORS
        gen.PLAYER_COLORS = dict.fromkeys(saved, "#ff00ff")
        try:
            def skin(yaw, opened, pitch=8):
                img = gen.render(self.helmet(), textures, yaw, opened, scale=8, pitch_deg=pitch, bottom=20)
                return sum(1 for r, g, b, a in img.getdata() if a and g == 0 and r == b)
            for yaw in (-60, -35, 0, 35, 60, 90, 180):
                for pitch in (-15, 8, 30):
                    self.assertEqual(0, skin(yaw, 0, pitch), f"yaw {yaw}, pitch {pitch}")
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
        for layer in ("primary", "secondary"):
            seen = set(self.helmet_texels(layer))
            self.assertTrue(all(r == g == b and a == 255 for r, g, b, a in seen), seen)
            self.assertEqual(steps, {px[0] for px in seen})

    def test_every_texel_is_on_one_paint_layer(self):
        images = {layer: Image.open(os.path.join(self.assets, "textures", "entity", "suit", f"mark_3_{layer}.png"))
                  .convert("RGBA") for layer in ("primary", "secondary", "detail")}
        for x in range(gen.TEX_SIZE):
            for y in range(gen.TEX_SIZE):
                self.assertLessEqual(sum(img.getpixel((x, y))[3] > 0 for img in images.values()), 1, (x, y))

    def test_eyes_are_two_glowing_pixels_each(self):
        self.assertEqual(4, sum(1 for _ in self.helmet_texels("glow")))

    def test_mark_1_and_2_unchanged(self):
        for mark in ("mark_1", "mark_2"):
            for piece in PIECES:
                name = f"{mark}_{piece}"
                self.assert_same_json(("palladium", "model_layers", "suit", name + ".json"))
                for layer in gen.LAYERS:
                    self.assert_same_json(("palladium", "render_layers", "suit", f"{name}_{layer}.json"))
            for prefix in (mark, mark + "_open") if mark == "mark_2" else (mark,):
                for layer in gen.LAYERS:
                    parts = ("textures", "entity", "suit", f"{prefix}_{layer}.png")
                    with Image.open(os.path.join(self.repo_assets, *parts)) as a, \
                            Image.open(os.path.join(self.assets, *parts)) as b:
                        self.assertEqual(a.convert("RGBA").tobytes(), b.convert("RGBA").tobytes(), parts[-1])

    def test_rest_of_mark_3_unchanged(self):
        for piece in PIECES[1:]:
            self.assert_same_json(("palladium", "model_layers", "suit", f"mark_3_{piece}.json"))
            for layer in gen.LAYERS:
                self.assert_same_json(("palladium", "render_layers", "suit", f"mark_3_{piece}_{layer}.json"))

    def assert_same_json(self, parts):
        self.assertEqual(read_json(os.path.join(self.repo_assets, *parts)), read_json(os.path.join(self.assets, *parts)),
                         parts[-1])


if __name__ == "__main__":
    unittest.main()
