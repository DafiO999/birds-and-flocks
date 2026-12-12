# Isolated QA

Use the existing authenticated Xvfb `:99`, tools, cache and source mirror. No
tool installation or dependency upgrade is needed for the validated nested
checkout. Never use the real desktop or launch Minecraft directly.

When this repository is beside `particlefxlib` inside the Witchcraft checkout,
run the parent's wrapper. `--project-dir` selects this independent Gradle build;
this standalone launch uses its own settings and loads neither original mod.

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
then checks all twelve species' entity/egg namespaces, renderers, skins, flat pixel
eyes, egg models and translations, and verifies that feather items are absent.
The flock, sky and flight-motion probes cover the flying species (the
flightless penguin is covered by the spawn, asset and port lifecycle probes).
The flock probe exercises native habitat packs, actual spawn
eggs, same-species cohesion at altitude, separation/reunion, leader replacement,
bounded counts and client tracking. `-PbirdsMotionQa=true` also samples wingbeats,
glides, wing-tip folding, tucked feet and banking at normal 20 TPS; ordinary
flock checks use an accelerated server tick rate. Screenshots default to none.
Use `-PqaCapture=variants` to inspect one final posed gallery of the newest
models (currently the River Mallard, Glacier Penguin and Shore Gull); without the
flock flag the gallery runs directly after the bootstrap checks.
The gallery specimens are separate NoAI fixtures; the movement checks use live AI.

For a focused habitat/placement check, use `-PbirdsSpawnQa=true` instead of the
flock/motion flags. It checks all twelve configured habitats and native generation
of shared-leader packs on grass, podzol, moss, snow blocks, mud, sand, packed
ice, gravel, ice, stone and oak/jungle leaf canopies, plus excluded biomes and rejection of unsafe or covered positions.
It also checks shared biome and ground tags and waits for hoopoes to spawn in
a datapack biome with other animals filling the passive-mob cap.
This check requires no screenshot or full flight regression run.

For the ground/air lifecycle, use `-PbirdsGroundQa=true` instead. It exercises
real egg flocks for every flying species through initial ground time, takeoff,
cruising, landing, ground walking/pecking and return to high flight. It also
checks a pond, a flock-wide damage alarm, ground-phase save/load and leader
loss during a rest. The probe shortens activity timers through saved NBT to
exercise natural expiry; it does not teleport birds or inject movement.
Client checks cover folded ground wings and the peck pose. This is an
accelerated logic/pose probe and captures no screenshots.

In a separately cloned checkout, the included `tools/minecraft-qa.ps1` and
`tools/minecraft-qa/driver.py` provide the same isolated workflow. Reuse a
configured environment; ask before installing or upgrading anything. Do not
take over another project's display or run concurrent clients on `:99`.

`verifyStandaloneJar` is part of `check`. Development fixtures live in `src/qa`
and are excluded from both release and sources JARs, even when QA is enabled.

For an unmodified generated world, use `-PbirdsWorldQa=true`. It creates a
normal world (seed `2401105`), finds ten habitat biomes, then stays 2,800 ticks
at each one at 80 TPS. The probe counts birds that exist shortly after arrival
and birds that appear later from live spawning. It reports the results and
leaves the client parked beside the nearest bird for one optional `shot`.
It makes no assertions. Most sites near spawn were generated before the visit,
so their "after chunk generation" count is a lower bound.

## Normal-world spawning: 2026-12-07

NeoForge 1.21.1, standalone, `-PbirdsWorldQa=true`. Birds appeared naturally in all
ten visited habitats (generation + live counts):

| Site | Birds | Species |
| --- | --- | --- |
| Plains | 0 + 18 | Dove 18 |
| Forest | 0 + 2 | Swift 2 |
| Taiga | 12 + 8 | Owl 6, Raven 10, Parakeet 4 |
| Jungle | 1 + 0 | Parakeet 1 |
| Swamp | 0 + 14 | Owl 6, Mallard 6, Parakeet 2 |
| Desert | 0 + 6 | Hoopoe 1, Mallard 5 |
| Snowy plains | 15 + 18 | Penguin 16, Puffin 8, Dove 9 |
| River | 0 + 2 | Gull 2 |
| Beach | 0 + 8 | Gull 5, Mallard 3 |
| Stony shore | 4 + 1 | Swift 3, Gull 2 |

All twelve species except Grove Finch and Marsh Heron appeared in this one
sample. Forest and jungle produced few or no native birds. The forest, jungle,
river and stony-shore sites were next to spawn. Evidence:
`.minecraft-qa/world-spawn-client.log` and `.minecraft-qa/world-spawn.png`.

