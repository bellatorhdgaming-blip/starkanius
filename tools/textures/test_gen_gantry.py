#!/usr/bin/env python3
"""Tests for gen_gantry.py. Run from the repo root:  python tools/textures/test_gen_gantry.py"""
import json
import math
import os
import re
import tempfile
import unittest
import unittest.mock

import gen_gantry as gen
import gen_textures

ASSETS = gen_textures.ROOT
LOGIC = os.path.join(ASSETS, "..", "..", "..", "java", "net", "starkfusion", "logic")


class GenGantryTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        folder = tempfile.TemporaryDirectory()
        cls.addClassCleanup(folder.cleanup)
        cls.root = folder.name
        with unittest.mock.patch.object(gen_textures, "ROOT", cls.root), \
                unittest.mock.patch.object(gen_textures, "TEX", os.path.join(cls.root, "textures")):
            gen.make_platform()
            gen.write_block_models()
            cls.boxes = gen.make_arm()

    def test_the_checked_in_files_are_the_generated_ones(self):
        count = 0
        for folder, _, names in os.walk(self.root):
            for name in names:
                made = os.path.join(folder, name)
                kept = os.path.join(ASSETS, os.path.relpath(made, self.root))
                if name.endswith(".json"):
                    with open(made, encoding="utf-8") as a, open(kept, encoding="utf-8") as b:
                        self.assertEqual(json.load(a), json.load(b), name)
                else:
                    with gen.Image.open(made) as a, gen.Image.open(kept) as b:
                        self.assertEqual(list(a.convert("RGBA").getdata()), list(b.convert("RGBA").getdata()), name)
                count += 1
        self.assertEqual(12, count)

    def test_the_top_looks_the_same_from_every_side(self):
        top = gen.platform_top()
        self.assertEqual((48, 48), top.size)
        self.assertEqual(list(top.getdata()), list(top.rotate(90).getdata()))

    def test_the_parts_put_the_picture_together_again(self):
        top, turns = gen.platform_top(), {0: 0, 90: -90, 180: 180, 270: 90}
        for part, (name, turn) in gen.PARTS.items():
            with gen.Image.open(os.path.join(self.root, "textures", "block", f"suit_gantry_{name}.png")) as img:
                x, y = part % 3 * 16, part // 3 * 16
                self.assertEqual(list(top.crop((x, y, x + 16, y + 16)).getdata()), list(img.rotate(turns[turn]).getdata()), part)

    def test_the_arm_texture_has_no_overlaps(self):
        taken = set()
        for c in self.boxes:
            for face, (u, v) in c.uv_rects().items():
                cols, rows = c.faces()[face][3:]
                for at in ((u + i, v + j) for i in range(cols) for j in range(rows)):
                    self.assertNotIn(at, taken)
                    self.assertTrue(max(at) < gen.ARM_TEX)
                    taken.add(at)

    def test_the_folded_arm_is_inside_the_platform(self):
        at = gen.joints(gen.arm_pose(0, 0))
        for c in self.boxes:
            radius, height, angle = at[c.bone]
            (x0, y0, z0, x1, y1, z1) = c.box()
            for y in (y0, y1):
                for z in (z0, z1):
                    self.assertTrue(0 <= y * math.cos(angle) + z * math.sin(angle) + height <= gen.HEIGHT, (c.bone, c.origin))
                    self.assertLess(radius + y * math.sin(angle) - z * math.cos(angle), 24, (c.bone, c.origin))

    def test_the_numbers_are_those_of_the_game(self):
        with open(os.path.join(LOGIC, "GantryArm.java"), encoding="utf-8") as fh:
            arm = fh.read()
        for name, value in (("PLATFORM_HEIGHT", gen.HEIGHT), ("SHOULDER_RADIUS", gen.SHOULDER_RADIUS), ("UPPER_LENGTH", gen.UPPER),
                            ("FORE_LENGTH", gen.FORE), ("TOOL_LENGTH", gen.TOOL), ("SHOULDER_HEIGHT", gen.SHOULDER_HEIGHT),
                            ("FOLDED_HEIGHT", gen.FOLDED_HEIGHT), ("DRAW_BACK", gen.DRAW_BACK)):
            self.assertEqual(value, float(re.search(rf" {name} = ([\d.]+)F", arm).group(1)), name)
        numbers = re.search(r"TARGETS = \{(.*)\};", arm).group(1)
        self.assertEqual([float(v) for pair in gen.TARGETS for v in pair], [float(v) for v in re.findall(r"[\d.]+", numbers)])


if __name__ == "__main__":
    unittest.main()
