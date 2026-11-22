# CurseForge release materials

- **Project:** [Birds and Flocks!](https://www.curseforge.com/minecraft/mc-mods/birds-and-flocks) (1784954)
- **Author:** BuildWithoutReason
- **License:** MIT
- **Release:** 0.1.4 — Modded biome spawning
- **Game:** Minecraft 1.21.1 through 1.21.11 and the five stable releases from 26.1 through 26.3
- **Loaders:** Fabric and NeoForge
- **Java:** 21 for 1.21.x and 25 for 26.x
- **Environment:** client and server; Fabric builds require Fabric API

Use `summary.txt` and `description.md` for the project page. The upload folder
has a short changelog and four gameplay JARs. Upload each JAR as a **Release**
file and select the loader and all its listed Minecraft versions.

| Minecraft | Loader | Upload JAR | Required mod relation |
| --- | --- | --- | --- |
| 1.21.1–1.21.11 | NeoForge | `birdsandflocks-neoforge-1.21.x-0.1.4.jar` | None |
| 1.21.1–1.21.11 | Fabric | `birdsandflocks-fabric-1.21.x-0.1.4.jar` | Fabric API |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3 | NeoForge | `birdsandflocks-neoforge-26.x-0.1.4.jar` | None |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3 | Fabric | `birdsandflocks-fabric-26.x-0.1.4.jar` | Fabric API |

## Future releases

`targets.json` lists the exact Minecraft versions to select on CurseForge.
After the `releaseBundles` Gradle task completes, run the packager with the
Python already used by the QA wrapper:

```sh
python3 tools/package-curseforge.py --build-root /path/to/isolated/qa/mirror
```

The build root defaults to the checkout. The packager checks the declared
Minecraft versions and their compiled implementations before copying the JARs
and changelog into `files/birdsandflocks-<version>-multiversion-upload/`.

The gallery includes the three new species and the ten-swift flock against a
clear sky. See `gallery/README.md` for captions and `../ports/README.md` for
port build instructions.

`birdsandflocks-512.png` is the approved icon resized to 512×512 for upload.
The original 1024×1024 image remains at `src/main/resources/birdsandflocks.png`
and is registered as the logo inside the mod JAR.

Regenerate the upload image from the repository root using the existing
ImageMagick installation:

```bash
magick src/main/resources/birdsandflocks.png -filter Lanczos -resize 512x512 -strip -define png:color-type=2 curseforge/birdsandflocks-512.png
```

The standalone NeoForge 1.21.1 build also produces `build/libs/birdsandflocks-0.1.4.jar`.