## Modded habitats and live spawning

The NeoForge 1.21.1 spawn probe passed all nine native generation checks.
It spawned six hoopoes in the datapack desert with the creature cap already
filled by other animals. The shared sand tag accepted the fixture's ground
block. The universal `compileJava` task passed for all 32 game/loader targets.
The 0.1.4 release packager verified all four family JARs, including the new
spawn implementation for every supported version and the absence of QA files.

## Minecraft 26.4 support: 2026-12-12

26.4 was added to the 26.x family with Fabric API `0.169.3+26.4`, NeoForge
`26.4.0.21-beta` and Loom 1.19.7 (1.19.4 cannot set up 26.4). `releaseBundles`
built all 34 game/loader targets and the packager verified both JARs. The
1.21.x JAR is byte-identical to the one tested on 2026-12-05, so the Loom
upgrade did not change it.

The 26.x JAR was staged alone with `-PbundleQa` in hidden Xvfb `:99` and
opened a disposable world:
| Target | Result |
| --- | --- |
| NeoForge 26.4 | Joined the world; summoned heron, penguin and gull; gave a mallard egg. Penguin and egg rendered. |
| Fabric 26.4 | Same commands. A still (NoAI) heron, penguin and gull all rendered. |
| NeoForge 26.3 | New world loaded without registry errors (the shared biome modifiers carry both spawn count formats). |

The first NeoForge 26.4 world run found registry errors: 26.4 reads a single
`count` provider in spawn entries. The family JAR now writes `count` beside
`minCount`/`maxCount` for every 26.x version; each release ignores the other's
keys. Logs: `.minecraft-qa/release-0.1.5-26.4-<loader>-<version>-world.log`;
screenshots `neoforge-26.4.png` and `fabric-26.4-still.png`. Natural spawning,
flock flight and the ground lifecycle were not run on 26.4, and Fabric 26.3
and the other 26.x versions were not relaunched.

## 0.1.5 release JARs on both loaders: 2026-12-05

`releaseBundles` built the two family JARs, and the packager verified the Fabric
and NeoForge metadata plus every loader/version implementation in each. Each JAR
was staged alone with `-PbundleQa` and launched in hidden Xvfb `:99`:

| JAR | Fabric | NeoForge |
| --- | --- | --- |
| `birdsandflocks-1.21.x-0.1.5.jar` | 1.21.11: loaded 0.1.5 | 1.21.1: loaded 0.1.5 |
| `birdsandflocks-26.x-0.1.5.jar` | 26.3: loaded 0.1.5 | 26.3: loaded 0.1.5 |

Every client reached the title screen and started its sound engine without
errors. These were load checks only; behavior probes for the new species passed
before packaging and were not repeated. Logs:
`.minecraft-qa/release-0.1.5-<loader>-<version>.log`.

## Heron, hoopoe and puffin: 2026-11-11

NeoForge 1.21.1, hidden Xvfb `:99`, standalone (no Witchcraft):

- Bootstrap: `STANDALONE QA PASS: 9 species` (IDs, names, renderers, skins,
  flat eyes, eggs; no feathers). `verifyStandaloneJar` passed in the same run.
- `-PbirdsSpawnQa=true`: all nine habitats passed, including Marsh Heron on mud
  in swamp, Dune Hoopoe on sand in desert and Frost Puffin on packed ice in
  snowy plains. The excluded-biome check now uses mushroom fields in place of
  desert, which is a hoopoe habitat.
- `-PqaCapture=variants`: one posed gallery screenshot of the three new models,
  inspected once; silhouettes and skins render as designed.
- Ports: `build` (compile plus `verifyPortJar`) passed for Fabric 1.21.1,
  NeoForge 26.1.2 and Fabric 26.1.2.

Not run: the flock, motion and ground/air lifecycle probes and the native port
probes for the new species, so their flight, landing and pecking animation has
not been observed in game. The paired Witchcraft build was not run either.

For the 0.1.2 release, `verifyStandaloneJar` and `verifyPortJar` passed for
all four targets, with separate sources JARs. The NeoForge 26.1.2 resource
task now tracks the metadata values it expands, so version bumps refresh the
TOML inside the JAR. No new game session was needed for the release packaging.
Build logs: `.minecraft-qa/release-0.1.2/`.

## Optional Witchcraft integration: 0.1.1 (2026-11-05)

