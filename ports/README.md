# Loader and Minecraft ports

All targets use mod ID `birdsandflocks`, version `0.1.6`, author
**BuildWithoutReason**, the **MIT** license and the same approved icon.

## Multi-version release build

`ports/universal` compiles each listed game and loader against its pinned API.
The packaging task builds one JAR per Minecraft family containing both
loaders. It carries both `fabric.mod.json` and `META-INF/neoforge.mods.toml`
and places each loader's build of each version in its own package
(`dev.birdsandflocks.variant.<loader>.mc<version>`). At startup the loader's
own bootstrap selects its implementation, and Fabric selects the spawn
placement mixin for that version. NeoForge 1.21.1 keeps the public bird class
names used by Witchcraft. Every implementation keeps the `birdsandflocks`
registry IDs and save keys. The `versions.json` file in this build lists the
toolchain and loader pins for the 17 Minecraft versions.

Build both jars and check them from the repository root:

```sh
ports/universal/gradlew -p ports/universal releaseBundles
```

```sh
.github/scripts/curseforge_upload.py --verify
```

The universal build uses its own Gradle 9.9.1 wrapper and Loom 1.19.7. Outputs
are under `ports/universal/build/release/`. The check opens both jars and
confirms every compiled implementation and the loader metadata; CI runs it on
every build and publishes the jars for `v*` tags. `bundle121` and `bundle26`
build one family (pass that family's versions in `-Ptargets`), and
`-Ptargets=1.21.11,26.3` and `-Ploaders=fabric` can limit a build while
iterating.

CI splits the versions into five jobs with `.github/scripts/ci_shards.py`. Each
job runs `stageVariants -Ptargets=<its versions>`, which collects its
per-version jars, and the bootstraps where it builds a family's oldest version,
into `ports/universal/build/variants/`. The last job merges those folders and
runs `releaseBundles -Pprebuilt=build/variants`, which packs the same jars as a
single full build without setting up Minecraft.

26.4 builds from the 26.1.2 sources with `prepare_sources.py` adjustments:
`Math.clamp` replaces the removed `Mth.clamp`, `checkFallDamage` has no
distance argument, spawn eggs use `Item.Properties.spawns`, and entity
renderers go into the game's client renderer registry (NeoForge through
`DependentDeferredRegister.createEntityRenderers`). NeoForge spawn entries in
the 26.x JAR carry both `minCount`/`maxCount` and 26.4's `count` provider.
Loom 1.19.7 is the first
version used here that can set up 26.4.

If Maven Central returns 404 for an artifact that exists (seen over IPv4 for
ASM 9.9.1 and some Jackson/Gson parent POMs), build once online: buildSrc reads
ASM from Fabric's Maven first. For other missing POMs, a temporary Gradle init
script in the isolated Gradle home can add `https://maven.neoforged.net/releases`
as a mirror; remove it after the build.

## Standalone development builds

| Minecraft | Loader | Java | Build directory | Runtime dependencies |
| --- | --- | --- | --- | --- |
| 1.21.1 | NeoForge 21.1.256+ | 21 | Repository root | NeoForge |
| 1.21.1 | Fabric Loader 0.20.1+ | 21 | `ports/fabric-1.21.1` | Fabric API |
| 26.1.2 | NeoForge 26.1.2.126+ | 25 | `ports/neoforge-26.1.2` | NeoForge |
| 26.1.2 | Fabric Loader 0.20.1+ | 25 | `ports/fabric-26.1.2` | Fabric API |

Fabric API is pinned for development to `0.116.17+1.21.1` and
`0.155.3+26.1.2`. Install the Fabric API file matching your Minecraft version.
Choose the mod JAR matching both your game version and loader, on the client
and server.

## Source layout

The root remains the original NeoForge 1.21.1 project. The Fabric 1.21.1 build
copies the root's shared bird/model Java files into its generated source folder,
replacing only registration and loader entrypoints. Its spawn-placement invoker
registers the same canopy-aware predicate through vanilla's private registry.

The two 26.1.2 builds share `common-26.1.2` for AI, entity persistence, models and
render-state extraction. Loader registration stays in each target. Preserve the
same species IDs, flock schedule and behavior when changing either version.
`ValueInput`/`ValueOutput` retain the existing saved activity keys. The modern
renderer extracts animation values into a state without retaining the entity.

All builds share the root's skins, language, habitat tags, empty loot tables,
license and icon. Modern resources add per-species colored 16px egg icons and
item definitions; regenerate them from the repository root with
`node tools/port-resources.mjs`. NeoForge 26.1.2 converts spawn entries into the
new weighted-list format during resource preparation. Fabric habitat injection
uses the same biome tags and weights through Fabric API.

## Standalone port builds and probes

The standalone ports use the root Gradle 9.4.0 wrapper. Use JDK 25 for the
build process, with a JDK 21 toolchain also available for 1.21.1. From the
repository root, select one target with `-p`:

```sh
./gradlew -p ports/fabric-1.21.1 build
./gradlew -p ports/neoforge-26.1.2 build
./gradlew -p ports/fabric-26.1.2 build
```

`verifyPortJar` is part of each port's `check`: it checks target metadata,
author/license, the exact selected icon, all twelve species' assets and the absence of
QA, feathers, bundled dependencies and original-mod classes. Use the remapped
release JAR for Fabric 1.21.1; 26.1.2 is unobfuscated and uses its ordinary JAR.

The opt-in in-game probe uses a disposable flat world and no screenshots:

```sh
./gradlew -p ports/fabric-1.21.1 runClient -PportQa=true
```

Core developers run the same tasks through `tools/minecraft-qa.ps1`, which keeps
the game on a private display (see `AGENTS.md`).

Fabric loads a separate development-only QA JAR. NeoForge includes its probe
only when requested and excludes it from release and sources archives.
Native checks cover every species' real flock eggs, habitat registrations, initial ground
time, sky flight, landing, walking, pecking, save/load, flock alarms and return
to cruising height. The flightless Glacier Penguin instead passes by resting,
walking, pecking and relocating together on foot after expiry or an alarm.

Porting references: [Fabric 26.1](https://fabricmc.net/2026/03/14/261.html) and
[NeoForge 26.1](https://neoforged.net/news/26.1release/).

## Optional Witchcraft integration: 0.1.1

All targets retain standalone habitats without Witchcraft. When that mod is
present, finches use only its Gilded Grove, swifts only Sorblands, and owls have
no natural habitat. NeoForge uses conditioned biome modifiers; Fabric chooses
the same integration habitat tags. No Witchcraft classes are linked or bundled,
and this mod never adds feather items. Witchcraft's own listener supplies them.
Actual paired-mod validation targets NeoForge 1.21.1, Witchcraft's current target.
