# Birds and flocks!

<img src="src/main/resources/birdsandflocks.png" width="192" alt="Grove Finch and Azure Swift flying against a sky background">

Small, social birds that gather in flocks and fly high above the landscape.
Birds and flocks! runs independently and also supplies the birds used by
Witchcraft.

- **Grove Finch:** golden plumage; fast wingbeats and short coasts; forest and meadow flocks.
- **Azure Swift:** blue/teal plumage; swept wings, a forked tail and long glides; open grasslands and hills.
- **Dusk Owl:** violet plumage, cream face and silvered brows; slower strokes; forest and taiga flocks.
- **Verdant Parakeet:** green plumage, a small crest, hooked beak and long tapered tail; jungle and forest flocks.
- **Cloud Dove:** pearl-white plumage, a rounded breast and broad fan tail; meadows, plains and flower groves.
- **Sable Raven:** black plumage with slate highlights, a longer beak, throat ruff and broad wings; forest, taiga and hill flocks.
- **Marsh Heron:** tall slate-and-white wader with stilt legs, a long neck and a dagger bill; slow deep strokes; swamps and mangrove swamps.
- **Dune Hoopoe:** cinnamon plumage, a black-tipped crown fan, a curved bill and black-and-white barred wings; deserts and badlands.
- **Frost Puffin:** stocky black-and-white seabird with a banded orange bill and whirring wings; snowy plains, ice spikes, snowy beaches and frozen oceans.
- **River Mallard:** green-headed duck with a white collar, chestnut breast and blue wing patch; fast whirring flight; rivers and swamps. Mallards prefer to land on open water, where they float and dabble.
- **Glacier Penguin:** flightless black-and-white penguin with a golden ear patch; waddles and swims; snowy plains, snowy beaches, ice spikes, frozen rivers and frozen oceans.
- **Shore Gull:** white gull with a pale gray mantle, black wingtips and a yellow bill; long coastal glides; beaches and stony shores.
- Same-species birds share a course, keep space, reunite after separation and replace missing leaders.
- Flocks sometimes land together to walk, rest and peck, then return to the sky; disturbances trigger a shared takeoff. Penguin flocks keep the same rest cycle on foot and waddle away when startled.
- Mallards, penguins and gulls swim: they rest on water instead of escaping it.
- Natural spawning requests **4–6 birds** per group. Each spawn egg also creates a flock where there is room.
- Birds use shared biome tags to find matching modded habitats. Suitable areas can gain flocks in existing worlds when other animals fill the passive-mob cap.
- Habitat flocks can appear on exposed ground, podzol, moss, mud, sand, gravel, stone, terracotta, snow, ice and treetop canopies.
- Birds climb along rising arcs, glide with raised wings, bank into turns and tuck their feet.
- Twelve flock spawn eggs are available in the Creative tab. Birds have no passive item drops or feather items.

| Metadata | Value |
| --- | --- |
| Mod ID | `birdsandflocks` |
| Version | `0.1.5` |
| Minecraft | 1.21.1–1.21.11 and stable 26.1–26.4 |
| Loaders | Fabric and NeoForge; one JAR per Minecraft family works on both |
| Java | 21 for 1.21.x, 25 for 26.x |
| Author | BuildWithoutReason |
| License | [MIT](LICENSE) |

Install the JAR for your Minecraft family (1.21.x or 26.x) on both client and server;
the same file works on Fabric and NeoForge.
Fabric builds also require Fabric API for that Minecraft version. NeoForge
builds require no additional library mods. Witchcraft, ParticleFXLib
and TerraBlender are not dependencies.

Modpacks can add a biome to `birdsandflocks:spawns_<species>` or a ground
block to `birdsandflocks:bird_spawnable_on` with a datapack. The habitat tags
automatically include matching shared `c:` biome tags where those are available.

**Optional Witchcraft integration (0.1.1):** When Witchcraft is present, Azure
Swifts spawn only in Sorblands, Grove Finches only in the Gilded Grove (gildwood),
and Dusk Owls have no natural spawns. Eggs and commands still work. Other species
keep their normal habitats. Witchcraft supplies six feather items and harmless
rare shedding; this mod alone still contains no feathers or passive drops.
Witchcraft requires this mod, while Birds and flocks! continues to run alone.
The actual integration currently targets Witchcraft's NeoForge 1.21.1 version;
matching game/loader versions are required.
Use the **Birds and flocks!** Creative tab, or for example:

```mcfunction
/give @s birdsandflocks:grove_finch_spawn_egg
/give @s birdsandflocks:azure_swift_spawn_egg
/give @s birdsandflocks:dusk_owl_spawn_egg
/give @s birdsandflocks:verdant_parakeet_spawn_egg
/give @s birdsandflocks:cloud_dove_spawn_egg
/give @s birdsandflocks:sable_raven_spawn_egg
/give @s birdsandflocks:marsh_heron_spawn_egg
/give @s birdsandflocks:dune_hoopoe_spawn_egg
/give @s birdsandflocks:frost_puffin_spawn_egg
```

`/summon birdsandflocks:grove_finch` creates one bird that seeks nearby companions.
Spawn eggs produce their safe nearby companions on the first server tick.

Build with `./gradlew build` (Windows: `gradlew.bat build`). The mod JAR and
sources JAR for the original NeoForge 1.21.1 build are written to `build/libs/`.
[Port build instructions](ports/README.md) cover Fabric 1.21.1 and both loaders
on 26.1.2. `verifyStandaloneJar` checks that the
release contains the bird assets and no original-mod code, bundled mods or QA
classes. [Behavior and art notes](docs/birds.md) describe the copied scope;
[QA instructions](docs/qa.md) cover the isolated development probes.
[CurseForge release materials](curseforge/README.md) contain the summary, page
description, icon, gallery and upload artifact details.

Regenerate the native pixel assets, names and habitat data with
`node tools/birds-content.mjs`. Node is used only for asset authoring; Minecraft
loads the committed generated resources.
