# Birds and flocks!

Small, social birds that gather in flocks and fly high above the landscape.
This standalone mod copies the bird feature from Witchcraft into its own
namespace. It runs independently, and Witchcraft retains its original birds.

- **Grove Finch:** golden plumage; fast wingbeats and short coasts; forest and meadow flocks.
- **Azure Swift:** blue/teal plumage; swept wings, a forked tail and long glides; open grasslands and hills.
- **Dusk Owl:** violet plumage, cream face and silvered brows; slower strokes; forest and taiga flocks.
- Same-species birds share a course, keep space, reunite after separation and replace missing leaders.
- Natural spawning requests **4–6 birds** per group. Each spawn egg also creates a flock where there is room.
- Birds climb along rising arcs, glide with raised wings, bank into turns and tuck their feet.
- Each species rarely sheds its own feather item while alive.

| Metadata | Value |
| --- | --- |
| Mod ID | `birdsandflocks` |
| Version | `0.1.0` |
| Minecraft | `1.21.1` |
| NeoForge | `21.1.256` or a compatible newer 21.1 build |
| Java | `21` |
| License | All Rights Reserved, inherited from Witchcraft |

Minecraft and NeoForge are the only required mods. Witchcraft, ParticleFXLib
and TerraBlender are not dependencies. Both bird implementations can coexist:
their entity types and items use separate IDs. An optional biome tag allows
finches and owls in the Gilded Grove if that biome exists.

Use the **Birds and flocks!** Creative tab, or for example:

```mcfunction
/give @s birdsandflocks:grove_finch_spawn_egg
/give @s birdsandflocks:azure_swift_spawn_egg
/give @s birdsandflocks:dusk_owl_spawn_egg
```

`/summon birdsandflocks:grove_finch` creates one bird that seeks nearby companions.
Spawn eggs produce their safe nearby companions on the first server tick.

Build with `./gradlew build` (Windows: `gradlew.bat build`). The mod JAR and
sources JAR are written to `build/libs/`. `verifyStandaloneJar` checks that the
release contains the bird assets and no original-mod code, bundled mods or QA
classes. [Behavior and art notes](docs/birds.md) describe the copied scope;
[QA instructions](docs/qa.md) cover the isolated development probes.

Regenerate the native pixel assets, names and habitat data with
`node tools/birds-content.mjs`. Node is used only for asset authoring; Minecraft
loads the committed generated resources.
