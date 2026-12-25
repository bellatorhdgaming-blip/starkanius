#!/usr/bin/env python3
"""Generates Stark Fusion's pixel-art textures (items, armor layers, charging bench).

Run from the repo root: python3 tools/textures/gen_textures.py [--preview FILE.png]
Everything is drawn from code so the art can be tweaked and regenerated. Ore, ingot and nugget are hand-kept.
The assembly platform is in gen_gantry.py and the suits are in gen_suits.py.
"""
import json
import os
import random
import sys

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
    "mark_5": {  # the suitcase suit: silver with red bands
        "o": "#33191a", "h": "#eef1f5", "b": "#c3c9d2", "s": "#8b929d", "a": "#a8231c",
        "e": "#e2fcff", "w": "#24303c", "g": "#c4f1ff", "r": "#a8231c", "t": "#5d636d",
    },
    "mark_6": {  # darker red and gold, with a triangular reactor
        "o": "#2e0807", "h": "#c8362c", "b": "#9e1d17", "s": "#65110d", "a": "#d9a632",
        "e": "#dcfbff", "w": "#24303c", "g": "#c8f4ff", "r": "#a8801f", "t": "#4a0c0a",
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

CHEST_TRIANGLE = CHEST[:4] + [  # Mark VI: the reactor is a triangle that points down
    "ohbbbwggggwbbbso",
    "oobbbbwggwbbbsoo",
    ".oobbbbwwbbbsoo.",
    "..obbbbbbbbbso..",
] + CHEST[8:]

# Mark V: no shoulder plates, and slats in silver and red.
CHEST_SLATS = [
    "................",
    "................",
    "..oooo....oooo..",
    ".ohbbaooooabbso.",
    ".ohbbbbwwbbbbso.",
    ".oaaabwggwbaaao.",
    ".oooobwggwboooo.",
    "...oaabwwbaao...",
    "...oooooooooo...",
    "...ohhhhhhhso...",
    "...oooooooooo...",
    "...oahhhhhbao...",
    "...oabbbbbbao...",
    "...oooooooooo...",
    "................",
    "................",
]

HELMET_SHELL = [  # Mark V: the mask is the suit's silver (b), in a red shell (a)
    "................",
    "................",
    ".....oooooo.....",
    "....oaabbaao....",
    "...oaaabbaaao...",
    "..oaahhhhhhaao..",
    "..oaahbbbbbaao..",
    "..oaaeebbeeaao..",
    "..oaabbbbbbaao..",
    "..oaabbbbbsaao..",
    "...oabooooao....",
    "...oaabbbsao....",
    "....ooabbaoo....",
    ".....oooooo.....",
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

MARK_SHAPES = {("mark_5", "helmet"): HELMET_SHELL, ("mark_5", "chestplate"): CHEST_SLATS,
               ("mark_6", "chestplate"): CHEST_TRIANGLE}
ICON_SHAPES = {"helmet": HELMET, "chestplate": CHEST, "leggings": LEGS, "boots": BOOTS}

SUITCASE = [  # Mark V folded up: silver ribs in a red frame, two clasps, a handle on top
    "................",
    "................",
    "....oooooooo....",
    "....ohhhhhso....",
    "....os....so....",
    ".oooooooooooooo.",
    ".oRrroooooorrro.",
    ".oRrobhhhhborro.",
    ".oRroooooooorro.",
    ".oyrohbbbbsoryo.",
    ".oyroooooooooyo.",
    ".oRrohbbbbsorro.",
    ".oRroooooooorro.",
    ".oRrrrrrrrrrrdo.",
    ".oooooooooooooo.",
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
    "suitcase": {"o": "#231416", "h": "#eef1f5", "b": "#c3c9d2", "s": "#8b929d", "R": "#cf3a30", "r": "#a8231c",
                 "d": "#6e1511", "y": "#e8edf3"},
    "chlorophyll": {"o": "#20302a", "w": "#d9eef0", "h": "#eef8f8", "r": "#e8e8e8", "g": "#3f9b2e",
                    "G": "#7fd04f", "s": "#2c6e22"},
    "lithium": {"o": "#23272e", "h": "#f4f6f9", "w": "#d6dde6", "s": "#8a919a", "b": "#b7bec8",
                "g": "#bfe9ff", "G": "#ffffff"},
}


MODULE = [  # circuit board chip: dark board (b), copper pins (p), gold traces (t), coloured core (g/G)
    "................",
    "................",
    "...p.p.p.p.p....",
    "..oooooooooooo..",
    "..obbbbbbbbbbo..",
    ".pobtttbbtttbop.",
    "..obtoooooobto..",
    ".pobtoggggobbop.",
    "..obboGGggotbo..",
    ".pobtoggggobto..",
    "..obtoooooobbop.",
    ".pobtttbbtttbo..",
    "..obbbbbbbbbbo..",
    "..oooooooooooo..",
    "...p.p.p.p.p....",
    "................",
]

MODULE_CORE = {  # module id -> (core, highlight)
    "flamethrower": ("#e8641e", "#ffd27a"),
    "rocket_booster": ("#c9c9c9", "#ffffff"),
    "armor_plating": ("#7b7a75", "#cfd5dc"),
    "repulsor": ("#43d3ff", "#d9f7ff"),
    "laser": ("#d81f1a", "#ff9c8f"),
    "unibeam": ("#9fe8ff", "#ffffff"),
}


def module_pal(core, highlight):
    return {"o": "#15181d", "b": "#2f5a3a", "p": "#c58b3a", "t": "#d9b44a", "g": core, "G": highlight}


def make_items():
    for mark, pal in MARKS.items():
        for piece, usual in ICON_SHAPES.items():
            rows = MARK_SHAPES.get((mark, piece), usual)
            save(grid_icon(rows, pal, seed=seed_of(mark + piece)), "item", f"{mark}_{piece}.png")
    save(grid_icon(REACTOR, ICON_PAL["arc_mk1"], 11), "item", "arc_reactor_mk1.png")
    save(grid_icon(REACTOR, ICON_PAL["arc_mk2"], 12), "item", "arc_reactor_mk2.png")
    save(grid_icon(CORE, ICON_PAL["core"], 13), "item", "palladium_core.png")
    save(grid_icon(IMPLANT, ICON_PAL["implant"], 14), "item", "implant_kit.png")
    save(grid_icon(CHLOROPHYLL, ICON_PAL["chlorophyll"], 15), "item", "chlorophyll_drink.png")
    save(grid_icon(LITHIUM, ICON_PAL["lithium"], 16), "item", "lithium_dioxide.png")
    save(grid_icon(SUITCASE, ICON_PAL["suitcase"], 17), "item", "mark_5_case.png")
    for module, (core, highlight) in MODULE_CORE.items():
        save(grid_icon(MODULE, module_pal(core, highlight), seed_of(module)), "item", f"module_{module}.png")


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


# ---------------------------------------------------------------- fabricator

FAB_PAL = {"o": "#1d2026", "d": "#3b4049", "b": "#5c636e", "h": "#8a929e", "s": "#2c3037",
           "c": "#b87333", "k": "#16181c", "g": "#43d3ff", "y": "#e2b33c", "r": "#b3231c"}

FAB_TOP = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhbo",
    "ohbbbbbbbbbbbbso",
    "ohbssssssssssbso",
    "ohbsdddddddddsso",
    "ohbsdkkkkkkkdsso",
    "ohbsdkcccccdkdso",
    "ohbsdkcbbbcdkdso",
    "ohbsdkcbbbcdkdso",
    "ohbsdkcbbbcdkdso",
    "ohbsdkcccccdkdso",
    "ohbsdkkkkkkkdsso",
    "ohbsdddddddddsso",
    "ohbssssssssssbso",
    "obssssssssssssso",
    "oooooooooooooooo",
]

FAB_SIDE = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhso",
    "osssssssssssssso",
    "obbbbbbbbbbbbbso",
    "obddddddddddbbso",
    "obdcccccccccdbso",
    "obdbbbbbbbbbdbso",
    "obdcccccccccdbso",
    "obddddddddddbbso",
    "obbbbbbbbbbbbbso",
    "obhyyyyhhhhhhbso",
    "obbbbbbbbbbbbbso",
    "obsbbbbbbbbbbsbo",
    "obssssssssssssso",
    "obssssssssssssso",
    "oooooooooooooooo",
]

