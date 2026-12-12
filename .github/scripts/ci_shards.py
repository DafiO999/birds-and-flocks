#!/usr/bin/env python3
"""Splits the Minecraft versions in ports/universal/versions.json into CI build jobs of about equal length.

Each job builds its versions on both loaders. The weights are seconds a version took on a GitHub runner, both loaders
together: a 1.21.x version spends most of them setting up Minecraft for Fabric (remapped) and NeoForge, a 26.x version
about half as long. Prints the jobs as JSON, for a GitHub Actions matrix.
"""

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import curseforge_upload as cf  # noqa: E402

JOBS = 5
SECONDS = {"1.21.x": 85, "26.x": 45}


def shards(root, jobs=JOBS):
    """Assigns every version to one of `jobs` jobs, longest first to the shortest job, each job's versions oldest first."""
    order = []
    weight = {}
    for family in cf.release_families(root):
        for minecraft in family.minecraft:
            order.append(minecraft)
            weight[minecraft] = SECONDS[family.name]
    jobs = min(jobs, len(order))
    bins = [[] for _ in range(jobs)]
    load = [0] * jobs
    for minecraft in sorted(order, key=lambda v: -weight[v]):
        shortest = load.index(min(load))
        bins[shortest].append(minecraft)
        load[shortest] += weight[minecraft]
    return [{"name": ", ".join(games), "targets": ",".join(games), "seconds": seconds}
            for games, seconds in ((sorted(b, key=order.index), s) for b, s in zip(bins, load))]


if __name__ == "__main__":
    print(json.dumps(shards(Path(sys.argv[1] if len(sys.argv) > 1 else "."))))