The NeoForge 1.21.1 standalone client/integrated server passed the six-species
registry/asset check and focused biome probe with Witchcraft absent. All six
original habitats produced native four-bird packs on the expected supports;
feathers were absent, and placement/exclusion assertions passed. No screenshot
was needed. Release/sources archives and `verifyStandaloneJar` passed, including
new checks for the independent mod ID/version, conditional vanilla habitats and
optional Witchcraft biome tags. Evidence:
`.minecraft-qa/witchcraft-integration-standalone-client.log`.

The parent Witchcraft integration fixture separately passed all six real external
egg flocks/renderers, exclusive finch/swift habitats, absence of owl natural
spawns across the biome registry, and all six Witchcraft feather drops, cadence,
loot gamerule and dead-bird guards. It inspected one final gallery of six matching
feathers. Witchcraft owns all feather code/assets; the standalone mod has no
Witchcraft class dependency. See the parent `docs/birds.md` for evidence.

Release/sources builds and `verifyPortJar` also passed for Fabric 1.21.1,
NeoForge 26.1.2 and Fabric 26.1.2. These verify 0.1.1 metadata, integration tags,
all six species' assets, selected icon/license and absence of QA, feathers or
original-mod classes in the release. No additional port clients were launched.

The managed client is closed. Existing flight/ground lifecycle results are reused
because those implementations are unchanged. No dedicated-server run or extended
random-drop waiting session was used. Paired-mod runtime testing targets NeoForge
1.21.1; Witchcraft is not available for the other target/loader combinations.

## Fabric and 26.1.2 ports: 2026-11-05

All three new ports passed native client/integrated-server probes under the
existing authenticated Xvfb `:99`, without screenshots:

| Target | Complete cycle ticks | Egg pack sizes (Finch, Swift, Owl, Parakeet, Dove, Raven) |
| --- | --- | --- |
| Fabric 1.21.1 | 2,036 | 6, 5, 6, 4, 6, 5 |
| NeoForge 26.1.2 | 2,104 | 5, 6, 5, 5, 4, 4 |
| Fabric 26.1.2 | 1,960 | 6, 6, 5, 5, 5, 4 |

Each target verified all six entity renderers, translated eggs and item models,
habitat entries with 4–6-member packs, initial resting, sky ascent, native
landing/ground navigation, walking, pecking, full entity save/load while resting,
a flock-wide alarm from a hurt finch follower, return to cruising altitude,
cohesion, client tracking and finite animation poses. The 18 cases used 92 live
birds. Timers were shortened through saved entity data and the integrated server
ran at 80 TPS; this is a logic/pose check, not real-time animation pacing.

The three release/sources builds and `verifyPortJar` passed. The original
NeoForge 1.21.1 packaging check also passed under Gradle 9.4.0 with its Java 21
toolchain. Fabric 1.21.1's release spawn invoker was inspected after remapping:
its target and method use intermediary names. Release and sources archives were
checked for QA exclusion, exact icon bytes, MIT license and correct loader/game
metadata. Previous original-version behavior checks were reused. No separate
dedicated-server run or unrelated suite was performed.

Evidence: `.minecraft-qa/ports/fabric-1.21.1-client.log`,
`.minecraft-qa/ports/neoforge-26.1.2-client.log` and
`.minecraft-qa/ports/fabric-26.1.2-client.log`. Fabric 1.21.1 logs vanilla custom
entity data-fixer diagnostics; its full save/load checks pass. The Fabric 26.1.2
development token also produces harmless Realms authorization diagnostics.
The managed clients are closed.

The standalone repository's controller now supports a private
`.minecraft-qa/native-config.json` selecting the validated infrastructure base,
source mirror, tools root and Java homes. This environment reuses the parent's
Xvfb/authentication/cache, runs this repository's Gradle 9.4.0 wrapper and selects
local JDK 25 or the existing JDK 21 toolchain. It changes no global environment
or parent project code. Use `tools/minecraft-qa.ps1` from this repository for the
ports, with `--project-dir ports/<target>` and `-PportQa=true`; see
`ports/README.md`. The older parent-wrapper examples below cover the original
NeoForge 1.21.1 build.

## CurseForge release preparation: 2026-11-05

The native standalone client loaded the MIT release metadata and all six bird
assets. The packaging check passed with author `BuildWithoutReason`, MIT text
inside `LICENSE`, matching JAR/CurseForge summaries, the approved icon, all six
species and no bundled original mods or development probes. Release and sources
JARs are prepared under `curseforge/files/`, together with SHA-256 checksums.
The release bundle includes the icon, summary, page description, changelog,
gallery captions and three 1280×720 native screenshots.