FAB_FRONT = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhso",
    "osssssssssssssso",
    "obbbbbbbbbbbbbso",
    "obkkkkkkkkkkkbso",
    "obkddddddddgkbso",
    "obkdbbbbbbdgkbso",
    "obkdbccccbdgkbso",
    "obkdbccccbdgkbso",
    "obkdbbbbbbdgkbso",
    "obkddddddddgkbso",
    "obkkkkkkkkkkkbso",
    "obhrrhyyhhhhhbso",
    "obbbbbbbbbbbbbso",
    "obssssssssssssso",
    "oooooooooooooooo",
]


def make_fabricator():
    save(grid_icon(FAB_TOP, FAB_PAL, 41, 0.04), "block", "fabricator_top.png")
    save(grid_icon(FAB_SIDE, FAB_PAL, 42, 0.04), "block", "fabricator_side.png")
    save(grid_icon(FAB_FRONT, FAB_PAL, 43, 0.04), "block", "fabricator_front.png")


# ---------------------------------------------------------------- suit workbench

WB_PAL = {"o": "#1d2026", "d": "#3b4049", "b": "#5c636e", "h": "#8a929e", "s": "#2c3037",
          "r": "#b3231c", "R": "#e04a40", "y": "#e2b33c", "g": "#43d3ff", "w": "#cfd5dc", "k": "#16181c"}

