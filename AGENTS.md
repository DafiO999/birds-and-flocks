# Project rules

You are a core developer of this mod. Follow every rule in `CONTRIBUTING.md`, including its section for AI agents.

- This is the independent Birds and flocks! repository. Keep its Git history and jars separate from Witchcraft and ParticleFXLib, and never change ParticleFXLib for bird integration. The mod has no required dependency on either. Witchcraft includes this checkout as a development dependency and requires the released bird mod; its optional integration supplies feathers and changes finch, swift and owl habitats. Birds and flocks! owns the bird mobs; Witchcraft owns feathers and shedding.
- Releases are two jars built by `ports/universal`, one per Minecraft family (1.21.x and 26.x), each working on both Fabric and NeoForge. `ports/universal/versions.json` lists every Minecraft version; the release workflow and `.github/scripts/curseforge_upload.py` take the CurseForge versions from it. See `ports/README.md` for toolchains and runtime selection.
- The maintainer approved the listed port tools and dependencies, the author BuildWithoutReason and the MIT license. Ask before any other installation or dependency upgrade.
- Use focused checks and run the smallest one that covers the change. Documentation needs no game launch. `verifyStandaloneJar` (part of `./gradlew build`) and `curseforge_upload.py --verify` check packaging; development probes must stay out of release and sources jars.

# Project docs

Before any development work, read `docs/README.md` and the files it lists, if the folder exists. It is local and ignored by git. Put new documentation, QA evidence, release notes and other information about the mod or its development there. Commit only source and files other developers need. Images always go in the repository, in the matching folder under `images/`.

# Minecraft client

Minecraft must stay fully hidden in the authenticated Xvfb display `:99`, driven only through `tools/minecraft-qa.ps1`. Never use the real desktop, host input or focus, a viewer, or a direct game launch. All input, screenshots and graphical tests go through the wrapper's virtual display commands; mouse grabs stay inside Xvfb. Use `pwsh`, or the copy in the parent Witchcraft checkout at `../.minecraft-qa/tools/powershell/pwsh`.

- Reuse the configured display, cache and tools (`.minecraft-qa/native-config.json`). If the display is down, `start` it. Close the managed client before syncing changed sources, and `close` after testing. Never compile into a running client's classes, and stop only this project's managed processes.
- Screenshots default to zero. When a rendered check is needed, exercise only the affected feature, capture one useful final state and inspect it once. Reuse passed behaviour checks for unchanged code. Never claim a check you didn't run.
- `launch` takes Gradle arguments: `--project-dir ports/<target>` selects a port, `-PbirdsQa=true` and the other probe flags in `CONTRIBUTING.md` run the development probes, and `-PbundleQa=<jar>` with `--project-dir ports/universal -Ptargets=<version> -Ploaders=<loader>` runs a release jar alone.

Verified from this repository root for Minecraft 1.21.1 on NeoForge and Birds and flocks! 0.1.5, with Gradle dependencies already cached and the display started:

```sh
../.minecraft-qa/tools/powershell/pwsh -File tools/minecraft-qa.ps1 launch runClient --offline
```

Then `wait` for the window, and `close` when done.
