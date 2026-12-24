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
            self.assertEqual({"head.visor": {"x_rot": "-100 * stark_fusion.helmet_open()"}}, data["overrides"])
            self.assertEqual(f"stark_fusion:textures/entity/suit/mark_3_{layer}.png", data["texture"])
        suit = read_json(os.path.join(self.root, "addon", "stark_fusion", "suit_set", "mark_3.json"))
        self.assertEqual(8, suit["slots"]["helmet"]["components"]["palladium:openable"]["time"])

    def test_opening_is_forwards_and_up(self):
        """The chin swings out in front of the face and up over the brow, never in through the head."""
        chin = next(c for c in self.helmet() if c.part == "m3_chin")
        for step in (0.25, 0.5, 0.75, 1.0):
            _, y, z = gen.place(chin, (0, 25, -5), step)
            self.assertLess(z, -5)
        self.assertGreater(y, 30)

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