WB_TOP = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhbo",
    "ohbbbbbbbbbbbbso",
    "ohbkkkkkkkkkkbso",
    "ohbkrRRRRRRrkbso",
    "ohbkrRRRRRRrkbso",
    "ohbkryyyyyyrkbso",
    "ohbkyggyyggykbso",
    "ohbkyyyyyyyykbso",
    "ohbkryyyyyyrkbso",
    "ohbkrrryyrrrkbso",
    "ohbkkkkkkkkkkbso",
    "ohbbbbbbbbbbbbso",
    "ohwbwwbbbbsbdbso",
    "obssssssssssssso",
    "oooooooooooooooo",
]

WB_SIDE = [
    "oooooooooooooooo",
    "ohhhhhhhhhhhhhso",
    "osssssssssssssso",
    "obbbbbbbbbbbbbso",
    "obddddddbddddbso",
    "obdhhhhdbdhhdbso",
    "obddyyddbddddbso",
    "obddddddbdrRdbso",
    "obdhhhhdbddddbso",
    "obddyyddbdyydbso",
    "obddddddbddddbso",
    "obbbbbbbbbbbbbso",
    "osssssssssssssso",
    "obsbbbbbbbbbbsbo",
    "obssssssssssssso",
    "oooooooooooooooo",
]


def make_workbench():
    save(grid_icon(WB_TOP, WB_PAL, 51, 0.04), "block", "suit_workbench_top.png")
    save(grid_icon(WB_SIDE, WB_PAL, 52, 0.04), "block", "suit_workbench_side.png")
    save(grid_icon(BENCH_BOTTOM, BENCH_PAL, 53, 0.04), "block", "suit_workbench_bottom.png")


# ---------------------------------------------------------------- models

def write_json(rel, data):
    full = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


def make_models():
    for name in ("arc_reactor_mk1", "arc_reactor_mk2", "palladium_core", "implant_kit",
                 "chlorophyll_drink", "lithium_dioxide", "mark_5_case") + tuple(f"module_{m}" for m in MODULE_CORE):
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
    write_json("models/block/fabricator.json", {
        "parent": "minecraft:block/orientable",
        "textures": {
            "top": "stark_fusion:block/fabricator_top",
            "front": "stark_fusion:block/fabricator_front",
            "side": "stark_fusion:block/fabricator_side",
        },
    })
    write_json("models/block/suit_workbench.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": "stark_fusion:block/suit_workbench_top",
            "side": "stark_fusion:block/suit_workbench_side",
            "bottom": "stark_fusion:block/suit_workbench_bottom",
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


def preview(path, scale=8, columns=12, gap=8):
    """Every item and block texture the way it is in the game's folders, enlarged on one sheet."""
    files = [os.path.join(TEX, kind, name) for kind in ("item", "block") for name in sorted(os.listdir(os.path.join(TEX, kind)))
             if name.endswith(".png")]
    cell = 16 * scale + gap
    out = Image.new("RGBA", (columns * cell + gap, -(-len(files) // columns) * cell + gap), (70, 70, 70, 255))
    for n, file in enumerate(files):
        with Image.open(file) as img:
            icon = img.convert("RGBA").crop((0, 0, 16, 16)).resize((16 * scale, 16 * scale), Image.NEAREST)
        out.alpha_composite(icon, (gap + n % columns * cell, gap + n // columns * cell))
    out.save(path)


if __name__ == "__main__":
    make_items()
    make_fabricator()
    make_bench()
    make_generator()
    make_workbench()
    make_models()
    print("textures written to", os.path.abspath(TEX))
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1])
