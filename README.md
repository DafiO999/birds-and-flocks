<h1 align="center">Birds and flocks!</h1>

<p align="center">
  Twelve colorful birds that live in flocks: they fly over the landscape around you, land together to walk, rest and peck, and take off again when something startles them.
</p>

<p align="center">
  <a href="https://github.com/DafiO999/birds-and-flocks/actions/workflows/build.yml"><img alt="Build" src="https://github.com/DafiO999/birds-and-flocks/actions/workflows/build.yml/badge.svg"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/birds-and-flocks"><img alt="CurseForge" src="https://img.shields.io/badge/CurseForge-download-F16436?logo=curseforge&logoColor=white"></a>
  <img alt="Minecraft 1.21.1 – 26.4" src="https://img.shields.io/badge/Minecraft-1.21.1%20%E2%80%93%2026.4-62B47A">
  <img alt="Fabric and NeoForge" src="https://img.shields.io/badge/loader-Fabric%20%7C%20NeoForge-E68C37">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-blue"></a>
</p>

<p align="center">
  <img src="images/screenshots/doves-over-river-valley.jpg" alt="A flock of white doves flying over a river valley, with cherry trees on the hills" width="100%">
</p>

Each bird belongs to a species with its own look, habitat and way of flying. Birds of a species find each other, share a course, keep their spacing, regroup after they're separated and pick a new leader when theirs is gone. Flocks spawn in the biomes that suit them, including matching biomes from other mods.

<table>
  <tr>
    <td><img src="images/scr<table>
  <tr>
    <td colspan="2"><img src="images/screenshots/twelve-species-lineup.jpg" alt="All twelve birds in two rows on a meadow: heron, raven, owl, gull, dove and penguin behind, finch, swift, parakeet, hoopoe, puffin and mallard in front"></td>
  </tr>
  <tr>
    <td><img src="images/screenshots/penguins-and-puffins.jpg" alt="Penguins and puffins on a snowy beach, with icebergs on a frozen sea behind them"></td>
    <td><img src="images/screenshots/hoopoes-in-badlands.jpg" alt="Five hoopoes with crests and barred wings on red badlands sand by the sea"></td>
  </tr>
  <tr>
    <td><img src="images/screenshots/mallards-on-river.jpg" alt="Mallards floating on a river below a flowery forest bank and mountains"></td>
    <td><img src="images/screenshots/finches-in-meadow.jpg" alt="Golden finches resting on a meadow hillside above the coast"></td>
  </tr>
</table>ook | Where it lives |
|---|---|---|
| **Grove Finch** | Golden, with fast wingbeats and short coasts | Forests and meadows |
| **Azure Swift** | Blue and teal, with swept wings, a forked tail and long glides | Open grasslands and hills |
| **Dusk Owl** | Violet, with a cream face and silvered brows; slow wingbeats | Forests and taiga |
| **Verdant Parakeet** | Green, with a small crest, a hooked beak and a long tail | Jungles and forests |
| **Cloud Dove** | Pearl white, with a rounded breast and a broad fan tail | Meadows, plains and flower groves |
| **Sable Raven** | Black with slate highlights, a long beak and broad wings | Forests, taiga, hills and mountain peaks |
| **Marsh Heron** | A tall slate-and-white wader with stilt legs and a dagger bill | Swamps and mangrove swamps |
| **Dune Hoopoe** | Cinnamon, with a black-tipped crown fan and barred wings | Deserts and badlands |
| **Frost Puffin** | A stocky black-and-white seabird with a banded orange bill | Snowy plains, ice spikes, snowy beaches and frozen oceans |
| **River Mallard** | A green-headed duck with a white collar and a blue wing patch | Rivers and swamps; it likes to land on open water |
| **Glacier Penguin** | Black and white with a golden ear patch; it can't fly | Snowy plains, snowy beaches, ice spikes and frozen waters |
| **Shore Gull** | White, with a pale gray back, black wingtips and a yellow bill | Beaches, stony shores and oceans |

### Flocks
- Birds of the same species fly together, keep space between them, regroup after they're separated and replace a lost leader.
- Flocks climb in rising arcs, glide with raised wings, bank into turns and tuck their feet in flight.
- Most flights stay low over the ground or treetops, and some climb high. Every minute or two a flock lands together to walk, rest and peck, then returns to the sky. Hurting one bird startles the whole flock.
- Penguins keep the same rhythm on foot: they waddle to a new spot together and shuffle away when startled.
- Mallards, penguins and gulls swim, and rest on water instead of flying away from it.

### Spawning
- Up to four flocks of four to six birds keep each player company on the surface, one on each side. New ones arrive out of sight, on the ground or flying in.
- There are never more than 24 wild birds around a player, players close together share them, and none arrive while you are deep underground.
- Birds also find matching biomes from other mods through shared biome tags, and appear in existing worlds too. They take no room from cows, sheep and other animals.
- Wild flocks move on half a minute after you leave them more than 128 blocks behind. Birds from spawn eggs, named birds and birds you've led on a lead or carried in a boat stay for good.
- Each species has a flock spawn egg in the **Birds and flocks!** Creative tab. An egg brings a small flock where there is room.
- Birds drop nothing and add no items besides their eggs.