The gallery uses a disposable normal world, seed `2401105`, and a prepared grass
clearing. The species lineup is posed. The flight and ground views use live
AI; the capture asserts airborne/resting states and client tracking. The initial
flight and ground views needed framing/observer corrections, so only those two
were recaptured. All three final images were inspected. No gameplay code changed
for this release-preparation task, and the previously passed ground/flight/spawn
logic checks were reused. No unrelated suite or separate dedicated server was
run. Evidence: `.minecraft-qa/release-gallery-client.log`.
The final photo client timed out during shutdown and was closed with the
wrapper's project-scoped TERM fallback after captures and packaging finished.
No unrelated process was stopped.

Capture through the existing parent wrapper with
`runClient --project-dir birds-and-flocks -PbirdsQa=true -PbirdsReleaseGallery=true
-PqaCapture=release --offline`. The probe exports the three `release-*.png` files
to the isolated client's `run/screenshots/` and exits. Select only `species`,
`flight` or `ground` with `qaCapture` when a particular view needs replacement.
Always close the managed client before syncing a change. Development capture
classes stay out of both release and sources JARs.

## Selected icon replacement: 2026-11-05

The user supplied the earlier two-flying-birds composition as the final icon.
It replaces the grass-block candidate byte-for-byte in
`src/main/resources/birdsandflocks.png`. The 512×512 CurseForge copy, release
and sources JARs, checksums, manifest and upload bundle are refreshed from it.
Packaging verification checks the JAR metadata and approved image; this asset
replacement requires no new Minecraft launch or gallery captures.

## Native mod icon candidate: 2026-11-05

`-PbirdsQa=true -PbirdsIconQa=true` exports one 1024×1024 PNG to the isolated
client's `run/screenshots/mod-icon.png` and closes the client. The capture uses
Minecraft's entity and block renderers, the production Finch/Swift models and
skins, and a native grass block under the standing Finch. The Swift uses a fixed
flying animation phase beside the block. All three share a single 3D scene and
camera, with a blue sky gradient, square sun and block clouds behind them.
It creates no extra in-world birds and changes no gameplay code. The final
export was inspected, copied to `src/main/resources/birdsandflocks.png` and
registered as the mod metadata logo. Evidence: `.minecraft-qa/icon-client.log`.
Release and sources packaging passed; the release check requires both the PNG
and its metadata registration. The capture utility stays out of both JARs.

## Ground/air lifecycle: 2026-11-05

All six real egg flocks passed a complete initial rest, sky ascent, shared
landing, ground rest and return to high flock flight in 2,047 server ticks.
Each flock walked and pecked, used ground navigation with gravity, stayed
healthy and landed on dry support with a pond beneath the approaching doves.
A hurt finch follower triggered flock takeoff; the other flocks took off on
activity expiry. The parakeets replaced a leader removed during their rest,
and saved ground activity restored correctly. Client samples confirmed folded
wings, visible pecking for every species and tracking after regrouping.

The server ran at 80 TPS and the probe shortened activity timers through NBT;
this verifies lifecycle logic and sampled poses rather than real-time animation
pacing. No screenshot or unrelated suite was needed. Standalone release and
sources packaging checks also passed. Evidence:
`.minecraft-qa/ground-client.log`. The normal client was restarted through the
wrapper afterward.

## Biome group placement: 2026-11-05

The focused native spawning probe and release/sources packaging checks passed.
It verified the six resolved habitat entries, requested pack sizes of 4–6,
shared leaders, and actual native generation of four birds per case: finches
on oak leaves, swifts on grass, owls on podzol, parakeets on jungle leaves,
doves on moss and ravens on snow blocks. Every pack used the selected species
and the top surface height. Desert/ocean/Nether/End entries were absent; stone,
water, lava, unsupported air, covered positions and underwater spawn space were
rejected. No screenshots or unrelated flight suite were needed.
Evidence: `.minecraft-qa/biome-spawns-client.log`. The normal client was
restarted through the wrapper afterward.

## Six species and feather removal: 2026-11-05

The standalone native probe and packaging checks passed with all six species.
Each natural-spawning case created a four-bird pack; six real eggs created
flocks of 5, 4, 6, 5, 4 and 6. All species passed independent registration,
names/textures/models, flat eyes, save/load identity, same-species grouping,
high flight, powered/gliding phases, articulated tips, banking and client
tracking. The displaced bird rejoined, and its flock replaced a removed leader.
The live run covered 1,695 server ticks at 20 TPS; final flock spreads were
approximately 9–11 blocks. Feather items were absent from the item registry,
and the release JAR check rejected any remaining feather assets.

