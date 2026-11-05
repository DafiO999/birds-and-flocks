# CurseForge release materials

- **Project:** Birds and flocks!
- **Author:** BuildWithoutReason
- **License:** MIT
- **Release:** 0.1.0
- **Game:** Minecraft 1.21.1 and 26.1.2
- **Loaders:** Fabric and NeoForge, with a separate JAR for each target
- **Java:** 21 for 1.21.1; 25 for 26.1.2
- **Environment:** client and server; Fabric builds require Fabric API

Use `summary.txt` as the project summary. It matches the one-sentence JAR
description in `gradle.properties`. Paste `description.md` into the project page
and `changelog.md` into the release notes. The upload JAR and SHA-256 checksum
are prepared in `files/`; `release-manifest.json` records every target,
dependency, artifact and checksum. Filenames include loader and Minecraft
version. The older unqualified `birdsandflocks-0.1.0.jar` is retained as an alias
for NeoForge 1.21.1; use the named target files for new uploads.

The `gallery/` folder contains three native in-game screenshots and captions.
They show the six models, live same-species flock flight and live ground life.
The model comparison is posed; the other two scenes use active bird AI in a
disposable normal world. They were captured on NeoForge 1.21.1; the models and
skins are shared by the ports. See `../docs/qa.md` for the capture command and
`../ports/README.md` for port build instructions.

`birdsandflocks-512.png` is the approved icon resized to 512×512 for upload.
The original 1024×1024 image remains at `src/main/resources/birdsandflocks.png`
and is registered as the logo inside the mod JAR.

Regenerate the upload image from the repository root using the existing
ImageMagick installation:

```bash
magick src/main/resources/birdsandflocks.png -filter Lanczos -resize 512x512 -strip -define png:color-type=2 curseforge/birdsandflocks-512.png
```

The release JAR also remains available at `build/libs/birdsandflocks-0.1.0.jar`.
Materials are prepared locally for upload; no project or file is published by
the preparation process.