## Download

Download from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/birds-and-flocks) or the [GitHub releases](https://github.com/DafiO999/birds-and-flocks/releases). Pick the file for your Minecraft version; the same file works on Fabric and NeoForge.

| Minecraft | Loaders | File | Java |
|---|---|---|---|
| 1.21.1 – 1.21.11 | Fabric, NeoForge | `birdsandflocks-1.21.x-<version>.jar` | 21 |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 | Fabric, NeoForge | `birdsandflocks-26.x-<version>.jar` | 25 |

On Fabric, also install [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) for your Minecraft version. NeoForge needs nothing else. Install the mod on the client and the server.

## Usage

Birds appear on their own in their habitats. To see one right away, take a spawn egg from the Creative tab or use a command:

```mcfunction
/give @s birdsandflocks:river_mallard_spawn_egg
/summon birdsandflocks:shore_gull
```

Every bird has an egg named `birdsandflocks:<bird>_spawn_egg`, for example `grove_finch`, `azure_swift`, `dusk_owl`, `verdant_parakeet`, `cloud_dove`, `sable_raven`, `marsh_heron`, `dune_hoopoe`, `frost_puffin`, `river_mallard`, `glacier_penguin` or `shore_gull`. A summoned bird looks for companions nearby.

### Modpacks and datapacks

- Add a biome to the tag `birdsandflocks:spawns_<bird>` to let that bird spawn there.
- Add a block to `birdsandflocks:bird_spawnable_on` to let flocks arrive standing on it.

The habitat tags already include the shared `c:` biome tags that most biome mods use.

## Compatibility

- **Biome mods:** birds spawn in modded biomes that carry the matching shared `c:` biome tags, such as `c:is_beach` for gulls.
- **Witchcraft:** with Witchcraft installed, Azure Swifts live only in its Sorblands and Grove Finches only in its Gilded Grove, Dusk Owls don't spawn naturally, and Witchcraft adds matching feathers. Eggs and commands still work. Birds and flocks! runs without Witchcraft; Witchcraft requires this mod.

## Building from source

You need Java 21 and 25. The Gradle wrappers are included.

```bash
./gradlew build
```

```bash
./gradlew runClient
```

```bash
ports/universal/gradlew -p ports/universal releaseBundles
```

`build` makes and checks the NeoForge 1.21.1 development version in `build/libs/`, and `runClient` starts it. `releaseBundles` builds the two release jars in `ports/universal/build/release/`: it compiles the mod for every Minecraft version on both loaders, so it takes a while the first time.

### Project layout

- `src/main/` is the NeoForge 1.21.1 mod: birds, AI, models, rendering and resources. `src/shared/` holds code every version uses, such as natural spawning.
- `ports/common-26.1.2/` holds the code for Minecraft 26.x. `ports/fabric-1.21.1/`, `ports/fabric-26.1.2/` and `ports/neoforge-26.1.2/` hold each loader's registration, plus standalone builds for testing.
- `ports/universal/` builds the release jars. `versions.json` lists every Minecraft version with its Java, Fabric API and NeoForge versions. `prepare_sources.py` adapts the shared sources to each version, and the `bootstrap/` classes pick the right build at startup.
- `src/qa/` and `ports/qa-*/` hold optional in-game probes that check behaviour automatically. They never ship in a release jar.
- `tools/birds-content.mjs` generates the textures, egg icons, names and habitat data in `src/main/resources/` (run it with `node`); Minecraft loads the committed files.

### Testing

- `./gradlew runClient -PbirdsQa=true` checks every bird's registration, textures and eggs in the game. Add `-PbirdsSpawnQa=true`, `-PbirdsFlockQa=true`, `-PbirdsGroundQa=true`, `-PbirdsEdgeQa=true` or `-PbirdsGrowthQa=true` to check spawning, flocks and flight, landing and taking off, unusual places such as roofed pens and boats, or that wild birds don't pile up.
- CI runs on every push to `main` and every pull request: the release script tests, the NeoForge 1.21.1 development build, and both family jars, each in its own job. A last job checks the jars together. For `v*` tags it then publishes them on GitHub Releases and uploads them to CurseForge.

### Adding a Minecraft version

1. Add the version to `ports/universal/versions.json` with its Java, Fabric API and NeoForge versions.
2. Compile it with `ports/universal/gradlew -p ports/universal compileJava -Ptargets=<version>` and fix the differences in `prepare_sources.py`.
3. Build the family jar and load it in the game on both loaders.
4. Add the version to the Download table and badges above.

## Contributing

Bug reports, translations and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) before you start, and report security problems as described in [SECURITY.md](SECURITY.md).

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## AI disclosure

The mod is developed with the help of AI tools. Every screenshot on this page was taken in the game.

## License

[MIT](LICENSE). Made by BuildWithoutReason.