One final gallery of the three new models was captured and inspected. Evidence:
`.minecraft-qa/variants-client.log` and `.minecraft-qa/screenshots/variants.png`.
The release and sources JARs were rebuilt. No unrelated suite or separate
dedicated-server session was run. The managed client is closed. Changes for
this task are confined to this standalone repository.

## Initial extraction validation: 2026-11-05

The isolated native client and integrated server loaded `birdsandflocks` with
Witchcraft, ParticleFXLib and TerraBlender absent. Its own registry IDs, names,
renderers, 64px skins, then-present feather textures and item models resolved
correctly. This record predates the six-species/no-feathers rework.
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

## Performance pass: 2026-11-15

Allocation and lookup optimizations and quicker walking animation in both
cores (see `docs/birds.md`, Performance notes). Root `compileJava` and
`verifyStandaloneJar` passed, and `build` with `verifyPortJar` passed for
Fabric 1.21.1, NeoForge 26.1.2 and Fabric 26.1.2. NeoForge 1.21.1, hidden Xvfb
`:99`, `-PbirdsQa=true -PbirdsFlockQa=true -PqaCapture=none`: bootstrap PASS
for 9 species, natural packs, egg counts, reunion in 80 ticks and server PASS
after 1661 ticks with `BIRD FLOCK QA PASS`.

The 0.1.3 release run passed the NeoForge 1.21.1 ground lifecycle probe for
all nine species in 4,922 server ticks, including walking, pecking, shared
landing and return to flight. The client confirmed visible pecks and tracked
returning flocks. The fixture exercises the damage alarm with a Creative
observer, so player proximity was outside the runtime check. No screenshots
were taken. Release and sources JAR checks cover all four targets. The three
ports were compiled and checked without starting their clients. Evidence is in
`.minecraft-qa/release-0.1.3/`.

## Multi-version 0.1.3 release

`releaseBundles` compiled all 32 Minecraft and loader combinations in the
isolated mirror. The package check confirmed all 16 Minecraft versions are
listed under both loaders and have their own compiled implementations. It
also checked archive integrity and excluded QA classes and feather assets.

The actual bundled JARs reached client resource loading in hidden Xvfb on
Fabric 1.21.11, Fabric 26.3, NeoForge 1.21.1 and NeoForge 26.3. NeoForge
1.21.1 also loaded a disposable world and spawned a Marsh Heron using the
bundled entity registration. These are representative runtime checks. The
other combinations were compiled and checked in the archive. Logs are in
`.minecraft-qa/compat-client-*.log` and `.minecraft-qa/compat-universal-*.log`.

## Mallard, penguin and gull: 2026-12-04

Hidden Xvfb `:99`, standalone (no Witchcraft):

- NeoForge 1.21.1 bootstrap: `STANDALONE QA PASS: 12 species`.
  `verifyStandaloneJar` passed in the first run.
- NeoForge 1.21.1 `-PbirdsSpawnQa=true`: all twelve habitats passed, including
  River Mallard on gravel in a river, Glacier Penguin on ice on a snowy beach and
  Shore Gull on stone on a stony shore. Stone is now a valid support, so the
  unsafe-support fixture uses cobblestone instead.
- Fabric 26.1.2 `-PportQa=true`: all twelve egg flocks passed in 2,072 ticks. The
  penguin passed by resting, walking, pecking and relocating together on foot;
  the mallard and gull completed full ground/air cycles.
- NeoForge 26.1.2 and Fabric 1.21.1 `compileJava` passed.
- `-PqaCapture=variants`: the first gallery showed an oversized mallard
  speculum and a fin-like penguin wing tip; after the fixes, one recapture
  showed the intended silhouettes.
- Not run this round: root flock, sky, ground and motion probes; the paired
  Witchcraft probe; the universal 32-target compile and release packaging.

## Larger penguin: 2026-12-05

The penguin model has 9 cubes; its hitbox is now 0.52 × 0.74. The NeoForge
1.21.1 bootstrap passed for 12 species, including the moved penguin eye texels.
One variants recapture confirmed the new size. The Fabric 26.1.2 port probe
passed all twelve egg flocks in 2,123 ticks. A five-penguin flock walked about
41 blocks, pecked and relocated together on foot.
