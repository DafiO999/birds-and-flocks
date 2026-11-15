# CurseForge release materials

- **Project:** [Birds and Flocks!](https://www.curseforge.com/minecraft/mc-mods/birds-and-flocks) (1784954)
- **Author:** BuildWithoutReason
- **License:** MIT
- **Release:** 0.1.2 — Herons, Hoopoes and Puffins
- **Game:** Minecraft 1.21.1 and 26.1.2
- **Loaders:** Fabric and NeoForge, with a separate JAR for each target
- **Java:** 21 for 1.21.1; 25 for 26.1.2
- **Environment:** client and server; Fabric builds require Fabric API

Use `summary.txt` and `description.md` for the project page. The release ZIP
contains the 0.1.2 section of `changelog.md`, ready to paste for each file.
Upload these four gameplay JARs individually as **Release** files and select
the corresponding game version and loader:

| Minecraft | Loader | Upload JAR | Required mod relation |
| --- | --- | --- | --- |
| 1.21.1 | NeoForge | `birdsandflocks-neoforge-1.21.1-0.1.2.jar` | None |
| 1.21.1 | Fabric | `birdsandflocks-fabric-1.21.1-0.1.2.jar` | Fabric API |
| 26.1.2 | NeoForge | `birdsandflocks-neoforge-26.1.2-0.1.2.jar` | None |
| 26.1.2 | Fabric | `birdsandflocks-fabric-26.1.2-0.1.2.jar` | Fabric API |

The ZIP is for transferring the package. It contains separate `files/` and
`sources/` folders; upload the gameplay JARs from `files/`. The manifest
records targets, dependencies and checksums. Previous release ZIPs are kept.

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

The original NeoForge build also produces `build/libs/birdsandflocks-0.1.2.jar`.
The release package is prepared locally. Nothing is published automatically.
