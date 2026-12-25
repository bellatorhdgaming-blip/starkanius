#!/usr/bin/env python3
"""Builds Stark Fusion's sound effects from CC0 source packs (see docs/lydkilder.md).

Run from the repo root:  python tools/sounds/gen_sounds.py SOURCE_DIR
SOURCE_DIR holds the unpacked packs: kenney_scifi/, kenney_interface/, rubberduck50/ and enkle/. Needs ffmpeg.
Output is mono (Minecraft only positions mono sounds) and levelled, in assets/stark_fusion/sounds/.
"""
import os
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "stark_fusion", "sounds")
K, I, R, E = "kenney_scifi/", "kenney_interface/", "rubberduck50/", "enkle/"

# name: (seconds, loops, [(source, start delay in s, volume, pitch)])
SOUNDS = {
    "reactor/start": (1.5, False, [(K + "forceField_003", 0.3, 0.9, 0.7), (K + "spaceEngineLow_001", 0, 0.7, 1.2)]),
    "reactor/loop": (4.0, True, [(K + "spaceEngineLow_000", 0, 1.0, 1.0)]),
    "reactor/stop": (1.4, False, [(E + "machine_off", 0, 1.0, 1.3)]),
    "machine/fabricator_loop": (3.0, True, [(R + "loop_machine_01", 0, 1.0, 1.0)]),
    "machine/done": (0.8, False, [(K + "impactMetal_004", 0, 0.6, 1.2), (I + "confirmation_002", 0.2, 0.9, 1.0)]),
    "suit/attach": (0.4, False, [(K + "impactMetal_002", 0, 1.0, 1.25)]),
    "suit/helmet_open": (0.5, False, [(K + "doorOpen_001", 0, 1.0, 1.3)]),
    "suit/helmet_close": (0.5, False, [(K + "doorClose_001", 0, 1.0, 1.3), (K + "impactMetal_004", 0.25, 0.5, 1.4)]),
    "suit/case_unfold": (2.0, False, [(K + "doorOpen_000", 0, 0.8, 1.2)] + [
        (K + "impactMetal_00%d" % (n % 5), 0.25 + 0.22 * n, 0.7, 1.1 + 0.05 * n) for n in range(7)]),
    "flight/start": (0.9, False, [(K + "lowFrequency_explosion_001", 0, 0.7, 1.3), (K + "thrusterFire_002", 0, 0.8, 1.1)]),
    "flight/loop": (4.0, True, [(K + "thrusterFire_000", 0, 1.0, 1.0)]),
    "flight/land": (0.9, False, [(K + "lowFrequency_explosion_001", 0, 1.0, 1.0), (K + "impactMetal_003", 0, 0.7, 0.8)]),
    "weapon/repulsor": (0.7, False, [(K + "laserLarge_002", 0, 1.0, 0.9), (K + "forceField_001", 0, 0.4, 1.4)]),
    "weapon/unibeam_charge": (1.2, False, [(K + "forceField_004", 0, 0.8, 0.8), (E + "energy_loop", 0, 0.8, 1.3)]),
    "weapon/unibeam": (1.3, False, [(K + "laserLarge_004", 0, 0.9, 0.6), (K + "lowFrequency_explosion_000", 0, 0.8, 1.2)]),
    "weapon/laser_loop": (2.0, True, [(E + "energy_loop", 0, 1.0, 1.5)]),
    "weapon/flamethrower_loop": (3.0, True, [(K + "thrusterFire_004", 0, 1.0, 0.8)]),
    "weapon/missile": (1.2, False, [(R + "rocket_01", 0, 1.0, 1.2)]),
    "jarvis/notice": (0.4, False, [(I + "confirmation_001", 0, 1.0, 1.0)]),
    "jarvis/warning": (0.7, False, [(R + "beep_03", 0, 1.0, 1.0), (R + "beep_03", 0.3, 1.0, 1.0)]),
    "jarvis/critical": (1.7, True, [(E + "alarm", 0, 0.8, 0.9)]),
    "machine/accelerator_loop": (4.0, True, [(K + "engineCircular_001", 0, 1.0, 1.0)]),
    "reactor/unstable_loop": (3.0, True, [(E + "alarm", 0, 0.7, 0.6), (E + "buzz", 0.4, 0.6, 0.7), (E + "buzz", 1.7, 0.6, 0.8)]),
    "reactor/overload": (3.0, False, [(K + "lowFrequency_explosion_000", 0, 1.0, 0.7), (K + "explosionCrunch_004", 0.1, 0.8, 0.8),
                                      (E + "machine_off", 0.8, 0.8, 0.9)]),
    "suit/part_arrive": (0.8, False, [(K + "thrusterFire_003", 0, 0.7, 1.5), (K + "impactMetal_001", 0.45, 0.8, 1.2)]),
    "veronica/land": (2.2, False, [(K + "explosionCrunch_003", 0, 1.0, 0.7), (K + "lowFrequency_explosion_000", 0, 1.0, 0.9)]),
    "hulkbuster/step": (0.7, False, [(K + "impactMetal_003", 0, 0.9, 0.6), (K + "lowFrequency_explosion_001", 0, 0.7, 1.2)]),
    "nano/form": (1.0, False, [(I + "scroll_003", 0, 0.9, 1.0), (K + "forceField_002", 0, 0.5, 1.5)]),
    "nano/weapon": (0.35, False, [(I + "glass_004", 0, 0.7, 1.3), (I + "switch_003", 0, 0.8, 1.2)]),
    "vision/transfer": (3.0, False, [(E + "energy_loop", 0, 0.8, 0.7), (R + "teleport_02", 1.1, 0.8, 0.8)]),
    "vision/density": (0.8, False, [(K + "forceField_000", 0, 1.0, 0.7)]),
}
LOOP_FADE = 0.4


