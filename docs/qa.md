# Isolated QA

Use the existing authenticated Xvfb `:99`, tools, cache and source mirror. No
tool installation or dependency upgrade is needed for the validated nested
checkout. Never use the real desktop or launch Minecraft directly.

When this repository is beside `particlefxlib` inside the Witchcraft checkout,
run the parent's wrapper. `--project-dir` selects this independent Gradle build;
it does not include this project in Witchcraft or load either original mod.

```powershell
# Run from the parent Witchcraft directory.
./tools/minecraft-qa.ps1 launch -ArgumentList @('runClient','--project-dir','birds-and-flocks','-PbirdsQa=true','-PbirdsFlockQa=true','-PqaCapture=none','verifyStandaloneJar','sourcesJar','--offline')
./tools/minecraft-qa.ps1 logs -ArgumentList 8
./tools/minecraft-qa.ps1 close
```

The wrapper syncs sources and launches from the isolated mirror using the
configured cache; builds never touch the classes of a running client. Close
before syncing changes. Keep logs and disposable worlds out of Git.

The bootstrap asserts that Witchcraft, ParticleFXLib and TerraBlender are absent,
then checks the standalone entity/item namespaces, renderers, skins, item models
and translations. The flock probe exercises native habitat packs, actual spawn
eggs, same-species cohesion at altitude, separation/reunion, leader replacement,
bounded counts and client tracking. `-PbirdsMotionQa=true` also samples wingbeats,
glides, wing-tip folding, tucked feet and banking at normal 20 TPS; ordinary
flock checks use an accelerated server tick rate. Screenshots default to none.

In a separately cloned checkout, the included `tools/minecraft-qa.ps1` and
`tools/minecraft-qa/driver.py` provide the same isolated workflow. Reuse a
configured environment; ask before installing or upgrading anything. Do not
take over another project's display or run concurrent clients on `:99`.

`verifyStandaloneJar` is part of `check`. Development fixtures live in `src/qa`
and are excluded from both release and sources JARs, even when QA is enabled.

## Extraction validation: 2026-11-05

The isolated native client and integrated server loaded `birdsandflocks` with
Witchcraft, ParticleFXLib and TerraBlender absent. Its own registry IDs, names,
renderers, 64px skins, feather textures and item models resolved correctly.
Native spawning produced four-bird packs for all species; three actual eggs
created flocks of 5, 6 and 5. The 1,751-tick normal-speed probe passed powered
flight, gliding, banking, sky cohesion, reunion, leader replacement, bounded
counts and client tracking. No screenshots were captured.

The production packaging check passed for the release and sources artifacts;
neither contains development probes or original-mod classes. All ten copied
production classes matched the Witchcraft originals after namespace renaming,
and all six texture files were byte-identical. Witchcraft's original bird source
hashes and build/settings files were unchanged. `source-snapshot.json` records
the original hashes. Local evidence is kept outside Git in
`.minecraft-qa/standalone-client.log` and `.minecraft-qa/standalone-build.log`.
The managed client is closed. No unrelated suite or separate dedicated-server
session was run.
