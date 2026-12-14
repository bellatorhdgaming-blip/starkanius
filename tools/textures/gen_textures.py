#!/usr/bin/env python3
"""Generates Stark Fusion's pixel-art textures (items, armor layers, charging bench).

Run from the repo root: python3 tools/textures/gen_textures.py
Everything is drawn from code so the art can be tweaked and regenerated. Ore, ingot and nugget are hand-kept.
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "stark_fusion")
TEX = os.path.join(ROOT, "textures")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)


def jitter(c, rng, amt=0.06):
    return shade(c, 1.0 + rng.uniform(-amt, amt))


def seed_of(text):
    return sum((i + 1) * ord(ch) for i, ch in enumerate(text))


def save(img, *path):
    full = os.path.join(TEX, *path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


# ---------------------------------------------------------------- palettes

MARKS = {
    "mark_1": {  # cave-built scrap iron: dull grey, rust, rivets, no glowing eyes
        "o": "#1c1c1e", "h": "#8e8d88", "b": "#6a6965", "s": "#4a4946", "a": "#7b7a75",
        "e": "#141414", "w": "#9a9a96", "g": "#6fcfff", "r": "#8b5a3c", "t": "#3a3a38",
    },
    "mark_2": {  # polished chrome prototype
        "o": "#2a2d33", "h": "#f5f7fb", "b": "#c7ccd4", "s": "#8c939e", "a": "#a9b0ba",
        "e": "#c4f6ff", "w": "#e2e7ee", "g": "#c8f7ff", "r": "#7c838e", "t": "#5d636d",
    },
    "mark_3": {  # hot-rod red and gold
        "o": "#3a0b0a", "h": "#e04a40", "b": "#b3231c", "s": "#781511", "a": "#e2b33c",
        "e": "#dcfbff", "w": "#cfd5dc", "g": "#a6efff", "r": "#a8801f", "t": "#5a0f0c",
    },
}


# ---------------------------------------------------------------- item icons

def grid_icon(rows, palette, seed=0, noise=0.05):
    assert len(rows) == 16, len(rows)
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row, len(row))
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            c = hexc(palette[ch])
            if ch not in "oegG":
                c = jitter(c, rng, noise)
            img.putpixel((x, y), c)
    return img


HELMET = [
    "................",
    "................",
    ".....oooooo.....",
    "....obhhbbso....",
    "...obhbbbbbso...",
    "..obhaaaaaabso..",
    "..obaaaaaaaaso..",
    "..obaeeaaeeaso..",
    "..obaaaaaaaaso..",
    "..obsaaaaaasso..",
    "...obaoooasso...",
    "...obsaaaasso...",
    "....ooaaaaoo....",
    ".....oooooo.....",
    "................",
    "................",
]

CHEST = [
    "................",
    ".ooo........ooo.",
    "ohhbo......obbso",
    "ohbbboooooobbbso",
    "ohbbbbbwwbbbbbso",
    "oobbbbwggwbbbsoo",
    ".oobbbwggwbbsoo.",
    "..obbbbwwbbbso..",
    "..obaaaaaaaaso..",
    "..obbaaaaaasso..",
    "..obaaaaaaaaso..",
    "..obbbbbbbbbso..",
    "..obbbbbbbbbso..",
    "..oooooooooooo..",
    "................",
    "................",
]

LEGS = [
    "................",
    "................",
    "...oooooooooo...",
    "...obaaaaaaso...",
    "...obbbbbbbso...",
    "...obbboobbso...",
    "...ohbo..obso...",
    "...ohbo..obso...",
    "...ohbo..obso...",
    "...oaao..oaao...",
    "...ohbo..obso...",
    "...ohbo..obso...",
    "...ohbo..obso...",
    "...oooo..oooo...",
    "................",
    "................",
]

BOOTS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..oooo....oooo..",
    "..ohbo....obso..",
    "..ohbo....obso..",
    "..oaao....oaao..",
    ".ohbbo....obbso.",
    "ohbbbo....obbbso",
    "oooooo....oooooo",
    "................",
    "................",
]

REACTOR = [  # round reactor: outer casing, ring of coils (r), inner ring (w), glowing core
    "................",
    ".....oooooo.....",
    "...oosrsrsroo...",
    "..osrbbbbbbrso..",
    ".osbboooooobbso.",
    ".orboowwwwoobro.",
    ".osbowweewwobso.",
    ".orbowegGewobro.",
    ".osbowegGewobso.",
    ".orbowweewwobro.",
    ".osboowwwwoobso.",
    ".osbboooooobbso.",
    "..osrbbbbbbrso..",
    "...oosrsrsroo...",
    ".....oooooo.....",
    "................",
]

CORE = [  # palladium ring core
    "................",
    "................",
    "................",
    "......oooo......",
    "....oohhhhoo....",
    "...ohhbbbbbso...",
    "...ohbooooobso..",
    "..ohbo.ee..obso.",
    "..ohbo.ee..obso.",
    "...obsooooosso..",
    "...oobbbbbsso...",
    "....oossssoo....",
    "......oooo......",
    "................",
    "................",
    "................",
]

IMPLANT = [  # surgical case with a reactor socket
    "................",
    "................",
    "......oooo......",
    "......o..o......",
    "..oooooooooooo..",
    "..ohhhhhhhhhbo..",
    "..ohbbbooobbso..",
    "..ohbbowggwbso..",
    "..ohbbowggwbso..",
    "..ohbbbooobbso..",
    "..oaaaaaaaaaao..",
    "..ohbbbbbbbbso..",
    "..obsssssssssoo.",
    "..oooooooooooo..",
    "................",
    "................",
]

CHLOROPHYLL = [  # green drink in a tall glass with a straw
    "................",
    ".........r......",
    "........r.......",
    "....ooooroooo...",
    "....owhhrhhwo...",
    "....owhhrhhwo...",
    "....ogGGrGggo...",
    "....ogGggggggo..",
    "....ogGgggggso..",
    "....ogGgggggso..",
    "....ogggggggso..",
    "....oggggggsso..",
    "....ogggggsso...",
    ".....oooooooo...",
    "................",
    "................",
]

LITHIUM = [  # syringe of lithium dioxide
    "................",
    "..............o.",
    ".............oh.",
    "............ow..",
    "..........oooo..",
    ".........ohhwo..",
    "........ohgGo...",
    ".......ohgGo....",
    "......ohgGo.....",
    ".....ohgGo......",
    "....ooooo.......",
    "...ossooo.......",
    "..obbo..........",
    ".obbo...........",
    ".ooo............",
    "................",
]

ICON_PAL = {
    "arc_mk1": {"o": "#1b1c1f", "s": "#55575c", "b": "#7a7c80", "r": "#b0663a", "a": "#8b8e93",
                "w": "#9adfff", "e": "#5ec8ff", "g": "#c9f3ff", "G": "#ffffff", "h": "#9a9ca0"},
    "arc_mk2": {"o": "#1d2128", "s": "#8a919c", "b": "#c4cad3", "h": "#f1f4f8", "r": "#eef9ff",
                "w": "#b5ecff", "e": "#7fdcff", "g": "#dcfaff", "G": "#ffffff"},
    "core": {"o": "#24272d", "h": "#eef2f6", "b": "#c3c9d1", "s": "#8a919a", "e": "#9fe8ff"},
    "implant": {"o": "#22252a", "h": "#f2f3f5", "b": "#d4d7dc", "s": "#9da2aa", "a": "#b3231c",
                "w": "#7fdcff", "g": "#e0fbff"},
    "chlorophyll": {"o": "#20302a", "w": "#d9eef0", "h": "#eef8f8", "r": "#e8e8e8", "g": "#3f9b2e",
                    "G": "#7fd04f", "s": "#2c6e22"},
    "lithium": {"o": "#23272e", "h": "#f4f6f9", "w": "#d6dde6", "s": "#8a919a", "b": "#b7bec8",
                "g": "#bfe9ff", "G": "#ffffff"},
}


def make_items():
    for mark, pal in MARKS.items():
        for piece, rows in (("helmet", HELMET), ("chestplate", CHEST), ("leggings", LEGS), ("boots", BOOTS)):
            save(grid_icon(rows, pal, seed=seed_of(mark + piece)), "item", f"{mark}_{piece}.png")
    save(grid_icon(REACTOR, ICON_PAL["arc_mk1"], 11), "item", "arc_reactor_mk1.png")
    save(grid_icon(REACTOR, ICON_PAL["arc_mk2"], 12), "item", "arc_reactor_mk2.png")
    save(grid_icon(CORE, ICON_PAL["core"], 13), "item", "palladium_core.png")
    save(grid_icon(IMPLANT, ICON_PAL["implant"], 14), "item", "implant_kit.png")
    save(grid_icon(CHLOROPHYLL, ICON_PAL["chlorophyll"], 15), "item", "chlorophyll_drink.png")
    save(grid_icon(LITHIUM, ICON_PAL["lithium"], 16), "item", "lithium_dioxide.png")


# ---------------------------------------------------------------- armor layers (64x32 humanoid UV)

def box_faces(u, v, w, h, d):
    """UV rectangles (x, y, width, height) of a Minecraft model box at texture offset (u, v)."""
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + d + w + d, v + d, w, h),
    }


HEAD = box_faces(0, 0, 8, 8, 8)
BODY = box_faces(16, 16, 8, 12, 4)
ARM = box_faces(40, 16, 4, 12, 4)
LEG = box_faces(0, 16, 4, 12, 4)


class Painter:
    def __init__(self, pal, seed):
        self.img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
        self.pal = {k: hexc(v) for k, v in pal.items()}
        self.rng = random.Random(seed)

    def px(self, x, y, key_or_color, noise=0.05):
        c = self.pal[key_or_color] if isinstance(key_or_color, str) else key_or_color
        if noise:
            c = jitter(c, self.rng, noise)
        self.img.putpixel((x, y), c)

    def fill(self, rect, key, rows=None, bevel=True):
        x0, y0, w, h = rect
        rows = rows if rows is not None else range(h)
        for dy in rows:
            for dx in range(w):
                c = self.pal[key]
                if bevel:
                    if dy == min(rows) or dx == 0:
                        c = shade(c, 1.12)
                    elif dy == max(rows) or dx == w - 1:
                        c = shade(c, 0.82)
                self.px(x0 + dx, y0 + dy, c)

    def at(self, rect, dx, dy, key, noise=0.0):
        x0, y0, _, _ = rect
        self.px(x0 + dx, y0 + dy, key, noise)

    def hline(self, rect, dy, key, x_from=0, x_to=None):
        _, _, w, _ = rect
        for dx in range(x_from, w if x_to is None else x_to):
            self.at(rect, dx, dy, key, 0.04)


def paint_head(p, mark):
    for face in ("top", "bottom", "right", "left", "back"):
        p.fill(HEAD[face], "b")
    f = HEAD["front"]
    p.fill(f, "b")
    if mark == "mark_1":
        # flat riveted mask with two dark slits and a mouth slot
        for dx in range(1, 7):
            for dy in range(1, 7):
                p.at(f, dx, dy, "a", 0.06)
        for dx in (1, 2, 5, 6):
            p.at(f, dx, 3, "e")
        for dx in (3, 4):
            p.at(f, dx, 5, "e")
        for dx, dy in ((0, 0), (7, 0), (0, 7), (7, 7), (3, 1), (4, 1)):
            p.at(f, dx, dy, "h")
        for face in ("right", "left", "back"):
            p.at(HEAD[face], 1, 1, "h")
            p.at(HEAD[face], 6, 1, "h")
            p.hline(HEAD[face], 4, "s")
    else:
        # faceplate with glowing eyes
        for dx in range(1, 7):
            for dy in range(1, 8):
                p.at(f, dx, dy, "a", 0.05)
        for dx in (1, 2):
            p.at(f, dx, 3, "a")
        for dx in (1, 2, 5, 6):
            p.at(f, dx, 3, "e")
        for dx in (2, 3, 4, 5):
            p.at(f, dx, 6, "s")
        for dy in range(1, 8):
            p.at(f, 0, dy, "s")
            p.at(f, 7, dy, "s")
        # cheek seams and forehead ridge
        p.hline(HEAD["top"], 3, "h", 2, 6)
        for face in ("right", "left"):
            for dy in range(2, 7):
                p.at(HEAD[face], 5 if face == "right" else 2, dy, "s")
        p.hline(HEAD["back"], 5, "s")


def reactor(p, rect, cx, cy):
    for dx, dy in ((0, -1), (1, -1), (-1, 0), (2, 0), (-1, 1), (2, 1), (0, 2), (1, 2)):
        p.at(rect, cx + dx, cy + dy, "w")
    for dx in (0, 1):
        for dy in (0, 1):
            p.at(rect, cx + dx, cy + dy, "g")


def paint_body(p, mark):
    for face in ("top", "bottom", "right", "left"):
        p.fill(BODY[face], "b")
    f, b = BODY["front"], BODY["back"]
    p.fill(f, "b")
    p.fill(b, "b")
    if mark == "mark_1":
        for dy in (4, 8):
            p.hline(f, dy, "s")
            p.hline(b, dy, "s")
        for dx, dy in ((0, 0), (7, 0), (0, 5), (7, 5), (0, 9), (7, 9), (2, 11), (5, 11)):
            p.at(f, dx, dy, "h")
            p.at(b, dx, dy, "h")
        for dx, dy in ((5, 6), (6, 7), (1, 10), (2, 9)):
            p.at(f, dx, dy, "r", 0.1)
        reactor(p, f, 3, 2)
    else:
        # pecs, abdomen plates, reactor
        for dx in range(8):
            p.at(f, dx, 0, "h", 0.04)
        for dx in range(1, 7):
            p.at(f, dx, 5, "s")
        for dy in range(6, 12):
            for dx in range(1, 7):
                p.at(f, dx, dy, "a", 0.05)
        for dy in (8, 10):
            p.hline(f, dy, "r", 1, 7)
        p.at(f, 3, 7, "r")
        p.at(f, 4, 7, "r")
        reactor(p, f, 3, 2)
        # back: spine and flaps
        for dy in range(1, 11):
            p.at(b, 3, dy, "s")
            p.at(b, 4, dy, "s")
        for dx in (1, 6):
            for dy in range(2, 6):
                p.at(b, dx, dy, "a" if mark == "mark_3" else "s")
        for dx in (0, 7):
            for dy in range(0, 12):
                p.at(f, dx, dy, "s", 0.04)


def paint_arm(p, mark):
    for name, rect in ARM.items():
        p.fill(rect, "b")
    for face in ("right", "front", "left", "back"):
        r = ARM[face]
        if mark == "mark_1":
            p.hline(r, 4, "s")
            p.hline(r, 8, "s")
            p.at(r, 0, 1, "h")
            p.at(r, 3, 1, "h")
            p.at(r, 1, 6, "r", 0.1)
        else:
            for dy in (3, 4, 5):
                p.hline(r, dy, "a")
            p.hline(r, 7, "s")
            p.hline(r, 11, "s")
            if mark == "mark_3":
                p.hline(r, 0, "h")
    if mark != "mark_1":  # palm repulsor
        bot = ARM["bottom"]
        p.at(bot, 1, 1, "g")
        p.at(bot, 2, 1, "g")
        p.at(bot, 1, 2, "g")
        p.at(bot, 2, 2, "g")


def paint_boots(p, mark):
    for face in ("right", "front", "left", "back"):
        r = LEG[face]
        p.fill(r, "b", rows=range(7, 12))
        p.hline(r, 7, "a" if mark != "mark_1" else "s")
        if mark == "mark_1":
            p.at(r, 0, 9, "h")
            p.at(r, 3, 9, "h")
    bot = LEG["bottom"]
    p.fill(bot, "t", bevel=False)
    if mark != "mark_1":  # foot thrusters
        for dx in (1, 2):
            for dy in (1, 2):
                p.at(bot, dx, dy, "g")


def paint_legs(p, mark):
    for face in ("right", "front", "left", "back"):
        r = LEG[face]
        p.fill(r, "b")
        if mark == "mark_1":
            p.hline(r, 5, "s")
            p.at(r, 0, 1, "h")
            p.at(r, 3, 1, "h")
            p.at(r, 0, 7, "h")
            p.at(r, 3, 7, "h")
            p.at(r, 2, 3, "r", 0.1)
        else:
            if face in ("front", "back"):
                for dy in range(1, 5):
                    for dx in (1, 2):
                        p.at(r, dx, dy, "a", 0.05)
            p.hline(r, 6, "a")
            p.hline(r, 9, "s")
    p.fill(LEG["top"], "s", bevel=False)
    # waist / belt on the body box
    for face in ("front", "back", "right", "left"):
        r = BODY[face]
        p.fill(r, "b", rows=range(7, 12))
        p.hline(r, 8, "a" if mark != "mark_1" else "s")
        if mark != "mark_1" and face == "front":
            p.at(r, 3, 9, "a")
            p.at(r, 4, 9, "a")


def make_armor():
    for mark, pal in MARKS.items():
        p = Painter(pal, seed_of(mark))
        paint_head(p, mark)
        paint_body(p, mark)
        paint_arm(p, mark)
        paint_boots(p, mark)
        save(p.img, "entity", "equipment", "humanoid", f"{mark}.png")
        q = Painter(pal, seed_of(mark) + 1)
        paint_legs(q, mark)
        save(q.img, "entity", "equipment", "humanoid_leggings", f"{mark}.png")


# ---------------------------------------------------------------- charging bench

BENCH_PAL = {"o": "#1d2026", "d": "#3b4049", "b": "#5c636e", "h": "#8a929e", "s": "#2c3037",
             "c": "#43d3ff", "C": "#bff3ff", "y": "#e2b33c", "r": "#b3231c"}

BENCH_TOP = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhbo",
    "ohbbbbbbbbbbbbso",
    "ohbbbbsssssbbbso",
    "ohbbbsdccdsbbbso",
    "ohbbsdcddcdsbbso",
    "ohbbsccdCdcsbbso",
    "ohbbscdCCdcsbbso",
    "ohbbscdCCdcsbbso",
    "ohbbscdddccsbbso",
    "ohbbsdcddcdsbbso",
    "ohbbbsdccdsbbbso",
    "ohbbbbsssssbbbso",
    "ohybbbbbbbbbbrso",
    "obssssssssssssso",
    "oooooooooooooooo",
]

BENCH_SIDE = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhso",
    "osssssssssssssso",
    "obbbbbbbbbbbbbso",
    "obdddddbbbsbsbso",
    "obdcCcdbbbsbsbso",
    "obdccddbbbsbsbso",
    "obdcdddbbbsbsbso",
    "obdddddbbbsbsbso",
    "obbbbbbbbbbbbbso",
    "osssssssssssssso",
    "obhyyyhhhhhhhhbo",
    "obbbbbbbbbbbbbso",
    "obsbbbbbbbbbbsbo",
    "obssssssssssssso",
    "oooooooooooooooo",
]

BENCH_BOTTOM = [
    "oooooooooooooooo",
    "osssssssssssssso",
    "osddddddddddddso",
    "osdsdddddddddsso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osddddddddddddso",
    "osdsdddddddddsso",
    "osddddddddddddso",
    "osssssssssssssso",
    "oooooooooooooooo",
]


def make_bench():
    save(grid_icon(BENCH_TOP, BENCH_PAL, 21, 0.04), "block", "charging_bench_top.png")
    save(grid_icon(BENCH_SIDE, BENCH_PAL, 22, 0.04), "block", "charging_bench_side.png")
    save(grid_icon(BENCH_BOTTOM, BENCH_PAL, 23, 0.04), "block", "charging_bench_bottom.png")


# ---------------------------------------------------------------- stark generator

GEN_PAL = {"o": "#1d2026", "d": "#3b4049", "b": "#5c636e", "h": "#8a929e", "s": "#2c3037",
           "y": "#e2b33c", "f": "#ff8a1f", "F": "#ffd25a", "k": "#16181c", "c": "#b87333"}

GEN_TOP = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhbo",
    "ohbbbbbbbbbbbbso",
    "ohbssssssssssbso",
    "ohbsdddddddddsso",
    "ohbsdbbbbbbbdsso",
    "ohbsdbyyyybbdsso",
    "ohbsdbyccybbdsso",
    "ohbsdbyccybbdsso",
    "ohbsdbyyyybbdsso",
    "ohbsdbbbbbbbdsso",
    "ohbsdddddddddsso",
    "ohbssssssssssbso",
    "ohbbbbbbbbbbbbso",
    "obssssssssssssso",
    "oooooooooooooooo",
]

GEN_SIDE = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhso",
    "osssssssssssssso",
    "obbbbbbbbbbbbbso",
    "obdddddbbbsbsbso",
    "obdcccdbbbsbsbso",
    "obdddddbbbsbsbso",
    "obbbbbbbbbbbbbso",
    "osssssssssssssso",
    "obhyyyhhhhhhhhbo",
    "obbbbbbbbbbbbbso",
    "obsbbbbbbbbbbsbo",
    "obbbbbbbbbbbbbso",
    "obssssssssssssso",
    "obssssssssssssso",
    "oooooooooooooooo",
]

GEN_FRONT = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhso",
    "osssssssssssssso",
    "obbbbbbbbbbbbbso",
    "obbyyyyyyyyyybso",
    "obbykkkkkkkyybso",
    "obbykkkkkkkyybso",
    "obbykkkkkkkyybso",
    "obbykkkkkkkyybso",
    "obbyyyyyyyyyybso",
    "obbbbbbbbbbbbbso",
    "osssssssssssssso",
    "obhfFfhhhhhhhhbo",
    "obbbbbbbbbbbbbso",
    "obssssssssssssso",
    "oooooooooooooooo",
]


def make_generator():
    save(grid_icon(GEN_TOP, GEN_PAL, 31, 0.04), "block", "stark_generator_top.png")
    save(grid_icon(GEN_SIDE, GEN_PAL, 32, 0.04), "block", "stark_generator_side.png")
    save(grid_icon(GEN_FRONT, GEN_PAL, 33, 0.04), "block", "stark_generator_front.png")


# ---------------------------------------------------------------- models

def write_json(rel, data):
    full = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


def make_models():
    for name in ("arc_reactor_mk1", "arc_reactor_mk2", "palladium_core", "implant_kit",
                 "chlorophyll_drink", "lithium_dioxide"):
        write_json(f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"stark_fusion:item/{name}"}})
        write_json(f"items/{name}.json",
                   {"model": {"type": "minecraft:model", "model": f"stark_fusion:item/{name}"}})
    write_json("models/block/stark_generator.json", {
        "parent": "minecraft:block/orientable",
        "textures": {
            "top": "stark_fusion:block/stark_generator_top",
            "front": "stark_fusion:block/stark_generator_front",
            "side": "stark_fusion:block/stark_generator_side",
        },
    })
    write_json("models/block/charging_bench.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": "stark_fusion:block/charging_bench_top",
            "side": "stark_fusion:block/charging_bench_side",
            "bottom": "stark_fusion:block/charging_bench_bottom",
        },
    })


if __name__ == "__main__":
    make_items()
    make_armor()
    make_bench()
    make_generator()
    make_models()
    print("textures written to", os.path.abspath(TEX))