def source_path(root, name):
    return os.path.join(root, *(name + ".ogg").split("/"))


def build(root, name):
    seconds, loops, parts = SOUNDS[name]
    raw = seconds + (LOOP_FADE if loops else 0)
    cmd, graph = ["ffmpeg", "-v", "error", "-y"], []
    for n, (src, delay, volume, pitch) in enumerate(parts):
        cmd += ["-i", source_path(root, src)]
        graph.append(f"[{n}]aformat=channel_layouts=mono,aresample=44100,asetrate={int(44100 * pitch)},aresample=44100,"
                     f"volume={volume},adelay={int(delay * 1000)},apad,atrim=0:{raw}[p{n}]")
    graph.append("".join(f"[p{n}]" for n in range(len(parts))) + f"amix=inputs={len(parts)}:normalize=0:duration=longest[m]")
    if loops:  # the tail fades into the head, so the end meets the start without a click
        graph.append(f"[m]asplit=3[a][b][c];[a]atrim={seconds}:{raw},asetpts=N/SR/TB[tail];"
                     f"[b]atrim=0:{LOOP_FADE}[head];[c]atrim={LOOP_FADE}:{seconds},asetpts=N/SR/TB[mid];"
                     f"[tail]afade=t=out:d={LOOP_FADE}:curve=qsin[t2];[head]afade=t=in:d={LOOP_FADE}:curve=qsin[h2];"
                     f"[t2][h2]amix=inputs=2:normalize=0[join];[join][mid]concat=n=2:v=0:a=1[o]")
    else:
        fade = min(0.25, seconds / 3)
        graph.append(f"[m]afade=t=out:st={seconds - fade}:d={fade}[o]")
    probe = subprocess.run(cmd + ["-filter_complex", ";".join(graph).replace("[o]", "[o1]") + ";[o1]volumedetect[o]",
                                  "-map", "[o]", "-f", "null", "-", "-v", "info"], capture_output=True, text=True)
    peak = float(re.search(r"max_volume: (-?[\d.]+) dB", probe.stderr).group(1))
    out = os.path.join(OUT, *(name + ".ogg").split("/"))
    os.makedirs(os.path.dirname(out), exist_ok=True)
    subprocess.run(cmd + ["-filter_complex", ";".join(graph).replace("[o]", "[o1]") + f";[o1]volume={-2 - peak}dB[o]",
                          "-map", "[o]", "-ac", "1", "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1",
                          "-fflags", "+bitexact", "-flags:a", "+bitexact", out], check=True)
    return name, os.path.getsize(out)


def main():
    root = sys.argv[1]
    missing = sorted({p[0] for s in SOUNDS.values() for p in s[2] if not os.path.exists(source_path(root, p[0]))})
    if missing:
        raise SystemExit("missing sources: " + ", ".join(missing))
    with ThreadPoolExecutor(4) as pool:
        sizes = list(pool.map(lambda n: build(root, n), SOUNDS))
    print(len(sizes), "sounds,", sum(s for _, s in sizes) // 1024, "KiB")


if __name__ == "__main__":
    main()
